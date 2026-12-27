# Hackathon Readiness & Audit Report — Kriya AI

**Event:** Sarvam Year-End Hackathon 2026 · Track: **Stop Procrastinating**  
**Date:** December 27, 2026  
**Database:** Supabase PostgreSQL `17.12` (Session Pooler, SSL `sslmode=require`, Flyway `V1`–`V3`)

## 1. Real Verified Status

| Area | Status | Evidence |
| :--- | :---: | :--- |
| **Backend Unit & Integration Tests** | ✅ **51 / 51 PASS** | `.\mvnw.cmd test` (`BUILD SUCCESS`) |
| **Frontend Build & Unit Tests** | ✅ **PASS (3 / 3 Vitest)** | `tsc -b && vite build` (`2.72s`) |
| **Supabase PostgreSQL + Flyway `V1`–`V3`** | ✅ **LIVE UP** | `GET /api/health` → `{"status":"UP","database":"UP","sarvamConfigured":true}` |
| **Hibernate `ddl-auto: validate`** | ✅ **PASS** | `AgentExecution` JSONB fields fixed with `@JdbcTypeCode(SqlTypes.JSON)` |
| **Sarvam `sarvam-105b` (11 Languages)** | ✅ **11 / 11 LIVE PASS** | See [`docs/language-verification.md`](language-verification.md) |
| **Sarvam `bulbul:v4-flash` TTS (11 Languages)** | ✅ **11 / 11 LIVE PASS** | Verified live + SHA-256 caching (`cached=True` on repeat call) |
| **Action Agent Tools (All 6)** | ✅ **6 / 6 VERIFIED LIVE** | `DRAFT_EMAIL`, `DRAFT_DOCUMENT`, `BREAK_DOWN_TASK`, `SUMMARIZE_TEXT`, `CREATE_STUDY_GUIDE`, `CREATE_CALENDAR_EVENT` (`.ics`, 0 AI credits) |
| **Recorded Light-Mode H.264 Demos** | ✅ **4 Videos Ready** | [`docs/recordings/`](recordings/) (converted from AV1 → H.264 for Windows Media Player) |
| **UI Dropdown Fix** | ✅ **FIXED & VERIFIED** | `ToolDefinitionResponse` returns `name` (fixed `displayName` mismatch in `ActionAgentPage.tsx`) |
| **CORS Fix** | ✅ **FIXED & VERIFIED** | Both `5173` and `5174` allowed for local Vite dev |

## 2. Sarvam AI Integration Source Map
- **`SarvamAiClient.java`** — `backend/src/main/java/ai/taskpilot/ai/client/SarvamAiClient.java` (shared `RestClient`, `api-subscription-key` env auth, `json_object` mode, `sanitizeJsonContent()`, timeout & HTTP 401/402/429 mapping)
- **`saaras:v4` (STT):** `SpeechToTextServiceImpl.java` (`POST /speech-to-text`, `mode=codemix`, Auto Detect `unknown`)
- **`sarvam-105b` (LLM / Extraction / Action Agent):** `TaskExtractionServiceImpl.java`, `EmailDraftTool.java`, `DocumentDraftTool.java`, `TaskBreakdownTool.java`, `StudyGuideTool.java`, `SummarizationTool.java`
- **`bulbul:v4-flash` (TTS):** `BriefingServiceImpl.java` (`POST /text-to-speech`, 11 local templates, SHA-256 disk audio cache)

## 3. Security Hygiene Checklist
- `SARVAM_API_KEY`, `DB_URL`, `DB_USER`, `DB_PASSWORD`, and `JWT_SECRET` live only in gitignored `.env` (loaded via Spring Boot `spring.config.import`).
- Passwords hashed with BCrypt; JWT stateless auth; ownership checks (`findByIdAndUserId`) on all tasks, executions, and subtasks.
- Prompt injection mitigation: untrusted `<user_data>` delimiters + strict Java DTO validation + explicit `ActionToolRegistry` allow-list.
- Rate limiting (`AiRateLimiter`) + daily request/spend caps + deterministic fallback everywhere.
- No secrets printed in logs, screenshots, recordings, or docs.

## 4. Remaining Honest Limitations
- **Live `saaras:v4` audio clip test:** Browser `MediaRecorder` and backend multipart endpoint are wired and unit-tested; record a real voice note on HTTPS/localhost during the final video demo to showcase live STT.
- **Public deployment:** Not yet deployed to a public URL (free-tier option: Vercel/Netlify for React + Render/Railway/Fly.io for Spring Boot connected to existing Supabase PostgreSQL).
- **`CREATE_STUDY_GUIDE` occasional JSON variance:** Passed live earlier; consider a 1-time retry on `INVALID_AI_OUTPUT` if desired for extra robustness.
- **Uncommitted local changes:** Ready to commit cleanly once approved.

## 5. Recommended Git Commit Sequence (when ready to push)
1. `feat(agent): implement Kriya Action Agent Phases A, B, C (6 tools + overview + next-action)`
2. `feat(i18n): add pan-Indian 24-language registry and searchable selectors`
3. `fix(db): map agent_executions JSONB columns and configure Supabase PostgreSQL`
4. `fix(sarvam): use json_object mode with exact prompt shapes for 11/11 reliability`
5. `docs: add live language verification, hackathon readiness report, and H.264 demos`
