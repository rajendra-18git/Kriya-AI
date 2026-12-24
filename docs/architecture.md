# TaskPilot AI — System Architecture

## 1. Architectural Style

**Modular Monolith** with a clean React/TypeScript SPA frontend, a single Spring Boot (Java 21 bytecode target) REST API backend, and a single PostgreSQL database managed by Flyway.

No microservices, Redis, message queues, vector databases, or paid third-party AI services are used.

## 2. High-Level Architecture Diagram

```mermaid
flowchart LR
    subgraph Client["Frontend (React + TypeScript + Vite + Tailwind)"]
        UI["Dashboard / Tasks / Planner / Focus / Settings"]
        MIC["MediaRecorder (<= 30s WebM/WAV)"]
        AUDIO["HTML5 Audio Player (Briefing)"]
    end

    subgraph Backend["Backend Modular Monolith (Spring Boot, Java 21)"]
        SEC["Spring Security (JWT + Rate Limit + CORS)"]
        CTRL["REST Controllers"]
        TASK["task / subtask / dashboard"]
        SCHED["scheduler (Deterministic Java Engine)"]
        BRIEF["briefing (Hash Cache + Audio)"]
        AI["ai (Sarvam Client + DTO Validator)"]
        DB_REPO["Spring Data JPA Repositories"]
    end

    subgraph Data["PostgreSQL + Local Cache"]
        PG[("PostgreSQL (Flyway, UTC)")]
        CACHE[("Briefing Audio Cache (SHA-256 keyed)")]
    end

    subgraph Sarvam["Sarvam AI Cloud (api.sarvam.ai)"]
        STT["POST /speech-to-text\n(saaras:v4)"]
        LLM["POST /v2/chat/completions\n(sarvam-105b)"]
        TTS["POST /text-to-speech\n(bulbul:v4-flash)"]
    end

    UI -->|REST JSON + Bearer JWT| SEC
    MIC -->|Multipart Audio| SEC
    AUDIO -->|GET/POST Briefing Audio| SEC
    SEC --> CTRL
    CTRL --> TASK
    CTRL --> SCHED
    CTRL --> BRIEF
    CTRL --> AI
    TASK --> DB_REPO
    SCHED --> DB_REPO
    BRIEF --> DB_REPO
    BRIEF --> CACHE
    BRIEF --> AI
    AI -->|api-subscription-key| STT
    AI -->|api-subscription-key| LLM
    AI -->|api-subscription-key| TTS
    DB_REPO --> PG
```

## 3. Backend Feature Package Structure

```text
backend/src/main/java/ai/taskpilot/
├── config/         # OpenAPI/Swagger, CORS, WebClient/RestClient, Clock, Async/Limits
├── security/       # JWT provider, filter, SecurityFilterChain, UserPrincipal, rate limiter
├── auth/           # register, login, me
├── user/           # User entity, repository, settings service/controller
├── task/           # Task entity, repo, mapper, service, controller, bulk create
├── subtask/        # Subtask entity, repo, status toggle
├── ai/             # SarvamAiClient, STT/LLM/TTS DTOs, schema validator, AI usage logger
├── scheduler/      # Deterministic planner, break insertion, overlap check, reschedule engine
├── briefing/       # Daily summary builder (EN/TE), SHA-256 audio cache, TTS endpoint
├── dashboard/      # Real DB-aggregated today metrics & upcoming deadlines
├── exception/      # ApiException, SarvamException, GlobalExceptionHandler
└── common/         # ApiResponse<T>, PageResponse<T>, TimezoneUtils, Idempotency helpers
```

Each feature package keeps clean separation: `controller`, `service`, `repository`, `entity`, `dto`, and `mapper`.

## 4. Key Technical Decisions

1. **Java 21 Target on Local JDK 26**: Maven will be configured with `<release>21</release>` so the app builds and runs compatibly with Java 21 LTS while using the installed JDK 26.0.2 if JDK 21 isn't installed separately. We also bundle Maven Wrapper (`mvnw` / `mvnw.cmd`) because global `mvn` is not installed.
2. **Deterministic Java Scheduling**: All daily planning and rescheduling happen in pure Java inside `scheduler/`—zero LLM credits spent on scheduling. The engine respects user working hours, priorities (`HIGH`/`MEDIUM`/`LOW`), hard deadlines, preferred windows (`MORNING`/`AFTERNOON`/`EVENING`), existing confirmed blocks, configurable breaks, and prevents overlapping blocks.
3. **Strict AI Untrusted-Data Boundary**: `sarvam-105b` uses `response_format.type = "json_schema"` (strict JSON mode), and the backend still re-parses and validates every field with Jakarta Bean Validation and semantic checks (e.g., reject invented deadlines, enforce positive duration bounds, validate enum values).
4. **Timezone Discipline**: PostgreSQL stores exact timestamps as `TIMESTAMPTZ` in UTC. Relative dates ("repu", "tomorrow", "evening") are resolved server-side using the user's configured IANA timezone (default `Asia/Kolkata`).
5. **Credit-Safe Briefing Audio Caching**: Briefing text is hashed (`SHA-256` of `userId + date + language + scheduleVersion + speaker`). Identical briefings reuse cached WAV bytes instead of calling `bulbul:v4-flash` again.
6. **Manual Fallback**: If `SARVAM_API_KEY` is missing, exhausted, rate-limited, or Sarvam is down, manual task creation, editing, deterministic scheduling, progress tracking, and Focus Mode all continue to work normally.
7. **Zero-Docker Local Support**: `docker-compose.yml` is provided for convenience, and local PostgreSQL connection parameters are entirely configurable via `.env`.
