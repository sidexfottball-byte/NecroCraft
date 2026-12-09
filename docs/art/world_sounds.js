// Goblin voices and the music of the places that had none, synthesised from nothing (no samples), with the instruments of
// gate_sounds.js. Run: node docs/art/world_sounds.js [path to ffmpeg]
const fs = require('fs'), path = require('path'), os = require('os'), { execFileSync } = require('child_process');
const source = fs.readFileSync(path.join(__dirname, 'gate_sounds.js'), 'utf8');
// Everything above the first piece of music: the tape, the filters and the instruments.
const kit = source.slice(source.indexOf('const RATE'), source.indexOf('// Deep in a gate'));
const { RATE, TAU, noise, midi, tape, env, lowpass, saw, drum, tick, strings, brass, choir, bell, sweep, boom } = new Function(
  kit + 'return { RATE, TAU, noise, midi, tape, env, lowpass, saw, drum, tick, strings, brass, choir, bell, sweep, boom };')();
const ffmpeg = process.argv[2] || path.join(process.env.LOCALAPPDATA, 'ffmpeg', 'ffmpeg-9.0.1-essentials_build', 'bin', 'ffmpeg.exe');
const root = path.join(__dirname, '..', '..', 'src', 'main', 'resources', 'assets', 'necrocraft', 'sounds');

const effect = (seconds, build) => { const t = tape(seconds); build(t); return t; };

// A resonance, as the mouth and nose give a voice.
function formant() {
  let low = 0, band = 0;
  return (x, hz, damp) => {
    const f = 2 * Math.sin(Math.PI * Math.min(hz, 7000) / RATE);
    low += f * band; const high = x - low - damp * band; band += f * high;
    return band;
  };
}
// A small creaky throat: a buzz whose pitch follows the points given, through two mouth resonances that move from one
// vowel to another, with a rattle in it.
function voice(t, at, length, pitches, from, to, gain, rattle) {
  let phase = 0; const one = formant(), two = formant(), breath = lowpass(3000);
  const pitch = s => {
    const k = Math.min(pitches.length - 1.001, s / length * (pitches.length - 1)), i = Math.floor(k);
    return pitches[i] + (pitches[i + 1] - pitches[i]) * (k - i);
  };
  t.add(at, length, s => {
    phase += pitch(s) * (1 + .025 * Math.sin(TAU * 11 * s)) / RATE;
    const mix = s / length, rough = 1 - (rattle || .3) * (.5 + .5 * Math.sin(TAU * 34 * s + Math.sin(TAU * 7 * s) * 2));
    const buzz = (saw(phase) + .45 * saw(phase * 2.01) + breath(noise()) * .5) * rough;
    return gain * env(s, length, .015, Math.min(.12, length / 3))
      * (one(buzz, from[0] + (to[0] - from[0]) * mix, .22) + .7 * two(buzz, from[1] + (to[1] - from[1]) * mix, .2));
  });
}
const AH = [850, 1500], EH = [620, 2100], EE = [380, 2500], OH = [520, 950], OO = [360, 800];

const GOBLIN = {
  idle1: () => effect(.7, t => { voice(t, 0, .17, [250, 330, 290], EH, EE, .5); voice(t, .24, .26, [310, 220], AH, OH, .5); }),
  idle2: () => effect(.7, t => { voice(t, 0, .1, [230, 260], OO, AH, .45, .6); voice(t, .14, .1, [240, 270], OO, AH, .45, .6); voice(t, .3, .3, [260, 380, 300], EH, AH, .5); }),
  idle3: () => effect(.8, t => { voice(t, 0, .55, [180, 200, 170, 230], OH, EE, .4, .75); }),
  hurt1: () => effect(.35, t => { voice(t, 0, .24, [520, 640, 360], AH, EH, .8, .2); }),
  hurt2: () => effect(.35, t => { voice(t, 0, .2, [600, 420], EE, AH, .8, .25); }),
  death: () => effect(1.2, t => { voice(t, 0, .9, [560, 420, 250, 130], AH, OO, .7, .5); sweep(t, .75, .35, 900, 200, .15); }),
  laugh: () => effect(1.1, t => { for (let i = 0; i < 6; i++) voice(t, i * .15, .11, [430 - i * 22, 360 - i * 22], i % 2 ? EH : EE, AH, .65, .3); }),
  cry: () => effect(1.3, t => { voice(t, 0, .25, [220, 300], OH, AH, .6, .5); voice(t, .22, .95, [330, 520, 500, 420], AH, EH, .8, .55); }),
  king: () => effect(1.5, t => { voice(t, 0, 1.2, [150, 190, 140, 95], AH, OH, .9, .65); voice(t, .02, 1.2, [100, 128, 94, 64], OH, OO, .6, .7); boom(t, 0, .8, 55, .12); }),
  trade: () => effect(.7, t => { voice(t, 0, .16, [260, 300], EH, EE, .5); voice(t, .2, .36, [320, 440, 400], EE, AH, .5); }),
};

