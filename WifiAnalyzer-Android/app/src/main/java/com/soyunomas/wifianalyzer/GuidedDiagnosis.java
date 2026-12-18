package com.soyunomas.wifianalyzer;

import java.net.URI;
import java.net.URL;

final class GuidedDiagnosis {
    private GuidedDiagnosis() {}

    static URL target(String input) {
        try {
            String text = input.trim();
            if (text.isEmpty() || text.length() > 1024) throw new IllegalArgumentException();
            URI uri = URI.create(text.contains("://") ? text : "https://" + text);
            if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null
                || uri.getRawUserInfo() != null || uri.getRawFragment() != null
                || (uri.getPort() != -1 && uri.getPort() != 443)) throw new IllegalArgumentException();
            return uri.toURL();
        } catch (Exception e) {
            throw new IllegalArgumentException("Escribe un dominio o una URL HTTPS válida (puerto 443, sin usuario ni contraseña).");
        }
    }

    static String summary(boolean portal, boolean dns, boolean https) {
        if (https) return "La prueba HTTPS respondió. No se detectó un fallo general en esta comprobación.";
        if (portal) return "Android detecta un portal de acceso. Abre el aviso de inicio de sesión de la Wi-Fi.";
        if (!dns) return "La primera comprobación sin respuesta fue el DNS. También puede deberse a falta de salida; no prueba que el DNS sea la causa.";
        return "El DNS resolvió el nombre, pero falló HTTPS. Puede ser la salida a Internet, TLS, un filtro o el destino.";
    }
}
