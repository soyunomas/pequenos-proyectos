package com.soyunomas.wifianalyzer;
import org.junit.Test;
import static org.junit.Assert.*;
public class GuidedDiagnosisTest {
    @Test public void noGatewayResponseDoesNotOverrideVerifiedHttps() {
        assertTrue(GuidedDiagnosis.summary(false, true, true).contains("HTTPS"));
    }
    @Test public void failingDnsDoesNotClaimRouterFailure() {
        String result = GuidedDiagnosis.summary(false, false, false);
        assertTrue(result.contains("DNS"));
        assertFalse(result.contains("router está caído"));
    }
    @Test public void portalReportedByAndroidIsNotInferredFromAnHttpError() {
        assertTrue(GuidedDiagnosis.summary(true, true, false).contains("portal"));
        assertFalse(GuidedDiagnosis.summary(false, true, false).contains("portal"));
    }
    @Test public void comparisonNeedsHttpsAndRejectsCredentials() throws Exception {
        assertEquals("https://example.com/", GuidedDiagnosis.target("example.com/").toString());
        try {
            GuidedDiagnosis.target("http://example.com"); fail("must reject HTTP");
        } catch (IllegalArgumentException expected) {}
        try {
            GuidedDiagnosis.target("https://fake@example.com"); fail("must reject embedded credentials");
        } catch (IllegalArgumentException expected) {}
    }
}
