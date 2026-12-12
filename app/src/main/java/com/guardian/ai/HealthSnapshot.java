package com.guardian.ai;

public final class HealthSnapshot {
    public final int batteryPercent, thermalStatus;
    public final double batteryCelsius;
    public final long storageFree, storageTotal, memoryFree, memoryTotal, timestamp;
    public final boolean lowMemory;

    public HealthSnapshot(int batteryPercent, double batteryCelsius, long storageFree,
                          long storageTotal, long memoryFree, long memoryTotal,
                          boolean lowMemory, int thermalStatus, long timestamp) {
        this.batteryPercent = batteryPercent;
        this.batteryCelsius = batteryCelsius;
        this.storageFree = storageFree;
        this.storageTotal = storageTotal;
        this.memoryFree = memoryFree;
        this.memoryTotal = memoryTotal;
        this.lowMemory = lowMemory;
        this.thermalStatus = thermalStatus;
        this.timestamp = timestamp;
    }
    public boolean lowStorage() { return storageTotal > 0 && storageFree >= 0 && storageFree / (double) storageTotal < 0.10; }
    public boolean severeThermal() { return thermalStatus >= 3; }
}
