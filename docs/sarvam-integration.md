# TaskPilot AI — Sarvam AI Integration & Budget Plan

Verified against official documentation at https://docs.sarvam.ai.

## 1. Verified Models, Endpoints & Authentication

All calls originate **exclusively from the Spring Boot backend** using the header:
```http
api-subscription-key: ${SARVAM_API_KEY}
```
Never expose `SARVAM_API_KEY` to the frontend, logs, or version control.

| Capability | Model ID | Endpoint | Content-Type | Key Constraints |
| :--- | :--- | :--- | :--- | :--- |
| **Speech-to-Text** | `saaras:v4` | `POST https://api.sarvam.ai/speech-to-text` | `multipart/form-data` | Max **30 seconds** per REST request. Supports WAV, MP3, WebM, OGG, M4A, FLAC, AAC, etc. Supports `mode=codemix` for Tenglish, `transcribe`, `translit`, `translate`, `verbatim`. |
| **Task Extraction (LLM)** | `sarvam-105b` | `POST https://api.sarvam.ai/v2/chat/completions` | `application/json` | OpenAI-compatible V2 endpoint. Supports `response_format` with `json_schema` (strict structured outputs) or `json_object`. Up to 128K context. |
| **Text-to-Speech** | `bulbul:v4-flash` | `POST https://api.sarvam.ai/text-to-speech` | `application/json` | Up to **2,500 characters** per REST request. Code-mixed `te-IN` / `en-IN` supported. Returns JSON `{ "request_id", "audios": ["<base64-wav>"] }`. Persona voices follow `<name>_<lang>_<style>` (default fallback e.g. `simran_en_customer` for EN; verify preferred `te-IN` persona in live catalog). |

## 2. Official Pay-As-You-Go Pricing

| Service | Rate | Unit |
| :--- | :--- | :--- |
| `saaras:v4` STT | ₹0.49 | per minute (billed per second) |
| `sarvam-105b` LLM Input | ₹15.00 | per 1M tokens (₹5/1M cached) |
| `sarvam-105b` LLM Output | ₹60.00 | per 1M tokens |
| `bulbul:v4-flash` TTS | ₹2.00 | per 1,000 characters |

*(Verify final credit-to-INR conversion in your Sarvam dashboard during Day 1 smoke testing.)*

## 3. Estimated Credit Usage (5-Day Hackathon Budget: 1,000 Free Credits)

| Operation | Typical Request Size | Est. Usage (Dev + Demo) | Est. Cost (INR equiv.) |
| :--- | :--- | :--- | :--- |
| **Phase 1 Smoke Tests** | 1 short LLM + 1 short TTS + optional 1 short STT | ~3 requests | < ₹0.30 |
| **STT (`saaras:v4`)** | ~15 sec voice capture | ~60 captures (15 min) | ~₹7.35 |
| **LLM (`sarvam-105b`)** | ~450 input / ~300 output tokens (single call extracts multiple tasks) | ~150 calls | ~₹3.71 |
| **TTS (`bulbul:v4-flash`)** | ~180 char daily briefing (cached per schedule hash) | ~30 unique briefings | ~₹10.80 |
| **Total Estimated Spend** | | | **~₹22 total** (well inside free-tier/1,000 credit budget) |

## 4. Cost-Control & Reliability Guardrails

- **Single LLM call per capture**: Extract multiple tasks + subtasks in one `sarvam-105b` request.
- **Deterministic Java planner**: Zero LLM tokens spent on scheduling or rescheduling.
- **Briefing audio cache**: `briefing_cache` table keyed by `(user_id, briefing_date, language, content_hash)` prevents re-generating unchanged audio.
- **Audio limit**: Frontend stops recording at 30s and backend rejects audio > 30s or > 10 MB.
- **Token cap**: `max_tokens: 900`, `temperature: 0.1` on `sarvam-105b`.
- **Timeouts**: Connect timeout 5s, read timeout 20s.
- **AI rate limit & daily cap**: Configurable `SARVAM_DAILY_REQUEST_LIMIT` per user/environment.
- **Graceful errors**: Map `401/403` → invalid key, `402` → credits exhausted, `429` → rate limited, `5xx`/timeout → Sarvam unavailable. Never crash manual task workflows.
- **Strict validation**: Parse `json_schema` output into typed Java DTOs, validate dates/durations/enums, and reject malformed responses.
