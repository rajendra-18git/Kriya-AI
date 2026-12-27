export interface LanguageCapability {
  code: string;
  name: string;
  nativeName: string;
  script: string;
  direction: 'ltr' | 'rtl';
  sttSupported: boolean;
  llmSupported: boolean;
  ttsSupported: boolean;
  uiTranslationAvailable: boolean;
  mixedLanguageLabel: string;
  verificationStatus: string;
}

export const AUTO_LANG_CODE = 'unknown';
export const DEFAULT_LANG_CODE = 'en-IN';

/**
 * Baseline pan-Indian language capability registry synced with backend
 * GET /api/languages (verified against official docs.sarvam.ai).
 * - saaras:v4 (STT): 23 languages + Auto Detect ("unknown")
 * - sarvam-105b (LLM / Action Agent): 10 major Indian languages + English
 * - bulbul:v4-flash (TTS): 11 languages (Odia code is od-IN)
 */
export const DEFAULT_LANGUAGES: LanguageCapability[] = [
  { code: 'unknown', name: 'Auto Detect', nativeName: 'Auto Detect', script: 'Multi', direction: 'ltr', sttSupported: true, llmSupported: false, ttsSupported: false, uiTranslationAvailable: false, mixedLanguageLabel: 'Code-mixed auto', verificationStatus: 'DOCS_VERIFIED' },

  // 11 core languages (Saaras v4 + Sarvam 105B + Bulbul v4 Flash)
  { code: 'en-IN', name: 'English (India)', nativeName: 'English', script: 'Latin', direction: 'ltr', sttSupported: true, llmSupported: true, ttsSupported: true, uiTranslationAvailable: true, mixedLanguageLabel: 'Indian English', verificationStatus: 'DOCS_VERIFIED' },
  { code: 'te-IN', name: 'Telugu', nativeName: 'తెలుగు', script: 'Telugu', direction: 'ltr', sttSupported: true, llmSupported: true, ttsSupported: true, uiTranslationAvailable: true, mixedLanguageLabel: 'Tenglish', verificationStatus: 'DOCS_VERIFIED' },
  { code: 'hi-IN', name: 'Hindi', nativeName: 'हिन्दी', script: 'Devanagari', direction: 'ltr', sttSupported: true, llmSupported: true, ttsSupported: true, uiTranslationAvailable: true, mixedLanguageLabel: 'Hinglish', verificationStatus: 'DOCS_VERIFIED' },
  { code: 'ta-IN', name: 'Tamil', nativeName: 'தமிழ்', script: 'Tamil', direction: 'ltr', sttSupported: true, llmSupported: true, ttsSupported: true, uiTranslationAvailable: false, mixedLanguageLabel: 'Tanglish', verificationStatus: 'DOCS_VERIFIED' },
  { code: 'kn-IN', name: 'Kannada', nativeName: 'ಕನ್ನಡ', script: 'Kannada', direction: 'ltr', sttSupported: true, llmSupported: true, ttsSupported: true, uiTranslationAvailable: false, mixedLanguageLabel: 'Kanglish', verificationStatus: 'DOCS_VERIFIED' },
  { code: 'ml-IN', name: 'Malayalam', nativeName: 'മലയാളം', script: 'Malayalam', direction: 'ltr', sttSupported: true, llmSupported: true, ttsSupported: true, uiTranslationAvailable: false, mixedLanguageLabel: 'Manglish', verificationStatus: 'DOCS_VERIFIED' },
  { code: 'bn-IN', name: 'Bengali', nativeName: 'বাংলা', script: 'Bengali', direction: 'ltr', sttSupported: true, llmSupported: true, ttsSupported: true, uiTranslationAvailable: false, mixedLanguageLabel: 'Benglish', verificationStatus: 'DOCS_VERIFIED' },
  { code: 'mr-IN', name: 'Marathi', nativeName: 'मराठी', script: 'Devanagari', direction: 'ltr', sttSupported: true, llmSupported: true, ttsSupported: true, uiTranslationAvailable: false, mixedLanguageLabel: 'Marathi-English', verificationStatus: 'DOCS_VERIFIED' },
  { code: 'gu-IN', name: 'Gujarati', nativeName: 'ગુજરાતી', script: 'Gujarati', direction: 'ltr', sttSupported: true, llmSupported: true, ttsSupported: true, uiTranslationAvailable: false, mixedLanguageLabel: 'Gujlish', verificationStatus: 'DOCS_VERIFIED' },
  { code: 'pa-IN', name: 'Punjabi', nativeName: 'ਪੰਜਾਬੀ', script: 'Gurmukhi', direction: 'ltr', sttSupported: true, llmSupported: true, ttsSupported: true, uiTranslationAvailable: false, mixedLanguageLabel: 'Punjabi-English', verificationStatus: 'DOCS_VERIFIED' },
  { code: 'od-IN', name: 'Odia', nativeName: 'ଓଡ଼ିଆ', script: 'Odia', direction: 'ltr', sttSupported: true, llmSupported: true, ttsSupported: true, uiTranslationAvailable: false, mixedLanguageLabel: 'Odia-English', verificationStatus: 'DOCS_VERIFIED' },

  // 12 additional Saaras v4 STT languages (no official Bulbul TTS / 105B listing)
  { code: 'as-IN', name: 'Assamese', nativeName: 'অসমীয়া', script: 'Bengali', direction: 'ltr', sttSupported: true, llmSupported: false, ttsSupported: false, uiTranslationAvailable: false, mixedLanguageLabel: 'Assamese-English', verificationStatus: 'DOCS_VERIFIED' },
  { code: 'ur-IN', name: 'Urdu', nativeName: 'اردو', script: 'Perso-Arabic', direction: 'rtl', sttSupported: true, llmSupported: false, ttsSupported: false, uiTranslationAvailable: false, mixedLanguageLabel: 'Urdu-English', verificationStatus: 'DOCS_VERIFIED' },
  { code: 'ne-IN', name: 'Nepali', nativeName: 'नेपाली', script: 'Devanagari', direction: 'ltr', sttSupported: true, llmSupported: false, ttsSupported: false, uiTranslationAvailable: false, mixedLanguageLabel: 'Nepali-English', verificationStatus: 'DOCS_VERIFIED' },
  { code: 'kok-IN', name: 'Konkani', nativeName: 'कोंकणी', script: 'Devanagari', direction: 'ltr', sttSupported: true, llmSupported: false, ttsSupported: false, uiTranslationAvailable: false, mixedLanguageLabel: 'Konkani-English', verificationStatus: 'DOCS_VERIFIED' },
  { code: 'ks-IN', name: 'Kashmiri', nativeName: 'کٲشُر', script: 'Perso-Arabic', direction: 'rtl', sttSupported: true, llmSupported: false, ttsSupported: false, uiTranslationAvailable: false, mixedLanguageLabel: 'Kashmiri-English', verificationStatus: 'DOCS_VERIFIED' },
  { code: 'sd-IN', name: 'Sindhi', nativeName: 'سنڌي', script: 'Perso-Arabic', direction: 'rtl', sttSupported: true, llmSupported: false, ttsSupported: false, uiTranslationAvailable: false, mixedLanguageLabel: 'Sindhi-English', verificationStatus: 'DOCS_VERIFIED' },
  { code: 'sa-IN', name: 'Sanskrit', nativeName: 'संस्कृतम्', script: 'Devanagari', direction: 'ltr', sttSupported: true, llmSupported: false, ttsSupported: false, uiTranslationAvailable: false, mixedLanguageLabel: 'Sanskrit-English', verificationStatus: 'DOCS_VERIFIED' },
  { code: 'sat-IN', name: 'Santali', nativeName: 'ᱥᱟᱱᱛᱟᱲᱤ', script: 'Ol Chiki', direction: 'ltr', sttSupported: true, llmSupported: false, ttsSupported: false, uiTranslationAvailable: false, mixedLanguageLabel: 'Santali-English', verificationStatus: 'DOCS_VERIFIED' },
  { code: 'mni-IN', name: 'Manipuri', nativeName: 'মৈতৈলোন্', script: 'Meitei Mayek', direction: 'ltr', sttSupported: true, llmSupported: false, ttsSupported: false, uiTranslationAvailable: false, mixedLanguageLabel: 'Manipuri-English', verificationStatus: 'DOCS_VERIFIED' },
  { code: 'brx-IN', name: 'Bodo', nativeName: 'बड़ो', script: 'Devanagari', direction: 'ltr', sttSupported: true, llmSupported: false, ttsSupported: false, uiTranslationAvailable: false, mixedLanguageLabel: 'Bodo-English', verificationStatus: 'DOCS_VERIFIED' },
  { code: 'mai-IN', name: 'Maithili', nativeName: 'मैथिली', script: 'Devanagari', direction: 'ltr', sttSupported: true, llmSupported: false, ttsSupported: false, uiTranslationAvailable: false, mixedLanguageLabel: 'Maithili-English', verificationStatus: 'DOCS_VERIFIED' },
  { code: 'doi-IN', name: 'Dogri', nativeName: 'डोगरी', script: 'Devanagari', direction: 'ltr', sttSupported: true, llmSupported: false, ttsSupported: false, uiTranslationAvailable: false, mixedLanguageLabel: 'Dogri-English', verificationStatus: 'DOCS_VERIFIED' },
];

