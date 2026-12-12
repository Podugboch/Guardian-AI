package com.guardian.ai;

import java.util.Locale;

public final class CapacityText {
    private CapacityText() {}
    private static final long GIB = 1_073_741_824L;
    static String gb(long n) {
        return n < 0 ? "unavailable" : String.format(Locale.US, "%.1f GB", n / 1_000_000_000.0);
    }
    static String gib(long n) {
        return n < 0 ? "unavailable" : String.format(Locale.US, "%.1f GiB", n / (double) GIB);
    }
    // Exact whole binary capacities lead with GiB; decimal capacities are never reinterpreted.
    static boolean binaryCapacity(long n) { return n > 0 && n % GIB == 0 && n % 1_000_000_000L != 0; }
    static String capacity(long n) {
        if (n <= 0) return "unavailable";
        return binaryCapacity(n) ? gib(n) + " (" + gb(n) + ")" : gb(n) + " (" + gib(n) + ")";
    }
    static String volumeAmount(long n, long total) { return binaryCapacity(total) ? gib(n) : gb(n); }
    static boolean validPair(long free, long total) { return total > 0 && free >= 0 && free <= total; }
    static String displayUsage(HealthSnapshot h) {
        if (!validPair(h.displayStorageFree, h.retailStorageTotal)) return "Device-level usage unavailable.";
        long used = h.retailStorageTotal - h.displayStorageFree;
        return volumeAmount(used, h.retailStorageTotal) + " used estimate (" +
            String.format(Locale.US, "%.1f%%", 100.0 * used / h.retailStorageTotal) +
            "); " + volumeAmount(h.displayStorageFree, h.retailStorageTotal) +
            " available including reclaimable cache.";
    }
    public static String storage(HealthSnapshot h) {
        StringBuilder out = new StringBuilder("Device storage capacity: ").append(capacity(h.retailStorageTotal))
            .append(" (Android storage API). ").append(displayUsage(h));
        out.append(" Data filesystem: ").append(gb(h.storageFree)).append(" immediately available of ")
           .append(gb(h.storageTotal)).append(".");
        if (h.lowStorage()) out.append(" Less than 10% of the data filesystem remains. Review large files in Android storage settings.");
        return out.toString();
    }
    public static String memory(HealthSnapshot h) {
        return "Android-reported advertised RAM (not independently verified): " + capacity(h.advertisedMemory) +
            ". Physical installed RAM: not independently verified. System-accessible RAM: " +
            gb(h.memoryTotal) + " (" + gib(h.memoryTotal) + "). System-available RAM: " + gb(h.memoryFree) +
            "." + (h.memoryTotal <= 0 ? " Memory pressure unavailable." : h.lowMemory ?
            " Android reports memory pressure." : " Android is not reporting low memory.") +
            " Device settings may use different memory accounting.";
    }
    public static String compact(HealthSnapshot h) {
        String storage = h.retailStorageTotal > 0 ? capacity(h.retailStorageTotal) + " device capacity" :
            gb(h.storageTotal) + " data filesystem capacity";
        return "Battery: " + (h.batteryPercent < 0 ? "unavailable" : h.batteryPercent + "%") +
            "\nStorage: " + storage +
            "\n" + gb(h.storageFree) + " immediately free" +
            "\nRAM: " + gb(h.memoryFree) + " system-available of " + gb(h.memoryTotal) + " system-accessible" +
            "\nPhysical RAM capacity: unverified (see Details)" +
            (h.lowStorage() ? "\nLow storage — review files." : "");
    }
}
