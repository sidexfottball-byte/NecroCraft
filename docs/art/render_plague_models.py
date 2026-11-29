"""Offline renders of baked item geometry and the actual posed vanilla ModelBox mesh."""
import io, json, math, sys
from pathlib import Path
from zipfile import ZipFile
from PIL import Image, ImageDraw, ImageFont, ImageEnhance

proj=Path(__file__).resolve().parents[2]; build=proj/'build'
assets=proj/'src/main/resources/assets/necrocraft'
font=ImageFont.load_default

def sub(a,b): return tuple(x-y for x,y in zip(a,b))
def dot(a,b): return sum(x*y for x,y in zip(a,b))
def cross(a,b): return (a[1]*b[2]-a[2]*b[1],a[2]*b[0]-a[0]*b[2],a[0]*b[1]-a[1]*b[0])
def unit(a):
    n=math.sqrt(dot(a,a)) or 1
    return tuple(x/n for x in a)

def project(im,mesh,center,scale,yaw,tilt,focus=(0,0,0)):
    y,t=map(math.radians,(yaw,tilt))
    cam=(math.sin(y)*math.cos(t),math.sin(t),-math.cos(y)*math.cos(t))
    right=(math.cos(y),0,math.sin(y)); up=cross(right,cam)
    def p(v):
        d=sub(v,focus)
        return center[0]+dot(d,right)*scale,center[1]-dot(d,up)*scale
    faces=[]
    for tex,verts in mesh:
        xyz=[v[:3] for v in verts]; pts=[p(v) for v in xyz]
        norm=unit(cross(sub(xyz[1],xyz[0]),sub(xyz[2],xyz[0])))
        shade=.60+.40*abs(dot(norm,unit((-.55,.85,-.7))))
        faces.append((sum(dot(v,cam) for v in xyz),pts,tex,[v[3:] for v in verts],shade))
    for _,pts,tex,uv,shade in sorted(faces,key=lambda f:f[0]):
        x0=max(0,math.floor(min(x for x,y in pts))); y0=max(0,math.floor(min(y for x,y in pts)))
        x1=min(im.width,math.ceil(max(x for x,y in pts))+1); y1=min(im.height,math.ceil(max(y for x,y in pts))+1)
        if x1<=x0 or y1<=y0: continue
        pts=[(x-x0,y-y0) for x,y in pts]; a,b,_,c=pts
        dx,dy=sub(b,a); ex,ey=sub(c,a); det=dx*ey-ex*dy
        if abs(det)<.02: continue
        def coeff(i):
            ua,ub,_,uc=[v[i]*tex.size[i] for v in uv]
            px=((ub-ua)*ey-(uc-ua)*dy)/det; py=((uc-ua)*dx-(ub-ua)*ex)/det
            return px,py,ua-px*a[0]-py*a[1]
        region=tex.transform((x1-x0,y1-y0),Image.Transform.AFFINE,coeff(0)+coeff(1),resample=Image.Resampling.NEAREST)
        region=ImageEnhance.Brightness(region).enhance(shade)
        mask=Image.new('L',region.size); ImageDraw.Draw(mask).polygon(pts,fill=255)
        im.paste(region,(x0,y0),mask)

def item(n,wood='oak'):
    def load(name):
        model=json.loads((assets/'models/item'/f'{name}.json').read_text())
        if 'parent' not in model: return model
        parent=load(model['parent'].split('/')[-1])
        return {**parent,**model,'textures':{**parent['textures'],**model.get('textures',{})}}
    name='plague_harpoon'+('_'+wood if wood!='oak' else '')+(f'_{n}' if n else '')
    model=load(name)
    mats={k:Image.open(assets/'textures'/f'{v.split(":")[1]}.png').convert('RGB') for k,v in model['textures'].items() if not v.startswith('#')}
    out=[]
    for e in model['elements']:
        a,b=e['from'],e['to']; x,y,z=a; X,Y,Z=b
        verts=[(x,y,z),(X,y,z),(X,Y,z),(x,Y,z),(x,y,Z),(X,y,Z),(X,Y,Z),(x,Y,Z)]
        if 'rotation' in e:
            r=e['rotation']; ox,oy,oz=r['origin']; t=math.radians(r['angle']); c,s=math.cos(t),math.sin(t)
            verts=[(ox+(u-ox)*c-(v-oy)*s,oy+(u-ox)*s+(v-oy)*c,w) for u,v,w in verts]
        for key,ids in zip(('north','south','west','east','up','down'),((3,2,1,0),(6,7,4,5),(7,3,0,4),(2,6,5,1),(7,6,2,3),(0,1,5,4))):
            out.append((mats[e['faces'][key]['texture'][1:]],[verts[i]+uv for i,uv in zip(ids,((.04,.04),(.95,.04),(.95,.95),(.04,.95)))]))
    return out

def bg(title,sub):
    im=Image.new('RGB',(1080,550),'#161d19'); d=ImageDraw.Draw(im)
    d.text((35,18),title,fill='#f0dbb1',font=font(size=34)); d.text((37,66),sub,fill='#a6b7aa',font=font(size=18))
    return im,d

