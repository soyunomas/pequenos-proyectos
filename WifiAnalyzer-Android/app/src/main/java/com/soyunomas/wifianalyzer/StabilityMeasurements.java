package com.soyunomas.wifianalyzer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

final class StabilityMeasurements {
    private StabilityMeasurements() {}

    static final class Summary {
        final int count;
        final double median;
        final long p95;
        Summary(int count, double median, long p95) {
            this.count = count;
            this.median = median;
            this.p95 = p95;
        }
    }

    static Summary summarize(List<Long> measured) {
        if (measured.isEmpty()) return new Summary(0, Double.NaN, -1);
        ArrayList<Long> ordered = new ArrayList<>(measured);
        Collections.sort(ordered);
        int n = ordered.size();
        double median = n % 2 == 0 ? ordered.get(n / 2 - 1) / 2.0 + ordered.get(n / 2) / 2.0
                : ordered.get(n / 2);
        return new Summary(n, median, ordered.get((int) Math.ceil(n * 0.95) - 1));
    }

    static boolean overlapsTransfer(long responseMillis, long bytesAfter, long bytesBefore) {
        return responseMillis >= 0 && bytesAfter > bytesBefore;
    }

    static boolean changed(String previous, String current) {
        return previous != null && current != null && !previous.equals(current);
    }
}
