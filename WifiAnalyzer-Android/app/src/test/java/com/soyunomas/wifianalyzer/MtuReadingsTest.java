package com.soyunomas.wifianalyzer;

import java.net.SocketException;
import org.junit.Test;
import static org.junit.Assert.*;

public class MtuReadingsTest {
    @Test public void configuredMtuWinsWithoutReadingAnotherInterface() {
        MtuReadings.Reading actual = MtuReadings.interfaceMtu(1400, "wlan0", ignored -> {
            throw new AssertionError("unexpected kernel fallback");
        });
        assertEquals(1400, actual.bytes);
        assertEquals(MtuReadings.Source.LINK_PROPERTIES, actual.source);
    }

    @Test public void defaultMtuReadsOnlyTheSelectedWifiInterface() {
        MtuReadings.Reading actual = MtuReadings.interfaceMtu(0, "wlan1", name -> {
            assertEquals("wlan1", name);
            return 1500;
        });
        assertEquals(1500, actual.bytes);
        assertEquals(MtuReadings.Source.KERNEL_INTERFACE, actual.source);
        assertEquals(1472, MtuReadings.ipv4EchoPayload(actual.bytes));
    }

    @Test public void inaccessibleKernelInterfaceNeverBecomesAGuessedDefault() {
        MtuReadings.Reading actual = MtuReadings.interfaceMtu(0, "wlan0", ignored -> {
            throw new SocketException("synthetic restricted interface");
        });
        assertEquals(0, actual.bytes);
        assertEquals(MtuReadings.Source.UNAVAILABLE, actual.source);
        assertEquals(-1, MtuReadings.ipv4EchoPayload(actual.bytes));
    }

    @Test public void missingInterfaceNameDoesNotProbeAnotherNetwork() {
        MtuReadings.Reading actual = MtuReadings.interfaceMtu(0, null, ignored -> {
            throw new AssertionError("no other interface should be read");
        });
        assertEquals(MtuReadings.Source.UNAVAILABLE, actual.source);
        assertFalse(MtuReadings.usableInterface("-M"));
    }

    @Test public void distinguishesDfReplyFromTimeoutUnsupportedAndFragmentation() {
        assertEquals(MtuReadings.Probe.REPLIED, MtuReadings.classify(
                "1480 bytes from 192.0.2.1: icmp_seq=1 ttl=61 time=5.1 ms"));
        assertEquals(MtuReadings.Probe.INCONCLUSIVE, MtuReadings.classify(
                "1 packets transmitted, 0 received, 100% packet loss"));
        assertEquals(MtuReadings.Probe.UNSUPPORTED, MtuReadings.classify("ping: bad option -M"));
        assertEquals(MtuReadings.Probe.UNSUPPORTED, MtuReadings.classify("ping: cannot bind wlan0: Operation not permitted"));
        assertEquals(MtuReadings.Probe.TOO_LARGE, MtuReadings.classify("ping: local error: Message too long, mtu=1492"));
        assertEquals(MtuReadings.Probe.TOO_LARGE, MtuReadings.classify(
                "From 192.0.2.1 icmp_seq=1 Frag needed and DF set (mtu = 1400)"));
    }
}
