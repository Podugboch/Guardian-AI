package com.guardian.ai;

import android.content.Context;
import android.content.SharedPreferences;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;
import java.util.concurrent.TimeUnit;

public final class HealthSchedule {
    private HealthSchedule() {}
    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(HealthWorker.PREFS, Context.MODE_PRIVATE);
    }
    public static synchronized void start(Context c) {
        prefs(c).edit().putBoolean("enabled", true).apply();
        adapt(c, DeviceMonitor.read(c));
    }
    public static synchronized void stop(Context c) {
        prefs(c).edit().putBoolean("enabled", false).remove("interval_minutes").apply();
        WorkManager.getInstance(c).cancelUniqueWork(HealthWorker.WORK);
    }
    public static synchronized void adapt(Context c, HealthSnapshot h) {
        if (!prefs(c).getBoolean("enabled", false)) return;
        int interval = (h.lowStorage() || h.severeThermal() || h.lowMemory) ? 15 : 60;
        // UPDATE preserves the schedule and avoids cancelling an active worker.
        WorkManager.getInstance(c).enqueueUniquePeriodicWork(HealthWorker.WORK,
            ExistingPeriodicWorkPolicy.UPDATE,
            new PeriodicWorkRequest.Builder(HealthWorker.class, interval, TimeUnit.MINUTES).build());
        prefs(c).edit().putInt("interval_minutes", interval).apply();
    }
}
