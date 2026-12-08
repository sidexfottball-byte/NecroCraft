// Concept swords and armour sets for Blockbench. Not part of the mod.
// node docs/art/gear_concepts.js  ->  models/blockbench/concept_*.bbmodel
const fs = require('fs'), path = require('path'), zlib = require('zlib');
const lerp = (a, b, f) => a + (b - a) * f, clamp = x => Math.max(0, Math.min(1, x));
const ease = x => { x = clamp(x); return x * x * (3 - 2 * x); };
const seq = (t, ...k) => { if (t <= k[0][0]) return k[0][1]; for (let i = 1; i < k.length; i++) if (t <= k[i][0]) return lerp(k[i - 1][1], k[i][1], ease((t - k[i - 1][0]) / (k[i][0] - k[i - 1][0]))); return k[k.length - 1][1]; };

// name: [r, g, b, alpha, glows]
const COLORS = {
  ivory: [226, 212, 176], ivoryEdge: [168, 146, 108], sandPlate: [158, 116, 72], sandDark: [96, 68, 44], sand: [206, 170, 110], amber: [255, 164, 40, 255, 1],
  black: [48, 40, 66], blackEdge: [96, 82, 134], violet: [172, 92, 255, 255, 1], violetSoft: [140, 70, 240, 110, 1],
  ice: [150, 214, 246, 220, 1], iceDeep: [66, 128, 208], frost: [232, 250, 255, 255, 1], mist: [190, 232, 255, 70, 1],
  steel: [122, 130, 150], leather: [74, 46, 34], gold: [214, 168, 62], dust: [214, 184, 130, 80], skin: [214, 165, 128], shirt: [52, 62, 84], hair: [30, 24, 22],
  stage: [52, 46, 66], white: [245, 245, 255, 255, 1], shade: [20, 14, 34, 215]
};
const NAMES = Object.keys(COLORS);

function png(pixels, size) {
  const crc = buf => { let c = ~0; for (const b of buf) { c ^= b; for (let k = 0; k < 8; k++) c = (c >>> 1) ^ (0xedb88320 & -(c & 1)); } return ~c >>> 0; };
  const chunk = (type, data) => { const len = Buffer.alloc(4), sum = Buffer.alloc(4), body = Buffer.concat([Buffer.from(type), data]); len.writeUInt32BE(data.length); sum.writeUInt32BE(crc(body)); return Buffer.concat([len, body, sum]); };
  const head = Buffer.alloc(13); head.writeUInt32BE(size, 0); head.writeUInt32BE(size, 4); head[8] = 8; head[9] = 6;
  const rows = Buffer.concat(Array.from({ length: size }, (_, y) => Buffer.concat([Buffer.from([0]), Buffer.from(pixels.slice(y * size * 4, (y + 1) * size * 4))])));
  return Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', head), chunk('IDAT', zlib.deflateSync(rows)), chunk('IEND', Buffer.alloc(0))]);
}

