// More concepts for Blockbench: inside the worm, the four queens' gear redrawn, two more weapons. Not part of the mod.
// node docs/art/more_concepts.js
const G = require('./gear_concepts.js');
const { COLORS, NAMES, project, stage, wearer, seq, SWORD_VIEW, ARMOR_VIEW } = G;
Object.assign(COLORS, {
  gut: [134, 44, 52], gutDark: [78, 22, 36], gutLight: [188, 86, 84], organ: [255, 108, 46, 255, 1], heart: [255, 46, 62, 255, 1], acid: [140, 232, 58, 185, 1], light: [255, 244, 206, 255, 1],
  crimson: [150, 30, 38], crimsonDark: [74, 14, 24], blood: [236, 40, 52, 255, 1],
  moss: [86, 118, 44], mossDark: [44, 64, 28], bile: [168, 245, 60, 255, 1], bileMist: [150, 226, 62, 80, 1],
  indigo: [42, 38, 92], indigoDark: [20, 18, 48], rift: [92, 240, 255, 255, 1], riftMist: [120, 220, 255, 75, 1],
  rock: [96, 98, 104], rockDark: [52, 54, 60], eye: [255, 232, 130, 255, 1], gloom: [8, 8, 12, 62],
  bolt: [190, 226, 255, 255, 1], dummy: [168, 132, 84]
});
NAMES.length = 0; NAMES.push(...Object.keys(COLORS));

// eight jointed legs curling round the guard, the mark of every queen's blade
function spiderGuard(p, g, main, dark, glow) {
  p.box(g, dark, 0, 18, 0, 6, 3.4, 4.4);
  for (const sx of [-1, 1]) for (const sz of [-1, 1]) {
    p.box(g, main, sx * 5, 18.8, sz * 1.5, 5, 1.2, 1.2, [0, -sx * sz * 18, sx * 28]);
    p.box(g, dark, sx * 7.6, 22, sz * 2.3, 1.1, 6, 1.1, [sz * 8, 0, sx * 14]);
    p.box(g, main, sx * 4.4, 16.4, sz * 1.5, 4, 1, 1, [0, -sx * sz * 24, -sx * 32]);
    p.box(g, dark, sx * 6.2, 13.4, sz * 2.1, .9, 4.6, .9, [0, 0, -sx * 12]);
  }
  for (const sz of [-1, 1]) { p.box(g, glow, 0, 18.4, sz * 2.4, 2, 2, .8, [0, 0, 45]); for (const sx of [-1.8, 1.8]) p.box(g, glow, sx, 19, sz * 2.3, .8, .8, .6); }
  for (let i = 0; i < 8; i++) p.box(g, i % 2 ? dark : 'leather', 0, 9.5 + i, 0, 2.4, 1, 2.4);
  p.box(g, main, 0, 7.6, 0, 3.4, 2.6, 3.4); p.box(g, glow, 0, 5.8, 0, 1.4, 1.4, 1.4, [45, 0, 45]);
}

// the four sets of armour share the frame and differ in colours, helmet crest and what rides on the back
function armour(p, w, main, dark, glow) {
  p.box(w.head, main, 0, 32.6, 0, 9.4, 1.8, 9.4); p.box(w.head, main, 0, 28, 4.3, 9.4, 9, 1.2);
  for (const sx of [-1, 1]) { p.box(w.head, main, sx * 4.3, 28, .4, 1.2, 9, 8.4); p.box(w.head, dark, sx * 2.8, 25.4, -4.4, 3, 3.4, 1); }
  p.box(w.head, dark, 0, 31, -4.4, 9, 2.6, 1);
  for (const [x, y, s] of [[-1.8, 28.6, 1.6], [1.8, 28.6, 1.6], [-3.2, 30.6, .9], [3.2, 30.6, .9], [-1.1, 31.2, 1], [1.1, 31.2, 1]]) p.box(w.head, glow, x, y, -5, s, s * .7, .5);
  for (const sx of [-1.4, 1.4]) p.box(w.head, 'ivory', sx, 23.4, -4.8, 1, 3, 1, [0, 0, sx * 8]);
  p.box(w.body, main, 0, 19.6, 0, 9.4, 9, 5.4); p.box(w.body, dark, 0, 14.2, 0, 8.6, 2.4, 5); p.box(w.body, dark, 0, 23.4, 0, 10, 1.8, 5.8);
  p.box(w.body, glow, 0, 20, -3, 2.4, 3.4, .8);
  for (const sx of [-1, 1]) for (let j = 0; j < 3; j++) p.box(w.body, dark, sx * 2.8, 22 - j * 2.6, -3, 3.6, .9, .8, [0, 0, sx * (18 - j * 12)]);
  for (const [g, x, s] of [[w.armR, 6, 1], [w.armL, -6, -1]]) { p.box(g, main, x + s * .7, 23, 0, 6, 3.4, 6); p.box(g, dark, x + s * .7, 21, 0, 6.3, .8, 6.3); p.box(g, main, x, 15, 0, 4.9, 6, 4.9); p.box(g, glow, x + s * 2.6, 15, 0, .4, 3.6, 1); }
  for (const [g, x, s] of [[w.legR, 2, 1], [w.legL, -2, -1]]) { p.box(g, main, x + s * .2, 9, 0, 4.5, 5, 4.6); p.box(g, dark, x, 7, -2.6, 2.6, 2.4, 1); p.box(g, main, x + s * .3, 3, -.2, 4.8, 5, 5.2); p.box(g, dark, x + s * .3, .8, -.8, 5, 1.8, 6.4); p.box(g, glow, x, 3.6, -2.9, 2, .7, .4); }
}

