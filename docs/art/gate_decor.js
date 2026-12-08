// The furniture of the gate dungeons: Blockbench "Java block" models (with vanilla textures, so that they sit in the
// game's style) written both as .bbmodel files and as the block models the game loads.
const fs = require('fs'), path = require('path'), crypto = require('crypto');
const root = path.join(__dirname, '..', '..');
const assets = path.join(root, 'src', 'main', 'resources', 'assets', 'necrocraft');

const uid = seed => {
  const h = crypto.createHash('md5').update(seed).digest('hex');
  return `${h.slice(0, 8)}-${h.slice(8, 12)}-${h.slice(12, 16)}-${h.slice(16, 20)}-${h.slice(20)}`;
};
const box = (tex, from, to, turn) => ({ tex, from, to, turn });
const span = (a, b) => { const size = Math.min(16, b - a); const start = Math.max(0, Math.min(16 - size, ((a % 16) + 16) % 16)); return [start, start + size]; };
function faces(c) {
  const [x0, y0, z0] = c.from, [x1, y1, z1] = c.to;
  const rect = (u, v) => [u[0], v[0], u[1], v[1]];
  const side = w => rect(w, span(16 - y1, 16 - y0));
  return { north: side(span(x0, x1)), south: side(span(x0, x1)), east: side(span(z0, z1)), west: side(span(z0, z1)),
    up: rect(span(x0, x1), span(z0, z1)), down: rect(span(x0, x1), span(z0, z1)) };
}

const MODELS = {
  gate_brazier: {
    textures: { iron: 'blocks/anvil_base', coal: 'blocks/magma', fire: 'blocks/fire_layer_0' }, particle: 'iron',
    cubes: [box('iron', [4, 0, 4], [12, 2, 12]), box('iron', [6, 2, 6], [10, 9, 10]), box('iron', [5, 5, 5], [11, 6, 11]),
      box('iron', [3, 9, 3], [13, 11, 13]), box('iron', [2, 11, 2], [14, 14, 4]), box('iron', [2, 11, 12], [14, 14, 14]),
      box('iron', [2, 11, 4], [4, 14, 12]), box('iron', [12, 11, 4], [14, 14, 12]), box('coal', [4, 11, 4], [12, 13, 12]),
      box('fire', [1, 13, 8], [15, 27, 8], 45), box('fire', [8, 13, 1], [8, 27, 15], 45)],
  },
  gate_obelisk: {
    textures: { stone: 'blocks/obsidian', trim: 'blocks/stonebrick_carved', light: 'blocks/sea_lantern' }, particle: 'stone',
    cubes: [box('trim', [1, 0, 1], [15, 3, 15]), box('trim', [3, 3, 3], [13, 5, 13]), box('stone', [4, 5, 4], [12, 24, 12]),
      box('light', [7, 9, 3.8], [9, 20, 4.2]), box('light', [7, 9, 11.8], [9, 20, 12.2]), box('light', [3.8, 9, 7], [4.2, 20, 9]),
      box('light', [11.8, 9, 7], [12.2, 20, 9]), box('trim', [3, 24, 3], [13, 26, 13]), box('stone', [5, 26, 5], [11, 29, 11]),
      box('light', [6.5, 29, 6.5], [9.5, 32, 9.5])],
  },
  gate_grave: {
    textures: { stone: 'blocks/stone_andesite_smooth', moss: 'blocks/stonebrick_mossy', dark: 'blocks/coal_block' }, particle: 'stone',
    cubes: [box('moss', [1, 0, 4], [15, 2, 12]), box('stone', [3, 2, 6], [13, 13, 10]), box('stone', [4, 13, 6], [12, 15, 10]),
      box('stone', [6, 15, 6], [10, 16, 10]), box('dark', [7, 5, 5.8], [9, 12, 6.2]), box('dark', [5, 9, 5.8], [11, 10.5, 6.2]),
      box('moss', [2, 2, 10], [7, 5, 12])],
  },
  gate_bones: {
    textures: { bone: 'blocks/bone_block_side', end: 'blocks/bone_block_top', dark: 'blocks/coal_block' }, particle: 'bone',
    cubes: [box('bone', [5, 0, 4], [11, 5, 10]), box('dark', [6, 2, 3.8], [7.5, 3.5, 4]), box('dark', [8.5, 2, 3.8], [10, 3.5, 4]),
      box('end', [6, 0, 3], [10, 1.5, 4]), box('bone', [1, 0, 11], [14, 1.5, 12.5], 22.5), box('end', [2, 0, 2], [3.5, 1.5, 13], 22.5),
      box('bone', [9, 0, 12], [15, 1, 13], -22.5), box('end', [12, 0, 3], [13, 1, 9], -22.5)],
  },
};

