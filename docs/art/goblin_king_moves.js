// The goblin king's new moves, written straight into the game mesh (models/entity/goblin_king.json.gz):
//  - the crown is split off the head into its own bone "crown", so that it can be knocked off and hidden;
//  - "fork_throw": a short coil and the fork hurled at the target (the pinning move of before is removed);
//  - "cage_drop": both hands up to the cage on the back, lifted over the head and thrown forward;
//  - "coins": the left hand to the purse and a wide throw to the side.
// Run with: node docs/art/goblin_king_moves.js   (safe to run again: it replaces what it made before)
const fs = require('fs'), zlib = require('zlib');
const FILE = 'src/main/resources/assets/necrocraft/models/entity/goblin_king.json.gz';
const j = JSON.parse(zlib.gunzipSync(fs.readFileSync(FILE)));
const bone = n => { const i = j.bones.findIndex(b => b.n === n); if (i < 0) throw new Error('no bone ' + n); return i; };

// ---------------------------------------------------------------- the crown
if (!j.bones.some(b => b.n === 'crown')) {
  const head = j.bones[bone('head')];
  const split = (list) => {
    const keep = [], crown = [];
    for (let i = 0; i + 20 <= list.length; i += 20) {
      let low = 1e9;
      for (let k = 0; k < 4; k++) low = Math.min(low, list[i + k * 5 + 1]);
      (low >= 33 ? crown : keep).push(...list.slice(i, i + 20));
    }
    return [keep, crown];
  };
  const [q, cq] = split(head.q), [g, cg] = split(head.g || []);
  head.q = q; head.g = g;
  j.bones.push({ n: 'crown', p: bone('head'), o: [0.8, 34.8, -2], r: [0, 0, 0], q: cq, g: cg });
  console.log('crown split off:', cq.length / 20, 'faces');
}

// ---------------------------------------------------------------- clips
const smooth = t => t * t * (3 - 2 * t);
// Easings for a key: how the move comes INTO it. "in" speeds up (a blow landing), "out" slows down (a wind-up settling),
// "back" overshoots and settles (the follow-through), "smooth" eases both ends.
const EASE = {
  smooth,
  in: t => t * t * t,
  out: t => 1 - Math.pow(1 - t, 3),
  back: t => { const c = 1.9; return 1 + (c + 1) * Math.pow(t - 1, 3) + c * Math.pow(t - 1, 2); },
  linear: t => t,
};
/** keys: {bone: {r: [[t,[x,y,z]],...], p: ..., s: ...}} sampled every 0.05 s with eased steps. */
function clip(len, keys) {
  const tracks = [];
  for (const [name, channels] of Object.entries(keys)) for (const [c, list] of Object.entries(channels)) {
    const k = [];
    for (let t = 0; t <= len + 1e-6; t += 0.05) {
      let a = list[0], b = list[list.length - 1];
      for (let i = 0; i < list.length - 1; i++) if (t >= list[i][0] && t <= list[i + 1][0]) { a = list[i]; b = list[i + 1]; break; }
      const f = b[0] === a[0] ? 0 : EASE[b[2] || 'smooth'](Math.min(1, Math.max(0, (t - a[0]) / (b[0] - a[0]))));
      k.push(+t.toFixed(3), ...[0, 1, 2].map(q => +(a[1][q] + (b[1][q] - a[1][q]) * f).toFixed(3)));
    }
    tracks.push({ b: bone(name), c, k });
  }
  return { len, tracks };
}
const R = (...v) => v, Z = [0, 0, 0], ONE = [1, 1, 1], HIDE = [0, 0, 0];
const still = (len, v) => [[0, v], [len, v]];

