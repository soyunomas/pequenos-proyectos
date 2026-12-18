package com.soyunomas.wifianalyzer;

import org.junit.Test;
import static org.junit.Assert.*;

public class GuestIsolationProtocolTest {
    @Test public void acceptsOnlyPrivatePeerOnCurrentSubnet() {
        assertTrue(GuestIsolationProtocol.allowedPeer("192.168.10.2", 24, "192.168.10.8"));
        assertTrue(GuestIsolationProtocol.allowedPeer("100.64.10.1", 23, "100.64.11.9"));
        assertFalse(GuestIsolationProtocol.allowedPeer("192.168.10.2", 24, "192.168.11.8"));
        assertFalse(GuestIsolationProtocol.allowedPeer("192.168.10.2", 24, "192.168.10.2"));
        assertFalse(GuestIsolationProtocol.allowedPeer("192.168.10.2", 24, "192.168.10.255"));
        assertFalse(GuestIsolationProtocol.allowedPeer("192.168.10.2", 24, "192.168.10.0"));
        assertFalse(GuestIsolationProtocol.allowedPeer("192.168.10.2", 1, "8.8.8.8"));
        assertFalse(GuestIsolationProtocol.allowedPeer("192.168.10.2", 24, "localhost"));
    }

    @Test public void handshakeTiesInternetObservationToMatchedPeer() {
        byte[] request = GuestIsolationProtocol.request("12345678", true);
        assertEquals(Boolean.TRUE, GuestIsolationProtocol.readRequest(request, "12345678"));
        assertNull(GuestIsolationProtocol.readRequest(request, "12345679"));
        assertNull(GuestIsolationProtocol.readRequest(new byte[]{1, 2}, "12345678"));
        byte[] response = GuestIsolationProtocol.response(false);
        assertEquals(Boolean.FALSE, GuestIsolationProtocol.readResponse(response));
        response[0] = 0;
        assertNull(GuestIsolationProtocol.readResponse(response));
    }

    @Test public void distinguishesConfirmedConnectionFromSuspectedIsolation() {
        assertEquals(GuestIsolationProtocol.Finding.PEER_CONNECTED,
                GuestIsolationProtocol.finding(true, false, false));
        assertEquals(GuestIsolationProtocol.Finding.POSSIBLE_ISOLATION,
                GuestIsolationProtocol.finding(false, true, true));
        assertEquals(GuestIsolationProtocol.Finding.INCONCLUSIVE,
                GuestIsolationProtocol.finding(false, true, false));
    }
}
