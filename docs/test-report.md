# TaskPilot AI — Quality Assurance & Test Report

**Audit Date:** December 24, 2026  
**Automated Build Status:** Backend `BUILD SUCCESS` (22/22 passed) · Frontend `tsc -b && vite build` passed (`1.47s`) · Vitest `3/3 passed`

## 1. Feature Verification Matrix

| Feature | Automated Test Status | Live Integration Status | Classification |
| :--- | :--- | :--- | :--- |
| Auth (Register / Login / JWT / `/me`) | Tested (`TaskPilotIntegrationTest`) | Pending PostgreSQL | Working (automated) |
| Task & Subtask CRUD + Bulk Save + Views | Tested (`TaskPilotIntegrationTest`) | Pending PostgreSQL | Working (automated) |
| Dynamic Overdue Calculation | Tested (`TaskPilotIntegrationTest`) | Pending PostgreSQL | Working (automated) |
| Cross-User Data Isolation | Tested (`TaskPilotIntegrationTest`, `Phase4IntegrationTest`) | Pending PostgreSQL | Working (automated) |
| Sarvam Task Extraction (`sarvam-105b`) | Tested with mock (`TaskExtractionServiceImplTest`: 8/8) | Pending `SARVAM_API_KEY` | Partially Verified |
| Voice Recording (`MediaRecorder` ≤ 30s) | Built & rendered (`App.test.tsx`) | Pending browser mic + HTTPS/localhost live run | Partially Verified |
| Sarvam Speech-to-Text (`saaras:v4`) | Tested with mock (`Phase4IntegrationTest`) | Pending `SARVAM_API_KEY` | Partially Verified |
| Deterministic Daily Planner Engine | Tested (`SchedulingEngineTest`: 5/5 + integration) | Pending PostgreSQL | Working (automated) |
| Smart Rescheduling (`ACCEPT`/`EDIT`/`REJECT`) | Tested (`Phase4IntegrationTest`) | Pending PostgreSQL | Working (automated) |
| Anti-Procrastination Focus Mode | Tested (`Phase4IntegrationTest`) | Pending live browser session | Working (automated) |
| Real Progress Tracking & Dashboard | Tested (`PlannerAndDashboardIntegrationTest`) | Pending PostgreSQL | Working (automated) |
| Daily Voice Briefing (`bulbul:v4-flash` + Cache) | Tested with mock + cache hit + fallback (`Phase4IntegrationTest`) | Pending `SARVAM_API_KEY` | Partially Verified |
| Light / Dark Modes & EN/TE i18n | Built & unit-tested (`App.test.tsx`) | Pending visual browser capture | Working (automated) |
| Screenshots in `docs/screenshots/` | Not captured yet (no live DB/API key on host) | Pending live run | Not Implemented |

## 2. Actual Automated Test Results

### Backend (`backend/mvnw.cmd test` — JDK 26.0.2, target release 21)
- `TaskExtractionServiceImplTest`: **8 / 8 passed**
- `SchedulingEngineTest`: **5 / 5 passed**
- `TaskPilotIntegrationTest`: **4 / 4 passed**
- `PlannerAndDashboardIntegrationTest`: **1 / 1 passed**
- `Phase4IntegrationTest`: **4 / 4 passed**
- **Total:** `22 passed, 0 failed, 0 errors, 0 skipped`

### Frontend (`frontend/npm.cmd run build` & `npm.cmd test`)
- Production build (`tsc -b && vite build`): **Passed in 1.47s**
- Vitest (`src/test/App.test.tsx`): **3 / 3 passed**

### Actual Bundle Sizes (Measured from `vite build`)
| Chunk | Raw Size | Gzip Size |
| :--- | ---: | ---: |
| `dist/assets/index-*.js` | 336.97 kB | 100.95 kB |
| `dist/assets/index-*.css` | 38.68 kB | 7.04 kB |
| `dist/assets/TasksPage-*.js` (lazy) | 13.16 kB | 3.60 kB |
| `dist/assets/PlannerPage-*.js` (lazy) | 9.21 kB | 2.58 kB |
| `dist/assets/FocusPage-*.js` (lazy) | 8.90 kB | 2.60 kB |
| `dist/assets/SettingsPage-*.js` (lazy) | 6.39 kB | 1.81 kB |

## 3. Security Review Findings

- [x] **No hardcoded secrets** found in `backend/src`, `frontend/src`, or `scripts`.
- [x] **No `.env` file** present or tracked in Git.
- [x] **Passwords hashed** with `BCryptPasswordEncoder`.
- [x] **Stateless JWT auth** enforced on all protected routes; `401` on invalid/missing token.
- [x] **User-level data isolation** verified across tasks, subtasks, reschedule actions, and focus sessions.
- [x] **AI rate limiting & budget caps**: sliding-window RPM limiter, daily request cap, and estimated INR spend cap.
- [x] **Production profile hardened**: added `application-prod.yml` requiring `JWT_SECRET`, `DB_PASSWORD`, and `CORS_ALLOWED_ORIGINS` with no defaults and `server.error.include-stacktrace: never`.
- [x] **Audio upload restrictions**: max 10 MB, max 30s, MIME prefix validation, never persisted to disk/DB.

## 4. Pending Live E2E Scenario

Once PostgreSQL (or Docker) and `SARVAM_API_KEY` are configured on your machine, run this exact scenario:

> *"Repu morning Java practice cheyali, afternoon DBMS revise cheyali, evening project complete cheyali. Project important."*

Verify:
1. Voice note records (≤ 30s) and transcribes via `saaras:v4` (`mode=codemix`).
2. `sarvam-105b` extracts 3 distinct tasks with **null explicit deadlines** (no invented deadlines!).
3. Relative date resolves to tomorrow in `Asia/Kolkata`.
4. Time windows map to `MORNING`, `AFTERNOON`, `EVENING`.
5. Project task is prioritized as `HIGH` or `URGENT`.
6. Editable preview saves via bulk API, planner generates non-overlapping blocks, Focus Mode starts without auto-completing unfinished tasks, rescheduling suggests next slot for elapsed blocks, and Telugu briefing plays via `bulbul:v4-flash`.

**Sarvam Credits Consumed So Far:** **₹0.00** (all automated tests mock `SarvamAiClient`).
