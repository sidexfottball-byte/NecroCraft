// Puts right the goblin king's crooked movements in the game mesh (models/entity/goblin_king.json.gz): "attack", "sweep",
// "kick", "order", and the fork in "cage_drop". The fork is not keyed by angles: each key says where its tines point, and
// the angles of the bone are worked out from the arm that holds it.
// Run with: node docs/art/goblin_king_fix.js   (after goblin_king_moves.js; safe to run again)
const fs = require('fs'), zlib = require('zlib');
const FILE = 'src/main/resources/assets/necrocraft/models/entity/goblin_king.json.gz';
const j = JSON.parse(zlib.gunzipSync(fs.readFileSync(FILE)));
const bone = n => { const i = j.bones.findIndex(b => b.n === n); if (i < 0) throw new Error('no bone ' + n); return i; };
const RAD = Math.PI / 180, STEP = 0.025;

const smooth = t => t * t * (3 - 2 * t);
const EASE = {
  smooth,
  in: t => t * t * t,
  out: t => 1 - Math.pow(1 - t, 3),
  back: t => { const c = 1.6; return 1 + (c + 1) * Math.pow(t - 1, 3) + c * Math.pow(t - 1, 2); },
  linear: t => t,
};
function at(list, t) {
  let a = list[0], b = list[list.length - 1];
  for (let i = 0; i < list.length - 1; i++) if (t >= list[i][0] && t <= list[i + 1][0]) { a = list[i]; b = list[i + 1]; break; }
  const f = b[0] === a[0] ? 0 : EASE[b[2] || 'smooth'](Math.min(1, Math.max(0, (t - a[0]) / (b[0] - a[0]))));
  return a[1].map((v, q) => v + (b[1][q] - v) * f);
}
const times = len => Array.from({ length: Math.round(len / STEP) + 1 }, (_, i) => +(i * STEP).toFixed(3));
const round = v => +v.toFixed(3);
function sample(k, t) {
  const n = k.length / 4;
  if (t <= k[0]) return k.slice(1, 4);
  for (let i = 1; i < n; i++) if (k[i * 4] >= t) {
    const f = (t - k[i * 4 - 4]) / (k[i * 4] - k[i * 4 - 4]);
    return [1, 2, 3].map(q => k[i * 4 - 4 + q] + (k[i * 4 + q] - k[i * 4 - 4 + q]) * f);
  }
  return k.slice(n * 4 - 3);
}

// ---------------------------------------------------------------- rotations (Z then Y then X, as the renderer does them)
const mul = (a, b) => a.map(r => [0, 1, 2].map(c => r[0] * b[0][c] + r[1] * b[1][c] + r[2] * b[2][c]));
const rx = a => [[1, 0, 0], [0, Math.cos(a), -Math.sin(a)], [0, Math.sin(a), Math.cos(a)]];
const ry = a => [[Math.cos(a), 0, Math.sin(a)], [0, 1, 0], [-Math.sin(a), 0, Math.cos(a)]];
const rz = a => [[Math.cos(a), -Math.sin(a), 0], [Math.sin(a), Math.cos(a), 0], [0, 0, 1]];
const apply = (m, v) => m.map(r => r[0] * v[0] + r[1] * v[1] + r[2] * v[2]);
const transpose = m => m[0].map((_, c) => m.map(r => r[c]));
const norm = v => { const l = Math.hypot(...v) || 1; return v.map(x => x / l); };
const own = angles => mul(mul(rz(angles[2] * RAD), ry(angles[1] * RAD)), rx(angles[0] * RAD));
/** The turn of a bone together with all above it, at time t of a clip. */
function world(clip, index, t) {
  const b = j.bones[index], track = clip.tracks.find(x => x.b === index && x.c === 'r');
  const anim = track ? sample(track.k, t) : [0, 0, 0];
  const m = own([0, 1, 2].map(q => (b.r ? b.r[q] : 0) + anim[q]));
  return b.p >= 0 ? mul(world(clip, b.p, t), m) : m;
}
const WEAPON = bone('weapon'), HOLDER = j.bones[WEAPON].p, REST = j.bones[WEAPON].r;
/** Where the tines point when he simply stands. */
const IDLE = apply(world(j.anims.idle, WEAPON, 0), [0, 1, 0]);

