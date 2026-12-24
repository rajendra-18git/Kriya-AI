package ai.taskpilot.ai.dto;

public record SarvamTtsResult(
        String model,
        String requestId,
        byte[] audioWavBytes
) {
}
