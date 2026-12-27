# Live End-to-End Integration Test Report — Kriya AI

**Date:** December 25, 2026  
**Environment:** Local Windows · Spring Boot `3.5.16` (`localhost:8080`) · Vite React (`localhost:5174`) · **Supabase PostgreSQL `17.12`** (Session Pooler, SSL `require`) · **Live Sarvam AI APIs**

> No secrets, tokens, or database passwords were logged or stored in this report.

## 1. Backend & Supabase PostgreSQL
- `GET /api/health` → **HTTP 200** `{"status":"UP","database":"UP","sarvamConfigured":true}`
- `GET /v3/api-docs` → **HTTP 200** (`Kriya AI API` OpenAPI spec served)
- `GET /api/languages` → **HTTP 200** (`24` entries: 23 Saaras languages + `unknown` Auto Detect)
- **Flyway migrations `V1`–`V3`:** Applied cleanly; Hibernate `ddl-auto: validate` **PASSED** after updating `AgentExecution` JSONB fields with `@JdbcTypeCode(SqlTypes.JSON)`.
- **Persistence verified:**
  - User registration (`POST /api/auth/register`) → **HTTP 201**
  - Bulk task + subtask creation (`POST /api/tasks/bulk`) → **HTTP 201** (`2` tasks persisted)
  - Daily planner generate & confirm (`POST /api/planner/generate`, `/confirm`) → **HTTP 200** (`2` schedule blocks persisted)
  - Agent executions JSONB storage (`agent_executions`) → **HTTP 201** (`CREATE_CALENDAR_EVENT`, `CREATE_STUDY_GUIDE`)
  - Agent overview & deterministic next-action (`GET /api/agent/overview`, `/next-action`) → **HTTP 200** (`awaitingApproval: 2`, `REVIEW_RESULT`)

## 2. Real Sarvam AI Integrations
- **`sarvam-105b` Task Extraction (Tenglish → `en-IN`):** **PASS (HTTP 200)**
  - Input: `"Repu morning Java practice cheyali, professor ki leave email draft cheyali, DBMS normalization explain cheyali."`
  - Output: `detectedLanguage=te-IN`, extracted **3 distinct tasks**, resolved `"Repu"` → `2026-12-26`, kept `deadline=None`, classified `Java practice` as `HUMAN_ONLY/NONE` and `Draft leave email to professor` as `AI_EXECUTABLE/DRAFT_EMAIL`.
- **`sarvam-105b` Study Guide Agent (`CREATE_STUDY_GUIDE`):** **PASS (HTTP 201, `AWAITING_APPROVAL`)**
- **`bulbul:v4-flash` Daily Voice Briefing (`en-IN`):** **PASS (HTTP 200)**
  - Call #1: `audioAvailable=True, cached=False, model=bulbul:v4-flash`
  - Call #2: `cached=True` (0 repeated TTS credits)
- **`sarvam-105b` Email Draft Agent (`DRAFT_EMAIL`):** **Needs re-test after fix**
  - Root cause found in live logs: `Sarvam AI response was truncated at max_tokens=2000`.
  - Fixes applied: added `sanitizeJsonContent()` in `SarvamAiClient.java` and raised `app.sarvam.max-tokens` to **`4096`** in `application.yml`.
- **Estimated Sarvam Spend (recorded locally):** **`₹0.466905`** (4 extraction calls, 1 TTS call; `costIsEstimate: true`).

## 3. Live Multilingual Extraction Results
| Language | Sample Input | HTTP | Detected | Result |
| :--- | :--- | :---: | :---: | :--- |
| **Telugu-English** | `"Repu morning Java practice cheyali..."` | `200` | `te-IN` | 3 tasks extracted & classified |
| **Hindi (Hinglish)** | `"Kal subah DSA revise karna hai"` | `200` | `hi-IN` | `['DSA Revision']` (run 1); empty title on run 2 |
| **Tamil (Tanglish)** | `"Naalai kaalai Java practice pannanum"` | `200` | `te-IN`* | `['Java Practice']` |
| **Kannada (Kanglish)** | `"Naale beligge DBMS notes oduve"` | `200` | `kn-IN` | Valid JSON, empty tasks array |
| **English** | `"Tomorrow evening review system design notes"` | `200` | `unknown` | Valid JSON, empty tasks array |

*\*Short Romanized Tamil sentences can occasionally be misclassified as `te-IN` in auto-detect mode; specifying `inputLanguage=ta-IN` avoids ambiguity.*

## 4. Browser UI Verification (`http://localhost:5174`)
- **`/login` Desktop (1440×900):** **PASS** — 0 console errors, 61 requests HTTP 200/304, Show/Hide password toggle verified.
- **`/login` Mobile (390×844):** **PASS** — compact stacked layout, no visual clipping.
- **`/welcome` Header Language Selector:** **PASS** — 0 console errors, 62 requests HTTP 200/304, all **24 languages** rendered with `STT`/`AI`/`TTS`/`RTL` capability badges.
- Minor polish note: the `Auto Detect` pill in `/welcome` header uses a dark background against the light header (still legible), and two inputs lacked explicit `id`/`name` attributes.

## 5. Known Remaining Items
- **`saaras:v4` live microphone STT:** Not tested with a real audio clip in this automated run (requires uploading/recording actual speech).
- **Restart backend to pick up `max-tokens: 4096`** before re-testing `DRAFT_EMAIL`.
- **Vite port note:** Started on `5174` because `5173` was already bound.
- **No GitHub push performed** (awaiting user approval).
