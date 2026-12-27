package ai.taskpilot.language;

/**
 * Capability record for a single language in Kriya AI's centralized registry.
 * Separate flags reflect verified official support per Sarvam model:
 * - sttSupported: saaras:v4 (POST /speech-to-text)
 * - llmSupported: sarvam-105b (POST /v2/chat/completions)
 * - ttsSupported: bulbul:v4-flash (POST /text-to-speech)
 * - uiTranslationAvailable: frontend i18n dictionary coverage in Kriya AI
 */
public record LanguageCapability(
        String code,
        String name,
        String nativeName,
        String script,
        String direction,
        boolean sttSupported,
        boolean llmSupported,
        boolean ttsSupported,
        boolean uiTranslationAvailable,
        String mixedLanguageLabel,
        String verificationStatus
) {
    public boolean isAuto() {
        return "unknown".equals(code);
    }

    public boolean isRtl() {
        return "rtl".equalsIgnoreCase(direction);
    }
}
