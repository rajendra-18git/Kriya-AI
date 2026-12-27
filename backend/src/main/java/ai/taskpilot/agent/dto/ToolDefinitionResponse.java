package ai.taskpilot.agent.dto;

import ai.taskpilot.agent.entity.ActionType;
import java.util.List;

public record ToolDefinitionResponse(
        ActionType actionType,
        String name,
        String description,
        boolean deterministic,
        boolean implemented,
        List<String> requiredParameters,
        List<String> optionalParameters,
        String outputFormat
) {
}
