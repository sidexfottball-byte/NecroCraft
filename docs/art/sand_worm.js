// Concept of the penalty-zone sand worm for Blockbench. Not part of the mod.
// node docs/art/sand_worm.js  ->  models/blockbench/sand_worm.bbmodel + docs/art/sand_worm/sand_worm.png
function buildWorm() {
  const N = 14, H = 30, BASE = -90, D = Math.PI / 180;
  let seed = 7; const rnd = () => (seed = (seed * 16807) % 2147483647) / 2147483647;
  let ids = 0; const uid = () => '00000000-0000-4000-8000-' + (++ids).toString(16).padStart(12, '0');
  // texture regions: x, y, w, h
  const T = { hide: [0, 0, 64, 64], ridge: [64, 0, 64, 64], flesh: [0, 64, 32, 32], tooth: [32, 64, 32, 16], stone: [32, 80, 32, 16], sand: [64, 64, 64, 64],
    glow: [16, 112, 12, 16], blue: [28, 112, 12, 16], dust: [40, 112, 12, 16], rock: [52, 112, 12, 16], shirt: [0, 96, 16, 16], pants: [16, 96, 16, 16], skin: [32, 96, 16, 16], hair: [48, 96, 16, 16], dark: [0, 112, 16, 16] };
  const pixels = new Uint8Array(128 * 128 * 4);
  const base = { hide: [150, 112, 70], ridge: [104, 74, 48], flesh: [124, 36, 34], tooth: [228, 214, 176], stone: [128, 128, 132], sand: [208, 172, 110],
    glow: [255, 150, 40], blue: [90, 190, 255], dust: [214, 184, 130], rock: [38, 26, 54], shirt: [42, 62, 104], pants: [34, 34, 44], skin: [214, 165, 128], hair: [30, 24, 22], dark: [34, 8, 10] };
  for (const k in T) {
    const [rx, ry, w, h] = T[k], c = base[k];
    for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
      let m = 1 + (rnd() - .5) * .16;
      if (k === 'hide' || k === 'ridge') {
        m += .09 * Math.sin(x * .41 + 2 * Math.sin(y * .23)) + .07 * Math.sin(y * .57 + x * .11);
        if (y % 16 === 0 || (x + (y >> 4) * 7) % 21 === 0) m -= .22;
      }
      if (k === 'sand') m += .07 * Math.sin(y * .39 + 2.4 * Math.sin(x * .098));
      if (k === 'flesh') m += .18 * Math.sin(x * .8) * Math.sin(y * .25);
      if (k === 'tooth') m -= .22 * y / h;
      if (k === 'stone') m += (y % 8 === 0 || (x + (y >> 3) * 5) % 11 === 0) ? -.35 : (rnd() - .5) * .2;
      const i = ((ry + y) * 128 + rx + x) * 4;
      for (let q = 0; q < 3; q++) pixels[i + q] = Math.max(0, Math.min(255, Math.round(c[q] * m)));
      pixels[i + 3] = k === 'dust' ? 70 : k === 'blue' ? 190 : 255;
    }
  }
  const elements = [];
  function cube(group, name, tex, from, to, rot, origin) {
    const [tx, ty, tw, th] = T[tex], s = [to[0] - from[0], to[1] - from[1], to[2] - from[2]];
    const face = (a, b) => {
      const w = Math.min(tw, Math.max(2, Math.abs(a) / 2)), h = Math.min(th, Math.max(2, Math.abs(b) / 2));
      const u = tx + Math.floor(rnd() * (tw - w + 1)), v = ty + Math.floor(rnd() * (th - h + 1));
      return { uv: [u, v, u + Math.floor(w), v + Math.floor(h)], texture: 0 };
    };
    const e = { name, type: 'cube', uuid: uid(), box_uv: false, from, to, origin: origin || [(from[0] + to[0]) / 2, (from[1] + to[1]) / 2, (from[2] + to[2]) / 2],
      rotation: rot || [0, 0, 0], faces: { north: face(s[0], s[1]), south: face(s[0], s[1]), east: face(s[2], s[1]), west: face(s[2], s[1]), up: face(s[0], s[2]), down: face(s[0], s[2]) } };
    elements.push(e); group.children.push(e.uuid); return e;
  }
  const bone = (name, origin, parent, rotation) => {
    const g = { name, uuid: uid(), origin, rotation: rotation || [0, 0, 0], isOpen: false, children: [] };
    if (parent) parent.children.push(g); return g;
  };
  function ring(g, name, tex, y0, y1, r, thick, n, extra) {
    const half = r * Math.tan(Math.PI / n) + 1;
    for (let k = 0; k < n; k++) {
      const j = extra ? (rnd() - .5) * extra : 0;
      cube(g, name, tex, [-half, y0 + j, -r - j * .3], [half, y1 + j, -r + thick], [0, k * 360 / n, 0], [0, y0, 0]);
    }
  }
  const radius = i => 54 - 10 * Math.pow(i / (N - 1), 2) - (i < 3 ? 3 - i : 0) * 3;
  const outliner = [], worm = bone('worm', [0, BASE, 0]); outliner.push(worm);
  const seg = [], skin = []; let parent = worm;
  for (let i = 0; i < N; i++) {
    const y = BASE + i * H, r = radius(i);
    const s = bone('seg' + i, [0, y, 0], parent), k = bone('skin' + i, [0, y + H / 2, 0], s);
    ring(k, 'plate', 'hide', y - 3, y + H + 3, r - 3, 9, 16);
    ring(k, 'lip', 'ridge', y + H - 7, y + H + 2, r + 2, 7, 16, 3);
    // short horns on the back of every second ring
    if (i % 2 === 0) for (let a = -2; a <= 2; a++) cube(k, 'spine', 'ridge', [-4, y + H - 6, r], [4, y + H + 4, r + 13], [20, a * 24, 0], [0, y + H, 0]);
    seg.push(s); skin.push(k); parent = s;
  }
  // a blunt pointed tail, seen when the whole body leaves the first hole
  [[40, 0, 14], [30, 14, 12], [20, 26, 11], [11, 37, 10], [4, 47, 12]].forEach(([r, down, len]) => {
    if (r > 10) ring(skin[0], 'tail', 'hide', BASE - down - len, BASE - down + 2, r, Math.min(9, r / 2), 12);
    else cube(skin[0], 'tailtip', 'ridge', [-r, BASE - down - len, -r], [r, BASE - down + 4, r]);
  });
  const top = BASE + N * H, R = radius(N - 1);
  const head = bone('head', [0, top, 0], parent);
  ring(head, 'collar', 'ridge', top - 4, top + 8, R + 5, 12, 20, 3);
  ring(head, 'gum', 'flesh', top - 40, top + 4, R - 10, 5, 16);
  cube(head, 'throat', 'dark', [-30, top - 44, -30], [30, top - 40, 30]);
  [[R - 8, 18, top - 2, 16], [R - 14, 14, top - 18, 12], [R - 19, 11, top - 32, 9]].forEach(([r, n, y, len], t) => {
    for (let k = 0; k < n; k++) {
      const a = (k + t * .5) * 360 / n;
      cube(head, 'tooth', 'tooth', [-2.5, y - 2.5, -r], [2.5, y + 2.5, -r + len], [-22, a, 0], [0, y, -r]);
      cube(head, 'tip', 'tooth', [-1.2, y - 1.2, -r + len], [1.2, y + 1.2, -r + len + 6], [-22, a, 0], [0, y, -r]);
    }
  });
  const jaws = [];
  for (let j = 0; j < 4; j++) {
    const turn = bone('jawbase' + j, [0, top, 0], head, [0, j * 90, 0]);
    const jaw = bone('jaw' + j, [0, top + 6, -R], turn);
    const widths = [74, 62, 48, 34, 20, 9];
    for (let l = 0; l < 6; l++) {
      const y = top + 4 + l * 13, z = -R - 2 + Math.pow(l / 5, 1.7) * (R - 6), w = widths[l] / 2;
      const z2 = -R - 2 + Math.pow(Math.min(5, l + 1) / 5, 1.7) * (R - 6);
      cube(jaw, 'petal', 'hide', [-w, y, z - 3], [w, y + 15, Math.max(z, z2) + 5]);
      cube(jaw, 'flesh', 'flesh', [-w + 3, y + 1, Math.max(z, z2) + 5], [w - 3, y + 14, Math.max(z, z2) + 8]);
      cube(jaw, 'keel', 'ridge', [-4, y, z - 8], [4, y + 15, z - 3]);
      const m = l < 4 ? [-w + 6, 0, w - 6] : [0];
      for (const x of m) {
        const zi = Math.max(z, z2) + 8;
        cube(jaw, 'fang', 'tooth', [x - 2.5, y + 5, zi], [x + 2.5, y + 10, zi + 9], [-18, 0, 0], [x, y + 7, zi]);
        cube(jaw, 'fangtip', 'tooth', [x - 1, y + 6, zi + 9], [x + 1, y + 8, zi + 15], [-18, 0, 0], [x, y + 7, zi]);
      }
    }
    jaws.push(jaw);
  }

  // ---- poses: theta[i] = lean of ring i from straight up, positive towards the front (-Z)
  const lerp = (a, b, f) => a + (b - a) * f, clamp = x => Math.max(0, Math.min(1, x));
  const ease = x => { x = clamp(x); return x * x * (3 - 2 * x); };
  const u = i => i / (N - 1);
  const pose = (f, y, z) => ({ th: Array.from({ length: N }, (_, i) => f(u(i), i)), y: y === undefined ? BASE : y, z: z || 0 });
  const mix = (a, b, f) => ({ th: a.th.map((v, i) => lerp(v, b.th[i], f)), y: lerp(a.y, b.y, f), z: lerp(a.z, b.z, f) });
  function mouth(p, ahead) {
    let y = p.y, z = p.z;
    for (let i = 0; i < N; i++) { y += H * Math.cos(p.th[i] * D); z -= H * Math.sin(p.th[i] * D); }
    return { y: y + ahead * Math.cos(p.th[N - 1] * D), z: z - ahead * Math.sin(p.th[N - 1] * D) };
  }
  const stand = pose(v => -10 + 92 * v * v);
  const rear = pose(v => -34 * Math.sin(Math.PI * v) + 66 * v * v * v);
  let strike = null, best = 1e9;
  for (let max = 120; max <= 200; max += 1) for (const ex of [1.1, 1.25, 1.4, 1.6]) {
    const p = pose(v => -8 + (max + 8) * Math.pow(v, ex)), m = mouth(p, 52);
    const score = Math.abs(m.y - 20) * 5 + Math.abs(max - 158) + Math.abs(ex - 1.25) * 20;
    if (score < best) { best = score; strike = p; }
  }
  const lift = pose(v => -12 * Math.sin(Math.PI * v) + 10 * v);
  const bite = mouth(strike, 40), preyZ = Math.round(bite.z);

  // the dive follows one line: the standing shape, over the top and straight down
  const topTheta = stand.th[N - 1];
  const thetaAt = s => {
    if (s < N * H) { const f = Math.max(0, s / H - .5), i = Math.min(N - 2, Math.floor(f)); return lerp(stand.th[i], stand.th[i + 1], Math.min(1, f - i)); }
    return Math.min(180, topTheta + (s - N * H) * .62);
  };
  const along = s0 => {
    let y = BASE, z = 0;
    for (let s = 0; s < s0; s += 5) { const t = thetaAt(s + 2.5) * D, d = Math.min(5, s0 - s); y += d * Math.cos(t); z -= d * Math.sin(t); }
    return { th: Array.from({ length: N }, (_, i) => thetaAt(s0 + (i + .5) * H)), y, z };
  };
  let diveZ = 0;
  for (let s = N * H, y = BASE, z = 0, k = 0; k < 600; k++) {
    if (k === 0) for (let q = 0; q < N * H; q += 5) { y += 5 * Math.cos(thetaAt(q + 2.5) * D); z -= 5 * Math.sin(thetaAt(q + 2.5) * D); }
    y += 5 * Math.cos(thetaAt(s) * D); z -= 5 * Math.sin(thetaAt(s) * D); s += 5;
    if (y < 0) { diveZ = Math.round(z); break; }
  }

  // ---- sand, victim, bursts
  const ground = bone('sand', [0, 0, 0]); outliner.push(ground);
  cube(ground, 'ground', 'sand', [-420, -5, -620], [420, 0, 360]);
  const mound = (cz, r) => {
    for (let k = 0; k < 40; k++) {
      const a = k / 40 * 2 * Math.PI + rnd() * .1, d = r + rnd() * 26, sz = 6 + rnd() * 12;
      const x = Math.cos(a) * d, z = cz + Math.sin(a) * d;
      cube(ground, 'rim', 'sand', [x - sz, -3, z - sz], [x + sz, 2 + rnd() * 9, z + sz], [0, rnd() * 90, 0]);
    }
  };
  mound(0, 60); mound(diveZ, 54);
  function burst(name, cz) {
    const parts = [];
    for (let p = 0; p < 3; p++) {
      const g = bone(name + p, [0, 0, cz], null); outliner.push(g);
      for (let k = 0; k < 34; k++) {
        const a = rnd() * 2 * Math.PI, d = 42 + rnd() * 40 + p * 12, sz = 2 + rnd() * 6;
        const x = Math.cos(a) * d, z = cz + Math.sin(a) * d, y = 6 + rnd() * 46;
        cube(g, 'grain', 'sand', [x - sz, y - sz, z - sz], [x + sz, y + sz, z + sz], [rnd() * 45, rnd() * 90, rnd() * 45]);
      }
      parts.push(g);
    }
    return parts;
  }
  const burstA = burst('burstA', 0), burstB = burst('burstB', diveZ), burstC = burst('burstC', preyZ);
  const victim = bone('victim', [0, 16, preyZ], null); outliner.push(victim);
  const v = (name, tex, a, b) => cube(victim, name, tex, [a[0], a[1], preyZ + a[2]], [b[0], b[1], preyZ + b[2]]);
  v('legL', 'pants', [-4, 0, -2], [-.2, 12, 2]); v('legR', 'pants', [.2, 0, -2], [4, 12, 2]);
  v('body', 'shirt', [-4, 12, -2], [4, 24, 2]); v('armL', 'shirt', [-8, 12, -2], [-4.2, 24, 2]); v('armR', 'shirt', [4.2, 12, -2], [8, 24, 2]);
  v('head', 'skin', [-4, 24, -4], [4, 32, 4]); v('hair', 'hair', [-4.3, 29, -4.3], [4.3, 32.6, 4.3]);

  // ---- effects: glowing seams and throat, sand breath, dust, shock rings, the trail under the sand, the way home
  const grain = (g, tex, x, y, z, s) => cube(g, 'fx', tex, [x - s, y - s, z - s], [x + s, y + s, z + s], [rnd() * 45, rnd() * 90, rnd() * 45]);
  const rage = seg.map((_, i) => { const g = bone('rage' + i, [0, BASE + i * H + H / 2, 0], skin[i]); ring(g, 'seam', 'glow', BASE + i * H + 6, BASE + i * H + 11, radius(i) - 5, 4, 16); return g; });
  const ember = bone('ember', [0, top - 20, 0], head);
  for (let k = 0; k < 26; k++) { const a = rnd() * 6.283, d = rnd() * 22; grain(ember, 'glow', Math.cos(a) * d, top - 34 + rnd() * 30, Math.sin(a) * d, 3 + rnd() * 5); }
  const spit = bone('spit', [0, top + 20, 0], head);
  for (let k = 0; k < 170; k++) { const f = rnd(), a = rnd() * 6.283, d = rnd() * (12 + f * 90); grain(spit, k % 3 ? 'sand' : 'dust', Math.cos(a) * d, top + 20 + f * 330, Math.sin(a) * d, k % 3 ? 2 + rnd() * 4 : 8 + f * 14); }
  const loose = (g) => { outliner.push(g); return g; };
  const cloud = (name, cz) => [0, 1, 2].map(p => {
    const g = loose(bone(name + p, [0, 0, cz], null));
    for (let k = 0; k < 11; k++) { const a = rnd() * 6.283, d = 50 + rnd() * 55; grain(g, 'dust', Math.cos(a) * d, 12 + rnd() * 40 + p * 14, cz + Math.sin(a) * d, 12 + rnd() * 18); }
    return g;
  });
  const shock = (name, cz) => { const g = loose(bone(name, [0, 0, cz], null)); for (let k = 0; k < 44; k++) { const a = k / 44 * 6.283; grain(g, k % 2 ? 'sand' : 'dust', Math.cos(a) * 62, 5, cz + Math.sin(a) * 62, 5 + rnd() * 5); } return g; };
  const cloudA = cloud('cloudA', 0), cloudS = cloud('cloudS', preyZ), ringA = shock('ringA', 0), ringS = shock('ringS', preyZ);
  const trail = loose(bone('trail', [0, 0, 0], null));
  for (let k = 0; k < 60; k++) { const a = rnd() * 6.283, d = rnd() * 46; grain(trail, 'sand', Math.cos(a) * d, Math.max(0, 20 - d * .4) * rnd(), Math.sin(a) * d * 1.5, 5 + rnd() * 9); }
  for (let k = 0; k < 3; k++) cube(trail, 'fin', 'ridge', [-5, 4, k * 30 - 34], [5, 44 - k * 9, k * 30 - 18], [24, 0, 0], [0, 8, k * 30 - 26]);
  const portalAt = [150, preyZ + 60];
  const portal = loose(bone('portal', [portalAt[0], 0, portalAt[1]], null));
  for (let j = 0; j < 6; j++) for (let k = 0; k < 5; k++) {
    const edge = j === 0 || j === 5 || k === 0 || k === 4, z = portalAt[1] + (k - 2.5) * 16, x = portalAt[0];
    cube(portal, edge ? 'frame' : 'gateway', edge ? 'rock' : 'blue', [x - (edge ? 8 : 1), j * 16, z], [x + (edge ? 8 : 1), j * 16 + 16, z + 16]);
  }

  // ---- the great breath: wind into the mouth and the player's wall of blocks
  const low = pose(v => v < .65 ? lerp(-8, 104, v / .65) : lerp(104, 90, (v - .65) / .35));
  low.z = 175;
  const maw = mouth(low, 20), farZ = maw.z - 250, wallZ = farZ + 46;
  const wind = [0, 1, 2, 3].map(q => {
    const g = loose(bone('wind' + q, [0, maw.y, maw.z], null));
    for (let k = 0; k < 34; k++) {
      const f = rnd(), a = rnd() * 6.283, d = 14 + f * 95, len = 12 + rnd() * 30;
      const x = Math.cos(a) * d, y = Math.max(4, maw.y + Math.sin(a) * d * .7), z = maw.z - 20 - f * 290;
      cube(g, 'streak', k % 4 ? 'dust' : 'sand', [x - 2.4, y - 2.4, z - (k % 4 ? len * 1.5 : 5) / 2], [x + 2.4, y + 2.4, z + (k % 4 ? len * 1.5 : 5) / 2]);
    }
    return g;
  });
  const wall = [];
  for (let row = 2; row >= 0; row--) for (let col = -1; col <= 1; col++) {
    const x = col * 16, y = row * 16 + 8, g = loose(bone('block' + wall.length, [x, y, wallZ], null));
    cube(g, 'cobble', 'stone', [x - 8, y - 8, wallZ - 8], [x + 8, y + 8, wallZ + 8]);
    wall.push({ g, x, y });
  }

  // ---- animations, written down every 0.1 s
  function animate(name, length, loop, frame) {
    const animators = {};
    const key = (g, channel, time, x, y, z) => {
      const a = animators[g.uuid] || (animators[g.uuid] = { name: g.name, type: 'bone', keyframes: [] });
      const r = n => Math.round(n * 1000) / 1000;
      a.keyframes.push({ channel, data_points: [{ x: r(x), y: r(y), z: r(z) }], uuid: uid(), time: r(time), interpolation: 'linear', color: -1 });
    };
    for (let n = 0; n <= Math.round(length * 10); n++) {
      const t = n / 10, f = frame(t);
      key(worm, 'position', t, 0, f.p.y - BASE, f.p.z);
      for (let i = 0; i < N; i++) {
        key(seg[i], 'rotation', t, f.p.th[i] - (i ? f.p.th[i - 1] : 0), 0, f.sway ? f.sway(i) : 0);
        const b = f.bulge === undefined ? 1 : 1 + .26 * Math.exp(-Math.pow(i - f.bulge, 2) / 1.6);
        key(skin[i], 'scale', t, b, 1, b);
      }
      jaws.forEach((j, q) => key(j, 'rotation', t, f.jaw + (f.twitch || 0) * Math.sin(t * 22 + q * 2), 0, 0));
      [[burstA, f.a], [burstB, f.b], [burstC, f.c]].forEach(([parts, age]) => parts.forEach((g, q) => {
        const x = age === undefined || age === null ? -1 : age - q * .12;
        const on = x >= 0 && x < 1.5;
        const s = on ? .5 + x * 1.1 : 0, rise = on ? 150 * x - 120 * x * x : -40;
        key(g, 'scale', t, s, on ? Math.max(.1, 1.3 - x * .6) : 0, s);
        key(g, 'position', t, 0, rise, 0);
      }));
      const prey = f.prey || { y: 0, z: 0, rx: 0, s: 1 };
      const x = f.fx || {};
      rage.forEach((g, i) => { const s = 1 + (x.rage || 0) * (.07 + .035 * Math.sin(t * 9 - i * .8)); key(g, 'scale', t, s, 1, s); });
      const em = (x.ember || 0) * (1 + .12 * Math.sin(t * 17)); key(ember, 'scale', t, em, em, em);
      key(spit, 'scale', t, x.spit || 0, x.spit || 0, x.spit || 0); key(spit, 'position', t, 0, (t * 90) % 24, 0); key(spit, 'rotation', t, 0, (t * 140) % 360, 0);
      [[cloudA, x.cloudA], [cloudS, x.cloudS]].forEach(([parts, age]) => parts.forEach((g, q) => {
        const a = age === undefined || age === null ? -1 : age - q * .18, on = a >= 0 && a < 2.4;
        const s = on ? Math.min(1, a * 3) * (.55 + a * .55) * (a > 1.8 ? (2.4 - a) / .6 : 1) : 0;
        key(g, 'scale', t, s, s, s); key(g, 'position', t, 0, on ? a * 34 : 0, 0);
      }));
      [[ringA, x.ringA], [ringS, x.ringS]].forEach(([g, a]) => {
        const on = a !== undefined && a !== null && a >= 0 && a < 1;
        key(g, 'scale', t, on ? .3 + a * 3.4 : 0, on ? Math.max(.15, 1.6 - a * 1.5) : 0, on ? .3 + a * 3.4 : 0);
      });
      const tr = x.trail; key(trail, 'position', t, 0, tr ? 2 * Math.sin(t * 31) : 0, tr ? tr.z : 0); key(trail, 'scale', t, tr ? 1 : 0, tr ? 1 : 0, tr ? 1 : 0);
      const po = x.portal || 0; key(portal, 'scale', t, po, po, po);
      wind.forEach((g, q) => {
        const on = x.wind > 0, c = on ? ((t * 1.7 + q / 4) % 1) : 0, s = on ? x.wind * (1.15 - c * .65) : 0;
        key(g, 'scale', t, s, s, on ? x.wind : 0); key(g, 'position', t, 0, 0, c * 70); key(g, 'rotation', t, 0, 0, t * 120 + q * 90);
      });
      wall.forEach((b, n) => {
        const at = 3.0 + n * .27, f = x.wall === undefined ? 0 : ease((x.wall - at) / .7), s = x.wall === undefined ? 0 : x.wall < at + .7 ? 1 : 0;
        const shiver = x.wall !== undefined && x.wall > 2 && x.wall < at ? Math.sin(t * 40 + n) * 1.2 : 0;
        key(b.g, 'scale', t, s, s, s); key(b.g, 'position', t, shiver - b.x * f, (maw.y - b.y) * f + 50 * Math.sin(Math.PI * f), (maw.z - wallZ) * f * f);
        key(b.g, 'rotation', t, f * 400, f * 260, 0);
      });
      key(victim, 'position', t, prey.x || 0, prey.y, prey.z);
      key(victim, 'rotation', t, prey.rx, 0, prey.rz || 0);
      key(victim, 'scale', t, prey.s, prey.s, prey.s);
    }
    return { uuid: uid(), name, loop: loop ? 'loop' : 'hold', override: false, length, snapping: 20, animators };
  }
  const wave = (p, t, amp) => ({ th: p.th.map((a, i) => a + amp * u(i) * Math.sin(t * Math.PI / 2 - i * .38)), y: p.y, z: p.z });
  const sideways = (t, amp) => i => amp * Math.sin(t * Math.PI / 2 - i * .5);
  const under = pose(() => 0, BASE - N * H - 100);
  const animations = [
    animate('idle', 4, true, t => ({ p: wave(stand, t, 9), jaw: 20 + 8 * Math.sin(t * Math.PI), sway: sideways(t, 2.2) })),
    animate('emerge', 5, false, t => {
      // the ground trembles, then the whole body bursts out
      const up = ease((t - .9) / 1.3), over = ease((t - 2.1) / 1.4);
      const straight = pose(() => 0, lerp(under.y, BASE, up));
      const p = mix(straight, wave(stand, t - 5, 9), over);
      return { p, jaw: t < 1.7 ? 0 : t < 3.8 ? 78 * ease((t - 1.7) / .4) : lerp(78, 20, ease((t - 3.8) / 1.2)), twitch: t > 2.2 && t < 3.8 ? 4 : 0,
        sway: sideways(t - 5, 2.2 * over), a: t < .9 ? (t % .45) * .35 : t - .9, fx: { cloudA: t >= .9 ? t - .9 : null, ringA: t >= .9 ? (t - .9) / .9 : null, ember: t > 1.8 && t < 3.8 ? 1 : 0, rage: t > 1.8 && t < 3.8 ? 1 : 0 } };
    }),
    animate('grab', 7, false, t => {
      let p, jaw, prey = { y: 0, z: 0, rx: 0, s: 1 }, bulge;
      if (t < 1.4) { p = mix(stand, rear, ease(t / 1.3)); jaw = lerp(20, 82, ease(t / 1.2)); }
      else if (t < 2.0) { const f = clamp((t - 1.4) / .6); p = mix(rear, strike, f * f); jaw = 82; }
      else if (t < 2.7) { p = strike; jaw = lerp(82, -4, ease((t - 2.0) / .18)); }
      else if (t < 3.9) { p = mix(strike, lift, ease((t - 2.7) / 1.2)); jaw = lerp(-4, 22, ease((t - 2.7) / .3)); }
      else if (t < 5.6) { p = lift; jaw = t < 4.3 ? lerp(22, 62, ease((t - 3.9) / .3)) : lerp(62, 0, ease((t - 4.5) / .4)); }
      else { p = mix(lift, stand, ease((t - 5.6) / 1.4)); jaw = lerp(0, 20, ease((t - 5.6) / 1.4)); }
      if (t >= 2.1) {
        // held crosswise in the mouth, legs hanging out, then down the throat
        const depth = lerp(t < 2.7 ? 40 : lerp(40, 98, ease((t - 2.7) / .3)), -50, ease((t - 3.9) / .9)), m = mouth(p, depth);
        prey = { y: m.y - 16, z: m.z - preyZ, rx: lerp(0, p.th[N - 1] - 90, ease((t - 2.1) / .3)), rz: t < 3.9 ? 28 * Math.sin(t * 13) : 0, s: t > 4.7 ? 0 : 1 };
      }
      if (t >= 4.6 && t < 6.6) bulge = 13 - (t - 4.6) * 7.5;
      return { p, jaw, prey, bulge, c: t >= 2.0 ? t - 2.0 : null, fx: { cloudS: t >= 2.0 ? t - 2.0 : null, ringS: t >= 2.0 ? (t - 2.0) / .8 : null }, sway: sideways(t, t < 1 ? 2.2 * (1 - t) : 0) };
    }),
    animate('dive', 6, false, t => {
      const start = 0, total = N * H + (topTheta < 180 ? (180 - topTheta) / .62 : 0) + N * H + 140;
      const f = clamp((t - .8) / 4.6), s = start + total * (f * f * .55 + f * .45);
      const p = t < .8 ? mix(stand, mix(stand, rear, .5), Math.sin(Math.PI * t / .8)) : along(s);
      return { p, jaw: t < .8 ? lerp(20, 60, t / .8) : lerp(60, 0, ease((t - .8) / .8)), b: t > 1.7 ? (t < 4.2 ? .15 + ((t - 1.7) % 1) * .9 : t - 4.2) : null,
        a: t > 2.4 && t < 3.9 ? t - 2.4 : null, prey: { y: 0, z: 0, rx: 0, s: 0 } };
    })
  ];
  // ---- the newer moves
  const seq = (t, ...keys) => { if (t <= keys[0][0]) return keys[0][1]; for (let i = 1; i < keys.length; i++) if (t <= keys[i][0]) return lerp(keys[i - 1][1], keys[i][1], ease((t - keys[i - 1][0]) / (keys[i][0] - keys[i - 1][0]))); return keys[keys.length - 1][1]; };
  const tall = pose(v => -14 * Math.sin(Math.PI * v) - 4 * v);
  const aim = pose(v => -18 * Math.sin(Math.PI * v) + 104 * v * v * v);
  const flat = pose((v, i) => i < 2 ? 14 + i * 22 : i < 5 ? 58 + (i - 2) * 13 : 92);
  const after = (t, at) => t >= at ? t - at : null;
  const shake = (p, t, amp) => ({ th: p.th.map((a, i) => a + amp * Math.sin(t * 38 + i * 1.7)), y: p.y, z: p.z });
  animations.push(
    animate('roar', 4.5, false, t => {
      let p = mix(stand, tall, ease(t / 1.1));
      if (t > 1.2 && t < 3.3) p = shake(p, t, 2.2);
      if (t > 3.3) p = mix(tall, stand, ease((t - 3.3) / 1.2));
      return { p, jaw: seq(t, [0, 20], [.9, 8], [1.35, 96], [3.2, 96], [4.5, 20]), twitch: t > 1.3 && t < 3.2 ? 6 : 0,
        fx: { rage: seq(t, [0, 0], [1.2, 1], [3.2, 1], [4.5, 0]), ember: seq(t, [.6, 0], [1.4, 1], [3.2, 1], [3.8, 0]), ringA: after(t, 1.35) === null ? null : ((t - 1.35) % .7) / .7 * (t < 3.2 ? 1 : 9), cloudA: after(t, 1.4) } };
    }),
    animate('spit', 5, false, t => {
      let p = mix(stand, rear, ease(t / 1.2));
      if (t > 1.5) p = mix(rear, aim, ease((t - 1.5) / .35));
      if (t > 1.8 && t < 3.6) p = shake(mix(aim, aim, 0), t, 1);
      if (t > 3.8) p = mix(aim, stand, ease((t - 3.8) / 1.2));
      const flow = seq(t, [1.75, 0], [2.15, 1], [3.5, 1], [3.8, 0]);
      const blown = ease((t - 2.2) / 1.4);
      return { p, jaw: seq(t, [0, 20], [1.4, 4], [1.8, 74], [3.6, 74], [5, 20]), prey: { y: 14 * Math.sin(Math.PI * blown), z: -90 * blown, rx: -80 * ease((t - 2.2) / .5), s: 1 },
        fx: { rage: seq(t, [0, 0], [1.4, .8], [3.6, .8], [5, 0]), ember: seq(t, [.3, 0], [1.5, 1.15], [1.9, .6], [3.8, 0]), spit: flow, cloudS: after(t, 2.1) } };
    }),
    animate('slam', 5, false, t => {
      let p = mix(stand, rear, ease(t / 1.2));
      if (t > 1.4) { const f = clamp((t - 1.4) / .5); p = mix(rear, flat, f * f); }
      if (t > 3.1) p = mix(flat, stand, ease((t - 3.1) / 1.8));
      const hop = clamp((t - 1.9) / .9);
      return { p, jaw: seq(t, [0, 20], [1.2, 70], [1.9, 30], [3.1, 10], [5, 20]), prey: { x: 130 * ease(hop), y: 70 * Math.sin(Math.PI * hop), z: 0, rx: 360 * hop, s: 1 },
        c: after(t, 1.9), fx: { rage: seq(t, [0, 0], [1.2, 1], [2.4, 0]), ringS: t >= 1.9 ? (t - 1.9) / .8 : null, cloudS: after(t, 1.9), cloudA: after(t, 2.0) } };
    }),
    animate('stalk', 7, false, t => {
      // the hump runs at the player, vanishes, and the worm comes up under their feet
      const hunting = t < 2.9, run = ease(t / 2.4);
      const rise = ease((t - 3.2) / .45), fall = ease((t - 5.2) / 1.8);
      const p = pose(v => 0, t < 3.2 ? under.y : lerp(lerp(under.y, BASE, rise), under.y, fall), preyZ);
      const air = clamp((t - 3.35) / 2.1);
      const caught = t >= 4.7;
      return { p, jaw: seq(t, [3.2, 80], [4.6, 80], [4.8, -4]),
        prey: { y: t < 3.35 ? 0 : 560 * air * (1 - air) + lerp(0, 330, air), z: 0, rx: 540 * air, s: caught ? 0 : 1 },
        c: after(t, 3.2), fx: { trail: hunting ? { z: lerp(0, preyZ, run) } : null, cloudS: after(t, 3.2), ringS: t >= 3.2 ? (t - 3.2) / .8 : null, rage: t > 3.2 && !caught ? 1 : 0 } };
    }),
    animate('death', 8, false, t => {
      let p = mix(stand, tall, ease(t / .6));
      if (t > .6 && t < 2.6) p = { th: tall.th.map((a, i) => a + 26 * Math.sin(t * 9 - i * .45) * u(i)), y: BASE, z: 0 };
      if (t >= 2.6) { const f = clamp((t - 2.6) / .8); p = mix(tall, flat, f * f); }
      if (t > 4) p = { th: flat.th.slice(), y: BASE - 16 * ease((t - 4) / 3), z: 0 };
      const walk = ease((t - 6) / 1.6);
      return { p, jaw: seq(t, [0, 20], [.6, 90], [2.4, 70], [3.4, 40], [5, 55]), twitch: t < 2.6 ? 9 : t < 4.5 ? 2 : 0, sway: i => t < 2.6 ? 7 * Math.sin(t * 8 - i * .6) : 0,
        prey: { x: portalAt[0] * walk, y: 0, z: (portalAt[1] - preyZ) * walk, rx: 0, s: t > 7.6 ? 0 : 1 },
        fx: { rage: seq(t, [0, .4], [2.4, 1.2], [3.4, .5], [4.6, 0]), ember: seq(t, [0, .8], [3, .8], [5, 0]), cloudS: after(t, 3.4), ringS: t >= 3.4 ? t - 3.4 : null, cloudA: after(t, 3.5), portal: seq(t, [4.4, 0], [5.4, 1.1], [5.7, 1]) } };
    })
  );
  animations.push(animate('inhale', 8, false, t => {
    // the mouth opens low over the sand and draws everything in; the wall holds for a while
    let p = mix(stand, low, ease(t / 1.4));
    if (t > 1.6 && t < 6) p = shake(p, t, .8);
    if (t > 6.4) p = mix(low, stand, ease((t - 6.4) / 1.6));
    const pulled = clamp((t - 5.0) / 1.0), q = pulled * pulled;
    const home = farZ - preyZ;
    return { p, jaw: seq(t, [0, 20], [1.4, 92], [6.0, 92], [6.3, -4], [8, 20]), twitch: t > 1.6 && t < 6 ? 3 : 0,
      prey: { x: t > 3.4 && t < 5 ? Math.sin(t * 24) * 1.5 : 0, y: (maw.y - 16) * pulled + 30 * Math.sin(Math.PI * pulled), z: home + (maw.z - farZ) * q, rx: -600 * q, s: t > 6.0 ? 0 : 1 },
      bulge: t >= 6.4 ? 13 - (t - 6.4) * 8 : undefined,
      fx: { wind: seq(t, [1.3, 0], [2, 1], [5.9, 1], [6.2, 0]), wall: t, ember: seq(t, [.8, 0], [2, 1], [6, 1], [6.4, 0]), rage: seq(t, [.5, 0], [2, .9], [6, .9], [7, 0]) } };
  }));
  return { model: { concept: { glow: [T.glow, T.blue], view: { target: [0, 172, -150], yaw: 68, pitch: 9, dist: 1180, focal: 1170, sky: [[92, 108, 150], [232, 198, 160]], floor: [200, 165, 108], haze: 1100, light: [.7, .85, -.35], clips: { inhale: { target: [0, 80, -190], dist: 820, yaw: 50, pitch: 13 } } } }, meta: { format_version: '4.10', model_format: 'free', box_uv: false }, name: 'sand_worm', resolution: { width: 128, height: 128 },
    elements, outliner, textures: [{ name: 'sand_worm.png', id: '0', uuid: uid(), width: 128, height: 128, uv_width: 128, uv_height: 128, source: null }], animations },
    pixels, info: { preyZ, diveZ, bite, cubes: elements.length } };
}
if (typeof module !== 'undefined') {
  const fs = require('fs'), path = require('path'), zlib = require('zlib');
  const root = path.resolve(__dirname, '..', '..'), out = path.join(__dirname, 'sand_worm');
  fs.mkdirSync(out, { recursive: true });
  const { model, pixels, info } = buildWorm();
  const crc = buf => { let c = ~0; for (const b of buf) { c ^= b; for (let k = 0; k < 8; k++) c = (c >>> 1) ^ (0xedb88320 & -(c & 1)); } return ~c >>> 0; };
  const chunk = (type, data) => { const len = Buffer.alloc(4), sum = Buffer.alloc(4), body = Buffer.concat([Buffer.from(type), data]); len.writeUInt32BE(data.length); sum.writeUInt32BE(crc(body)); return Buffer.concat([len, body, sum]); };
  const head = Buffer.alloc(13); head.writeUInt32BE(128, 0); head.writeUInt32BE(128, 4); head[8] = 8; head[9] = 6;
  const rows = Buffer.concat(Array.from({ length: 128 }, (_, y) => Buffer.concat([Buffer.from([0]), Buffer.from(pixels.slice(y * 512, y * 512 + 512))])));
  const png = Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', head), chunk('IDAT', zlib.deflateSync(rows)), chunk('IEND', Buffer.alloc(0))]);
  fs.writeFileSync(path.join(out, 'sand_worm.png'), png);
  model.textures[0].source = 'data:image/png;base64,' + png.toString('base64');
  fs.writeFileSync(path.join(root, 'models', 'blockbench', 'sand_worm.bbmodel'), JSON.stringify(model));
  module.exports = { buildWorm, pixels };
  console.log(JSON.stringify(info));
}
