// The three gate elves: the archer, the dark assassin and the forest king on his stag. Same rig conventions and file
// format as mercenaries.js. Run: node docs/art/elves.js   (safe to run again, until a file has been edited by hand)
const fs = require('fs'), zlib = require('zlib'), crypto = require('crypto');
const MODELS = 'src/main/resources/assets/necrocraft/models/entity';
const TEXTURES = 'src/main/resources/assets/necrocraft/textures/entity';

const SWATCH = ['skin', 'cloth', 'armour', 'trim', 'leather', 'metal', 'dark', 'wood', 'glow', 'hair', 'edge', 'pants', 'fur', 'bone', 'leaf', 'belly'];
const KINDS = {
  elf_archer: { skin: '#e3c4a4', cloth: '#3d6b35', armour: '#27451f', trim: '#c9a24a', leather: '#6a4a2a', metal: '#aab2bd', dark: '#1d241a', wood: '#7a5230', glow: '#b8ff6a', hair: '#e2cf8a', edge: '#eef5e4', pants: '#4a4a2e', leaf: '#6fa83e' },
  dark_elf: { skin: '#6d6284', cloth: '#1b1823', armour: '#2d2739', trim: '#8a4fd1', leather: '#241e2b', metal: '#8d8a99', dark: '#0d0b11', wood: '#2b2130', glow: '#d27bff', hair: '#e9e6f2', edge: '#cdbdf0', pants: '#16131d', leaf: '#4b2e73' },
  elf_king: { skin: '#ecd3b5', cloth: '#1f4d38', armour: '#c9a24a', trim: '#f0d680', leather: '#5a3d22', metal: '#d8c27a', dark: '#1a1712', wood: '#4d3520', glow: '#9dff9a', hair: '#f3e6b0', edge: '#fff6cf', pants: '#2c3a28', fur: '#8a6542', bone: '#e9dcc0', leaf: '#4f8f34', belly: '#c9ab82' },
};

function png(colors) {
  const size = 64, raw = Buffer.alloc((size * 4 + 1) * size);
  let seed = 11;
  const noise = () => ((seed = (seed * 1103515245 + 12345) & 0x7fffffff) >> 16) % 15 - 7;
  for (let y = 0; y < size; y++) for (let x = 0; x < size; x++) {
    const name = SWATCH[Math.floor(y / 16) * 4 + Math.floor(x / 16)], hex = name && colors[name];
    const at = y * (size * 4 + 1) + 1 + x * 4;
    if (!hex) continue;
    const shade = (8 - (y % 16)) * 1.6 + (name === 'glow' ? 0 : noise()) - (x % 16 === 0 || y % 16 === 15 ? 14 : 0);
    for (let c = 0; c < 3; c++) raw[at + c] = Math.max(0, Math.min(255, parseInt(hex.substr(1 + c * 2, 2), 16) + shade));
    raw[at + 3] = 255;
  }
  const crc = buf => { let c = ~0; for (const b of buf) { c ^= b; for (let k = 0; k < 8; k++) c = c & 1 ? (c >>> 1) ^ 0xedb88320 : c >>> 1; } return ~c >>> 0; };
  const chunk = (type, data) => {
    const len = Buffer.alloc(4), sum = Buffer.alloc(4), body = Buffer.concat([Buffer.from(type), data]);
    len.writeUInt32BE(data.length); sum.writeUInt32BE(crc(body));
    return Buffer.concat([len, body, sum]);
  };
  const head = Buffer.alloc(13);
  head.writeUInt32BE(size, 0); head.writeUInt32BE(size, 4); head[8] = 8; head[9] = 6;
  return Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', head), chunk('IDAT', zlib.deflateSync(raw)), chunk('IEND', Buffer.alloc(0))]);
}

const box = (x1, y1, z1, x2, y2, z2, paint) => ({ from: [x1, y1, z1], to: [x2, y2, z2], paint });
const bone = (name, origin, cubes = [], children = []) => ({ name, origin, cubes, children });
const hand = 5.2, grip = 12;

/** A slender elf facing -Z, right hand at +X. `lift` raises everything above the hips (the king sits on a stag). */
function elf(kind, lift) {
  const L = y => y + lift;
  const chest = [box(-3.6, L(12), -1.8, 3.6, L(24), 1.8, 'cloth'), box(-3.8, L(12), -2, 3.8, L(14), 2, 'leather'), box(-0.9, L(12.2), -2.3, 0.9, L(13.8), -1.8, 'trim')];
  const head = [box(-3.7, L(24), -3.7, 3.7, L(31.6), 3.7, 'skin'),
    box(-2.5, L(27.2), -3.85, -1.1, L(28), -3.7, 'glow'), box(1.1, L(27.2), -3.85, 2.5, L(28), -3.7, 'glow'),
    // the long ears
    box(-5.4, L(27), -0.6, -3.7, L(28.8), 0.6, 'skin'), box(-6.8, L(28), -0.3, -5.4, L(30.2), 0.9, 'skin'), box(-7.6, L(29.6), 0.2, -6.8, L(31.6), 1.2, 'skin'),
    box(3.7, L(27), -0.6, 5.4, L(28.8), 0.6, 'skin'), box(5.4, L(28), -0.3, 6.8, L(30.2), 0.9, 'skin'), box(6.8, L(29.6), 0.2, 7.6, L(31.6), 1.2, 'skin')];
  const hair = [box(-4, L(19), 2, 4, L(32.3), 4.5, 'hair'), box(-4.1, L(30.4), -4, 4.1, L(32.4), 2, 'hair'), box(-4.1, L(25), -2.4, -3.6, L(30.4), 2, 'hair'), box(3.6, L(25), -2.4, 4.1, L(30.4), 2, 'hair')];
  const arm = s => [box(s > 0 ? 3.6 : -6.4, L(17), -1.4, s > 0 ? 6.4 : -3.6, L(23.5), 1.4, 'cloth')];
  const fore = s => [box(s > 0 ? 3.8 : -6.2, L(11.5), -1.2, s > 0 ? 6.2 : -3.8, L(17), 1.2, 'skin'), box(s > 0 ? 3.6 : -6.4, L(12.3), -1.5, s > 0 ? 6.4 : -3.6, L(15.6), 1.5, 'leather')];
  const thigh = s => [box(s > 0 ? 0.2 : -3.4, L(6), -1.6, s > 0 ? 3.4 : -0.2, L(12), 1.6, 'pants')];
  const shin = s => [box(s > 0 ? 0.3 : -3.3, L(0), -1.5, s > 0 ? 3.3 : -0.3, L(6), 1.5, 'pants'), box(s > 0 ? 0.1 : -3.5, L(0), -2.2, s > 0 ? 3.5 : -0.1, L(3.4), 1.7, 'leather')];
  const right = [], left = [], cloak = [];
  if (kind === 'elf_archer') {
    chest.push(box(-3.9, L(15), -2.2, 3.9, L(22.5), 2.2, 'armour'), box(1.2, L(14), 2.2, 4, L(26), 4.8, 'leather'),
      box(1.7, L(26), 2.7, 2.3, L(29.5), 3.3, 'edge'), box(2.9, L(26), 3.7, 3.5, L(28.6), 4.3, 'glow'), box(2.2, L(26), 3.2, 2.8, L(30), 3.8, 'trim'));
    head.push(box(-4.3, L(31.4), -4.3, 4.3, L(33), 4.8, 'leaf'), box(3.6, L(33), -1, 4.4, L(36.5), 1.6, 'glow'));
    left.push(box(-hand - 0.5, L(grip - 0.6), -7, -hand + 0.5, L(grip + 0.6), 7, 'wood'), box(-hand - 0.45, L(grip), -9.8, -hand + 0.45, L(grip + 1.6), -7, 'trim'),
      box(-hand - 0.45, L(grip), 7, -hand + 0.45, L(grip + 1.6), 9.8, 'trim'), box(-hand - 0.12, L(grip + 1.6), -9.2, -hand + 0.12, L(grip + 1.9), 9.2, 'glow'));
    cloak.push(box(-3.8, L(8), 2.2, 3.8, L(23.5), 2.9, 'leaf'));
  } else if (kind === 'dark_elf') {
    chest.push(box(-3.9, L(15.5), -2.2, 3.9, L(23.6), 2.2, 'armour'), box(-0.6, L(16), -2.5, 0.6, L(22), -2.2, 'glow'),
      box(-7.2, L(21.6), -2.2, -3.4, L(24.8), 2.2, 'armour'), box(3.4, L(21.6), -2.2, 7.2, L(24.8), 2.2, 'armour'));
    head.push(box(-3.8, L(24), -4, 3.8, L(26.2), -3.7, 'dark'), box(-4.2, L(29.4), -4.2, 4.2, L(30.2), -3.7, 'trim'));
    // two long curved blades, held reversed along the hand's Z
    const blade = x => [box(x - 0.55, L(grip - 1), -1, x + 0.55, L(grip + 1), 2.2, 'dark'), box(x - 1.5, L(grip - 0.5), -1.8, x + 1.5, L(grip + 0.5), -1, 'trim'),
      box(x - 0.32, L(grip - 1), -8.5, x + 0.32, L(grip + 1), -1.8, 'edge'), box(x - 0.28, L(grip - 0.2), -12, x + 0.28, L(grip + 1.8), -8.5, 'edge'),
      box(x - 0.2, L(grip + 0.9), -14.6, x + 0.2, L(grip + 2.6), -12, 'glow')];
    right.push(...blade(hand));
    left.push(...blade(-hand));
    cloak.push(box(-4, L(5), 2.2, 4, L(23.8), 3, 'cloth'), box(-4, L(2.5), 2.5, -1.4, L(5), 3, 'leaf'), box(1.2, L(3.2), 2.5, 4, L(5), 3, 'leaf'));
  } else {
    chest.push(box(-4, L(15), -2.3, 4, L(23.6), 2.3, 'armour'), box(-1.4, L(18), -2.8, 1.4, L(21.4), -2.3, 'glow'),
      box(-7.6, L(21.2), -2.4, -3.4, L(25), 2.4, 'leaf'), box(3.4, L(21.2), -2.4, 7.6, L(25), 2.4, 'leaf'));
    // a crown of gold and young antlers
    head.push(box(-4.3, L(31.6), -4.3, 4.3, L(33.2), 4.3, 'armour'), box(-0.8, L(33.2), -4.3, 0.8, L(36), -3.4, 'glow'),
      box(-4.3, L(33.2), -1, -3.3, L(38.5), 0, 'bone'), box(-6.6, L(36), -1, -4.3, L(37), 0, 'bone'), box(-6.6, L(37), -1, -5.6, L(40), 0, 'bone'),
      box(3.3, L(33.2), -1, 4.3, L(38.5), 0, 'bone'), box(4.3, L(36), -1, 6.6, L(37), 0, 'bone'), box(5.6, L(37), -1, 6.6, L(40), 0, 'bone'));
    right.push(box(hand - 0.6, L(-4), -0.6, hand + 0.6, L(32), 0.6, 'wood'), box(hand - 2.4, L(31), -0.6, hand + 2.4, L(32.2), 0.6, 'armour'),
      box(hand - 2.4, L(32.2), -0.6, hand - 1.4, L(37), 0.6, 'wood'), box(hand + 1.4, L(32.2), -0.6, hand + 2.4, L(37), 0.6, 'wood'),
      box(hand - 1.3, L(33.2), -1.3, hand + 1.3, L(36), 1.3, 'glow'));
    cloak.push(box(-4.6, L(5), 2.3, 4.6, L(24), 3.2, 'cloth'), box(-4.6, L(5), 3.2, 4.6, L(7), 3.5, 'trim'));
  }
  const upper = bone('torso', [0, L(12), 0], chest, [
    bone('head', [0, L(24), 0], head, [bone('hair', [0, L(30), 2], hair)]),
    bone('cloak', [0, L(23), 2.3], cloak),
    bone('arm_r', [4.8, L(22), 0], arm(1), [bone('fore_r', [5, L(17), 0], fore(1), [bone('weapon_r', [5.2, L(12), 0], right)])]),
    bone('arm_l', [-4.8, L(22), 0], arm(-1), [bone('fore_l', [-5, L(17), 0], fore(-1), [bone('weapon_l', [-5.2, L(12), 0], left)])]),
  ]);
  const legs = [bone('leg_r', [1.8, L(12), 0], thigh(1), [bone('shin_r', [1.8, L(6), 0], shin(1))]),
    bone('leg_l', [-1.8, L(12), 0], thigh(-1), [bone('shin_l', [-1.8, L(6), 0], shin(-1))])];
  return { upper, legs };
}

