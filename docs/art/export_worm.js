// Writes the worm and its organs from the Blockbench files into the mod's resources.
// node docs/art/sand_worm.js; node docs/art/more_concepts.js; node docs/art/export_worm.js
const fs = require('fs'), path = require('path'), zlib = require('zlib');
const root = path.resolve(__dirname, '..', '..');
const assets = path.join(root, 'src', 'main', 'resources', 'assets', 'necrocraft');
const load = n => JSON.parse(fs.readFileSync(path.join(root, 'models', 'blockbench', n + '.bbmodel')));
const round = n => Math.round(n * 1000) / 1000;

function turn(p, o, r) {
  let [x, y, z] = [p[0] - o[0], p[1] - o[1], p[2] - o[2]];
  const rad = Math.PI / 180;
  let c = Math.cos(r[0] * rad), s = Math.sin(r[0] * rad); [y, z] = [c * y - s * z, s * y + c * z];
  c = Math.cos(r[1] * rad); s = Math.sin(r[1] * rad); [x, z] = [c * x + s * z, -s * x + c * z];
  c = Math.cos(r[2] * rad); s = Math.sin(r[2] * rad); [x, y] = [c * x - s * y, s * x + c * y];
  return [x + o[0], y + o[1], z + o[2]];
}

function convert(model, keepRoot, dropBone, animNames, shift) {
  const cubes = new Map(model.elements.map(e => [e.uuid, e]));
  const glow = model.concept.glow, size = model.resolution.width;
  const bones = [], index = new Map();
  function walk(node, parent) {
    if (typeof node === 'string' || dropBone(node.name)) return;
    const off = shift ? shift(node, parent) : [0, 0, 0];
    const bone = { n: node.name, p: parent, o: node.origin.map((v, i) => round(v - off[i])), r: node.rotation, q: [], g: [] };
    const at = bones.length; bones.push(bone); index.set(node.uuid, at);
    for (const child of node.children) {
      if (typeof child !== 'string') { walk(child, at); continue; }
      const e = cubes.get(child), [x1, y1, z1] = e.from, [x2, y2, z2] = e.to;
      const faces = {
        north: [[x2, y2, z1], [x1, y2, z1], [x1, y1, z1], [x2, y1, z1]], east: [[x2, y2, z2], [x2, y2, z1], [x2, y1, z1], [x2, y1, z2]],
        south: [[x1, y2, z2], [x2, y2, z2], [x2, y1, z2], [x1, y1, z2]], west: [[x1, y2, z1], [x1, y2, z2], [x1, y1, z2], [x1, y1, z1]],
        up: [[x1, y2, z1], [x2, y2, z1], [x2, y2, z2], [x1, y2, z2]], down: [[x1, y1, z2], [x2, y1, z2], [x2, y1, z1], [x1, y1, z1]] };
      for (const side in faces) {
        const [u1, v1, u2, v2] = e.faces[side].uv, uv = [[u1, v1], [u2, v1], [u2, v2], [u1, v2]];
        const mu = (u1 + u2) / 2, mv = (v1 + v2) / 2;
        const list = glow.some(([x, y, w, h]) => mu >= x && mu < x + w && mv >= y && mv < y + h) ? bone.g : bone.q;
        faces[side].forEach((p, i) => {
          const v = e.rotation.some(n => n) ? turn(p, e.origin, e.rotation) : p;
          list.push(round(v[0] - off[0]), round(v[1] - off[1]), round(v[2] - off[2]), round(uv[i][0] / size), round(uv[i][1] / size));
        });
      }
    }
  }
  for (const node of model.outliner) if (keepRoot(node.name)) walk(node, -1);
  const anims = {};
  for (const a of model.animations) {
    if (!animNames.includes(a.name)) continue;
    const tracks = [];
    for (const id in a.animators) {
      if (!index.has(id)) continue;
      const channels = {};
      for (const k of a.animators[id].keyframes) (channels[k.channel] || (channels[k.channel] = [])).push(k);
      for (const channel in channels) {
        const rest = channel === 'scale' ? 1 : 0;
        // rotation x and y are stored the other way round than they turn
        let keys = channels[channel].map(k => { const p = k.data_points[0]; const v = [+p.x, +p.y, +p.z]; if (channel === 'rotation') { v[0] = -v[0]; v[1] = -v[1]; } return [k.time, ...v.map(n => round(n || 0))]; });
        keys = keys.filter((k, i) => i === 0 || i === keys.length - 1 || [1, 2, 3].some(q => keys[i - 1][q] !== k[q] || keys[i + 1][q] !== k[q]));
        if (keys.every(k => [1, 2, 3].every(q => k[q] === keys[0][q]))) { if (keys[0].slice(1).every(n => n === rest)) continue; keys = [keys[0]]; }
        tracks.push({ b: index.get(id), c: channel[0], k: keys.flat() });
      }
    }
    anims[a.name] = { len: a.length, tracks };
  }
  return { bones, anims };
}

