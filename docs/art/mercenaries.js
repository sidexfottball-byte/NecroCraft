// The four hired hunters: one humanoid skeleton, a set of gear and clips for each class, and a 64x64 palette texture.
// The files are written as Blockbench itself saves them (x and y turns negated), so what web Blockbench shows is what the
// game shows. Run: node docs/art/mercenaries.js   (safe to run again)
const fs = require('fs'), zlib = require('zlib'), crypto = require('crypto');
const MODELS = 'src/main/resources/assets/necrocraft/models/entity';
const TEXTURES = 'src/main/resources/assets/necrocraft/textures/entity';

// ---------------------------------------------------------------- palette
const SWATCH = ['skin', 'cloth', 'armour', 'trim', 'leather', 'metal', 'dark', 'wood', 'glow', 'hair', 'edge', 'pants'];
const COMMON = { skin: '#c99a76', metal: '#aab2bd', dark: '#1d1c22', wood: '#6b4a2f', leather: '#59402e', edge: '#e6ecf2' };
const CLASSES = {
  guard: { cloth: '#31507a', armour: '#8a929e', trim: '#c9a24a', glow: '#ffd36b', hair: '#4a3020', pants: '#2c3242' },
  mage: { cloth: '#4a2b73', armour: '#33224f', trim: '#c7a0ff', glow: '#b97cff', hair: '#d8d4e0', pants: '#241a38' },
  healer: { cloth: '#e3dfd0', armour: '#b9b29c', trim: '#5fbf7a', glow: '#8dffb0', hair: '#c9a060', pants: '#6d6a58' },
  assassin: { cloth: '#26262e', armour: '#38333d', trim: '#a8313c', glow: '#ff5560', hair: '#15141a', pants: '#1c1c22' },
  archer: { cloth: '#2f5233', armour: '#4c6b3a', trim: '#b98a4a', glow: '#e8ff8a', hair: '#8a5a2a', pants: '#37402c' },
  berserk: { cloth: '#6e2a22', armour: '#8c7a68', trim: '#d0c7b8', glow: '#ff7a30', hair: '#b4541e', pants: '#3a2620' },
  alchemist: { cloth: '#6b5a2a', armour: '#4d4a3a', trim: '#d4b25a', glow: '#7fe05a', hair: '#e8e2d0', pants: '#2e2a22' },
};

