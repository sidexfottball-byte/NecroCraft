// Takes the goblins and their trap from the Blockbench files into the mod's resources.
// node docs/art/goblin_model.js; node docs/art/goblin_animations.js; node docs/art/export_goblins.js
// After editing in Blockbench only this last step is needed.
const { load, convert, write } = require('./export_worm.js');
const fs = require('fs'), path = require('path'), zlib = require('zlib');
const assets = path.join(__dirname, '..', '..', 'src', 'main', 'resources', 'assets', 'necrocraft');

// The game blends keys in straight lines, so the smooth curve of Blockbench is sampled forty times a second.
function sample(model) {
  for (const animation of model.animations) {
    for (const animator of Object.values(animation.animators)) {
      const channels = {};
      for (const frame of animator.keyframes) (channels[frame.channel] = channels[frame.channel] || []).push(frame);
      animator.keyframes = [];
      for (const [channel, keys] of Object.entries(channels)) {
        keys.sort((a, b) => a.time - b.time);
        const value = (i, axis) => +keys[Math.max(0, Math.min(keys.length - 1, i))].data_points[0][axis] || 0;
        const end = keys[keys.length - 1].time;
        for (let step = 0; step <= Math.ceil(end * 40); step++) {
          const time = Math.min(end, step / 40);
          let i = 0;
          while (i < keys.length - 2 && keys[i + 1].time <= time) i++;
          const next = Math.min(keys.length - 1, i + 1), span = keys[next].time - keys[i].time;
          const t = span > 0 ? Math.max(0, Math.min(1, (time - keys[i].time) / span)) : 0;
          const point = {};
          for (const axis of ['x', 'y', 'z']) {
            const p0 = value(i - 1, axis), p1 = value(i, axis), p2 = value(next, axis), p3 = value(next + 1, axis);
            point[axis] = .5 * (2 * p1 + (p2 - p0) * t + (2 * p0 - 5 * p1 + 4 * p2 - p3) * t * t + (3 * p1 - p0 - 3 * p2 + p3) * t * t * t);
          }
          if (channel === 'position') point.x = -point.x; // the file keeps x mirrored, the game does not
          animator.keyframes.push({ channel, time: +time.toFixed(3), data_points: [point] });
        }
      }
    }
  }
  return model;
}

// One piece out of a file: the bone of that name, moved to the middle of the world and stood straight.
function piece(source, file, bone, as, clips) {
  const find = node => typeof node === 'string' ? null : node.name === bone ? node : node.children.map(find).find(Boolean) || null;
  const node = Object.assign({}, source.outliner.map(find).find(Boolean), { rotation: [0, 0, 0] });
  const model = Object.assign({}, source, { outliner: [node] });
  write(as, convert(model, () => true, () => false, clips, () => [node.origin[0], HUNG.includes(bone) ? node.origin[1] : 0, node.origin[2]]), model);
  icon(source, node, as);
}
// these are placed by their hook and reach down from it
const HUNG = ['hanging', 'cage', 'skulls'];

