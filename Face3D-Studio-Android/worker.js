import { loadLiteRt, loadAndCompile, Tensor } from "@litertjs/core";
let model;
async function init({ js, wasm, glr, gpu, rig }) {
  const url = URL.createObjectURL(
      new Blob([wasm], { type: "application/wasm" }),
    ),
    script = URL.createObjectURL(
      new Blob([js], { type: "application/javascript" }),
    );
  self.Module = { locateFile: () => url };
  await loadLiteRt(script + "#local.js");
  URL.revokeObjectURL(script);
  URL.revokeObjectURL(url);
  model = await loadAndCompile(glr, { accelerator: gpu ? "webgpu" : "wasm" });
  const raw = await new Response(
    new Blob([rig]).stream().pipeThrough(new DecompressionStream("gzip")),
  ).arrayBuffer();
  setup(new Float32Array(raw));
  postMessage({ ready: true });
}
async function predict(rgba) {
  const rgb = new Uint8Array(448 * 448 * 3);
  for (let i = 0, j = 0; i < rgba.length; i += 4) {
    rgb[j++] = rgba[i];
    rgb[j++] = rgba[i + 1];
    rgb[j++] = rgba[i + 2];
  }
  const input = new Tensor(rgb, [1, 448, 448, 3]);
  let out;
  try {
    out = await model.run(input);
    const a = [];
    for (const t of out) {
      const x = await t.moveTo("wasm");
      a.push(x.toTypedArray().slice());
      if (t !== x) x.delete();
    }
    return a.sort((x, y) => y.length - x.length);
  } finally {
    input.delete();
    out?.forEach((t) => t.delete());
  }
}
import { Matrix4, Euler } from "three";
const N = 17821 * 3,
  L = 729,
  D = 70,
  F = Float64Array,
  clamp = (x, a, b) => Math.max(a, Math.min(x, b));
let ids,
  base,
  original,
  basis,
  points,
  cols,
  previous,
  locked = false;
