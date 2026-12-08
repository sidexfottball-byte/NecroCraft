// The goblin's looks, as Blockbench "Generic" models with one painted pixel texture: node docs/art/goblin_model.js
// Three outfits on one body: a = gatherer (hood and sack), b = trap maker, c = tribe warrior. Not in the mod yet.
const fs = require('fs'), path = require('path'), crypto = require('crypto'), zlib = require('zlib');

const COLORS = {
  skin: '6f9c3f', dark: '547a2f', pink: 'b0705a', eye: 'ffd23c', black: '17120f', tooth: 'e9e0bd', cloth: '4d3b45',
  leather: '85562f', leather2: '5e3a20', red: '8f2f33', red2: '6d2128', sack: 'a47c42', gold: 'e0aa3c', steel: 'b7bdc6',
  wood: '8a6a3c', bone: 'ddd3b0', hair: '241d1a', glass: '7fd8e0', rope: 'c2a56b',
};

function goblin(kit) {
  const bones = [], cubes = [];
  const bone = (name, parent, origin, rotation) => bones.push({ name, parent, origin, rotation: rotation || [0, 0, 0] });
  const box = (b, color, from, to, rotation, origin) => cubes.push({ bone: b, color, from, to, rotation, origin });
  bone('root', null, [0, 0, 0]);
  bone('torso', 'root', [0, 10, 0], [-16, 0, 0]);
  bone('head', 'torso', [0, 17, -0.5], [14, 0, 0]);
  box('root', 'cloth', [-3.4, 7.2, -1.9], [3.4, 10.4, 1.9]);
  box('torso', 'skin', [-3.4, 10, -1.9], [3.4, 17, 1.9]);
  box('torso', 'leather2', [-3.9, 9.4, -2.4], [3.9, 11, 2.4]);
  box('torso', 'gold', [-1, 9.5, -2.7], [1, 10.9, -2.4]);
  // the head: broad, a heavy brow, big yellow eyes, a long nose and a wide mouth with two tusks
  box('head', 'skin', [-5, 16.6, -5], [5, 24, 3.5]);
  box('head', 'dark', [-5.2, 21.6, -5.7], [-0.7, 22.8, -4.9], [0, 0, -9], [-3, 22.2, -5.3]);
  box('head', 'dark', [0.7, 21.6, -5.7], [5.2, 22.8, -4.9], [0, 0, 9], [3, 22.2, -5.3]);
  for (const s of [-1, 1]) {
    box('head', 'eye', [s * 2.5 - 1.3, 19.8, -5.2], [s * 2.5 + 1.3, 21.5, -5]);
    box('head', 'black', [s * 1.9 - 0.45, 19.9, -5.3], [s * 1.9 + 0.45, 21.3, -5.2]);
    box('head', 'tooth', [s * 2.6 - 0.45, 17.6, -5.55], [s * 2.6 + 0.45, 19.1, -5.05]);
    const ear = s > 0 ? 'ear_right' : 'ear_left';
    bone(ear, 'head', [s * 5, 20.6, 0], [0, -26 * s, 17 * s]);
    const x = (a, b) => s > 0 ? [a, b] : [-b, -a];
    const seg = (color, a, b, y0, y1, z0, z1) => box(ear, color, [x(a, b)[0], y0, z0], [x(a, b)[1], y1, z1]);
    seg('skin', 5, 8.2, 18.9, 22.3, -0.6, 0.6);
    seg('skin', 8.2, 11.2, 19.7, 22.1, -0.45, 0.45);
    seg('dark', 11.2, 13.8, 20.6, 21.8, -0.3, 0.3);
    seg('pink', 5.2, 9.4, 19.7, 21.4, -0.75, -0.55);
  }
  box('head', 'skin', [-0.9, 18.9, -7.4], [0.9, 20.9, -5]);
  box('head', 'dark', [-0.7, 18.2, -8.7], [0.7, 19.8, -7.3]);
  box('head', 'black', [-3.3, 17.4, -5.12], [3.3, 18.3, -5]);
  for (const x of [-1.5, -0.4, 0.8]) box('head', 'tooth', [x, 17.95, -5.2], [x + 0.6, 18.35, -5.1]);
  box('head', 'dark', [-2.8, 15.9, -5.3], [2.8, 17.2, -2.6]);
  // long thin arms with big hands; bent legs with big bare feet
  for (const s of [1, -1]) {
    const side = s > 0 ? 'right' : 'left';
    const at = (b, color, x0, y0, z0, x1, y1, z1) => box(b, color, [s > 0 ? x0 : -x1, y0, z0], [s > 0 ? x1 : -x0, y1, z1]);
    bone('arm_' + side, 'torso', [s * 4.3, 15.8, 0], [24, 0, 13 * s]);
    bone('forearm_' + side, 'arm_' + side, [s * 4.5, 11.8, 0], [s > 0 ? 48 : 30, 0, 0]);
    at('arm_' + side, 'skin', 3.4, 11.6, -1.1, 5.6, 16.4, 1.1);
    at('forearm_' + side, 'skin', 3.6, 7.2, -0.95, 5.4, 12, 0.95);
    at('forearm_' + side, 'leather', 3.35, 8, -1.2, 5.65, 10.2, 1.2);
    at('forearm_' + side, 'skin', 3.2, 5, -1.4, 5.8, 7.4, 1.3);
    for (const z of [-1.25, -0.25, 0.75]) at('forearm_' + side, 'tooth', 3.5, 4.2, z, 4.1, 5.1, z + 0.5);
    bone('thigh_' + side, 'root', [s * 2.2, 8.2, 0], [34, 0, 8 * s]);
    bone('shin_' + side, 'thigh_' + side, [s * 2.4, 4.8, 0], [-58, 0, 0]);
    bone('foot_' + side, 'shin_' + side, [s * 2.4, 1.4, 0], [24, -9 * s, -8 * s]);
    at('thigh_' + side, 'cloth', 1, 4.6, -1.5, 3.8, 8.6, 1.5);
    at('shin_' + side, 'skin', 1.4, 1.2, -1.1, 3.4, 5, 1.1);
    at('foot_' + side, 'skin', 0.9, 0, -3.4, 3.9, 1.5, 1.3);
    for (const x of [1, 2.1, 3.2]) at('foot_' + side, 'tooth', x, 0, -4.1, x + 0.6, 0.8, -3.4);
  }
  const hand = 'forearm_right';
  if (kit === 'a') {
    // gatherer: a red hood pushed back, a leather strap, a dragged leather bag, empty hands: it only steals
    bones.find(b => b.name === 'arm_right').rotation = [20, 0, 22];
    bones.find(b => b.name === 'forearm_right').rotation = [14, 0, 0];
    box('head', 'red', [-5.4, 23.4, -3.4], [5.4, 25.2, 4.2]);
    box('head', 'red', [-5.4, 17, 3.5], [5.4, 23.6, 4.5]);
    for (const x of [-5.5, 4.7]) box('head', 'red2', [x, 22.2, -4.2], [x + 0.8, 24.4, 3.6]);
    box('head', 'red', [-2.4, 23, 4], [2.4, 26, 8], [-32, 0, 0], [0, 24, 4]);
    box('head', 'red2', [-1.2, 23.4, 7], [1.2, 25, 10.5], [-52, 0, 0], [0, 24, 7]);
    box('torso', 'red2', [-4, 15.6, -2.5], [4, 17.4, 2.5]);
    box('torso', 'leather', [-5, 12.8, -2.35], [5, 14.2, -1.9], [0, 0, 34], [0, 13.5, -2]);
    // The bag of a medieval gatherer, dragged along the ground by its neck: a soft leather sack with a flap, a gold
    // button, a patch and the loot sticking out. It hangs from the root, so that it can lag behind.
    bone('bag', 'root', [-6.5, 0, 8], [0, -14, 0]);
    box('bag', 'leather2', [-10.2, 0.8, 6.2], [-3.4, 2, 10.8]);
    box('bag', 'leather', [-11, 1.8, 5.4], [-2.6, 6.2, 11.6]);
    box('bag', 'leather', [-10.2, 2.4, 4.8], [-3.4, 5.6, 12.2]);
    box('bag', 'leather', [-10.2, 6, 6], [-3.4, 7.6, 11]);
    box('bag', 'leather2', [-9, 7.4, 6.6], [-4.6, 8.6, 10.4]);
    box('bag', 'rope', [-9.3, 8, 6.3], [-4.3, 8.8, 10.7]);
    box('bag', 'sack', [-9.6, 3, 12.1], [-6.4, 5.4, 12.4], [0, 0, 8], [-8, 4.2, 12.2]);
    box('bag', 'gold', [-6, 8.4, 7.4], [-4.6, 9.8, 8.8], [18, 30, 12], [-5.3, 9, 8.1]);
    box('bag', 'gold', [-8.6, 8.4, 8.8], [-7.4, 9.4, 10], [-14, -20, -8], [-8, 9, 9.4]);
    box('bag', 'steel', [-6.8, 8, 8.8], [-6, 12.4, 9.4], [10, 0, -22], [-6.4, 8.4, 9.1]);
    box('bag', 'bone', [-8.4, 8, 7], [-7.6, 11, 7.8], [-12, 0, 24], [-8, 8, 7.4]);
    // the flap turns about its edge away from the buckle
    bone('bag_flap', 'bag', [-6.8, 8.8, 9.2]);
    box('bag_flap', 'leather2', [-9.8, 8.8, 9.2], [-3.8, 9.5, 11.6]);
    box('bag_flap', 'leather2', [-9.4, 5.8, 11.9], [-4.2, 9.5, 12.5]);
    box('bag_flap', 'gold', [-7.4, 6.2, 12.5], [-6.2, 7.4, 12.8]);
    // the rope from the neck of the sack into the left fist
    bone('bag_strap', 'bag', [-8, 8, 6.8]);
    box('bag_strap', 'rope', [-8.5, 7.5, 2.8], [-7.5, 8.5, 6.8]);
    bones.find(b => b.name === 'arm_left').rotation = [-26, 0, -18];
    bones.find(b => b.name === 'forearm_left').rotation = [18, 0, 0];
    box('torso', 'leather', [3.4, 7.6, -1.4], [5, 10.2, 1.2]);
  } else if (kit === 'b') {
    // the wrench arm is held wide and low, so that the tool stays off the face
    bones.find(b => b.name === 'arm_right').rotation = [14, 0, 30];
    bones.find(b => b.name === 'forearm_right').rotation = [24, 0, 0];
    // trap maker: leather cap with brass goggles, apron, a frame on the back with a saw, rope and a jaw trap, a wrench
    box('head', 'leather', [-5.3, 23, -5.2], [5.3, 25, 3.8]);
    for (const x of [-5.4, 4.6]) box('head', 'leather2', [x, 18, -1.6], [x + 0.8, 23.2, 2.2]);
    box('head', 'leather2', [-5.45, 22.8, -5.45], [5.45, 23.6, 3.9]);
    for (const s of [-1, 1]) {
      box('head', 'gold', [s * 2.4 - 1.6, 22.7, -6.2], [s * 2.4 + 1.6, 25, -5.2]);
      box('head', 'glass', [s * 2.4 - 1, 23.2, -6.4], [s * 2.4 + 1, 24.5, -6.2]);
    }
    box('torso', 'leather', [-2.8, 10.8, -2.5], [2.8, 15.4, -1.9]);
    box('root', 'leather', [-3, 5.4, -2.5], [3, 9.6, -1.9]);
    box('root', 'steel', [-2.2, 7.6, -2.8], [-1.4, 10, -2.5]);
    box('root', 'wood', [1.2, 7.2, -2.8], [2, 10.4, -2.5]);
    for (const x of [-4, 3.2]) box('torso', 'wood', [x, 8.6, 2.4], [x + 0.8, 20.4, 3.2]);
    for (const y of [10, 14.4, 18.8]) box('torso', 'wood', [-4, y, 3], [4, y + 0.8, 3.8]);
    box('torso', 'leather2', [-3, 10.8, 3.4], [3, 14.4, 6.6]);
    box('torso', 'rope', [-3.4, 15.2, 3.4], [-0.2, 18.4, 5]);
    box('torso', 'black', [-2.4, 16.2, 4.9], [-1.2, 17.4, 5.1]);
    box('torso', 'steel', [0.8, 15, 3.8], [3.8, 18.6, 4.3]);
    for (let y = 15; y < 18.4; y += 1) box('torso', 'steel', [3.8, y, 3.85], [4.6, y + 0.5, 4.25]);
    box('torso', 'steel', [-3.6, 19.6, 3], [3.6, 20.4, 6]);
    for (let x = -3.4; x < 3.2; x += 1.3) box('torso', 'steel', [x, 20.4, 5.2], [x + 0.5, 21.6, 5.8]);
    box(hand, 'wood', [4, 5.5, -6], [5, 6.7, 2]);
    box(hand, 'steel', [3.2, 5.3, -8], [5.8, 6.9, -6]);
    for (const x of [3.2, 5]) box(hand, 'steel', [x, 5.3, -9.4], [x + 0.8, 6.9, -8]);
  } else if (kit === 'd') {
    // the king: a crown with a red stone, a fur mantle, a long red cape, a gold chain on a fat belly, a skull sceptre
    bones.find(b => b.name === 'arm_right').rotation = [6, 0, 34];
    box('head', 'gold', [-4.6, 23.8, -4.6], [4.6, 25.8, 3.2]);
    for (const x of [-4.6, -1, 2.6]) for (const z of [-4.6, 2.2]) box('head', 'gold', [x, 25.8, z], [x + 2, 28.2, z + 1]);
    for (const x of [-4.6, 3.6]) box('head', 'gold', [x, 25.8, -1.2], [x + 1, 28, 0.2]);
    box('head', 'red', [-1, 24.2, -5], [1, 25.8, -4.6]);
    box('torso', 'bone', [-5.4, 15, -3], [5.4, 17.6, 3.2]);
    for (const x of [-4.6, -2.2, 1.2, 3.8]) box('torso', 'hair', [x, 15.6, -3.2], [x + 0.8, 16.6, -3]);
    box('torso', 'skin', [-3.8, 10.4, -3.2], [3.8, 14.6, -1.9]);
    box('torso', 'gold', [-2.8, 13.8, -3.5], [2.8, 14.6, -3.2]);
    box('torso', 'gold', [-1.1, 11.8, -3.7], [1.1, 14, -3.2]);
    box('torso', 'red', [-5, 4, 3], [5, 16.6, 3.8], [9, 0, 0], [0, 16, 3]);
    box('torso', 'red2', [-5.4, 3, 3.3], [5.4, 5, 4.1], [9, 0, 0], [0, 16, 3]);
    box('root', 'red', [-2.2, 3.8, -2.5], [2.2, 9.8, -1.9]);
    box('root', 'gold', [-2.2, 3.8, -2.7], [2.2, 4.8, -2.4]);
    bone('scepter', hand, [4.5, 6.2, -0.5], [-30, 0, -46]);
    box('scepter', 'wood', [4, 1, -1], [5, 20, 0]);
    box('scepter', 'gold', [3.6, 19, -1.4], [5.4, 20.6, 0.4]);
    box('scepter', 'bone', [2.8, 20.6, -2], [6.2, 24, 1]);
    for (const x of [3.3, 4.9]) box('scepter', 'black', [x, 22, -2.15], [x + 0.9, 23, -2]);
    box('scepter', 'red', [3.9, 24, -1], [5.1, 25.6, 0.2]);
  } else if (kit === 'e') {
    // the defender: an iron pot of a helmet with horns, plates on the shoulders, a shield taller than the legs, a club
    box('head', 'steel', [-5.4, 22.6, -5.4], [5.4, 25.8, 4]);
    box('head', 'steel', [-0.7, 19.6, -5.9], [0.7, 22.6, -5.3]);
    for (const s of [-1, 1]) {
      box('head', 'bone', [s * 6.4 - 1, 23.4, -1.2], [s * 6.4 + 1, 25.2, 1]);
      box('head', 'bone', [s * 7.4 - 0.7, 25, -0.9], [s * 7.4 + 0.7, 28, 0.7]);
    }
    box('torso', 'steel', [-3.8, 11, -2.6], [3.8, 16.4, -1.9]);
    box('torso', 'leather2', [-3.8, 11, 1.9], [3.8, 16.4, 2.5]);
    for (const s of [-1, 1]) box('arm_' + (s > 0 ? 'right' : 'left'), 'steel', [s * 5 - 2, 14.2, -2], [s * 5 + 2, 17.2, 2]);
    box('root', 'leather2', [-3.6, 5.8, -2.4], [3.6, 9.8, -1.9]);
    box(hand, 'wood', [4, 5.6, -7], [5, 6.8, 2]);
    box(hand, 'wood', [3.3, 5, -10], [5.7, 7.4, -7]);
    for (const x of [2.7, 5.7]) box(hand, 'steel', [x, 5.8, -9], [x + 0.6, 6.6, -8]);
    bone('shield', 'forearm_left', [-4.5, 6.2, -0.5], [-38, 0, 13]);
    box('shield', 'wood', [-10, 0.5, -3.6], [1, 18, -2.4]);
    box('shield', 'steel', [-10.4, 17, -3.9], [1.4, 18.6, -2.2]);
    box('shield', 'steel', [-10.4, 0, -3.9], [1.4, 1.4, -2.2]);
    box('shield', 'steel', [-10.4, 8.4, -3.9], [1.4, 9.8, -3.4]);
    box('shield', 'bone', [-6.4, 10.4, -4.4], [-2.6, 14.4, -3.6]);
    for (const x of [-5.8, -4]) box('shield', 'black', [x, 12.2, -4.55], [x + 0.9, 13.2, -4.4]);
    box('shield', 'red', [-6, 3, -3.75], [-3, 7, -3.6]);
  } else if (kit === 'f') {
    // the shaman: an animal skull with feathers for a hat, painted face, a long robe, a staff with a stone, a hand drum
    bones.find(b => b.name === 'arm_right').rotation = [6, 0, 34];
    box('head', 'bone', [-4.6, 23.6, -5.6], [4.6, 26, 1]);
    box('head', 'bone', [-2, 22.4, -6.6], [2, 24.4, -5.4]);
    for (const x of [-3.2, 1.8]) box('head', 'black', [x, 24, -5.75], [x + 1.4, 25.2, -5.6]);
    for (const [x, color, tilt] of [[-4, 'red', 26], [-2, 'glass', 12], [0, 'red', 0], [2, 'gold', -12], [4, 'red', -26]])
      box('head', color, [x - 0.7, 25.6, 0.4], [x + 0.7, 31, 1.2], [-14, 0, tilt], [x, 25.6, 0.8]);
    for (const s of [-1, 1]) box('head', 'glass', [s * 3.9 - 0.4, 17.8, -5.14], [s * 3.9 + 0.4, 19.6, -5.02]);
    box('torso', 'red2', [-4, 10, -2.4], [4, 17.2, 2.4]);
    box('root', 'red2', [-3.8, 3.6, -2.6], [3.8, 10, 2.6]);
    box('root', 'gold', [-3.9, 3.6, -2.75], [3.9, 4.6, 2.75]);
    for (const x of [-2.6, -0.4, 1.8]) box('torso', 'tooth', [x, 14.2, -2.8], [x + 0.8, 15.8, -2.4]);
    bone('drum', 'root', [-3.5, 9, -3.4], [0, 20, 0]);
    box('drum', 'wood', [-6.4, 5.4, -5.6], [-1.4, 9.4, -2.6]);
    box('drum', 'tooth', [-6.6, 9.4, -5.8], [-1.2, 10, -2.4]);
    box('drum', 'rope', [-6.55, 6.8, -5.75], [-1.25, 7.6, -2.45]);
    bone('staff', hand, [4.5, 6.2, -0.5], [-30, 0, -46]);
    box('staff', 'wood', [4, -1, -1], [5, 24, 0]);
    box('staff', 'bone', [2.6, 22.4, -0.8], [3.8, 27, -0.2]);
    box('staff', 'bone', [5.2, 22.4, -0.8], [6.4, 27, -0.2]);
    box('staff', 'glass', [3.5, 24.4, -1.5], [5.5, 26.4, 0.5]);
    box('staff', 'red', [5, 19, -0.7], [6.6, 21.4, -0.3]);
  } else if (kit === 'g') {
    // the trader: a wide hat, gold spectacles, a waistcoat with a purse, a pack higher than they are, a lantern
    box('head', 'leather2', [-7.4, 23.4, -7], [7.4, 24.4, 6]);
    box('head', 'leather', [-4.4, 24.4, -4.4], [4.4, 28, 3.4]);
    box('head', 'red', [-4.5, 24.4, -4.5], [4.5, 25.6, 3.5]);
    for (const s of [-1, 1]) {
      box('head', 'gold', [s * 2.5 - 1.7, 19.5, -5.7], [s * 2.5 + 1.7, 19.9, -5.3]);
      box('head', 'gold', [s * 2.5 - 1.7, 21.5, -5.7], [s * 2.5 + 1.7, 21.9, -5.3]);
      for (const x of [-1.7, 1.3]) box('head', 'gold', [s * 2.5 + x, 19.9, -5.7], [s * 2.5 + x + 0.4, 21.5, -5.3]);
    }
    box('torso', 'red', [-3.9, 10.8, -2.4], [-1, 16.8, 2.4]);
    box('torso', 'red', [1, 10.8, -2.4], [3.9, 16.8, 2.4]);
    box('torso', 'gold', [1.6, 8.4, -3.8], [4, 10.8, -2.4]);
    box('torso', 'rope', [2.2, 10.8, -3.4], [3.4, 11.6, -2.6]);
    box('torso', 'wood', [-5.4, 9, 2.4], [5.4, 10, 8.6]);
    box('torso', 'leather', [-5, 10, 2.8], [5, 19, 8.2]);
    box('torso', 'leather2', [-5.2, 17.6, 2.6], [5.2, 19.4, 8.4]);
    box('torso', 'sack', [-5.8, 19.4, 3.4], [5.8, 22.4, 6.4]);
    box('torso', 'red2', [-5.6, 19.6, 6.4], [5.6, 22, 8.4]);
    for (const x of [-3.4, 3.2]) box('torso', 'rope', [x, 10, 2.7], [x + 0.6, 22.6, 8.5]);
    box('torso', 'steel', [-8, 12, 4], [-5, 15, 7]);
    box('torso', 'steel', [-8.4, 15, 4.4], [-4.8, 15.6, 6.6]);
    box('torso', 'gold', [5.2, 12.6, 4.2], [7.8, 16, 6.8]);
    box('torso', 'glass', [5.5, 13.2, 3.9], [7.5, 15.4, 4.2]);
    box('torso', 'wood', [3.6, 22.4, 5], [4.4, 28, 5.8], [0, 0, -14], [4, 22.4, 5.4]);
    box('torso', 'bone', [-3.6, 22.4, 4], [-1.4, 24.6, 6.2]);
  } else {
    // tribe warrior: topknot, war paint, a skull on one shoulder, teeth on a cord, loincloth, a round shield and a spear
    box('head', 'hair', [-1.4, 24, -2], [1.4, 25.4, 2]);
    box('head', 'rope', [-1, 25.4, -0.8], [1, 26.2, 1.2]);
    box('head', 'hair', [-1.3, 26.2, -0.9], [1.3, 29, 1.5], [-18, 0, 0], [0, 26.2, 0]);
    box('head', 'hair', [-0.8, 28, 1], [0.8, 29.6, 4], [24, 0, 0], [0, 29, 1]);
    for (const s of [-1, 1]) {
      box('head', 'red', [s * 3.9 - 0.4, 17.8, -5.14], [s * 3.9 + 0.4, 19.6, -5.02]);
      box('head', 'red', [s * 2.6 - 1.2, 23, -5.14], [s * 2.6 + 1.2, 23.6, -5.02]);
    }
    box('ear_left', 'gold', [-10.6, 18, -0.4], [-9.8, 19.9, 0.4]);
    // the spear arm is held wide, so that the shaft stays off the face
    bones.find(b => b.name === 'arm_right').rotation = [6, 0, 34];
    box('torso', 'leather2', [-3.8, 15.4, -2.4], [3.8, 16.2, 2.4]);
    for (const x of [-2.6, -1.1, 0.4, 1.9]) box('torso', 'tooth', [x, 14, -2.7], [x + 0.7, 15.6, -2.3]);
    box('arm_left', 'bone', [-7, 14.6, -2.2], [-3.2, 17.6, 2.2]);
    for (const z of [-1.4, 0.4]) box('arm_left', 'black', [-7.1, 15.6, z], [-6.9, 16.6, z + 1]);
    for (const z of [-1.6, 0.8]) box('arm_left', 'bone', [-6.4, 17.6, z], [-5.4, 19.4, z + 0.8]);
    box('root', 'red', [-2, 4.6, -2.4], [2, 9.8, -1.9]);
    box('root', 'red2', [-2.4, 5.2, 1.9], [2.4, 9.8, 2.4]);
    box('torso', 'wood', [-4.2, 10.2, 2.4], [4.2, 17, 3.2]);
    box('torso', 'wood', [-3, 9, 2.45], [3, 18.2, 3.15]);
    box('torso', 'steel', [-1.4, 12.2, 3.2], [1.4, 15, 4.2]);
    // the spear is a bone of its own, upright whatever the arm does; the animations turn it for a thrust
    bone('spear', hand, [4.5, 6.2, -0.5], [-38, 0, -32]);
    box('spear', 'wood', [4, 5.6, -1], [5, 22, 0]);
    box('spear', 'rope', [3.8, 21, -1.2], [5.2, 22.4, 0.2]);
    box('spear', 'steel', [3.4, 22.4, -0.8], [5.6, 24.4, -0.2]);
    box('spear', 'steel', [3.9, 24.4, -0.75], [5.1, 26.2, -0.25]);
    box('spear', 'red', [5, 19.4, -0.7], [6.6, 21, -0.3]);
  }
  // the bent legs leave the claws this far above the ground
  const down = p => p && [p[0], +(p[1] - 0.84).toFixed(2), p[2]];
  for (const b of bones) b.origin = down(b.origin);
  for (const c of cubes) { c.from = down(c.from); c.to = down(c.to); c.origin = down(c.origin || [0, 0, 0]); }
  return { bones, cubes };
}

