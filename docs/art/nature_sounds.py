#!/usr/bin/env python3
"""Synthesizes the ambient nature sounds (mountain wind, forest and spruce-forest birdsong) from scratch.

No recordings are used: wind is shaped noise with slow gusts, birds are frequency-swept sine whistles.
Run: python3 docs/art/nature_sounds.py   (needs numpy and ffmpeg with libvorbis).
Writes mono .ogg files into src/main/resources/assets/necrocraft/sounds/nature.
"""
import os
import subprocess
import tempfile
import wave
import numpy as np

SR = 44100
OUT = os.path.join(os.path.dirname(__file__), '..', '..', 'src', 'main', 'resources', 'assets', 'necrocraft', 'sounds', 'nature')
rng = np.random.default_rng(20261219)


def spectral_filter(x, gain_of_freq):
    X = np.fft.rfft(x)
    f = np.fft.rfftfreq(len(x), 1 / SR)
    return np.fft.irfft(X * gain_of_freq(f), len(x))


def smooth_random(n, points, lo, hi):
    """A slow random curve through `points` random values, cosine-interpolated."""
    v = rng.uniform(lo, hi, points)
    t = np.linspace(0, points - 1, n)
    i = np.floor(t).astype(int).clip(0, points - 2)
    u = t - i
    u = (1 - np.cos(np.pi * u)) / 2
    return v[i] * (1 - u) + v[i + 1] * u


def fade(x, seconds):
    n = int(seconds * SR)
    ramp = (1 - np.cos(np.linspace(0, np.pi, n))) / 2
    x[:n] *= ramp
    x[-n:] *= ramp[::-1]
    return x


