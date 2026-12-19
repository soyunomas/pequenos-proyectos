package studio.face3d.local;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.util.Base64;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import java.io.*;
import java.util.*;

public final class MainActivity extends Activity {
    private static final String ORIGIN = "https://appassets.androidplatform.net";
    private static final String HOME = ORIGIN + "/index.html";
    private static final String CAMERA = android.Manifest.permission.CAMERA;
    private static final int ASK=11, OPEN=12, SAVE=13;
    private WebView web;
    private ValueCallback<Uri[]> select;
    private boolean asking;
    private final Bridge bridge = new Bridge();

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        FrameLayout root=new FrameLayout(this);
        root.setBackgroundColor(Color.rgb(8,10,15));
        web=new WebView(this);
        web.setBackgroundColor(Color.rgb(8,10,15));
        root.addView(web);
        if(Build.VERSION.SDK_INT>=35) root.setOnApplyWindowInsetsListener((v,insets)->{
            android.graphics.Insets a=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            v.setPadding(a.left,a.top,a.right,a.bottom);
            return WindowInsets.CONSUMED;
        });
        setContentView(root);
        WebSettings settings=web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setCacheMode(WebSettings.LOAD_NO_CACHE);
        web.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest r){
                return !HOME.equals(r.getUrl().toString());
            }
            @Override public WebResourceResponse shouldInterceptRequest(WebView w,WebResourceRequest r){
                String url=r.getUrl().toString();
                if(url.startsWith(ORIGIN+"/") && "GET".equals(r.getMethod())){
                    String path=url.substring(ORIGIN.length()+1);
                    if(path.matches("index[.]html|js|worker|glr|wasm|rig|faces|tones")){
                        boolean html=path.equals("index.html");
                        try{
                            return new WebResourceResponse(html?"text/html":"application/octet-stream",html?"utf-8":null,200,"OK",
                                Collections.singletonMap("Cache-Control","no-store"),getAssets().open(path));
                        } catch(IOException ignored){}
                    }
                }
                return new WebResourceResponse("text/plain","utf-8",404,"Not Found",null,new ByteArrayInputStream(new byte[0]));
            }
        });
        web.setWebChromeClient(new WebChromeClient(){
            @Override public void onPermissionRequest(PermissionRequest r){
                Uri u=r.getOrigin();
                if(ORIGIN.equals(u.getScheme()+"://"+u.getAuthority()) && HOME.equals(web.getUrl())
                    && checkSelfPermission(CAMERA)==PackageManager.PERMISSION_GRANTED
                    && Arrays.asList(r.getResources()).contains(PermissionRequest.RESOURCE_VIDEO_CAPTURE)){
                    r.grant(new String[]{PermissionRequest.RESOURCE_VIDEO_CAPTURE});
                }else r.deny();
            }
            @Override public boolean onShowFileChooser(WebView w,ValueCallback<Uri[]> cb,FileChooserParams p){
                if(select!=null)select.onReceiveValue(null);
                select=cb;
                try{
                    startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),OPEN);
                }catch(ActivityNotFoundException e){select=null;cb.onReceiveValue(null);}
                return true;
            }
        });
        web.addJavascriptInterface(bridge,"StudioAndroid");
        web.loadUrl(HOME);
    }
    private void report(boolean granted){
        asking=false;
        if(web!=null)web.evaluateJavascript("window.cameraReply && window.cameraReply("+granted+")",null);
    }
    private void requestCamera(){
        if(asking||web==null||!HOME.equals(web.getUrl()))return;
        if(checkSelfPermission(CAMERA)==PackageManager.PERMISSION_GRANTED){report(true);return;}
        asking=true;
        requestPermissions(new String[]{CAMERA},ASK);
    }
    @Override public void onRequestPermissionsResult(int code,String[] names,int[] results){
        super.onRequestPermissionsResult(code,names,results);
        if(code!=ASK)return;
        boolean ok=results.length>0&&results[0]==PackageManager.PERMISSION_GRANTED;
        report(ok);
        if(!ok&&!isFinishing()){
            new AlertDialog.Builder(this).setTitle("Acceso a la cámara")
                .setMessage("En Permisos → Cámara, elige Permitir solo mientras se usa la aplicación. Vuelve y toca Abrir cámara. También puedes importar una foto sin dar permiso.")
                .setNegativeButton("Cancelar",null).setPositiveButton("Abrir ajustes",(d,i)->
                  startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())))).show();
        }
    }
    private void toast(String s){runOnUiThread(()->{if(!isDestroyed())Toast.makeText(this,s,Toast.LENGTH_LONG).show();});}
    public final class Bridge {
        private File pending;
        private FileOutputStream out;
        private long size;
        @JavascriptInterface public void askCamera(){runOnUiThread(()->requestCamera());}
        @JavascriptInterface public synchronized boolean begin(){
            if(pending!=null)return false;
            try{
                pending=File.createTempFile("face3d-",".part",getCacheDir());
                out=new FileOutputStream(pending);
                size=0;return true;
            }catch(IOException e){discard();return false;}
        }
        @JavascriptInterface public synchronized boolean write(String chunk){
            if(out==null||chunk.length()>400000)return false;
            try{
                byte[] bytes=Base64.decode(chunk,Base64.NO_WRAP);
                size+=bytes.length;
                if(size>150L*1024*1024)throw new IOException();
                out.write(bytes);return true;
            }catch(Exception e){discard();return false;}
        }
        @JavascriptInterface public synchronized void finish(String ext){
            if(out==null||!ext.matches("png|webm|mp4|glb|obj|ply")){discard();return;}
            try{out.close();out=null;}catch(IOException e){discard();return;}
            runOnUiThread(()->{
                String type=ext.equals("png")?"image/png":ext.matches("webm|mp4")?"video/"+ext:"application/octet-stream";
                try{
                    startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                        .setType(type).putExtra(Intent.EXTRA_TITLE,"Face3D-"+System.currentTimeMillis()+"."+ext),SAVE);
                }catch(Exception e){discard();toast("No se pudo abrir el selector de archivos");}
            });
        }
        @JavascriptInterface public synchronized void discard(){
            if(out!=null)try{out.close();}catch(IOException ignored){}
            if(pending!=null)pending.delete();
            pending=null;out=null;
        }
        synchronized void save(Uri target){
            if(pending==null)return;
            File file=pending;pending=null;
            new Thread(()->{
                try(InputStream input=new FileInputStream(file);OutputStream dest=getContentResolver().openOutputStream(target,"w")){
                    byte[] buf=new byte[65536];int n;
                    while((n=input.read(buf))!=-1)dest.write(buf,0,n);
                    dest.flush();
                }catch(Exception e){toast("No se pudo guardar el archivo");return;}
                finally{file.delete();}
                toast("Archivo guardado");
            }).start();
        }
    }
    @Override protected void onActivityResult(int code,int result,Intent data){
        super.onActivityResult(code,result,data);
        Uri uri=result==RESULT_OK&&data!=null?data.getData():null;
        if(uri!=null&&!"content".equals(uri.getScheme()))uri=null;
        if(code==OPEN&&select!=null){select.onReceiveValue(uri==null?null:new Uri[]{uri});select=null;}
        if(code==SAVE){if(uri!=null)bridge.save(uri);else bridge.discard();}
    }
    @Override protected void onStop(){
        if(web!=null)web.evaluateJavascript("window.cameraStop && window.cameraStop()",null);
        super.onStop();
    }
    @Override protected void onDestroy(){
        if(select!=null)select.onReceiveValue(null);
        bridge.discard();
        if(web!=null){web.removeJavascriptInterface("StudioAndroid");web.destroy();web=null;}
        super.onDestroy();
    }
}