function project(name, view) {
  let seed = 11; const rnd = () => (seed = (seed * 16807) % 2147483647) / 2147483647;
  let ids = 0; const uid = () => '00000000-0000-4000-8000-' + (++ids).toString(16).padStart(12, '0');
  const SIZE = 128, CELL = 16, pixels = new Uint8Array(SIZE * SIZE * 4), cells = {};
  NAMES.forEach((n, i) => {
    const x0 = (i % 8) * CELL, y0 = Math.floor(i / 8) * CELL, c = COLORS[n];
    cells[n] = [x0, y0, CELL, CELL];
    for (let y = 0; y < CELL; y++) for (let x = 0; x < CELL; x++) {
      const m = c[4] ? 1 + (rnd() - .5) * .08 : 1 + (rnd() - .5) * .2;
      const k = ((y0 + y) * SIZE + x0 + x) * 4;
      for (let q = 0; q < 3; q++) pixels[k + q] = Math.min(255, Math.round(c[q] * m));
      pixels[k + 3] = c[3] === undefined ? 255 : c[3];
    }
  });
  const elements = [], outliner = [], bones = [], animations = [];
  const bone = (n, origin, parent) => { const g = { name: n, uuid: uid(), origin, rotation: [0, 0, 0], isOpen: false, children: [] }; (parent ? parent.children : outliner).push(g); bones.push(g); return g; };
  function cube(g, color, from, to, rot, origin) {
    const [x, y] = cells[color];
    const face = (a, b) => { const w = Math.max(1, Math.min(CELL, Math.round(Math.abs(a)))), h = Math.max(1, Math.min(CELL, Math.round(Math.abs(b)))); const u = x + Math.floor(rnd() * (CELL - w + 1)), v = y + Math.floor(rnd() * (CELL - h + 1)); return { uv: [u, v, u + w, v + h], texture: 0 }; };
    const s = [to[0] - from[0], to[1] - from[1], to[2] - from[2]];
    const e = { name: color, type: 'cube', uuid: uid(), box_uv: false, from, to, origin: origin || [(from[0] + to[0]) / 2, (from[1] + to[1]) / 2, (from[2] + to[2]) / 2], rotation: rot || [0, 0, 0],
      faces: { north: face(s[0], s[1]), south: face(s[0], s[1]), east: face(s[2], s[1]), west: face(s[2], s[1]), up: face(s[0], s[2]), down: face(s[0], s[2]) } };
    elements.push(e); g.children.push(e.uuid); return e;
  }
  // a box given by its middle and size
  const box = (g, color, x, y, z, w, h, d, rot, origin) => cube(g, color, [x - w / 2, y - h / 2, z - d / 2], [x + w / 2, y + h / 2, z + d / 2], rot, origin);
  // frame(t) returns { boneName: {r:[..], p:[..], s:number|[..]} }; a bone that is "hidden" shows only when it is named
  function animate(n, length, loop, frame, hidden) {
    const animators = {};
    const r3 = v => Math.round(v * 1000) / 1000;
    for (let i = 0; i <= Math.round(length * 20); i += 1) {
      const t = i / 20, f = frame(t);
      for (const g of bones) {
        const v = f[g.name] || {};
        const s = v.s === undefined ? (hidden.some(h => g.name.startsWith(h)) && !f[g.name] ? 0 : 1) : v.s;
        const a = animators[g.uuid] || (animators[g.uuid] = { name: g.name, type: 'bone', keyframes: [] });
        for (const [channel, val] of [['rotation', v.r || [0, 0, 0]], ['position', v.p || [0, 0, 0]], ['scale', Array.isArray(s) ? s : [s, s, s]]])
          a.keyframes.push({ channel, data_points: [{ x: r3(val[0]), y: r3(val[1]), z: r3(val[2]) }], uuid: uid(), time: r3(t), interpolation: 'linear', color: -1 });
      }
    }
    animations.push({ uuid: uid(), name: n, loop: loop ? 'loop' : 'hold', override: false, length, snapping: 20, animators });
  }
  function save() {
    const image = png(pixels, SIZE);
    const model = { meta: { format_version: '4.10', model_format: 'free', box_uv: false }, name, concept: { view, glow: NAMES.filter(n => COLORS[n][4]).map(n => cells[n]) },
      resolution: { width: SIZE, height: SIZE }, elements, outliner, textures: [{ name: name + '.png', id: '0', uuid: uid(), width: SIZE, height: SIZE, uv_width: SIZE, uv_height: SIZE, source: 'data:image/png;base64,' + image.toString('base64') }], animations };
    fs.writeFileSync(path.resolve(__dirname, '..', '..', 'models', 'blockbench', name + '.bbmodel'), JSON.stringify(model));
    console.log(name, elements.length, 'cubes');
  }
  return { bone, cube, box, animate, save, rnd };
}

const SWORD_VIEW = { w: 600, h: 600, target: [0, 24, -8], yaw: 32, pitch: 16, dist: 160, focal: 880, clips: { show: { target: [0, 29, 0], dist: 84, pitch: 8 } } };
function stage(p) { const g = p.bone('stage', [0, 0, 0]); for (let x = -4; x < 4; x++) for (let z = -6; z < 3; z++) p.box(g, 'stage', x * 12 + 6, -1.6 - ((x + z) & 1) * .4, z * 12 + 6, 11.6, 2, 11.6); }
// the held sword floats and slowly turns
const hover = t => ({ p: [0, 2 * Math.sin(t * Math.PI), 0], r: [0, t * 90, 0] });

