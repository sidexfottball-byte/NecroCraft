// Writes the goblins' animations INTO the .bbmodel files, as ordinary Blockbench keyframes (smooth interpolation), and
// builds the jaw trap. Run after goblin_model.js; afterwards export_goblins.js takes everything into the game.
// Running it again throws away anything edited by hand in Blockbench.
const fs = require('fs'), path = require('path'), crypto = require('crypto');
const dir = path.join(__dirname, '..', '..', 'models', 'blockbench');
const uid = seed => crypto.createHash('md5').update(seed).digest('hex').replace(/(.{8})(.{4})(.{4})(.{4})(.{12})/, '$1-$2-$3-$4-$5');

// A pose: bone -> [x, y, z] degrees added to the standing pose. +x swings a limb forward; for the chest and the head
// -x leans forward. "name@" is a shift in pixels (-z is forward), "name*" a scale.
const add = (...poses) => {
  const out = {};
  for (const pose of poses) for (const [k, v] of Object.entries(pose || {})) out[k] = (out[k] || [0, 0, 0]).map((n, i) => n + v[i]);
  return out;
};
const both = (name, x, y = 0, z = 0) => ({ [name + '_right']: [x, y, z], [name + '_left']: [x, -y, -z] });
const ears = a => ({ ear_right: [0, 0, a], ear_left: [0, 0, -a] });
const once = (len, keys) => ({ len, loop: 'once', keys });
const loop = (len, keys) => ({ len, loop: 'loop', keys });
const wave = (len, steps, pose) => loop(len, Array.from({ length: steps + 1 }, (_, i) => [+(len * i / steps).toFixed(3), pose(i / steps * Math.PI * 2, i % steps)]));

const legs = (s, c, reach, lift) => ({
  thigh_right: [reach * s, 0, 0], thigh_left: [-reach * s, 0, 0],
  shin_right: [-lift * Math.max(0, c), 0, 0], shin_left: [-lift * Math.max(0, -c), 0, 0],
  foot_right: [lift * .45 * Math.max(0, c) - reach * .3 * s, 0, 0], foot_left: [lift * .45 * Math.max(0, -c) + reach * .3 * s, 0, 0],
});

function common(kit) {
  const bag = (y, z, r) => kit === 'gatherer' ? { 'bag@': [0, y, z], bag: [0, 0, r] } : {};
  return {
    idle: wave(2.4, 8, (p) => add({ torso: [-2.5 * Math.sin(p), 0, 0], head: [2 * Math.sin(p - .6), 14 * Math.sin(p / 1) * (Math.cos(p) > 0 ? 1 : .35), 0],
      'root@': [0, -.25 + .25 * Math.cos(p), 0], arm_right: [3 * Math.sin(p), 0, 2 * Math.sin(p)], arm_left: [-3 * Math.sin(p), 0, -2 * Math.sin(p)] },
      ears(5 * Math.sin(p * 2)), bag(0, 0, 0))),
    walk: wave(.8, 8, (p) => {
      const s = Math.sin(p), c = Math.cos(p);
      return add(legs(s, c, 36, 52), { 'root@': [0, .9 * Math.abs(c) - .4, 0], torso: [-6, 7 * s, 3 * c], head: [4, -6 * s, -2 * c],
        arm_right: [-24 * s, 0, 0], arm_left: [kit === 'gatherer' ? 6 * s : 24 * s, 0, 0], forearm_right: [10 + 10 * s, 0, 0] },
        ears(7 * Math.sin(p * 2)), bag(.5 * Math.abs(s), .9 * Math.sin(p * 2), 4 * s));
    }),
    run: wave(.5, 8, (p) => {
      const s = Math.sin(p), c = Math.cos(p);
      return add(legs(s, c, 58, 80), { 'root@': [0, 1.8 * Math.abs(c) - .8, 0], torso: [-24, 11 * s, 5 * c], head: [20, -9 * s, 0],
        arm_right: [-48 * s + 12, 0, 8], arm_left: [kit === 'gatherer' ? -22 + 10 * s : 48 * s + 12, 0, -8],
        forearm_right: [30, 0, 0], forearm_left: [kit === 'gatherer' ? 0 : 30, 0, 0] },
        ears(-18 + 9 * Math.sin(p * 2)), bag(2.2 * Math.abs(s), 2.4 + 1.4 * Math.sin(p * 2), 12 * s));
    }),
    hurt: once(.4, [[0, {}], [.08, add({ torso: [20, 0, 0], head: [26, 0, 12], 'root@': [0, 0, 2] }, both('arm', -20, 0, 34), ears(-30))], [.4, {}]]),
    death: once(1, [[0, {}], [.15, add({ torso: [26, 0, 0], head: [30, 0, 14], 'root@': [0, 2.5, 1] }, both('arm', 60, 0, 50), both('thigh', 24), ears(24))],
      [.45, add({ root: [62, 0, 6], 'root@': [0, 3.6, 3], head: [-14, 0, -8] }, both('arm', 120, 0, 40), both('thigh', 50), both('shin', -30), ears(-20))],
      [.62, add({ root: [88, 0, 8], 'root@': [0, 2, 4], head: [-4, 0, -18] }, both('arm', 140, 0, 56), both('thigh', 22), both('shin', -14), ears(-34))],
      [.76, add({ root: [80, 0, 8], 'root@': [0, 3, 4], head: [-8, 0, -16] }, both('arm', 134, 0, 56), both('thigh', 40), both('shin', -26), ears(-22))],
      [1, add({ root: [90, 0, 8], 'root@': [0, 2, 4], head: [0, 0, -24] }, both('arm', 150, 0, 60), both('thigh', 12), both('shin', -6), ears(-36))]]),
  };
}

