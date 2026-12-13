// The goblin king's new moves, written straight into the game mesh (models/entity/goblin_king.json.gz):
//  - the crown is split off the head into its own bone "crown", so that it can be knocked off and hidden;
//  - "pin": the fork raised over the head, held, driven into the ground, stuck, pulled out;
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
/** keys: {bone: {r: [[t,[x,y,z]],...], p: ..., s: ...}} sampled every 0.05 s with eased steps. */
function clip(len, keys) {
  const tracks = [];
  for (const [name, channels] of Object.entries(keys)) for (const [c, list] of Object.entries(channels)) {
    const k = [];
    for (let t = 0; t <= len + 1e-6; t += 0.05) {
      let a = list[0], b = list[list.length - 1];
      for (let i = 0; i < list.length - 1; i++) if (t >= list[i][0] && t <= list[i + 1][0]) { a = list[i]; b = list[i + 1]; break; }
      const f = b[0] === a[0] ? 0 : smooth(Math.min(1, Math.max(0, (t - a[0]) / (b[0] - a[0]))));
      k.push(+t.toFixed(3), ...[0, 1, 2].map(q => +(a[1][q] + (b[1][q] - a[1][q]) * f).toFixed(3)));
    }
    tracks.push({ b: bone(name), c, k });
  }
  return { len, tracks };
}
const R = (...v) => v, Z = [0, 0, 0], ONE = [1, 1, 1], HIDE = [0, 0, 0];
const still = (len, v) => [[0, v], [len, v]];

// The fork: raised 0-0.5, held to 1.0 (the warning), driven down at 1.0-1.15, stuck to 2.1, pulled out by 2.4.
j.anims.pin = clip(2.4, {
  torso: { r: [[0, Z], [0.5, R(-12, 0, 0)], [1.0, R(-14, 0, 0)], [1.15, R(26, 0, 0)], [2.1, R(22, 0, 0)], [2.4, Z]] },
  head: { r: [[0, Z], [0.5, R(-10, 0, 0)], [1.15, R(12, 0, 0)], [2.1, R(10, 0, 0)], [2.4, Z]] },
  jaw: { r: [[0, Z], [0.9, R(18, 0, 0)], [1.15, R(26, 0, 0)], [1.5, R(6, 0, 0)], [2.4, Z]] },
  arm_right: { r: [[0, Z], [0.5, R(-165, 0, -10)], [1.0, R(-170, 0, -8)], [1.15, R(-20, 0, -6)], [2.1, R(-24, 0, -4)], [2.4, Z]] },
  forearm_right: { r: [[0, Z], [0.5, R(-50, 0, 0)], [1.0, R(-52, 0, 0)], [1.15, R(-40, 0, 0)], [2.1, R(-38, 0, 0)], [2.4, Z]] },
  weapon: { r: [[0, Z], [0.5, R(20, 0, 0)], [1.15, R(70, 0, 0)], [2.1, R(70, 0, 0)], [2.4, Z]] },
  arm_left: { r: [[0, Z], [0.5, R(-40, 0, -20)], [1.15, R(-30, 0, -40)], [2.1, R(-30, 0, -36)], [2.4, Z]] },
  thigh_right: { r: [[0, Z], [1.15, R(-24, 0, 0)], [2.1, R(-22, 0, 0)], [2.4, Z]] },
  shin_right: { r: [[0, Z], [1.15, R(30, 0, 0)], [2.1, R(28, 0, 0)], [2.4, Z]] },
  root: { p: [[0, Z], [1.0, R(0, 0.6, 0)], [1.15, R(0, -1.4, 0)], [2.1, R(0, -1.2, 0)], [2.4, Z]] },
  snack: { s: still(2.4, HIDE) },
});

// The cage: hands back 0-0.6, lifted over the head to 0.9, thrown at 1.0 (gone from the back), arms back by 2.0.
j.anims.cage_drop = clip(2.0, {
  torso: { r: [[0, Z], [0.6, R(-16, 0, 0)], [0.9, R(-22, 0, 0)], [1.05, R(24, 0, 0)], [1.5, R(8, 0, 0)], [2.0, Z]] },
  arm_right: { r: [[0, Z], [0.6, R(-160, 0, 20)], [0.9, R(-175, 0, 10)], [1.05, R(-70, 0, 6)], [2.0, Z]] },
  arm_left: { r: [[0, Z], [0.6, R(-160, 0, -20)], [0.9, R(-175, 0, -10)], [1.05, R(-70, 0, -6)], [2.0, Z]] },
  forearm_right: { r: [[0, Z], [0.6, R(-60, 0, 0)], [1.05, R(-10, 0, 0)], [2.0, Z]] },
  forearm_left: { r: [[0, Z], [0.6, R(-60, 0, 0)], [1.05, R(-10, 0, 0)], [2.0, Z]] },
  cage: {
    p: [[0, Z], [0.6, R(0, 4, -2)], [0.9, R(0, 12, -9)], [1.0, R(0, 10, -16)], [2.0, R(0, 10, -16)]],
    r: [[0, Z], [0.6, R(-30, 0, 0)], [0.9, R(-80, 0, 0)], [1.0, R(-100, 0, 0)], [2.0, R(-100, 0, 0)]],
    s: [[0, ONE], [0.98, ONE], [1.0, HIDE], [2.0, HIDE]],
  },
  jaw: { r: [[0, Z], [1.0, R(24, 0, 0)], [1.3, Z]] },
  snack: { s: still(2.0, HIDE) },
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
