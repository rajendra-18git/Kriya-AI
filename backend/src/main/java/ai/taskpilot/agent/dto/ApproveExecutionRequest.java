package ai.taskpilot.agent.dto;

import jakarta.validation.constraints.NotNull;
import java.util.Map;

public record ApproveExecutionRequest(
        @NotNull(message = "approved flag is required")
        Boolean approved,
        Map<String, Object> editedOutput,
        Boolean markTaskCompleted
) {
}
