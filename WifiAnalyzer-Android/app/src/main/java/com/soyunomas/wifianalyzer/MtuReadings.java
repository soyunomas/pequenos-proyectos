package com.soyunomas.wifianalyzer;

import java.net.SocketException;
import java.util.Locale;
import java.util.regex.Pattern;

final class MtuReadings {
    private static final Pattern REPLY = Pattern.compile("(?im)^\\s*\\d+ bytes from .+\\b(?:icmp_seq|seq)=");
    private MtuReadings() {}

    enum Source { LINK_PROPERTIES, KERNEL_INTERFACE, UNAVAILABLE }
    enum Probe { REPLIED, UNSUPPORTED, TOO_LARGE, INCONCLUSIVE }
    interface InterfaceMtu {
        int read(String name) throws SocketException;
    }

    static final class Reading {
        final int bytes;
        final Source source;
        Reading(int bytes, Source source) {
            this.bytes = bytes;
            this.source = source;
        }
    }

    static boolean usableInterface(String name) {
        return name != null && name.matches("[A-Za-z0-9][A-Za-z0-9_.-]{0,31}");
    }

    static Reading interfaceMtu(int configured, String interfaceName, InterfaceMtu kernel) {
        if (configured > 0) return new Reading(configured, Source.LINK_PROPERTIES);
        if (usableInterface(interfaceName)) {
            try {
                int mtu = kernel.read(interfaceName);
                if (mtu > 0) return new Reading(mtu, Source.KERNEL_INTERFACE);
            } catch (SocketException | SecurityException unavailable) {
                // Some Android builds deny this query; do not assume 1500 or read another interface.
            }
        }
        return new Reading(0, Source.UNAVAILABLE);
    }

    static int ipv4EchoPayload(int packetSize) {
        // Standard IPv4 header (20 bytes) + ICMP echo header (8 bytes).
        return packetSize > 28 && packetSize <= 65_535 ? packetSize - 28 : -1;
    }

    static Probe classify(String output) {
        String line = output.toLowerCase(Locale.ROOT);
        if (line.contains("permission denied") || line.contains("operation not permitted")
                || line.contains("invalid option") || line.contains("unknown option")
                || line.contains("unrecognized option") || line.contains("bad option")
                || line.contains("usage:") || line.contains("cannot bind")) return Probe.UNSUPPORTED;
        if (line.contains("frag needed") || line.contains("fragmentation needed")
                || line.contains("message too long") || line.contains("packet too big")) return Probe.TOO_LARGE;
        if (REPLY.matcher(output).find()) return Probe.REPLIED;
        return Probe.INCONCLUSIVE;
    }
}
