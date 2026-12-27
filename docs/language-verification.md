# Live Multilingual Verification Report — Kriya AI

**Date:** December 27, 2026  
**Backend:** Spring Boot `3.5.16` · Supabase PostgreSQL `17.12`  
**Models tested LIVE (no mocks):** `sarvam-105b` (`json_object` mode) & `bulbul:v4-flash`  
**Total live test spend:** `~₹1.42 INR` (locally estimated from recorded API calls)

> **Honest note:** Live `saaras:v4` microphone STT was **not** run with recorded audio clips in this automated CLI suite (unit-tested + browser `MediaRecorder` wired). Every row below reflects real HTTP 200 responses from Sarvam's production APIs.

## 1. All 11 Core Languages — Live Verification Table

| # | Code | Language | Live Sample Input | `sarvam-105b` Extract | Detected Code | Extracted Title | `bulbul:v4-flash` TTS |
| :-: | :--- | :--- | :--- | :---: | :---: | :--- | :---: |
| 1 | `en-IN` | **English (India)** | `"Tomorrow morning practice Java for 45 minutes"` | ✅ PASS | `en-IN` | `Practice Java` | ✅ PASS |
| 2 | `te-IN` | **Telugu (Tenglish)** | `"Repu morning Java practice cheyali"` | ✅ PASS | `te-IN` | `Java Practice` | ✅ PASS |
| 3 | `hi-IN` | **Hindi (Hinglish)** | `"Kal subah DBMS revise karna hai"` | ✅ PASS | `hi-IN` | `Revise DBMS` | ✅ PASS |
| 4 | `ta-IN` | **Tamil (Tanglish)** | `"Naalai kaalai Java practice pannanum"` | ✅ PASS | `ta-IN` | `Java Practice` | ✅ PASS |
| 5 | `kn-IN` | **Kannada (Kanglish)** | `"Naale beligge DBMS notes oduve"` | ✅ PASS | `kn-IN` | `Study DBMS Notes` | ✅ PASS |
| 6 | `ml-IN` | **Malayalam (Manglish)** | `"Naale ravile project report prepare cheyyanam"` | ✅ PASS | `ml-IN` | `Prepare Project Report` | ✅ PASS |
| 7 | `bn-IN` | **Bengali (Benglish)** | `"Kaal shokale DBMS practice korte hobe"` | ✅ PASS | `bn-IN` | `DBMS Practice Session` | ✅ PASS |
| 8 | `mr-IN` | **Marathi** | `"Udya sakali assignment complete karayche aahe"` | ✅ PASS | `mr-IN` | `Assignment Completion` | ✅ PASS |
| 9 | `gu-IN` | **Gujarati** | `"Aavtikale savare presentation draft karvanu che"` | ✅ PASS | `gu-IN` | `Draft Presentation` | ✅ PASS |
| 10 | `pa-IN` | **Punjabi** | `"Kal savere Java revise karna hai"` | ✅ PASS | `hi-IN`* | `Java Revision` | ✅ PASS |
| 11 | `od-IN` | **Odia (Native script)** | `"କାଲି ସକାଳେ Java ଅଭ୍ୟାସ କରିବାକୁ ହେବ"` | ✅ PASS | `or-IN`* | `Practice Java` | ✅ PASS |

*\*Notes:*
- Romanized Punjabi (`"Kal savere Java revise karna hai"`) shares vocabulary with Hinglish, so `sarvam-105b` labeled `detectedLanguage` as `hi-IN` while still extracting the exact task cleanly.
- `sarvam-105b` returned ISO code `or-IN` for Odia; Kriya AI's `LanguageRegistry` normalizes `or-IN` → `od-IN` automatically for Bulbul TTS.

## 2. Live Result Summary
- **`sarvam-105b` Task Extraction:** **11 / 11 PASSED (100%)** after switching from `json_schema` strict mode to `json_object` mode with explicit JSON shape examples and strict Java DTO validation.
- **`bulbul:v4-flash` Text-to-Speech Daily Briefings:** **11 / 11 PASSED (100%)**, with SHA-256 disk caching verified (`cached=True` on repeat call).
- **Additional 12 Saaras STT languages** (`as-IN`, `ur-IN`, `ne-IN`, `kok-IN`, `ks-IN`, `sd-IN`, `sa-IN`, `sat-IN`, `mni-IN`, `brx-IN`, `mai-IN`, `doi-IN`): registered in `LanguageRegistry.java` with honest `ttsSupported=false` fallback to written briefing + spoken alternative.
