"""Standalone visual study of the Parasite Spider. No gameplay or game resources."""
import base64, io, json, math, random, uuid
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont
from spider_incubator import add, sub, dot, cross, unit, render

OUT=Path(__file__).resolve().parents[2]/'build/parasite-spider'
S=.8
atlas=Image.new('RGBA',(256,256)); tiles={}; glow={}; elements=[]; surfaces=[]; owners=[]
pal={
 'shell':[(36,23,26),(48,32,34),(61,41,40),(77,51,48),(94,66,61)],
 'rib':[(49,33,36),(66,44,44),(79,54,52),(101,70,65),(120,84,76)],
 'olive':[(49,47,23),(66,63,29),(87,87,36),(110,121,42),(134,143,54)],
 'bone':[(83,65,49),(109,87,62),(135,113,83),(161,138,103),(189,162,122)],
 'sac':[(102,125,18),(131,156,22),(155,185,29),(185,216,39),(221,246,79)],
 'ooze':[(57,75,12),(83,107,18),(103,138,21),(125,154,26),(154,185,34)],
}

def uid(key):return str(uuid.uuid5(uuid.NAMESPACE_URL,'necrocraft/parasite-spider/'+key))
def scale(p):return [round(v*S,6) for v in p]
def group(name,origin=(0,0,0),parent=None):
    g=dict(name=name,origin=scale(origin),rotation=[0,0,0],uuid=uid('group/'+name),export=True,isOpen=False,children=[])
    if parent:parent['children'].append(g)
    return g

def tile(kind,j=0):
    key=kind,j
    if key in tiles:return tiles[key]
    k=len(tiles); x,y=k%16*16,k//16*16; assert y<256
    uv=[x,y,x+16,y+16];tiles[key]=uv
    im=Image.new('RGBA',(16,16));d=ImageDraw.Draw(im);rng=random.Random(str(key)); em=Image.new('L',(16,16));ed=ImageDraw.Draw(em)
    palette=pal['shell' if kind in ('face','cheek','leg') else kind]
    for b in range(0,16,4):
        for a in range(0,16,4):
            c=palette if kind!='leg' or not ((b==8 and a<12) or b==4 and a==j*4) else pal['olive']
            n=rng.choices(range(5),weights=[1,3,7,5,2])[0]
            if kind=='sac':n=max(0,min(4,n+(1 if b<8 else -1)))
            d.rectangle((a,b,a+3,b+3),fill=c[n])
    if kind=='sac':
        d.rectangle((3,2,7,5),fill=(219,246,75));d.rectangle((4,2,6,3),fill=(239,255,124));ed.rectangle((0,0,15,15),fill=136)
    if kind in ('face','cheek'):
        spots=((3,7,5,10),(10,7,12,10)) if kind=='face' else ((1,6,3,8),) if j==0 else ((12,6,14,8),)
        for a,b,A,B in spots:
            d.rectangle((a-1,b-1,A+1,B+1),fill=(100,120,23));d.rectangle((a,b,A,B),fill=(205,242,65));d.line((a,b,A,b),fill=(235,255,113));ed.rectangle((a,b,A,B),fill=255)
    if em.getbbox():glow[tuple(uv)]=em
    atlas.paste(im,(x,y));return uv

DIR=('north','east','south','west','up','down')
FACES=((3,2,1,0),(2,6,5,1),(6,7,4,5),(7,3,0,4),(7,6,2,3),(0,1,5,4))
def box(g,name,a,b,material):
    x,y,z=a;X,Y,Z=b
    p=[(x,y,z),(X,y,z),(X,Y,z),(x,Y,z),(x,y,Z),(X,y,Z),(X,Y,Z),(x,Y,Z)]
    faces={}
    for j,(key,idx) in enumerate(zip(DIR,FACES)):
        kind=material.get(key,material['default']) if isinstance(material,dict) else material
        uv=tile(*kind) if isinstance(kind,tuple) else tile(kind,(len(elements)+j)%4)
        faces[key]=dict(uv=uv,texture=0);surfaces.append(([scale(p[i]) for i in idx],uv));owners.append(g)
    id=uid('box/'+name);g['children'].append(id)
    elements.append(dict(type='cube',name=name,uuid=id,**{'from':scale(a),'to':scale(b)},origin=scale([(u+v)/2 for u,v in zip(a,b)]),rotation=[0,0,0],box_uv=False,export=True,faces=faces))

