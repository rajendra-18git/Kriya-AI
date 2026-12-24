package ai.taskpilot.ai.dto;

public record SarvamChatResult(
        String model,
        String content,
        int inputTokens,
        int outputTokens
) {
}
