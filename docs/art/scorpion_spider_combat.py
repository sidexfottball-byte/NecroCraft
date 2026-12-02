"""Bake the Scorpion Spider's authored animation into Forge poses and a GIF."""
import gzip, io, json, math, struct
from PIL import Image, ImageDraw, ImageFont
import scorpion_spider as a
from spider_incubator import add, sub, rot, unit, cross, dot, render

Z=(0,0,0)
parent={}; joints=[]; legs=[]
def visit(g):
    if g['name'].startswith('Сегмент хвоста '):joints.append(g)
    if g['name'].startswith('Лапа '):legs.append(g)
    for child in g['children']:
        if isinstance(child,dict):parent[child['uuid']]=g;visit(child)
visit(a.root)
joints.append(a.sting)
joint_index={g['uuid']:i for i,g in enumerate(joints)}
points=a.path+[(0,23.05,-4.01)]
rest=[math.degrees(math.atan2(q[2]-p[2],q[1]-p[1])) for p,q in zip(points,points[1:])]
strike=[-40,-60,-79,-90,-99,-108,-116,-126,-137,-153]

def bend(*keys):
    return [(g,[(t,(f*(strike[i]-rest[i]-(strike[i-1]-rest[i-1] if i else 0)),0,0)) for t,f in keys]) for i,g in enumerate(joints)]

def sweep(*keys):
    return [(g,[(t,(f*12,s*f*36,-s*abs(f)*12)) for t,f in keys]) for g in legs if g['name'].endswith(('1','2')) for s in [1 if 'П' in g['name'] else -1]]

clips=[('tail_windup',17,bend((0,0),(9,-.15),(17,-.09))),
       ('dizzy_sting',8,bend((0,-.09),(2,.13),(4,1),(6,.93),(8,.81))),
       ('tail_recover',19,bend((0,.81),(4,1.08),(9,.58),(15,-.09),(19,0))),
       ('sweep_windup',12,sweep((0,0),(12,-.78))),
       ('leg_sweep',16,sweep((0,-.78),(4,.9),(7,.74),(16,0))),
       ('walk',16,[(g,[(k*2,(0,10*math.sin(k*math.tau/8+i*math.pi),-s*max(0,8*math.cos(k*math.tau/8+i*math.pi)))) for k in range(9)]) for g in legs for i in [int(g['name'][-1])] for s in [1 if 'П' in g['name'] else -1]])]

def posed(tracks,t):
    def interpolate(keys):
        for (u,p),(v,q) in zip(keys,keys[1:]):
            if u<=t<=v:return [x+(y-x)*(t-u)/(v-u) for x,y in zip(p,q)]
        return keys[-1][1]
    angles={g['uuid']:interpolate(keys) for g,keys in tracks}
    def move(p,g):
        while g:
            o=g['origin']; r=angles.get(g['uuid'])
            if r:p=add(o,rot(sub(p,o),r))
            g=parent.get(g['uuid'])
        return p
    return [([move(p,g) for p in vs],uv) for (vs,uv),g in zip(a.geo.surfaces,a.geo.owners)]

def ease(t):
    t=max(0,min(1,t))
    return t*t*(3-2*t)

def blend(old,new,t):
    return [([mix(p,q,t) for p,q in zip(first,second)],uv)
            for (first,uv),(second,_) in zip(old,new)]

def mix(p,q,t):
    return tuple(x+(y-x)*t for x,y in zip(p,q))

def wrapped(side,lift=0,wind=0,swing=0):
    guide=[(0,16.3,16.5),(4,21,19),(10.5,26,16.5),(15,30,10),(17,32,1),
           (17.5,31,-9),(17,25,-20),(16,19,-29),(9,17,-37),(1,19,-36),(-5,21,-30)]
    path=[]
    for i,(x,y,z) in enumerate(guide):
        leverage=i/(len(guide)-1)
        bow=math.sin(leverage*math.pi)
        x,z=x+wind*bow*6,z+wind*bow*5
        spin=swing*ease(leverage)
        x,z=x*math.cos(spin)+z*math.sin(spin),z*math.cos(spin)-x*math.sin(spin)
        path.append((x*side,y+16.3*lift*ease(leverage),z))
    def move(p,i):
        old,new=points[i],path[i]
        old_axis=sub(points[i+1],old); new_axis=sub(path[i+1],new)
        ahead=unit(old_axis); direction=unit(new_axis)
        # Preserve the section's width and thickness around the authored center line.
        right=unit(sub((1,0,0),tuple(dot(direction,(1,0,0))*v for v in direction)))
        up=cross(direction,right)
        off=sub(p,old)
        axial=dot(off,ahead)/math.dist(old,points[i+1])
        tall=dot(off,cross(ahead,(1,0,0)))
        return tuple(v+l*axial+r*off[0]+u*tall for v,l,r,u in zip(new,new_axis,right,up))
    return [([move(p,joint_index[g['uuid']]) for p in vs] if g['uuid'] in joint_index else vs,uv)
            for (vs,uv),g in zip(a.geo.surfaces,a.geo.owners)]

