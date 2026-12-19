from playwright.sync_api import sync_playwright
from pathlib import Path
import os

with sync_playwright() as pw:
    b = pw.chromium.launch(
        executable_path=os.environ.get("CHROME", str(Path("chromium").resolve())),
        args=[
            "--no-sandbox",
            "--enable-unsafe-swiftshader",
            "--use-gl=angle",
            "--use-angle=swiftshader",
            "--use-fake-ui-for-media-stream",
            "--use-fake-device-for-media-stream",
            "--use-file-for-fake-video-capture=" + str(Path("cam.y4m").resolve()),
        ],
    )
    p = b.new_page(viewport={"width": 920, "height": 720})
    p.on(
        "console",
        lambda m: (
            print(m.type, m.text[:200], flush=True)
            if m.type in ["error", "warning"]
            else None
        ),
    )
    p.on("pageerror", lambda e: print("ERROR", e, flush=True))
    p.on(
        "request",
        lambda r: print("REMOTE", r.url[:100]) if r.url.startswith("http") else None,
    )
    p.add_init_script(
        """window.samples=[];window.Worker=class extends Worker{constructor(...a){super(...a);this.addEventListener('message',({data:d})=>{if(d.q)window.samples.push([Array.from(d.q),Array.from(d.p)])})}}"""
    )
    p.goto(Path("index.html").resolve().as_uri())
    p.locator("#status").filter(has_text="listo").wait_for()
    p.set_input_files("#file", "test.png")
    p.locator("#status").filter(has_text="729").wait_for()
    import numpy as np
    from ai_edge_litert.interpreter import Interpreter
    from PIL import Image

    ref = (
        Interpreter(model_path="glr.bin", num_threads=2)
        .get_signature_runner()(image=np.array(Image.open("test.png"))[None])[
            "landmarks_pixel"
        ]
        .flatten()
    )
    print("GLR max abs error", np.abs(ref - p.evaluate("samples[0][1]")).max())
    assert np.abs(ref - p.evaluate("samples[0][1]")).max() < 0.01
    p.evaluate("samples.length=0")
    p.set_input_files("#file", "clip.webm")
    p.wait_for_timeout(9500)
    q = np.array(p.evaluate("samples.map(x=>x[0])"))
    print("frames", len(q))
    for name, part in [
        ("pose", q[:, 3:6]),
        ("eyelids", q[:, 30:46]),
        ("lower", q[:, 46:66]),
        ("eyes", q[:, 66:70]),
    ]:
        print(name, "max range", np.ptp(part, axis=0).max())
        assert np.ptp(part, axis=0).max() > 0.0001
