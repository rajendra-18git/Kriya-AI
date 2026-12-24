# Kriya AI (క్రియ)

> **Turn intentions into actions.** · *Speak. Plan. Focus. Achieve.*

Built for the **Sarvam Year-End Hackathon 2026** (Dec 25–30, 2026) · Track: **Stop Procrastinating (Resolution 05)**.

Kriya AI is a multilingual, voice-first productivity assistant powered by Sarvam AI. It transforms unstructured Telugu, English and mixed-language thoughts into actionable tasks, realistic daily schedules and focused work sessions, helping users overcome procrastination.

## Problem Statement
Students and developers across India often think and speak in mixed languages like Telugu-English (Tenglish). Traditional productivity apps require rigid English form entry, ignore realistic daily capacity, and leave users stuck reorganizing tasks instead of starting them.

## Solution
Kriya AI is a multilingual productivity assistant that:
1. Captures voice or text naturally in **Telugu, English, or mixed Tenglish**.
2. Transcribes speech via **Sarvam `saaras:v4` (`mode=codemix`)** with an editable transcript review step.
3. Extracts multiple structured tasks in one **Sarvam `sarvam-105b`** strict JSON-schema call — without inventing deadlines.
4. Generates realistic, conflict-free daily schedules using a **deterministic Java engine** (zero AI cost).
5. Suggests consent-based **smart rescheduling** when planned slots elapse.
6. Reduces starting friction with an **anti-procrastination Focus Mode** (first incomplete subtask + persisted countdown timer that never auto-completes unfinished tasks).
7. Delivers on-demand **English & Telugu daily voice briefings** via **Sarvam `bulbul:v4-flash`**, cached on disk by SHA-256 hash.

## Key Features
- **Multilingual AI Task Capture** (`MediaRecorder` ≤ 30s, auto-stop, playback preview, discard/re-record, editable transcript & extracted preview cards)
- **Task & Subtask Management** (`Today`, `Upcoming`, `Completed`, `Overdue`, `Unscheduled`, search, filters, sorting, bulk creation, dynamic deadline-based overdue logic)
- **Deterministic Daily Planner** (working hours, breaks, priorities, deadlines, preferred windows, no overlaps, unscheduled explanations, user confirmation required)
- **Smart Rescheduling** (elapsed unfinished blocks, deadline conflict warnings, next-day fallback, `Accept` / `Edit` / `Reject`)
- **Focus Mode** (recommended next task, first incomplete subtask, Quick Start 10m, accurate tab-independent timer persisted in DB)
- **Daily Voice Briefing** (local EN/TE templates, cached audio, written fallback when TTS is unavailable)
- **Security & Budget Guardrails** (JWT + BCrypt, user-level data isolation, RPM/daily/INR spend limits, manual fallback everywhere)
- **Light & Dark Modes**, responsive desktop/tablet/mobile layout, EN/TE interface translations

## Sarvam AI Integration

| Capability | Model | Endpoint | Notes |
| :--- | :--- | :--- | :--- |
| Speech-to-Text | `saaras:v4` | `POST /speech-to-text` | `multipart/form-data`, `mode=codemix`, auto language detect, ≤ 30s |
| Task Extraction | `sarvam-105b` | `POST /v2/chat/completions` | Strict `json_schema` mode, single call extracts multiple tasks |
| Text-to-Speech | `bulbul:v4-flash` | `POST /text-to-speech` | `en-IN` / `te-IN`, base64 WAV cached by SHA-256 hash |

All Sarvam requests run **exclusively on the Spring Boot backend** using `api-subscription-key: ${SARVAM_API_KEY}`.

## Tech Stack
- **Frontend:** React 19, TypeScript, Vite 6, Tailwind CSS v4, Lucide React, React Router, Vitest
- **Backend:** Java 21 target, Spring Boot 3.5.16, Spring Security (JWT + BCrypt), Spring Data JPA, Spring `RestClient`, Bean Validation, Swagger/OpenAPI, Maven Wrapper
- **Database:** PostgreSQL 16 + Flyway (`V1__init_schema.sql`, `V2__phase4_features.sql`), UTC `TIMESTAMPTZ`
- **Deployment:** Multi-stage Dockerfiles, Nginx, Docker Compose

