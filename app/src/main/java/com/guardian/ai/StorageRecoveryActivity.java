package com.guardian.ai;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** User-directed, foreground review. No filesystem traversal or delete permission. */
public final class StorageRecoveryActivity extends Activity {
    private HealthSnapshot before;
    private long startedElapsed;
    private boolean settingsOpened, leftScreen, returned;
    private TextView status;
    private Button open, verify, save;
    private HealthSnapshot measuredBefore, measuredAfter;
    private long historyGeneration;
    private String reviewId;
    private int screenGeneration;
    private String lastReport = "";

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        ScrollView scroll = new ScrollView(this);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        int pad = (int)(20 * getResources().getDisplayMetrics().density);
        page.setPadding(pad, pad, pad, pad);
        if (android.os.Build.VERSION.SDK_INT >= 35) page.setOnApplyWindowInsetsListener((v, insets) -> {
            android.graphics.Insets bars = insets.getInsets(android.view.WindowInsets.Type.systemBars());
            v.setPadding(pad + bars.left, pad + bars.top, pad + bars.right, pad + bars.bottom);
            return insets;
        });
        scroll.addView(page);
        setContentView(scroll);
        TextView title = new TextView(this);
        title.setText("Storage recovery"); title.setTextSize(26); page.addView(title);
        TextView explanation = new TextView(this);
        explanation.setText("Guardian measures your device, guides you to Android storage settings, and checks the result when you return. You decide what to remove. Back up important files before deleting them. Guardian does not delete your files.");
        page.addView(explanation);
        status = new TextView(this); status.setTextSize(17); page.addView(status);
        open = add(page, "Review storage with approval", v -> confirmReview());
        verify = add(page, "Measure result", v -> measure());
        save = add(page, "Save measured result locally", v -> saveResult());
        add(page, "Start new review", v -> reset());
        add(page, "Back to Guardian", v -> finish());
        // Do not persist an active authorization across process death or configuration change.
        // A fresh review can always be started after returning.
        reset();
    }
    private Button add(LinearLayout page, String text, View.OnClickListener click) {
        Button b = new Button(this); b.setText(text); b.setOnClickListener(click); page.addView(b); return b;
    }
    private HealthSnapshot read() {
        try { return DeviceMonitor.read(this); }
        catch (RuntimeException e) { return null; }
    }
    private void reset() {
        screenGeneration++;
        measuredBefore = null; measuredAfter = null; reviewId = null; save.setEnabled(false);
        before = null; settingsOpened = false; leftScreen = false; returned = false;
        startedElapsed = 0; lastReport = "";
        HealthSnapshot h = read();
        open.setEnabled(StorageRecovery.valid(h)); verify.setEnabled(false);
        status.setText(StorageRecovery.valid(h) ?
            "Current immediately available filesystem space: " + CapacityText.gb(h.storageFree) +
                " of " + CapacityText.gb(h.storageTotal) + "\n" +
                (h.lowStorage() ? "Low storage detected. Review large downloads, unused apps and backed-up media." :
                    "Storage is not below the warning threshold. You may still review it.") :
            "Storage measurement unavailable. Try Start new review.");
    }
    private void confirmReview() {
        if (settingsOpened) return;
        new AlertDialog.Builder(this).setTitle("Open Android storage settings?")
            .setMessage("Guardian will record the current available space and open Android's storage screen. Nothing will be deleted automatically. Return to Guardian and tap Measure result after reviewing.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Open settings", (d,w) -> launchReview()).show();
    }
    private void launchReview() {
        if (settingsOpened) return;
        HealthSnapshot h = read();
        if (!StorageRecovery.fresh(h, System.currentTimeMillis())) {
            status.setText("A reliable starting measurement is unavailable. Start a new review."); return;
        }
        screenGeneration++;
        measuredBefore = null; measuredAfter = null; save.setEnabled(false);
        reviewId = java.util.UUID.randomUUID().toString();
        historyGeneration = HealthHistory.generation(this);
        before = h; startedElapsed = SystemClock.elapsedRealtime();
        settingsOpened = true; leftScreen = false; returned = false;
        open.setEnabled(false); verify.setEnabled(false);
        try {
            startActivity(new Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS));
            status.setText("Starting space: " + CapacityText.gb(h.storageFree) +
                "\nReview storage in Android settings. Return here to measure the result.");
        } catch (RuntimeException e) {
            before = null; settingsOpened = false; open.setEnabled(true);
            status.setText("Android storage settings could not be opened. No action was performed. You can review storage manually in Settings.");
        }
    }
    @Override protected void onPause() {
        if (settingsOpened) leftScreen = true;
        super.onPause();
    }
    @Override protected void onResume() {
        super.onResume();
        if (settingsOpened && leftScreen && !returned) {
            returned = true;
            verify.setEnabled(true);
            status.setText("Starting space: " + CapacityText.gb(before.storageFree) +
                "\nTap Measure result to compare the current available space.");
        }
    }
    private void measure() {
        if (!settingsOpened || !returned || before == null) return;
        HealthSnapshot after = read();
        long elapsed = SystemClock.elapsedRealtime() - startedElapsed;
        if (elapsed < 0 || elapsed > StorageRecovery.MAX_AGE_MS) {
            lastReport = "Review expired. Start a new review. No repair is verified.";
        } else {
            StorageRecovery.Result result = StorageRecovery.compare(before, after, System.currentTimeMillis());
            lastReport = result.report();
            if (result.outcome != StorageRecovery.Outcome.UNKNOWN && HealthHistory.enabled(this)
                    && historyGeneration == HealthHistory.generation(this)) {
                measuredBefore = before; measuredAfter = after;
                save.setEnabled(true);
                lastReport += "\nYou may explicitly save this measurement to your local history.";
            } else if (result.outcome != StorageRecovery.Outcome.UNKNOWN) {
                lastReport += "\nHistory is off or changed during the review. This result will not be saved.";
            }
        }
        status.setText(lastReport);
        before = null; settingsOpened = false; returned = false;
        verify.setEnabled(false); open.setEnabled(true);
    }
    private void saveResult() {
        if (measuredBefore == null || measuredAfter == null || reviewId == null || !save.isEnabled()) return;
        final HealthSnapshot first = measuredBefore, last = measuredAfter;
        final String id = reviewId;
        final long generation = historyGeneration;
        final int screen = screenGeneration;
        final android.content.Context app = getApplicationContext();
        save.setEnabled(false);
        HealthHistory.IO.execute(() -> {
            boolean saved;
            try { saved = HealthHistory.saveMeasuredReview(app, generation, id, first, last); }
            catch (RuntimeException e) { saved = false; }
            final boolean ok = saved;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed() || screen != screenGeneration) return;
                status.setText(lastReport + (ok ? "\nSaved locally." : "\nNot saved: history changed, review expired, or storage unavailable."));
            });
        });
    }
}
