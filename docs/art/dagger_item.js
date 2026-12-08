// The venom dagger as the game holds it: the green blade of the concept, as a Blockbench "Java block" item model.
// node docs/art/dagger_item.js
const fs = require('fs'), path = require('path'), crypto = require('crypto');
const root = path.join(__dirname, '..', '..');
const assets = path.join(root, 'src', 'main', 'resources', 'assets', 'necrocraft');
const uid = seed => {
  const h = crypto.createHash('md5').update(seed).digest('hex');
  return `${h.slice(0, 8)}-${h.slice(8, 12)}-${h.slice(12, 16)}-${h.slice(16, 20)}-${h.slice(20)}`;
};
const textures = { black: 'blocks/obsidian', silver: 'blocks/iron_block', venom: 'blocks/wool_colored_lime', leather: 'blocks/wool_colored_brown' };
const r = v => Math.round(v * 100) / 100;
const cubes = [];
const box = (tex, x0, y0, z0, x1, y1, z1) => cubes.push({ tex, from: [r(x0), r(y0), r(z0)], to: [r(x1), r(y1), r(z1)] });

// pommel, wrapped grip, guard with a green stone and two downturned horns
box('silver', 6.6, -3, 6.6, 9.4, -1.4, 9.4);
for (let i = 0; i < 6; i++) box(i % 2 ? 'leather' : 'black', 7, -1.4 + i * 1.1, 7, 9, -.3 + i * 1.1, 9);
box('silver', 4.4, 5.2, 6.6, 11.6, 6.8, 9.4);
box('venom', 7.1, 5.1, 6.2, 8.9, 6.9, 9.8);
for (const s of [-1, 1]) box('black', 8 + s * 3.6 - .7, 3.4, 7.3, 8 + s * 3.6 + .7, 5.6, 8.7);
// the hooked blade: a dark back, a bright green edge, teeth on the back
for (let i = 0; i < 17; i++) {
  const f = i / 16, w = Math.max(.9, 4.4 - 3.4 * f * f), bend = 3.2 * f * f - 1.1 * Math.sin(f * Math.PI);
  const y = 6.8 + i, x = 8 + bend, d = .75 - f * .3;
  box('black', x - w / 2, y, 8 - d, x + w / 2, y + 1.02, 8 + d);
  box('venom', x + w / 2, y, 7.75, x + w / 2 + .7, y + 1.02, 8.25);
  if (i % 4 === 1 && i < 12) box('silver', x - w / 2 - 1, y + .1, 7.6, x - w / 2, y + 1.1, 8.4);
}

const DISPLAY = {
  thirdperson_righthand: { rotation: [0, -90, 0], translation: [0, 4, 1], scale: [0.75, 0.75, 0.75] },
  thirdperson_lefthand: { rotation: [0, 90, 0], translation: [0, 4, 1], scale: [0.75, 0.75, 0.75] },
  firstperson_righthand: { rotation: [0, -78, 12], translation: [1.2, 3.2, 0], scale: [0.55, 0.55, 0.55] },
  firstperson_lefthand: { rotation: [0, 78, -12], translation: [1.2, 3.2, 0], scale: [0.55, 0.55, 0.55] },
  gui: { rotation: [0, 0, -45], translation: [-1.6, -1.6, 0], scale: [0.66, 0.66, 0.66] },
  ground: { rotation: [0, 0, 0], translation: [0, 2, 0], scale: [0.5, 0.5, 0.5] },
  fixed: { rotation: [0, 0, -45], translation: [-1, -1, 0], scale: [0.7, 0.7, 0.7] },
};
const uv = c => {
  const w = a => Math.min(16, Math.max(.5, a));
  const sx = c.to[0] - c.from[0], sy = c.to[1] - c.from[1], sz = c.to[2] - c.from[2];
  return { north: [0, 0, w(sx), w(sy)], south: [0, 0, w(sx), w(sy)], east: [0, 0, w(sz), w(sy)], west: [0, 0, w(sz), w(sy)],
    up: [0, 0, w(sx), w(sz)], down: [0, 0, w(sx), w(sz)] };
};
const keys = Object.keys(textures);
const elements = cubes.map((c, i) => {
  const e = { name: 'dagger_' + i, uuid: uid('dagger' + i), type: 'cube', box_uv: false, from: c.from, to: c.to, origin: [8, 8, 8], faces: {} };
  for (const [face, rect] of Object.entries(uv(c))) e.faces[face] = { uv: rect, texture: keys.indexOf(c.tex) };
  return e;
});
fs.writeFileSync(path.join(root, 'models', 'blockbench', 'venom_dagger.bbmodel'), JSON.stringify({
  meta: { format_version: '4.10', model_format: 'java_block', box_uv: false }, name: 'venom_dagger', resolution: { width: 16, height: 16 },
  elements, outliner: elements.map(e => e.uuid), display: DISPLAY,
  textures: keys.map((k, i) => ({ name: textures[k].split('/')[1] + '.png', folder: 'blocks', namespace: 'minecraft', id: String(i), uuid: uid('dagger' + k) })) }));
fs.writeFileSync(path.join(assets, 'models', 'item', 'venom_dagger.json'), JSON.stringify({
  ambientocclusion: false, textures: Object.assign({ particle: textures.black }, textures), display: DISPLAY,
  elements: cubes.map(c => {
    const e = { from: c.from, to: c.to, faces: {} };
    if (c.tex === 'venom') e.shade = false;
    for (const [face, rect] of Object.entries(uv(c))) e.faces[face] = { uv: rect, texture: '#' + c.tex };
    return e;
  }) }));
console.log('venom_dagger', cubes.length);
