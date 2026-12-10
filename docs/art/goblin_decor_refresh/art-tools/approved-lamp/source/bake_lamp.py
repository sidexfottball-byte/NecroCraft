"""Generate just the NecroCraft goblin lamp model, texture and game mesh. Requires Pillow."""
from PIL import Image,ImageDraw
from pathlib import Path
import math,io,json,base64,gzip,uuid,copy
root=Path(__file__).resolve().parents[1]
old=json.loads((root/'source/original.bbmodel').read_text())
m=copy.deepcopy(old);m['elements']=[];m['outliner'][0]['children']=[]
tex=Image.new('RGBA',(128,128))
d=ImageDraw.Draw(tex)
def tile(x,y,w,h,body,lights=None):
    d.rectangle((x,y,x+w-1,y+h-1),fill=body)
    if lights:
        l,s=lights
        d.line((x,y,x+w-1,y),fill=l)
        d.line((x,y+h-1,x+w-1,y+h-1),fill=s)
    return [x,y,x+w,y+h]
stone=tile(0,0,16,16,'#57544a',('#827b65','#383830'))
d.polygon([(0,3),(4,1),(8,1),(6,3),(4,6),(0,7)],fill='#696452')
d.polygon([(10,11),(13,8),(15,8),(15,15),(9,15)],fill='#46453a')
d.line((3,7,3,11,7,13),fill='#383832');d.line((4,7,4,10,7,12),fill='#6c6555')
moss=tile(16,0,16,16,'#585545',('#6d6853','#3d4132'))
d.polygon([(16,6),(24,6),(24,9),(28,9),(28,14),(16,14)],fill='#484d34')
d.polygon([(17,7),(23,7),(23,10),(27,10),(27,11),(19,11),(19,9),(17,9)],fill='#626545')
wood=tile(0,18,8,36,'#795036',('#906649','#533922'))
for x,y,l,c in [(0,19,18,'#8e6241'),(4,21,17,'#5d3b29'),(6,22,12,'#946c4c'),(2,34,17,'#63402d'),(5,38,12,'#9b6b46'),(0,40,9,'#a16c49')]:
    d.line((x,y,x,y+l),fill=c)
d.line((3,28,2,32,3,35),fill='#543324',width=1)
woodEnd=tile(8,18,8,8,'#976c49')
d.rectangle((9,19,14,24),outline='#63452f');d.point((11,21),fill='#ba8960')
brace=tile(9,27,8,23,'#684831',('#916447','#4a3226'))
d.line((10,29,10,44),fill='#814f34');d.line((13,31,13,47),fill='#573b2c')
iron=tile(34,0,12,16,'#454a40',('#787b6a','#2e352e'))
d.rectangle((34,3,35,13),fill='#575c4c');d.point((43,2),fill='#7c7862');d.point((42,12),fill='#705540')
dark=tile(47,0,12,16,'#333931',('#555a4f','#242922'))
bright=tile(60,0,8,8,'#827c64',('#a09a7c','#5c5b4b'))
rust=tile(69,0,10,12,'#72503a',('#8f6c4a','#48382c'))
d.point((71,4),fill='#9d724d');d.point((75,8),fill='#845c45')
hood=tile(81,0,16,16,'#4e5143',('#727764','#35382f'))
d.line((83,2,91,2),fill='#837e68');d.line((88,14,95,14),fill='#5a4434')
glass=tile(64,20,20,24,'#c67534',('#5b351f','#7d4022'))
d.rectangle((66,22,81,40),fill='#d29145')
d.polygon([(68,33),(70,33),(70,28),(72,28),(72,24),(76,24),(76,30),(78,30),(78,35),(81,35),(81,41),(67,41),(67,36),(68,36)],fill='#f2b557')
d.polygon([(71,39),(72,33),(73,33),(73,29),(75,29),(75,34),(77,34),(77,40),(75,42),(72,42)],fill='#ffdc87')
d.point((69,24),fill='#e8a051');d.point((80,27),fill='#f1ac55')
topwarm=tile(85,20,10,10,'#945227',('#b47035','#623923'))
def box(name,a,b,t,rot=(0,0,0),glow=False,end=None):
    e=copy.deepcopy(old['elements'][0]);e.update(name=name,uuid=str(uuid.uuid5(uuid.NAMESPACE_URL,'necrocraft/lamp/v2/'+name)),**{'from':a,'to':b},origin=[(x+y)*.5 for x,y in zip(a,b)],rotation=list(rot))
    for f,q in e['faces'].items():q['uv']=end if end and f in ('up','down') else t
    m['elements'].append(e);m['outliner'][0]['children'].append(e['uuid'])
    if glow: emissive.add(e['uuid'])
    return e
