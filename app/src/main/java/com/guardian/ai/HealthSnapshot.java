package com.guardian.ai;

public final class HealthSnapshot {
    public final int batteryPercent, thermalStatus;
    public final double batteryCelsius;
    public final long storageFree, storageTotal, memoryFree, memoryTotal, timestamp;
    public final boolean lowMemory;
    /** -1 unknown, 0 unplugged, 1 connected to power. */
    public final int powerConnected;
    /** Display-only metrics; -1 means unavailable. Historical fields keep their original meaning. */
    public final long retailStorageTotal, displayStorageFree, advertisedMemory;

    public HealthSnapshot(int batteryPercent, double batteryCelsius, long storageFree,
                          long storageTotal, long memoryFree, long memoryTotal,
                          boolean lowMemory, int thermalStatus, long timestamp) {
        this(batteryPercent, batteryCelsius, storageFree, storageTotal, memoryFree, memoryTotal,
            lowMemory, thermalStatus, timestamp, -1);
    }
    public HealthSnapshot(int batteryPercent, double batteryCelsius, long storageFree,
                          long storageTotal, long memoryFree, long memoryTotal,
                          boolean lowMemory, int thermalStatus, long timestamp, int powerConnected) {
        this(batteryPercent, batteryCelsius, storageFree, storageTotal, memoryFree, memoryTotal,
            lowMemory, thermalStatus, timestamp, powerConnected, -1, -1, -1);
    }
    private HealthSnapshot(int batteryPercent, double batteryCelsius, long storageFree,
                          long storageTotal, long memoryFree, long memoryTotal, boolean lowMemory,
                          int thermalStatus, long timestamp, int powerConnected,
                          long retailStorageTotal, long displayStorageFree, long advertisedMemory) {
        this.retailStorageTotal = retailStorageTotal > 0 ? retailStorageTotal : -1;
        this.displayStorageFree = displayStorageFree >= 0 && retailStorageTotal > 0 &&
            displayStorageFree <= retailStorageTotal ? displayStorageFree : -1;
        this.advertisedMemory = advertisedMemory > 0 && advertisedMemory >= memoryTotal ? advertisedMemory : -1;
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
    public HealthSnapshot withDisplayCapacity(long total, long free, long advertised) {
        return new HealthSnapshot(batteryPercent, batteryCelsius, storageFree, storageTotal,
            memoryFree, memoryTotal, lowMemory, thermalStatus, timestamp, powerConnected, total, free, advertised);
    }
    public boolean lowStorage() { return storageTotal > 0 && storageFree >= 0 && storageFree / (double) storageTotal < 0.10; }
    public boolean severeThermal() { return thermalStatus >= 3; }
}