def combo_pose(clip,t,side):
    idle=posed([],0)
    if clip==0:  # Arc after the sting, ending around the player's waist.
        return blend(posed(clips[1][2],4),wrapped(side),ease(t/12))
    if clip==1:  # Rise with the player, then tense in place.
        return wrapped(side,ease(t/16),wind=.14*math.sin(t/24*math.pi))
    if clip==2:  # Wind back with the grip closed; whip sideways after the release tick.
        if t<=8:return wrapped(side,1,wind=.90*ease(t/8))
        return blend(wrapped(side,1,wind=1-ease((t-8)/5),swing=-.93*ease((t-8)/4)),
                     idle,ease((t-11)/6))
    return blend(wrapped(side,.7,swing=-.21*ease(t/7)),idle,ease(t/15))

def turn_weight(point, joint):
    if joint is None:
        return 0
    best = None
    for i in range(max(0,joint-1),min(len(points)-1,joint+2)):
        base=points[i]; axis=sub(points[i+1],base); offset=sub(point,base)
        amount=max(0,min(1,dot(offset,axis)/dot(axis,axis)))
        distance=sum(value**2 for value in sub(offset,[value*amount for value in axis]))
        if best is None or distance<best[0]:
            best=distance,i+amount
    return round(255*ease(best[1]/(len(points)-1)))


def export():
    a.export(); model=a.OUT/'scorpion-spider.bbmodel'; data=json.loads(model.read_bytes()); data['animations']=[]
    for name,length,tracks in clips:
        anim={}
        for g,keys in tracks:
            anim[g['uuid']]=dict(name=g['name'],type='bone',keyframes=[dict(channel='rotation',time=t/20,
                data_points=[dict(zip('xyz',map(str,p)))],uuid=a.geo.uid(f'{name}/{g["name"]}/{t}'),interpolation='linear',color=-1) for t,p in keys])
        data['animations'].append(dict(name=name,uuid=a.geo.uid(name),length=length/20,snapping=20,loop='loop' if name=='walk' else 'hold',animators=anim))
    model.write_text(json.dumps(data,ensure_ascii=False,separators=(',',':')),encoding='utf-8')
    assets=a.OUT.parents[1]/'src/main/resources/assets/necrocraft'
    buf=io.BytesIO();buf.write(b'SCP3\x0f')
    buf.write(struct.pack('>H',len(a.geo.surfaces)))
    buf.write(bytes(turn_weight(point,joint_index.get(g['uuid']))
                    for (quad,_),g in zip(a.geo.surfaces,a.geo.owners) for point in quad))
    def write_frames(length,frame):
        buf.write(struct.pack('>BH',length+1,len(a.geo.surfaces)))
        for i in range(length+1):
            for quad,uv in frame(i):buf.write(struct.pack('>16f',*(v for p in quad for v in p),*(u*4 for u in uv)))
    for (_,length,tracks) in [('idle',0,[])]+clips[:5]:
        write_frames(length,lambda i:posed(tracks,i))
    for clip,length in enumerate((12,24,17,24)):
        write_frames(length,lambda i:combo_pose(clip,i,1))
    write_frames(16,lambda i:posed(clips[-1][2],i))
    for clip,length in enumerate((12,24,17,24)):
        write_frames(length,lambda i:combo_pose(clip,i,-1))
    (assets/'models/entity/scorpion_spider.mesh.gz').write_bytes(gzip.compress(buf.getvalue(),mtime=0))
    preview()


def preview():
    cam=unit((-.78,.36,-1));focus=(0,20,1);zoom=6.4
    frames=[]
    sequence=[('Замах хвостом',11,lambda i:posed(clips[0][2],i*17/11)),
              ('Удар жалом',3,lambda i:posed(clips[1][2],i*4/3)),
              ('Захват хвостом',9,lambda i:combo_pose(0,i*12/9,1)),
              ('Подъём и удержание',24,lambda i:combo_pose(1,i,1)),
              ('Сдавливание и бросок',14,lambda i:combo_pose(2,i*17/14,1))]
    try:
        font=ImageFont.truetype('arial.ttf',20)
    except OSError:
        font=ImageFont.load_default(size=20)
        titles=('Wind-up','Sting','Tail grab','Lift and hold','Crush and throw')
        sequence=[(title,length,frame) for title,(_,length,frame) in zip(titles,sequence)]
    for j,(title,length,frame) in enumerate(sequence):
        for t in range(length+1):
            if t%2 and j!=1 and t!=length:continue
            im=render((528,388),cam,zoom,focus,shadow=False,surface=(frame(t),a.geo.atlas,a.geo.glow));d=ImageDraw.Draw(im)
            d.text((14,353),title,font=font,fill='#e8f4ce');frames.append(im)
    frames[0].save(a.OUT/'scorpion-spider-combat.gif',save_all=True,append_images=frames[1:],duration=100,loop=0,disposal=2,optimize=True)

if __name__=='__main__':export()
