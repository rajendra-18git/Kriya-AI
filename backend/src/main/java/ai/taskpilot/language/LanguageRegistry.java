package ai.taskpilot.language;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * Single source of truth for Pan-Indian language capabilities across Kriya AI.
 *
 * Official Sarvam AI documentation baseline (docs.sarvam.ai):
 * - saaras:v4 (Speech-to-Text): 23 languages + "unknown" (Auto Detect)
 * - sarvam-105b (Chat / Action Agent): 10 major Indian languages + English
 *   (native script, romanized text, and code-mixed inputs)
 * - bulbul:v4-flash (Text-to-Speech): 11 languages (10 Indian languages + en-IN; Odia is od-IN)
 *
 * Verification status is explicitly tracked so languages are never overclaimed as live-tested
 * until verified with a live SARVAM_API_KEY.
 */
@Component
public class LanguageRegistry {

    public static final String AUTO_CODE = "unknown";
    public static final String DEFAULT_CODE = "en-IN";
    public static final String STATUS_DOCS_VERIFIED = "DOCS_VERIFIED";

    private static final List<LanguageCapability> LANGUAGES = List.of(
            // Auto Detect (voice input only)
            new LanguageCapability(AUTO_CODE, "Auto Detect", "Auto Detect", "Multi", "ltr", true, false, false, false, "Code-mixed auto", STATUS_DOCS_VERIFIED),

            // 11 Core Pan-Indian Languages (Saaras v4 + Sarvam 105B + Bulbul v4 Flash)
            new LanguageCapability("en-IN", "English (India)", "English", "Latin", "ltr", true, true, true, true, "Indian English", STATUS_DOCS_VERIFIED),
            new LanguageCapability("te-IN", "Telugu", "తెలుగు", "Telugu", "ltr", true, true, true, true, "Tenglish", STATUS_DOCS_VERIFIED),
            new LanguageCapability("hi-IN", "Hindi", "हिन्दी", "Devanagari", "ltr", true, true, true, true, "Hinglish", STATUS_DOCS_VERIFIED),
            new LanguageCapability("ta-IN", "Tamil", "தமிழ்", "Tamil", "ltr", true, true, true, false, "Tanglish", STATUS_DOCS_VERIFIED),
            new LanguageCapability("kn-IN", "Kannada", "ಕನ್ನಡ", "Kannada", "ltr", true, true, true, false, "Kanglish", STATUS_DOCS_VERIFIED),
            new LanguageCapability("ml-IN", "Malayalam", "മലയാളം", "Malayalam", "ltr", true, true, true, false, "Manglish", STATUS_DOCS_VERIFIED),
            new LanguageCapability("bn-IN", "Bengali", "বাংলা", "Bengali", "ltr", true, true, true, false, "Benglish", STATUS_DOCS_VERIFIED),
            new LanguageCapability("mr-IN", "Marathi", "मराठी", "Devanagari", "ltr", true, true, true, false, "Marathi-English", STATUS_DOCS_VERIFIED),
            new LanguageCapability("gu-IN", "Gujarati", "ગુજરાતી", "Gujarati", "ltr", true, true, true, false, "Gujlish", STATUS_DOCS_VERIFIED),
            new LanguageCapability("pa-IN", "Punjabi", "ਪੰਜਾਬੀ", "Gurmukhi", "ltr", true, true, true, false, "Punjabi-English", STATUS_DOCS_VERIFIED),
            new LanguageCapability("od-IN", "Odia", "ଓଡ଼ିଆ", "Odia", "ltr", true, true, true, false, "Odia-English", STATUS_DOCS_VERIFIED),

            // 12 Additional Saaras v4 STT Languages (Bulbul TTS unavailable; LLM not officially listed)
            new LanguageCapability("as-IN", "Assamese", "অসমীয়া", "Bengali", "ltr", true, false, false, false, "Assamese-English", STATUS_DOCS_VERIFIED),
            new LanguageCapability("ur-IN", "Urdu", "اردو", "Perso-Arabic", "rtl", true, false, false, false, "Urdu-English", STATUS_DOCS_VERIFIED),
            new LanguageCapability("ne-IN", "Nepali", "नेपाली", "Devanagari", "ltr", true, false, false, false, "Nepali-English", STATUS_DOCS_VERIFIED),
            new LanguageCapability("kok-IN", "Konkani", "कोंकणी", "Devanagari", "ltr", true, false, false, false, "Konkani-English", STATUS_DOCS_VERIFIED),
            new LanguageCapability("ks-IN", "Kashmiri", "کٲشُر", "Perso-Arabic", "rtl", true, false, false, false, "Kashmiri-English", STATUS_DOCS_VERIFIED),
            new LanguageCapability("sd-IN", "Sindhi", "سنڌي", "Perso-Arabic", "rtl", true, false, false, false, "Sindhi-English", STATUS_DOCS_VERIFIED),
            new LanguageCapability("sa-IN", "Sanskrit", "संस्कृतम्", "Devanagari", "ltr", true, false, false, false, "Sanskrit-English", STATUS_DOCS_VERIFIED),
            new LanguageCapability("sat-IN", "Santali", "ᱥᱟᱱᱛᱟᱲᱤ", "Ol Chiki", "ltr", true, false, false, false, "Santali-English", STATUS_DOCS_VERIFIED),
            new LanguageCapability("mni-IN", "Manipuri", "মৈতৈলোন্", "Meitei Mayek", "ltr", true, false, false, false, "Manipuri-English", STATUS_DOCS_VERIFIED),
            new LanguageCapability("brx-IN", "Bodo", "बड़ो", "Devanagari", "ltr", true, false, false, false, "Bodo-English", STATUS_DOCS_VERIFIED),
            new LanguageCapability("mai-IN", "Maithili", "मैथिली", "Devanagari", "ltr", true, false, false, false, "Maithili-English", STATUS_DOCS_VERIFIED),
            new LanguageCapability("doi-IN", "Dogri", "डोगरी", "Devanagari", "ltr", true, false, false, false, "Dogri-English", STATUS_DOCS_VERIFIED)
    );

