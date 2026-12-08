// The new pieces of the great goblin camp, one Blockbench file with the pieces standing in a row:
// node docs/art/goblin_camp.js (after goblin_model.js, whose painted texture it borrows)
// then node docs/art/export_goblins.js takes them into the game. Sizes are in pixels, 16 to a block.
// great_throne, cage, skulls and scarecrow become furnishings; spikes, pike and stake become blocks, which wear
// the game's own log and bone textures and so may only turn a cube about one axis, by 22.5 or 45 degrees.
const fs = require('fs'), path = require('path'), crypto = require('crypto');
const dir = path.join(__dirname, '..', '..', 'models', 'blockbench');
const uid = seed => crypto.createHash('md5').update(seed).digest('hex').replace(/(.{8})(.{4})(.{4})(.{4})(.{12})/, '$1-$2-$3-$4-$5');
const COLORS = ['skin', 'dark', 'pink', 'eye', 'black', 'tooth', 'cloth', 'leather', 'leather2', 'red', 'red2', 'sack', 'gold', 'steel', 'wood', 'bone', 'hair', 'glass', 'rope'];

const cubes = [], nodes = {}, roots = [];
let offset = 0;
function bone(name, parent, origin, rotation = [0, 0, 0]) {
  const at = [origin[0] + offset, origin[1], origin[2]];
  nodes[name] = { name, uuid: uid('camp' + name), origin: at, rotation, isOpen: false, children: [] };
  if (parent) nodes[parent].children.push(nodes[name]);
  else roots.push(nodes[name]);
}
function box(owner, color, from, to, rotation, origin) {
  const i = COLORS.indexOf(color), tx = (i % 8) * 16, ty = Math.floor(i / 8) * 16;
  const move = p => [+(p[0] + offset).toFixed(2), +p[1].toFixed(2), +p[2].toFixed(2)];
  const [w, h, d] = [0, 1, 2].map(k => Math.min(16, Math.max(1, Math.round(to[k] - from[k]))));
  const rect = (a, b) => ({ uv: [tx, ty, tx + a, ty + b], texture: 0 });
  const element = { name: color, uuid: uid('campcube' + cubes.length), type: 'cube', box_uv: false, from: move(from), to: move(to),
    origin: origin ? move(origin) : [0, 0, 0], rotation: rotation || [0, 0, 0],
    faces: { north: rect(w, h), south: rect(w, h), east: rect(d, h), west: rect(d, h), up: rect(w, d), down: rect(w, d) } };
  cubes.push(element);
  nodes[owner].children.push(element.uuid);
}
// a skull looking toward -z, standing at y, s times the size of a goblin's own heap of skulls
function skull(owner, x, y, z, tilt = 0, s = 1) {
  const o = [x, y, z], r = [0, 0, tilt];
  const b = (color, x0, y0, z0, x1, y1, z1) => box(owner, color, [x + x0 * s, y + y0 * s, z + z0 * s], [x + x1 * s, y + y1 * s, z + z1 * s], r, o);
  b('bone', -3.5, 2, -3.5, 3.5, 7, 3.5);
  b('bone', -2.5, 0, -3.5, 2.5, 2, .5);
  for (const side of [-1, 1]) b('black', side * 1.7 - 1, 3.4, -3.7, side * 1.7 + 1, 5.4, -3.4);
  b('black', -.5, 2.2, -3.7, .5, 3.3, -3.4);
  for (const tx of [-1.9, -.5, .9]) b('tooth', tx, .8, -3.75, tx + 1, 2, -3.45);
}

