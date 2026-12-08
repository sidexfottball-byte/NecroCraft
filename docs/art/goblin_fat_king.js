// The fat goblin king: node docs/art/goblin_fat_king.js. Looks a and b were the concepts; c, the mix of them, is the one
// that goes on (goblin_fat_king_anim.js gives it its movements). Not in the mod yet. Palette and texture are the goblins' own (taken from goblin_model.js). The front is -z.
const fs = require('fs'), path = require('path'), crypto = require('crypto'), zlib = require('zlib');
const source = fs.readFileSync(path.join(__dirname, 'goblin_model.js'), 'utf8');
const part = (from, to) => source.slice(source.indexOf(from), source.indexOf(to));
const kit = new Function('fs', 'path', 'crypto', 'zlib', part('const COLORS', 'function goblin(kit)') +
  part('function pixels()', 'const out = ') + 'return { pixels, png, uid, faces };')(fs, path, crypto, zlib);

function king(look) {
  const bones = [], cubes = [];
  const bone = (name, parent, origin, rotation) => bones.push({ name, parent, origin, rotation: rotation || [0, 0, 0] });
  const box = (b, color, from, to, rotation, origin) => cubes.push({ bone: b, color, from, to, rotation, origin });
  // the same on both sides: x given for the right one
  const both = (b, color, x0, y0, z0, x1, y1, z1) => {
    box(b, color, [x0, y0, z0], [x1, y1, z1]);
    box(b, color, [-x1, y0, z0], [-x0, y1, z1]);
  };
  bone('root', null, [0, 0, 0]);
  // the whole body about its middle, for rolling
  bone('spin', 'root', [0, 16, 0]);
  bone('torso', 'spin', [0, 9, 0]);
  bone('head', 'torso', [0, 24, -2]);
  bone('jaw', 'head', [0, 27, -2]);

  // hips, loincloth and a belt that gave up long ago
  box('root', 'cloth', [-7, 5.5, -4.5], [7, 10, 5]);
  box('root', 'red', [-3, 2.5, -7], [3, 8.6, -6.2]);
  box('root', 'gold', [-3, 2.5, -7.3], [3, 3.6, -6.9]);
  // the belly: three layers far past the shoulders, so that it bulges like a barrel
  box('torso', 'skin', [-10.5, 9, -9], [10.5, 19, 7]);
  box('torso', 'skin', [-9, 8.2, -12], [9, 17.8, -9]);
  box('torso', 'skin', [-6.5, 9.2, -13.6], [6.5, 16, -12]);
  both('torso', 'dark', 10.5, 11, -6, 11.4, 17, 4);
  box('torso', 'skin', [-9, 19, -7.5], [9, 21, 6.5]);
  box('torso', 'skin', [-7.5, 21, -6], [7.5, 25, 6]);
  box('torso', 'dark', [-8, 20.4, -7.9], [8, 21.2, -7.4]);
  box('torso', 'black', [-0.9, 11, -13.75], [0.9, 12.8, -13.6]);
  box('torso', 'leather2', [-10.9, 8.4, -9.4], [10.9, 10, 7.4]);
  box('torso', 'leather2', [-9.4, 7.8, -12.4], [9.4, 9.4, -9.4]);
  box('torso', 'bone', [-2.4, 6.8, -14], [2.4, 10.6, -12.4]);
  both('torso', 'black', 0.6, 8.8, -14.15, 1.7, 9.9, -14);
  // head: no neck, three chins, small mean eyes, a huge mouth
  box('head', 'skin', [-6.5, 26.6, -8], [6.5, 34, 3]);
  box('head', 'black', [-5, 25.6, -8.05], [5, 27.4, -7]);
  box('head', 'dark', [-6.4, 31, -8.9], [-0.8, 32.4, -8], [0, 0, -11], [-3.5, 31.7, -8.4]);
  box('head', 'dark', [0.8, 31, -8.9], [6.4, 32.4, -8], [0, 0, 11], [3.5, 31.7, -8.4]);
  both('head', 'eye', 1.8, 29.4, -8.2, 3.8, 30.8, -8);
  both('head', 'black', 2.1, 29.5, -8.3, 2.9, 30.7, -8.2);
  box('head', 'skin', [-1.4, 27.8, -10], [1.4, 29.8, -8]);
  box('head', 'dark', [-1, 27.4, -11], [1, 28.8, -9.8]);
  both('head', 'skin', 4.2, 27.2, -8.8, 6.8, 29.4, -7);
  for (const x of [-3.6, -1.8, 1, 2.8]) box('head', 'tooth', [x, 26.4, -8.4], [x + 0.8, 27.5, -8]);
  // the lower jaw is a bone of its own: it has to open wide to swallow a goblin
  box('jaw', 'skin', [-6, 23.6, -9.2], [6, 26, -3]);
  box('jaw', 'red2', [-3.4, 25.9, -9], [3.4, 26.2, -4]);
  both('jaw', 'tooth', 3.6, 25.6, -9.5, 4.8, 28.2, -8.6);
  for (const x of [-2, -0.4, 1.2]) box('jaw', 'tooth', [x, 26, -9.35], [x + 0.8, 26.8, -8.9]);
  box('jaw', 'dark', [-5, 22.4, -8.4], [5, 23.6, -3]);
  box('torso', 'skin', [-6, 21.6, -7.4], [6, 23, -5.5]);
  for (const s of [-1, 1]) {
    const ear = s > 0 ? 'ear_right' : 'ear_left';
    bone(ear, 'head', [s * 6.5, 30, -1], [0, -24 * s, 14 * s]);
    const seg = (color, a, b, y0, y1, z0, z1) => box(ear, color, [s > 0 ? a : -b, y0, z0], [s > 0 ? b : -a, y1, z1]);
    seg('skin', 6.5, 10, 28, 32, -1.7, -0.3);
    seg('skin', 10, 13.4, 29, 31.8, -1.5, -0.5);
    seg('dark', 13.4, 16, 30.2, 31.4, -1.3, -0.7);
    seg('pink', 6.8, 11.4, 29, 31, -1.9, -1.7);
  }
  box('ear_right', 'gold', [11.4, 26.6, -1.4], [12.4, 29, -0.6]);
  // a crown too small for the head, worn crooked
  const tilt = [0, 0, -12], at = [1, 34, -2];
  box('head', 'gold', [-2.6, 33.8, -5], [4.2, 35.8, 1], tilt, at);
  for (const x of [-2.6, 0.1, 2.8]) for (const z of [-5, -0.4]) box('head', 'gold', [x, 35.8, z], [x + 1.4, 38, z + 1.4], tilt, at);
  box('head', 'red', [0, 34.2, -5.4], [1.6, 35.6, -5], tilt, at);

  // short fat legs, big bare feet
  for (const s of [1, -1]) {
    const side = s > 0 ? 'right' : 'left';
    const on = (b, color, x0, y0, z0, x1, y1, z1) => box(b, color, [s > 0 ? x0 : -x1, y0, z0], [s > 0 ? x1 : -x0, y1, z1]);
    bone('thigh_' + side, 'spin', [s * 4.6, 8, 0]);
    bone('shin_' + side, 'thigh_' + side, [s * 4.8, 4.6, 0]);
    bone('foot_' + side, 'shin_' + side, [s * 4.8, 1.8, 0], [0, -14 * s, 0]);
    on('thigh_' + side, 'cloth', 2, 4.4, -3, 7.6, 8, 3);
    on('shin_' + side, 'skin', 2.6, 1.6, -2.4, 7, 4.8, 2.4);
    on('foot_' + side, 'skin', 2, 0, -6, 8, 2.2, 2.6);
    for (const x of [2.2, 4.4, 6.6]) on('foot_' + side, 'tooth', x, 0, -7.2, x + 1.2, 1.2, -6);

    bone('arm_' + side, 'torso', [s * 9, 22.5, 0], [12, 0, 24 * s]);
    bone('forearm_' + side, 'arm_' + side, [s * 11, 15.5, 0], [30, 0, -6 * s]);
    on('arm_' + side, 'skin', 8, 15, -3, 13.6, 24, 3);
    on('forearm_' + side, 'skin', 8.6, 9, -2.6, 13.4, 16, 2.6);
    on('forearm_' + side, 'leather', 8.3, 10, -2.9, 13.7, 12.8, 2.9);
    on('forearm_' + side, 'skin', 8, 4.6, -3.2, 14, 9.4, 3);
    for (const z of [-2.8, -0.8, 1.2]) on('forearm_' + side, 'tooth', 8.8, 3.4, z, 9.8, 4.8, z + 1);
  }
  // what the right hand holds stands upright whatever the arm does
  bone('weapon', 'forearm_right', [11, 7, 0], [-42, 0, -18]);
  const w = (color, x0, y0, z0, x1, y1, z1) => box('weapon', color, [x0, y0, z0], [x1, y1, z1]);

  // spiked iron on the shoulders
  const plates = () => {
    for (const s of [1, -1]) {
      const arm = 'arm_' + (s > 0 ? 'right' : 'left');
      const on = (color, x0, y0, z0, x1, y1, z1) => box(arm, color, [s > 0 ? x0 : -x1, y0, z0], [s > 0 ? x1 : -x0, y1, z1]);
      on('steel', 7.4, 21.4, -4, 14.6, 25.4, 4);
      on('leather2', 7.2, 20.4, -4.2, 14.8, 21.6, 4.2);
      for (const x of [8.2, 11.6]) on('bone', x, 25.4, -1, x + 1.6, 29.4, 0.6);
    }
  };

  if (look !== 'b') {
    // the glutton: a stained bib, a giant fork, a cage on the back with the next meal in it
    box('torso', 'bone', [-5, 12.6, -14.1], [5, 17.6, -13.7]);
    box('torso', 'bone', [-4.6, 17.6, -12.6], [4.6, 19, -12.1]);
    box('torso', 'bone', [-4.2, 19, -9.6], [4.2, 20.6, -9.1]);
    box('torso', 'bone', [-3.8, 20.6, -8.4], [3.8, 24, -7.9]);
    box('torso', 'bone', [-5, 17.2, -14.1], [5, 17.8, -12.1]);
    box('torso', 'bone', [-4.6, 18.8, -12.6], [4.6, 19.4, -9.1]);
    for (const [x, y, a, b] of [[-3.6, 15, 2.2, 1.8], [1, 13.2, 2.6, 2.4], [2.6, 15.8, 1.2, 1.2], [-1.6, 12.8, 1.2, 1]])
      box('torso', 'red2', [x, y, -14.25], [x + a, y + b, -14.1]);
    both('torso', 'rope', 3.8, 23, -8.2, 4.6, 25.2, 0);
    w('wood', 10.3, -1, -0.7, 11.7, 32, 0.7);
    w('bone', 9.6, 20, -1.2, 12.4, 22.6, 1.2);
    w('steel', 7.4, 32, -0.8, 14.6, 34, 0.8);
    for (const x of [7.4, 10.4, 13.4]) w('steel', x, 34, -0.6, x + 1.2, 40, 0.6);
    for (const x of [7.4, 10.4, 13.4]) w('red', x, 38.6, -0.75, x + 1.2, 40.2, 0.75);
    bone('cage', 'torso', [0, 18, 7]);
    box('cage', 'wood', [-7, 15, 6], [7, 16.4, 15]);
    box('cage', 'wood', [-7, 29, 6], [7, 30.4, 15]);
    for (const x of [-7, -3.6, -0.6, 2.4, 5.8]) box('cage', 'wood', [x, 16.4, 14], [x + 1.2, 29, 15]);
    for (const z of [8, 11]) both('cage', 'wood', 5.8, 16.4, z, 7, 29, z + 1.2);
    // the next meal: a small goblin who knows it
    box('cage', 'cloth', [-2.6, 16.4, 8], [2.6, 20, 11.6]);
    box('cage', 'skin', [-3.2, 20, 7.6], [3.2, 25, 12.4]);
    both('cage', 'skin', 3.2, 21.6, 9.4, 6.6, 23.4, 10.2);
    both('cage', 'eye', 0.5, 22.2, 12.4, 2.3, 23.8, 12.6);
    both('cage', 'black', 0.9, 22.5, 12.6, 1.6, 23.4, 12.7);
    box('cage', 'black', [-1.2, 20.6, 12.4], [1.2, 21.4, 12.55]);
    both('cage', 'skin', 1.8, 19, 13, 3, 20.4, 15.4);
    both('torso', 'leather', 4.6, 14, 6, 6, 26, 6.6);
    if (look === 'c') {
      plates();
      // the one he has just taken out, in the left fist; shrunk to nothing except while eating or throwing
      bone('snack', 'forearm_left', [-11, 6, 0]);
      const n = (color, x0, y0, z0, x1, y1, z1) => box('snack', color, [x0, y0, z0], [x1, y1, z1]);
      n('cloth', -13.2, 1, -2, -8.8, 5, 2);
      n('skin', -14, 5, -2.8, -8, 10, 2.8);
      for (const x of [-17, -8]) n('skin', x, 7, -0.6, x + 3, 8.6, 0.6);
      for (const x of [-13, -10.6]) { n('eye', x, 7.4, -3, x + 1.6, 8.8, -2.8); n('black', x + 0.5, 7.6, -3.1, x + 1.1, 8.6, -3); }
      n('black', -12.2, 5.8, -2.95, -9.8, 6.6, -2.8);
      n('red', -14.4, 9, -3.2, -7.6, 11.4, 3.2);
      n('red', -13.4, 1.6, -2.3, -8.6, 4.4, 2.3);
      for (const x of [-13, -10.4]) n('skin', x, -2.2, -0.8, x + 1.4, 1, 0.8);
    }
  } else {
    // the warlord: spiked iron on the shoulders, skulls on a chain, a cleaver as big as a door, a torn cape
    plates();
    for (const [x, y, z] of [[-8.6, 16.4, -12.8], [-2, 14.6, -15.2], [4.6, 16.4, -12.8]]) {
      box('torso', 'bone', [x, y, z], [x + 4, y + 3.6, z + 1.6]);
      for (const dx of [0.6, 2.4]) box('torso', 'black', [x + dx, y + 1.6, z - 0.15], [x + dx + 1, y + 2.6, z]);
    }
    box('torso', 'rope', [-7.8, 21.4, -8.1], [7.8, 22.4, -7.4]);
    box('torso', 'red', [-8.6, 4, 7.6], [8.6, 24, 8.6], [8, 0, 0], [0, 24, 6]);
    for (const x of [-8.6, -3, 2.6]) box('torso', 'red2', [x, 1.4, 7.6], [x + 4, 4, 8.6], [8, 0, 0], [0, 24, 6]);
    both('head', 'red', 4.4, 29, -8.15, 5.4, 33, -8);
    w('wood', 10.2, 2, -0.8, 11.8, 14, 0.8);
    w('leather2', 10, 5.4, -1, 12, 8.8, 1);
    w('steel', 10.5, 14, -8, 11.5, 34, 2.4);
    w('black', 10.45, 14, 1, 11.55, 34, 2.5);
    w('bone', 10.4, 28, -1.6, 11.6, 30.4, 0.8);
    w('red', 10.4, 15, -8.2, 11.6, 22, -6);
  }
  return { bones, cubes };
}

