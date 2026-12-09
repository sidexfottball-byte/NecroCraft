// The fat king's movements, written into fat_king.bbmodel as ordinary Blockbench keyframes. A first draft, to be
// looked over and put right in Blockbench. Run after goblin_fat_king.js. Helpers are the goblins' own.
const fs = require('fs'), path = require('path'), crypto = require('crypto');
const source = fs.readFileSync(path.join(__dirname, 'goblin_animations.js'), 'utf8');
const part = (from, to) => source.slice(source.indexOf(from), source.indexOf(to));
const kit = new Function('uid', part('const add = ', 'function common(') + part('function keyframes(', "for (const kit of ['gatherer'") +
  'return { add, both, ears, once, wave, legs, keyframes };')(
  seed => crypto.createHash('md5').update(seed).digest('hex').replace(/(.{8})(.{4})(.{4})(.{4})(.{12})/, '$1-$2-$3-$4-$5'));
const { add, both, ears, once, wave, legs, keyframes } = kit;

// the one in the fist: out of sight, or there
const NONE = { 'snack*': [-1, -1, -1] }, HELD = { 'snack*': [0, 0, 0] };
const open = a => ({ jaw: [-a, 0, 0] });
const squat = (deep) => add({ 'root@': [0, -deep, 0] }, both('thigh', 11 * deep), both('shin', -20 * deep), both('foot', 9 * deep));

const sat = () => add({ 'root@': [0, -1.5, 1], torso: [12, 0, 0], weapon: [-8, -20, 0] }, both('thigh', 78), both('shin', -66), both('foot', -8));

