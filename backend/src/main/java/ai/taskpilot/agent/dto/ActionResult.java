package ai.taskpilot.agent.dto;

import java.util.Map;

public record ActionResult(
        Map<String, Object> outputContent,
        String model,
        int inputTokens,
        int outputTokens,
        boolean deterministic
) {
}
