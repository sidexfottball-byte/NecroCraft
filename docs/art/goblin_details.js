// Adds fine detail to the goblins' Blockbench models WITHOUT touching their poses or animations: every cube added here is
// named "dtl_*" and is thrown away and rebuilt on each run, so the hand-made animations in the files stay.
//   node docs/art/goblin_details.js; node docs/art/export_goblins.js
const fs = require('fs'), path = require('path'), crypto = require('crypto'), zlib = require('zlib');
const dir = path.join(__dirname, '..', '..', 'models', 'blockbench');

// the colours of goblin_model.js, then the new ones; the texture is rebuilt with all of them
const COLORS = {
  skin: '6f9c3f', dark: '547a2f', pink: 'b0705a', eye: 'ffd23c', black: '17120f', tooth: 'e9e0bd', cloth: '4d3b45',
  leather: '85562f', leather2: '5e3a20', red: '8f2f33', red2: '6d2128', sack: 'a47c42', gold: 'e0aa3c', steel: 'b7bdc6',
  wood: '8a6a3c', bone: 'ddd3b0', hair: '241d1a', glass: '7fd8e0', rope: 'c2a56b',
  skin2: '86b04c', skin3: '4a6a28', scar: '9a6a4c', bronze: 'b5803a', iron: '6c7078', iron2: '464a52', rust: '7a4a2a',
  paintw: 'e8e0c8', paintr: 'b02a2a', paintb: '2a5a9c', feather: 'c04b2a', feather2: '2e8b57', bead: 'd9a441',
  purple: '5a3a7a', purple2: '7a52a0', glowg: '9aff6a', fur: '8a7a5a', fur2: '6a5a40', mail: '8a909a', mail2: '5e646e',
};
const uid = seed => crypto.createHash('md5').update(seed).digest('hex').replace(/(.{8})(.{4})(.{4})(.{4})(.{12})/, '$1-$2-$3-$4-$5');