emissive=set()
# Squat rough stone with clipped corners, black strapping and a heavy timber upright.
box('plinth main',[-4.5,0,-3.6],[4.5,1.4,3.6],stone)
box('plinth shoulders',[-3.55,0,-4.35],[3.55,1.45,4.35],stone)
box('chipped mossy step',[-4.48,0,1.10],[-3.2,0.94,3.85],moss)
box('foot block',[-3.45,1.43,-3.20],[3.35,3.65,3.22],moss)
box('forged shoe',[-2,3.6,-1.92],[2,5.08,1.92],dark)
box('oak post',[-1.42,4.3,-1.43],[1.41,31.0,1.43],wood,end=woodEnd)
box('uneven splinter',[-1.65,7.3,-1.0],[-1.36,20.0,-.52],brace)
for j,(y,w) in enumerate([(6.45,1.67),(19.65,1.62),(28.15,1.79)]):
    box(f'forged collar {j}',[-w,y,-w],[w,y+1.00,w],iron)
    for s in (-1,1):
        a,b=sorted((s*(w-.025),s*(w+.29)))
        box(f'head front {j} {s}',[-.26,y+.24,a],[.38,y+.79,b],bright)
        box(f'head side {j} {s}',[a,y+.24,-.32],[b,y+.79,.31],bright)
for s in (-1,1):
    e=box(f'short knee {s}',[s*2.15-.38,3.42,-.75],[s*2.15+.38,8.35,.76],brace,(0,0,s*21),end=woodEnd)
# A little side loop and crooked stay, rather than a bright ornamental badge.
box('stay from post',[.94,23.05,-.51],[4.4,23.93,.53],iron)
box('stay knee',[2.45,20.45,-.4],[3.2,24.30,.42],dark,(0,0,-38))
box('loop top',[3.65,22.43,-.58],[4.55,23.14,.6],iron)
box('loop left',[3.55,20.8,-.52],[3.98,22.62,.54],dark)
box('loop right',[4.32,20.8,-.52],[4.75,22.62,.54],dark)
box('loop bottom',[3.55,20.79,-.56],[4.75,21.21,.57],iron)
# Lantern lamp centre stays on the vanilla particle position (x/z 0, ~36.8 model units).
box('housing socket',[-2.37,29.4,-2.36],[2.37,30.77,2.38],dark)
box('drip tray lower',[-3.12,30.63,-3.12],[3.12,31.45,3.12],iron)
box('drip tray lip',[-3.72,31.44,-3.63],[3.66,32.33,3.67],hood)
for x in (-2.67,2.67):
 for z in (-2.67,2.67):
    box(f'cage upright {x} {z}',[x-.39,31.94,z-.39],[x+.39,40.31,z+.39],iron)
    box(f'upright foot {x} {z}',[x-.54,32.12,z-.54],[x+.54,33.18,z+.54],dark)
for s in (-1,1):
    a,b=sorted((s*2.47,s*2.98))
    box(f'long sill {s}',[-2.78,32.37,a],[2.78,33.08,b],iron)
    box(f'short sill {s}',[a,32.37,-2.8],[b,33.08,2.8],iron)
    box(f'pane bar front {s}',[-.235,33,a],[.235,39.46,b],dark)
    box(f'pane bar side {s}',[a,33,-.235],[b,39.46,.235],dark)
    box(f'queen rail front {s}',[-2.82,37.97,a],[2.82,38.51,b],iron)
    box(f'queen rail side {s}',[a,37.97,-2.82],[b,38.51,2.82],iron)
