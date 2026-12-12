package com.guardian.ai;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "maintenance_events")
public class MaintenanceEntry {
    @PrimaryKey(autoGenerate = true) public long id;
    public long timestamp;
    @NonNull public String category = "";
    @NonNull public String outcome = "";
}
