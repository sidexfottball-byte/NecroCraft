"""Small original percussion, cloth, liquid and string sounds synthesized for Copper Mug."""
from pathlib import Path
import math,random,subprocess,wave,array
rng=random.Random(6312)
root=Path('src/main/resources/assets/necrocraft/sounds/mug')
root.mkdir(parents=True,exist_ok=True)
rate=22050
pads={
 'wood':(.19,(120,390,610),29,.42,False),
 'dish':(.33,(510,1011,1540,2120),10,.16,False),
 'iron':(.47,(310,712,1229,2387),11,.18,False),
 'cloth':(.32,(80,134,283),16,.74,False),
 'water':(.40,(280,466,677),13,.44,True),
 'plucked':(.61,(196,392,588,783),7,.064,False),
 'flame':(.36,(108,177,291),18,.8,False),
 'scale':(.25,(780,930,1470),18,.12,False),
 'grind':(.44,(93,265,580),10,.57,True),
}
for name,(length,bands,decay,grain,warble) in pads.items():
 w=array.array('h');n0=0
 for i in range(round(length*rate)):
    t=i/rate;env=min(1.,t/.003)*math.exp(-t*decay)*min(1.,max(0.,(length-t)*45))
    signal=sum(math.sin(t*math.tau*f + (math.sin(t*83)*2.1 if warble else 0))/(j+1)**1.37 for j,f in enumerate(bands))
    prev=n0;n0=n0*.67+(rng.random()*2-1)*.33
    texture=n0*1.6+(n0-prev)*1.6
    v=env*(signal*(1-grain)*.75 + grain*texture)
    w.append(round(max(-.95,min(.95,v))*24200))
 fn=root/(name+'.wav')
 with wave.open(str(fn),'wb') as f:f.setparams((1,2,rate,0,'NONE','not compressed'));f.writeframes(w.tobytes())
 subprocess.run(['ffmpeg','-hide_banner','-loglevel','error','-y','-i',str(fn),'-c:a','libvorbis','-q:a','4',str(fn.with_suffix('.ogg'))],check=True)
 fn.unlink()
