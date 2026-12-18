package com.soyunomas.wifianalyzer;

import java.nio.charset.StandardCharsets;

/** Validation shared by the form and the bounded local transport. */
final class ExpertToolInput {
    private ExpertToolInput() {}

    static String localIpv4(String text) {
        String ip=text.trim();
        if (!LanScanner.privateIpv4(ip))
            throw new IllegalArgumentException("Introduce la IPv4 privada del equipo (por ejemplo, 192.168.1.20). No se aceptan IP públicas ni nombres.");
        // Canonical decimal form avoids platform-specific interpretation of leading zeroes.
        return SubnetTools.fmt(LanScanner.toLong(ip));
    }

    static int udpPort(String text) {
        try {
            return PortCatalog.parse(text.trim());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Introduce un puerto UDP entre 1 y 65535.");
        }
    }

    static byte[] udpPayload(String text) {
        byte[] bytes=text.getBytes(StandardCharsets.UTF_8);
        if (bytes.length>512) throw new IllegalArgumentException("El mensaje admite un máximo de 512 bytes en UTF-8.");
        return bytes;
    }

    static String udp(String ip,String port,String payload) {
        String host=localIpv4(ip);
        int targetPort=udpPort(port);
        udpPayload(payload);
        return host+":"+targetPort+"|"+payload;
    }
}