    private static final Map<String, LanguageCapability> BY_CODE = LANGUAGES.stream()
            .collect(Collectors.toUnmodifiableMap(
                    l -> l.code().toLowerCase(Locale.ROOT),
                    Function.identity()
            ));

    public List<LanguageCapability> listAll() {
        return LANGUAGES;
    }

    public List<LanguageCapability> listSpeechSupported() {
        return LANGUAGES.stream().filter(LanguageCapability::sttSupported).toList();
    }

    public List<LanguageCapability> listLlmSupported() {
        return LANGUAGES.stream().filter(LanguageCapability::llmSupported).toList();
    }

    public List<LanguageCapability> listTtsSupported() {
        return LANGUAGES.stream().filter(LanguageCapability::ttsSupported).toList();
    }

    public Optional<LanguageCapability> findByCode(String code) {
        if (code == null || code.isBlank()) {
            return Optional.empty();
        }
        String normalized = normalizeAlias(code.trim());
        return Optional.ofNullable(BY_CODE.get(normalized.toLowerCase(Locale.ROOT)));
    }

    public boolean isSttSupported(String code) {
        return findByCode(code).map(LanguageCapability::sttSupported).orElse(false);
    }

    public boolean isLlmSupported(String code) {
        return findByCode(code).map(LanguageCapability::llmSupported).orElse(false);
    }

    public boolean isTtsSupported(String code) {
        return findByCode(code).map(LanguageCapability::ttsSupported).orElse(false);
    }

    public String resolveSttLanguageCode(String requested) {
        if (requested == null || requested.isBlank() || AUTO_CODE.equalsIgnoreCase(requested.trim())) {
            return AUTO_CODE;
        }
        return findByCode(requested)
                .filter(LanguageCapability::sttSupported)
                .map(LanguageCapability::code)
                .orElse(null);
    }

    public String resolveResponseLanguage(String requested, String userPreferred) {
        if (requested != null && !requested.isBlank() && !AUTO_CODE.equalsIgnoreCase(requested.trim())) {
            Optional<LanguageCapability> cap = findByCode(requested);
            if (cap.isPresent() && !cap.get().isAuto()) {
                return cap.get().code();
            }
        }
        if (userPreferred != null && !userPreferred.isBlank()) {
            Optional<LanguageCapability> cap = findByCode(userPreferred);
            if (cap.isPresent() && !cap.get().isAuto()) {
                return cap.get().code();
            }
        }
        return DEFAULT_CODE;
    }

    public String displayName(String code) {
        return findByCode(code).map(LanguageCapability::name).orElse(code == null ? "Unknown" : code);
    }

    public String nativeName(String code) {
        return findByCode(code).map(LanguageCapability::nativeName).orElse(code == null ? "Unknown" : code);
    }

    public String getTtsFallbackLanguage(String requested) {
        if (isTtsSupported(requested)) {
            return findByCode(requested).map(LanguageCapability::code).orElse(DEFAULT_CODE);
        }
        // Provide a natural spoken fallback for languages without Bulbul support
        String code = requested == null ? "" : requested.toLowerCase(Locale.ROOT);
        if (code.equals("as-in") || code.equals("mni-in")) {
            return "bn-IN";
        }
        if (code.equals("ur-in") || code.equals("ne-in") || code.equals("kok-in")
                || code.equals("sa-in") || code.equals("brx-in") || code.equals("mai-in")
                || code.equals("doi-in") || code.equals("ks-in") || code.equals("sd-in")) {
            return "hi-IN";
        }
        return DEFAULT_CODE;
    }

    private String normalizeAlias(String code) {
        if ("or-in".equalsIgnoreCase(code)) {
            return "od-IN";
        }
        if ("en".equalsIgnoreCase(code) || "en-us".equalsIgnoreCase(code) || "en-gb".equalsIgnoreCase(code)) {
            return "en-IN";
        }
        if ("auto".equalsIgnoreCase(code)) {
            return AUTO_CODE;
        }
        return code;
    }
}
