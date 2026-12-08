// The gates' own sound effects and music, synthesised from nothing (no samples): WAV here, OGG through ffmpeg.
// Run: node docs/art/gate_sounds.js [path to ffmpeg]
const fs = require('fs'), path = require('path'), os = require('os'), { execFileSync } = require('child_process');
const ffmpeg = process.argv[2] || path.join(process.env.LOCALAPPDATA, 'ffmpeg', 'ffmpeg-9.0.1-essentials_build', 'bin', 'ffmpeg.exe');
const out = path.join(__dirname, '..', '..', 'src', 'main', 'resources', 'assets', 'necrocraft', 'sounds', 'gate');
const RATE = 44100, TAU = Math.PI * 2;
let seed = 7;
const noise = () => ((seed = (seed * 16807) % 2147483647) / 2147483647) * 2 - 1;
const midi = n => 440 * Math.pow(2, (n - 69) / 12);

// A buffer that wraps: whatever rings past the end of a loop comes back at its start, so loops have no seam.
function tape(seconds) {
  const data = new Float64Array(Math.round(seconds * RATE));
  return { data, seconds, add(at, length, fn) {
    const start = Math.round(at * RATE), count = Math.round(length * RATE);
    for (let i = 0; i < count; i++) data[(start + i) % data.length] += fn(i / RATE, i);
  } };
}
const env = (t, length, attack, release) => Math.min(1, t / attack, (length - t) / release);
const lowpass = cut => { let y = 0; const a = 1 - Math.exp(-TAU * cut / RATE); return x => (y += a * (x - y)); };
const saw = phase => 2 * (phase - Math.floor(phase + .5));

// ------------------------------------------------------------------------------------------------ instruments
function drum(t, at, gain, pitch, length) {
  let phase = 0; const hiss = lowpass(1800);
  t.add(at, length, s => {
    phase += (pitch + pitch * 1.6 * Math.exp(-s * 35)) / RATE;
    return gain * (Math.sin(TAU * phase) * Math.exp(-s * 6 / length) + hiss(noise()) * Math.exp(-s * 45) * .8);
  });
}
function tick(t, at, gain) {
  const keep = lowpass(2500);
  t.add(at, .08, s => { const n = noise(); return gain * (n - keep(n)) * Math.exp(-s * 70); });
}
function strings(t, at, length, note, gain, cut) {
  const f = midi(note), soft = lowpass(cut);
  t.add(at, length, s => gain * env(s, length, .02, .08) * soft((saw(s * f) + saw(s * f * 1.006) + saw(s * f * .994)) / 3));
}
function brass(t, at, length, note, gain) {
  const f = midi(note), soft = lowpass(1700);
  t.add(at, length, s => {
    const bend = 1 + .004 * Math.sin(TAU * 5.5 * s) * Math.min(1, s * 3);
    return gain * env(s, length, .07, .14) * soft(saw(s * f * bend) * .6 + saw(s * f * 2 * bend) * .25 + saw(s * f * .5) * .3);
  });
}
// A choir: harmonics shaped like an open "ah", each voice a little out of tune with the others.
function choir(t, at, length, note, gain, attack) {
  const f = midi(note);
  const loud = h => { const hz = f * h; return (Math.exp(-Math.pow((hz - 700) / 260, 2)) + .6 * Math.exp(-Math.pow((hz - 1150) / 300, 2)) + .12) / h; };
  const weights = Array.from({ length: 10 }, (_, i) => loud(i + 1));
  t.add(at, length, s => {
    let v = 0;
    for (const detune of [.996, 1, 1.0045]) {
      const phase = s * f * detune + .02 * Math.sin(TAU * 4.7 * s * detune);
      for (let h = 0; h < 10; h++) v += weights[h] * Math.sin(TAU * phase * (h + 1));
    }
    return gain / 3 * env(s, length, attack, Math.min(1.2, length / 3)) * v;
  });
}
function bell(t, at, note, gain, length) {
  const f = midi(note);
  t.add(at, length, s => gain * Math.exp(-s * 4 / length) * Math.min(1, s * 400)
    * (Math.sin(TAU * f * s) + .5 * Math.sin(TAU * f * 2.76 * s) * Math.exp(-s * 3) + .25 * Math.sin(TAU * f * 5.4 * s) * Math.exp(-s * 6)));
}
function sweep(t, at, length, from, to, gain) {
  let low = 0, band = 0;
  t.add(at, length, s => {
    const f = 2 * Math.sin(Math.PI * (from * Math.pow(to / from, s / length)) / RATE);
    low += f * band; const high = noise() - low - .35 * band; band += f * high;
    return gain * band * Math.sin(Math.PI * Math.min(1, s / length));
  });
}
function boom(t, at, length, pitch, gain) {
  let phase = 0; const rumble = lowpass(220);
  t.add(at, length, s => {
    phase += pitch * (1 + Math.exp(-s * 9)) / RATE;
    return gain * Math.exp(-s * 4 / length) * Math.min(1, s * 200) * (Math.sin(TAU * phase) + rumble(noise()) * 2.5);
  });
}

