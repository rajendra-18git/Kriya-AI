# Pan-Indian Language Capability Matrix — Kriya AI

> **Honest verification note:** No live `SARVAM_API_KEY` is configured in this local environment.
> - **Docs Verified** = confirmed against official [docs.sarvam.ai](https://docs.sarvam.ai) documentation for `saaras:v4`, `sarvam-105b`, and `bulbul:v4-flash`.
> - **Unit Tested** = verified via automated mocked tests in `PanIndianMultilingualTest.java` (routing, schema validation, independent cross-language response prompts, local briefing templates, RTL flags, and Bulbul fallback).
> - **Live Verified** = *Pending* until tested with a live `SARVAM_API_KEY` and PostgreSQL instance.

## Model Summary

| Sarvam Model | Endpoint | Official Language Scope |
| :--- | :--- | :--- |
| **`saaras:v4`** | `POST /speech-to-text` | **23 languages** + `unknown` (Auto Detect) |
| **`sarvam-105b`** | `POST /v2/chat/completions` | **10 major Indian languages + English** (native script, romanized, code-mixed) |
| **`bulbul:v4-flash`** | `POST /text-to-speech` | **11 languages** (10 Indian languages + `en-IN`; Odia uses `od-IN`) |

## Per-Language Matrix

| Code | Language | Native | Script | Dir | STT (`saaras:v4`) | LLM / Agent (`sarvam-105b`) | TTS (`bulbul:v4-flash`) | UI i18n | Status |
| :--- | :--- | :--- | :--- | :---: | :---: | :---: | :---: | :---: | :--- |
| `unknown` | Auto Detect | Auto Detect | Multi | LTR | ✅ | — | — | — | Docs + Unit Tested |
| `en-IN` | English (India) | English | Latin | LTR | ✅ | ✅ | ✅ | ✅ | Docs + Unit Tested |
| `te-IN` | Telugu | తెలుగు | Telugu | LTR | ✅ | ✅ | ✅ | ✅ | Docs + Unit Tested |
| `hi-IN` | Hindi | हिन्दी | Devanagari | LTR | ✅ | ✅ | ✅ | ✅ | Docs + Unit Tested |
| `ta-IN` | Tamil | தமிழ் | Tamil | LTR | ✅ | ✅ | ✅ | Written fallback | Docs + Unit Tested |
| `kn-IN` | Kannada | ಕನ್ನಡ | Kannada | LTR | ✅ | ✅ | ✅ | Written fallback | Docs + Unit Tested |
| `ml-IN` | Malayalam | മലയാളം | Malayalam | LTR | ✅ | ✅ | ✅ | Written fallback | Docs + Unit Tested |
| `bn-IN` | Bengali | বাংলা | Bengali | LTR | ✅ | ✅ | ✅ | Written fallback | Docs + Unit Tested |
| `mr-IN` | Marathi | मराठी | Devanagari | LTR | ✅ | ✅ | ✅ | Written fallback | Docs + Unit Tested |
| `gu-IN` | Gujarati | ગુજરાતી | Gujarati | LTR | ✅ | ✅ | ✅ | Written fallback | Docs + Unit Tested |
| `pa-IN` | Punjabi | ਪੰਜਾਬੀ | Gurmukhi | LTR | ✅ | ✅ | ✅ | Written fallback | Docs + Unit Tested |
| `od-IN` | Odia | ଓଡ଼ିଆ | Odia | LTR | ✅ | ✅ | ✅ | Written fallback | Docs + Unit Tested (`or-IN` alias normalized) |
| `as-IN` | Assamese | অসমীয়া | Bengali | LTR | ✅ | — | ❌ (fallback: `bn-IN`) | — | Docs Verified |
| `ur-IN` | Urdu | اردو | Perso-Arabic | RTL | ✅ | — | ❌ (fallback: `hi-IN`) | — | Docs + Fallback Unit Tested |
| `ne-IN` | Nepali | नेपाली | Devanagari | LTR | ✅ | — | ❌ (fallback: `hi-IN`) | — | Docs Verified |
| `kok-IN` | Konkani | कोंकणी | Devanagari | LTR | ✅ | — | ❌ (fallback: `hi-IN`) | — | Docs Verified |
| `ks-IN` | Kashmiri | کٲشُر | Perso-Arabic | RTL | ✅ | — | ❌ (fallback: `hi-IN`) | — | Docs + RTL Unit Tested |
| `sd-IN` | Sindhi | سنڌي | Perso-Arabic | RTL | ✅ | — | ❌ (fallback: `hi-IN`) | — | Docs + RTL Unit Tested |
| `sa-IN` | Sanskrit | संस्कृतम् | Devanagari | LTR | ✅ | — | ❌ (fallback: `hi-IN`) | — | Docs Verified |
| `sat-IN` | Santali | ᱥᱟᱱᱛᱟᱲᱤ | Ol Chiki | LTR | ✅ | — | ❌ (fallback: `en-IN`) | — | Docs Verified |
| `mni-IN` | Manipuri | মৈতৈলোন্ | Meitei Mayek | LTR | ✅ | — | ❌ (fallback: `bn-IN`) | — | Docs Verified |
| `brx-IN` | Bodo | बड़ो | Devanagari | LTR | ✅ | — | ❌ (fallback: `hi-IN`) | — | Docs Verified |
| `mai-IN` | Maithili | मैथिली | Devanagari | LTR | ✅ | — | ❌ (fallback: `hi-IN`) | — | Docs Verified |
| `doi-IN` | Dogri | डोगरी | Devanagari | LTR | ✅ | — | ❌ (fallback: `hi-IN`) | — | Docs Verified |

## Cross-Language Independence

Kriya AI separates three language settings:
1. **Input Language** (`unknown` Auto Detect or any Saaras code) — used for `saaras:v4` voice transcription and extraction hint.
2. **Response Language** (any `sarvam-105b` code) — controls task titles, descriptions, subtasks, clarifications, and Action Agent drafts/outputs with **zero extra translation API calls**.
3. **Interface Language** (`en-IN`, `te-IN`, `hi-IN`) — controls navigation and UI chrome.
