#!/usr/bin/env python3
"""Build original Necromancer cues from oscillators and seeded noise (no samples)."""
from pathlib import Path
import math
import argparse
import subprocess
import numpy as np
from scipy.signal import butter, sosfilt

SR = 32000
TAU = 2*np.pi
RNG = np.random.default_rng(20261213)

def seconds(d):
    return np.arange(round(d*SR), dtype=np.float64) / SR

def window(t, fade=0.008, end=0.075):
    return np.clip(t / fade, 0, 1) * np.clip((t[-1] - t) / end, 0, 1)

def voice(d, f0, f1=None, shape=.31, attack=.018, decay=2.7, mod=0, rate=8, bend=1):
    t = seconds(d)
    f = f0 if f1 is None else f0 + (f1-f0)*(t/d)**bend
    phase = TAU*np.cumsum(np.broadcast_to(f,t.shape))/SR + mod*np.sin(TAU*rate*t)
    a = np.sin(phase) + shape*(.65*np.sin(phase*2) + .4*np.sin(phase*3) + .2*np.sin(phase*5))
    return a * window(t, attack, min(d*.3,.1)) * np.exp(-decay*t/d)

def grit(d, lo, hi, attack=.012, decay=3, pulse=0, style=0):
    t = seconds(d)
    n = RNG.standard_normal(len(t))
    x = sosfilt(butter(2,[lo,hi],fs=SR,btype='bandpass',output='sos'), n)
    x *= .44/max(.02,np.std(x))
    if pulse:
        x *= (.68 + .32*np.cos(TAU*pulse*t + style*np.sin(t*21)))**2
    return x*window(t,attack,min(d*.28,.14))*np.exp(-decay*t/d)

def hit(d, base, lo, hi, weight=.57):
    return weight*voice(d,base*1.35,base,.33,.003,6,bend=.24) + grit(d,lo,hi,.002,5)*.8

def bell(d, f, attack=.005, decay=4):
    t = seconds(d)
    rows = [(1.,.55,1.),(1.47,.31,1.3),(2.09,.2,1.65),(2.91,.12,2.4),(4.15,.048,3.8)]
    return sum(a*np.sin(TAU*r*f*t) * np.exp(-decay*s*t/d) for r,a,s in rows)*window(t,attack,min(.12,d*.3))

def mix(d,*events):
    x = np.zeros(round(d*SR))
    for delay, gain, source in events:
        k = round(delay*SR)
        count = min(len(x)-k,len(source))
        if count>0:
            x[k:k+count] += gain*source[:count]
    return x

def stones(n,d,span,lo=270,hi=480,scale=1.):
    return [(span*(i/max(n-1,1))**1.25,scale*RNG.uniform(.4,.99),hit(d,float(RNG.uniform(lo,hi)),260,3200,.30)) for i in range(n)]

def warp(d,down=False,bright=True):
    fa,fb = (580,105) if down else (140,640)
    t = seconds(d)
    gate = .34 + .66*np.sin(TAU*(11*t+19*t*t))**2
    return gate*(.53*voice(d,fa,fb,.4,.024,.8,.41,18,.65)+.7*grit(d,420,3100 if bright else 2200,.035,1.,19,1))

