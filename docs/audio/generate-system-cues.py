#!/usr/bin/env python3
"""Deterministic original procedural Foley. Requires numpy, scipy and FFmpeg/libvorbis."""
import hashlib, json, math, subprocess, sys, zipfile
from pathlib import Path
import numpy as np
from scipy import signal

BASE_SHA = "ef2513c38c39480002ead38993a8b5ed6db70cbf44f6b36080e2c862040163f8"
SR = 44100
rng = np.random.default_rng(17252026)
OUT = Path(sys.argv[2])
base = Path(sys.argv[1])
with base.open("rb") as f:
    assert hashlib.file_digest(f, "sha256").hexdigest() == BASE_SHA
ASSET = OUT / "src/main/resources/assets/necrocraft"
SOUND = ASSET / "sounds"
SOUND.mkdir(parents=True, exist_ok=True)
L = (("gate_stone_open", .724, -7.5),
     ("hud_glass_click", .142, -19.0),
     ("gate_race_warn", .247, -17.0),
     ("gate_race_tick", .100, -22.0))

def noise(t, lo, hi):
    s = signal.sosfilt(signal.butter(2, [lo, hi], btype="bandpass", fs=SR, output="sos"),
                       rng.standard_normal(len(t)))
    return s / max(np.sqrt(np.mean(s*s)), 1e-9)

def ring(t, f, tau, attack=.002, delay=0, glide=0):
    x = np.maximum(0, t-delay)
    a = (1-np.exp(-x/attack))*np.exp(-x/tau)
    return a*np.sin(2*np.pi*(f*x + glide*x*x))

def grains(t, lo, hi, attack, decay, delay=0):
    x = np.maximum(0,t-delay)
    return noise(t,lo,hi)*(1-np.exp(-x/attack))*np.exp(-x/decay)

def wave(key,t):
    if key == "gate_stone_open":
        # Low mass plus modest mid harmonics for small speakers. The rough slide settles into one thud.
        x = np.maximum(0,t-.013)
        shove = (1-np.exp(-x/.053)) * np.exp(-x/.205) * (1+.1*np.sin(2*np.pi*23*x))
        rough = (.54*noise(t,62,248)+.19*noise(t,250,641)+.032*noise(t,810,1610))*shove
        body = .44*ring(t,83,.22,.033,.012,-18) + .19*ring(t,157,.19,.028,.02,-16) + .12*ring(t,242,.14,.03,.027,-13)
        settle = .44*ring(t,70,.104,.008,.332,-12)+.16*ring(t,143,.092,.006,.332,-10)
        settle += .18*grains(t,113,454,.009,.064,.332)
        return rough+body+settle
    if key == "hud_glass_click":
        return (.51*ring(t,1260,.019,.0015,.003)+.30*ring(t,2177,.012,.0014,.003)
                +.19*ring(t,3084,.008,.0014,.0035)+.11*grains(t,930,3420,.0016,.009,.003)
                +.06*ring(t,870,.010,.003,.017))
    if key == "gate_race_warn":
        return (.76*ring(t,482,.069,.014,.003,-10)+.27*ring(t,735,.041,.014,.024,-16)
                +.29*ring(t,389,.047,.013,.069,-8)+.04*grains(t,700,1500,.013,.05,.01))
    if key == "gate_race_tick":
        return (.58*ring(t,932,.016,.002,.003)+.22*ring(t,1454,.009,.0015,.003)
                +.15*grains(t,750,2050,.002,.011,.003)+.08*ring(t,584,.011,.003,.006))
    raise ValueError(key)

def command(args,payload=None):
    return subprocess.run(["ffmpeg","-v","error","-y",*args],input=payload,check=True,capture_output=True).stdout

def encode(a,args,output):
    command(["-f","f32le","-ar",str(SR),"-ac","1","-i","-","-map_metadata","-1","-fflags","+bitexact","-flags:a","+bitexact",*args,str(output)],a.astype("<f4").tobytes())

def dec(path):
    return np.frombuffer(command(["-i",str(path),"-f","f32le","-ar",str(SR),"-ac","1","-"]),"<f4")

def db(a):
    return 20*math.log10(max(float(a),1e-10))

originals={}
report=["All four sounds are original deterministic synthesis. No external recordings.",
        "Decoded Vorbis (mono, 44.1 kHz):", "event | duration (s) | peak (dBFS) | RMS (dBFS) | onset at -60 dBFS (ms) | bytes"]
for key,duration,peak in L:
    t=np.arange(round(SR*duration))/SR
    a=wave(key,t)
    a-=np.mean(a)
    n=min(round(SR*.032),len(a)//3)
    a[-n:]*=np.cos(np.linspace(0,np.pi/2,n))**2
    a[:80]*=np.sin(np.linspace(0,np.pi/2,80))**2
    a*=10**(peak/20)/np.max(np.abs(a))
    path=SOUND/(key+".ogg")
    encode(a,["-c:a","libvorbis","-q:a","4","-serial_offset",str(len(originals)+100)],path)
    pcm=dec(path)
    onset=np.flatnonzero(np.abs(pcm)>=.001)[0]/SR
    p,r=db(np.max(np.abs(pcm))),db(np.sqrt(np.mean(pcm*pcm)))
    assert p < -3 and 0.05 < len(pcm)/SR < 0.8 and onset < 0.04 and np.isfinite(pcm).all()
    report.append(f"{key} | {len(pcm)/SR:.3f} | {p:.1f} | {r:.1f} | {1000*onset:.1f} | {path.stat().st_size}")
    originals[key]=pcm

with zipfile.ZipFile(base) as z:
    data=z.read("assets/necrocraft/sounds.json").decode("utf-8")
previous=json.loads(data)
addition={key:{"sounds":["necrocraft:"+key]} for key,_,_ in L}
assert not set(previous)&set(addition)
idx=data.rfind("}")
while data[idx-1].isspace():
    idx-=1
lines=["  "+json.dumps(key)+": "+json.dumps(value,separators=(",",": "),ensure_ascii=False) for key,value in addition.items()]
updated=data[:idx]+",\n"+",\n".join(lines)+data[idx:]
assert json.loads(updated)==(previous|addition)
(ASSET/"sounds.json").write_bytes(updated.encode("utf-8"))

places=[(.25,"gate_stone_open"),(1.3,"hud_glass_click"),(2.1,"gate_race_warn"),
        (2.9,"gate_race_tick"),(3.9,"gate_race_tick"),(4.9,"gate_race_tick")]
preview=np.zeros(round(5.4*SR))
for start,key in places:
    a=originals[key]
    i=round(start*SR); preview[i:i+len(a)]+=a
encode(preview,["-c:a","aac","-b:a","96k","-movflags","+faststart"],OUT/"N18h-Original-Sound-Preview.m4a")
(OUT/"QA-Audio.txt").write_text("\n".join(report)+
    "\n\nSource preview, NOT in-game capture. Levels unchanged.\n"+
    "\n".join(f"{time:.2f}s — {key}" for time,key in places)+"\n",encoding="utf-8")
print("\n".join(report))
