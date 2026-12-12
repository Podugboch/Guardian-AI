package com.guardian.ai

import org.junit.Assert.assertEquals
import org.junit.Test

class KotlinDeviceMonitorTest {
    @Test fun batteryConversion() {
        assertEquals(50, KotlinDeviceMonitor.batteryPercent(1, 2))
        assertEquals(0, KotlinDeviceMonitor.batteryPercent(0, 100))
        assertEquals(-1, KotlinDeviceMonitor.batteryPercent(0, 0))
        assertEquals(-1, KotlinDeviceMonitor.batteryPercent(101, 100))
        assertEquals(-1, KotlinDeviceMonitor.batteryPercent(-1, 100))
    }
}