# Watertight lofts: separate editable claws and plated legs, rather than a chain of overlapping cubes.
def loft(g,name,rings,materials):
    count=len(rings[0]);points=[p for ring in rings for p in ring]; faces={}
    def face(key,indices,kind,j):
        uv=tile(kind,j%4);u,v,U,V=uv; ids=[f'v{i}' for i in indices]
        faces[key]=dict(vertices=ids,uv=dict(zip(ids,[(u,v),(U,v),(U,V),(u,V)] if len(ids)==4 else [(u,v),(U,v),(u,V)])),texture=0)
        draw=[scale(points[i]) for i in indices];surfaces.append((draw if len(draw)==4 else [draw[0],draw[1],draw[1],draw[2]],uv));owners.append(g)
    for i,kind in enumerate(materials):
        for j in range(count):
            k=(j+1)%count;l=i*count;h=l+count
            face(f'f{i}_{j}',[h+j,h+k,l+k,l+j],kind,j+i)
    for k,i,sign in [('start',0,1),('end',(len(rings)-1)*count,-1)]:
        if count==4:face(k,list(range(i,i+count))[::sign],materials[0 if sign==1 else -1],0)
        else:
            center=len(points); points.append([sum(p[a] for p in points[i:i+count])/count for a in range(3)])
            for j in range(count):face(k+str(j),[i+j,i+(j+sign)%count,center],materials[0 if sign==1 else -1],j)
    id=uid('mesh/'+name);g['children'].append(id);o=g['origin']
    elements.append(dict(type='mesh',name=name,uuid=id,origin=o,rotation=[0,0,0],export=True,
                         vertices={f'v{i}':sub(scale(p),o) for i,p in enumerate(points)},faces=faces))

def limb(g,name,keys,mats):
    rings=[]
    for i,(p,w,d) in enumerate(keys):
        t=unit(sub(keys[min(i+1,len(keys)-1)][0],keys[max(0,i-1)][0])); q=unit(cross([0,0,1],t)); r=cross(t,q)
        rings.append([add(p,[q[k]*w*a+r[k]*d*b for k in range(3)]) for a,b in [(-1,-1),(-1,1),(1,1),(1,-1)]])
    loft(g,name,rings,mats)

ring8=[(-.57,-1),(.57,-1),(1,-.60),(1,.60),(.57,1),(-.57,1),(-1,.60),(-1,-.60)]
def pod(g,name,x,z,levels,mats):
    loft(g,name,[[(x+a*w,y,z+b*d) for a,b in ring8] for y,w,d in levels],mats)

root=group('Паук-паразит'); abdomen=group('Панцирь и светящиеся мешочки',(0,4,2),root)
pod(abdomen,'Брюшко',0,2.1,[(1.72,3.8,4.0),(2.72,5.25,4.9),(4.47,5.48,4.8),(5.4,4.0,3.85)],['shell','shell','rib'])
box(abdomen,'Передний щит',(-3.85,2.55,-4.0),(3.85,4.55,.1),{'default':'shell','up':'rib'})
for i,(x,z,w,d,y,h) in enumerate([(0,.15,1.66,1.95,4.42,1.62),(0,3.37,2.22,2.15,4.72,2.64),(-3.38,1.95,1.74,2.03,4.05,2.0),(3.38,1.95,1.74,2.03,4.05,2.0),(-2.9,4.34,1.67,1.51,4.3,1.9),(2.9,4.34,1.67,1.51,4.3,1.9)]):
    pod(abdomen,f'Светящийся мешочек {i+1}',x,z,[(y,w*.8,d*.82),(y+h*.52,w,d),(y+h,w*.64,d*.67)],['sac','sac'])
for s,tag in [(-1,'Л'),(1,'П')]:
    for i,(x,z,y) in enumerate([(1.47,-1.4,4.63),(2.05,.72,5.48),(2.47,2.76,6.53),(2.60,4.68,6.0),(4.61,4.16,4.6)]):
        X=s*x;box(abdomen,f'Хитиновая скоба {tag}{i+1}',(X-.56,y-.53,z-.79),(X+.56,y+.56,z+.86),{'default':'shell','up':'rib'})