## System Architecture

```mermaid
flowchart LR
    UI["React + TS + Vite\n(MediaRecorder + Audio Player)"] -->|REST + JWT| API["Spring Boot 3.5 Modular Monolith\n(Security, Tasks, Planner, Focus, Briefing)"]
    API --> PG[("PostgreSQL 16\n(Flyway, UTC)")]
    API --> CACHE[("SHA-256 Briefing\nAudio Cache")]
    API -->|api-subscription-key| STT["Sarvam saaras:v4\n/speech-to-text"]
    API -->|api-subscription-key| LLM["Sarvam sarvam-105b\n/v2/chat/completions"]
    API -->|api-subscription-key| TTS["Sarvam bulbul:v4-flash\n/text-to-speech"]
```

## User Workflow

```mermaid
flowchart LR
    A["Speak or Type\n(TE / EN / Tenglish)"] --> B["Review Transcript\n(saaras:v4)"]
    B --> C["Edit Task Preview\n(sarvam-105b)"]
    C --> D["Save via Bulk API"]
    D --> E["Generate & Confirm Plan\n(Java Engine)"]
    E --> F["Focus Mode & Progress\n(Persisted Timer)"]
    F --> G["Smart Reschedule /\nCached Voice Briefing"]
```

## Local Setup

### 1. Environment Variables
```powershell
Copy-Item .env.example .env
```
Configure `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD`, `JWT_SECRET`, and `SARVAM_API_KEY` (never commit `.env`).

### 2. Run with Docker Compose
```powershell
docker compose up --build
```
Frontend: `http://localhost` · API: `http://localhost:8080/api` · Swagger: `http://localhost:8080/swagger-ui.html` · Health: `http://localhost:8080/api/health`

### 3. Run Locally Without Docker
**Backend (requires PostgreSQL 16+):**
```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-26.0.2'
cd backend
.\mvnw.cmd spring-boot:run
```

**Frontend:**
```powershell
cd frontend
npm.cmd install
npm.cmd run dev
```
Open `http://localhost:5173`.

## Running Tests
```powershell
# Backend (JUnit 5 + Mockito + Spring Boot MockMvc)
cd backend
.\mvnw.cmd test

# Frontend (TypeScript + Vite build + Vitest)
cd frontend
npm.cmd run build
npm.cmd test
```

Latest verified results: **Backend 22/22 passed**, **Frontend 3/3 passed**, **Vite build passed in 1.47s** (see [docs/test-report.md](docs/test-report.md)).

## Screenshots
Screenshot folder ready at `docs/screenshots/` — live captures will be added after connecting local PostgreSQL and `SARVAM_API_KEY`.

## Known Limitations
- Live PostgreSQL execution, real Sarvam API smoke tests, and screenshots require configuring PostgreSQL and `SARVAM_API_KEY` on the host machine.
- In-memory sliding-window AI rate limiter is designed for single-node hackathon deployment.

## Future Roadmap
- Google Calendar two-way sync
- Additional Indian languages (Hindi, Tamil, Kannada, Malayalam)
- Recurring task templates & distributed rate limiting

## Documentation
- [System Architecture](docs/architecture.md)
- [Database Schema & ER Diagram](docs/database-schema.md)
- [REST API Contracts](docs/api-contracts.md)
- [Sarvam AI Integration & Budget](docs/sarvam-integration.md)
- [Deployment Guide](docs/deployment.md)
- [QA & Test Report](docs/test-report.md)
- Hackathon Folder: [Submission](docs/hackathon/submission.md) · [Demo Script](docs/hackathon/demo-script.md) · [Pitch Outline](docs/hackathon/pitch-outline.md) · [Final Checklist](docs/hackathon/final-checklist.md)
