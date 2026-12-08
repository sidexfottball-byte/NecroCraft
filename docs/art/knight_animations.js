// Writes the Igris and Bellion animations INTO the .bbmodel files (with elbows and knees), so that they are ordinary
// Blockbench animations from then on. Running it again throws away anything edited by hand in Blockbench; after such
// editing only export_knights.js is needed.
const fs = require('fs'), path = require('path'), crypto = require('crypto');
const dir = path.join(__dirname, '..', '..', 'models', 'blockbench');

const uid = seed => {
  const h = crypto.createHash('md5').update(seed).digest('hex');
  return `${h.slice(0, 8)}-${h.slice(8, 12)}-${h.slice(12, 16)}-${h.slice(16, 20)}-${h.slice(20)}`;
};
const PARTS = ['root', 'body', 'head', 'right_arm', 'right_forearm', 'left_arm', 'left_forearm',
  'right_leg', 'right_shin', 'left_leg', 'left_shin', 'cape'];

// Angles in degrees. root: lean forward, turn, roll. Arms: -x forward and up. Forearms and shins: elbow bends with -x,
// knee with +x. body +y turns the chest to the knight's right. The sword stands at right angles to the forearm: it points
// forward at arm+forearm = 0, upright at -90, back over the shoulder at -160, to the ground at +90.
// jump: pixels off the ground; slide: pixels along z (-z is forward). The height of the hips follows from the legs.
const rad = d => d * Math.PI / 180;
const reach = (leg, shin) => 6 * Math.cos(rad(leg[0])) + 6 * Math.cos(rad(leg[0] + shin[0]));
function pose(base, change) {
  const p = Object.assign({}, base, change);
  for (const key of Object.keys(p)) if (typeof p[key] === 'number' && PARTS.includes(key)) p[key] = [p[key], 0, 0];
  // The cape hangs from the chest: with the whole lean counted it never stands out flatter than this.
  p.cape = [Math.min(p.cape[0], Math.max(0, 48 - p.root[0] - p.body[0])), p.cape[1], p.cape[2]];
  p.up = +(Math.max(reach(p.right_leg, p.right_shin), reach(p.left_leg, p.left_shin)) - 12 + (p.jump || 0)).toFixed(2);
  return p;
}
const NONE = Object.fromEntries(PARTS.map(p => [p, [0, 0, 0]]));