// ------------------------------------------------------------------- the great throne: seat as high as the old one
bone('great_throne', null, [0, 0, 0]);
box('great_throne', 'leather2', [-30, 0, -13], [30, 2, 15]);
box('great_throne', 'red2', [-9, 0, -22], [9, .8, -13]);
box('great_throne', 'wood', [-17, 2, -8], [17, 7, 11]);
box('great_throne', 'red', [-15, 7, -9], [15, 9, 7]);
box('great_throne', 'wood', [-18, 7, 7], [18, 50, 11]);
box('great_throne', 'red', [-14, 10, 6.4], [14, 44, 7]);
box('great_throne', 'red2', [-8, 16, 6.2], [8, 40, 6.4]);
box('great_throne', 'wood', [-11, 50, 7.5], [11, 56, 10.5]);
skull('great_throne', 0, 55, 9, 0, 2);
for (const s of [-1, 1]) {
  // armrests, each ending in a skull
  box('great_throne', 'wood', [s * 19.5 - 2.5, 2, -8], [s * 19.5 + 2.5, 15, -4]);
  box('great_throne', 'wood', [s * 19.5 - 2.5, 13, -8], [s * 19.5 + 2.5, 16, 9]);
  skull('great_throne', s * 20, 16, -6, s * 6);
  // posts at the back with great curved tusks
  box('great_throne', 'wood', [s * 20.5 - 2.5, 0, 7], [s * 20.5 + 2.5, 56, 12]);
  for (const y of [14, 28, 42]) box('great_throne', 'rope', [s * 20.5 - 2.9, y, 6.6], [s * 20.5 + 2.9, y + 2, 12.4]);
  skull('great_throne', s * 20.5, 56, 9.5, s * 8);
  box('great_throne', 'bone', [s * 24 - 1.5, 44, 8], [s * 24 + 1.5, 58, 11], [0, 0, -s * 40], [s * 22, 44, 9.5]);
  box('great_throne', 'tooth', [s * 31.5 - 1.1, 53, 8.3], [s * 31.5 + 1.1, 65, 10.7], [0, 0, -s * 8], [s * 31.5, 53, 9.5]);
  // the fan of bones behind the head
  for (const [x, len, lean] of [[8, 15, 18], [13, 12, 34]]) box('great_throne', 'bone', [s * x - 1, 54, 9], [s * x + 1, 54 + len, 11], [0, 0, -s * lean], [s * x, 54, 10]);
  // banners hung from the arms of the back
  box('great_throne', 'red', [s * 26.5 - 3, 20, 9.4], [s * 26.5 + 3, 42, 9.9]);
  box('great_throne', 'red2', [s * 26.5 - 1.5, 14, 9.45], [s * 26.5 + 1.5, 20, 9.85]);
  box('great_throne', 'wood', [s * 26.5 - 4, 42, 8.8], [s * 26.5 + 4, 44, 10.6]);
  box('great_throne', 'gold', [s * 26.5 - 1.2, 29, 9.1], [s * 26.5 + 1.2, 33, 9.4]);
  // gold heaped on the step
  box('great_throne', 'gold', [s * 25 - 4, 2, -9], [s * 25 + 4, 4, 0]);
  box('great_throne', 'gold', [s * 25 - 2.5, 4, -7], [s * 25 + 2.5, 6, -2]);
  box('great_throne', 'gold', [s * 23 - 1.2, 2, -12], [s * 23 + 1.2, 3, -9.6], [0, s * 30, 0], [s * 23, 2, -10.8]);
}
skull('great_throne', -27, 4, 4, 14);
skull('great_throne', 27, 4, 4, -18);

// ------------------------------------------------------ a cage hung from a chain with what is left inside (origin: the hook)
offset = 64;
bone('cage', null, [0, 48, 0]);
box('cage', 'steel', [-1, 46, -1], [1, 48, 1]);
for (let y = 38; y < 46; y += 2) box('cage', 'steel', [-.6, y, -.6], [.6, y + 1.7, .6], [0, (y % 4) * 22, 0], [0, y, 0]);
bone('cage_body', 'cage', [0, 46, 0]);
box('cage_body', 'steel', [-2.5, 36, -2.5], [2.5, 38, 2.5]);
box('cage_body', 'wood', [-8, 33, -8], [8, 36, 8]);
box('cage_body', 'wood', [-8, 8, -8], [8, 10.5, 8]);
for (const a of [-7.4, 6.4]) for (const b of [-7.4, 6.4]) box('cage_body', 'steel', [a, 10, b], [a + 1, 33, b + 1]);
for (const t of [-3.2, 0, 3.2]) for (const face of [-7.3, 6.5]) {
  box('cage_body', 'steel', [t - .4, 10, face], [t + .4, 33, face + .8]);
  box('cage_body', 'steel', [face, 10, t - .4], [face + .8, 33, t + .4]);
}
skull('cage_body', 1.5, 20.5, 1, -22);
box('cage_body', 'bone', [-.7, 13, 2], [.9, 21, 3.4]);
for (const y of [14.5, 16.7, 18.9]) box('cage_body', 'bone', [-3.2, y, .2], [3.4, y + .9, 1.2]);
box('cage_body', 'bone', [-2.8, 10.5, .4], [2.8, 13, 4]);
for (const s of [-1, 1]) {
  box('cage_body', 'bone', [s * 2.4 - .6, 10.5, -5.4], [s * 2.4 + .6, 11.9, 1]);
  box('cage_body', 'bone', [s * 4 - .6, 13, 1], [s * 4 + .6, 19, 2.2], [0, 0, s * 18], [s * 3.4, 19, 1.6]);
}
box('cage_body', 'bone', [3.6, 2, -.6], [4.8, 12, .6]);          // an arm hangs out between the boards
box('cage_body', 'bone', [3.2, .2, -.9], [5.2, 2.2, .9]);

