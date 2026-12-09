// The six rune stones: Blockbench "Java block" item models with vanilla textures. Each is a standing tablet of dark
// stone with its own glyph raised on both faces. Writes models/blockbench/rune_*.bbmodel and the item models.
const fs = require('fs'), path = require('path'), crypto = require('crypto');
const root = path.join(__dirname, '..', '..');
const assets = path.join(root, 'src', 'main', 'resources', 'assets', 'necrocraft');
const uid = seed => {
  const h = crypto.createHash('md5').update(seed).digest('hex');
  return `${h.slice(0, 8)}-${h.slice(8, 12)}-${h.slice(12, 16)}-${h.slice(16, 20)}-${h.slice(20)}`;
};

// Glyphs on a 7x9 grid, top row first: '#' is a lit pixel.
const RUNES = {
  might: { light: 'blocks/wool_colored_orange', glyph: ['...#...', '..###..', '.#.#.#.', '#..#..#', '...#...', '...#...', '..###..', '...#...', '...#...'] },
  life: { light: 'blocks/emerald_block', glyph: ['...#...', '..#.#..', '..#.#..', '...#...', '#######', '...#...', '...#...', '...#...', '...#...'] },
  wind: { light: 'blocks/diamond_block', glyph: ['.####..', '.....#.', '..###..', '.#.....', '#######', '......#', '...###.', '..#....', '...##..'] },
  guard: { light: 'blocks/gold_block', glyph: ['#######', '#.....#', '#..#..#', '#.###.#', '#..#..#', '.#.#.#.', '.#...#.', '..#.#..', '...#...'] },
  blood: { light: 'blocks/redstone_block', glyph: ['...#...', '...#...', '..###..', '..#.#..', '.##.##.', '.#...#.', '##.#.##', '.#...#.', '..###..'] },
  mana: { light: 'blocks/lapis_block', glyph: ['...#...', '..#.#..', '.#...#.', '#..#..#', '..###..', '#..#..#', '.#...#.', '..#.#..', '...#...'] },
  thunder: { light: 'blocks/purpur_block', glyph: ['....##.', '...##..', '..##...', '.######', '...##..', '..##...', '.##....', '.#.....', '#......'] },
  frost: { light: 'blocks/ice_packed', glyph: ['...#...', '#..#..#', '.#.#.#.', '..###..', '#######', '..###..', '.#.#.#.', '#..#..#', '...#...'] },
  flame: { light: 'blocks/magma', glyph: ['...#...', '..##...', '..###..', '.##.#..', '.#..##.', '##...##', '#..#..#', '##.#.##', '.#####.'] },
  thorns: { light: 'blocks/slime', glyph: ['#..#..#', '.#.#.#.', '..###..', '...#...', '###.###', '...#...', '..###..', '.#.#.#.', '#..#..#'] },
  leap: { light: 'blocks/quartz_block_top', glyph: ['...#...', '..###..', '.#.#.#.', '#..#..#', '...#...', '..###..', '.#.#.#.', '#..#..#', '...#...'] },
  night: { light: 'blocks/sea_lantern', glyph: ['.......', '..###..', '.#...#.', '#..#..#', '#.###.#', '#..#..#', '.#...#.', '..###..', '.......'] },
  phoenix: { light: 'blocks/glowstone', glyph: ['#.....#', '##...##', '###.###', '.#####.', '..###..', '...#...', '..###..', '..#.#..', '.#...#.'] },
  greed: { light: 'blocks/prismarine_dark', glyph: ['..###..', '.#.#.#.', '#..#...', '.#.#...', '..###..', '...#.#.', '...#..#', '.#.#.#.', '..###..'] },
};

