# Phase 2D–2G: personal baseline, anomaly reports, maintenance feedback, Compose dashboard

- 2D: power connection state (unplugged, connected, unknown), Room v1-to-v2 migration preserving existing readings with unknown power state. Telemetry v1 wire contract unchanged.
- 2E: local median and median absolute deviation comparisons over up to seven days, using at least 12 earlier valid readings over at least 12 hours. Temperature and memory comparisons match endpoint power state; storage is independent. Thresholds are provisional and not validated on devices. No workload matching, causation, malware verdict or verified battery discharge rate.
- 2F: explicit user-reported review feedback for storage, battery and performance, saved only with history consent. Retention up to seven days on access, 200 records maximum; history clear/off also clears feedback. No automated maintenance actions or verified repair outcomes.
- 2G: Kotlin Compose dashboard accessible from existing Java activity; reports, refresh and feedback, return to existing text/voice and privacy UI. This is incremental UI migration, not a full replacement.
- CI: Python tests, Android JVM tests and debug APK build. No deployment, signing secrets, added permissions or device data upload.

## Acceptance gates
Run CI; inspect build output and fix failures. Install the debug APK on a test device. Verify migration from v1, history clear/off and persistence, consent changes during queued reads, connected/unplugged readings, insufficient-evidence cases, anomalies on synthetic data, maintenance feedback, screen navigation and chat/voice regressions. Profile power use. Add instrumented Room migration and UI tests before production.

Phase 3 starts after build and smoke tests: model-backed conversations, typed read-only tools, explicit consent for telemetry, authentication and local fallback. Full-duplex live voice and independently verified maintenance remain later work.