def wind(seconds=9.0):
    n = int(seconds * SR)
    noise = rng.standard_normal(n)
    # Body: brown-ish rumble rolled off above ~500 Hz.
    body = spectral_filter(noise, lambda f: 1 / (1 + (f / 140) ** 1.0) / (1 + (f / 520) ** 4))
    # Howl: a band of noise around 300-700 Hz whose centre drifts with the gusts.
    howl = np.zeros(n)
    block = 4096
    centre = smooth_random(n, 6, 280, 700)
    hn = rng.standard_normal(n)
    for s in range(0, n, block // 2):
        seg = hn[s:s + block]
        if len(seg) < 64:
            break
        c = centre[min(n - 1, s + len(seg) // 2)]
        win = np.hanning(len(seg))
        filt = spectral_filter(seg * win, lambda f: np.exp(-((f - c) / (c * 0.12)) ** 2))
        howl[s:s + len(seg)] += filt
    gust = smooth_random(n, 7, 0.25, 1.0) ** 1.5
    whistle = smooth_random(n, 5, 0.0, 1.0) ** 3
    x = body / np.std(body) * 0.55 * (0.5 + 0.5 * gust) + howl / (np.std(howl) + 1e-9) * 0.28 * gust * (0.4 + whistle)
    x = fade(x, 1.6)
    return x / np.max(np.abs(x)) * 0.7


def tone(freqs, seconds, harmonics=(1.0, 0.12, 0.03), vibrato=0.0, vib_rate=30.0):
    """A whistle following a frequency curve (array or callable of t in [0, 1])."""
    n = int(seconds * SR)
    t = np.linspace(0, 1, n, endpoint=False)
    f = freqs(t) if callable(freqs) else np.interp(t, np.linspace(0, 1, len(freqs)), freqs)
    if vibrato:
        f = f * (1 + vibrato * np.sin(2 * np.pi * vib_rate * t * seconds))
    phase = 2 * np.pi * np.cumsum(f) / SR
    y = sum(a * np.sin((k + 1) * phase) for k, a in enumerate(harmonics))
    env = np.sin(np.pi * t) ** 0.6 * np.minimum(1, (1 - t) * 8)
    return y * env


def place(buf, sound, at):
    i = int(at * SR)
    end = min(len(buf), i + len(sound))
    buf[i:end] += sound[:end - i]


def forest_song(variant):
    """Warbler / robin-like phrases: quick runs of bright notes, a second bird answering further off."""
    buf = np.zeros(int(3.2 * SR))
    t = 0.05
    notes = [7, 9, 6][variant]
    base = [3200, 2700, 3600][variant]
    for k in range(notes):
        f0 = base * rng.uniform(0.85, 1.25)
        kind = (k + variant) % 3
        if kind == 0:
            s = tone(lambda u: f0 * (1.3 - 0.5 * u), rng.uniform(0.07, 0.11))
        elif kind == 1:
            s = tone(lambda u: f0 * (0.8 + 0.6 * np.sin(np.pi * u)), rng.uniform(0.09, 0.14))
        else:
            s = tone(lambda u: f0 * (0.9 + 0.35 * u), rng.uniform(0.05, 0.08), vibrato=0.04, vib_rate=45)
        place(buf, s * rng.uniform(0.6, 1.0), t)
        t += len(s) / SR + rng.uniform(0.03, 0.09)
    # trill at the end
    tr0 = t + 0.05
    for k in range(6 + variant * 2):
        place(buf, tone(lambda u: base * 1.35 * (1.1 - 0.3 * u), 0.035) * 0.7, tr0 + k * 0.045)
    # distant answer
    for k in range(3):
        place(buf, tone(lambda u: base * 0.9 * (1.2 - 0.4 * u), 0.08) * 0.22, 2.25 + k * 0.17)
    buf = fade(buf, 0.02)
    return buf / np.max(np.abs(buf)) * 0.6


def spruce_song(variant):
    """Clear slow whistles of the northern forest: a chickadee-like 'fee-bee', a sparrow-like long whistle and triplets."""
    buf = np.zeros(int(3.6 * SR))
    if variant == 0:      # fee-bee, twice
        for start in (0.1, 1.6):
            place(buf, tone(lambda u: 4000 + 0 * u, 0.42, harmonics=(1.0, 0.04)), start)
            place(buf, tone(lambda u: 3550 - 120 * u, 0.5, harmonics=(1.0, 0.04)), start + 0.5)
    elif variant == 1:    # long whistle then falling triplets
        place(buf, tone(lambda u: 3100 + 0 * u, 0.75, harmonics=(1.0, 0.05)), 0.1)
        place(buf, tone(lambda u: 3900 + 0 * u, 0.6, harmonics=(1.0, 0.05)), 0.95)
        t = 1.65
        for k in range(4):
            for j, f in enumerate((4200, 3900, 3600)):
                place(buf, tone(lambda u, f=f: f + 0 * u, 0.12, harmonics=(1.0, 0.05)) * 0.8, t)
                t += 0.14
    else:                 # thrush-like spiralling flute, rising
        t = 0.1
        for k in range(5):
            f0 = 2200 + k * 260
            place(buf, tone(lambda u, f0=f0: f0 * (1 + 0.15 * np.sin(2 * np.pi * 3 * u)), 0.32, harmonics=(1.0, 0.25, 0.08)), t)
            t += 0.36
        place(buf, tone(lambda u: 4100 * (1 - 0.2 * u), 0.5, harmonics=(1.0, 0.1)) * 0.6, t + 0.1)
    buf = fade(buf, 0.02)
    return buf / np.max(np.abs(buf)) * 0.55


def write_ogg(name, x):
    os.makedirs(OUT, exist_ok=True)
    pcm = (np.clip(x, -1, 1) * 32000).astype('<i2')
    with tempfile.NamedTemporaryFile(suffix='.wav', delete=False) as tmp:
        path = tmp.name
    with wave.open(path, 'wb') as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(pcm.tobytes())
    subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-i', path, '-ac', '1', '-c:a', 'libvorbis', '-q:a', '3',
                    os.path.join(OUT, name + '.ogg')], check=True)
    os.remove(path)


if __name__ == '__main__':
    for i in range(3):
        write_ogg('wind%d' % (i + 1), wind())
        write_ogg('birds_forest%d' % (i + 1), forest_song(i))
        write_ogg('birds_spruce%d' % (i + 1), spruce_song(i))
    print('sounds written to', os.path.normpath(OUT))
