"""Generate 32 px slate faces and seeded in-world variants (Python/Pillow)."""
import json
import math
import random
from pathlib import Path
from PIL import Image, ImageDraw

BASE = Path(__file__).resolve().parents[2] / "src/main/resources/assets/necrocraft"
N = 32
PALETTES = [
    ('goblin_slate', (55,61,68), 23),
    ('goblin_slate_dark', (44,49,56), 21),
    ('goblin_slate_folded', (51,57,65), 25),
    ('goblin_slate_vein', (64,70,78), 22),
    ('goblin_slate_broken', (52,58,65), 18),
]

def rgb(base, value):
    return tuple(max(0, min(255, q+value)) for q in base)

def tile(base, index, variant, top, amount):
    rng = random.Random(1471+23*variant+500*int(top))
    im=Image.new("RGB",(N,N))
    dx=1.2 if index in (2,4) else 0.6
    edges=[0,5,9,14,18,23,27,32]
    edges=[k+(rng.choice([-1,0,1]) if i not in (0,7) else 0) for i,k in enumerate(edges)]
    tones=[rng.randint(-5,8) for _ in edges]
    for x in range(N):
        phase=x*math.tau/N
        drift=round(dx*math.sin(phase+variant)+0.4*math.cos(3*phase-variant))
        for y in range(N):
            # The sandstone look comes from a smooth stripe. Slate needs thin chipped
            # edges, short shadows under them and several overlapping planes.
            cross=(x if top else y)
            along=(y if top else x)
            f=(cross+(drift if not top else round(1.6*math.cos(y*math.tau/N+variant))))%N
            i=max(i for i,e in enumerate(edges) if e<=f)
            line=f-edges[i]
            split=((along+7*i+11*variant)%N)
            ridge=1 if (split//5+i)%5 not in (0,4) else 0
            value=tones[i]+rng.choice([-4,-2,-1,0,0,0,1,2,4])
            value+=int(2*math.cos(phase*2+i*1.65))
            if line==0: value-=amount if ridge else amount//3
            if line==1 and ridge: value+=amount//2
            if top: value=int(value*.74)
            if index==3 and i==4 and line==1 and 3<=split<=24: value+=8
            im.putpixel((x,y),rgb(base,value))
    draw=ImageDraw.Draw(im)
    for _ in range(24 if top else 19):
        x,y=rng.randrange(1,N-4),rng.randrange(1,N-2)
        n=rng.randrange(1,5)
        step=rng.choice([0,0,0,1,-1])
        v=rng.choice([-13,-9,8,11])
        draw.line((x,y,x+n,y+step),fill=rgb(im.getpixel((x,y)),v))
    return im

def dump(folder, name, data):
    dst=BASE/folder/(name+'.json')
    dst.parent.mkdir(parents=True,exist_ok=True)
    dst.write_text(json.dumps(data,indent=2)+'\n')

def main():
    for index,(name,base,amount) in enumerate(PALETTES):
        models=[]
        for variant in range(3):
            suffix=f'{name}_{variant}'
            for face in ['side','face']:
                path=BASE/'textures/blocks/slate'/f'{suffix}_{face}.png'
                path.parent.mkdir(parents=True,exist_ok=True)
                tile(base,index,variant,face=='face',amount).save(path,optimize=True)
            side=f'necrocraft:blocks/slate/{suffix}_side'
            face=f'necrocraft:blocks/slate/{suffix}_face'
            dump('models/block',suffix,{'parent':'block/cube_bottom_top','textures':{'side':side,'top':face,'bottom':face}})
            models.append({'model':'necrocraft:'+suffix})
        dump('blockstates',name,{'variants':{'normal':models}})
if __name__=='__main__': main()
