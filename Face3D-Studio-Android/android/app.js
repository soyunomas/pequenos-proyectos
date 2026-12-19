import * as T from "three";
import { OrbitControls } from "three/examples/jsm/controls/OrbitControls.js";
import { RoomEnvironment } from "three/examples/jsm/environments/RoomEnvironment.js";
import { GLTFExporter } from "three/examples/jsm/exporters/GLTFExporter.js";
import { OBJExporter } from "three/examples/jsm/exporters/OBJExporter.js";
import { PLYExporter } from "three/examples/jsm/exporters/PLYExporter.js";
import {
  createIcons,
  Box,
  ScanFace,
  Video,
  FolderOpen,
  Focus,
  SwitchCamera,
  SlidersHorizontal,
  Camera,
  Scan,
  Pause,
  Play,
  Circle,
  Download,
  Trash2,
  Square,
  Eye,
  Settings2,
} from "lucide";
const $ = (id) => document.getElementById(id),
  msg = (t) => ($("status").textContent = t),
  main = document.querySelector("main"),
  bar = document.querySelector(".bar");
const val = (id) => +$(id).value;
const actions = [
  ["cam", "Cámara", "video"],
  ["open", "Importar", "folder-open"],
  ["cal", "Calibrar", "scan"],
  ["freeze", "Pausar", "pause"],
  ["shot", "Foto", "camera"],
  ["record", "Grabar", "circle"],
  ["export", "Exportar", "download"],
  ["style", "Material", "settings-2"],
  ["previewBtn", "Entrada", "eye"],
  ["erase", "Borrar", "trash-2"],
];
document.querySelector("footer").innerHTML = actions
  .map(
    ([id, n, i]) =>
      `<button id="${id}"><i data-lucide="${i}"></i><span>${n}</span></button>`,
  )
  .join("");
const icons = () =>
  createIcons({
    icons: {
      Box,
      ScanFace,
      Video,
      FolderOpen,
      Focus,
      SwitchCamera,
      SlidersHorizontal,
      Camera,
      Scan,
      Pause,
      Play,
      Circle,
      Download,
      Trash2,
      Square,
      Eye,
      Settings2,
    },
  });
