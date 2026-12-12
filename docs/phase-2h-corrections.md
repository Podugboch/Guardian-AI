# Phase 2H — device acceptance corrections (0.1.1)

User observation on Samsung Device Care: 128 GB advertised storage, 125.8 GB used, 12 GB advertised memory and 7.6 GB used. Guardian 0.1.0 displayed 112.6 GB data filesystem capacity, 2.3 GB immediately available, 10.8 GB kernel-accessible RAM and 3.0 GB system-available memory. Battery matched at 37%. Voice sounded robotic; recognition error 7 was visible. History deletion confirmed. A worker timestamp was observed, but idle/background reliability remains unverified.

## Changes
- Android StorageStatsManager retail capacity and display free (including reclaimable cache), queried off UI thread. Android 14+ MemoryInfo.advertisedMem, with unavailable status otherwise. No hardcoded Samsung values, no implied equivalence of vendor RAM usage calculations.
- Keep raw StatFs and kernel memory values, telemetry v1, Room schema, thresholds and baselines unchanged. Display-only fields are not stored in history or sent to Python.
- Label filesystem and system RAM explicitly. Decimal GB and binary GiB are distinguished.
- Compact main health summary with full details dialog and Compose dashboard details. No new permissions.
- Select a higher-quality installed offline TTS voice when possible, slow pacing slightly, expand spoken units, pause briefly after speech, retry no-match/timeout twice while foreground. Device voices vary; not a new neural speech system.
- Version 0.1.1 / code 2. Regression tests for capacity semantics and spoken units.

## Retest
Install the new CI APK (update in place only if signed by the same key; uninstalling loses local history). Compare the device capacity fields against Settings, allowing differences in cache accounting. Check unknown advertised memory on older Android. Confirm no storage/memory baseline discontinuity, accurate low storage warnings, voice recovery after silence and cancellation when leaving the app. Compare the last background check timestamp before and after a period with the phone idle and Guardian minimized. Run device tests before merging or declaring complete.

References: Android StorageStatsManager getTotalBytes/getFreeBytes and ActivityManager.MemoryInfo.advertisedMem (API 34).