function clips(marshal) {
  const IDLE = marshal
    // Bellion rests the long blade on the shoulder.
    ? pose(NONE, { body: [-2, 8, 0], head: [-4, -8, 0], right_arm: [-18, 0, 14], right_forearm: -132, left_arm: [8, 0, -16], left_forearm: -18,
      right_leg: [2, 12, 7], right_shin: 4, left_leg: [-6, -12, -7], left_shin: 8, cape: 6 })
    // Igris holds the blade upright before him.
    : pose(NONE, { head: [2, 0, 0], right_arm: [-14, -26, 6], right_forearm: -76, left_arm: [6, 0, -12], left_forearm: -14,
      right_leg: [0, 9, 4], right_shin: 3, left_leg: [-4, -9, -4], left_shin: 6, cape: 5 });
  const READY = pose(NONE, { root: [8, 0, 0], body: [6, 22, 0], head: [-6, -22, 0],
    right_arm: [-6, 12, 22], right_forearm: -52, left_arm: [-48, -14, -26], left_forearm: -62,
    right_leg: [22, 18, 12], right_shin: 30, left_leg: [-44, -8, -9], left_shin: 48, cape: 14 });
  const breathe = (b, a) => pose(b, { body: [b.body[0] + 2.5 * a, b.body[1], 0], head: [b.head[0] - 1.5 * a, b.head[1], 0],
    right_arm: [b.right_arm[0] + 3 * a, b.right_arm[1], b.right_arm[2] + 2 * a], right_forearm: b.right_forearm[0] - 4 * a,
    left_arm: [b.left_arm[0] - 3 * a, b.left_arm[1], b.left_arm[2] - 2 * a],
    right_shin: b.right_shin[0] + 5 * a, right_leg: [b.right_leg[0] - 2.5 * a, b.right_leg[1], b.right_leg[2]],
    left_shin: b.left_shin[0] + 5 * a, left_leg: [b.left_leg[0] - 2.5 * a, b.left_leg[1], b.left_leg[2]], cape: b.cape[0] + 7 * a });

  // The four moments of a stride: heel strikes, the weight sinks, the legs pass, the body is thrown up.
  function gait(run) {
    const k = run ? 1 : 0;
    const arms = side => ({ right_arm: [run ? 46 : -8 + 8 * side, 8 * k, 10 + 14 * k], right_forearm: run ? -12 : -58 - 6 * side,
      left_arm: [side * (34 + 26 * k) - 6 * k, 0, -8], left_forearm: -24 - 56 * k - 14 * side });
    const at = (side, phase) => {
      // side +1: the right leg is the one that is behind at the contact.
      const lead = [[-30 - 18 * k, 8 + 12 * k], [-20 - 14 * k, 26 + 24 * k], [0, 8 + 4 * k], [18 + 20 * k, 10 + 16 * k]][phase];
      const rear = [[30 + 22 * k, 22 + 30 * k], [26 + 14 * k, 54 + 46 * k], [-16 - 34 * k, 62 + 48 * k], [-34 - 24 * k, 30 + 40 * k]][phase];
      const R = side > 0 ? rear : lead, L = side > 0 ? lead : rear;
      const twist = [1, .7, 0, -.7][phase] * side;
      return pose(NONE, Object.assign({ root: [5 + 17 * k, 0, 0], jump: phase === 3 ? 2.2 * k + .4 : 0, body: [3 * k, -(8 + 8 * k) * twist, 0],
        head: [-4 - 14 * k, (6 + 6 * k) * twist, 0], right_leg: [R[0], 0, 2], right_shin: R[1], left_leg: [L[0], 0, -2], left_shin: L[1],
        cape: 28 + 48 * k + (phase % 2) * 8 }, arms([1, .7, 0, -.7][phase] * side)));
    };
    const keys = [];
    [1, -1].forEach((side, half) => [0, 1, 2, 3].forEach(phase => keys.push([(half * 4 + phase) / 8, at(side, phase)])));
    keys.push([1, at(1, 0)]);
    return { length: 1, loop: 'loop', keys };
  }

  const once = (length, keys) => ({ length, loop: 'once', keys });
  const out = {
    idle: { length: 4, loop: 'loop', keys: [[0, IDLE], [1, breathe(IDLE, 1)], [2, pose(IDLE, { head: [IDLE.head[0], IDLE.head[1] + 16, 0] })],
      [3, pose(breathe(IDLE, 1), { head: [IDLE.head[0] + 2, IDLE.head[1] - 12, 0] })], [4, IDLE]] },
    ready: { length: 2, loop: 'loop', keys: [[0, READY], [.5, breathe(READY, 1)], [1, READY], [1.5, breathe(READY, 1)], [2, READY]] },
    walk: gait(false),
    run: gait(true),
  };

  // 1: from over the right shoulder, down across the body, with a long step.
  const w1 = { root: [-8, 0, 0], slide: 1.5, body: [-8, 52, 0], head: [-4, -42, 0], right_arm: [-146, 18, 40], right_forearm: -52,
    left_arm: [-70, -30, -30], left_forearm: -50, right_leg: [20, 20, 10], right_shin: 46, left_leg: [-20, -6, -6], left_shin: 26, cape: 10 };
  const h1 = { root: [22, 0, 0], slide: -5, body: [16, -42, 0], head: [-14, 34, 0], right_arm: [-52, -30, -4], right_forearm: -6,
    left_arm: [42, 14, -52], left_forearm: -40, right_leg: [46, 16, 10], right_shin: 12, left_leg: [-66, -8, -8], left_shin: 66, cape: 52 };
  out.attack1 = once(.85, [[0, READY], [.14, pose(READY, w1)], [.22, pose(READY, Object.assign({}, w1, { body: [-10, 58, 0], right_arm: [-156, 20, 44] }))],
    [.28, pose(READY, h1)], [.36, pose(READY, Object.assign({}, h1, { root: [25, 0, 0], body: [19, -56, 0], right_arm: [-12, -48, -16], cape: 74 }))],
    [.56, pose(READY, Object.assign({}, h1, { body: [17, -52, 0], right_arm: [-6, -50, -18], cape: 40 }))], [.85, READY]]);
  // 2: back again, flat, the whole waist behind it.
  const w2 = { root: [10, 0, 0], body: [10, -68, 0], head: [-6, 56, 0], right_arm: [-82, 0, 74], right_forearm: -22,
    left_arm: [-30, 40, -38], left_forearm: -70, right_leg: [-20, 6, 8], right_shin: 44, left_leg: [-34, -30, -12], left_shin: 50, cape: 16 };
  const h2 = { root: [16, 0, 0], slide: -4, body: [8, 54, 0], head: [-8, -44, 0], right_arm: [-92, 0, -80], right_forearm: -4,
    left_arm: [22, -20, -66], left_forearm: -20, right_leg: [34, 28, 14], right_shin: 20, left_leg: [-56, -4, -8], left_shin: 60, cape: 56 };
  out.attack2 = once(.85, [[0, READY], [.14, pose(READY, w2)], [.22, pose(READY, Object.assign({}, w2, { body: [11, -76, 0] }))],
    [.29, pose(READY, h2)], [.38, pose(READY, Object.assign({}, h2, { body: [7, 70, 0], head: [-8, -56, 0], right_arm: [-82, 16, -92], cape: 76 }))],
    [.58, pose(READY, Object.assign({}, h2, { body: [8, 64, 0], right_arm: [-76, 16, -90], cape: 44 }))], [.85, READY]]);

  const crouch = { root: [22, 0, 0], body: [14, 0, 0], head: [-26, 0, 0], right_leg: [-42, 12, 8], right_shin: 88, left_leg: [-58, -12, -8], left_shin: 92 };
  if (marshal) {
    // 3: a leap with two full turns, the chain blade flung out flat.
    const wind = Object.assign({}, crouch, { root: [20, 46, 0], body: [12, 40, 0], head: [-20, -50, 0], right_arm: [-40, 40, 62], right_forearm: -40,
      left_arm: [-60, -30, -20], left_forearm: -80, cape: 24 });
    const spin = (y, jump, cape) => pose(READY, { root: [8, y, 0], jump, body: [4, -6, 0], head: [2, 0, 0], right_arm: [-86, -6, -82], right_forearm: -6,
      left_arm: [-14, 0, -82], left_forearm: -10, right_leg: [-18, 8, 8], right_shin: 62, left_leg: [-46, -8, -8], left_shin: 74, cape });
    const land = Object.assign({}, crouch, { root: [24, -720, 0], slide: -4, body: [14, -30, 0], head: [-22, 26, 0], right_arm: [-40, -30, -20],
      right_forearm: -8, left_arm: [30, 0, -70], left_forearm: -30, right_leg: [10, 14, 12], right_shin: 92, left_leg: [-84, -10, -10], left_shin: 86, cape: 70 });
    out.attack3 = once(1.2, [[0, READY], [.16, pose(READY, wind)], [.24, spin(-90, 4, 50)], [.32, spin(-240, 9, 74)], [.4, spin(-390, 10, 80)],
      [.48, spin(-540, 8, 82)], [.56, spin(-680, 3, 74)], [.64, pose(READY, land)], [.86, pose(READY, Object.assign({}, land, { cape: 30 }))],
      [1.2, pose(READY, { root: [8, -720, 0] })]]);
  } else {
    // 3: leaps up with the blade in both hands and splits the ground.
    const leap = { root: [-16, 0, 0], jump: 11, slide: -3, body: [-18, 0, 0], head: [-14, 0, 0], right_arm: [-168, -16, 6], right_forearm: -46,
      left_arm: [-160, 32, -6], left_forearm: -46, right_leg: [-10, 10, 6], right_shin: 96, left_leg: [-66, -10, -6], left_shin: 104, cape: 34 };
    const slam = { root: [30, 0, 0], slide: -8, body: [22, 0, 0], head: [-34, 0, 0], right_arm: [-34, -22, 4], right_forearm: -4,
      left_arm: [-44, 34, -4], left_forearm: -12, right_leg: [8, 14, 10], right_shin: 92, left_leg: [-90, -10, -8], left_shin: 86, cape: 80 };
    out.attack3 = once(1.2, [[0, READY], [.12, pose(READY, Object.assign({}, crouch, { right_arm: [24, 0, 18], right_forearm: -30, left_arm: [20, 0, -18], cape: 8 }))],
      [.26, pose(READY, leap)], [.36, pose(READY, Object.assign({}, leap, { jump: 13, root: [-20, 0, 0], right_arm: [-182, -16, 6], left_arm: [-172, 32, -6] }))],
      [.45, pose(READY, slam)], [.52, pose(READY, Object.assign({}, slam, { root: [33, 0, 0], right_arm: [-24, -22, 4], cape: 96 }))],
      [.8, pose(READY, Object.assign({}, slam, { cape: 36 }))], [1.2, READY]]);
    // Arrives from his step: skids in low with the point first.
    const point = { root: [30, 0, 0], slide: -7, body: [8, -30, 0], head: [-26, 26, 0], right_arm: [-26, 0, 18], right_forearm: -12,
      left_arm: [66, 0, -38], left_forearm: -16, right_leg: [60, 12, 8], right_shin: 8, left_leg: [-74, -6, -6], left_shin: 78, cape: 88 };
    out.dash = once(.75, [[0, pose(READY, Object.assign({}, crouch, { slide: 14, body: [10, 42, 0], right_arm: [-20, 20, 30], right_forearm: -80 }))],
      [.09, pose(READY, point)], [.17, pose(READY, Object.assign({}, point, { slide: -9, cape: 96 }))],
      [.45, pose(READY, Object.assign({}, point, { cape: 46 }))], [.75, READY]]);
  }

  if (!marshal) {
    // The fight with bare hands and the grip on the throat: only Igris the opponent uses these.
    const GUARD = pose(READY, { body: [6, 26, 0], head: [-6, -24, 0], right_arm: [-34, -18, 16], right_forearm: -108,
      left_arm: [-68, -12, -14], left_forearm: -98 });
    out.guard = { length: 1.2, loop: 'loop', keys: [[0, GUARD], [.3, breathe(GUARD, 1.4)], [.6, GUARD], [.9, breathe(GUARD, 1.4)], [1.2, GUARD]] };
    const jab = { root: [18, 0, 0], slide: -7, body: [10, -44, 0], head: [-16, 36, 0], right_arm: [-96, -14, 0], right_forearm: 0,
      left_arm: [-24, 24, -20], left_forearm: -118, right_leg: [42, 14, 10], right_shin: 14, left_leg: [-64, -8, -8], left_shin: 66, cape: 30 };
    out.punch1 = once(.4, [[0, GUARD], [.08, pose(GUARD, { root: [2, 0, 0], body: [0, 54, 0], head: [-4, -46, 0], right_arm: [16, 0, 30], right_forearm: -122 })],
      [.15, pose(GUARD, jab)], [.24, pose(GUARD, Object.assign({}, jab, { body: [12, -50, 0] }))], [.4, GUARD]]);
    const hook = { root: [14, 0, 0], slide: -5, body: [8, 54, 0], head: [-10, -46, 0], left_arm: [-90, 46, -12], left_forearm: -52,
      right_arm: [10, -10, 30], right_forearm: -100, right_leg: [-30, 12, 10], right_shin: 40, left_leg: [20, -12, -10], left_shin: 24, cape: 26 };
    out.punch2 = once(.4, [[0, GUARD], [.08, pose(GUARD, { body: [4, -46, 0], head: [-6, 40, 0], left_arm: [-52, -42, -74], left_forearm: -78 })],
      [.15, pose(GUARD, hook)], [.24, pose(GUARD, Object.assign({}, hook, { body: [8, 64, 0] }))], [.4, GUARD]]);
    const boot = { root: [-24, 0, 0], slide: -4, body: [-8, -20, 0], head: [20, 14, 0], right_leg: [-92, 0, 8], right_shin: 4,
      left_leg: [18, -10, -6], left_shin: 10, right_arm: [34, 0, 42], right_forearm: -30, left_arm: [-50, 0, -60], left_forearm: -40, cape: 40 };
    out.kick = once(.55, [[0, GUARD], [.13, pose(GUARD, { root: [-6, 0, 0], body: [-4, 30, 0], right_leg: [-74, 0, 8], right_shin: 112, left_leg: [4, -10, -6], left_shin: 24 })],
      [.25, pose(GUARD, boot)], [.36, pose(GUARD, Object.assign({}, boot, { root: [-28, 0, 0], right_leg: [-98, 0, 8] }))], [.55, GUARD]]);
    const clutch = { root: [14, 0, 0], slide: -6, body: [8, 34, 0], head: [-16, -30, 0], left_arm: [-102, 30, 0], left_forearm: -8,
      right_arm: [26, 0, 24], right_forearm: -30, right_leg: [40, 16, 10], right_shin: 14, left_leg: [-62, -8, -8], left_shin: 64, cape: 30 };
    out.grab = once(.45, [[0, READY], [.12, pose(READY, { body: [2, -36, 0], head: [-4, 32, 0], left_arm: [26, 0, -34], left_forearm: -70 })],
      [.25, pose(READY, clutch)], [.45, pose(READY, clutch)]]);
    const HOLD = pose(READY, { root: [-6, 0, 0], body: [-8, 30, 0], head: [-16, -28, 0], left_arm: [-122, 30, 4], left_forearm: -10,
      right_arm: [18, 0, 26], right_forearm: -34, right_leg: [20, 18, 14], right_shin: 22, left_leg: [-30, -12, -12], left_shin: 30, cape: 12 });
    out.choke = { length: .8, loop: 'loop', keys: [[0, HOLD], [.2, pose(HOLD, { left_arm: [-128, 30, 4], head: [-18, -24, 0], body: [-10, 28, 0] })],
      [.4, HOLD], [.6, pose(HOLD, { left_arm: [-118, 30, 4], head: [-14, -32, 0], body: [-6, 32, 0] })], [.8, HOLD]] };
    const hurl = { root: [26, 0, 0], slide: -6, body: [20, 30, 0], head: [-24, -26, 0], left_arm: [-36, 20, -8], left_forearm: -4,
      right_arm: [40, 0, 30], right_forearm: -20, right_leg: [36, 14, 10], right_shin: 30, left_leg: [-70, -8, -8], left_shin: 74, cape: 30 };
    out.throw = once(.65, [[0, HOLD], [.12, pose(HOLD, { root: [-16, 0, 0], body: [-18, 20, 0], left_arm: [-164, 20, -6], left_forearm: -30 })],
      [.25, pose(READY, hurl)], [.42, pose(READY, hurl)], [.65, READY]]);
    out.change = once(.7, [[0, READY], [.14, pose(READY, { body: [4, -34, 0], head: [-4, 30, 0], right_arm: [-96, -40, -20], right_forearm: -50 })],
      [.28, pose(READY, { body: [0, 40, 0], head: [-4, -36, 0], right_arm: [-62, 0, 96], right_forearm: -4, left_arm: [-20, 0, -40] })],
      [.46, pose(READY, { body: [0, 36, 0], head: [8, -30, 0], right_arm: [-50, 0, 90], right_forearm: -10, left_arm: [-20, 0, -40] })],
      [.7, GUARD]]);
    const reel = { root: [-18, 0, 0], jump: .5, slide: 4, body: [-18, -14, 0], head: [28, 10, 0], right_arm: [10, 0, 54], right_forearm: -18,
      left_arm: [-30, 0, -66], left_forearm: -26, right_leg: [26, 14, 10], right_shin: 30, left_leg: [-8, -10, -8], left_shin: 34, cape: 4 };
    // Enthroned: the hips on the seat, the feet on its step, both hands on the arms of the chair, the head bowed a
    // little. jump lifts him from the floor onto the seat.
    const SEATED = pose(NONE, { jump: 4.6, root: [-3, 0, 0], body: [-3, 0, 0], head: [16, 0, 0], right_arm: [-26, 0, 20], right_forearm: -62,
      left_arm: [-26, 0, -20], left_forearm: -62, right_leg: [-90, 12, 6], right_shin: 88, left_leg: [-90, -12, -6], left_shin: 88, cape: 4 });
    out.throne = { length: 4, loop: 'loop', keys: [[0, SEATED], [1, breathe(SEATED, .5)], [2, SEATED], [3, breathe(SEATED, .5)], [4, SEATED]]
      .map(([t, p]) => [t, Object.assign({}, p, { right_leg: SEATED.right_leg, left_leg: SEATED.left_leg, right_shin: SEATED.right_shin,
        left_shin: SEATED.left_shin, up: SEATED.up })]) };
    // He raises his head, leans onto his feet, stands, and takes up the sword.
    out.stand_up = once(1.8, [[0, SEATED], [.35, pose(SEATED, { head: [-10, 0, 0] })],
      [.7, pose(SEATED, { jump: 3.2, root: [18, 0, 0], body: [14, 0, 0], head: [-22, 0, 0], right_arm: [8, 0, 26], right_forearm: -40,
        left_arm: [8, 0, -26], left_forearm: -40, right_leg: [-62, 12, 6], right_shin: 74, left_leg: [-62, -12, -6], left_shin: 74, cape: 14 })],
      [1.05, pose(NONE, { slide: -3, root: [4, 0, 0], head: [-6, 0, 0], right_arm: [-14, -20, 10], right_forearm: -60, left_arm: [4, 0, -14],
        left_forearm: -18, right_leg: [4, 10, 6], right_shin: 8, left_leg: [-8, -10, -6], left_shin: 10, cape: 18 })],
      [1.35, pose(READY, { body: [-6, -30, 0], head: [-10, 26, 0], right_arm: [-100, 0, 56], right_forearm: -10, left_arm: [14, 0, -50], cape: 40 })],
      [1.8, READY]]);
    out.stagger = once(1.5, [[0, READY], [.16, pose(READY, reel)], [.7, pose(READY, Object.assign({}, reel, { root: [16, 0, 0], body: [18, 0, 0], head: [30, 0, 0] }))],
      [1.5, READY]]);
  }

  // One knee on the ground, the sword upright in the fist.
  const KNEEL = pose(NONE, { root: [6, 0, 0], body: [8, 0, 0], head: [30, 0, 0], right_arm: [-34, -22, 8], right_forearm: -62,
    left_arm: marshal ? [-46, 0, -10] : [-30, 40, -4], left_forearm: marshal ? -34 : -88,
    right_leg: [0, 6, 4], right_shin: 92, left_leg: [-92, -6, -4], left_shin: 90, cape: 34 });

  // At rest the knight shows his devotion (Igris kneels) or his command (Bellion drives the blade out to the side).
  out.salute = marshal
    ? once(3, [[0, IDLE], [.35, pose(IDLE, { body: [-4, 30, 0], head: [-4, -26, 0], right_arm: [-120, 30, 40], right_forearm: -60 })],
      [.6, pose(IDLE, { root: [6, 0, 0], body: [4, -28, 0], head: [-2, 24, 0], right_arm: [-62, -20, 74], right_forearm: -4,
        left_arm: [-34, 58, -8], left_forearm: -104, right_leg: [18, 16, 14], right_shin: 18, left_leg: [-30, -14, -12], left_shin: 30, cape: 44 })],
      [2.1, pose(IDLE, { root: [4, 0, 0], body: [2, -24, 0], head: [8, 20, 0], right_arm: [-56, -20, 78], right_forearm: -6,
        left_arm: [-34, 58, -8], left_forearm: -104, right_leg: [18, 16, 14], right_shin: 18, left_leg: [-30, -14, -12], left_shin: 30, cape: 14 })],
      [3, IDLE]])
    : once(3.2, [[0, IDLE], [.35, pose(IDLE, { head: [-6, 0, 0], right_arm: [-96, -24, 8], right_forearm: -24, left_arm: [-20, 30, -30] })],
      [.8, pose(KNEEL, { head: [10, 0, 0] })], [1.1, pose(KNEEL, { head: [36, 0, 0], body: [12, 0, 0] })],
      [2.3, pose(KNEEL, { head: [34, 0, 0] })], [2.65, pose(KNEEL, { head: [-8, 0, 0] })], [3.2, IDLE]]);

  // Rises out of the dark: head first, up from the knee, a great sweep of the blade, then at ease.
  out.rise = once(2.2, [[0, pose(KNEEL, { head: [46, 0, 0], body: [24, 0, 0], root: [20, 0, 0], cape: 4 })], [.5, pose(KNEEL, { head: [42, 0, 0] })],
    [.8, pose(KNEEL, { head: [-12, 0, 0], body: [0, 0, 0] })],
    [1.15, pose(READY, { body: [10, 56, 0], head: [-8, -44, 0], right_arm: [-70, 30, 66], right_forearm: -40, cape: 12 })],
    [1.38, pose(READY, { root: [-6, 0, 0], body: [-12, -42, 0], head: [-16, 30, 0], right_arm: [-112, -10, -62], right_forearm: -8,
      left_arm: [24, 0, -70], right_leg: [20, 24, 18], right_shin: 16, left_leg: [-26, -20, -16], left_shin: 24, cape: 64 })],
    [1.7, pose(READY, { root: [-4, 0, 0], body: [-10, -46, 0], head: [-14, 34, 0], right_arm: [-108, -10, -68], right_forearm: -10,
      left_arm: [24, 0, -70], right_leg: [20, 24, 18], right_shin: 16, left_leg: [-26, -20, -16], left_shin: 24, cape: 30 })],
    [2.2, IDLE]]);
  // Struck down: thrown back, drops to the knee, and topples over the blade.
  out.death = { length: 1, loop: 'hold', keys: [[0, READY],
    [.16, pose(READY, { root: [-22, 0, 0], jump: 1.5, slide: 4, body: [-18, 18, 0], head: [-34, 0, 0], right_arm: [-40, 0, 64], right_forearm: -16,
      left_arm: [-70, 0, -60], left_forearm: -30, right_leg: [-26, 12, 8], right_shin: 40, left_leg: [12, -8, -6], left_shin: 30, cape: 4 })],
    [.5, pose(KNEEL, { head: [6, 0, 0], slide: 2 })], [.68, pose(KNEEL, { head: [14, 0, 0], body: [4, 8, 0] })],
    [1, pose(KNEEL, { root: [34, 0, 6], slide: -2, body: [26, 14, 0], head: [34, 12, 0], right_arm: [-4, -10, 22], right_forearm: -16,
      left_arm: [-30, 0, -20], left_forearm: -20, cape: 60 })]] };
  return out;
}

