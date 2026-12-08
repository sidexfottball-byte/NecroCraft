// Adds the moves of Bellion the opponent to shadow_bellion.bbmodel and leaves every other animation as it is:
// node docs/art/bellion_moves.js; node docs/art/export_knights.js
// Run it again after knight_animations.js, which writes the file anew. Running it again overwrites these five clips
// only; after editing them by hand in Blockbench, run export_knights.js alone.
const fs = require('fs'), path = require('path'), crypto = require('crypto');
const file = path.join(__dirname, '..', '..', 'models', 'blockbench', 'shadow_bellion.bbmodel');

const uid = seed => crypto.createHash('md5').update(seed).digest('hex').replace(/(.{8})(.{4})(.{4})(.{4})(.{12})/, '$1-$2-$3-$4-$5');
const PARTS = ['root', 'body', 'head', 'right_arm', 'right_forearm', 'left_arm', 'left_forearm',
  'right_leg', 'right_shin', 'left_leg', 'left_shin', 'cape'];
// The same conventions as knight_animations.js.
const rad = d => d * Math.PI / 180;
const reach = (leg, shin) => 6 * Math.cos(rad(leg[0])) + 6 * Math.cos(rad(leg[0] + shin[0]));
function pose(base, change) {
  const p = Object.assign({}, base, change);
  for (const key of Object.keys(p)) if (typeof p[key] === 'number' && PARTS.includes(key)) p[key] = [p[key], 0, 0];
  p.cape = [Math.min(p.cape[0], Math.max(0, 48 - p.root[0] - p.body[0])), p.cape[1], p.cape[2]];
  p.up = +(Math.max(reach(p.right_leg, p.right_shin), reach(p.left_leg, p.left_shin)) - 12 + (p.jump || 0)).toFixed(2);
  return p;
}
const NONE = Object.fromEntries(PARTS.map(p => [p, [0, 0, 0]]));
const READY = pose(NONE, { root: [8, 0, 0], body: [6, 22, 0], head: [-6, -22, 0],
  right_arm: [-6, 12, 22], right_forearm: -52, left_arm: [-48, -14, -26], left_forearm: -62,
  right_leg: [22, 18, 12], right_shin: 30, left_leg: [-44, -8, -9], left_shin: 48, cape: 14 });
const from = (change, more) => pose(READY, Object.assign({}, change, more));
const once = (length, keys) => ({ length, loop: 'once', keys });
const clips = {};

// The chain blade is thrown out straight and dragged back: it strikes at .5 s.
const coil = { root: [-6, 0, 0], body: [-8, 62, 0], head: [-4, -54, 0], right_arm: [34, 10, 34], right_forearm: -96,
  left_arm: [-84, -24, -18], left_forearm: -12, right_leg: [30, 22, 12], right_shin: 44, left_leg: [-28, -8, -8], left_shin: 34, cape: 8 };
const cast = { root: [20, 0, 0], slide: -6, body: [10, -46, 0], head: [-18, 40, 0], right_arm: [-100, -12, 4], right_forearm: 0,
  left_arm: [40, 0, -46], left_forearm: -30, right_leg: [48, 16, 10], right_shin: 14, left_leg: [-70, -8, -8], left_shin: 68, cape: 70 };
const yank = { root: [-12, 0, 0], slide: 2, body: [-10, 34, 0], head: [2, -28, 0], right_arm: [4, 0, 30], right_forearm: -112,
  left_arm: [-60, -20, -30], left_forearm: -60, right_leg: [28, 20, 12], right_shin: 36, left_leg: [-40, -10, -8], left_shin: 30, cape: 24 };
clips.lash = once(1.4, [[0, READY], [.2, from(coil)], [.4, from(coil, { body: [-10, 70, 0], head: [-4, -60, 0] })], [.5, from(cast)],
  [.8, from(cast, { cape: 44 })], [1.05, from(yank)], [1.4, READY]]);

// Both hands drive the blade into the ground and it bursts out far away: it strikes at .6 s.
const high = { root: [-12, 0, 0], body: [-14, 0, 0], head: [-10, 0, 0], right_arm: [-150, -18, 6], right_forearm: -20,
  left_arm: [-140, 34, -6], left_forearm: -26, right_leg: [14, 14, 10], right_shin: 18, left_leg: [-26, -10, -8], left_shin: 26, cape: 24 };
const plunge = { root: [26, 0, 0], slide: -4, body: [26, 0, 0], head: [-32, 0, 0], right_arm: [-18, -22, 4], right_forearm: -6,
  left_arm: [-30, 34, -4], left_forearm: -14, right_leg: [6, 16, 12], right_shin: 94, left_leg: [-92, -10, -8], left_shin: 90, cape: 40 };
clips.erupt = once(1.7, [[0, READY], [.3, from(high)], [.46, from(high, { right_arm: [-164, -18, 6], left_arm: [-154, 34, -6] })],
  [.6, from(plunge)], [.8, from(plunge, { body: [30, 3, 0], right_arm: [-12, -22, 4] })], [1, from(plunge, { body: [26, -3, 0] })],
  [1.25, from(plunge)], [1.7, READY]]);