const out = path.join(__dirname, 'goblin', 'fat_king');
fs.mkdirSync(out, { recursive: true });
const image = 'data:image/png;base64,' + kit.png(kit.pixels()).toString('base64');
for (const look of ['a', 'b', 'c']) {
  const name = look === 'c' ? 'fat_king' : 'fat_king_' + look, model = king(look);
  const elements = model.cubes.map((c, i) => ({ name: c.color, uuid: kit.uid(name + i), type: 'cube', box_uv: false,
    from: c.from, to: c.to, origin: c.origin || [0, 0, 0], rotation: c.rotation || [0, 0, 0], faces: kit.faces(c) }));
  const nodes = {};
  for (const b of model.bones) {
    nodes[b.name] = { name: b.name, uuid: kit.uid(name + b.name), origin: b.origin, rotation: b.rotation, isOpen: false, children: [] };
    if (b.parent) nodes[b.parent].children.push(nodes[b.name]);
  }
  model.cubes.forEach((c, i) => nodes[c.bone].children.push(elements[i].uuid));
  fs.writeFileSync(path.join(out, name + '.bbmodel'), JSON.stringify({
    meta: { format_version: '4.10', model_format: 'free', box_uv: false }, name, resolution: { width: 128, height: 128 },
    elements, outliner: [nodes.root], textures: [{ name: 'goblin.png', id: '0', uuid: kit.uid('goblin-texture'), source: image }] }));
  console.log(name, elements.length, 'cubes', model.bones.length, 'bones');
}
