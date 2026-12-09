// New kinds of weapon (twin daggers, a lance, war fists, a great bow) and two sets of armour. Concepts only.
// node docs/art/new_concepts.js
const G = require('./gear_concepts.js');
const { COLORS, NAMES, project, stage, wearer, breathe, seq, SWORD_VIEW, ARMOR_VIEW } = G;
Object.assign(COLORS, {
  crimson: [156, 32, 40], crimsonDark: [78, 14, 24], blood: [255, 52, 62, 255, 1], bloodMist: [255, 50, 60, 90, 1],
  obsidian: [30, 24, 38], silver: [190, 196, 212], venom: [150, 255, 96, 255, 1], venomMist: [140, 255, 90, 80, 1],
  stone: [104, 100, 112], stoneDark: [58, 56, 68], magma: [255, 128, 36, 255, 1],
  night: [30, 34, 70], nightLight: [66, 78, 140], star: [140, 214, 255, 255, 1], starMist: [130, 200, 255, 80, 1],
});
NAMES.length = 0; NAMES.push(...Object.keys(COLORS));

const spin = t => ({ p: [0, 1.6 * Math.sin(t * Math.PI), 0], r: [0, t * 90, 0] });
const show = (p, frame, hidden) => p.animate('show', 4, true, frame, hidden || []);

function daggers() {
  const p = project('concept_weapon_daggers', SWORD_VIEW); stage(p);
  const make = (name, x, lean) => {
    const g = p.bone(name, [x, 28, 0]);
    // a hooked blade: thick back, green edge of venom
    for (let i = 0; i < 18; i++) {
      const f = i / 17, w = Math.max(1, 5 - 3.8 * f * f), bend = lean * (3.4 * f * f - 1.2 * Math.sin(f * Math.PI));
      p.box(g, 'obsidian', x + bend, 26.5 + i, 0, w, 1.05, 3 - f * 1.5);
      // a raised ridge down both flats, so that the blade is a solid thing from every side
      if (i < 13) p.box(g, 'venom', x + bend, 26.5 + i, 0, .6, 1.05, 3.5 - f * 1.5);
      p.box(g, 'venom', x + bend + lean * (w / 2 + .45), 26.5 + i, 0, .9, 1.05, 1.5 - f * .7);
      if (i % 4 === 1 && i < 12) p.box(g, 'silver', x + bend - lean * (w / 2 + .7), 27 + i, 0, 1.6, 1.2, 1, [0, 0, lean * 40]);
    }
    p.box(g, 'silver', x, 25, 0, 8, 1.8, 3); p.box(g, 'venom', x, 25, 0, 2, 2.2, 3.4, [0, 0, 45]);
    for (const s of [-1, 1]) p.box(g, 'obsidian', x + s * 4.6, 23.6, 0, 1.4, 3.4, 1.6, [0, 0, s * 28]);
    for (let i = 0; i < 6; i++) p.box(g, i % 2 ? 'leather' : 'obsidian', x, 18.5 + i, 0, 2.4, 1.02, 2.4);
    p.box(g, 'silver', x, 16.4, 0, 3.4, 2, 3.4, [0, 45, 0]);
    return g;
  };
  make('right', 7, 1); make('left', -7, -1);
  const mist = p.bone('mist', [0, 32, 0]);
  for (let i = 0; i < 16; i++) { const a = i / 16 * 6.283; p.box(mist, 'venomMist', Math.cos(a) * 13, 20 + (i % 5) * 5, Math.sin(a) * 13, 1.4, 1.4, 1.4, [45, i * 30, 45]); }
  show(p, t => ({ right: spin(t), left: { p: [0, -1.6 * Math.sin(t * Math.PI), 0], r: [0, -t * 90, 0] }, mist: { r: [0, t * 180, 0] } }));
  // a crossing double cut
  p.animate('skill', 2, true, t => ({
    right: { r: [seq(t, [0, 0], [.35, -30], [.55, 20], [1.4, 0]), 0, seq(t, [0, 0], [.35, -70], [.55, 95], [1, 95], [1.6, 0])], p: [seq(t, [0, 0], [.55, -12], [1, -12], [1.6, 0]), 0, 0] },
    left: { r: [seq(t, [0, 0], [.6, -30], [.8, 20], [1.6, 0]), 0, seq(t, [0, 0], [.6, 70], [.8, -95], [1.2, -95], [1.8, 0])], p: [seq(t, [0, 0], [.8, 12], [1.2, 12], [1.8, 0]), 0, 0] },
    mist: { r: [0, t * 360, 0] },
  }), []);
  p.save();
}

