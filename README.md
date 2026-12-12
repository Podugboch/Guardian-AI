# Guardian

Guardian is an Android-first intelligent caretaker for smartphone health, performance and protection.

## Phase 1: diagnostic prototype
- Live battery level and temperature, internal storage, available RAM and Android thermal status.
- Local deterministic conversational diagnostics (not an LLM yet). Text and foreground turn-based spoken conversation share the same diagnostic engine.
- Explicit opt-in periodic health checks and local notifications for low storage or severe thermal conditions. Android schedules checks approximately every 15 minutes or later, not continuously.
- User-directed storage settings; no automatic deletion or third-party app termination.
- No Guardian server, accounts, analytics, cloud upload or bundled API secrets. The selected Android speech recognition and TTS providers may process speech remotely; on-device recognition is preferred when available.

## Build
Install JDK 17, Android SDK 35, and Gradle 8.9, or open the repository in Android Studio using compatible tooling. The Gradle wrapper is not bundled yet.

```sh
gradle :app:testDebugUnitTest :app:assembleDebug
```

Install the debug APK from app/build/outputs/apk/debug/app-debug.apk on Android 8.0 or newer. Microphone and notifications require user permission. The app targets API 35 for this prototype; verify current store submission requirements before release.

## Next phases
1. Expand telemetry and local health history with retention controls.
2. Add a provider-independent LLM and tool calling through a secured backend or supported local model; strictly validate tool arguments and use measured evidence.
3. Add low-latency, interruptible speech-to-speech and investigate supported assistant-role wake word options.
4. Add permission-aware security checks and user-approved remediation with verification.
5. Device tests, energy profiling and security/privacy review.

No claim of malware scanning, device-wide cleaning, guaranteed always-on execution, or full-duplex voice in this prototype.
