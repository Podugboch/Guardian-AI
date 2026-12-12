package com.guardian.ai;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Environment;
import android.os.PowerManager;
import android.os.StatFs;

public final class DeviceMonitor {
    private DeviceMonitor() {}
    public static HealthSnapshot read(Context context) {
        Intent battery = context.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        int level = battery == null ? -1 : battery.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = battery == null ? -1 : battery.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
        int percent = level >= 0 && scale > 0 && level <= scale ? Math.round(100f * level / scale) : -1;
        int rawTemp = battery == null ? Integer.MIN_VALUE : battery.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Integer.MIN_VALUE);
        double temp = rawTemp == Integer.MIN_VALUE ? Double.NaN : rawTemp / 10.0;
        StatFs storage = new StatFs(Environment.getDataDirectory().getAbsolutePath());
        ActivityManager manager = context.getSystemService(ActivityManager.class);
        ActivityManager.MemoryInfo memory = new ActivityManager.MemoryInfo();
        if (manager != null) manager.getMemoryInfo(memory);
        PowerManager power = context.getSystemService(PowerManager.class);
        int thermal = Build.VERSION.SDK_INT >= 29 && power != null ? power.getCurrentThermalStatus() : -1;
        return new HealthSnapshot(percent, temp, storage.getAvailableBytes(), storage.getTotalBytes(),
            manager == null ? -1 : memory.availMem, manager == null ? -1 : memory.totalMem,
            manager != null && memory.lowMemory, thermal, System.currentTimeMillis());
    }
}