function stag(rider) {
  const leg = (name, x, z) => bone(name, [x, 17, z], [box(x - 1.7, 8.5, z - 1.9, x + 1.7, 19, z + 1.9, 'fur')],
    [bone(name + '_low', [x, 8.5, z], [box(x - 1.2, 1.6, z - 1.3, x + 1.2, 8.8, z + 1.3, 'fur'), box(x - 1.5, 0, z - 2, x + 1.5, 1.8, z + 1.5, 'dark')])]);
  const antler = s => {
    const b = (x1, y1, z1, x2, y2, z2) => box(Math.min(s * x1, s * x2), y1, z1, Math.max(s * x1, s * x2), y2, z2, 'bone');
    return [b(1.6, 39, -20, 2.8, 47, -18.8), b(2.8, 45.8, -20, 7.4, 47, -18.8), b(6.2, 47, -20, 7.4, 53, -18.8), b(3.6, 47, -20, 4.8, 51, -18.8), b(1.6, 42, -24, 2.8, 43.2, -20), b(1.6, 43.2, -24, 2.8, 46.5, -22.8), b(6.2, 49, -18.8, 7.4, 50.2, -14.5)];
  };
  return bone('stag', [0, 18, 7], [
    box(-5.5, 16, -10, 5.5, 26, 12, 'fur'), box(-4.6, 15, -8, 4.6, 16, 10, 'belly'), box(-6, 25.6, -4, 6, 27.2, 6.5, 'cloth'), box(-6.2, 20, -3, 6.2, 25.6, 5.5, 'cloth'),
    box(-6.3, 20, -3.2, 6.3, 21.2, 5.7, 'trim'), box(-6, 17, -10.6, 6, 22, -9.4, 'leaf'), box(-1.3, 22, 12, 1.3, 27, 14.5, 'belly'),
  ], [
    leg('foreleg_r', 3.6, -7.5), leg('foreleg_l', -3.6, -7.5), leg('hindleg_r', 3.6, 9), leg('hindleg_l', -3.6, 9),
    bone('neck', [0, 24, -9], [box(-2.9, 21, -15, 2.9, 36, -8, 'fur'), box(-2, 21, -15.6, 2, 33, -15, 'belly')],
      [bone('stag_head', [0, 35, -13], [box(-3.3, 32.5, -20, 3.3, 39.5, -11, 'fur'), box(-2.3, 32, -26.5, 2.3, 37, -20, 'fur'), box(-1.5, 34.6, -27.3, 1.5, 36.6, -26.5, 'dark'),
        box(-3.5, 36.2, -18.4, -3.3, 37.8, -16.8, 'glow'), box(3.3, 36.2, -18.4, 3.5, 37.8, -16.8, 'glow'), box(-6, 37.5, -14, -3.3, 39.8, -12.6, 'fur'), box(3.3, 37.5, -14, 6, 39.8, -12.6, 'fur'),
        ...antler(1), ...antler(-1)])]),
    rider,
  ]);
}

function body(kind) {
  if (kind !== 'elf_king') {
    const e = elf(kind, 0);
    return bone('root', [0, 0, 0], [], [bone('body', [0, 12, 0], [], [...e.legs, e.upper])]);
  }
  const e = elf(kind, 15.5);
  return bone('root', [0, 0, 0], [], [stag(bone('rider', [0, 27, 1], [], [...e.legs, e.upper]))]);
}

