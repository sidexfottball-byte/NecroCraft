// The Necromancer's stance, rise and hovering flight, his flying shadow, and smooth curves for all his clips.
// Posed and checked in web Blockbench; the sword's turns were solved there so that the blade points where each pose asks.
// Run: node docs/art/necromancer_flow_v4.js   (safe to run again)
const fs = require('fs');
const NECRO = 'models/blockbench/necromancer.bbmodel';
const ECHO = 'src/main/resources/assets/necrocraft/models/entity/necromancer_echo.bbmodel';
const uid = () => require('crypto').randomUUID();

const open = file => {
  const text = fs.readFileSync(file, 'utf8');
  return { text, m: JSON.parse(text) };
};
const save = (file, o) => fs.writeFileSync(file, JSON.stringify(o.m, null, /\n\s/.test(o.text) ? (o.text.match(/\n([ \t]+)/) || [0, '  '])[1] : 0));

/** Every bone by name, with its uuid. */
function bones(m) {
  const names = {}, meta = Object.fromEntries((m.groups || []).map(g => [g.uuid, g]));
  const walk = n => { if (typeof n === 'string') return; const name = n.name || (meta[n.uuid] || {}).name; names[name] = n.uuid; (n.children || []).forEach(walk); };
  m.outliner.forEach(walk);
  return names;
}
const key = (channel, time, v) => ({ channel, data_points: [{ x: v[0], y: v[1], z: v[2] }], uuid: uid(), time, color: -1, interpolation: 'catmullrom' });

/** Replaces the turning and moving of the named bones in a clip. */
function setClip(m, name, length, loop, frames) {
  const ids = bones(m), a = m.animations.find(x => x.name === name);
  a.length = length; a.loop = loop;
  const used = {};
  for (const [t, pose] of frames) for (const [bone, v] of Object.entries(pose)) {
    if (!ids[bone]) continue;
    const keys = used[bone] || (used[bone] = []);
    if (v.r) keys.push(key('rotation', t, v.r));
    if (v.p) keys.push(key('position', t, v.p));
  }
  for (const [bone, keys] of Object.entries(used)) {
    const id = ids[bone], old = a.animators[id] || (a.animators[id] = { name: bone, type: 'bone', keyframes: [] });
    old.keyframes = old.keyframes.filter(k => k.channel === 'scale').concat(keys);
  }
}

// ------------------------------------------------------------------------------------------------ the Necromancer
const STAFF = {
  idle: '0 -119.2 33.9 26.3;0.9 -122.8 33.3 25.7;1.8 -119.2 33.9 26.3;2.7 -115.4 34.5 27;3.6 -119.2 33.9 26.3',
  float: '0 -119.2 33.9 26.3;0.55 -16.2 -27.5 171.5;1.15 -3.3 39.8 171;1.9 -91 71.2 77.8;2.75 -76.5 67.9 96.1;3.6 -85.2 69.9 88.8',
  float_cycle: '0 -85.2 69.9 88.8;0.35 -82.3 69.8 91.3;0.7 -76.4 68.7 96.2;1.05 -71 67 100.6;1.4 -69 65.6 102.3;1.75 -71.3 65.6 100.2;2.1 -77 67 95.5;2.45 -82.9 68.8 90.6;2.8 -85.2 69.9 88.8',
};
const r = (...v) => ({ r: v });
const IDLE = { body: r(-2, -3, 0), head: r(1, 4, 0), armA: r(14, 0, -14), armB: r(4, 0, 9), legA: r(0, 0, -2), legB: r(0, 0, 2),
  cloak: r(-4, 0, 0), cloakLow: r(-3, 0, 0), skirtA: r(1.5, 0, 0), skirtCenter: r(1.5, 0, 0), skirtB: r(1.5, 0, 0), root: { p: [0, 0, 0], r: [0, 0, 0] } };
const HOVER = { root: { p: [0, 2, 0], r: [0, 0, 0] }, body: { r: [-9, 0, 0], p: [0, 0, 0] }, head: r(6, 0, 0), armA: r(24, 0, -34), armB: r(38, 0, 42),
  legA: r(-8, 0, -5), legB: r(-20, 0, 5), cloak: r(-30, 0, 0), cloakLow: r(-30, 0, 0), skirtA: r(20, 0, 0), skirtCenter: r(15, 0, 0), skirtB: r(9, 0, 0) };
const mix = (base, changes) => {
  const o = JSON.parse(JSON.stringify(base));
  for (const [k, v] of Object.entries(changes)) o[k] = Object.assign(o[k] || {}, v);
  return o;
};
const bob = t => {
  const w = 2 * Math.PI * t / 2.8, s = Math.sin(w), c = Math.cos(w);
  return mix(HOVER, { root: { p: [0, 2 + 1.1 * s, 0], r: [0, 0, 0] }, body: r(-9 + 2.5 * s, 4 * c, 1.5 * s), head: r(6 - 2 * s, -4 * c, 0),
    armA: r(24 + 4 * c, 0, -34 - 3 * s), armB: r(38 + 7 * s, 0, 42 + 5 * c), legA: r(-8 + 3 * c, 0, -5), legB: r(-20 - 3 * c, 0, 5),
    cloak: r(-30 - 6 * c, 0, 2 * s), cloakLow: r(-30 - 8 * Math.cos(w - .9), 0, 3 * Math.sin(w - .9)) });
};
const withStaff = (name, frames) => frames.map(([t, pose]) => {
  const row = STAFF[name].split(';').map(s => s.split(' ').map(Number)).find(k => Math.abs(k[0] - t) < .01);
  return [t, Object.assign({}, pose, { staff: { r: row.slice(1) } })];
});

