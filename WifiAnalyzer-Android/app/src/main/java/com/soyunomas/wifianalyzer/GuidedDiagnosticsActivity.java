package com.soyunomas.wifianalyzer;

import android.app.Activity;
import android.content.Context;
import android.net.ConnectivityManager;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.net.RouteInfo;
import android.os.Bundle;
import android.os.SystemClock;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.net.ConnectException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.Socket;
import java.net.URL;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLException;

public final class GuidedDiagnosticsActivity extends Activity {
    public static final String EXTRA_MODE = "mode";
    public static final String MODE_COMPARE = "compare";
    private static final String DEFAULT_URL = "https://example.com/";
    private static final int TIMEOUT = 3200;
    private static final int HTTPS_DEADLINE = 4800;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private Future<?> running;
    private int generation;
    private boolean compare;
    private ConnectivityManager manager;
    private Button start, stop;
    private EditText site;
    private TextView output;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        manager = (ConnectivityManager)getSystemService(Context.CONNECTIVITY_SERVICE);
        compare = MODE_COMPARE.equals(getIntent().getStringExtra(EXTRA_MODE));
        String title = compare ? "Wi-Fi frente a datos móviles" : "¿Por qué no tengo Internet?";
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(UiPalette.BG);
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(16), dp(28), dp(16), dp(28));
        scroll.addView(layout);
        scroll.setOnApplyWindowInsetsListener((view, insets) -> {
            layout.setPadding(dp(16), dp(18)+insets.getSystemWindowInsetTop(),
                              dp(16), dp(24)+insets.getSystemWindowInsetBottom());
            return insets;
        });
        setContentView(scroll);
        Button back = button("Volver");
        back.setOnClickListener(v -> finish());
        layout.addView(back);
        layout.addView(text(title, 23, UiPalette.TEXT));
        layout.addView(text(compare
                ? "Compara DNS y HTTPS contra el mismo sitio. Consume una pequeña cantidad de datos móviles. No se sigue ninguna redirección."
                : "Comprueba la Wi-Fi, el router, DNS y HTTPS. La prueba contacta con example.com; no envía el nombre de tu red.",
                15, UiPalette.MUTED));
        if (compare) {
            site = new EditText(this);
            site.setSingleLine(true);
            site.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
            site.setContentDescription("Sitio HTTPS que quieres comprobar");
            site.setTextColor(UiPalette.TEXT);
            site.setText(DEFAULT_URL);
            layout.addView(site);
        }
        start = button(compare ? "Comparar (usa datos móviles)" : "Ejecutar diagnóstico");
        stop = button("Cancelar");
        stop.setEnabled(false);
        layout.addView(start);
        layout.addView(stop);
        output = text("Pulsa para empezar.", 15, UiPalette.TEXT);
        output.setTextIsSelectable(true);
        output.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        layout.addView(output);
        start.setOnClickListener(v -> execute());
        stop.setOnClickListener(v -> cancel(true));
    }

    private Button button(String label) {
        Button b = new Button(this);
        b.setAllCaps(false);
        b.setText(label);
        return b;
    }

    private TextView text(String value, int size, int color) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setPadding(0, dp(8), 0, dp(8));
        return t;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void execute() {
        final URL url;
        try {
            url = GuidedDiagnosis.target(compare ? site.getText().toString() : DEFAULT_URL);
        } catch (IllegalArgumentException e) {
            output.setText(e.getMessage());
            return;
        }
        final int token = ++generation;
        start.setEnabled(false);
        stop.setEnabled(true);
        if (site != null) site.setEnabled(false);
        output.setText("Comprobando " + url.getHost() + "…");
        running = worker.submit(() -> {
            String result;
            try {
                result = compare ? comparison(url) : guided(url);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            } catch (RuntimeException e) {
                result = "Android no permitió completar esta comprobación de red.";
            }
            final String message = result;
            runOnUiThread(() -> {
                if (token != generation || isFinishing()) return;
                running = null;
                changeRunning(false);
                output.setText(message);
            });
        });
    }

    private void changeRunning(boolean value) {
        start.setEnabled(!value);
        stop.setEnabled(value);
        if (site != null) site.setEnabled(!value);
    }

    private void cancel(boolean notify) {
        if (running == null) return;
        ++generation;
        running.cancel(true);
        running = null;
        changeRunning(false);
        output.setText(notify ? "Prueba cancelada." : "Prueba detenida al salir de la pantalla.");
    }

    @Override public void onStop() {
        cancel(false);
        super.onStop();
    }

    @Override public void onDestroy() {
        worker.shutdownNow();
        super.onDestroy();
    }

    private boolean hasTransport(Network network, int type) {
        if (network == null) return false;
        NetworkCapabilities caps = manager.getNetworkCapabilities(network);
        return caps != null && caps.hasTransport(type) && !caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
                && (type == NetworkCapabilities.TRANSPORT_WIFI
                    || caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET));
    }

    private Network findNetwork(int type) {
        Network active = manager.getActiveNetwork();
        if (hasTransport(active, type)) return active;
        for (Network n : manager.getAllNetworks()) if (hasTransport(n, type)) return n;
        return null;
    }

    private String guided(URL url) throws InterruptedException {
        Network wifi = findNetwork(NetworkCapabilities.TRANSPORT_WIFI);
        if (wifi == null) return "No hay una Wi-Fi accesible para la prueba. Conéctate a una y vuelve a intentar. No se probaron los datos móviles.";
        NetworkCapabilities caps = manager.getNetworkCapabilities(wifi);
        boolean portal = caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL);
        String gateway = gateway(wifi);
        Result result = test(wifi, NetworkCapabilities.TRANSPORT_WIFI, url);
        return "Wi-Fi detectada.\nRouter: " + gateway + "\n" + result.format() + "\n\n"
                + GuidedDiagnosis.summary(portal, result.dns, result.https);
    }

    private String comparison(URL url) throws InterruptedException {
        String wifi = test(findNetwork(NetworkCapabilities.TRANSPORT_WIFI),
                NetworkCapabilities.TRANSPORT_WIFI, url).format();
        int cellularType = NetworkCapabilities.TRANSPORT_CELLULAR;
        Network cell = findNetwork(cellularType);
        if (cell != null) return "Wi-Fi\n" + wifi + "\n\nDatos móviles\n" + test(cell, cellularType, url).format();

        AtomicReference<Network> obtained = new AtomicReference<>();
        CountDownLatch ready = new CountDownLatch(1);
        ConnectivityManager.NetworkCallback callback = new ConnectivityManager.NetworkCallback() {
            @Override public void onCapabilitiesChanged(Network n, NetworkCapabilities caps) {
                if (caps.hasTransport(cellularType) && !caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) {
                    obtained.set(n);
                    ready.countDown();
                }
            }
            @Override public void onLost(Network n) { obtained.compareAndSet(n, null); }
            @Override public void onUnavailable() { ready.countDown(); }
        };
        boolean registered = false;
        String mobile;
        try {
            NetworkRequest req = new NetworkRequest.Builder().addTransportType(cellularType)
                    .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).build();
            manager.requestNetwork(req, callback);
            registered = true;
            ready.await(5, TimeUnit.SECONDS);
            mobile = test(obtained.get(), cellularType, url).format();
        } catch (RuntimeException e) {
            mobile = "Android no ofreció una red móvil para la prueba.";
        } finally {
            if (registered) {
                try { manager.unregisterNetworkCallback(callback); } catch (IllegalArgumentException ignored) {}
            }
        }
        return "Wi-Fi\n" + wifi + "\n\nDatos móviles\n" + mobile;
    }

    private String gateway(Network n) throws InterruptedException {
        LinkProperties lp = manager.getLinkProperties(n);
        if (lp == null) return "Sin información de rutas.";
        InetAddress gw = null;
        for (RouteInfo route : lp.getRoutes()) {
            if (route.isDefaultRoute() && route.hasGateway()) {
                gw = route.getGateway();
                break;
            }
        }
        if (gw == null) return "Android no mostró una puerta de enlace predeterminada.";
        String address = gw.getHostAddress();
        for (int port : new int[]{443, 80}) {
            if (Thread.currentThread().isInterrupted()) throw new InterruptedException();
            try (Socket socket = n.getSocketFactory().createSocket()) {
                socket.connect(new InetSocketAddress(gw, port), 800);
                return address + " respondió en TCP " + port + ".";
            } catch (ConnectException refused) {
                // A ConnectException may also be a routing error. Do not infer either direction.
            } catch (Exception ignored) {}
        }
        return address + " · sin respuesta útil en TCP 443/80; no prueba que esté caído.";
    }

    private Result test(Network n, int type, URL url) throws InterruptedException {
        if (!hasTransport(n, type)) return new Result(false, false, "Red no disponible; no se usó otra conexión.", "");
        boolean dns = false, https = false;
        String dnsInfo;
        long begin = SystemClock.elapsedRealtime();
        FutureTask<InetAddress[]> task = new FutureTask<>(() -> n.getAllByName(url.getHost()));
        startProbe(task, "netscope-dns-by-network");
        try {
            InetAddress[] answers = task.get(TIMEOUT, TimeUnit.MILLISECONDS);
            dns = answers != null && answers.length > 0;
            dnsInfo = dns ? "resolvió en " + (SystemClock.elapsedRealtime()-begin) + " ms" : "sin direcciones";
        } catch (TimeoutException e) {
            dnsInfo = "sin respuesta en " + TIMEOUT + " ms";
        } catch (ExecutionException e) {
            dnsInfo = "no resolvió";
        } finally {
            task.cancel(true);
        }
        if (!dns) return new Result(false, false, "DNS: " + dnsInfo, "HTTPS: no probado sin resolución DNS.");
        if (Thread.currentThread().isInterrupted()) throw new InterruptedException();
        if (!hasTransport(n, type)) return new Result(true, false, "DNS: " + dnsInfo, "HTTPS: la red dejó de estar disponible.");
        String httpsInfo;
        AtomicReference<HttpsURLConnection> connection = new AtomicReference<>();
        FutureTask<Integer> request = new FutureTask<>(() -> {
            HttpsURLConnection conn = (HttpsURLConnection)n.openConnection(url, Proxy.NO_PROXY);
            try {
                connection.set(conn);
                if (Thread.currentThread().isInterrupted()) throw new InterruptedException();
                conn.setInstanceFollowRedirects(false);
                conn.setUseCaches(false);
                conn.setConnectTimeout(TIMEOUT);
                conn.setReadTimeout(TIMEOUT);
                conn.setRequestMethod("HEAD");
                return conn.getResponseCode();
            } finally {
                conn.disconnect();
                connection.compareAndSet(conn, null);
            }
        });
        begin = SystemClock.elapsedRealtime();
        startProbe(request, "netscope-https-by-network");
        try {
            int code = request.get(HTTPS_DEADLINE, TimeUnit.MILLISECONDS);
            https = code >= 100;
            httpsInfo = https ? "HTTP " + code + " en " + (SystemClock.elapsedRealtime()-begin)
                    + " ms (TLS y respuesta del sitio)" : "sin respuesta HTTP válida";
        } catch (TimeoutException e) {
            httpsInfo = "sin respuesta en " + HTTPS_DEADLINE + " ms";
        } catch (ExecutionException e) {
            httpsInfo = e.getCause() instanceof SSLException ? "falló la conexión TLS" : "sin respuesta válida";
        } finally {
            request.cancel(true);
            HttpsURLConnection active = connection.getAndSet(null);
            if (active != null) active.disconnect();
        }
        return new Result(dns, https, "DNS: " + dnsInfo, "HTTPS: " + httpsInfo);
    }

    private static void startProbe(Runnable job, String name) {
        Thread probe = new Thread(job, name);
        probe.setDaemon(true);
        probe.start();
    }

    private static final class Result {
        final boolean dns, https;
        final String dnsInfo, httpsInfo;
        Result(boolean dns, boolean https, String dnsInfo, String httpsInfo) {
            this.dns = dns; this.https = https;
            this.dnsInfo = dnsInfo; this.httpsInfo = httpsInfo;
        }
        String format() { return dnsInfo + (httpsInfo.isEmpty() ? "" : "\n" + httpsInfo); }
    }
}
