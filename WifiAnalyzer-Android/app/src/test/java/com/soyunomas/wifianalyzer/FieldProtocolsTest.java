package com.soyunomas.wifianalyzer;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import org.junit.Test;
import static org.junit.Assert.*;

public class FieldProtocolsTest {
    @Test public void initialGreetingDoesNotDisplaceEcho() throws Exception {
        ByteArrayOutputStream server = new ByteArrayOutputStream();
        frame(server, 0x81, "Bienvenido");
        frame(server, 0x81, "NetScope");
        String response = FieldProtocols.readReply(new ByteArrayInputStream(server.toByteArray()),
                new ByteArrayOutputStream(), "NetScope".getBytes(StandardCharsets.UTF_8));
        assertTrue(response.contains("Eco recibido"));
        assertTrue(response.contains("NetScope"));
        assertFalse(response.contains("Bienvenido"));
    }

    @Test public void responderAnswersPingAndCombinesTextFragments() throws Exception {
        ByteArrayOutputStream server = new ByteArrayOutputStream();
        frame(server, 0x01, "Net");
        frame(server, 0x89, "?");
        frame(server, 0x80, "Scope");
        ByteArrayOutputStream client = new ByteArrayOutputStream();
        String response = FieldProtocols.readReply(new ByteArrayInputStream(server.toByteArray()),
                client, "NetScope".getBytes(StandardCharsets.UTF_8));
        assertTrue(response.contains("Eco recibido"));
        byte[] pong = client.toByteArray();
        assertEquals(0x8A, pong[0] & 255);
        assertEquals(0x81, pong[1] & 255);
        assertEquals('?', (pong[6] ^ pong[2]) & 255);
    }

    @Test public void preservesARegularNonEchoResponse() throws Exception {
        ByteArrayOutputStream server = new ByteArrayOutputStream();
        frame(server, 0x81, "OK");
        String response = FieldProtocols.readReply(new ByteArrayInputStream(server.toByteArray()),
                new ByteArrayOutputStream(), "mensaje".getBytes(StandardCharsets.UTF_8));
        assertTrue(response.contains("OK"));
        assertFalse(response.contains("Eco recibido"));
    }

    private static void frame(ByteArrayOutputStream bytes,int first,String text) throws Exception {
        byte[] body = text.getBytes(StandardCharsets.UTF_8);
        bytes.write(first);
        bytes.write(body.length);
        bytes.write(body);
    }
}
