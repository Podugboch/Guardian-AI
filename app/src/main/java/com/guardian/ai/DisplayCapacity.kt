package com.guardian.ai

import android.app.ActivityManager
import android.app.usage.StorageStatsManager
import android.content.Context
import android.os.Build
import android.os.storage.StorageManager

/** UI-only data, not a replacement for filesystem or kernel telemetry. Call off the main thread. */
object DisplayCapacity {
    @JvmStatic
    fun read(context: Context, snapshot: HealthSnapshot): HealthSnapshot {
        val stats = context.getSystemService(StorageStatsManager::class.java)
        val total = runCatching { stats?.getTotalBytes(StorageManager.UUID_DEFAULT) ?: -1L }.getOrDefault(-1L)
        val free = runCatching { stats?.getFreeBytes(StorageManager.UUID_DEFAULT) ?: -1L }.getOrDefault(-1L)
        val advertised = if (Build.VERSION.SDK_INT >= 34) {
            runCatching {
                val manager = context.getSystemService(ActivityManager::class.java) ?: return@runCatching -1L
                val info = ActivityManager.MemoryInfo()
                manager.getMemoryInfo(info)
                info.advertisedMem
            }.getOrDefault(-1L)
        } else -1L
        return snapshot.withDisplayCapacity(total, free, advertised)
    }
}
