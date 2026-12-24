package ai.taskpilot.ai.dto;

public record SarvamSttResult(
        String model,
        String transcript,
        String detectedLanguage
) {
}
