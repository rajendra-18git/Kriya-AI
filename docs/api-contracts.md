# TaskPilot AI — REST API Contracts

Base URL: `http://localhost:8080/api`
Auth: `Authorization: Bearer <jwt>` on all endpoints except `/api/auth/register`, `/api/auth/login`, `/api/health`, and Swagger UI.

## Standard Error Format

```json
{
  "timestamp": "2026-12-25T10:15:00Z",
  "status": 400,
  "error": "VALIDATION_ERROR",
  "message": "Title is required",
  "fieldErrors": { "title": "must not be blank" }
}
```

---

## 1. Health

### `GET /api/health`
- **Auth:** Public
- **200 OK:**
```json
{ "status": "UP", "database": "UP", "sarvamConfigured": true, "timestamp": "2026-12-25T10:15:00Z" }
```

---

## 2. Authentication

### `POST /api/auth/register`
- **Validation:** `name` (2–120 chars), `email` (valid email, unique), `password` (8–128 chars), `timezone` (optional valid IANA TZ, default `Asia/Kolkata`), `preferredLanguage` (`en-IN` | `te-IN`).
- **201 Created:**
```json
{
  "accessToken": "<jwt>",
  "tokenType": "Bearer",
  "user": {
    "id": "uuid",
    "name": "Kandi",
    "email": "kandi@example.com",
    "timezone": "Asia/Kolkata",
    "preferredLanguage": "en-IN",
    "workingHoursStart": "09:00",
    "workingHoursEnd": "18:00"
  }
}
```
- **Errors:** `400` validation, `409` email already exists.

### `POST /api/auth/login`
- **Request:** `{ "email": "kandi@example.com", "password": "secret" }`
- **200 OK:** Same shape as register response.
- **Errors:** `401` invalid credentials.

### `GET /api/auth/me`
- **Auth:** Bearer JWT
- **200 OK:** Returns current user profile.

---

## 3. AI Capture (Rate-Limited)

### `POST /api/ai/transcribe`
- **Content-Type:** `multipart/form-data`
- **Fields:**
  - `file` (required): WAV/MP3/WebM/OGG/M4A, max 10 MB, max 30 seconds
  - `languageCode` (optional): `unknown` (default auto-detect), `te-IN`, `en-IN`
  - `mode` (optional): `codemix` (default), `transcribe`, `translit`, `translate`
- **200 OK:**
```json
{
  "transcript": "Repu morning Java practice cheyali, evening project complete cheyali.",
  "detectedLanguage": "te-IN",
  "durationSeconds": 6.4,
  "model": "saaras:v4"
}
```
- **Errors:** `400` unsupported/empty audio or >30s, `429` rate limit/daily cap, `503` Sarvam unavailable/invalid key/credits exhausted.

### `POST /api/ai/extract-tasks`
- **Request:**
```json
{
  "text": "Repu morning Java practice cheyali, evening project complete cheyali.",
  "source": "AI_VOICE",
  "referenceDate": "2026-12-25"
}
```
- **Validation:** `text` non-blank, max 2000 chars. Server resolves relative dates dynamically using the user's timezone if `referenceDate` is omitted. **Preview only** — never persists tasks automatically.
- **200 OK:**
```json
{
  "tasks": [
    {
      "title": "Practice Java",
      "description": "Practice Java programming",
      "deadline": null,
      "preferredDate": "2026-12-26",
      "preferredTimeWindow": "MORNING",
      "priority": "MEDIUM",
      "estimatedDurationMinutes": 45,
      "durationEstimated": true,
      "subtasks": ["Revise Java concepts", "Solve practice problems"]
    },
    {
      "title": "Complete project",
      "description": "Work on completing the project",
      "deadline": null,
      "preferredDate": "2026-12-26",
      "preferredTimeWindow": "EVENING",
      "priority": "MEDIUM",
      "estimatedDurationMinutes": 90,
      "durationEstimated": true,
      "subtasks": ["Review remaining work", "Complete pending requirements", "Test the project"]
    }
  ],
  "clarifications": []
}
```
- **Errors:** `400` blank/too long, `422` AI returned invalid JSON/schema, `429` rate limit/daily cap, `503` Sarvam not configured/invalid key/credits exhausted, `504` timeout.

---

## 4. Tasks & Subtasks

### `POST /api/tasks`
- Creates a single task (with optional subtasks). Returns `201 Created`.