// The picture of a furnishing in the inventory: the model itself, seen a little from the side and from above.
function icon(source, root, name) {
  const cubes = new Map(source.elements.map(e => [e.uuid, e])), list = [];
  (function walk(node) { for (const c of node.children) typeof c === 'string' ? list.push(cubes.get(c)) : walk(c); })(root);
  const COLOR = { skin: '6f9c3f', dark: '547a2f', pink: 'b0705a', eye: 'ffd23c', black: '17120f', tooth: 'e9e0bd', cloth: '4d3b45',
    leather: '85562f', leather2: '5e3a20', red: '8f2f33', red2: '6d2128', sack: 'a47c42', gold: 'e0aa3c', steel: 'b7bdc6',
    wood: '8a6a3c', bone: 'ddd3b0', hair: '241d1a', glass: '7fd8e0', rope: 'c2a56b' };
  const turned = (p, o, r) => {
    let [x, y, z] = [p[0] - o[0], p[1] - o[1], p[2] - o[2]];
    for (const [axis, deg] of [[0, r[0]], [1, r[1]], [2, r[2]]]) {
      const c = Math.cos(deg * Math.PI / 180), s = Math.sin(deg * Math.PI / 180);
      if (axis === 0) [y, z] = [c * y - s * z, s * y + c * z];
      else if (axis === 1) [x, z] = [c * x + s * z, -s * x + c * z];
      else [x, y] = [c * x - s * y, s * x + c * y];
    }
    return [x + o[0], y + o[1], z + o[2]];
  };
  // seen from the front (-z), turned thirty degrees and tipped twenty
  const view = p => {
    const a = .52, b = .35, x = p[0] * Math.cos(a) + p[2] * Math.sin(a), z = -p[0] * Math.sin(a) + p[2] * Math.cos(a);
    return [-x, p[1] * Math.cos(b) + z * Math.sin(b), z * Math.cos(b) - p[1] * Math.sin(b)];
  };
  const quads = [];
  for (const e of list) {
    const [x1, y1, z1] = e.from, [x2, y2, z2] = e.to, hex = COLOR[e.name];
    for (const [shade, pts] of [[1, [[x2, y2, z1], [x1, y2, z1], [x1, y1, z1], [x2, y1, z1]]], [.62, [[x2, y2, z2], [x2, y2, z1], [x2, y1, z1], [x2, y1, z2]]],
      [.62, [[x1, y2, z1], [x1, y2, z2], [x1, y1, z2], [x1, y1, z1]]], [1.18, [[x1, y2, z1], [x2, y2, z1], [x2, y2, z2], [x1, y2, z2]]],
      [.8, [[x1, y2, z2], [x2, y2, z2], [x2, y1, z2], [x1, y1, z2]]]])
      quads.push({ color: [0, 2, 4].map(i => Math.min(255, parseInt(hex.substr(i, 2), 16) * shade)),
        p: pts.map(p => view(e.rotation.some(n => n) ? turned(p, e.origin, e.rotation) : p)) });
  }
  const all = quads.flatMap(q => q.p), low = [0, 1].map(i => Math.min(...all.map(p => p[i]))), high = [0, 1].map(i => Math.max(...all.map(p => p[i])));
  const size = 32, big = size * 4, scale = (big - 4) / Math.max(high[0] - low[0], high[1] - low[1]);
  const depth = new Float64Array(big * big).fill(Infinity), color = new Array(big * big);
  const screen = p => [big / 2 + (p[0] - (low[0] + high[0]) / 2) * scale, big / 2 - (p[1] - (low[1] + high[1]) / 2) * scale, p[2]];
  for (const q of quads) {
    const s = q.p.map(screen);
    for (const [a, b, c] of [[s[0], s[1], s[2]], [s[0], s[2], s[3]]]) {
      const area = (b[0] - a[0]) * (c[1] - a[1]) - (c[0] - a[0]) * (b[1] - a[1]);
      if (Math.abs(area) < 1e-6) continue;
      for (let y = Math.max(0, Math.floor(Math.min(a[1], b[1], c[1]))); y < Math.min(big, Math.ceil(Math.max(a[1], b[1], c[1]))); y++)
        for (let x = Math.max(0, Math.floor(Math.min(a[0], b[0], c[0]))); x < Math.min(big, Math.ceil(Math.max(a[0], b[0], c[0]))); x++) {
          const px = x + .5, py = y + .5;
          const u = ((b[0] - px) * (c[1] - py) - (c[0] - px) * (b[1] - py)) / area;
          const v = ((c[0] - px) * (a[1] - py) - (a[0] - px) * (c[1] - py)) / area, w = 1 - u - v;
          if (u < -1e-6 || v < -1e-6 || w < -1e-6) continue;
          const z = u * a[2] + v * b[2] + w * c[2];
          if (z < depth[y * big + x]) { depth[y * big + x] = z; color[y * big + x] = q.color; }
        }
    }
  }
  const rows = Buffer.alloc((size * 4 + 1) * size);
  for (let y = 0; y < size; y++) for (let x = 0; x < size; x++) {
    const found = [];
    for (let dy = 0; dy < 4; dy++) for (let dx = 0; dx < 4; dx++) if (color[(y * 4 + dy) * big + x * 4 + dx]) found.push(color[(y * 4 + dy) * big + x * 4 + dx]);
    if (found.length < 4) continue;
    const at = y * (size * 4 + 1) + 1 + x * 4;
    for (let c = 0; c < 3; c++) rows[at + c] = Math.round(found.reduce((s, f) => s + f[c], 0) / found.length);
    rows[at + 3] = 255;
  }
  png(path.join(assets, 'textures', 'items', name + '.png'), size, size, rows);
  json(path.join(assets, 'models', 'item', name + '.json'), { parent: 'item/generated', textures: { layer0: 'necrocraft:items/' + name } });
}
function png(file, width, height, rows) {
  const crc = buf => { let c = ~0; for (const b of buf) { c ^= b; for (let k = 0; k < 8; k++) c = (c >>> 1) ^ (0xedb88320 & -(c & 1)); } return ~c >>> 0; };
  const chunk = (type, data) => { const len = Buffer.alloc(4), sum = Buffer.alloc(4), body = Buffer.concat([Buffer.from(type), data]); len.writeUInt32BE(data.length); sum.writeUInt32BE(crc(body)); return Buffer.concat([len, body, sum]); };
  const head = Buffer.alloc(13); head.writeUInt32BE(width, 0); head.writeUInt32BE(height, 4); head[8] = 8; head[9] = 6;
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', head), chunk('IDAT', zlib.deflateSync(rows)), chunk('IEND', Buffer.alloc(0))]));
}
function json(file, data) {
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, JSON.stringify(data));
}