// ----------------------------------------------------------------------------- skulls strung on a cord (origin: the hook)
offset = 100;
bone('skulls', null, [0, 48, 0]);
box('skulls', 'steel', [-.8, 46.4, -.8], [.8, 48, .8]);
bone('skulls_body', 'skulls', [0, 46.4, 0]);
box('skulls_body', 'rope', [-.35, 16, -.35], [.35, 46.4, .35]);
skull('skulls_body', .3, 36, 0, 14);
skull('skulls_body', -.5, 26.5, 0, -18);
skull('skulls_body', .2, 16, 0, 8, 1.15);
for (const y of [34, 24.5]) box('skulls_body', 'bone', [-4, y, -.4], [4, y + .9, .4], [0, 40, 8], [0, y, 0]);
box('skulls_body', 'red', [-1.6, 9, -.2], [.2, 16, .2], [0, 0, 8], [0, 16, 0]);
box('skulls_body', 'red2', [.4, 11, -.2], [1.8, 16, .2], [0, 0, -12], [0, 16, 0]);

// -------------------------------------------------------------------------------------------------------- a scarecrow
offset = 140;
bone('scarecrow', null, [0, 0, 0]);
box('scarecrow', 'wood', [-1.2, 0, -1.2], [1.2, 30, 1.2]);
box('scarecrow', 'wood', [-13, 23, -1], [13, 25, 1]);
box('scarecrow', 'sack', [-5, 13, -2.6], [5, 25, 2.6]);
box('scarecrow', 'rope', [-5.3, 15, -2.9], [5.3, 16.6, 2.9]);
box('scarecrow', 'black', [-2.4, 19, -2.75], [-1.6, 23, -2.6], [0, 0, 38], [-2, 21, -2.7]);
box('scarecrow', 'black', [-2.4, 19, -2.75], [-1.6, 23, -2.6], [0, 0, -38], [-2, 21, -2.7]);
box('scarecrow', 'red2', [1, 17, -2.75], [4, 21, -2.6]);
for (const [x, y, w] of [[-4.6, 8, 2.6], [-1.6, 5.6, 2.2], [1.2, 9, 3]]) box('scarecrow', 'leather2', [x, y, -2.2], [x + w, 13, -1.8]);
for (const s of [-1, 1]) {
  box('scarecrow', 'sack', [s * 8 - 3.4, 21.4, -1.8], [s * 8 + 3.4, 26, 1.8]);
  for (const [dy, tilt] of [[-3.4, -22], [-4.6, 4], [-3, 28]]) box('scarecrow', 'rope', [s * 13 - .4, 24 + dy, -.4], [s * 13 + .4, 24, .4], [0, 0, tilt * s], [s * 13, 24, 0]);
  box('scarecrow', 'bone', [s * 11.8 - .5, 15, -.5], [s * 11.8 + .5, 22, .5], [0, 0, s * 6], [s * 11.8, 22, 0]);
}
skull('scarecrow', 0, 28, 0, -7, 1.3);
box('scarecrow', 'red', [-5.2, 35.4, -4.8], [5.2, 38.4, 5], [0, 0, -7], [0, 28, 0]);
box('scarecrow', 'red', [-5.6, 28, 3], [5.6, 36, 5.2], [0, 0, -7], [0, 28, 0]);
box('scarecrow', 'red2', [-2, 38.4, -1], [2, 42, 3], [-26, 0, -7], [0, 38.4, 0]);

// ------------------------------------------------------------------ the standing cage in which a prisoner is kept
offset = 255;
bone('pen', null, [0, 0, 0]);
box('pen', 'wood', [-11, 0, -11], [11, 2.4, 11]);
box('pen', 'wood', [-11.5, 27, -11.5], [11.5, 30, 11.5]);
for (const a of [-11, 8.6]) for (const b of [-11, 8.6]) {
  box('pen', 'wood', [a, 2, b], [a + 2.4, 27, b + 2.4]);
  box('pen', 'bone', [a + .7, 30, b + .7], [a + 1.7, 35, b + 1.7]);
}
for (const t of [-5, -1.7, 1.7, 5]) {
  box('pen', 'steel', [t - .45, 2, -10.4], [t + .45, 27, -9.5]);
  box('pen', 'steel', [t - .45, 2, 9.5], [t + .45, 27, 10.4]);
  box('pen', 'steel', [-10.4, 2, t - .45], [-9.5, 27, t + .45]);
  box('pen', 'steel', [9.5, 2, t - .45], [10.4, 27, t + .45]);
}
box('pen', 'steel', [-8.6, 14, -10.6], [8.6, 15.4, -9.4]);
box('pen', 'gold', [-2, 12.4, -11.6], [2, 16.4, -10.4]);
box('pen', 'black', [-.5, 13.2, -11.8], [.5, 15.4, -11.5]);
box('pen', 'rope', [-9, 2.4, 3], [-4, 3.2, 9]);
skull('pen', 0, 30, 0, 6);

