package com.soyunomas.wifianalyzer;

import java.io.*;
import java.util.ArrayList;
import org.junit.Test;
import static org.junit.Assert.*;

public final class CoverageSessionTest {
    @Test public void metadataRoundTripsAndKeepsUnknownLatency() throws Exception {
        CoverageSession s=new CoverageSession("new", "floor", "base", "Taller", 123L, 2, "aa", "wifi");
        s.points.add(new CoverageSession.Point(.15f,.25f,-51,9,-1,0));
        s.points.add(new CoverageSession.Point(.55f,.65f,-62,0,45,443));
        s.references.add(new CoverageSession.Point(.15f,.25f,-49,0,21,443));
        ByteArrayOutputStream data=new ByteArrayOutputStream();
        s.write(new DataOutputStream(data));
        CoverageSession r=CoverageSession.read(new DataInputStream(new ByteArrayInputStream(data.toByteArray())));
        assertEquals("base",r.baseline);
        assertEquals("Taller",r.name);
        assertEquals(9,r.points.get(0).reference);
        assertEquals(-1,r.points.get(0).latencyMs);
        assertEquals(443,r.points.get(1).port);
        assertEquals(.55f,r.points.get(1).x,0);
        assertEquals(-49,r.references.get(0).dbm);
        assertEquals(21,r.references.get(0).latencyMs);
    }
    @Test public void widePlansDoNotSnapAcrossDistantPhysicalPositions() {
        ArrayList<CoverageSession.Point> base=new ArrayList<>(), measured=new ArrayList<>();
        base.add(new CoverageSession.Point(.10f,.5f,-51,0,-1,0));
        assertEquals(0,CoverageSession.nearest(.14f,.5f,3,base,measured));
        assertEquals(1,CoverageSession.nearest(.11f,.5f,3,base,measured));
    }
    @Test(expected=IOException.class) public void rejectsWrongFormat() throws Exception {
        CoverageSession.read(new DataInputStream(new ByteArrayInputStream(new byte[4])));
    }
    @Test public void pairedMarkersRequireProximityAndOnlyUseUnmeasuredPoints() {
        ArrayList<CoverageSession.Point> base=new ArrayList<>(), measured=new ArrayList<>();
        base.add(new CoverageSession.Point(.10f,.5f,-51,0,-1,0));
        base.add(new CoverageSession.Point(.20f,.5f,-52,0,-1,0));
        assertEquals(1,CoverageSession.nearest(.115f,.51f,1f,base,measured));
        assertEquals(0,CoverageSession.nearest(.15f,.7f,1f,base,measured));
        measured.add(new CoverageSession.Point(.10f,.5f,-56,1,-1,0));
        assertEquals(0,CoverageSession.nearest(.115f,.51f,1f,base,measured));
        assertEquals(2,CoverageSession.nearest(.20f,.50f,1f,base,measured));
    }
}