/** The bone's own angles that send the shaft along the given direction, seen from the hand. */
function aim(v) {
  // the shortest turn from the rest direction of the shaft (0,0,-1 after the rest pose) to the wanted one
  const from = apply(own(REST), [0, 1, 0]), dot = from[0] * v[0] + from[1] * v[1] + from[2] * v[2];
  const axis = [from[1] * v[2] - from[2] * v[1], from[2] * v[0] - from[0] * v[2], from[0] * v[1] - from[1] * v[0]];
  const s = Math.hypot(...axis), [x, y, z] = s > 1e-6 ? axis.map(a => a / s) : [1, 0, 0], c = dot, C = 1 - c;
  const turn = [[c + x * x * C, x * y * C - z * s, x * z * C + y * s], [y * x * C + z * s, c + y * y * C, y * z * C - x * s],
    [z * x * C - y * s, z * y * C + x * s, c + z * z * C]];
  const m = mul(turn, own(REST));
  return [Math.atan2(m[2][1], m[2][2]), Math.asin(Math.max(-1, Math.min(1, -m[2][0]))), Math.atan2(m[1][0], m[0][0])].map(a => a / RAD);
}
/** Bakes the fork of a clip from keys of directions, keeping the angles from jumping round. */
function fork(clip, keys) {
  const k = [];
  let last = REST;
  for (const t of times(clip.len)) {
    const local = norm(apply(transpose(world(clip, HOLDER, t)), norm(at(keys, t))));
    const one = aim(local), two = [one[0] + 180, 180 - one[1], one[2] + 180];
    const near = angles => angles.map((a, q) => a - 360 * Math.round((a - last[q]) / 360));
    const far = angles => angles.reduce((sum, a, q) => sum + Math.abs(a - last[q]), 0);
    const first = near(one), second = near(two);
    last = far(first) <= far(second) ? first : second;
    k.push(t, ...last.map((a, q) => round(a - REST[q])));
  }
  clip.tracks = clip.tracks.filter(x => !(x.b === WEAPON && x.c === 'r'));
  clip.tracks.push({ b: WEAPON, c: 'r', k });
}
function clip(len, keys, forkKeys) {
  const tracks = [];
  keys.snack = { s: [[0, [0, 0, 0]], [len, [0, 0, 0]]] };
  for (const [name, channels] of Object.entries(keys)) for (const [c, list] of Object.entries(channels))
    tracks.push({ b: bone(name), c, k: times(len).flatMap(t => [t, ...at(list, t).map(round)]) });
  const made = { len, tracks };
  fork(made, forkKeys);
  return made;
}
const R = (...v) => v, Z = [0, 0, 0], ONE = [1, 1, 1];
// Model axes: -Z is ahead, +X his right, +Y up. A positive turn about X swings a limb forward and bends the body forward,
// about Y brings the right side forward; a positive turn about Z takes the right arm out from the side.

// The blow (1 s, lands at 0.5): the fork up over his head, a hold of a heartbeat, then down with the whole belly behind it.
j.anims.attack = clip(1.0, {
  root: { p: [[0, Z], [0.3, R(0, 0.6, 1.2), 'out'], [0.5, R(0, -1.4, -2), 'in'], [0.65, R(0, -1.2, -1.8), 'back'], [1.0, Z]] },
  torso: { r: [[0, Z], [0.3, R(-14, -14, 0), 'out'], [0.36, R(-15, -15, 0)], [0.5, R(22, 12, 0), 'in'], [0.66, R(20, 10, 0), 'back'], [1.0, Z]] },
  head: { r: [[0, Z], [0.3, R(8, 12, 0), 'out'], [0.5, R(-14, -8, 0), 'in'], [0.66, R(-10, -6, 0)], [1.0, Z]] },
  jaw: { r: [[0, Z], [0.3, R(14, 0, 0)], [0.5, R(30, 0, 0), 'in'], [0.75, R(16, 0, 0)], [1.0, Z]] },
  arm_right: { r: [[0, Z], [0.3, R(150, 0, 26), 'out'], [0.36, R(155, 0, 28)], [0.5, R(58, 0, 16), 'in'], [0.66, R(50, 0, 16), 'back'], [1.0, Z]] },
  forearm_right: { r: [[0, Z], [0.3, R(10, 0, 0), 'out'], [0.5, R(-44, 0, 0), 'in'], [1.0, Z]] },
  arm_left: { r: [[0, Z], [0.3, R(70, 0, -30), 'out'], [0.5, R(-20, 0, -40), 'in'], [1.0, Z]] },
  thigh_left: { r: [[0, Z], [0.3, R(-6, 0, 0), 'out'], [0.5, R(24, 0, 0), 'in'], [1.0, Z]] },
  shin_left: { r: [[0, Z], [0.5, R(-20, 0, 0), 'in'], [1.0, Z]] },
}, [[0, IDLE], [0.3, R(0.2, 0.75, 0.62), 'out'], [0.36, R(0.2, 0.7, 0.68)], [0.43, R(0.1, 0.9, -0.35), 'linear'],
  [0.5, R(0, -0.3, -0.95), 'linear'], [0.66, R(0, -0.42, -0.9), 'out'], [0.8, R(0, -0.2, -0.95)], [1.0, IDLE]]);

