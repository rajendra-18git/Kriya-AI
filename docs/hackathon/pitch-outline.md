# TaskPilot AI — 8-Slide Hackathon Pitch Outline

1. **TaskPilot AI — Introduction**
   - *Visual:* Clean logo + tagline: *"Speak your tasks. Plan your day. Get things done."* + screenshot of Dashboard.
   - *Speaker note:* Track: Stop Procrastinating (Resolution 05), Sarvam Year-End Hackathon 2026.

2. **The Procrastination Problem**
   - *Visual:* 3 friction icons: Scattered thoughts / rigid English forms / no realistic time plan.
   - *Speaker note:* Explain why multilingual Indian students and devs struggle to turn quick voice thoughts into an actionable plan.

3. **Our Solution**
   - *Visual:* 4-step strip: Speak (Tenglish/TE/EN) → Preview & Edit → Deterministic Plan → Focus & Finish.
   - *Speaker note:* TaskPilot AI removes starting friction while keeping the user in full control.

4. **Live Product Workflow**
   - *Visual:* Voice note example (*"Repu morning Java practice cheyali, afternoon DBMS revise cheyali, evening project complete cheyali. Project important."*) → 3 extracted task cards → confirmed timeline.
   - *Speaker note:* Emphasize: no invented deadlines, editable preview before saving.

5. **Sarvam AI Integration**
   - *Visual:* 3-column table: `saaras:v4` (`codemix` STT) · `sarvam-105b` (strict `json_schema` extraction) · `bulbul:v4-flash` (cached EN/TE TTS).
   - *Speaker note:* Highlight why Sarvam makes native Telugu-English code-mixing practical, and mention ~₹22 estimated budget for 5-day dev/demo usage.

6. **System Architecture**
   - *Visual:* Mermaid architecture diagram from `docs/architecture.md`.
   - *Speaker note:* Clean modular monolith — React + Vite + Tailwind, Spring Boot 3.5 (Java 21 target), PostgreSQL + Flyway, SHA-256 audio cache, zero Redis/microservices bloat.

7. **Innovation & Impact**
   - *Visual:* Comparison checklist vs. standard to-do apps (code-mixed voice, deterministic zero-AI scheduling, consent-based rescheduling, anti-procrastination Focus Mode, budget caps & manual fallback).
   - *Speaker note:* Focus on reliability and practical Indian-language accessibility.

8. **Test Results & Future Scope**
   - *Visual:* Verified metrics card: **22/22 backend tests passing**, **3/3 frontend tests passing**, **1.47s Vite build**, lazy-loaded chunks, **₹0.00 AI spend during automated tests**.
   - *Speaker note:* Outline next steps: Google Calendar sync, more Indic languages (HI/TA/KN/ML), recurring tasks, cloud HTTPS deployment.