function dummy(p, name, x, z) {
  const g = p.bone(name, [x, 0, z]);
  p.box(g, 'leather', x, 6, z, 2, 12, 2); p.box(g, 'dummy', x, 17, z, 8, 11, 5); p.box(g, 'dummy', x, 26, z, 7, 7, 7); p.box(g, 'dummy', x, 19, z, 18, 2.4, 2.4);
  for (const sx of [-1.6, 1.6]) p.box(g, 'leather', x + sx, 26.6, z - 3.7, 1.2, 1.2, .3);
  return g;
}
function cloud(p, name, color, x, y, z, r, n, size) {
  const g = p.bone(name, [x, y, z]);
  for (let i = 0; i < n; i++) { const a = p.rnd() * 6.283, d = p.rnd() * r, s = size * (.5 + p.rnd()); p.box(g, color, x + Math.cos(a) * d, y + (p.rnd() - .5) * r, z + Math.sin(a) * d, s, s, s, [p.rnd() * 45, p.rnd() * 90, 0]); }
  return g;
}
const QUEEN_VIEW = { w: 640, h: 600, target: [0, 18, -14], yaw: 52, pitch: 15, dist: 150, focal: 880, sky: [[70, 66, 92], [128, 118, 156]], floor: [70, 62, 90], clips: { show: { target: [0, 20, -4], yaw: 26, dist: 90, pitch: 9 } } };
const held = (turnY, swing) => ({ r: [swing === undefined ? 18 : swing, 0, 0] });
const stand = t => ({ player: { r: [0, t * 90, 0] }, body: { p: [0, .25 * Math.sin(t * Math.PI), 0] }, armR: { r: [12, 0, 7] }, armL: { r: [0, 0, -5] }, sword: held() });
// arm raised and brought down on whatever is ahead
const chop = (t, at) => seq(t, [0, 12], [at - .5, 12], [at - .15, 165], [at, 55], [at + .5, 55], [at + 1, 12]);

function queen(name, main, dark, glow, blade, extra) {
  const p = project('concept_queen_' + name, QUEEN_VIEW); stage(p);
  const w = wearer(p); armour(p, w, main, dark, glow);
  const sword = p.bone('sword', [7, 13, -3.5], w.armR);
  const part = p.bone('blade', [7, 13, -3.5], sword);
  // the sword is drawn upright around x = 0 and moved into the hand
  const at = { box: (g, c, x, y, z, ...rest) => { const o = rest[4]; return p.box(g, c, x + 7, y, z - 3.5, rest[0], rest[1], rest[2], rest[3], o); } };
  spiderGuard(at, part, main, dark, glow); blade(at, part);
  extra(p, w);
  p.save();
}

function crimson() {
  queen('crimson', 'crimson', 'crimsonDark', 'blood', (p, g) => {
    for (let i = 0; i < 26; i++) { const f = i / 25, bend = 3.5 * Math.sin(f * 3.4), wd = Math.max(1, 5.4 - 4.2 * f * f); p.box(g, 'crimson', bend, 20.5 + i, 0, wd, 1.05, 1.8); p.box(g, 'ivory', bend + wd / 2 + .35, 20.5 + i, 0, .8, 1.05, .8); p.box(g, 'blood', bend - .3, 20.5 + i, 0, .9, 1.05, 2.1); if (i % 5 === 3 && i < 22) p.box(g, 'crimsonDark', bend - wd / 2 - 1.2, 21.5 + i, 0, 2.6, 1.3, 1, [0, 0, 32]); }
  }, (p, w) => {
    for (const [i, sx, y, spread] of [[0, 1, 23, 42], [1, -1, 23, 42], [2, 1, 17, 78], [3, -1, 17, 78]]) {
      const g = p.bone('leg' + i, [sx * 3, y, 3], w.body);
      p.box(g, 'crimsonDark', sx * 7, y + 3, 5, 10, 1.6, 1.6, [0, -sx * 20, sx * (90 - spread) * .8]); p.box(g, 'crimson', sx * 12, y + 3.4, 7, 1.4, 10, 1.4, [0, 0, sx * 22]); p.box(g, 'ivory', sx * 13.8, y - 2.8, 7, 1, 3, 1, [0, 0, sx * 22]);
    }
    dummy(p, 'target', 7, -30);
    cloud(p, 'splash', 'blood', 7, 20, -28, 9, 26, 1.6); cloud(p, 'drops', 'bile', 7, 18, -30, 7, 18, 1.2);
    const pool = p.bone('pool', [7, 0, -30]); for (let k = 0; k < 24; k++) { const a = p.rnd() * 6.283, d = p.rnd() * 9; p.box(pool, 'blood', 7 + Math.cos(a) * d, .1 + p.rnd() * .5, -30 + Math.sin(a) * d, 4, .3, 4, [0, p.rnd() * 90, 0]); }
    const shell = p.bone('shell', [0, 17, 0]); for (let k = 0; k < 60; k++) { const a = k * 2.4, y = k / 60 * 32, r = 14 * Math.sin(.4 + y / 32 * 2.3); p.box(shell, 'riftMist', Math.cos(a) * r, y + 1, Math.sin(a) * r, 3.4, 3.4, 3.4, [45, k * 20, 45]); }
    const hidden = ['target', 'splash', 'drops', 'pool', 'shell'];
    const legs = (t, f, up) => { for (let i = 0; i < 4; i++) f['leg' + i] = { r: [0, (i % 2 ? 1 : -1) * (8 * Math.sin(t * 3 + i) + up * 40), (i % 2 ? -1 : 1) * up * 25] }; return f; };
    p.animate('show', 4, true, t => legs(t, stand(t), 0), hidden);
    p.animate('skill', 3.8, false, t => {
      // a strike that poisons: the legs flare, the venom sticks to the target
      const f = legs(t, { armR: { r: [chop(t, 1.2), 0, 5] }, sword: held(0, seq(t, [.7, 18], [1.2, 95], [2.2, 18])), player: { p: [0, 0, seq(t, [.9, 0], [1.2, -10], [2.4, -10], [3.2, 0])] }, target: { r: [0, 0, t > 1.2 && t < 2 ? 14 * Math.sin((t - 1.2) * 22) * (2 - t) : 0] } }, seq(t, [.5, 0], [1.1, 1], [2.2, 0]));
      if (t >= 1.2 && t < 1.8) f.splash = { s: .3 + (t - 1.2) * 2.6, p: [0, -(t - 1.2) * 12, 0] };
      if (t >= 1.3) f.pool = { s: [seq(t, [1.3, .1], [2.2, 1.2]), 1, seq(t, [1.3, .1], [2.2, 1.2])] };
      if (t >= 1.6) f.drops = { s: .8 + .3 * Math.sin(t * 8), p: [0, (t * 9) % 9 - 3, 0], r: [0, t * 120, 0] };
      return f;
    }, hidden);
  });
}

