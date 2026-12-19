import numpy as np, json, hashlib, gzip
from pathlib import Path

hashes = {
    "glr.bin": "3bc19356b095dd4973e9781c771eb0838787f7dc5c3e1544b56c7670d01cb174",
    "glr.meta": "6e3426d4e9d84eeef0fc6fd29b00ed01ce7ea57d7da85e729a00c16bf41102b2",
    "gnm.bin": "89bfb586614cf9baf7afbbe552877d6e96ea9d1877117fb8d01ebca0b0a2fc44",
    "gmr.bin": "6ad55f8ce0404940b7ac1da758ec7a663f7b433de20f6d3146c41506ddf7e877",
}


def verify(name):
    with open(name, "rb") as f:
        if hashlib.file_digest(f, "sha256").hexdigest() != hashes[name]:
            raise ValueError(name)


if __name__ == "__main__":
    for n in list(hashes)[:3]:
        verify(n)
    d = np.load("gnm.bin")
    ids = json.load(open("glr.meta"))["signatures"][0]["tasks"][0]["landmarks"][
        "landmark_indices"
    ]
    v = d["template_vertex_positions"]
    b = np.concatenate(
        [
            d["vertex_identity_basis"][:24],
            d["expression_basis"][np.r_[0:8, 100:108, 200:220]],
        ]
    )
    # Derivatives of eye rotation around the two GNM eye joints, scaled by 0.18 rad
    for i in [2, 3]:
        delta = v - d["template_joint_positions"][i]
        b = np.concatenate(
            [
                b,
                [
                    np.cross(axis, delta) * d["skinning_weights"][i, :, None] * 0.18
                    for axis in np.eye(3)[:2]
                ],
            ]
        )
    with gzip.open("rig.gz", "wb", compresslevel=5) as f:
        for a in [ids, v, b]:
            f.write(np.asarray(a, "<f4").tobytes())
    Path("faces.bin").write_bytes(d["triangles"].astype("<u2").tobytes())
    # Project the official iris and pupil radii onto the external eye surface.
    groups = dict(zip(d["vertex_group_names"], d["vertex_groups"]))
    tones = np.ones(len(v))
    for sign in (-1, 1):
        mask = v[:, 0] * sign > 0
        for key, val in [("irises", 0.18), ("pupils", 0.035)]:
            part = v[mask & (groups[key] > 0.5)]
            c = part.mean(0)
            radius = np.linalg.norm(part[:, :2] - c[:2], axis=1).max()
            tones[
                (groups["eye_exteriors"] > 0.5)
                & (v[:, 2] > c[2] - 0.002)
                & (np.linalg.norm(v[:, :2] - c[:2], axis=1) < radius + 0.0004)
            ] = val
            tones[groups[key] > 0.5] = val
    Path("tones.bin").write_bytes(np.round(255 * tones).astype("u1").tobytes())
