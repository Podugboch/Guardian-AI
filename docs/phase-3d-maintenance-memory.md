# Guardian 0.2.2 — measured maintenance memory and backend preparation

Previous v0.2.1 PR CI passed. This increment adds Room schema 3 with a non-destructive 2→3 migration and retains the 1→2 migration. Measured storage reviews contain before/after/total filesystem bytes, outcome, timestamp and a random review ID. Save is explicit and requires existing history opt-in, unchanged consent generation, and a valid fresh comparison. A review ID prevents duplicate inserts. History clear/off clears these rows too. Up to 200 records, seven-day logical retention pruned on access and health recording. No personal file names or cloud upload. Reports distinguish observed net space change from user-reported feedback and do not claim causal repair.

The Review battery usage control opens Android's supported battery usage screen after confirmation. It does not estimate discharge rate from a single sample, change settings, or kill applications. Thermal advice is conservative and grounded in Android severe thermal status.

## Development backend packaging
Dockerfile packages the existing API and optional model topic planner; no provider keys are embedded. Local testing only:
```sh
docker build -t guardian-dev .
docker run --rm -p 127.0.0.1:8000:8000 --env-file .env guardian-dev
```
Set GUARDIAN_DEV_TOKEN to a random URL-safe 32+ character token in the untracked .env; optionally set GUARDIAN_MODEL_URL, GUARDIAN_MODEL_NAME, GUARDIAN_MODEL_KEY. The app needs a trusted HTTPS endpoint; local HTTP is not supported by the app. Do not expose the shared-token development service publicly. Docker build and live provider calls not yet verified. Production per-user auth, rate limits, TLS, model provider review, and deployment remain separate work. The existing model only routes diagnostic topics; natural generation is not yet enabled.

## Acceptance
CI and physical-device migration from v2 to v3; verify old history remains, measured result saving works only with consent, duplicate save is prevented, clear/off removes measured entries, clock changes and expiry fail safely, battery settings open or explain unavailability, and voice/background monitoring still work. Verify on the device before merge. No automatic deletion or privileged actions added.
