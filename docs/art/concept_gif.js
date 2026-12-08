// Draws animations of a concept .bbmodel into GIFs (not an in-game capture).
// node docs/art/concept_gif.js <name> <out.gif> anim[,anim...]      name = file in models/blockbench
// node docs/art/concept_gif.js <name> --still <out.png> anim t [anim t ...]   frames side by side
const fs = require('fs'), path = require('path'), zlib = require('zlib');
const name = process.argv[2];
const model = JSON.parse(fs.readFileSync(path.resolve(__dirname, '..', '..', 'models', 'blockbench', name + '.bbmodel')));
function readPng(buf) {
  let o = 8; const idat = []; let w, h;
  while (o < buf.length) { const n = buf.readUInt32BE(o), t = buf.toString('latin1', o + 4, o + 8), d = buf.slice(o + 8, o + 8 + n); if (t === 'IHDR') { w = d.readUInt32BE(0); h = d.readUInt32BE(4); } if (t === 'IDAT') idat.push(d); o += n + 12; }
  const raw = zlib.inflateSync(Buffer.concat(idat)); return { w, h, at: (x, y) => y * (w * 4 + 1) + 1 + x * 4, raw };
}
const tex = readPng(Buffer.from(model.textures[0].source.split(',')[1], 'base64'));
const view = Object.assign({ w: 720, h: 600, target: [0, 16, 0], yaw: 25, pitch: 12, dist: 120, focal: 900, sky: [[28, 24, 44], [62, 52, 82]], floor: [40, 34, 52], haze: 0, light: [.5, .85, -.6] }, model.concept && model.concept.view);
const glow = (model.concept && model.concept.glow) || [];
const W = view.w, H = view.h;
const base = Object.assign({}, view);
const mul = (a, b) => { const r = new Array(16); for (let i = 0; i < 4; i++) for (let j = 0; j < 4; j++) r[i * 4 + j] = a[i * 4] * b[j] + a[i * 4 + 1] * b[4 + j] + a[i * 4 + 2] * b[8 + j] + a[i * 4 + 3] * b[12 + j]; return r; };
const T = (x, y, z) => [1, 0, 0, x, 0, 1, 0, y, 0, 0, 1, z, 0, 0, 0, 1];
const S = (x, y, z) => [x, 0, 0, 0, 0, y, 0, 0, 0, 0, z, 0, 0, 0, 0, 1];
const R = (axis, d) => { const a = d * Math.PI / 180, c = Math.cos(a), s = Math.sin(a); return axis === 0 ? [1, 0, 0, 0, 0, c, -s, 0, 0, s, c, 0, 0, 0, 0, 1] : axis === 1 ? [c, 0, s, 0, 0, 1, 0, 0, -s, 0, c, 0, 0, 0, 0, 1] : [c, -s, 0, 0, s, c, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1]; };
const turn = (m, o, r) => { let c = mul(m, T(o[0], o[1], o[2])); for (const a of [2, 1, 0]) if (r[a]) c = mul(c, R(a, r[a])); return mul(c, T(-o[0], -o[1], -o[2])); };
const cubes = new Map(model.elements.map(e => [e.uuid, e]));
const find = n => { const a = model.animations.find(a => a.name === n); if (!a) throw new Error('no animation ' + n); return a; };
function sample(keys, t, fallback) {
  if (!keys || !keys.length) return fallback;
  const v = k => { const p = k.data_points[0]; return [+p.x, +p.y, +p.z]; };
  if (t <= keys[0].time) return v(keys[0]);
  let lo = 0, hi = keys.length - 1;
  if (t >= keys[hi].time) return v(keys[hi]);
  while (hi - lo > 1) { const mid = (lo + hi) >> 1; if (keys[mid].time <= t) lo = mid; else hi = mid; }
  const a = keys[lo], b = keys[hi], f = (t - a.time) / (b.time - a.time), x = v(a), y = v(b); return x.map((n, q) => n + (y[q] - n) * f);
}
function collect(anim, t) {
  if (!anim.tracks) { anim.tracks = {}; for (const id in anim.animators) { const c = anim.tracks[id] = {}; for (const k of anim.animators[id].keyframes) (c[k.channel] || (c[k.channel] = [])).push(k); } }
  const faces = [];
  function cube(e, m) {
    const c = e.rotation.some(n => n) ? turn(m, e.origin, e.rotation) : m;
    const [x1, y1, z1] = e.from, [x2, y2, z2] = e.to;
    const q = {
      north: [[x2, y2, z1], [x1, y2, z1], [x1, y1, z1], [x2, y1, z1]], east: [[x2, y2, z2], [x2, y2, z1], [x2, y1, z1], [x2, y1, z2]],
      south: [[x1, y2, z2], [x2, y2, z2], [x2, y1, z2], [x1, y1, z2]], west: [[x1, y2, z1], [x1, y2, z2], [x1, y1, z2], [x1, y1, z1]],
      up: [[x1, y2, z1], [x2, y2, z1], [x2, y2, z2], [x1, y2, z2]], down: [[x1, y1, z2], [x2, y1, z2], [x2, y1, z1], [x1, y1, z1]] };
    for (const side in q) {
      const [u1, v1, u2, v2] = e.faces[side].uv, uv = [[u1, v1], [u2, v1], [u2, v2], [u1, v2]];
      faces.push({ p: q[side].map(([x, y, z]) => [c[0] * x + c[1] * y + c[2] * z + c[3], c[4] * x + c[5] * y + c[6] * z + c[7], c[8] * x + c[9] * y + c[10] * z + c[11]]), uv });
    }
  }
  function walk(node, m) {
    if (typeof node === 'string') { cube(cubes.get(node), m); return; }
    const tr = anim.tracks[node.uuid] || {};
    const rot = sample(tr.rotation, t, [0, 0, 0]), pos = sample(tr.position, t, [0, 0, 0]), scl = sample(tr.scale, t, [1, 1, 1]);
    if (scl.every(n => Math.abs(n) < .001)) return;
    const r = [node.rotation[0] - rot[0], node.rotation[1] - rot[1], node.rotation[2] + rot[2]], o = node.origin;
    let c = mul(m, T(o[0] + pos[0], o[1] + pos[1], o[2] + pos[2]));
    for (const a of [2, 1, 0]) if (r[a]) c = mul(c, R(a, r[a]));
    c = mul(mul(c, S(scl[0], scl[1], scl[2])), T(-o[0], -o[1], -o[2]));
    for (const k of node.children) walk(k, c);
  }
  for (const n of model.outliner) walk(n, [1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1]);
  return faces;
}
const norm = v => { const l = Math.hypot(...v) || 1; return v.map(n => n / l); };
const cross = (a, b) => [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]];
const dot = (a, b) => a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
let pitch, focal, eye, fwd, right, up;
function camera(clip) {
  Object.assign(view, base, base.clips && base.clips[clip]);
  const yaw = view.yaw * Math.PI / 180, target = view.target, dist = view.dist;
  pitch = view.pitch * Math.PI / 180; focal = view.focal;
  eye = [target[0] + dist * Math.cos(pitch) * Math.sin(yaw), target[1] + dist * Math.sin(pitch), target[2] - dist * Math.cos(pitch) * Math.cos(yaw)];
  fwd = norm(target.map((n, i) => n - eye[i])); right = norm(cross(fwd, [0, 1, 0])); up = cross(right, fwd);
}
const light = norm(view.light);
function render(anim, t) {
  camera(anim.name);
  const rgb = new Uint8Array(W * H * 3), depth = new Float64Array(W * H);
  const horizon = Math.round(H / 2 + focal * Math.tan(pitch));
  for (let y = 0; y < H; y++) {
    const f = Math.min(1, y / Math.max(1, horizon));
    const c = y < horizon ? view.sky[0].map((n, q) => n + (view.sky[1][q] - n) * f) : view.floor;
    for (let x = 0; x < W; x++) rgb.set(c, (y * W + x) * 3);
  }
  const solid = [], clear = [];
  for (const face of collect(anim, t)) {
    const tu = (face.uv[0][0] + face.uv[2][0]) / 2, tv = (face.uv[0][1] + face.uv[2][1]) / 2;
    face.glow = glow.some(([x, y, w, h]) => tu >= x && tu < x + w && tv >= y && tv < y + h);
    face.alpha = tex.raw[tex.at(Math.floor(tu), Math.floor(tv)) + 3] < 250;
    (face.alpha ? clear : solid).push(face);
  }
  for (const face of solid.concat(clear)) {
    const p = face.p, n = norm(cross([p[1][0] - p[0][0], p[1][1] - p[0][1], p[1][2] - p[0][2]], [p[3][0] - p[0][0], p[3][1] - p[0][1], p[3][2] - p[0][2]]));
    const facing = dot(n, light) * dot(n, [eye[0] - p[0][0], eye[1] - p[0][1], eye[2] - p[0][2]]) > 0 ? 1 : .25;
    const lit = face.glow ? 1.08 : .58 + .55 * Math.abs(dot(n, light)) * facing;
    const s = p.map((v, i) => {
      const d = [v[0] - eye[0], v[1] - eye[1], v[2] - eye[2]], z = dot(d, fwd);
      return { x: W / 2 + dot(d, right) / z * focal, y: H / 2 - dot(d, up) / z * focal, w: 1 / z, u: face.uv[i][0] / z, v: face.uv[i][1] / z, z };
    });
    if (s.some(v => v.z < 5)) continue;
    for (const [a, b, c] of [[s[0], s[1], s[2]], [s[0], s[2], s[3]]]) {
      const area = (b.x - a.x) * (c.y - a.y) - (b.y - a.y) * (c.x - a.x); if (Math.abs(area) < 1e-6) continue;
      const x0 = Math.max(0, Math.floor(Math.min(a.x, b.x, c.x))), x1 = Math.min(W - 1, Math.ceil(Math.max(a.x, b.x, c.x)));
      const y0 = Math.max(0, Math.floor(Math.min(a.y, b.y, c.y))), y1 = Math.min(H - 1, Math.ceil(Math.max(a.y, b.y, c.y)));
      for (let y = y0; y <= y1; y++) for (let x = x0; x <= x1; x++) {
        const px = x + .5, py = y + .5;
        const wa = ((b.x - px) * (c.y - py) - (b.y - py) * (c.x - px)) / area, wb = ((c.x - px) * (a.y - py) - (c.y - py) * (a.x - px)) / area, wc = 1 - wa - wb;
        if (wa < -1e-4 || wb < -1e-4 || wc < -1e-4) continue;
        const w = wa * a.w + wb * b.w + wc * c.w, i = y * W + x; if (w <= depth[i]) continue;
        const u = Math.max(0, Math.min(tex.w - 1, Math.floor((wa * a.u + wb * b.u + wc * c.u) / w))), v = Math.max(0, Math.min(tex.h - 1, Math.floor((wa * a.v + wb * b.v + wc * c.v) / w)));
        const k = tex.at(u, v), alpha = tex.raw[k + 3] / 255;
        if (!face.alpha) depth[i] = w;
        const haze = face.glow ? 0 : Math.max(0, Math.min(.6, (1 / w - view.haze) / 1100)) * (view.haze ? 1 : 0);
        for (let q = 0; q < 3; q++) {
          const own = Math.min(255, tex.raw[k + q] * lit * (1 - haze) + view.sky[1][q] * haze);
          rgb[i * 3 + q] = own * alpha + rgb[i * 3 + q] * (1 - alpha);
        }
      }
    }
  }
  return rgb;
}
// ---- one palette for the whole clip, picked from its own colours
function palette(frames) {
  const count = new Map();
  for (const f of frames) for (let i = 0; i < f.length; i += 21) { const k = (f[i] >> 3) << 10 | (f[i + 1] >> 3) << 5 | f[i + 2] >> 3; count.set(k, (count.get(k) || 0) + 1); }
  const boxes = [[...count].map(([k, n]) => [k >> 10, k >> 5 & 31, k & 31, n])];
  while (boxes.length < 256) {
    let best = -1, score = 0, axis = 0;
    boxes.forEach((b, i) => { if (b.length < 2) return; for (let a = 0; a < 3; a++) { let lo = 31, hi = 0, n = 0; for (const c of b) { lo = Math.min(lo, c[a]); hi = Math.max(hi, c[a]); n += c[3]; } const s = (hi - lo) * Math.sqrt(n); if (s > score) { score = s; best = i; axis = a; } } });
    if (best < 0) break;
    const b = boxes[best].sort((x, y) => x[axis] - y[axis]), half = b.reduce((s, c) => s + c[3], 0) / 2;
    let i = 0, n = 0; while (i < b.length - 1 && n < half) n += b[i++][3];
    boxes.splice(best, 1, b.slice(0, i || 1), b.slice(i || 1));
  }
  const pal = boxes.map(b => { const n = b.reduce((s, c) => s + c[3], 0); return [0, 1, 2].map(a => Math.min(255, Math.round(b.reduce((s, c) => s + c[a] * c[3], 0) / n * 8 + 4))); });
  while (pal.length < 256) pal.push([0, 0, 0]);
  return pal;
}
function lzw(px) {
  const out = []; let cur = 0, bits = 0, size = 9, next = 258; const dict = new Map();
  const put = c => { cur |= c << bits; bits += size; while (bits >= 8) { out.push(cur & 255); cur >>>= 8; bits -= 8; } };
  put(256); let prefix = px[0];
  for (let i = 1; i < px.length; i++) {
    const c = px[i], k = prefix * 256 + c, v = dict.get(k);
    if (v !== undefined) { prefix = v; continue; }
    put(prefix);
    if (next < 4096) { dict.set(k, next++); if (next > (1 << size) && size < 12) size++; } else { put(256); dict.clear(); next = 258; size = 9; }
    prefix = c;
  }
  put(prefix); put(257); if (bits > 0) out.push(cur & 255); return out;
}
function gif(file, frames, delay) {
  const pal = palette(frames), near = new Int16Array(32768).fill(-1), parts = [];
  const word = v => [v & 255, v >> 8];
  parts.push(Buffer.from('GIF89a'), Buffer.from([...word(W), ...word(H), 0xf7, 0, 0]), Buffer.from(pal.flat()), Buffer.from([0x21, 0xff, 11]), Buffer.from('NETSCAPE2.0'), Buffer.from([3, 1, 0, 0, 0]));
  for (const f of frames) {
    const px = new Uint8Array(W * H);
    for (let i = 0; i < px.length; i++) {
      const k = (f[i * 3] >> 3) << 10 | (f[i * 3 + 1] >> 3) << 5 | f[i * 3 + 2] >> 3;
      if (near[k] < 0) { let best = 0, bd = 1e9; for (let p = 0; p < 256; p++) { const d = (pal[p][0] - f[i * 3]) ** 2 + (pal[p][1] - f[i * 3 + 1]) ** 2 + (pal[p][2] - f[i * 3 + 2]) ** 2; if (d < bd) { bd = d; best = p; } } near[k] = best; }
      px[i] = near[k];
    }
    parts.push(Buffer.from([0x21, 0xf9, 4, 0, ...word(delay), 0, 0, 0x2c, 0, 0, 0, 0, ...word(W), ...word(H), 0, 8]));
    const data = lzw(px);
    for (let p = 0; p < data.length; p += 255) { const s = data.slice(p, p + 255); parts.push(Buffer.from([s.length, ...s])); }
    parts.push(Buffer.from([0]));
  }
  parts.push(Buffer.from([0x3b])); fs.writeFileSync(file, Buffer.concat(parts));
}
function png(file, rgb, w, h) {
  const crc = buf => { let c = ~0; for (const b of buf) { c ^= b; for (let k = 0; k < 8; k++) c = (c >>> 1) ^ (0xedb88320 & -(c & 1)); } return ~c >>> 0; };
  const chunk = (type, data) => { const len = Buffer.alloc(4), sum = Buffer.alloc(4), body = Buffer.concat([Buffer.from(type), data]); len.writeUInt32BE(data.length); sum.writeUInt32BE(crc(body)); return Buffer.concat([len, body, sum]); };
  const head = Buffer.alloc(13); head.writeUInt32BE(w, 0); head.writeUInt32BE(h, 4); head[8] = 8; head[9] = 2;
  const rows = Buffer.concat(Array.from({ length: h }, (_, y) => Buffer.concat([Buffer.from([0]), Buffer.from(rgb.slice(y * w * 3, (y + 1) * w * 3))])));
  fs.writeFileSync(file, Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', head), chunk('IDAT', zlib.deflateSync(rows)), chunk('IEND', Buffer.alloc(0))]));
}
const args = process.argv.slice(3);
if (args[0] === '--still') {
  const shots = []; for (let i = 2; i + 1 < args.length; i += 2) shots.push(render(find(args[i]), +args[i + 1]));
  const cols = Math.min(3, shots.length), rows = Math.ceil(shots.length / cols), sw = W >> 1, sh = H >> 1, sheet = new Uint8Array(sw * cols * sh * rows * 3);
  shots.forEach((s, n) => { for (let y = 0; y < sh; y++) for (let x = 0; x < sw; x++) for (let q = 0; q < 3; q++) sheet[(((n / cols | 0) * sh + y) * sw * cols + (n % cols) * sw + x) * 3 + q] = s[(y * 2 * W + x * 2) * 3 + q]; });
  png(args[1], sheet, sw * cols, sh * rows);
} else {
  const frames = [];
  for (const clip of args[1].split(',')) {
    const a = find(clip), n = Math.round(a.length * 12.5);
    for (let f = 0; f < n; f++) frames.push(render(a, f / 12.5));
    if (a.loop !== 'loop') for (let k = 0; k < 6; k++) frames.push(frames[frames.length - 1]);
  }
  fs.mkdirSync(path.dirname(args[0]), { recursive: true });
  gif(args[0], frames, 8);
  console.log(path.basename(args[0]), frames.length, (fs.statSync(args[0]).size / 1e6).toFixed(1) + ' MB');
}
