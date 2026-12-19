# Face3D Studio | Edición web local

Genera **index.html** con las instrucciones de compilación de esta página y ábrelo en Chromium reciente de 64 bits, con WebGL 2 y WebAssembly SIMD relajado. Espera al aviso «Motor local listo». El HTML incluye los pesos GLR Edge XXS originales, el subconjunto de bases GNM descrito abajo, la topología completa, Three.js y LiteRT.js con su módulo WASM. El archivo funciona sin conexión.

## Captura

1. Pulsa **Abrir cámara** y concede acceso al vídeo. También puedes importar un primer plano o un vídeo compatible con tu navegador. No se usa el micrófono.
2. Centra una sola cara, sin oclusiones. Toca la miniatura para mover el recorte. En Ajustes, aumenta Encuadre para incluir más imagen o redúcelo si la cara queda pequeña. Si falla la detección, revisa el recorte y la iluminación. La miniatura muestra el recorte que entra en GLR.
3. Con expresión neutra, pulsa **Calibrar**. Se fija la identidad estimada con la siguiente lectura fiable. Si ya importaste un perfil GMR, omite ese paso porque reemplazaría el perfil.
4. Arrastra para girar, pellizca para ampliar y desplaza con dos dedos. En ordenador usa el botón derecho para desplazar. El botón de enfoque restablece la vista. La superposición bloquea la órbita para mantener el registro con la imagen.
5. **Pausar** congela la reconstrucción. La cámara continúa abierta hasta pulsar **Cerrar**. Los vídeos se reproducen en bucle sin sonido. **Foto** guarda el lienzo en PNG. **Grabar** y **Detener** exportan vídeo del visor mediante MediaRecorder, sin audio ni curvas de animación. El límite aproximado por toma es de 96 MiB. Si grabas la superposición, la imagen de entrada queda incluida.
6. **Exportar** guarda la superficie triangulada en metros, con la orientación capturada, centrada en coordenadas del modelo. Los efectos de pantalla, el zoom y los gestos de inspección no se hornean en la geometría.

Algunos gestores Android abren HTML como texto o en un visor que deniega la cámara. Usa un navegador compatible. Si bloquea la cámara en archivos locales, con Python en el mismo dispositivo ejecuta `python abrir.py` desde la carpeta extraída y entra en http://127.0.0.1:8765. Solo sirve la página en bucle local, sin recibir imágenes. No uses la IP de red de otro equipo. Cierra con Ctrl+C. La apertura por archivo directo se probó en Chromium de escritorio. No hay APK ni validación en teléfono.

## Calibración opcional con GMR en ordenador

Probada con Linux x86-64 y Python 3.12. Se necesita una distribución de ai-edge-litert compatible con el sistema. Trabaja en la carpeta extraída. La preparación inicial descarga dependencias y pesos públicos, unos 1,96 GB para los tres modelos. El instalador comprueba SHA-256 antes de aceptar cada archivo. Los hashes están fijados en pack.py. Si la descarga se interrumpe, vuelve a ejecutar el instalador. Si falla la verificación de un archivo existente, retíralo y repite la instalación.

```bash
python -m venv .venv
source .venv/bin/activate
python -m pip install -r requirements.txt
python calibrar.py --instalar
```

Después puedes desconectarte. Usa una fotografía frontal, neutra, bien iluminada y sin otras personas.

```bash
python calibrar.py retrato.jpg -o mi-perfil.face3d
```

Transfiere el perfil por un medio privado al dispositivo y pulsa **Importar**. Primero se ve la predicción de la foto con expresión y pose. Al abrir una entrada se conserva su identidad neutra y se ajustan las expresiones nuevas con GLR. El perfil contiene dos mallas float32, sin fotografía. Trátalo como dato facial sensible. El calibrador usa GLR para recortar, GMR con la firma inference de 252 × 252 y GNM con 253 coeficientes de identidad, 383 de expresión, cuatro rotaciones, correctivos y skinning lineal. La traslación global se recentra al guardar.

## Alcance técnico