function plague() {
  queen('plague', 'moss', 'mossDark', 'bile', (p, g) => {
    for (let i = 0; i < 24; i++) { const wd = i < 6 ? 4 + i * .3 : i < 19 ? 7.4 : 7.4 - (i - 18) * 1.1; const x = i > 5 ? 1.2 : 0; p.box(g, 'moss', x, 20.5 + i, 0, wd, 1.05, 2); p.box(g, 'ivory', x + wd / 2 + .4, 20.5 + i, 0, .8, 1.05, .8); p.box(g, 'mossDark', x - wd / 2 - .4, 20.5 + i, 0, 1, 1.05, 2.6); }
    for (const [x, y, s] of [[0, 26, 3], [2.4, 31, 2.2], [-.6, 36, 2.6], [2.8, 39, 1.6], [.6, 23, 1.8]]) p.box(g, 'bile', x, y, 0, s, s, 3, [0, 0, 45]);
  }, (p, w) => {
    for (const [x, y, s] of [[-2.6, 20, 4.6], [2.8, 18, 4], [0, 23, 3.4]]) { p.box(w.body, 'bile', x, y, 4.4, s, s, 3.4); p.box(w.body, 'mossDark', x, y + s / 2 + .4, 4.4, s + .6, .8, 4); p.box(w.body, 'mossDark', x, y - s / 2 - .4, 4.4, s + .6, .8, 4); }
    p.box(w.head, 'mossDark', 0, 24.6, -5.4, 3.4, 3, 2.4); p.box(w.head, 'bile', 0, 24.6, -6.8, 1.6, 1.6, .5);
    dummy(p, 'targetA', 7, -28); dummy(p, 'targetB', -13, -40); dummy(p, 'targetC', 27, -42);
    cloud(p, 'cloudA', 'bileMist', 7, 20, -28, 11, 22, 5); cloud(p, 'cloudB', 'bileMist', -13, 20, -40, 10, 18, 5); cloud(p, 'cloudC', 'bileMist', 27, 20, -42, 10, 18, 5);
    for (const [n, a, b] of [['jumpB', [7, -28], [-13, -40]], ['jumpC', [7, -28], [27, -42]]]) { const g = p.bone(n, [a[0], 22, a[1]]); for (let k = 0; k < 6; k++) p.box(g, 'bile', a[0] + (p.rnd() - .5) * 3, 22 + (p.rnd() - .5) * 3, a[1] + (p.rnd() - .5) * 3, 1.6, 1.6, 1.6); w[n] = [b[0] - a[0], b[1] - a[1]]; }
    cloud(p, 'fumes', 'bileMist', 0, 26, 6, 6, 9, 2.4);
    const hidden = ['target', 'cloud', 'jump'];
    p.animate('show', 4, true, t => Object.assign(stand(t), { fumes: { p: [0, (t * 7) % 7, 0], s: .7 + .3 * Math.sin(t * 5), r: [0, t * 90, 0] } }), hidden);
    p.animate('skill', 4, false, t => {
      // the sickness jumps from the struck one to its neighbours
      const f = { armR: { r: [chop(t, 1.1), 0, 5] }, sword: held(0, seq(t, [.6, 18], [1.1, 95], [2.1, 18])), player: { p: [0, 0, seq(t, [.8, 0], [1.1, -9], [2.4, -9], [3.2, 0])] }, targetA: {}, targetB: {}, targetC: {}, fumes: { s: 0 } };
      if (t >= 1.1) f.cloudA = { s: seq(t, [1.1, .2], [1.6, 1]) * (1 + .1 * Math.sin(t * 7)), r: [0, t * 80, 0] };
      for (const [n, key] of [['jumpB', 'cloudB'], ['jumpC', 'cloudC']]) {
        const a = (t - 1.9) / .6;
        if (a >= 0 && a < 1) f[n] = { p: [w[n][0] * a, 14 * Math.sin(Math.PI * a), w[n][1] * a] };
        if (a >= 1) f[key] = { s: seq(t, [2.5, .2], [3.1, 1]), r: [0, -t * 80, 0] };
      }
      return f;
    }, hidden);
  });
}