// ---------------------------------------------------------------- 1. the worm's fang
function wormFang() {
  const p = project('concept_sword_worm_fang', SWORD_VIEW); stage(p);
  const sword = p.bone('sword', [0, 22, 0]);
  // a curved tooth: ridged back, pale body, thin edge
  for (let i = 0; i < 28; i++) {
    const f = i / 27, y = 20 + i, bend = 7 * f * f, w = Math.max(1, Math.round(7 - 5.4 * f * f));
    p.box(sword, 'ivory', bend, y + .5, 0, w, 1, 2.4 - f);
    p.box(sword, 'ivoryEdge', bend + w / 2 + .5, y + .5, 0, 1, 1, 1);
    p.box(sword, 'sandDark', bend - w / 2 - .5, y + .5, 0, 1, 1, 2.8 - f);
    if (i % 5 === 2 && i < 23) p.box(sword, 'ivory', bend - w / 2 - 2, y + 1, 0, 2.4, 1.4, 1.2, [0, 0, -35]);
    if (i > 2 && i < 18) p.box(sword, 'amber', bend - .5, y + .5, 0, 1, 1, 2.7 - f);
  }
  // the guard is a little worm mouth biting the blade
  p.box(sword, 'sandPlate', 0, 18.5, 0, 11, 3, 4.5); p.box(sword, 'sandDark', 0, 17, 0, 9, 1.4, 5);
  for (const sx of [-1, 1]) { p.box(sword, 'sandPlate', sx * 6.5, 20, 0, 3, 4, 3.5, [0, 0, -sx * 24]); p.box(sword, 'ivory', sx * 6.6, 23.4, 0, 1.4, 3.4, 1.4, [0, 0, sx * 18]); }
  for (const sz of [-1, 1]) p.box(sword, 'amber', 0, 18.5, sz * 2.4, 2.6, 2.2, 1);
  for (let i = 0; i < 8; i++) p.box(sword, i % 2 ? 'leather' : 'sandDark', 0, 9.5 + i, 0, i % 2 ? 2.4 : 2.9, 1, i % 2 ? 2.4 : 2.9);
  p.box(sword, 'sandPlate', 0, 7.5, 0, 4, 3, 4); p.box(sword, 'ivory', 0, 4.5, 0, 1.6, 3.6, 1.6, [0, 0, 12]);
  const orbit = p.bone('orbit', [0, 30, 0]);
  for (let i = 0; i < 26; i++) { const a = i / 26 * 6.283 * 2, d = 9 + p.rnd() * 3; p.box(orbit, 'sand', Math.cos(a) * d, 16 + i * 1.1, Math.sin(a) * d, 1.2, 1.2, 1.2, [30, i * 40, 0]); }
  // the skill: tusks break out of the ground in a line
  for (let k = 0; k < 5; k++) {
    const z = -14 - k * 11, g = p.bone('tusk' + k, [0, 0, z]);
    for (const [dx, h, lean] of [[0, 18 + k * 3, 0], [-5, 11 + k * 2, 22], [5, 11 + k * 2, -22]]) for (let j = 0; j < 6; j++) {
      const w = 5 - j * .75; p.box(g, j > 3 ? 'ivory' : 'ivoryEdge', dx + (j * j) * lean / 60, (j + .5) * h / 6, z - j * j * .18, w, h / 6 + .3, w);
    }
    const d = p.bone('puff' + k, [0, 0, z]);
    for (let i = 0; i < 10; i++) p.box(d, i % 3 ? 'dust' : 'sand', (p.rnd() - .5) * 18, 2 + p.rnd() * 7, z + (p.rnd() - .5) * 10, i % 3 ? 5 : 1.6, i % 3 ? 5 : 1.6, i % 3 ? 5 : 1.6, [p.rnd() * 45, p.rnd() * 90, 0]);
  }
  const hidden = ['tusk', 'puff'];
  p.animate('show', 4, true, t => ({ sword: hover(t), orbit: { r: [0, -t * 180, 0], p: [0, 2 * Math.sin(t * Math.PI), 0] } }), hidden);
  p.animate('skill', 3.2, false, t => {
    const f = { sword: { p: [0, seq(t, [0, 0], [.6, 16], [.85, -17], [2.2, -17], [3, 0]), 0], r: [seq(t, [0, 0], [.5, -35], [.85, 180], [2.2, 180], [3, 360]), 90, 0] }, orbit: { s: seq(t, [.6, 1], [.9, 2.4], [1.2, 0], [2.8, 0], [3.2, 1]), r: [0, -t * 360, 0] } };
    for (let k = 0; k < 5; k++) {
      const at = .9 + k * .16, a = t - at;
      if (a >= 0) {
        f['tusk' + k] = { s: [1, seq(a, [0, .05], [.14, 1.25], [.26, 1], [1.1, 1], [1.5, .02]), 1] };
        if (a < .7) f['puff' + k] = { s: .4 + a * 1.4, p: [0, a * 14, 0] };
      }
    }
    return f;
  }, hidden);
  p.save();
}