// What any of them may do together with the others: thrown through the air, hanging on somebody, springing off a shield.
function together() {
  return {
    fly: wave(.4, 4, (p) => add({ root: [-68, 0, 0], 'root@': [0, 8, -2], head: [52, 0, 8 * Math.sin(p)] },
      both('arm', 134, 0, 12 + 8 * Math.sin(p)), { thigh_right: [-40 - 14 * Math.sin(p), 0, 0], thigh_left: [-40 + 14 * Math.sin(p), 0, 0] }, both('shin', 24), ears(-30))),
    cling: wave(.5, 4, (p) => add({ torso: [-14 + 10 * Math.sin(p * 2), 9 * Math.sin(p), 0], head: [20 - 24 * Math.max(0, Math.sin(p * 2)), 0, 14 * Math.sin(p)] },
      { arm_right: [92 + 22 * Math.sin(p), -18, 0], arm_left: [92 - 22 * Math.sin(p), 18, 0], forearm_right: [30, 0, 0], forearm_left: [30, 0, 0] },
      both('thigh', 52), both('shin', -34), ears(20 * Math.sin(p * 2)))),
    leap: once(1, [[0, {}], [.14, add({ 'root@': [0, -3, 0], torso: [-30, 0, 0], head: [24, 0, 0] }, both('arm', -30, 0, 20), both('thigh', 48), both('shin', -88), both('foot', 36))],
      [.36, add({ torso: [20, 0, 0], head: [-8, 0, 0] }, both('arm', 176, 0, 16), both('thigh', -16), both('shin', -20), ears(26))],
      [.6, add({ torso: [-8, 0, 0], head: [8, 0, 0] }, both('arm', 150, 0, 8), both('thigh', 54), both('shin', -90), ears(14))],
      [.78, add({ 'root@': [0, -2.6, 0], torso: [-44, 0, 0], head: [30, 0, 0] }, both('arm', 40, 0, 0), both('thigh', 44), both('shin', -76), both('foot', 30), ears(-28))],
      [1, {}]]),
  };
}

