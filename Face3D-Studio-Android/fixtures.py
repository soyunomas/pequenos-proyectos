"""Prepara los ejemplos de Google ya descargados desde github.com/google/GNM."""

import subprocess, sys
from PIL import Image, ImageOps
from pathlib import Path

root = Path(sys.argv[1]) / "gnm/prediction/fitter/sample_data"
ImageOps.fit(
    Image.open(root / "single_image/image_01.jpg").convert("RGB"), (448, 448)
).save("test.png")
Image.new("RGB", (448, 448)).save("blank.png")
subprocess.run(
    [
        "ffmpeg",
        "-y",
        "-loglevel",
        "error",
        "-loop",
        "1",
        "-i",
        "test.png",
        "-t",
        "1",
        "-pix_fmt",
        "yuv420p",
        "cam.y4m",
    ],
    check=True,
)
subprocess.run(
    [
        "ffmpeg",
        "-y",
        "-loglevel",
        "error",
        "-i",
        str(root / "video/set_03/clip_01.mp4"),
        "-t",
        "4",
        "-vf",
        "scale=480:-2",
        "-an",
        "-c:v",
        "libvpx",
        "-speed",
        "6",
        "-threads",
        "3",
        "clip.webm",
    ],
    check=True,
)
subprocess.run(
    [sys.executable, "calibrar.py", str(root / "single_image/image_01.jpg")], check=True
)
