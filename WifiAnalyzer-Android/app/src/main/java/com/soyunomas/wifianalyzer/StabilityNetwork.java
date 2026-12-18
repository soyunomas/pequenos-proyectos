package com.soyunomas.wifianalyzer;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.DnsResolver;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.RouteInfo;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.CancellationSignal;
import android.os.SystemClock;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.URL;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

final class StabilityNetwork {
    static final String CHECK_HOST = "www.google.com";
    static final String CHECK_URL = "https://" + CHECK_HOST + "/generate_204";
    private static final String LOAD_URL = "https://speed.cloudflare.com";
    static final int DOWN_BYTES = 8 * 1024 * 1024;
    static final int UP_BYTES = 4 * 1024 * 1024;

    private StabilityNetwork() {}

    // One foreground operation owns its workers and connections. No global process binding.
    static final class Session {
        final ExecutorService executor = Executors.newFixedThreadPool(2);
        final AtomicLong bytes = new AtomicLong();
        final java.util.Set<HttpURLConnection> connections = ConcurrentHashMap.newKeySet();
        final AtomicReference<CancellationSignal> dns = new AtomicReference<>();
        volatile boolean stopped;

        void cancel() {
            stopped = true;
            executor.shutdownNow();
            Thread releases = new Thread(() -> {
                CancellationSignal signal = dns.getAndSet(null);
                if (signal != null) signal.cancel();
                for (HttpURLConnection connection : connections) connection.disconnect();
            }, "netscope-stop-probes");
            releases.setDaemon(true);
            releases.start();
        }

        boolean running() {
            return !stopped && !Thread.currentThread().isInterrupted();
        }
    }

    static Network wifi(ConnectivityManager manager) {
        if (manager == null) return null;
        Network active = manager.getActiveNetwork();
        NetworkCapabilities activeCaps = active == null ? null : manager.getNetworkCapabilities(active);
        if (activeCaps != null && activeCaps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) return null;
        if (isWifi(manager, active)) return active;
        for (Network candidate : manager.getAllNetworks()) {
            if (isWifi(manager, candidate)) return candidate;
        }
        return null;
    }