// The sweep (1.4 s, lands at 0.75): wound far round to the right, then one flat cut across everything in front of him.
j.anims.sweep = clip(1.4, {
  root: { p: [[0, Z], [0.55, R(1.2, -1.2, 0.8), 'out'], [0.8, R(-1, -1.6, -1.6), 'in'], [1.05, R(-1.4, -1.2, -1.2)], [1.4, Z]] },
  torso: { r: [[0, Z], [0.55, R(4, -44, 6), 'out'], [0.66, R(4, -48, 6)], [0.75, R(14, 4, 0), 'in'], [0.88, R(12, 46, -6), 'linear'], [1.05, R(10, 52, -6), 'out'], [1.4, Z]] },
  head: { r: [[0, Z], [0.55, R(0, 36, 0), 'out'], [0.75, R(-8, -4, 0), 'in'], [0.88, R(-8, -32, 0), 'linear'], [1.05, R(-6, -38, 0)], [1.4, Z]] },
  jaw: { r: [[0, Z], [0.55, R(8, 0, 0)], [0.8, R(30, 0, 0), 'in'], [1.1, R(14, 0, 0)], [1.4, Z]] },
  arm_right: { r: [[0, Z], [0.55, R(36, 0, 58), 'out'], [0.66, R(34, 0, 64)], [0.75, R(78, 0, 26), 'in'], [0.88, R(84, 0, -8), 'linear'], [1.05, R(76, 0, -14), 'out'], [1.4, Z]] },
  forearm_right: { r: [[0, Z], [0.55, R(-20, 0, 0), 'out'], [0.75, R(-46, 0, 0), 'in'], [1.05, R(-40, 0, 0)], [1.4, Z]] },
  arm_left: { r: [[0, Z], [0.55, R(62, 0, -14), 'out'], [0.75, R(0, 0, -44), 'in'], [1.05, R(-28, 0, -52), 'out'], [1.4, Z]] },
  thigh_right: { r: [[0, Z], [0.55, R(-14, 0, 8), 'out'], [0.8, R(20, 0, 8), 'in'], [1.4, Z]] },
  thigh_left: { r: [[0, Z], [0.55, R(16, 0, -8), 'out'], [0.8, R(-12, 0, -8), 'in'], [1.4, Z]] },
}, [[0, IDLE], [0.55, R(0.8, 0.25, 0.55), 'out'], [0.66, R(0.75, 0.22, 0.62)], [0.71, R(1, 0.02, -0.1), 'linear'],
  [0.76, R(0.1, -0.1, -1), 'linear'], [0.84, R(-0.8, -0.08, -0.6), 'linear'], [0.95, R(-1, 0, -0.05), 'out'], [1.08, R(-1, 0.06, 0)], [1.4, IDLE]]);

