package com.soyunomas.wifianalyzer;

import android.app.Activity;
import android.content.Context;
import android.net.ConnectivityManager;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.InputType;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.Closeable;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.net.Inet4Address;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.net.ssl.HttpsURLConnection;

/** One explicitly paired test, bound to Wi-Fi and active only while this screen is visible. */
public final class GuestIsolationActivity extends Activity {
    private static final String CHECK = "https://connectivitycheck.gstatic.com/generate_204";
    private static final int LISTEN_MS = 90_000;
    private static final int CLIENT_MS = 18_000;
    private static final int FRAME_MS = 2_500;
    private static final int MAX_RECEIVED = 5;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final SecureRandom random = new SecureRandom();
    private Run active;
    private Button receive, connect, stop;
    private TextView output;
    private EditText endpoint, code;
    private CheckBox checkedPeer;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(UiPalette.BG);
        getWindow().setNavigationBarColor(UiPalette.BG);
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(UiPalette.BG);
        scroll.addView(root);
        setContentView(scroll);
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            int top, bottom;
            if (Build.VERSION.SDK_INT >= 30) {
                top = insets.getInsets(WindowInsets.Type.statusBars()).top;
                bottom = Math.max(insets.getInsets(WindowInsets.Type.navigationBars()).bottom,
                        insets.getInsets(WindowInsets.Type.systemGestures()).bottom);
            } else {
                top = insets.getSystemWindowInsetTop();
                bottom = insets.getSystemWindowInsetBottom();
            }
            int pad = (int)(16 * getResources().getDisplayMetrics().density);
            view.setPadding(pad, top + pad, pad, bottom + pad);
            return insets;
        });
        text(root, "Aislamiento de invitados", 23, UiPalette.TEXT);
        text(root, "Conecta ambos móviles a la misma Wi‑Fi. En A, pulsa «Recibir»; en B, "
                + "introduce la dirección y el código que muestra A y pulsa «Comprobar». "
                + "Cada móvil hace una petición HTTPS a Google para verificar su propia salida a Internet "
                + "por Wi‑Fi. No se buscan otros equipos ni se usa la red móvil.", 14, UiPalette.MUTED);
        receive = button(root, "Móvil A · Recibir durante 90 s", this::receive);
        endpoint = field(root, "Dirección del móvil A: IP:puerto", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        code = field(root, "Código de ocho cifras", InputType.TYPE_CLASS_NUMBER);
        checkedPeer = new CheckBox(this);
        checkedPeer.setText("En A ya aparece «Internet por Wi‑Fi: verificado»");
        checkedPeer.setTextColor(UiPalette.TEXT);
        root.addView(checkedPeer);
        connect = button(root, "Móvil B · Comprobar", this::connect);
        stop = button(root, "Detener", () -> stop("Prueba detenida."));
        output = text(root, "Todavía no se ha iniciado ninguna prueba.", 15, UiPalette.TEXT);
        output.setTextIsSelectable(true);
        busy(false);
    }

    private TextView text(LinearLayout root, String value, int size, int color) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setPadding(0, 8, 0, 8);
        root.addView(t);
        return t;
    }

    private EditText field(LinearLayout root, String hint, int inputType) {
        EditText e = new EditText(this);
        e.setSingleLine(true);
        e.setInputType(inputType);
        e.setHint(hint);
        e.setTextColor(UiPalette.TEXT);
        e.setHintTextColor(UiPalette.MUTED);
        root.addView(e);
        return e;
    }

    private Button button(LinearLayout root, String caption, Runnable click) {
        Button b = new Button(this);
        b.setAllCaps(false);
        b.setText(caption);
        b.setTextColor(UiPalette.BLUE);
        b.setOnClickListener(v -> click.run());
        root.addView(b);
        return b;
    }

    private void busy(boolean busy) {
        receive.setEnabled(!busy);
        connect.setEnabled(!busy);
        endpoint.setEnabled(!busy);
        code.setEnabled(!busy);
        checkedPeer.setEnabled(!busy);
        stop.setEnabled(busy);
    }

    private static final class Wifi {
        final Network network;
        final Inet4Address own;
        final int prefix;

        Wifi(Network network, Inet4Address own, int prefix) {
            this.network = network;
            this.own = own;
            this.prefix = prefix;
        }

        boolean allows(String target) {
            return GuestIsolationProtocol.allowedPeer(own.getHostAddress(), prefix, target);
        }
    }

    private Wifi wifi() {
        ConnectivityManager cm = (ConnectivityManager)getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) return null;
        Network current = cm.getActiveNetwork();
        Wifi other = null;
        for (Network network : cm.getAllNetworks()) {
            NetworkCapabilities caps = cm.getNetworkCapabilities(network);
            if (caps == null || !caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                    || !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)) continue;
            LinkProperties props = cm.getLinkProperties(network);
            if (props == null) continue;
            for (LinkAddress addr : props.getLinkAddresses()) {
                if (!(addr.getAddress() instanceof Inet4Address)
                        || !GuestIsolationProtocol.privateIpv4(addr.getAddress().getHostAddress())) continue;
                Wifi candidate = new Wifi(network, (Inet4Address)addr.getAddress(), addr.getPrefixLength());
                if (network.equals(current)) return candidate;
                if (other != null && !other.network.equals(network)) return null;
                other = candidate;
                break;
            }
        }
        return other;
    }

    /** Closes any waiting listener, peer and HTTPS connection when the session stops. */
    private static final class Run {
        final long endsAt;
        final List<Closeable> handles = new ArrayList<>();
        volatile boolean cancelled;
        volatile HttpsURLConnection check;
        Thread worker;

        Run(int duration) { endsAt = SystemClock.elapsedRealtime() + duration; }

        synchronized <T extends Closeable> T own(T handle) throws IOException {
            if (cancelled) {
                handle.close();
                throw new IOException("Cancelled");
            }
            handles.add(handle);
            return handle;
        }

        synchronized void release(Closeable handle) { handles.remove(handle); }

        synchronized void cancel() {
            cancelled = true;
            if (worker != null) worker.interrupt();
            for (Closeable handle : handles) {
                try { handle.close(); } catch (IOException ignored) {}
            }
            handles.clear();
            HttpsURLConnection connection = check;
            if (connection != null) {
                try { connection.disconnect(); } catch (RuntimeException ignored) {}
            }
        }
    }

    private interface Job { void run(Run run); }

    private void launch(int duration, Job job) {
        if (active != null) return;
        Run run = new Run(duration);
        active = run;
        busy(true);
        output.setText("Comprobando Internet por Wi‑Fi…");
        run.worker = new Thread(() -> job.run(run), "netscope-guest-test");
        run.worker.start();
        ui.postDelayed(() -> {
            if (active == run) end(run, "Tiempo límite alcanzado.");
        }, duration + 800L);
    }

    private void post(Run run, String result) {
        ui.post(() -> {
            if (active == run && !run.cancelled) output.setText(result);
        });
    }

    private void done(Run run, String result) {
        ui.post(() -> {
            if (active == run) end(run, result);
        });
    }

    private void end(Run run, String result) {
        active = null;
        run.cancel();
        output.setText(result);
        busy(false);
    }

    private void stop(String reason) {
        if (active != null) end(active, reason);
    }

    @Override protected void onStop() {
        super.onStop();
        stop("Prueba detenida al salir de la pantalla.");
    }

    private static boolean https(Run run, Wifi wifi) {
        HttpsURLConnection connection = null;
        try {
            if (run.cancelled) return false;
            connection = (HttpsURLConnection)wifi.network.openConnection(new URL(CHECK), Proxy.NO_PROXY);
            run.check = connection;
            if (run.cancelled) return false;
            connection.setInstanceFollowRedirects(false);
            connection.setUseCaches(false);
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(3_000);
            connection.setReadTimeout(3_000);
            return connection.getResponseCode() == 204;
        } catch (IOException | RuntimeException e) {
            return false;
        } finally {
            if (connection != null) connection.disconnect();
            run.check = null;
        }
    }

    private static String internet(boolean verified) {
        return "Internet por Wi‑Fi: " + (verified ? "verificado" : "no verificado")
                + (verified ? " (HTTPS 204)." : " (la prueba HTTPS no dio 204).");
    }

    private int remaining(long deadline) throws SocketTimeoutException {
        long left = deadline - SystemClock.elapsedRealtime();
        if (left <= 0) throw new SocketTimeoutException("Deadline reached");
        return (int)Math.min(left, Integer.MAX_VALUE);
    }

    private byte[] frame(Socket socket, int size, long deadline) throws IOException {
        InputStream in = socket.getInputStream();
        byte[] bytes = new byte[size];
        int offset = 0;
        while (offset < size) {
            socket.setSoTimeout(remaining(deadline));
            int count = in.read(bytes, offset, size - offset);
            if (count < 0) throw new EOFException("Incomplete frame");
            offset += count;
        }
        return bytes;
    }

    private void receive() {
        Wifi wifi = wifi();
        if (wifi == null) {
            output.setText("Conecta una Wi‑Fi con una IPv4 local compatible para continuar.");
            return;
        }
        String token = String.format(Locale.ROOT, "%08d", random.nextInt(100_000_000));
        launch(LISTEN_MS, run -> {
            boolean online = https(run, wifi);
            String evidence = internet(online);
            if (run.cancelled) return;
            try (ServerSocket server = run.own(new ServerSocket())) {
                server.bind(new InetSocketAddress(wifi.own, 0), 2);
                post(run, evidence + "\n\nEn B escribe:\n Dirección: " + wifi.own.getHostAddress()
                        + ":" + server.getLocalPort() + "\n Código: " + token
                        + "\n\nMantén esta pantalla abierta. La sesión dura como máximo 90 segundos.");
                for (int attempt = 0; attempt < MAX_RECEIVED && !run.cancelled; attempt++) {
                    server.setSoTimeout(remaining(run.endsAt));
                    Socket peer = run.own(server.accept());
                    try (Socket ignored = peer) {
                        if (!wifi.allows(peer.getInetAddress().getHostAddress())) continue;
                        long frameDeadline = Math.min(run.endsAt, SystemClock.elapsedRealtime() + FRAME_MS);
                        Boolean peerInternet = GuestIsolationProtocol.readRequest(
                                frame(peer, GuestIsolationProtocol.REQUEST_SIZE, frameDeadline), token);
                        if (peerInternet == null) continue;
                        peer.getOutputStream().write(GuestIsolationProtocol.response(online));
                        if ((frame(peer, 1, frameDeadline)[0] & 255) != GuestIsolationProtocol.ACK) continue;
                        done(run, evidence + "\nInternet en B: "
                                + (peerInternet ? "verificado por B." : "no verificado por B.")
                                + "\n\nLos dos móviles se comunicaron por TCP en esta Wi‑Fi.");
                        return;
                    } catch (IOException ignored) {
                        // A single invalid or incomplete request does not terminate the session.
                    } finally {
                        run.release(peer);
                    }
                }
                done(run, evidence + "\nNo llegó una prueba válida. No se puede confirmar el aislamiento.");
            } catch (SocketTimeoutException e) {
                done(run, evidence + "\nNo llegó una prueba válida a tiempo. No se puede confirmar el aislamiento.");
            } catch (IOException | RuntimeException e) {
                done(run, evidence + "\nNo se pudo mantener la escucha Wi‑Fi.");
            }
        });
    }

    private void connect() {
        Wifi wifi = wifi();
        if (wifi == null) {
            output.setText("Conecta una Wi‑Fi con una IPv4 local compatible para continuar.");
            return;
        }
        String[] parts = endpoint.getText().toString().trim().split(":", -1);
        String token = code.getText().toString().trim();
        if (parts.length != 2 || !parts[1].matches("[0-9]{1,5}")
                || !wifi.allows(parts[0]) || !GuestIsolationProtocol.validCode(token)) {
            output.setText("Copia en B la dirección IP:puerto local y el código de ocho cifras que muestra A. "
                    + "Los dos móviles deben estar en la misma subred Wi‑Fi.");
            return;
        }
        int port = Integer.parseInt(parts[1]);
        if (port < 1024 || port > 65535) {
            output.setText("El puerto no coincide con un puerto de escucha válido. Revisa la dirección de A.");
            return;
        }
        boolean reportedPeerInternet = checkedPeer.isChecked();
        launch(CLIENT_MS, run -> {
            boolean online = https(run, wifi);
            String evidence = internet(online);
            if (run.cancelled) return;
            post(run, evidence + "\nComprobando la comunicación con A…");
            boolean tcpConnected = false;
            try (Socket socket = run.own(wifi.network.getSocketFactory().createSocket())) {
                socket.bind(new InetSocketAddress(wifi.own, 0));
                socket.connect(new InetSocketAddress(parts[0], port), 2_500);
                tcpConnected = true;
                socket.getOutputStream().write(GuestIsolationProtocol.request(token, online));
                Boolean peerInternet = GuestIsolationProtocol.readResponse(
                        frame(socket, GuestIsolationProtocol.REPLY_SIZE,
                                Math.min(run.endsAt, SystemClock.elapsedRealtime() + FRAME_MS)));
                if (peerInternet == null) throw new IOException("Unexpected reply");
                socket.getOutputStream().write(GuestIsolationProtocol.ACK);
                done(run, evidence + "\nInternet en A: "
                        + (peerInternet ? "verificado por A." : "no verificado por A.")
                        + "\n\nLos dos móviles se comunicaron por TCP en esta Wi‑Fi. "
                        + "El resultado no verifica otros equipos ni protocolos.");
            } catch (IOException | RuntimeException e) {
                GuestIsolationProtocol.Finding finding = GuestIsolationProtocol.finding(false, online, reportedPeerInternet);
                String summary;
                if (tcpConnected) {
                    summary = "Hubo conexión TCP con esa dirección, pero no se identificó a A. "
                            + "No indica aislamiento.";
                } else if (finding == GuestIsolationProtocol.Finding.POSSIBLE_ISOLATION) {
                    summary = "El aislamiento de clientes es posible, no está confirmado.";
                } else {
                    summary = "Resultado no concluyente. No se verificó la salida a Internet de los dos móviles.";
                }
                done(run, evidence + "\nInternet en A: "
                        + (reportedPeerInternet ? "verificado según la pantalla de A." : "sin confirmación.")
                        + "\n\nNo se recibió una respuesta válida de A. " + summary
                        + "\nRevisa la dirección, el código, el tiempo de escucha y posibles cortafuegos.");
            }
        });
    }
}
