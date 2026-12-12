package com.guardian.ai

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs

object KotlinDeviceMonitor {
    @JvmStatic
    fun read(context: Context): HealthSnapshot {
        val battery = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val percent = batteryPercent(level, scale)
        val raw = battery?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE) ?: Int.MIN_VALUE
        val temp = if (raw == Int.MIN_VALUE) Double.NaN else raw / 10.0
        val storage = runCatching { StatFs(Environment.getDataDirectory().absolutePath) }.getOrNull()
        val manager = context.getSystemService(ActivityManager::class.java)
        val memory = ActivityManager.MemoryInfo()
        manager?.getMemoryInfo(memory)
        val power = context.getSystemService(PowerManager::class.java)
        val thermal = if (Build.VERSION.SDK_INT >= 29 && power != null) power.currentThermalStatus else -1
        val plugged = battery?.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1) ?: -1
        val powerConnected = when {
            plugged < 0 -> -1
            plugged == 0 -> 0
            else -> 1
        }
        return HealthSnapshot(percent, temp, storage?.availableBytes ?: -1L,
            storage?.totalBytes ?: -1L, if (manager == null) -1L else memory.availMem,
            if (manager == null) -1L else memory.totalMem, manager != null && memory.lowMemory,
            thermal, System.currentTimeMillis(), powerConnected)
    }

    internal fun batteryPercent(level: Int, scale: Int): Int =
        if (scale > 0 && level in 0..scale) kotlin.math.round(100.0 * level / scale).toInt() else -1
}
