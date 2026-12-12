package com.guardian.ai;

import org.junit.Test;
import java.util.ArrayList;
import java.util.List;
import static org.junit.Assert.*;

public class DeviceBaselineTest {
    static final long H = 3_600_000L, NOW = 100 * H;
    static HealthSnapshot sample(long time, double temp, int power, int battery) {
        return new HealthSnapshot(battery, temp, 80, 100, 4, 8, false, 0, time, power);
    }
    static List<HealthSnapshot> baseline(int power) {
        List<HealthSnapshot> list = new ArrayList<>();
        for (int i=14; i>=1; i--) list.add(sample(NOW-i*H, 30, power, 80));
        return list;
    }
    @Test public void unusualTemperature() {
        String report = DeviceBaseline.report(baseline(0), sample(NOW, 40, 0, 70));
        assertTrue(report.contains("Battery temperature: current 40.0 C; median 30.0 C"));
        assertTrue(report.contains("Unusual reading"));
    }
    @Test public void differentPowerStateNotCompared() {
        assertTrue(DeviceBaseline.report(baseline(1), sample(NOW, 40, 0, 70))
            .contains("Battery temperature: insufficient comparable readings"));
    }
    @Test public void unknownAndFutureNotCompared() {
        List<HealthSnapshot> samples = baseline(-1);
        samples.add(sample(NOW+H, 40, 0, 70));
        assertTrue(DeviceBaseline.report(samples, sample(NOW, 40, -1, 70))
            .contains("Battery temperature: insufficient comparable readings"));
    }
    @Test public void chargingNotCountedAsUnplugged() {
        assertTrue(DeviceBaseline.report(baseline(1), sample(NOW, 40, 1, 70))
            .contains("Battery decline: insufficient"));
    }
    @Test public void declineCaveat() {
        assertTrue(DeviceBaseline.report(baseline(0), sample(NOW, 30, 0, 70))
            .contains("not a verified discharge rate"));
    }
}
