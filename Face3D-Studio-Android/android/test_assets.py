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
    import zipfile
    apk=zipfile.ZipFile("Face3D-Studio.apk")
    origin="https://appassets.androidplatform.net/"
    def route(r):
        assert r.request.url.startswith(origin)
        k=r.request.url[len(origin):]
        if k=="favicon.ico":return r.abort()
        r.fulfill(body=apk.read("assets/"+k), content_type="text/html; charset=utf-8" if k=="index.html" else "application/octet-stream")
    p.route("**/*",route)
    p.on("pageerror",lambda e: print("ERROR",e,flush=True))
    p.on('console',lambda m: print(m.text[:200],flush=True) if m.type=='error' else None)
    p.set_viewport_size({"width":390,"height":820})
    p.add_init_script("""window.allow=false;window.StudioAndroid={askCamera(){setTimeout(()=>window.cameraReply(allow),50)},begin(){window.tmp='';return true},write(chunk){tmp+=chunk;return true},finish(ext){window.done=ext}}""")
    p.goto(origin+"index.html")
    def wait(t):
        p.locator('#status').filter(has_text=t).wait_for(timeout=20000)
        print(p.locator('#status').inner_text(),flush=True)
    wait("listo")
    p.click('#start');wait("Permiso denegado")
    p.evaluate("window.allow=true");p.click('#start');wait("729")
    p.click('#swap');wait('729')
    p.click('#shot');p.wait_for_timeout(1000)
    assert p.evaluate("window.done==='png' && window.tmp.startsWith('iVBOR')")
    p.evaluate("window.cameraStop()");wait("cerrada")
    p.set_input_files('#file','test.png');wait('729')
    print("OK")
