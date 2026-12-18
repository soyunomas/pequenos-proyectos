package com.soyunomas.wifianalyzer;

import org.junit.Test;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import static org.junit.Assert.*;

public class ChannelMathTest {
    @Test public void frequenciesHaveCorrectBandsAndChannels() {
        assertEquals(1, ChannelMath.channel(2412));
        assertEquals(11, ChannelMath.channel(2462));
        assertEquals(14, ChannelMath.channel(2484));
        assertEquals(36, ChannelMath.channel(5180));
        assertEquals(5, ChannelMath.channel(5975));
        assertEquals(2, ChannelMath.channel(5935));
        assertEquals(ChannelMath.BAND_6, ChannelMath.band(6055));
    }

    @Test public void noNeighboursMeansAllChannelsScoreMaximum() {
        List<ChannelMath.Recommendation> result =
                ChannelMath.recommendations(Collections.emptyList(), ChannelMath.BAND_24);
        assertEquals(3, result.size());
        assertEquals(100, result.get(0).score);
        assertEquals(1, result.get(0).channel);
    }

    @Test public void busyChannelIsPenalized() {
        List<ChannelMath.Recommendation> result = ChannelMath.recommendations(
                Arrays.asList(new ChannelMath.Observation(2412, -40, 20),
                              new ChannelMath.Observation(2417, -55, 20)), ChannelMath.BAND_24);
        assertEquals(6, result.get(0).channel); // 6 and 11 tie; stable ordering picks 6
        assertTrue(result.get(0).score > result.get(result.size() - 1).score);
    }

    private static ChannelMath.Recommendation recommendation(NetworkEntry entry, int channel) {
        for (ChannelMath.Recommendation result : ChannelMath.recommendations(
                Collections.singletonList(entry.observation()), entry.band)) {
            if (result.channel == channel) return result;
        }
        throw new AssertionError("Missing channel " + channel);
    }

    @Test public void wideChannelUsesReportedCenterWithoutChangingPrimaryChannel() {
        NetworkEntry entry = new NetworkEntry("Test", "aa", "WPA2", "Wi-Fi 5",
                5240, -45, 80, false, 5210, 0, false);
        assertEquals(48, entry.channel);
        assertEquals(5210, entry.segments.get(0).mhz);
        ChannelMath.Recommendation channel36 = recommendation(entry, 36);
        assertEquals(1, channel36.conflicts);
        assertTrue(channel36.score < 100);
    }

    @Test public void nonContiguousChannelUsesBothSegmentsButLeavesTheGapFree() {
        NetworkEntry entry = new NetworkEntry("Test", "bb", "WPA2", "Wi-Fi 5",
                5180, -45, 160, false, 5210, 5530, true);
        assertEquals(2, entry.segments.size());
        assertEquals(80, entry.segments.get(1).width);
        assertEquals(1, recommendation(entry, 36).conflicts);
        assertEquals(1, recommendation(entry, 100).conflicts);
        assertEquals(0, recommendation(entry, 60).conflicts);
    }

    @Test public void missingWideCenterFallsBackToKnownPrimaryOnly() {
        NetworkEntry entry = new NetworkEntry("Test", "cc", "WPA2", "Wi-Fi 5",
                5240, -45, 80, false, 0, 0, false);
        assertEquals(1, entry.segments.size());
        assertEquals(5240, entry.segments.get(0).mhz);
        assertEquals(20, entry.segments.get(0).width);
    }

    @Test public void sixGhzUltraWideChannelKeepsItsWidthAndReportedCenter() {
        NetworkEntry entry = new NetworkEntry("Test", "dd", "WPA3", "Wi-Fi 7",
                5955, -45, 320, false, 6105, 0, false);
        assertEquals(1, entry.channel);
        assertEquals(6105, entry.segments.get(0).mhz);
        assertEquals(320, entry.segments.get(0).width);
        assertEquals(1, recommendation(entry, 53).conflicts);
    }

    @Test public void strengthIsClamped() {
        assertEquals(100, ChannelMath.quality(-25));
        assertEquals(0, ChannelMath.quality(-110));
        assertEquals(60, ChannelMath.quality(-70));
    }

    @Test public void csvEscapesQuotesAndFormulas() {
        NetworkEntry item = new NetworkEntry("=2+\"3", "aa:bb", "WPA2", "Wi-Fi 5", 5180, -61, 80, false);
        String result = CsvExport.render(Collections.singletonList(item));
        assertTrue(result.contains("\"'=2+\"\"3\""));
        assertTrue(result.startsWith("SSID,BSSID"));
    }
}