function voidSet() {
  queen('void', 'indigo', 'indigoDark', 'rift', (p, g) => {
    for (const sx of [-1, 1]) for (let i = 0; i < 27; i++) { const f = i / 26, x = sx * (2.4 + 1.2 * Math.sin(f * 3.1) - f * f * 2); p.box(g, 'indigo', x, 20.5 + i, 0, Math.max(.8, 2.6 - 1.8 * f), 1.05, 1.8); p.box(g, 'rift', x + sx * (1.5 - f), 20.5 + i, 0, .6, 1.05, .6); }
    for (let i = 0; i < 6; i++) p.box(g, 'rift', 0, 23 + i * 3.4, 0, 1.2, 1.8, .6, [0, 0, 45]);
  }, (p, w) => {
    for (const sx of [-1, 1]) for (let j = 0; j < 3; j++) p.box(w.head, j === 2 ? 'rift' : 'indigoDark', sx * (4 + j), 33.4 + j * 1.8, 0, 1.8 - j * .4, 3, 1.8 - j * .4, [0, 0, -sx * 26]);
    const halo = p.bone('halo', [0, 24, 5], w.body);
    for (let k = 0; k < 10; k++) { const a = k / 10 * 6.283; p.box(halo, k % 2 ? 'indigo' : 'rift', Math.cos(a) * 11, 24 + Math.sin(a) * 11, 6, k % 2 ? 2.6 : 1.2, k % 2 ? 4 : 2, 1.2, [0, 0, a * 57.3 - 90]); }
    const portal = (n, z) => { const g = p.bone(n, [0, 17, z]); for (let k = 0; k < 26; k++) { const a = k / 26 * 6.283; p.box(g, 'rift', Math.cos(a) * 10, 17 + Math.sin(a) * 17, z, 2, 2, 1, [0, 0, a * 57.3]); p.box(g, 'indigoDark', Math.cos(a) * 7, 17 + Math.sin(a) * 12, z, 5, 5, .6, [0, 0, a * 57.3]); } p.box(g, 'indigoDark', 0, 17, z, 12, 22, .5); return g; };
    portal('portalA', -9); portal('portalB', -38);
    cloud(p, 'sparks', 'riftMist', 0, 18, -38, 13, 24, 2.4);
    const shield = p.bone('shield', [0, 18, -9]);
    for (let q = -2; q <= 2; q++) for (let r = -2; r <= 2; r++) if (Math.abs(q + r) <= 2) p.box(shield, (q + r) % 2 ? 'riftMist' : 'indigo', q * 5.4 + r * 2.7, 18 + r * 4.8, -10, 4.8, 4.2, .5);
    const bolt = p.bone('bolt', [0, 18, -50]); for (let k = 0; k < 5; k++) p.box(bolt, k ? 'bileMist' : 'bile', 0, 18, -50 - k * 3.4, 4.4 - k * .6, 4.4 - k * .6, 3);
    const hidden = ['portal', 'sparks', 'shield', 'bolt'];
    p.animate('show', 4, true, t => Object.assign(stand(t), { halo: { r: [0, 0, t * 90] } }), hidden);
    p.animate('skill', 5, false, t => {
      // blink through a rift, then the ward swallows a spell
      const z = t < 1.3 ? 0 : -29;
      const f = { player: { p: [0, 0, z], s: t < 1 ? 1 : t < 1.3 ? Math.max(.02, 1 - (t - 1) / .25) : seq(t, [1.3, .02], [1.55, 1]) }, armR: { r: [seq(t, [0, 12], [.7, 90], [1.7, 12]), 0, 7] }, sword: held(), halo: { r: [0, 0, t * (t > 2.6 && t < 3.6 ? 600 : 120)] } };
      if (t > .5 && t < 1.8) f.portalA = { s: seq(t, [.5, .05], [.9, 1], [1.35, 1], [1.8, .05]), r: [0, 0, 0] };
      if (t > 1.0 && t < 2.3) f.portalB = { s: seq(t, [1, .05], [1.3, 1], [1.8, 1], [2.3, .05]) };
      if (t >= 1.35 && t < 2.2) f.sparks = { s: .4 + (t - 1.35) * 1.4 };
      if (t > 2.4 && t < 3.2) { const a = (t - 2.4) / .8; f.bolt = { p: [0, 0, 12 * a - 6] }; f.bolt.p = [0, 0, lerpZ(-8, 0, a)]; }
      if (t >= 3.15 && t < 4.1) f.shield = { s: seq(t, [3.15, 1.4], [3.35, 1], [3.8, 1], [4.1, .05]), p: [0, 0, -29] };
      return f;
    }, hidden);
  });
}
const lerpZ = (a, b, f) => a + (b - a) * f;

function abyss() {
  queen('abyss', 'rock', 'rockDark', 'eye', (p, g) => {
    for (let i = 0; i < 25; i++) { const wd = Math.max(1.4, 6.6 - (i % 8) * .35 - (i > 18 ? (i - 18) * .8 : 0)); p.box(g, 'rock', (i % 8 > 4 ? .5 : 0), 20.5 + i, 0, wd, 1.05, 2.4); p.box(g, 'rockDark', -wd / 2 - .5, 20.5 + i, 0, 1.2, 1.05, 3); if (i % 8 === 0 && i < 20) p.box(g, 'rockDark', wd / 2 + 1, 21.5 + i, 0, 3, 1.8, 1.8, [0, 0, 35]); }
    for (let i = 0; i < 5; i++) for (const sz of [-1.35, 1.35]) { p.box(g, 'eye', 0, 23 + i * 4, sz, 2.2 - i * .2, 1.2 - i * .1, .3); p.box(g, 'rockDark', 0, 23 + i * 4, sz * 1.08, .6, 1.2 - i * .1, .2); }
  }, (p, w) => {
    for (const [g, x, s] of [[w.armR, 6, 1], [w.armL, -6, -1]]) { p.box(g, 'rock', x + s * 1.4, 24.6, 0, 6.4, 3.4, 7, [0, 0, -s * 14]); p.box(g, 'rockDark', x + s * 2.6, 27, 1, 3, 3, 3, [20, 30, -s * 20]); p.box(g, 'eye', x + s * 1.2, 24.6, -3.6, 1.4, 1, .4); }
    for (let j = 0; j < 4; j++) p.box(w.body, 'rockDark', (j % 2 ? 1.4 : -1.4), 23 - j * 3, 4, 4.4 - j * .4, 3, 3.4, [20, j * 20, 0]);
    p.box(w.head, 'rockDark', 0, 34, 1, 7, 2, 6);
    const dome = p.bone('dome', [0, 0, 0]);
    for (let k = 0; k < 46; k++) { const a = k * 2.399, h = k / 46, r = 34 * Math.sqrt(1 - h * h * .85); p.box(dome, 'gloom', Math.cos(a) * r, h * 38, Math.sin(a) * r - 12, 9, 9, 9, [30, k * 25, 30]); }
    const eyes = p.bone('eyes', [0, 18, -12]);
    for (const [x, y, z] of [[-26, 24, -26], [22, 30, -30], [-30, 14, -2], [30, 12, -14], [4, 36, -40], [-12, 8, -42]]) for (const dx of [-1.6, 1.6]) p.box(eyes, 'eye', x + dx, y, z, 1.8, 1, .6);
    dummy(p, 'target', 7, -30);
    cloud(p, 'burst', 'eye', 7, 20, -28, 8, 20, 1.4);
    const ghost = p.bone('ghost', [0, 16, 0]);
    p.box(ghost, 'gloom', 0, 18, 0, 8, 12, 4); p.box(ghost, 'gloom', 0, 28, 0, 8, 8, 8); p.box(ghost, 'gloom', -2, 6, 0, 4, 12, 4); p.box(ghost, 'gloom', 2, 6, 0, 4, 12, 4); for (const sx of [-1.8, 1.8]) p.box(ghost, 'eye', sx, 28.6, -4.2, 1.6, 1.1, .4);
    const hidden = ['dome', 'eyes', 'target', 'burst', 'ghost'];
    p.animate('show', 4, true, t => stand(t), hidden);
    p.animate('skill', 5, false, t => {
      // darkness falls, the blade hits harder, then the wearer fades from sight
      const f = { armR: { r: [chop(t, 1.9), 0, 5] }, sword: held(0, seq(t, [1.4, 18], [1.9, 95], [2.9, 18])), player: { p: [0, 0, seq(t, [1.6, 0], [1.9, -10], [2.8, -10], [3.3, 0])] }, target: { r: [t >= 1.9 && t < 2.8 ? -28 * Math.sin(Math.PI * (t - 1.9) / .9) : 0, 0, 0] } };
      if (t > .3 && t < 4.4) { f.dome = { s: seq(t, [.3, .05], [1.1, 1], [3.9, 1], [4.4, .05]), r: [0, t * 20, 0] }; if (t > .9 && t < 3.9) f.eyes = { s: Math.sin(t * 9) > -.85 ? 1 : .01 }; }
      if (t >= 1.9 && t < 2.5) f.burst = { s: .3 + (t - 1.9) * 3 };
      if (t > 3.3 && t < 4.5) { f.player.s = .001; f.ghost = { p: [seq(t, [3.4, 0], [4.4, 14]), 0, 0] }; }
      return f;
    }, hidden);
  });
}

