package ai.taskpilot.ai.dto;

public record TranscribeResponse(
        String transcript,
        String detectedLanguage,
        String detectedLanguageName,
        String detectedLanguageNativeName,
        String inputLanguageRequested,
        boolean llmSupported,
        boolean ttsSupported,
        double durationSeconds,
        String model
) {
    public TranscribeResponse(String transcript, String detectedLanguage, double durationSeconds, String model) {
        this(transcript, detectedLanguage, detectedLanguage, detectedLanguage, "unknown", true, true, durationSeconds, model);
    }
}
