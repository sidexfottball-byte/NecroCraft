"""Generate chain models and dedicated forged-iron textures for the ravine."""
from pathlib import Path
import random,json
from PIL import Image
BASE=Path(__file__).resolve().parents[2]/'src/main/resources/assets/necrocraft'
DIRECTIONS=('north','south','east','west','up','down')

from goblin_uv import constrain_uv

def output(name,data):
 constrain_uv(data.get("elements", []))
 (BASE/name).write_text(json.dumps(data,indent=2)+'\n')

def box(lo,hi,material='iron',rim=False):
 faces={}
 for face in DIRECTIONS:
    color=('bolt' if material=='bolt' else 'edge' if face in ('up','south') and rim else material)
    faces[face]={'texture':'#'+color}
 return {'from':lo,'to':hi,'faces':faces}

def model(pieces):
 return {'textures':{k:f'necrocraft:blocks/goblin_chain_{v}' for k,v in [('particle','iron'),('iron','iron'),('edge','edge'),('bolt','bolt')]},'elements':pieces}

def ring(y,twist=False):
 # 9.6 px long with 8 px spacing: adjacent links interpenetrate through the open center,
 # not by merging solid rims. The end link overlaps the neighbouring block by .8 px.
 def segment(x1,y1,x2,y2):
    if twist:return box([7.25,y+y1,x1],[8.75,y+y2,x2],rim=True)
    return box([x1,y+y1,7.25],[x2,y+y2,8.75],rim=True)
 return [segment(5.15,-3.3,6.45,3.3),segment(9.55,-3.3,10.85,3.3),
         segment(6.45,-4.8,9.55,-3.3),segment(6.45,3.3,9.55,4.8),
         segment(5.8,-4.05,6.45,-3.3),segment(9.55,-4.05,10.2,-3.3),
         segment(5.8,3.3,6.45,4.05),segment(9.55,3.3,10.2,4.05)]

def rotate(piece,clockwise):
 # Vertical to horizontal with the link plane rotated the same way as the blockstate.
 lo,hi=piece['from'],piece['to']
 if clockwise:
    return box([16-hi[1],lo[0],lo[2]],[16-lo[1],hi[0],hi[2]],rim=True)
 return box([lo[1],16-hi[0],lo[2]],[hi[1],16-lo[0],hi[2]],rim=True)

def fitting(up):
 # East-facing default: plane at x=16 against the wood; two layers for readable weight.
 arr=[box([14.25,4,4],[16,12,12],rim=True),
      box([12.75,6,6],[14.5,10,10],rim=True),
      box([9.7,7.1,6.75],[13,8.9,9.25],rim=True)]
 for y in (5,10):
    for z in (5,10):
        arr.append(box([13.65,y,z],[14.4,y+1,z+1],'bolt'))
 # Open, smaller terminal link facing the long run, with its back in the projecting lug.
 arr.extend([box([.65,5.5,7.15],[9.8,6.8,8.85],rim=True),
             box([.65,9.2,7.15],[9.8,10.5,8.85],rim=True),
             box([-.7,6.8,7.15],[.65,9.2,8.85],rim=True),
             box([8.5,6.8,7.15],[9.8,9.2,8.85],rim=True)])
 if up:
    arr.extend([box([6.7,8,6.7],[9.3,10.6,9.3],rim=True),*ring(12,True)])
 return arr

r=random.Random(3367)
for n,base in [('iron',(67,70,72)),('edge',(96,99,102)),('bolt',(117,120,121))]:
 im=Image.new('RGB',(16,16))
 for y in range(16):
    for x in range(16):
        d=r.randint(-11,10)+(4 if (x+y)%11==0 else 0)
        rgb=tuple(c+d for c in base)
        if n=='iron' and (x*7+y*13)%47==0:rgb=(91+d,70+d,57+d)
        im.putpixel((x,y),rgb)
 im.save(BASE/f'textures/blocks/goblin_chain_{n}.png',optimize=True)

output('models/block/goblin_chain.json',model(ring(4)+ring(12,True)))
output('models/block/goblin_chain_anchor.json',model(fitting(False)))
output('models/block/goblin_chain_anchor_riser.json',model(fitting(True)))
# Same plate, rotated onto the underside of the timber across the riser.
up=[]
for q in fitting(False):
 lo,hi=q['from'],q['to']
 up.append(box([16-hi[1],lo[0],lo[2]],[16-lo[1],hi[0],hi[2]],'bolt' if q['faces']['up']['texture']=='#bolt' else 'iron',rim=True))
output('models/block/goblin_chain_anchor_top.json',model(up))
variants={}
for post in ('east','west','up'):
 for riser in ('false','true'):
    suffix='_top' if post=='up' else '_riser' if riser=='true' else ''
    d={'model':'necrocraft:goblin_chain_anchor'+suffix}
    if post=='west':d['y']=180
    variants[f'post={post},riser={riser}']=d
output('blockstates/goblin_chain_anchor.json',{'variants':variants})