function stormBlade() {
  const p = project('concept_sword_storm', Object.assign({}, SWORD_VIEW)); stage(p);
  const sword = p.bone('sword', [0, 22, 0]);
  for (let i = 0; i < 32; i++) { const wd = i > 26 ? 7 - (i - 26) * 1.2 : 7; for (const sx of [-1, 1]) { p.box(sword, 'steel', sx * (wd / 2 - .9), 20.5 + i, 0, 1.8, 1.05, 2); p.box(sword, 'frost', sx * (wd / 2 + .3), 20.5 + i, 0, .6, 1.05, .8); } p.box(sword, 'indigoDark', 0, 20.5 + i, 0, Math.max(.6, wd - 3.4), 1.05, 1.2); p.box(sword, 'bolt', ((i % 6 < 3 ? i % 3 : 3 - i % 3) - 1.4) * .9, 20.5 + i, 0, .8, 1.05, 1.5); }
  p.box(sword, 'gold', 0, 18.4, 0, 14, 2.6, 3.4); for (const sx of [-1, 1]) { p.box(sword, 'gold', sx * 8, 20.6, 0, 2.2, 5, 2.2); p.box(sword, 'bolt', sx * 8, 24, 0, 1.4, 1.4, 1.4, [45, 0, 45]); }
  for (const sz of [-1, 1]) p.box(sword, 'bolt', 0, 18.4, sz * 2, 2.4, 2.4, .8, [0, 0, 45]);
  for (let i = 0; i < 9; i++) p.box(sword, i % 2 ? 'leather' : 'indigoDark', 0, 8.5 + i, 0, 2.5, 1, 2.5);
  p.box(sword, 'gold', 0, 6.6, 0, 4, 3, 4);
  const arc = (n, x, z, from, to) => { const g = p.bone(n, [x, 0, z]); let px = x, pz = z; for (let y = from; y > to; y -= 5) { const nx = x + (p.rnd() - .5) * 8, nz = z + (p.rnd() - .5) * 8; p.box(g, 'bolt', (px + nx) / 2, y - 2.5, (pz + nz) / 2, 1.4, Math.hypot(nx - px, nz - pz, 5) + 1, 1.4, [-Math.atan2(nz - pz, 5) * 57.3, 0, Math.atan2(nx - px, Math.hypot(nz - pz, 5)) * 57.3]); px = nx; pz = nz; } return g; };
  arc('main', 0, -18, 70, 0); arc('side0', -18, -30, 45, 0); arc('side1', 18, -30, 45, 0); arc('side2', 0, -44, 45, 0);
  const crackle = p.bone('crackle', [0, 34, 0]); for (let i = 0; i < 12; i++) { const a = p.rnd() * 6.283, y = 20 + p.rnd() * 30; p.box(crackle, 'bolt', Math.cos(a) * 7, y, Math.sin(a) * 7, .5, 4.4, .5, [p.rnd() * 80 - 40, 0, p.rnd() * 80 - 40]); }
  cloud(p, 'flash', 'riftMist', 0, 5, -18, 12, 22, 5);
  dummy(p, 'foe0', 0, -18); dummy(p, 'foe1', -18, -30); dummy(p, 'foe2', 18, -30); dummy(p, 'foe3', 0, -44);
  const hidden = ['main', 'side', 'flash', 'foe'];
  const jitter = t => ({ r: [0, (Math.floor(t * 12) * 77) % 360, 0], s: Math.floor(t * 12) % 3 ? 1 : .01 });
  p.animate('show', 4, true, t => ({ sword: { p: [0, 2 * Math.sin(t * Math.PI), 0], r: [0, t * 90, 0] }, crackle: jitter(t) }), hidden);
  p.animate('skill', 3.6, false, t => {
    const f = { sword: { p: [0, seq(t, [0, 0], [.8, 18], [1.4, 18], [1.7, -6], [2.8, 0]), 0], r: [seq(t, [1.4, 0], [1.7, -105], [2.6, -105], [3.4, 0]), 0, 0] }, crackle: jitter(t * 2) };
    const on = at => t >= at && t < at + .5 && Math.floor((t - at) * 20) % 3 !== 1;
    if (on(1.75)) { f.main = {}; f.flash = { s: 1 + (t - 1.75) }; }
    for (let i = 0; i < 3; i++) if (on(2.1 + i * .25)) f['side' + i] = {};
    [1.75, 2.1, 2.35, 2.6].forEach((at, i) => { f['foe' + i] = { r: [t > at && t < at + .7 ? 18 * Math.sin((t - at) * 30) * (at + .7 - t) : 0, 0, 0] }; });
    return f;
  }, hidden);
  p.save();
}

