# Validación de Face3D Studio

Pruebas locales en Linux x86-64, Python 3.12, LiteRT 2.5.0, Chromium headless 141 y SwiftShader. WebGL 2 por software. El entorno no ofreció adaptador WebGPU. Los archivos de prueba proceden de los ejemplos oficiales de GNM. Se abrió index.html por file URL. Los observadores de red no registraron solicitudes HTTP o HTTPS de la página.

## Resultados

| Prueba | Observación |
| --- | --- |
| Pesos | Coincidencia SHA-256 de GNM Head, GLR Edge XXS, metadatos de GLR y GMR con los ficheros de sumas publicados. Instalación web probada en carpeta vacía. GMR se descargó por separado desde la misma URL del instalador. |
| GLR | 729 pares de coordenadas. Diferencia máxima absoluta de 0,00018311 píxeles entre LiteRT.js y el intérprete Python en el mismo PNG de 448 × 448. Muestra negra rechazada por incertidumbre. No constituye una prueba de tasa de falsos positivos. |
| GMR | Archivo de 1.872.660.656 bytes. Primera llamada de inferencia con dos hilos de CPU en 4,669 s, sin contar verificación, carga previa y GLR. Se generó un perfil de 427.712 bytes y se abrió en el navegador. |
| Cámara | getUserMedia con archivo Y4M como cámara virtual de Chromium y permiso de prueba. Se procesó una imagen facial fija repetida, se pausó y se reanudó. No se conectó una cámara física. |
| Expresiones | Vídeo real del ejemplo set_03/clip_01, transcodificado a WebM. En una ejecución de 9,5 s con cinco ajustes registrados hubo variación en pose, región ocular, ojos y cara inferior. La prueba mide cambios en parámetros, sin verdad de referencia de movimiento. |
| Geometría | Trimesh reabrió GLB, PLY y OBJ. Cada archivo tenía 17.821 vértices finitos y 35.324 triángulos. Se compararon caras y posiciones entre los tres formatos. No se validó exactitud milimétrica de identidad. |
| Interfaz | Se recorrieron los diez materiales sin errores de shader. Se revisaron capturas de la vista sólida, holograma y superposición. Pruebas a 920 × 720, 390 × 820 y 820 × 390. Se accionaron calibración, pausa, reanudación, centrado, ocultación de entrada, deslizadores y borrado. |
| Captura | Descarga PNG y grabación WebM. FFprobe identificó vídeo VP8 de 574 × 205 en la última ejecución. Las dimensiones cambian con la ventana y la calidad adaptativa. |

## Rendimiento observado

Lecturas puntuales de la interfaz, no promedios sostenidos. Con la cámara virtual se observaron 19,6 FPS de dibujo, 1,3 ciclos de ajuste por segundo y 443 ms en el último ciclo. Con vídeo se observaron 44 FPS de dibujo, 1 ciclo por segundo y 448 ms en el último ciclo. El entorno compartido y el renderizado por software introducen variación. No se alcanzó seguimiento facial fluido. No hay medición en ARM64.

Quedan sin validar el uso prolongado, el consumo térmico, WebGPU físico, la cámara frontal y trasera de Android, su conmutación, los permisos del sistema, los gestos en pantalla táctil real, la precisión de mirada, mandíbula y pose, y la estabilidad bajo oclusiones y perfiles extremos. El aforo de memoria depende del navegador.

SHA-256 de index.html
```
0187d006932f15d8899b44705252fa93e907ce7945a4682a90242c65d229401c
```
