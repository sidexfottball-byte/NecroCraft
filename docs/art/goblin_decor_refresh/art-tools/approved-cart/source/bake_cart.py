"""Reproduce the Forge preview of the NecroCraft ore cart. Requires Pillow."""
import base64,copy,gzip,io,json,uuid,math
from pathlib import Path
from PIL import Image,ImageDraw
here=Path(__file__).resolve().parent
old=json.loads((here/'original.bbmodel').read_text(encoding='utf-8-sig'))
m=copy.deepcopy(old)
src=Image.open(io.BytesIO(base64.b64decode(old['textures'][0]['source'].split(',')[1]))).convert('RGBA')
tex=Image.new('RGBA',(128,128));tex.paste(src,(0,0));ink=ImageDraw.Draw(tex)
def color(h):return tuple(bytes.fromhex(h))+(255,)
def sw(x,y,c):
    ink.rectangle((x,y,x+7,y+7),fill=color(c)); return [x,y,x+8,y+8]
def plank(x,y,colors,var):
    base,hi,shade,knot=map(color,colors)
    ink.rectangle((x,y,x+31,y+7),fill=base)
    ink.line((x,y,x+31,y),fill=hi);ink.line((x,y+7,x+31,y+7),fill=shade)
    for xx,yy,l,c in [(4+var,2,5,hi),(1,5,7,knot),(15,4,7,shade),(23-var,2,4,hi),(25,6,5,knot)]:
        ink.line((x+xx,y+yy,x+xx+l,y+yy),fill=c)
    ink.point((x+13,y+5),fill=knot);return [x,y,x+32,y+8]
boards=[plank(64,8*i,c,i%3) for i,c in enumerate([
('69422b','855943','4d2e20','593422'),('845339','a16e4e','653820','74462e'),
('9a6644','b07c53','784c33','875235'),('80563d','996e50','61412e','714a32'),
('956b49','b28a61','775339','8a603e'),('6b4a34','86664e','493424','563d2e')])]
charcoal,iron,flange,edge,mud,warm,coal,rust=[sw(64+8*i,55,c) for i,c in enumerate(['363b37','50574f','6b7369','8a8c78','44352d','674b3c','272b2a','795742'])]
def stone(x,y,base,hi,low,vein):
    r=sw(x,y,base)
    ink.polygon([(x,y),(x+4,y),(x+5,y+1),(x+3,y+3),(x+1,y+3),(x,y+4)],fill=color(hi))
    ink.polygon([(x+6,y+3),(x+7,y+3),(x+7,y+7),(x+3,y+7),(x+4,y+5),(x+6,y+5)],fill=color(low))
    if vein:
        for u,v in [(1,5),(2,4),(2,5),(3,3),(5,2),(6,2)]:ink.point((x+u,y+v),fill=color(vein))
    return r
rocks=[stone(64+i*8,65,*p) for i,p in enumerate([
('665e51','777264','504a43',None),('565851','686d5c','484c45',None),('59534c','787167','423e38',None),
('6f6350','80786a','534e3d','9e7944'),('615e50','787566','4a473e','af8752'),('706757','8b8068','53483d',None),
('50524b','717469','424740',None),('625649','7b6c58','484136',None)])]
m['elements']=[];m['outliner'][0]['children']=[]
def box(name,a,b,r,rot=(0,0,0)):
    e=copy.deepcopy(old['elements'][0]);e.update(name=name,uuid=str(uuid.uuid5(uuid.NAMESPACE_URL,'necrocraft/ore_cart/v2/'+name)),**{'from':a,'to':b},origin=[(x+y)*.5 for x,y in zip(a,b)],rotation=list(rot))
    for f in e['faces'].values():f['uv']=r
    m['elements'].append(e);m['outliner'][0]['children'].append(e['uuid']);return e
box('lower_frame',[-9.45,2.95,-5.92],[9.45,4.10,5.92],charcoal)
box('oak_floor',[-9.65,3.85,-6.08],[9.65,4.55,6.08],boards[0])
for i,(lo,hi,x,z) in enumerate([(4.48,6.49,9.69,6.02),(6.55,8.58,9.93,6.40),(8.65,11.30,10.19,6.82)]):
    for s in (-1,1):
        za,zb=sorted([s*(z-.74),s*z]);xa,xb=sorted([s*(x-.74),s*x])
        box(f'oak_broad_{s}_{i}',[-x,lo,za],[x,hi,zb],boards[1+i])
        box(f'oak_short_{s}_{i}',[xa,lo,-z+.68],[xb,hi,z-.68],boards[[0,3,4][i]])
for s in (-1,1):
    def z(a,b):return sorted((s*a,s*b))
    a,b=z(6.34,7.02);box(f'top_rough_oak_{s}',[-10.36,11.28,a],[10.36,11.88,b],boards[4])
    a,b=z(9.66,10.36);box(f'top_rough_oak_end_{s}',[a,11.28,-6.33],[b,11.88,6.33],boards[4])
    for t in (-1,1):
        xx=t*8.35
        for k,(y0,y1,zz) in enumerate([(4.27,6.6,5.86),(6.45,8.76,6.24),(8.56,11.60,6.65)]):
            a,b=z(zz,zz+.36);box(f'flat_forged_plate_{s}_{t}_{k}',[xx-.54,y0,a],[xx+.54,y1,b],iron)
            a,b=z(zz+.33,zz+.45);box(f'dull_rivet_{s}_{t}_{k}',[xx-.19,y1-.65,a],[xx+.19,y1-.27,b],edge)
        a,b=z(5.94,7.08);inner,outer=sorted((t*8.96,t*10.4))
        box(f'cap_{s}_{t}',[inner,11.68,a],[outer,12.04,b],iron)
    for j,xx in enumerate((-6.45,6.45)):
        for k,(lo,hi,w) in enumerate([(0.25,.95,1.58),(.95,1.64,2.35),(1.64,4.63,2.79),(4.63,5.32,2.35),(5.32,6.02,1.58)]):
            a,b=z(6.95,8.34);box(f'wheel_flange_{s}_{j}_{k}',[xx-w,lo,a],[xx+w,hi,b],iron if k in (2,3) else flange)
        for k,(lo,hi,w) in enumerate([(.99,1.68,1.29),(1.68,2.20,1.84),(2.20,4.13,2.04),(4.13,4.65,1.84),(4.65,5.32,1.29)]):
            a,b=z(8.31,8.53);box(f'wheel_inset_{s}_{j}_{k}',[xx-w,lo,a],[xx+w,hi,b],charcoal)
        a,b=z(8.48,8.8);box(f'axle_hub_{s}_{j}',[xx-.77,2.37,a],[xx+.77,3.91,b],flange)
        a,b=z(8.77,8.91);box(f'axle_hub_pin_{s}_{j}',[xx-.29,2.85,a],[xx+.29,3.43,b],charcoal)
