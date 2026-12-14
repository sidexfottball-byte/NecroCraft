"""Generate one repeating period of mechanically interlocked hoist chain.
The authored unit is a Minecraft block (16 model units). Run from repo root.
"""
import json
from itertools import combinations
from pathlib import Path

RES = Path('src/main/resources/assets/necrocraft')
# Strips from the lower tip to the centre, then mirrored. One hollow opening.
PROFILE = [(0,1.05,2.0,0), (1.05,1.85,2.65,1.08),
           (1.85,2.65,3.10,1.70), (2.65,5.40,3.30,2.12)]
HEIGHT = 10.80
DEPTH = .76
FACES = ('north','south','west','east','up','down')

def ring(center, turn):
    volume = []
    strips = PROFILE + [(HEIGHT-b, HEIGHT-a, out, hole) for a,b,out,hole in reversed(PROFILE)]
    # Fuse the long central rails, so the bearing faces have no seam.
    strips[3:5] = [(2.65, HEIGHT-2.65, 3.30, 2.12)]
    for a,b,out,hole in strips:
        ranges = [(-out,out)] if not hole else [(-out,-hole),(hole,out)]
        for l,r in ranges:
            low,high = center-HEIGHT/2+a,center-HEIGHT/2+b
            box = ((l,low,-DEPTH),(r,high,DEPTH))
            if turn:
                box = tuple((z,y,x) for x,y,z in box)
            volume.append(box)
    return volume

def relative(i):
    return ring(2.6+i*8, i % 2)

def common_volume(a,b):
    return all(min(a[1][k],b[1][k])-max(a[0][k],b[0][k]) > .00001 for k in range(3))

# Orthogonal neighbors overlap in Y to interlock, but none of their metal shares volume.
for group_a,group_b in combinations([relative(i) for i in range(-2,6)],2):
    assert not any(common_volume(a,b) for a in group_a for b in group_b)
def cell(i):
    for (x,a,z),(xx,b,zz) in relative(i):
        low,high=max(a,0),min(b,16)
        if high-low<=.00001:
            continue
        def v(X,Y,Z): return [round(8+X,3),round(Y,3),round(8+Z,3)]
        faces={}
        for d in FACES:
            if d=='up' and b>16 or d=='down' and a<0: continue
            faces[d]={'texture':'#rim' if d in ('up','south') else '#iron'}
        yield {'from':v(x,low,z),'to':v(xx,high,zz),'faces':faces}

model={'ambientocclusion':True,
       'textures':{'particle':'necrocraft:blocks/goblin_chain_iron',
                   'iron':'necrocraft:blocks/goblin_chain_iron',
                   'rim':'necrocraft:blocks/goblin_chain_edge'},
       'elements':[box for i in range(-1,4) for box in cell(i)]}
assert len(model['elements'])<40
assert all(0<=coord<=16 for e in model['elements'] for corner in ('from','to') for coord in e[corner])
(RES/'models/block/goblin_hoist_chain.json').write_text(json.dumps(model,indent=2)+'\n')
base={}
for axis,rot in [('x',{'x':90,'y':90}),('y',{}),('z',{'x':90})]:
    for hoist in (False,True):
        name='goblin_hoist_chain' if hoist else 'goblin_chain'
        base[f'axis={axis},hoist={str(hoist).lower()}']={'model':'necrocraft:'+name,**rot}
(RES/'blockstates/goblin_chain.json').write_text(json.dumps({'variants':base},indent=2)+'\n')
print(f"{len(model['elements'])} chain pieces: bounds and neighboring links checked")

# A low perpendicular eye on a steel sole. The old bridge shoe projected one
# whole block upward and hid the first two links. Keep it elsewhere unchanged.
eye = [
    ([7.37,16,5.55],[8.63,19.65,6.65]),
    ([7.37,16,9.35],[8.63,19.65,10.45]),
    ([7.37,19.65,5.55],[8.63,20.78,10.45]),
]
for u,v in eye:
    occupied=((u[0]-8,u[1]-16,u[2]-8),(v[0]-8,v[1]-16,v[2]-8))
    assert not any(common_volume(occupied,b) for i in range(-1,4) for b in relative(i))

def part(lo,hi,material,cut=()):
    return {'from':lo,'to':hi,'faces':{d:{'texture':'#'+material} for d in FACES if d not in cut}}
sole = [part([0,0,0],[16,15.7,16],'wood'),
        part([0,15.7,0],[16,16,16],'wood',('up','down')),
        part([4.3,15.85,4.35],[11.7,16.0,11.65],'iron',('down',))]
sole += [part(u,v,'rim') for u,v in eye]
for x in (4.8,10.2):
    for z in (4.85,10.15):
        sole.append(part([x,16,z],[x+.95,16.35,z+.95],'bolt',('down',)))
# A single un-coplanar timber deck top, with a thin socket plate above it.
sole[0]['to'][1]=15.825
sole.pop(1)
sole[1]['from'][1]=15.825
shoe={'ambientocclusion':True,
      'textures':{'wood':'minecraft:blocks/planks_big_oak','particle':'minecraft:blocks/planks_big_oak',
                  'iron':'necrocraft:blocks/goblin_chain_iron','rim':'necrocraft:blocks/goblin_chain_edge',
                  'bolt':'necrocraft:blocks/goblin_chain_bolt'},'elements':sole}
from goblin_uv import constrain_uv
constrain_uv(sole)
(RES/'models/block/goblin_rig_hoist_shoe.json').write_text(json.dumps(shoe,indent=2)+'\n')
p=RES/'blockstates/goblin_rig.json'
rig=json.loads(p.read_text())
rig['variants']['kind=hoist_shoe']={'model':'necrocraft:goblin_rig_hoist_shoe'}
p.write_text(json.dumps(rig,indent=2)+'\n')
item=json.loads((RES/'models/item/goblin_rig_shoe.json').read_text())
item['parent']='necrocraft:block/goblin_rig_hoist_shoe'
(RES/'models/item/goblin_rig_hoist_shoe.json').write_text(json.dumps(item,indent=2)+'\n')