// The boot (1.3 s, lands at 0.65): he leans right back to get the belly out of the way and drives the leg out under it.
const LONG = [1.25, 1.9, 1.25];
j.anims.kick = clip(1.3, {
  root: { p: [[0, Z], [0.4, R(-1, -0.6, -0.6), 'out'], [0.65, R(-1.6, 1, 2.6), 'in'], [0.85, R(-1.4, 0.8, 2.2)], [1.3, Z]] },
  torso: { r: [[0, Z], [0.4, R(10, -16, -6), 'out'], [0.65, R(-30, 18, -8), 'in'], [0.85, R(-26, 16, -8), 'back'], [1.3, Z]],
           p: [[0, Z], [0.4, Z], [0.65, R(-2, 2, 2.5), 'in'], [0.85, R(-2, 2, 2.5)], [1.3, Z]] },
  head: { r: [[0, Z], [0.4, R(-4, 14, 0)], [0.65, R(24, -14, 0), 'in'], [0.85, R(20, -12, 0)], [1.3, Z]] },
  jaw: { r: [[0, Z], [0.65, R(28, 0, 0), 'in'], [0.9, R(14, 0, 0)], [1.3, Z]] },
  thigh_right: { r: [[0, Z], [0.4, R(-32, 0, 6), 'out'], [0.5, R(-6, 0, 8)], [0.65, R(96, 0, 6), 'in'], [0.85, R(88, 0, 6), 'back'], [1.3, Z]],
                 p: [[0, Z], [0.4, R(0, 1, 1)], [0.65, R(1.5, 3, -9), 'in'], [0.85, R(1.5, 3, -8.5)], [1.3, Z]],
                 s: [[0, ONE], [0.45, ONE], [0.65, LONG, 'in'], [0.85, LONG], [1.15, ONE]] },
  shin_right: { r: [[0, Z], [0.4, R(-72, 0, 0), 'out'], [0.5, R(-80, 0, 0)], [0.65, R(4, 0, 0), 'in'], [0.85, R(-4, 0, 0)], [1.3, Z]] },
  foot_right: { r: [[0, Z], [0.4, R(20, 0, 0)], [0.65, R(-16, 0, 0), 'in'], [1.3, Z]] },
  thigh_left: { r: [[0, Z], [0.4, R(8, 0, -4), 'out'], [0.65, R(-12, 0, -6), 'in'], [1.3, Z]] },
  arm_left: { r: [[0, Z], [0.4, R(20, 0, -20), 'out'], [0.65, R(-50, 0, -72), 'in'], [0.85, R(-44, 0, -68)], [1.3, Z]] },
  arm_right: { r: [[0, Z], [0.4, R(20, 0, 24), 'out'], [0.65, R(-24, 0, 62), 'in'], [0.85, R(-20, 0, 58)], [1.3, Z]] },
}, [[0, IDLE], [0.4, R(0.35, 0.93, -0.1)], [0.65, R(0.8, 0.5, 0.35), 'in'], [0.85, R(0.8, 0.5, 0.35)], [1.3, IDLE]]);

// The order (1.1 s, given at 0.45): the fork to the sky, then flung down to point straight at the enemy and held there.
j.anims.order = clip(1.1, {
  torso: { r: [[0, Z], [0.28, R(-14, -10, 0), 'out'], [0.45, R(12, 16, 0), 'in'], [0.85, R(8, 12, 0)], [1.1, Z]] },
  head: { r: [[0, Z], [0.28, R(12, 8, 0), 'out'], [0.45, R(-10, -14, 0), 'in'], [0.85, R(-8, -10, 0)], [1.1, Z]] },
  jaw: { r: [[0, Z], [0.28, R(18, 0, 0)], [0.45, R(38, 0, 0), 'in'], [0.6, R(20, 0, 0)], [0.7, R(36, 0, 0)], [0.9, R(16, 0, 0)], [1.1, Z]] },
  arm_right: { r: [[0, Z], [0.28, R(146, 0, 24), 'out'], [0.45, R(92, 0, 14), 'in'], [0.58, R(84, 0, 14), 'back'], [0.85, R(90, 0, 14)], [1.1, Z]] },
  forearm_right: { r: [[0, Z], [0.28, R(0, 0, 0)], [0.45, R(-52, 0, 0), 'in'], [0.85, R(-52, 0, 0)], [1.1, Z]] },
  arm_left: { r: [[0, Z], [0.28, R(30, 0, -40), 'out'], [0.45, R(-20, 0, -48), 'in'], [0.85, R(-14, 0, -44)], [1.1, Z]] },
}, [[0, IDLE], [0.28, R(0.15, 1, 0.15), 'out'], [0.45, R(-0.08, 0.05, -1), 'in'], [0.85, R(-0.08, 0.1, -1)], [1.1, IDLE]]);

// The cage thrown: both hands are busy with it, so the fork is carried out to the side instead of swinging through him.
fork(j.anims.cage_drop, [[0, IDLE], [0.2, R(0.85, 0.5, 0.1), 'out'], [0.55, R(0.9, 0.42, 0.1)], [0.75, R(0.85, 0.3, -0.45), 'in'],
  [1.15, R(0.7, 0.68, -0.2)], [1.8, IDLE]]);

fs.writeFileSync(FILE, zlib.gzipSync(Buffer.from(JSON.stringify(j))));
console.log('fixed: attack sweep kick order cage_drop');
