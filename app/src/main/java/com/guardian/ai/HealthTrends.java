package com.guardian.ai;

import java.util.List;
import java.util.Locale;

public final class HealthTrends {
    private HealthTrends() {}
    public static String report(List<HealthSnapshot> samples) {
        if (samples.isEmpty()) return "No saved health readings in the last 24 hours.";
        int batteryFirst = -1, batteryLast = -1, thermal = 0, hot = 0, memory = 0, pressure = 0;
        long batteryStart = 0, batteryEnd = 0, storageFirst = -1, storageLast = -1;
        long storageStart = 0, storageEnd = 0;
        for (HealthSnapshot h : samples) {
            if (h.batteryPercent >= 0 && h.batteryPercent <= 100) {
                if (batteryFirst < 0) { batteryFirst = h.batteryPercent; batteryStart = h.timestamp; }
                batteryLast = h.batteryPercent; batteryEnd = h.timestamp;
            }
            if (h.storageTotal > 0 && h.storageFree >= 0 && h.storageFree <= h.storageTotal) {
                if (storageFirst < 0) { storageFirst = h.storageFree; storageStart = h.timestamp; }
                storageLast = h.storageFree; storageEnd = h.timestamp;
            }
            if (h.thermalStatus >= 0 && h.thermalStatus <= 6) { thermal++; if (h.severeThermal()) hot++; }
            if (h.memoryTotal > 0) { memory++; if (h.lowMemory) pressure++; }
        }
        StringBuilder out = new StringBuilder("Last 24 hours: ").append(samples.size()).append(" saved readings.");
        if (batteryFirst >= 0 && batteryEnd - batteryStart >= 30 * 60_000L)
            out.append("\nBattery level: ").append(batteryFirst).append("% to ").append(batteryLast)
               .append("% (net change, not a drain rate; charging may have occurred).");
        else out.append("\nBattery trend: insufficient readings over at least 30 minutes.");
        if (storageFirst >= 0 && storageEnd - storageStart >= 30 * 60_000L)
            out.append(String.format(Locale.US, "\nData filesystem free storage change: %+.2f GB.", (storageLast-storageFirst)/1_000_000_000.0));
        else out.append("\nStorage trend: insufficient readings over at least 30 minutes.");
        out.append("\nSevere thermal stress: ").append(hot).append(" of ").append(thermal).append(" valid readings.");
        out.append("\nSystem memory pressure: ").append(pressure).append(" of ").append(memory).append(" valid readings.");
        return out.append("\nSampled observations are not continuous measurements and cannot establish a cause or malware status.").toString();
    }
}
