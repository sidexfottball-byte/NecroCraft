// The furnishings of the goblin lair, one Blockbench file with the pieces standing in a row:
// node docs/art/goblin_lair.js (after goblin_model.js, whose painted texture it borrows)
// then node docs/art/export_goblins.js takes them into the game. Sizes are in pixels, 16 to a block.
const fs = require('fs'), path = require('path'), crypto = require('crypto');
const dir = path.join(__dirname, '..', '..', 'models', 'blockbench');
const uid = seed => crypto.createHash('md5').update(seed).digest('hex').replace(/(.{8})(.{4})(.{4})(.{4})(.{12})/, '$1-$2-$3-$4-$5');
const COLORS = ['skin', 'dark', 'pink', 'eye', 'black', 'tooth', 'cloth', 'leather', 'leather2', 'red', 'red2', 'sack', 'gold', 'steel', 'wood', 'bone', 'hair', 'glass', 'rope'];

const cubes = [], nodes = {}, roots = [];
let offset = 0;
function bone(name, parent, origin, rotation = [0, 0, 0]) {
  const at = [origin[0] + offset, origin[1], origin[2]];
  nodes[name] = { name, uuid: uid('lair' + name), origin: at, rotation, isOpen: false, children: [] };
  if (parent) nodes[parent].children.push(nodes[name]);
  else roots.push(nodes[name]);
}
function box(owner, color, from, to, rotation, origin) {
  const i = COLORS.indexOf(color), tx = (i % 8) * 16, ty = Math.floor(i / 8) * 16;
  const move = p => [+(p[0] + offset).toFixed(2), p[1], p[2]];
  const [w, h, d] = [0, 1, 2].map(k => Math.min(16, Math.max(1, Math.round(to[k] - from[k]))));
  const rect = (a, b) => ({ uv: [tx, ty, tx + a, ty + b], texture: 0 });
  const element = { name: color, uuid: uid('laircube' + cubes.length), type: 'cube', box_uv: false, from: move(from), to: move(to),
    origin: origin ? move(origin) : [0, 0, 0], rotation: rotation || [0, 0, 0],
    faces: { north: rect(w, h), south: rect(w, h), east: rect(d, h), west: rect(d, h), up: rect(w, d), down: rect(w, d) } };
  cubes.push(element);
  nodes[owner].children.push(element.uuid);
}
// a skull looking toward -z, its crown at y + 7
function skull(owner, x, y, z, tilt = 0) {
  const o = [x, y, z], r = [0, 0, tilt];
  const b = (color, x0, y0, z0, x1, y1, z1) => box(owner, color, [x + x0, y + y0, z + z0], [x + x1, y + y1, z + z1], r, o);
  b('bone', -3.5, 2, -3.5, 3.5, 7, 3.5);
  b('bone', -2.5, 0, -3.5, 2.5, 2, .5);
  for (const s of [-1, 1]) b('black', s * 1.7 - 1, 3.4, -3.7, s * 1.7 + 1, 5.4, -3.4);
  b('black', -.5, 2.2, -3.7, .5, 3.3, -3.4);
  for (const tx of [-1.9, -.5, .9]) b('tooth', tx, .8, -3.75, tx + 1, 2, -3.45);
}

