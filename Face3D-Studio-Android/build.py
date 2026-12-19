import base64, subprocess, os
from pathlib import Path
import pack

pack.verify("glr.bin")


def bundle(name):
    subprocess.run(
        [
            "node_modules/.bin/esbuild" + (".cmd" if os.name == "nt" else ""),
            name + ".js",
            "--bundle",
            "--minify",
            "--outfile=" + name + ".min.js",
        ],
        check=True,
    )


bundle("worker")
bundle("app")
wasm = "node_modules/@litertjs/core/wasm/litert_wasm_internal."
assets = {
    "js": wasm + "js",
    "wasm": wasm + "wasm",
    "glr": "glr.bin",
    "tones": "tones.bin",
    "faces": "faces.bin",
    "rig": "rig.gz",
    "worker": "worker.min.js",
}
blocks = "".join(
    '<script type="application/octet-stream" id="'
    + k
    + '">'
    + base64.b64encode(Path(f).read_bytes()).decode()
    + "</script>"
    for k, f in assets.items()
)
license_text = Path("LICENSES.txt").read_text()
Path("index.html").write_text(
    Path("studio.html")
    .read_text()
    .replace("/*APP*/", Path("app.min.js").read_text())
    .replace(
        "<!--ASSETS-->", blocks + "<!--" + license_text.replace("--", "- -") + "-->"
    )
)
