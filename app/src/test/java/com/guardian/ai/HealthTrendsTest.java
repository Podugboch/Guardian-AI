package com.guardian.ai;

import org.junit.Test;
import java.util.Arrays;
import java.util.Collections;
import static org.junit.Assert.*;

public class HealthTrendsTest {
    private HealthSnapshot sample(long time, int battery, long free, int thermal, boolean pressure) {
        return new HealthSnapshot(battery, 35, free, 10_000_000_000L, 1, 8, pressure, thermal, time);
    }
    @Test public void emptyHistory() {
        assertTrue(HealthTrends.report(Collections.emptyList()).contains("No saved"));
    }
    @Test public void measuredTrend() {
        String report = HealthTrends.report(Arrays.asList(sample(1000, 90, 8_000_000_000L, 0, false),
            sample(1801000, 70, 7_000_000_000L, 3, true)));
        assertTrue(report.contains("90% to 70%"));
        assertTrue(report.contains("-1.00 GB"));
        assertTrue(report.contains("1 of 2 valid readings"));
        assertTrue(report.contains("not a drain rate"));
    }
    @Test public void insufficientAndUnknown() {
        String report = HealthTrends.report(Arrays.asList(sample(1000, -1, -1, -1, false),
            sample(2000, 70, 8, 0, false)));
        assertTrue(report.contains("Battery trend: insufficient"));
        assertTrue(report.contains("Storage trend: insufficient"));
        assertTrue(report.contains("0 of 1 valid readings"));
    }
}
