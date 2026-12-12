# Device telemetry v1

Kotlin produces a JSON object; Python validates exactly these fields.

| Field | Type/unit |
|---|---|
| schema_version | integer, 1 |
| timestamp_ms | positive Unix epoch milliseconds |
| battery_percent | integer 0–100 or null |
| battery_celsius | finite number, degrees Celsius, or null |
| storage_free_bytes, memory_free_bytes | nonnegative integer bytes or null |
| storage_total_bytes, memory_total_bytes | positive integer bytes or null |
| low_memory | boolean or null |
| thermal_status | Android thermal status integer 0–6 or null |

Free bytes cannot exceed total when both are known. Null means unavailable, not zero. Backend rejects unsupported fields and versions. It treats samples older than five minutes or more than 30 seconds in the future as stale. Device time can be incorrect; the caller should refresh before relying on the assessment.

No identifiers, app inventory, personal files, microphone recordings, credentials or location are part of this contract. Encoding a payload does not send it. The Android app remains offline-first; future consented network integration requires a separate review.