// Igris's throne hall. A block model may reach one block out of its own place on every side, so the throne is three
// blocks wide and four high out of two blocks: the seat, which its master sits in, and the great back with its crown.
const mirror = list => list.concat(list.map(c => box(c.tex, [16 - c.to[0], c.from[1], c.from[2]], [16 - c.from[0], c.to[1], c.to[2]])));
const royal = { stone: 'blocks/obsidian', dark: 'blocks/coal_block', velvet: 'blocks/wool_colored_red', gold: 'blocks/gold_block',
  gem: 'blocks/redstone_block', iron: 'blocks/anvil_base' };
MODELS.gate_throne = { textures: royal, particle: 'stone', cubes: [
  box('dark', [-6, 0, -6], [22, 5, 3]), box('velvet', [2, 5, -5.8], [14, 5.3, 3]), box('gold', [-6, 4, -6.4], [22, 5, -6]),
  box('stone', [-4, 0, 3], [20, 8, 16]), box('velvet', [-3, 8, 4], [19, 10, 14]), box('gold', [-3, 8, 3.4], [19, 9, 4]),
  box('stone', [-4, 8, 14], [20, 32, 16]), box('velvet', [0, 10, 13.2], [16, 30, 14]),
  ...mirror([box('stone', [-11, 0, 0], [-4, 14, 16]), box('dark', [-12, 14, -2], [-3, 17, 16]), box('gold', [-10, 17, -2], [-5, 19, 1]),
    box('gem', [-9, 10, -.4], [-6, 13, 0]), box('gold', [-11.4, 0, -.4], [-10.4, 14, 0]), box('gold', [-4.6, 0, -.4], [-3.6, 14, 0]),
    box('dark', [-15, 0, 9], [-11, 24, 16]), box('iron', [-14, 24, 11], [-12, 31, 14]), box('gold', [-4, 10, 12.8], [0, 32, 14])])] };
MODELS.gate_throne_back = { textures: royal, particle: 'stone', cubes: [
  box('stone', [-8, 0, 0], [24, 24, 6]), box('velvet', [1, 0, -.6], [15, 20, 0]), box('gold', [7, 4, -1.2], [9, 22, -.6]),
  box('gold', [2, 15, -1.2], [14, 17, -.6]), box('gem', [6, 14, -1.8], [10, 18, -1.2]), box('dark', [-2, 24, 0], [18, 28, 6]),
  box('dark', [3, 28, 1], [13, 32, 5]), box('gem', [6, 24.5, -.6], [10, 28, 0]),
  ...mirror([box('dark', [-14, 0, 1], [-8, 20, 7]), box('iron', [-13, 20, 2.5], [-9, 28, 5.5]), box('iron', [-12, 28, 3.5], [-10, 32, 4.5]),
    box('gold', [-8.6, 0, -.6], [-7.4, 24, 0]), box('dark', [-6, 24, 1], [-2, 30, 5]), box('iron', [-16, 6, 3], [-14, 17, 5])])] };