// The fork thrown (1.5 s, no warning to speak of): a short coil back (0-0.22), the whole body uncoils and the fork leaves the
// hand at 0.30, the weight runs on into a step and a follow-through that overshoots, then he gathers himself again.
delete j.anims.pin;
j.anims.fork_throw = clip(1.5, {
  // Model axes: -Z is ahead, +X his right; a positive turn about X swings a limb forward, about Y brings the right side forward.
  root: { p: [[0, Z], [0.22, R(0, -0.4, 1.6), 'out'], [0.30, R(0, -1.0, -2.2), 'in'], [0.5, R(0, -1.2, -2.8), 'back'], [1.5, Z, 'smooth']] },
  torso: { r: [[0, Z], [0.22, R(-10, -30, 4), 'out'], [0.30, R(14, 24, -2), 'in'], [0.5, R(22, 34, -4), 'back'], [0.9, R(10, 12, 0)], [1.5, Z]] },
  head: { r: [[0, Z], [0.22, R(6, 24, 0), 'out'], [0.30, R(-8, -18, 0), 'in'], [0.5, R(-4, -26, 0), 'back'], [1.5, Z]] },
  jaw: { r: [[0, Z], [0.22, R(8, 0, 0)], [0.30, R(30, 0, 0), 'in'], [0.6, R(22, 0, 0)], [1.0, Z]] },
  // Up and back over the shoulder, then whipped through forward and down across the body.
  arm_right: { r: [[0, Z], [0.22, R(-164, 0, 20), 'out'], [0.30, R(68, 0, 0), 'in'], [0.5, R(40, 0, -10), 'back'], [0.9, R(10, 0, 0)], [1.5, Z]] },
  forearm_right: { r: [[0, Z], [0.22, R(20, 0, 0), 'out'], [0.30, R(-62, 0, 0), 'in'], [0.5, R(-40, 0, 0), 'back'], [1.5, Z]] },
  // The fork over the shoulder points ahead and a little up, then lines up with the arm as it leaves.
  weapon: { r: [[0, Z], [0.22, R(92, 0, 0), 'out'], [0.30, R(-78, 0, 0), 'in'], [1.5, R(-78, 0, 0)]],
            s: [[0, ONE], [0.29, ONE], [0.30, HIDE, 'linear'], [1.5, HIDE]] },
  // The left hand reaches out at the target, then swings back to pull the body round.
  arm_left: { r: [[0, Z], [0.22, R(60, 0, -20), 'out'], [0.30, R(-20, 0, -14), 'in'], [0.5, R(-30, 0, -10), 'back'], [1.5, Z]] },
  forearm_left: { r: [[0, Z], [0.22, R(-20, 0, 0), 'out'], [0.30, R(30, 0, 0), 'in'], [1.5, Z]] },
  // The left foot steps ahead as the fork goes; the right leg drives from behind.
  thigh_left: { r: [[0, Z], [0.22, R(-8, 0, 0), 'out'], [0.30, R(30, 0, 0), 'in'], [0.5, R(34, 0, 0), 'back'], [1.0, R(12, 0, 0)], [1.5, Z]] },
  shin_left: { r: [[0, Z], [0.30, R(-22, 0, 0), 'in'], [0.5, R(-26, 0, 0)], [1.0, R(-8, 0, 0)], [1.5, Z]] },
  thigh_right: { r: [[0, Z], [0.22, R(14, 0, 0), 'out'], [0.30, R(-16, 0, 0), 'in'], [0.5, R(-20, 0, 0), 'back'], [1.0, R(-6, 0, 0)], [1.5, Z]] },
  shin_right: { r: [[0, Z], [0.22, R(-12, 0, 0)], [0.30, R(-18, 0, 0), 'in'], [1.0, R(-6, 0, 0)], [1.5, Z]] },
  cage: { r: [[0, Z], [0.22, R(6, 0, 0)], [0.32, R(-12, 0, 0), 'in'], [0.6, R(8, 0, 0), 'back'], [1.0, R(-3, 0, 0)], [1.5, Z]] },
  ear_left: { r: [[0, Z], [0.30, R(0, 0, -16), 'in'], [0.6, R(0, 0, 10), 'back'], [1.5, Z]] },
  ear_right: { r: [[0, Z], [0.30, R(0, 0, 16), 'in'], [0.6, R(0, 0, -10), 'back'], [1.5, Z]] },
  snack: { s: still(1.5, HIDE) },
});
// The cage hurled (1.8 s): both hands snatch it off the back (0-0.3), heave it over the head with a lean back (to 0.55), and
// throw it forward with the whole weight (gone from the hands at 0.70); the body follows through and rocks back upright.
j.anims.cage_drop = clip(1.8, {
  root: { p: [[0, Z], [0.3, R(0, -0.6, 0.6), 'out'], [0.55, R(0, 0.4, 1.4), 'out'], [0.70, R(0, -1.0, -1.8), 'in'], [0.95, R(0, -1.3, -2.2), 'back'], [1.8, Z]] },
  torso: { r: [[0, Z], [0.3, R(12, 0, 0), 'out'], [0.55, R(-22, 0, 0), 'out'], [0.70, R(26, 0, 0), 'in'], [0.95, R(32, 0, 0), 'back'], [1.4, R(6, 0, 0)], [1.8, Z]] },
  head: { r: [[0, Z], [0.3, R(-10, 0, 0)], [0.55, R(16, 0, 0)], [0.70, R(-16, 0, 0), 'in'], [1.0, R(-8, 0, 0)], [1.8, Z]] },
  jaw: { r: [[0, Z], [0.55, R(10, 0, 0)], [0.70, R(30, 0, 0), 'in'], [1.1, Z]] },
  arm_right: { r: [[0, Z], [0.3, R(-150, 0, 30), 'out'], [0.55, R(-175, 0, 12), 'out'], [0.70, R(-50, 0, 8), 'in'], [0.95, R(-20, 0, 4), 'back'], [1.8, Z]] },
  arm_left: { r: [[0, Z], [0.3, R(-150, 0, -30), 'out'], [0.55, R(-175, 0, -12), 'out'], [0.70, R(-50, 0, -8), 'in'], [0.95, R(-20, 0, -4), 'back'], [1.8, Z]] },
  forearm_right: { r: [[0, Z], [0.3, R(-70, 0, 0)], [0.55, R(-40, 0, 0)], [0.70, R(-50, 0, 0), 'in'], [1.0, R(-20, 0, 0)], [1.8, Z]] },
  forearm_left: { r: [[0, Z], [0.3, R(-70, 0, 0)], [0.55, R(-40, 0, 0)], [0.70, R(-10, 0, 0), 'in'], [1.0, R(-6, 0, 0)], [1.8, Z]] },
  weapon: { r: [[0, Z], [0.3, R(40, 0, 0)], [0.70, R(10, 0, 0)], [1.8, Z]] },
  // The cage comes off the back over the head and leaves the hands.
  cage: {
    p: [[0, Z], [0.3, R(0, 6, -1), 'out'], [0.55, R(0, 16, -6), 'out'], [0.68, R(0, 12, -18), 'in'], [0.7, R(0, 12, -20)], [1.8, R(0, 12, -20)]],
    r: [[0, Z], [0.3, R(-40, 0, 0)], [0.55, R(-110, 0, 0)], [0.70, R(-170, 0, 0), 'in'], [1.8, R(-170, 0, 0)]],
    s: [[0, ONE], [0.69, ONE], [0.70, HIDE, 'linear'], [1.8, HIDE]],
  },
  thigh_left: { r: [[0, Z], [0.55, R(-10, 0, 0)], [0.70, R(26, 0, 0), 'in'], [0.95, R(30, 0, 0), 'back'], [1.8, Z]] },
  shin_left: { r: [[0, Z], [0.70, R(-20, 0, 0), 'in'], [1.0, R(-14, 0, 0)], [1.8, Z]] },
  thigh_right: { r: [[0, Z], [0.55, R(12, 0, 0)], [0.70, R(-14, 0, 0), 'in'], [1.0, R(-8, 0, 0)], [1.8, Z]] },
  ear_left: { r: [[0, Z], [0.70, R(0, 0, -18), 'in'], [1.0, R(0, 0, 10), 'back'], [1.8, Z]] },
  ear_right: { r: [[0, Z], [0.70, R(0, 0, 18), 'in'], [1.0, R(0, 0, -10), 'back'], [1.8, Z]] },
  snack: { s: still(1.8, HIDE) },
});