// ------------------------------------------------------------ a skeleton hung by one wrist, swaying (origin: the hook)
bone('hanging', null, [0, 48, 0]);
box('hanging', 'steel', [-1, 46, -1], [1, 48, 1]);
for (let y = 40; y < 46; y += 2) box('hanging', 'steel', [-.5, y, -.5], [.5, y + 1.6, .5], [0, (y % 4) * 22, 0], [0, y, 0]);
bone('hanging_body', 'hanging', [0, 40, 0], [0, 0, 4]);
box('hanging_body', 'rope', [-1.3, 38.4, -1.3], [1.3, 40.4, 1.3]);
box('hanging_body', 'bone', [-.7, 30, -.7], [.7, 39, .7]);                        // the raised arm
box('hanging_body', 'bone', [-1.2, 29, -.8], [1.2, 31, .8]);
box('hanging_body', 'bone', [0, 28, -.7], [4.6, 29.4, .7]);                       // collar bones
box('hanging_body', 'bone', [4, 28, -.7], [9, 29.4, .7]);
skull('hanging_body', 4.6, 29.6, -.4, -24);
box('hanging_body', 'bone', [3.8, 17, -.6], [5.4, 28, 1]);                        // spine
for (const [y, w] of [[25.4, 4.6], [23.2, 5], [21, 4.4], [18.8, 3.4]]) {
  box('hanging_body', 'bone', [4.6 - w, y, -2.6], [4.6 + w, y + .9, -1.8]);
  for (const s of [-1, 1]) box('hanging_body', 'bone', [4.6 + s * w - .45, y, -2.4], [4.6 + s * w + .45, y + .9, .8]);
}
box('hanging_body', 'bone', [1.4, 14.6, -1.2], [7.8, 17.2, 1.4]);                 // pelvis
box('hanging_body', 'rope', [2.6, 12.6, -1.4], [4, 16, -.9], [0, 0, 10], [3.3, 15, -1]);
bone('hanging_arm', 'hanging_body', [8.8, 28.6, 0], [0, 0, -6]);
box('hanging_arm', 'bone', [8.2, 20, -.6], [9.4, 28.6, .6]);
box('hanging_arm', 'bone', [8.3, 11.6, -.5], [9.3, 19.8, .5]);
box('hanging_arm', 'bone', [7.9, 9.4, -.9], [9.7, 11.6, .9]);
for (const [s, x] of [['left', 2.6], ['right', 6.6]]) {
  bone('hanging_leg_' + s, 'hanging_body', [x, 15, 0], [s === 'left' ? 8 : -6, 0, 0]);
  box('hanging_leg_' + s, 'bone', [x - .75, 7.4, -.75], [x + .75, 15, .75]);
  box('hanging_leg_' + s, 'bone', [x - .6, .6, -.6], [x + .6, 7.2, .6]);
  box('hanging_leg_' + s, 'bone', [x - 1, 0, -2.6], [x + 1, 1, .8]);
}

// ------------------------------------------------------------------------------------------------- a heap of remains
offset = 40;
bone('bones', null, [0, 0, 0]);
box('bones', 'black', [-9, 0, -7], [9, .3, 8]);
skull('bones', -4, .2, -2, 8);
skull('bones', 4.5, .2, 3, -16);
skull('bones', .5, 3.6, 2, 22);
for (const [x, y, z, turn, len] of [[-7, .3, 3, 24, 11], [-1, .3, -6, -12, 12], [-3, 1.6, 3, 62, 10], [2, .3, -1, 96, 9], [-8, 1.2, -4, -48, 8], [0, 2.4, -1, 14, 10]]) {
  box('bones', 'bone', [x, y, z - .6], [x + len, y + 1.2, z + .6], [0, turn, 0], [x + len / 2, y, z]);
  for (const end of [x - .6, x + len - .6]) box('bones', 'bone', [end, y - .1, z - 1], [end + 1.2, y + 1.4, z + 1], [0, turn, 0], [x + len / 2, y, z]);
}
for (let i = 0; i < 4; i++) box('bones', 'bone', [3 + i * 1.8, .3, -6], [3.8 + i * 1.8, 5.5 - i * .5, -5.2], [-24, 0, -10], [3 + i * 1.8, .3, -5.6]);