// A leap onto the enemy: off the ground at .3 s, down at .9 s. The server carries the body, jump only adds height.
const sink = { root: [22, 0, 0], body: [16, 30, 0], head: [-24, -26, 0], right_arm: [28, 0, 30], right_forearm: -50, left_arm: [24, 0, -30],
  left_forearm: -40, right_leg: [-40, 14, 10], right_shin: 90, left_leg: [-62, -12, -8], left_shin: 96, cape: 6 };
const fly = { root: [-14, 0, 0], jump: 5, body: [-16, 10, 0], head: [8, -8, 0], right_arm: [-168, -10, 14], right_forearm: -34,
  left_arm: [-96, 0, -44], left_forearm: -20, right_leg: [-16, 10, 8], right_shin: 100, left_leg: [-74, -10, -8], left_shin: 108, cape: 56 };
const crash = { root: [30, 0, 0], slide: -6, body: [24, -24, 0], head: [-34, 22, 0], right_arm: [-26, -24, -6], right_forearm: -4,
  left_arm: [30, 0, -64], left_forearm: -24, right_leg: [10, 16, 12], right_shin: 94, left_leg: [-92, -10, -10], left_shin: 90, cape: 84 };
clips.leap = once(1.5, [[0, READY], [.24, from(sink)], [.42, from(fly)], [.66, from(fly, { jump: 7, root: [4, 0, 0] })],
  [.82, from(fly, { jump: 2, root: [18, 0, 0], right_arm: [-140, -10, 8] })], [.9, from(crash)], [1.1, from(crash, { cape: 40 })], [1.5, READY]]);

// The Grand Marshal raises the blade and calls the army: the call goes out at 1 s.
const draw = { root: [10, 0, 0], body: [12, -36, 0], head: [16, 30, 0], right_arm: [-20, -30, -20], right_forearm: -96,
  left_arm: [-30, 30, -10], left_forearm: -80, right_leg: [10, 14, 10], right_shin: 30, left_leg: [-22, -10, -8], left_shin: 34, cape: 12 };
const hail = { root: [-4, 0, 0], body: [-6, 14, 0], head: [-22, -10, 0], right_arm: [-96, 8, 20], right_forearm: -2,
  left_arm: [-36, 0, -78], left_forearm: -18, right_leg: [10, 18, 14], right_shin: 8, left_leg: [-16, -16, -12], left_shin: 14, cape: 58 };
clips.rally = once(2, [[0, READY], [.4, from(draw)], [.75, from(draw, { body: [16, -44, 0] })], [1, from(hail)],
  [1.3, from(hail, { right_arm: [-102, 8, 20], head: [-28, -10, 0], cape: 62 })], [1.6, from(hail, { cape: 30 })], [2, READY]]);

// Struck off balance: a shield has caught the blade.
const reel = { root: [-18, 0, 0], jump: .5, slide: 4, body: [-18, -14, 0], head: [28, 10, 0], right_arm: [10, 0, 54], right_forearm: -18,
  left_arm: [-30, 0, -66], left_forearm: -26, right_leg: [26, 14, 10], right_shin: 30, left_leg: [-8, -10, -8], left_shin: 34, cape: 4 };
clips.stagger = once(1.6, [[0, READY], [.18, from(reel)], [.8, from(reel, { root: [16, 0, 0], body: [18, 0, 0], head: [30, 0, 0] })],
  [1.2, from(reel, { root: [14, 0, 0], body: [14, 6, 0], head: [24, 0, 0] })], [1.6, READY]]);

const model = JSON.parse(fs.readFileSync(file, 'utf8'));
const ids = {};
const index = list => list.forEach(node => { if (typeof node === 'object') { ids[node.name] = node.uuid; index(node.children); } });
index(model.outliner);
model.animations = model.animations.filter(a => !clips[a.name]);
for (const [clip, def] of Object.entries(clips)) {
  const animators = {};
  for (const part of PARTS) {
    const keyframes = [];
    const push = (channel, t, v) => keyframes.push({ channel, data_points: [{ x: v[0], y: v[1], z: v[2] }],
      uuid: uid(`bellion:${clip}:${part}:${channel}:${t}`), time: +t.toFixed(3), color: -1, interpolation: 'catmullrom' });
    for (const [t, p] of def.keys) {
      push('rotation', t, p[part]);
      if (part === 'root') push('position', t, [0, p.up, p.slide || 0]);
    }
    animators[ids[part]] = { name: part, type: 'bone', keyframes };
  }
  model.animations.push({ uuid: uid(`bellion:${clip}`), name: clip, loop: def.loop, override: false, length: def.length, snapping: 24, animators });
}
fs.writeFileSync(file, JSON.stringify(model));
console.log(model.animations.map(a => a.name).join(' '));