head=group('Голова и клыки',(0,3.6,-4),root)
box(head,'Челюсть',(-2.36,1.99,-5.7),(2.36,3.25,-3.3),'shell')
box(head,'Морда',(-2.67,2.56,-5.88),(2.67,4.53,-3.12),{'default':'shell','north':('face',0),'east':('cheek',0),'west':('cheek',1),'up':'rib'})
box(head,'Лобный щит',(-2.45,4.50,-5.62),(2.45,4.98,-3.48),{'default':'shell','up':'rib'})
box(head,'Лаймовое пятно',(-.74,4.97,-4.57),(.74,5.06,-3.38),'olive')
for s,tag in [(-1,'Л'),(1,'П')]:
    f=group('Клык '+tag,(s*1.72,2.92,-5.69),head)
    limb(f,'Малый клык '+tag,[((s*1.72,2.92,-5.69),.35,.31),((s*1.75,2.04,-6.04),.29,.29),((s*1.59,1.31,-6.10),.063,.09)],['bone','bone'])
    x=s*.48;bot=.86 if s<0 else .19
    box(head,'Нить слизи '+tag,(x-.12,bot,-6.00),(x+.12,2.41,-5.75),'ooze')
    hooks=group('Передний крюк '+tag,(s*2.7,3.6,-3.88),root)
    hook=[((s*2.73,3.57,-3.84),.76,.81),((s*4.93,5.52,-4.73),1.02,1.04),((s*6.37,5.24,-6.18),.97,.94),
          ((s*7.64,4.27,-7.76),.89,.83),((s*8.46,3.11,-9.21),.73,.69),((s*8.68,1.98,-10.07),.58,.53),
          ((s*8.44,.95,-10.44),.40,.33),((s*7.79,.25,-10.87),.086,.072)]
    limb(hooks,'Сегменты крюка '+tag,hook,['shell','rib','leg','rib','bone','bone','bone'])
    for i,(x,z,X,Y,Z,U,V) in enumerate([(3.55,-1.67,6.0,3.8,-1.8,7.28,-2.75),(4.47,.62,7.1,3.94,1.13,9.28,1.67),(4.29,3.09,6.26,3.7,4.19,8.35,6.23)]):
        g=group(f'Лапа {tag}{i+2}',(s*x,3.3,z),root)
        limb(g,f'Сегменты лапы {tag}{i+2}',[((s*x,3.3,z),.57,.61),((s*X,Y,Z),.67,.66),
             ((s*(X+U)*.5,2.61,(Z+V)*.5),.55,.57),((s*U,.58,V),.40,.43),((s*(U-.14),.08,V+.075),.32,.39)],['shell','rib','leg','shell'])


def export():
    OUT.mkdir(parents=True,exist_ok=True)
    buf=io.BytesIO(); atlas.save(buf,format='PNG'); png=buf.getvalue()
    model={'meta':{'format_version':'4.10','model_format':'free','box_uv':False},'name':'NecroCraft – Паук-паразит',
           'resolution':{'width':256,'height':256},'outliner':[root],'elements':elements,
           'textures':[{'name':'parasite_spider_atlas.png','uuid':uid('texture'),'id':'0','width':256,'height':256,'uv_width':256,'uv_height':256,
                        'mode':'bitmap','visible':True,'saved':True,'source':'data:image/png;base64,'+base64.b64encode(png).decode()}]}
    (OUT/'parasite-spider.bbmodel').write_text(json.dumps(model,ensure_ascii=False,separators=(',',':')),encoding='utf-8')
    sheet=Image.new('RGB',(1400,850),'#1c1b20');d=ImageDraw.Draw(sheet);font=ImageFont.load_default
    d.text((24,12),'Паук-паразит',font=font(size=51),fill='#edf3df')
    d.text((28,80),'NecroCraft  /  Прислужник Зелёной Матки',font=font(size=23),fill='#bed283')
    def panel(x,y,w,h,view,label,shadow=True):
        cam=unit(view);right=unit(cross([0,1,0],cam));up=cross(cam,right);vs=[p for quad,_ in surfaces for p in quad]
        r=[dot(p,right) for p in vs];u=[dot(p,up) for p in vs]
        zoom=min((w-34)/(max(r)-min(r)),(h-68)/(max(u)-min(u)))
        m=(max(r)+min(r))/2;n=(max(u)+min(u))/2-10/zoom
        focus=[m*a+n*b for a,b in zip(right,up)]
        # Shared renderer's normal shadow is for full-sized mobs; this low model needs no giant stage shadow.
        sheet.paste(render((w,h),cam,zoom,focus,shadow=False,surface=(surfaces,atlas,glow)),(x,y))
        d.rectangle((x,y,x+w-1,y+h-1),outline='#616052');d.text((x+14,y+h-33),label,font=font(size=18),fill='#e8eccf')
    panel(24,124,840,697,(-.69,.55,-1),'Основной ракурс')
    for i,(view,name) in enumerate([((0,.09,-1),'Спереди'),((1,.08,0),'Сбоку'),((.001,1,.023),'Сверху'),((0,.09,1),'Сзади')]):
        panel(880+i%2*250,124+i//2*353,241,344,view,name)
    sheet.save(OUT/'parasite-spider-preview.png',optimize=True)

if __name__=='__main__':export()