// ------------------------------------------------------------------------------------------- the totem of the tribe
offset = 80;
bone('totem', null, [0, 0, 0]);
box('totem', 'leather2', [-4, 0, -4], [4, 3, 4]);
box('totem', 'wood', [-2, 0, -2], [2, 44, 2]);
for (const y of [8, 20, 31]) box('totem', 'rope', [-2.5, y, -2.5], [2.5, y + 2, 2.5]);
box('totem', 'wood', [-12, 33, -1.2], [12, 35.4, 1.2]);
for (const s of [-1, 1]) {
  box('totem', 'rope', [s * 10 - .4, 26, -.4], [s * 10 + .4, 33, .4]);
  skull('totem', s * 10, 19.4, 0, s * 10);
  box('totem', 'red', [s * 6 - 2, 24, -1.5], [s * 6 + 2, 33, -1.2]);
  box('totem', 'red2', [s * 6 - 1, 20, -1.45], [s * 6 + 1, 24, -1.25]);
  box('totem', 'bone', [s * 4.5 - 1, 48, -1], [s * 4.5 + 1, 54, 1], [0, 0, -s * 38], [s * 4, 48, 0]);
  box('totem', 'bone', [s * 8.6 - .8, 52, -.8], [s * 8.6 + .8, 58, .8], [0, 0, -s * 12], [s * 8.6, 52, 0]);
}
box('totem', 'bone', [-5, 42, -5], [5, 52, 4]);
box('totem', 'bone', [-3, 39, -5], [3, 42, 0]);
for (const s of [-1, 1]) box('totem', 'eye', [s * 2.4 - 1.3, 46, -5.2], [s * 2.4 + 1.3, 48.6, -5]);
box('totem', 'black', [-.8, 43, -5.2], [.8, 45, -5]);
for (const x of [-2.6, -.9, .8]) box('totem', 'tooth', [x, 40.6, -5.2], [x + 1.4, 42.4, -5]);
skull('totem', 0, 12, -3, -8);

// ------------------------------------------------------------------------------------- a rack with hides and hooks
offset = 120;
bone('rack', null, [0, 0, 0]);
for (const x of [-13, 11]) {
  box('rack', 'wood', [x, 0, -1], [x + 2, 28, 1]);
  box('rack', 'wood', [x - .5, 0, -5], [x + 2.5, 2, 5]);
  box('rack', 'bone', [x + .2, 28, -.6], [x + 1.8, 32, .6]);
}
box('rack', 'wood', [-15, 25, -.8], [15, 26.6, .8]);
box('rack', 'sack', [-10, 9, -.4], [-1, 25, .4]);
box('rack', 'leather', [-8, 6, -.45], [-3, 9, .45]);
for (const y of [12, 18]) box('rack', 'red2', [-8, y, -.55], [-3, y + 1, -.45]);
for (const x of [2, 6.4]) {
  box('rack', 'steel', [x, 21, -.3], [x + .6, 25, .3]);
  box('rack', 'red', [x - 1.2, 13, -1.4], [x + 1.8, 21, 1.4]);
  box('rack', 'bone', [x - .2, 10.4, -.4], [x + .8, 13, .4]);
}
box('rack', 'rope', [9.6, 18, -.3], [10.2, 25, .3]);
skull('rack', 9.9, 11.4, 0, 12);

// ------------------------------------------------------------------------------------------- the throne of the chief
offset = 160;
bone('throne', null, [0, 0, 0]);
box('throne', 'leather2', [-12, 0, -9], [12, 2, 9]);
box('throne', 'wood', [-9, 2, -6], [9, 7, 7]);
box('throne', 'red', [-7, 7, -6.4], [7, 9, 5]);
box('throne', 'wood', [-9, 7, 5], [9, 34, 8]);
box('throne', 'red', [-6, 10, 4.4], [6, 30, 5]);
box('throne', 'red2', [-3, 13, 4.2], [3, 27, 4.4]);
box('throne', 'gold', [-1.5, 18, 4], [1.5, 22, 4.2]);
for (const s of [-1, 1]) {
  box('throne', 'wood', [s * 9.5 - 1.8, 2, -6], [s * 9.5 + 1.8, 14, -3]);
  box('throne', 'wood', [s * 9.5 - 1.6, 13, -6], [s * 9.5 + 1.6, 15, 6]);
  skull('throne', s * 9.8, 15, -4.6, s * 6);
  box('throne', 'wood', [s * 9 - 1.2, 34, 5.4], [s * 9 + 1.2, 40, 7.6]);
  box('throne', 'bone', [s * 9 - .8, 40, 5.8], [s * 9 + .8, 47, 7.2]);
  box('throne', 'bone', [s * 5.5 - 1, 38, 5.5], [s * 5.5 + 1, 46, 7.5], [0, 0, -s * 42], [s * 4, 38, 6.5]);
  box('throne', 'tooth', [s * 10.6 - .7, 44, 5.8], [s * 10.6 + .7, 50, 7.2], [0, 0, -s * 10], [s * 10.6, 44, 6.5]);
  for (const y of [14, 22, 30]) box('throne', 'rope', [s * 9 - 1.4, y, 4.8], [s * 9 + 1.4, y + 1.4, 8.2]);
}
skull('throne', 0, 34, 6, 0);