const OWN = {
  king: () => {
    const seat = add({ 'root@': [0, .6, 1], torso: [20, 0, 0], head: [-14, 0, 0] }, both('thigh', 56), both('shin', -34), both('foot', -14),
      { arm_right: [8, 0, 6], forearm_right: [-4, 0, 0], arm_left: [20, 0, -8], forearm_left: [34, 0, 0] });
    return {
      sit: wave(3, 8, (p) => add(seat, { head: [3 * Math.sin(p), 18 * Math.sin(p), 0], torso: [1.5 * Math.sin(p), 0, 0] }, ears(5 * Math.sin(p * 2)))),
      attack: once(.8, [[0, {}], [.24, add({ torso: [14, -30, 0], head: [-6, 24, 0], arm_right: [140, 0, 20], forearm_right: [20, 0, 0] }, { scepter: [-20, 0, 0] })],
        [.34, add({ torso: [-28, 24, 0], head: [18, -18, 0], arm_right: [52, -14, 0], forearm_right: [-22, 0, 0], 'root@': [0, -1.4, -3] }, { scepter: [-102, -40, 26] }, ears(-22))],
        [.8, {}]]),
      // the sceptre swung up and pointed at the enemy: "at them!"
      order: once(1.1, [[0, {}], [.26, add({ torso: [20, 0, 0], head: [18, 0, 0], arm_right: [168, 0, 10], arm_left: [30, 0, -40], 'root@': [0, 1, 0] }, { scepter: [58, 0, -70] }, ears(24))],
        [.46, add({ torso: [-20, 14, 0], head: [12, -10, 0], arm_right: [82, -6, 4], forearm_right: [-30, 0, 0], arm_left: [-20, 0, -40] }, { scepter: [-144, 0, 84] }, ears(-18))],
        [.86, add({ torso: [-18, 12, 0], head: [10, -8, 0], arm_right: [86, -6, 4], forearm_right: [-30, 0, 0], arm_left: [-20, 0, -40] }, { scepter: [-142, 0, 84] })], [1.1, {}]]),
      // both hands, a hop, and down on the ground
      slam: once(1.3, [[0, {}], [.24, add({ 'root@': [0, -2.6, 0], torso: [-18, 0, 0] }, both('thigh', 40), both('shin', -72), both('foot', 30))],
        [.48, add({ 'root@': [0, 5, 0], torso: [28, 0, 0], head: [-10, 0, 0] }, both('arm', 170, 0, 10), both('thigh', 24), both('shin', -50), { scepter: [-184, 0, 102] }, ears(28))],
        [.62, add({ 'root@': [0, -3.4, -3], torso: [-46, 0, 0], head: [28, 0, 0] }, { arm_right: [66, -26, -10], forearm_right: [-24, 0, 0], arm_left: [66, 26, 10] }, both('thigh', 48), both('shin', -84), both('foot', 34), { scepter: [-106, 0, 54] }, ears(-34))],
        [.92, add({ 'root@': [0, -3.2, -3], torso: [-44, 0, 0], head: [26, 0, 0] }, { arm_right: [64, -26, -10], forearm_right: [-24, 0, 0], arm_left: [64, 26, 10] }, both('thigh', 48), both('shin', -84), both('foot', 34), { scepter: [-104, 0, 54] })], [1.3, {}]]),
      cheer: once(1.4, [[0, {}], [.3, add({ torso: [18, 0, 0], head: [24, 0, 0] }, both('arm', 110, 0, -55), { scepter: [-140, 0, 42] }, ears(30))], [.9, add({ torso: [16, 10, 0], head: [22, -10, 0] }, both('arm', 100, 0, -60), { scepter: [-124, 0, 36] }, ears(20))], [1.4, {}]]),
    };
  },
  defender: () => {
    // the shield's angles that keep it upright before them with the arm and the body as they stand
    const stand = add({ 'root@': [0, -1.4, 0], torso: [-10, -8, 0], head: [8, 8, 0], arm_left: [34, 28, 14], forearm_left: [16, 0, 0], arm_right: [-16, 0, 6] },
      { thigh_left: [28, 0, 0], shin_left: [-32, 0, 0], thigh_right: [-12, 0, 0], shin_right: [-14, 0, 0], shield: [-39, 7, 7] });
    // down on one knee, the shield flat over the head: a step for whoever comes running
    const step = add({ 'root@': [0, -3.6, 0], torso: [-26, 0, 0], head: [30, 0, 0], arm_left: [132, 20, 8], forearm_left: [20, 0, 0], arm_right: [150, -20, -8], forearm_right: [24, 0, 0] },
      { thigh_left: [58, 0, 0], shin_left: [-92, 0, 0], thigh_right: [-6, 0, 0], shin_right: [-84, 0, 0], shield: [-48, 14, -30] });
    return {
      guard: wave(1.6, 8, (p) => add(stand, { 'root@': [0, .3 * Math.sin(p), 0] }, ears(4 * Math.sin(p * 2)))),
      // the shield is driven forward
      attack: once(.75, [[0, {}], [.2, add(stand, { torso: [8, 28, 0], head: [-4, -24, 0], arm_left: [-26, 0, 0], 'root@': [0, 0, 2.4] }, { shield: [12, -23, 25] })],
        [.32, add(stand, { torso: [-24, -26, 0], head: [16, 22, 0], arm_left: [44, 6, 0], forearm_left: [-20, 0, 0], 'root@': [0, -1, -6] }, { shield: [-10, 19, -28] }, ears(-26))],
        [.48, add(stand, { torso: [-22, -24, 0], head: [14, 20, 0], arm_left: [40, 6, 0], forearm_left: [-18, 0, 0], 'root@': [0, -1, -5.4] }, { shield: [-9, 18, -25] })], [.75, {}]]),
      block: once(.6, [[0, {}], [.08, add(stand, { 'root@': [0, -1.4, 2], torso: [12, 0, 0], head: [-12, 0, 0] }, { shield: [-22, -1, -1] }, ears(-20))], [.4, add(stand, { 'root@': [0, -1.2, 1] })], [.6, {}]]),
      crouch: once(1.6, [[0, {}], [.24, step], [1, add(step, { 'root@': [0, .3, 0] })], [1.14, add(step, { 'root@': [0, -.8, 0] })], [1.3, add({ 'root@': [0, 1.6, 0], torso: [14, 0, 0] }, both('arm', 120, 0, 20), { shield: [-60, 10, -20] })], [1.6, {}]]),
      cheer: once(1.4, [[0, {}], [.3, add({ torso: [14, 0, 0], head: [20, 0, 0] }, both('arm', 140, 0, 20), { shield: [-100, 0, 0] }, ears(28))], [.9, add({ torso: [10, 0, 0] }, both('arm', 130, 0, 24), { shield: [-90, 0, 0] })], [1.4, {}]]),
    };
  },
  shaman: () => {
    const beat = (right, left) => add({ 'root@': [0, -1.2, 0], torso: [-16, 0, 0], head: [8, 0, 0] }, both('thigh', 18), both('shin', -32),
      { arm_right: [30 + right, -34, -30], forearm_right: [30 + right * .7, 0, 0], arm_left: [34 + left, 22, 0], forearm_left: [30 + left * .7, 0, 0],
        // the staff stays upright while its hand beats the drum
        staff: [-56 - 2 * right, .8 * right - 36, 25 + 1.3 * right] });
    return {
      attack: once(.8, [[0, {}], [.24, add({ torso: [10, -28, 0], arm_right: [-30, 0, 0], forearm_right: [40, 0, 0] })],
        [.34, add({ torso: [-22, 22, 0], arm_right: [78, -12, -20], forearm_right: [-20, 0, 0], 'root@': [0, -1, -3] }, { staff: [-132, 0, 54] })], [.8, {}]]),
      // the staff lifted high and swayed about, the free hand held out to the wounded one
      heal: once(1.5, [[0, {}], ...[.3, .52, .74, .96].map((t, i) => [t, add({ torso: [12, i % 2 ? 12 : -12, 0], head: [16, i % 2 ? -8 : 8, i % 2 ? 10 : -10],
        arm_right: [156 + (i % 2 ? 10 : -10), 0, 14], forearm_right: [8, 0, 0], arm_left: [78, 20, -20], forearm_left: [-8, 0, 0], staff: [-166, 0, 106] }, ears(i % 2 ? 24 : 6))]),
        [1.18, add({ torso: [-16, 0, 0], arm_right: [90, 0, 0], arm_left: [60, 0, 0], staff: [-106, -40, 68] })], [1.5, {}]]),
      drum: once(1.8, [[0, {}], [.2, beat(46, 10)], [.34, beat(-4, 46)], [.5, beat(46, -4)], [.66, beat(-4, 46)], [.8, beat(46, -4)], [.94, beat(-4, 46)],
        [1.1, beat(46, -4)], [1.24, beat(-4, 46)], [1.42, beat(56, 56)], [1.56, beat(-8, -8)], [1.8, {}]]),
      cheer: once(1.4, [[0, {}], [.3, add({ 'root@': [0, 3, 0], torso: [14, 0, 0] }, both('arm', 110, 0, -55), ears(28))], [.9, add(both('arm', 100, 0, -60))], [1.4, {}]]),
    };
  },
  trader: () => ({
    attack: once(.8, [[0, {}], [.24, add({ torso: [10, -26, 0], arm_right: [120, 0, 24] })], [.34, add({ torso: [-26, 20, 0], arm_right: [46, -14, 0] })], [.8, {}]]),
    // rubbing the hands together and bowing to a customer
    greet: once(1.6, [[0, {}], ...[.3, .46, .62, .78, .94].map((t, i) => [t, add({ torso: [-22, 0, 0], head: [20, 0, i % 2 ? 9 : -9],
      arm_right: [44 + (i % 2 ? 8 : -8), 26, -6], forearm_right: [44, 0, 0], arm_left: [44 + (i % 2 ? -8 : 8), -26, 6], forearm_left: [44, 0, 0] }, ears(i % 2 ? 18 : 4))]),
      [1.2, add({ torso: [6, 0, 0], head: [8, 0, 0], arm_right: [60, 10, 20], forearm_right: [30, 0, 0] })], [1.6, {}]]),
    cheer: once(1.4, [[0, {}], [.3, add({ torso: [10, 0, 0] }, both('arm', 105, 0, -60), ears(28))], [.9, add(both('arm', 95, 0, -64))], [1.4, {}]]),
  }),
  gatherer: () => {
    const crouch = add({ 'root@': [0, -2.4, 0], torso: [-22, 0, 0], head: [18, 0, 0] }, both('thigh', 42), both('shin', -76), both('foot', 32));
    // the bag is swung round to the front, the flap flies open, the loot goes in with both hands
    const front = { 'bag@': [6.8, .6, -14], bag: [0, 10, 0] };
    const open = { bag_flap: [-120, 0, 0], 'bag_strap*': [-1, -1, -1] };
    const down = { arm_right: [38, -22, -8], forearm_right: [22, 0, 0], arm_left: [64, 26, 6], forearm_left: [10, 0, 0] };
    const up = { arm_right: [112, -34, -6], forearm_right: [50, 0, 0], arm_left: [72, 30, 10], forearm_left: [6, 0, 0] };
    const into = { arm_right: [58, -52, -14], forearm_right: [-6, 0, 0], arm_left: [68, 28, 8], forearm_left: [8, 0, 0] };
    return {
      // no blade: a lunge, the long arm shoots out, and the fist comes back to the chest with whatever it caught
      attack: once(.6, [[0, {}], [.16, add({ torso: [10, -34, 0], head: [-4, 28, 0], arm_right: [-30, 10, 30], forearm_right: [60, 0, 0], 'root@': [0, -.8, 2] }, ears(12))],
        [.3, add({ torso: [-30, 36, 0], head: [20, -28, 0], arm_right: [92, -16, -12], forearm_right: [-26, 0, 0], 'root@': [0, -1.4, -5] }, { thigh_left: [40, 0, 0], shin_left: [-38, 0, 0], thigh_right: [-30, 0, 0] }, ears(-24))],
        [.44, add({ torso: [-6, -12, 0], head: [6, 10, 0], arm_right: [20, -40, -22], forearm_right: [86, 0, 0], 'root@': [0, -.4, -1] }, ears(18))], [.6, {}]]),
      grab: once(1.7, [[0, {}], [.2, add(crouch, down, { head: [-12, -10, 0] })], [.36, add(crouch, down, { head: [-14, 6, 0], forearm_right: [26, 0, 0] })],
        [.56, add(up, front, { torso: [4, 0, 0], head: [6, 0, 0], 'root@': [0, .8, 0] }, ears(20))],
        [.72, add(crouch, up, front, open, ears(8))], [.9, add(crouch, into, front, open, { torso: [-14, 0, 0], 'bag*': [.12, -.1, .08] })],
        [1.02, add(crouch, up, front, open, { forearm_right: [-30, 0, 0] })], [1.16, add(crouch, into, front, open, { torso: [-16, 0, 0], 'bag*': [.16, -.14, .1] })],
        [1.32, add(crouch, down, front, { 'bag*': [-.04, .08, -.04] }, ears(-10))], [1.5, add({ 'bag@': [2, 2.6, -4], torso: [6, 20, 0] }, ears(12))], [1.7, {}]]),
      cheer: once(1.4, [[0, {}], [.16, add(crouch)], [.34, add({ 'root@': [0, 5, 0], torso: [14, 0, 0], head: [22, 0, 0] }, both('arm', 150, 0, 24), both('thigh', 26), both('shin', -46), ears(30))],
        [.52, add(crouch, both('arm', 130, 0, 30))], [.72, add({ 'root@': [0, 4, 0], torso: [10, 22, 0], head: [18, -18, 10] }, both('arm', 160, 0, 18), { thigh_right: [44, 0, 0], shin_right: [-60, 0, 0] }, ears(26))],
        [.92, add(crouch, both('arm', 120, 0, 34))], [1.12, add({ 'root@': [0, 2.6, 0], torso: [8, -18, 0] }, both('arm', 150, 0, 20), { thigh_left: [44, 0, 0], shin_left: [-60, 0, 0] }, ears(18))], [1.4, {}]]),
      // a tamed one sets traps: crouched, both hands at work on the ground
      set_trap: once(1.6, [[0, {}], [.22, add(crouch, down)], [.4, add(crouch, into)], [.52, add(crouch, down)], [.68, add(crouch, into)], [.8, add(crouch, down)],
        [.96, add(crouch, into)], [1.1, add(crouch, down)], [1.3, add(crouch, down, { head: [-8, 24, 0] }, ears(18))], [1.6, {}]]),
      sneak: wave(1.2, 8, (p) => {
        const s = Math.sin(p), c = Math.cos(p);
        return add(crouch, legs(s, c, 28, 40), { torso: [-8, 6 * s, 0], head: [10, 22 * Math.sin(p), 0], arm_right: [26, -8, 0], forearm_right: [30, 0, 0],
          'bag@': [0, 0, .8 * Math.sin(p * 2)] }, ears(14 + 6 * Math.sin(p * 2)));
      }),
    };
  },
  trapper: () => {
    const crouch = add({ 'root@': [0, -3, 0], torso: [-28, 0, 0], head: [22, 0, 0] }, both('thigh', 52), both('shin', -94), both('foot', 40));
    const set = { arm_left: [52, 26, 4], forearm_left: [4, 0, 0] };
    const high = add(crouch, set, { arm_right: [86, 0, 12], forearm_right: [46, 0, 0] });
    const low = add(crouch, set, { arm_right: [30, 0, 12], forearm_right: [-8, 0, 0], torso: [-7, 0, 0], 'root@': [0, -.5, 0] });
    return {
      attack: once(.8, [[0, {}], [.24, add({ torso: [22, -14, 0], head: [-12, 10, 0], arm_right: [168, 0, 18], forearm_right: [44, 0, 0], arm_left: [50, 0, -20], 'root@': [0, 1.2, 1] }, ears(16))],
        [.34, add({ torso: [-34, 8, 0], head: [22, -6, 0], arm_right: [46, -18, 0], forearm_right: [-20, 0, 0], arm_left: [-30, 0, -24], 'root@': [0, -1.8, -4] }, { thigh_left: [40, 0, 0], shin_left: [-46, 0, 0], thigh_right: [-26, 0, 0] }, ears(-24))],
        [.5, add({ torso: [-30, 8, 0], head: [20, -6, 0], arm_right: [40, -20, 0], 'root@': [0, -1.6, -4] })], [.8, {}]]),
      set_trap: once(1.6, [[0, {}], [.22, add(crouch, set, { arm_right: [46, 0, 12] })], [.4, high], [.52, low], [.68, high], [.8, low], [.96, high], [1.1, low],
        [1.3, add(crouch, set, { arm_right: [40, 0, 12], head: [-8, 24, 0] }, ears(18))], [1.6, {}]]),
      netthrow: once(.9, [[0, {}], [.3, add({ torso: [14, -50, 0], head: [-6, 42, 0], arm_right: [120, 40, 30], forearm_right: [40, 0, 0], arm_left: [70, 20, 0], 'root@': [0, -.8, 2] }, ears(14))],
        [.45, add({ torso: [-26, 40, 0], head: [16, -32, 0], arm_right: [84, -34, -10], forearm_right: [-24, 0, 0], arm_left: [-20, 0, -30], 'root@': [0, -1.6, -4] }, { thigh_left: [40, 0, 0], shin_left: [-40, 0, 0] }, ears(-26))],
        [.66, add({ torso: [-24, 44, 0], arm_right: [50, -40, -20] })], [.9, {}]]),
      gloat: wave(1.2, 12, (p, i) => add({ torso: [-12 + 3 * Math.sin(p * 4), 0, 0], head: [16 + 7 * Math.sin(p * 4), 10 * Math.sin(p), 0],
        'root@': [0, .5 * Math.abs(Math.sin(p * 4)), 0], arm_right: [78, 0, 46 + 14.4 * Math.sin(p * 3)], forearm_right: [22 + 12 * Math.sin(p * 3), 0, 0],
        arm_left: [74, 40 - 10 * Math.sin(p * 3), 12], forearm_left: [34 - 12 * Math.sin(p * 3), 0, 0] }, ears(10 * Math.sin(p * 4)))),
    };
  },
  warrior: () => {
    const guard = add({ 'root@': [0, -1.2, 0], torso: [-8, 18, 0], head: [6, -16, 0] }, { thigh_left: [26, 0, 0], shin_left: [-30, 0, 0], thigh_right: [-10, 0, 0], shin_right: [-14, 0, 0] });
    // the rest pose keeps the spear upright: chest + arm + forearm + spear = -90 lays it flat, point ahead
    const level = (arm, fore, torso) => ({ spear: [-90 - torso - arm - fore, 0, 30] });
    return {
      guard: wave(1.6, 8, (p) => add(guard, { 'root@': [0, .4 * Math.sin(p), 0], arm_right: [12 + 3 * Math.sin(p), 0, -14], forearm_right: [4, 0, 0], arm_left: [34, 16, -6] },
        level(12, 4, -8), { spear: [14 + 3 * Math.sin(p), 0, 0] }, ears(4 * Math.sin(p * 2)))),
      attack: once(.75, [[0, {}], [.22, add({ torso: [8, -42, 0], head: [-4, 36, 0], 'root@': [0, -.8, 3], arm_right: [-46, 0, -22], forearm_right: [34, 0, 0], arm_left: [70, 10, 0] }, level(-46, 34, 8), ears(14))],
        [.33, add({ torso: [-30, 30, 0], head: [22, -24, 0], 'root@': [0, -2.4, -7], arm_right: [100, -14, -30], forearm_right: [-34, 0, 0], arm_left: [-34, 0, -30] },
          { spear: [-125, 0, 50], thigh_left: [56, 0, 0], shin_left: [-54, 0, 0], thigh_right: [-44, 0, 0], shin_right: [-8, 0, 0] }, ears(-30))],
        [.48, add({ torso: [-28, 28, 0], head: [20, -22, 0], 'root@': [0, -2.4, -6.5], arm_right: [96, -14, -30], forearm_right: [-30, 0, 0], arm_left: [-30, 0, -28] },
          { spear: [-127, 0, 50], thigh_left: [52, 0, 0], shin_left: [-50, 0, 0], thigh_right: [-40, 0, 0] })], [.75, {}]]),
      attack2: once(.9, [[0, {}], [.28, add({ torso: [4, -70, 0], head: [0, 56, 0], 'root@': [0, -1.6, 1], arm_right: [90, 20, 20], forearm_right: [6, 0, 0], arm_left: [60, 50, 0] }, { spear: [-190, 0, 60] }, both('thigh', 18), both('shin', -36))],
        [.4, add({ torso: [-14, 6, 0], head: [8, -4, 0], 'root@': [0, -2, -2], arm_right: [70, 0, 20], forearm_right: [-10, 0, 0], arm_left: [20, 0, -40] }, { spear: [-150, 0, 60] }, both('thigh', 18), both('shin', -36), ears(-18))],
        [.52, add({ torso: [-16, 78, 0], head: [8, -60, 0], 'root@': [0, -1.8, -2], arm_right: [20, -40, -10], forearm_right: [0, 0, 0], arm_left: [-20, 0, -50] }, { spear: [-86, 0, -20] }, both('thigh', 18), both('shin', -36), ears(-24))],
        [.9, {}]]),
      // drawn back over the shoulder, then the whole body goes after it; the spear leaves the hand at half a second
      'throw': once(.9, [[0, {}], [.34, add({ torso: [18, -48, 0], head: [-8, 40, 0], 'root@': [0, -1, 3], arm_right: [150, 20, 24], forearm_right: [30, 0, 0], arm_left: [86, 20, -10] }, level(150, 30, 18), { thigh_left: [34, 0, 0], thigh_right: [-14, 0, 0], shin_right: [-26, 0, 0] }, ears(16))],
        [.5, add({ torso: [-30, 34, 0], head: [20, -26, 0], 'root@': [0, -2, -5], arm_right: [78, -16, -6], forearm_right: [-24, 0, 0], arm_left: [-34, 0, -30] }, level(78, -24, -30), { thigh_left: [52, 0, 0], shin_left: [-48, 0, 0], thigh_right: [-40, 0, 0] }, ears(-28))],
        [.66, add({ torso: [-34, 40, 0], head: [22, -30, 0], 'root@': [0, -2.2, -5], arm_right: [30, -30, -14], arm_left: [-30, 0, -28] }, ears(-18))], [.9, {}]]),
      // a small one snatched up over the head and flung: it leaves the hands at .7 s
      heave: once(1.1, [[0, {}], [.2, add({ 'root@': [0, -2.8, 0], torso: [-36, 0, 0], head: [22, 0, 0], spear: [-60, 0, -70] }, both('arm', 66, 0, -6), both('thigh', 44), both('shin', -80), both('foot', 32))],
        [.44, add({ 'root@': [0, .6, 1], torso: [22, 0, 0], head: [-6, 0, 0], spear: [-130, 0, -80] }, both('arm', 172, 0, 4), both('shin', -8), ears(20))],
        [.58, add({ 'root@': [0, 0, 3], torso: [34, 0, 0], spear: [-130, 0, -80] }, both('arm', 188, 0, 6), ears(24))],
        [.72, add({ 'root@': [0, -1.8, -5], torso: [-34, 0, 0], head: [24, 0, 0], spear: [-80, 0, -50] }, both('arm', 84, 0, 0), { thigh_left: [46, 0, 0], shin_left: [-42, 0, 0], thigh_right: [-30, 0, 0] }, ears(-30))],
        [1.1, {}]]),
      // down for the spear on the ground and up again with it
      pickup: once(.8, [[0, {}], [.3, add({ 'root@': [0, -3, -1], torso: [-48, 0, 0], head: [30, 0, 0], arm_right: [70, 0, -10], forearm_right: [-20, 0, 0], arm_left: [-20, 0, -20] }, both('thigh', 48), both('shin', -86), both('foot', 36), ears(-12))],
        [.44, add({ 'root@': [0, -3, -1], torso: [-46, 0, 0], head: [26, 0, 0], arm_right: [64, 0, -10], arm_left: [-20, 0, -20] }, both('thigh', 48), both('shin', -86), both('foot', 36))], [.8, {}]]),
      block: once(.6, [[0, {}], [.08, add(guard, { 'root@': [0, -1.4, 1.6], torso: [10, -18, 0], arm_right: [66, -48, -34], forearm_right: [10, 0, 0], arm_left: [86, 34, 6], forearm_left: [12, 0, 0], head: [-10, 0, 0] }, { spear: [-48, 0, -66] }, ears(-22))],
        [.38, add(guard, { 'root@': [0, -1.2, 1], torso: [6, -18, 0], arm_right: [62, -46, -32], forearm_right: [10, 0, 0], arm_left: [82, 32, 6], forearm_left: [12, 0, 0] }, { spear: [-46, 0, -64] })], [.6, {}]]),
      warcry: once(1.5, [[0, {}], [.22, add({ 'root@': [0, -2.6, 0], torso: [-30, 0, 0], head: [-16, 0, 0] }, both('arm', 28, 0, 8), both('thigh', 40), both('shin', -72), both('foot', 30), ears(-16))],
        [.44, add({ 'root@': [0, 1.4, 0], torso: [30, 0, 0], head: [38, 0, 0], arm_right: [150, 0, 12], forearm_right: [10, 0, 0], arm_left: [40, 0, -74], forearm_left: [30, 0, 0] }, { spear: [-190, 0, 20] }, ears(28))],
        ...[.56, .68, .8, .92, 1.04].map((t, i) => [t, add({ 'root@': [0, 1.2, 0], torso: [28, i % 2 ? 7 : -7, 0], head: [36, i % 2 ? -12 : 12, i % 2 ? 8 : -8], arm_right: [150 + (i % 2 ? 14 : -6), 0, 12], forearm_right: [10, 0, 0], arm_left: [40, 0, -74 - (i % 2) * 10], forearm_left: [30 + (i % 2) * 14, 0, 0] }, { spear: [-190 - (i % 2 ? 14 : -6), 0, 20] }, ears(i % 2 ? 36 : 16))]),
        [1.2, add({ torso: [-18, 0, 0], arm_right: [60, 0, 0] }, { spear: [-60, 0, 0] }, both('thigh', 26), both('shin', -46), { 'root@': [0, -1.8, 0] })], [1.5, {}]]),
    };
  },
};