function lance() {
  const p = project('concept_weapon_lance', Object.assign({}, SWORD_VIEW, { clips: { show: { target: [0, 33, 0], dist: 112, pitch: 8 } } })); stage(p);
  const g = p.bone('lance', [0, 26, 0]);
  for (let i = 0; i < 38; i++) p.box(g, i % 9 === 4 ? 'gold' : 'obsidian', 0, 1 + i, 0, i % 9 === 4 ? 2.6 : 1.7, 1.02, i % 9 === 4 ? 2.6 : 1.7);
  p.box(g, 'crimsonDark', 0, 39.5, 0, 5, 3, 3.4); p.box(g, 'blood', 0, 39.5, 0, 2, 2, 4, [0, 0, 45]);
  for (let i = 0; i < 16; i++) {
    const f = i / 15, w = Math.max(.8, i < 5 ? 3 + i * .7 : 6.4 - (i - 4) * .52);
    p.box(g, 'crimson', 0, 41.5 + i, 0, w, 1.05, 1.5 - f * .7);
    p.box(g, 'blood', 0, 41.5 + i, 0, .8, 1.05, 1.8 - f * .7);
  }
  for (const s of [-1, 1]) {
    p.box(g, 'silver', s * 3.8, 41, 0, 4, 1.4, 1.4, [0, 0, s * 20]);
    p.box(g, 'silver', s * 6, 43.6, 0, 1.2, 5, 1.2, [0, 0, -s * 14]);
    // two torn ribbons under the head
    for (let i = 0; i < 9; i++) p.box(g, i % 3 ? 'crimson' : 'crimsonDark', s * (2.4 + i * .55), 37 - i * 1.7, 0, 1.8, 2, .5, [0, 0, s * 22]);
  }
  p.box(g, 'gold', 0, 0, 0, 2.8, 2, 2.8, [0, 45, 0]);
  const orbit = p.bone('orbit', [0, 44, 0]);
  for (let i = 0; i < 12; i++) { const a = i / 12 * 6.283; p.box(orbit, 'bloodMist', Math.cos(a) * 9, 38 + (i % 4) * 5, Math.sin(a) * 9, 1.2, 3, 1.2); }
  show(p, t => ({ lance: spin(t), orbit: { r: [0, -t * 180, 0] } }));
  // drawn back, then thrust through
  p.animate('skill', 2.4, true, t => ({
    lance: { r: [seq(t, [0, 0], [.5, -90], [1.8, -90], [2.4, 0]), 0, 0], p: [0, 0, seq(t, [.5, 0], [1, 14], [1.2, -26], [1.7, -26], [2.4, 0])] },
    orbit: { r: [0, t * 600, 0], s: seq(t, [1, 1], [1.2, 1.8], [2, 1]) },
  }), []);
  p.save();
}

function fists() {
  const p = project('concept_weapon_fists', SWORD_VIEW); stage(p);
  const make = (name, x, s) => {
    const g = p.bone(name, [x, 24, 0]);
    p.box(g, 'stoneDark', x, 17, 0, 8, 8, 8); p.box(g, 'gold', x, 21.4, 0, 9, 1.4, 9); p.box(g, 'gold', x, 13, 0, 9, 1.4, 9);
    p.box(g, 'stone', x, 27, 0, 11, 10, 10); p.box(g, 'stoneDark', x, 33, 1, 11.4, 2, 8);
    for (let k = 0; k < 4; k++) {
      const fx = x - 3.9 + k * 2.6;
      p.box(g, 'stone', fx, 33.2, -4.6, 2.3, 4, 4); p.box(g, 'magma', fx, 35.6, -4.6, 1.4, 1, 1.4);
      p.box(g, 'stoneDark', fx, 29, -6, 2.3, 4, 2.4);
    }
    p.box(g, 'stone', x - s * 6.6, 26, -1, 3, 6, 4, [0, 0, s * 20]);
    p.box(g, 'magma', x, 27, -5.2, 4, 4, .8, [0, 0, 45]);
    for (let i = 0; i < 3; i++) p.box(g, 'magma', x + s * 5.6, 24 + i * 3, 0, .5, 1, 7 - i);
    return g;
  };
  make('right', 9, 1); make('left', -9, -1);
  const wave = p.bone('wave', [0, 2, -14]);
  for (let i = 0; i < 24; i++) { const a = i / 24 * 6.283; p.box(wave, i % 2 ? 'magma' : 'stoneDark', Math.cos(a) * 12, 1.2, -14 + Math.sin(a) * 12, 3, i % 2 ? 1.4 : 3, 3, [0, -i * 15, 0]); }
  show(p, t => ({ right: spin(t), left: { p: [0, -1.6 * Math.sin(t * Math.PI), 0], r: [0, -t * 90, 0] } }), ['wave']);
  // both fists up, then into the ground
  p.animate('skill', 2.4, true, t => {
    const f = { right: { p: [seq(t, [0, 0], [.7, -3], [1.6, -3], [2.4, 0]), seq(t, [0, 0], [.7, 12], [1, -15], [1.6, -15], [2.4, 0]), seq(t, [.7, 0], [1, -14], [1.6, -14], [2.4, 0])],
      r: [seq(t, [0, 0], [.7, 40], [1, -90], [1.6, -90], [2.4, 0]), 0, 0] } };
    f.left = { p: [-f.right.p[0], f.right.p[1], f.right.p[2]], r: f.right.r };
    if (t >= 1 && t < 2) f.wave = { s: seq(t, [1, .2], [1.5, 1.5], [2, 1.7]) };
    return f;
  }, ['wave']);
  p.save();
}