def panel(d,x,w,tag):
    d.rounded_rectangle((x,111,x+w,510),15,fill='#26332b',outline='#42564a',width=2)
    d.text((x+18,469),tag,fill='#e7cf9c',font=font(size=22))

its=[item(i,'spruce') for i in range(7)]
img,d=bg('Еловый гарпун','Офлайн-рендер · NecroCraft 0.3.44')
for x,yaw,tag in ((35,-21,'Дерево и катушка с нитью'),(557,155,'Железный крюк')):
    panel(d,x,485,tag); d.ellipse((x+155,425,x+325,453),fill='#1b2520')
    project(img,its[0],(x+244,281),28,yaw,23,(8,7.1,8))
img.save(build/'plague-harpoon-spruce-0.3.44.png')

compare,d=bg('Спасательный гарпун · шесть пород','Офлайн-рендер · оттенок зависит от досок в рецепте')
for i,(wood,label) in enumerate((('spruce','Ель'),('dark_oak','Тёмный дуб'),('oak','Дуб'),
                                  ('birch','Берёза'),('jungle','Тропическое дерево'),('acacia','Акация'))):
    x=35+(i%3)*340; y=108+(i//3)*210
    d.rounded_rectangle((x,y,x+322,y+192),15,fill='#26332b',outline='#42564a',width=2)
    project(compare,item(0,wood),(x+161,y+82),19,-21,23,(8,7.1,8))
    d.text((x+17,y+154),label,fill='#e7cf9c',font=font(size=22))
compare.save(build/'plague-harpoon-woods-0.3.44.png')

if len(sys.argv)>1:
    with ZipFile(sys.argv[1]) as jar:
        mats={k:Image.open(io.BytesIO(jar.read('assets/minecraft/textures/entity/'+v))).convert('RGB') for k,v in [('steve','steve.png'),('skeleton','skeleton/skeleton.png')]}
    mats['iron']=Image.open(assets/'textures/blocks/lair_fixtures.png').convert('RGB')
    mesh={k:[] for k in ('seated','slumped','hanging')}
    for line in (build/'plague-remains-mesh.txt').read_text().splitlines():
        pose,key,*numbers=line.split(); n=list(map(float,numbers)); mesh[pose].append((mats[key],[tuple(n[i:i+5]) for i in range(0,20,5)]))
    assert all(len(m)>30 for m in mesh.values())
    im,d=bg('Останки Заражения · 3D','Офлайн-рендер ванильных моделей и текстур в позах из мода')
    for x,pose,tag in ((35,'seated','Сидящий у двери'),(379,'slumped','Узник · нижние путы'),(723,'hanging','Узник · верхние путы')):
        panel(d,x,322,tag); d.ellipse((x+76,421,x+247,443),fill='#1a221c')
        project(im,mesh[pose],(x+163,309),166,-31,10,(0,.77,0))
    im.save(build/'plague-remains-3d-0.3.40.png')

seq=[]
for i in range(29):
    wait=i<4; age=max(0,i-4); n=0 if wait else 1 if age<2 else 2+(age//2)%4 if age<21 else 6 if age<24 else 0
    im,d=bg('Гарпун · цикл анимации','Раскадровка с 3D-моделью и схемой троса — не запись из Minecraft')
    panel(d,35,405,'Модель в руке'); panel(d,466,577,'Полёт и подтягивание');
    project(im,its[n],(231,287+(12 if n==1 else 0)),22,-24+(12 if n==1 else 0),20,(8,7,8))
    d.rectangle((869,236,1021,386),fill='#455544',outline='#8b9672',width=2)
    d.ellipse((875,240,895,260),outline='#dba86c',width=4)
    d.rectangle((485,386,869,413),fill='#35683c')
    slide=max(0,min(1,(age-8)/13)); slide=slide*slide*(3-2*slide)
    lift=max(0,min(1,(age-4)/9)); lift=lift*lift*(3-2*lift)
    start=(516+slide*368,377-158*lift); target=(885,250)
    tip=tuple(round(a+(b-a)*min(1,age/4)) for a,b in zip(start,target))
    if 0<age<22:
        d.line((start,tip),fill='#d3b482',width=3); x,y=tip; d.polygon([(x,y),(x-15,y+1),(x-10,y+9)],fill='#d0d9cb')
    x,y=start; d.ellipse((x-7,y-7,x+7,y+7),fill='#bfcbae')
    tag='Готов' if wait else 'Выстрел / отдача' if age<4 else 'Зацеп / натяжение' if age<9 else 'Подъём / вращение катушки' if age<22 else 'Возврат в исходное положение'
    d.text((486,134),tag,fill='#e9d4a7',font=font(size=23))
    seq.append(im.resize((864,440),Image.Resampling.LANCZOS))
seq[0].save(build/'plague-harpoon-animation-0.3.44.gif',save_all=True,append_images=seq[1:],duration=[70]*28+[800],loop=0,optimize=True)