// ------------------------------------------------------------------------------------------------ music
// Deep in a gate: a low drone, wind, and bells far apart.
function ambient() {
  const t = tape(32);
  const wind = lowpass(420), wind2 = lowpass(420);
  t.add(0, 32, s => wind2(wind(noise())) * (.55 + .35 * Math.sin(TAU * s / 16) + .1 * Math.sin(TAU * s * 3 / 32)) * .5);
  for (let k = 0; k < 4; k++) {
    const root = [38, 38, 34, 33][k];
    choir(t, k * 8, 10, root + 12, .07, 2.5);
    choir(t, k * 8, 10, root + 19, .045, 3);
    t.add(k * 8, 10, s => env(s, 10, 2, 2) * .11 * (Math.sin(TAU * midi(root - 12) * s) + .5 * Math.sin(TAU * midi(root) * 1.003 * s)));
  }
  [[2.5, 74], [7, 77], [11.5, 69], [18, 72], [21.5, 74], [27, 65]].forEach(([at, n]) => {
    bell(t, at, n, .09, 5);
    bell(t, at + .45, n, .035, 4);
  });
  return t;
}
// A fight in the halls: drums and a low, restless figure.
function battle() {
  const beat = 60 / 132, t = tape(beat * 32);
  const roots = [38, 38, 34, 36, 38, 38, 41, 33];
  roots.forEach((root, bar) => {
    const at = bar * 4 * beat;
    for (let i = 0; i < 8; i++) strings(t, at + i * beat / 2, beat * .42, root + [0, 0, 12, 0, 7, 0, 10, 7][i], .2, 900);
    drum(t, at, .8, 55, .6);
    drum(t, at + 1.5 * beat, .4, 70, .35);
    drum(t, at + 2 * beat, .7, 55, .5);
    drum(t, at + 3.5 * beat, .35, 90, .25);
    for (let i = 0; i < 8; i++) tick(t, at + i * beat / 2, i % 2 ? .12 : .05);
    choir(t, at, 4 * beat, root + 24, .06, .3);
  });
  return t;
}
// Igris: fast strings in D minor, a choir, great drums and a horn line over them.
function igris() {
  const beat = 60 / 152, t = tape(beat * 64);
  const chords = [[38, 41, 45], [34, 38, 41], [36, 40, 43], [33, 37, 40], [38, 41, 45], [43, 46, 50], [34, 38, 41], [33, 37, 40]];
  for (let bar = 0; bar < 16; bar++) {
    const c = chords[bar % 8], at = bar * 4 * beat, second = bar >= 8;
    const figure = [0, 2, 1, 2, 0, 2, 1, 2, 0, 2, 1, 2, 0, 1, 2, 1];
    figure.forEach((n, i) => strings(t, at + i * beat / 4, beat * .22, c[n] + 24 + (second && i % 8 === 0 ? 12 : 0), .1, 2600));
    for (let i = 0; i < 8; i++) strings(t, at + i * beat / 2, beat * .4, c[0], .2, 700);
    c.forEach(n => choir(t, at, 4 * beat + .1, n + 24, second ? .085 : .055, .12));
    drum(t, at, .95, 48, .8);
    drum(t, at + .75 * beat, .35, 80, .2);
    drum(t, at + 1.5 * beat, .55, 60, .4);
    drum(t, at + 2 * beat, .8, 48, .6);
    drum(t, at + 3 * beat, .5, 70, .3);
    if (bar % 4 === 3) for (let i = 0; i < 6; i++) drum(t, at + (2.5 + i * .25) * beat, .3 + i * .08, 85 - i * 6, .25);
    for (let i = 0; i < 8; i++) tick(t, at + (i + .5) * beat / 2, .1);
  }
  const tune = [[0, 3, 62], [3, 1, 65], [4, 4, 69], [8, 3, 67], [11, 1, 65], [12, 4, 64], [16, 3, 62], [19, 1, 69], [20, 2, 70], [22, 2, 69], [24, 3, 65], [27, 1, 67], [28, 4, 69]];
  for (const turn of [0, 32])
    for (const [at, length, n] of tune) {
      brass(t, (turn + at) * beat, length * beat * .95, n, .2);
      if (turn) brass(t, (turn + at) * beat, length * beat * .95, n + 12, .09);
    }
  return t;
}

