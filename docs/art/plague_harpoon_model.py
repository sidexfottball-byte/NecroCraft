"""Bake seven poses of the Plague harpoon from the same solid 3D parts."""
import json
from pathlib import Path
from PIL import Image
import random

root=Path(__file__).resolve().parents[2]/'src/main/resources/assets/necrocraft'
colors={'wood':(95,59,34),'dark':(40,48,45),'steel':(132,152,145),'bronze':(166,111,53),'rope':(188,150,95)}
faces=('north','south','east','west','up','down')

def part(a,b,mat,angle=0,pivot=None):
    return dict({'from':a,'to':b,'faces':{f:{'texture':'#'+mat} for f in faces}},
                **({'rotation':{'origin':pivot,'axis':'z','angle':angle}} if angle else {}))

def pose(n):
    e=[part([6.8,1,6.7],[9.2,11.5,9.3],'wood'),part([6.5,.9,6.4],[9.5,2.05,9.6],'bronze'),
       part([6.35,5.3,6.3],[9.65,11.9,9.7],'dark'),part([7.1,10.9,6.15],[8.9,12.45,9.85],'steel'),
       part([6.1,7,6.15],[9.9,7.7,9.85],'bronze'),part([7.3,3,8.55],[8.7,7.0,10.45],'wood',22.5,[8,6.9,8.9]),
       part([7.05,2.8,9.95],[8.95,4.2,10.9],'dark'),part([6.1,6.3,5.7],[9.9,6.85,6.35],'steel')]
    # A side-mounted drum. The raised bronze crank travels around its axle during rewind.
    e += [part([4.35,5.85,6.45],[6.45,9.4,9.55],'dark'),part([4.05,6.15,6.65],[4.65,9.1,9.35],'bronze'),
          part([4.65,6.25,6.8],[6.25,9,9.2],'rope'),part([6.05,6.15,6.65],[6.6,9.1,9.35],'bronze'),
          part([3.5,7.25,7.55],[4.55,8.05,8.45],'steel')]
    y,z=[(8.95,8),(8.95,8),(8.95,8),(7.65,9.45),(6.35,8),(7.65,6.55),(7.65,6.55)][n]
    e += [part([3.32,min(7.65,y)-.22,min(8,z)-.22],[3.85,max(7.65,y)+.22,max(8,z)+.22],'bronze'),
          part([2.7,y-.35,z-.38],[3.54,y+.35,z+.38],'wood')]
    if n in (0,6):
        k=1.0 if n==6 else 0
        e += [part([7.76,8,7.76],[8.24,14.6-k,8.24],'steel'),
              part([7.49,13-k,7.48],[8.51,15.45-k,8.52],'steel'),
              part([7.68,14.85-k,7.68],[8.32,16-k,8.32],'steel'),
              part([7.38,12.5-k,7.75],[7.88,14.65-k,8.25],'steel',-22.5,[7.68,14-k,8]),
              part([8.12,12.5-k,7.75],[8.62,14.65-k,8.25],'steel',22.5,[8.32,14-k,8])]
    return e

def model(n):
    kick=12 if n==1 else (4 if n==6 else 0)
    return {'textures':{**{k:f'necrocraft:items/harpoon_{k}' for k in colors},'particle':'#wood'},'elements':pose(n),'display':{
        'gui':{'rotation':[26,138,36],'translation':[0,0,0],'scale':[1.15]*3},
        'ground':{'rotation':[0,0,0],'translation':[0,3,0],'scale':[.45]*3},
        'fixed':{'rotation':[0,180,35],'translation':[0,0,0],'scale':[.92]*3},
        'firstperson_righthand':{'rotation':[-12,-88,33+kick],'translation':[1.2,2.3,-1.5],'scale':[.9]*3},
        'firstperson_lefthand':{'rotation':[-12,88,-33-kick],'translation':[1.2,2.3,-1.5],'scale':[.9]*3},
        'thirdperson_righthand':{'rotation':[0,-90,52+kick],'translation':[0,3,.3],'scale':[.82]*3},
        'thirdperson_lefthand':{'rotation':[0,90,-52-kick],'translation':[0,3,.3],'scale':[.82]*3}}}

if __name__=='__main__':
    for k,c in colors.items():
        im=Image.new('RGB',(16,16)); rng=random.Random(k)
        for y in range(16):
            for x in range(16):
                p=rng.randrange(-13,14)+(9 if x%4==0 else 0)+(9 if k=='rope' and y%3==0 else 0)
                im.putpixel((x,y),tuple(max(0,min(255,n+p)) for n in c))
        im.save(root/'textures/items'/f'harpoon_{k}.png')
    for n in range(7):
        data=model(n)
        if n==0: data['overrides']=[{'predicate':{'necrocraft:harpoon_pose':i},'model':f'necrocraft:item/plague_harpoon_{i}'} for i in range(1,7)]
        (root/'models/item'/('plague_harpoon'+(f'_{n}' if n else '')+'.json')).write_text(json.dumps(data,indent=2)+'\n')
