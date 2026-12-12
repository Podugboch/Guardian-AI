package com.guardian.ai;

public final class HealthSnapshot {
    public final int batteryPercent, thermalStatus;
    public final double batteryCelsius;
    public final long storageFree, storageTotal, memoryFree, memoryTotal, timestamp;
    public final boolean lowMemory;
    /** -1 unknown, 0 unplugged, 1 connected to power. */
    public final int powerConnected;

    public HealthSnapshot(int batteryPercent, double batteryCelsius, long storageFree,
                          long storageTotal, long memoryFree, long memoryTotal,
                          boolean lowMemory, int thermalStatus, long timestamp) {
        this(batteryPercent, batteryCelsius, storageFree, storageTotal, memoryFree, memoryTotal,
            lowMemory, thermalStatus, timestamp, -1);
    }
    public HealthSnapshot(int batteryPercent, double batteryCelsius, long storageFree,
                          long storageTotal, long memoryFree, long memoryTotal,
                          boolean lowMemory, int thermalStatus, long timestamp, int powerConnected) {
        this.powerConnected = powerConnected;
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
