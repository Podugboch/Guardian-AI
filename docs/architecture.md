# Guardian architecture

Android activity (text and foreground speech) -> GuardianBrain -> fresh DeviceMonitor snapshot -> grounded answer.
WorkManager -> HealthWorker -> DeviceMonitor -> opt-in local notification.

All metrics have a measurement timestamp; unavailable values remain unknown. Low storage is less than 10% available; severe thermal status is Android status 3 or above. These are advisory signals, not proof of an infection or hardware failure.

## Safety boundary
Future model tool calls must go through a deterministic policy layer. Start with read-only telemetry and approved settings navigation. Never grant root, bypass the Android sandbox, delete user files without explicit scoped approval, or execute arbitrary model-generated commands. Verify actions and record outcomes. Keep voice opt-in, foreground-only in phase 1 and disclose provider processing. Background health checks are not microphone sessions.

## Planned extension
Add local event history and retention controls, a narrow typed tool interface, a model adapter, and an authenticated backend only if needed. Keep provider secrets server-side. Use device tests to verify runtime permissions, speech availability, notification scheduling, and battery impact.
