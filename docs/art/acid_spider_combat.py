"""Bake the Acid Spider's skeletal poses and produce a combat storyboard."""
import gzip, io, json, math, struct
from PIL import Image, ImageDraw, ImageFont
import acid_spider as a
from acid_spider import add, sub, rot, dot, cross, unit

Z=(0,0,0)
legs=[(1 if 'П' in g['name'] else -1,int(g['name'][-1]),g) for g in a.root['children'] if isinstance(g,dict) and g['name'].startswith('Лапа ')]
parent={}
def visit(g):
    for child in g['children']:
        if isinstance(child,dict):parent[child['uuid']]=g;visit(child)
visit(a.root)
# The braces and glass share the exact same pivot as the reservoir throughout its lift.
a.mount['origin']=a.cloud['origin'][:]

def ang(*keys):return [(g,'rotation',[(t,(x,0,z)) for t,x,z in keys]) for g in (a.cloud,a.mount)]
def collapse(amount,t):return [(g,'rotation',[(0,Z),(t,(0,0,s*amount))]) for s,i,g in legs]
CLIPS=[
 ('pressure_charge',24,ang((0,0,0),(11,-12,0),(24,-26,0))),
 ('acid_stream',16,ang((0,-26,0),(4,-12,0),(8,-19,0),(16,-14,0))+[(a.head,'rotation',[(0,Z),(4,(-12,0,0)),(16,(-6,0,0))])]),
 ('valve_recover',16,ang((0,-14,0),(6,3,0),(16,0,0))+[(a.head,'rotation',[(0,(-6,0,0)),(16,Z)])]),
 ('rupture_warning',25,ang((0,-7,0),(6,-13,-5),(11,-20,5),(16,-18,-6),(21,-24,7),(25,-26,0))+collapse(13,25)),
 ('tank_burst',19,ang((0,-26,0),(3,9,0),(19,10,0))+[(a.cloud,'scale',[(0,(1,1,1)),(2,(1.13,1.10,1.12)),(4,(.001,)*3),(19,(.001,)*3)]),(a.head,'position',[(0,Z),(5,(0,-2.35,0)),(19,(0,-2.65,0))])]+[(g,'rotation',[(0,(0,0,s*13)),(5,(0,0,s*25)),(19,(0,0,s*25))]) for s,i,g in legs]),
 ('walk',16,[(g,'rotation',[(k*2,(0,(-1)**i*s*13*math.sin(k*math.tau/8),-s*max(0,(-1)**i*s*9*math.cos(k*math.tau/8)))) for k in range(9)]) for s,i,g in legs])]

def interpolate(keys,t):
    if t<=keys[0][0]:return keys[0][1]
    for (x,p),(y,q) in zip(keys,keys[1:]):
        if t<=y:return [v+(w-v)*(t-x)/(y-x) for v,w in zip(p,q)]
    return keys[-1][1]

glass={tuple(uv) for (kind,_),uv in a.tiles.items() if kind in ('glass','crown')}
faces=sorted(zip(a.surfaces,a.owners),key=lambda p:tuple(p[0][1]) in glass)
solid=sum(tuple(uv) not in glass for (_,uv),g in faces)

def posed(tracks,t):
    states={}
    for g,ch,keys in tracks:states.setdefault(g['uuid'],{})[ch]=interpolate(keys,t)
    def move(p,g):
        while g:
            o=g['origin']; q=states.get(g['uuid'])
            if q:p=add(add(o,q.get('position',Z)),rot([v*s for v,s in zip(sub(p,o),q.get('scale',(1,1,1)))],q.get('rotation',Z)))
            g=parent.get(g['uuid'])
        return p
    return [([move(p,g) for p in vs],uv) for (vs,uv),g in faces]

def export():
    a.export(); model=a.OUT/'acid-spider.bbmodel'; data=json.loads(model.read_bytes()); data['outliner']=[a.root]; data['animations']=[]
    for name,length,tracks in CLIPS:
        anim={}
        for g,ch,keys in tracks:
            bone=anim.setdefault(g['uuid'],dict(name=g['name'],type='bone',keyframes=[]))
            for t,p in keys:bone['keyframes'].append(dict(channel=ch,time=t/20,data_points=[dict(zip('xyz',map(str,p)))],uuid=a.uid(f'{name}/{g["name"]}/{ch}/{t}'),interpolation='linear',color=-1))
        data['animations'].append(dict(name=name,uuid=a.uid(name),length=length/20,snapping=20,loop='loop' if name=='walk' else 'hold',animators=anim))
    model.write_text(json.dumps(data,ensure_ascii=False,separators=(',',':')),encoding='utf-8')
    assets=a.OUT.parents[1]/'src/main/resources/assets/necrocraft'
    a.atlas.save(assets/'textures/entity/acid_spider.png')
    buf=io.BytesIO();buf.write(b'ACD1\x07')
    for (_,length,tracks),count in zip([('idle',0,[])]+CLIPS,(1,13,9,9,14,11,13)):
        buf.write(struct.pack('>BHH',count,len(faces),solid))
        for i in range(count):
            for quad,uv in posed(tracks,length*i/max(1,count-1)):
                buf.write(struct.pack('>16f',*(v for p in quad for v in p),*uv))
    (assets/'models/entity/acid_spider.mesh.gz').write_bytes(gzip.compress(buf.getvalue(),mtime=0))
    storyboard()


def storyboard():
    import random
    cam=unit((-.83,.52,-1)); right=unit(cross([0,1,0],cam)); up=cross(cam,right); focus=(0,10,-8); zoom=11
    def project(p):return (246+dot(sub(p,focus),right)*zoom,192-dot(sub(p,focus),up)*zoom)
    frames=[]; times=[]
    for j,title in enumerate(('Подъём резервуара','Струя по дуге','Пауза после выстрела','Резервуар трещит','Разрыв и разлив')):
        _,length,tracks=CLIPS[j]
        for k in range(0,length+1,2):
            im=a.render((492,384),cam,zoom,focus,surface=(posed(tracks,k),a.atlas,a.masks)); d=ImageDraw.Draw(im)
            if j==1:
                for i in range(min(38,3*k+6)):
                    t=i/37; x,y=project((0,5.4+9*t-14*t*t,-10-31*t)); r=2+(i%3)
                    d.rectangle((x-r,y-r,x+r,y+r),fill=('#afd931' if i%4 else '#ebfa8f'))
            if j==4 and k>=2:
                rng=random.Random(44)
                for i in range(52):
                    ang=rng.random()*math.tau; v=rng.uniform(.36,1.43); r=min(28,k*v); drop=max(.05,16+rng.uniform(.15,1.35)*k-k*k*.12)
                    p=(math.cos(ang)*r,drop,5+math.sin(ang)*r);x,y=project(p); size=3 if i%5 else 6
                    d.rectangle((x-size,y-size,x+size,y+size),fill=('#cadf43' if drop>1 else '#8caf23'))
            d.text((13,353),title,font=ImageFont.load_default(size=20),fill='#e8f4ce');frames.append(im);times.append(100)
    frames[0].save(a.OUT/'acid-spider-combat.gif',save_all=True,append_images=frames[1:],duration=times,loop=0,disposal=2,optimize=True)

if __name__=='__main__':export()
