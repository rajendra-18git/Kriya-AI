package ai.taskpilot.briefing.dto;

public record BriefingResponse(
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
}
