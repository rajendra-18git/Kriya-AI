package ai.taskpilot.agent.dto;

import jakarta.validation.constraints.NotNull;
import java.util.Map;

public record ClarifyExecutionRequest(
        @NotNull(message = "parameters map is required")
        Map<String, Object> parameters,
        String additionalInstructions
) {
}
