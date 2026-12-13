package com.guardian.ai;

import android.content.Context;
import android.content.SharedPreferences;
import androidx.room.Room;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Local-only storage; callers use the worker or IO executor, never the UI thread. */
public final class HealthHistory {
    public static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private static final String ENABLED = "history_enabled";
    private static final String GENERATION = "history_generation";
    private static final long DAY = 86_400_000L, MIN_GAP = 15 * 60_000L;
    private static HealthDatabase database;
    private HealthHistory() {}
    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(HealthWorker.PREFS, Context.MODE_PRIVATE);
    }
    private static HealthDatabase db(Context c) {
        if (database == null) database = Room.databaseBuilder(c.getApplicationContext(),
            HealthDatabase.class, "guardian-health.db").addMigrations(HealthDatabase.MIGRATION_1_2, HealthDatabase.MIGRATION_2_3).build();
        return database;
    }
    public static boolean enabled(Context c) { return prefs(c).getBoolean(ENABLED, false); }
    public static long generation(Context c) { return prefs(c).getLong(GENERATION, 0); }
    public static synchronized void setEnabled(Context c, boolean enabled) {
        SharedPreferences p = prefs(c);
        if (!enabled) {
            if (!p.edit().putBoolean(ENABLED, false).putLong(GENERATION, generation(c)+1).commit())
                throw new IllegalStateException("Could not save preference");
            clearRows(c);
        } else if (!enabled(c)) {
            clearRows(c);
            if (!p.edit().putBoolean(ENABLED, true).putLong(GENERATION, generation(c)+1).commit())
                throw new IllegalStateException("Could not save preference");
        }
    }
    private static void clearRows(Context c) {
        HealthDatabase d = db(c);
        d.runInTransaction(() -> { d.health().clear(); d.maintenance().clear(); d.measuredReviews().clear(); });
    }
    public static synchronized void clear(Context c) {
        if (!prefs(c).edit().putLong(GENERATION, generation(c)+1).commit())
            throw new IllegalStateException("Could not save preference");
        clearRows(c);
    }
    public static synchronized void record(Context c, HealthSnapshot h, long generation) {
        if (!enabled(c) || generation != generation(c)) return;
        long now = System.currentTimeMillis();
        if (h.timestamp > now || h.timestamp < now - DAY) return;
        HealthDatabase d = db(c);
        d.runInTransaction(() -> {
            HealthDao dao = d.health();
            dao.prune(now - 7*DAY, now);
            Long latest = dao.latest();
            if (latest == null || h.timestamp - latest >= MIN_GAP) dao.insert(HealthEntry.from(h));
            dao.cap();
            d.maintenance().prune(now - 7*DAY, now);
            d.measuredReviews().prune(now - 7*DAY, now);
        });
    }
    public static synchronized String report(Context c) {
        if (!enabled(c)) return "Local health history is off. Enable it in Health history to start recording.";
        long now = System.currentTimeMillis();
        HealthDao dao = db(c).health();
        dao.prune(now - 7*DAY, now);
        List<HealthSnapshot> samples = new ArrayList<>();
        for (HealthEntry entry : dao.between(now - DAY, now)) samples.add(entry.snapshot());
        return HealthTrends.report(samples);
    }
    public static synchronized String baseline(Context c, HealthSnapshot current) {
        if (!enabled(c)) return "Enable local health history to learn a personal baseline.";
        long now = System.currentTimeMillis();
        if (current.timestamp > now || current.timestamp < now - 5*60_000L)
            return "Refresh the current device readings first.";
        HealthDao dao = db(c).health();
        dao.prune(now - 7*DAY, now);
        List<HealthSnapshot> samples = new ArrayList<>();
        for (HealthEntry entry : dao.between(now - 7*DAY, now)) samples.add(entry.snapshot());
        return DeviceBaseline.report(samples, current);
    }
    public static synchronized boolean recordMaintenance(Context c, long expectedGeneration, String category, String outcome) {
        if (!enabled(c) || expectedGeneration != generation(c)) return false;
        if (!java.util.Arrays.asList("storage_review", "battery_review", "performance_review").contains(category)
            || !java.util.Arrays.asList("user_reported_improved", "user_reported_not_improved", "outcome_unknown").contains(outcome))
            throw new IllegalArgumentException("Unsupported maintenance feedback");
        MaintenanceEntry entry = new MaintenanceEntry();
        entry.timestamp = System.currentTimeMillis(); entry.category = category; entry.outcome = outcome;
        HealthDatabase d = db(c);
        d.runInTransaction(() -> {
            d.maintenance().prune(entry.timestamp - 7*DAY, entry.timestamp);
            d.maintenance().insert(entry);
            d.maintenance().cap();
        });
        return true;
    }
    public static synchronized boolean saveMeasuredReview(Context c, long expectedGeneration, String id,
            HealthSnapshot before, HealthSnapshot after) {
        if (!enabled(c) || expectedGeneration != generation(c)) return false;
        long now = System.currentTimeMillis();
        StorageRecovery.Result result = StorageRecovery.compare(before, after, now);
        if (result.outcome == StorageRecovery.Outcome.UNKNOWN || id == null || id.length() != 36) return false;
        MeasuredReviewEntry entry = new MeasuredReviewEntry();
        entry.id = id; entry.timestamp = after.timestamp; entry.beforeBytes = result.beforeBytes;
        entry.afterBytes = result.afterBytes; entry.totalBytes = after.storageTotal; entry.outcome = result.outcome.name();
        HealthDatabase d = db(c);
        d.runInTransaction(() -> {
            d.measuredReviews().prune(now - 7*DAY, now);
            d.measuredReviews().insert(entry);
            d.measuredReviews().cap();
        });
        return true;
    }
    public static synchronized String maintenanceReport(Context c) {
        if (!enabled(c)) return "Local history is off.";
        long now = System.currentTimeMillis();
        MaintenanceDao dao = db(c).maintenance();
        dao.prune(now - 7*DAY, now);
        StringBuilder out = new StringBuilder("Maintenance feedback (self-reported; not independently verified).");
        List<MaintenanceEntry> events = dao.recent();
        if (events.isEmpty()) out.append("\nNo saved maintenance feedback.");
        for (MaintenanceEntry e : events) out.append("\n")
            .append(java.text.DateFormat.getDateTimeInstance().format(new java.util.Date(e.timestamp)))
            .append(": ").append(e.category.replace('_', ' ')).append(" — ").append(e.outcome.replace('_', ' '));
        MeasuredReviewDao measured = db(c).measuredReviews();
        measured.prune(now - 7*DAY, now);
        out.append("\n\nMeasured storage reviews (not self-reported repairs):");
        List<MeasuredReviewEntry> reviews = measured.recent();
        if (reviews.isEmpty()) out.append("\nNo saved measured reviews.");
        for (MeasuredReviewEntry e : reviews) out.append("\n")
            .append(java.text.DateFormat.getDateTimeInstance().format(new java.util.Date(e.timestamp)))
            .append(": ").append(MeasuredReviewText.describe(e.beforeBytes, e.afterBytes, e.totalBytes));
        return out.toString();
    }
}
