"""Standalone Blockbench model and static turnaround for the Crystalline Spider."""
import base64, gzip, io, json, math, random, struct, uuid
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont
from spider_incubator import add, cross, dot, render, rot, sub, unit

OUT = Path(__file__).resolve().parents[2] / 'build/crystal-spider'
ASSETS=OUT.parents[1]/'src/main/resources/assets/necrocraft'
SIZE = 256
atlas = Image.new('RGBA',(SIZE,SIZE)); masks={}; tiles={}; elems=[]; surfaces=[]; by_id={}; legs=[]
sides=('north','east','south','west','up','down')
indices=((3,2,1,0),(2,6,5,1),(6,7,4,5),(7,3,0,4),(7,6,2,3),(0,1,5,4))
pal={
 'shell':[(26,27,28),(33,33,35),(42,42,44),(58,57,58),(72,71,70)],
 'plate':[(36,36,37),(43,43,43),(52,51,53),(69,68,70),(89,86,88)],
 'under':[(21,23,23),(24,26,26),(30,31,31),(39,40,39)],
 'moss':[(37,60,25),(48,81,28),(59,101,32),(74,120,40),(92,137,47)],
 'fang':[(72,65,56),(96,87,75),(122,110,95),(147,134,119),(176,160,139)],
}

def uid(key):return str(uuid.uuid5(uuid.NAMESPACE_URL,'necrocraft/crystal-spider/'+key))
def group(name,origin=(0,0,0),parent=None):
    g={'name':name,'origin':list(origin),'rotation':[0,0,0],'uuid':uid('group/'+name),'export':True,'isOpen':False,'children':[]}
    if parent:parent['children'].append(g)
    return g

