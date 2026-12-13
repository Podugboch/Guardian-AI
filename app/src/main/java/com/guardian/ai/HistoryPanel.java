package com.guardian.ai;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;

public final class HistoryPanel {
    private HistoryPanel() {}
    public static void show(Activity activity) {
        Context app = activity.getApplicationContext();
        HealthHistory.IO.execute(() -> {
            String report;
            try { report = HealthHistory.report(app); }
            catch (RuntimeException e) { report = "Health history is unavailable."; }
            final String summary = report;
            activity.runOnUiThread(() -> {
                if (activity.isFinishing() || activity.isDestroyed()) return;
                boolean enabled = HealthHistory.enabled(app);
                new AlertDialog.Builder(activity).setTitle("Health history & privacy")
                    .setMessage(summary + "\n\nHistory is " + (enabled ? "on" : "off") +
                        ". Saved locally, up to 7 days and 1000 readings, pruned on access. No upload. Measured storage reviews are saved only when you tap Save measured result. Turning off or clearing history removes readings, feedback and measured reviews.")
                    .setPositiveButton(enabled ? "Turn off & erase" : "Enable history", (d,w) ->
                        change(activity, app, () -> HealthHistory.setEnabled(app, !enabled)))
                    .setNeutralButton("Clear history", (d,w) -> new AlertDialog.Builder(activity)
                        .setTitle("Clear saved readings?")
                        .setMessage("New readings can be saved if history remains enabled.")
                        .setPositiveButton("Clear", (d2,w2) -> change(activity, app, () -> HealthHistory.clear(app)))
                        .setNegativeButton("Cancel", null).show())
                    .setNegativeButton("Close", null).show();
            });
        });
    }
    private static void change(Activity a, Context app, Runnable operation) {
        HealthHistory.IO.execute(() -> {
            try { operation.run(); a.runOnUiThread(() -> { if (!a.isFinishing() && !a.isDestroyed()) show(a); }); }
            catch (RuntimeException e) { a.runOnUiThread(() -> {
                if (!a.isFinishing() && !a.isDestroyed())
                    new AlertDialog.Builder(a).setMessage("History operation could not be completed. Please retry.")
                        .setPositiveButton("Close", null).show();
            }); }
        });
    }
}