icons();
function label(id, name, icon) {
  if ($(id).textContent !== name) {
    $(id).innerHTML =
      '<i data-lucide="' + icon + '"></i><span>' + name + "</span>";
    icons();
  }
}
async function bytes(id) {
  const r = await fetch("/" + id, { cache: "no-store" });
  if (!r.ok) throw Error("Recurso local no disponible · " + id);
  return new Uint8Array(await r.arrayBuffer());
}
async function initialize() {
  const view = $("view"),
    video = $("source"),
    ctx = $("thumb").getContext("2d", { willReadFrequently: true });
  let render;
  try {
    render = new T.WebGLRenderer({
      canvas: view,
      alpha: true,
      antialias: true,
      preserveDrawingBuffer: true,
    });
  } catch (e) {
    msg("WebGL 2 no está disponible en este navegador.");
    throw e;
  }
  const scene = new T.Scene(),
    camera = new T.OrthographicCamera(-1, 1, 1, -1, 0.01, 20);
  camera.position.z = 1;
  const controls = new OrbitControls(camera, view);
  controls.enableDamping = true;
  controls.minZoom = 0.25;
  controls.maxZoom = 12;
  const key = new T.DirectionalLight(0xfffaff, 3),
    rim = new T.DirectionalLight(0x8855ff, 3);
  key.position.set(1, 2, 2);
  rim.position.set(-2, 1, -1);
  scene.add(key, rim, new T.HemisphereLight(0xcfdfff, 0x443352, 1.3));
  const geo = new T.BufferGeometry(),
    dots = new T.BufferGeometry(),
    verts = new T.BufferAttribute(new Float32Array(53463), 3).setUsage(
      T.DynamicDrawUsage,
    );
  geo.setAttribute("position", verts);
  geo.setIndex(
    new T.BufferAttribute(new Uint16Array((await bytes("faces")).buffer), 1),
  );
  dots.setAttribute("position", verts);
  dots.setIndex(Array.from({ length: 17821 }, (_, i) => (i * 7919) % 17821));
  const colors = Float32Array.from(await bytes("tones"), (v) => v / 255);
  geo.setAttribute(
    "color",
    new T.BufferAttribute(
      new Float32Array(53463).map((_, i) => colors[Math.floor(i / 3)]),
      3,
    ),
  );
  const head = new T.Group(),
    mesh = new T.Mesh(geo),
    cloud = new T.Points(dots);
  head.add(mesh, cloud);
  scene.add(head);
  head.visible = false;
  const aligned = document.createElement("canvas");
  aligned.width = aligned.height = 448;
  const alignedCtx = aligned.getContext("2d");
  const bg = new T.CanvasTexture(aligned);
  bg.colorSpace = T.SRGBColorSpace;
  bg.generateMipmaps = false;
  bg.minFilter = T.LinearFilter;
  const backdrop = new T.Mesh(
    new T.PlaneGeometry(0.43, 0.43),
    new T.MeshBasicMaterial({ map: bg, depthWrite: false }),
  );
  backdrop.position.z = -2;
  backdrop.renderOrder = -2;
  scene.add(backdrop);
  let calibrated = false,
    quality = 1,
    env,
    profile,
    kind = "",
    stream,
    url,
    src,
    ready = false,
    busy = false,
    worker,
    paused = false,
    seq = 0,
    cal = false,
    last,
    front = true,
    recorder,
    request = 0,
    hide = false,
    ox = 0.5,
    oy = 0.5;
  let stamp = 0,
    frames = 0,
    runs = 0,
    begin = 0,
    prev = -1,
    dirty = false,
    good = 0,
    backend = "",
    overlay = false;
  const mode = () => $("mode").selectedIndex;
  function resize() {
    const w = main.clientWidth,
      h = main.clientHeight,
      span = 0.43;
    render.setPixelRatio(Math.min(1.7, devicePixelRatio) * quality);
    render.setSize(w, h, false);
    camera.top = (span / 2) * Math.max(1, h / w);
    camera.bottom = -camera.top;
    camera.right = (camera.top * w) / h;
    camera.left = -camera.right;
    camera.updateProjectionMatrix();
  }
  new ResizeObserver(resize).observe(main);
  function center() {
    controls.reset();
    camera.zoom = 1;
    camera.updateProjectionMatrix();
  }
  $("home").onclick = center;
  function position() {
    if (!last) return;
    const q = last.q;
    head.rotation.set(q[3], q[4], q[5], "YXZ");
    const f = overlay ? 0.43 / 448 : 1 / 1600;
    head.scale.setScalar(overlay ? Math.exp(q[2]) * f : 1);
    head.position.set((q[0] - 224) * f, (224 - q[1]) * f, 0);
    const c = new T.Vector3(0, 0.28, 0.07)
      .applyEuler(head.rotation)
      .multiplyScalar(head.scale.x);
    head.position.sub(c);
    if (!overlay) {
      head.position.y += 0.04;
      head.position.z += 0.07;
    }
  }
  // Orthographic exit depth, used only while viewing the hologram.
  let volume;
  const back = new T.MeshBasicMaterial({ side: T.BackSide, colorWrite: false });
  function paint() {
    if (mode() === 3 && head.visible) {
      const w = view.width,
        h = view.height;
      if (!volume)
        volume = new T.WebGLRenderTarget(w, h, {
          depthTexture: new T.DepthTexture(w, h),
        });
      volume.setSize(w, h);
      scene.overrideMaterial = back;
      render.setRenderTarget(volume);
      render.render(scene, camera);
      render.setRenderTarget(null);
      scene.overrideMaterial = null;
      mesh.material.uniforms.exitMap.value = volume.depthTexture;
      mesh.material.uniforms.resolution.value.set(w, h);
    }
    render.render(scene, camera);
  }
  function style() {
    let m = mode(),
      opacity = val("alpha"),
      color = new T.Color($("color").value).multiplyScalar(val("glow"));
    if (m === 9 && !src) {
      $("mode").selectedIndex = m = 0;
      msg("La superposición requiere cámara, foto o vídeo.");
    }
    if (overlay !== (m === 9)) {
      overlay = m === 9;
      center();
      controls.enabled = !overlay;
      resize();
    }
    scene.background = null;
    backdrop.visible = overlay;
    position();
    key.intensity = val("light");
    mesh.visible = m !== 2;
    cloud.visible = m === 2;
    mesh.material.dispose();
    cloud.material.dispose();
    dots.setDrawRange(0, Math.ceil((17821 * val("density")) / 100));
    cloud.material = new T.PointsMaterial({
      color,
      size: val("size"),
      sizeAttenuation: false,
      transparent: true,
      opacity,
    });
    if (m !== 3 && volume) {
      volume.dispose();
      volume = null;
    }
    if (m === 5 && !env) {
      let pm = new T.PMREMGenerator(render),
        room = new RoomEnvironment();
      env = pm.fromScene(room).texture;
      room.dispose();
      pm.dispose();
    }
    if ([3, 6, 7].includes(m)) {
      mesh.material = new T.ShaderMaterial({
        transparent: true,
        depthWrite: m === 3,
        side: m === 3 ? T.FrontSide : T.DoubleSide,
        blending: T.AdditiveBlending,
        wireframe: m === 6,
        uniforms: {
          exitMap: { value: null },
          resolution: { value: new T.Vector2() },
          c: { value: color },
          a: { value: opacity },
          m: { value: m },
          t: { value: 0 },
        },
        vertexShader:
          "varying vec3 n,p;void main(){n=normalMatrix*normal;p=position;gl_Position=projectionMatrix*modelViewMatrix*vec4(position,1.);}",
        fragmentShader: `varying vec3 n,p;uniform float a,t;uniform vec3 c;uniform int m;uniform sampler2D exitMap;uniform vec2 resolution;
 void main(){float edge=pow(1.-abs(normalize(n).z),2.);float scan=.5+.5*sin(p.y*1600.-t*3.);
 vec3 rgb=m==6?.6+.4*cos(vec3(0.,2.1,4.2)+p.y*22.+p.x*11.+t):c;
 float k=m==3?(.12+.65*edge)*(.3+.7*scan):m==6?.55:.04+.8*edge;
 if(m==3){
 float z=texture2D(exitMap,gl_FragCoord.xy/resolution).x;
 float depth=z>=.999?0.:clamp((z-gl_FragCoord.z)*19.99,0.,.32);
 float wave=.5+.5*cos(68.*p.x+95.*p.y+2.*t);
 k+=.32*(1.-exp(-10.*depth))*(.4+.6*wave);
 }
 gl_FragColor=vec4(rgb,a*k);
 #include <colorspace_fragment>
 }`,
      });
    } else {
      if (m === 8 || m === 9) opacity *= 0.53;
      mesh.material = new T.MeshStandardMaterial({
        vertexColors: m === 0 || m === 9,
        color:
          m === 4 ? new T.Color(0xd09379).multiplyScalar(val("glow")) : color,
        wireframe: m === 1,
        roughness: m === 5 ? 0.15 : m === 4 ? 1 : 0.6,
        metalness: m === 5 ? 1 : 0.06,
        envMap: m === 5 ? env : null,
        transparent: opacity < 1,
        opacity,
        side: T.DoubleSide,
      });
    }
  }
  style();
  for (const k of ["color", "light", "glow", "alpha", "density", "size"])
    $(k).oninput = style;
  function show(data) {
    verts.array.set(data.mesh);
    verts.needsUpdate = true;
    geo.computeVertexNormals();
    geo.computeBoundingSphere();
    dots.boundingSphere = geo.boundingSphere;
    last = data;
    head.visible = true;
    position();
  }
  function recorderActive() {
    return recorder?.state === "recording";
  }
  function ui() {
    const live = !!src,
      has = head.visible,
      rec = recorder?.state === "recording";
    $("welcome").hidden = live || has;
    bar.hidden = !live && !has;
    $("swap").hidden = kind !== "cam";
    $("home").hidden = !has || overlay;
    $("preview").hidden = !live || hide;
    $("previewBtn").disabled = !live;
    $("mode").options[9].disabled = !live;
    for (const i of ["shot", "export"]) $(i).disabled = !has;
    $("record").disabled =
      (!has && !rec) || !window.MediaRecorder || !view.captureStream;
    $("freeze").disabled = !live || kind === "photo";
    $("cal").disabled = !live || paused || !ready;
    $("erase").disabled = !live && !has && !stream && !profile;
    label("freeze", paused ? "Reanudar" : "Pausar", paused ? "play" : "pause");
    label("record", rec ? "Detener" : "Grabar", rec ? "square" : "circle");
    $("record").classList.toggle("active", rec);
    label(
      "cam",
      kind === "cam" ? "Cerrar" : "Cámara",
      kind === "cam" ? "square" : "video",
    );
    $("info").textContent =
      "GLR Edge XXS · 448 × 448 · " +
      backend +
      " · " +
      (profile && !calibrated
        ? "Identidad GMR"
        : last?.locked
          ? "Identidad fijada"
          : "Identidad libre") +
      ". El ciclo incluye inferencia, ajuste y transferencia.";
  }
  $("mode").onchange = () => {
    style();
    ui();
  };
  function reset() {
    seq++;
    prev = -1;
    dirty = true;
    worker?.postMessage({ reset: true, base: profile });
    cal = false;
  }
  let bootId = 0;
  function boot(gpu = false) {
    const id = ++bootId;
    startModel(gpu, id).catch((e) => msg("Error de carga · " + e.message));
  }
  async function startModel(gpu, id) {
    const code = await bytes("worker");
    if (id !== bootId) return;
    worker?.terminate();
    ready = busy = false;
    const u = URL.createObjectURL(
      new Blob([code], { type: "text/javascript" }),
    );
    worker = new Worker(u);
    URL.revokeObjectURL(u);
    const fail = (e) => {
      if (gpu) {
        $("gpu").checked = false;
        boot(false);
      } else {
        ready = false;
        busy = false;
        msg("LiteRT · " + e);
        ui();
      }
    };
    worker.onerror = (e) => fail(e.message);
    worker.onmessage = ({ data: d }) => {
      if (d.error) return fail(d.error);
      if (d.ready) {
        ready = true;
        backend = gpu ? "WebGPU solicitado (posible CPU)" : "WASM · CPU";
        reset();
        ui();
        msg(src ? "Buscando rostro…" : "Motor local listo · GLR Edge XXS");
        return;
      }
      busy = false;
      if (d.seq !== seq || paused || !src) return;
      const dt = performance.now() - begin;
      $("ms").textContent = Math.round(dt);
      runs++;
      if (dt > 180 && quality > 0.72 && !recorderActive()) {
        quality -= 0.15;
        resize();
      } else if (dt < 80 && quality < 0.99 && ++good > 20) {
        quality = Math.min(1, quality + 0.1);
        resize();
        good = 0;
      }
      if (d.lost) {
        alignedCtx.drawImage($("thumb"), 0, 0);
        bg.needsUpdate = true;
        head.visible = false;
        msg("Sin rostro fiable · ajusta el encuadre");
        ui();
        return;
      }
      alignedCtx.drawImage($("thumb"), 0, 0);
      bg.needsUpdate = true;
      show(d);
      if (cal) {
        cal = false;
        profile = d.neutral;
        calibrated = true;
      }
      msg(
        profile && !calibrated
          ? "Perfil GMR · seguimiento GLR"
          : d.locked
            ? "Identidad calibrada · GLR"
            : "GNM v4 · 729 puntos",
      );
      ui();
    };
    const args = { gpu };
    let transfer = [];
    for (let k of ["js", "wasm", "glr", "rig"]) {
      args[k] = await bytes(k);
      if (bootId !== id) return;
      transfer.push(args[k].buffer);
    }
    worker.postMessage(args, transfer);
  }
  $("gpu").disabled = !navigator.gpu;
  $("gpu").onchange = () => {
    msg("Iniciando LiteRT…");
    boot($("gpu").checked);
  };
  function process() {
    if (!src || paused || busy || !ready || document.hidden) return;
    if (
      (src === video &&
        (video.readyState < 2 || (!dirty && video.currentTime === prev))) ||
      (src !== video && !dirty)
    )
      return;
    const w = src.videoWidth || src.naturalWidth,
      h = src.videoHeight || src.naturalHeight;
    if (!w || !h) return;
    prev = video.currentTime;
    dirty = false;
    const side = Math.min(w, h) * val("crop");
    ctx.fillStyle = "black";
    ctx.fillRect(0, 0, 448, 448);
    ctx.drawImage(
      src,
      ox * w - side / 2,
      oy * h - side / 2,
      side,
      side,
      0,
      0,
      448,
      448,
    );

    const rgba = ctx.getImageData(0, 0, 448, 448).data;
    busy = true;
    begin = performance.now();
    worker.postMessage({ rgba, seq, cal }, [rgba.buffer]);
  }
  function draw(now) {
    requestAnimationFrame(draw);
    process();
    if (head.visible || overlay) {
      controls.update();
      if (mesh.material.uniforms) mesh.material.uniforms.t.value = now / 1000;
      paint();
      frames++;
    } else render.clear();
    if (now - stamp >= 1000) {
      $("fps").textContent = frames
        ? ((1000 * frames) / (now - stamp)).toFixed(1)
        : "—";
      $("rate").textContent = runs
        ? ((1000 * runs) / (now - stamp)).toFixed(1)
        : "—";
      frames = runs = 0;
      stamp = now;
    }
  }
  function stop() {
    request++;
    if (recorder?.state === "recording") recorder.stop();
    stream?.getTracks().forEach((t) => t.stop());
    stream = null;
    video.pause();
    video.srcObject = null;
    video.removeAttribute("src");
    video.load();
    if (url) URL.revokeObjectURL(url);
    url = null;
    src = null;
    kind = "";
    paused = false;
    ox = oy = 0.5;
    hide = false;
    reset();
    if (overlay) {
      $("mode").selectedIndex = 0;
      style();
    }
    $("res").textContent = $("ms").textContent = "—";
    ctx.clearRect(0, 0, 448, 448);
    alignedCtx.clearRect(0, 0, 448, 448);
    ui();
  }
  function attach(source, k) {
    src = source;
    kind = k;
    dirty = true;
    head.visible = false;
    $("res").textContent =
      (src.videoWidth || src.naturalWidth) +
      " × " +
      (src.videoHeight || src.naturalHeight);
    $("sourceName").textContent =
      { photo: "FOTO", cam: "CÁMARA", video: "VÍDEO" }[k] + " · ROI";
    msg("Buscando rostro…");
    ui();
  }
  let pendingCamera;
  window.cameraReply = (ok) => {
    let cb = pendingCamera;
    pendingCamera = null;
    cb?.(ok);
  };
  window.cameraStop = () => {
    if (kind === "cam" || stream) {
      stop();
      msg("Cámara cerrada al salir. Toca Cámara para reanudar.");
    }
  };
  async function cameraOn() {
    if (pendingCamera) return;

    stop();
    let id = request;
    try {
      msg("Solicitando acceso a la cámara…");
      const allowed = await new Promise((resolve) => {
        pendingCamera = resolve;
        window.StudioAndroid.askCamera();
      });
      if (id !== request) return;
      if (!allowed) {
        msg(
          "Permiso denegado. Abre Ajustes → Face3D Studio → Permisos → Cámara.",
        );
        return;
      }
      msg("Iniciando cámara…");
      if (!navigator.mediaDevices?.getUserMedia)
        throw Error(
          "Actualiza Android System WebView y vuelve a abrir la aplicación.",
        );
      let s = await navigator.mediaDevices.getUserMedia({
        video: {
          facingMode: { ideal: front ? "user" : "environment" },
          width: { ideal: 1280 },
          height: { ideal: 720 },
        },
        audio: false,
      });
      if (id !== request) {
        s.getTracks().forEach((t) => t.stop());
        return;
      }
      stream = s;
      video.srcObject = s;
      video.loop = false;
      await video.play();
      if (id === request) {
        attach(video, "cam");
        s.getVideoTracks()[0].onended = () => {
          if (id === request) {
            stop();
            msg("Cámara desconectada");
          }
        };
      }
    } catch (e) {
      if (id === request) {
        stop();
        msg(
          {
            NotAllowedError:
              "Revisa el permiso de Face3D Studio y el interruptor de acceso a la cámara en Privacidad.",
            NotReadableError:
              "Cierra otras aplicaciones que usen la cámara e inténtalo de nuevo.",
            NotFoundError: "Android no encuentra una cámara disponible.",
          }[e.name] || "Cámara · " + e.message,
        );
      }
    }
  }
  $("cam").onclick = () =>
    kind === "cam" ? (stop(), msg("Cámara cerrada")) : cameraOn();
  $("start").onclick = cameraOn;
  $("swap").onclick = () => {
    front = !front;
    cameraOn();
  };
  $("open").onclick = $("load").onclick = () => $("file").click();
  $("file").onchange = async (e) => {
    const f = e.target.files[0];
    e.target.value = "";
    if (!f) return;
    stop();
    let id = request;
    try {
      if (/\.face3d$/i.test(f.name)) {
        if (f.size !== 427712) throw Error("Tamaño de perfil incorrecto");
        const a = await f.arrayBuffer();
        if (id !== request) return;
        if (
          new TextDecoder().decode(a.slice(0, 8)) !== "FACE3DV4" ||
          !new Float32Array(a, 8).every((x) => Math.abs(x) < 2)
        )
          throw Error("Perfil no válido");
        calibrated = false;
        profile = new Float32Array(a, 8, 53463).slice();
        reset();
        center();
        show({
          mesh: new Float32Array(a, 8 + 53463 * 4),
          q: [224, 224, 0, 0, 0, 0],
        });
        ui();
        msg("Perfil GMR cargado · abre la cámara para animar");
        return;
      }
      url = URL.createObjectURL(f);
      if (
        f.type.startsWith("video/") ||
        /\.(webm|mov|mp4|m4v)$/i.test(f.name)
      ) {
        video.src = url;
        video.loop = true;
        await video.play();
        if (id === request) attach(video, "video");
      } else {
        let img = new Image();
        img.src = url;
        await img.decode();
        if (id === request) attach(img, "photo");
      }
    } catch (e) {
      if (id === request) {
        stop();
        msg("Importación · " + e.message);
      }
    }
  };
  $("freeze").onclick = async () => {
    paused = !paused;
    seq++;
    if (kind === "video") {
      if (paused) video.pause();
      else await video.play();
    }
    msg(paused ? "Modelo en pausa" : "Reanudando…");
    ui();
  };
  $("cal").onclick = () => {
    profile = null;
    calibrated = false;
    reset();
    cal = true;
    msg("Calibrando con el rostro actual…");
  };
  $("crop").oninput = reset;
  $("thumb").onclick = (e) => {
    const b = e.target.getBoundingClientRect(),
      w = src.videoWidth || src.naturalWidth,
      h = src.videoHeight || src.naturalHeight,
      s = Math.min(w, h) * val("crop");
    ox = T.MathUtils.clamp(
      ox + (((e.clientX - b.left) / b.width - 0.5) * s) / w,
      0,
      1,
    );
    oy = T.MathUtils.clamp(
      oy + (((e.clientY - b.top) / b.height - 0.5) * s) / h,
      0,
      1,
    );
    reset();
  };
  $("previewBtn").onclick = () => {
    hide = !hide;
    ui();
  };
  $("options").onclick = $("style").onclick = () => $("settings").showModal();
  document
    .querySelectorAll(".close")
    .forEach((b) => (b.onclick = () => b.closest("dialog").close()));
  $("erase").onclick = $("clear").onclick = () => {
    if (confirm("¿Borrar la sesión? Las descargas externas se conservan.")) {
      if (recorder) recorder.onstop = null;
      stop();
      worker.terminate();
      render.dispose();
      location.reload();
    }
  };
  async function save(blob, ext) {
    const io = window.StudioAndroid;
    if (!io.begin()) {
      msg("Ya hay un guardado en curso o no hay espacio.");
      return;
    }
    try {
      for (let pos = 0; pos < blob.size; pos += 196608) {
        const data = new Uint8Array(
          await blob.slice(pos, pos + 196608).arrayBuffer(),
        );
        let str = "";
        for (let i = 0; i < data.length; i += 8192)
          str += String.fromCharCode(...data.subarray(i, i + 8192));
        if (!io.write(btoa(str))) throw Error();
      }
      io.finish(ext);
    } catch (e) {
      io.discard();
      msg("No se pudo preparar la descarga. Comprueba el espacio disponible.");
    }
  }
  $("shot").onclick = () => {
    paint();
    view.toBlob((b) => (b ? save(b, "png") : msg("Fallo al capturar")));
  };
  $("record").onclick = () => {
    if (recorder?.state === "recording") {
      recorder.stop();
      return;
    }
    try {
      const s = view.captureStream(30),
        r = (recorder = new MediaRecorder(s, { videoBitsPerSecond: 4000000 })),
        chunks = [];
      let total = 0;
      r.ondataavailable = (e) => {
        if (e.data.size) {
          chunks.push(e.data);
          total += e.data.size;
          if (total > 96 * 1024 * 1024 && r.state === "recording") r.stop();
        }
      };
      r.onstop = () => {
        s.getTracks().forEach((t) => t.stop());
        if (chunks.length)
          save(
            new Blob(chunks, { type: r.mimeType }),
            r.mimeType.includes("mp4") ? "mp4" : "webm",
          );
        chunks.length = 0;
        ui();
      };
      r.start(1000);
      ui();
    } catch (e) {
      msg(e.message);
    }
  };
  $("export").onclick = () => $("exports").showModal();
  for (const b of document.querySelectorAll("#exports div:last-child button"))
    b.onclick = async () => {
      $("exports").close();
      const obj = new T.Mesh(
        geo.clone(),
        new T.MeshStandardMaterial({
          vertexColors: true,
          color: $("color").value,
        }),
      );
      obj.geometry.applyMatrix4(
        new T.Matrix4().compose(
          new T.Vector3(0, -0.24, 0).applyQuaternion(head.quaternion),
          head.quaternion,
          new T.Vector3(1, 1, 1),
        ),
      );
      const ext = b.textContent.toLowerCase();
      try {
        let out =
          ext === "glb"
            ? await new GLTFExporter().parseAsync(obj, { binary: true })
            : ext === "obj"
              ? new OBJExporter().parse(obj)
              : new PLYExporter().parse(obj, null, {
                  binary: true,
                  littleEndian: true,
                });
        save(new Blob([out], { type: "application/octet-stream" }), ext);
      } catch (e) {
        msg("Exportación · " + e.message);
      } finally {
        obj.geometry.dispose();
        obj.material.dispose();
      }
    };
  window.onpageshow = (e) => {
    if (e.persisted) location.reload();
  };
  window.onpagehide = () => {
    stream?.getTracks().forEach((t) => t.stop());
    worker?.terminate();
  };
  ui();
  resize();
  requestAnimationFrame(draw);
  boot();
}
initialize().catch((e) => msg("Inicio · " + e.message));
