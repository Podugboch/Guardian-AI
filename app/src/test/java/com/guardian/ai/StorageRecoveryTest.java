package com.guardian.ai;

import org.junit.Test;
import static org.junit.Assert.*;

public class StorageRecoveryTest {
    private static final long NOW = 100_000_000L, TOTAL = 100_000_000_000L;
    private HealthSnapshot sample(long free, long total, long time) {
        return new HealthSnapshot(72, 32.0, free, total, 3, 8, false, 0, time);
    }
    @Test public void increasedSpaceStillLow() {
        StorageRecovery.Result r = StorageRecovery.compare(sample(1_900_000_000L,TOTAL,NOW-1000),
            sample(3_000_000_000L,TOTAL,NOW),NOW);
        assertEquals(StorageRecovery.Outcome.IMPROVED,r.outcome);
        assertEquals(1_100_000_000L,r.changeBytes);
        assertTrue(r.lowStorage);
        assertTrue(r.report().contains("not proof"));
    }
    @Test public void crossingWarningThreshold() {
        StorageRecovery.Result r = StorageRecovery.compare(sample(1_900_000_000L,TOTAL,NOW-1000),
            sample(10_000_000_000L,TOTAL,NOW),NOW);
        assertFalse(r.lowStorage);
        assertTrue(r.report().contains("no longer below"));
    }
    @Test public void noMaterialChange() {
        assertEquals(StorageRecovery.Outcome.NO_MATERIAL_CHANGE,StorageRecovery.compare(
            sample(2_000_000_000L,TOTAL,NOW-1000),sample(2_001_000_000L,TOTAL,NOW),NOW).outcome);
    }
    @Test public void decrease() {
        assertEquals(StorageRecovery.Outcome.DECREASED,StorageRecovery.compare(
            sample(2_000_000_000L,TOTAL,NOW-1000),sample(1_000_000_000L,TOTAL,NOW),NOW).outcome);
    }
    @Test public void invalidComparisons() {
        HealthSnapshot before = sample(2_000_000_000L,TOTAL,NOW-1000);
        for (HealthSnapshot after : new HealthSnapshot[]{null,sample(-1,TOTAL,NOW),
                sample(3_000_000_000L,TOTAL+1,NOW),sample(3_000_000_000L,TOTAL,NOW-1000),
                sample(3_000_000_000L,TOTAL,NOW+1)}) {
            assertEquals(StorageRecovery.Outcome.UNKNOWN,StorageRecovery.compare(before,after,NOW).outcome);
        }
        assertEquals(StorageRecovery.Outcome.UNKNOWN,StorageRecovery.compare(
            sample(2_000_000_000L,TOTAL,NOW-StorageRecovery.MAX_AGE_MS-1),sample(3_000_000_000L,TOTAL,NOW),NOW).outcome);
    }
    @Test public void retailCapacityDoesNotInfluenceComparison() {
        HealthSnapshot before = sample(2_000_000_000L,TOTAL,NOW-1000).withDisplayCapacity(128L*1073741824, 3_000_000_000L, -1);
        HealthSnapshot after = sample(3_000_000_000L,TOTAL,NOW).withDisplayCapacity(128L*1073741824, 6_000_000_000L, -1);
        assertEquals(1_000_000_000L,StorageRecovery.compare(before,after,NOW).changeBytes);
    }
}
