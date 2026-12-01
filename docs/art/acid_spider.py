"""Reference model and still turnaround for the Acid Spider; does not write game assets."""
import base64, io, json, math, random, uuid
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont
from spider_incubator import add, cross, dot, render, rot, sub, unit

OUT=Path(__file__).resolve().parents[2]/'build/acid-spider'
N=256
atlas=Image.new('RGBA',(N,N)); masks={}; tiles={}; elems=[]; surfaces=[]; owners=[]
SIDES=('north','east','south','west','up','down')
FACE=((3,2,1,0),(2,6,5,1),(6,7,4,5),(7,3,0,4),(7,6,2,3),(0,1,5,4))
PALETTES={
 'chitin':[(33,27,29),(43,34,32),(53,42,38),(68,53,45),(83,66,55)],
 'plate':[(52,41,38),(65,51,43),(83,65,56),(99,80,68),(120,97,77)],
 'bronze':[(57,44,31),(80,62,43),(103,80,53),(125,99,66),(154,124,83)],
 'fang':[(85,71,55),(110,93,69),(137,116,88),(170,146,112),(185,161,125)],
}

def uid(key):return str(uuid.uuid5(uuid.NAMESPACE_URL,'necrocraft/acid-spider/'+key))
def group(name,p=(0,0,0),parent=None):
    g=dict(name=name,origin=list(p),rotation=[0,0,0],uuid=uid('group/'+name),export=True,isOpen=False,children=[])
    if parent is not None:parent['children'].append(g)
    return g