// ------------------------------------------------------------------- the pot on its spit, which hangs over the fire
offset = 200;
bone('cauldron', null, [0, 0, 0]);
for (const s of [-1, 1]) {
  box('cauldron', 'wood', [s * 16 - 1, 0, -1], [s * 16 + 1, 33, 1]);
  box('cauldron', 'wood', [s * 17.4 - .7, 31, -.7], [s * 17.4 + .7, 38, .7], [0, 0, -s * 28], [s * 16, 31, 0]);
  box('cauldron', 'wood', [s * 14.6 - .7, 31, -.7], [s * 14.6 + .7, 38, .7], [0, 0, s * 28], [s * 16, 31, 0]);
  box('cauldron', 'rope', [s * 5.6 - .4, 25, -.4], [s * 5.6 + .4, 33, .4], [0, 0, s * 14], [s * 5.6, 25, 0]);
}
box('cauldron', 'wood', [-19, 32.4, -.8], [19, 34, .8]);
box('cauldron', 'black', [-4.5, 13, -4.5], [4.5, 15, 4.5]);
box('cauldron', 'black', [-6.5, 15, -6.5], [6.5, 23, 6.5]);
box('cauldron', 'steel', [-7.4, 23, -7.4], [7.4, 25, -5.8]);
box('cauldron', 'steel', [-7.4, 23, 5.8], [7.4, 25, 7.4]);
box('cauldron', 'steel', [-7.4, 23, -5.8], [-5.8, 25, 5.8]);
box('cauldron', 'steel', [5.8, 23, -5.8], [7.4, 25, 5.8]);
box('cauldron', 'skin', [-5.8, 23, -5.8], [5.8, 24, 5.8]);
box('cauldron', 'dark', [-3, 24, -2], [-.6, 25, .4]);
box('cauldron', 'dark', [1, 24, 1.4], [2.8, 24.8, 3.2]);
box('cauldron', 'bone', [1.6, 22, -2.8], [3, 30, -1.4], [18, 0, -22], [2.3, 24, -2]);
box('cauldron', 'bone', [.9, 29.4, -3.2], [3.7, 31, -1], [18, 0, -22], [2.3, 24, -2]);

// ----------------------------------------------------------------------------------------------- what has been taken
offset = 240;
bone('loot', null, [0, 0, 0]);
box('loot', 'gold', [-10, 0, -6], [9, 2, 7]);
box('loot', 'gold', [-7, 2, -4], [6, 4, 5]);
box('loot', 'gold', [-4, 4, -2], [3, 6, 3]);
for (const [x, y, z, t] of [[-12, 0, -3, 20], [8, 0, -9, -35], [-3, 0, -10, 10], [11, 0, 3, 55], [-6, 4, -4, 30], [4, 4, 2, -20], [0, 6, 0, 45], [-9, 2, 4, -10]])
  box('loot', 'gold', [x - 1.3, y, z - 1.3], [x + 1.3, y + .9, z + 1.3], [0, t, 0], [x, y, z]);
box('loot', 'sack', [3, 1, 1], [11, 10, 8], [0, -18, 0], [7, 1, 4]);
box('loot', 'rope', [5.2, 10, 2.8], [8.8, 11.4, 6.2], [0, -18, 0], [7, 1, 4]);
box('loot', 'sack', [5.8, 11.4, 3.4], [8.2, 13.4, 5.6], [0, -18, 0], [7, 1, 4]);
box('loot', 'steel', [-7, 3, -1], [-5.8, 18, -.2], [0, 0, 22], [-6.4, 3, -.6]);
box('loot', 'gold', [-8.8, 15, -1.4], [-4, 16.4, .2], [0, 0, 22], [-6.4, 3, -.6]);
box('loot', 'leather2', [-7, 16.4, -1], [-5.8, 20.6, -.2], [0, 0, 22], [-6.4, 3, -.6]);
box('loot', 'gold', [-1.4, 6, -2], [1.4, 7, .8]);
box('loot', 'gold', [-.5, 7, -1.1], [.5, 9.4, -.1]);
box('loot', 'gold', [-2, 9.4, -2.6], [2, 12.4, 1.4]);
box('loot', 'red', [-1.2, 12.4, -1.8], [1.2, 12.8, .6]);
box('loot', 'red', [3.4, 6, -4], [5.8, 8.4, -1.6], [20, 40, 0], [4.6, 7, -2.8]);
box('loot', 'glass', [-9, 2, -5], [-6.8, 4.2, -2.8], [0, 30, 25], [-8, 3, -4]);
skull('loot', 8, 0, -4, 18);