const stance = {
  elf_archer: { arm_l: [16, 0, -8], fore_l: [24, 0, 0], arm_r: [6, 0, 9], fore_r: [18, 0, 0], torso: [-3, -10, 0], head: [2, 10, 0], leg_l: [8, 0, -3], shin_l: [-8, 0, 0], leg_r: [-8, 0, 3], shin_r: [-4, 0, 0] },
  dark_elf: { arm_r: [-8, 0, 24], fore_r: [58, 0, 0], weapon_r: [-24, 0, 0], arm_l: [-8, 0, -24], fore_l: [58, 0, 0], weapon_l: [-24, 0, 0], torso: [-19, 0, 0], head: [17, 0, 0], leg_r: [27, 0, 5], shin_r: [-44, 0, 0], leg_l: [-5, 0, -5], shin_l: [-34, 0, 0], root: { p: [0, -1.8, 0] }, cloak: [-18, 0, 0] },
  elf_king: { leg_r: [44, 0, 34], shin_r: [-52, 0, -12], leg_l: [44, 0, -34], shin_l: [-52, 0, 12], arm_r: [20, 0, 12], fore_r: [50, 0, 0], weapon_r: [-70, 0, -8], arm_l: [34, 0, -12], fore_l: [48, 0, 0], torso: [-3, 0, 0], head: [2, 0, 0] },
};
const add = (a = [0, 0, 0], b = [0, 0, 0]) => a.map((v, i) => v + b[i]);
const MOVED = new Set(['root']);
function frame(kind, changes = {}) {
  const base = stance[kind], out = {};
  for (const name of new Set([...Object.keys(base), ...Object.keys(changes)])) {
    const b = base[name], c = changes[name];
    if (MOVED.has(name)) { out[name] = { p: add(b && b.p, c && c.p) }; continue; }
    out[name] = add(b, c);
  }
  return out;
}

