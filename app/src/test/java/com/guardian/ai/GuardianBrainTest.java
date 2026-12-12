package com.guardian.ai;

import org.junit.Test;
import static org.junit.Assert.*;

public class GuardianBrainTest {
    private HealthSnapshot sample(long free, long total, int thermal) {
        return new HealthSnapshot(42, 35.5, free, total, 2_000_000_000L, 8_000_000_000L, false, thermal, 1);
    }
    @Test public void lowStorageThreshold() {
        assertTrue(sample(9, 100, 0).lowStorage());
        assertFalse(sample(10, 100, 0).lowStorage());
        assertFalse(sample(-1, 100, 0).lowStorage());
        assertFalse(sample(0, 0, 0).lowStorage());
    }
    @Test public void thermalThreshold() {
        assertFalse(sample(50, 100, -1).severeThermal());
        assertFalse(sample(50, 100, 2).severeThermal());
        assertTrue(sample(50, 100, 3).severeThermal());
    }
    @Test public void groundedBatteryAndFollowup() {
        GuardianBrain brain = new GuardianBrain();
        HealthSnapshot h = sample(50, 100, 0);
        assertTrue(brain.answer("How is my battery?", h).contains("42%"));
        assertTrue(brain.answer("What can I do?", h).contains("cannot attribute drain"));
    }
    @Test public void noUnverifiedSecurityClaims() {
        assertTrue(new GuardianBrain().answer("Is my phone infected with malware?", sample(50, 100, 0)).contains("cannot verify"));
    }
    @Test public void unknownBatteryIsNotZero() {
        HealthSnapshot h = new HealthSnapshot(-1, Double.NaN, 0, 0, -1, -1, false, -1, 0);
        assertTrue(new GuardianBrain().answer("battery", h).contains("unavailable"));
    }
}