// ---------------------------------------------------------------- 2. the shadow blade
function shadowBlade() {
  const p = project('concept_sword_shadow', Object.assign({ sky: [[70, 66, 92], [128, 118, 156]], floor: [70, 62, 90] }, SWORD_VIEW)); stage(p);
  const sword = p.bone('sword', [0, 22, 0]);
  p.box(sword, 'violet', 0, 33, 0, 1.2, 27, 1.2);
  const parts = [[20, 8, 8], [29, 8, 7], [38, 7, 6], [46, 8, 4.6]];
  parts.forEach(([y, h, w], i) => {
    const g = p.bone('shard' + i, [0, y + h / 2, 0], sword);
    if (i < 3) {
      for (const sx of [-1, 1]) { p.box(g, 'black', sx * (w / 4 + .6), y + h / 2, 0, w / 2, h - 1, 2); p.box(g, 'blackEdge', sx * (w / 2 + 1), y + h / 2 - .6, 0, 1, h - 2, 1); p.box(g, 'violet', sx * (w / 2 + 1.8), y + 1.4, 0, 1.4, 1.4, .8); p.box(g, 'black', sx * (w / 2 + 1.4), y + 1.2, 0, 2.4, 2, 1.4, [0, 0, sx * 40]); }
    } else for (let j = 0; j < h; j++) { const ww = w * (1 - j / h) + .8; p.box(g, 'black', 0, y + j + .5, 0, ww, 1, 1.8); p.box(g, 'violet', 0, y + j + .5, 0, ww * .28, 1, 2.1); }
  });
  p.box(sword, 'black', 0, 18, 0, 8, 3, 4);
  for (const sx of [-1, 1]) { p.box(sword, 'black', sx * 7, 18.6, 0, 7, 2.2, 2.6, [0, 0, sx * 16]); p.box(sword, 'blackEdge', sx * 10.5, 21.4, 0, 2, 5, 2, [0, 0, -sx * 28]); p.box(sword, 'violet', sx * 11.6, 24.2, 0, 1, 2, 1, [0, 0, -sx * 28]); }
  for (const sz of [-1, 1]) p.box(sword, 'violet', 0, 18, sz * 2.2, 2.4, 2.4, 1, [0, 0, 45]);
  for (let i = 0; i < 8; i++) p.box(sword, i % 3 === 1 ? 'violet' : 'black', 0, 9 + i, 0, 2.2, 1, 2.2);
  p.box(sword, 'blackEdge', 0, 7, 0, 3.6, 3.6, 3.6, [0, 0, 45]); p.box(sword, 'violet', 0, 7, 0, 1.6, 1.6, 4.2, [0, 0, 45]);
  const smoke = p.bone('smoke', [0, 30, 0]);
  for (let i = 0; i < 18; i++) { const a = p.rnd() * 6.283, d = 8 + p.rnd() * 5, s = .6 + p.rnd() * 1.2; p.box(smoke, 'violetSoft', Math.cos(a) * d, 16 + p.rnd() * 34, Math.sin(a) * d, s, s, s, [45, i * 31, 45]); }
  // the skill: a crescent of shadow flies forward
  const slash = p.bone('slash', [0, 24, -10]);
  for (let i = -12; i <= 12; i++) { const a = i / 12 * 1.25, w = 5.5 * (1 - Math.abs(i) / 13); p.box(slash, 'violet', Math.sin(a) * 28, 24 + i * .5, -10 - Math.cos(a) * 12 + 12, 4, 1.6, 2); p.box(slash, 'violetSoft', Math.sin(a) * 28, 24 + i * .5, -10 - Math.cos(a) * 12 + 12 + w / 2 + 1, 4, 2.4, w + 1); p.box(slash, 'shade', Math.sin(a) * 28, 24 + i * .5, -10 - Math.cos(a) * 12 + 12 + w + 3, 3, 1.4, w); }
  const hidden = ['slash'];
  p.animate('show', 4, true, t => {
    const f = { sword: hover(t), smoke: { r: [0, t * 90, 0], p: [0, Math.sin(t * 3) * 2, 0] } };
    for (let i = 0; i < 4; i++) f['shard' + i] = { p: [0, i * .7 + .8 * Math.sin(t * Math.PI + i * 1.4), 0], r: [0, 7 * Math.sin(t * Math.PI + i), 0] };
    return f;
  }, hidden);
  p.animate('skill', 3.4, false, t => {
    const open = seq(t, [0, 0], [.8, 1], [1.4, 1], [1.7, 0]);
    const f = { sword: { r: [seq(t, [0, 0], [.8, 25], [1.5, 30], [1.8, -95], [2.6, -95], [3.4, 0]), seq(t, [0, 0], [.6, 90], [2.6, 90], [3.4, 360]), 0], p: [0, seq(t, [0, 0], [.8, 6], [1.8, -2], [3.4, 0]), 0] }, smoke: { r: [0, t * 420, 0], s: seq(t, [0, 1], [1.2, 1.8], [2, .4], [3.4, 1]) } };
    for (let i = 0; i < 4; i++) {
      const a = t * 7 + i * 1.571;
      f['shard' + i] = { p: [Math.cos(a) * 15 * open, i * .7 + open * (i * 3 - 4), Math.sin(a) * 15 * open], r: [0, open * t * 500, open * 40 * Math.sin(a)] };
    }
    if (t >= 1.75 && t < 2.9) { const a = t - 1.75; f.slash = { p: [0, 0, -a * 62], s: [.35 + Math.min(1, a * 3) * .8, 1, 1], r: [0, 0, -12] }; }
    return f;
  }, hidden);
  p.save();
}

