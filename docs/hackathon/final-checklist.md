# TaskPilot AI — Final Submission Checklist

## Code & Automated Quality
- [x] Full modular monolith architecture (`frontend/`, `backend/`, `docs/`, `scripts/`)
- [x] Backend build & tests passing (`mvnw.cmd test` — 22/22 passed)
- [x] Frontend TypeScript + Vite build passing (`npm.cmd run build` — 1.47s)
- [x] Frontend unit tests passing (`npm.cmd test` — 3/3 passed)
- [x] Flyway migrations `V1__init_schema.sql` and `V2__phase4_features.sql` in place
- [x] Production profile (`application-prod.yml`) enforces env-only secrets & hides stack traces
- [x] Zero hardcoded secrets found in source scan; `.env` is ignored by `.gitignore`
- [x] Dockerfiles, Nginx config, `docker-compose.yml`, and deployment guide ready

## Manual Actions Required From You Before Final Submission
- [ ] **Install PostgreSQL 16+ (or Docker)** and run migrations `V1` & `V2` on live Postgres
- [ ] **Configure `SARVAM_API_KEY`** in your local terminal (never commit it) and run `python scripts/smoke_test_sarvam.py --with-te`
- [ ] **Run the full live E2E scenario** (*"Repu morning Java practice cheyali, afternoon DBMS revise cheyali, evening project complete cheyali. Project important."*)
- [ ] **Capture real screenshots** into `docs/screenshots/` (Login, Dashboard, Voice Recorder, Extraction Preview, My Tasks, Daily Planner, Focus Mode, Smart Rescheduling, Mobile, Dark Mode)
- [ ] **Create Git commit & push** to a public GitHub repository (if desired for the hackathon leaderboard)
- [ ] **Record 3-minute demo video** following [demo-script.md](demo-script.md)
- [ ] **Check Sarvam Year-End Hackathon Discord** for the final submission portal and submit before Dec 30, 2026