const clips = {
  // the fork swung right round in front
  sweep: once(1.4, [[0, {}],
    [.45, add({ torso: [8, -55, 0], head: [-4, 45, 0], arm_right: [62, -50, 40], forearm_right: [-10, 0, 0], arm_left: [20, 0, -40], weapon: [-120, 0, 60], 'root@': [0, -1, 2] }, squat(1.5), open(24), ears(20))],
    [.7, add({ torso: [-12, 15, 0], head: [8, -12, 0], arm_right: [74, 5, 0], forearm_right: [-20, 0, 0], arm_left: [-20, 0, -50], weapon: [-122, 0, 46], 'root@': [0, -2, -3] }, squat(1.5), open(40), ears(-26))],
    [.92, add({ torso: [-10, 62, 0], head: [8, -50, 0], arm_right: [68, 45, -25], forearm_right: [-18, 0, 0], arm_left: [-26, 0, -54], weapon: [-122, 0, 28], 'root@': [0, -2, -3] }, squat(1.5), open(34), ears(-24))], [1.4, {}]]),
  // one of his own stands in the way: a boot sends it at the enemy
  kick: once(1.3, [[0, {}],
    [.4, add({ torso: [-10, 0, 0], head: [-10, 0, 0], thigh_right: [-48, 0, 0], shin_right: [-60, 0, 0] }, both('arm', 10, 0, 40), open(16), ears(18))],
    [.65, add({ torso: [18, 0, 0], head: [-8, 0, 0], thigh_right: [88, 0, 0], shin_right: [-4, 0, 0], foot_right: [20, 0, 0], 'root@': [0, 0, -3] }, both('arm', -24, 0, 54), open(44), ears(-28))],
    [.85, add({ torso: [16, 0, 0], thigh_right: [80, 0, 0], shin_right: [-10, 0, 0], 'root@': [0, 0, -3] }, both('arm', -18, 0, 50), open(34))], [1.3, {}]]),
  // takes one by the legs and beats the enemy with it, three blows, then throws it away
  club: once(2.8, [[0, {}],
    [.45, add({ torso: [-30, 20, 0], head: [20, -16, 0], arm_left: [40, 30, 40], forearm_left: [-10, 0, 0] }, squat(2), open(20))],
    [.55, add({ torso: [-24, 20, 0], arm_left: [40, 30, 40], forearm_left: [-10, 0, 0], snack: [-60, 0, 40] }, squat(2), HELD, open(24))],
    [.9, add({ torso: [6, 30, 0], head: [0, -26, 0], arm_left: [115, 0, 60], snack: [-100, 0, 60] }, HELD, open(44), ears(24))],
    [1.05, add({ torso: [-16, -38, 0], head: [10, 32, 0], arm_left: [40, 30, 40], forearm_left: [-10, 0, 0], snack: [-60, 0, 40], 'root@': [0, -2, -3] }, HELD, open(40), ears(-24))],
    [1.35, add({ torso: [8, 30, 0], head: [0, -26, 0], arm_left: [115, 0, 60], snack: [-100, 0, 60] }, HELD, open(36))],
    [1.55, add({ torso: [-30, -6, 0], head: [20, 6, 0], arm_left: [55, 10, 0], forearm_left: [-10, 0, 0], 'root@': [0, -3, -4] }, HELD, open(46), ears(-30))],
    [1.85, add({ torso: [16, 8, 0], head: [-8, 0, 0], arm_left: [100, 20, 40], forearm_left: [-20, 0, 0], snack: [-133, 36, 47] }, HELD, open(52), ears(30))],
    [2.05, add({ torso: [-34, -20, 0], head: [22, 16, 0], arm_left: [40, 30, 40], forearm_left: [-10, 0, 0], snack: [-60, 0, 40], 'root@': [0, -3.5, -4] }, HELD, open(48), ears(-34))],
    [2.35, add({ torso: [6, 34, 0], head: [-4, -28, 0], arm_left: [115, 0, 60], snack: [-100, 0, 60] }, HELD, open(30))],
    [2.4, add({ torso: [4, 36, 0], arm_left: [110, 10, 62], snack: [-100, 0, 60] }, NONE, open(28))], [2.8, {}]]),
  // a foot up high, and down on a subject
  stomp: once(1.8, [[0, {}],
    [.55, add({ torso: [14, 0, 8], head: [-14, 0, -8], thigh_right: [86, 0, -8], shin_right: [-96, 0, 0], 'root@': [1.5, 0, 0] }, both('arm', 70, 0, 46), open(40), ears(28))],
    [.85, add({ torso: [18, 0, 10], head: [-18, 0, -8], thigh_right: [98, 0, -10], shin_right: [-104, 0, 0], 'root@': [1.8, 1, 0] }, both('arm', 96, 0, 50), open(50), ears(32))],
    [1, add({ torso: [-22, 0, 0], head: [-10, 0, 0], thigh_right: [34, 0, 0], shin_right: [-40, 0, 0], thigh_left: [24, 0, 0], shin_left: [-40, 0, 0], foot_left: [16, 0, 0], 'root@': [0, -4, -2] }, both('arm', 10, 0, 40), open(20), ears(-34))],
    [1.2, add({ torso: [-18, 12, 0], head: [-6, 0, 0], thigh_right: [34, 14, 0], shin_right: [-40, 0, 0], thigh_left: [24, 0, 0], shin_left: [-40, 0, 0], 'root@': [0, -4, -2] }, both('arm', 10, 0, 36), open(30))],
    [1.35, add({ torso: [-18, -12, 0], thigh_right: [34, -14, 0], shin_right: [-40, 0, 0], thigh_left: [24, 0, 0], shin_left: [-40, 0, 0], 'root@': [0, -4, -2] }, both('arm', 10, 0, 36), open(38))], [1.8, {}]]),
  // without getting up: the back of the hand to whoever stands too near the throne
  smack: once(1.2, [[0, sat()],
    [.4, add(sat(), { torso: [0, 38, 0], head: [-4, -30, 0], arm_left: [100, -45, -55], forearm_left: [40, 0, 0] }, open(26), ears(16))],
    [.6, add(sat(), { torso: [-6, -36, 0], head: [6, 28, 0], arm_left: [66, 45, 50], forearm_left: [-16, 0, 0] }, open(44), ears(-24))],
    [.85, add(sat(), { torso: [-4, -30, 0], arm_left: [62, 40, 48] }, open(20))], [1.2, sat()]]),
  // breathing with the whole belly, now and then licking his lips
  idle: wave(3.2, 12, (p) => add({ torso: [-2 * Math.sin(p), 0, 0], head: [2 * Math.sin(p - .6), 10 * Math.sin(p), 0], 'root@': [0, .3 * Math.cos(p) - .3, 0],
    'torso*': [.025 * Math.sin(p * 2), .015 * Math.sin(p * 2), .04 * Math.sin(p * 2)] }, open(4 + 4 * Math.sin(p * 2)), both('arm', 2 * Math.sin(p), 0, 2 * Math.sin(p)),
    ears(4 * Math.sin(p * 2)))),
  // a heavy waddle from side to side
  walk: wave(1.2, 12, (p) => { const s = Math.sin(p), c = Math.cos(p); return add(legs(s, c, 26, 34), { 'root@': [1.2 * c, .9 * Math.abs(c) - .4, 0], torso: [-4, 5 * s, 8 * c],
    head: [3, -4 * s, -6 * c], arm_right: [-14 * s, 0, 6], arm_left: [14 * s, 0, -6] }, open(6), ears(8 * Math.sin(p * 2))); }),
  run: wave(.8, 12, (p) => { const s = Math.sin(p), c = Math.cos(p); return add(legs(s, c, 40, 56), { 'root@': [1.6 * c, 1.8 * Math.abs(c) - .8, 0], torso: [-16, 8 * s, 10 * c],
    head: [12, -6 * s, -6 * c], arm_right: [-30 * s + 10, 0, 18], arm_left: [30 * s + 10, 0, -18] }, open(14), ears(-14 + 8 * Math.sin(p * 2))); }),
  hurt: once(.4, [[0, {}], [.08, add({ torso: [12, 0, 0], head: [18, 0, 10], 'root@': [0, 0, 2] }, both('arm', -14, 0, 30), open(24), ears(-26))], [.4, {}]]),
  death: once(1.8, [[0, {}], [.3, add({ torso: [14, 0, 0], head: [24, 0, 0] }, both('arm', 60, 0, 40), open(36), squat(2))],
    [.8, add({ root: [40, 0, 4], 'root@': [0, 3, 4] }, both('arm', 110, 0, 40), both('thigh', 40), open(30), ears(-20))],
    [1.1, add({ root: [84, 0, 6], 'root@': [0, 8, 6], head: [-10, 0, -12] }, both('arm', 140, 0, 56), both('thigh', 30), open(22), ears(-34))],
    [1.3, add({ root: [76, 0, 6], 'root@': [0, 9, 6] }, both('arm', 130, 0, 56), both('thigh', 46), open(26))],
    [1.8, add({ root: [88, 0, 6], 'root@': [0, 7.6, 6], head: [4, 0, -20] }, both('arm', 150, 0, 62), both('thigh', 14), open(30), ears(-36))]]),
  // on the throne, drumming the belly
  sit: wave(3, 12, (p) => add({ 'root@': [0, -1.5, 1], torso: [12, 0, 0], head: [-10, 14 * Math.sin(p), 0] }, both('thigh', 78), both('shin', -66), both('foot', -8),
    { arm_left: [36 + 6 * Math.sin(p * 4), 22, 0], forearm_left: [30 + 12 * Math.sin(p * 4), 0, 0], weapon: [-8, -20, 0] }, open(5 + 5 * Math.sin(p * 2)), ears(4 * Math.sin(p * 2)))),
  // the fork drawn back and driven in
  attack: once(1, [[0, {}], [.34, add({ torso: [12, -32, 0], head: [-6, 26, 0], arm_right: [-30, 0, 20], forearm_right: [40, 0, 0], 'root@': [0, -1, 3], weapon: [-86, 20, 0] }, open(18))],
    [.5, add({ torso: [-20, 28, 0], head: [12, -22, 0], arm_right: [70, -10, -6], forearm_right: [-24, 0, 0], 'root@': [0, -1.8, -5], weapon: [-128, 0, 44] }, open(30), ears(-22))],
    [.68, add({ torso: [-18, 26, 0], head: [10, -20, 0], arm_right: [66, -10, -6], forearm_right: [-22, 0, 0], 'root@': [0, -1.8, -5], weapon: [-126, -20, 38] }, open(24))], [1, {}]]),
  // over the shoulder into the cage, out with one, head back, mouth wide, down it goes, a happy pat on the belly
  eat: once(3.2, [[0, {}],
    [.4, add({ torso: [-8, 22, 0], head: [6, -20, 0], arm_left: [184, 0, -10], forearm_left: [70, 0, 0] }, open(10))],
    [.7, add({ torso: [-10, 26, 0], head: [4, -26, 0], arm_left: [200, 0, -6], forearm_left: [86, 0, 0] }, open(14), HELD, { snack: [46, -40, 10] })],
    [1.15, add({ torso: [4, -6, 0], head: [6, 8, 0], arm_left: [50, 0, -60], forearm_left: [-20, 0, 0], snack: [-24, 99, 64] }, open(14), HELD, ears(18))],
    [1.55, add({ torso: [16, 0, 0], head: [34, 0, 0], arm_left: [100, 0, -30], forearm_left: [-20, 0, 0], snack: [-132, -13, 22] }, open(52), HELD, ears(30))],
    [1.9, add({ torso: [14, 0, 0], head: [38, 0, 0], arm_left: [100, -20, -15], forearm_left: [-20, 0, 0], snack: [-154, -42, 33] }, open(56), { 'snack*': [-.4, -.4, -.4] }, ears(30))],
    [2.05, add({ torso: [-4, 0, 0], head: [-6, 0, 0], arm_left: [80, -20, 0], forearm_left: [-10, 0, 0], 'torso*': [.08, .02, .1] }, open(0))],
    [2.3, add({ head: [10, 0, 8], arm_left: [40, -20, 45], forearm_left: [-5, 0, 0], arm_right: [10, -20, 0], 'torso*': [.1, 0, .12] }, open(10), ears(14))],
    [2.55, add({ head: [10, 0, -8], arm_left: [60, -40, 0], forearm_left: [-20, 0, 0], 'torso*': [.04, 0, .05] }, open(2))],
    [2.8, add({ head: [12, 0, 8], arm_left: [40, -20, 45], forearm_left: [-5, 0, 0] }, open(8))], [3.2, {}]]),
  // one out of the cage and straight at the enemy; it leaves the hand at 1.15 s
  throw: once(1.6, [[0, {}],
    [.35, add({ torso: [-8, 22, 0], head: [6, -20, 0], arm_left: [184, 0, -10], forearm_left: [70, 0, 0] }, open(10))],
    [.55, add({ torso: [-8, 24, 0], arm_left: [200, 0, -6], forearm_left: [86, 0, 0], snack: [42, -39, 13] }, HELD, open(14))],
    [.9, add({ torso: [18, 40, 0], head: [-8, -34, 0], arm_left: [90, 20, 15], forearm_left: [-20, 0, 0], snack: [-133, 36, 47], 'root@': [0, 0, 3] }, HELD, open(34), ears(20))],
    [1.12, add({ torso: [-26, -30, 0], head: [16, 26, 0], arm_left: [130, 40, 60], forearm_left: [70, 0, 0], snack: [79, 17, 0], 'root@': [0, -1.5, -5] }, HELD, open(46), ears(-26))],
    [1.15, add({ torso: [-27, -32, 0], head: [16, 26, 0], arm_left: [128, 40, 60], forearm_left: [70, 0, 0], snack: [79, 17, 0], 'root@': [0, -1.5, -5] }, NONE, open(46))],
    [1.3, add({ torso: [-24, -32, 0], arm_left: [60, -10, 20], forearm_left: [40, 0, 0], 'root@': [0, -1.5, -5] }, open(24))], [1.6, {}]]),
  // crouch, tuck in and roll like a barrel (the code carries him forward)
  curl: once(.7, [[0, {}], [.4, add({ torso: [-14, 0, 0], head: [-18, 0, 0] }, squat(4), both('arm', -20, 0, 30), open(30), ears(-30))],
    [.7, add({ torso: [-24, 0, 0], head: [-26, 0, 0] }, squat(3), both('arm', 50, 0, 10), both('thigh', 40), { 'weapon*': [-1, -1, -1] }, open(10), ears(-34))]]),
  roll: wave(.7, 12, (p, i) => add({ spin: [-30 * i, 0, 0], torso: [-24, 0, 0], head: [-26, 0, 0], 'root@': [0, 3, 0] }, both('arm', 50, 0, 10), both('thigh', 70), both('shin', -80), { 'weapon*': [-1, -1, -1] }, open(10), ears(-34))),
  // sat down after running into something, seeing stars
  dizzy: wave(1.6, 12, (p) => add({ 'root@': [0, -2.5, 2], torso: [14 + 4 * Math.sin(p * 2), 6 * Math.sin(p), 10 * Math.cos(p)], head: [10 * Math.sin(p), 0, 20 * Math.cos(p)] },
    both('thigh', 82), both('shin', -30), { arm_right: [12, 0, 30], arm_left: [12, 0, -30] }, open(28 + 6 * Math.sin(p * 2)), ears(-24))),
  // a long breath in, the belly swells, and out it comes
  belch: once(2, [[0, {}], [.7, add({ torso: [20, 0, 0], head: [24, 0, 0], 'torso*': [.16, .06, .2], weapon: [16, 0, -60] }, both('arm', -20, 0, 34), open(8), ears(20))],
    [.9, add({ torso: [-22, 0, 0], head: [20, 0, 0], 'torso*': [-.04, 0, -.06], 'root@': [0, -1.5, -3], weapon: [60, 0, -72] }, both('arm', -30, 0, 44), open(54), ears(-34))],
    ...[1.05, 1.2, 1.35].map((t, i) => [t, add({ torso: [-20, i % 2 ? 9 : -9, 0], head: [18, i % 2 ? -12 : 12, 0], 'root@': [0, -1.5, -3], weapon: [52, 0, -72] }, both('arm', -30, 0, 44), open(50), ears(-30))]),
    [1.65, add({ torso: [-6, 0, 0], arm_left: [40, 28, 0], forearm_left: [40, 0, 0] }, open(10))], [2, {}]]),
  // up with a hop, legs forward, down on the backside
  slam: once(1.7, [[0, {}], [.4, add({ torso: [-16, 0, 0] }, squat(4), both('arm', -24, 0, 30), { weapon: [0, 0, -30] }, open(14))],
    [.7, add({ 'root@': [0, 16, 0], torso: [10, 0, 0], weapon: [52, 0, -66] }, both('arm', 120, 0, 40), both('thigh', 60), both('shin', -70), open(40), ears(34))],
    [.85, add({ 'root@': [0, 18, 0], torso: [16, 0, 0], weapon: [52, 0, -66] }, both('arm', 140, 0, 44), both('thigh', 92), both('shin', -20), open(44), ears(30))],
    [1, add({ 'root@': [0, -4.5, 0], torso: [-8, 0, 0], head: [-14, 0, 0], 'torso*': [.14, -.1, .14], weapon: [52, 0, -66] }, both('arm', 30, 0, 50), both('thigh', 88), both('shin', -8), open(12), ears(-36))],
    [1.3, add({ 'root@': [0, -4.5, 0], weapon: [52, 0, -60] }, both('arm', 14, 0, 36), both('thigh', 88), both('shin', -10), open(20))], [1.7, {}]]),
  order: once(1.1, [[0, {}], [.3, add({ torso: [16, 0, 0], head: [18, 0, 0], arm_right: [150, 0, 10], weapon: [-156, 0, 76], arm_left: [30, 0, -40] }, open(46), ears(24))],
    [.55, add({ torso: [-14, 14, 0], head: [12, -10, 0], arm_right: [76, -6, 4], forearm_right: [-24, 0, 0], weapon: [-120, 0, 46], arm_left: [-20, 0, -40] }, open(36), ears(-18))],
    [.86, add({ torso: [-12, 12, 0], arm_right: [78, -6, 4], forearm_right: [-24, 0, 0], weapon: [-118, 0, 46] }, open(30))], [1.1, {}]]),
  cheer: once(1.4, [[0, {}], [.3, add({ torso: [12, 0, 0], head: [20, 0, 0], arm_left: [105, 0, 55] }, open(40), ears(28))],
    [.9, add({ torso: [8, 8, 0], head: [16, -8, 0], arm_left: [90, 0, 60] }, open(26))], [1.4, {}]]),
};

const file = path.join(__dirname, 'goblin', 'fat_king', 'fat_king.bbmodel'), model = JSON.parse(fs.readFileSync(file));
model.animations = Object.entries(clips).map(([name, clip]) => {
  // every key says whether the one in the fist is there
  const keys = clip.keys.map(([time, pose]) => [time, pose['snack*'] ? pose : add(pose, NONE)]);
  return { uuid: crypto.createHash('md5').update('fat' + name).digest('hex'), name, loop: clip.loop, length: clip.len, snapping: 20,
    animators: keyframes(model, 'fat' + name, { keys }) };
});
fs.writeFileSync(file, JSON.stringify(model));
const hand = path.join(__dirname, 'goblin', 'open_in_blockbench', 'king');
fs.mkdirSync(hand, { recursive: true });
fs.copyFileSync(file, path.join(hand, 'fat_king.bbmodel'));
// and into the mod's place for the king (export_goblins.js takes it from there)
fs.writeFileSync(path.join(__dirname, '..', '..', 'models', 'blockbench', 'goblin_king.bbmodel'), JSON.stringify(Object.assign({}, model, { name: 'goblin_king' })));
console.log('fat_king', Object.keys(clips).join(' '));