def tile(kind,variant=0):
    key=kind,variant
    if key in tiles:return tiles[key]
    k=len(tiles); x,y=16*(k%16),16*(k//16); assert y<N
    uv=[x,y,x+16,y+16]; tiles[key]=uv
    im=Image.new('RGBA',(16,16));d=ImageDraw.Draw(im);rng=random.Random(str(key));em=Image.new('L',(16,16));ed=ImageDraw.Draw(em)
    if kind in ('glass','crown'):
        top=kind=='crown'; tint=(.98,1.10,1.20,.85)[variant%4]
        for b in range(0,16,4):
            for a in range(0,16,4):
                f=rng.uniform(.85,1.15)*tint; c=tuple(min(255,round(v*f)) for v in ((198,233,72) if top else (132,196,26)))
                d.rectangle((a,b,a+3,b+3),fill=(*c,118 if top else rng.randrange(61,124)))
        d.line((0,0,0,15),fill=(217,252,131,140 if top else 112));d.line((0,0,15,0),fill=(222,246,136,166 if top else 96))
        if top:d.polygon([(0,2),(4,1),(14,0),(5,5),(0,10)],fill=(240,255,164,142))
        elif variant%4 in (0,2):d.polygon([(1,0),(5,0),(2,10),(1,12)],fill=(224,255,148,91))
    elif kind in ('liquid','meniscus'):
        top=kind=='meniscus'; base=(186,233,19) if top else (147,204,8)
        for b in range(0,16,2 if top else 4):
            for a in range(0,16,4):
                f=rng.uniform(.84,1.14)*(1.08-b*.021 if not top else 1)
                d.rectangle((a,b,a+3,b+(1 if top else 3)),fill=tuple(min(255,round(v*f)) for v in base))
        if top:
            d.line([(0,9),(3,7),(6,8),(10,4),(14,5),(15,4)],fill=(218,252,53),width=1)
            d.line([(1,14),(6,13),(9,14),(13,12)],fill=(203,245,32),width=1)
        else:
            d.line((0,0,15,0),fill=(221,251,68),width=1)
            d.rectangle((3,4,4,5),fill=(218,245,60));d.point((10,7),fill=(209,239,54))
        ed.rectangle((0,0,15,15),fill=152 if top else 135)
    elif kind=='bubble':
        d.rectangle((0,0,15,15),fill=(238,255,107));d.rectangle((3,3,12,12),fill=(167,211,15));d.rectangle((4,4,8,7),fill=(248,255,169));ed.rectangle((0,0,15,15),fill=233)
    else:
        colors=PALETTES['chitin' if kind in ('face','cheek','leg') else kind]
        for b in range(0,16,4):
            for a in range(0,16,4):
                color=rng.choices(colors,weights=(2,4,6,3,1))[0]
                if kind=='leg' and b in (0,8) and (b==0 or a<12):color=rng.choice(PALETTES['bronze'][1:])
                d.rectangle((a,b,a+3,b+3),fill=color)
        if kind in ('face','cheek'):
            eyes=((1,6,4,9),(6,9,7,11),(9,9,10,11),(12,6,15,9)) if kind=='face' else ((1,7,3,9),) if variant==0 else ((12,7,14,9),)
            for a,b,A,B in eyes:
                d.rectangle((max(0,a-1),b-1,min(15,A+1),B+1),fill=(95,128,19))
                d.rectangle((a,b,A,B),fill=(181,231,20));d.rectangle((a,b,max(a,A-1),max(b,B-1)),fill=(222,250,57));ed.rectangle((a,b,A,B),fill=255)
    atlas.paste(im,(x,y))
    if em.getbbox():masks[tuple(uv)]=em
    return uv

def box(g,name,a,b,material,origin=None,rotation=(0,0,0)):
    x,y,z=a;X,Y,Z=b;o=list(origin) if origin is not None else [(s+t)/2 for s,t in zip(a,b)]
    pts=[(x,y,z),(X,y,z),(X,Y,z),(x,Y,z),(x,y,Z),(X,y,Z),(X,Y,Z),(x,Y,Z)]
    pts=[add(o,rot(sub(p,o),rotation)) for p in pts];faces={}
    for i,(side,ids) in enumerate(zip(SIDES,FACE)):
        mat=material.get(side,material['default']) if isinstance(material,dict) else material
        uv=tile(*mat) if isinstance(mat,tuple) else tile(mat,(len(elems)+i)%4)
        faces[side]={'uv':uv,'texture':0};surfaces.append(([pts[j] for j in ids],uv));owners.append(g)
    id=uid('element/'+name);g['children'].append(id)
    elems.append(dict(type='cube',name=name,uuid=id,**{'from':list(a),'to':list(b)},origin=o,rotation=list(rotation),box_uv=False,export=True,faces=faces))

def beam(g,name,a,b,w,d,mat,over=.13):
    dx,dy,dz=sub(b,a);L=math.sqrt(dx*dx+dy*dy+dz*dz);x,y,z=a
    box(g,name,(x-w/2,y-L-over,z-d/2),(x+w/2,y+over,z+d/2),mat,a,
        (math.degrees(math.atan2(-dz,-dy)),0,math.degrees(math.asin(dx/L))))

RING=((-0.57,-1),(.57,-1),(1,-.60),(1,.60),(.57,1),(-.57,1),(-1,.60),(-1,-.60))
def vessel(g,name,levels,side_materials,cap,wave=None):
    o=g['origin'];pts=[];n=len(RING);faces={}
    for i,(y,x,z,depth) in enumerate(levels):
        pts.extend((a*x,y+(wave[j] if wave and i==len(levels)-1 else 0),z+depth*b) for j,(a,b) in enumerate(RING))
    top=len(pts)-n; pts.append((0,sum(p[1] for p in pts[top:])/n,levels[-1][2]))
    pts.append((0,levels[0][0],levels[0][2]))
    def face(key,ids,kind,v):
        uv=tile(kind,v);u,w,U,W=uv
        keys=[f'p{i}' for i in ids]; coords=[(u,w),(U,w),(U,W),(u,W)] if len(ids)==4 else [(u,w),(U,w),(u,W)]
        faces[key]=dict(vertices=keys,uv=dict(zip(keys,coords)),texture=0)
        ps=[pts[i] for i in ids]
        surfaces.append((ps if len(ids)==4 else [ps[0],ps[1],ps[1],ps[2]],uv));owners.append(g)
    for i,kind in enumerate(side_materials):
        for j in range(n):
            k=(j+1)%n;lo=i*n;hi=lo+n
            face(f'band{i}_{j}',[hi+j,hi+k,lo+k,lo+j],kind,j%4)
    for i in range(n):
        j=(i+1)%n
        face('cap'+str(i),[top+j,top+i,len(pts)-2],cap,i%4)
        face('base'+str(i),[i,j,len(pts)-1],side_materials[0],i%4)
    id=uid('element/'+name);g['children'].append(id)
    elems.append(dict(type='mesh',name=name,uuid=id,origin=o,rotation=[0,0,0],export=True,
                      vertices={f'p{i}':sub(p,o) for i,p in enumerate(pts)},faces=faces))

root=group('Кислотный паук')
body=group('Туловище',(0,7,2),root)
box(body,'Грудь',(-4.3,4.7,-6.5),(4.3,8.7,3.8),'chitin')
box(body,'Передний щит',(-3.85,7.15,-7.2),(3.85,9.3,-1.8),{'default':'chitin','up':'plate'})
box(body,'Гнездо резервуара',(-5.4,5.1,-.1),(5.4,8.2,12.0),'chitin')
box(body,'Задняя опора',(-4.75,5.72,10.2),(4.75,8.95,13.3),'plate')
head=group('Голова',(0,6,-7.3),root)
box(head,'Челюсть',(-2.39,3.4,-10.65),(2.39,5.7,-6.55),'chitin')
box(head,'Морда',(-3,4.27,-10.7),(3,8.05,-5.7),{'default':'chitin','north':('face',0),'east':('cheek',0),'west':('cheek',1),'up':'plate'})
box(head,'Надбровная пластина',(-3.1,7.55,-10.96),(3.1,8.22,-9.00),{'default':'plate','up':'bronze'})
for s,tag in [(-1,'Л'),(1,'П')]:
    x=s*1.48
    beam(head,'Клык '+tag,(x,4.64,-10.52),(x*.95,1.99,-10.96),.96,1.0,'fang',.07)
    for i,(bx,bz,kx,ky,kz,fx,fz) in enumerate([(2.95,-5.84,7.84,7.42,-9.50,13.7,-14.5),
            (4.01,-3.39,10.75,8.6,-5.72,19.5,-8.7),(4.37,.54,11.02,9.1,2.1,20.44,4.6),(4.07,5.40,9.38,8.5,8.06,17.1,13.37)]):
        a=(s*bx,6.65,bz);b=(s*kx,ky,kz);c=(s*fx,.95,fz)
        hip=group(f'Лапа {tag}{i+1}',a,root);shin=group(f'Голень {tag}{i+1}',b,hip)
        beam(hip,f'Плечо {tag}{i+1}',a,b,1.75,1.99,{'default':'chitin','down':'plate'},.20)
        box(shin,f'Коленный щит {tag}{i+1}',(b[0]-1.04,b[1]-.59,b[2]-1.12),(b[0]+1.04,b[1]+.63,b[2]+1.12),'plate',b,(0,s*13,-s*18))
        q=tuple(u+(v-u)*.60 for u,v in zip(b,c));q0=tuple(u+(v-u)*.49 for u,v in zip(b,c));q1=tuple(u+(v-u)*.69 for u,v in zip(b,c))
        beam(shin,f'Голень {tag}{i+1}',b,q,1.55,1.65,'leg',.13)
        beam(shin,f'Лапка {tag}{i+1}',q,c,1.39,1.59,'chitin',.11)
        beam(shin,f'Кольцо {tag}{i+1}',q0,q1,1.74,1.88,'bronze',.01)

cloud=group('Резервуар',(0,8.3,6.4),root)
# The glass and the wavy liquid surface are separate closed editable meshes.
vessel(cloud,'Колба — гранёное стекло',[(6.75,3.72,5.58,5.03),(9.05,6.28,5.98,7.43),(13.17,7.84,6.10,8.90),
    (18.28,7.47,6.63,8.35),(21.83,6.13,7.33,6.92),(23.10,4.25,8.06,5.23)],['glass','glass','glass','glass','crown'],'crown')
vessel(cloud,'Кислота — волнистая поверхность',[(6.88,3.55,5.58,4.8),(9.1,6.19,5.98,7.24),(13.37,7.55,6.14,8.60)],
       ['liquid','liquid'],'meniscus',(0,.30,-.14,.20,-.26,.14,-.27,.28))
for i,(x,y,z,w) in enumerate([(-2.5,16.55,-.15,.42),(1.2,17.4,-.79,.31),(3.2,15.75,.7,.41),(-.87,14.74,-1.31,.38),
        (6.6,15.7,5.31,.43),(-6.19,17.65,7.64,.4),(-4.65,15.09,12.6,.38),(2.59,16.83,12.73,.45),(2.5,18.3,5.9,.30),(-1.5,19.92,8.12,.34)]):
    box(cloud,f'Пузырёк {i+1}',(x-w/2,y-w/2,z-w/2),(x+w/2,y+w/2,z+w/2),'bubble')

mount=group('Хитиновые обручи',(0,7.7,4),root)
for s,tag in [(-1,'Л'),(1,'П')]:
    rows=[(s*3.65,7.86,.13),(s*4.74,10.50,-.91),(s*4.97,13.88,-2.14),
          (s*4.87,17.03,-1.87),(s*4.18,19.37,-.36),(s*3.77,21.43,1.12),(s*3.41,23.17,2.98),(s*3.24,23.35,6.27)]
    for i,(a,b) in enumerate(zip(rows,rows[1:])):
        beam(mount,f'Дуга {tag}{i+1}',a,b,1.38 if i<5 else 1.22,1.36,{'default':'chitin','down':'plate'},.23)
    a=(s*3.78,7.75,.60);b=(s*6.53,8.85,2.6);c=(s*7.26,9.67,7.43);d=(s*6.98,11.21,11.65);e=(s*4.64,10.19,13.58)
    for i,(u,v) in enumerate(zip((a,b,c,d),(b,c,d,e))): beam(mount,f'Нижний обруч {tag}{i+1}',u,v,1.30,1.45,'chitin',.19)
    for j,(x,y,z) in enumerate([(s*5.68,9.23,1.12),(s*7.0,10.18,6.97),(s*6.47,11.02,11.84),(s*3.46,10.29,13.59)]):
        box(mount,f'Крепление {tag}{j+1}',(x-.77,y-1.42,z-.87),(x+.77,y+1.25,z+.87),{'default':'chitin','up':'plate'},(x,y,z),(0,0,-s*13))


def export():
    OUT.mkdir(parents=True,exist_ok=True)
    f=io.BytesIO();atlas.save(f,format='PNG');png=f.getvalue()
    model={'meta':{'format_version':'4.10','model_format':'free','box_uv':False},'name':'NecroCraft – Кислотный паук',
           'resolution':{'width':N,'height':N},'elements':elems,'outliner':[root],
           'textures':[{'name':'acid_spider_atlas.png','uuid':uid('atlas'),'id':'0','width':N,'height':N,'uv_width':N,'uv_height':N,
                        'mode':'bitmap','visible':True,'saved':True,'render_mode':'blend','source':'data:image/png;base64,'+base64.b64encode(png).decode()}]}
    (OUT/'acid-spider.bbmodel').write_text(json.dumps(model,ensure_ascii=False,separators=(',',':')),encoding='utf-8')
    image=Image.new('RGB',(1400,910),'#1c1c20'); d=ImageDraw.Draw(image);font=ImageFont.load_default
    d.text((24,12),'Кислотный паук',font=font(size=51),fill='#e8f4ce')
    d.text((28,80),'NecroCraft  /  Рендер модели',font=font(size=22),fill='#aeb591')
    def panel(x,y,w,h,cam,title,shadow=True):
        cam=unit(cam); right=unit(cross([0,1,0],cam)); up=cross(cam,right); points=[p for quad,_ in surfaces for p in quad]
        r=[dot(p,right) for p in points]; u=[dot(p,up) for p in points]
        zoom=min((w-38)/(max(r)-min(r)),(h-80)/(max(u)-min(u)))
        r0=(max(r)+min(r))/2;u0=(max(u)+min(u))/2-14/zoom
        focus=[r0*a+u0*b for a,b in zip(right,up)]
        im=render((w,h),cam,zoom,focus,shadow=shadow,surface=(surfaces,atlas,masks));image.paste(im,(x,y))
        d.rectangle((x,y,x+w-1,y+h-1),outline='#61664e');d.text((x+14,y+h-33),title,font=font(size=19),fill='#e0edc9')
    panel(24,123,859,754,(-.69,.55,-1),'Основной ракурс')
    for i,(cam,title) in enumerate([((0,.055,-1),'Спереди'),((1,.052,0),'Сбоку'),((.001,1,.023),'Сверху'),((0,.055,1),'Сзади')]):
        panel(900+(i%2)*241,123+(i//2)*380,232,374,cam,title,i!=2)
    image.save(OUT/'acid-spider-preview.png',optimize=True)

if __name__=='__main__':export()