function reaperScythe() {
  const p = project('concept_weapon_scythe', Object.assign({}, SWORD_VIEW, { target: [0, 24, -4] })); stage(p);
  const sword = p.bone('sword', [0, 24, 0]);
  for (let i = 0; i < 38; i++) p.box(sword, i % 9 === 4 ? 'gold' : i % 2 ? 'black' : 'blackEdge', 0, 6.5 + i, 0, i % 9 === 4 ? 3 : 2, 1.05, i % 9 === 4 ? 3 : 2);
  for (let i = 0; i < 24; i++) { const f = i / 23, x = -2 - i * .95, y = 44 + 4 * Math.sin(f * 2.2) - 9 * f * f, h = 7 * (1 - f) + 1; p.box(sword, 'blackEdge', x, y, 0, 1.1, h, 1.6); p.box(sword, 'blood', x, y - h / 2 - .4, 0, 1.1, .9, .9); p.box(sword, 'ivory', x, y + h / 2 + .4, 0, 1.1, .9, 1.2); }
  p.box(sword, 'ivory', 0, 44, 0, 6, 6, 4.4); for (const sx of [-1.4, 1.4]) for (const sz of [-1, 1]) p.box(sword, 'blood', sx, 44.6, sz * 2.3, 1.6, 1.4, .4);
  p.box(sword, 'ivoryEdge', 0, 41, 0, 3.4, 1.6, 3.6); p.box(sword, 'blackEdge', 4.4, 45, 0, 4, 2, 1.4, [0, 0, 24]); p.box(sword, 'blood', 0, 5, 0, 2.2, 2.2, 2.2, [45, 0, 45]);
  const souls = p.bone('souls', [0, 26, 0]); for (let i = 0; i < 6; i++) { const a = i / 6 * 6.283; for (let k = 0; k < 4; k++) p.box(souls, k ? 'riftMist' : 'blood', Math.cos(a - k * .25) * 7.5, 38 + 3 * Math.sin(a * 2) - k * .4, Math.sin(a - k * .25) * 7.5, 1.3 - k * .25, 1.3 - k * .25, 1.3 - k * .25); }
  dummy(p, 'foe0', -22, -20); dummy(p, 'foe1', 0, -34); dummy(p, 'foe2', 22, -20);
  // The harvest: three crescents wheel about, a seal opens underfoot, one great blade reaps, and the souls go up.
  // A crescent is a run of slivers along an arc, tall in the middle and thin at both tips.
  const crescent = (g, from, span, radius, tall, y, steps) => {
    for (let k = 0; k < steps; k++) {
      const f = k / (steps - 1), a = from + span * f, h = Math.max(.6, tall * Math.pow(Math.sin(Math.PI * (.08 + .84 * f)), 1.5) * (.35 + .65 * f));
      const w = radius * span / steps * 1.25, turn = [0, -a * 57.3 + 90, 0];
      const at = (r, c, dy, hh, d) => p.box(g, c, Math.cos(a) * r, y + dy, Math.sin(a) * r, w, hh, d, turn);
      at(radius, 'blood', 0, h, 1.4);
      at(radius + 1.3, 'ivory', 0, Math.max(.4, h * .35), 1);
      at(radius - 2.2, 'crimsonDark', 0, h * .7, 1.8);
      if (f > .2) at(radius - 4.6, 'riftMist', 0, h * .4, 2.2);
    }
  };
  const sweep = p.bone('sweep', [0, 20, 0]);
  for (let n = 0; n < 3; n++) crescent(sweep, n * 2.094, 1.5, 23, 8, 20, 18);
  const sigil = p.bone('sigil', [0, 12.4, 0]);
  for (const [r, count, c] of [[34, 64, 'blood'], [30, 40, 'crimsonDark'], [18, 36, 'blood']])
    for (let k = 0; k < count; k++) { const a = k / count * 6.283; p.box(sigil, c, Math.cos(a) * r, 12.4, Math.sin(a) * r, r * 6.5 / count, .5, 1.2, [0, -a * 57.3 + 90, 0]); }
  for (let n = 0; n < 6; n++) {
    const a = n / 6 * 6.283;
    for (let r = 19; r < 30; r += 2) p.box(sigil, 'blood', Math.cos(a) * r, 12.5, Math.sin(a) * r, 2.2, .5, .8, [0, -a * 57.3, 0]);
    // a small scythe sign between the spokes
    crescent(sigil, a + .3, .45, 25, 1, 12.5, 7);
  }
  const reap = p.bone('reap', [0, 20, 0]);
  crescent(reap, 0, 2.9, 31, 15, 20, 40);
  for (let r = 5; r < 28; r += 3) p.box(reap, r % 2 ? 'black' : 'blackEdge', r, 20, 0, 3.2, 1.6, 1.6);
  p.box(reap, 'ivory', 31, 20, 0, 6, 6, 5); for (const s of [-1.4, 1.4]) p.box(reap, 'blood', 33.8, 21, s, 1, 1.4, 1.4);
  for (let n = 0; n < 7; n++) {
    const a = n / 7 * 6.283 + .4, r = n % 2 ? 26 : 17, x = Math.cos(a) * r, z = Math.sin(a) * r, soul = p.bone('rise' + n, [x, 16, z]);
    p.box(soul, 'ivory', x, 17, z, 4.4, 4, 4.4); p.box(soul, 'ivoryEdge', x, 14.4, z, 2.8, 1.6, 2.8);
    for (const sx of [-1, 1]) for (const sz of [-1, 1]) p.box(soul, 'blood', x + sx, 17.4, z + sz * 2.3, 1.2, 1.4, .5);
    for (let k = 1; k < 5; k++) p.box(soul, k < 3 ? 'blood' : 'riftMist', x + Math.sin(k * 1.7) * 1.2, 14 - k * 2.2, z + Math.cos(k * 1.7) * 1.2, 2.6 - k * .45, 2.2, 2.6 - k * .45);
  }
  const hidden = ['foe', 'sweep', 'sigil', 'reap', 'rise'];
  p.animate('show', 4, true, t => ({ sword: { p: [0, 2 * Math.sin(t * Math.PI), 0], r: [0, t * 90, 0] }, souls: { r: [0, -t * 180, 0] } }), hidden);
  p.animate('skill', 4, false, t => {
    const spin = seq(t, [.65, 0], [1.1, 420], [1.75, 1440]);
    const f = { sword: { r: [0, spin, seq(t, [0, 0], [.5, 72], [1.7, 72], [2.4, 0])], p: [0, seq(t, [0, 0], [.5, -6], [2.4, 0]), 0] }, souls: { r: [0, -t * 200, 0], s: seq(t, [2.2, 1], [2.8, .3], [3.8, 1]) } };
    if (t >= .66 && t < 1.8) { const s = seq(t, [.66, .25], [1.05, 1], [1.55, 1.25], [1.8, .2]); f.sweep = { r: [0, spin, 0], s: [s, seq(t, [.66, .4], [1, 1], [1.8, .4]), s] }; }
    if (t >= .72 && t < 2.8) { const s = seq(t, [.72, .1], [1.2, 1], [1.9, 1], [2.05, 1.15], [2.8, .05]); f.sigil = { r: [0, -t * 70, 0], s: [s, 1, s] }; }
    if (t >= 1.75 && t < 2.35) { const s = seq(t, [1.75, .5], [1.95, 1.1], [2.2, 1.35], [2.35, .8]); f.reap = { r: [seq(t, [1.75, -8], [2.35, 8]), seq(t, [1.75, 0], [1.88, 40], [2.12, 340], [2.35, 400]), 0], s: [s, seq(t, [1.75, .3], [1.9, 1], [2.35, .15]), s] }; }
    for (let n = 0; n < 7; n++) {
      const from = 2 + n * .03;
      if (t >= from && t < 2.8) f['rise' + n] = { p: [0, 26 * (t - from) / .8, 0], r: [0, (t - from) * 300, 0], s: seq(t, [from, .2], [from + .15, 1.2], [2.55, 1], [2.8, .05]) };
    }
    [[-22, -20], [0, -34], [22, -20]].forEach(([x, z], i) => {
      // drawn to the reaper by the seal, then cut down
      const pull = seq(t, [.9, 0], [1.7, .45]), fall = seq(t, [2.02 + i * .08, 0], [2.4 + i * .08, 1]);
      f['foe' + i] = { r: [-85 * fall, 0, 0], p: [-x * pull, 0, -z * pull], s: seq(t, [2.7, 1], [3.4, .01]) };
    });
    return f;
  }, hidden);
  p.save();
}
// ---------------------------------------------------------------- inside the worm, cut open towards us
function inside() {
  const p = project('concept_worm_inside', { w: 800, h: 480, target: [0, 24, 0], yaw: 0, pitch: 9, dist: 224, focal: 800, sky: [[22, 8, 14], [40, 12, 20]], floor: [40, 12, 20], light: [.3, .8, -.7] });
  const rings = [];
  for (let n = 0; n < 15; n++) {
    const x = -126 + n * 18, g = p.bone('ring' + n, [x, 24, 0]); rings.push(g);
    for (let k = -7; k <= 7; k++) {
      const a = k / 7 * 1.9, y = 26 + Math.sin(a) * 33, z = Math.cos(a) * 30;
      p.box(g, (n + k) % 3 === 0 ? 'gutDark' : 'gut', x, y, z + 3, 18.6, 11, 5, [-a * 57.3, 0, 0]);
      if (n % 2 === 0) p.box(g, 'ivoryEdge', x, 26 + Math.sin(a) * 30.4, Math.cos(a) * 27.6, 3, 10, 2.4, [-a * 57.3, 0, 0]);
    }
    for (let z = -16; z <= 20; z += 12) p.box(g, (n + z) % 2 ? 'gutLight' : 'gut', x, -3 + p.rnd(), z, 18.6, 6, 12.2);
    for (let i = 0; i < 3; i++) p.box(g, 'gutLight', x + (p.rnd() - .5) * 14, 6 + p.rnd() * 44, 24 + p.rnd() * 3, 3, 3, 3, [p.rnd() * 40, 0, p.rnd() * 40]);
  }
  // the mouth behind: the way in is the way teeth point
  const jaws = p.bone('mouth', [132, 24, 0]);
  for (let k = 0; k < 12; k++) { const a = k / 12 * 6.283; p.box(jaws, 'ivory', 132, 24 + Math.sin(a) * 26, 6 + Math.cos(a) * 22, 14, 3, 3, [0, 0, -Math.sin(a) * 30]); }
  const stomach = p.bone('acidpool', [8, 0, 0]);
  p.box(stomach, 'acid', 14, 1.4, 2, 34, 2, 38);
  for (const [x, z] of [[24, -3], [13, 2], [2, -2]]) p.box(stomach, 'ivoryEdge', x, 1.8, z, 6.4, 4, 8);
  const bubbles = p.bone('bubbles', [14, 2, 0]); for (let i = 0; i < 14; i++) p.box(bubbles, 'acid', 0 + p.rnd() * 28, 3 + p.rnd() * 6, -12 + p.rnd() * 28, 1.6, 1.6, 1.6);
  const sacs = [[62, 22], [38, 34], [-30, 28]].map(([x, y], i) => {
    const g = p.bone('sac' + i, [x, y, 20]);
    p.box(g, 'organ', x, y, 20, 12, 13, 9); p.box(g, 'organ', x + 5, y - 5, 19, 7, 7, 7, [0, 0, 30]); p.box(g, 'gutLight', x, y + 9, 22, 4, 8, 4); p.box(g, 'gutDark', x - 7, y - 2, 22, 5, 3, 3, [0, 0, 24]);
    cloud(p, 'pop' + i, 'organ', x, y, 14, 9, 22, 2);
    return { x, y };
  });
  const heart = p.bone('heart', [-72, 24, 14]);
  p.box(heart, 'heart', -72, 24, 14, 18, 18, 14, [0, 0, 18]); p.box(heart, 'heart', -66, 33, 14, 10, 10, 11, [0, 0, -20]); p.box(heart, 'heart', -79, 32, 14, 9, 9, 10, [0, 0, 36]);
  for (const [x, y, w, h, r] of [[-58, 40, 4, 22, -34], [-88, 40, 4, 22, 34], [-60, 9, 4, 20, 36], [-86, 10, 4, 20, -36], [-72, 46, 5, 18, 0]]) p.box(heart, 'gutDark', x, y, 18, w, h, w, [0, 0, r]);
  cloud(p, 'popheart', 'heart', -72, 24, 8, 18, 50, 3);
  const exit = p.bone('exit', [-108, 24, 18]);
  p.box(exit, 'light', -108, 24, 24, 24, 40, 2, [0, 0, 8]); for (let k = 0; k < 14; k++) { const a = k / 14 * 6.283; p.box(exit, 'gutDark', -108 + Math.cos(a) * 14, 24 + Math.sin(a) * 22, 22, 7, 7, 5, [0, 0, a * 57.3 + p.rnd() * 30]); }
  for (let k = 0; k < 6; k++) p.box(exit, 'riftMist', -108 + (p.rnd() - .5) * 8, 24 + (p.rnd() - .5) * 20, 10 - k * 4, 12, 18, 3);
  const w = wearer(p);
  const sword = p.bone('sword', [7, 13, -1], w.armR);
  for (let i = 0; i < 18; i++) p.box(sword, i > 3 ? 'frost' : 'steel', 7, 15 + i, -1, i === 3 ? 6 : i > 15 ? 1.2 : 2.4, 1.05, 1.2);
  const hidden = ['pop', 'exit'];
  // the walk: stops at each sac, hops the acid, ends at the heart
  const path = [[0, 112, 40], [1.0, 104, 0], [1.9, 76, 0], [3.2, 76, 0], [4.0, 52, 0], [5.3, 52, 0], [5.8, 33, 0], [6.2, 24, 4], [6.6, 13, 4], [7.0, 2, 4], [7.5, -16, 0], [9.0, -17, 0], [10.2, -52, 0], [13.4, -52, 0], [14.2, -78, 0], [15, -108, 18]];
  const blows = [[2.5, 0], [4.7, 1], [8.3, 2]], heartBlows = [10.8, 11.5, 12.2];
  p.animate('escape', 16, false, t => {
    let i = 0; while (i < path.length - 2 && t > path[i + 1][0]) i++;
    const a = path[i], b = path[i + 1], f = G.clamp((t - a[0]) / (b[0] - a[0]));
    let x = a[1] + (b[1] - a[1]) * f, y = a[2] + (b[2] - a[2]) * f;
    if (t < 1) y = 40 * (1 - f * f);
    if (t > 5.8 && t < 7.5) y += 11 * Math.abs(Math.sin((t - 5.8) / .4 * Math.PI));
    const moving = Math.abs(b[1] - a[1]) > .5 && t < 15, stride = moving ? 38 * Math.sin(t * 11) : 0;
    let arm = 20, shake = 0;
    for (const at of blows.map(b => b[0]).concat(heartBlows)) {
      arm = Math.max(arm, t > at - .45 && t < at - .1 ? seq(t, [at - .45, 20], [at - .1, 170]) : t >= at - .1 && t < at + .25 ? seq(t, [at - .1, 170], [at + .05, 40], [at + .25, 20]) : 20);
      if (t >= at && t < at + .5) shake = (at + .5 - t) * 2;
    }
    const f2 = { player: { p: [x, y, t > 14.2 ? seq(t, [14.2, 0], [15, 22]) : -4], r: [0, t > 14.2 ? seq(t, [14, 90], [14.4, 150]) : 90, t < 1 ? 200 * (1 - t) : 0], s: t > 15.1 ? .001 : 1 },
      armR: { r: [arm, 0, 6] }, armL: { r: [-stride, 0, -5] }, legR: { r: [stride, 0, 0] }, legL: { r: [-stride, 0, 0] }, sword: { r: [60, 0, 0] },
      bubbles: { p: [0, (t * 6) % 5 - 2, 0], s: .8 + .3 * Math.sin(t * 7) }, acidpool: {}, mouth: { s: t < 1 ? 1 : 1 + .04 * Math.sin(t * 3) } };
    const dead = t > 12.3;
    rings.forEach((g, n) => { const beat = dead ? .02 * Math.sin(t * 20 + n) : .035 * Math.sin(t * 3.4 - n * .7); const s = 1 + beat + shake * .07 * Math.sin(t * 40 + n); f2['ring' + n] = { s: [1, s, s] }; });
    blows.forEach(([at, i]) => {
      f2['sac' + i] = { s: t < at ? 1 + .09 * Math.sin(t * 6 + i) : Math.max(.3, 1.4 - (t - at) * 5) };
      if (t >= at && t < at + .7) f2['pop' + i] = { s: .3 + (t - at) * 2.4, p: [0, -(t - at) * 14, -(t - at) * 6] };
    });
    const hits = heartBlows.filter(at => t >= at).length;
    const beat = Math.max(0, Math.sin(t * (6 + hits * 4))) * .12;
    f2.heart = { s: t < 12.3 ? 1 + beat - hits * .09 + (shake > 0 ? shake * .15 : 0) : seq(t, [12.3, .9], [12.7, .35]) };
    if (t >= 12.2 && t < 13.2) f2.popheart = { s: .3 + (t - 12.2) * 2.2, p: [0, 0, -(t - 12.2) * 12] };
    if (t >= 13) f2.exit = { s: [seq(t, [13, .05], [13.9, 1]), seq(t, [13, .05], [13.9, 1]), 1] };
    return f2;
  }, hidden);
  p.save();
}

crimson(); plague(); voidSet(); abyss(); stormBlade(); reaperScythe(); inside();
