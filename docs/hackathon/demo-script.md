# TaskPilot AI — 3-Minute Demo Video Script

> Check the official Sarvam AI Hackathon Discord for final video length limits before recording.

| Timestamp | Scene | On-Screen Action | Narration | On-Screen Caption |
| :--- | :--- | :--- | :--- | :--- |
| **0:00–0:20** | **1. Problem** | Quick shot of a messy to-do list / blank calendar | "Most of us don't procrastinate because we're lazy. We procrastinate because our thoughts are scattered, priorities are unclear, and deciding where to start feels overwhelming." | *Scattered thoughts → decision fatigue → procrastination* |
| **0:20–0:35** | **2. Introduction** | TaskPilot AI Dashboard (clean indigo UI, toggle dark/light briefly) | "Meet TaskPilot AI. Speak your tasks. Plan your day. Get things done — naturally in Telugu, English, or mixed Tenglish." | *TaskPilot AI · Speak your tasks. Plan your day.* |
| **0:35–1:10** | **3. Sarvam Voice Intelligence** | Click **Record voice**, speak: *"Repu morning Java practice cheyali, afternoon DBMS revise cheyali, evening project complete cheyali. Project important."* → Stop → Play preview → Click **Transcribe** → Edit if needed → **Extract Tasks** → Show 3 editable preview cards → **Confirm & Save Tasks** | "With Sarvam Saaras v4 in codemix mode, TaskPilot transcribes natural Telugu-English speech and lets you review it. Then one call to Sarvam 105B extracts three structured tasks — resolving tomorrow's date, mapping morning/afternoon/evening windows, flagging the project as important, and never inventing fake deadlines." | *`saaras:v4` (codemix STT) → `sarvam-105b` (strict JSON)* |
| **1:10–1:40** | **4. Intelligent Planner** | Open **Daily Planner** → Click **Generate Schedule** → Show non-overlapping blocks + breaks + capacity bar → Click **Confirm Schedule** | "Scheduling doesn't burn AI credits. Our deterministic Java engine builds a conflict-free plan around your working hours, breaks, priorities, and deadlines — and only saves after you approve it." | *Pure Java planner · Zero AI cost · User approval required* |
| **1:40–2:10** | **5. Fighting Procrastination** | Open **Focus Mode** → Show recommended task + first incomplete subtask → Start 10-min Quick Start → Finish & choose status → Return to Dashboard showing real progress update + Smart Rescheduling card | "To beat procrastination, Focus Mode gives you one recommended task and its very first small step, backed by a persisted countdown timer. And if a slot slips past, TaskPilot suggests a smart reschedule with Accept, Edit, or Reject." | *Focus Mode · Real progress · Consent-based rescheduling* |
| **2:10–2:30** | **6. Telugu Voice Briefing** | Select **తెలుగు** on Daily Voice Briefing card → Click **Generate Briefing** → Play audio | "When you want an overview, TaskPilot builds a briefing from your real schedule and synthesizes natural Telugu audio with Sarvam Bulbul v4 Flash — cached so unchanged briefings never cost extra credits." | *`bulbul:v4-flash` · SHA-256 cached audio* |
| **2:30–3:00** | **7. Architecture & Closing** | Show Mermaid architecture slide / GitHub README | "Built with React, TypeScript, Spring Boot, PostgreSQL, and Flyway — with full manual fallbacks and built-in cost caps. TaskPilot AI doesn't just organize your tasks. It helps you start them, stay focused, and finish them." | *React + Spring Boot + PostgreSQL + Sarvam AI* |

## Recording Tips
- Use realistic demo tasks created live through the UI.
- Hide browser bookmarks and never display `SARVAM_API_KEY`, `.env`, or JWT tokens on screen.
- Test microphone permission beforehand (works over `http://localhost:5173` or HTTPS).
- Record in 1080p with clear narration audio.
