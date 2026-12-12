# ADR 0001 — Polyglot, local-first Guardian architecture

Date: 2026-12-12
Status: Accepted direction; implementation staged. Existing Java prototype remains in place until verified migration.

## Goal
A trustworthy mobile caretaker that observes permitted device telemetry, explains the current state in text and live voice, detects problems, recommends and performs authorized maintenance, and verifies the outcome. Guardian should not itself materially degrade device health.

## Language decisions
| Language | Scope | Adoption |
| --- | --- | --- |
| Kotlin | Android SDK, Jetpack Compose, coroutines, telemetry, scheduling, permissions, native voice and action policy | Core; incremental migration |
| Python | Provider-neutral reasoning, structured diagnosis, AI agents, anomaly modeling and FastAPI backend | Core; next implementation |
| SQL | Local Room/SQLite history and retention; PostgreSQL only if backend persistence becomes necessary | Core; staged |
| Java | Keep working prototype and interoperate with Kotlin | Existing/supporting |
| Rust | Memory-safe native processing for measured bottlenecks, possibly file analysis or audio utilities | Optional after profiling |
| C++ | Integrate mature native audio/DSP and inference libraries via NDK only when necessary | Optional; avoid bespoke unsafe native code |
| Swift | Native iOS/SwiftUI app with a separate capability matrix | Later |
| Go | Independent high-throughput backend workloads only when measured scaling needs justify another service | Later |
| TypeScript | Optional web management UI | Later |
| Bash | Build, CI and local developer automation | Supporting |

Do not embed a Python runtime on every phone or add Rust/C++/Go by default. Train models using Python, export compatible models for native inference when useful, and measure battery, CPU, RAM, package size and latency on representative hardware.

## Architecture and boundaries
- Android Kotlin device engine is the source of measured evidence. Collect battery, storage, memory, thermal status and other explicitly permitted signals. Include timestamps, units, availability and freshness. Distinguish evidence from inference.
- Local Kotlin policy and diagnostic engine remains functional offline. Room/SQLite stores a bounded history and local preferences. Background health checks are opt-in, adaptive and OS-scheduled; do not promise continuous execution.
- Python intelligence service accepts minimal consented telemetry through an authenticated TLS API. Provider-neutral model adapters produce structured diagnoses and proposed actions. No cloud service may directly execute device commands. Keep provider credentials server-side. Cloud processing is optional; no raw audio or private files uploaded by default.
- Action policy is enforced independently on the device. Allowlist typed actions, validate scope and permission, ask for explicit confirmation for destructive/sensitive operations, use official platform APIs, verify results, and record a local audit event. Never use arbitrary generated shell commands, root, accessibility misuse, or sandbox bypass. Unknown outcomes must be reported as unknown.
- Voice is a primary interface: Kotlin audio capture/playback, permission controls, visible recording state, session cancellation, streaming speech via WebRTC or WebSocket where appropriate, interruption support and text fallback. Start foreground and user-initiated; investigate supported assistant-role wake word later. No continuous background recording; local wake word only if supported and consented. Prefer existing DSP libraries over custom native code.
- Security: least privilege, data minimization, OS-provided cryptography/keystore, authenticated services, verified dependencies and updates. A normal Android application cannot freely read or delete other apps' private files, terminate arbitrary apps or guarantee malware removal. Do not infer an infection from poor performance. Security checks are advisory unless supported by evidence and platform capability.
- iOS is a separate native client with narrower OS-specific capabilities; do not promise Android feature parity. No OEM or device-owner privileges assumed.

## Migration sequence
1. Verify existing Java prototype with reproducible Gradle build and tests. Set up CI; do not regress existing telemetry or voice.
2. Introduce Kotlin alongside Java, move device APIs into testable interfaces, migrate UI to Compose, implement local Room history, permissions and adaptive scheduling.
3. Introduce Python intelligence package and tests, define versioned telemetry/diagnosis/action contracts, integrate FastAPI and a model adapter with authenticated, consented requests and offline fallback.
4. Add foreground low-latency voice sessions and interruption handling, then evaluate platform-supported wake-word activation.
5. Add defensive health/security assessments and narrowly scoped user-approved maintenance; verify effects. Profile before adding Rust or C++.
6. Validate on low-end and modern devices, measure idle overhead, battery, thermal impact, speech latency, diagnosis accuracy and false alarms. Define and test acceptance thresholds before release. Add iOS, Go or TypeScript only when product needs warrant them.

## Target repository layout (not current)
Keep app/ buildable during migration. Add intelligence/ (Python), backend/ (FastAPI), contracts/ (versioned schemas), tests/ and docs/. Optional native/ (Rust/C++), ios/ (Swift), services/ (Go) and web/ (TypeScript) only on adoption.

## References
- https://developer.android.com/kotlin/first
- https://developer.android.com/develop/ui/compose/first
- https://developer.android.com/reference/androidx/work/PeriodicWorkRequest
- https://developer.android.com/reference/android/speech/SpeechRecognizer
- https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start
- https://developer.android.com/privacy
- https://developer.android.com/privacy-and-security/risks/use-of-native-code
- https://developer.android.com/ndk
- https://fastapi.tiangolo.com/advanced/websockets/
- https://developer.apple.com/documentation/backgroundtasks