def make():
    cues={}
    cues['cast_charge']=mix(.53,(0,.77,warp(.46,False)),(.17,.55,bell(.34,255)),(.3,.3,bell(.22,381)))
    cues['cast_burst']=mix(.52,(0,.80,hit(.36,92,190,4200)),(.016,.65,warp(.37,True)),(.052,.7,bell(.43,201)),*stones(3,.13,.22,120,255,.25))
    cues['summon']=mix(.98,(0,.69,grit(.72,100,1400,.03,1,7)),(.03,.52,voice(.79,58,98,.3,.046,1.2,.7,7)),*stones(7,.17,.62,222,485,.55),(.39,.21,bell(.5,333)),(.43,.39,bell(.55,229)))
    cues['slam']=mix(.77,(0,1.06,hit(.50,51,160,4300,.88)),(.005,.62,voice(.55,42,33,.3,.008,5)),(.025,.36,grit(.59,90,850,.019,3)),*stones(8,.17,.46,86,143,.40))
    cues['ritual']=mix(1.51,(0,.76,voice(1.41,59,80,.26,.12,1.,.76,8)),(.09,.42,grit(1.34,220,2100,.12,1.9,14,1)),(.11,.67,bell(1.28,159)),(.33,.56,bell(1.08,244)),(.62,.54,bell(.88,334)),(.91,.42,bell(.57,404)))
    cues['stun']=mix(.75,(0,.75,hit(.29,171,300,3300)),(.011,.78,bell(.72,219,.01,2.9)),(.054,.26,bell(.62,171,.008,2.2)),(.084,.27,grit(.63,450,1900,.04,2,23)))
    cues['roar']=mix(1.28,(0,.84,voice(1.14,58,39,.63,.057,.95,1.7,11,.5)),(.012,.8,grit(1.12,160,2700,.095,1.4,17,1.6)),(.082,.55,voice(.86,109,66,.66,.07,2.1,1.5,23,.4)),(.15,.43,voice(.92,74,41,.63,.07,1.7,1.2,12)),(.09,.34,hit(.36,51,120,1300)))
    cues['cleave_windup']=mix(.31,(0,.8,grit(.31,170,2350,.09,.75,8)),(.021,.6,warp(.28,False,False)))
    cues['cleave']=mix(.36,(0,.93,grit(.31,510,5070,.013,4.2)),(.006,.43,voice(.22,476,124,.16,.012,3.2,.55,13)),(.018,.28,bell(.31,313,.005,7)),(.03,.5,hit(.18,117,470,3300)))
    cues['cleave_finish']=mix(.46,(0,.94,grit(.35,380,3650,.009,3.1)),(.01,.7,hit(.40,79,230,2700,.57)),(.021,.42,warp(.26,True)),(.06,.3,bell(.39,179,.009,4.5)))
    cues['beam_charge']=mix(.49,(0,.66,warp(.48)),(.04,.44,voice(.45,170,380,.45,.085,.65,.3,14)),(.13,.5,bell(.32,298)),(.24,.43,grit(.25,980,3920,.074,.9,35)))
    cues['beam_fire']=mix(.86,(0,.99,hit(.48,62,640,5200,.79)),(.007,.65,voice(.65,196,86,.68,.007,2.5,1.2,28,.26)),(.03,.58,grit(.70,710,3500,.015,2.6,42,.73)),(.054,.41,bell(.78,448,.013,3.4)),(.06,.36,warp(.48,True)))
    cues['blink_out']=mix(.42,(0,.95,warp(.36,True)),(.014,.63,grit(.34,520,3830,.025,1.6,19)),(.082,.34,bell(.27,384,.009,5.6)))
    cues['blink_in']=mix(.37,(0,.76,warp(.33)),(.018,.68,hit(.24,135,350,4900,.37)),(.09,.48,bell(.26,236,.007,4.7)))
    cues['spin']=mix(.30,(0,.86,grit(.28,350,4300,.027,2.4,19)),(.008,.66,voice(.23,253,141,.27,.01,1.75,1,20)),(.014,.48,bell(.25,263,.007,4.8)))
    cues['flight_start']=mix(1.12,(0,.6,voice(1,39,103,.28,.036,1.35,.8,11)),(.032,.64,grit(1.04,160,1700,.093,1.1,10)),(.11,.74,warp(.72,False,False)),(.40,.49,bell(.69,188,.07,2.7)))
    cues['flight_step']=mix(.28,(0,.55,hit(.18,140,450,3400,.35)),(.003,.71,bell(.25,360,.005,4.8)))
    cues['bolt_charge']=mix(.53,(0,.75,voice(.51,166,497,.42,.04,.65,.7,25)),(.055,.64,grit(.44,640,3600,.065,1.1,33)),(.27,.44,bell(.24,611)))
    cues['bolt_hit']=mix(.49,(0,.99,grit(.38,670,5450,.003,3.7,36)),(.004,.9,hit(.34,72,280,4900,.87)),(.024,.47,voice(.38,457,142,.6,.003,3.9,.76,51,.55)),(.038,.37,bell(.44,307)))
    cues['echo_call']=mix(.84,(0,.58,voice(.77,148,106,.22,.038,1.5,.9,9)),(.08,.58,bell(.75,178,.025,2.5)),(.18,.48,bell(.62,238,.024,3)),(.31,.41,grit(.49,390,2300,.08,1.5,11)))
    cues['echo_burst']=mix(.53,(0,.8,hit(.44,71,120,2300)),(.025,.67,warp(.42,True,False)),(.11,.26,bell(.40,239,.06,3.45)))
    cues['landing']=mix(.78,(0,.9,hit(.58,47,83,3110,.91)),(.009,.39,voice(.65,57,38,.22,.006,5.1)),(.032,.61,grit(.51,115,1570,.016,2.3)),*stones(6,.17,.44,147,265,.39))
    cues['death']=mix(1.79,(0,.92,voice(1.38,91,36,.48,.034,1.5,1.1,8,.35)),(.05,.69,grit(1.44,260,2590,.076,1.7,12)),(.11,.66,bell(1.56,144,.025,2.8)),(.53,.46,bell(1.2,199,.05,2.9)),(.77,.42,bell(.97,291,.048,2.58)),*stones(6,.19,.59,171,346,.39))
    cues['armored']=mix(.38,(0,.9,bell(.37,341,.002,5.1)),(.008,.53,hit(.21,146,630,5500,.39)),(.031,.28,bell(.30,477,.006,6.1)))
    cues['hurt']=mix(.39,(0,.68,voice(.36,113,62,.50,.017,2,1.1,13)),(.003,.72,grit(.33,250,2650,.021,1.55,19)),(.038,.41,bell(.29,191,.008,4.5)))
    cues['spin_windup']=mix(.46,(0,.86,grit(.43,180,2850,.15,.55,13)),(.032,.59,voice(.40,100,289,.3,.11,.73,.6,11)),(.20,.34,bell(.24,206)))
    cues['step']=mix(.22,(0,.77,hit(.19,88,250,2900,.55)),(.018,.28,bell(.18,360,.005,6.5)),(.025,.39,grit(.16,510,2600,.02,3.8)))
    cues['beam_focus']=mix(.41,(0,.62,voice(.39,193,274,.34,.041,.88,.36,11)),(.028,.64,bell(.38,318,.013,3.3)),(.18,.48,bell(.22,483,.018,2.4)))
    return cues

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('out',type=Path)
    args=parser.parse_args()
    args.out.mkdir(parents=True,exist_ok=True)
    cues=make()
    for name,x in cues.items():
        x=np.tanh(1.3*x/(.028+np.max(np.abs(x))))*.78
        if name in ('flight_step','cleave_windup','echo_call'):
            x *= .72
        x *= window(seconds(len(x)/SR),.002,.021)
        subprocess.run(['ffmpeg','-loglevel','error','-y','-f','s16le','-ar',str(SR),'-ac','1','-i','pipe:0','-c:a','libvorbis','-q:a','4',str(args.out/(name+'.ogg'))],
            input=np.asarray(32767*x,dtype='<i2').tobytes(),check=True)
    print(f"Generated {len(cues)} original mono cues.")
if __name__=='__main__':
    main()
