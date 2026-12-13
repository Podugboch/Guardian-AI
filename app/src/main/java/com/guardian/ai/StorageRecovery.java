package com.guardian.ai;

import java.util.Locale;

/** Pure storage comparison. Uses matching filesystem bytes, never retail capacity or inferred deletion. */
public final class StorageRecovery {
    private StorageRecovery() {}
    public static final long MAX_AGE_MS = 30 * 60_000L;
    public static final long MATERIAL_CHANGE_BYTES = 10_000_000L;
    public enum Outcome { IMPROVED, NO_MATERIAL_CHANGE, DECREASED, UNKNOWN }

    public static boolean valid(HealthSnapshot h) {
        return h != null && h.storageTotal > 0 && h.storageFree >= 0 && h.storageFree <= h.storageTotal;
    }
    public static boolean fresh(HealthSnapshot h, long now) {
        return valid(h) && h.timestamp > 0 && now >= h.timestamp && now - h.timestamp <= MAX_AGE_MS;
    }
    public static final class Result {
        public final Outcome outcome;
        public final long beforeBytes, afterBytes, changeBytes;
        public final boolean lowStorage;
        private Result(Outcome outcome, long before, long after, boolean lowStorage) {
            this.outcome = outcome; this.beforeBytes = before; this.afterBytes = after;
            this.changeBytes = outcome == Outcome.UNKNOWN ? 0 : after - before;
            this.lowStorage = lowStorage;
        }
        public String report() {
            if (outcome == Outcome.UNKNOWN)
                return "Unable to compare reliable readings. Start a new review. No repair is verified.";
            String change = String.format(Locale.US, "%+.2f GB (%+,d bytes)", changeBytes / 1e9, changeBytes);
            String observation;
            switch (outcome) {
                case IMPROVED: observation = "Available storage increased."; break;
                case DECREASED: observation = "Available storage decreased."; break;
                default: observation = "No material change in available storage."; break;
            }
            return observation + "\nBefore: " + CapacityText.gb(beforeBytes) +
                "\nAfter: " + CapacityText.gb(afterBytes) + "\nNet observed change: " + change +
                "\n" + (lowStorage ? "Low storage warning remains." : "Available filesystem space is no longer below the 10% warning threshold.") +
                "\nThis is a measured net change, not proof of which files were removed or what caused it. Guardian did not delete files.";
        }
    }
    public static Result compare(HealthSnapshot before, HealthSnapshot after, long now) {
        if (!fresh(before, now) || !fresh(after, now) || after.timestamp <= before.timestamp ||
                after.storageTotal != before.storageTotal)
            return new Result(Outcome.UNKNOWN, -1, -1, false);
        long delta = after.storageFree - before.storageFree;
        Outcome result = delta >= MATERIAL_CHANGE_BYTES ? Outcome.IMPROVED :
            delta <= -MATERIAL_CHANGE_BYTES ? Outcome.DECREASED : Outcome.NO_MATERIAL_CHANGE;
        return new Result(result, before.storageFree, after.storageFree, after.lowStorage());
    }
}