function keyframes(model, name, clip) {
  const ids = {};
  (function walk(node) {
    if (typeof node === 'string') return;
    ids[node.name] = node.uuid;
    node.children.forEach(walk);
  })(model.outliner[0]);
  const channels = new Map();
  for (const [, pose] of clip.keys) for (const key of Object.keys(pose)) channels.set(key, true);
  const animators = {};
  for (const key of channels.keys()) {
    const bone = key.replace(/[@*]$/, ''), channel = key.endsWith('@') ? 'position' : key.endsWith('*') ? 'scale' : 'rotation';
    if (!ids[bone]) continue;
    const animator = animators[ids[bone]] || (animators[ids[bone]] = { name: bone, type: 'bone', keyframes: [] });
    for (const [time, pose] of clip.keys) {
      let v = pose[key] || [0, 0, 0];
      // Blockbench keeps the turn about x and y of an animation the other way round
      if (channel === 'rotation') v = [-v[0], -v[1], v[2]];
      // ...and the shift along x too; export_goblins.js turns it back for the game
      if (channel === 'position') v = [-v[0], v[1], v[2]];
      if (channel === 'scale') v = v.map(n => n + 1);
      v = v.map(n => +n.toFixed(2) || 0);
      animator.keyframes.push({ channel, time, uuid: uid(name + bone + channel + time), interpolation: 'catmullrom',
        data_points: [{ x: v[0], y: v[1], z: v[2] }] });
    }
  }
  return animators;
}

