# Face3D Studio 1.1

Reconstrucción facial 3D local para Android con GNM v4, GLR Edge XXS, LiteRT.js y Three.js. La cámara y las imágenes se procesan en el dispositivo.

**[Descargar el APK](https://github.com/soyunomas/pequenos-proyectos/raw/refs/heads/main/Face3D-Studio-Android/Face3D-Studio.apk)** · [SHA-256](Face3D-Studio.sha256)

Instala el APK, toca **Abrir cámara** y concede acceso mientras usas la aplicación. Centra la cara y pulsa **Calibrar** con expresión neutra. También puedes importar una foto, un vídeo o un perfil GMR generado en ordenador.

La aplicación requiere una versión reciente de Android System WebView compatible con WebGL 2 y WebAssembly SIMD. La velocidad del seguimiento depende del dispositivo. El APK incluye el modelo de seguimiento y la geometría. La calibración opcional con GMR requiere descargar los pesos oficiales en el ordenador.

- [Permisos y compilación Android](android/LEEME.md)
- [Controles, versión web y calibrador GMR](WEB.md)
- [Pruebas de escritorio y limitaciones](VALIDACION.md)
- [Licencias de terceros](LICENSES.txt)
