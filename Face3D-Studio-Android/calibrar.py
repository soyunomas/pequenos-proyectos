"""Calibración GMR local. Ejecutar en la carpeta del proyecto."""

from pack import verify, hashes
from pathlib import Path
import numpy as np
import argparse, urllib.request, shutil, hashlib, time
from PIL import Image, ImageOps


def instalar(web=False):
    for name, path in [
        ("gnm.bin", "gnm_head.npz"),
        ("glr.bin", "tflite/glr_head_small/model.tflite"),
        ("glr.meta", "tflite/glr_head_small/metadata.json"),
        ("gmr.bin", "tflite/gmr_head/model.tflite"),
    ]:
        if web and name == "gmr.bin":
            continue
        if not Path(name).exists():
            url = (
                "https://huggingface.co/google/"
                + name[:3]
                + "-v4/resolve/main/v4_0/"
                + path
            )
            print("Descargando", url, flush=True)
            tmp = Path(name + ".part")
            with urllib.request.urlopen(url, timeout=180) as src, tmp.open("wb") as out:
                shutil.copyfileobj(src, out, 2**20)
            with tmp.open("rb") as f:
                if hashlib.file_digest(f, "sha256").hexdigest() != hashes[name]:
                    raise ValueError("SHA-256 incorrecto " + name)
            tmp.replace(name)
        verify(name)


def calibrar(path, dest):
    from ai_edge_litert.interpreter import Interpreter

    for n in ("gnm.bin", "glr.bin", "gmr.bin"):
        verify(n)
    im = ImageOps.exif_transpose(Image.open(path)).convert("RGB")
    im = ImageOps.pad(im, (448, 448))
    glr = Interpreter(model_path="glr.bin", num_threads=2)
    r = glr.get_signature_runner()(image=np.array(im)[None])
    p = r["landmarks_pixel"][0]
    sig = np.sqrt(r["landmarks_variances"].reshape(-1))
    if np.median(sig) > 14:
        raise ValueError("No se distingue el rostro. Usa un primer plano centrado.")
    v = p[sig < np.percentile(sig, 90)]
    lo, hi = np.percentile(v, [1, 99], axis=0)
    center = (lo + hi) / 2
    size = max(hi - lo) * 1.35
    box = np.r_[center - size / 2, center + size / 2] + 448
    crop = (
        Image.fromarray(
            np.pad(np.array(im), ((448, 448), (448, 448), (0, 0)), mode="edge")
        )
        .crop(tuple(box))
        .resize((252, 252), Image.Resampling.BILINEAR)
    )
    gmr = Interpreter(model_path="gmr.bin", num_threads=2)
    run = gmr.get_signature_runner("inference")
    start = time.perf_counter()
    out = run(color_image=np.array(crop)[None])
    print("GMR, primera llamada (s)", round(time.perf_counter() - start, 3))
    ident, exp, R, t = [
        out[k][0]
        for k in (
            "identity.coefficients",
            "expression.coefficients",
            "rotations.rotmats",
            "translation.camera",
        )
    ]

    d = np.load("gnm.bin")
    neutral = d["template_vertex_positions"] + np.einsum(
        "i,ijk->jk", ident, d["vertex_identity_basis"]
    )
    joints = d["template_joint_positions"] + np.einsum(
        "i,ijk->jk", ident, d["joint_identity_basis"]
    )
    bind = neutral + np.einsum("i,ijk->jk", exp, d["expression_basis"])
    bind += ((R - np.eye(3)).reshape(-1) @ d["pose_correctives_regressor"]).reshape(
        -1, 3
    )
    posed = np.zeros_like(bind)
    rot = []
    pos = []
    for i, parent in enumerate(d["joint_parent_indices"]):
        rot.append(R[i] if i == 0 else rot[parent] @ R[i])
        pos.append(
            joints[i]
            if i == 0
            else pos[parent] + rot[parent] @ (joints[i] - joints[parent])
        )
        posed += d["skinning_weights"][i, :, None] * (
            (bind - joints[i]) @ rot[i].T + pos[i]
        )
    posed = (posed + t) * [1, -1, -1]
    posed += np.array([0, 0.24, 0]) - (posed.min(0) + posed.max(0)) / 2
    a = np.concatenate([neutral, posed])
    if not np.isfinite(a).all():
        raise ValueError("Geometría no válida")
    Path(dest).write_bytes(b"FACE3DV4" + a.astype("<f4").tobytes())
    print(dest)


if __name__ == "__main__":
    a = argparse.ArgumentParser()
    a.add_argument("--instalar", action="store_true")
    a.add_argument("--web", action="store_true")
    a.add_argument("foto", nargs="?")
    a.add_argument("-o", default="perfil.face3d")
    args = a.parse_args()
    if args.instalar:
        instalar(args.web)
    if args.foto:
        calibrar(args.foto, args.o)
    if not args.foto and not args.instalar:
        a.print_help()
