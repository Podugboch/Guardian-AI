package com.guardian.ai;

import androidx.room.Database;
import androidx.room.RoomDatabase;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;

@Database(entities = {HealthEntry.class, MaintenanceEntry.class, MeasuredReviewEntry.class}, version = 3, exportSchema = false)
public abstract class HealthDatabase extends RoomDatabase {
    public abstract HealthDao health();
    public abstract MaintenanceDao maintenance();
    public abstract MeasuredReviewDao measuredReviews();

    public static final Migration MIGRATION_1_2 = new Migration(1, 2) {
        @Override public void migrate(SupportSQLiteDatabase db) {
            db.execSQL("ALTER TABLE health_samples ADD COLUMN powerConnected INTEGER NOT NULL DEFAULT -1");
            db.execSQL("CREATE TABLE IF NOT EXISTS maintenance_events (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, timestamp INTEGER NOT NULL, category TEXT NOT NULL, outcome TEXT NOT NULL)");
        }
    };
    public static final Migration MIGRATION_2_3 = new Migration(2, 3) {
        @Override public void migrate(SupportSQLiteDatabase db) {
            db.execSQL("CREATE TABLE IF NOT EXISTS measured_reviews (id TEXT NOT NULL PRIMARY KEY, timestamp INTEGER NOT NULL, beforeBytes INTEGER NOT NULL, afterBytes INTEGER NOT NULL, totalBytes INTEGER NOT NULL, outcome TEXT NOT NULL)");
        }
    };
}
