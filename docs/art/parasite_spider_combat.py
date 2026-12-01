"""Bake the Parasite Spider's editable motion and Forge pose meshes."""
import gzip, io, json, math, struct
from PIL import Image, ImageDraw, ImageFont
import parasite_spider as a
from spider_incubator import add, sub, rot

Z=(0,0,0)
legs=[g for g in a.root['children'] if g['name'].startswith(('Лапа ','Передний крюк'))]
parent={}
def visit(g):
    for child in g['children']:
        if isinstance(child,dict):parent[child['uuid']]=g;visit(child)
visit(a.root)
def track(g,ch,*keys):return g,ch,keys
def hook(start,mid,end,ticks):
    return [track(g,'rotation',(0,(start,0,0)),(ticks*.34,(mid,0,0)),(ticks,(end,0,0))) for g in legs if g['name'].startswith('Передний')]
clips=[
 ('crouch',9,[track(a.root,'position',(0,Z),(9,(0,-.55,0)))]+hook(0,8,19,9)),
 ('leap',16,[track(a.root,'rotation',(0,(16,0,0)),(6,(-16,0,0)),(16,(8,0,0)))]+hook(19,-41,-8,16)),
 ('latch_drain',16,[track(a.root,'rotation',(0,(62,0,0)),(8,(66,0,0)),(16,(62,0,0))),
                    track(a.abdomen,'scale',(0,(1,1,1)),(8,(1.06,1.14,1.03)),(16,(1,1,1)))]+hook(-20,11,-20,16)),
 ('knock_off',14,[track(a.root,'rotation',(0,(58,0,0)),(4,(-21,0,24)),(9,(15,0,-12)),(14,Z))]+hook(12,-36,0,14)),
 ('walk',16,[track(g,'rotation',*((k*2,(0,12*math.sin(k*math.tau/8+i*math.pi),
              (1 if 'П' in g['name'].split()[-1] else -1)*max(0,7*math.cos(k*math.tau/8+i*math.pi)))) for k in range(9))) for i,g in enumerate(legs)])]

def value(keys,t):
    if t<=keys[0][0]:return keys[0][1]
    for (x,p),(y,q) in zip(keys,keys[1:]):
        if t<=y:return [v+(w-v)*(t-x)/(y-x) for v,w in zip(p,q)]
    return keys[-1][1]

def posed(tracks,t):
    states={}
    for g,ch,keys in tracks:states.setdefault(g['uuid'],{})[ch]=value(keys,t)
    def move(p,g):
        while g:
            o=g['origin']; q=states.get(g['uuid'])
            if q:p=add(add(o,q.get('position',Z)),rot([v*s for v,s in zip(sub(p,o),q.get('scale',(1,1,1)))],q.get('rotation',Z)))
            g=parent.get(g['uuid'])
        return p
    return [([move(p,g) for p in vs],uv) for (vs,uv),g in zip(a.surfaces,a.owners)]

def export():
    a.export(); model=a.OUT/'parasite-spider.bbmodel'; data=json.loads(model.read_bytes()); data['animations']=[]
    for name,length,tracks in clips:
        anim={}
        for g,ch,keys in tracks:
            bone=anim.setdefault(g['uuid'],dict(name=g['name'],type='bone',keyframes=[]))
            for t,p in keys:bone['keyframes'].append(dict(channel=ch,time=t/20,data_points=[dict(zip('xyz',map(str,p)))],uuid=a.uid(f'{name}/{g["name"]}/{ch}/{t}'),interpolation='linear',color=-1))
        data['animations'].append(dict(name=name,uuid=a.uid(name),length=length/20,snapping=20,loop='loop' if name in ('walk','latch_drain') else 'hold',animators=anim))
    model.write_text(json.dumps(data,ensure_ascii=False,separators=(',',':')),encoding='utf-8')
    assets=a.OUT.parents[1]/'src/main/resources/assets/necrocraft'
    a.atlas.save(assets/'textures/entity/parasite_spider.png')
    buf=io.BytesIO();buf.write(b'PAR1\x06')
    for (_,length,tracks),count in zip([('idle',0,[])]+clips,(1,7,10,10,9,10)):
        buf.write(struct.pack('>BH',count,len(a.surfaces)))
        for i in range(count):
            for quad,uv in posed(tracks,length*i/max(1,count-1)):
                buf.write(struct.pack('>16f',*(v for p in quad for v in p),*uv))
    (assets/'models/entity/parasite_spider.mesh.gz').write_bytes(gzip.compress(buf.getvalue(),mtime=0))
    gif()

def gif():
    frames=[]
    for j,title in enumerate(('Подготовка к прыжку','Прыжок с раскрытыми крюками','Зацеп и высасывание жизни','Сброс и падение')):
        _,length,tracks=clips[j]; n=length if j==2 else max(5,length//2)
        for i in range(n+1):
            f=i/n; rise=4*math.sin(math.pi*f) if j==1 else 2*(1-f) if j==3 else 0
            q=[([(x,y+rise,z) for x,y,z in vs],uv) for vs,uv in posed(tracks,length*f)]
            im=a.render((470,330),(-.78,.53,-1),17,(0,3,-.6),shadow=False,surface=(q,a.atlas,a.glow))
            d=ImageDraw.Draw(im);d.text((12,298),title,font=ImageFont.load_default(size=20),fill='#e8f4ce');frames.append(im)
    frames[0].save(a.OUT/'parasite-spider-combat.gif',save_all=True,append_images=frames[1:],duration=90,loop=0,disposal=2,optimize=True)

if __name__=='__main__':export()
