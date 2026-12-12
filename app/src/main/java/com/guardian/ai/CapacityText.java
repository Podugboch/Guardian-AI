package com.guardian.ai;

import java.util.Locale;

public final class CapacityText {
    private CapacityText() {}
    static String gb(long n) {
        return n < 0 ? "unavailable" : String.format(Locale.US, "%.1f GB", n / 1_000_000_000.0);
    }
    static String gib(long n) {
        return n < 0 ? "unavailable" : String.format(Locale.US, "%.1f GiB", n / 1_073_741_824.0);
    }
    public static String storage(HealthSnapshot h) {
        StringBuilder out = new StringBuilder("Device storage capacity: ").append(gb(h.retailStorageTotal)).append(".");
        if (h.displayStorageFree >= 0) {
            out.append(" Display available (includes reclaimable cache): ").append(gb(h.displayStorageFree)).append(".");
        }
        out.append(" Data filesystem: ").append(gb(h.storageFree)).append(" immediately available of ")
           .append(gb(h.storageTotal)).append(".");
        if (h.lowStorage()) out.append(" Less than 10% of the data filesystem remains. Review large files in Android storage settings.");
        return out.toString();
    }
    public static String memory(HealthSnapshot h) {
        return "Advertised RAM: " + gb(h.advertisedMemory) + ". System-accessible RAM: " +
            gb(h.memoryTotal) + " (" + gib(h.memoryTotal) + "). System-available RAM: " + gb(h.memoryFree) +
            "." + (h.memoryTotal <= 0 ? " Memory pressure unavailable." : h.lowMemory ?
            " Android reports memory pressure." : " Android is not reporting low memory.") +
            " Samsung and other device settings may count memory differently.";
    }
    public static String compact(HealthSnapshot h) {
        String storage = h.retailStorageTotal > 0 ? gb(h.retailStorageTotal) + " device capacity" :
            gb(h.storageTotal) + " data filesystem capacity";
        String ram = h.advertisedMemory > 0 ? gb(h.advertisedMemory) + " advertised" :
            gb(h.memoryTotal) + " system-accessible";
        return "Battery: " + (h.batteryPercent < 0 ? "unavailable" : h.batteryPercent + "%") +
            "\nStorage: " + gb(h.storageFree) + " immediately free / " + storage +
            "\nRAM: " + gb(h.memoryFree) + " system-available; " + ram +
            (h.lowStorage() ? "\nLow storage — review files." : "");
    }
}
