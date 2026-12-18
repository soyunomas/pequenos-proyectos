package com.soyunomas.wifianalyzer;

import android.net.Network;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.TimeUnit;
import javax.net.ssl.*;

/** One-message RFC 6455 client with authenticated TLS and bounded response reads. */
public final class FieldProtocols {
    private static final int TIMEOUT_MS = 3500;
    private static final int MAX_FRAME = 4096;
    private static final SecureRandom RANDOM = new SecureRandom();
    private FieldProtocols() {}

    public static String webSocket(Network net, String input) throws Exception {
        String[] parts = input.trim().split("\\|", 2);
        URI url;
        try {
            url = new URI(new URI(parts[0].trim()).toASCIIString());
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException("La URL WebSocket no es válida.");
        }
        String scheme = url.getScheme();
        boolean tls = "wss".equalsIgnoreCase(scheme);
        if ((!tls && !"ws".equalsIgnoreCase(scheme)) || url.getHost() == null
                || url.getRawUserInfo() != null || url.getRawFragment() != null) {
            throw new IllegalArgumentException("Usa ws://host/ruta|texto o wss://host/ruta|texto, sin credenciales ni fragmentos.");
        }
        byte[] text = (parts.length == 2 ? parts[1] : "NetScope").getBytes(StandardCharsets.UTF_8);
        if (text.length > 512) throw new IllegalArgumentException("Máximo 512 bytes en WebSocket.");
        int port = url.getPort() == -1 ? (tls ? 443 : 80) : url.getPort();
        if (port < 1 || port > 65535) throw new IllegalArgumentException("Puerto incorrecto.");
        if (net == null) return "WebSocket: no hay una red Android disponible para la prueba.";

        String host = url.getHost();
        String hostname = host.startsWith("[") && host.endsWith("]") ? host.substring(1, host.length() - 1) : host;
        InetAddress[] addresses;
        try {
            addresses = net.getAllByName(hostname);
        } catch (UnknownHostException e) {
            return dnsFailure(hostname);
        }
        if (addresses == null || addresses.length == 0) return dnsFailure(hostname);

        Socket raw = connect(net, addresses, port);
        if (raw == null) return "DNS resolvió " + hostname + ", pero no se pudo abrir TCP en el puerto " + port
                + ". Comprueba el destino, el puerto y si tu red permite la conexión.";

        try (Socket tcp = raw) {
            if (!tls) return exchange(tcp, url, host, port, text);
            try (SSLSocket ssl = (SSLSocket)((SSLSocketFactory)SSLSocketFactory.getDefault())
                    .createSocket(tcp, hostname, port, false)) {
                SSLParameters params = ssl.getSSLParameters();
                params.setEndpointIdentificationAlgorithm("HTTPS");
                ssl.setSSLParameters(params);
                ssl.setSoTimeout(TIMEOUT_MS);
                ssl.startHandshake();
                return exchange(ssl, url, host, port, text);
            } catch (SSLException | SocketTimeoutException e) {
                return "TCP conectado, pero no se pudo establecer TLS con " + hostname
                        + ". Comprueba la hora del móvil y el certificado del servidor.";
            }
        }
    }

    private static String dnsFailure(String hostname) {
        return "DNS no pudo resolver " + hostname + ". Comprueba el nombre del servidor o prueba otro destino. "
                + "No se intentó conectar por TCP ni TLS.";
    }

    private static Socket connect(Network network, InetAddress[] addresses, int port) throws IOException {
        List<InetAddress> ordered = new ArrayList<>();
        ordered.add(addresses[0]);
        for (InetAddress ip : addresses) {
            if ((ip instanceof Inet6Address) != (addresses[0] instanceof Inet6Address)) {
                ordered.add(ip);
                break;
            }
        }
        for (InetAddress ip : addresses) {
            if (ordered.size() >= 4) break;
            if (!ordered.contains(ip)) ordered.add(ip);
        }
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(TIMEOUT_MS);
        for (int i = 0; i < ordered.size(); i++) {
            if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException("Prueba cancelada.");
            long left = deadline - System.nanoTime();
            if (left <= 0) break;
            int timeout = (int)Math.max(1, TimeUnit.NANOSECONDS.toMillis(left));
            if (i + 1 < ordered.size()) timeout = Math.min(1400, timeout);
            Socket trial = null;
            boolean connected = false;
            try {
                trial = network.getSocketFactory().createSocket();
                trial.connect(new InetSocketAddress(ordered.get(i), port), timeout);
                connected = true;
                return trial;
            } catch (IOException ignored) {
                // Retry another address of the same hostname on the same Android Network.
            } finally {
                if (trial != null && !connected) try { trial.close(); } catch (IOException ignored) {}
            }
        }
        return null;
    }