export type LanguageFilterMode = 'all' | 'stt' | 'llm' | 'tts' | 'ui';

export function filterLanguages(
  languages: LanguageCapability[],
  mode: LanguageFilterMode
): LanguageCapability[] {
  switch (mode) {
    case 'stt':
      return languages.filter((l) => l.sttSupported);
    case 'llm':
      return languages.filter((l) => l.llmSupported);
    case 'tts':
      return languages.filter((l) => l.ttsSupported);
    case 'ui':
      return languages.filter((l) => l.uiTranslationAvailable);
    default:
      return languages;
  }
}

export function findLanguage(
  code: string | null | undefined,
  languages: LanguageCapability[] = DEFAULT_LANGUAGES
): LanguageCapability | undefined {
  if (!code) return undefined;
  const lower = code.toLowerCase();
  const normalized = lower === 'or-in' ? 'od-in' : lower;
  return languages.find((l) => l.code.toLowerCase() === normalized);
}

export function getTextDirection(code: string | null | undefined): 'ltr' | 'rtl' {
  return findLanguage(code)?.direction ?? 'ltr';
}

export function formatLanguageLabel(code: string | null | undefined): string {
  const cap = findLanguage(code);
  if (!cap) return code || 'Auto Detect';
  if (cap.code === AUTO_LANG_CODE) return 'Auto Detect';
  return cap.nativeName === cap.name ? cap.name : `${cap.nativeName} · ${cap.name}`;
}

export function getStoredLang(key: 'kriya_input_lang' | 'kriya_response_lang' | 'kriya_ui_lang', fallback: string): string {
  try {
    return localStorage.getItem(key) || fallback;
  } catch {
    return fallback;
  }
}

export function setStoredLang(key: 'kriya_input_lang' | 'kriya_response_lang' | 'kriya_ui_lang', value: string): void {
  try {
    localStorage.setItem(key, value);
  } catch {
    // ignore storage errors
  }
}
