package com.guardian.ai;

import org.junit.Test;
import static org.junit.Assert.*;

public class CapacityTextTest {
    private HealthSnapshot sample() {
        return new HealthSnapshot(37, 37.6, 2_300_000_000L, 112_600_000_000L,
            3_000_000_000L, 10_800_000_000L, false, 1, 1);
    }
    @Test public void retailDoesNotChangeDiagnosticValues() {
        HealthSnapshot h = sample().withDisplayCapacity(128_000_000_000L, 2_200_000_000L, 12_000_000_000L);
        assertEquals(112_600_000_000L, h.storageTotal);
        assertEquals(10_800_000_000L, h.memoryTotal);
        assertTrue(h.lowStorage());
        assertTrue(CapacityText.storage(h).contains("128.0 GB"));
        assertTrue(CapacityText.storage(h).contains("2.3 GB immediately available"));
        assertTrue(CapacityText.memory(h).contains("12.0 GB"));
        assertTrue(CapacityText.memory(h).contains("10.8 GB"));
    }
    @Test public void missingAdvertisedValuesAreNotGuessed() {
        assertTrue(CapacityText.storage(sample()).contains("capacity: unavailable"));
        assertTrue(CapacityText.memory(sample()).contains("Advertised RAM: unavailable"));
    }
    @Test public void rejectInconsistentDisplayValues() {
        HealthSnapshot h = sample().withDisplayCapacity(100, 101, 1);
        assertEquals(-1L, h.displayStorageFree);
        assertEquals(-1L, h.advertisedMemory);
    }
    @Test public void spokenUnits() {
        assertEquals("3.0 gigabytes 37 percent", VoiceQuality.spokenText("3.0 GB\n37%"));
    }
}
