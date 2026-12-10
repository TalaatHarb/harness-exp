package net.talaatharb.harness.context;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import net.talaatharb.harness.llm.ChatMessage;
import net.talaatharb.harness.llm.Attachment;
import net.talaatharb.harness.llm.ModelSettings;

class ContextBudgetTest {
    @Test
    void removesCompleteOlderTurnsButRetainsCurrentTurnAndSystem() {
        ChatMessage system = ChatMessage.system("system");
        ChatMessage oldUser = ChatMessage.user("old ".repeat(100));
        ChatMessage oldReply = ChatMessage.assistant("old answer");
        ChatMessage current = ChatMessage.user("current question");
        ChatMessage tool = ChatMessage.tool("search", "current result");
        ModelSettings settings = new ModelSettings();
        settings.contextWindowTokens = 100;
        settings.maxOutputTokens = 40;

        ContextBudget.Result result = ContextBudget.fit(List.of(system, oldUser, oldReply, current, tool),
                List.of(oldUser, oldReply), settings, 0);

        assertEquals(2, result.removed());
        assertEquals(List.of(system, current, tool), result.messages());
        assertTrue(result.estimatedTokens() <= 60);
    }

    @Test
    void rejectsEssentialContextAndInvalidOutputReserve() {
        ModelSettings settings = new ModelSettings();
        settings.contextWindowTokens = 50;
        settings.maxOutputTokens = 25;
        assertTrue(assertThrows(IllegalArgumentException.class,
                () -> ContextBudget.fit(List.of(ChatMessage.user("x".repeat(300))), List.of(), settings, 0))
                .getMessage().contains("Essential context"));
        settings.maxOutputTokens = 50;
        assertTrue(assertThrows(IllegalArgumentException.class,
                () -> ContextBudget.fit(List.of(), List.of(), settings, 0)).getMessage().contains("output"));
    }

    @Test
    void budgetIsOptInAndIncludesExtraToolTokens() {
        ModelSettings settings = new ModelSettings();
        ChatMessage text = ChatMessage.user("x".repeat(400));
        assertEquals(0, ContextBudget.fit(List.of(text), List.of(text), settings, 0).removed());
        settings.contextWindowTokens = 100;
        settings.maxOutputTokens = 20;
        assertFalse(ContextBudget.fit(List.of(text), List.of(text), settings, 0).messages().contains(text));
        assertThrows(IllegalArgumentException.class,
                () -> ContextBudget.fit(List.of(ChatMessage.user("hi")), List.of(), settings, 100));
    }

    @Test
    void imageAttachmentsContributeToEstimatedBudget() {
        ModelSettings settings = new ModelSettings();
        settings.contextWindowTokens = 1000;
        settings.maxOutputTokens = 100;
        Attachment image = new Attachment("image.png", "image/png", Attachment.Kind.IMAGE, 1, null, "AA==", false);
        assertThrows(IllegalArgumentException.class, () -> ContextBudget.fit(
                List.of(ChatMessage.user("describe", List.of(image))), List.of(), settings, 0));
    }
}
