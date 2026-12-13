// The rune plates as tablets hung under an arch: each floor model stood on edge, its face shown to both sides.
// Run from the project root: node docs/art/hung_runes.js
const fs = require('fs');
const root = 'src/main/resources/assets/necrocraft/';
const state = JSON.parse(fs.readFileSync(root + 'blockstates/abyss_rune_plate.json', 'utf8'));

// kind -> floor model, read from either form of the blockstate
const floor = {};
for (const [key, value] of Object.entries(state.variants)) {
  const kind = key.match(/kind=(\d+)/)[1];
  if (!key.includes('hung=') || key.includes('hung=0')) floor[kind] = value.model;
}

const FRONT = { up: 'north', down: 'south', north: 'up', south: 'down', east: 'west', west: 'east' };
const BACK = { up: 'south', down: 'north', north: 'up', south: 'down', east: 'east', west: 'west' };

function stand(element, back) {
  const at = ([x, y, z]) => [back ? x : 16 - x, 16 - z, back ? 8 + y : 8 - y];
  const a = at(element.from), b = at(element.to);
  if (element.rotation) throw new Error('a turned element cannot be stood on edge: ' + element.name);
  const faces = {};
  for (const [side, face] of Object.entries(element.faces)) {
    const copy = { ...face };
    delete copy.cullface;
    delete copy.uv;
    faces[(back ? BACK : FRONT)[side]] = copy;
  }
  const out = { name: element.name, from: a.map((v, i) => +Math.min(v, b[i]).toFixed(3)), to: a.map((v, i) => +Math.max(v, b[i]).toFixed(3)), faces };
  if (element.shade !== undefined) out.shade = element.shade;
  return out;
}

const variants = {};
for (const [kind, name] of Object.entries(floor)) {
  const short = name.split(':')[1];
  const flat = JSON.parse(fs.readFileSync(root + 'models/block/' + short + '.json', 'utf8'));
  const hung = { parent: flat.parent, textures: flat.textures,
    elements: flat.elements.flatMap(e => [stand(e, false), stand(e, true)]) };
  // a plate not yet found shows nothing at all while it hangs
  if (kind === '0') hung.elements = [];
  fs.writeFileSync(root + 'models/block/' + short + '_hung.json', JSON.stringify(hung) + '\n');
  variants['hung=0,kind=' + kind] = { model: name };
  variants['hung=1,kind=' + kind] = { model: name + '_hung' };
  variants['hung=2,kind=' + kind] = { model: name + '_hung', y: 90 };
}
fs.writeFileSync(root + 'blockstates/abyss_rune_plate.json', JSON.stringify({ variants }, null, 1) + '\n');
console.log(Object.keys(floor).length + ' kinds');
