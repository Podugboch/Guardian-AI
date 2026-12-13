package com.guardian.ai;

import org.junit.Test;
import static org.junit.Assert.*;

public class MeasuredReviewTextTest {
    @Test public void recordsMeasuredChangeNotRepair() {
        String report = MeasuredReviewText.describe(1_900_000_000L, 5_400_000_000L, 100_000_000_000L);
        assertTrue(report.contains("+3.50 GB"));
        assertTrue(report.contains("Low storage remained"));
        assertTrue(report.contains("not proof of repair"));
    }
    @Test public void rejectsInvalidData() {
        assertTrue(MeasuredReviewText.describe(-1, 10, 100).contains("Invalid"));
        assertTrue(MeasuredReviewText.describe(10, 101, 100).contains("Invalid"));
    }
    @Test public void negativeChangeAndThreshold() {
        assertTrue(MeasuredReviewText.describe(20_000_000_000L, 10_000_000_000L, 100_000_000_000L).contains("-10.00 GB"));
        assertTrue(MeasuredReviewText.describe(20, 10, 100).contains("not below"));
    }
}