function png(colors) {
  const size = 64, raw = Buffer.alloc((size * 4 + 1) * size);
  let seed = 7;
  const noise = () => ((seed = (seed * 1103515245 + 12345) & 0x7fffffff) >> 16) % 15 - 7;
  for (let y = 0; y < size; y++) for (let x = 0; x < size; x++) {
    const name = SWATCH[Math.floor(y / 16) * 4 + Math.floor(x / 16)], hex = name && colors[name];
    const at = y * (size * 4 + 1) + 1 + x * 4;
    if (!hex) continue;
    // lighter at the top of a swatch, darker at the bottom, with a grain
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

// ---------------------------------------------------------------- the body
const box = (x1, y1, z1, x2, y2, z2, paint, extra) => ({ from: [x1, y1, z1], to: [x2, y2, z2], paint, ...extra });
const bone = (name, origin, cubes = [], children = []) => ({ name, origin, cubes, children });

/** The hunter faces -Z; its right hand is at +X. */
function body(kind) {
  const chest = [box(-4, 12, -2, 4, 24, 2, 'cloth'), box(-4.2, 12, -2.2, 4.2, 14, 2.2, 'leather'), box(-1, 12.2, -2.5, 1, 13.8, -2, 'trim')];
  const head = [box(-4, 24, -4, 4, 32, 4, 'skin'), box(-2.6, 27, -4.1, -1.2, 28, -4, 'dark'), box(1.2, 27, -4.1, 2.6, 28, -4, 'dark')];
  const arm = side => [box(side > 0 ? 4 : -7, 17, -1.5, side > 0 ? 7 : -4, 23.5, 1.5, 'cloth')];
  const fore = side => [box(side > 0 ? 4.1 : -6.9, 11.5, -1.4, side > 0 ? 6.9 : -4.1, 17, 1.4, 'skin'),
    box(side > 0 ? 3.9 : -7.1, 12.5, -1.6, side > 0 ? 7.1 : -3.9, 15.5, 1.6, 'leather')];
  const thigh = side => [box(side > 0 ? 0.2 : -3.8, 6, -1.8, side > 0 ? 3.8 : -0.2, 12, 1.8, 'pants')];
  const shin = side => [box(side > 0 ? 0.3 : -3.7, 0, -1.7, side > 0 ? 3.7 : -0.3, 6, 1.7, 'pants'),
    box(side > 0 ? 0.1 : -3.9, 0, -2.3, side > 0 ? 3.9 : -0.1, 3, 1.9, 'leather')];
  const right = [], left = [], extra = [], cloak = [];
  const hand = 5.5, grip = 12;
  if (kind === 'guard') {
    chest.push(box(-4.5, 16, -2.7, 4.5, 23.5, 2.7, 'armour'), box(-0.8, 17, -3, 0.8, 23, -2.7, 'trim'));
    head.push(box(-4.4, 29, -4.4, 4.4, 32.6, 4.4, 'armour'), box(-4.4, 25, -0.5, -4, 29, 4.4, 'armour'), box(4, 25, -0.5, 4.4, 29, 4.4, 'armour'),
      box(-4.4, 25, 4, 4.4, 29, 4.4, 'armour'), box(-0.6, 26, -4.7, 0.6, 30, -4.4, 'armour'), box(-0.5, 32.6, -3, 0.5, 34, 3, 'trim'));
    for (const s of [1, -1]) (s > 0 ? extra : extra).length;
    right.push(box(hand - 0.7, grip - 1, -1.5, hand + 0.7, grip + 1, 2.5, 'leather'), box(hand - 2, grip - 0.6, -2.3, hand + 2, grip + 0.6, -1.5, 'trim'),
      box(hand - 0.5, grip - 1.2, -13, hand + 0.5, grip + 1.2, -2.3, 'edge'), box(hand - 0.3, grip - 0.6, -15, hand + 0.3, grip + 0.6, -13, 'edge'));
    left.push(box(-10, 8, -4.6, -2, 21, -3.4, 'armour'), box(-9, 7, -4.5, -3, 8, -3.5, 'armour'), box(-10.2, 19.8, -4.9, -1.8, 21.2, -3.3, 'trim'),
      box(-7, 11, -5.2, -5, 18, -4.6, 'trim'), box(-6.6, 13.5, -5.6, -5.4, 15.5, -5.2, 'glow'));
  } else if (kind === 'mage') {
    chest.push(box(-4.3, 8, -2.4, 4.3, 12, 2.4, 'cloth'), box(-0.7, 8, -2.6, 0.7, 24, -2.2, 'trim'), box(-1.2, 20, -3, 1.2, 22.4, -2.4, 'glow'));
    head.push(box(-4.6, 31, -4.6, 4.6, 32.6, 4.6, 'armour'), box(-3.2, 32.6, -3.2, 3.2, 35, 3.2, 'cloth'), box(-2, 35, -1.4, 2, 37.5, 2.6, 'cloth'),
      box(-1, 37.5, 1, 1, 39, 4, 'cloth'), box(-4.6, 31, -4.9, 4.6, 31.8, -4.6, 'trim'), box(-4.3, 22, 1, 4.3, 31, 4.6, 'hair'));
    right.push(box(hand - 0.6, 0, -0.6, hand + 0.6, 30, 0.6, 'wood'), box(hand - 2, 29, -2, hand + 2, 30, 2, 'trim'),
      box(hand - 1.6, 31, -1.6, hand + 1.6, 34.2, 1.6, 'glow'), box(hand - 2.4, 30, -0.4, hand - 1.8, 33.5, 0.4, 'trim'), box(hand + 1.8, 30, -0.4, hand + 2.4, 33.5, 0.4, 'trim'));
    cloak.push(box(-4.4, 9, 2.4, 4.4, 23.5, 3.2, 'armour'));
  } else if (kind === 'healer') {
    chest.push(box(-4.3, 7, -2.4, 4.3, 12, 2.4, 'cloth'), box(-3, 7, -2.6, -1.8, 24, -2.2, 'trim'), box(1.8, 7, -2.6, 3, 24, -2.2, 'trim'),
      box(-0.5, 17, -2.6, 0.5, 21, -2.2, 'glow'), box(-1.5, 18.5, -2.6, 1.5, 19.5, -2.2, 'glow'));
    head.push(box(-4.5, 30, -4.5, 4.5, 32.7, 4.5, 'cloth'), box(-4.5, 23.5, -3.4, -4, 30, 4.5, 'cloth'), box(4, 23.5, -3.4, 4.5, 30, 4.5, 'cloth'),
      box(-4.5, 23.5, 4, 4.5, 30, 4.5, 'cloth'), box(-4.6, 29.4, -4.6, 4.6, 30, -4, 'trim'), box(-2, 32.7, -2, 2, 33.2, 2, 'trim'));
    right.push(box(hand - 0.6, 3, -0.6, hand + 0.6, 26, 0.6, 'wood'), box(hand - 2.6, 25.4, -0.6, hand + 2.6, 26.4, 0.6, 'metal'),
      box(hand - 2.6, 26.4, -0.6, hand - 1.6, 30, 0.6, 'metal'), box(hand + 1.6, 26.4, -0.6, hand + 2.6, 30, 0.6, 'metal'), box(hand - 0.9, 27.2, -0.9, hand + 0.9, 29, 0.9, 'glow'));
    left.push(box(-7.6, 8.5, -2, -4.2, 11.6, 1.6, 'leather'), box(-7, 11.6, -1, -4.8, 12.2, 0.6, 'trim'));
  } else if (kind === 'archer') {
    chest.push(box(-4.2, 14, -2.4, 4.2, 22, 2.4, 'armour'), box(-3.4, 14.5, -2.7, -2.2, 23.5, -2.4, 'leather'), box(1.4, 14, 2.4, 4.4, 26, 5, 'leather'),
      box(1.9, 26, 2.9, 2.5, 29, 3.5, 'trim'), box(3.3, 26, 3.9, 3.9, 28.5, 4.5, 'trim'), box(2.6, 26, 3.4, 3.2, 29.5, 4, 'edge'));
    head.push(box(-4.4, 29.6, -4.4, 4.4, 32.8, 4.6, 'armour'), box(-4.4, 24, 0, -4, 29.6, 4.6, 'armour'), box(4, 24, 0, 4.4, 29.6, 4.6, 'armour'),
      box(-4.4, 24, 4, 4.4, 29.6, 4.6, 'armour'), box(3.6, 32.8, -1, 4.4, 36, 2, 'glow'));
    // the bow lies along the hand's Z, so that it stands upright when the arm is stretched forward
    left.push(box(-hand - 0.5, grip - 0.6, -7, -hand + 0.5, grip + 0.6, 7, 'wood'), box(-hand - 0.45, grip, -9.5, -hand + 0.45, grip + 1.6, -7, 'trim'),
      box(-hand - 0.45, grip, 7, -hand + 0.45, grip + 1.6, 9.5, 'trim'), box(-hand - 0.12, grip + 1.6, -9, -hand + 0.12, grip + 1.9, 9, 'edge'));
  } else if (kind === 'berserk') {
    chest.push(box(-5, 17, -2.8, 5, 24.2, 2.8, 'skin'), box(-5.4, 21.5, -3.2, 5.4, 24.6, 3.2, 'armour'), box(-4.6, 12, -2.5, 4.6, 15, 2.5, 'leather'),
      box(-1.2, 12.3, -3, 1.2, 14.7, -2.5, 'metal'), box(-0.6, 17, -3, 0.6, 22, -2.8, 'cloth'));
    head.push(box(-4.3, 30, -4.3, 4.3, 32.8, 4.3, 'metal'), box(-6.6, 29.6, -0.8, -4.3, 31, 0.8, 'trim'), box(-7, 31, -0.7, -5.6, 34.5, 0.7, 'trim'),
      box(4.3, 29.6, -0.8, 6.6, 31, 0.8, 'trim'), box(5.6, 31, -0.7, 7, 34.5, 0.7, 'trim'), box(-3.4, 22.5, -4.6, 3.4, 26.5, -4, 'hair'), box(-4.2, 24, 2, 4.2, 30, 4.5, 'hair'));
    right.push(box(hand - 0.6, grip - 0.6, -16, hand + 0.6, grip + 0.6, 4, 'wood'), box(hand - 0.7, grip - 5.5, -16, hand + 0.7, grip + 5.5, -11, 'metal'),
      box(hand - 0.4, grip - 7, -15.5, hand + 0.4, grip - 5.5, -11.5, 'edge'), box(hand - 0.4, grip + 5.5, -15.5, hand + 0.4, grip + 7, -11.5, 'edge'),
      box(hand - 0.9, grip - 0.9, -11.4, hand + 0.9, grip + 0.9, -10.6, 'trim'));
  } else if (kind === 'alchemist') {
    chest.push(box(-4.3, 9, -2.4, 4.3, 12, 2.4, 'cloth'), box(-4.4, 14, -2.6, 4.4, 15.4, 2.6, 'leather'), box(-3.8, 11.6, -3.4, -2.2, 14, -2.6, 'glow'),
      box(-0.8, 11.6, -3.4, 0.8, 14, -2.6, 'trim'), box(2.2, 11.6, -3.4, 3.8, 14, -2.6, 'glow'), box(-3.8, 13, 2.4, 3.8, 23, 5.6, 'leather'),
      box(-2.8, 23, 3, -0.8, 26, 5, 'glow'), box(0.8, 23, 3, 2.8, 25, 5, 'trim'));
    head.push(box(-5.6, 31, -5.6, 5.6, 31.8, 5.6, 'armour'), box(-3.6, 31.8, -3.6, 3.6, 35, 3.6, 'armour'), box(-3.7, 31.8, -3.7, 3.7, 32.8, 3.7, 'trim'),
      box(-3.2, 26.4, -4.6, -0.8, 28.8, -4, 'trim'), box(0.8, 26.4, -4.6, 3.2, 28.8, -4, 'trim'), box(-2.6, 27, -4.8, -1.4, 28.2, -4.6, 'glow'), box(1.4, 27, -4.8, 2.6, 28.2, -4.6, 'glow'));
    right.push(box(hand - 1.4, grip - 4.2, -1.4, hand + 1.4, grip - 1.2, 1.4, 'glow'), box(hand - 0.6, grip - 1.2, -0.6, hand + 0.6, grip + 0.6, 0.6, 'edge'),
      box(hand - 0.7, grip + 0.6, -0.7, hand + 0.7, grip + 1.4, 0.7, 'wood'));
  } else {
    chest.push(box(-4.3, 16, -2.5, 4.3, 23, 2.5, 'armour'), box(-4.4, 21.5, -2.7, 4.4, 23, 2.7, 'trim'), box(-3.6, 15, -2.8, -1.6, 17, -2.4, 'leather'));
    head.push(box(-4.5, 30.2, -4.6, 4.5, 32.7, 4.5, 'cloth'), box(-4.5, 23.8, -2.8, -4, 30.2, 4.5, 'cloth'), box(4, 23.8, -2.8, 4.5, 30.2, 4.5, 'cloth'),
      box(-4.5, 23.8, 4, 4.5, 30.2, 4.5, 'cloth'), box(-4.2, 24, -4.3, 4.2, 26.4, -4, 'trim'), box(-2.6, 27, -4.2, -1.2, 28, -4.1, 'glow'), box(1.2, 27, -4.2, 2.6, 28, -4.1, 'glow'));
    const dagger = x => [box(x - 0.6, grip - 1, -1, x + 0.6, grip + 1, 2, 'dark'), box(x - 1.4, grip - 0.5, -1.7, x + 1.4, grip + 0.5, -1, 'trim'),
      box(x - 0.35, grip - 0.9, -7, x + 0.35, grip + 0.9, -1.7, 'edge'), box(x - 0.2, grip - 0.4, -8.6, x + 0.2, grip + 0.4, -7, 'edge')];
    right.push(...dagger(hand));
    left.push(...dagger(-hand));
    cloak.push(box(-4.3, 11, 2.5, 4.3, 23.5, 3.1, 'cloth'));
  }
  return bone('root', [0, 0, 0], [], [
    bone('leg_r', [2, 12, 0], thigh(1), [bone('shin_r', [2, 6, 0], shin(1))]),
    bone('leg_l', [-2, 12, 0], thigh(-1), [bone('shin_l', [-2, 6, 0], shin(-1))]),
    bone('torso', [0, 12, 0], chest, [
      bone('head', [0, 24, 0], head),
      bone('cloak', [0, 23, 2.6], cloak),
      bone('arm_r', [5, 22, 0], arm(1), [bone('fore_r', [5.5, 17, 0], fore(1), [bone('weapon_r', [5.5, 12, 0], right)])]),
      bone('arm_l', [-5, 22, 0], arm(-1), [bone('fore_l', [-5.5, 17, 0], fore(-1), [bone('weapon_l', [-5.5, 12, 0], left)])]),
    ]),
  ]);
}

// ---------------------------------------------------------------- clips
// Turns are given as the game applies them: +x swings a hanging limb forward and leans the trunk back;
// +y turns towards the left hand; +z lifts the right arm out sideways. [x,y,z] turns, {p} moves.
const stance = {
  guard: { arm_r: [28, 0, 6], fore_r: [40, 0, 0], weapon_r: [-35, 0, 0], arm_l: [30, -12, -6], fore_l: [42, 0, 0], weapon_l: [-72, 12, 0], leg_l: [10, 0, -3], shin_l: [-12, 0, 0], leg_r: [-8, 0, 3], shin_r: [-6, 0, 0], torso: [-5, -8, 0], head: [3, 8, 0] },
  mage: { arm_r: [22, 0, 9], fore_r: [50, 0, 0], weapon_r: [-72, 0, -6], arm_l: [8, 0, -10], fore_l: [28, 0, 0], torso: [-2, -6, 0], head: [2, 6, 0], cloak: [-4, 0, 0] },
  healer: { arm_r: [20, 0, 7], fore_r: [55, 0, 0], weapon_r: [-75, 0, 0], arm_l: [30, 18, -6], fore_l: [70, 0, 0], weapon_l: [-100, 0, 0], torso: [-2, 0, 0] },
  assassin: { arm_r: [-6, 0, 20], fore_r: [52, 0, 0], weapon_r: [-20, 0, 0], arm_l: [-6, 0, -20], fore_l: [52, 0, 0], weapon_l: [-20, 0, 0], torso: [-16, 0, 0], head: [14, 0, 0], leg_r: [24, 0, 4], shin_r: [-38, 0, 0], leg_l: [-4, 0, -4], shin_l: [-30, 0, 0], root: { p: [0, -1.4, 0] }, cloak: [-14, 0, 0] },
  archer: { arm_l: [16, 0, -8], fore_l: [24, 0, 0], arm_r: [6, 0, 9], fore_r: [18, 0, 0], torso: [-3, -10, 0], head: [2, 10, 0], leg_l: [8, 0, -3], shin_l: [-8, 0, 0], leg_r: [-8, 0, 3], shin_r: [-4, 0, 0] },
  berserk: { arm_r: [30, 0, 20], fore_r: [50, 0, 0], weapon_r: [28, 0, 0], arm_l: [12, 0, -22], fore_l: [34, 0, 0], torso: [-10, -6, 0], head: [8, 6, 0], leg_r: [6, 0, 8], shin_r: [-18, 0, 0], leg_l: [12, 0, -8], shin_l: [-22, 0, 0], root: { p: [0, -0.8, 0] } },
  alchemist: { arm_r: [14, 0, 10], fore_r: [46, 0, 0], arm_l: [8, 0, -9], fore_l: [20, 0, 0], torso: [-7, 0, 0], head: [6, 0, 0] },
};
const add = (a = [0, 0, 0], b = [0, 0, 0]) => a.map((v, i) => v + b[i]);
/** A frame: the class stance with these changes on top. A change replaces nothing, it adds. */
function frame(kind, changes = {}) {
  const base = stance[kind], out = {};
  for (const name of new Set([...Object.keys(base), ...Object.keys(changes)])) {
    const b = base[name], c = changes[name];
    if (name === 'root') { out.root = { p: add(b && b.p, c && c.p) }; continue; }
    out[name] = add(b, c);
  }
  return out;
}

function clips(kind) {
  const f = changes => frame(kind, changes);
  const breathe = { torso: [1.6, 0, 0], head: [-1, 0, 0], arm_r: [1.5, 0, 1.5], arm_l: [1.5, 0, -1.5], cloak: [-3, 0, 0], root: { p: [0, -0.25, 0] } };
  const step = (s, bend) => ({ leg_r: [32 * s, 0, 0], leg_l: [-32 * s, 0, 0], shin_r: [s > 0 ? -8 : bend, 0, 0], shin_l: [s > 0 ? bend : -8, 0, 0],
    torso: [-5, 6 * s, 0], head: [2, -5 * s, 0], arm_r: [kind === 'assassin' ? -14 * s : -7 * s, 0, 0], arm_l: [kind === 'assassin' ? 14 * s : 7 * s, 0, 0], cloak: [-14, 0, 0], root: { p: [0, -0.6, 0] } });
  const pass = lift => ({ leg_r: [0, 0, 0], shin_r: [lift > 0 ? -4 : -52, 0, 0], shin_l: [lift > 0 ? -52 : -4, 0, 0], torso: [-3, 0, 0], cloak: [-9, 0, 0], root: { p: [0, 0.5, 0] } });
  const all = {
    idle: [3, true, [[0, f()], [1.5, f(breathe)], [3, f()]]],
    walk: [0.9, true, [[0, f(step(1, -18))], [0.225, f(pass(1))], [0.45, f(step(-1, -18))], [0.675, f(pass(-1))], [0.9, f(step(1, -18))]]],
  };
  // on a chair or bench: thighs forward, knees bent, hips dropped onto the seat (tavern residents ride a seat entity)
  const seated = extra => {
    const base = stance[kind], out = {};
    const target = { leg_r: [88, 0, 5], leg_l: [88, 0, -5], shin_r: [-84, 0, 0], shin_l: [-84, 0, 0], torso: [0, 0, 0], head: [0, 0, 0] };
    for (const [b, v] of Object.entries(target)) out[b] = v.map((x, i) => x - (base[b] || [0, 0, 0])[i]);
    out.arm_r = [24, 0, 0]; out.arm_l = [24, 0, 0];
    if (base.fore_r) out.fore_r = [36, 0, 0];
    if (base.fore_l) out.fore_l = [36, 0, 0];
    out.root = { p: [0, -8.6 - (base.root ? base.root.p[1] : 0), 0] };
    for (const [b, v] of Object.entries(extra || {})) out[b] = add(out[b], v);
    return f(out);
  };
  all.sit = [3, true, [[0, seated()], [1.5, seated({ torso: [1.4, 0, 0], head: [-1.2, 0, 0] })], [3, seated()]]];
  const lunge = (d, deep) => ({ leg_r: [-22 * d, 0, 0], leg_l: [30 * d, 0, 0], shin_l: [-26 * d, 0, 0], shin_r: [-10 * d, 0, 0], root: { p: [0, -deep, 0] } });
  if (kind === 'guard') {
    // the shield rush: it sinks behind the shield, then drives the whole body through it
    all.attack = [1.0, false, [[0, f()],
      [0.25, f({ torso: [-4, -28, 0], head: [0, 22, 0], arm_l: [-12, 14, 4], fore_l: [34, 0, 0], weapon_l: [-20, 0, 0], arm_r: [-20, 0, 10], ...lunge(0.4, 1.6) })],
      [0.45, f({ torso: [-20, 34, 0], head: [12, -26, 0], arm_l: [46, -10, -4], fore_l: [-30, 0, 0], weapon_l: [-14, -10, 0], arm_r: [-34, 0, 16], ...lunge(1.1, 2) })],
      [0.6, f({ torso: [-18, 30, 0], head: [10, -22, 0], arm_l: [42, -10, -4], fore_l: [-24, 0, 0], weapon_l: [-12, -8, 0], arm_r: [-30, 0, 14], ...lunge(1, 1.8) })],
      [1.0, f()]]];
    // the overhead cut
    all.attack2 = [1.0, false, [[0, f()],
      [0.32, f({ torso: [14, -30, 0], head: [-8, 22, 0], arm_r: [105, 0, 22], fore_r: [0, 0, 0], weapon_r: [0, 0, 0], arm_l: [8, 16, -8], ...lunge(-0.3, 0.4) })],
      [0.48, f({ torso: [-22, 26, 0], head: [12, -18, 0], arm_r: [34, 14, -8], fore_r: [-30, 0, 0], weapon_r: [-45, 0, 0], arm_l: [-24, -8, -12], ...lunge(1, 1.8) })],
      [0.66, f({ torso: [-24, 34, 0], head: [13, -24, 0], arm_r: [-4, 20, -14], fore_r: [-26, 0, 0], weapon_r: [-24, 0, 0], arm_l: [-24, -8, -12], ...lunge(0.9, 1.6) })],
      [1.0, f()]]];
  } else if (kind === 'mage') {
    // gathers the bolt high over the staff, then throws it forward with the free hand following
    all.attack = [1.3, false, [[0, f()],
      [0.4, f({ torso: [8, -24, 0], head: [-6, 18, 0], arm_r: [50, 0, 16], fore_r: [-10, 0, 0], weapon_r: [-50, 0, 8], arm_l: [70, 28, -4], fore_l: [52, 0, 0], cloak: [-10, 0, 0], root: { p: [0, 0.5, 0] } })],
      [0.66, f({ torso: [11, -30, 0], head: [-8, 22, 0], arm_r: [58, 0, 18], fore_r: [-14, 0, 0], weapon_r: [-50, 0, 10], arm_l: [80, 36, -4], fore_l: [60, 0, 0], cloak: [-16, 0, 0], root: { p: [0, 0.9, 0] } })],
      [0.8, f({ torso: [-16, 22, 0], head: [9, -16, 0], arm_r: [62, 8, -4], fore_r: [-40, 0, 0], weapon_r: [-77, 0, 0], arm_l: [74, -14, -14], fore_l: [-10, 0, 0], cloak: [-30, 0, 0], ...lunge(0.8, 1.2) })],
      [1.02, f({ torso: [-12, 18, 0], head: [7, -13, 0], arm_r: [50, 6, -4], fore_r: [-34, 0, 0], weapon_r: [-61, 0, 0], arm_l: [60, -10, -12], cloak: [-18, 0, 0], ...lunge(0.6, 0.9) })],
      [1.3, f()]]];
  } else if (kind === 'healer') {
    // raises the staff and the open hand to the sky, holds the blessing, and lets it fall
    all.attack = [1.5, false, [[0, f()],
      [0.3, f({ torso: [-14, 0, 0], head: [-14, 0, 0], arm_r: [20, 0, -4], fore_r: [30, 0, 0], weapon_r: [-50, 0, 0], arm_l: [6, 16, 6], fore_l: [18, 0, 0], ...lunge(0.2, 1.4) })],
      [0.75, f({ torso: [12, 0, 0], head: [18, 0, 0], arm_r: [70, 0, 14], fore_r: [-35, 0, 0], weapon_r: [-35, 0, 0], arm_l: [104, -26, -24], fore_l: [-42, 0, 0], weapon_l: [-12, 0, 0], cloak: [-20, 0, 0], root: { p: [0, 1.1, 0] } })],
      [1.05, f({ torso: [14, 0, 0], head: [20, 0, 0], arm_r: [76, 0, 16], fore_r: [-36, 0, 0], weapon_r: [-42, 0, 0], arm_l: [110, -30, -28], fore_l: [-46, 0, 0], weapon_l: [-12, 0, 0], cloak: [-24, 0, 0], root: { p: [0, 1.3, 0] } })],
      [1.5, f()]]];
  } else if (kind === 'archer') {
    // turned side on, the bow arm straight out, the string drawn to the cheek and let go at 0.65
    const aim = { torso: [3, -34, 0], head: [-2, 30, 0], arm_l: [78, 28, 4], fore_l: [-24, 0, 0], arm_r: [74, 36, 0], fore_r: [24, 0, 0], ...lunge(0.4, 0.5) };
    const drawn = { torso: [6, -40, 0], head: [-4, 36, 0], arm_l: [78, 34, 6], fore_l: [-24, 0, 0], arm_r: [66, 26, 12], fore_r: [112, 0, 0], ...lunge(0.5, 0.7) };
    const loose = { ...drawn, arm_r: [50, -4, 36], fore_r: [96, 0, 0], torso: [8, -42, 0] };
    all.attack = [1.1, false, [[0, f()], [0.3, f(aim)], [0.55, f(drawn)], [0.64, f(drawn)], [0.72, f(loose)], [0.85, f(loose)], [1.1, f()]]];
    all.attack2 = [1.4, false, [[0, f()], [0.3, f(aim)], [0.58, f(drawn)], [0.68, f(loose)], [0.82, f(drawn)], [0.93, f(loose)], [1.07, f(drawn)], [1.18, f(loose)], [1.4, f()]]];
  } else if (kind === 'berserk') {
    // the axe wound back past the shoulder and swung flat through, landing at 0.45
    all.attack = [1.0, false, [[0, f()],
      [0.3, f({ torso: [8, -50, 0], head: [-6, 42, 0], arm_r: [62, -40, 42], fore_r: [10, 0, 0], weapon_r: [-132, 0, 0], arm_l: [56, -30, 0], ...lunge(-0.3, 0.8) })],
      [0.45, f({ torso: [-16, 24, 0], head: [10, -18, 0], arm_r: [58, 24, 6], fore_r: [-34, 0, 0], weapon_r: [-122, 0, 0], arm_l: [30, 20, -10], ...lunge(1, 1.8) })],
      [0.62, f({ torso: [-18, 56, 0], head: [10, -44, 0], arm_r: [40, 56, -10], fore_r: [-30, 0, 0], weapon_r: [-108, 0, 0], arm_l: [-20, 0, -30], ...lunge(1, 1.6) })],
      [1.0, f()]]];
    // coming down from the leap: the axe from high over the head into the ground at 0.25
    all.attack2 = [0.9, false, [[0, f({ torso: [18, 0, 0], head: [-8, 0, 0], arm_r: [140, 0, 4], arm_l: [140, 0, -4], fore_r: [-20, 0, 0], fore_l: [-10, 0, 0], weapon_r: [-96, 0, 0] })],
      [0.25, f({ torso: [-44, 0, 0], head: [30, 0, 0], arm_r: [42, 0, -12], arm_l: [70, 0, 14], fore_r: [-30, 0, 0], weapon_r: [-142, 0, 0], ...lunge(1, 3.2) })],
      [0.55, f({ torso: [-40, 0, 0], head: [28, 0, 0], arm_r: [40, 0, -12], arm_l: [62, 0, 12], fore_r: [-30, 0, 0], weapon_r: [-138, 0, 0], ...lunge(1, 3) })],
      [0.9, f()]]];
  } else if (kind === 'alchemist') {
    // the flask taken back behind the ear and lobbed over the top, leaving the hand at 0.6
    all.attack = [1.1, false, [[0, f()],
      [0.4, f({ torso: [14, -36, 0], head: [-8, 30, 0], arm_r: [150, 0, 36], fore_r: [44, 0, 0], arm_l: [78, 26, -10], fore_l: [6, 0, 0], ...lunge(-0.3, 0.5) })],
      [0.6, f({ torso: [-18, 26, 0], head: [12, -20, 0], arm_r: [84, 0, 4], fore_r: [-44, 0, 0], arm_l: [-20, 0, -20], ...lunge(1, 1.4) })],
      [0.75, f({ torso: [-22, 34, 0], head: [14, -26, 0], arm_r: [30, 16, -8], fore_r: [-30, 0, 0], arm_l: [-28, 0, -22], ...lunge(0.9, 1.3) })],
      [1.1, f()]]];
  } else {
    // two cuts in one rush: the right hand sweeps across, the left drives up from below
    all.attack = [0.8, false, [[0, f()],
      [0.16, f({ torso: [-6, -42, 0], head: [4, 34, 0], arm_r: [56, -38, 40], fore_r: [16, 0, 0], arm_l: [34, 0, -6], ...lunge(0.3, 1.2) })],
      [0.32, f({ torso: [-16, 40, 0], head: [10, -30, 0], arm_r: [70, 52, -10], fore_r: [-38, 0, 0], arm_l: [-30, 0, -14], fore_l: [20, 0, 0], ...lunge(1.1, 1.4) })],
      [0.46, f({ torso: [-18, 48, 0], head: [10, -36, 0], arm_r: [40, 56, -12], fore_r: [-30, 0, 0], arm_l: [-40, 0, -16], fore_l: [30, 0, 0], ...lunge(1, 1.4) })],
      [0.58, f({ torso: [2, -36, 0], head: [2, 28, 0], arm_l: [92, -30, 4], fore_l: [-18, 0, 0], weapon_l: [-10, 0, 0], arm_r: [-26, 0, 8], ...lunge(1.2, 0.8) })],
      [0.8, f()]]];
  }
  return all;
}

// ---------------------------------------------------------------- writing
const ID = text => { const h = crypto.createHash('sha1').update(text).digest('hex'); return `${h.slice(0, 8)}-${h.slice(8, 12)}-4${h.slice(13, 16)}-8${h.slice(17, 20)}-${h.slice(20, 32)}`; };

function uv(paint, w, h) {
  const i = SWATCH.indexOf(paint), x = (i % 4) * 16, y = Math.floor(i / 4) * 16;
  return [x, y, x + Math.max(1, Math.min(16, w)), y + Math.max(1, Math.min(16, h))];
}

function write(kind) {
  const elements = [], groups = [], ids = {};
  const walk = (b, path) => {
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
    const animators = {};
    for (const [time, pose] of frames) for (const [bone, value] of Object.entries(pose)) {
      const a = animators[ids[bone]] || (animators[ids[bone]] = { name: bone, type: 'bone', keyframes: [] });
      const moved = bone === 'root';
      const v = moved ? value.p : [-value[0], -value[1], value[2]];
      a.keyframes.push({ channel: moved ? 'position' : 'rotation', data_points: [{ x: v[0], y: v[1], z: v[2] }],
        uuid: ID(`${kind}:${name}:${bone}:${time}`), time, color: -1, interpolation: 'catmullrom' });
    }
    return { uuid: ID(kind + ':' + name), name, loop: loop ? 'loop' : 'once', length, snapping: 20, animators };
  });
  const texture = png({ ...COMMON, ...CLASSES[kind] });
  fs.writeFileSync(`${TEXTURES}/merc_${kind}.png`, texture);
  const model = { meta: { format_version: '4.10', model_format: 'free', box_uv: false }, name: `merc_${kind}`, resolution: { width: 64, height: 64 },
    elements, groups, outliner, animations,
    textures: [{ name: `merc_${kind}.png`, id: '0', uuid: ID(kind + ':texture'), width: 64, height: 64, uv_width: 64, uv_height: 64, source: 'data:image/png;base64,' + texture.toString('base64') }] };
  // the outliner carries names and pivots too, for tools that read the older form
  const inline = n => typeof n === 'string' ? n : { ...groups.find(g => g.uuid === n.uuid), isOpen: true, children: n.children.map(inline) };
  model.outliner = outliner.map(inline);
  delete model.groups;
  fs.writeFileSync(`${MODELS}/merc_${kind}.bbmodel`, JSON.stringify(model));
  console.log(kind, elements.length, 'cubes', animations.map(a => a.name).join(' '));
}

Object.keys(CLASSES).forEach(write);