function bow() {
  const p = project('concept_weapon_bow', SWORD_VIEW); stage(p);
  const g = p.bone('bow', [0, 30, 0]);
  p.box(g, 'obsidian', 0, 30, 0, 2.6, 9, 2.6); p.box(g, 'gold', 0, 34.6, 0, 3.4, 1.2, 3.4); p.box(g, 'gold', 0, 25.4, 0, 3.4, 1.2, 3.4);
  p.box(g, 'star', 0, 30, -1.6, 1.8, 1.8, .8, [0, 0, 45]);
  for (const s of [-1, 1]) {
    for (let i = 0; i < 16; i++) {
      const f = i / 15, z = 8 * f * f - 4.5 * Math.max(0, f - .7) * 3, y = 30 + s * (5 + i * 1.3);
      p.box(g, i % 5 === 3 ? 'nightLight' : 'night', 0, y, z, 2.4 - f * 1.4, 1.5, 3 - f * 1.6);
      if (i % 4 === 1) p.box(g, 'star', 0, y, z - 2 + f, .8, 1.2, 1.4, [s * 35, 0, 0]);
    }
    p.box(g, 'star', 0, 30 + s * 26, 4.4, 1.2, 2.4, 1.2, [s * -30, 0, 0]);
  }
  const string = p.bone('string', [0, 30, 5]);
  for (let i = -24; i <= 24; i += 2) p.box(string, 'starMist', 0, 30 + i, 4.4, .35, 2.05, .35);
  const arrow = p.bone('arrow', [0, 30, 0]);
  p.box(arrow, 'star', 0, 30, -4, .8, .8, 20); p.box(arrow, 'white', 0, 30, -15, 2.4, 2.4, 2.4, [0, 0, 45]);
  for (const s of [-1, 1]) p.box(arrow, 'starMist', 0, 30 + s * 1.4, 4, .3, 2, 4);
  // shown from the side, swaying: edge on a bow is only a stick
  const sway = t => ({ p: [0, Math.sin(t * Math.PI), 0], r: [0, 90 + 35 * Math.sin(t * Math.PI / 2), 0] });
  show(p, t => ({ bow: sway(t), string: sway(t) }), ['arrow']);
  // drawn, held, loosed
  p.animate('skill', 2.4, true, t => {
    const pull = seq(t, [0, 0], [.9, 7], [1.5, 7], [1.58, 0]), f = { string: { p: [0, 0, pull], s: [1, 1, 1] } };
    if (t >= .1 && t < 2) f.arrow = { p: [0, 0, t < 1.55 ? pull : seq(t, [1.55, 7], [2, -90])], s: t < 1.55 ? seq(t, [.1, .1], [.5, 1]) : 1 };
    return f;
  }, ['arrow']);
  p.save();
}

