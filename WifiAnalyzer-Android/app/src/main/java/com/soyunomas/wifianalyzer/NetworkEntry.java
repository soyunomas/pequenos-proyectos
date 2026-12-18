package com.soyunomas.wifianalyzer;

import java.util.List;

/** Immutable, UI-friendly snapshot. No credentials, GPS coordinates or history are persisted. */
public final class NetworkEntry {
    public final String ssid;
    public final String bssid;
    public final String security;
    public final String standard;
    public final int mhz;
    public final int dbm;
    public final int width;
    public final int channel;
    public final int band;
    public final boolean connected;
    public final boolean split;
    public final List<ChannelMath.Segment> segments;

    public NetworkEntry(String ssid, String bssid, String security, String standard,
                        int mhz, int dbm, int width, boolean connected) {
        this(ssid, bssid, security, standard, mhz, dbm, width, connected, 0, 0, false);
    }

    public NetworkEntry(String ssid, String bssid, String security, String standard,
                        int mhz, int dbm, int width, boolean connected,
                        int center0, int center1, boolean split) {
        this.ssid = ssid == null || ssid.isEmpty() ? "(Red oculta)" : ssid;
        this.bssid = bssid == null ? "" : bssid;
        this.security = security;
        this.standard = standard;
        this.mhz = mhz;
        this.dbm = dbm;
        this.width = width;
        this.channel = ChannelMath.channel(mhz);
        this.band = ChannelMath.band(mhz);
        this.connected = connected;
        this.split = split;
        this.segments = ChannelMath.occupiedSegments(mhz, width, center0, center1, split);
    }

    ChannelMath.Observation observation() {
        return new ChannelMath.Observation(dbm, segments);
    }
}
