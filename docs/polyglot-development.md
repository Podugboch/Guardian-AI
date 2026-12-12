# Polyglot foundation development

This branch introduces Kotlin telemetry alongside the existing Java UI, worker and voice flow. Python diagnostics are executable independently. The Android JSON encoder and Python service share telemetry v1; the app does not call the service yet.

## Android
JDK 17, Android SDK 35, Gradle 8.9. Run gradle :app:testDebugUnitTest :app:assembleDebug. Use a real Android device to check speech, temperature, notifications and battery cost.

## Python
From repository root, use Python 3.11+:
```sh
python -m venv .venv
source .venv/bin/activate
python -m pip install -r requirements-dev.txt
python -m unittest discover -s tests -v
```
For local API development only:
```sh
export GUARDIAN_DEV_TOKEN="$(python -c 'import secrets; print(secrets.token_urlsafe(32))')"
python -m uvicorn backend.main:app --host 127.0.0.1 --port 8000
```
POST /v1/diagnose with the v1 JSON body and Authorization: Bearer plus the development token. Do not expose this development server to the internet. It has no per-user auth, rate limits, TLS or production deployment configuration. No model or voice service is connected.

## Acceptance gates
- Python tests and Android compile/unit tests pass.
- Telemetry matches actual device readings; unknown metrics remain unknown.
- Existing local chat and turn-based voice remain functional.
- No network traffic added by the Android app and no new Android permissions.
- After baseline validation, integrate opt-in health history, local safe action policy, then authenticated model-backed reasoning and live voice.
