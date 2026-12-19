# Face3D Studio 1.1 para Android

Instala Face3D-Studio.apk desde Archivos y abre la aplicación. El HTML anterior ya no interviene. Pulsa Abrir cámara y permite el uso mientras la aplicación esté abierta. Si Android ha bloqueado el permiso, el botón Abrir ajustes lleva a la ficha de Face3D Studio. En Permisos selecciona Cámara. Revisa también el interruptor de privacidad de cámara de Android. Si la cámara está ocupada, cierra las aplicaciones que puedan estar utilizándola.

El mínimo del manifiesto es Android 8 (API 26). Necesita WebView reciente con WebGL 2, WebAssembly SIMD y DecompressionStream. No se garantiza el funcionamiento en sistemas antiguos. El APK es independiente de ABI, compatible por diseño con ARM64. No contiene bibliotecas nativas de Android. Usa LiteRT.js WASM dentro de WebView, GLR Edge XXS y la misma geometría GNM de la versión web. Para la calibración GMR sigue el WEB.md de la raíz. Los pesos GMR no se incluyen en el teléfono.

## Permisos

La aplicación solicita CAMERA antes de llamar a getUserMedia. WebChromeClient solo concede vídeo al origen interno de la aplicación cuando Android ya ha concedido el permiso. El nombre HTTPS appassets.androidplatform.net se resuelve dentro de la aplicación mediante WebViewClient. El manifiesto no solicita INTERNET, micrófono ni acceso general a archivos. Las importaciones y exportaciones utilizan el selector de documentos de Android. Elige almacenamiento local si no quieres que un proveedor sincronice tus archivos. Al salir a otra aplicación se cierra la cámara. Al volver, tócala para reabrirla.

## Generar tu propio APK

Desde la raíz de este proyecto prepara los recursos según WEB.md con npm ci, python calibrar.py --instalar --web y python pack.py. En Linux instala OpenSSL, el JDK 21 y Android SDK Platform 35 con Build Tools 35.0.0. El script admite javac o Eclipse ECJ 3.39.0 colocado en sdk/ecj.jar. Ejecuta lo siguiente desde la raíz.

```bash
export BT="$ANDROID_HOME/build-tools/35.0.0"
export API="$ANDROID_HOME/platforms/android-35/android.jar"
bash android/build.sh
```

La compilación genera su propia clave privada en out. Guárdala en un lugar seguro y no la distribuyas. Una compilación con una clave distinta requiere desinstalar previamente el APK entregado. El archivo android/app.js contiene las adaptaciones para el sistema de permisos, carga local y guardado. El resto de los recursos se comparte con el proyecto web.

## Comprobaciones

Firma v2 y v3 y alineación verificadas con apksigner y zipalign. AAPT2 confirmó el permiso CAMERA como único permiso declarado. El script android/test_assets.py usa el HTML y los recursos extraídos del APK en Chromium de escritorio, junto con un puente de pruebas y cámara virtual. Necesita los archivos de prueba descritos en el README y CHROME apuntando a Chromium. Comprueba rechazo, reintento, captura, cambio de cámara virtual, cierre y foto importada. No ejecuta la Activity de Java. No se verificaron instalación, WebView, diálogo del sistema ni cámara física en Android.

SHA-256 del APK entregado

ee06e18f14e0d0af63655c749c11752956252d3e9897a8911b2c9609829e10e9