// ------------------------------------------------------------------ one 128x128 texture: a speckled tile per colour
function pixels() {
  const names = Object.keys(COLORS), data = Buffer.alloc(128 * 128 * 4);
  names.forEach((name, i) => {
    const rgb = [0, 2, 4].map(k => parseInt(COLORS[name].substr(k, 2), 16));
    for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
      const h = (Math.imul(x * 73856093 ^ y * 19349663 ^ (i + 1) * 83492791, 1274126177) >>> 16) % 100;
      const flat = name === 'eye' || name === 'black' || name === 'glass';
      const k = flat ? 1 : h < 16 ? 0.86 : h < 30 ? 0.93 : h > 88 ? 1.08 : 1;
      const o = (((Math.floor(i / 8) * 16 + y) * 128) + (i % 8) * 16 + x) * 4;
      for (let c = 0; c < 3; c++) data[o + c] = Math.min(255, rgb[c] * k);
      data[o + 3] = 255;
    }
  });
  return data;
}
function png(data) {
  const table = Array.from({ length: 256 }, (_, n) => { for (let k = 0; k < 8; k++) n = n & 1 ? 0xedb88320 ^ (n >>> 1) : n >>> 1; return n >>> 0; });
  const crc = b => { let c = 0xffffffff; for (const v of b) c = table[(c ^ v) & 255] ^ (c >>> 8); return (c ^ 0xffffffff) >>> 0; };
  const chunk = (type, body) => {
    const head = Buffer.alloc(4), tail = Buffer.alloc(4), all = Buffer.concat([Buffer.from(type), body]);
    head.writeUInt32BE(body.length); tail.writeUInt32BE(crc(all));
    return Buffer.concat([head, all, tail]);
  };
  const header = Buffer.from([0, 0, 0, 128, 0, 0, 0, 128, 8, 6, 0, 0, 0]);
  const rows = Buffer.concat(Array.from({ length: 128 }, (_, y) => Buffer.concat([Buffer.from([0]), data.slice(y * 512, y * 512 + 512)])));
  return Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', header), chunk('IDAT', zlib.deflateSync(rows)), chunk('IEND', Buffer.alloc(0))]);
}

