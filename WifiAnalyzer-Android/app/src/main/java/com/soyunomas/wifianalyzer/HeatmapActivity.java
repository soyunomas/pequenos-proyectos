package com.soyunomas.wifianalyzer;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.*;
import android.net.ConnectivityManager;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.RouteInfo;
import android.net.Uri;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Bundle;
import android.util.AtomicFile;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.ArrayList;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.Locale;

/** Offline manual Wi-Fi survey. Heatmap interpolates only measured phone RSSI values. */
public final class HeatmapActivity extends Activity {
    private static final int INK=UiPalette.TEXT,BLUE=UiPalette.BLUE;
    private final ArrayList<CoverageSession.Point> samples=new ArrayList<>();
    private Bitmap floor;
    private Chart chart;
    private TextView status, accessPoint, legend;
    private String fixedBssid="", fixedSsid="";
    private long lastMeasurementAt;
    private float radius=0.15f;
    private int radiusLevel=1;
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);
        getWindow().setStatusBarColor(UiPalette.BG);
        getWindow().setNavigationBarColor(UiPalette.BG);
        getWindow().getDecorView().setSystemUiVisibility(0);
        LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setBackgroundColor(UiPalette.BG);
        setContentView(root);
        root.setOnApplyWindowInsetsListener((view,insets)->{
            int top,bottom;
            if(Build.VERSION.SDK_INT>=30){
                top=insets.getInsets(WindowInsets.Type.statusBars()).top;
                bottom=Math.max(insets.getInsets(WindowInsets.Type.navigationBars()).bottom,
                    insets.getInsets(WindowInsets.Type.systemGestures()).bottom);
            }else{top=insets.getSystemWindowInsetTop();bottom=insets.getSystemWindowInsetBottom();}
            int d=(int)(getResources().getDisplayMetrics().density*12);
            view.setPadding(d,top+d,d,bottom+d);return insets;
        });
        TextView heading=new TextView(this);
        heading.setText("Mapa de cobertura Wi-Fi");heading.setTextColor(INK);heading.setTextSize(23);
        heading.setPadding(5,6,5,8);root.addView(heading);
        TextView help=new TextView(this);help.setTextColor(UiPalette.MUTED);help.setTextSize(13);
        help.setText("Abre un plano y toca cada lugar donde estés físicamente. "+
            "Solo se colorean zonas próximas a las mediciones; el resto permanece SIN DATOS. "+
            "No es un modelo de propagación radioeléctrica.");
        root.addView(help);
        accessPoint=new TextView(this);
        accessPoint.setTextColor(INK);accessPoint.setTextSize(12);
        accessPoint.setPadding(5,12,5,0);
        accessPoint.setText("Red medida: se fijará en el primer punto (SSID/BSSID).");
        root.addView(accessPoint);
        legend=new TextView(this);legend.setTextSize(12);legend.setTextColor(INK);
        legend.setPadding(5,7,5,0);
        legend.setText("RSSI: verde ≥ −53 · verde claro −65 · amarillo −78 · rojo ≤ −90 dBm; "+
            "sin color = SIN DATOS.");
        root.addView(legend);
        LinearLayout scale=new LinearLayout(this);
        int[] stops={-90,-78,-65,-53,-40};
        for(int dbm:stops){
            LinearLayout cell=new LinearLayout(this);cell.setOrientation(1);
            View swatch=new View(this);
            swatch.setBackgroundColor(CoverageSurface.color(dbm));
            cell.addView(swatch,new LinearLayout.LayoutParams(-1,8));
            TextView value=new TextView(this);value.setText(dbm+"");
            value.setTextSize(10);value.setTextColor(INK);
            value.setGravity(android.view.Gravity.CENTER_HORIZONTAL);
            cell.addView(value);
            scale.addView(cell,new LinearLayout.LayoutParams(0,-2,1));
        }
        root.addView(scale);
        status=new TextView(this);status.setTextColor(BLUE);status.setTextSize(13);
        status.setPadding(5,14,5,10);status.setText("Sin plano. Sin mediciones.");
        root.addView(status);
        chart=new Chart();root.addView(chart,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout row=new LinearLayout(this);
        addButton(row,"Plano",()->open());
        addButton(row,"Deshacer",()->{
            if(!samples.isEmpty())samples.remove(samples.size()-1);
            if(samples.isEmpty()){fixedBssid="";fixedSsid="";lastMeasurementAt=0;}
            saveCurrent();update();
        });
        addButton(row,"Radio",()->{
            radiusLevel=(radiusLevel+1)%3;
            radius=radiusLevel==0?.09f:radiusLevel==1?.15f:.21f;
            saveCurrent();update();
        });
        LinearLayout rowMore=new LinearLayout(this);
        addButton(rowMore,"Reiniciar",()->new AlertDialog.Builder(this)
            .setTitle("Borrar mediciones")
            .setMessage("Se borrarán los puntos de este plano para empezar otra medición.")
            .setPositiveButton("Borrar",(d,w)->{
                samples.clear();fixedBssid="";fixedSsid="";lastMeasurementAt=0;saveCurrent();update();
            }).setNegativeButton("Cancelar",null).show());
        addButton(rowMore,"Exportar",()->export());
        addButton(rowMore,"Sesiones",()->showSessions());
        root.addView(row);root.addView(rowMore);root.requestApplyInsets();
        String last=prefs().getString("last","");
        if(!last.isEmpty()){
            try{activate(read(last),null);}catch(IOException|RuntimeException e){note("No se pudo recuperar el último mapa.");}
        }
    }
    private static final int MAX_SESSIONS=24;
    private static final java.util.regex.Pattern ID=java.util.regex.Pattern.compile("[0-9a-f-]{36}");
    private final ExecutorService gatewayWorker=Executors.newSingleThreadExecutor();
    private Future<?> gatewayTask;
    private final Object gatewayLock=new Object();
    private Socket gatewaySocket;
    private int gatewayGeneration;
    private CoverageSession active;
    private boolean measureGateway;
    private File mapDirectory(){
        File dir=new File(getFilesDir(),"coverage-sessions");
        if(!dir.isDirectory()&&!dir.mkdirs())throw new IllegalStateException("No se pudo abrir la carpeta local");
        return dir;
    }
    private File localFile(String id,String suffix){
        if(!ID.matcher(id).matches())throw new IllegalArgumentException("Identificador de sesión inválido");
        return new File(mapDirectory(),id+suffix);
    }
    private android.content.SharedPreferences prefs(){
        return getSharedPreferences("coverage-session",MODE_PRIVATE);
    }
    private String date(long time){
        return java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT,
            java.text.DateFormat.SHORT).format(new java.util.Date(time));
    }
    private void save(CoverageSession s)throws IOException{
        AtomicFile file=new AtomicFile(localFile(s.id,".map"));
        FileOutputStream stream=file.startWrite();
        try{
            s.write(new DataOutputStream(stream));
            file.finishWrite(stream);
        }catch(IOException|RuntimeException e){file.failWrite(stream);throw e;}
    }
    private CoverageSession read(String id)throws IOException{
        AtomicFile file=new AtomicFile(localFile(id,".map"));
        try(DataInputStream in=new DataInputStream(file.openRead())){
            CoverageSession s=CoverageSession.read(in);
            if(!id.equals(s.id)||!ID.matcher(s.floor).matches())throw new IOException("Sesión no válida");
            return s;
        }
    }
    private ArrayList<CoverageSession> sessions(){
        ArrayList<CoverageSession> result=new ArrayList<>();
        File[] files=mapDirectory().listFiles((dir,name)->name.endsWith(".map")||
            name.endsWith(".map.bak"));
        if(files==null)return result;
        java.util.HashSet<String> seen=new java.util.HashSet<>();
        for(File f:files){
            String id=f.getName().substring(0,f.getName().indexOf(".map"));
            try{if(seen.add(id))result.add(read(id));}catch(IOException|RuntimeException ignored){}
        }
        result.sort((a,b)->Long.compare(b.time,a.time));
        return result;
    }
    private void storeFloor(String id,Bitmap image)throws IOException{
        AtomicFile file=new AtomicFile(localFile(id,".png"));
        FileOutputStream stream=file.startWrite();
        try{
            if(!image.compress(Bitmap.CompressFormat.PNG,100,stream))throw new IOException("No se pudo guardar el plano");
            file.finishWrite(stream);
        }catch(IOException|RuntimeException e){file.failWrite(stream);throw e;}
    }
    private void activate(CoverageSession s,Bitmap image)throws IOException{
        if(image==null){
            try(InputStream input=new AtomicFile(localFile(s.floor,".png")).openRead()){
                image=BitmapFactory.decodeStream(input);
            }
            if(image==null)throw new IOException("El plano local no se puede leer");
        }
        stopGateway();
        active=s;
        floor=image;
        samples.clear();samples.addAll(s.points);
        fixedBssid=s.bssid;fixedSsid=s.ssid;
        lastMeasurementAt=0;
        radiusLevel=s.radius;
        radius=radiusLevel==0?.09f:radiusLevel==1?.15f:.21f;
        prefs().edit().putString("last",s.id).apply();
        update();
    }
    private void saveCurrent(){
        if(active==null)return;
        active.points.clear();active.points.addAll(samples);
        active.radius=radiusLevel;active.bssid=fixedBssid;active.ssid=fixedSsid;
        try{save(active);}catch(IOException|RuntimeException e){
            Toast.makeText(this,"No se pudo guardar la sesión local.",Toast.LENGTH_LONG).show();
        }
    }
    private void createFloor(Bitmap image)throws IOException{
        if(sessions().size()>=MAX_SESSIONS)throw new IOException("Límite de 24 sesiones; elimina una que ya no uses.");
        String id=UUID.randomUUID().toString();
        long now=System.currentTimeMillis();
        CoverageSession s=new CoverageSession(id,id,"","Mapa "+date(now),now,1,"","");
        try{storeFloor(id,image);save(s);}
        catch(IOException|RuntimeException e){
            new AtomicFile(localFile(id,".png")).delete();
            throw e;
        }
        activate(s,image);
    }
    private void showSessions(){
        new AlertDialog.Builder(this).setTitle("Sesiones de cobertura")
            .setItems(new String[]{"Abrir sesión guardada","Cambiar nombre",
                "Nueva medición sobre los mismos puntos","Ver comparación por punto",
                "Medir latencia al router: "+(measureGateway?"sí":"no"),"Eliminar sesión guardada"},
                (d,i)->{
                    if(i==0)chooseSession(false);
                    else if(i==1)rename();
                    else if(i==2)startComparison();
                    else if(i==3)showComparison();
                    else if(i==4)toggleLatency();
                    else chooseSession(true);
                }).setNegativeButton("Cerrar",null).show();
    }
    private void chooseSession(boolean remove){
        ArrayList<CoverageSession> saved=sessions();
        if(saved.isEmpty()){note("Todavía no hay sesiones guardadas.");return;}
        String[] labels=new String[saved.size()];
        for(int i=0;i<saved.size();i++){
            CoverageSession s=saved.get(i);
            labels[i]=s.name+" · "+date(s.time)+" · "+s.points.size()+" puntos";
        }
        new AlertDialog.Builder(this).setTitle(remove?"Eliminar sesión":"Abrir sesión")
            .setItems(labels,(d,i)->{
                CoverageSession chosen=saved.get(i);
                if(remove){
                    new AlertDialog.Builder(this).setTitle("Eliminar "+chosen.name)
                        .setMessage("Se borrará esta sesión local. Las demás sesiones no cambian.")
                        .setPositiveButton("Eliminar",(v,b)->removeSession(chosen))
                        .setNegativeButton("Cancelar",null).show();
                }else{try{activate(chosen,null);}catch(IOException|RuntimeException e){note("No se pudo abrir la sesión.");}}
            }).setNegativeButton("Cancelar",null).show();
    }
    private void removeSession(CoverageSession chosen){
        new AtomicFile(localFile(chosen.id,".map")).delete();
        boolean used=false;
        for(CoverageSession s:sessions())if(s.floor.equals(chosen.floor)){used=true;break;}
        if(!used)new AtomicFile(localFile(chosen.floor,".png")).delete();
        if(active!=null&&active.id.equals(chosen.id)){
            stopGateway();active=null;floor=null;samples.clear();fixedBssid="";fixedSsid="";
            prefs().edit().remove("last").apply();update();
        }
    }
    private void rename(){
        if(active==null){note("Abre primero una sesión.");return;}
        EditText name=new EditText(this);
        name.setSingleLine(true);name.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(80)});
        name.setText(active.name);
        new AlertDialog.Builder(this).setTitle("Nombre de la sesión").setView(name)
            .setPositiveButton("Guardar",(d,b)->{
                String newName=name.getText().toString().trim();
                if(!newName.isEmpty()){active.name=newName;saveCurrent();update();}
            }).setNegativeButton("Cancelar",null).show();
    }
    private void startComparison(){
        if(active==null||samples.isEmpty()){note("Mide al menos un punto antes de crear una comparación.");return;}
        if(sessions().size()>=MAX_SESSIONS){note("Límite de 24 sesiones; elimina una que ya no uses.");return;}
        long now=System.currentTimeMillis();
        CoverageSession s=new CoverageSession(UUID.randomUUID().toString(),active.floor,active.id,
            "Comparación "+date(now),now,radiusLevel,"","");
        // Keep a snapshot, so editing or deleting the older session won't shift the points.
        for(CoverageSession.Point p:samples)s.references.add(
            new CoverageSession.Point(p.x,p.y,p.dbm,0,p.latencyMs,p.port));
        try{
            save(s);activate(s,floor);
            note("Colócate en cada ubicación real y toca su número para volver a medir.");
        }catch(IOException|RuntimeException e){note("No se pudo crear la sesión de comparación.");}
    }
    private void showComparison(){
        if(active==null||active.references.isEmpty()){note("Abre o crea una sesión de comparación.");return;}
        StringBuilder text=new StringBuilder("Solo puntos medidos en ambas sesiones. Un cambio no identifica su causa.\n\n");
        int count=0;
        for(CoverageSession.Point p:samples){
            if(p.reference<=0||p.reference>active.references.size())continue;
            CoverageSession.Point ref=active.references.get(p.reference-1);
            text.append(String.format(Locale.getDefault(),"Punto %d: %d → %d dBm (%+d dB)",
                p.reference,ref.dbm,p.dbm,p.dbm-ref.dbm));
            if(ref.latencyMs>=0&&p.latencyMs>=0&&ref.port==p.port)text.append(
                String.format(Locale.getDefault()," · TCP %d: %d → %d ms",p.port,ref.latencyMs,p.latencyMs));
            else text.append(" · TCP no comparable");
            text.append('\n');count++;
        }
        if(count==0)text.append("Todavía no has repetido ningún punto.");
        new AlertDialog.Builder(this).setTitle("Comparación medida").setMessage(text)
            .setPositiveButton("Cerrar",null).show();
    }
    private void toggleLatency(){
        if(measureGateway){measureGateway=false;stopGateway();note("Latencia al router desactivada.");return;}
        new AlertDialog.Builder(this).setTitle("Latencia local al router")
            .setMessage("Al marcar un punto se probará una apertura TCP en el puerto HTTPS o HTTP del router, exclusivamente mediante la Wi-Fi conectada. No se envían datos de aplicación. Si no responde, queda como no medida. La prueba no equivale a ping.")
            .setPositiveButton("Activar",(d,i)->{measureGateway=true;note("Latencia al router activada.");})
            .setNegativeButton("Cancelar",null).show();
    }
    private void note(String message){Toast.makeText(this,message,Toast.LENGTH_LONG).show();}
    private void stopGateway(){
        synchronized(gatewayLock){
            gatewayGeneration++;
            if(gatewayTask!=null)gatewayTask.cancel(true);
            gatewayTask=null;
            if(gatewaySocket!=null){try{gatewaySocket.close();}catch(IOException ignored){}gatewaySocket=null;}
        }
    }
    @Override protected void onStop(){stopGateway();super.onStop();}
    @Override protected void onDestroy(){stopGateway();gatewayWorker.shutdownNow();super.onDestroy();}
    @SuppressWarnings("deprecation")
    private void measureGateway(CoverageSession session,CoverageSession.Point point,String expectedBssid){
        if(!measureGateway)return;
        ConnectivityManager manager=(ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE);
        if(manager==null)return;
        Network wifi=null;
        try{
            for(Network n:manager.getAllNetworks()){
                NetworkCapabilities caps=manager.getNetworkCapabilities(n);
                if(caps==null||!caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)||
                        !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN))continue;
                if(wifi!=null)return; // don't guess which network is the measured Wi-Fi
                wifi=n;
            }
        }catch(SecurityException unavailable){return;}
        if(wifi==null)return;
        LinkProperties properties=manager.getLinkProperties(wifi);
        if(properties==null)return;
        InetAddress gateway=null;
        for(RouteInfo route:properties.getRoutes()){
            InetAddress candidate=route.getGateway();
            if(route.isDefaultRoute()&&candidate instanceof Inet4Address&&!candidate.isAnyLocalAddress()){
                gateway=candidate;break;
            }
        }
        if(gateway==null)return;
        final Network network=wifi;
        final InetAddress router=gateway;
        stopGateway();
        final int generation;
        synchronized(gatewayLock){generation=gatewayGeneration;}
        gatewayTask=gatewayWorker.submit(()->{
            for(int port:new int[]{443,80}){
                if(Thread.currentThread().isInterrupted())return;
                try(Socket socket=network.getSocketFactory().createSocket()){
                    synchronized(gatewayLock){
                        if(generation!=gatewayGeneration)return;
                        gatewaySocket=socket;
                    }
                    long start=android.os.SystemClock.elapsedRealtime();
                    socket.connect(new InetSocketAddress(router,port),1050);
                    int elapsed=(int)(android.os.SystemClock.elapsedRealtime()-start);
                    runOnUiThread(()->{
                        synchronized(gatewayLock){if(generation!=gatewayGeneration)return;}
                        WifiInfo now=currentWifi();
                        if(active!=session||!samples.contains(point)||now==null||
                                !expectedBssid.equalsIgnoreCase(now.getBSSID()))return;
                        point.latencyMs=elapsed;point.port=port;
                        saveCurrent();update();
                    });
                    return;
                }catch(IOException|RuntimeException ignored){/* no measurable TCP response */}
                finally{synchronized(gatewayLock){if(generation==gatewayGeneration)gatewaySocket=null;}}
            }
        });
    }

    private void addButton(LinearLayout row,String title,Runnable action){
        Button b=new Button(this);b.setText(title);b.setAllCaps(false);b.setTextColor(BLUE);
        b.setOnClickListener(v->action.run());
        row.addView(b,new LinearLayout.LayoutParams(0,-2,1));
    }
    private void open(){
        Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.setType("image/*");intent.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(intent,201);
    }
    private void export(){
        if(floor==null||samples.isEmpty()){
            Toast.makeText(this,"Carga un plano y toma mediciones.",Toast.LENGTH_SHORT).show();return;
        }
        Intent intent=new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.setType("image/png");intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.putExtra(Intent.EXTRA_TITLE,"netscope-cobertura.png");
        startActivityForResult(intent,202);
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(result!=RESULT_OK||data==null||data.getData()==null)return;
        Uri uri=data.getData();
        if(request==201){
            try{
                BitmapFactory.Options opts=new BitmapFactory.Options();
                opts.inJustDecodeBounds=true;
                try(InputStream in=getContentResolver().openInputStream(uri)){BitmapFactory.decodeStream(in,null,opts);}
                opts.inJustDecodeBounds=false;opts.inSampleSize=1;
                while(opts.outWidth/opts.inSampleSize>1600||opts.outHeight/opts.inSampleSize>1600)
                    opts.inSampleSize*=2;
                Bitmap resultBitmap;
                try(InputStream in=getContentResolver().openInputStream(uri)){
                    resultBitmap=BitmapFactory.decodeStream(in,null,opts);
                }
                if(resultBitmap==null)throw new IllegalArgumentException("La imagen está vacía");
                createFloor(resultBitmap);
            }catch(Exception e){Toast.makeText(this,"Error al cargar plano: "+e.getMessage(),Toast.LENGTH_LONG).show();}
        }else if(request==202){
            try(OutputStream out=getContentResolver().openOutputStream(uri)){
                if(out==null)throw new IllegalArgumentException("Destino inválido");
                int w=Math.min(1400,Math.max(1,chart.getWidth()));
                int h=Math.min(1400,Math.max(1,chart.getHeight()));
                Bitmap bitmap=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
                Canvas c=new Canvas(bitmap);
                c.scale((float)w/chart.getWidth(),(float)h/chart.getHeight());
                chart.draw(c);
                bitmap.compress(Bitmap.CompressFormat.PNG,95,out);
                bitmap.recycle();
                Toast.makeText(this,"Mapa guardado",Toast.LENGTH_SHORT).show();
                ToolHistory.add("Mapa de cobertura","Wi-Fi local",
                    samples.size()+" mediciones en plano; archivo PNG generado.");
            }catch(Exception e){Toast.makeText(this,"Error al guardar mapa",Toast.LENGTH_LONG).show();}
        }
    }
    @SuppressWarnings("deprecation")
    private WifiInfo currentWifi(){
        WifiManager wm=(WifiManager)getApplicationContext().getSystemService(WIFI_SERVICE);
        return wm==null?null:wm.getConnectionInfo();
    }

    private void update(){
        int min=0,max=0;
        if(!samples.isEmpty()){
            min=max=samples.get(0).dbm;
            for(CoverageSession.Point sample:samples){
                min=Math.min(min,sample.dbm);
                max=Math.max(max,sample.dbm);
            }
        }
        String level=radiusLevel==0?"corto":radiusLevel==1?"medio":"amplio";
        String message=samples.size()+" mediciones locales · radio "+level+
            (samples.isEmpty()?" · sin mediciones": " · RSSI "+min+"…"+max+" dBm");
        if(samples.size()>=3 && max-min<=2)
            message+="\nAviso: las señales son casi iguales; no existe contraste medido.";
        message+="\nLas áreas no medidas permanecen sin colorear.";
        if(active!=null){
            int paired=0, measuredRtt=0;
            for(CoverageSession.Point p:samples){
                if(p.reference>0)paired++;
                if(p.latencyMs>=0)measuredRtt++;
            }
            message=active.name+" · "+date(active.time)+"\n"+message;
            if(!active.references.isEmpty())message+="\nComparación: "+paired+"/"+active.references.size()+" puntos repetidos.";
            if(measureGateway||measuredRtt>0)message+="\nLatencia TCP al router: "+measuredRtt+" puntos medidos.";
        }
        status.setText(message);
        accessPoint.setText(fixedBssid.isEmpty()
            ?"Red medida: se fijará al tomar el primer punto."
            :"Red medida: "+fixedSsid+" · "+fixedBssid+
                "\nNo se mezclan lecturas de distintos BSSID.");
        chart.invalidate();
    }

    private final class Chart extends View{
        private final Paint p=new Paint(3);
        private final RectF area=new RectF();
        Chart(){super(HeatmapActivity.this);setBackgroundColor(UiPalette.SURFACE);}
        private void bounds(){
            if(floor==null){area.set(0,0,getWidth(),getHeight());return;}
            float scale=Math.min((float)getWidth()/floor.getWidth(),(float)getHeight()/floor.getHeight());
            float w=floor.getWidth()*scale,h=floor.getHeight()*scale;
            area.set((getWidth()-w)/2f,(getHeight()-h)/2f,(getWidth()+w)/2f,(getHeight()+h)/2f);
        }
        @Override protected void onDraw(Canvas canvas){
            super.onDraw(canvas);bounds();
            if(floor==null){
                p.setTextSize(36);p.setColor(UiPalette.MUTED);
                canvas.drawText("Selecciona un plano",20,65,p);return;
            }
            p.setColor(0xFFFFFFFF);p.setAlpha(255);
            canvas.drawBitmap(floor,null,area,p);
            if(!samples.isEmpty()){
                // Never extrapolate coverage across unmeasured parts of the floor.
                int cols=38;
                int rows=Math.max(16,Math.round(cols*area.height()/Math.max(1f,area.width())));
                rows=Math.min(70,rows);
                float cw=area.width()/cols,ch=area.height()/rows;
                ArrayList<CoverageSurface.Sample> observed=new ArrayList<>(samples.size());
                for(CoverageSession.Point sample:samples)
                    observed.add(new CoverageSurface.Sample(sample.x,sample.y,sample.dbm));
                float aspect=area.width()/Math.max(1f,area.height());
                for(int y=0;y<rows;y++)for(int x=0;x<cols;x++){
                    float cx=(x+.5f)/cols,cy=(y+.5f)/rows;
                    CoverageSurface.Estimate estimate=
                        CoverageSurface.estimate(observed,cx,cy,aspect,radius);
                    if(estimate==null)continue; // Unknown area: keep the original plan.
                    p.setColor(CoverageSurface.color(estimate.dbm));
                    p.setAlpha(Math.max(8,Math.min(160,
                        Math.round(160f*estimate.confidence))));
                    canvas.drawRect(area.left+x*cw,area.top+y*ch,
                        area.left+(x+1)*cw+.6f,area.top+(y+1)*ch+.6f,p);
                }
            }
            p.setAlpha(255);
            if(active!=null&&!active.references.isEmpty()){
                for(int i=0;i<active.references.size();i++){
                    CoverageSession.Point ref=active.references.get(i);
                    boolean measured=false;
                    for(CoverageSession.Point point:samples)if(point.reference==i+1){measured=true;break;}
                    if(measured)continue;
                    float x=area.left+ref.x*area.width(),y=area.top+ref.y*area.height();
                    p.setColor(0xFF101215);canvas.drawCircle(x,y,15,p);
                    p.setColor(0xFFFFFFFF);p.setTextSize(15);
                    canvas.drawText(String.valueOf(i+1),x-7,y+6,p);
                }
            }
            for(CoverageSession.Point sample:samples){
                float x=area.left+sample.x*area.width(),y=area.top+sample.y*area.height();
                p.setColor(0xFFFFFFFF);canvas.drawCircle(x,y,15,p);
                p.setColor(CoverageSurface.color(sample.dbm));canvas.drawCircle(x,y,11,p);
                String label=(sample.reference>0?"#"+sample.reference+" · ":"")+sample.dbm+" dBm"+
                    (sample.latencyMs>=0?" / "+sample.latencyMs+" ms":"");
                p.setTextSize(15);p.setColor(0xFF101215);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(3);
                canvas.drawText(label,x+17,y,p);
                p.setStyle(Paint.Style.FILL);p.setColor(0xFFFFFFFF);
                canvas.drawText(label,x+17,y,p);
            }
        }
        @Override public boolean onTouchEvent(MotionEvent event){
            if(event.getAction()==MotionEvent.ACTION_DOWN)return true;
            if(event.getAction()!=MotionEvent.ACTION_UP)return true;
            bounds();
            if(floor==null||!area.contains(event.getX(),event.getY()))return true;
            if(samples.size()>=CoverageSession.MAX_POINTS){
                Toast.makeText(HeatmapActivity.this,"Máximo 100 mediciones",Toast.LENGTH_SHORT).show();
                return true;
            }
            WifiInfo info=currentWifi();
            String bssid=info==null?null:info.getBSSID();
            int dbm=info==null?0:info.getRssi();
            if(bssid==null||bssid.isEmpty()||bssid.equals("02:00:00:00:00:00")||
                    dbm>=0||dbm<=-127){
                Toast.makeText(HeatmapActivity.this,
                    "No hay RSSI/BSSID fiable; activa Wi-Fi y ubicación precisa.",
                    Toast.LENGTH_LONG).show();
                return true;
            }
            if(!fixedBssid.isEmpty()&&!fixedBssid.equalsIgnoreCase(bssid)){
                new AlertDialog.Builder(HeatmapActivity.this)
                    .setTitle("Has cambiado de punto de acceso")
                    .setMessage("La medición pertenece al BSSID "+bssid+
                        ". Este plano mide "+fixedBssid+
                        ". No se mezclarán las señales. Reinicia las mediciones "+
                        "para estudiar este nuevo punto de acceso.")
                    .setPositiveButton("Entendido",null).show();
                return true;
            }
            long now=android.os.SystemClock.elapsedRealtime();
            if(lastMeasurementAt!=0&&now-lastMeasurementAt<4000){
                Toast.makeText(HeatmapActivity.this,
                    "Mueve el móvil al nuevo lugar y espera 4 segundos entre puntos.",
                    Toast.LENGTH_SHORT).show();
                return true;
            }
            float x=(event.getX()-area.left)/area.width();
            float y=(event.getY()-area.top)/area.height();
            int reference=0;
            if(active!=null&&!active.references.isEmpty()){
                reference=CoverageSession.nearest(x,y,area.width()/area.height(),active.references,samples);
                if(reference==0){note("Toca un punto numerado que aún no hayas repetido.");return true;}
                CoverageSession.Point target=active.references.get(reference-1);
                x=target.x;y=target.y;
            }
            if(fixedBssid.isEmpty()){
                fixedBssid=bssid;
                String ssid=info.getSSID();
                fixedSsid=ssid==null||ssid.equals("<unknown ssid>")?
                    "SSID desconocido":ssid;
            }
            lastMeasurementAt=now;
            CoverageSession.Point point=new CoverageSession.Point(x,y,dbm,reference,-1,0);
            samples.add(point);
            saveCurrent();update();
            measureGateway(active,point,bssid);
            return true;
        }
    }
}