    private static boolean isWifi(ConnectivityManager manager, Network network) {
        if (network == null) return false;
        NetworkCapabilities caps = manager.getNetworkCapabilities(network);
        return caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN);
    }

    static final class Local {
        final String bssid;
        final String gateway;
        final String interfaceName;
        final Integer rssi;
        Local(String bssid, String gateway, String interfaceName, Integer rssi) {
            this.bssid = bssid;
            this.gateway = gateway;
            this.interfaceName = interfaceName;
            this.rssi = rssi;
        }
    }

    static Local local(Context context, ConnectivityManager manager, Network network) {
        if (network == null) return new Local(null, null, null, null);
        String bssid = null, gateway = null, device = null;
        Integer rssi = null;
        LinkProperties properties = manager.getLinkProperties(network);
        if (properties != null) {
            device = properties.getInterfaceName();
            for (RouteInfo route : properties.getRoutes()) {
                InetAddress hop = route.getGateway();
                if (route.isDefaultRoute() && hop != null && !hop.isAnyLocalAddress()) {
                    gateway = hop.getHostAddress();
                    break;
                }
            }
        }
        try {
            WifiInfo info = null;
            if (Build.VERSION.SDK_INT >= 31) {
                NetworkCapabilities caps = manager.getNetworkCapabilities(network);
                if (caps != null && caps.getTransportInfo() instanceof WifiInfo)
                    info = (WifiInfo) caps.getTransportInfo();
            }
            if (info == null) {
                WifiManager managerWifi = (WifiManager) context.getApplicationContext()
                        .getSystemService(Context.WIFI_SERVICE);
                if (managerWifi != null) info = managerWifi.getConnectionInfo();
            }
            if (info != null) {
                bssid = info.getBSSID();
                if ("02:00:00:00:00:00".equals(bssid) || "00:00:00:00:00:00".equals(bssid)) bssid = null;
                if (info.getRssi() > -127 && info.getRssi() < 0) rssi = info.getRssi();
            }
        } catch (SecurityException ignored) {
            // Wi‑Fi metadata may be redacted. Do not copy a location or guess an access point.
        }
        return new Local(bssid, gateway, device, rssi);
    }

    static String dns(Session session, Network network) {
        if (Build.VERSION.SDK_INT < 29) return "no medido en esta versión de Android";
        if (!session.running()) return "detenido";
        return dns29(session, network);
    }

    @android.annotation.TargetApi(29)
    private static String dns29(Session session, Network network) {
        CountDownLatch ready = new CountDownLatch(1);
        AtomicReference<String> result = new AtomicReference<>("sin respuesta en 1,5 s");
        CancellationSignal signal = new CancellationSignal();
        session.dns.set(signal);
        try {
            if (!session.running()) return "detenido";
            DnsResolver.getInstance().query(network, CHECK_HOST, DnsResolver.FLAG_NO_CACHE_LOOKUP,
                    Runnable::run, signal, new DnsResolver.Callback<List<InetAddress>>() {
                @Override public void onAnswer(List<InetAddress> addresses, int rcode) {
                    result.set(rcode != 0 ? "respuesta RCODE " + rcode
                            : addresses.isEmpty() ? "respuesta sin direcciones" : "OK");
                    ready.countDown();
                }
                @Override public void onError(DnsResolver.DnsException error) {
                    result.set("consulta no completada");
                    ready.countDown();
                }
            });
            ready.await(1500, TimeUnit.MILLISECONDS);
            return result.get();
        } catch (InterruptedException stopped) {
            Thread.currentThread().interrupt();
            return "detenido";
        } catch (RuntimeException unavailable) {
            return "consulta no disponible";
        } finally {
            session.dns.compareAndSet(signal, null);
            signal.cancel();
        }
    }

    static final class Probe {
        final int status;
        final long millis;
        Probe(int status, long millis) {
            this.status = status;
            this.millis = millis;
        }
    }

    static Probe checkInternet(Session session, Network network) {
        return probe(session, network, CHECK_URL, 1400);
    }

    static long loadLatency(Session session, Network network) {
        Probe measurement = probe(session, network, LOAD_URL + "/__down?bytes=0", 2600);
        return measurement.status >= 200 && measurement.status < 300 ? measurement.millis : -1;
    }

    private static Probe probe(Session session, Network network, String address, int timeout) {
        HttpURLConnection connection = null;
        long start = SystemClock.elapsedRealtime();
        try {
            connection = open(session, network, address, timeout);
            int status = connection.getResponseCode();
            return new Probe(status, SystemClock.elapsedRealtime() - start);
        } catch (IOException | RuntimeException ignored) {
            return new Probe(-1, -1);
        } finally {
            close(session, connection);
        }
    }

    private static HttpURLConnection open(Session session, Network network, String address, int timeout)
            throws IOException {
        if (!session.running()) throw new IOException("cancelled");
        HttpURLConnection connection = (HttpURLConnection) network.openConnection(new URL(address));
        session.connections.add(connection);
        if (!session.running()) {
            close(session, connection);
            throw new IOException("cancelled");
        }
        connection.setConnectTimeout(timeout);
        connection.setReadTimeout(timeout);
        connection.setInstanceFollowRedirects(false);
        connection.setUseCaches(false);
        connection.setRequestProperty("Connection", "close");
        connection.setRequestProperty("Accept-Encoding", "identity");
        return connection;
    }

    static boolean transfer(Session session, Network network, boolean upload) {
        HttpURLConnection connection = null;
        final int limit = upload ? UP_BYTES : DOWN_BYTES;
        final long deadline = SystemClock.elapsedRealtime() + 12000;
        try {
            connection = open(session, network, LOAD_URL + (upload ? "/__up" : "/__down?bytes=" + limit), 2700);
            byte[] buffer = new byte[16 * 1024];
            if (upload) {
                connection.setRequestMethod("POST");
                connection.setDoOutput(true);
                connection.setFixedLengthStreamingMode(limit);
                connection.setRequestProperty("Content-Type", "application/octet-stream");
                try (OutputStream out = connection.getOutputStream()) {
                    long remaining = limit;
                    while (remaining > 0 && session.running() && SystemClock.elapsedRealtime() < deadline) {
                        int written = (int) Math.min(remaining, buffer.length);
                        out.write(buffer, 0, written);
                        session.bytes.addAndGet(written);
                        remaining -= written;
                    }
                    if (remaining > 0) return false;
                }
                int code = connection.getResponseCode();
                return code >= 200 && code < 300;
            }
            int code = connection.getResponseCode();
            if (code < 200 || code >= 300) return false;
            try (InputStream in = connection.getInputStream()) {
                int remaining = limit;
                while (remaining > 0 && session.running() && SystemClock.elapsedRealtime() < deadline) {
                    int count = in.read(buffer, 0, Math.min(remaining, buffer.length));
                    if (count < 0) return false;
                    session.bytes.addAndGet(count);
                    remaining -= count;
                }
                return remaining == 0;
            }
        } catch (IOException | RuntimeException ignored) {
            return false;
        } finally {
            close(session, connection);
        }
    }

    private static void close(Session session, HttpURLConnection connection) {
        if (connection != null) {
            session.connections.remove(connection);
            connection.disconnect();
        }
    }
}