// ------------------------------------------------------------------------------------------------ effects
const effect = (seconds, build) => { const t = tape(seconds); build(t); return t; };
const SOUNDS = {
  ambient, battle, igris_theme: igris,
  slash: () => effect(.5, t => { sweep(t, 0, .26, 900, 5200, .55); bell(t, .09, 98, .12, .35); bell(t, .09, 91, .08, .3); }),
  blow: () => effect(.5, t => { boom(t, 0, .35, 70, .55); sweep(t, 0, .09, 2500, 500, .6); }),
  step: () => effect(.5, t => { sweep(t, 0, .36, 3000, 250, .6); boom(t, .27, .2, 55, .25); }),
  slam: () => effect(1.4, t => { sweep(t, 0, .2, 600, 4000, .4); boom(t, .12, 1.2, 38, .8); drum(t, .12, .6, 45, .8); }),
  choke: () => effect(1.1, t => {
    let phase = 0; const soft = lowpass(500);
    t.add(0, 1.1, s => { phase += (58 + 6 * Math.sin(TAU * 9 * s)) / RATE; return env(s, 1.1, .08, .3) * .5 * soft(saw(phase) + noise() * .5); });
    drum(t, .1, .35, 45, .2); drum(t, .55, .35, 45, .2);
  }),
  wake: () => effect(3, t => { brass(t, 0, 2.4, 38, .4); brass(t, .05, 2.4, 45, .25); choir(t, 0, 3, 50, .15, .8); boom(t, 0, 2, 40, .4); }),
  rune: () => effect(1.4, t => { [74, 81, 86, 93].forEach((n, i) => bell(t, i * .07, n, .22, 1.1)); sweep(t, 0, .4, 1000, 6000, .12); }),
  open: () => effect(2.2, t => { boom(t, 0, 2, 33, .5); sweep(t, 0, 1.4, 120, 2400, .35); choir(t, .2, 2, 45, .12, .6); }),
};

fs.mkdirSync(out, { recursive: true });
for (const [name, make] of Object.entries(SOUNDS)) {
  const t = make();
  let peak = 0;
  for (const v of t.data) peak = Math.max(peak, Math.abs(v));
  const scale = .89 / peak, wav = Buffer.alloc(44 + t.data.length * 2);
  wav.write('RIFF', 0); wav.writeUInt32LE(36 + t.data.length * 2, 4); wav.write('WAVEfmt ', 8); wav.writeUInt32LE(16, 16);
  wav.writeUInt16LE(1, 20); wav.writeUInt16LE(1, 22); wav.writeUInt32LE(RATE, 24); wav.writeUInt32LE(RATE * 2, 28);
  wav.writeUInt16LE(2, 32); wav.writeUInt16LE(16, 34); wav.write('data', 36); wav.writeUInt32LE(t.data.length * 2, 40);
  t.data.forEach((v, i) => wav.writeInt16LE(Math.round(v * scale * 32767), 44 + i * 2));
  const temp = path.join(os.tmpdir(), `necro_${name}.wav`);
  fs.writeFileSync(temp, wav);
  execFileSync(ffmpeg, ['-y', '-loglevel', 'error', '-i', temp, '-c:a', 'libvorbis', '-q:a', '3', path.join(out, name + '.ogg')]);
  fs.unlinkSync(temp);
  console.log(name, t.seconds.toFixed(1) + 's', fs.statSync(path.join(out, name + '.ogg')).size);
}