// A reed pipe, thin and nasal.
function pipe(t, at, length, note, gain) {
  const f = midi(note), soft = lowpass(3200);
  t.add(at, length, s => {
    const phase = s * f + .008 * f / 5 * Math.sin(TAU * 5 * s) / TAU;
    return gain * env(s, length, .03, .07) * soft(Math.sin(TAU * phase) + .5 * Math.sin(TAU * phase * 3) + .25 * saw(phase) + noise() * .08);
  });
}

const MUSIC = {
  // The camp at peace: hand drums round the fire, a bone rattle and a pipe that wanders.
  goblin_camp: () => {
    const beat = 60 / 96, t = tape(beat * 48);
    for (let bar = 0; bar < 12; bar++) {
      const at = bar * 4 * beat;
      [[0, .55, 80], [.75, .25, 150], [1.5, .3, 120], [2, .45, 85], [2.5, .2, 160], [3, .35, 110], [3.5, .25, 140]]
        .forEach(([b, g, p]) => drum(t, at + b * beat, g, p, .35));
      for (let i = 0; i < 8; i++) tick(t, at + i * beat / 2, i % 2 ? .1 : .04);
      const bass = [43, 43, 46, 41][bar % 4];
      t.add(at, 4 * beat, s => env(s, 4 * beat, .3, .3) * .09 * Math.sin(TAU * midi(bass - 12) * s));
    }
    const tune = [[0, 1, 67], [1, .5, 70], [1.5, .5, 72], [2, 2, 74], [4.5, .5, 72], [5, 1, 70], [6, 2, 67], [8, .5, 65], [8.5, .5, 67], [9, 1, 70], [10, 2, 72],
      [13, .5, 74], [13.5, .5, 77], [14, 2, 74], [16, 1, 72], [17, 1, 70], [18, .5, 67], [18.5, 1.5, 65], [20, 3, 67]];
    for (const turn of [0, 24]) for (const [at, length, n] of tune) pipe(t, (turn + at) * beat, length * beat * .9, n, turn ? .1 : .12);
    return t;
  },
  // The tribe at war: fast drums, shouts on the beat and a harsh pipe.
  goblin_war: () => {
    const beat = 60 / 148, t = tape(beat * 32);
    for (let bar = 0; bar < 8; bar++) {
      const at = bar * 4 * beat, bass = [40, 40, 43, 38, 40, 40, 45, 38][bar];
      for (let i = 0; i < 8; i++) drum(t, at + i * beat / 2, i % 4 === 0 ? .85 : i % 2 ? .25 : .45, i % 4 === 0 ? 60 : 130, .25);
      drum(t, at + 3.25 * beat, .4, 160, .15);
      drum(t, at + 3.75 * beat, .45, 160, .15);
      for (let i = 0; i < 8; i++) strings(t, at + i * beat / 2, beat * .35, bass + [0, 0, 3, 0, 5, 0, 3, -2][i], .17, 800);
      if (bar % 2) { voice(t, at + 2 * beat, .22, [200, 250], AH, OH, .22, .5); voice(t, at + 3 * beat, .22, [220, 280], AH, OH, .22, .5); }
      [[0, 1, 64], [1, .5, 67], [1.5, .5, 64], [2, .75, 71], [2.75, 1.25, 69]].forEach(([b, l, n]) => pipe(t, at + b * beat, l * beat * .9, n + (bar > 3 ? 3 : 0), .11));
    }
    return t;
  },
  // Far down in a queen's lair: breathing dark, drops and something scuttling.
  queen_depths: () => {
    const t = tape(32), air = lowpass(300), air2 = lowpass(300);
    t.add(0, 32, s => air2(air(noise())) * (.5 + .4 * Math.sin(TAU * s / 8)) * .55);
    for (let k = 0; k < 4; k++) {
      const bass = [36, 35, 36, 31][k];
      t.add(k * 8, 10, s => env(s, 10, 2.5, 2.5) * .13 * (Math.sin(TAU * midi(bass - 12) * s) + .4 * Math.sin(TAU * midi(bass + 1) * s)));
      choir(t, k * 8 + 1, 8, bass + 24, .04, 3);
      choir(t, k * 8 + 2, 7, bass + 30, .025, 3);
    }
    [[1.5, 86], [6.2, 91], [9.9, 84], [15.4, 89], [19, 93], [24.7, 86], [28.3, 82]].forEach(([at, n]) => bell(t, at, n, .05, 1.4));
    for (const at of [4, 12.5, 22, 29]) for (let i = 0; i < 9; i++) tick(t, at + i * .07, .09 - i * .008);
    return t;
  },
  // A queen close at hand: a pounding heart, rising strings and a choir.
  queen_fight: () => {
    const beat = 60 / 140, t = tape(beat * 32);
    const roots = [36, 36, 37, 36, 32, 32, 31, 35];
    roots.forEach((bass, bar) => {
      const at = bar * 4 * beat;
      drum(t, at, 1, 44, .7);
      drum(t, at + .5 * beat, .55, 44, .4);
      drum(t, at + 2 * beat, .85, 50, .5);
      drum(t, at + 2.5 * beat, .45, 50, .3);
      drum(t, at + 3.5 * beat, .4, 90, .2);
      for (let i = 0; i < 16; i++) strings(t, at + i * beat / 4, beat * .2, bass + 12 + [0, 1, 0, 6, 0, 1, 0, 7][i % 8], .14, 1500);
      for (let i = 0; i < 8; i++) tick(t, at + (i + .5) * beat / 2, .09);
      choir(t, at, 4 * beat + .1, bass + 24, .08, .2);
      choir(t, at, 4 * beat + .1, bass + 31, .05, .4);
      if (bar % 2) brass(t, at + 2 * beat, 2 * beat * .9, bass + 25, .13);
    });
    return t;
  },
  // The penalty zone: hot wind over empty sand and a slow great drum underneath.
  penalty: () => {
    const t = tape(32), wind = lowpass(900), wind2 = lowpass(900);
    t.add(0, 32, s => wind2(wind(noise())) * (.35 + .25 * Math.sin(TAU * s / 10.6667) + .15 * Math.sin(TAU * s * 5 / 32)) * .7);
    for (let at = 0; at < 32; at += 4) { boom(t, at, 2.6, 34, .22); drum(t, at + 2.6, .2, 42, .5); }
    for (let k = 0; k < 4; k++) { const bass = [38, 39, 38, 36][k]; brass(t, k * 8 + 2, 5, bass, .08); choir(t, k * 8, 9, bass + 24, .035, 3); }
    return t;
  },
  // The necromancer's tower: a slow organ-like choir and a bell that tolls.
  tower: () => {
    const t = tape(32);
    [[38, 41, 45], [37, 40, 45], [34, 38, 41], [33, 37, 40]].forEach((chord, k) => {
      chord.forEach(n => choir(t, k * 8, 9.5, n + 12, .06, 1.8));
      t.add(k * 8, 9.5, s => env(s, 9.5, 1.5, 1.5) * .1 * Math.sin(TAU * midi(chord[0] - 12) * s));
      bell(t, k * 8, 50, .16, 6);
      [[2, 2], [3.5, 1], [5, 0], [6.5, 1]].forEach(([at, i]) => strings(t, k * 8 + at, 1.2, chord[i] + 24, .06, 1400));
      drum(t, k * 8 + 4, .22, 40, 1);
    });
    return t;
  },
};