def tile(kind,variant=0):
    key=kind,variant
    if key in tiles:return tiles[key]
    k=len(tiles); x,y=(k%16)*16,(k//16)*16; assert y<SIZE
    uv=[x,y,x+16,y+16]; tiles[key]=uv
    im=Image.new('RGBA',(16,16)); d=ImageDraw.Draw(im); rng=random.Random(str(key))
    if kind.startswith(('gem','tip')):
        side=variant%4; tint=(.81,.65,1.05,.94)[side]; crest=kind=='tip'
        d.rectangle((0,0,15,15),fill=(34,112,21))
        for b in range(0,16,4):
            for a in range(0,16,4):
                f=(1.03 if crest else .83)+(15-b)*.018+rng.uniform(-.17,.23)+(0.10 if a==0 else 0)
                c=tuple(min(255,round(v*tint*f)) for v in (75,192,43)); d.rectangle((a,b,a+3,b+3),fill=c)
        d.line((0,0,0,15),fill=(127,233,74),width=1)
        if crest:
            if side in (0,2):d.polygon(((0,0),(9,0),(0,11)),fill=(154,249,106))
            d.line((0,0,15,0),fill=(164,245,117))
        else:
            d.line((0,0,15,0),fill=(114,213,64)); d.rectangle((8,5,11,8),fill=(96,203,51) if side in (0,2) else (56,139,27))
    else:
        base='shell' if kind in ('face','cheek','jacket','leg','rear') else kind
        for b in range(0,16,4):
            for a in range(0,16,4):
                c=rng.choices(pal[base],weights=[3,5,5,3,1][:len(pal[base])])[0]
                moss=(kind=='leg' and ((b==8 and a!=12) or b==12 and a in (4,8) or b==4 and a==variant%4*4) or
                      kind=='jacket' and (a+b>19 and rng.random()<.66 or rng.random()<.16) or
                      kind=='rear' and (a in (4,8) and rng.random()<.74 or a==12 and b==0))
                if moss:c=rng.choice(pal['moss'])
                d.rectangle((a,b,a+3,b+3),fill=c)
        if kind in ('face','cheek'):
            em=Image.new('L',(16,16)); md=ImageDraw.Draw(em)
            windows=((3,8,6,11),(10,8,13,11)) if kind=='face' else ((1,8,4,11),) if variant==0 else ((11,8,14,11),)
            for a,b,A,B in windows:
                d.rectangle((a-1,b-1,A+1,B+1),fill=(60,100,29));d.rectangle((a,b,A,B),fill=(155,245,57));d.rectangle((a,b,A,b+1),fill=(181,255,86));md.rectangle((a,b,A,B),fill=255)
            masks[tuple(uv)]=em
    atlas.paste(im,(x,y));return uv

def box(g,name,a,b,material,origin=None,rotation=(0,0,0)):
    start=len(surfaces)
    x,y,z=a;X,Y,Z=b;o=list(origin) if origin is not None else [(s+t)/2 for s,t in zip(a,b)]
    pts=[(x,y,z),(X,y,z),(X,Y,z),(x,Y,z),(x,y,Z),(X,y,Z),(X,Y,Z),(x,Y,Z)]
    pts=[add(o,rot(sub(p,o),rotation)) for p in pts]
    faces={}
    for i,(side,ids) in enumerate(zip(sides,indices)):
        mat=material.get(side,material['default']) if isinstance(material,dict) else material
        uv=tile(*mat) if isinstance(mat,tuple) else tile(mat,(len(elems)+i)%4)
        faces[side]={'uv':uv,'texture':0}; surfaces.append(([pts[j] for j in ids],uv))
    id=uid('element/'+name); g['children'].append(id)
    by_id[id]=surfaces[start:]
    elems.append({'type':'cube','name':name,'uuid':id,'from':list(a),'to':list(b),'origin':o,'rotation':list(rotation),'box_uv':False,'export':True,'faces':faces})

def beam(g,name,a,b,w,d,mat,over=.17):
    dx,dy,dz=sub(b,a);L=math.sqrt(dx*dx+dy*dy+dz*dz);x,y,z=a
    box(g,name,(x-w/2,y-L-over,z-d/2),(x+w/2,y+over,z+d/2),mat,a,
        (math.degrees(math.atan2(-dz,-dy)),0,math.degrees(math.asin(dx/L))))

def crystal(parent,name,origin,w,h,lean=(0,0,0)):
    start=len(surfaces)
    g=group(name,origin,parent); r=w/2
    def ring(y):return [(-r,y,-r),(r,y,-r),(r,y,r),(-r,y,r)]
    shape=ring(0)+ring(h*.72)+[(0,h,0)]
    pos=[rot(p,lean) for p in shape]
    points={f'v{i}':p for i,p in enumerate(pos)}; f={}
    def face(key,ids,uv):
        vs=[f'v{i}' for i in ids];u,v,U,V=uv
        texcoords=[(u,v),(U,v),(U,V),(u,V)] if len(ids)==4 else [(u,v),(U,v),(u,V)]
        f[key]={'vertices':vs,'uv':{k:list(t) for k,t in zip(vs,texcoords)},'texture':0}
        p=[add(origin,pos[i]) for i in ids]
        if len(p)==3:p=[p[0],p[1],p[1],p[2]]
        surfaces.append((p,uv))
    for i in range(4):
        j=(i+1)%4
        # Outward winding, top edge first for the prism's texture.
        face('shaft'+str(i),[4+i,4+j,j,i],tile('gem',i))
        face('tip'+str(i),[j+4,i+4,8],tile('tip',i))
    face('base',[0,1,2,3],tile('gem',1))
    id=uid('element/'+name);g['children'].append(id)
    by_id[id]=surfaces[start:]
    elems.append({'type':'mesh','name':name,'uuid':id,'origin':list(origin),'rotation':[0,0,0],
                  'export':True,'vertices':points,'faces':f})

root=group('Кристаллический паук')
body=group('Панцирь',(0,7,3),root)
box(body,'Брюшко',( -5.85,5.25,.25),(5.85,11.8,11.7),'under')
box(body,'Нижний край брони',(-6.48,7.2,-.25),(6.48,9.25,12.05),{'default':'shell','east':'jacket','west':'jacket','south':'rear'})
box(body,'Основная броня',(-6.55,9.25,-.1),(6.55,12.5,12.12),{'default':'shell','east':'jacket','west':'jacket','south':'rear','up':'jacket'})
box(body,'Грудной щит',(-5.4,6.0,-6.65),(5.4,10.48,2.95),{'default':'shell','up':'jacket'})
box(body,'Спинной гребень',(-2.17,12.5,1.0),(2.17,13.55,9.55),{'default':'shell','up':'plate'})
box(body,'Передняя накладка',(-4.2,10.48,-4.7),(4.2,11.6,.15),{'default':'plate','up':'jacket'})
for s,tag in ((-1,'Л'),(1,'П')):
    lo,hi=sorted((s*4.68,s*6.92)); box(body,'Бронеполоса '+tag,(lo,9.32,1),(hi,12.76,10.89),{'default':'shell','up':'jacket'})
    lo,hi=sorted((s*2.35,s*4.68)); box(body,'Плитка '+tag,(lo,12.48,7.9),(hi,12.95,10.8),'jacket')

head=group('Голова',(0,8,-7),root)
box(head,'Челюсть',(-2.6,4.0,-11.25),(2.6,6.8,-7.3),'under')
box(head,'Лицевая броня',(-3.85,5.05,-11.2),(3.85,9.9,-6.0),{'default':'shell','north':('face',0),'east':('cheek',0),'west':('cheek',1),'up':'plate'})
box(head,'Лобный уступ',(-3.85,9.9,-10.99),(3.85,10.52,-6.2),{'default':'plate','up':('plate',3)})
for x,tag in ((-1.82,'Л'),(1.82,'П')):
    box(head,'Бивень '+tag,(x-.62,2.79,-12.05),(x+.62,5.32,-10.62),'fang')

for s,tag in ((-1,'Л'),(1,'П')):
    for i,(bx,bz,kx,ky,kz,fx,fz) in enumerate([(3.8,-5.7,7.36,7.5,-8.12,11.25,-12.25),
              (4.72,-2.62,8.95,8.82,-3.75,14.4,-5.3),(5.62,2.2,9.72,8.55,3.8,14.55,6.35),
              (5.76,6.76,8.25,8.20,8.4,11.93,13.02)]):
        a=(s*bx,7.85,bz);b=(s*kx,ky,kz);c=(s*fx,1.42,fz)
        hip=group(f'Лапа {tag}{i+1}',a,root); shin=group(f'Голень {tag}{i+1}',b,hip)
        legs.append((s,i,hip,shin))
        beam(hip,f'Плечо {tag}{i+1}',a,b,2.68,2.9,{'default':'shell','down':'plate'},.25)
        box(shin,f'Коленный щит {tag}{i+1}',(b[0]-1.46,b[1]-.74,b[2]-1.35),(b[0]+1.46,b[1]+.65,b[2]+1.35),'plate')
        beam(shin,f'Сегмент {tag}{i+1}',b,c,2.45,2.70,'leg',.29)
        box(shin,f'Коготь {tag}{i+1}',(c[0]-1.06,0,c[2]-1.07),(c[0]+1.06,1.59,c[2]+1.07),{'default':'under','north':'moss','west':'moss','east':'moss'},c,(0,s*8,0))

crystals=group('Кристаллы панциря',(0,12,4),body)

crystal(crystals,'Средний кристалл',(-2.65,12.46,4.49),2.58,5.45,(-3,18,3))
crystal(crystals,'Передний кристалл',(-2.25,10.91,-2.79),2.56,5.12,(-11,6,5))
for i,(x,y,z,w,h,ax,az) in enumerate([(-4.45,12.35,6.8,1.15,2.89,8,29),(4.45,12.37,5.15,1.06,2.42,19,-34),
        (3.85,12.4,8.95,.97,2.04,18,-31),(-3.55,12.46,9.95,1.15,2.48,24,21),(1.2,11.1,-.95,.84,1.6,-7,-24)]):
    crystal(crystals,'Малый осколок '+str(i+1),(x,y,z),w,h,(ax,i*6,az))
spines=group('Скрытые ответные шипы',(0,10,5),crystals)
for i,(x,z) in enumerate([(x,z) for z in (2.5,5.75,9.3) for x in (-4.65,4.65)]):
    crystal(spines,f'Ответный шип {i+1}',(x,8.48,z),1.05,2.38,(9+(i//2)*6,0,-13 if x<0 else 13))
# Keep this the final nine surfaces, so the renderer can remove exactly this crystal.
crystal(crystals,'Главный наклонный кристалл',(1.03,12.72,6.4),3.72,7.65,(22,-8,-14))

ZERO=(0,0,0)
def action(name,ticks,poses,loop='hold'):
    length=ticks/20; animators={}
    for g,ch,points in poses:
        a=animators.setdefault(g['uuid'],{'name':g['name'],'type':'bone','keyframes':[]})
        for at,vector in points:
            a['keyframes'].append({'channel':ch,'data_points':[dict(zip('xyz',map(str,vector)))],
                'uuid':uid(f'{name}/{g["name"]}/{ch}/{at}'),'time':at/20,'color':-1,'interpolation':'linear'})
    return {'uuid':uid('animation/'+name),'name':name,'loop':loop,'length':length,'snapping':20,'animators':animators}

def pose(g,ch,*points):return (g,ch,points)
def brace(peak,end,ticks):
    return [pose(hip,'rotation',(0,(0,0,s*peak)),(ticks*.3,(0,0,s*peak)),(ticks,(0,0,s*end))) for s,i,hip,shin in legs]

clips=[
    action('shard_charge',23,[pose(body,'rotation',(0,ZERO),(9,(-5,0,0)),(23,(-13,0,0))),
        pose(head,'rotation',(0,ZERO),(12,(6,0,0)),(23,(10,0,0))),
        pose(crystals,'rotation',(0,ZERO),(13,(4,0,0)),(20,(8,0,-3)),(23,(8,0,0)))]+
        [pose(hip,'rotation',(0,ZERO),(23,(0,0,s*5))) for s,i,hip,shin in legs]),
    action('shard_volley',19,[pose(body,'rotation',(0,(-13,0,0)),(2,(11,0,0)),(6,(-4,0,0)),(19,ZERO)),
        pose(head,'rotation',(0,(10,0,0)),(2,(-11,0,0)),(8,ZERO),(19,ZERO)),
        pose(crystals,'rotation',(0,(8,0,0)),(2,(-11,0,0)),(6,(4,0,0)),(19,ZERO))]+brace(5,0,19)),
    action('spike_warning',16,[pose(body,'position',(0,ZERO),(12,(0,-1.62,0)),(16,(0,-1.79,0))),
        pose(head,'position',(0,ZERO),(16,(0,-1.25,0)))]+
        [pose(hip,'rotation',(0,ZERO),(16,(0,0,s*12))) for s,i,hip,shin in legs]),
    action('spike_burst',26,[pose(body,'position',(0,(0,-1.79,0)),(3,(0,.46,0)),(8,(0,-.8,0)),(26,ZERO)),
        pose(head,'position',(0,(0,-1.25,0)),(4,(0,.36,0)),(14,ZERO),(26,ZERO)),
        pose(spines,'position',(0,ZERO),(3,(0,5.18,0)),(6,(0,4.55,0)),(12,(0,4.42,0)),(20,ZERO),(26,ZERO))]+
        [pose(hip,'rotation',(0,(0,0,s*12)),(4,(0,0,s*3)),(9,(0,0,s*8)),(26,ZERO)) for s,i,hip,shin in legs]),
    action('crystal_break_stagger',34,[pose(body,'rotation',(0,(-13,0,0)),(3,(9,0,-16)),(10,(-4,0,9)),(17,(2,0,-4)),(34,ZERO)),
        pose(head,'rotation',(0,(10,0,0)),(4,(12,-12,10)),(14,(-4,4,-3)),(34,ZERO))]+brace(5,0,34)),
    action('bite',13,[pose(head,'rotation',(0,ZERO),(4,(16,0,0)),(7,(-17,0,0)),(13,ZERO)),
        pose(head,'position',(0,ZERO),(4,(0,.23,.33)),(7,(0,-.23,-.83)),(13,ZERO))]),
    action('walk',16,[pose(hip,'rotation',*((k*2,(0,(-1)**i*s*15*math.sin(k*math.tau/8),
        -s*max(0,(-1)**i*s*10*math.cos(k*math.tau/8)))) for k in range(9))) for s,i,hip,shin in legs]+
        [pose(body,'position',(0,ZERO),(4,(0,.24,0)),(8,ZERO),(12,(0,.24,0)),(16,ZERO))],'loop'),
]

def posed(clip,t):
    def value(g,ch):
        keys=[(k['time'],[float(k['data_points'][0][axis]) for axis in 'xyz']) for k in
            clip['animators'].get(g['uuid'],{}).get('keyframes',[]) if k['channel']==ch]
        if not keys:return ZERO
        for (u,p),(v,q) in zip(keys,keys[1:]):
            if u<=t<=v:return [a+(b-a)*(t-u)/(v-u) for a,b in zip(p,q)]
        return keys[-1][1] if t>keys[-1][0] else keys[0][1]
    def walk(g,upper):
        o=g['origin'];d=value(g,'position');r=value(g,'rotation')
        def move(p):return upper(add(add(o,d),rot(sub(p,o),r)))
        for child in g['children']:
            if isinstance(child,dict):yield from walk(child,move)
            else:
                for quad,uv in by_id[child]:yield child,([move(p) for p in quad],uv)
    main=uid('element/Главный наклонный кристалл')
    remaining=[]; key=[]
    for id,quad in walk(root,lambda x:x): (key if id==main else remaining).append(quad)
    assert len(key)==9
    return remaining+key


def export():
    OUT.mkdir(parents=True,exist_ok=True)
    buf=io.BytesIO(); atlas.save(buf,format='PNG'); png=buf.getvalue()
    model={'meta':{'format_version':'4.10','model_format':'free','box_uv':False},'name':'NecroCraft – Кристаллический паук',
           'resolution':{'width':SIZE,'height':SIZE},'elements':elems,'outliner':[root],'animations':clips,
           'textures':[{'name':'crystal_spider_atlas.png','uuid':uid('atlas'),'id':'0','width':SIZE,'height':SIZE,'uv_width':SIZE,
                        'uv_height':SIZE,'mode':'bitmap','visible':True,'saved':True,'source':'data:image/png;base64,'+base64.b64encode(png).decode()}]}
    (OUT/'crystal-spider.bbmodel').write_text(json.dumps(model,ensure_ascii=False,separators=(',',':')),encoding='utf-8')
    image=Image.new('RGB',(1260,810),'#1c1d20');d=ImageDraw.Draw(image);font=ImageFont.load_default
    d.text((25,14),'Кристаллический паук',font=font(size=45),fill='#e8f4dc')
    d.text((29,75),'Страж Костницы  /  Модель Blockbench',font=font(size=20),fill='#a8b59a')
    def panel(x,y,w,h,cam,title,shadow=True):
        cam=unit(cam); right=unit(cross([0,1,0],cam)); up=cross(cam,right)
        points=[p for quad,_ in surfaces for p in quad]
        r=[dot(p,right) for p in points]; u=[dot(p,up) for p in points]
        zoom=min((w-34)/(max(r)-min(r)),(h-68)/(max(u)-min(u)))
        center_r=(max(r)+min(r))/2; center_u=(max(u)+min(u))/2-12/zoom
        focus=[center_r*a+center_u*b for a,b in zip(right,up)]
        im=render((w,h),cam,zoom,focus,shadow=shadow,surface=(surfaces,atlas,masks));image.paste(im,(x,y))
        d.rectangle((x,y,x+w-1,y+h-1),outline='#616952');d.text((x+14,y+h-31),title,font=font(size=18),fill='#e0edc9')
    panel(24,113,785,670,(-.70,.57,-1),'Основной ракурс')
    for i,(cam,title) in enumerate([((0,.05,-1),'Спереди'),((1,.07,0),'Сбоку'),
             ((0,.05,1),'Сзади'),((.001,1,.02),'Сверху')]):
        panel(827+(i%2)*206,113+(i//2)*335,200,329,cam,title,i!=3)
    image.save(OUT/'crystal-spider-preview.png',optimize=True)
    buf=io.BytesIO();buf.write(b'CRY1\x08')
    for clip,count in zip([{'animators':{},'length':0}]+clips,(1,15,12,11,17,19,10,13)):
        buf.write(struct.pack('>BH',count,len(surfaces)))
        for i in range(count):
            for quad,uv in posed(clip,clip['length']*i/max(1,count-1)):
                buf.write(struct.pack('>16f',*(v for p in quad for v in p),*uv))
    (ASSETS/'models/entity/crystal_spider.mesh.gz').write_bytes(gzip.compress(buf.getvalue(),mtime=0))
    (ASSETS/'textures/entity/crystal_spider.png').write_bytes(png)
    glow=Image.new('RGBA',atlas.size)
    for (kind,_),uv in tiles.items():
        if kind.startswith(('gem','tip')):glow.paste(atlas.crop(uv),uv[:2])
    glow.save(ASSETS/'textures/entity/crystal_spider_charge.png')


if __name__=='__main__':export()
