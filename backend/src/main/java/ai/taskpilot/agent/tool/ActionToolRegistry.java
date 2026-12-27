package ai.taskpilot.agent.tool;

import ai.taskpilot.agent.dto.ToolDefinitionResponse;
import ai.taskpilot.agent.entity.ActionType;
import ai.taskpilot.exception.ApiException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * Explicitly registered tool catalog for Kriya Action Agent.
 * Only validated, registered ActionType handlers can ever be executed.
 */
@Component
public class ActionToolRegistry {

    private final Map<ActionType, ActionTool> handlers = new EnumMap<>(ActionType.class);

    public ActionToolRegistry(List<ActionTool> tools) {
        if (tools != null) {
            for (ActionTool tool : tools) {
                ActionType type = tool.getActionType();
                if (type != null && type != ActionType.NONE) {
                    handlers.put(type, tool);
                }
            }
        }
    }

    public boolean isImplemented(ActionType actionType) {
        return actionType != null && handlers.containsKey(actionType);
    }

    public Optional<ActionTool> findTool(ActionType actionType) {
        if (actionType == null || actionType == ActionType.NONE) {
            return Optional.empty();
        }
        return Optional.ofNullable(handlers.get(actionType));
    }

    public ActionTool requireTool(ActionType actionType) {
        if (actionType == null || actionType == ActionType.NONE) {
            throw ApiException.badRequest("Action type NONE is not executable by the Action Agent.");
        }
        ActionTool tool = handlers.get(actionType);
        if (tool == null) {
            throw ApiException.unprocessable("Action type '" + actionType + "' is not yet implemented or supported.");
        }
        return tool;
    }

    public List<ToolDefinitionResponse> listAllDefinitions() {
        List<ToolDefinitionResponse> list = new ArrayList<>();
        for (ActionTool tool : handlers.values()) {
            list.add(tool.getToolDefinition());
        }
        // Include planned Phase B tools marked implemented=false so the catalog is transparent
        addPlannedIfMissing(list, ActionType.SUMMARIZE_TEXT, "Summarization Agent",
                "Summarizes user-provided notes into key points, concepts, and action items.",
                false, List.of("sourceText"), List.of("language"), "markdown");
        addPlannedIfMissing(list, ActionType.BREAK_DOWN_TASK, "Task Breakdown Agent",
                "Breaks overwhelming tasks into small actionable steps with estimated durations.",
                false, List.of("taskTitle"), List.of("context", "language"), "json/markdown");
        addPlannedIfMissing(list, ActionType.CREATE_CALENDAR_EVENT, "Calendar Action Agent",
                "Generates a downloadable .ics calendar event file from approved task details.",
                true, List.of("title", "startTime", "endTime"), List.of("description", "timezone"), "text/calendar");
        addPlannedIfMissing(list, ActionType.CREATE_STUDY_GUIDE, "Study Assistance Agent",
                "Creates topic explanations, revision notes, practice questions, and quizzes.",
                false, List.of("topic"), List.of("syllabus", "language", "level"), "markdown");
        return list;
    }

    private void addPlannedIfMissing(
            List<ToolDefinitionResponse> list,
            ActionType type,
            String name,
            String description,
            boolean deterministic,
            List<String> required,
            List<String> optional,
            String outputFormat
    ) {
        if (!handlers.containsKey(type)) {
            list.add(new ToolDefinitionResponse(type, name, description, deterministic, false, required, optional, outputFormat));
        }
    }
}
