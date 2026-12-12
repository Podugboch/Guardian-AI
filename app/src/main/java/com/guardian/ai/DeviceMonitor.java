package com.guardian.ai;

import android.content.Context;

/** Compatibility facade for the existing Java UI and worker. */
public final class DeviceMonitor {
    private DeviceMonitor() {}
    public static HealthSnapshot read(Context context) {
        return KotlinDeviceMonitor.read(context);
    }
}
