package net.talaatharb.harness.context;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

import net.talaatharb.harness.llm.Attachment;
import net.talaatharb.harness.llm.ChatMessage;
import net.talaatharb.harness.llm.ModelSettings;
import net.talaatharb.harness.llm.Role;

/** Applies an estimated prompt budget without discarding the current turn. */
public final class ContextBudget {
    private static final int IMAGE_ESTIMATE = 1024;

    private ContextBudget() {
    }

    public record Result(List<ChatMessage> messages, int removed, int estimatedTokens) {
        public Result {
            messages = List.copyOf(messages);
        }
    }

    public static Result fit(List<ChatMessage> messages, List<ChatMessage> previousTurns,
            ModelSettings settings, int extraTokens) {
        List<ChatMessage> fitted = new ArrayList<>(messages);
        int estimated = estimate(fitted) + Math.max(0, extraTokens);
        if (settings.contextWindowTokens < 0) {
            throw new IllegalArgumentException("The context window cannot be negative.");
        }
        if (settings.contextWindowTokens == 0) {
            return new Result(fitted, 0, estimated);
        }
        int reserve = Math.max(1, settings.maxOutputTokens);
        int available = settings.contextWindowTokens - reserve;
        if (available <= 0) {
            throw new IllegalArgumentException("The configured output token limit must be smaller than the context window.");
        }
        Set<ChatMessage> old = Collections.newSetFromMap(new IdentityHashMap<>());
        old.addAll(previousTurns);
        int removed = 0;
        while (estimated > available) {
            int first = -1;
            for (int i = 0; i < fitted.size(); i++) {
                if (old.contains(fitted.get(i))) {
                    first = i;
                    break;
                }
            }
            if (first < 0) {
                throw new IllegalArgumentException("Essential context requires an estimated " + estimated
                        + " input tokens, but only " + available + " are available after reserving " + reserve
                        + " output tokens. Increase the context window or reduce the prompt, attachments or tools.");
            }
            int end = first + 1;
            while (end < fitted.size() && old.contains(fitted.get(end))
                    && fitted.get(end).role() != Role.USER) {
                end++;
            }
            List<ChatMessage> dropped = fitted.subList(first, end);
            estimated -= estimate(dropped);
            removed += dropped.size();
            dropped.clear();
        }
        return new Result(fitted, removed, estimated);
    }

    private static int estimate(List<ChatMessage> messages) {
        int tokens = TokenEstimator.estimate(messages);
        for (ChatMessage message : messages) {
            for (Attachment attachment : message.attachments()) {
                if (attachment.kind() == Attachment.Kind.IMAGE) {
                    tokens += IMAGE_ESTIMATE;
                }
            }
        }
        return tokens;
    }
}