const uid = seed => crypto.createHash('md5').update(seed).digest('hex').replace(/(.{8})(.{4})(.{4})(.{4})(.{12})/, '$1-$2-$3-$4-$5');
function faces(c) {
  const i = Object.keys(COLORS).indexOf(c.color), tx = (i % 8) * 16, ty = Math.floor(i / 8) * 16;
  const [w, h, d] = [0, 1, 2].map(k => Math.min(16, Math.max(1, Math.round(c.to[k] - c.from[k]))));
  const rect = (a, b) => ({ uv: [tx, ty, tx + a, ty + b], texture: 0 });
  return { north: rect(w, h), south: rect(w, h), east: rect(d, h), west: rect(d, h), up: rect(w, d), down: rect(w, d) };
}

const out = path.join(__dirname, '..', '..', 'models', 'blockbench');
const image = 'data:image/png;base64,' + png(pixels()).toString('base64');
for (const [kit, label] of [['a', 'gatherer'], ['b', 'trapper'], ['c', 'warrior'], ['e', 'defender'], ['f', 'shaman'], ['g', 'trader']]) {
  const name = 'goblin_' + label, model = goblin(kit);
  const elements = model.cubes.map((c, i) => ({ name: c.color, uuid: uid(name + i), type: 'cube', box_uv: false,
    from: c.from, to: c.to, origin: c.origin || [0, 0, 0], rotation: c.rotation || [0, 0, 0], faces: faces(c) }));
  const nodes = {};
  for (const b of model.bones) {
    nodes[b.name] = { name: b.name, uuid: uid(name + b.name), origin: b.origin, rotation: b.rotation, isOpen: false, children: [] };
    if (b.parent) nodes[b.parent].children.push(nodes[b.name]);
  }
  model.cubes.forEach((c, i) => nodes[c.bone].children.push(elements[i].uuid));
  fs.writeFileSync(path.join(out, name + '.bbmodel'), JSON.stringify({
    meta: { format_version: '4.10', model_format: 'free', box_uv: false }, name, resolution: { width: 128, height: 128 },
    elements, outliner: [nodes.root], textures: [{ name: 'goblin.png', id: '0', uuid: uid('goblin-texture'), source: image }] }));
  console.log(name, elements.length, 'cubes', model.bones.length, 'bones');
}
