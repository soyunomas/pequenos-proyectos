package com.soyunomas.wifianalyzer;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;

/** Small, fixed-size session handshake; no discovery or data transfer. */
final class GuestIsolationProtocol {
    static final int REQUEST_SIZE = 13;
    static final int REPLY_SIZE = 5;
    static final int ACK = 0x7f;
    private static final byte[] REQUEST = {'N','S','G','1'};
    private static final byte[] RESPONSE = {'N','S','G','2'};

    enum Finding { PEER_CONNECTED, POSSIBLE_ISOLATION, INCONCLUSIVE }

    private GuestIsolationProtocol() {}

    static boolean validCode(String code) {
        return code != null && code.matches("[0-9]{8}");
    }

    static byte[] request(String code, boolean httpsObserved) {
        if (!validCode(code)) throw new IllegalArgumentException("Invalid code");
        byte[] frame = Arrays.copyOf(REQUEST, REQUEST_SIZE);
        System.arraycopy(code.getBytes(StandardCharsets.US_ASCII), 0, frame, 4, 8);
        frame[12] = (byte)(httpsObserved ? 1 : 0);
        return frame;
    }

    static byte[] response(boolean httpsObserved) {
        byte[] frame = Arrays.copyOf(RESPONSE, REPLY_SIZE);
        frame[4] = (byte)(httpsObserved ? 1 : 0);
        return frame;
    }

    static Boolean readRequest(byte[] frame, String code) {
        if (!validCode(code) || frame.length != REQUEST_SIZE || !magic(frame, REQUEST)
                || !MessageDigest.isEqual(Arrays.copyOfRange(frame, 4, 12),
                       code.getBytes(StandardCharsets.US_ASCII))) return null;
        return internetBit(frame[12]);
    }

    static Boolean readResponse(byte[] frame) {
        if (frame.length != REPLY_SIZE || !magic(frame, RESPONSE)) return null;
        return internetBit(frame[4]);
    }

    private static boolean magic(byte[] data, byte[] prefix) {
        return Arrays.equals(Arrays.copyOf(data, prefix.length), prefix);
    }

    private static Boolean internetBit(byte value) {
        return value == 0 ? Boolean.FALSE : value == 1 ? Boolean.TRUE : null;
    }

    static Finding finding(boolean peerConnected, boolean thisInternet, boolean peerInternet) {
        if (peerConnected) return Finding.PEER_CONNECTED;
        return thisInternet && peerInternet ? Finding.POSSIBLE_ISOLATION : Finding.INCONCLUSIVE;
    }

    static boolean allowedPeer(String own, int prefix, String other) {
        long a = ipv4(own), b = ipv4(other);
        if (!privateIp(a) || !privateIp(b) || a == b || prefix < 1 || prefix > 31) return false;
        long host = (1L << (32 - prefix)) - 1;
        if ((a & ~host) != (b & ~host)) return false;
        return prefix == 31 || (b & host) != 0 && (b & host) != host;
    }

    static boolean privateIpv4(String text) {
        return privateIp(ipv4(text));
    }

    private static boolean privateIp(long n) {
        return n >= 0 && ((n >>> 24) == 10 || (n >>> 20) == 0xac1
                || (n >>> 16) == 0xc0a8 || (n >>> 22) == 0x191);
    }

    private static long ipv4(String text) {
        if (text == null) return -1;
        String[] parts = text.split("\\.", -1);
        if (parts.length != 4) return -1;
        long addr = 0;
        for (String part : parts) {
            if (!part.matches("(?:0|[1-9][0-9]{0,2})")) return -1;
            int n = Integer.parseInt(part);
            if (n > 255) return -1;
            addr = (addr << 8) | n;
        }
        return addr;
    }
}