function write(folder, name, t) {
  let peak = 0;
  for (const v of t.data) peak = Math.max(peak, Math.abs(v));
  const scale = .89 / peak, wav = Buffer.alloc(44 + t.data.length * 2);
  wav.write('RIFF', 0); wav.writeUInt32LE(36 + t.data.length * 2, 4); wav.write('WAVEfmt ', 8); wav.writeUInt32LE(16, 16);
  wav.writeUInt16LE(1, 20); wav.writeUInt16LE(1, 22); wav.writeUInt32LE(RATE, 24); wav.writeUInt32LE(RATE * 2, 28);
  wav.writeUInt16LE(2, 32); wav.writeUInt16LE(16, 34); wav.write('data', 36); wav.writeUInt32LE(t.data.length * 2, 40);
  t.data.forEach((v, i) => wav.writeInt16LE(Math.round(v * scale * 32767), 44 + i * 2));
  const temp = path.join(os.tmpdir(), `necro_${name}.wav`), out = path.join(root, folder);
  fs.writeFileSync(temp, wav);
  fs.mkdirSync(out, { recursive: true });
  execFileSync(ffmpeg, ['-y', '-loglevel', 'error', '-i', temp, '-c:a', 'libvorbis', '-q:a', '3', path.join(out, name + '.ogg')]);
  fs.unlinkSync(temp);
  console.log(folder + '/' + name, t.seconds.toFixed(1) + 's', fs.statSync(path.join(out, name + '.ogg')).size);
}
// The goblins' voices were taken out of the game (2026-12-08): nothing is written for them.
for (const [name, make] of Object.entries(MUSIC)) write('music', name, make());
