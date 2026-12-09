// Writes the weapons drawn in Blockbench into the mod: bones, movements, textures and small icons.
// node docs/art/gear_concepts.js; node docs/art/more_concepts.js; node docs/art/export_weapons.js
const fs = require('fs'), path = require('path'), zlib = require('zlib');
const { load, convert, write } = require('./export_worm.js');
const assets = path.resolve(__dirname, '..', '..', 'src', 'main', 'resources', 'assets', 'necrocraft');

// name in the mod: [Blockbench file, bones that make the weapon itself, bones of its skill, icon colours: edge, body, core]
const NEW = {
  fang_sword: ['concept_sword_worm_fang', ['sword', 'orbit'], /^(tusk|puff)\d/, [[168, 146, 108], [226, 212, 176], [255, 164, 40]]],
  shadow_sword: ['concept_sword_shadow', ['sword', 'smoke'], /^slash$/, [[96, 82, 134], [48, 40, 66], [172, 92, 255]]],
  frost_sword: ['concept_sword_frost', ['sword', 'flakes'], /^(near|far)\d|^mist$/, [[232, 250, 255], [150, 214, 246], [66, 128, 208]]],
  storm_sword: ['concept_sword_storm', ['sword', 'crackle'], /^(main|flash)$|^side\d/, [[232, 250, 255], [122, 130, 150], [190, 226, 255]]],
  reaper_scythe: ['concept_weapon_scythe', ['sword', 'souls'], /^(sweep|sigil|reap)$|^rise\d/, [[226, 212, 176], [96, 82, 134], [236, 40, 52]]]
};
for (const [name, [file, own, skill]] of Object.entries(NEW)) {
  const model = load(file);
  const data = convert(model, n => own.includes(n) || skill.test(n), () => false, ['show', 'skill']);
  write('weapon_' + name, data, model);
}
// the queens keep their swords' names and powers; only the blade is drawn anew, brought back from the wearer's hand
for (const variant of ['crimson', 'plague', 'void', 'abyss']) {
  const model = load('concept_queen_' + variant);
  const find = nodes => { for (const n of nodes) if (typeof n !== 'string') { if (n.name === 'blade') return n; const deeper = find(n.children); if (deeper) return deeper; } };
  const alone = Object.assign({}, model, { outliner: [find(model.outliner)], animations: [] });
  write('weapon_queen_' + variant, convert(alone, () => true, () => false, [], () => [7, 0, -3.5]), model);
}

// the venom dagger is the right one of the pair, brought to where a sword's grip is
{
  const model = load('concept_weapon_daggers');
  const blade = model.outliner.find(n => typeof n !== 'string' && n.name === 'right');
  const alone = Object.assign({}, model, { outliner: [Object.assign({}, blade, { name: 'sword' })], animations: [] });
  write('weapon_venom_dagger', convert(alone, () => true, () => false, [], () => [7, 8.5, 0]), model);
}

// ---------------------------------------------------------------- 16x16 icons, drawn along the diagonal
const crc = buf => { let c = ~0; for (const b of buf) { c ^= b; for (let k = 0; k < 8; k++) c = (c >>> 1) ^ (0xedb88320 & -(c & 1)); } return ~c >>> 0; };
const chunk = (type, data) => { const len = Buffer.alloc(4), sum = Buffer.alloc(4), body = Buffer.concat([Buffer.from(type), data]); len.writeUInt32BE(data.length); sum.writeUInt32BE(crc(body)); return Buffer.concat([len, body, sum]); };
function icon(name, [edge, body, core]) {
  const px = new Uint8Array(16 * 16 * 4);
  const dot = (x, y, c) => { if (x >= 0 && y >= 0 && x < 16 && y < 16) px.set([...c, 255], (y * 16 + x) * 4); };
  for (let i = 0; i < 4; i++) dot(1 + i, 14 - i, [74, 46, 34]);
  if (name === 'reaper_scythe') {
    for (let i = 0; i < 12; i++) dot(2 + i, 13 - i, [48, 40, 66]);
    for (let i = 0; i < 10; i++) { const x = 12 - i, y = 2 + Math.round(i * i / 20); dot(x, y - 1, edge); dot(x, y, body); dot(x, y + 1, i < 7 ? core : body); }
  } else {
    for (let i = 4; i < 14; i++) { dot(1 + i, 14 - i, core); dot(i, 14 - i, edge); dot(1 + i, 15 - i, body); }
    dot(14, 1, edge);
    for (let k = -2; k <= 2; k++) dot(5 + k, 10 + k, k ? body : core);
  }
  const head = Buffer.alloc(13); head.writeUInt32BE(16, 0); head.writeUInt32BE(16, 4); head[8] = 8; head[9] = 6;
  const rows = Buffer.concat(Array.from({ length: 16 }, (_, y) => Buffer.concat([Buffer.from([0]), Buffer.from(px.slice(y * 64, y * 64 + 64))])));
  fs.writeFileSync(path.join(assets, 'textures', 'items', name + '.png'), Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', head), chunk('IDAT', zlib.deflateSync(rows)), chunk('IEND', Buffer.alloc(0))]));
  fs.writeFileSync(path.join(assets, 'models', 'item', name + '.json'), JSON.stringify({ parent: 'item/generated', textures: { layer0: 'necrocraft:items/' + name } }, null, 2) + '\n');
}
for (const [name, [, , , colours]] of Object.entries(NEW)) icon(name, colours);
icon('venom_dagger', [[150, 255, 96], [30, 24, 38], [150, 255, 96]]);