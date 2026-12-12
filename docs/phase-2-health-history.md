# Phase 2 — Device intelligence and memory

Implemented in this increment:
- Room/SQLite local history, disabled by default, no new permissions or cloud uploads.
- Foreground refresh and enabled background health checks can save a reading if history is enabled. Deduplicated at 15-minute intervals, with a 7-day logical retention window and 1000-row cap (pruned during database access). Clearing removes rows, not a forensic erasure guarantee.
- History and privacy dialog: enable, disable and clear, clear alone, view last-24-hour report.
- Text and existing foreground turn-based voice can ask for history or trends. Current-health diagnosis remains local.
- Reports show net observed battery charge and free storage changes over at least 30 minutes, counts of thermal stress and memory pressure. No battery drain rate, per-app attribution or predictive AI claims.
- Adaptive background scheduling: 60 minutes ordinarily, 15 minutes for low storage, severe thermal status or OS memory pressure. WorkManager is inexact and OS-controlled; disable cancels the schedule.
- JVM report tests added.

## Verification required
Run gradle :app:testDebugUnitTest :app:assembleDebug with JDK 17/SDK 35/Gradle 8.9. On an Android device validate opt-in/off, refresh deduplication, clear/off with a concurrent worker, persistence after restart, no data upload, notifications and voice history responses. Check history operation failures, clock changes, UI on small screens, adaptive scheduling and idle power consumption.

## Next increments
Compose UI migration, database instrumented tests and schema export, recording charging state to improve discharge estimates, baseline/anomaly modeling with sufficient evidence, health events and maintenance audit records. Then integrate authenticated model-backed reasoning with on-device policy and opt-in telemetry. Do not claim complete phase 2 or production readiness until these gates are met.