// A piece that becomes a block: its cubes as they stand, dressed in the game's own textures.
function block(source, bone, as, turns) {
  const node = source.outliner.find(n => n.name === bone), cubes = new Map(source.elements.map(e => [e.uuid, e]));
  const TEXTURE = { wood: 'blocks/log_oak', bone: 'blocks/bone_block_side', black: 'blocks/coal_block', tooth: 'blocks/bone_block_top' };
  const used = {}, round = n => Math.round(n * 100) / 100;
  const elements = node.children.map(id => {
    const e = cubes.get(id), at = p => [round(p[0] - node.origin[0] + 8), round(p[1]), round(p[2] + 8)];
    used[e.name] = TEXTURE[e.name];
    const from = at(e.from), to = at(e.to), span = i => Math.min(16, round(to[i] - from[i]));
    const face = (a, b) => ({ uv: [0, 0, a, b], texture: '#' + e.name });
    const out = { from, to, faces: { north: face(span(0), span(1)), south: face(span(0), span(1)), east: face(span(2), span(1)), west: face(span(2), span(1)), up: face(span(0), span(2)), down: face(span(0), span(2)) } };
    const turned = e.rotation.map((v, i) => [i, v]).filter(([, v]) => v);
    if (turned.length > 1) throw new Error(as + ': a cube turned about two axes');
    if (turned.length) out.rotation = { origin: at(e.origin), axis: 'xyz'[turned[0][0]], angle: turned[0][1] };
    return out;
  });
  json(path.join(assets, 'models', 'block', as + '.json'), { parent: 'block/block', ambientocclusion: false, textures: Object.assign({ particle: 'blocks/log_oak' }, used), elements });
  json(path.join(assets, 'blockstates', as + '.json'), { variants: turns
    ? { 'facing=north': { model: 'necrocraft:' + as }, 'facing=east': { model: 'necrocraft:' + as, y: 90 }, 'facing=south': { model: 'necrocraft:' + as, y: 180 }, 'facing=west': { model: 'necrocraft:' + as, y: 270 } }
    : { normal: { model: 'necrocraft:' + as } } });
  json(path.join(assets, 'models', 'item', as + '.json'), { parent: 'necrocraft:block/' + as });
  console.log(as, elements.length, 'cubes');
}

// The warrior's spear flies and sticks in the ground by itself.
const warrior = load('goblin_warrior');
warrior.concept = { glow: [] };
const spearNode = (function find(node) { return typeof node === 'string' ? null : node.name === 'spear' ? node : node.children.map(find).find(Boolean) || null; })(warrior.outliner[0]);
write('goblin_spear', convert(Object.assign({}, warrior, { outliner: [Object.assign({}, spearNode, { rotation: [0, 0, 0] })] }), () => true, () => false, [], () => spearNode.origin), warrior);

// The furnishings of the lair, each on its own.
const lair = sample(load('goblin_lair'));
lair.concept = { glow: [[48, 0, 16, 16]] };
for (const bone of ['hanging', 'bones', 'totem', 'rack', 'throne', 'cauldron', 'loot', 'drum']) piece(lair, 'goblin_lair', bone, 'goblin_prop_' + bone, bone === 'hanging' ? ['sway'] : []);

// The pieces of the great camp: furnishings, then the three that are blocks.
const camp = sample(load('goblin_camp'));
camp.concept = { glow: [] };
for (const bone of ['great_throne', 'cage', 'skulls', 'scarecrow', 'pen']) piece(camp, 'goblin_camp', bone, 'goblin_prop_' + bone, HUNG.includes(bone) ? ['sway'] : []);
const plain = load('goblin_camp');
block(plain, 'spikes', 'goblin_spikes', false);
block(plain, 'pike', 'goblin_pike', true);
block(plain, 'stake', 'goblin_stake', false);

// The defences a tamed goblin builds, each on its own with its own motion.
const snares = sample(load('goblin_traps'));
snares.concept = { glow: [] };
for (const bone of ['spikes', 'fire', 'net', 'bomb', 'spring', 'darts']) piece(snares, 'goblin_traps', bone, 'goblin_snare_' + bone, ['go_' + bone]);

for (const name of ['goblin_gatherer', 'goblin_trapper', 'goblin_warrior', 'goblin_king', 'goblin_defender', 'goblin_shaman', 'goblin_trader', 'goblin_trap']) {
  const model = sample(load(name));
  // The eyes are the fourth tile of the first row: they shine in the dark.
  model.concept = { glow: name === 'goblin_trap' ? [] : [[48, 0, 16, 16]] };
  write(name, convert(model, () => true, () => false, model.animations.map(a => a.name)), model);
}
