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
points=a.path+[(0,23.05,-4.01)]
rest=[math.degrees(math.atan2(q[2]-p[2],q[1]-p[1])) for p,q in zip(points,points[1:])]
strike=[-40,-60,-79,-90,-99,-108,-116,-126,-137,-153]

def bend(*keys):
    return [(g,[(t,(f*(strike[i]-rest[i]-(strike[i-1]-rest[i-1] if i else 0)),0,0)) for t,f in keys]) for i,g in enumerate(joints)]

def sweep(*keys):
    return [(g,[(t,(f*12,s*f*36,-s*abs(f)*12)) for t,f in keys]) for g in legs if g['name'].endswith(('1','2')) for s in [1 if 'П' in g['name'] else -1]]

clips=[('tail_windup',17,bend((0,0),(9,-.15),(17,-.09))),
       ('venom_sting',8,bend((0,-.09),(3,1),(5,.94),(8,.81))),
       ('tail_recover',19,bend((0,.81),(9,.25),(14,-.07),(19,0))),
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
    a.geo.atlas.save(assets/'textures/entity/scorpion_spider.png')
    buf=io.BytesIO();buf.write(b'SCP1\x07')
    for (_,length,tracks) in [('idle',0,[])]+clips:
        buf.write(struct.pack('>BH',length+1,len(a.geo.surfaces)))
        for i in range(length+1):
            for quad,uv in posed(tracks,i):buf.write(struct.pack('>16f',*(v for p in quad for v in p),*(u*4 for u in uv)))
    (assets/'models/entity/scorpion_spider.mesh.gz').write_bytes(gzip.compress(buf.getvalue(),mtime=0))
    cam=unit((-.78,.36,-1));right=unit(cross([0,1,0],cam));up=cross(cam,right);focus=(0,17,1);zoom=7.4
    def project(p):return (264+dot(sub(p,focus),right)*zoom,188-dot(sub(p,focus),up)*zoom)
    frames=[]
    for j,title in enumerate(('Замах хвостом','Удар ядовитым жалом','Хвост возвращается','Замах передними лапами','Размашистый удар')):
        _,length,tracks=clips[j]
        for t in range(length+1):
            if t%2 and not (j==1 and t==3):continue
            im=render((528,388),cam,zoom,focus,shadow=False,surface=(posed(tracks,t),a.geo.atlas,a.geo.glow));d=ImageDraw.Draw(im)
            if j<2 and (j==0 or t<5):
                coords=[project((17*math.cos(i*math.tau/24),.4,-33+17*math.sin(i*math.tau/24))) for i in range(25)]
                d.line(coords,fill='#90be39',width=2)
            d.text((14,353),title,font=ImageFont.load_default(size=20),fill='#e8f4ce');frames.append(im)
    frames[0].save(a.OUT/'scorpion-spider-combat.gif',save_all=True,append_images=frames[1:],duration=100,loop=0,disposal=2,optimize=True)

if __name__=='__main__':export()