// The stomp (1.6 s): the right leg is drawn up high, the arms go out for balance and he leans back (0-0.45); the foot comes
// down with all the weight at 0.55, the belly squashes and bounces, the arms flop down, and he settles.
j.anims.stomp = clip(1.6, {
  root: { p: [[0, Z], [0.45, R(0, 1.2, 0.6), 'out'], [0.55, R(0, -1.6, -0.4), 'in'], [0.68, R(0, -0.6, 0), 'back'], [0.85, R(0, -1.0, 0)], [1.6, Z]] },
  spin: { r: [[0, Z], [0.45, R(0, 0, 8), 'out'], [0.55, R(0, 0, -5), 'in'], [0.75, R(0, 0, 2), 'back'], [1.6, Z]] },
  torso: { r: [[0, Z], [0.45, R(-14, 0, 6), 'out'], [0.55, R(16, 0, -4), 'in'], [0.75, R(4, 0, 0), 'back'], [1.6, Z]],
           s: [[0, ONE], [0.5, R(0.96, 1.05, 0.96)], [0.57, R(1.12, 0.86, 1.12), 'in'], [0.7, R(0.95, 1.06, 0.95), 'back'], [0.85, R(1.02, 0.98, 1.02)], [1.1, ONE]] },
  head: { r: [[0, Z], [0.45, R(12, 0, 0)], [0.55, R(-14, 0, 0), 'in'], [0.75, R(4, 0, 0), 'back'], [1.6, Z]] },
  jaw: { r: [[0, Z], [0.45, R(14, 0, 0)], [0.55, R(32, 0, 0), 'in'], [0.9, R(10, 0, 0)], [1.3, Z]] },
  arm_right: { r: [[0, Z], [0.45, R(-40, 0, 70), 'out'], [0.55, R(20, 0, 24), 'in'], [0.75, R(-6, 0, 30), 'back'], [1.6, Z]] },
  arm_left: { r: [[0, Z], [0.45, R(-40, 0, -70), 'out'], [0.55, R(20, 0, -24), 'in'], [0.75, R(-6, 0, -30), 'back'], [1.6, Z]] },
  forearm_right: { r: [[0, Z], [0.45, R(-30, 0, 0)], [0.55, R(10, 0, 0), 'in'], [1.6, Z]] },
  forearm_left: { r: [[0, Z], [0.45, R(-30, 0, 0)], [0.55, R(10, 0, 0), 'in'], [1.6, Z]] },
  thigh_right: { r: [[0, Z], [0.45, R(80, 0, 10), 'out'], [0.55, R(-6, 0, 4), 'in'], [0.7, R(4, 0, 0), 'back'], [1.6, Z]] },
  shin_right: { r: [[0, Z], [0.45, R(-70, 0, 0), 'out'], [0.55, R(4, 0, 0), 'in'], [0.7, Z]] },
  foot_right: { r: [[0, Z], [0.45, R(-20, 0, 0)], [0.55, R(6, 0, 0), 'in'], [0.7, Z]] },
  thigh_left: { r: [[0, Z], [0.45, R(-8, 0, -4)], [0.55, R(10, 0, 0), 'in'], [0.75, R(-4, 0, 0), 'back'], [1.6, Z]] },
  shin_left: { r: [[0, Z], [0.45, R(10, 0, 0)], [0.55, R(-14, 0, 0), 'in'], [0.75, R(4, 0, 0)], [1.6, Z]] },
  cage: { r: [[0, Z], [0.45, R(-10, 0, 0)], [0.57, R(16, 0, 0), 'in'], [0.75, R(-8, 0, 0), 'back'], [1.0, R(3, 0, 0)], [1.6, Z]] },
  ear_left: { r: [[0, Z], [0.55, R(0, 0, -24), 'in'], [0.8, R(0, 0, 14), 'back'], [1.6, Z]] },
  ear_right: { r: [[0, Z], [0.55, R(0, 0, 24), 'in'], [0.8, R(0, 0, -14), 'back'], [1.6, Z]] },
  snack: { s: still(1.6, HIDE) },
});
// The coins: the left hand to the purse at the belt, then a wide throw out to the side at 0.7.
j.anims.coins = clip(1.6, {
  torso: { r: [[0, Z], [0.45, R(0, 24, 0)], [0.7, R(0, -30, 0)], [1.0, R(0, -20, 0)], [1.6, Z]] },
  arm_left: { r: [[0, Z], [0.45, R(20, 0, 30)], [0.7, R(-110, 0, -70)], [1.0, R(-90, 0, -60)], [1.6, Z]] },
  forearm_left: { r: [[0, Z], [0.45, R(70, 0, 0)], [0.7, R(-10, 0, 0)], [1.6, Z]] },
  head: { r: [[0, Z], [0.7, R(0, -26, 0)], [1.6, Z]] },
  jaw: { r: [[0, Z], [0.7, R(20, 0, 0)], [1.0, R(10, 0, 0)], [1.6, Z]] },
  snack: { s: still(1.6, HIDE) },
});

fs.writeFileSync(FILE, zlib.gzipSync(Buffer.from(JSON.stringify(j))));
console.log('clips now:', Object.keys(j.anims).join(' '));