for (const name of ['igris', 'bellion']) {
  const file = path.join(dir, `shadow_${name}.bbmodel`);
  const model = JSON.parse(fs.readFileSync(file, 'utf8'));
  const by = new Map(model.elements.map(e => [e.uuid, e]));
  const groups = {};
  const collect = list => list.forEach(node => {
    if (typeof node !== 'object') return;
    groups[node.name] = node;
    collect(node.children);
  });
  collect(model.outliner);
  const cubes = part => groups[part] ? groups[part].children.filter(c => typeof c === 'string') : [];
  const make = (part, origin, ids, children) => ({ name: part, origin, uuid: groups[part] ? groups[part].uuid : uid(`${name}:${part}`),
    export: true, isOpen: false, children: ids.concat(children || []) });
  // An arm is cut at the elbow and a leg at the knee: everything that ends below the joint belongs to the lower part.
  const limb = (upper, lower, origin, joint) => {
    const all = cubes(upper).concat(cubes(lower));
    const below = all.filter(id => by.get(id).to[1] <= joint[1] + (upper.endsWith('leg') ? 1.6 : .1));
    const bottom = make(lower, joint, below);
    for (const id of below) by.get(id).origin = joint;
    return make(upper, origin, all.filter(id => !below.includes(id)), [bottom]);
  };
  const body = make('body', [0, 24, 0], cubes('body'), [make('head', [0, 24, 0], cubes('head')),
    limb('right_arm', 'right_forearm', [5, 22, 0], [6, 17, 0]), limb('left_arm', 'left_forearm', [-5, 22, 0], [-6, 17, 0]),
    make('cape', [0, 23, 2.6], cubes('cape'))]);
  const root = make('root', [0, 0, 0], [], [body,
    limb('right_leg', 'right_shin', [1.9, 12, 0], [1.9, 6, 0]), limb('left_leg', 'left_shin', [-1.9, 12, 0], [-1.9, 6, 0])]);
  const ids = {};
  const index = g => { ids[g.name] = g.uuid; g.children.filter(c => typeof c === 'object').forEach(index); };
  index(root);
  model.outliner = [root];
  model.meta = Object.assign({}, model.meta, { format_version: '4.10', model_format: 'free', box_uv: true });

  // Clips that were posed by eye in Blockbench take the place of the computed ones: knight_posed.json.
  const all = clips(name === 'bellion');
  const posed = JSON.parse(fs.readFileSync(path.join(__dirname, 'knight_posed.json'), 'utf8'))[name] || {};
  const ORDER = ['root', 'body', 'head', 'right_arm', 'right_forearm', 'left_arm', 'left_forearm',
    'right_leg', 'right_shin', 'left_leg', 'left_shin', 'cape'];
  for (const [clip, def] of Object.entries(posed)) all[clip] = { length: def.length, loop: all[clip].loop,
    keys: def.keys.map(([t, up, slide, text]) => [t, Object.assign({ up, slide },
      Object.fromEntries(text.split(',').map((v, i) => [ORDER[i], v.split(' ').map(Number)])))]) };
  model.animations = Object.entries(all).map(([clip, def]) => {
    const animators = {};
    for (const part of PARTS) {
      const keyframes = [];
      const push = (channel, t, v) => keyframes.push({ channel, data_points: [{ x: v[0], y: v[1], z: v[2] }],
        uuid: uid(`${name}:${clip}:${part}:${channel}:${t}`), time: +t.toFixed(3), color: -1, interpolation: 'catmullrom' });
      for (const [t, p] of def.keys) {
        push('rotation', t, p[part]);
        if (part === 'root') push('position', t, [0, p.up, p.slide || 0]);
      }
      animators[ids[part]] = { name: part, type: 'bone', keyframes };
    }
    return { uuid: uid(`${name}:${clip}`), name: clip, loop: def.loop, override: false, length: def.length, snapping: 24, animators };
  });
  fs.writeFileSync(file, JSON.stringify(model));
  console.log(name, model.animations.map(a => a.name).join(' '),
    'lower cubes', ['right_forearm', 'left_forearm', 'right_shin', 'left_shin'].map(p => {
      let found; const seek = g => { if (g.name === p) found = g; g.children.filter(c => typeof c === 'object').forEach(seek); }; seek(root); return found.children.length;
    }).join('/'));
}