### `POST /api/tasks/bulk`
- Saves user-reviewed tasks from AI preview in a single transaction.
- **Request:** `{ "tasks": [ ...TaskCreateRequest ] }` (1–20 tasks).
- **201 Created:** `{ "createdCount": 2, "tasks": [ ... ] }`

### `GET /api/tasks`
- **Query Params:** `view` (`TODAY` | `UPCOMING` | `COMPLETED` | `OVERDUE` | `UNSCHEDULED` | `ALL`), `priority` (`LOW` | `MEDIUM` | `HIGH` | `URGENT`), `status` (`TODO` | `IN_PROGRESS` | `COMPLETED`), `search`, `page` (default `0`), `size` (default `20`), `sortBy`, `sortDir` (`asc` | `desc`).
- **200 OK:** Paginated list of tasks with subtasks and dynamically computed `overdue` flag.

### `GET /api/tasks/{id}`
- **200 OK:** Task detail (scoped to current user). `404` if not found/not owned.

### `PUT /api/tasks/{id}`
- Updates title, description, priority, deadline, preferredDate, preferredTimeWindow, estimatedDurationMinutes, subtasks.

### `DELETE /api/tasks/{id}`
- Returns `204 No Content`.

### `PATCH /api/tasks/{id}/status`
- **Request:** `{ "status": "COMPLETED" }` (`TODO` | `IN_PROGRESS` | `COMPLETED` | `CANCELLED`). Sets/clears `completedAt` and updates active schedule block status.

### `PATCH /api/subtasks/{id}/status`
- **Request:** `{ "completed": true }`.

---

## 5. Daily Planner & Rescheduling (Deterministic Java Engine)

### `GET /api/planner?date=YYYY-MM-DD`
- **200 OK:** Returns confirmed `scheduleBlocks`, `unscheduledTasks`, `workingHoursStart`, `workingHoursEnd`, `remainingMinutes`.

### `POST /api/planner/generate`
- Generates a **proposed** schedule without persisting it.
- **Request:** `{ "date": "2026-12-26", "includeTaskIds": [] }` (empty = all eligible unscheduled tasks for date).
- **200 OK:**
```json
{
  "date": "2026-12-26",
  "proposedBlocks": [
    { "taskId": "uuid", "title": "Java practice", "startTime": "2026-12-26T03:30:00Z", "endTime": "2026-12-26T04:15:00Z", "priority": "MEDIUM" }
  ],
  "unscheduledTasks": [
    { "taskId": "uuid", "title": "Read docs", "reason": "Exceeds remaining working hours (30 min left, 60 min needed)" }
  ],
  "totalPlannedMinutes": 135,
  "remainingMinutes": 405
}
```

### `POST /api/planner/confirm`
- Applies user-approved blocks atomically after verifying zero overlaps.
- **Request:** `{ "date": "2026-12-26", "blocks": [ { "taskId": "uuid", "startTime": "...", "endTime": "..." } ] }`
- **200 OK:** Saved schedule blocks. `409 Conflict` if overlap detected.

### `GET /api/planner/reschedule-suggestions`
- Finds elapsed unfinished schedule blocks and proposes the next open slot (no DB mutations).

### `POST /api/planner/reschedule`
- **Request:** `{ "blockId": "uuid", "action": "ACCEPT" | "EDIT" | "REJECT", "newStartTime": "...", "newEndTime": "..." }`
- Increments `version` on accepted/edited reschedule; marks old block accordingly.

---

## 6. Dashboard, Briefing & Settings

### `GET /api/dashboard`
- **200 OK:** Real DB stats for today (in user TZ): `completedToday`, `totalScheduledToday`, `remainingToday`, `completionPercentage`, `completedDurationMinutes`, `remainingDurationMinutes`, `todayTasks`, `todayBlocks`, `upcomingDeadlines`, `rescheduleSuggestionsCount`.

### `POST /api/briefing/audio`
- **Request:** `{ "date": "2026-12-26", "language": "en-IN" }` (`en-IN` | `te-IN`).
- **200 OK:** `{ "scriptText": "...", "audioBase64": "...", "mimeType": "audio/wav", "cached": true, "model": "bulbul:v4-flash" }`
- Only calls Sarvam TTS when user clicks Play/Generate and cache misses.

### `GET /api/settings` & `PUT /api/settings`
- Reads/updates `name`, `timezone`, `preferredLanguage`, `workingHoursStart`, `workingHoursEnd`, `breakMinutes`.
