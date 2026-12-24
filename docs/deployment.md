# TaskPilot AI — Deployment Guide

## 1. Zero-Cost / Free-Tier Architecture Options

| Component | Recommended Free Option | Notes / Limitations |
| :--- | :--- | :--- |
| **PostgreSQL** | **Neon Free Tier** or **Supabase Free Tier** | Persistent managed Postgres with TLS (`sslmode=require`). |
| **Spring Boot Backend** | **Render Free Web Service** (Docker) or **Koyeb Free** | Free tier spins down after inactivity (~30–60s cold start) and has 512 MB RAM — fine for hackathon demos. Set `-XX:MaxRAMPercentage=75.0` (already in `backend/Dockerfile`). |
| **React Frontend** | **Vercel** or **Netlify** Free Tier | Global HTTPS CDN. Set `VITE_API_BASE_URL=https://<backend-url>/api` and add the frontend URL to `CORS_ALLOWED_ORIGINS` on the backend. |

> **Important:** Do **not** commit `.env`, `JWT_SECRET`, database passwords, or `SARVAM_API_KEY`. Configure them exclusively as platform environment variables / secrets.

## 2. Local Full-Stack Demo (No Paid Services Required)

### Option A — Docker Compose

```powershell
Copy-Item .env.example .env
# Edit .env with strong DB_PASSWORD, JWT_SECRET, and your SARVAM_API_KEY
docker compose up --build
```

- Frontend: `http://localhost` (Nginx proxies `/api` to backend)
- Backend API: `http://localhost:8080/api`
- Swagger UI: `http://localhost:8080/swagger-ui.html`
- Health check: `http://localhost:8080/api/health`

### Option B — Local Without Docker

1. Install **PostgreSQL 16+** and create database `taskpilot`.
2. In terminal 1 (Backend):
   ```powershell
   $env:JAVA_HOME = 'C:\Program Files\Java\jdk-26.0.2'
   $env:DB_USER = 'taskpilot'
   $env:DB_PASSWORD = '<your-password>'
   $env:JWT_SECRET = '<64-char-base64-secret>'
   $env:SARVAM_API_KEY = '<your-sarvam-key>'
   cd backend
   .\mvnw.cmd spring-boot:run
   ```
3. In terminal 2 (Frontend):
   ```powershell
   cd frontend
   npm.cmd run dev
   ```
   Open `http://localhost:5173`.

## 3. Production Security Checklist

- [x] `SARVAM_API_KEY` only read on backend; never sent to browser or logged.
- [x] Stateless JWT auth with BCrypt password hashing and user-level isolation.
- [x] Per-user AI rate limiting + daily request cap + estimated INR spend cap.
- [x] Restricted CORS origins via `CORS_ALLOWED_ORIGINS`.
- [x] Flyway migrations (`V1__init_schema.sql`, `V2__phase4_features.sql`) run automatically on startup.
- [x] Safe error responses (no stack traces exposed to clients).
- [x] Non-root Docker runtime user (`taskpilot`).
- [ ] Configure HTTPS and platform secrets before public deployment.