- GLR trabaja sobre RGB uint8 de 448 × 448. La inferencia y el ajuste se ejecutan en un Worker. Se procesa un fotograma a la vez, sin cola acumulativa. El visor usa WebGL 2 y adapta la resolución del lienzo. La entrada del modelo conserva su tamaño fijo. La opción WebGPU pide delegación a LiteRT, que puede volver a CPU. No hay garantía de aceleración.
- El ajuste en vivo es propio. Minimiza error de reproyección con incertidumbres de los 729 puntos oficiales, pérdida robusta, regularización y suavizado temporal. Se emplean 24 componentes de identidad, 8 por región ocular y 20 de la cara inferior, más cuatro aproximaciones lineales de rotación ocular. La malla completa conserva 17.821 vértices y 35.324 triángulos. La geometría posterior se estima estadísticamente. No recupera pelo, textura fotográfica ni profundidad métrica de la cámara.
- La posición planar, el tamaño aparente y las rotaciones se estiman con proyección ortográfica débil. Se limita la rotación estimada a ±1,55 rad por eje. La inspección manual permite girar 360°. La mandíbula se refleja en la deformación de la cara inferior, sin una articulación mandibular independiente. Mirada y párpados son aproximados. No se ejecutan GMR ni el optimizador JAX por fotograma. La calibración rápida usa una sola lectura. Una identidad fijada permanece activa hasta recalibrar, sustituirla o borrar la sesión.
- El holograma calcula espesor aparente mediante un segundo pase de profundidad. Los rayos X, la translucidez y el holograma son efectos gráficos. No proporcionan información médica ni un volumen anatómico. La luz afecta a materiales iluminados y el tamaño y densidad al modo Puntos.
- **Visor** mide llamadas de dibujo por segundo y **Ajuste** ciclos terminados por segundo, incluidas detecciones rechazadas. **Ciclo** mide desde el envío del recorte hasta recibir el resultado, sin la demora del sensor o la pantalla. La resolución indicada es la de la fuente. El seguimiento puede ser lento. Los navegadores de 32 bits o con poca memoria pueden no abrir el HTML de 67 MiB. Las asignaciones temporales de memoria superan el tamaño del archivo.
- La aplicación no persiste entradas, perfiles ni sesiones en el navegador. **Borrar** detiene la cámara, descarta la grabación en curso y recarga la página. Los archivos que descargues, los perfiles del ordenador y los pesos instalados se eliminan desde el sistema de archivos. No hay cuentas, anuncios ni telemetría.

## Reconstrucción del HTML desde el código

Con Python 3.12, NumPy, Pillow y Node.js 22 o superior, ejecuta en esta carpeta los siguientes comandos. La instalación de desarrollo requiere internet. Si ya instalaste GMR, se reutilizan los pesos locales.

```bash
python -m pip install numpy Pillow
python calibrar.py --instalar --web
npm ci
python pack.py
python build.py
```

pack.py valida los pesos, extrae las bases y los índices correspondientes al modelo oficial y comprime los datos sin pérdida adicional. build.py integra los módulos y datos en la página. LiteRT.js lee el TFLite original sin conversión. No se usa MediaPipe.

## Pruebas

Consulta VALIDACION.md. Para reproducirlas utiliza un entorno desechable de Linux con Chromium, FFmpeg y los pesos instalados. Las pruebas usan el dispositivo virtual de Chromium y ejemplos de Google. No incluyen muestras personales. Los ejecutables de prueba desactivan el sandbox del navegador para el entorno aislado de compilación. No los uses con contenido no confiable.

```bash
python -m pip install playwright trimesh
git clone --depth 1 https://github.com/google/GNM.git
python fixtures.py GNM
export CHROME=/usr/bin/chromium
python test.py
python check.py
python motion.py
```

## Procedencia

- https://github.com/google/GNM y https://google.github.io/GNM/prediction/
- https://huggingface.co/google/gnm-v4 • v4_0/gnm_head.npz
- https://huggingface.co/google/glr-v4 • v4_0/tflite/glr_head_small
- https://huggingface.co/google/gmr-v4 • v4_0/tflite/gmr_head
- Three.js 0.180.0, Lucide 0.468.0, LiteRT.js 2.6.0. Licencias de terceros en LICENSES.txt. Modelos y datos derivados de Google bajo Apache 2.0. Los cambios incluyen la selección de bases, el empaquetado web, el ajuste interactivo y el formato de perfil.