// ---------------------------------------------------------------- 3. the frost splitter
function frostBlade() {
  const p = project('concept_sword_frost', SWORD_VIEW); stage(p);
  const sword = p.bone('sword', [0, 22, 0]);
  for (let i = 0; i < 30; i++) {
    const f = i / 29, y = 20 + i, w = Math.max(1, Math.round(i < 22 ? 8 - (i % 7) * .45 : 8 - (i - 21) * .95));
    p.box(sword, 'iceDeep', 0, y + .5, 0, Math.max(1, w * .45), 1, 2.6 - f);
    for (const sx of [-1, 1]) { p.box(sword, 'ice', sx * (w * .225 + w * .14), y + .5, 0, w * .3, 1, 1.4); p.box(sword, 'frost', sx * (w * .52 + .25), y + .5, 0, .8, 1, .8); }
  }
  p.box(sword, 'frost', 0, 51, 0, 1, 2, 1);
  for (const sx of [-1, 1]) {
    p.box(sword, 'steel', sx * 5, 18.4, 0, 6, 2.4, 3, [0, 0, sx * 12]);
    for (let j = 0; j < 3; j++) p.box(sword, 'ice', sx * (6 + j * 2.2), 21 + j * 1.2, 0, 1.8 - j * .3, 7 - j * 1.6, 1.8 - j * .3, [0, 0, -sx * (20 + j * 16)]);
  }
  p.box(sword, 'steel', 0, 18, 0, 5.4, 4, 4.4); for (const sz of [-1, 1]) p.box(sword, 'frost', 0, 18, sz * 2.4, 2.6, 2.6, .8, [0, 0, 45]);
  for (let i = 0; i < 8; i++) p.box(sword, i % 2 ? 'leather' : 'steel', 0, 9.5 + i, 0, 2.5, 1, 2.5);
  p.box(sword, 'steel', 0, 8, 0, 3.8, 2, 3.8); p.box(sword, 'ice', 0, 5, 0, 2.2, 4, 2.2, [0, 45, 0]);
  const flakes = p.bone('flakes', [0, 30, 0]);
  for (let i = 0; i < 20; i++) { const a = p.rnd() * 6.283, d = 7 + p.rnd() * 6, y = 14 + p.rnd() * 38, x = Math.cos(a) * d, z = Math.sin(a) * d; p.box(flakes, 'frost', x, y, z, 2, .5, .5); p.box(flakes, 'frost', x, y, z, .5, 2, .5); }
  // the skill: ice grows in a widening ring
  const spikes = (name, radius, count, tall) => {
    for (let k = 0; k < count; k++) {
      const a = k / count * 6.283 + radius, x = Math.cos(a) * radius, z = Math.sin(a) * radius - 8, g = p.bone(name + k, [x, 0, z]);
      const lx = Math.sin(a) * 18, lz = -Math.cos(a) * 18;
      for (let j = 0; j < 3; j++) p.box(g, j === 2 ? 'frost' : j ? 'ice' : 'iceDeep', x, tall * (j + .5) / 3, z, 4 - j * 1.15, tall / 3 + .4, 4 - j * 1.15, [lz, 45, -lx], [x, 0, z]);
    }
  };
  spikes('near', 15, 8, 12); spikes('far', 30, 14, 19);
  const frostRing = p.bone('mist', [0, 0, -8]);
  for (let k = 0; k < 36; k++) { const a = k / 36 * 6.283; p.box(frostRing, 'mist', Math.cos(a) * 14, 3, Math.sin(a) * 14 - 8, 6, 5, 6, [0, k * 10, 0]); }
  const hidden = ['near', 'far', 'mist'];
  p.animate('show', 4, true, t => ({ sword: hover(t), flakes: { r: [0, -t * 90, 0], p: [0, -1.5 * Math.sin(t * Math.PI), 0] } }), hidden);
  p.animate('skill', 3.6, false, t => {
    const f = { sword: { p: [0, seq(t, [0, 0], [.6, 14], [.85, -18], [2.6, -18], [3.4, 0]), seq(t, [0, 0], [.7, -8], [2.6, -8], [3.4, 0])], r: [seq(t, [0, 0], [.6, 0], [.85, 180], [2.6, 180], [3.4, 360]), 0, 0] }, flakes: { r: [0, -t * 300, 0], s: seq(t, [.8, 1], [1.4, 2.2], [3.4, 1]) } };
    if (t >= .9 && t < 2) f.mist = { s: [.2 + (t - .9) * 2.4, Math.max(.1, 1.4 - (t - .9)), .2 + (t - .9) * 2.4] };
    const grow = (name, count, at) => { for (let k = 0; k < count; k++) if (t >= at) f[name + k] = { s: seq(t - at, [0, .05], [.18, 1.2], [.3, 1], [1.7, 1], [2.1, .02]) }; };
    grow('near', 8, .9); grow('far', 14, 1.2);
    return f;
  }, hidden);
  p.save();
}

// ---------------------------------------------------------------- the wearer
const ARMOR_VIEW = { w: 600, h: 600, target: [0, 18, -6], yaw: 24, pitch: 14, dist: 140, focal: 860, sky: [[70, 66, 92], [128, 118, 156]], floor: [70, 62, 90], clips: { show: { target: [0, 19, 0], dist: 74, pitch: 8 } } };
function wearer(p) {
  const root = p.bone('player', [0, 0, 0]);
  const body = p.bone('body', [0, 12, 0], root), head = p.bone('head', [0, 24, 0], body);
  const armR = p.bone('armR', [6, 22, 0], body), armL = p.bone('armL', [-6, 22, 0], body);
  const legR = p.bone('legR', [2, 12, 0], root), legL = p.bone('legL', [-2, 12, 0], root);
  p.box(body, 'shirt', 0, 18, 0, 8, 12, 4); p.box(head, 'skin', 0, 28, 0, 8, 8, 8);
  for (const [g, x] of [[armR, 6], [armL, -6]]) p.box(g, 'skin', x, 18, 0, 4, 12, 4);
  for (const [g, x] of [[legR, 2], [legL, -2]]) p.box(g, 'shirt', x, 6, 0, 4, 12, 4);
  return { root, body, head, armR, armL, legR, legL };
}
const breathe = t => ({ player: { r: [0, t * 90, 0] }, body: { p: [0, .25 * Math.sin(t * Math.PI), 0] }, armR: { r: [0, 0, 4 + 2 * Math.sin(t * Math.PI)] }, armL: { r: [0, 0, -4 - 2 * Math.sin(t * Math.PI)] } });

