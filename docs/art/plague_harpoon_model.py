"""Bake the NecroCraft rescue-line launcher and export its editable Blockbench model."""
import base64
import json
from pathlib import Path
from uuid import NAMESPACE_URL, uuid5
from PIL import Image, ImageDraw

project=Path(__file__).resolve().parents[2]
root=project/'src/main/resources/assets/necrocraft'
colors={'wood':('#74462d','#8d5835','#a76d41','#bd8852','#d39d61'),
        'dark':('#454849','#565b5d','#636a6b','#727a7a','#899292'),
        'steel':('#787e80','#9ea5a4','#b2b9b6','#c2c8c3','#d8dbd1'),
        'rope':('#8b7859','#a5916e','#bda984','#cfbe99','#e1d1ac')}
faces=('north','south','east','west','up','down')
woods={'oak':colors['wood'],
       'spruce':('#38281d','#483323','#62462c','#795839','#94724c'),
       'birch':('#82704d','#a48e66','#c6ae80','#dac49b','#f0dfb7'),
       'jungle':('#713f2a','#905337','#ad6947','#c48259','#dfa276'),
       'acacia':('#783b28','#9d4d30','#bd613c','#d77c50','#e89a67'),
       'dark_oak':('#2a1d18','#382520','#4b3227','#654638','#82614d')}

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

def blockbench(wood):
    m=model(0); textures=[]; elems=[]
    for i,k in enumerate(colors):
        suffix='_'+wood if k=='wood' and wood!='oak' else ''
        name=f'harpoon_{k}{suffix}.png'; raw=(root/'textures/items'/name).read_bytes()
        textures.append({'name':name,'id':str(i),'namespace':'necrocraft','folder':'items','uuid':uid(k),
                         'mode':'bitmap','visible':True,'width':16,'height':16,'uv_width':16,'uv_height':16,
                         'source':'data:image/png;base64,'+base64.b64encode(raw).decode()})
    for i,p in enumerate(m['elements']):
        material=p['faces']['north']['texture'][1:]; r=p.get('rotation',{}); id=uid(str(i))
        elems.append({'name':f'{material}_{i+1}','uuid':id,'type':'cube','from':p['from'],'to':p['to'],
                      'origin':r.get('origin',[8,8,8]),'rotation':[0,0,r.get('angle',0)],'box_uv':False,'export':True,
                      'faces':{side:{'uv':v['uv'],'texture':list(colors).index(material)} for side,v in p['faces'].items()}})
    return {'meta':{'format_version':'4.10','model_format':'java_block','box_uv':False},'name':f'NecroCraft · Plague Harpoon · {wood}',
            'resolution':{'width':16,'height':16},'elements':elems,'outliner':[e['uuid'] for e in elems],
            'textures':textures,'display':m['display']}

def surface(kind,palette=None):
    low,shadow,base,light,high=palette or colors[kind]
    image=Image.new('RGB',(16,16),base)
    d=ImageDraw.Draw(image)
    if kind=='wood':
        # Broken grain, not the old evenly spaced bars across the whole stock.
        for points in (
            [(0,4),(4,4),(6,5),(10,5)], [(9,8),(12,8),(15,7)],
            [(0,10),(3,10),(5,11),(9,11),(11,12),(15,12)],
            [(6,2),(10,2),(12,1),(15,1)], [(2,14),(7,14)]):
            d.line(points,fill=shadow)
        d.line([(2,7),(5,7),(7,8),(8,8)],fill=light)
        d.line([(8,10),(10,10),(12,11),(14,11)],fill=light)
        d.line([(0,0),(7,0)],fill=high)
        d.point([(2,2),(11,4),(12,14)],fill=light)
        d.line([(0,15),(8,15)],fill=shadow)
        d.point([(6,5),(8,11)],fill=low)
    elif kind=='rope':
        # A pair of soft diagonals makes the winding legible without zebra bands.
        for y in (-5,1,7,13):
            for x in range(16):
                seam=y+(x+1)//3
                if 0<=seam<16: d.point((x,seam),fill=shadow if x%6!=5 else base)
                if 0<=seam-1<16: d.point((x,seam-1),fill=light if x%5!=2 else high)
        d.point([(2,14),(8,9),(14,10),(11,1)],fill=low)
    else:
        d.polygon([(0,10),(7,12),(15,11),(15,15),(0,15)],fill=shadow)
        d.line([(0,0),(10,0)],fill=high if kind=='steel' else light)
        d.line([(1,2),(6,2),(8,3),(12,3)],fill=light)
        d.line([(5,8),(8,8),(9,7)],fill=light)
        d.line([(13,15),(15,15),(15,12)],fill=low)
        d.point([(3,10),(11,12)],fill=low)
        if kind=='steel': d.point([(2,1),(10,3)],fill=high)
    return image

if __name__=='__main__':
    for k in colors:
        surface(k).save(root/'textures/items'/f'harpoon_{k}.png')
    def save(path,data):
        (root/path).write_text(json.dumps(data,separators=(',',':'))+'\n')

    overrides=[]
    for index,(kind,palette) in enumerate(woods.items()):
        name='plague_harpoon'+('_'+kind if index else '')
        result={'item':'necrocraft:plague_harpoon'}
        if index:
            result['nbt']={'HarpoonWood':index}
            surface('wood',palette).save(root/'textures/items'/f'harpoon_wood_{kind}.png')
        save(f'recipes/{name}.json',{'type':'forge:ore_shaped','pattern':['  I',' PI','RP '],
             'key':{'I':{'item':'minecraft:iron_ingot'},'P':{'item':'minecraft:planks','data':index},'R':{'item':'minecraft:string'}},
             'result':result})
        for n in range(7):
            pose_suffix=f'_{n}' if n else ''
            path=name+pose_suffix
            if index:
                parent=f'plague_harpoon_{n}' if n else 'plague_harpoon_oak_base'
                save(f'models/item/{path}.json',{'parent':f'necrocraft:item/{parent}',
                     'textures':{'wood':f'necrocraft:items/harpoon_wood_{kind}'}})
            elif n:
                save(f'models/item/{path}.json',model(n))
            if index or n:
                overrides.append({'predicate':{'necrocraft:harpoon_wood':index,'necrocraft:harpoon_pose':n},
                                  'model':f'necrocraft:item/{path}'})
    save('models/item/plague_harpoon_oak_base.json',model(0))
    save('models/item/plague_harpoon.json',{'parent':'necrocraft:item/plague_harpoon_oak_base','overrides':overrides})
    build=project/'build'; build.mkdir(exist_ok=True)
    for wood in woods:
        (build/f'necrocraft-harpoon-{wood}-0.3.44.bbmodel').write_text(json.dumps(blockbench(wood),ensure_ascii=False)+'\n',encoding='utf-8')