    private static String exchange(Socket socket, URI url, String host, int port, byte[] text) throws Exception {
        DeadlineInput socketInput = new DeadlineInput(socket);
        InputStream in = new BufferedInputStream(socketInput);
        OutputStream out = socket.getOutputStream();
        byte[] nonce = new byte[16];
        RANDOM.nextBytes(nonce);
        String key = Base64.getEncoder().encodeToString(nonce);
        String path = url.getRawPath();
        if (path == null || path.isEmpty()) path = "/";
        if (url.getRawQuery() != null) path += "?" + url.getRawQuery();
        String hostHeader = host + (url.getPort() == -1 ? "" : ":" + port);
        String request = "GET " + path + " HTTP/1.1\r\nHost: " + hostHeader
                + "\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Key: "
                + key + "\r\nSec-WebSocket-Version: 13\r\n\r\n";
        out.write(request.getBytes(StandardCharsets.US_ASCII));
        out.flush();
        final String handshake;
        try {
            handshake = readHeaders(in);
        } catch (SocketTimeoutException e) {
            return "Conexión abierta, pero el servidor no respondió a la petición de subir a WebSocket.";
        } catch (EOFException e) {
            return "Conexión cerrada antes de que el servidor completara la respuesta al upgrade WebSocket.";
        }
        String status = handshake.substring(0, handshake.indexOf("\r\n"));
        if (!status.matches("HTTP/1\\.1\\s+101(?:\\s.*)?")) {
            return "El servidor no aceptó el upgrade WebSocket. Revisa la ruta y el puerto.\n"
                    + status.substring(0, Math.min(150, status.length()));
        }
        String expected = Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-1")
                .digest((key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").getBytes(StandardCharsets.US_ASCII)));
        boolean valid = false, upgraded = false, connectionUpgrade = false;
        for (String header : handshake.split("\\r?\\n")) {
            int colon = header.indexOf(':');
            if (colon < 0) continue;
            String name = header.substring(0, colon).trim(), value = header.substring(colon + 1).trim();
            if (name.equalsIgnoreCase("Sec-WebSocket-Accept")) valid = expected.equals(value);
            if (name.equalsIgnoreCase("Upgrade")) upgraded = value.equalsIgnoreCase("websocket");
            if (name.equalsIgnoreCase("Connection")) {
                for (String token : value.split(",")) {
                    if (token.trim().equalsIgnoreCase("Upgrade")) connectionUpgrade = true;
                }
            }
        }
        if (!valid || !upgraded || !connectionUpgrade) return "Handshake WebSocket no válido: respuesta HTTP 101 incompleta.";
        socketInput.restartDeadline();
        writeFrame(out, 1, text);
        return "WebSocket conectado " + url.getScheme() + "://" + host + "\nHandshake HTTP 101 validado.\n"
                + "Enviados " + text.length + " bytes de texto.\n" + readReply(in, out, text);
    }

    private static String readHeaders(InputStream in) throws IOException {
        ByteArrayOutputStream headers = new ByteArrayOutputStream();
        int tail = 0;
        while (headers.size() < MAX_FRAME) {
            int b = in.read();
            if (b == -1) throw new EOFException();
            headers.write(b);
            tail = (tail << 8) | b;
            if (tail == 0x0d0a0d0a) return new String(headers.toByteArray(), StandardCharsets.ISO_8859_1);
        }
        throw new IOException("Cabeceras HTTP WebSocket superiores a 4 KB.");
    }

    static String readReply(InputStream stream, OutputStream out, byte[] sent) throws IOException {
        DataInputStream in = new DataInputStream(stream);
        String firstResponse = null;
        ByteArrayOutputStream fragments = null;
        int messageOpcode = 0, received = 0;
        try {
            for (int frame = 0; frame < 8; frame++) {
                int first = in.readUnsignedByte(), second = in.readUnsignedByte();
                boolean fin = (first & 0x80) != 0;
                int opcode = first & 0x0f, length = second & 0x7f;
                if ((first & 0x70) != 0 || (second & 0x80) != 0) {
                    return "El servidor envió un frame WebSocket no válido.";
                }
                if (opcode >= 8 && (!fin || length > 125)) return "Frame de control WebSocket no válido.";
                if (length == 126) length = in.readUnsignedShort();
                else if (length == 127) return "Respuesta WebSocket superior a 4 KB.";
                if (received + length > MAX_FRAME) return "Respuesta acumulada de WebSocket superior a 4 KB.";
                received += length;
                byte[] body = new byte[length];
                in.readFully(body);
                if (opcode == 8) {
                    writeFrame(out, 8, body);
                    return firstResponse != null ? firstResponse : "El servidor cerró el WebSocket sin enviar un mensaje.";
                }
                if (opcode == 9) { writeFrame(out, 10, body); continue; }
                if (opcode == 10) continue;
                if (opcode == 1 || opcode == 2) {
                    if (fragments != null) return "Secuencia de mensajes WebSocket no válida.";
                    fragments = new ByteArrayOutputStream();
                    messageOpcode = opcode;
                } else if (opcode != 0 || fragments == null) {
                    return "Frame WebSocket no válido.";
                }
                fragments.write(body);
                if (!fin) continue;
                byte[] message = fragments.toByteArray();
                fragments = null;
                if (messageOpcode == 1 && Arrays.equals(sent, message)) {
                    return "Eco recibido: " + FieldWire.printable(message);
                }
                if (firstResponse == null) {
                    firstResponse = (messageOpcode == 1 ? "Respuesta de texto: " : "Respuesta binaria: ")
                            + FieldWire.printable(message);
                }
            }
        } catch (EOFException e) {
            return firstResponse != null ? firstResponse : "Servidor cerró sin enviar un mensaje completo.";
        } catch (SocketTimeoutException e) {
            return firstResponse != null ? firstResponse : "Sin mensaje completo de respuesta en 3,5 s.";
        }
        return firstResponse != null ? firstResponse : "No se recibió un mensaje completo dentro del límite de 8 frames.";
    }

    private static void writeFrame(OutputStream out, int opcode, byte[] payload) throws IOException {
        byte[] mask = new byte[4];
        RANDOM.nextBytes(mask);
        out.write(0x80 | opcode);
        if (payload.length <= 125) out.write(0x80 | payload.length);
        else {
            out.write(0x80 | 126);
            out.write((payload.length >> 8) & 255);
            out.write(payload.length & 255);
        }
        out.write(mask);
        for (int i = 0; i < payload.length; i++) out.write(payload[i] ^ mask[i % 4]);
        out.flush();
    }

    /** Socket timeout applies to each read; this also caps total time for each read phase. */
    private static final class DeadlineInput extends FilterInputStream {
        final Socket socket;
        long deadline;
        DeadlineInput(Socket socket) throws IOException {
            super(socket.getInputStream());
            this.socket = socket;
            restartDeadline();
        }
        void restartDeadline() {
            deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(TIMEOUT_MS);
        }
        private void refreshTimeout() throws IOException {
            long left = deadline - System.nanoTime();
            if (left <= 0) throw new SocketTimeoutException();
            socket.setSoTimeout((int)Math.max(1, TimeUnit.NANOSECONDS.toMillis(left)));
        }
        @Override public int read() throws IOException {
            refreshTimeout();
            return in.read();
        }
        @Override public int read(byte[] b, int off, int len) throws IOException {
            refreshTimeout();
            return in.read(b, off, len);
        }
    }
}
