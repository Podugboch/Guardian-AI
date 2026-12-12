"""Local development API. No deployment, persistence or phone control."""
import os
import secrets
import time
from dataclasses import fields

from fastapi import FastAPI, Header, HTTPException
from intelligence.diagnostics import Telemetry, diagnose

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