// ---------------------------------------------------------------- 4. the worm carapace
function wormArmor() {
  const p = project('concept_armor_worm', ARMOR_VIEW); stage(p);
  const w = wearer(p);
  // helmet: a hood of plates with the four-part mouth around the face
  p.box(w.head, 'sandPlate', 0, 32.6, 0, 9.6, 2, 9.6); p.box(w.head, 'sandPlate', 0, 28, 4.4, 9.6, 9, 1.4);
  for (const sx of [-1, 1]) p.box(w.head, 'sandPlate', sx * 4.4, 28, .6, 1.4, 9, 8.4);
  for (let i = 0; i < 3; i++) p.box(w.head, 'sandDark', 0, 33.8 - i * .5, -2.6 + i * 3.2, 10.4 - i * .6, 1.2, 2);
  for (let k = -3; k <= 3; k += 2) { p.box(w.head, 'ivory', k * 1.2, 31, -4.9, 1.1, 2.4, 1.1); p.box(w.head, 'ivory', k * 1.2, 24.8, -4.9, 1.1, 1.8, 1.1); }
  p.box(w.head, 'sandDark', 0, 32.4, -4.7, 10, 1.4, 1.2); p.box(w.head, 'sandDark', 0, 23.8, -4.4, 9.6, 1.4, 1.2);
  for (const sx of [-1.8, 1.8]) p.box(w.head, 'amber', sx, 28.4, -4.2, 1.8, 1, .6);
  // chest: overlapping rings, like the worm's body
  for (let i = 0; i < 4; i++) { p.box(w.body, 'sandPlate', 0, 22.4 - i * 3, 0, 10 - i * .5, 2.8, 6 - i * .2); p.box(w.body, 'sandDark', 0, 21 - i * 3, 0, 10.5 - i * .5, .8, 6.5 - i * .2); }
  p.box(w.body, 'amber', 0, 20.8, -3.2, 3, 3, .8, [0, 0, 45]);
  for (let i = 0; i < 4; i++) p.box(w.body, 'ivory', 0, 22.5 - i * 3, 4.2 + i * .1, 1.4, 1.4, 3.4 - i * .4, [-25, 0, 0]);
  for (const [g, x, s] of [[w.armR, 6, 1], [w.armL, -6, -1]]) {
    p.box(g, 'sandPlate', x + s * .6, 23, 0, 6.4, 3.4, 6.4); p.box(g, 'sandDark', x + s * .6, 21, 0, 6.8, 1, 6.8);
    for (let k = -1; k <= 1; k++) p.box(g, 'ivory', x + s * 2.6, 25.8 - Math.abs(k) * .6, k * 2.2, 1.4, 4 - Math.abs(k), 1.4, [0, 0, -s * 28]);
    p.box(g, 'sandPlate', x, 15, 0, 5, 5, 5); p.box(g, 'sandDark', x, 12.8, 0, 5.4, 1, 5.4); p.box(g, 'amber', x + s * 2.7, 15, 0, .5, 3, 1);
  }
  for (const [g, x, s] of [[w.legR, 2, 1], [w.legL, -2, -1]]) {
    p.box(g, 'sandPlate', x + s * .2, 9.4, 0, 4.6, 4, 4.8); p.box(g, 'ivory', x, 7, -2.9, 2, 2.6, 1.6, [30, 0, 0]);
    p.box(g, 'sandPlate', x + s * .2, 2.6, -.2, 4.8, 5, 5.2); p.box(g, 'sandDark', x + s * .2, .6, -.6, 5.2, 1.4, 6.2); p.box(g, 'amber', x, 4, -2.9, 2.4, .8, .4);
  }
  const grains = p.bone('grains', [0, 14, 0]);
  for (let i = 0; i < 34; i++) { const a = i / 34 * 6.283 * 3, s = .8 + p.rnd() * .8; p.box(grains, 'sand', Math.cos(a) * 11, 2 + i * .7, Math.sin(a) * 11, s, s, s, [30, i * 33, 20]); }
  const mound = p.bone('mound', [0, 0, 0]);
  for (let i = 0; i < 44; i++) { const a = p.rnd() * 6.283, d = p.rnd() * 9, s = 2 + p.rnd() * 3; p.box(mound, 'sand', Math.cos(a) * d, Math.max(.5, 4 - d * .35) * p.rnd() + .5, Math.sin(a) * d, s, s, s, [p.rnd() * 40, p.rnd() * 90, 0]); }
  const burst = p.bone('burst', [0, 0, 0]);
  for (let i = 0; i < 60; i++) { const a = p.rnd() * 6.283, d = 7 + p.rnd() * 9, s = i % 3 ? 1.4 + p.rnd() * 1.6 : 5; p.box(burst, i % 3 ? 'sand' : 'dust', Math.cos(a) * d, 2 + p.rnd() * 16, Math.sin(a) * d, s, s, s, [p.rnd() * 45, p.rnd() * 90, 0]); }
  const hidden = ['mound', 'burst'];
  p.animate('show', 4, true, t => Object.assign(breathe(t), { grains: { r: [0, -t * 180, 0] } }), hidden);
  p.animate('skill', 4.2, false, t => {
    // sink into the sand, travel as a hump, burst out
    const down = seq(t, [.4, 0], [1.2, -40], [2.6, -40], [2.9, 10], [3.2, 0]);
    const travel = seq(t, [1.1, 0], [2.6, -26], [3.4, -26], [4.2, 0]);
    const f = { player: { p: [0, down, travel], r: [0, seq(t, [.4, 0], [1.2, 540], [2.6, 540], [3.2, 360]), 0] },
      armR: { r: [seq(t, [2.7, 0], [3, 165], [3.6, 0]), 0, seq(t, [0, 4], [.4, 70], [1.2, 10])] }, armL: { r: [seq(t, [2.7, 0], [3, 165], [3.6, 0]), 0, -seq(t, [0, 4], [.4, 70], [1.2, 10])] },
      grains: { r: [0, -t * 520, 0], p: [0, 0, travel], s: seq(t, [0, 1], [.8, 1.6], [1.3, 0], [2.7, 0], [2.9, 2], [3.6, 1]) } };
    if (t > .6 && t < 2.75) f.mound = { p: [0, .8 * Math.sin(t * 30), travel], s: seq(t, [.6, 0], [1, 1], [2.75, 1]) };
    if (t >= 2.75 && t < 3.8) f.burst = { p: [0, (t - 2.75) * 6, -26], s: .3 + (t - 2.75) * 1.4 };
    return f;
  }, hidden);
  p.save();
}

