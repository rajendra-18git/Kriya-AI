#!/usr/bin/env python3
"""Minimal, low-cost Sarvam AI Phase 1 smoke test.

Reads SARVAM_API_KEY strictly from the environment (never logs or stores it).
Usage:
    python scripts/smoke_test_sarvam.py
    python scripts/smoke_test_sarvam.py --with-te
    python scripts/smoke_test_sarvam.py --audio sample.wav
"""

import argparse
import base64
import json
import mimetypes
import os
import sys
import urllib.error
import urllib.request
import uuid

BASE_URL = os.environ.get("SARVAM_BASE_URL", "https://api.sarvam.ai").rstrip("/")


def get_api_key() -> str:
    key = os.environ.get("SARVAM_API_KEY", "").strip()
    if not key or key == "replace-with-your-sarvam-api-key":
        print("ERROR: SARVAM_API_KEY environment variable is not configured.")
        print("Set it in your current PowerShell session: $env:SARVAM_API_KEY = '<your-key>'")
        sys.exit(1)
    return key


def post_json(path: str, payload: dict, api_key: str) -> dict:
    url = f"{BASE_URL}{path}"
    data = json.dumps(payload).encode("utf-8")
    req = urllib.request.Request(
        url,
        data=data,
        method="POST",
        headers={
            "Content-Type": "application/json",
            "api-subscription-key": api_key,
        },
    )
    with urllib.request.urlopen(req, timeout=25) as resp:
        return json.loads(resp.read().decode("utf-8"))


def test_llm(api_key: str) -> None:
    print("\n[1/2] Testing sarvam-105b (POST /v2/chat/completions)...")
    payload = {
        "model": os.environ.get("SARVAM_LLM_MODEL", "sarvam-105b"),
        "temperature": 0.1,
        "max_tokens": 250,
        "response_format": {"type": "json_object"},
        "messages": [
            {
                "role": "system",
                "content": (
                    "Extract tasks as JSON: {\"tasks\":[{\"title\":string,"
                    "\"preferred_time_window\":\"MORNING\"|\"AFTERNOON\"|\"EVENING\"|\"ANY\","
                    "\"estimated_duration_minutes\":number}]}. Do not invent deadlines."
                ),
            },
            {
                "role": "user",
                "content": "Repu morning Java practice cheyali, evening project complete cheyali.",
            },
        ],
    }
    res = post_json("/v2/chat/completions", payload, api_key)
    content = res["choices"][0]["message"]["content"]
    usage = res.get("usage", {})
    print("  OK - Response JSON:", content)
    print("  Usage:", usage)


def test_tts(api_key: str, language_code: str, text: str) -> None:
    print(f"\n[2/2] Testing bulbul:v4-flash TTS ({language_code})...")
    payload = {
        "model": os.environ.get("SARVAM_TTS_MODEL", "bulbul:v4-flash"),
        "text": text,
        "target_language_code": language_code,
        "speaker": os.environ.get("SARVAM_TTS_SPEAKER", "simran_en_customer"),
        "pace": 1.0,
        "speech_sample_rate": 24000,
    }
    res = post_json("/text-to-speech", payload, api_key)
    audios = res.get("audios", [])
    if not audios:
        raise RuntimeError(f"No audio returned: {list(res.keys())}")
    raw = base64.b64decode(audios[0])
    print(f"  OK - Received WAV bytes: {len(raw)} (request_id={res.get('request_id')})")


def test_stt(api_key: str, audio_path: str) -> None:
    print(f"\n[Optional] Testing saaras:v4 STT ({audio_path})...")
    boundary = f"----TaskPilot{uuid.uuid4().hex}"
    mime = mimetypes.guess_type(audio_path)[0] or "audio/wav"
    with open(audio_path, "rb") as f:
        audio_bytes = f.read()

    parts = []
    for name, value in [
        ("model", os.environ.get("SARVAM_STT_MODEL", "saaras:v4")),
        ("language_code", "unknown"),
        ("mode", "codemix"),
    ]:
        parts.append(
            f"--{boundary}\r\n"
            f'Content-Disposition: form-data; name="{name}"\r\n\r\n'
            f"{value}\r\n".encode("utf-8")
        )
    parts.append(
        f"--{boundary}\r\n"
        f'Content-Disposition: form-data; name="file"; filename="{os.path.basename(audio_path)}"\r\n'
        f"Content-Type: {mime}\r\n\r\n".encode("utf-8")
        + audio_bytes
        + f"\r\n--{boundary}--\r\n".encode("utf-8")
    )
    body = b"".join(parts)
    req = urllib.request.Request(
        f"{BASE_URL}/speech-to-text",
        data=body,
        method="POST",
        headers={
            "Content-Type": f"multipart/form-data; boundary={boundary}",
            "api-subscription-key": api_key,
        },
    )
    with urllib.request.urlopen(req, timeout=30) as resp:
        res = json.loads(resp.read().decode("utf-8"))
    print("  OK - Transcript:", res.get("transcript"))
    print("  Language:", res.get("language_code"))


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--with-te", action="store_true", help="Also smoke test Telugu TTS")
    parser.add_argument("--audio", help="Optional path to <=30s audio file for saaras:v4 STT test")
    args = parser.parse_args()

    api_key = get_api_key()
    try:
        test_llm(api_key)
        test_tts(api_key, "en-IN", "Good morning! Start with Java practice for 45 minutes.")
        if args.with_te:
            test_tts(api_key, "te-IN", "శుభోదయం! ఈరోజు జావా ప్రాక్టీస్‌తో ప్రారంభించండి.")
        if args.audio:
            test_stt(api_key, args.audio)
        print("\nAll requested Sarvam smoke tests PASSED.")
    except urllib.error.HTTPError as e:
        body = e.read().decode("utf-8", errors="replace")
        print(f"\nHTTP ERROR {e.code}: {body}")
        sys.exit(1)
    except Exception as e:
        print(f"\nERROR: {e}")
        sys.exit(1)


if __name__ == "__main__":
    main()
