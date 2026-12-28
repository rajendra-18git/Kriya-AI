# Kriya AI (క్రియ)

> **Turn intentions into actions.** · *Speak. Plan. Focus. Achieve.*

Built for the **Sarvam Year-End Hackathon 2026** · Track: **Stop Procrastinating**

**Live App:** [https://kriya-ai-hazel.vercel.app](https://kriya-ai-hazel.vercel.app) · **API Health:** [kriya-ai.onrender.com/api/health](https://kriya-ai.onrender.com/api/health) · **Swagger:** [kriya-ai.onrender.com/swagger-ui.html](https://kriya-ai.onrender.com/swagger-ui.html)  
**Demo Login:** `kriya-light-demo26@example.com` / `DemoUser!2026` *(or create a new account)*

**Kriya AI** is a pan-Indian, multilingual personal execution agent powered by **Sarvam AI** (`saaras:v4`, `sarvam-105b`, `bulbul:v4-flash`), **Spring Boot**, **React + TypeScript**, and **Supabase PostgreSQL**. It doesn't just organize your tasks — it helps you actually get them done.

## Problem & Track Relevance
Students and developers across India think and speak naturally in mixed languages (Tenglish, Hinglish, Tanglish, Kanglish, etc.), yet traditional productivity tools force rigid English form entry and leave users stuck reorganizing tasks instead of starting them. Kriya AI turns unstructured multilingual thoughts into:
1. Structured, actionable tasks (without inventing deadlines).
2. Ready-to-review AI deliverables via **6 Action Agent tools** (emails, reports, study guides + quizzes, summaries, task breakdowns, `.ics` calendar exports).
3. Realistic, conflict-free daily schedules using a **deterministic Java engine** (0 AI credits).
4. Distraction-free **Focus Mode** with a persisted countdown timer and first actionable subtask.
5. Spoken daily briefings in **11 Indian languages + English** cached by SHA-256 hash.

## Live Verification Highlights (December 27, 2026)
- **`sarvam-105b` Task Extraction:** **11 / 11 languages verified LIVE** (`en-IN`, `te-IN`, `hi-IN`, `ta-IN`, `kn-IN`, `ml-IN`, `bn-IN`, `mr-IN`, `gu-IN`, `pa-IN`, `od-IN`)
- **`bulbul:v4-flash` TTS Daily Briefings:** **11 / 11 languages verified LIVE** with SHA-256 audio caching
- **Action Agent Tools:** **6 / 6 tools verified LIVE** against Supabase PostgreSQL `17.12` JSONB columns
- **Automated Tests:** **51 / 51 backend Maven tests PASS** · **3 / 3 frontend Vitest tests PASS** · clean Vite production build
- See full proof in [`docs/language-verification.md`](docs/language-verification.md), [`docs/hackathon-readiness.md`](docs/hackathon-readiness.md), and [`SHIP_READINESS.md`](SHIP_READINESS.md).

## Demo Recordings (H.264 MP4)
- **[`docs/recordings/05-live-production-demo.mp4`](docs/recordings/05-live-production-demo.mp4) — Complete live production walkthrough** (Landing, 24 languages, Sign In, live Sarvam 105B Tenglish extraction, Bulbul TTS briefing, Daily Planner, Action Agent `.ics`, Focus Mode)
- [`docs/recordings/01-landing-languages-login.mp4`](docs/recordings/01-landing-languages-login.mp4) — Landing page, 24-language selector & Sign In
- [`docs/recordings/02-register-planner-agent-briefing.mp4`](docs/recordings/02-register-planner-agent-briefing.mp4) — Registration, Daily Planner, Action Agent `.ics` & live Bulbul TTS
- [`docs/recordings/03-light-mode-full-walkthrough.mp4`](docs/recordings/03-light-mode-full-walkthrough.mp4) — Full Light Mode walkthrough
- [`docs/recordings/04-light-mode-action-agent-fixed.mp4`](docs/recordings/04-light-mode-action-agent-fixed.mp4) — Light Mode Action Agent with all 6 visible tools

## System Architecture

```mermaid
flowchart LR
    U[User Browser / Mobile] --> FE[React + TypeScript + Vite]
    FE -->|REST + JWT| BE[Spring Boot 3.5.16 Modular Monolith]
    BE --> DB[(Supabase PostgreSQL 17.12 + Flyway V1-V3)]
    BE -->|api-subscription-key| STT[Sarvam saaras:v4 STT]
    BE -->|api-subscription-key| LLM[Sarvam sarvam-105b LLM]
    BE -->|api-subscription-key| TTS[Sarvam bulbul:v4-flash TTS]
    BE --> DET[Deterministic Java Scheduler + .ics Generator]
```

## Kriya Action Agent Workflow

```mermaid
flowchart TD
    IN[Voice or Text in Any Supported Language] --> STT[Saaras v4 Auto-Detect / Explicit]
    STT --> EXT[Sarvam 105B Extraction + Classification]
    EXT --> PREV[Editable Task Preview]
    PREV -->|Human Task| PLAN[Deterministic Daily Planner -> Focus Mode]
    PREV -->|AI / Hybrid Task| ORCH[ActionOrchestratorService]
    ORCH --> REG[Allow-listed ActionToolRegistry]
    REG --> T1[DRAFT_EMAIL]
    REG --> T2[DRAFT_DOCUMENT]
    REG --> T3[BREAK_DOWN_TASK]
    REG --> T4[CREATE_STUDY_GUIDE + Quiz]
    REG --> T5[SUMMARIZE_TEXT]
    REG --> T6[CREATE_CALENDAR_EVENT .ics]
    T1 & T2 & T3 & T4 & T5 & T6 --> APP[User Review & Approval -> Supabase JSONB]
```

## Sarvam AI Integration Source Map

| Capability | Model | Endpoint | Source File |
| :--- | :--- | :--- | :--- |
| Speech-to-Text | `saaras:v4` | `POST /speech-to-text` | `backend/src/main/java/ai/taskpilot/ai/service/SpeechToTextServiceImpl.java` |
| Task Extraction & Classification | `sarvam-105b` | `POST /v2/chat/completions` | `backend/src/main/java/ai/taskpilot/ai/service/TaskExtractionServiceImpl.java` |
| Action Agent Tools | `sarvam-105b` | `POST /v2/chat/completions` | `backend/src/main/java/ai/taskpilot/agent/tool/*.java` |
| Text-to-Speech Briefings | `bulbul:v4-flash` | `POST /text-to-speech` | `backend/src/main/java/ai/taskpilot/briefing/service/BriefingServiceImpl.java` |
| Shared Client | — | `api-subscription-key` env auth | `backend/src/main/java/ai/taskpilot/ai/client/SarvamAiClient.java` |

## Verified Pan-Indian Language Support

| Code | Language | `saaras:v4` STT | `sarvam-105b` Live | `bulbul:v4-flash` Live | UI i18n |
| :--- | :--- | :---: | :---: | :---: | :---: |
| `en-IN` | English (India) | Docs | ✅ PASS | ✅ PASS | ✅ |
| `te-IN` | Telugu (Tenglish) | Docs | ✅ PASS | ✅ PASS | ✅ |
| `hi-IN` | Hindi (Hinglish) | Docs | ✅ PASS | ✅ PASS | ✅ |
| `ta-IN` | Tamil (Tanglish) | Docs | ✅ PASS | ✅ PASS | — |
| `kn-IN` | Kannada (Kanglish) | Docs | ✅ PASS | ✅ PASS | — |
| `ml-IN` | Malayalam (Manglish) | Docs | ✅ PASS | ✅ PASS | — |
| `bn-IN` | Bengali (Benglish) | Docs | ✅ PASS | ✅ PASS | — |
| `mr-IN` | Marathi | Docs | ✅ PASS | ✅ PASS | — |
| `gu-IN` | Gujarati | Docs | ✅ PASS | ✅ PASS | — |
| `pa-IN` | Punjabi | Docs | ✅ PASS | ✅ PASS | — |
| `od-IN` | Odia | Docs | ✅ PASS | ✅ PASS | — |

12 additional `saaras:v4` languages (`as-IN`, `ur-IN`, `ne-IN`, `kok-IN`, `ks-IN`, `sd-IN`, `sa-IN`, `sat-IN`, `mni-IN`, `brx-IN`, `mai-IN`, `doi-IN`) are registered in `LanguageRegistry.java` with graceful written fallback when Bulbul TTS is unavailable.

## Quick Start (Local with Supabase PostgreSQL)

1. Copy `.env.example` → `.env` and fill in your **Supabase Session Pooler** (`DB_URL`, `DB_USER`, `DB_PASSWORD`, `sslmode=require`), `SARVAM_API_KEY`, and `JWT_SECRET`. *(Never commit `.env`.)*
2. **Start Backend** (auto-loads `.env` via Spring Boot `spring.config.import` and applies Flyway `V1`–`V3`):
   ```powershell
   cd backend
   .\mvnw.cmd spring-boot:run
   ```
   Verify: `http://localhost:8080/api/health` and Swagger UI at `http://localhost:8080/swagger-ui.html`.
3. **Start Frontend:**
   ```powershell
   cd frontend
   npm install
   npm run dev
   ```
4. **Run Tests:**
   ```powershell
   cd backend && .\mvnw.cmd test
   cd frontend && npm test
   ```

## Security & Cost Protection
- Backend-only `SARVAM_API_KEY` (never exposed to browser, logs, or Git).
- BCrypt password hashing + stateless JWT + strict per-user ownership checks (`findByIdAndUserId`).
- Allow-listed `ActionToolRegistry` (no arbitrary code, shell, or SQL execution).
- Rate limiting (`AiRateLimiter`), daily request/spend caps, SHA-256 TTS caching, and deterministic Java scheduling/calendar export.

## Known Limitations
- Live `saaras:v4` audio clip verification was not part of the automated CLI suite (browser `MediaRecorder` + multipart endpoint are wired and unit-tested).
- Render free tier can cold-start if idle; mitigated via `.github/workflows/keep-alive.yml` (pings `/api/health` every 10 minutes) and silent frontend warm-up.
