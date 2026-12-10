"""Render the mono positional chain cue from original modeled impacts."""
import math, pathlib, random, subprocess, wave
from array import array
sr=44100
rng=random.Random(2196)
taps=[(.04,.75),(.18,.21),(.26,.36),(.32,.23),(.49,.71),(.55,.29),(.65,.35),(.75,.28),
      (.97,.85),(1.04,.45),(1.14,.32),(1.22,.48),(1.38,.83),(1.45,.34),(1.58,.22)]
a=[0.] * round(sr*2.46)
for mark,gain in taps:
    off=round(mark*sr)
    frequencies=[f*rng.uniform(.90,1.11) for f in (157,301,533,808,1337,2146,3111,4255,5872)]
    phases=[rng.uniform(-math.pi,math.pi) for f in frequencies]
    fade=[(3.0+i*.72)*rng.uniform(.85,1.2) for i in range(len(phases))]
    last=0
    for i in range(min(len(a)-off,int(sr*.60))):
        t=i/sr
        # A hard initial scraping sound gives way to several unrelated ringing modes.
        white=rng.uniform(-1,1); high=white-last; last=white
        v=high*.34*math.exp(-145*t)
        for j,(freq,phase,rate) in enumerate(zip(frequencies,phases,fade)):
            v+=math.sin(math.tau*freq*t+phase)*math.exp(-rate*t)*(0.145 if j<3 else .126)
        a[off+i]+=v*gain*(1-math.exp(-500*t))
for delay,g in [(.082,.18),(.143,.16),(.21,.10),(.35,.08),(.49,.07)]:
    delta=round(delay*sr)
    for i in range(len(a)-1,delta,-1):a[i]+=g*a[i-delta]
peak=max(map(abs,a))
pcm=array('h',(int(28000*v/peak*min(1,(len(a)-i)/(sr*.13))) for i,v in enumerate(a)))
path=pathlib.Path('src/main/resources/assets/necrocraft/sounds/goblin/mine_chain.ogg')
with wave.open('/tmp/necro-mine-chain.wav','wb') as w:
    w.setparams((1,2,sr,0,'NONE','not compressed'));w.writeframes(pcm.tobytes())
subprocess.run(['ffmpeg','-v','error','-y','-i','/tmp/necro-mine-chain.wav','-c:a','libvorbis','-q:a','4',str(path)],check=True)