const necro = open(NECRO);
setClip(necro.m, 'float_cycle', 2.8, 'loop', withStaff('float_cycle', [0, .35, .7, 1.05, 1.4, 1.75, 2.1, 2.45, 2.8].map(t => [t, bob(t)])));
setClip(necro.m, 'float', 3.6, 'once', withStaff('float', [
  [0, IDLE],
  [.55, mix(IDLE, { root: { p: [0, -1.6, 0] }, body: r(-14, 0, 0), head: r(-6, 0, 0), armA: r(-10, 0, -24), armB: r(-14, 0, 28), legA: r(16, 0, -4), legB: r(10, 0, 4) })],
  [1.15, mix(HOVER, { root: { p: [0, 5, 0] }, body: r(10, 0, 0), head: r(-14, 0, 0), armA: r(20, 0, -72), armB: r(20, 0, 78), legA: r(-4, 0, -6), legB: r(-14, 0, 6), cloak: r(-8, 0, 0), cloakLow: r(-4, 0, 0) })],
  [1.9, mix(HOVER, { root: { p: [0, 1, 0] }, body: r(-13, 0, 0), armA: r(30, 0, -28), armB: r(48, 0, 34), cloak: r(-44, 0, 0), cloakLow: r(-52, 0, 0) })],
  [2.75, mix(HOVER, { root: { p: [0, 2.6, 0] }, cloak: r(-26, 0, 0), cloakLow: r(-24, 0, 0) })],
  [3.6, bob(0)],
]));
setClip(necro.m, 'idle', 3.6, 'loop', withStaff('idle', [0, .9, 1.8, 2.7, 3.6].map((t, i) => {
  const s = [0, 1, 0, -1, 0][i];
  return [t, mix(IDLE, { root: { p: [0, 0, 0] }, body: { r: [-2 + s, -3 + 2 * s, 0], p: [0, .25 * s, 0] }, head: r(1, 4 - 4 * s, 0),
    armA: r(14 + 2 * s, 0, -14 - s), armB: r(4 + 2 * s, 0, 9 + s), cloak: r(-4 - s, 0, 0), cloakLow: r(-3 - s, 0, 0) })];
})));
// The strikes and casts keep their poses; their keys now run on one curve instead of stopping at each.
let smoothed = 0;
for (const a of necro.m.animations) for (const an of Object.values(a.animators)) for (const k of an.keyframes)
  if (k.channel !== 'scale' && k.interpolation !== 'catmullrom') { k.interpolation = 'catmullrom'; smoothed++; }
save(NECRO, necro);

// ------------------------------------------------------------------------------------------------ the flying shadow
// The game reads this file with x and y turns negated (it was made for Blockbench's animator), so they are written negated.
const echo = open(ECHO);
const L = 1.6, N = 8, s = Math.sin, c = Math.cos;
const ghost = fn => Array.from({ length: N + 1 }, (_, i) => {
  const t = +(L * i / N).toFixed(2), pose = fn(2 * Math.PI * i / N);
  for (const v of Object.values(pose)) if (v.r) v.r = [-v.r[0], -v.r[1], v.r[2]].map(n => +n.toFixed(1));
  return [t, pose];
});
setClip(echo.m, 'shadow_glide', L, 'loop', ghost(w => ({
  drift: { p: [0, +(1.6 + 1.2 * s(w)).toFixed(2), 0], r: [-30 + 4 * s(w - .6), 0, 3 * s(w)] },
  torso: { r: [-12 - 3 * s(w - 1), 4 * s(w), 0] }, hood: { r: [30 + 3 * s(w - 1.6), -3 * s(w), 0] },
  arm_l: { r: [-42 + 8 * s(w - 1.2), 0, -20 - 6 * s(w)] }, arm_r: { r: [-42 + 8 * s(w - 1.2 + Math.PI * .35), 0, 20 + 6 * s(w + .5)] },
  leg_l: { r: [-22 + 10 * s(w - 2), 0, -4] }, leg_r: { r: [-34 + 10 * s(w + .2), 0, 4] },
  mantle: { r: [34 + 9 * s(w - 1.4), 3 * s(w), 0] },
  hem_l: { r: [22 + 14 * s(w - 2.4), 0, -4 + 5 * s(w - 2)] }, hem_r: { r: [22 + 14 * s(w - .8), 0, 4 - 5 * s(w - .4)] },
})));
setClip(echo.m, 'shadow_hover', L, 'loop', ghost(w => ({
  drift: { p: [0, +(1 + 1.1 * s(w)).toFixed(2), 0], r: [-6 + 2 * s(w - .8), 0, 2 * s(w)] },
  torso: { r: [-4 + 2 * s(w - .6), 3 * s(w), 0] }, hood: { r: [6 - 3 * s(w - 1.2), -6 * s(w), 0] },
  arm_l: { r: [10 + 7 * s(w - 1), 0, -20 - 7 * s(w)] }, arm_r: { r: [10 + 7 * s(w), 0, 20 + 7 * s(w + .6)] },
  leg_l: { r: [-9 + 6 * s(w - 1.6), 0, -2] }, leg_r: { r: [-16 + 6 * s(w - .4), 0, 2] },
  mantle: { r: [11 + 6 * s(w - 1.4), 0, 0] },
  hem_l: { r: [8 + 7 * s(w - 2), 0, -3 * s(w)] }, hem_r: { r: [8 + 7 * s(w - .6), 0, 3 * s(w)] },
})));
save(ECHO, echo);
console.log('done; keys smoothed:', smoothed);