function clips(kind) {
  const f = changes => frame(kind, changes);
  const lunge = (d, deep) => ({ leg_r: [-22 * d, 0, 0], leg_l: [30 * d, 0, 0], shin_l: [-26 * d, 0, 0], shin_r: [-10 * d, 0, 0], root: { p: [0, -deep, 0] } });
  if (kind === 'elf_king') {
    const gait = (s, k) => ({ foreleg_r: [26 * s, 0, 0], hindleg_l: [24 * s, 0, 0], foreleg_l: [-26 * s, 0, 0], hindleg_r: [-24 * s, 0, 0],
      foreleg_r_low: [s > 0 ? -8 : -38 * k, 0, 0], foreleg_l_low: [s > 0 ? -38 * k : -8, 0, 0], hindleg_r_low: [s > 0 ? 30 * k : 8, 0, 0], hindleg_l_low: [s > 0 ? 8 : 30 * k, 0, 0],
      neck: [-4, 0, 0], stag: [0, 0, 1.5 * s], rider: [-3, 0, -1.5 * s], cloak: [-16, 0, 0], hair: [-8, 0, 0], root: { p: [0, 0.5, 0] } });
    const pass = { foreleg_r_low: [-46, 0, 0], hindleg_l_low: [40, 0, 0], neck: [2, 0, 0], cloak: [-10, 0, 0], hair: [-5, 0, 0], root: { p: [0, 1.4, 0] } };
    const pass2 = { foreleg_l_low: [-46, 0, 0], hindleg_r_low: [40, 0, 0], neck: [2, 0, 0], cloak: [-10, 0, 0], hair: [-5, 0, 0], root: { p: [0, 1.4, 0] } };
    const gather = { foreleg_r: [46, 0, 0], foreleg_l: [38, 0, 0], foreleg_r_low: [-70, 0, 0], foreleg_l_low: [-62, 0, 0], hindleg_r: [-34, 0, 0], hindleg_l: [-40, 0, 0], hindleg_r_low: [16, 0, 0], hindleg_l_low: [20, 0, 0], stag: [5, 0, 0], neck: [-26, 0, 0], stag_head: [-20, 0, 0], torso: [-22, 0, 0], head: [16, 0, 0], arm_r: [50, 0, 0], weapon_r: [-78, 0, 0], cloak: [-48, 0, 0], hair: [-24, 0, 0], root: { p: [0, 3.2, 0] } };
    const reach = { foreleg_r: [-20, 0, 0], foreleg_l: [-28, 0, 0], foreleg_r_low: [-12, 0, 0], foreleg_l_low: [-18, 0, 0], hindleg_r: [30, 0, 0], hindleg_l: [24, 0, 0], hindleg_r_low: [48, 0, 0], hindleg_l_low: [42, 0, 0], stag: [-7, 0, 0], neck: [-34, 0, 0], stag_head: [-26, 0, 0], torso: [-28, 0, 0], head: [20, 0, 0], arm_r: [58, 0, 0], weapon_r: [-92, 0, 0], cloak: [-58, 0, 0], hair: [-30, 0, 0], root: { p: [0, 0.6, 0] } };
    return {
      idle: [4, true, [[0, f()], [1.3, f({ neck: [5, 6, 0], stag_head: [-4, 7, 0], torso: [1.5, 0, 0], cloak: [-4, 0, 0], root: { p: [0, -0.3, 0] } })], [2.7, f({ neck: [-4, -5, 0], stag_head: [6, -6, 0], torso: [0.8, 0, 0], foreleg_r: [8, 0, 0], foreleg_r_low: [-26, 0, 0], cloak: [-2, 0, 0] })], [4, f()]]],
      walk: [1.1, true, [[0, f(gait(1, 1))], [0.275, f(pass)], [0.55, f(gait(-1, 1))], [0.825, f(pass2)], [1.1, f(gait(1, 1))]]],
      run: [0.6, true, [[0, f(gather)], [0.3, f(reach)], [0.6, f(gather)]]],
      // the antlers: the head drops almost to the ground and tears upward at 0.40
      antlers: [0.85, false, [[0, f()],
        [0.25, f({ neck: [-62, 0, 0], stag_head: [-34, 0, 0], stag: [-9, 0, 0], foreleg_r: [-14, 0, 0], foreleg_l: [-10, 0, 0], torso: [-12, 0, 0], head: [8, 0, 0] })],
        [0.4, f({ neck: [26, 0, 0], stag_head: [30, 0, 0], stag: [10, 0, 0], torso: [8, 0, 0], head: [-6, 0, 0], cloak: [-26, 0, 0], root: { p: [0, 1.8, 0] } })],
        [0.55, f({ neck: [18, 8, 0], stag_head: [16, 10, 0], stag: [6, 0, 0], torso: [4, 0, 0], cloak: [-12, 0, 0] })], [0.85, f()]]],
      // rears up, then three bounds through the hall (the run is 0.70 - 1.75)
      charge: [2.2, false, [[0, f()],
        [0.45, f({ stag: [32, 0, 0], foreleg_r: [58, 0, 0], foreleg_l: [42, 0, 0], foreleg_r_low: [-92, 0, 0], foreleg_l_low: [-74, 0, 0], hindleg_r: [-30, 0, 0], hindleg_l: [-30, 0, 0], hindleg_r_low: [22, 0, 0], hindleg_l_low: [22, 0, 0], neck: [16, 0, 0], stag_head: [-14, 0, 0], torso: [-26, 0, 0], head: [12, 0, 0], arm_r: [72, 0, 6], weapon_r: [-40, 0, 0], cloak: [-30, 0, 0], root: { p: [0, 3.5, 0] } })],
        [0.7, f(gather)], [0.9, f(reach)], [1.1, f(gather)], [1.3, f(reach)], [1.5, f(gather)], [1.7, f(reach)],
        [1.92, f({ stag: [10, 0, 0], foreleg_r: [22, 0, 0], foreleg_l: [16, 0, 0], foreleg_r_low: [-10, 0, 0], neck: [20, 0, 0], torso: [10, 0, 0], cloak: [-20, 0, 0], root: { p: [0, -0.8, 0] } })], [2.2, f()]]],
      // the staff goes up over the crown and is driven down at 0.6: roots answer
      roots: [1.7, false, [[0, f()],
        [0.42, f({ torso: [14, -16, 0], head: [-10, 12, 0], arm_r: [120, 0, 14], fore_r: [-40, 0, 0], weapon_r: [-70, 0, 8], arm_l: [58, 12, -26], fore_l: [20, 0, 0], neck: [18, 0, 0], stag_head: [12, 0, 0], cloak: [-22, 0, 0], hair: [-10, 0, 0] })],
        [0.6, f({ torso: [-30, 12, 0], head: [18, -10, 0], arm_r: [40, 0, 26], fore_r: [-28, 0, 0], weapon_r: [6, 0, -16], arm_l: [-20, 0, -34], neck: [-28, 0, 0], stag_head: [-18, 0, 0], stag: [-6, 0, 0], cloak: [-40, 0, 0], hair: [-20, 0, 0], root: { p: [0, -1.2, 0] } })],
        [1.2, f({ torso: [-27, 10, 0], head: [16, -8, 0], arm_r: [38, 0, 24], fore_r: [-26, 0, 0], weapon_r: [4, 0, -14], arm_l: [-16, 0, -30], neck: [-24, 0, 0], stag_head: [-15, 0, 0], stag: [-5, 0, 0], cloak: [-26, 0, 0], root: { p: [0, -1, 0] } })], [1.7, f()]]],
      // both arms opened to the branches: the archers come
      call: [1.5, false, [[0, f()],
        [0.35, f({ torso: [-16, 0, 0], head: [12, 0, 0], arm_r: [10, 0, -6], arm_l: [20, 24, 8], fore_l: [60, 0, 0], neck: [-18, 0, 0] })],
        [0.75, f({ torso: [18, 0, 0], head: [-20, 0, 0], arm_r: [96, 0, 48], fore_r: [-36, 0, 0], weapon_r: [-52, 0, -30], arm_l: [96, 0, -62], fore_l: [-32, 0, 0], neck: [30, 0, 0], stag_head: [24, 0, 0], cloak: [-34, 0, 0], hair: [-16, 0, 0] })],
        [1.1, f({ torso: [20, 0, 0], head: [-22, 0, 0], arm_r: [102, 0, 52], fore_r: [-38, 0, 0], weapon_r: [-54, 0, -34], arm_l: [102, 0, -66], fore_l: [-34, 0, 0], neck: [32, 0, 0], stag_head: [26, 0, 0], cloak: [-38, 0, 0], hair: [-18, 0, 0] })], [1.5, f()]]],
      // someone behind: the weight goes onto the forelegs and both hooves fire back at 0.35
      kick: [0.8, false, [[0, f()],
        [0.2, f({ stag: [-16, 0, 0], neck: [-26, 0, 0], stag_head: [-12, 0, 0], hindleg_r: [42, 0, 0], hindleg_l: [42, 0, 0], hindleg_r_low: [58, 0, 0], hindleg_l_low: [58, 0, 0], torso: [-14, 40, 0], head: [6, 55, 0], root: { p: [0, -1.5, 0] } })],
        [0.35, f({ stag: [-30, 0, 0], neck: [-38, 0, 0], stag_head: [-16, 0, 0], foreleg_r: [28, 0, 0], foreleg_l: [28, 0, 0], hindleg_r: [-78, 0, 0], hindleg_l: [-70, 0, 0], hindleg_r_low: [-6, 0, 0], hindleg_l_low: [-4, 0, 0], torso: [6, 30, 0], head: [-6, 45, 0], cloak: [-44, 0, 0], hair: [-22, 0, 0], root: { p: [0, 3.5, 0] } })],
        [0.5, f({ stag: [-24, 0, 0], neck: [-28, 0, 0], foreleg_r: [22, 0, 0], foreleg_l: [22, 0, 0], hindleg_r: [-58, 0, 0], hindleg_l: [-52, 0, 0], torso: [2, 20, 0], head: [-4, 30, 0], cloak: [-30, 0, 0], root: { p: [0, 2.5, 0] } })], [0.8, f()]]],
      // up on the hind legs, and down with everything at 0.8: the ground answers
      stomp: [1.5, false, [[0, f()],
        [0.48, f({ stag: [42, 0, 0], foreleg_r: [66, 0, 0], foreleg_l: [50, 0, 0], foreleg_r_low: [-100, 0, 0], foreleg_l_low: [-84, 0, 0], hindleg_r: [-40, 0, 0], hindleg_l: [-40, 0, 0], hindleg_r_low: [30, 0, 0], hindleg_l_low: [30, 0, 0], neck: [10, 0, 0], stag_head: [-18, 0, 0], torso: [-30, 0, 0], head: [14, 0, 0], arm_r: [100, 0, 10], weapon_r: [-50, 0, 0], cloak: [-40, 0, 0], hair: [-18, 0, 0], root: { p: [0, 6, 0] } })],
        [0.66, f({ stag: [48, 0, 0], foreleg_r: [48, 0, 0], foreleg_l: [72, 0, 0], foreleg_r_low: [-80, 0, 0], foreleg_l_low: [-104, 0, 0], hindleg_r: [-46, 0, 0], hindleg_l: [-46, 0, 0], hindleg_r_low: [34, 0, 0], hindleg_l_low: [34, 0, 0], neck: [16, 0, 0], stag_head: [-22, 0, 0], torso: [-34, 0, 0], head: [16, 0, 0], arm_r: [124, 0, 12], weapon_r: [-56, 0, 0], cloak: [-48, 0, 0], hair: [-22, 0, 0], root: { p: [0, 7.5, 0] } })],
        [0.8, f({ stag: [-9, 0, 0], foreleg_r: [16, 0, 0], foreleg_l: [16, 0, 0], foreleg_r_low: [-30, 0, 0], foreleg_l_low: [-30, 0, 0], hindleg_r: [12, 0, 0], hindleg_l: [12, 0, 0], hindleg_r_low: [20, 0, 0], hindleg_l_low: [20, 0, 0], neck: [-30, 0, 0], stag_head: [-22, 0, 0], torso: [-30, 0, 0], head: [22, 0, 0], arm_r: [34, 0, 20], weapon_r: [-10, 0, 0], cloak: [-60, 0, 0], hair: [-32, 0, 0], root: { p: [0, -2.2, 0] } })],
        [1.1, f({ stag: [-6, 0, 0], foreleg_r: [12, 0, 0], foreleg_l: [12, 0, 0], foreleg_r_low: [-22, 0, 0], foreleg_l_low: [-22, 0, 0], neck: [-20, 0, 0], stag_head: [-14, 0, 0], torso: [-20, 0, 0], head: [14, 0, 0], arm_r: [32, 0, 18], cloak: [-28, 0, 0], root: { p: [0, -1.4, 0] } })], [1.5, f()]]],
      // the staff cuts flat through everything at his side, landing at 0.45
      sweep: [1.0, false, [[0, f()],
        [0.28, f({ torso: [6, -74, 0], head: [-4, 58, 0], arm_r: [74, -52, 66], fore_r: [-30, 0, 0], weapon_r: [-30, 0, 0], arm_l: [50, -30, -10], neck: [8, -16, 0], stag: [3, -6, 0] })],
        [0.45, f({ torso: [-26, 30, 0], head: [16, -22, 0], arm_r: [70, 34, 44], fore_r: [-44, 0, 0], weapon_r: [-84, 0, 0], arm_l: [-10, 0, -40], neck: [-12, 18, 0], stag: [-4, 10, 0], cloak: [-40, 0, 0], hair: [-20, 0, 0] })],
        [0.62, f({ torso: [-30, 84, 0], head: [18, -60, 0], arm_r: [52, 70, 24], fore_r: [-38, 0, 0], weapon_r: [-70, 0, 0], arm_l: [-22, 0, -48], neck: [-8, 26, 0], stag: [-3, 14, 0], cloak: [-48, 0, 0], hair: [-26, 0, 0] })], [1.0, f()]]],
      // gathers under himself, leaves the ground at 0.4 and comes down on the prey
      leap: [1.6, false, [[0, f()],
        [0.3, f({ foreleg_r: [26, 0, 0], foreleg_l: [26, 0, 0], foreleg_r_low: [-66, 0, 0], foreleg_l_low: [-66, 0, 0], hindleg_r: [34, 0, 0], hindleg_l: [34, 0, 0], hindleg_r_low: [68, 0, 0], hindleg_l_low: [68, 0, 0], stag: [6, 0, 0], neck: [-14, 0, 0], torso: [-26, 0, 0], head: [18, 0, 0], root: { p: [0, -4.5, 0] } })],
        [0.48, f({ foreleg_r: [66, 0, 0], foreleg_l: [58, 0, 0], foreleg_r_low: [-96, 0, 0], foreleg_l_low: [-88, 0, 0], hindleg_r: [-58, 0, 0], hindleg_l: [-52, 0, 0], hindleg_r_low: [8, 0, 0], hindleg_l_low: [10, 0, 0], stag: [30, 0, 0], neck: [-8, 0, 0], stag_head: [-20, 0, 0], torso: [-34, 0, 0], head: [20, 0, 0], arm_r: [80, 0, 8], weapon_r: [-80, 0, 0], cloak: [-64, 0, 0], hair: [-34, 0, 0], root: { p: [0, 2, 0] } })],
        [0.85, f({ foreleg_r: [50, 0, 0], foreleg_l: [42, 0, 0], foreleg_r_low: [-84, 0, 0], foreleg_l_low: [-76, 0, 0], hindleg_r: [-40, 0, 0], hindleg_l: [-34, 0, 0], hindleg_r_low: [44, 0, 0], hindleg_l_low: [48, 0, 0], stag: [2, 0, 0], neck: [-24, 0, 0], stag_head: [-24, 0, 0], torso: [-26, 0, 0], head: [20, 0, 0], arm_r: [108, 0, 10], weapon_r: [-70, 0, 0], cloak: [-72, 0, 0], hair: [-38, 0, 0], root: { p: [0, 2.5, 0] } })],
        [1.15, f({ foreleg_r: [-14, 0, 0], foreleg_l: [-20, 0, 0], foreleg_r_low: [-10, 0, 0], foreleg_l_low: [-14, 0, 0], hindleg_r: [26, 0, 0], hindleg_l: [30, 0, 0], hindleg_r_low: [56, 0, 0], hindleg_l_low: [60, 0, 0], stag: [-20, 0, 0], neck: [6, 0, 0], torso: [6, 0, 0], head: [6, 0, 0], arm_r: [60, 0, 16], weapon_r: [-30, 0, 0], cloak: [-80, 0, 0], hair: [-40, 0, 0], root: { p: [0, 0.5, 0] } })],
        [1.28, f({ foreleg_r: [20, 0, 0], foreleg_l: [20, 0, 0], foreleg_r_low: [-44, 0, 0], foreleg_l_low: [-44, 0, 0], hindleg_r: [26, 0, 0], hindleg_l: [26, 0, 0], hindleg_r_low: [48, 0, 0], hindleg_l_low: [48, 0, 0], stag: [-5, 0, 0], neck: [-30, 0, 0], torso: [-32, 0, 0], head: [22, 0, 0], arm_r: [30, 0, 22], weapon_r: [-6, 0, 0], cloak: [-30, 0, 0], root: { p: [0, -3.2, 0] } })], [1.6, f()]]],
      // half health: he bows, then rears and bellows, and the hall hears him
      roar: [2.0, false, [[0, f()],
        [0.42, f({ neck: [-58, 0, 0], stag_head: [-30, 0, 0], stag: [-10, 0, 0], torso: [-38, 0, 0], head: [-8, 0, 0], arm_r: [20, 0, -6], arm_l: [20, 20, 6], fore_l: [50, 0, 0], root: { p: [0, -1.5, 0] } })],
        [0.8, f({ stag: [40, 0, 0], foreleg_r: [62, 0, 0], foreleg_l: [46, 0, 0], foreleg_r_low: [-96, 0, 0], foreleg_l_low: [-70, 0, 0], hindleg_r: [-38, 0, 0], hindleg_l: [-38, 0, 0], hindleg_r_low: [28, 0, 0], hindleg_l_low: [28, 0, 0], neck: [34, 0, 0], stag_head: [30, 0, 0], torso: [-6, 0, 0], head: [-28, 0, 0], arm_r: [110, 0, 56], fore_r: [-36, 0, 0], weapon_r: [-50, 0, -34], arm_l: [110, 0, -70], fore_l: [-34, 0, 0], cloak: [-50, 0, 0], hair: [-26, 0, 0], root: { p: [0, 6, 0] } })],
        [1.15, f({ stag: [44, 0, 0], foreleg_r: [42, 0, 0], foreleg_l: [66, 0, 0], foreleg_r_low: [-66, 0, 0], foreleg_l_low: [-98, 0, 0], hindleg_r: [-42, 0, 0], hindleg_l: [-42, 0, 0], hindleg_r_low: [30, 0, 0], hindleg_l_low: [30, 0, 0], neck: [38, 6, 0], stag_head: [34, 8, 0], torso: [-8, 6, 0], head: [-32, -6, 0], arm_r: [116, 0, 60], fore_r: [-38, 0, 0], weapon_r: [-54, 0, -38], arm_l: [116, 0, -74], fore_l: [-36, 0, 0], cloak: [-58, 0, 0], hair: [-30, 0, 0], root: { p: [0, 7, 0] } })],
        [1.5, f({ stag: [38, 0, 0], foreleg_r: [60, 0, 0], foreleg_l: [44, 0, 0], foreleg_r_low: [-90, 0, 0], foreleg_l_low: [-68, 0, 0], hindleg_r: [-36, 0, 0], hindleg_l: [-36, 0, 0], hindleg_r_low: [28, 0, 0], hindleg_l_low: [28, 0, 0], neck: [34, -6, 0], stag_head: [28, -8, 0], torso: [-6, -6, 0], head: [-26, 6, 0], arm_r: [106, 0, 52], fore_r: [-34, 0, 0], weapon_r: [-48, 0, -32], arm_l: [106, 0, -66], fore_l: [-32, 0, 0], cloak: [-48, 0, 0], hair: [-24, 0, 0], root: { p: [0, 5.5, 0] } })], [2.0, f()]]],
      // the stag's knees give way and it rolls onto its side, the king slumped over its neck
      death: [1.0, false, [[0, f()],
        [0.25, f({ stag: [18, 0, 0], neck: [28, 0, 0], stag_head: [22, 0, 0], foreleg_r: [34, 0, 0], foreleg_l: [22, 0, 0], foreleg_r_low: [-56, 0, 0], torso: [20, 0, 0], head: [24, 0, 0], arm_r: [50, 0, 40], arm_l: [50, 0, -40], root: { p: [0, 1.5, 0] } })],
        [0.55, f({ stag: [-12, 0, 24], neck: [-30, 0, 0], stag_head: [-20, 0, 0], foreleg_r: [42, 0, 0], foreleg_l: [42, 0, 0], foreleg_r_low: [-110, 0, 0], foreleg_l_low: [-110, 0, 0], hindleg_r: [40, 0, 0], hindleg_l: [40, 0, 0], hindleg_r_low: [96, 0, 0], hindleg_l_low: [96, 0, 0], torso: [-34, 0, 14], head: [-20, 0, 10], arm_r: [30, 0, 20], arm_l: [20, 0, -20], cloak: [-20, 0, 0], root: { p: [0, -7, 0] } })],
        [1.0, f({ stag: [-4, 0, 78], neck: [-44, 0, 14], stag_head: [-28, 0, 18], foreleg_r: [30, 0, 10], foreleg_l: [16, 0, 0], foreleg_r_low: [-60, 0, 0], foreleg_l_low: [-40, 0, 0], hindleg_r: [-10, 0, 8], hindleg_l: [-22, 0, 0], hindleg_r_low: [44, 0, 0], hindleg_l_low: [28, 0, 0], torso: [-48, 0, 26], head: [-30, 0, 22], arm_r: [60, 0, 60], fore_r: [-30, 0, 0], weapon_r: [-40, 0, 0], arm_l: [50, 0, -10], cloak: [-6, 0, 0], root: { p: [0, -9.5, 0] } })]]],
    };
  }
  const dark = kind === 'dark_elf';
  const breathe = { torso: [1.6, 0, 0], head: [-1, 0, 0], arm_r: [1.5, 0, 1.5], arm_l: [1.5, 0, -1.5], cloak: [-3, 0, 0], hair: [-2, 0, 0], root: { p: [0, -0.25, 0] } };
  const step = s => ({ leg_r: [(dark ? 40 : 32) * s, 0, 0], leg_l: [(dark ? -40 : -32) * s, 0, 0], shin_r: [s > 0 ? -8 : -20, 0, 0], shin_l: [s > 0 ? -20 : -8, 0, 0],
    torso: [dark ? -12 : -5, 7 * s, 0], head: [dark ? 9 : 2, -6 * s, 0], arm_r: [(dark ? -20 : -9) * s, 0, 0], arm_l: [(dark ? 20 : 9) * s, 0, 0], cloak: [dark ? -34 : -16, 0, 0], hair: [-12, 0, 0], root: { p: [0, -0.6, 0] } });
  const pass = lift => ({ shin_r: [lift > 0 ? -4 : -56, 0, 0], shin_l: [lift > 0 ? -56 : -4, 0, 0], torso: [dark ? -9 : -3, 0, 0], cloak: [dark ? -26 : -10, 0, 0], hair: [-8, 0, 0], root: { p: [0, 0.6, 0] } });
  const stride = s => ({ leg_r: [56 * s, 0, 0], leg_l: [-56 * s, 0, 0], shin_r: [s > 0 ? -18 : -64, 0, 0], shin_l: [s > 0 ? -64 : -18, 0, 0],
    torso: [dark ? -30 : -20, 10 * s, 0], head: [dark ? 24 : 15, -9 * s, 0],
    arm_r: dark ? [-68, 0, 14] : [-46 * s, 0, 6], arm_l: dark ? [-68, 0, -14] : [46 * s, 0, -6], fore_r: [dark ? -40 : 34, 0, 0], fore_l: [dark ? -40 : 34, 0, 0],
    cloak: [-58, 0, 0], hair: [-36, 0, 0], root: { p: [0, -1.2, 0] } });
  const flight = { leg_r: [4, 0, 0], leg_l: [4, 0, 0], shin_r: [-88, 0, 0], shin_l: [-88, 0, 0], torso: [dark ? -34 : -24, 0, 0], head: [dark ? 26 : 17, 0, 0],
    arm_r: dark ? [-74, 0, 18] : [0, 0, 8], arm_l: dark ? [-74, 0, -18] : [0, 0, -8], fore_r: [dark ? -40 : 46, 0, 0], fore_l: [dark ? -40 : 46, 0, 0], cloak: [-66, 0, 0], hair: [-44, 0, 0], root: { p: [0, 1.6, 0] } };
  const dodge = s => [0.5, false, [[0, f()],
    [0.1, f({ body: [0, 0, 16 * s], torso: [-22, 0, 8 * s], head: [14, 0, -12 * s], leg_r: [34, 0, 6], leg_l: [34, 0, -6], shin_r: [-64, 0, 0], shin_l: [-64, 0, 0], root: { p: [0, -2.8, 0] } })],
    [0.25, f({ body: [0, 0, 38 * s], torso: [-10, 0, 16 * s], head: [6, 0, -24 * s], leg_r: [22, 0, s > 0 ? 36 : 4], leg_l: [22, 0, s > 0 ? -4 : -36], shin_r: [-30, 0, 0], shin_l: [-30, 0, 0], arm_r: [26, 0, 54], arm_l: [26, 0, -54], cloak: [-44, 0, 26 * s], hair: [-24, 0, 20 * s], root: { p: [0, 0.8, 0] } })],
    [0.38, f({ body: [0, 0, 14 * s], torso: [-20, 0, 6 * s], head: [13, 0, -8 * s], leg_r: [38, 0, 8], leg_l: [38, 0, -8], shin_r: [-72, 0, 0], shin_l: [-72, 0, 0], arm_r: [14, 0, 24], arm_l: [14, 0, -24], root: { p: [0, -3, 0] } })], [0.5, f()]]];
  const t = dark ? 0.7 : 0.88;
  const all = {
    idle: [3, true, [[0, f()], [1.5, f(breathe)], [3, f()]]],
    walk: [t, true, [[0, f(step(1))], [t / 4, f(pass(1))], [t / 2, f(step(-1))], [t * 3 / 4, f(pass(-1))], [t, f(step(1))]]],
    run: [0.6, true, [[0, f(stride(1))], [0.15, f(flight)], [0.3, f(stride(-1))], [0.45, f(flight)], [0.6, f(stride(1))]]],
    dodge_l: dodge(1),
    dodge_r: dodge(-1),
    // shot back off the feet, onto the knees, and face down
    death: [0.95, false, [[0, f()],
      [0.18, f({ torso: [28, 0, 0], head: [30, 0, 0], arm_r: [56, 0, 58], arm_l: [56, 0, -58], leg_r: [20, 0, 0], shin_r: [-30, 0, 0], hair: [-20, 0, 0], root: { p: [0, 0.8, 0] } })],
      [0.5, f({ torso: [-18, 0, 6], head: [-26, 0, 0], arm_r: [16, 0, 14], arm_l: [16, 0, -14], leg_r: [44, 0, 0], leg_l: [38, 0, 0], shin_r: [-118, 0, 0], shin_l: [-112, 0, 0], cloak: [-14, 0, 0], root: { p: [0, -6, 0] } })],
      [0.95, f({ body: [-84, 0, 0], torso: [-6, 0, 10], head: [24, 34, 0], arm_r: [128, 0, 30], arm_l: [96, 0, -44], fore_r: [-20, 0, 0], leg_r: [6, 0, 8], leg_l: [-6, 0, -10], shin_r: [-20, 0, 0], shin_l: [-34, 0, 0], cloak: [10, 0, 0], hair: [22, 0, 0], root: { p: [0, -9.6, 0] } })]]],
  };
  if (!dark) {
    const aim = { torso: [3, -34, 0], head: [-2, 30, 0], arm_l: [78, 28, 4], fore_l: [-24, 0, 0], arm_r: [74, 36, 0], fore_r: [24, 0, 0], ...lunge(0.4, 0.5) };
    const drawn = { torso: [8, -42, 0], head: [-5, 38, 0], arm_l: [79, 34, 6], fore_l: [-24, 0, 0], arm_r: [66, 26, 14], fore_r: [116, 0, 0], hair: [-6, 0, 0], ...lunge(0.55, 0.8) };
    const loose = { ...drawn, arm_r: [48, -8, 42], fore_r: [94, 0, 0], torso: [12, -46, 0], hair: [-18, 0, 0], cloak: [-24, 0, 0] };
    // one hard arrow, let go at 0.5
    all.shot = [0.8, false, [[0, f()], [0.18, f(aim)], [0.38, f(drawn)], [0.48, f(drawn)], [0.56, f(loose)], [0.66, f(loose)], [0.8, f()]]];
    // the bow laid flat for five arrows, let go at 0.65
    const flat = p => ({ ...p, weapon_l: [0, 0, 72], torso: [p.torso[0] - 10, p.torso[1] + 14, 0], head: [p.head[0] + 8, p.head[1] - 12, 0] });
    all.fan = [1.1, false, [[0, f()], [0.28, f(flat(aim))], [0.52, f(flat(drawn))], [0.63, f(flat(drawn))], [0.72, f(flat(loose))], [0.88, f(flat(loose))], [1.1, f()]]];
    // springs back, draws in the air and shoots from the top of the hop at 0.5
    const tuck = { leg_r: [68, 0, 0], leg_l: [52, 0, 0], shin_r: [-104, 0, 0], shin_l: [-88, 0, 0], cloak: [-52, 0, 0], hair: [-30, 0, 0] };
    all.hop = [0.9, false, [[0, f()],
      [0.12, f({ torso: [-20, 0, 0], head: [14, 0, 0], leg_r: [38, 0, 0], leg_l: [38, 0, 0], shin_r: [-72, 0, 0], shin_l: [-72, 0, 0], arm_r: [-26, 0, 14], arm_l: [-26, 0, -14], root: { p: [0, -2.6, 0] } })],
      [0.3, f({ ...aim, ...tuck, body: [18, 0, 0], root: { p: [0, 1.8, 0] } })],
      [0.45, f({ ...drawn, ...tuck, body: [28, 0, 0], root: { p: [0, 2.6, 0] } })],
      [0.54, f({ ...loose, ...tuck, body: [32, 0, 0], root: { p: [0, 2.2, 0] } })],
      [0.73, f({ torso: [-16, -10, 0], head: [11, 10, 0], leg_r: [34, 0, 0], leg_l: [28, 0, 0], shin_r: [-64, 0, 0], shin_l: [-56, 0, 0], arm_r: [18, 0, 22], arm_l: [30, 0, -18], root: { p: [0, -2.3, 0] } })], [0.9, f()]]];
    // too close: knee up, and the heel goes into the chest at 0.3
    all.kick = [0.7, false, [[0, f()],
      [0.15, f({ torso: [12, 0, 0], head: [-4, 0, 0], leg_r: [86, 0, 0], shin_r: [-112, 0, 0], leg_l: [-6, 0, 0], shin_l: [-18, 0, 0], arm_r: [20, 0, 36], arm_l: [20, 0, -36] })],
      [0.3, f({ body: [16, 0, 0], torso: [18, 10, 0], head: [-16, -8, 0], leg_r: [96, 0, 0], shin_r: [-6, 0, 0], leg_l: [-12, 0, 0], shin_l: [-12, 0, 0], arm_r: [-18, 0, 52], arm_l: [30, 0, -60], cloak: [-30, 0, 0], hair: [-18, 0, 0] })],
      [0.43, f({ body: [12, 0, 0], torso: [15, 8, 0], head: [-12, -6, 0], leg_r: [84, 0, 0], shin_r: [-20, 0, 0], leg_l: [-10, 0, 0], shin_l: [-14, 0, 0], arm_r: [-10, 0, 44], arm_l: [28, 0, -52], cloak: [-18, 0, 0] })], [0.7, f()]]];
    // aims at the sky; what goes up at 0.8 comes down on the marked ground
    const up = { torso: [34, -28, 0], head: [22, 24, 0], arm_l: [142, 26, 6], fore_l: [-18, 0, 0], arm_r: [128, 30, 0], fore_r: [30, 0, 0], leg_l: [22, 0, 0], shin_l: [-30, 0, 0], leg_r: [-18, 0, 0], shin_r: [-26, 0, 0], root: { p: [0, -1.4, 0] } };
    all.rain = [1.4, false, [[0, f()], [0.35, f(up)],
      [0.66, f({ ...up, torso: [42, -34, 0], arm_r: [118, 22, 12], fore_r: [118, 0, 0], root: { p: [0, -2.2, 0] } })],
      [0.78, f({ ...up, torso: [44, -35, 0], arm_r: [117, 21, 13], fore_r: [120, 0, 0], root: { p: [0, -2.3, 0] } })],
      [0.88, f({ ...up, torso: [48, -38, 0], arm_r: [96, -10, 44], fore_r: [92, 0, 0], hair: [-26, 0, 0], cloak: [-34, 0, 0] })],
      [1.1, f({ ...up, torso: [38, -30, 0], arm_r: [82, -6, 34], fore_r: [70, 0, 0] })], [1.4, f()]]];
  } else {
    // right cut at 0.3, left cut at 0.75, both blades down at 1.25
    all.combo = [1.6, false, [[0, f()],
      [0.18, f({ torso: [-6, -54, 0], head: [4, 42, 0], arm_r: [66, -48, 50], fore_r: [14, 0, 0], arm_l: [36, 0, -6], ...lunge(0.3, 1.2) })],
      [0.3, f({ torso: [-18, 48, 0], head: [10, -38, 0], arm_r: [76, 60, -12], fore_r: [-46, 0, 0], arm_l: [-34, 0, -16], fore_l: [20, 0, 0], cloak: [-34, 0, 0], ...lunge(1.1, 1.6) })],
      [0.55, f({ torso: [-12, 58, 0], head: [8, -44, 0], arm_l: [68, 52, -52], fore_l: [10, 0, 0], arm_r: [26, 44, -14], fore_r: [-20, 0, 0], cloak: [-24, 0, 0], ...lunge(0.6, 1.4) })],
      [0.75, f({ torso: [-20, -50, 0], head: [12, 40, 0], arm_l: [78, -62, 14], fore_l: [-46, 0, 0], arm_r: [-30, 0, 22], fore_r: [18, 0, 0], cloak: [-40, 0, 0], ...lunge(1.2, 1.8) })],
      [1.05, f({ torso: [26, 0, 0], head: [-12, 0, 0], arm_r: [164, 0, 22], arm_l: [164, 0, -22], fore_r: [6, 0, 0], fore_l: [6, 0, 0], leg_r: [30, 0, 0], leg_l: [44, 0, 0], shin_r: [-60, 0, 0], shin_l: [-84, 0, 0], cloak: [-54, 0, 0], hair: [-28, 0, 0], root: { p: [0, 3.2, 0] } })],
      [1.25, f({ torso: [-50, 0, 0], head: [32, 0, 0], arm_r: [42, 26, -14], arm_l: [42, -26, 14], fore_r: [-44, 0, 0], fore_l: [-44, 0, 0], cloak: [-30, 0, 0], hair: [-14, 0, 0], ...lunge(1.3, 3.2) })],
      [1.4, f({ torso: [-45, 0, 0], head: [28, 0, 0], arm_r: [26, 34, -16], arm_l: [26, -34, 16], fore_r: [-32, 0, 0], fore_l: [-32, 0, 0], cloak: [-18, 0, 0], ...lunge(1.2, 2.8) })], [1.6, f()]]];
    // folds into the cloak and is gone; comes up behind with both blades, which land at 1.25
    const curled = { torso: [-52, 0, 0], head: [-18, 0, 0], arm_r: [72, 46, -16], fore_r: [58, 0, 0], arm_l: [72, -46, 16], fore_l: [58, 0, 0], leg_r: [44, 0, 0], shin_r: [-86, 0, 0], leg_l: [52, 0, 0], shin_l: [-96, 0, 0], cloak: [22, 0, 0], root: { p: [0, -6.5, 0] } };
    all.vanish = [1.6, false, [[0, f()], [0.24, f(curled)], [0.98, f(curled)],
      [1.12, f({ torso: [20, 0, 0], head: [-10, 0, 0], arm_r: [152, 0, 24], arm_l: [152, 0, -24], fore_r: [4, 0, 0], fore_l: [4, 0, 0], cloak: [-48, 0, 0], hair: [-26, 0, 0], root: { p: [0, 1.6, 0] } })],
      [1.25, f({ torso: [-44, 0, 0], head: [28, 0, 0], arm_r: [50, 30, -14], arm_l: [50, -30, 14], fore_r: [-42, 0, 0], fore_l: [-42, 0, 0], cloak: [-30, 0, 0], ...lunge(1.2, 2.8) })],
      [1.38, f({ torso: [-38, 0, 0], head: [25, 0, 0], arm_r: [28, 38, -16], arm_l: [28, -38, 16], fore_r: [-30, 0, 0], fore_l: [-30, 0, 0], cloak: [-18, 0, 0], ...lunge(1.1, 2.5) })], [1.6, f()]]];
    // blades crossed before the face, then flung wide as the others step out of it
    all.split = [1.2, false, [[0, f()],
      [0.38, f({ torso: [-24, 0, 0], head: [4, 0, 0], arm_r: [96, 52, -18], fore_r: [52, 0, 0], arm_l: [96, -52, 18], fore_l: [52, 0, 0], root: { p: [0, -2.4, 0] } })],
      [0.6, f({ torso: [26, 0, 0], head: [-24, 0, 0], arm_r: [78, -30, 82], fore_r: [-52, 0, 0], arm_l: [78, 30, -82], fore_l: [-52, 0, 0], cloak: [-58, 0, 0], hair: [-34, 0, 0], root: { p: [0, 2, 0] } })],
      [0.9, f({ torso: [20, 0, 0], head: [-18, 0, 0], arm_r: [64, -24, 72], fore_r: [-40, 0, 0], arm_l: [64, 24, -72], fore_l: [-40, 0, 0], cloak: [-36, 0, 0], hair: [-20, 0, 0], root: { p: [0, 1.2, 0] } })], [1.2, f()]]];
    // sinks almost to the floor, crosses the gap flat out and opens both blades at 0.55
    all.dash = [0.9, false, [[0, f()],
      [0.22, f({ torso: [-44, 0, 0], head: [32, 0, 0], arm_r: [-58, 0, 24], arm_l: [-58, 0, -24], leg_r: [58, 0, 0], shin_r: [-112, 0, 0], leg_l: [66, 0, 0], shin_l: [-120, 0, 0], cloak: [8, 0, 0], root: { p: [0, -5.6, 0] } })],
      [0.36, f({ body: [-38, 0, 0], torso: [-26, 0, 0], head: [48, 0, 0], arm_r: [-92, 0, 18], arm_l: [-92, 0, -18], leg_r: [-44, 0, 0], shin_r: [-20, 0, 0], leg_l: [62, 0, 0], shin_l: [-90, 0, 0], cloak: [-76, 0, 0], hair: [-52, 0, 0], root: { p: [0, -3, 0] } })],
      [0.47, f({ body: [-26, 0, 0], torso: [-20, 0, 0], head: [36, 0, 0], arm_r: [82, 66, -12], fore_r: [30, 0, 0], arm_l: [82, -66, 12], fore_l: [30, 0, 0], leg_r: [-32, 0, 0], shin_r: [-26, 0, 0], leg_l: [58, 0, 0], shin_l: [-84, 0, 0], cloak: [-66, 0, 0], hair: [-44, 0, 0], root: { p: [0, -3, 0] } })],
      [0.57, f({ body: [-8, 0, 0], torso: [-18, 0, 0], head: [16, 0, 0], arm_r: [70, -44, 76], fore_r: [-48, 0, 0], arm_l: [70, 44, -76], fore_l: [-48, 0, 0], cloak: [-48, 0, 0], hair: [-30, 0, 0], ...lunge(1.3, 2.6) })],
      [0.7, f({ torso: [-14, 0, 0], head: [12, 0, 0], arm_r: [46, -50, 82], fore_r: [-40, 0, 0], arm_l: [46, 50, -82], fore_l: [-40, 0, 0], cloak: [-28, 0, 0], ...lunge(1.1, 2) })], [0.9, f()]]];
    // both blades crossed in front of the face, waiting for the blow
    const cross = { torso: [-12, 0, 0], head: [6, 0, 0], arm_r: [104, 50, -14], fore_r: [50, 0, 0], arm_l: [104, -50, 14], fore_l: [50, 0, 0], leg_r: [-10, 0, 6], shin_r: [-28, 0, 0], leg_l: [34, 0, -6], shin_l: [-50, 0, 0], root: { p: [0, -2, 0] } };
    all.guard = [0.9, false, [[0, f()], [0.1, f(cross)], [0.45, f({ ...cross, torso: [-9, 8, 0], root: { p: [0, -2.3, 0] } })], [0.78, f(cross)], [0.9, f()]]];
    // the blow is turned aside and the point is already coming back, landing at 0.25
    all.riposte = [0.75, false, [[0, f(cross)],
      [0.11, f({ torso: [-4, -42, 0], head: [4, 34, 0], arm_r: [30, -20, 34], fore_r: [96, 0, 0], arm_l: [80, -30, -40], fore_l: [10, 0, 0], root: { p: [0, -1.5, 0] } })],
      [0.25, f({ body: [-10, 0, 0], torso: [-26, 40, 0], head: [20, -32, 0], arm_r: [104, 26, -4], fore_r: [-56, 0, 0], weapon_r: [22, 0, 0], arm_l: [-48, 0, -34], fore_l: [-20, 0, 0], cloak: [-44, 0, 0], hair: [-26, 0, 0], ...lunge(1.5, 3) })],
      [0.45, f({ body: [-8, 0, 0], torso: [-22, 34, 0], head: [17, -27, 0], arm_r: [98, 22, -4], fore_r: [-48, 0, 0], weapon_r: [20, 0, 0], arm_l: [-38, 0, -30], cloak: [-26, 0, 0], ...lunge(1.3, 2.5) })], [0.75, f()]]];
    // a hand goes back over the shoulder and three knives leave it at 0.45
    all.knives = [0.9, false, [[0, f()],
      [0.25, f({ torso: [14, -38, 0], head: [-6, 32, 0], arm_r: [156, 0, 46], fore_r: [44, 0, 0], arm_l: [78, 24, -12], fore_l: [-20, 0, 0], ...lunge(-0.3, 0.6) })],
      [0.45, f({ torso: [-22, 34, 0], head: [15, -27, 0], arm_r: [80, 22, -6], fore_r: [-52, 0, 0], arm_l: [-28, 0, -26], cloak: [-32, 0, 0], hair: [-18, 0, 0], ...lunge(1.1, 1.6) })],
      [0.6, f({ torso: [-25, 46, 0], head: [16, -35, 0], arm_r: [26, 38, -12], fore_r: [-32, 0, 0], arm_l: [-34, 0, -28], cloak: [-22, 0, 0], ...lunge(1, 1.5) })], [0.9, f()]]];
    // winds up low, then the arms go out flat (the game turns him round twice)
    const wide = { torso: [-14, 0, 0], head: [10, 0, 0], arm_r: [44, 0, 92], fore_r: [-52, 0, 0], weapon_r: [24, 0, 0], arm_l: [44, 0, -92], fore_l: [-52, 0, 0], weapon_l: [24, 0, 0], cloak: [-70, 0, 0], hair: [-42, 0, 0], root: { p: [0, -1, 0] } };
    all.spin = [1.3, false, [[0, f()],
      [0.26, f({ torso: [-38, -58, 0], head: [24, 46, 0], arm_r: [76, -54, 0], fore_r: [40, 0, 0], arm_l: [56, -34, -10], fore_l: [40, 0, 0], leg_r: [30, 0, 8], shin_r: [-76, 0, 0], leg_l: [44, 0, -8], shin_l: [-86, 0, 0], root: { p: [0, -4.2, 0] } })],
      [0.42, f(wide)], [0.7, f({ ...wide, root: { p: [0, 1.4, 0] } })], [1.0, f(wide)],
      [1.12, f({ torso: [-32, 30, 0], head: [20, -24, 0], arm_r: [30, 40, 30], arm_l: [30, -10, -60], cloak: [-24, 0, 0], ...lunge(0.9, 2.8) })], [1.3, f()]]];
  }
  return all;
}