for (const kit of ['gatherer', 'trapper', 'warrior', 'defender', 'shaman', 'trader']) {
  const file = path.join(dir, 'goblin_' + kit + '.bbmodel'), model = JSON.parse(fs.readFileSync(file));
  const clips = Object.assign(common(kit), together(), OWN[kit]());
  model.animations = Object.entries(clips).map(([name, clip]) => ({ uuid: uid(kit + name), name, loop: clip.loop, length: clip.len, snapping: 20,
    animators: keyframes(model, kit + name, clip) }));
  fs.writeFileSync(file, JSON.stringify(model));
  console.log(kit, Object.keys(clips).join(' '));
}

// ------------------------------------------------------------------------------------------------ the jaw trap
const source = JSON.parse(fs.readFileSync(path.join(dir, 'goblin_trapper.bbmodel')));
const TILES = { steel: 13, leather2: 8, black: 4, rope: 18, red: 9, wood: 14 };
const cubes = [], nodes = {};
const bone = (name, parent, origin) => {
  nodes[name] = { name, uuid: uid('trap' + name), origin, rotation: [0, 0, 0], children: [] };
  if (parent) nodes[parent].children.push(nodes[name]);
};
const box = (b, color, from, to) => {
  const i = TILES[color], tx = (i % 8) * 16, ty = Math.floor(i / 8) * 16;
  const [w, h, d] = [0, 1, 2].map(k => Math.min(16, Math.max(1, Math.round(to[k] - from[k]))));
  const rect = (a, c) => ({ uv: [tx, ty, tx + a, ty + c], texture: 0 });
  const e = { name: color, uuid: uid('trapcube' + cubes.length), type: 'cube', box_uv: false, from, to, origin: [0, 0, 0], rotation: [0, 0, 0],
    faces: { north: rect(w, h), south: rect(w, h), east: rect(d, h), west: rect(d, h), up: rect(w, d), down: rect(w, d) } };
  cubes.push(e);
  nodes[b].children.push(e.uuid);
};
bone('trap', null, [0, 0, 0]);
box('trap', 'leather2', [-7, 0, -1], [7, .8, 1]);
box('trap', 'black', [-2.4, .8, -2.4], [2.4, 1.4, 2.4]);
box('trap', 'red', [-1, 1.4, -1], [1, 1.7, 1]);
for (const x of [-7.4, 5.8]) box('trap', 'steel', [x, .2, -1.4], [x + 1.6, 1.8, 1.4]);
for (const z of [3, 5, 7]) box('trap', 'steel', [-.5, 0, z + 3], [.5, .5, z + 4.4]);
box('trap', 'wood', [-1.2, 0, 14], [1.2, 3, 16]);
for (const s of [1, -1]) {
  const jaw = s > 0 ? 'jaw_back' : 'jaw_front';
  bone(jaw, 'trap', [0, 1, 0]);
  const z = (a, b) => s > 0 ? [a, b] : [-b, -a];
  const at = (color, x0, x1, y0, y1, a, b) => box(jaw, color, [x0, y0, z(a, b)[0]], [x1, y1, z(a, b)[1]]);
  at('steel', -6.4, 6.4, .6, 1.6, 6, 7.2);
  for (const x of [-6.4, 5.2]) at('steel', x, x + 1.2, .6, 1.6, 0, 6);
  for (let x = -4.8; x < 4.6; x += 2.4) {
    at('steel', x + (s > 0 ? 0 : 1.2), x + (s > 0 ? 1 : 2.2), 1.6, 3.4, 6.2, 7);
    at('steel', x + (s > 0 ? .2 : 1.4), x + (s > 0 ? .8 : 2), 3.4, 4.4, 6.3, 6.9);
  }
}
const trap = { meta: source.meta, name: 'goblin_trap', resolution: source.resolution, elements: cubes, outliner: [nodes.trap], textures: source.textures };
trap.animations = [['snap', once(.4, [[0, {}], [.08, { jaw_back: [-96, 0, 0], jaw_front: [96, 0, 0], 'trap@': [0, 2.4, 0] }],
  [.16, { jaw_back: [-72, 0, 0], jaw_front: [72, 0, 0] }], [.26, { jaw_back: [-90, 0, 0], jaw_front: [90, 0, 0] }], [.4, { jaw_back: [-88, 0, 0], jaw_front: [88, 0, 0] }]])]]
  .map(([name, clip]) => ({ uuid: uid('trap' + name), name, loop: 'hold', length: clip.len, snapping: 20, animators: keyframes(trap, 'trap' + name, clip) }));
fs.writeFileSync(path.join(dir, 'goblin_trap.bbmodel'), JSON.stringify(trap));
console.log('trap', cubes.length, 'cubes');
