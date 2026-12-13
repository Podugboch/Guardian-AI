"""Local development API. No deployment, persistence or phone control."""
import os
import secrets
import time
from dataclasses import fields

from fastapi import FastAPI, Header, HTTPException
from intelligence.diagnostics import Telemetry, diagnose
from intelligence.conversation import respond, TOPICS
from intelligence.model_planner import OpenAICompatiblePlanner
from intelligence.ollama_planner import OllamaPlanner

app = FastAPI(title="Guardian diagnostics", version="0.1.0", docs_url=None, redoc_url=None, openapi_url=None)

@app.get("/health")
def health():
    return {"status": "ok"}

@app.post("/v1/diagnose")
def assess(payload: dict, authorization: str | None = Header(default=None)):
    token = os.environ.get("GUARDIAN_DEV_TOKEN", "")
    if len(token) < 32:
        raise HTTPException(503, "Development API is not configured")
    if not authorization or not secrets.compare_digest(authorization.encode(), ("Bearer " + token).encode()):
        raise HTTPException(401, "Unauthorized")
    if set(payload) != {field.name for field in fields(Telemetry)}:
        raise HTTPException(422, "Invalid telemetry fields")
    try:
        telemetry = Telemetry(**payload)
    except (TypeError, ValueError, OverflowError):
        raise HTTPException(422, "Invalid telemetry values") from None
    return diagnose(telemetry, time.time_ns() // 1_000_000)

@app.post("/v1/converse")
def converse(payload: dict, authorization: str | None = Header(default=None)):
    token = os.environ.get("GUARDIAN_DEV_TOKEN", "")
    if len(token) < 32:
        raise HTTPException(503, "Development API is not configured")
    if not authorization or not secrets.compare_digest(authorization.encode(), ("Bearer " + token).encode()):
        raise HTTPException(401, "Unauthorized")
    if set(payload) != {"message", "telemetry", "previous_topics", "allow_model"}:
        raise HTTPException(422, "Invalid conversation fields")
    message, raw, previous, consent = (payload[k] for k in ("message", "telemetry", "previous_topics", "allow_model"))
    if (not isinstance(message, str) or not 1 <= len(message.strip()) <= 2000
        or not isinstance(raw, dict) or set(raw) != {f.name for f in fields(Telemetry)}
        or not isinstance(previous, list) or len(previous) > len(TOPICS)
        or any(not isinstance(t, str) or t not in TOPICS for t in previous)
        or type(consent) is not bool):
        raise HTTPException(422, "Invalid conversation values")
    try:
        telemetry = Telemetry(**raw)
    except (TypeError, ValueError, OverflowError):
        raise HTTPException(422, "Invalid telemetry values") from None
    planner = None
    if consent:
        try:
            provider = os.environ.get("GUARDIAN_MODEL_PROVIDER", "disabled")
            if provider == "ollama":
                planner = OllamaPlanner(os.environ.get("GUARDIAN_OLLAMA_MODEL", "gemma3:270m"), timeout=8)
            elif provider == "openai_compatible":
                planner = OpenAICompatiblePlanner()
            # Unknown provider: local rules, never silently switch to cloud.
        except (KeyError, ValueError):
            pass
    return respond(message, telemetry, time.time_ns() // 1_000_000, tuple(previous), planner)