const ID = text => { const h = crypto.createHash('sha1').update(text).digest('hex'); return `${h.slice(0, 8)}-${h.slice(8, 12)}-4${h.slice(13, 16)}-8${h.slice(17, 20)}-${h.slice(20, 32)}`; };
function uv(paint, w, h) {
  const i = SWATCH.indexOf(paint), x = (i % 4) * 16, y = Math.floor(i / 4) * 16;
  return [x, y, x + Math.max(1, Math.min(16, w)), y + Math.max(1, Math.min(16, h))];
}

function write(kind) {
  const elements = [], groups = [], ids = {};
  const walk = (b) => {
    const uuid = ids[b.name] = ID(kind + ':' + b.name);
    groups.push({ name: b.name, uuid, origin: b.origin, rotation: [0, 0, 0], export: true, visibility: true, color: 0 });
    const children = b.cubes.map((c, n) => {
      const cube = ID(`${kind}:${b.name}:${n}`), [w, h, d] = c.to.map((v, i) => v - c.from[i]);
      const face = (a, z) => ({ uv: uv(c.paint, a, z), texture: 0 });
      elements.push({ name: c.paint, type: 'cube', uuid: cube, from: c.from, to: c.to, origin: b.origin, autouv: 0, box_uv: false,
        faces: { north: face(w, h), east: face(d, h), south: face(w, h), west: face(d, h), up: face(w, d), down: face(w, d) } });
      return cube;
    });
    return { uuid, isOpen: true, children: children.concat(b.children.map(walk)) };
  };
  const outliner = [walk(body(kind))];
  const animations = Object.entries(clips(kind)).map(([name, [length, loop, frames]]) => {
    const moving = new Set(frames.flatMap(([, pose]) => Object.keys(pose)));
    for (const [, pose] of frames) for (const bone of moving)
      if (!pose[bone]) pose[bone] = MOVED.has(bone) ? { p: [0, 0, 0] } : [0, 0, 0];
    const animators = {};
    for (const [time, pose] of frames) for (const [bone, value] of Object.entries(pose)) {
      if (!ids[bone]) throw new Error(kind + ': no bone ' + bone);
      const a = animators[ids[bone]] || (animators[ids[bone]] = { name: bone, type: 'bone', keyframes: [] });
      const moved = MOVED.has(bone);
      const v = moved ? value.p : [-value[0], -value[1], value[2]];
      a.keyframes.push({ channel: moved ? 'position' : 'rotation', data_points: [{ x: v[0], y: v[1], z: v[2] }],
        uuid: ID(`${kind}:${name}:${bone}:${time}`), time, color: -1, interpolation: 'catmullrom' });
    }
    return { uuid: ID(kind + ':' + name), name, loop: loop ? 'loop' : 'once', length, snapping: 20, animators };
  });
  const texture = png(KINDS[kind]);
  fs.writeFileSync(`${TEXTURES}/${kind}.png`, texture);
  const model = { meta: { format_version: '4.10', model_format: 'free', box_uv: false }, name: kind, resolution: { width: 64, height: 64 },
    elements, outliner: null, animations,
    textures: [{ name: `${kind}.png`, id: '0', uuid: ID(kind + ':texture'), width: 64, height: 64, uv_width: 64, uv_height: 64, source: 'data:image/png;base64,' + texture.toString('base64') }] };
  const inline = n => typeof n === 'string' ? n : { ...groups.find(g => g.uuid === n.uuid), isOpen: true, children: n.children.map(inline) };
  model.outliner = outliner.map(inline);
  const json = JSON.stringify(model);
  fs.writeFileSync(`${MODELS}/${kind}.bbmodel`, json);
  fs.writeFileSync(`models/blockbench/${kind}.bbmodel`, json);
  console.log(kind, elements.length, 'cubes', animations.map(a => a.name).join(' '));
}

Object.keys(KINDS).forEach(write);