// ---------------------------------------------------------------------------------------------------- the war drum
offset = 280;
bone('drum', null, [0, 0, 0]);
for (const x of [-6, 6]) for (const z of [-6, 6]) box('drum', 'wood', [x - 1, 0, z - 1], [x + 1, 4, z + 1]);
box('drum', 'red', [-7.5, 3, -7.5], [7.5, 15, 7.5]);
box('drum', 'leather2', [-8, 3, -8], [8, 5, 8]);
box('drum', 'leather2', [-8, 13, -8], [8, 15, 8]);
box('drum', 'sack', [-7, 15, -7], [7, 16, 7]);
for (const x of [-5, 0, 5]) for (const s of [-1, 1]) box('drum', 'rope', [x - .4, 4.6, s * 7.7 - .3], [x + .4, 13.4, s * 7.7 + .3], [0, 0, s * (x ? x * 3 : 12)], [x, 9, s * 7.7]);
for (const z of [-5, 0, 5]) for (const s of [-1, 1]) box('drum', 'rope', [s * 7.7 - .3, 4.6, z - .4], [s * 7.7 + .3, 13.4, z + .4], [s * (z ? z * 3 : -12), 0, 0], [s * 7.7, 9, z]);
for (const s of [-1, 1]) {
  box('drum', 'bone', [s * 2 - .6, 16, -6], [s * 2 + .6, 17.2, 5], [0, s * 24, 0], [s * 2, 16, 0]);
  box('drum', 'bone', [s * 2 - 1.2, 16, -7.6], [s * 2 + 1.2, 18.2, -5.4], [0, s * 24, 0], [s * 2, 16, 0]);
}
skull('drum', 0, 5, -8.4, 0);

// ------------------------------------------------------------------------------------------------------- the file
const texture = JSON.parse(fs.readFileSync(path.join(dir, 'goblin_gatherer.bbmodel'))).textures;
const sway = name => {
  const keys = (amount, axis, shift) => [0, .75, 1.5, 2.25, 3].map(time => {
    const v = amount * Math.sin(time / 3 * Math.PI * 2 + shift), point = { x: 0, y: 0, z: 0 };
    point[axis] = +v.toFixed(2) || 0;
    return { channel: 'rotation', time, uuid: uid('sway' + name + axis + time + shift), interpolation: 'catmullrom', data_points: [point] };
  });
  return {
    [nodes.hanging_body.uuid]: { name: 'hanging_body', type: 'bone', keyframes: keys(6, 'z', 0) },
    [nodes.hanging_arm.uuid]: { name: 'hanging_arm', type: 'bone', keyframes: keys(9, 'z', -1.2) },
    [nodes.hanging_leg_left.uuid]: { name: 'hanging_leg_left', type: 'bone', keyframes: keys(7, 'x', -.8) },
    [nodes.hanging_leg_right.uuid]: { name: 'hanging_leg_right', type: 'bone', keyframes: keys(7, 'x', -2) },
  };
};
fs.writeFileSync(path.join(dir, 'goblin_lair.bbmodel'), JSON.stringify({
  meta: { format_version: '4.10', model_format: 'free', box_uv: false }, name: 'goblin_lair', resolution: { width: 128, height: 128 },
  elements: cubes, outliner: roots, textures: texture,
  animations: [{ uuid: uid('lairsway'), name: 'sway', loop: 'loop', length: 3, snapping: 20, animators: sway('lair') }] }));
fs.copyFileSync(path.join(dir, 'goblin_lair.bbmodel'), path.join(__dirname, 'goblin', 'open_in_blockbench', 'goblin_lair.bbmodel'));
console.log('lair', cubes.length, 'cubes', roots.map(r => r.name).join(' '));
