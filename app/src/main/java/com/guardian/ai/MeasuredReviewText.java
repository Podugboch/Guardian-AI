package com.guardian.ai;

import java.util.Locale;

public final class MeasuredReviewText {
    private MeasuredReviewText() {}
    public static String describe(long before, long after, long total) {
        if (total <= 0 || before < 0 || after < 0 || before > total || after > total)
            return "Invalid saved measurement.";
        long change = after - before;
        return String.format(Locale.US, "Storage review: %.2f to %.2f GB immediately available; net %+.2f GB. %s Net change, not proof of repair.",
            before / 1e9, after / 1e9, change / 1e9,
            after / (double)total < 0.10 ? "Low storage remained." : "Space was not below the warning threshold.");
    }
}
