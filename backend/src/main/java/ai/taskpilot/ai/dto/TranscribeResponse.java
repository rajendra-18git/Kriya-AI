package ai.taskpilot.ai.dto;

public record TranscribeResponse(
        String transcript,
        String detectedLanguage,
        double durationSeconds,
        String model
) {
}
