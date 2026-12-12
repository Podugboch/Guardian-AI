package com.guardian.ai;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.ToDoubleFunction;

/** Advisory comparisons, not a causal diagnosis or a continuous battery measurement. */
public final class DeviceBaseline {
    private DeviceBaseline() {}
    private static final long HOUR = 3_600_000L;
    private static final long DAY = 24 * HOUR;

    private static double median(List<Double> values) {
        List<Double> sorted = new ArrayList<>(values);
        Collections.sort(sorted);
        int n = sorted.size();
        return n % 2 == 1 ? sorted.get(n / 2) : (sorted.get(n / 2 - 1) + sorted.get(n / 2)) / 2;
    }
    private static double fraction(long free, long total) {
        return total > 0 && free >= 0 && free <= total ? (double) free / total : Double.NaN;
    }
    private static double temperature(HealthSnapshot h) {
        return h.batteryCelsius >= -40 && h.batteryCelsius <= 100 ? h.batteryCelsius : Double.NaN;
    }
    private static boolean validBattery(HealthSnapshot h) {
        return h.batteryPercent >= 0 && h.batteryPercent <= 100;
    }
    private static void compare(StringBuilder out, String label, List<HealthSnapshot> past,
            double current, ToDoubleFunction<HealthSnapshot> metric, double minimum, boolean high, String unit) {
        List<Double> values = new ArrayList<>();
        long first = Long.MAX_VALUE, last = Long.MIN_VALUE;
        for (HealthSnapshot h : past) {
            double value = metric.applyAsDouble(h);
            if (Double.isFinite(value)) {
                values.add(value); first = Math.min(first, h.timestamp); last = Math.max(last, h.timestamp);
            }
        }
        if (!Double.isFinite(current) || values.size() < 12 || last - first < 12 * HOUR) {
            out.append("\n").append(label).append(": insufficient comparable readings.");
            return;
        }
        double center = median(values);
        List<Double> deviations = new ArrayList<>();
        for (double v : values) deviations.add(Math.abs(v - center));
        double threshold = Math.max(minimum, 3 * 1.4826 * median(deviations));
        double difference = high ? current - center : center - current;
        out.append(String.format(Locale.US, "\n%s: current %.1f%s; median %.1f%s (%d readings). %s",
            label, current, unit, center, unit, values.size(), difference > threshold ?
                "Unusual reading; investigate." : "No deviation beyond the advisory threshold."));
    }
    public static String report(List<HealthSnapshot> history, HealthSnapshot current) {
        List<HealthSnapshot> past = new ArrayList<>();
        for (HealthSnapshot h : history)
            if (h.timestamp < current.timestamp && h.timestamp >= current.timestamp - 7 * DAY) past.add(h);
        past.sort(Comparator.comparingLong(h -> h.timestamp));
        List<HealthSnapshot> comparable = new ArrayList<>();
        if (current.powerConnected == 0 || current.powerConnected == 1)
            for (HealthSnapshot h : past) if (h.powerConnected == current.powerConnected) comparable.add(h);

        StringBuilder out = new StringBuilder("Personal baseline (advisory; usage load is not controlled).");
        compare(out, "Battery temperature", comparable, temperature(current), DeviceBaseline::temperature, 3, true, " C");
        compare(out, "Data filesystem free storage", past, 100 * fraction(current.storageFree, current.storageTotal),
            h -> 100 * fraction(h.storageFree, h.storageTotal), 5, false, "%");
        compare(out, "System-available memory", comparable, 100 * fraction(current.memoryFree, current.memoryTotal),
            h -> 100 * fraction(h.memoryFree, h.memoryTotal), 15, false, "%");
        List<HealthSnapshot> recent = new ArrayList<>();
        for (HealthSnapshot h : past) if (h.timestamp >= current.timestamp - DAY) recent.add(h);
        recent.add(current);
        double drop = 0, hours = 0;
        for (int i = 1; i < recent.size(); i++) {
            HealthSnapshot a = recent.get(i-1), z = recent.get(i);
            long elapsed = z.timestamp - a.timestamp;
            if (a.powerConnected == 0 && z.powerConnected == 0 && validBattery(a) && validBattery(z)
                    && elapsed >= 15 * 60_000L && elapsed <= 2 * HOUR && z.batteryPercent <= a.batteryPercent) {
                drop += a.batteryPercent - z.batteryPercent;
                hours += (double) elapsed / HOUR;
            }
        }
        if (hours >= 2) out.append(String.format(Locale.US,
            "\nObserved unplugged-endpoint battery decline: %.1f percentage points over %.1f sampled hours. Intermediate charging is unknown; not a verified discharge rate.", drop, hours));
        else out.append("\nBattery decline: insufficient unplugged-endpoint observations.");
        return out.append("\nThese signals do not identify a cause or prove a security threat.").toString();
    }
}
