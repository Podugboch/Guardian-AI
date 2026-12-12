package com.guardian.ai

import org.json.JSONObject

/** Versioned payload builder. No network access or automatic upload. */
object TelemetryContract {
    @JvmStatic
    fun encode(snapshot: HealthSnapshot): JSONObject = JSONObject().apply {
        put("schema_version", 1)
        put("timestamp_ms", snapshot.timestamp)
        put("battery_percent", snapshot.batteryPercent.takeIf { it in 0..100 } ?: JSONObject.NULL)
        put("battery_celsius", snapshot.batteryCelsius.takeIf { it.isFinite() } ?: JSONObject.NULL)
        put("storage_free_bytes", snapshot.storageFree.takeIf { it >= 0 } ?: JSONObject.NULL)
        put("storage_total_bytes", snapshot.storageTotal.takeIf { it > 0 } ?: JSONObject.NULL)
        put("memory_free_bytes", snapshot.memoryFree.takeIf { it >= 0 } ?: JSONObject.NULL)
        put("memory_total_bytes", snapshot.memoryTotal.takeIf { it > 0 } ?: JSONObject.NULL)
        put("low_memory", if (snapshot.memoryTotal > 0) snapshot.lowMemory else JSONObject.NULL)
        put("thermal_status", snapshot.thermalStatus.takeIf { it in 0..6 } ?: JSONObject.NULL)
    }
}
