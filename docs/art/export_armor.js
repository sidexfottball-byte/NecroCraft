// Writes the four suits drawn in Blockbench into the mod: the wearer is taken out, the legs are parted into leggings
// and boots, and the textures go along. node docs/art/export_armor.js (after gear_concepts.js and new_concepts.js)
const fs = require('fs'), path = require('path');
const { load, convert, write } = require('./export_worm.js');
const assets = path.resolve(__dirname, '..', '..', 'src', 'main', 'resources', 'assets', 'necrocraft');

for (const set of ['worm', 'shadow', 'bloodknight', 'starwarden']) {
  const model = load('concept_armor_' + set);
  const cubes = new Map(model.elements.map(e => [e.uuid, e]));
  const find = (nodes, name) => { for (const n of nodes) if (typeof n !== 'string') { if (n.name === name) return n; const deeper = find(n.children, name); if (deeper) return deeper; } };
  // the first cube of each limb is the wearer's own skin
  const bare = name => { const g = find(model.outliner, name), skin = g.children.find(c => typeof c === 'string'); return Object.assign({}, g, { children: g.children.filter(c => c !== skin) }); };
  const body = bare('body');
  body.children = body.children.filter(c => typeof c === 'string' || !['head', 'armR', 'armL'].includes(c.name));
  const halo = find(model.outliner, 'halo');
  if (halo) body.children.push(halo);
  const leg = (name, part, low) => {
    const g = bare(name);
    return Object.assign({}, g, { name: part, uuid: g.uuid + part,
      children: g.children.filter(c => typeof c === 'string' && ((cubes.get(c).from[1] + cubes.get(c).to[1]) / 2 < 5.5) === low) });
  };
  const outliner = [bare('head'), body, bare('armR'), bare('armL'),
    leg('legR', 'legR', false), leg('legL', 'legL', false), leg('legR', 'bootR', true), leg('legL', 'bootL', true)];
  write('armor_' + set, convert(Object.assign({}, model, { outliner }), () => true, () => false, ['show']), model);
}
// a slot shows the very model; this only gives each piece the usual way of lying in the hand and on the ground
for (const set of ['worm', 'shadow', 'bloodknight', 'starwarden'])
  for (const [piece, vanilla] of [['helmet', 'iron_helmet'], ['chestplate', 'iron_chestplate'], ['leggings', 'iron_leggings'], ['boots', 'iron_boots']])
    fs.writeFileSync(path.join(assets, 'models', 'item', `${set}_${piece}.json`), JSON.stringify({ parent: 'item/generated', textures: { layer0: 'minecraft:items/' + vanilla } }) + '\n');