function write(name, data, model) {
  fs.mkdirSync(path.join(assets, 'models', 'entity'), { recursive: true });
  const packed = zlib.gzipSync(Buffer.from(JSON.stringify(data)), { level: 9 });
  fs.writeFileSync(path.join(assets, 'models', 'entity', name + '.json.gz'), packed);
  fs.writeFileSync(path.join(assets, 'textures', 'entity', name + '.png'), Buffer.from(model.textures[0].source.split(',')[1], 'base64'));
  console.log(name, data.bones.length, 'bones', data.bones.reduce((s, b) => s + (b.q.length + b.g.length) / 20, 0), 'faces', Math.round(packed.length / 1024), 'KB');
}

const crc = buf => { let c = ~0; for (const b of buf) { c ^= b; for (let k = 0; k < 8; k++) c = (c >>> 1) ^ (0xedb88320 & -(c & 1)); } return ~c >>> 0; };
const chunk = (type, data) => { const len = Buffer.alloc(4), sum = Buffer.alloc(4), body = Buffer.concat([Buffer.from(type), data]); len.writeUInt32BE(data.length); sum.writeUInt32BE(crc(body)); return Buffer.concat([len, body, sum]); };

if (require.main !== module) { module.exports = { load, convert, write }; return; }

const worm = load('sand_worm');
write('sand_worm', convert(worm, n => ['worm', 'trail', 'portal'].includes(n), n => n === 'spit', ['idle', 'emerge', 'grab', 'dive', 'roar', 'spit', 'slam', 'stalk', 'death', 'inhale']), worm);

// the organs stand at the origin, each on its own
const inside = load('concept_worm_inside');
const organs = convert(inside, n => n === 'sac0' || n === 'heart', () => false, [], node => node.origin);
write('worm_organs', organs, inside);

// flat colour makes the organs read as one blot: mottle each patch they use and darken its rim
mottle(path.join(assets, 'textures', 'entity', 'worm_organs.png'), organs);

function mottle(file, data) {
  const png = fs.readFileSync(file), parts = [];
  let width, height, at = 8;
  while (at < png.length) {
    const length = png.readUInt32BE(at), type = png.toString('ascii', at + 4, at + 8), body = png.slice(at + 8, at + 8 + length);
    if (type === 'IHDR') { width = body.readUInt32BE(0); height = body.readUInt32BE(4); }
    if (type === 'IDAT') parts.push(body);
    at += 12 + length;
  }
  const rows = zlib.inflateSync(Buffer.concat(parts)), stride = width * 4 + 1;
  for (let y = 0; y < height; y++) if (rows[y * stride] !== 0) throw new Error('filtered png');
  const patches = new Map();
  for (const bone of data.bones) for (const list of [bone.q, bone.g]) for (let q = 0; q < list.length; q += 20) {
    const u = [0, 5, 10, 15].map(i => list[q + i + 3] * width), v = [0, 5, 10, 15].map(i => list[q + i + 4] * height);
    const r = [Math.floor(Math.min(...u)), Math.floor(Math.min(...v)), Math.ceil(Math.max(...u)), Math.ceil(Math.max(...v))];
    patches.set(r.join(), r);
  }
  let n = 11; const next = () => (n = (n * 16807) % 2147483647) / 2147483647;
  const done = new Set();
  for (const [x1, y1, x2, y2] of patches.values()) for (let y = y1; y < y2; y++) for (let x = x1; x < x2; x++) {
    if (done.has(y * width + x)) continue;
    done.add(y * width + x);
    const rim = x === x1 || x === x2 - 1 || y === y1 || y === y2 - 1;
    const light = (rim ? .62 : .84 + next() * .3) * (next() < .08 ? .7 : 1);
    for (let c = 0; c < 3; c++) { const i = y * stride + 1 + x * 4 + c; rows[i] = Math.min(255, Math.round(rows[i] * light)); }
  }
  const head = png.slice(16, 29);
  fs.writeFileSync(file, Buffer.concat([png.slice(0, 8), chunk('IHDR', head), chunk('IDAT', zlib.deflateSync(rows)), chunk('IEND', Buffer.alloc(0))]));
  console.log('mottled', patches.size, 'patches', done.size, 'pixels of', width + 'x' + height);
}

// the acid of the stomach: a still, half clear green
let seed = 5; const rnd = () => (seed = (seed * 16807) % 2147483647) / 2147483647;
const head = Buffer.alloc(13); head.writeUInt32BE(16, 0); head.writeUInt32BE(16, 4); head[8] = 8; head[9] = 6;
const rows = [];
for (let y = 0; y < 16; y++) {
  rows.push(0);
  for (let x = 0; x < 16; x++) { const m = .82 + rnd() * .3 + (rnd() < .05 ? .35 : 0); rows.push(Math.min(255, 118 * m), Math.min(255, 208 * m), Math.min(255, 44 * m), 188); }
}
fs.writeFileSync(path.join(assets, 'textures', 'blocks', 'worm_acid.png'), Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', head), chunk('IDAT', zlib.deflateSync(Buffer.from(rows.map(Math.round)))), chunk('IEND', Buffer.alloc(0))]));
