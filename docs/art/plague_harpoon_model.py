"""Bake the NecroCraft rescue-line launcher and export its editable Blockbench model."""
import base64
import json
from pathlib import Path
from uuid import NAMESPACE_URL, uuid5
from PIL import Image

project=Path(__file__).resolve().parents[2]
root=project/'src/main/resources/assets/necrocraft'
colors={'wood':((66,43,24),(104,70,38),(146,105,55),(178,136,75)),
        'dark':((50,51,52),(77,78,80),(107,109,111),(132,133,135)),
        'steel':((99,101,104),(156,159,161),(199,200,200),(230,230,228)),
        'rope':((117,108,90),(167,158,134),(202,194,170),(228,223,201))}
faces=('north','south','east','west','up','down')

def part(a,b,mat,angle=0,pivot=None):
    p={'from':a,'to':b,'faces':{f:{'texture':'#'+mat,'uv':[0,0,16,16]} for f in faces}}
    if angle: p['rotation']={'origin':pivot,'axis':'z','angle':angle}
    return p

def pose(n):
    # Stick, iron hook, and a square string spool: distinct silhouettes at inventory size.
    p=part
    e=[p([1,7,7],[12,9,9],'wood'),p([1,6,7],[3,7,9],'wood'),
       p([4,5,7],[6,7,9],'wood'),p([4,4,7],[6,5,9],'dark'),
       p([5,7,6.5],[6,9.5,9.5],'dark'),p([11,6.5,6.5],[12.5,9.5,9.5],'dark'),
       p([9.5,8.5,7.5],[12.5,9.5,8.5],'steel'),
       p([6.5,5.5,6.5],[9.5,8.5,7],'wood'),p([7,6,5],[9,8,6.5],'rope'),
       p([6.5,5.5,4.5],[9.5,8.5,5],'wood'),p([7.5,6.5,4],[8.5,7.5,4.5],'dark')]
    x,y=[(8,8),(8,8),(8,8),(9,7),(8,6),(7,7),(8,8)][n]
    e += [p([min(8,x)-.25,min(7,y)-.25,3.75],[max(8,x)+.25,max(7,y)+.25,4.25],'steel'),
          p([x-.375,y-.375,3.5],[x+.375,y+.375,4],'wood')]
    if n in (0,6):
        k=.5 if n==6 else 0
        e += [p([8.5,9.25,7.75],[14.5-k,9.75,8.25],'wood'),
              p([13-k,9,7.5],[15-k,10,8.5],'steel'),p([15-k,9.25,7.75],[16-k,9.75,8.25],'steel'),
              p([13.25-k,9,7.5],[14.75-k,9.75,8.5],'steel',45,[14.75-k,9.25,8]),
              p([13.25-k,9.5,7.5],[14.75-k,10.25,8.5],'steel',-45,[14.75-k,9.75,8])]
    return e

def model(n):
    kick=13 if n==1 else 4 if n==6 else 0
    model={'textures':{**{k:f'necrocraft:items/harpoon_{k}' for k in colors},'particle':'#wood'},'elements':pose(n),'display':{
        'gui':{'rotation':[15,-22,34],'translation':[0,0,0],'scale':[1.12]*3},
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
    for k,palette in colors.items():
        im=Image.new('RGB',(16,16))
        for y in range(16):
            for x in range(16):
                if k=='wood':
                    shade=0 if y==15 else 3 if y<2 else 1 if (y+(x//5)%2)%6 in (3,4) else 2
                elif k=='rope':
                    shade=(0,2,3,1)[(y+x//4)%4]
                else:
                    shade=0 if y>=14 else 3 if y<2 or y==5 and x<8 else 1 if y>=10 else 2
                im.putpixel((x,y),palette[shade])
        im.save(root/'textures/items'/f'harpoon_{k}.png')
    for n in range(7):
        data=model(n)
        if n==0: data['overrides']=[{'predicate':{'necrocraft:harpoon_pose':i},'model':f'necrocraft:item/plague_harpoon_{i}'} for i in range(1,7)]
        (root/'models/item'/('plague_harpoon'+(f'_{n}' if n else '')+'.json')).write_text(json.dumps(data,separators=(',',':'))+'\n')
    build=project/'build'; build.mkdir(exist_ok=True)
    (build/'necrocraft-harpoon-0.3.42.bbmodel').write_text(json.dumps(blockbench(),ensure_ascii=False)+'\n',encoding='utf-8')
