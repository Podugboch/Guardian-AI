package com.guardian.ai;

import androidx.room.Database;
import androidx.room.RoomDatabase;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;

@Database(entities = {HealthEntry.class, MaintenanceEntry.class}, version = 2, exportSchema = false)
public abstract class HealthDatabase extends RoomDatabase {
    public abstract HealthDao health();
    public abstract MaintenanceDao maintenance();

    public static final Migration MIGRATION_1_2 = new Migration(1, 2) {
        @Override public void migrate(SupportSQLiteDatabase db) {
            db.execSQL("ALTER TABLE health_samples ADD COLUMN powerConnected INTEGER NOT NULL DEFAULT -1");
            db.execSQL("CREATE TABLE IF NOT EXISTS maintenance_events (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, timestamp INTEGER NOT NULL, category TEXT NOT NULL, outcome TEXT NOT NULL)");
        }
    };
}
