"""Editable Blockbench concept for the Plague Queen's Incubator Spider."""
import base64, gzip, io, json, math, random, struct, uuid
from pathlib import Path
from PIL import Image, ImageChops, ImageDraw, ImageFont, ImageFilter

OUT=Path(__file__).resolve().parents[2]/'build/spider-incubator'
ASSETS=Path(__file__).resolve().parents[2]/'src/main/resources/assets/necrocraft'
N=256
atlas=Image.new('RGBA',(N,N)); tiles={}; elems=[]; roots=[]; parents={}
SIDES=('north','east','south','west','up','down')
COLORS={'chitin':((36,35,34),(52,52,47),(65,66,54)), 'leg':((41,42,37),(59,62,47),(80,88,49)),
        'belly':((28,27,29),(43,41,38),(53,53,43)), 'rib':((48,46,33),(67,65,41),(93,99,47)),
        'fang':((54,56,41),(82,85,58),(108,111,75)), 'foot':((29,29,30),(38,38,36),(49,49,41)),
        'silk':((51,64,23),(74,95,24),(100,119,38)), 'rind':((83,107,21),(114,143,28),(151,175,44)),
        'lime':((113,146,24),(151,184,39),(190,212,69)), 'pale':((139,157,62),(173,188,91),(213,221,133))}

EYES=((2,5,3),(11,5,3),(5,9,2),(9,9,2))
GREEN=((150,196,26,255),(196,236,48,255),(218,251,92,255))
eye_tiles={}

