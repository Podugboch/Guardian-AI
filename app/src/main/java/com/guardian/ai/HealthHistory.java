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
            HealthDatabase.class, "guardian-health.db").build();
        return database;
    }
    public static boolean enabled(Context c) { return prefs(c).getBoolean(ENABLED, false); }
    public static long generation(Context c) { return prefs(c).getLong(GENERATION, 0); }
    public static synchronized void setEnabled(Context c, boolean enabled) {
        SharedPreferences p = prefs(c);
        if (!enabled) {
            if (!p.edit().putBoolean(ENABLED, false).putLong(GENERATION, generation(c)+1).commit())
                throw new IllegalStateException("Could not save preference");
            db(c).health().clear();
        } else if (!enabled(c) && !p.edit().putBoolean(ENABLED, true).putLong(GENERATION, generation(c)+1).commit())
            throw new IllegalStateException("Could not save preference");
    }
    public static synchronized void clear(Context c) {
        if (!prefs(c).edit().putLong(GENERATION, generation(c)+1).commit())
            throw new IllegalStateException("Could not save preference");
        db(c).health().clear();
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
}
