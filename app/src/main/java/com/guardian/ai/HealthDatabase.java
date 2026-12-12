package com.guardian.ai;

import androidx.room.Database;
import androidx.room.RoomDatabase;

@Database(entities = {HealthEntry.class}, version = 1, exportSchema = false)
public abstract class HealthDatabase extends RoomDatabase {
    public abstract HealthDao health();
}
