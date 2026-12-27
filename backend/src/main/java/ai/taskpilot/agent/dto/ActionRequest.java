package ai.taskpilot.agent.dto;

import ai.taskpilot.agent.entity.ActionType;
import java.util.Map;
import java.util.UUID;

public record ActionRequest(
        UUID userId,
        UUID taskId,
        ActionType actionType,
        String requestText,
        String preferredLanguage,
        String timezone,
        Map<String, Object> parameters
) {
}
