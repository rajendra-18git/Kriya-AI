package ai.taskpilot.agent.dto;

import ai.taskpilot.agent.entity.ActionType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Map;
import java.util.UUID;

public record CreateExecutionRequest(
        UUID taskId,

        @NotNull(message = "actionType is required")
        ActionType actionType,

        @Size(max = 4000, message = "Request text must not exceed 4000 characters")
        String requestText,

        Map<String, Object> parameters,

        String idempotencyKey,

        String responseLanguage
) {
    public CreateExecutionRequest(
            UUID taskId,
            ActionType actionType,
            String requestText,
            Map<String, Object> parameters,
            String idempotencyKey
    ) {
        this(taskId, actionType, requestText, parameters, idempotencyKey, null);
    }
}