// ---------------------------------------------------------------- 5. the shadow monarch
function shadowArmor() {
  const p = project('concept_armor_shadow', Object.assign({}, ARMOR_VIEW, { dist: 160, pitch: 18 })); stage(p);
  const w = wearer(p);
  p.box(w.head, 'black', 0, 32.5, 0, 9.4, 1.8, 9.4); p.box(w.head, 'black', 0, 28, 4.3, 9.4, 9, 1.2);
  for (const sx of [-1, 1]) {
    p.box(w.head, 'black', sx * 4.3, 28, .4, 1.2, 9, 8.4);
    for (let j = 0; j < 4; j++) p.box(w.head, j === 3 ? 'violet' : 'blackEdge', sx * (5 + j * 1.1), 31.4 + j * 2, j * .8 - 1, 2.2 - j * .4, 3, 2.2 - j * .4, [0, 0, -sx * (36 - j * 7)]);
    p.box(w.head, 'black', sx * 3, 25.6, -4.5, 2.6, 4.4, 1);
  }
  p.box(w.head, 'black', 0, 30.6, -4.5, 8.4, 2.4, 1); p.box(w.head, 'blackEdge', 0, 29, -4.7, 1.2, 5, .8); p.box(w.head, 'black', 0, 24.4, -4.4, 4, 1.8, 1);
  for (const sx of [-1.9, 1.9]) p.box(w.head, 'violet', sx, 28.2, -4.35, 2, 1, .5);
  p.box(w.body, 'black', 0, 19.5, 0, 9.4, 9.4, 5.4); p.box(w.body, 'blackEdge', 0, 14, 0, 8.6, 2, 5); p.box(w.body, 'gold', 0, 12.6, 0, 9, 1, 5.4);
  p.box(w.body, 'violet', 0, 20.5, -3, 2.6, 2.6, .8, [0, 0, 45]);
  for (const sx of [-1, 1]) { p.box(w.body, 'violet', sx * 2.4, 18.4, -2.9, .6, 4, .6, [0, 0, sx * 35]); p.box(w.body, 'gold', sx * 3.4, 22.8, -2.9, 3.4, .8, .8, [0, 0, sx * 22]); }
  p.box(w.body, 'black', 0, 24.4, 2.6, 10, 3.4, 1.6);
  for (const [g, x, s] of [[w.armR, 6, 1], [w.armL, -6, -1]]) {
    p.box(g, 'black', x + s * .8, 23.2, 0, 6, 3, 6); p.box(g, 'gold', x + s * .8, 21.6, 0, 6.3, .6, 6.3);
    p.box(g, 'blackEdge', x, 15, 0, 4.9, 6, 4.9); p.box(g, 'black', x + s * 2.6, 15.6, 0, 1, 5, 2.4); p.box(g, 'violet', x + s * 3.2, 15.6, 0, .4, 4, .8);
  }
  for (const [g, x, s] of [[w.legR, 2, 1], [w.legL, -2, -1]]) { p.box(g, 'black', x + s * .2, 9, 0, 4.5, 5, 4.6); p.box(g, 'violet', x, 9, -2.4, .8, 3, .3); p.box(g, 'blackEdge', x + s * .3, 3, -.2, 4.8, 6, 5.2); p.box(g, 'black', x + s * .3, .8, -1, 5, 1.8, 6.6); }
  // floating blades over the shoulders
  for (const [n, s] of [['pauldronR', 1], ['pauldronL', -1]]) {
    const g = p.bone(n, [s * 11, 27, 0], w.body);
    for (let j = 0; j < 3; j++) { p.box(g, 'black', s * (10 + j * 2), 26 + j * 2.4, 0, 3 - j * .6, 6 - j, 3 - j * .6, [0, 0, -s * (30 + j * 8)]); p.box(g, 'violet', s * (10.6 + j * 2.2), 28.6 + j * 2.6, 0, .8, 2, .8, [0, 0, -s * (30 + j * 8)]); }
  }
  let parent = w.body;
  const cape = [];
  for (let j = 0; j < 6; j++) {
    const y = 24 - j * 3.8, g = p.bone('cape' + j, [0, y, 3.4], parent);
    p.box(g, 'shade', 0, y - 2, 3.6, 9 + j * 1.5, 4, .6);
    p.box(g, 'violet', 0, y - 2, 3.95, .5, 4, .2);
    if (j === 5) for (let k = -3; k <= 3; k++) p.box(g, 'violetSoft', k * 2.4, y - 5 - Math.abs(k % 2), 3.6, 1.4, 3, .6);
    cape.push(g); parent = g;
  }
  const circle = p.bone('circle', [0, 0, -4]);
  for (const [r, n, c] of [[26, 52, 'violet'], [18, 36, 'violetSoft']]) for (let k = 0; k < n; k++) { const a = k / n * 6.283; p.box(circle, c, Math.cos(a) * r, .4, Math.sin(a) * r - 4, 2.6, .5, 1.4, [0, -a * 57.3 + 90, 0]); }
  for (let k = 0; k < 40; k++) { const a = p.rnd() * 6.283, d = p.rnd() * 24; p.box(circle, 'shade', Math.cos(a) * d, -.1 + p.rnd() * .5, Math.sin(a) * d - 4, 7, .3, 7, [0, p.rnd() * 90, 0]); }
  // soldiers of shadow
  [[-22, -8], [22, -8], [-13, 13], [13, 13], [0, -27]].forEach(([x, z], i) => {
    const g = p.bone('soldier' + i, [x, 0, z]);
    p.box(g, 'shade', x - 1.6, 5, z, 3, 10, 3); p.box(g, 'shade', x + 1.6, 5, z, 3, 10, 3); p.box(g, 'shade', x, 15, z, 7, 10, 4);
    p.box(g, 'shade', x - 5, 15, z, 2.6, 11, 2.6); p.box(g, 'shade', x + 5, 15, z, 2.6, 11, 2.6); p.box(g, 'black', x, 23.2, z, 6, 6, 6);
    for (const sx of [-1.4, 1.4]) { p.box(g, 'violet', x + sx, 23.6, z - 3.1, 1.2, .9, .4); p.box(g, 'violet', x + sx, 23.6, z + 3.1, 1.2, .9, .4); }
    p.box(g, 'violet', x + 6.4, 19, z, .8, 16, .8, [0, 0, -8]);
  });
  const wisps = p.bone('wisps', [0, 12, 0]);
  for (let i = 0; i < 18; i++) { const a = p.rnd() * 6.283, d = 10 + p.rnd() * 6, s = .4 + p.rnd() * .8; p.box(wisps, 'violetSoft', Math.cos(a) * d, p.rnd() * 30, Math.sin(a) * d, s, s * 2, s, [0, i * 40, 0]); }
  const hidden = ['circle', 'soldier'];
  const dress = (t, f, lift) => {
    for (let j = 0; j < 6; j++) f['cape' + j] = { r: [-(j ? 3 : 8) - lift * (j ? 9 : 22) - 4 * Math.sin(t * Math.PI * 1.5 - j * .9) * (1 + lift), 0, 0] };
    f.pauldronR = { p: [lift * 2, 1.2 * Math.sin(t * 3) + lift * 3, 0], r: [0, lift * t * 300, 0] };
    f.pauldronL = { p: [-lift * 2, 1.2 * Math.sin(t * 3 + 2) + lift * 3, 0], r: [0, -lift * t * 300, 0] };
    return f;
  };
  p.animate('show', 4, true, t => dress(t, Object.assign(breathe(t), { wisps: { r: [0, -t * 90, 0], p: [0, (t * 4) % 4, 0] } }), 0), hidden);
  p.animate('skill', 4.4, false, t => {
    const lift = seq(t, [.3, 0], [1.1, 1], [3.4, 1], [4.2, 0]);
    const f = dress(t, { player: { p: [0, lift * 3, 0] }, armR: { r: [seq(t, [.4, 0], [1.1, 90], [3.4, 90], [4.2, 0]), 0, 6] }, armL: { r: [0, 0, -4 - lift * 14] }, head: { r: [-lift * 7, 0, 0] }, wisps: { r: [0, -t * 400, 0], s: 1 + lift * .8, p: [0, (t * 12) % 8, 0] } }, lift);
    if (t >= .9) f.circle = { s: [seq(t, [.9, .05], [1.5, 1], [3.8, 1], [4.4, .05]), 1, seq(t, [.9, .05], [1.5, 1], [3.8, 1], [4.4, .05])], r: [0, t * 25, 0] };
    for (let i = 0; i < 5; i++) { const at = 1.4 + i * .18; if (t >= at && t < 4.3) f['soldier' + i] = { p: [0, seq(t, [at, -30], [at + .8, 0], [3.8, 0], [4.3, -30]), 0] }; }
    return f;
  }, hidden);
  p.save();
}

module.exports = { COLORS, NAMES, project, stage, wearer, breathe, seq, lerp, clamp, ease, SWORD_VIEW, ARMOR_VIEW };
if (require.main === module) { wormFang(); shadowBlade(); frostBlade(); wormArmor(); shadowArmor(); }
