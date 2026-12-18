package com.soyunomas.wifianalyzer;

import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;
import static org.junit.Assert.*;

public class StabilityMeasurementsTest {
    @Test public void medianAndP95UseActualOrderedSamples() {
        StabilityMeasurements.Summary result =
                StabilityMeasurements.summarize(Arrays.asList(100L, 7L, 23L, 12L, 35L, 13L));
        assertEquals(6, result.count);
        assertEquals(18.0, result.median, 0.0001);
        assertEquals(100L, result.p95);
    }

    @Test public void emptySamplesHaveNoReportedTimings() {
        StabilityMeasurements.Summary result = StabilityMeasurements.summarize(Collections.emptyList());
        assertEquals(0, result.count);
        assertTrue(Double.isNaN(result.median));
        assertEquals(-1L, result.p95);
    }

    @Test public void onlySuccessfulProbesCoincidingWithDataAreLoadSamples() {
        assertTrue(StabilityMeasurements.overlapsTransfer(15, 4096, 2048));
        assertFalse(StabilityMeasurements.overlapsTransfer(15, 4096, 4096));
        assertFalse(StabilityMeasurements.overlapsTransfer(-1, 4096, 1));
    }

    @Test public void routeAndAccessPointChangesAreReportedWithoutInventingMissingValues() {
        assertTrue(StabilityMeasurements.changed("10.2.0.1", "10.3.0.1"));
        assertFalse(StabilityMeasurements.changed("10.2.0.1", "10.2.0.1"));
        assertFalse(StabilityMeasurements.changed("10.2.0.1", null));
    }
}
