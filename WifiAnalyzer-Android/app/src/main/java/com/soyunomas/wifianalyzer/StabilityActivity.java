package com.soyunomas.wifianalyzer;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

public final class StabilityActivity extends Activity {
    public static final String EXTRA_MODE = "mode";
    public static final String MODE_LOAD = "load";
    private static final long TEN_MINUTES = TimeUnit.MINUTES.toMillis(10);
    private static final long CADENCE = TimeUnit.SECONDS.toMillis(10);
    private static final long LOAD_TIMEOUT = TimeUnit.SECONDS.toMillis(32);

    private final Handler ui = new Handler(Looper.getMainLooper());
    private StabilityNetwork.Session active;
    private Runnable deadline;
    private ConnectivityManager manager;
    private TextView status, output;
    private Button start, upload, stop, copy;
    private boolean loadMode;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        manager = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        loadMode = MODE_LOAD.equals(getIntent().getStringExtra(EXTRA_MODE));
        build();
        if (state != null) output.setText(state.getString("report", ""));
        copy.setEnabled(output.length() > 0);
    }

    private void build() {
        getWindow().setStatusBarColor(UiPalette.BG);
        getWindow().setNavigationBarColor(UiPalette.BG);
        getWindow().getDecorView().setSystemUiVisibility(0);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(UiPalette.BG);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(page);
        setContentView(scroll);
        page.setOnApplyWindowInsetsListener((view, insets) -> {
            int top, bottom;
            if (Build.VERSION.SDK_INT >= 30) {
                WindowInsets stable = insets;
                top = stable.getInsets(WindowInsets.Type.statusBars()).top;
                bottom = Math.max(stable.getInsets(WindowInsets.Type.navigationBars()).bottom,
                        stable.getInsets(WindowInsets.Type.systemGestures()).bottom);
            } else {
                top = insets.getSystemWindowInsetTop();
                bottom = insets.getSystemWindowInsetBottom();
            }
            view.setPadding(dp(16), top + dp(8), dp(16), bottom + dp(20));
            return insets;
        });
        Button back = new Button(this);
        back.setText("‹ Volver");
        back.setAllCaps(false);
        back.setOnClickListener(v -> finish());
        page.addView(back, new LinearLayout.LayoutParams(-2, -2));

        TextView heading = text(loadMode ? "Latencia bajo carga" : "Grabador de microcortes", 24);
        if (Build.VERSION.SDK_INT >= 28) heading.setAccessibilityHeading(true);
        page.addView(heading);
        TextView note = text(loadMode
                ? "Solo Wi-Fi. Al pulsar una prueba, Cloudflare verá tu IP. Límite de transferencia: "
                  + "8 MiB en descarga o 4 MiB en subida, más las sondas HTTPS y sus cabeceras."
                : "Hasta 10 minutos en primer plano, una muestra cada 10 segundos. Solo Wi-Fi. "
                  + "Al iniciar, se consulta www.google.com por DNS y HTTPS: el servicio puede ver tu IP. "
                  + "BSSID, señal y ruta quedan en el teléfono. Una coincidencia no demuestra una causa.", 14);
        note.setTextColor(UiPalette.MUTED);
        note.setPadding(0, dp(7), 0, dp(10));
        page.addView(note);

        start = button(loadMode ? "Probar con descarga (hasta 8 MiB)" : "Iniciar grabación", page);
        start.setOnClickListener(v -> { if (loadMode) beginLoad(false); else beginRecorder(); });
        if (loadMode) {
            upload = button("Probar con subida (hasta 4 MiB)", page);
            upload.setOnClickListener(v -> beginLoad(true));
        }
        stop = button("Detener", page);
        stop.setOnClickListener(v -> end("Detenido. Se conservan las muestras visibles."));
        copy = button("Copiar informe", page);
        copy.setOnClickListener(v -> {
            ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (clipboard != null && output.length() > 0) {
                clipboard.setPrimaryClip(ClipData.newPlainText("NetScope", output.getText()));
                status.setText("Informe copiado. Revísalo antes de compartir.");
            }
        });
        TextView disclosure = text(loadMode
                ? "El tiempo medido incluye conexión y respuesta HTTPS. No es ping ICMP."
                : "El informe puede incluir BSSID e IP local. Android puede ocultar esos datos; se indica en la muestra.", 13);
        disclosure.setTextColor(UiPalette.MUTED);
        page.addView(disclosure);

        status = text("Pendiente de iniciar.", 15);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        status.setPadding(0, dp(12), 0, dp(7));
        page.addView(status);
        output = text("", 15);
        output.setTextIsSelectable(true);
        output.setBackgroundColor(UiPalette.SURFACE);
        output.setPadding(dp(12), dp(10), dp(12), dp(10));
        page.addView(output, new LinearLayout.LayoutParams(-1, -2));
        setRunning(false);
        page.requestApplyInsets();
    }

    private TextView text(String value, int size) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(UiPalette.TEXT);
        return view;
    }

    private Button button(String value, LinearLayout parent) {
        Button view = new Button(this);
        view.setText(value);
        view.setAllCaps(false);
        parent.addView(view, new LinearLayout.LayoutParams(-1, -2));
        return view;
    }
    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    private void setRunning(boolean running) {
        start.setEnabled(!running);
        if (upload != null) upload.setEnabled(!running);
        stop.setEnabled(running);
        copy.setEnabled(!running && output != null && output.length() > 0);
        if (running) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    private StabilityNetwork.Session begin(long timeLimit) {
        if (active != null) return null;
        StabilityNetwork.Session run = new StabilityNetwork.Session();
        active = run;
        output.setText("");
        status.setText("Iniciando…");
        setRunning(true);
        deadline = () -> {
            if (active == run) end("Tiempo máximo alcanzado. Se conservan las muestras visibles.");
        };
        ui.postDelayed(deadline, timeLimit);
        return run;
    }

    private void end(String message) {
        StabilityNetwork.Session run = active;
        if (run == null) return;
        active = null;
        ui.removeCallbacks(deadline);
        deadline = null;
        run.cancel();
        status.setText(message);
        setRunning(false);
    }

    private void append(StabilityNetwork.Session run, String body) {
        ui.post(() -> {
            if (active == run) output.append(body);
        });
    }

    private void showStatus(StabilityNetwork.Session run, String message) {
        ui.post(() -> {
            if (active == run) status.setText(message);
        });
    }

    private void finish(StabilityNetwork.Session run, String message) {
        ui.post(() -> { if (active == run) end(message); });
    }

    @Override protected void onPause() {
        if (active != null) end("Detenido al dejar la pantalla. No hay medición en segundo plano.");
        super.onPause();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putString("report", output.getText().toString());
        super.onSaveInstanceState(state);
    }

    private void beginRecorder() {
        StabilityNetwork.Session run = begin(TEN_MINUTES);
        if (run == null) return;
        run.executor.execute(() -> record(run));
    }

    private void record(StabilityNetwork.Session run) {
        long startMillis = SystemClock.elapsedRealtime();
        Network previousNetwork = null;
        StabilityNetwork.Local previous = null;
        SimpleDateFormat wallClock = new SimpleDateFormat("HH:mm:ss", Locale.getDefault());
        for (int i = 0; i < TEN_MINUTES / CADENCE && run.running(); i++) {
            long wait = startMillis + i * CADENCE - SystemClock.elapsedRealtime();
            if (wait > 0 && !sleep(wait)) return;
            if (!run.running()) return;
            Network network = StabilityNetwork.wifi(manager);
            String at = wallClock.format(new Date());
            int sampleNumber = i + 1;
            showStatus(run, "Grabando · muestra " + sampleNumber + " de 60");
            if (network == null) {
                append(run, at + " · Wi-Fi directa no disponible; no se usaron datos móviles.\n\n");
                previous = null;
                previousNetwork = null;
                continue;
            }

            StabilityNetwork.Local local = StabilityNetwork.local(this, manager, network);
            StringBuilder event = new StringBuilder();
            if (previousNetwork != null && !previousNetwork.equals(network)) event.append(" · cambió la conexión Wi-Fi");
            if (previous != null) {
                if (StabilityMeasurements.changed(previous.bssid, local.bssid)) event.append(" · cambió el punto de acceso");
                if (StabilityMeasurements.changed(previous.gateway, local.gateway)
                        || StabilityMeasurements.changed(previous.interfaceName, local.interfaceName))
                    event.append(" · cambió la ruta observada");
                if (local.rssi != null && previous.rssi != null && previous.rssi - local.rssi >= 10)
                    event.append(" · señal bajó ≥10 dB");
            }
            String dns = StabilityNetwork.dns(run, network);
            StabilityNetwork.Probe probe = StabilityNetwork.checkInternet(run, network);
            String https = probe.status < 0 ? "sin respuesta"
                    : probe.status == 204 ? "OK, " + probe.millis + " ms"
                    : "HTTP " + probe.status + " (respuesta distinta de 204)";
            append(run, at + event + "\nDNS: " + dns + " · HTTPS: " + https
                    + "\nSeñal: " + (local.rssi == null ? "no disponible" : local.rssi + " dBm")
                    + " · BSSID: " + known(local.bssid) + "\nRuta: " + known(local.interfaceName)
                    + " → " + known(local.gateway) + "\n\n");
            previousNetwork = network;
            previous = local;
        }
        finish(run, "Grabación completada.");
    }

    private static String known(String value) { return value == null ? "no disponible" : value; }

    private void beginLoad(boolean uploading) {
        if (active != null) return;
        Network network = StabilityNetwork.wifi(manager);
        if (network == null) {
            status.setText("Conecta el teléfono a Wi-Fi sin VPN para hacer esta prueba.");
            return;
        }
        StabilityNetwork.Session run = begin(LOAD_TIMEOUT);
        if (run == null) return;
        run.executor.execute(() -> measureLoad(run, network, uploading));
    }

    private void measureLoad(StabilityNetwork.Session run, Network network, boolean uploading) {
        ArrayList<Long> idle = new ArrayList<>();
        ArrayList<Long> busy = new ArrayList<>();
        showStatus(run, "Midiendo en reposo…");
        for (int i = 0; i < 6 && run.running(); i++) {
            if (!network.equals(StabilityNetwork.wifi(manager))) {
                finish(run, "Cambió la conexión Wi-Fi. Prueba interrumpida.");
                return;
            }
            long response = StabilityNetwork.loadLatency(run, network);
            if (response >= 0) idle.add(response);
            if (i < 5 && !sleep(180)) return;
        }
        append(run, metrics("En reposo", idle));
        if (!run.running()) return;
        if (idle.isEmpty()) {
            finish(run, "No se pudo medir el servidor sin carga. No se transfirió el fichero de prueba.");
            return;
        }

        showStatus(run, uploading ? "Midiendo durante la subida…" : "Midiendo durante la descarga…");
        Future<Boolean> transfer;
        try {
            transfer = run.executor.submit(() -> StabilityNetwork.transfer(run, network, uploading));
        } catch (java.util.concurrent.RejectedExecutionException stopped) {
            return;
        }
        long deadlineMillis = SystemClock.elapsedRealtime() + 12500;
        boolean changed = false;
        int validResponsesUnderLoad = 0;
        for (int i = 0; i < 18 && run.running() && !transfer.isDone()
                && SystemClock.elapsedRealtime() < deadlineMillis; i++) {
            if (!network.equals(StabilityNetwork.wifi(manager))) {
                changed = true;
                break;
            }
            long before = run.bytes.get();
            long response = StabilityNetwork.loadLatency(run, network);
            long after = run.bytes.get();
            if (StabilityMeasurements.overlapsTransfer(response, after, before)) busy.add(response);
            if (after > before) validResponsesUnderLoad++;
            if (!sleep(125)) return;
        }
        boolean complete = false;
        if (!changed && run.running()) {
            try {
                complete = transfer.get(Math.max(1, deadlineMillis - SystemClock.elapsedRealtime()), TimeUnit.MILLISECONDS);
            } catch (TimeoutException exhausted) {
                transfer.cancel(true);
            } catch (InterruptedException stopped) {
                Thread.currentThread().interrupt();
                return;
            } catch (java.util.concurrent.ExecutionException ignored) {
                // Incomplete transfer is surfaced next to the measurements.
            }
        }
        if (!run.running()) return;
        if (changed) {
            transfer.cancel(true);
            finish(run, "Cambió la conexión Wi-Fi. No se compararon las medidas.");
            return;
        }
        StabilityMeasurements.Summary base = StabilityMeasurements.summarize(idle);
        StabilityMeasurements.Summary load = StabilityMeasurements.summarize(busy);
        String comparison = base.count >= 3 && load.count >= 3
                ? String.format(Locale.getDefault(), "Cambio de mediana: %+.1f ms.\n", load.median - base.median)
                : "Muestras insuficientes para una comparación fiable.\n";
        append(run, "\n" + metrics("Durante la carga", busy) + comparison
                + "Intentos coincidentes con transferencia: " + validResponsesUnderLoad + "\n"
                + "Datos " + (uploading ? "escritos: " : "leídos: ")
                + String.format(Locale.getDefault(), "%.2f MiB", run.bytes.get() / 1048576.0)
                + (complete ? "" : " (transferencia no confirmada o incompleta)") + "\n");
        finish(run, "Medición finalizada.");
    }

    private static String metrics(String tag, List<Long> samples) {
        StabilityMeasurements.Summary stats = StabilityMeasurements.summarize(samples);
        if (stats.count == 0) return tag + ": sin muestras válidas.\n";
        String result = String.format(Locale.getDefault(), "%s: mediana %.1f ms · %d muestra(s)",
                tag, stats.median, stats.count);
        return result + (stats.count >= 5 ? " · p95 " + stats.p95 + " ms" : " · p95 no estimado") + "\n";
    }

    private static boolean sleep(long millis) {
        try {
            Thread.sleep(millis);
            return true;
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return false;
        }
    }
}