const box = (tex, from, to) => ({ tex, from, to });
function cubes(glyph) {
  const out = [
    // The tablet: stepped corners and a rim, so that it does not read as a plain square.
    box('stone', [4, 0, 6.5], [12, 1, 9.5]), box('stone', [3, 1, 6.5], [13, 15, 9.5]), box('stone', [4, 15, 6.5], [12, 16, 9.5]),
    box('rim', [2, 3, 7], [3, 13, 9]), box('rim', [13, 3, 7], [14, 13, 9]),
  ];
  glyph.forEach((row, r) => {
    for (let c = 0; c < row.length;) {
      if (row[c] !== '#') { c++; continue; }
      let end = c;
      while (row[end] === '#') end++;
      const y = 12.4 - r * 1.2, x0 = 8 - 4.2 + c * 1.2, x1 = 8 - 4.2 + end * 1.2;
      const a = +x0.toFixed(2), b = +x1.toFixed(2), low = +y.toFixed(2), high = +(y + 1.2).toFixed(2);
      out.push(box('light', [a, low, 6], [b, high, 6.5]));
      // Mirrored on the back, so that it reads the same from there.
      out.push(box('light', [+(16 - b).toFixed(2), low, 9.5], [+(16 - a).toFixed(2), high, 10]));
      c = end;
    }
  });
  return out;
}
const uv = c => {
  const [x0, y0, z0] = c.from, [x1, y1, z1] = c.to;
  return { north: [x0, 16 - y1, x1, 16 - y0], south: [x0, 16 - y1, x1, 16 - y0], east: [z0, 16 - y1, z1, 16 - y0],
    west: [z0, 16 - y1, z1, 16 - y0], up: [x0, z0, x1, z1], down: [x0, z0, x1, z1] };
};
const DISPLAY = {
  gui: { rotation: [0, 180, 0], translation: [0, 0, 0], scale: [1, 1, 1] },
  ground: { rotation: [0, 0, 0], translation: [0, 2, 0], scale: [0.5, 0.5, 0.5] },
  fixed: { rotation: [0, 0, 0], translation: [0, 0, 0], scale: [0.8, 0.8, 0.8] },
  thirdperson_righthand: { rotation: [0, 0, 0], translation: [0, 2, 1], scale: [0.45, 0.45, 0.45] },
  firstperson_righthand: { rotation: [0, 25, 0], translation: [1, 3, 0], scale: [0.55, 0.55, 0.55] },
};

for (const [kind, def] of Object.entries(RUNES)) {
  const name = 'rune_' + kind;
  const textures = { stone: 'blocks/obsidian', rim: 'blocks/stonebrick_carved', light: def.light };
  const keys = Object.keys(textures), list = cubes(def.glyph);
  const elements = list.map((c, i) => {
    const e = { name: `${name}_${i}`, uuid: uid(name + i), type: 'cube', box_uv: false, from: c.from, to: c.to, origin: [8, 8, 8], faces: {} };
    for (const [face, rect] of Object.entries(uv(c))) e.faces[face] = { uv: rect, texture: keys.indexOf(c.tex) };
    return e;
  });
  fs.writeFileSync(path.join(root, 'models', 'blockbench', name + '.bbmodel'), JSON.stringify({
    meta: { format_version: '4.10', model_format: 'java_block', box_uv: false }, name, resolution: { width: 16, height: 16 }, elements,
    outliner: elements.map(e => e.uuid), display: DISPLAY,
    textures: keys.map((k, i) => ({ name: textures[k].split('/')[1] + '.png', folder: 'blocks', namespace: 'minecraft', id: String(i), uuid: uid(name + k) })) }));
  fs.writeFileSync(path.join(assets, 'models', 'item', name + '.json'), JSON.stringify({
    ambientocclusion: false, textures: Object.assign({ particle: textures.stone }, textures), display: DISPLAY,
    elements: list.map(c => {
      const e = { from: c.from, to: c.to, faces: {} };
      if (c.tex === 'light') e.shade = false;
      for (const [face, rect] of Object.entries(uv(c))) e.faces[face] = { uv: rect, texture: '#' + c.tex };
      return e;
    }) }));
  console.log(name, elements.length);
}
