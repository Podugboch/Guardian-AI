package com.guardian.ai;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

public final class HealthWorker extends Worker {
    public static final String PREFS = "guardian_health";
    public static final String WORK = "guardian_periodic_health";
    private static final String CHANNEL = "device_health";
    public HealthWorker(@NonNull Context context, @NonNull WorkerParameters parameters) {
        super(context, parameters);
    }
    @NonNull @Override public Result doWork() {
        Context context = getApplicationContext();
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (!prefs.getBoolean("enabled", false)) return Result.success();
        long generation = HealthHistory.generation(context);
        HealthSnapshot h = DeviceMonitor.read(context);
        if (prefs.getBoolean("enabled", false)) {
            try { HealthHistory.record(context, h, generation); }
            catch (RuntimeException e) { android.util.Log.w("Guardian", "History save unavailable"); }
        }
        int target = (h.lowStorage() || h.severeThermal() || h.lowMemory) ? 15 : 60;
        if (prefs.getInt("interval_minutes", -1) != target) HealthSchedule.adapt(context, h);
        int flags = (h.lowStorage() ? 1 : 0) | (h.severeThermal() ? 2 : 0);
        prefs.edit().putLong("last_check", h.timestamp).apply();
        if (!prefs.getBoolean("enabled", false)) return Result.success();
        NotificationManager nm = context.getSystemService(NotificationManager.class);
        if (nm == null) return Result.success();
        nm.createNotificationChannel(new NotificationChannel(CHANNEL, "Device health", NotificationManager.IMPORTANCE_DEFAULT));
        if (flags == 0) {
            nm.cancel(1);
            prefs.edit().putInt("last_alert", 0).apply();
        } else if (flags != prefs.getInt("last_alert", 0) && nm.areNotificationsEnabled()
                && (Build.VERSION.SDK_INT < 33 || context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)) {
            String msg = (h.lowStorage() ? "Data filesystem free storage below 10%. " : "")
                + (h.severeThermal() ? "Severe thermal stress reported by Android." : "");
            Intent intent = new Intent(context, MainActivity.class);
            PendingIntent pending = PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            nm.notify(1, new Notification.Builder(context, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_dialog_alert).setContentTitle("Guardian health alert")
                .setContentText(msg).setStyle(new Notification.BigTextStyle().bigText(msg))
                .setContentIntent(pending).setAutoCancel(true).build());
            prefs.edit().putInt("last_alert", flags).apply();
        }
        return Result.success();
    }
}