for x in (-6.45,6.45):box(f'axle_{x}',[x-.43,2.72,-7.13],[x+.43,3.54,7.13],charcoal)
box('shaft',[9.65,4.3,-.70],[12.85,5.53,.70],iron);box('hitch',[12.6,3.93,-1.10],[13.5,5.85,1.10],charcoal)
box('low_rubble',[-8.35,9.55,-5.38],[8.3,11.07,5.40],rocks[6])
for i,(x,z,b,y,rot,style) in enumerate([
(-6.25,2.9,2.9,13.10,12,0),(-2.7,3.0,2.68,14.25,-13,2),(1.12,3.7,2.48,12.95,9,6),
(4.32,3.00,2.56,13.95,-12,4),(6.7,1.8,2.6,12.35,12,1),(-6.9,-1.74,2.82,12.6,-7,3),
(-3.7,-1.82,2.80,13.15,16,7),(.20,-1.5,3.16,14.06,-9,1),(4.03,-1.85,2.92,13.15,8,5),
(7.20,-2.6,2.23,12.5,-10,2),(.95,1.20,2.50,12.80,-8,0)]):
    box(f'ore_{i}',[x-b/2,10.95,z-b/2],[x+b/2,y,z+b/2],rocks[style],(0,rot,0))
hinge=[3.7,10.75,1.0]
for name,a,b,r in [
('pick_handle',[-.24,0,-.22],[.24,7.1,.22],boards[0]),
('pick_head',[-1.72,6.42,-.37],[1.51,7.12,.37],iron),
('pick_point_back',[-2.10,6.15,-.29],[-1.52,6.73,.29],iron),
('pick_point',[1.48,6.30,-.25],[2.05,6.86,.25],flange)]:
    e=box(name,[x+y for x,y in zip(hinge,a)],[x+y for x,y in zip(hinge,b)],r,(-23,0,27));e['origin']=hinge
def rotate(p,o,r):
    p=[x-y for x,y in zip(p,o)]
    for i,angle in enumerate(map(math.radians,r)):
        j,k=(i+1)%3,(i+2)%3; a,b=p[j],p[k];c,s=math.cos(angle),math.sin(angle);p[j],p[k]=a*c-b*s,a*s+b*c
    return [round(x+y,4) for x,y in zip(p,o)]
textures=io.BytesIO();tex.save(textures,format='PNG');png=textures.getvalue()
m['resolution'].update(width=128,height=128);m['textures'][0].update(name='goblin_prop_ore_cart.png',width=128,height=128,uv_width=128,uv_height=128,source='data:image/png;base64,'+base64.b64encode(png).decode())
asset=here.parent/'model';asset.mkdir(exist_ok=True)
(asset/'goblin_prop_ore_cart.bbmodel').write_text(json.dumps(m,separators=(',',':')))
q=[]
for e in m['elements']:
    x0,y0,z0=e['from'];x1,y1,z1=e['to']
    faces=[[(x1,y1,z0),(x0,y1,z0),(x0,y0,z0),(x1,y0,z0)],[(x1,y1,z1),(x1,y1,z0),(x1,y0,z0),(x1,y0,z1)],[(x0,y1,z1),(x1,y1,z1),(x1,y0,z1),(x0,y0,z1)],[(x0,y1,z0),(x0,y1,z1),(x0,y0,z1),(x0,y0,z0)],[(x0,y1,z0),(x1,y1,z0),(x1,y1,z1),(x0,y1,z1)],[(x0,y0,z1),(x1,y0,z1),(x1,y0,z0),(x0,y0,z0)]]
    for f,p in zip(['north','east','south','west','up','down'],faces):
        a,b,c,d=e['faces'][f]['uv']
        for point,(u,v) in zip(p,[(a,b),(c,b),(c,d),(a,d)]):
            q.extend(rotate(point,e['origin'],e['rotation'])+[u/128,v/128])
assert len(m['elements'])==114 and len(q)==114*6*20
rig={'bones':[{'n':'ore_cart','p':-1,'o':[0,0,0],'r':[0,0,0],'q':q,'g':[]}],'anims':{}}
base=here.parent/'game-assets'/'assets'/'necrocraft'
for kind,fn,blob in [('models','goblin_prop_ore_cart.json.gz',gzip.compress(json.dumps(rig,separators=(',',':')).encode(),mtime=0)),('textures','goblin_prop_ore_cart.png',png)]:
    out=base/kind/'entity'/fn
    out.parent.mkdir(parents=True,exist_ok=True)
    out.write_bytes(blob)
print('Cart v2:', len(q)//20, 'quads exported')
