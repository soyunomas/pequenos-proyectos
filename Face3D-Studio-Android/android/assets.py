from pathlib import Path
import subprocess, zipfile, sys

sys.path.insert(0, ".")
from pack import verify

verify("glr.bin")
assets = Path("out/assets")
for name in ["worker", "android/app"]:
    subprocess.run(
        [
            "node_modules/.bin/esbuild",
            name + ".js",
            "--bundle",
            "--minify",
            "--outfile=out/" + Path(name).stem + ".min.js",
        ],
        check=True,
    )
wasm = "node_modules/@litertjs/core/wasm/litert_wasm_compat_internal."
items = {
    "js": wasm + "js",
    "wasm": wasm + "wasm",
    "glr": "glr.bin",
    "worker": "out/worker.min.js",
    "rig": "rig.gz",
    "faces": "faces.bin",
    "tones": "tones.bin",
}
html = (
    Path("studio.html")
    .read_text()
    .replace("connect-src blob:", "connect-src 'self' blob:")
    .replace("/*APP*/", Path("out/app.min.js").read_text())
)
html = html.replace(
    "<!--ASSETS-->",
    "<!--" + Path("LICENSES.txt").read_text().replace("--", "- -") + "-->",
)
with zipfile.ZipFile("out/base.apk", "a", zipfile.ZIP_DEFLATED, compresslevel=3) as z:
    z.write("out/dex/classes.dex", "classes.dex")
    z.writestr("assets/index.html", html)
    for key, path in items.items():
        z.write(path, "assets/" + key)