// a full harness over the player: the colours and the crest tell the sets apart
function harness(p, w, c) {
  p.box(w.head, c.main, 0, 28, 0, 9.2, 9.2, 9.2); p.box(w.head, c.dark, 0, 28.6, -4.7, 7, 1.6, .6);
  for (const x of [-1.9, 1.9]) p.box(w.head, c.glow, x, 28.6, -5.1, 2, .8, .4);
  p.box(w.head, c.trim, 0, 32.8, 0, 9.6, .8, 9.6); p.box(w.head, c.dark, 0, 25.2, -4.8, 1.4, 4, 1);
  p.box(w.body, c.main, 0, 19.8, 0, 9.4, 9, 5.4); p.box(w.body, c.dark, 0, 14.2, 0, 8.4, 2.6, 5); p.box(w.body, c.trim, 0, 15.6, 0, 9, .9, 5.6);
  p.box(w.body, c.glow, 0, 20.8, -3, 2.6, 2.6, .8, [0, 0, 45]);
  for (const s of [-1, 1]) {
    p.box(w.body, c.trim, s * 2.4, 23, -2.9, 5, .8, .6, [0, 0, s * 24]);
    p.box(w.body, c.dark, s * 2.2, 12, -2.6, 3.6, 4, .8, [0, 0, s * 6]);
  }
  for (const [g, x, s] of [[w.armR, 6, 1], [w.armL, -6, -1]]) {
    for (let i = 0; i < 3; i++) p.box(g, i % 2 ? c.dark : c.main, x + s * (1 + i * .5), 24.4 - i * 1.7, 0, 6.4 - i * .6, 1.8, 6.4 - i * .4, [0, 0, -s * 14]);
    p.box(g, c.trim, x + s * 1.2, 25.5, 0, 6.6, .6, 6.6, [0, 0, -s * 14]);
    p.box(g, c.dark, x, 19, 0, 4.4, 4, 4.4); p.box(g, c.main, x, 15, 0, 4.9, 6, 4.9); p.box(g, c.dark, x, 12, 0, 5.2, 1.2, 5.2); p.box(g, c.glow, x + s * 2.6, 15, 0, .4, 3.4, .8);
  }
  for (const [g, x, s] of [[w.legR, 2, 1], [w.legL, -2, -1]]) {
    p.box(g, c.main, x + s * .2, 9, 0, 4.5, 5, 4.6); p.box(g, c.trim, x, 6.4, -2.7, 3, 2.4, 1);
    p.box(g, c.main, x + s * .3, 3, -.2, 4.8, 5, 5.2); p.box(g, c.dark, x + s * .3, .8, -.8, 5, 1.8, 6.4); p.box(g, c.glow, x, 3.6, -2.9, 1.2, 2.4, .4);
  }
}

// A cloak of five hanging strips that stir one after another.
function cloak(p, w, color, edge) {
  for (let i = 0; i < 5; i++) {
    const x = -4 + i * 2, g = p.bone('cloak' + i, [x, 24, 3.2], w.body);
    p.box(g, color, x, 15, 3.8, 2.1, 18 - (i % 2) * 2, .7); p.box(g, edge, x, 6.4 + (i % 2) * 2, 3.8, 2.1, .8, .9);
  }
}
const stir = t => {
  const f = breathe(t);
  for (let i = 0; i < 5; i++) f['cloak' + i] = { r: [-8 - 6 * Math.sin(t * Math.PI + i * .8), 0, 0] };
  return f;
};

function bloodKnight() {
  const p = project('concept_armor_bloodknight', ARMOR_VIEW); stage(p);
  const w = wearer(p);
  harness(p, w, { main: 'crimson', dark: 'obsidian', trim: 'silver', glow: 'blood' });
  // the long red plume of the commander
  for (let i = 0; i < 11; i++) p.box(w.head, i % 3 ? 'blood' : 'crimson', 0, 34.4 + 3.2 * Math.sin(Math.min(1, i / 6) * 1.6) - Math.max(0, i - 5) * 1.5, -2 + i * 1.5, 1.2, 3, 1.8);
  for (const s of [-1, 1]) p.box(w.head, 'silver', s * 4.8, 31.6, 1, 1, 4.6, 1.4, [-30, 0, s * 14]);
  cloak(p, w, 'crimsonDark', 'blood');
  show(p, stir);
  p.save();
}

function starWarden() {
  const p = project('concept_armor_starwarden', ARMOR_VIEW); stage(p);
  const w = wearer(p);
  harness(p, w, { main: 'night', dark: 'obsidian', trim: 'gold', glow: 'star' });
  for (const s of [-1, 1]) { p.box(w.head, 'gold', s * 4.4, 33.6, 0, 1, 5, 2, [0, 0, -s * 24]); p.box(w.head, 'nightLight', s * 5.6, 36, 0, 1, 3, 1.4, [0, 0, -s * 40]); }
  p.box(w.head, 'star', 0, 33.8, -4.6, 1.6, 1.6, .6, [0, 0, 45]);
  cloak(p, w, 'night', 'gold');
  const halo = p.bone('halo', [0, 24, 0], w.root);
  for (let i = 0; i < 8; i++) { const a = i / 8 * 6.283; p.box(halo, i % 2 ? 'star' : 'starMist', Math.cos(a) * 12, 21 + (i % 2) * 3, Math.sin(a) * 12, 1.6, 1.6, 1.6, [45, i * 45, 45]); }
  show(p, t => Object.assign(stir(t), { halo: { r: [0, -t * 270, 0] } }));
  p.save();
}

daggers(); lance(); fists(); bow(); bloodKnight(); starWarden();
