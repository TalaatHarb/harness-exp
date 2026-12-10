package net.talaatharb.harness.skills;

import java.util.Map;

import com.google.inject.Inject;

import net.talaatharb.harness.tools.Tool;
import net.talaatharb.harness.tools.ToolArguments;
import net.talaatharb.harness.tools.ToolResult;

/** Loads the instructions of an enabled skill by its repository id. */
public class LoadSkillTool implements Tool {
    public static final String NAME = "load_skill";
    private final SkillRepository repository;

    @Inject
    public LoadSkillTool(SkillRepository repository) {
        this.repository = repository;
    }

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public String description() {
        return "Loads an enabled skill's instructions by its id from the available skills list. "
                + "Call before using a relevant skill.";
    }

    @Override
    public String argumentsHint() {
        return "{\"id\": \"<skill id>\"}";
    }

    @Override
    public ToolResult execute(Map<String, Object> arguments) {
        try {
            String id = ToolArguments.string(arguments, "id", null);
            return repository.find(id).filter(s -> s.enabled)
                    .map(s -> ToolResult.ok("Skill: " + s.name + " (id: " + s.id + ")\n\n" + s.instructions))
                    .orElseGet(() -> ToolResult.error("Unknown or disabled skill '" + id + "'."));
        } catch (IllegalArgumentException e) {
            return ToolResult.error(e.getMessage());
        }
    }
}