function pixels() {
  const names = Object.keys(COLORS), data = Buffer.alloc(128 * 128 * 4);
  names.forEach((name, i) => {
    const rgb = [0, 2, 4].map(k => parseInt(COLORS[name].substr(k, 2), 16));
    for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
      const h = (Math.imul(x * 73856093 ^ y * 19349663 ^ (i + 1) * 83492791, 1274126177) >>> 16) % 100;
      const flat = name === 'eye' || name === 'black' || name === 'glass' || name === 'glowg';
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
const image = 'data:image/png;base64,' + png(pixels()).toString('base64');

function faces(c) {
  const i = Object.keys(COLORS).indexOf(c.color), tx = (i % 8) * 16, ty = Math.floor(i / 8) * 16;
  const [w, h, d] = [0, 1, 2].map(k => Math.min(16, Math.max(1, Math.round(c.to[k] - c.from[k]))));
  const rect = (a, b) => ({ uv: [tx, ty, tx + a, ty + b], texture: 0 });
  return { north: rect(w, h), south: rect(w, h), east: rect(d, h), west: rect(d, h), up: rect(w, d), down: rect(w, d) };
}

// ------------------------------------------------------------------------------------------------ the details
// coordinates are those of goblin_model.js (the models were lowered by 0.84 afterwards, done here)
function details(kit) {
  const list = [];
  const box = (bone, color, from, to, rotation, origin) => list.push({ bone, color, from, to, rotation, origin });
  const mirror = (fn) => { for (const s of [1, -1]) fn(s); };
  const side = s => s > 0 ? 'right' : 'left';
  const at = (s, b, color, x0, y0, z0, x1, y1, z1) => box(b, color, [s > 0 ? x0 : -x1, y0, z0], [s > 0 ? x1 : -x0, y1, z1]);

  // ---- the face: a face has to be read from a distance
  box('head', 'dark', [-2, 23.1, -5.08], [2, 23.5, -5.0]);
  box('head', 'dark', [-1.4, 22.5, -5.08], [1.4, 22.8, -5.0]);
  box('head', 'scar', [2.7, 20.4, -5.14], [3.2, 23.7, -5.0], [0, 0, 14], [2.9, 22, -5.1]);
  box('head', 'scar', [2.3, 21.6, -5.13], [4.1, 22, -5.0], [0, 0, 14], [3.2, 21.8, -5.1]);
  mirror(s => {
    at(s, 'head', 'black', 0.2, 19.1, -7.5, 0.65, 19.55, -7.2);
    at(s, 'head', 'skin2', 3.3, 18.3, -5.12, 4.9, 19.1, -5.0);
    at(s, 'head', 'skin3', 3.5, 20.8, -5.12, 4.9, 21.2, -5.0);
    at(s, 'head', 'tooth', 1.3, 16.6, -5.4, 1.85, 17.9, -5.3);
    at(s, 'head', 'black', 0.9, 19.7, -5.36, 1.2, 21.5, -5.3);
    at(s, 'head', 'skin2', 2, 16.8, -5.32, 3.4, 17.4, -4.9);
  });
  box('head', 'dark', [-0.8, 15.5, -5.7], [0.8, 16.4, -5.2]);
  box('head', 'skin3', [3.2, 19.5, -5.14], [3.8, 20.1, -5.0]);
  box('head', 'skin3', [-4.4, 20.2, -5.14], [-3.9, 20.7, -5.0]);
  box('head', 'skin2', [-4.8, 23.6, -3.5], [4.8, 24, 3.2]);
  box('head', 'skin3', [-5.05, 17, 1.5], [-4.95, 21, 3.4]);
  box('ear_right', 'gold', [9.6, 18.4, -0.5], [10.4, 20.4, 0.5]);
  box('ear_right', 'bead', [9.9, 17.6, -0.3], [10.1, 18.4, 0.3]);
  box('ear_left', 'black', [-11.4, 21.2, -0.5], [-10.4, 22, 0.5]);

  // ---- the body: ribs, collarbones and a spine, because a goblin is lean
  for (const y of [11.6, 12.7, 13.8]) box('torso', 'skin3', [-2.9 + (y - 11.6) * 0.15, y, -2.0], [2.9 - (y - 11.6) * 0.15, y + 0.28, -1.92]);
  box('torso', 'skin3', [-0.2, 11, -2.0], [0.2, 15.2, -1.92]);
  mirror(s => {
    at(s, 'torso', 'skin2', 0.3, 16.1, -2.05, 3.2, 16.7, -1.9);
    at(s, 'torso', 'skin2', 3, 15.8, -1.4, 4.4, 16.8, 1.4);
    at(s, 'torso', 'skin3', 0.9, 12.2, -2.05, 2.6, 12.55, -1.95);
  });
  for (const y of [11.2, 12.8, 14.4, 16]) box('torso', 'skin2', [-0.55, y, 1.9], [0.55, y + 0.8, 2.3]);
  box('torso', 'skin3', [-3.2, 10.6, 1.9], [-0.9, 15.8, 2.0]);
  box('torso', 'skin3', [0.9, 10.6, 1.9], [3.2, 15.8, 2.0]);
  // belt buckle and a hanging rag of cloth behind
  box('torso', 'bronze', [-1.3, 9.7, -2.75], [1.3, 10.8, -2.45]);
  box('torso', 'iron2', [-0.6, 10, -2.8], [0.6, 10.5, -2.7]);
  for (const [x, len] of [[-2.2, 5.2], [-0.8, 6.4], [0.6, 4.6], [1.8, 5.8]]) box('root', 'cloth', [x, 8.6 - len, 2.1], [x + 1.2, 8.6, 2.5]);
  box('root', 'leather2', [-2.6, 8.4, 2.0], [2.6, 9.2, 2.6]);
  box('root', 'cloth', [-3.5, 8.4, -2.0], [-2.2, 4.8, -1.9]);
  box('root', 'cloth', [2.2, 8.4, -2.0], [3.5, 5.6, -1.9]);

  // ---- the limbs: knobby joints, wrapped wrists and fingers with claws, toes with claws
  mirror(s => {
    const a = 'arm_' + side(s), f = 'forearm_' + side(s), t = 'thigh_' + side(s), sh = 'shin_' + side(s), ft = 'foot_' + side(s);
    at(s, a, 'skin2', 3.2, 15.4, -1.4, 5.8, 16.8, 1.4);
    at(s, a, 'skin3', 3.55, 12.4, -1.15, 5.65, 12.9, 1.15);
    at(s, a, 'skin3', 3.55, 14.2, -1.15, 5.65, 14.5, 1.15);
    at(s, f, 'skin2', 5.2, 11.1, -0.9, 5.9, 12.3, 0.9);
    at(s, f, 'rope', 3.3, 6.6, -1.35, 5.7, 7.5, 1.4);
    at(s, f, 'skin3', 3.65, 8.6, -1.0, 5.35, 9, 1.0);
    for (const z of [-1.3, -0.35, 0.6]) {
      at(s, f, 'skin2', 3.5, 3.5, z, 4.5, 5.1, z + 0.75);
      at(s, f, 'tooth', 3.6, 3.0, z + 0.1, 4.3, 3.6, z + 0.6);
    }
    at(s, f, 'skin2', 5.5, 4.4, -0.9, 6.3, 6.4, -0.1);
    at(s, f, 'tooth', 5.8, 4, -0.8, 6.2, 4.5, -0.2);
    at(s, t, 'skin2', 0.9, 7.4, -1.6, 3.9, 8.4, 1.6);
    at(s, t, 'cloth', 1, 5.6, -1.6, 3.8, 6.4, 1.6);
    at(s, sh, 'skin2', 1.3, 4.2, -1.55, 3.5, 5.4, -0.8);
    at(s, sh, 'leather2', 1.3, 1.5, -1.2, 3.5, 2.5, 1.2);
    at(s, sh, 'skin3', 1.55, 2.6, -1.15, 3.25, 4, -0.9);
    at(s, ft, 'tooth', 1.7, 0.2, 1.3, 2.5, 1.3, 2.1);
    for (const x of [1, 2.1, 3.2]) at(s, ft, 'skin2', x, 0, -3.5, x + 0.7, 0.9, -2.9);
    at(s, ft, 'skin3', 1.2, 1.4, -2.4, 3.6, 1.8, 0.6);
  });

  // ---- the kits
  if (kit === 'a') { // gatherer
    box('head', 'red2', [-5.55, 23.2, -3.6], [5.55, 23.7, 4.3]);
    box('head', 'feather', [3.6, 24.6, 1.6], [4.4, 29.6, 2.4], [-14, 0, 12], [4, 24.6, 2]);
    box('head', 'feather2', [3.9, 25, 1.7], [4.2, 29, 2.3], [-14, 0, 12], [4, 24.6, 2]);
    box('head', 'bead', [3.6, 24.3, 1.5], [4.4, 25, 2.5]);
    for (const [x, y] of [[-1.6, 0], [-0.2, 1], [1.2, 0.4], [2.6, 1.4], [-3, 1.2]]) box('torso', 'gold', [x - 0.35, 12.3 + y * 0.6, -2.6], [x + 0.35, 12.95 + y * 0.6, -2.35], [0, 0, 20]);
    box('torso', 'leather', [-3.8, 7.5, -2.9], [-1.9, 9.7, -2.3]);
    box('torso', 'leather2', [-3.9, 9.3, -3.0], [-1.8, 9.9, -2.3]);
    box('torso', 'rope', [-3.2, 9.6, -3.05], [-2.5, 10.2, -2.35]);
    box('torso', 'steel', [1.8, 7.6, -2.75], [2.2, 9.6, -2.45], [0, 0, 8]);
    box('torso', 'steel', [2.4, 7.8, -2.75], [2.8, 9.6, -2.45], [0, 0, -6]);
    box('torso', 'cloth', [-4, 15.4, -2.7], [4, 16.4, -2.5]);
  } else if (kit === 'b') { // trapper
    box('head', 'gold', [-6.0, 22.5, -4.2], [-5.0, 24.9, -3.4]);
    box('head', 'iron2', [-0.8, 22.9, -6.5], [0.8, 24.6, -5.3]);
    mirror(s => { at(s, 'head', 'steel', 2.1, 25.0, -6.2, 2.7, 25.4, -5.3); at(s, 'head', 'rust', 3.7, 22.8, -6.25, 4.1, 24.9, -5.3); });
    box('torso', 'leather2', [-3, 10.4, -2.7], [3, 10.9, -2.0]);
    box('torso', 'steel', [-2.2, 12.5, -2.75], [-1.2, 13.1, -2.4]);
    box('torso', 'steel', [-2.2, 14.2, -2.75], [-1.2, 14.8, -2.4]);
    box('torso', 'rust', [1, 12, -2.8], [2.4, 13, -2.4]);
    box('torso', 'iron', [-4.3, 11, 3.8], [-3.7, 21, 4.4]);
    for (const y of [11, 13.4, 15.8, 18.2]) box('torso', 'rope', [-4.4, y, 3.3], [4.4, y + 0.6, 3.7]);
    box('torso', 'iron2', [1.2, 12, 6.6], [3.8, 14.6, 7.2]);
    for (let x = 1.4; x < 3.8; x += 0.8) box('torso', 'steel', [x, 14.6, 6.6], [x + 0.35, 15.8, 7.2]);
    box('torso', 'bronze', [-3.4, 18.8, 6.5], [-1.4, 20.4, 7.1]);
    box('torso', 'steel', [-3.1, 18.4, 6.4], [-1.7, 19, 6.6]);
    box('forearm_right', 'iron2', [3.6, 5.2, -5.7], [5.5, 7, -4.8]);
    for (const z of [-7.8, -6.4]) box('forearm_right', 'rust', [3.4, 5.4, z], [5.6, 6.8, z + 0.5]);
  } else if (kit === 'e') { // defender
    box('head', 'iron', [-5.6, 22.2, -5.6], [5.6, 22.9, 4.2]);
    box('head', 'iron2', [-5.6, 25.5, -5.5], [5.6, 26.3, 4.1]);
    for (const x of [-4.6, -1.6, 1.6, 4.6]) box('head', 'iron2', [x - 0.35, 22.3, -5.7], [x + 0.35, 25.9, -5.5]);
    box('head', 'steel', [-0.5, 19.2, -6.2], [0.5, 22.6, -5.9]);
    mirror(s => { at(s, 'head', 'iron', 4.9, 18, -4.6, 5.5, 22.4, 1.5); at(s, 'head', 'steel', 5.1, 19.6, -4.4, 5.4, 20.4, -2.8); at(s, 'head', 'rust', 2.2, 22.5, -5.8, 3, 24.5, -5.5); });
    for (let x = -3.4; x <= 3.4; x += 1.1) box('torso', 'mail', [x, 9.4, -2.8], [x + 0.7, 11, -2.2]);
    box('torso', 'mail2', [-3.9, 11, -2.2], [3.9, 11.5, -2.0]);
    box('torso', 'iron', [-3.4, 12, -2.9], [3.4, 15.4, -2.6]);
    for (const [x, y] of [[-2.8, 12.6], [2.4, 12.6], [-2.8, 14.4], [2.4, 14.4]]) box('torso', 'steel', [x, y, -3.05], [x + 0.5, y + 0.5, -2.85]);
    box('torso', 'iron2', [-0.3, 12, -3.0], [0.3, 15.4, -2.9]);
    mirror(s => {
      const a = 'arm_' + side(s), f = 'forearm_' + side(s);
      at(s, a, 'iron', 3.4, 17.1, -2.4, 7, 17.9, 2.4);
      for (const z of [-1.4, 0, 1.4]) at(s, a, 'steel', 5.6, 17.9, z - 0.2, 6.4, 18.5, z + 0.2);
      at(s, f, 'iron', 3.2, 9, -1.5, 5.8, 11.4, 1.5);
      at(s, f, 'steel', 3.3, 10.8, -1.55, 5.7, 11.2, 1.55);
      at(s, 'shin_' + side(s), 'iron', 1.2, 3.2, -1.5, 3.6, 5.2, -0.9);
      at(s, 'shin_' + side(s), 'iron2', 1.3, 1.3, -1.3, 3.5, 2.1, 1.3);
    });
    box('root', 'mail', [-3.6, 4.4, -2.5], [3.6, 6, -1.95]);
    for (let x = -3.4; x <= 3.4; x += 1.1) box('root', 'mail2', [x, 3.4, -2.5], [x + 0.7, 4.6, -2.0]);
    box('shield', 'iron', [-10.2, 4.6, -3.7], [0.8, 5.2, -3.2]);
    box('shield', 'iron', [-10.2, 13, -3.7], [0.8, 13.6, -3.2]);
    mirror(s => { for (const y of [2, 7, 12, 16]) box('shield', 'steel', [s > 0 ? 0 : -9.4, y, -3.95], [s > 0 ? 0.6 : -8.8, y + 0.6, -3.7]); });
    box('shield', 'rust', [-7.2, 14.8, -3.9], [-3.2, 16.2, -3.75]);
  } else if (kit === 'f') { // shaman
    box('head', 'bone', [-3.4, 24.6, -6.1], [3.4, 25.4, -5.5]);
    mirror(s => {
      at(s, 'head', 'glowg', 1.7, 24.1, -5.82, 3.0, 25.1, -5.7);
      at(s, 'head', 'paintw', 3.6, 17.4, -5.16, 4.0, 20.2, -5.0);
      at(s, 'head', 'paintr', 2.4, 17.4, -5.16, 2.8, 19.8, -5.0);
      at(s, 'head', 'bone', 3.4, 22.8, -5.5, 4.4, 24.4, -2.8);
    });
    box('head', 'paintb', [-0.35, 19.2, -5.17], [0.35, 21.8, -5.0]);
    for (const [x, c] of [[-3.2, 'paintr'], [-1.1, 'paintw'], [1, 'paintr'], [3, 'paintw']]) box('torso', c, [x - 0.4, 10.4, -2.6], [x + 0.4, 15.6, -2.5]);
    for (let i = 0; i < 9; i++) { const a = i / 8 * Math.PI; box('torso', i % 3 === 0 ? 'bead' : i % 3 === 1 ? 'bone' : 'red', [-3.4 * Math.cos(a) - 0.4, 15.3 - 1.6 * Math.sin(a) + 0.7, -2.95 - Math.sin(a) * 0.3], [-3.4 * Math.cos(a) + 0.4, 16.1 - 1.6 * Math.sin(a) + 0.7, -2.45 - Math.sin(a) * 0.3]); }
    box('torso', 'purple', [-4.2, 10, -2.6], [4.2, 10.8, 2.6]);
    box('root', 'purple2', [-4, 3.6, -2.75], [4, 4.4, 2.75]);
    for (const x of [-3, -1, 1, 3]) box('root', 'purple2', [x - 0.3, 4.4, -2.8], [x + 0.3, 9.6, -2.7]);
    mirror(s => {
      at(s, 'forearm_' + side(s), 'bone', 3.3, 8.6, -1.3, 5.8, 9.2, 1.3);
      at(s, 'forearm_' + side(s), 'bead', 3.3, 7.8, -1.3, 5.8, 8.2, 1.3);
      for (const z of [-1, 0.2]) at(s, 'forearm_' + side(s), 'feather', 5.6, 6.4, z, 6.0, 9.4, z + 0.5);
    });
    box('staff', 'rope', [3.9, 17.4, -1.1], [5.1, 18.4, 0.1]);
    box('staff', 'feather', [5.2, 20, -0.5], [5.7, 24, -0.2], [0, 0, 18], [5.2, 20, -0.4]);
    box('staff', 'feather2', [3.2, 20, -0.5], [3.7, 23, -0.2], [0, 0, -18], [3.6, 20, -0.4]);
    box('staff', 'glowg', [3.9, 24.8, -1.0], [5.1, 26, 0.1]);
    for (const [x, y] of [[2.6, 24], [6.4, 24.4]]) box('staff', 'bone', [x - 0.2, y, -0.7], [x + 0.2, y + 2, -0.3]);
  } else if (kit === 'g') { // trader
    box('head', 'bead', [-7.6, 23.4, -7.1], [7.6, 23.9, 6.2]);
    box('head', 'red2', [-4.5, 24.9, -4.55], [4.5, 25.2, 3.55]);
    box('head', 'gold', [-0.4, 23.4, -7.4], [0.4, 24.1, -6.9]);
    for (const x of [-6, -3, 0, 3, 6]) box('head', 'leather', [x - 0.6, 22.8, -7.2], [x + 0.6, 23.4, -6.9]);
    box('head', 'feather', [4.2, 25.2, -3], [5, 30.6, -2.4], [-10, 0, 16], [4.4, 25.2, -2.8]);
    box('head', 'feather2', [4.6, 25.4, -3], [4.9, 30, -2.5], [-10, 0, 16], [4.4, 25.2, -2.8]);
    for (let i = 0; i < 7; i++) box('torso', 'gold', [-3.2 + i * 0.95, 14.6 - Math.sin(i / 6 * Math.PI) * 1.1 + 0.8, -2.95], [-2.5 + i * 0.95, 15.4 - Math.sin(i / 6 * Math.PI) * 1.1 + 0.8, -2.5]);
    box('torso', 'bronze', [-0.6, 12.8, -3.05], [0.6, 13.8, -2.75]);
    box('torso', 'red2', [-3.9, 16.6, -2.6], [3.9, 17.1, 2.6]);
    for (const x of [-2.4, 2]) { box('torso', 'gold', [x - 0.3, 11.6, -2.6], [x + 0.3, 12.2, -2.45]); box('torso', 'gold', [x - 0.3, 12.8, -2.6], [x + 0.3, 13.4, -2.45]); }
    box('torso', 'rope', [-5.5, 9.8, 2.3], [5.5, 10.4, 8.8]);
    for (const x of [-4.4, -1.2, 2, 4.8]) box('torso', 'steel', [x - 0.3, 17.8, 8.3], [x + 0.3, 18.4, 8.7]);
    box('torso', 'sack', [-4.5, 14, 8.2], [-1.5, 17, 8.6]);
    box('torso', 'red', [-4.2, 14.4, 8.55], [-1.8, 16.6, 8.7]);
    box('torso', 'sack', [1.5, 12, 8.2], [4.5, 15.5, 8.6]);
    box('torso', 'gold', [-1.2, 9.5, 8.4], [1.2, 11.5, 8.9]);
    mirror(s => { for (const [i, z] of [[0, -1.1], [1, 0.6]]) at(s, 'forearm_' + side(s), i ? 'glass' : 'gold', 3.2, 5.6 + i * 0.5, z, 3.55, 6.4 + i * 0.5, z + 0.5); at(s, 'forearm_' + side(s), 'bone', 3.3, 8.4, -1.3, 5.8, 9, 1.3); });
    box('torso', 'bronze', [5.3, 16, 4.6], [7.7, 16.9, 6.4]);
    box('torso', 'black', [5.9, 12.8, 4.4], [7.1, 13.4, 5.6]);
  } else { // warrior (c)
    box('head', 'paintw', [-4.2, 19.1, -5.16], [-3.4, 20.6, -5.0]);
    box('head', 'paintw', [3.4, 22, -5.16], [4.2, 23.4, -5.0]);
    box('head', 'paintr', [-0.45, 19.6, -5.16], [0.45, 23.4, -5.0]);
    box('head', 'paintr', [-4.3, 17.4, -5.16], [-3.3, 18.2, -5.0]);
    box('head', 'hair', [-4.8, 23.4, -4.4], [-4.2, 25, 3]);
    box('head', 'hair', [4.2, 23.4, -4.4], [4.8, 25, 3]);
    for (const x of [-3, -1.5, 1.5, 3]) box('head', 'rope', [x - 0.3, 24.2, -2.2], [x + 0.3, 24.8, -1.4]);
    for (const y of [11, 12.9, 14.8]) box('torso', 'paintw', [-3.2, y, -2.05], [-1.2, y + 0.45, -1.92]);
    box('torso', 'paintr', [1.2, 11.4, -2.05], [3.2, 14.6, -1.92], [0, 0, 18], [2.2, 13, -2]);
    box('torso', 'leather', [-4.6, 13.2, -2.55], [4.6, 14.4, -2.15], [0, 0, 32], [0, 13.8, -2.4]);
    for (const [x, y] of [[-2.3, 12.4], [-0.7, 13.5], [0.9, 14.6], [2.5, 15.6]]) box('torso', 'tooth', [x, y - 0.5, -2.75], [x + 0.6, y + 0.5, -2.5], [0, 0, 32]);
    mirror(s => {
      at(s, 'arm_' + side(s), 'leather2', 3.3, 12.6, -1.3, 5.7, 14.8, 1.3);
      for (const z of [-0.9, 0.9]) at(s, 'arm_' + side(s), 'steel', 5.7, 13.2, z - 0.2, 6.4, 14.2, z + 0.2);
      at(s, 'forearm_' + side(s), 'leather2', 3.3, 8.4, -1.25, 5.7, 10.4, 1.25);
      at(s, 'forearm_' + side(s), 'steel', 5.5, 9, -0.2, 6.2, 9.8, 0.2);
    });
    for (const z of [-2.1, 2.1]) box('arm_left', 'tooth', [-7.4, 17.6, z], [-6.8, 19.6, z + 0.5]);
    box('root', 'leather2', [-2.3, 4.2, -2.55], [2.3, 5, -1.95]);
    for (const x of [-1.8, -0.6, 0.6, 1.8]) box('root', 'tooth', [x - 0.2, 3.2, -2.6], [x + 0.2, 4.2, -2.4]);
    box('torso', 'fur', [-4.4, 16.8, 2.3], [4.4, 17.8, 3.6]);
    for (const x of [-3.8, -2, 0, 2, 3.8]) box('torso', 'fur2', [x - 0.5, 15.6, 2.6], [x + 0.5, 16.8, 3.2]);
    box('spear', 'bone', [4.1, 17.4, -1.2], [4.9, 18.4, 0.2]);
    for (const [y, c] of [[16.4, 'red'], [14.2, 'rope'], [12.4, 'red']]) box('spear', c, [3.9, y, -1.15], [5.1, y + 0.7, 0.15]);
    box('spear', 'steel', [3.2, 22.8, -0.55], [3.6, 24.6, -0.45]);
    box('spear', 'steel', [5.4, 22.8, -0.55], [5.8, 24.6, -0.45]);
    box('spear', 'rust', [4.2, 24.4, -0.7], [4.8, 26, -0.3]);
    box('spear', 'feather', [5.1, 20.4, -0.7], [6.3, 22.2, -0.3], [0, 0, -12], [5.2, 21, -0.5]);
  }
  return list;
}

function findGroup(nodes, name) {
  for (const n of nodes) {
    if (typeof n === 'string') continue;
    if (n.name === name) return n;
    const found = findGroup(n.children || [], name);
    if (found) return found;
  }
  return null;
}

for (const [kit, label] of [['a', 'gatherer'], ['b', 'trapper'], ['c', 'warrior'], ['e', 'defender'], ['f', 'shaman'], ['g', 'trader']]) {
  const file = path.join(dir, 'goblin_' + label + '.bbmodel'), model = JSON.parse(fs.readFileSync(file));
  // earlier details out
  const old = new Set(model.elements.filter(e => e.name.startsWith('dtl_')).map(e => e.uuid));
  model.elements = model.elements.filter(e => !old.has(e.uuid));
  (function strip(nodes) { for (const n of nodes) if (typeof n !== 'string') { n.children = (n.children || []).filter(c => typeof c !== 'string' || !old.has(c)); strip(n.children); } })(model.outliner);
  // the texture gets the new colours
  model.textures[0].source = image;
  // colours of the old tiles are unchanged, so the cubes already there keep their look
  let count = 0;
  for (const c of details(kit)) {
    const group = findGroup(model.outliner, c.bone);
    if (!group) { console.log('no bone', c.bone, 'in', label); continue; }
    const down = p => [p[0], +(p[1] - 0.84).toFixed(2), p[2]];
    const cube = { name: 'dtl_' + c.color, uuid: uid(label + 'dtl' + count++ + c.bone), type: 'cube', box_uv: false, from: down(c.from), to: down(c.to),
      origin: down(c.origin || [0, 0, 0]), rotation: c.rotation || [0, 0, 0] };
    cube.faces = faces({ color: c.color, from: c.from, to: c.to });
    model.elements.push(cube);
    group.children.push(cube.uuid);
  }
  fs.writeFileSync(file, JSON.stringify(model));
  console.log(label, 'detail cubes', count, 'total', model.elements.length);
}
