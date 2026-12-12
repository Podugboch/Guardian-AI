package com.guardian.ai;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "health_samples")
public class HealthEntry {
    @PrimaryKey public long timestamp;
    public int batteryPercent, thermalStatus;
    @androidx.room.ColumnInfo(defaultValue = "-1") public int powerConnected = -1;
    public Double batteryCelsius;
    public long storageFree, storageTotal, memoryFree, memoryTotal;
    public boolean lowMemory;

    public static HealthEntry from(HealthSnapshot h) {
        HealthEntry e = new HealthEntry();
        e.timestamp = h.timestamp; e.batteryPercent = h.batteryPercent;
        e.thermalStatus = h.thermalStatus; e.powerConnected = h.powerConnected;
        e.batteryCelsius = Double.isFinite(h.batteryCelsius) ? h.batteryCelsius : null;
        e.storageFree = h.storageFree; e.storageTotal = h.storageTotal;
        e.memoryFree = h.memoryFree; e.memoryTotal = h.memoryTotal; e.lowMemory = h.lowMemory;
        return e;
    }
    public HealthSnapshot snapshot() {
        return new HealthSnapshot(batteryPercent, batteryCelsius == null ? Double.NaN : batteryCelsius,
            storageFree, storageTotal, memoryFree, memoryTotal, lowMemory, thermalStatus, timestamp, powerConnected);
    }
}