// A knight in stone on his guard, the great sword point down between his feet. Two blocks high; it stands on a plinth.
MODELS.gate_statue = { textures: { stone: 'blocks/stone_andesite_smooth', dark: 'blocks/stone_slab_top', blade: 'blocks/anvil_base', eye: 'blocks/redstone_block' },
  particle: 'stone', cubes: [box('blade', [7, 0, 0], [9, 13, 1.4]), box('dark', [4, 13, -.2], [12, 14.5, 1.6]), box('stone', [7, 14.5, 0], [9, 19, 1.4]),
    box('dark', [4, 14, 5], [12, 21, 11]), box('stone', [3, 16, 4], [13, 24, 12]), box('dark', [6, 17, 3.4], [10, 22, 4]),
    box('stone', [5, 24, 4.5], [11, 30, 11]), box('dark', [4.6, 28, 4], [11.4, 29.4, 11.4]), box('eye', [6, 26.4, 4.2], [10, 27.2, 4.5]),
    box('dark', [7, 30, 5], [9, 32, 12]), box('dark', [3, 4, 12], [13, 23, 13.4]),
    ...mirror([box('stone', [4, 0, 5], [7.5, 14, 10]), box('dark', [3.6, 0, 3.6], [7.8, 3, 10]), box('dark', [-.5, 20, 4], [4, 25, 12]),
      box('stone', [.5, 15, 5], [3.5, 20, 10]), box('stone', [1.5, 14, 1.5], [7, 17, 6])])] };
// Cloth three blocks long, hung flat along the wall (the wall runs north to south).
MODELS.gate_banner = { textures: { cloth: 'blocks/wool_colored_red', gold: 'blocks/gold_block', dark: 'blocks/coal_block' }, particle: 'cloth', cubes: [
  box('dark', [6.8, 30, -4], [9.2, 32, 20]), box('cloth', [7.4, -10, -1], [8.6, 30, 17]), box('cloth', [7.4, -16, -1], [8.6, -10, 4]),
  box('cloth', [7.4, -16, 12], [8.6, -10, 17]), box('gold', [7.2, 27, -1], [8.8, 28, 17]), box('gold', [7.2, 6, 6.5], [8.8, 22, 9.5]),
  box('gold', [7.2, 16, 2], [8.8, 18, 14]), box('dark', [7, 14.5, 5.5], [9, 19.5, 10.5])] };

for (const folder of ['models/block', 'blockstates']) fs.mkdirSync(path.join(assets, folder), { recursive: true });
for (const [name, def] of Object.entries(MODELS)) {
  const keys = Object.keys(def.textures);
  const elements = def.cubes.map((c, i) => {
    const e = { name: `${name}_${i}`, uuid: uid(name + i), type: 'cube', box_uv: false, from: c.from, to: c.to, origin: [8, 8, 8], faces: {} };
    if (c.turn) e.rotation = [0, c.turn, 0];
    for (const [face, uv] of Object.entries(faces(c))) e.faces[face] = { uv, texture: keys.indexOf(c.tex) };
    return e;
  });
  const bbmodel = { meta: { format_version: '4.10', model_format: 'java_block', box_uv: false }, name, resolution: { width: 16, height: 16 },
    elements, outliner: elements.map(e => e.uuid),
    textures: keys.map((k, i) => ({ name: def.textures[k].split('/')[1] + '.png', folder: 'blocks', namespace: 'minecraft', id: String(i), uuid: uid(name + k) })) };
  fs.writeFileSync(path.join(root, 'models', 'blockbench', name + '.bbmodel'), JSON.stringify(bbmodel));

  const model = { parent: 'block/block', ambientocclusion: false, textures: Object.assign({ particle: def.textures[def.particle] }, def.textures),
    elements: def.cubes.map(c => {
      const e = { from: c.from, to: c.to, faces: {} };
      if (c.turn) e.rotation = { origin: [8, 8, 8], axis: 'y', angle: c.turn };
      if (c.tex === 'fire') e.shade = false;
      for (const [face, uv] of Object.entries(faces(c))) {
        const flat = (c.from[0] === c.to[0] && face !== 'east' && face !== 'west') || (c.from[2] === c.to[2] && face !== 'north' && face !== 'south');
        if (!flat) e.faces[face] = { uv: c.tex === 'fire' ? [0, 0, 16, 16] : uv, texture: '#' + c.tex };
      }
      return e;
    }) };
  fs.writeFileSync(path.join(assets, 'models', 'block', name + '.json'), JSON.stringify(model));
  fs.writeFileSync(path.join(assets, 'blockstates', name + '.json'), JSON.stringify({ variants: { normal: { model: 'necrocraft:' + name } } }));
  console.log(name, elements.length);
}
