// The defences a tamed goblin builds, one Blockbench file with the six kinds standing in a row:
// node docs/art/goblin_traps.js (after goblin_model.js, whose painted texture it borrows)
// then node docs/art/export_goblins.js takes them into the game. Sizes are in pixels, 16 to a block.
const fs = require('fs'), path = require('path'), crypto = require('crypto');
const dir = path.join(__dirname, '..', '..', 'models', 'blockbench');
const uid = seed => crypto.createHash('md5').update(seed).digest('hex').replace(/(.{8})(.{4})(.{4})(.{4})(.{12})/, '$1-$2-$3-$4-$5');
const COLORS = ['skin', 'dark', 'pink', 'eye', 'black', 'tooth', 'cloth', 'leather', 'leather2', 'red', 'red2', 'sack', 'gold', 'steel', 'wood', 'bone', 'hair', 'glass', 'rope'];

const cubes = [], nodes = {}, roots = [], animations = [];
let offset = 0;
function bone(name, parent, origin) {
  nodes[name] = { name, uuid: uid('trap' + name), origin: [origin[0] + offset, origin[1], origin[2]], rotation: [0, 0, 0], isOpen: false, children: [] };
  if (parent) nodes[parent].children.push(nodes[name]);
  else roots.push(nodes[name]);
}
function box(owner, color, from, to, rotation, origin) {
  const i = COLORS.indexOf(color), tx = (i % 8) * 16, ty = Math.floor(i / 8) * 16;
  const move = p => [+(p[0] + offset).toFixed(2), p[1], p[2]];
  const [w, h, d] = [0, 1, 2].map(k => Math.min(16, Math.max(1, Math.round(to[k] - from[k]))));
  const rect = (a, b) => ({ uv: [tx, ty, tx + a, ty + b], texture: 0 });
  const element = { name: color, uuid: uid('trapcube' + cubes.length), type: 'cube', box_uv: false, from: move(from), to: move(to),
    origin: origin ? move(origin) : [0, 0, 0], rotation: rotation || [0, 0, 0],
    faces: { north: rect(w, h), south: rect(w, h), east: rect(d, h), west: rect(d, h), up: rect(w, d), down: rect(w, d) } };
  cubes.push(element);
  nodes[owner].children.push(element.uuid);
}
// The motion of one kind: keys are [time, x, y, z] on its moving bone.
function motion(kind, length, channel, keys) {
  const target = nodes[kind + '_move'];
  animations.push({ uuid: uid('go' + kind), name: 'go_' + kind, loop: 'hold', length, snapping: 20, animators: { [target.uuid]: {
    name: target.name, type: 'bone', keyframes: keys.map(([time, x, y, z]) => ({ channel, time, uuid: uid(kind + channel + time),
      interpolation: 'linear', data_points: [{ x, y, z }] })) } } });
}
function start(kind, at, pivot = [0, 0, 0]) {
  offset = at;
  bone(kind, null, [0, 0, 0]);
  bone(kind + '_move', kind, pivot);
}

// ------------------------------------------------------------------------------------- spikes that drive up out of a plate
start('spikes', 0);
box('spikes', 'wood', [-8, 0, -8], [8, 1, -6]);
box('spikes', 'wood', [-8, 0, 6], [8, 1, 8]);
box('spikes', 'wood', [-8, 0, -6], [-6, 1, 6]);
box('spikes', 'wood', [6, 0, -6], [8, 1, 6]);
box('spikes', 'leather2', [-6, 0, -6], [6, .6, 6]);
for (const x of [-4, 0, 4]) for (const z of [-4, 0, 4]) {
  box('spikes', 'black', [x - 1, .6, z - 1], [x + 1, .8, z + 1]);
  box('spikes_move', 'steel', [x - .7, -5, z - .7], [x + .7, .4, z + .7]);
  box('spikes_move', 'steel', [x - .35, .4, z - .35], [x + .35, 2.4, z + .35]);
}
motion('spikes', 1.4, 'position', [[0, 0, 0, 0], [.08, 0, 8, 0], [1, 0, 8, 0], [1.4, 0, 0, 0]]);

// ---------------------------------------------------------------------------------------- a pit of embers that flares up
start('fire', 32);
for (const [x, z] of [[-6, -2], [-6, 2], [6, -2], [6, 2], [-2, -6], [2, -6], [-2, 6], [2, 6], [-5, -5], [5, -5], [-5, 5], [5, 5]])
  box('fire', 'steel', [x - 1.8, 0, z - 1.8], [x + 1.8, 2.4, z + 1.8]);
box('fire', 'black', [-5, 0, -5], [5, 1, 5]);
for (const turn of [20, -35, 80]) box('fire', 'wood', [-5, 1, -1], [5, 2.6, 1], [0, turn, 0], [0, 1, 0]);
for (const [x, z] of [[-2, 1], [2, -2], [1, 3], [-3, -2]]) box('fire', 'red', [x - 1, 1, z - 1], [x + 1, 2.2, z + 1]);
for (const [x, z, tall] of [[-3, -1, 9], [0, 1, 13], [3, 0, 10], [0, -3, 8], [-1, 4, 7]]) {
  box('fire_move', 'red', [x - 1.4, -tall - 1, z - 1.4], [x + 1.4, -tall * .45, z + 1.4], [0, 45, 0], [x, 0, z]);
  box('fire_move', 'gold', [x - .9, -tall * .6, z - .9], [x + .9, -1, z + .9], [0, 45, 0], [x, 0, z]);
  box('fire_move', 'eye', [x - .4, -2, z - .4], [x + .4, 0, z + .4]);
}
motion('fire', 1.2, 'position', [[0, 0, 0, 0], [.15, 0, 17, 0], [.35, 0, 14, 0], [.55, 0, 18, 0], [.8, 0, 13, 0], [1.2, 0, 0, 0]]);

