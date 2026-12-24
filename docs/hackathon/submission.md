# TaskPilot AI — Hackathon Submission Content

**Hackathon:** Sarvam Year-End Hackathon 2026 (Dec 25–30, 2026)  
**Track:** Stop Procrastinating (Resolution 05)  
**Project Name:** TaskPilot AI  
**Tagline:** Speak your tasks. Plan your day. Get things done.

*(Note: Official final submission portal links and exact video duration limits are announced via the Sarvam AI Hackathon Discord. This draft has NOT been submitted.)*

## Short Description
TaskPilot AI turns unstructured Telugu, English, and mixed Telugu-English (Tenglish) speech or text into structured tasks, builds realistic non-overlapping daily schedules in pure Java, and fights procrastination with a focused action workspace and cached Telugu/English voice briefings.

## Detailed Description
Most people procrastinate not because they lack ambition, but because their thoughts are scattered across languages, priorities feel ambiguous, and staring at a long to-do list creates friction. TaskPilot AI removes that friction end-to-end:

1. **Multilingual Voice-First Capture (`saaras:v4`)** — Speak naturally in Telugu, English, or Tenglish (≤ 30s). Review and edit the transcript before anything is extracted.
2. **Structured Extraction (`sarvam-105b`)** — One strict JSON-schema LLM call converts the message into multiple actionable tasks with editable durations, priorities, preferred time windows, and subtasks — without inventing deadlines.
3. **Deterministic Daily Planning (Zero AI Cost)** — A pure Java scheduling engine places tasks around your working hours, breaks, deadlines, and existing blocks, explaining any task that cannot fit.
4. **User-Approved Smart Rescheduling** — Elapsed unfinished blocks trigger proposals with deadline conflict warnings and Accept / Edit / Reject controls. Schedules never change silently.
5. **Anti-Procrastination Focus Mode** — Shows the single recommended task, its first incomplete subtask, a Quick Start 10-minute option, and a persisted timestamp-based timer that never auto-completes unfinished tasks.
6. **Cached Voice Briefings (`bulbul:v4-flash`)** — Local EN/TE schedule summaries converted to audio only on demand and cached by SHA-256 hash to protect free credits.

## Problem Statement
Students and busy developers across India think and speak in code-mixed languages (like Tenglish). Traditional productivity apps force rigid English form entry, lack capacity-aware planning, and leave users stuck reorganizing instead of starting.

## Target Audience
- College students and exam aspirants managing study + project work
- Software developers juggling coding, debugging, and learning
- Multilingual Indian users who prefer speaking naturally in Telugu, English, or Tenglish

## Track Alignment — Stop Procrastinating (Resolution 05)
TaskPilot AI directly tackles procrastination at all three failure points:
1. **Starting friction:** Speak a messy thought in 5 seconds instead of filling out 6 form fields.
2. **Decision fatigue:** Deterministic daily planning + a recommended next task with its first small subtask.
3. **Slipping schedules:** Explicit rescheduling suggestions when blocks elapse, with zero guilt-inducing gamification.

## Sarvam AI Usage
- **Speech-to-Text:** `saaras:v4` (`POST /speech-to-text`, `mode=codemix`, auto language detection)
- **Language Understanding:** `sarvam-105b` (`POST /v2/chat/completions`, strict `json_schema` mode)
- **Text-to-Speech:** `bulbul:v4-flash` (`POST /text-to-speech`, `en-IN` / `te-IN`, cached on disk)

## Technical Architecture
- **Frontend:** React 19, TypeScript, Vite 6, Tailwind CSS v4, Lucide React
- **Backend:** Java 21 target, Spring Boot 3.5.16, Spring Security (JWT + BCrypt), Spring Data JPA, Spring `RestClient`, Swagger/OpenAPI
- **Database:** PostgreSQL 16 with Flyway migrations (`V1` + `V2`), UTC timestamps
- **Deployment:** Multi-stage Dockerfiles + Nginx + Docker Compose (free-tier guide included)

## Innovation & Differentiators
- **Voice-first code-mixed capture** designed around natural Indian speech patterns (Tenglish/Telugu/English)
- **Hybrid AI + Deterministic architecture** — Sarvam handles language understanding; Java handles scheduling/rescheduling at zero AI cost
- **Trustworthy previews & consent** — never invents deadlines, never auto-saves extracted tasks, never silently alters schedules, never auto-completes unfinished tasks
- **Built-in budget protection** — rate limiting, daily request cap, estimated spend cap, SHA-256 briefing cache, and full manual/written fallbacks

## Links (Placeholders — Fill Before Submitting)
- **Demo Video:** `<ADD_VIDEO_LINK>`
- **GitHub Repository:** `<ADD_PUBLIC_GITHUB_REPO_URL>`
- **Live Application:** `<ADD_DEPLOYED_URL_OR_LOCAL_DEMO_NOTE>`

## Actual Limitations & Future Scope
- **Current Limitations:** Live PostgreSQL & `SARVAM_API_KEY` verification and screenshots require local/cloud environment configuration. Single-node in-memory rate limiting is suitable for hackathon scale.
- **Future Scope:** Google Calendar two-way sync, additional Indian languages (Hindi, Tamil, Kannada, Malayalam), recurring task templates, and distributed rate limiting.