function gather(v) {
  const r = new Float32Array(L * 3);
  ids.forEach((id, i) => r.set(v.subarray(3 * id, 3 * id + 3), 3 * i));
  return r;
}
function setup(raw) {
  ids = raw.slice(0, L);
  original = base = raw.slice(L, L + N);
  basis = Array.from({ length: 64 }, (_, k) =>
    raw.subarray(L + (1 + k) * N, L + (2 + k) * N),
  );
  points = gather(base);
  cols = basis.map(gather);
}
function matrix(q) {
  const e = new Matrix4().makeRotationFromEuler(
    new Euler(q[3], q[4], q[5], "YXZ"),
  ).elements;
  return [e[0], e[4], e[8], -e[1], -e[5], -e[9], e[2], e[6], e[10]];
}
function dot(m, i, x, y, z) {
  return m[i] * x + m[i + 1] * y + m[i + 2] * z;
}
// Symmetric regularized normal equations, solved by Cholesky.
function solve(A, b) {
  for (let i = 0; i < D; i++) {
    for (let j = 0; j <= i; j++) {
      let t = A[i * D + j];
      for (let k = 0; k < j; k++) t -= A[i * D + k] * A[j * D + k];
      A[i * D + j] = i === j ? Math.sqrt(Math.max(1e-10, t)) : t / A[j * D + j];
    }
    for (let j = 0; j < i; j++) b[i] -= A[i * D + j] * b[j];
    b[i] /= A[i * D + i];
  }
  for (let i = D - 1; i >= 0; i--) {
    for (let j = i + 1; j < D; j++) b[i] -= A[j * D + i] * b[j];
    b[i] /= A[i * D + i];
  }
  return b;
}
function fit(p, v, cal) {
  let sig = Array.from(v, Math.sqrt).sort((a, b) => a - b)[364];
  if (!Number.isFinite(sig) || sig > 14 || !p.every(Number.isFinite)) {
    previous = null;
    return { lost: true };
  }
  let q = new F(D),
    s = 0,
    w = 0,
    u = 0,
    h = 0;
  for (let i = 0; i < L; i++) {
    let a = 1 / (9 + v[i]);
    u += a * p[2 * i];
    h += a * p[2 * i + 1];
    w += a;
  }
  u /= w;
  h /= w;
  let l = 0;
  for (let i = 0; i < L; i++) {
    let a = 1 / (9 + v[i]);
    s += a * ((p[i * 2] - u) ** 2 + (p[i * 2 + 1] - h) ** 2);
    l += a * (points[3 * i] ** 2 + (points[3 * i + 1] - 0.28) ** 2);
  }
  q[0] = u;
  q[1] = h;
  q[2] = Math.log(clamp(Math.sqrt(s / l), 300, 4000));
  if (previous && !cal) q.set(previous);
  const dx = new F(D),
    dy = new F(D);
  for (let iter = 0; iter < (previous && !cal ? 3 : 7); iter++) {
    const R = matrix(q),
      scale = Math.exp(q[2]),
      A = new F(D * D),
      b = new F(D);
    const diff = [3, 4, 5].map((j) => {
      let t = q.slice();
      t[j] += 0.0001;
      return matrix(t).map((a, i) => (a - R[i]) * 10000);
    });
    for (let i = 0; i < L; i++) {
      const k = i * 3;
      let x = points[k],
        y = points[k + 1] - 0.28,
        z = points[k + 2] - 0.07;
      for (let j = 0; j < 64; j++) {
        const c = cols[j],
          a = c[k],
          d = c[k + 1],
          e = c[k + 2],
          f = q[j + 6];
        x += a * f;
        y += d * f;
        z += e * f;
        if (!locked || j >= 24) {
          dx[j + 6] = scale * dot(R, 0, a, d, e);
          dy[j + 6] = scale * dot(R, 3, a, d, e);
        }
      }
      dx[0] = dy[1] = 1;
      dx[2] = scale * dot(R, 0, x, y, z);
      dy[2] = scale * dot(R, 3, x, y, z);
      for (let j = 0; j < 3; j++) {
        dx[j + 3] = scale * dot(diff[j], 0, x, y, z);
        dy[j + 3] = scale * dot(diff[j], 3, x, y, z);
      }
      let ex = p[i * 2] - q[0] - dx[2],
        ey = p[i * 2 + 1] - q[1] - dy[2];
      const weight =
        1 / ((4 + v[i]) * Math.max(1, Math.hypot(ex, ey) / (iter ? 12 : 50)));
      for (let a = 0; a < D; a++) {
        let X = dx[a] * weight,
          Y = dy[a] * weight;
        if (!X && !Y) continue;
        b[a] += X * ex + Y * ey;
        for (let j = 0; j <= a; j++) A[a * D + j] += X * dx[j] + Y * dy[j];
      }
    }
    for (let j = 0; j < D; j++) {
      const prior = j < 6 ? 0 : j < 30 ? 9 : 2;
      A[j * D + j] += prior + (j < 2 ? 0.001 : j < 6 ? 5 : 0.05);
      b[j] -= prior * q[j];
    }
    solve(A, b);
    for (let j = 0; j < D; j++)
      q[j] += j < 2 ? b[j] : clamp(b[j], j < 6 ? -0.45 : -2, j < 6 ? 0.45 : 2);
    q[2] = clamp(q[2], 5.4, 8.6);
    for (let j = 3; j < D; j++)
      q[j] = clamp(q[j], j < 6 ? -1.55 : -3, j < 6 ? 1.55 : 3);
  }
  if (!q.every(Number.isFinite)) return { lost: true };
  if (previous && !cal)
    for (let j = 0; j < D; j++)
      q[j] =
        previous[j] + (q[j] - previous[j]) * (j >= 6 && j < 30 ? 0.04 : 0.64);
  previous = q;
  const mesh = base.slice();
  for (let j = 0; j < 64; j++) {
    const c = basis[j],
      f = q[j + 6];
    if (f) for (let i = 0; i < N; i++) mesh[i] += f * c[i];
  }
  if (cal && !locked) {
    base = original.slice();
    for (let j = 0; j < 24; j++)
      for (let i = 0; i < N; i++) base[i] += basis[j][i] * q[j + 6];
    q.fill(0, 6, 30);
    points = gather(base);
    locked = true;
  }
  return { mesh, q, p, sig, locked, neutral: cal ? base : undefined };
}
self.onmessage = async ({ data }) => {
  try {
    if (data.js) return await init(data);
    if (data.reset) {
      previous = null;
      base = data.base || original;
      locked = !!data.base;
      points = gather(base);
      return;
    }
    const [p, v] = await predict(data.rgba),
      r = fit(p, v, data.cal);
    postMessage({ ...r, seq: data.seq }, r.mesh ? [r.mesh.buffer] : []);
  } catch (e) {
    postMessage({ error: String(e) });
  }
};
