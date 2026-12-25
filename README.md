# 📦 Pequeños proyectos

Aquí encontrarás aplicaciones Android, herramientas web, simuladores para el aula, juegos y proyectos de hardware. Los enlaces a las aplicaciones web abren la demo en GitHub Pages. Para las que usan cámara o micrófono, abre la demo por HTTPS y concede el permiso cuando lo pida el navegador.

[Android](#android) · [Hardware y sistemas](#sistemas) · [IA y visión artificial](#vision) · [Redes y ciberseguridad](#redes) · [Bases de datos y desarrollo](#desarrollo) · [Productividad y archivos](#utilidades) · [Juegos y efectos visuales](#juegos)

---

<a name="android"></a>

## 📱 Aplicaciones Android

### [🕒 Clementime by Clemente](./Clementime-Android/)

**Widget Android de reloj digital y fecha con estilos visuales personalizables.**
Muestra la hora en formato 12/24 h según la configuración de Android y permite cambiar el aspecto del widget desde un selector integrado.
*   **21 estilos visuales:** transparente, 10 marcos transparentes con geometrías distintas y 10 fondos generados con IA con opacidad ajustable.
*   **Engranaje temporal:** al tocar el reloj aparece durante 1 segundo y después se oculta automáticamente; los toques consecutivos reinician el temporizador.
*   **APK:** [Clementime_by_Clemente_v1.7.apk](./Clementime-Android/Clementime_by_Clemente_v1.7.apk)
*   **Fuente y documentación:** [Clementime-Android](./Clementime-Android/)

### [📁 Flux Files](./FluxFiles-Android/)

**Gestor de archivos Android basado en Material Files 1.7.4.**
Incluye APK instalable, código fuente reproducible y documentación de los cambios realizados.

*   **APK:** [FluxFiles-v1.0.0.apk](./FluxFiles-Android/FluxFiles-v1.0.0.apk)
*   **Fuente y documentación:** [FluxFiles-Android](./FluxFiles-Android/)

### [📅 Horario Lectivo](./HorarioLectivo-Android/)

**Aplicación Android y widget de pantalla de inicio para consultar y editar un horario lectivo semanal.**
Permite configurar turnos de mañana, tarde y noche, ajustar sesiones y recreos y asignar aula y grupo a cada clase. El widget muestra la clase **AHORA** y la **SIGUIENTE**, y abre la vista completa al tocarlo.

*   **Editor semanal:** asignación rápida por casillas, modo bloque y copia de días completos.
*   **Diseño:** modo claro/oscuro, resaltado de la franja actual y del siguiente tramo, e icono personalizado de calendario y reloj.
*   **Compatibilidad:** Android 8.0 (API 26) o superior.
*   **APK:** [HorarioLectivo_v1.29.apk](./HorarioLectivo-Android/HorarioLectivo_v1.29.apk)
*   **Fuente y documentación:** [HorarioLectivo-Android](./HorarioLectivo-Android/)

### [📶 NetScope](./WifiAnalyzer-Android/)
Analiza las redes Wi-Fi cercanas y ayuda a diagnosticar problemas de conexión. Incluye herramientas para comprobar la MTU y probar conexiones UDP, SMB y WebSocket.

*   **APK:** [NetScope 4.4.1](./WifiAnalyzer-Android/NetScope_v4.4.1.apk)
*   **Instalación:** esta edición convive con las anteriores y no migra sus datos.

### [📖 Folio PDF](./lector-pdf/)
Busca y copia texto, rellena formularios compatibles y organiza páginas mediante miniaturas. Permite unir documentos, extraer páginas y guardar los cambios en una copia.

*   **APK:** [Folio PDF](./lector-pdf/Folio-PDF.apk)

### [🎭 Face3D Studio](./Face3D-Studio-Android/)
Reconstruye un rostro en 3D a partir de la cámara, una foto o un vídeo. El procesamiento se realiza en el dispositivo.

*   **APK:** [Face3D Studio 1.1](./Face3D-Studio-Android/Face3D-Studio.apk)
*   **Edición web local:** [Cómo generar el HTML para usarlo sin conexión](./Face3D-Studio-Android/WEB.md).

### [🗂️ AndroWeb Secure](./AndroWebSecure/)
Diseño de un servidor web para abrir páginas estáticas en el propio móvil a través de `127.0.0.1:8787`. La carpeta contiene **solo documentación**, sin código fuente ni APK.

---

<a name="sistemas"></a>

## 🔌 Proyectos de Hardware y Sistemas

Herramientas que requieren instalación local o hardware específico (no son web).

### [⚡ L2 Network Storm Monitor](./L2-Storm-Monitor/)

**Detector de Tormentas de Red y Bucles (C++ / Arduino).**
Firmware para microcontroladores **RTL8720DN (BW16)** que monitorea la red en modo promiscuo. Detecta y alerta visualmente sobre tormentas de ARP y saturación de tráfico broadcast en tiempo real.

*   **Ideal para:** Administradores de red y diagnóstico físico.
*   **Configurable:** Umbrales ajustables para entornos Hogar, Oficina o Industrial.

### [🌊 InputFlow](./InputFlow/)

**Hardware Event Mapper de Latencia Cero (Go).**
Un demonio para Linux escrito en **Go** que intercepta eventos de hardware (mandos, teclados) y los mapea a acciones del sistema.

*   **Código fuente:** [Ver carpeta del proyecto](./InputFlow/)
*   **Documentación:** [Leer README](./InputFlow/README.md)

### [🖥️ GoKVM](./PANTALLA/README.MD)
Controla varios equipos con un solo teclado y ratón. Permite compartir texto e imágenes a través del portapapeles.

### [📊 netx](./REDES/netx/)
Herramienta de línea de comandos en Go para Linux y OpenWrt. Mide el rendimiento de la red entre dos equipos y permite observar cómo responde la conexión durante una transferencia.

### [🏫 Hosting Aula](./hosting-aula/)
Prepara un entorno de alojamiento por alumno en Ubuntu Server con Apache, PHP-FPM, bases de datos, Node.js y Python. **Prototipo para pruebas en una máquina virtual nueva.**

---

<a name="vision"></a>

## 🧠 IA y Visión Artificial (Web)

Herramientas que se ejecutan en el navegador usando TensorFlow.js, MediaPipe o Tesseract.

*   **[🪞 FaceChanger Pages](https://soyunomas.github.io/pequenos-proyectos/facechanger-pages/)**
    *   Deforma la imagen de la cámara en tiempo real con MediaPipe y WebGL2. El vídeo se procesa en el navegador.
    *   [Versión en TypeScript para desarrollo local](./facechanger-web/) · [Código de la demo](./facechanger-pages/).
*   **[📸 RedactoMatic (CensureText)](https://soyunomas.github.io/pequenos-proyectos/censuretext.html)**
    *   Detecta texto en imágenes automáticamente y permite censurar/tachar información sensible (emails, teléfonos) usando OCR.
*   **[🎨 Bodypaint AR](https://soyunomas.github.io/pequenos-proyectos/bodypaint.html)**
    *   Realidad aumentada mediante webcam que segmenta la silueta humana para pintar sobre el cuerpo o el fondo en tiempo real.
*   **[🏀 Cesta Rebote (Motion Control)](https://soyunomas.github.io/pequenos-proyectos/OTROS/CESTA-PELOTAS.html)**
    *   Juego interactivo donde controlas una cesta con el movimiento de tus manos (detectadas por webcam) para rebotar pelotas.
*   **[🖐 HandTrigger (Gestures to Webhook)](https://soyunomas.github.io/pequenos-proyectos/handtrigger.html)**
    *   Disparador de eventos HTTP controlado por gestos. Detecta la mano derecha abierta (usando MediaPipe) para lanzar peticiones web a servidores locales o remotos (IoT/Domótica). Incluye configuración de *cooldown*, visualización del esqueleto en tiempo real y validación estricta para evitar falsos positivos.

---

<a name="redes"></a>

## 🌐 Simuladores de Redes y Ciberseguridad

Visualizadores educativos interactivos para entender el flujo de datos y protocolos.

### Fundamentos y Protocolos

*   **[📡 Visualizador de Modulaciones Digitales](https://soyunomas.github.io/pequenos-proyectos/REDES/modulaciones.html)**: Codificación de línea (NRZ, AMI, Manchester) y modulación (ASK, FSK, PSK, QAM, OFDM).
*   **[📦 Encapsulamiento de Datos (OSI)](https://soyunomas.github.io/pequenos-proyectos/REDES/Encapsulamiento.html)**: Viaje de los datos por las capas.
*   **[⚡ Cabeceras TCP vs UDP](https://soyunomas.github.io/pequenos-proyectos/REDES/TCPvsUDP.html)**: Comparativa interactiva de estructuras y flags.
*   **[📖 Visor de Cabeceras IPv4 y RFCs](https://soyunomas.github.io/pequenos-proyectos/REDES/CabeceraIPv4-RFCs.html)**: Explicación campo a campo de la cabecera IP.
*   **[📑 Visor de Cabeceras de Protocolos](https://soyunomas.github.io/pequenos-proyectos/REDES/Cabeceras_Protocolos.html)**: Ethernet, ARP, Wi-Fi, PPP, etc.

### Enrutamiento y Switching

*   **[🖧 Enrutamiento IP y Ping](https://soyunomas.github.io/pequenos-proyectos/REDES/Ping_static_route.html)**: Simulación de ICMP, ARP y tablas de rutas.
*   **[🗺️ Visualizador de Enrutamiento Genérico](https://soyunomas.github.io/pequenos-proyectos/REDES/Enrutamiento.html)**: Lógica de salto entre routers.
*   **[🔄 Funcionamiento Switch (Tabla MAC)](https://soyunomas.github.io/pequenos-proyectos/REDES/Switch_aprendizaje.html)**: Aprendizaje de direcciones y reenvío.
*   **[🏷️ Visualizador de VLANs (802.1Q)](https://soyunomas.github.io/pequenos-proyectos/REDES/Vlans.html)**: Simulación de trunking y etiquetado.
*   **[📦 Encapsulamiento con Switch L2](https://soyunomas.github.io/pequenos-proyectos/REDES/Encapsulamiento_Switch.html)**: Flujo de trama a través de un switch.
*   **[📦 Encapsulamiento con Router L3](https://soyunomas.github.io/pequenos-proyectos/REDES/Encapsulamiento_Router.html)**: Flujo de paquete a través de un router.
*   **[💥 Simulador CSMA/CD (Ethernet)](https://soyunomas.github.io/pequenos-proyectos/REDES/CSMA-CD.html)**: Detección de colisiones y backoff.
*   **[📶 Simulador CSMA/CA (Wi-Fi)](https://soyunomas.github.io/pequenos-proyectos/REDES/CSMA-CA.html)**: Mecanismo RTS/CTS y prevención de colisiones.

### Ciberseguridad y Cifrado

*   **[🔒 Cifrado y Firma Digital](https://soyunomas.github.io/pequenos-proyectos/REDES/Cifrado_Simetrico_Asimetrico_Hibrido_firma.html)**: Simulación de criptografía Simétrica, Asimétrica e Híbrida.
*   **[🤝 Handshake TLS/SSL (HTTPS)](https://soyunomas.github.io/pequenos-proyectos/REDES/Handshake-TLS-SSL-HTTPS.html)**: Paso a paso de la negociación segura.
*   **[🔢 Calculadora IP Avanzada](https://soyunomas.github.io/pequenos-proyectos/REDES/Calculadora_IP.html)**: Subnetting, CIDR, wildcard y binario.

---

<a name="desarrollo"></a>

## 💾 Bases de Datos y Desarrollo

Herramientas para entender lógica de datos y programación.

*   **[🗃️ Diagrama entidad-relación de actividades y asistencia](./test.md)**
    *   Ejemplo en Mermaid que relaciona familias, alumnado, actividades, asistencias y educadores.
*   **[🔗 Visualizador de SQL JOINs](https://soyunomas.github.io/pequenos-proyectos/BASES%20DE%20DATOS/Explicacion_Visual_JOIN.html)**
    *   Diagramas interactivos de `INNER`, `LEFT`, `RIGHT` JOIN.
    *   **Versión alternativa:** [Funcionamiento Visual](https://soyunomas.github.io/pequenos-proyectos/BASES%20DE%20DATOS/Funcionamiento_JOIN-Visual.html).
*   **[💉 Generador de Payloads SQLi](https://soyunomas.github.io/pequenos-proyectos/BASES%20DE%20DATOS/SQL-Inyectado-Payloads.html)**
    *   Generador educativo de inyecciones SQL para pruebas de seguridad (MySQL, PostgreSQL, MSSQL).
*   **[⚖️ Lógica Booleana](https://soyunomas.github.io/pequenos-proyectos/OTROS/Logica_booleana.html)**
    *   Tabla interactiva de leyes lógicas y su equivalencia en SQL y programación.
*   **[📄 PresentaFácil Ultra](https://soyunomas.github.io/pequenos-proyectos/Presentaciones.html)**
    *   Crea presentaciones estilo *Reveal.js* escribiendo Markdown. Exportable a HTML.
*   **[📜 Generador de Índices Markdown](https://soyunomas.github.io/pequenos-proyectos/Markdown_a_Indices.html)**
    *   Convierte texto Markdown en HTML con un índice de contenidos (TOC) automático.

---

<a name="utilidades"></a>

## 🛠️ Productividad y Archivos

Utilidades para manipulación de archivos directamente en el navegador.

*   **[💡 Aletransfer](https://soyunomas.github.io/pequenos-proyectos/Aletransfer.html)**
    *   Transfiere archivos por luz. Una pantalla emite una secuencia de patrones de colores y la cámara de otro dispositivo los lee para reconstruir el archivo.
*   **[🕶️ PrivaPrompt](https://soyunomas.github.io/pequenos-proyectos/PrivaPrompt/)**
    *   Anonimiza nombres, empresas, lugares y datos sensibles antes de copiar un texto a una IA, y restaura después la respuesta. Funciona íntegramente en el navegador y sin dependencias externas.
    *   **Fuente y documentación:** [PrivaPrompt](./PrivaPrompt/)
*   **[✂️ Recortador de Imágenes](https://soyunomas.github.io/pequenos-proyectos/recortador-imagenes.html)**
    *   Extrae múltiples elementos de una imagen y genera *Sprite Sheets* ordenados automáticamente.
*   **[📂 Concatenador de Archivos](https://soyunomas.github.io/pequenos-proyectos/OTROS/concatenador.html)**
    *   Arrastra archivos de código o texto para unificarlos en uno solo (útil para contextos de LLMs).
    *   **Versión alternativa:** [UniTexto](https://soyunomas.github.io/pequenos-proyectos/unirtexto.html).
*   **[🏷️ Diseñador de Etiquetas Pro](https://soyunomas.github.io/pequenos-proyectos/OTROS/Etiquetas.html)**
    *   Generador de hojas de etiquetas imprimibles con códigos de barras y contadores.
*   **[🎞️ Convertidor MP4 a GIF](https://soyunomas.github.io/pequenos-proyectos/test.html)**
    *   Convierte vídeo a GIF usando *FFmpeg.wasm*.
*   **[📍 Mi Ritmo GPS](https://soyunomas.github.io/pequenos-proyectos/recorrido.html)**
    *   Graba rutas GPS y compáralas en tiempo real contra tus propios récords.
*   **[📋 Listado de Repositorios](https://soyunomas.github.io/pequenos-proyectos/listado.html)**
    *   Utilidad simple para listar repositorios públicos de GitHub.

---

<a name="juegos"></a>

## 🎮 Juegos y Efectos Visuales

*   **[🎯 Pulso · Dardos](https://soyunomas.github.io/pequenos-proyectos/dardos/)** — Suma puntos en cinco rondas de tres dardos. Apunta con la mano y extiende el brazo para lanzar con MediaPipe Pose. También puedes jugar con ratón, pantalla táctil o teclado.
*   **[⏱️ Chrono Precision (Detén el Reloj)](https://soyunomas.github.io/pequenos-proyectos/Reloj/index.html)**: Juego de precisión y reflejos. Intenta detener el cronómetro en el milisegundo exacto. Soporta control remoto mediante el protocolo MQTT (WebSockets), ideal para jugar usando botones físicos de hardware o IoT.
*   **[👁️ Matrix Webcam](https://soyunomas.github.io/pequenos-proyectos/OTROS/matrix.html)**: Efecto de lluvia de código sobre tu cámara.
*   **[🎤 Visualizador Audio ASCII](https://soyunomas.github.io/pequenos-proyectos/OTROS/ascii-micro.html)**: Espectro de audio del micrófono en caracteres.
*   **[🚨 AuroraOS](https://soyunomas.github.io/pequenos-proyectos/OTROS/Fallo_general.html)** — Panel de control ficticio en estado de fallo general.
*   **[⚠️ Simulador Error Crítico](https://soyunomas.github.io/pequenos-proyectos/OTROS/Error_critico.html)**: Interfaz de fallo de sistema estilo Sci-Fi.
*   **[🎲 Sorteo de Números](https://soyunomas.github.io/pequenos-proyectos/OTROS/sorteo.html)**: Bombo virtual con animaciones.
*   **[🎟️ Sorteo de Nombres](https://soyunomas.github.io/pequenos-proyectos/OTROS/sorteo_por_nombre.html)**: Sorteo de alumnos con opciones de comodín.

### Juegos Clásicos

*   [🧠 Mastermind](https://soyunomas.github.io/pequenos-proyectos/JUEGOS_CLASICOS/Mastermind.html)
*   [⚫ Damas](https://soyunomas.github.io/pequenos-proyectos/JUEGOS_CLASICOS/damas.html)
*   [💣 Buscaminas (ExploraMinas)](https://soyunomas.github.io/pequenos-proyectos/JUEGOS_CLASICOS/exploraminas.html)
*   [♠️ Poker Texas Hold'em](https://soyunomas.github.io/pequenos-proyectos/JUEGOS_CLASICOS/poker.html)
*   [🧩 MemoReto (Memoria)](https://soyunomas.github.io/pequenos-proyectos/JUEGOS_CLASICOS/memoreto.html)
*   [🚜 TerraTank Duel](https://soyunomas.github.io/pequenos-proyectos/JUEGOS_CLASICOS/terratankDuel.html)
*   [🚀 Interceptor Urbano](https://soyunomas.github.io/pequenos-proyectos/JUEGOS_CLASICOS/interceptor_humano.html)