// ------------------------------------------------------------------- blocks: a bed of sharpened stakes leaning outward
offset = 175;
bone('spikes', null, [0, 0, 0]);
box('spikes', 'wood', [-8, 0, -1.5], [8, 2.5, 1.5]);
box('spikes', 'wood', [-1.5, 0, -8], [1.5, 2.4, 8]);
for (const s of [-1, 1]) {
  for (const x of [-4.5, 2.5]) {
    box('spikes', 'wood', [x, 0, -1], [x + 2, 11, 1], [s * 45, 0, 0], [x + 1, 1, 0]);
    box('spikes', 'bone', [x + .5, 11, -.5], [x + 1.5, 14, .5], [s * 45, 0, 0], [x + 1, 1, 0]);
  }
  for (const z of [-2, 4]) {
    box('spikes', 'wood', [-1, 0, z * s - 1], [1, 11, z * s + 1], [0, 0, -s * 45], [0, 1, z * s]);
    box('spikes', 'bone', [-.5, 11, z * s - .5], [.5, 14, z * s + .5], [0, 0, -s * 45], [0, 1, z * s]);
  }
}
box('spikes', 'wood', [-1.2, 0, -1.2], [1.2, 11, 1.2]);
box('spikes', 'bone', [-.6, 11, -.6], [.6, 15, .6]);

// ----------------------------------------------------------------------------------------- blocks: a skull on a stake
offset = 200;
bone('pike', null, [0, 0, 0]);
box('pike', 'wood', [-1.2, 0, -1.2], [1.2, 19, 1.2]);
box('pike', 'wood', [-4, 0, -.8], [4, 1.8, .8], [0, 45, 0], [0, 0, 0]);
box('pike', 'wood', [-4, 0, -.8], [4, 1.8, .8], [0, -45, 0], [0, 0, 0]);
box('pike', 'black', [-1.8, 13, -1.8], [1.8, 15, 1.8]);
box('pike', 'wood', [-6, 14.5, -.6], [6, 16, .6]);
skull('pike', 0, 17, 0, 0);
box('pike', 'wood', [-.7, 24, -.7], [.7, 29, .7]);
box('pike', 'bone', [3.6, 9, -.5], [4.6, 14.5, .5]);
box('pike', 'bone', [-4.6, 10, -.5], [-3.6, 14.5, .5]);

// ------------------------------------------------------------------------ blocks: the sharpened head of a palisade log
offset = 225;
bone('stake', null, [0, 0, 0]);
box('stake', 'wood', [-6, 0, -6], [6, 5, 6]);
box('stake', 'wood', [-4, 5, -4], [4, 10, 4]);
box('stake', 'wood', [-2.5, 10, -2.5], [2.5, 14, 2.5]);
box('stake', 'bone', [-1, 14, -1], [1, 18, 1]);
box('stake', 'black', [-6.4, 1.5, -6.4], [6.4, 3, 6.4]);

// ------------------------------------------------------------------------------------------------------- the file
const texture = JSON.parse(fs.readFileSync(path.join(dir, 'goblin_gatherer.bbmodel'))).textures;
const keys = (name, amount, axis, shift) => [0, .75, 1.5, 2.25, 3].map(time => {
  const v = amount * Math.sin(time / 3 * Math.PI * 2 + shift), point = { x: 0, y: 0, z: 0 };
  point[axis] = +v.toFixed(2) || 0;
  return { channel: 'rotation', time, uuid: uid('campsway' + name + time), interpolation: 'catmullrom', data_points: [point] };
});
const animators = {
  [nodes.cage_body.uuid]: { name: 'cage_body', type: 'bone', keyframes: keys('cage', 4, 'z', 0) },
  [nodes.skulls_body.uuid]: { name: 'skulls_body', type: 'bone', keyframes: keys('skulls', 7, 'x', -1) },
};
fs.writeFileSync(path.join(dir, 'goblin_camp.bbmodel'), JSON.stringify({
  meta: { format_version: '4.10', model_format: 'free', box_uv: false }, name: 'goblin_camp', resolution: { width: 128, height: 128 },
  elements: cubes, outliner: roots, textures: texture,
  animations: [{ uuid: uid('campswayclip'), name: 'sway', loop: 'loop', length: 3, snapping: 20, animators }] }));
fs.copyFileSync(path.join(dir, 'goblin_camp.bbmodel'), path.join(__dirname, 'goblin', 'open_in_blockbench', 'goblin_camp.bbmodel'));
console.log('camp', cubes.length, 'cubes', roots.map(r => r.name).join(' '));