box('glowing amber diffuser',[-2.39,32.98,-2.38],[2.39,39.95,2.38],glass,glow=True,end=topwarm)
for name,a,b,swatch in [
    ('hood brim',[-4.03,39.78,-3.93],[4.01,40.54,3.94],hood),
    ('hood lower shoulder',[-3.51,40.53,-3.43],[3.43,41.28,3.45],iron),
    ('hood upper shoulder',[-2.85,41.27,-2.78],[2.81,42.12,2.82],hood),
    ('hood chimney',[-1.64,42.11,-1.61],[1.64,43.46,1.66],dark),
    ('rain cap',[-2.18,43.43,-2.13],[2.19,44.08,2.18],hood),
    ('cap sooty crown',[-.7,44.05,-.72],[.72,45.05,.72],rust)]:
    box(name,a,b,swatch)
def rotate(p,o,r):
    p=[x-y for x,y in zip(p,o)]
    for i,angle in enumerate(map(math.radians,r)):
        j,k=(i+1)%3,(i+2)%3; a,b=p[j],p[k];c,s=math.cos(angle),math.sin(angle);p[j],p[k]=a*c-b*s,a*s+b*c
    return [round(x+y,4) for x,y in zip(p,o)]
q=[];g=[]
for e in m['elements']:
    x0,y0,z0=e['from'];x1,y1,z1=e['to']
    faces=[[(x1,y1,z0),(x0,y1,z0),(x0,y0,z0),(x1,y0,z0)],[(x1,y1,z1),(x1,y1,z0),(x1,y0,z0),(x1,y0,z1)],[(x0,y1,z1),(x1,y1,z1),(x1,y0,z1),(x0,y0,z1)],[(x0,y1,z0),(x0,y1,z1),(x0,y0,z1),(x0,y0,z0)],[(x0,y1,z0),(x1,y1,z0),(x1,y1,z1),(x0,y1,z1)],[(x0,y0,z1),(x1,y0,z1),(x1,y0,z0),(x0,y0,z0)]]
    for f,p in zip(['north','east','south','west','up','down'],faces):
        a,b,c,dd=e['faces'][f]['uv']; dest=g if e['uuid'] in emissive and f not in ('up','down') else q
        for point,(u,v) in zip(p,[(a,b),(c,b),(c,dd),(a,dd)]):
            dest.extend(rotate(point,e['origin'],e['rotation'])+[u/128,v/128])
mem=io.BytesIO();tex.save(mem,format='PNG');png=mem.getvalue()
m['resolution'].update(width=128,height=128);m['textures'][0].update(name='goblin_prop_lamp_post.png',width=128,height=128,uv_width=128,uv_height=128,source='data:image/png;base64,'+base64.b64encode(png).decode())
asset=root/'model';asset.mkdir(exist_ok=True)
(asset/'goblin_prop_lamp_post.bbmodel').write_text(json.dumps(m,separators=(',',':')))
rig={'bones':[{'n':'lamp_post','p':-1,'o':[0,0,0],'r':[0,0,0],'q':q,'g':g}],'anims':{}}
base=root/'game-assets/assets/necrocraft'
for kind,fn,blob in [('models','goblin_prop_lamp_post.json.gz',gzip.compress(json.dumps(rig,separators=(',',':')).encode(),mtime=0)),('textures','goblin_prop_lamp_post.png',png)]:
 out=base/kind/'entity'/fn;out.parent.mkdir(parents=True,exist_ok=True);out.write_bytes(blob)
assert len(g)==80 and (len(g)+len(q))==len(m['elements'])*120
print('lamp:',len(m['elements']),'cuboids;',len(g)//20,'emissive faces')
