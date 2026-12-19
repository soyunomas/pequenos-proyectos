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
    p.goto(Path("index.html").resolve().as_uri())
    p.set_default_timeout(30000)

    def snap(n):
        print(
            n,
            p.locator("#status").inner_text(),
            p.locator("#stats").inner_text(),
            flush=True,
        )
        p.screenshot(path=n + ".png")

    def load(f):
        p.set_input_files("#file", f)

    def wait(s):
        p.locator("#status").filter(has_text=s).wait_for()

    p.wait_for_timeout(1700)
    snap("idle")
    wait("listo")
    load("test.png")
    wait("729")
    snap("face")
    p.click("#cal")
    wait("calibrada")
    for ext in ["glb", "ply", "obj", "png"]:
        with p.expect_download() as d:
            if ext == "png":
                p.click("#shot")
            else:
                p.click("#export")
                p.get_by_text(ext.upper(), exact=True).click()
        d.value.save_as("result." + ext)
    for i in range(10):
        p.select_option("#mode", index=i)
        p.wait_for_timeout(240)
        if i in (3, 9):
            snap("mode" + str(i))
    load("blank.png")
    wait("Sin rostro")
    snap("blanktest")
    load("perfil.face3d")
    wait("cargado")
    snap("gmr")
    p.set_viewport_size({"width": 390, "height": 820})
    snap("mobile")
    p.click("#cam")
    p.wait_for_timeout(3000)
    snap("camera")
    p.click("#freeze")
    p.click("#freeze")
    p.set_viewport_size({"width": 820, "height": 390})
    snap("wide")
    with p.expect_download() as d:
        p.click("#record")
        p.wait_for_timeout(1200)
        p.click("#record")
    d.value.save_as("record.webm")
    load("clip.webm")
    p.wait_for_timeout(3000)
    snap("movie")
    p.click("#previewBtn")
    assert not p.locator("#preview").is_visible()
    p.click("#previewBtn")
    p.click("#home")
    p.click("#style")
    for k in ["light", "glow", "alpha", "density", "size", "crop"]:
        p.locator("#" + k).press("ArrowLeft")
    p.click("#settings .close")
    p.wait_for_timeout(1200)
    p.on("dialog", lambda d: d.accept())
    p.click("#erase")
    wait("listo")
    assert p.locator("#welcome").is_visible()
    print("OK")
