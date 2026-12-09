// Removes z-fighting from the goblin models: any two cubes that have faces lying in the same plane and overlapping
// get pulled apart (the thinner cube moves outward by 0.03). Cubes that are rotated are left alone.
//   node docs/art/goblin_details.js; node docs/art/goblin_zfix.js; node docs/art/export_goblins.js
const fs = require('fs'), path = require('path');
const dir = path.join(__dirname, '..', '..', 'models', 'blockbench');
const STEP = 0.03, EPS = 0.008;

function overlap(a, b, axis) { // overlap length of both cubes on one axis
  return Math.min(a.to[axis], b.to[axis]) - Math.max(a.from[axis], b.from[axis]);
}
function fix(cubes) {
  let moved = 0;
  for (let pass = 0; pass < 30; pass++) {
    let changed = false;
    for (let i = 0; i < cubes.length; i++) for (let j = i + 1; j < cubes.length; j++) {
      const a = cubes[i], b = cubes[j];
      for (let ax = 0; ax < 3; ax++) {
        const o = [0, 1, 2].filter(k => k !== ax);
        if (overlap(a, b, o[0]) < 0.02 || overlap(a, b, o[1]) < 0.02) continue;
        let hit = null;
        for (const sa of ['from', 'to']) for (const sb of ['from', 'to'])
          if (Math.abs(a[sa][ax] - b[sb][ax]) < EPS) hit = { sa, sb };
        if (!hit) continue;
        // the pair touches (cube B starts where A ends, nothing shared) only matters when both outer faces coincide
        const same = hit.sa === hit.sb; // same direction: both faces point the same way -> real z-fight
        const inside = !same && overlap(a, b, ax) > 0.01 && false;
        if (!same && !(overlap(a, b, ax) > 0.01)) continue; // faces back to back with no volume shared: hidden
        const ta = a.to[ax] - a.from[ax], tb = b.to[ax] - b.from[ax];
        const mover = ta <= tb ? a : b;
        if (Math.min(ta, tb) > 1.5) continue; // two solid blocks, not decals
        const other = mover === a ? b : a;
        const centre = (other.from[ax] + other.to[ax]) / 2, mc = (mover.from[ax] + mover.to[ax]) / 2;
        const dir = mc >= centre ? 1 : -1;
        mover.from[ax] = +(mover.from[ax] + dir * STEP).toFixed(3);
        mover.to[ax] = +(mover.to[ax] + dir * STEP).toFixed(3);
        moved++; changed = true;
      }
    }
    if (!changed) break;
  }
  return moved;
}

for (const name of ['gatherer', 'trapper', 'warrior', 'defender', 'shaman', 'trader', 'king']) {
  const file = path.join(dir, 'goblin_' + name + '.bbmodel');
  if (!fs.existsSync(file)) { console.log('no', name); continue; }
  const model = JSON.parse(fs.readFileSync(file));
  const flat = model.elements.filter(e => e.type === 'cube' && (!e.rotation || e.rotation.every(v => !v)));
  // each group on its own: cubes of different bones never fight (they move apart in animations)
  const byBone = new Map();
  (function walk(nodes, bone) {
    for (const n of nodes) {
      if (typeof n === 'string') { byBone.set(n, bone); continue; }
      walk(n.children || [], n.name);
    }
  })(model.outliner, 'root');
  const groups = new Map();
  for (const e of flat) { const k = byBone.get(e.uuid) || '?'; if (!groups.has(k)) groups.set(k, []); groups.get(k).push(e); }
  let total = 0;
  for (const [, list] of groups) total += fix(list);
  fs.writeFileSync(file, JSON.stringify(model));
  console.log(name, 'cubes moved', total);
}
