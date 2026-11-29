"""Bake the NecroCraft rescue-line launcher and export its editable Blockbench model."""
import base64
import json
import random
from pathlib import Path
from uuid import NAMESPACE_URL, uuid5
from PIL import Image

project=Path(__file__).resolve().parents[2]
root=project/'src/main/resources/assets/necrocraft'
colors={'wood':(104,63,38),'dark':(43,56,54),'steel':(160,183,176),'bronze':(172,116,59),'rope':(193,157,100),'green':(88,143,73)}
faces=('north','south','east','west','up','down')

def part(a,b,mat,angle=0,pivot=None):
    p={'from':a,'to':b,'faces':{f:{'texture':'#'+mat,'uv':[0,0,16,16]} for f in faces}}
    if angle: p['rotation']={'origin':pivot,'axis':'z','angle':angle}
    return p

def pose(n):
    # Long X axis = launch direction. Low stock, visible handle gap and an open front fork.
    p=part
    e=[p([.9,6.4,6.65],[4.6,8.55,9.35],'wood'),p([.65,6.22,6.45],[1.4,8.72,9.55],'dark'),
       p([3.5,7.35,6.45],[9.35,9.4,9.55],'wood'),p([3.1,8.8,6.25],[9.85,9.75,9.75],'dark'),
       p([4.17,4.0,6.8],[5.63,7.75,9.2],'wood',-22.5,[4.9,7.43,8]),
       p([3.15,3.5,6.63],[4.8,4.35,9.37],'bronze'),
       p([5.6,5.45,7.27],[7.35,5.95,8.73],'dark'),p([6.96,5.75,7.27],[7.52,7.55,8.73],'dark'),
       p([6.83,5.9,7.65],[7.24,7.34,8.35],'bronze',22.5,[7.03,7.3,8]),
       p([8.86,7.23,6.05],[10.13,9.85,9.95],'bronze'),
       p([9.88,8.38,6.21],[13.08,9.48,6.94],'dark'),p([9.88,8.38,9.06],[13.08,9.48,9.79],'dark'),
       p([10.02,9.35,6.24],[12.78,9.59,6.88],'steel'),p([10.02,9.35,9.12],[12.78,9.59,9.76],'steel'),
       p([12.68,8.15,5.96],[13.29,9.52,7.17],'bronze'),p([12.68,8.15,8.83],[13.29,9.52,10.04],'bronze'),
       p([5.38,9.65,7.14],[7.22,9.94,8.86],'green'),p([2.4,8.61,7.28],[3.26,9.31,8.72],'bronze')]
    # Octagonal drum on the left flank. Two rims, a recessed rope core and a rotating crank.
    cx,cy=8.32,7.24
    for a,b,mat,r in ((4.28,4.78,'bronze',1.96),(4.77,5.9,'rope',1.66),(5.89,6.45,'dark',1.93)):
        for lo,hi,w in ((-1,-.72,.54),(-.72,-.45,.81),(-.45,.45,1),(.45,.72,.81),(.72,1,.54)):
            e.append(p([round(cx-w*r,4),round(cy+lo*r,4),a],[round(cx+w*r,4),round(cy+hi*r,4),b],mat))
    e += [p([7.73,6.65,4.11],[8.91,7.83,4.29],'dark'),p([8.04,6.96,3.85],[8.6,7.52,4.12],'steel'),
          p([9.55,7.68,5.0],[10.96,8.09,5.4],'rope',22.5,[10.05,7.9,5.2])]
    x,y=[(7.27,8.29),(7.27,8.29),(7.27,8.29),(9.37,8.29),(9.37,6.19),(7.27,6.19),(7.27,6.19)][n]
    lx,rx=(cx-1.54,cx+.16) if x<cx else (cx-.16,cx+1.54)
    angle=45 if (x-cx)*(y-cy)>0 else -45
    e += [p([lx,cy-.2,3.52],[rx,cy+.2,3.8],'bronze',angle,[cx,cy,3.66]),
          p([x-.36,y-.36,3.13],[x+.36,y+.36,3.64],'wood')]
    if n in (0,6):
        k=.72 if n==6 else 0
        e += [p([10.33-k,8.81,7.67],[15.15-k,9.34,8.33],'steel'),
              p([13.85-k,8.52,7.37],[15.37-k,9.68,8.63],'steel'),
              p([15.01-k,8.8,7.67],[15.85-k,9.39,8.33],'steel'),
              p([13.1-k,8.54,7.49],[15.05-k,9.02,8.51],'steel',-45,[14.93-k,8.78,8]),
              p([13.13-k,9.16,7.49],[15.05-k,9.64,8.51],'steel',45,[14.93-k,9.40,8])]
    return e

