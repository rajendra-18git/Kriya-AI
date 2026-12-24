# TaskPilot AI — Testing & Verification Plan

## 1. Phase 1 Smoke Tests (`scripts/smoke_test_sarvam.py`)

Once `SARVAM_API_KEY` is configured in the user's shell environment, run the minimal real API smoke test:

```powershell
# Set key only in current session (never commit or echo it)
$env:SARVAM_API_KEY = "your-key-here"
python scripts\smoke_test_sarvam.py
```

Checks:
1. `sarvam-105b` minimal JSON extraction on `"Repu morning Java practice cheyali, evening project complete cheyali."` (tiny `max_tokens`).
2. `bulbul:v4-flash` minimal 1-sentence TTS check (`en-IN` and optional `--with-te`), confirming base64 WAV output.
3. Optional `--audio path\to\sample.wav` to verify `saaras:v4` `mode=codemix`.

## 2. Phase-by-Phase Test Matrix

| Phase | Test Type | Tooling | Target Coverage |
| :--- | :--- | :--- | :--- |
| Phase 1 | Real Sarvam API smoke tests | Python `urllib` script | Auth header, response schema, latency |
| Phase 2 | Backend unit & slice tests | JUnit 5 + Mockito | Auth, Task CRUD, overdue logic, Sarvam DTO validator, malformed JSON rejection |
| Phase 3 | Scheduler engine + Frontend tests | JUnit 5 + Vitest | Overlap prevention, breaks, priority ordering, unscheduled reasons, React forms |
| Phase 4 | End-to-end MVP workflow | Playwright | Voice/text capture → preview → save → plan → approve → focus → reschedule → briefing |
| Phase 5 | Regression & demo rehearsal | Full suite + manual QA | Responsive mobile layout, dark/light mode, error states, missing-key fallback |

## 3. MVP Acceptance Checklist

- [ ] Mixed Telugu-English voice note recorded (≤ 30s)
- [ ] Sarvam `saaras:v4` transcribes recording
- [ ] Sarvam `sarvam-105b` extracts structured JSON tasks
- [ ] User reviews, edits, and saves tasks
- [ ] Deterministic Java planner generates conflict-free schedule
- [ ] User approves schedule
- [ ] Dashboard displays real DB tasks, timeline, and metrics
- [ ] Focus Mode starts, pauses, and completes task/subtask
- [ ] Rescheduling suggests next slot for elapsed unfinished block
- [ ] Daily voice briefing plays cached EN/TE audio on demand