// ----------------------------------------------------------------------------------- a net that leaps up round the feet
start('net', 64);
for (const x of [-7, 7]) for (const z of [-7, 7]) box('net', 'wood', [x - 1, 0, z - 1], [x + 1, 3, z + 1]);
for (let i = -6; i <= 6; i += 3) {
  box('net_move', 'rope', [i - .35, .3, -7], [i + .35, 1, 7]);
  box('net_move', 'rope', [-7, .35, i - .35], [7, .95, i + .35]);
}
for (const x of [-7, 7]) for (const z of [-7, 7]) box('net_move', 'steel', [x - .8, .2, z - .8], [x + .8, 1.6, z + .8]);
motion('net', 3, 'position', [[0, 0, 0, 0], [.15, 0, 17, 0], [.35, 0, 11, 0], [2.4, 0, 11, 0], [3, 0, 0, 0]]);

// ----------------------------------------------------------------------------------- a keg of powder half dug into earth
start('bomb', 96);
box('bomb', 'leather2', [-6, 0, -6], [6, .8, 6]);
box('bomb_move', 'wood', [-4, 0, -4], [4, 5, 4]);
box('bomb_move', 'wood', [-3, 5, -3], [3, 6, 3]);
box('bomb_move', 'steel', [-4.4, 1, -4.4], [4.4, 2, 4.4]);
box('bomb_move', 'steel', [-4.4, 3.6, -4.4], [4.4, 4.6, 4.4]);
box('bomb_move', 'red', [-1.6, 2, -4.7], [1.6, 3.6, -4.3]);
box('bomb_move', 'rope', [-.4, 6, -.4], [.4, 8.4, .4], [0, 0, -22], [0, 6, 0]);
box('bomb_move', 'eye', [.4, 8.2, -.6], [1.6, 9.4, .6]);
motion('bomb', .2, 'scale', [[0, 1, 1, 1], [.05, 0, 0, 0], [.2, 0, 0, 0]]);

// -------------------------------------------------------------------------------- a sprung board that flings into the air
start('spring', 128, [0, 1.4, 7]);
box('spring', 'wood', [-7, 0, -7], [-5, 1.4, 7]);
box('spring', 'wood', [5, 0, -7], [7, 1.4, 7]);
box('spring', 'steel', [-7.4, .6, 6], [7.4, 2, 8]);
for (let i = 0; i < 3; i++) box('spring', 'steel', [-2.4, .2 + i * .5, -3 + i], [2.4, .6 + i * .5, 2 + i]);
box('spring_move', 'wood', [-6, 1.6, -7], [6, 2.8, 7]);
for (const z of [-5, -1, 3]) box('spring_move', 'leather2', [-6.2, 2.8, z], [6.2, 3.1, z + 1.4]);
box('spring_move', 'red', [-2, 3.1, -3], [2, 3.3, 1]);
motion('spring', .8, 'rotation', [[0, 0, 0, 0], [.08, -68, 0, 0], [.35, -68, 0, 0], [.8, 0, 0, 0]]);

// ------------------------------------------------------------------------------------------- a post that spits darts
start('darts', 160, [0, 21, 0]);
box('darts', 'leather2', [-4, 0, -4], [4, 2, 4]);
box('darts', 'wood', [-1.5, 2, -1.5], [1.5, 19, 1.5]);
for (const y of [6, 13]) box('darts', 'rope', [-2, y, -2], [2, y + 1.6, 2]);
for (const s of [-1, 1]) box('darts', 'wood', [s * 2.6 - .8, 0, -.8], [s * 2.6 + .8, 8, .8], [0, 0, s * 24], [s * 1.5, 8, 0]);
box('darts_move', 'wood', [-2.5, 19, -6], [2.5, 23, 4]);
box('darts_move', 'black', [-1, 20, -6.3], [1, 22, -6]);
box('darts_move', 'steel', [-.3, 20.7, -9], [.3, 21.3, -6]);
for (const s of [-1, 1]) {
  box('darts_move', 'bone', [s * 2.5 - .5, 20.5, -4.6], [s * 2.5 + 5 * s + .5, 21.7, -3.4], [0, s * 22, 0], [s * 2.5, 21, -4]);
  box('darts_move', 'rope', [s * 3.8 - .2, 20.9, -3], [s * 3.8 + .2, 21.3, 3], [0, -s * 34, 0], [s * 3.8, 21, 0]);
}
box('darts_move', 'bone', [-2.6, 23, -2], [2.6, 27, 2.6]);
for (const s of [-1, 1]) box('darts_move', 'black', [s * 1.2 - .8, 24.4, -2.2], [s * 1.2 + .8, 25.8, -2]);
box('darts_move', 'red', [-.6, 27, -1], [.6, 30, 3]);
motion('darts', .5, 'position', [[0, 0, 0, 0], [.06, 0, 0, 3], [.5, 0, 0, 0]]);

// ------------------------------------------------------------------------------------------------------- the file
const texture = JSON.parse(fs.readFileSync(path.join(dir, 'goblin_gatherer.bbmodel'))).textures;
fs.writeFileSync(path.join(dir, 'goblin_traps.bbmodel'), JSON.stringify({
  meta: { format_version: '4.10', model_format: 'free', box_uv: false }, name: 'goblin_traps', resolution: { width: 128, height: 128 },
  elements: cubes, outliner: roots, textures: texture, animations }));
fs.copyFileSync(path.join(dir, 'goblin_traps.bbmodel'), path.join(__dirname, 'goblin', 'open_in_blockbench', 'goblin_traps.bbmodel'));
console.log('traps', cubes.length, 'cubes', roots.map(r => r.name).join(' '));
