import trimesh, numpy as np

for ext in ["glb", "ply", "obj"]:
    m = trimesh.load("result." + ext, force="mesh", process=False)
    print(ext, len(m.vertices), len(m.faces), m.bounds)
    assert (
        m.vertices.shape == (17821, 3)
        and m.faces.shape == (35324, 3)
        and np.isfinite(m.vertices).all()
    )
    if ext == "glb":
        ref = m
    else:
        assert np.allclose(m.vertices, ref.vertices, atol=1e-6) and np.array_equal(
            m.faces, ref.faces
        )
