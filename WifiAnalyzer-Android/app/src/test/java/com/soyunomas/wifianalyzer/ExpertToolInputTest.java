package com.soyunomas.wifianalyzer;

import org.junit.Test;
import static org.junit.Assert.*;

public class ExpertToolInputTest {
    @Test public void toolsWithBlankDefaultsStillAskForInput() {
        assertTrue(ToolCatalog.get(39).acceptsInput());
        assertTrue(ToolCatalog.get(42).acceptsInput());
        assertTrue(ToolCatalog.get(38).acceptsInput());
        assertFalse(ToolCatalog.get(23).acceptsInput());
    }

    @Test public void udpEncodesFieldsAndKeepsTheMessageLiteral() {
        assertEquals("192.168.10.11:4000| hola|red ",
                ExpertToolInput.udp(" 192.168.10.11 ", " 4000 ", " hola|red "));
        assertEquals("100.64.10.11:53|", ExpertToolInput.udp("100.64.10.11", "53", ""));
    }

    @Test public void udpRejectsInvalidPortsAndOversizedUtf8BeforeSending() {
        assertThrows(IllegalArgumentException.class, () -> ExpertToolInput.udp("192.168.1.1", "0", ""));
        assertThrows(IllegalArgumentException.class, () -> ExpertToolInput.udp("192.168.1.1", "65536", ""));
        StringBuilder text = new StringBuilder();
        for (int i=0;i<257;i++) text.append("é");
        assertThrows(IllegalArgumentException.class, () -> ExpertToolInput.udp("192.168.1.1", "5000", text.toString()));
    }

    @Test public void smbKeepsItsPrivateAddressRestrictionAndHasNoFakeDefault() {
        assertEquals("", ToolCatalog.get(42).defaultValue);
        assertEquals("10.2.3.4", ExpertToolInput.localIpv4(" 10.2.3.4 "));
        for (String invalid : new String[]{"", "example.com", "1.1.1.1", "100.128.0.1", "192.168.1.999"}) {
            assertThrows(IllegalArgumentException.class, () -> ExpertToolInput.localIpv4(invalid));
        }
    }
}