def uid(key): return str(uuid.uuid5(uuid.NAMESPACE_URL,'necrocraft/incubator/'+key))
def tile(mat,variant):
    key=mat,variant
    if key in tiles: return tiles[key]
    k=len(tiles); x,y=(k%16)*16,(k//16)*16
    assert y<N
    rng=random.Random(mat+str(variant)); colors=COLORS[mat]; d=ImageDraw.Draw(atlas)
    d.rectangle((x,y,x+15,y+15),fill=colors[0]); step=4
    for a in range(0,16,step):
        for b in range(0,16,step):
            v=rng.choices(range(3),(5,5,2) if mat not in ('lime','pale') else (3,6,3))[0]
            c=tuple(max(0,min(255,q+rng.randint(-6,6))) for q in colors[v]); d.rectangle((x+a,y+b,x+a+step-1,y+b+step-1),fill=c)
    tiles[key]=[x,y,x+16,y+16];return tiles[key]

def paint_reference_face(shell):
    for face in ('north','up'):
        patch=atlas.crop(shell['faces'][face]['uv']); d=ImageDraw.Draw(patch)
        mask=Image.new('L',(16,16)); light=ImageDraw.Draw(mask)
        if face=='north':
            d.rectangle((3,0,12,1),fill=(83,93,30)); d.rectangle((5,2,10,3),fill=(59,67,26))
            for x,y,w in EYES:
                d.rectangle((x,y-1,x+w-1,y+w),fill=(62,76,23))
                d.rectangle((x-1,y,x+w,y+w-1),fill=(76,91,24))
                cell=(x,y,x+w-1,y+w-1)
                d.rectangle(cell,fill=GREEN[1]); light.rectangle(cell,fill=255)
                d.point((x,y),fill=GREEN[0]); d.point((x+1,y+1),fill=GREEN[2])
        else:
            d.rectangle((3,14,12,15),fill=(98,112,36))
            d.rectangle((3,12,4,13),fill=(80,91,35)); d.rectangle((11,12,12,13),fill=(88,102,35))
            d.rectangle((2,11,3,12),fill=(68,81,35)); d.rectangle((12,11,13,12),fill=(72,85,33))
        uv=tile('chitin','reference face '+face)
        atlas.paste(patch,tuple(uv[:2]))
        if face=='north':eye_tiles[tuple(uv)]=mask
        shell['faces'][face]['uv']=uv

def group(name, origin, parent=None):
    g={'name':name,'origin':origin,'rotation':[0,0,0],'uuid':uid('g/'+name),'export':True,'isOpen':False,'children':[]}
    (parent['children'] if parent else roots).append(g); parents[g['uuid']]=g; return g

def box(g,name,a,b,material,origin=None,rotation=None):
    faces={}
    for i,side in enumerate(SIDES):
        mat=material.get(side,material['default']) if isinstance(material,dict) else material
        uv=tile(mat,(len(elems)+i)%4).copy(); x,y,u,v=uv
        if b[1]-a[1]>2.5 and mat=='leg' and side not in ('up','down'): uv[2]=x+12
        faces[side]={'uv':uv,'texture':0}
    e={'name':name,'uuid':uid('e/'+name),'type':'cube','box_uv':False,'rescale':False,'locked':False,
       'from':a,'to':b,'origin':origin or [(s+t)/2 for s,t in zip(a,b)],'rotation':rotation or [0,0,0],'faces':faces}
    elems.append(e);g['children'].append(e['uuid']); return e

def beam(g,name,a,b,w,d,mat,over=.13):
    dx,dy,dz=[v-u for u,v in zip(a,b)]; L=math.sqrt(dx*dx+dy*dy+dz*dz)
    X=math.degrees(math.atan2(-dz,-dy)); Z=math.degrees(math.asin(dx/L)); x,y,z=a
    return box(g,name,[x-w/2,y-L-over,z-d/2],[x+w/2,y+over,z+d/2],mat,a,[X,0,Z])

def cocoon(g,prefix,x,y,z,s=1):
    # The shoulders and cap form chunky bevels, not spheres.
    for i,(lo,hi,w,l,mat,top) in enumerate([(0,.95,4.0,4.45,'silk','rind'),(.95,2.1,5.25,5.4,'rind','lime'),
                                              (2.1,3.8,5.55,5.55,'lime','pale'),(3.8,4.9,4.75,4.85,'pale','pale'),
                                              (4.9,5.65,3.0,3.45,'pale','pale')]):
        box(g,f'{prefix}_{i+1}',[x-w*s/2,y+lo*s,z-l*s/2],[x+w*s/2,y+hi*s,z+l*s/2],{'default':mat,'up':top})

root=group('Incubator',[0,0,0]); torso=group('Carapace',[0,8,2],root)
box(torso,'Thorax',[-4.7,5.25,-5.7],[4.7,10.05,3.6],'chitin')
box(torso,'Belly',[-6.05,4.75,.2],[6.05,10.3,12.85],'belly')
box(torso,'Wide shell',[-7.05,7.15,-.15],[7.05,12.25,12.95],'chitin')
box(torso,'Rear plate',[-5.65,7.85,12.95],[5.65,11.45,14.4],'rib')
box(torso,'Top shell',[-5.9,12.25,.25],[5.9,13.55,12.45],'chitin')
box(torso,'Dorsal keel',[-1.4,13.55,-.75],[1.4,14.55,13.0],'rib')
for sign,tag in [(-1,'L'),(1,'R')]:
    def band(name,x0,x1,y0,y1,z0,z1,mat):
        a,b=sorted([sign*x0,sign*x1]);return box(torso,tag+' '+name,[a,y0,z0],[b,y1,z1],mat)
    band('side skirt',5.45,7.3,7.0,9.0,2.3,11.5,'rib')
    band('raised collar',1.45,6.45,12.0,13.9,-1.15,.42,'rib')
    band('cross brace',1.42,6.85,12.31,13.75,6.05,7.55,'rib')
    band('rear brace',1.42,6.0,12.25,13.85,11.45,12.7,'rib')
    band('carapace edge',5.85,7.25,11.45,12.8,.4,11.9,'chitin')
    for j,(xx,yy,zz,ss) in enumerate([(4.9,9.85,3.44,1.04),(4.65,10.15,10.15,.94)]):
        if tag=='L' and j==1: yy+=.7;ss-=.05
        child=group(f'Cocoon {tag}{j+1}',[xx*sign,yy,zz],torso);cocoon(child,f'{tag}{j+1} Shell cocoon',xx*sign,yy,zz,ss)
head=group('Head',[0,7.5,-4.5],torso)
box(head,'Neck',[-3.8,6,-6.2],[3.8,9.6,-3.75],'belly')
shell=box(head,'Head shell',[-4.2,5.65,-11.05],[4.2,10.05,-5.95],'chitin')
paint_reference_face(shell)
box(head,'Forehead ridge',[-3.78,9.7,-9.6],[3.78,10.48,-7.42],{'default':'rib','up':'chitin'})
box(head,'Lower mask',[-2.85,4.18,-10.65],[2.85,6.1,-7.8],'belly')
for side,tag in [(-1,'L'),(1,'R')]:

    a=[side*2.85,5.88,-9.92];b=[side*3.04,2.9,-11.04]
    beam(head,tag+' Long fang',a,b,1.3,1.57,'fang')
legs=[]
for s,tag in [(-1,'L'),(1,'R')]:
    for j,(bx,bz,kx,ky,kz,fx,fz) in enumerate([(3.72,-5.75,8.6,7.2,-8.7,11.9,-13.7),
              (4.65,-2.62,10.45,8.0,-3.7,15.2,-5.38),(5.4,1.3,10.6,8.05,2.45,15.3,3.45),
              (5.66,6.1,9.9,7.9,8.95,12.52,13.42)]):
        a=[s*bx,7.45 if j==0 else 8.26,bz]; b=[s*kx,ky,kz]; c=[s*fx,.96,fz]
        hip=group(f'Leg {tag}{j+1}',a,root); shin=group(f'Shin {tag}{j+1}',b,hip); legs.append((s,j,hip,shin))
        box(hip,f'{tag}{j+1} hip plate',[a[0]-1.12,a[1]-1.0,a[2]-1.22],[a[0]+1.12,a[1]+1.08,a[2]+1.23],'chitin')
        beam(hip,f'{tag}{j+1} thigh',a,b,2.32,2.58,'chitin',.26)
        q=[b[i]+(c[i]-b[i])*.81 for i in range(3)]
        beam(shin,f'{tag}{j+1} olive shin',b,q,2.28,2.53,'leg',.27)
        beam(shin,f'{tag}{j+1} dark tip',q,c,2.25,2.49,'foot',.10)
        box(shin,f'{tag}{j+1} sole',[c[0]-1.05,0,c[2]-1.08],[c[0]+1.05,1.38,c[2]+1.08],'foot')
# Store the extra prop inside the opaque shell in Edit mode. The animation brings it out.
laid=group('Laid cocoon (animated)',[0,5.4,5.75],root);cocoon(laid,'Laid cocoon',0,5.4,5.75,.82)

anims={}
def track(g,channel,points,tracks=anims,key='lay'):
    anim=tracks.setdefault(g['uuid'],{'name':g['name'],'type':'bone','keyframes':[]})
    for t,p in points:
        data=dict(zip('xyz',map(str,p)))
        anim['keyframes'].append({'channel':channel,'data_points':[data], 'uuid':uid(f'{key}/{g["name"]}/{channel}/{t}'),
                                   'time':t,'color':-1,'interpolation':'linear'})
track(torso,'position',[(0,[0,0,0]),(.35,[0,-.55,0]),(.78,[0,-2.05,-.2]),(1.05,[0,-2.05,-.2]),(1.38,[0,-.8,0]),(1.85,[0,0,0]),(2.4,[0,0,0])])
track(head,'rotation',[(0,[0,0,0]),(.42,[4,0,0]),(.78,[-12,0,0]),(1.05,[-9,0,0]),(1.46,[5,0,0]),(1.85,[0,0,0])])
for side,j,hip,shin in legs:
    track(hip,'position',[(0,[0,0,0]),(.78,[0,-1.4,0]),(1.05,[0,-1.4,0]),(1.8,[0,0,0])])
    track(shin,'rotation',[(0,[0,0,0]),(.78,[(-1 if j<2 else 1)*7,0,side*(15 if j<3 else 10)]),
                           (1.05,[(-1 if j<2 else 1)*7,0,side*(15 if j<3 else 10)]),(1.8,[0,0,0])])
track(laid,'scale',[(0,[.001]*3),(.91,[.001]*3),(1.02,[.48]*3),(1.18,[1.12,.84,1.12]),(1.37,[1]*3),(2.4,[1]*3)])
track(laid,'position',[(0,[0,-4.05,-16.75]),(.91,[0,-4.05,-16.75]),(1.02,[0,-4.83,-19.35]),
                       (1.18,[0,-5.4,-20.75]),(2.4,[0,-5.4,-20.75])])

def motion(key,length,poses):
    result={}
    for g,ch,points in poses:
        track(g,ch,[(at*length,p) for at,p in points],result,key)
    return result

zero=[0,0,0]
raise_legs=[(hip,'rotation',[(0,zero),(1,[0,0,-s*28])]) for s,j,hip,shin in legs if j==0]
strike_legs=[(hip,'rotation',[(0,[0,0,-s*28]),(.62,[0,s*13,s*13]),(1,[0,s*13,s*13])]) for s,j,hip,shin in legs if j==0]
settle_legs=[(hip,'rotation',[(0,[0,s*13,s*13]),(.45,[0,s*6,s*5]),(1,zero)]) for s,j,hip,shin in legs if j==0]
gait=[]
for s,j,hip,shin in legs:
    sign=s*(-1)**j
    gait.append((hip,'rotation',[(k/8,[0,sign*10*math.sin(k*math.tau/8),-s*max(0,sign*8*math.cos(k*math.tau/8))]) for k in range(9)]))
clips=[('lay_cocoon',2.4,anims,'hold'),
       ('guard_windup',.8,motion('guard',.8,raise_legs+[(torso,'rotation',[(0,zero),(1,[13,0,0])])]),'hold'),
       ('guard_lunge',.35,motion('lunge',.35,strike_legs+[(torso,'rotation',[(0,[13,0,0]),(.5,[-11,0,0]),(1,[-9,0,0])])]),'hold'),
       ('guard_recover',1,motion('recover',1,settle_legs+[(torso,'rotation',[(0,[-9,0,0]),(.28,[-11,0,0]),(1,zero)])]),'hold'),
       ('bite',.45,motion('bite',.45,[(head,'rotation',[(0,zero),(.35,[12,0,0]),(.56,[-14,0,0]),(1,zero)])]),'hold'),
       ('walk',.7,motion('walk',.7,gait),'loop')]

def project_file():
    buf=io.BytesIO(); atlas.save(buf,format='PNG'); png=buf.getvalue()
    t={'name':'incubator_atlas.png','uuid':uid('texture'),'id':'0','width':N,'height':N,'uv_width':N,'uv_height':N,
       'particle':False,'mode':'bitmap','visible':True,'saved':True,'source':'data:image/png;base64,'+base64.b64encode(png).decode()}
    animations=[{'uuid':uid('animation/'+name),'name':name,'loop':loop,'length':length,'snapping':24,'animators':tracks}
                for name,length,tracks,loop in clips]
    return {'meta':{'format_version':'4.10','model_format':'free','box_uv':False},'name':'NecroCraft – Паук-Инкубатор',
            'resolution':{'width':N,'height':N},'elements':elems,'outliner':roots,'textures':[t],'animations':animations},png


def rot(p,angles):
    q=list(p)
    for a in (2,1,0):
        theta=math.radians(angles[a]); c,s=math.cos(theta),math.sin(theta); i,j=(a+1)%3,(a+2)%3
        u,v=q[i],q[j];q[i],q[j]=u*c-v*s,u*s+v*c
    return q

def add(a,b): return [u+v for u,v in zip(a,b)]
def sub(a,b): return [u-v for u,v in zip(a,b)]
def dot(a,b): return sum(u*v for u,v in zip(a,b))
def cross(a,b): return [a[1]*b[2]-a[2]*b[1],a[2]*b[0]-a[0]*b[2],a[0]*b[1]-a[1]*b[0]]
def unit(a): return [v/math.sqrt(dot(a,a)) for v in a]

def face_list(t,tracks=anims,prop='preview'):
    objects={e['uuid']:e for e in elems}
    def get(g,ch,default):
        if t is None or g['uuid'] not in tracks:return default
        keys=[(k['time'],[float(k['data_points'][0][axis]) for axis in 'xyz']) for k in tracks[g['uuid']]['keyframes'] if k['channel']==ch]
        if not keys:return default
        for (a,x),(b,y) in zip(keys,keys[1:]):
            if a<=t<=b:return [i+(j-i)*(t-a)/(b-a) for i,j in zip(x,y)]
        return keys[-1][1]
    def walk(g,upper):
        if g is laid and (prop=='skip' or prop=='preview' and (t is None or t<=.91)):return
        r=get(g,'rotation',[0,0,0]); p=get(g,'position',[0,0,0]); s=get(g,'scale',[1,1,1]); o=g['origin']
        def move(v): return upper(add(add(o,p),rot([q*n for q,n in zip(sub(v,o),s)],r)))
        for child in g['children']:
            if isinstance(child,dict):
                yield from walk(child,move);continue
            e=objects[child]; x,y,z=e['from']; X,Y,Z=e['to']; o2=e['origin']
            pts=[(x,y,z),(X,y,z),(X,Y,z),(x,Y,z),(x,y,Z),(X,y,Z),(X,Y,Z),(x,Y,Z)]
            pts=[move(add(o2,rot(sub(v,o2),e['rotation']))) for v in pts]
            for side,ids in zip(SIDES,[(3,2,1,0),(2,6,5,1),(6,7,4,5),(7,3,0,4),(7,6,2,3),(0,1,5,4)]):
                q=[pts[i] for i in ids]; uv=e['faces'][side]['uv']; yield q,uv
    if prop=='only':yield from walk(laid,lambda x:sub(x,laid['origin']))
    else:yield from walk(root,lambda x:x)


def game_mesh(texture):
    # Baked poses share one texture. The placed cocoon is a separate living entity.
    frames=[[list(face_list(None,prop='skip'))]]
    for (_,length,tracks,_),count in zip(clips,(25,9,8,11,10,16)):
        frames.append([list(face_list(length*i/(count-1),tracks,'skip')) for i in range(count)])
    frames.append([list(face_list(None,prop='only'))])
    output=io.BytesIO();output.write(b'INC1'+bytes([len(frames)]))
    for clip in frames:
        output.write(struct.pack('>BH',len(clip),len(clip[0])))
        for frame in clip:
            assert len(frame)==len(clip[0])
            for quad,uv in frame:
                output.write(struct.pack('>16f',*(c for p in quad for c in p),*uv))
    path=ASSETS/'models/entity/incubator.mesh.gz';path.parent.mkdir(parents=True,exist_ok=True)
    path.write_bytes(gzip.compress(output.getvalue(),mtime=0))
    path=ASSETS/'textures/entity/incubator.png';path.parent.mkdir(parents=True,exist_ok=True);path.write_bytes(texture)


def render(size,view,zoom,focus,t=None,shadow=True,*,surface=None):
    quads_source,texture,emission=surface if surface is not None else (face_list(t),atlas,eye_tiles)
    w,h=size; im=Image.new('RGBA',size); d=ImageDraw.Draw(im)
    for y in range(h):
        f=y/h; d.line((0,y,w,y),fill=(37+int(f*10),36+int(f*10),40+int(f*9),255))
    cam=unit(view); right=unit(cross([0,1,0],cam)); up=cross(cam,right); sun=unit([-0.5,1,-.68])
    def project(p):
        v=sub(p,focus);return w/2+dot(v,right)*zoom,h/2-dot(v,up)*zoom
    if shadow:
        plate=Image.new('RGBA',size); sd=ImageDraw.Draw(plate)
        sd.polygon([project((14.6*math.cos(i*math.tau/64),0,13.4*math.sin(i*math.tau/64))) for i in range(64)],fill=(10,10,12,175))
        if t is not None and t>1.17:
            sd.polygon([project((3.2*math.cos(i*math.tau/36),0,-15+2.7*math.sin(i*math.tau/36))) for i in range(36)],fill=(30,35,8,155))
        im.alpha_composite(plate.filter(ImageFilter.GaussianBlur(zoom*.82)))
    quads=[]
    for p,uv in quads_source:
        n=unit(cross(sub(p[1],p[0]),sub(p[3],p[0])))
        if dot(n,cam)<=1e-5:continue
        depth=sum(dot(v,cam) for v in p)/4; quads.append((depth,p,n,uv))
    for _,p,n,uv in sorted(quads,key=lambda f:f[0]):
        pts=[project(v) for v in p]; px,py=max(0,math.floor(min(x for x,y in pts))),max(0,math.floor(min(y for x,y in pts)))
        X,Y=min(w,math.ceil(max(x for x,y in pts))),min(h,math.ceil(max(y for x,y in pts)))
        if X<=px or Y<=py:continue
        a,b,_,c=[(x-px,y-py) for x,y in pts]; ax,ay=a; dx,dy=sub(b,a); ex,ey=sub(c,a); det=dx*ey-dy*ex
        if abs(det)<.01:continue
        u,v,U,V=uv; tc=texture.crop(uv)
        def coeff(m,k):
            A=(m*ey-k*dy)/det;B=(k*dx-m*ex)/det
            return A,B,-A*ax-B*ay
        affine=coeff(U-u,0)+coeff(0,V-v)
        tc=tc.transform((X-px,Y-py),Image.Transform.AFFINE,affine,Image.Resampling.NEAREST)
        shade=.61+.37*max(0,dot(n,sun))+.10*max(0,n[1]);
        lit=tc.point([max(0,min(255,round(i*shade))) for i in range(256)]*3+list(range(256)))
        eye_mask=emission.get(tuple(uv))
        if eye_mask is not None:
            lit.paste(tc,mask=eye_mask.transform(lit.size,Image.Transform.AFFINE,affine,Image.Resampling.NEAREST))
        tc=lit
        mask=Image.new('L',tc.size);ImageDraw.Draw(mask).polygon([(x-px,y-py) for x,y in pts],fill=255)
        tc.putalpha(ImageChops.multiply(tc.getchannel('A'),mask));im.alpha_composite(tc,(px,py))
    return im.convert('RGB')


def previews():
    f=ImageFont.load_default
    sheet=Image.new('RGB',(1260,1045),'#202025'); d=ImageDraw.Draw(sheet)
    d.text((32,17),'Паук-Инкубатор',font=f(size=44),fill='#e8f0d7')
    d.text((35,73),'Приспешник Зелёной Матки  /  Рендер модели Blockbench',font=f(size=20),fill='#aeb797')
    def panel(x,y,w,h,view,z,focus,name,t=None,shadow=True):
        sheet.paste(render((w,h),view,z,focus,t,shadow),(x,y));d.rectangle((x,y,x+w-1,y+h-1),outline='#54554e')
        if name:d.text((x+11,y+h-30),name,font=f(size=17),fill='#dce6c6')
    panel(30,111,846,570,(.73,.54,-1),24,[0,7.8,.25],'Основной ракурс')
    for i,(view,label,o,z) in enumerate([((0,.14,-1),'Спереди',[0,8,0],9),((1,.14,-.07),'Сбоку',[0,8,0],9),((.02,1,-.06),'Сверху',[0,5,1],5.7)]):
        panel(895,111+i*193,335,184,view,z,o,label,shadow=i!=2)
    d.text((33,706),'Откладка кокона',font=f(size=25),fill='#c9da92')
    for i,(t,label) in enumerate([(0,'1. Готовится'),(.82,'2. Приседает'),(1.76,'3. Оставляет кокон')]):
        panel(30+i*404,747,392,262,(.71,.48,-1),10,[0,7.2,-1.0],label,t)
    sheet.save(OUT/'spider-incubator-preview.png',optimize=True)
    detail=render((740,530),(.25,.28,-1),60,[0,7.7,-10.65],shadow=False)
    detail.save(OUT/'spider-incubator-eyes.png',optimize=True)


if __name__=='__main__':
    OUT.mkdir(parents=True,exist_ok=True)
    model,texture=project_file()
    (OUT/'spider-incubator.bbmodel').write_text(json.dumps(model,ensure_ascii=False,separators=(',',':')),encoding='utf-8')
    (OUT/'incubator_atlas.png').write_bytes(texture)
    game_mesh(texture)
    previews()