def model(n):
    kick=13 if n==1 else 4 if n==6 else 0
    model={'textures':{**{k:f'necrocraft:items/harpoon_{k}' for k in colors},'particle':'#wood'},'elements':pose(n),'display':{
        'gui':{'rotation':[22,-29,-18],'translation':[0,0,0],'scale':[1.1]*3},
        'ground':{'rotation':[0,0,0],'translation':[0,3,0],'scale':[.48]*3},
        'fixed':{'rotation':[0,180,0],'translation':[0,0,0],'scale':[.9]*3}}}
    for hand,sign in (('right',1),('left',-1)):
        model['display'][f'firstperson_{hand}hand']={'rotation':[0,sign*72,kick],'translation':[0,1.5,-1],'scale':[.86]*3}
        model['display'][f'thirdperson_{hand}hand']={'rotation':[0,sign*90,3+kick],'translation':[0,2.7,0],'scale':[.78]*3}
    return model

def uid(k): return str(uuid5(NAMESPACE_URL,'necrocraft:plague_harpoon/'+k))

def blockbench():
    m=model(0); textures=[]; elems=[]
    for i,k in enumerate(colors):
        name=f'harpoon_{k}.png'; raw=(root/'textures/items'/name).read_bytes()
        textures.append({'name':name,'id':str(i),'namespace':'necrocraft','folder':'items','uuid':uid(k),
                         'mode':'bitmap','visible':True,'width':16,'height':16,'uv_width':16,'uv_height':16,
                         'source':'data:image/png;base64,'+base64.b64encode(raw).decode()})
    for i,p in enumerate(m['elements']):
        material=p['faces']['north']['texture'][1:]; r=p.get('rotation',{}); id=uid(str(i))
        elems.append({'name':f'{material}_{i+1}','uuid':id,'type':'cube','from':p['from'],'to':p['to'],
                      'origin':r.get('origin',[8,8,8]),'rotation':[0,0,r.get('angle',0)],'box_uv':False,'export':True,
                      'faces':{side:{'uv':v['uv'],'texture':list(colors).index(material)} for side,v in p['faces'].items()}})
    return {'meta':{'format_version':'4.10','model_format':'java_block','box_uv':False},'name':'NecroCraft · Plague Harpoon',
            'resolution':{'width':16,'height':16},'elements':elems,'outliner':[e['uuid'] for e in elems],
            'textures':textures,'display':m['display']}

if __name__=='__main__':
    for k,c in colors.items():
        im=Image.new('RGB',(16,16)); rng=random.Random(k)
        for y in range(16):
            for x in range(16):
                d=rng.randrange(-7,8)+(12 if y<2 else -8 if y>13 else 0)
                if k=='wood': d+=((x+int(2.2*y))%7-3)*4
                if k=='rope': d+=14 if (y+x//3)%4==0 else -5
                if k=='bronze' and (x in (2,13) and y in (2,13)): d-=42
                im.putpixel((x,y),tuple(max(0,min(255,n+d)) for n in c))
        im.save(root/'textures/items'/f'harpoon_{k}.png')
    for n in range(7):
        data=model(n)
        if n==0: data['overrides']=[{'predicate':{'necrocraft:harpoon_pose':i},'model':f'necrocraft:item/plague_harpoon_{i}'} for i in range(1,7)]
        (root/'models/item'/('plague_harpoon'+(f'_{n}' if n else '')+'.json')).write_text(json.dumps(data,separators=(',',':'))+'\n')
    build=project/'build'; build.mkdir(exist_ok=True)
    (build/'necrocraft-harpoon-0.3.41.bbmodel').write_text(json.dumps(blockbench(),ensure_ascii=False)+'\n',encoding='utf-8')
