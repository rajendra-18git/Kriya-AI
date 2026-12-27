package ai.taskpilot.briefing.dto;

public record BriefingResponse(
        String date,
        String language,
        String scriptText,
        String audioBase64,
        String mimeType,
        boolean cached,
        boolean audioAvailable,
        boolean ttsSupported,
        String fallbackSpokenLanguage,
        String fallbackSpokenLanguageName,
        String model,
        String fallbackMessage
) {
    public BriefingResponse(
            String date,
            String language,
            String scriptText,
            String audioBase64,
            String mimeType,
            boolean cached,
            boolean audioAvailable,
            String model,
            String fallbackMessage
    ) {
        this(date, language, scriptText, audioBase64, mimeType, cached, audioAvailable, true, null, null, model, fallbackMessage);
    }
}
