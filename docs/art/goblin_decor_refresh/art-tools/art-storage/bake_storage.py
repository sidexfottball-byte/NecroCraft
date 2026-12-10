"""Bake three NecroCraft goblin props. Python 3 + Pillow, no Java changes."""
from PIL import Image, ImageDraw
from pathlib import Path
import base64, copy, gzip, io, json, math, random, uuid
root=Path(__file__).resolve().parent
N=128
def uid(s):return str(uuid.uuid5(uuid.NAMESPACE_URL,'necrocraft/goblin_storage/v1/'+s))
class Art:
 def __init__(self,part):
  self.part=part
  self.model=json.loads((root/'source'/f'original_{part}.bbmodel').read_text())
  self.template=self.model['elements'][0]
  self.model['elements']=[]; self.model['outliner'][0]['children']=[]
  self.tex=Image.new('RGBA',(N,N));self.d=ImageDraw.Draw(self.tex)
  self.tiles={}
  self.setup()
 def tile(self,name,x,y,w,h,col):
  self.d.rectangle((x,y,x+w-1,y+h-1),fill=col)
  self.tiles[name]=[x,y,x+w,y+h]
  return x,y
 def setup(self):
  d=self.d
  for i,(name,c,hi,lo,knot) in enumerate([
    ('oak','#805538','#a6764f','#543823','#70492f'),('oakdark','#62432d','#805b3c','#442f23','#573929'),
    ('oaklight','#956540','#b78a5e','#623f2c','#855838'),('plankcut','#825b3c','#b18355','#64432f','#684930')]):
   x,y=self.tile(name,0,i*8,32,8,c)
   d.line((x,y,x+31,y),fill=hi);d.line((x,y+7,x+31,y+7),fill=lo)
   for u,v,l,k in [(2,2,9,hi),(3,4,6,knot),(13,3,8,lo),(24,5,6,knot),(18,6,10,hi)]:
    d.line((x+u,y+v,x+u+l,y+v),fill=k)
   d.point((x+12,y+5),fill=lo);d.point((x+22,y+2),fill=knot)
  for i,(name,body,hi,shade) in enumerate([
    ('iron','#41463e','#6d7060','#292c27'),('ironlight','#596052','#848677','#3a3e35'),
    ('rust','#765138','#9a7352','#48372b'),('pin','#827e62','#a19b78','#575544'),
    ('linen','#9d895a','#b7a478','#665a3a'),('rope','#8e774b','#b7a16a','#544633'),
    ('leather','#744b30','#996443','#482d21'),('coal','#38382e','#585846','#22241f'),
    ('stone','#646155','#817d67','#46463e'),('jade','#4f7050','#7d9864','#334a38'),
    ('clay','#8a5037','#a96a4c','#684131'),('bone','#baa47a','#d4c29a','#73624a')]):
   x,y=self.tile(name,32+(i%4)*8,8*(i//4),8,8,body)
   d.line((x,y,x+7,y),fill=hi);d.line((x,y+7,x+7,y+7),fill=shade)
   d.point((x+1,y+3),fill=hi);d.point((x+5,y+5),fill=shade)
  for i,(name,c,hi,mid,lo) in enumerate([
     ('goldA','#bc8c33','#efcc64','#dba846','#855b26'),
     ('goldB','#a7772f','#d4ad53','#bf8c39','#745224'),
     ('goldC','#cc9d47','#ffe082','#ebba59','#99712b'),
     ('goldD','#90662d','#bf9645','#a47a35','#674725')]):
   x,y=self.tile(name,0,i*8+36,12,8,c)
   d.line((x+1,y,x+10,y),fill=hi)
   d.line((x+1,y+1,x+2,y+1),fill=mid)
   d.line((x+2,y+6,x+8,y+6),fill=lo)
   d.line((x+3,y+2,x+6,y+2),fill=mid)
   d.line((x+6,y+3,x+6,y+4),fill=hi)
   d.line((x+4,y+4,x+5,y+4),fill=hi)
  x,y=self.tile('parchment',28,31,24,12,'#aa8d58')
  d.line((x+1,y,x+20,y),fill='#dabd7f')
  d.line((x,y+10,x+23,y+10),fill='#7f633d')
  d.line((x+3,y+4,x+8,y+4),fill='#c4a36a')
  d.line((x+15,y+7,x+20,y+7),fill='#967446')
  # Hand-pixeled topographic chart: shaded terrain, river, ridge marks,
  # a dashed footpath and a red destination with a cream compass rose.
  x,y=self.tile('map',64,0,60,40,'#c9aa70')
  d.rectangle((x+2,y+2,x+57,y+37),fill='#d5ba80')
  d.rectangle((x+3,y+3,x+56,y+36),outline='#a6824c')
  for coords,c in [
   ([(x+4,4),(x+28,4),(x+25,8),(x+21,8),(x+18,12),(x+12,14),(x+5,16)],'#acaa67'),
   ([(x+42,9),(x+56,8),(x+56,30),(x+47,31),(x+47,25),(x+40,22),(x+43,17)],'#a2a06a'),
   ([(x+10,36),(x+11,27),(x+16,24),(x+22,26),(x+24,36)],'#c3a26b')]:
   d.polygon(coords,fill=c)
  river=[(x+32,4),(x+33,8),(x+30,11),(x+31,15),(x+27,19),(x+24,20),(x+25,24),(x+20,28),(x+21,31),(x+18,36)]
  d.line(river,fill='#506e70',width=3);d.line([(a-1,b) for a,b in river],fill='#809393',width=1)
  for xx,yy in [(11,10),(16,8),(21,6),(43,12),(49,15),(51,10),(48,21),(37,32),(33,31)]:
   d.line((x+xx-2,yy+3,x+xx,yy,x+xx+3,yy+3),fill='#6a654c')
   d.point((x+xx,yy),fill='#d8c69a')
  for xx,yy in [(9,30),(13,28),(17,27),(20,25),(24,24),(28,22),(31,22),(34,20),(37,17),(41,16)]:
   d.line((x+xx,yy,x+xx+1,yy),fill='#885b3b')
  d.rectangle((x+23,22,x+27,23),fill='#59472d')
  for a,b in [(3,4),(4,3),(4,5),(5,4),(4,4)]:
   d.point((x+40+a,11+b),fill='#a44434')
  d.line((x+48,32,x+54,32),fill='#856846');d.line((x+51,29,x+51,35),fill='#856846')
  d.point((x+51,29),fill='#ae543b')
 def box(self,n,a,b,t,rot=(0,0,0),uv=None):
  e=copy.deepcopy(self.template)
  e.update(name=n,uuid=uid(f'{self.part}/{n}'),origin=[(x+y)/2 for x,y in zip(a,b)],rotation=list(rot),**{'from':a,'to':b})
  for f,q in e['faces'].items():q['uv']=self.tiles[(uv or {}).get(f,t)]
  self.model['elements'].append(e);self.model['outliner'][0]['children'].append(e['uuid'])
 def xpanel(self,name,x0,x1,y0,y1,z0,z1,mat):
  self.box(name,[x0,y0,z0],[x1,y1,z1],mat)
 def board(self,n,a,b,t='oak',rot=(0,0,0)):
  self.box(n,a,b,t,rot,{'east':'plankcut','west':'plankcut'})
 def pin(self,name,x,y,z,zsign,sz=.24):
  a,b=sorted((z,z+.10*zsign))
  self.box(name,[x-sz,y-sz,a],[x+sz,y+sz,b],'pin')
 def finish(self):
  part=self.part;n='goblin_prop_'+part
  p=io.BytesIO(); self.tex.save(p,format='PNG'); png=p.getvalue()
  self.model['resolution'].update(width=N,height=N)
  self.model['textures'][0].update(name=n+'.png',width=N,height=N,uv_width=N,uv_height=N,source='data:image/png;base64,'+base64.b64encode(png).decode())
  out=root/'model';out.mkdir(exist_ok=True)
  (out/(n+'.bbmodel')).write_text(json.dumps(self.model,separators=(',',':')))
  q=[];surfaces=[]
  for e in self.model['elements']:
   x0,y0,z0=e['from'];x1,y1,z1=e['to']
   faces=[[(x1,y1,z0),(x0,y1,z0),(x0,y0,z0),(x1,y0,z0)],[(x1,y1,z1),(x1,y1,z0),(x1,y0,z0),(x1,y0,z1)],[(x0,y1,z1),(x1,y1,z1),(x1,y0,z1),(x0,y0,z1)],[(x0,y1,z0),(x0,y1,z1),(x0,y0,z1),(x0,y0,z0)],[(x0,y1,z0),(x1,y1,z0),(x1,y1,z1),(x0,y1,z1)],[(x0,y0,z1),(x1,y0,z1),(x1,y0,z0),(x0,y0,z0)]]
   for idx,(f,corners) in enumerate(zip(('north','east','south','west','up','down'),faces)):
    a,b,c,d=e['faces'][f]['uv']
    points=[rotate(p,e['origin'],e['rotation']) for p in corners]
    for xyz,(u,v) in zip(points,[(a,b),(c,b),(c,d),(a,d)]):
     q.extend(xyz+[u/N,v/N])
    if idx in (0,1,4):
     color=self.tex.getpixel(((a+c)//2,(b+d)//2))
     brightness={0:.73,1:.87,4:1.02}[idx]
     surfaces.append((points,tuple(round(min(255,c*brightness)) for c in color[:3])+(255,)))
  assert len(q)==120*len(self.model['elements'])
  rig={'bones':[{'n':part,'p':-1,'o':[0,0,0],'r':[0,0,0],'q':q,'g':[]}],'anims':{}}
  dst=root/'game-assets/assets/necrocraft'
  for path,blob in [(f'textures/entity/{n}.png',png),(f'models/entity/{n}.json.gz',gzip.compress(json.dumps(rig,separators=(',',':')).encode(),mtime=0))]:
   out=dst/path;out.parent.mkdir(parents=True,exist_ok=True);out.write_bytes(blob)
  out=dst/f'textures/items/{n}.png';out.parent.mkdir(parents=True,exist_ok=True)
  icon(surfaces).save(out)
  print(part,len(self.model['elements']),'cuboids',len(q)//20,'faces')

def rotate(p,o,r):
 p=[x-y for x,y in zip(p,o)]
 for i,angle in enumerate(map(math.radians,r)):
  j,k=(i+1)%3,(i+2)%3
  a,b=p[j],p[k];c,s=math.cos(angle),math.sin(angle)
  p[j],p[k]=a*c-b*s,a*s+b*c
 return [round(x+y,4) for x,y in zip(p,o)]

def icon(surfaces):
 # Orthographic icon from actual faces (front/right/top), lit from the upper left.
 def project(p):
  x,y,z=p;return x*.88+z*.54,-y*.86+x*.26-z*.41
 pts=[project(p) for corners,col in surfaces for p in corners]
 minx,maxx=min(x for x,y in pts),max(x for x,y in pts)
 miny,maxy=min(y for x,y in pts),max(y for x,y in pts)
 s=52/max(maxx-minx,maxy-miny)
 dx,dy=32-(minx+maxx)*s/2,32-(miny+maxy)*s/2
 img=Image.new('RGBA',(64,64));dr=ImageDraw.Draw(img)
 for corners,col in sorted(surfaces,key=lambda f:sum(x*.5+y*.49-z*.80 for x,y,z in f[0])):
  dr.polygon([(x*s+dx,y*s+dy) for x,y in map(project,corners)],fill=col)
 return img.resize((32,32),Image.Resampling.LANCZOS)

def gold():
 a=Art('gold_pile')
 a.box('dusty cloth under hoard',[-10,0,-8.5],[10.2,.24,8.2],'leather')
 a.box('dark cloth hem',[-9.9,.20,-8.5],[-9.45,.4,8.1],'linen')
 a.box('folds',[-6.5,.23,6.9],[5.3,.46,7.5],'leather',(0,10,0))
 # Uneven ore/coin heap, a dark foundation with sandwiched courses.
 for i,(cx,cy,cz,w,d,h,ry,g) in enumerate([
    (-1,.23,0,15,12,1.3,2,'goldD'),(-1,1.45,-.4,14,11,1.25,-9,'goldB'),
    (-.4,2.61,-.35,12.8,10.3,1.05,5,'goldA'),(-1.1,3.6,-1.1,11.6,9,1.2,-8,'goldB'),
    (-1.5,4.75,-1.2,9.1,7.4,.97,6,'goldA'),(-1.8,5.62,-1.8,7.9,6.2,1.0,-12,'goldC'),
    (-2.2,6.55,-2.0,6.5,5,.83,10,'goldA'),(-2.4,7.32,-2.1,4.8,4.1,.78,-7,'goldB'),
    (-2.4,8.05,-2.2,3.7,3.1,.59,11,'goldC')]):
   a.box(f'irregular base course {i}',[cx-w/2,cy,cz-d/2],[cx+w/2,cy+h,cz+d/2],g,(0,ry,0))
 # Chunky stamped discs, each with a bevelled stepped silhouette and a legible rim.
 r=random.Random(724)
 def coin(i,x,y,z,w,ang,mat):
  d=w*.50
  a.box(f'coin {i}',[x-w*.5,y,z-d*.45],[x+w*.5,y+.29,z+d*.45],mat,(0,ang,0))
  a.box(f'coin rim {i}',[x-w*.41,y+.25,z-d*.53],[x+w*.41,y+.36,z+d*.53],mat,(0,ang,0))
 for i,(x,y,z,w) in enumerate([
   (-6.9,.25,-5.8,2.8),(-8,.24,4.9,3),(-5,.29,7.7,3.2),(-1.7,.36,7.3,2.2),
   (3.2,.24,6.5,3.1),(5.7,.24,5,2.2),(8.4,.23,3.2,2.8),(6.9,.25,-5.2,2.7),
   (6.4,1.38,3.8,2.5),(-6.6,2.61,1.8,2.8),(-5.0,4.74,.7,2.3),
   (3.1,3.69,1.1,3.1),(.2,5.78,.35,3.1),(-1.5,5.69,2.6,2.6),
   (-3.8,6.6,-2.4,2.9),(-1.2,7.42,-1.9,2.6),(-2.45,8.65,-2.0,3.0),
   (1.18,4.81,-3.1,2.3),(-4.0,3.6,3.0,2.5),(-1.1,2.56,4.6,2.8),
   (3.2,1.4,4.85,1.9),(6.85,1.42,-1.5,1.95),(-6.2,1.4,-4.9,2.3),
   (-5.05,5.64,-3.5,2.9),(-1.2,5.65,-5,2.6)]):
  coin(i,x,y,z,w,r.randint(-28,30),['goldA','goldB','goldC','goldC'][i%4])
 # Crooked open crate on one side, two lip chips and loose bullion.
 a.board('crate floor',[4.3,0,3],[10.6,.6,8.5],'oakdark')
 for i,(l,u) in enumerate([(.6,1.8),(1.78,3.0)]):
  a.board(f'crate rear {i}',[4.3,l,8],[10.7,u,8.52])
  a.board(f'crate right {i}',[10.2,l,3],[10.68,u,8])
  if i==0:a.board('crate shattered front',[5.5,l,3],[10.2,u,3.5],'oakdark')
 a.board('crate cracked splinter',[5,.56,3.1],[5.6,2.7,3.58],'oaklight',(0,0,25))
 a.box('crate metal strip',[9.7,.2,8.48],[10.2,3.1,8.66],'iron')
 a.box('crate bar one',[5.3,.57,5.1],[9.6,1.40,6.53],'goldB',(0,10,0))
 a.box('crate bar two',[6.8,1.19,5.7],[9.9,1.92,6.78],'goldC',(0,-24,0))
 # Small burlap coin pouch and cord, rather than free-standing blocks of gold.
 a.box('pouch coarse base',[-10.6,0,1.6],[-6.65,3.35,5.58],'linen')
 a.box('pouch gathered cloth',[-10.3,3.15,1.96],[-6.97,3.80,5.25],'linen')
 a.box('pouch neck',[-9.75,3.78,2.43],[-7.52,4.35,4.63],'linen')
 a.box('pouch cord',[-9.91,4.05,2.28],[-7.36,4.29,4.81],'rope')
 a.box('pouch knot',[-8.99,4.09,2.15],[-8.30,4.49,2.43],'rope')
 a.box('pouch folded lip',[-9.8,4.36,2.41],[-7.48,4.69,4.65],'linen')
 # A battered crown still catches the eye at the top of the hoard.
 # It is deliberately offset, has an open centre and one broken prong.
 for i,(l,u,v,w) in enumerate([(-4.35,-.70,-3.72,-3.22),(-4.35,-.70,-.68,-.18),(-4.35,-3.87,-3.2,-.68),(-1.18,-.70,-3.2,-.68)]):
  a.box(f'battered crown band {i}',[l,8.57,v],[u,9.76,w],'goldB',(0,0,0))
  a.box(f'crown edge {i}',[l,9.62,v],[u,9.86,w],'goldC')
 for i,(x,z,h) in enumerate([(-4.06,-3.49,10.58),(-2.59,-3.49,11.28),(-1.03,-3.49,10.87),(-3.93,-.41,11.12),(-2.36,-.41,10.42),(-.99,-.41,11.04)]):
  a.box(f'broken crown prong {i}',[x-.24,9.74,z-.24],[x+.24,h,z+.24],'goldA',(0,0,(-7+i*3)))
  a.box(f'crown point {i}',[x-.13,h-.11,z-.12],[x+.14,h+.15,z+.12],'goldC')
 a.box('green cabochon',[-2.93,8.88,-.18],[-2.29,9.44,-.07],'jade')
 a.finish()

def stash():
 a=Art('stash')
 for x in (-6.9,6.9):
  for z in (-3.7,3.7):
   a.box(f'foot {x} {z}',[x-1.1,0,z-1.1],[x+1.1,.87,z+1.1],'iron')
 a.board('base rail',[-8,.73,-4.84],[8,1.4,4.84],'oakdark')
 for i,(lo,hi) in enumerate([(1.45,2.72),(2.78,4.08),(4.13,5.50),(5.55,6.44)]):
  a.board(f'body course {i}',[-7.84,lo,-4.74],[7.84,hi,4.74],['oakdark','oak','oaklight','oak'][i])
 a.board('base trim',[-8.22,1.23,-5.07],[8.22,1.68,5.07],'oaklight')
 a.board('seam key shadow',[-8.12,6.28,-4.92],[8.12,6.63,4.92],'oakdark')
 for i,(lo,hi,d) in enumerate([(6.61,7.87,5.01),(7.87,8.99,4.43),(8.99,9.68,3.28),(9.68,10.20,1.87)]):
  a.board(f'lid plank {i}',[-8.12,lo,-d],[8.12,hi,d],['oak','oaklight','oak','oaklight'][i])
 for x in (-5.95,5.95):
  for s in (-1,1):
   z0,z1=sorted((4.67*s,5*s))
   a.box(f'forged lower strap {x} {s}',[x-.54,1.56,z0],[x+.54,6.39,z1],'iron')
   a.pin(f'lower head {x} {s}',x,2.6,5*s,s,.24)
   a.pin(f'upper head {x} {s}',x,5.3,5*s,s,.24)
  for k,(lo,hi,d) in enumerate([(6.62,7.9,5.13),(7.9,9.02,4.56),(9.02,9.7,3.41),(9.7,10.33,2.0)]):
   a.box(f'lid iron {x} {k}',[x-.56,lo,-d],[x+.56,hi,d],'ironlight')
  a.box(f'forged base bracket {x}',[x-.91,1.04,-5.19],[x+.91,1.79,-4.71],'iron')
  a.box(f'hinge bracket {x}',[x-1.0,5.72,4.76],[x+1.0,7.32,5.28],'iron')
  a.box(f'hinge barrel {x}',[x-1.01,6.29,5.20],[x+1.01,6.88,5.58],'rust')
 a.box('latch plate',[-1.16,4.92,-5.38],[1.16,7.56,-4.74],'iron')
 a.box('latch upper lip',[-.95,6.99,-5.57],[.95,7.48,-5.32],'ironlight')
 a.box('lock brass face',[-.70,5.03,-5.53],[.70,6.63,-5.36],'pin')
 a.box('lock keyhole head',[-.25,5.68,-5.59],[.25,6.11,-5.52],'coal')
 a.box('lock keyhole foot',[-.14,5.37,-5.6],[.14,5.78,-5.52],'coal')
 for s in (-1,1):
  a.box(f'dark handle base {s}',sorted_box_x(s,8.02,8.43)[0:1]+[3.4,-2.12],sorted_box_x(s,8.02,8.43)[1:2]+[4.45,2.12],'iron')
  a.box(f'handle grip {s}',sorted_box_x(s,8.46,8.94)[0:1]+[3.22,-1.55],sorted_box_x(s,8.46,8.94)[1:2]+[3.61,1.55],'ironlight')
  for z in (-1.45,1.45):
   a.box(f'handle link {s} {z}',sorted_box_x(s,8.17,8.92)[0:1]+[3.29,z-.18],sorted_box_x(s,8.17,8.92)[1:2]+[4.21,z+.18],'iron')
 # A frayed cloth tucked under the lid, and two exposed stitch lines.
 a.box('worn tab cloth',[-3.25,5.04,-5.045],[-1.71,6.62,-4.78],'linen')
 a.box('cut cloth tail',[-3.19,4.82,-5.05],[-2.58,5.08,-4.8],'leather')
 a.finish()

def sorted_box_x(s,a,b):return sorted((s*a,s*b))

def map_table():
 a=Art('map_table')
 for x in (-7.45,7.45):
  for z in (-3.94,3.94):
   a.box(f'trestle leg {x} {z}',[x-.74,.61,z-.76],[x+.74,12.85,z+.76],'oakdark')
   a.box(f'shoe {x} {z}',[x-.94,0,z-.91],[x+.94,1.08,z+.91],'iron')
   a.box(f'tenon {x} {z}',[x-.88,3.27,z-.91],[x+.88,4.18,z+.91],'oaklight')
   a.box(f'leg board peg {x} {z}',[x-.19,3.38,z-.98],[x+.19,3.76,z+.98],'pin')
 for x in (-7.45,7.45):
  a.board(f'lower cross support {x}',[x-.43,3.43,-4.27],[x+.43,4.03,4.27],'oak')
 a.board('long spine',[-7.60,3.35,-.59],[7.60,4.05,.59],'oakdark')
 for z in (-4.78,4.78):
  a.board(f'table rail {z}',[-8.55,10.84,z-.4],[8.55,12.89,z+.40],'oakdark')
 a.board('split table slab',[-9.27,12.8,-5.62],[9.31,14.05,5.56],'oak')
 a.board('near front edge',[-9.39,12.88,-5.79],[9.40,13.68,-5.40],'oaklight')
 a.board('worn far edge',[-9.4,12.87,5.33],[9.38,13.66,5.74],'oakdark')
 for x in (-8.02,7.99):
  for z in (-4.83,4.77):
   a.box(f'forged corner cap {x} {z}',[x-.71,13.03,z-.79],[x+.71,14.31,z+.79],'iron')
   a.box(f'head cap {x} {z}',[x-.24,14.31,z-.24],[x+.24,14.42,z+.24],'pin')
 a.box('folded chart underlayer',[-6.15,14.065,-4.12],[4.73,14.23,3.77],'parchment',(0,8,0))
 a.box('handmarked terrain map',[-5.46,14.23,-3.94],[5.67,14.36,3.19],'parchment',(0,-6,0),{'up':'map'})
 for x,z in [(-5.70,-3.55),(5.61,2.87)]:
  a.box(f'rough stone paperweight {x}',[x-.68,14.24,z-.63],[x+.68,15.16,z+.63],'stone',(0,21,0))
  a.box(f'stone chip {x}',[x-.47,15.12,z-.42],[x+.39,15.34,z+.39],'stone',(0,-12,0))
 # Rolled spare charts, compass, inkwell and an angled Raven quill.
 for i,(x,z,y,tilt) in enumerate([(-6.32,3.68,14.10,7),(-5.86,3.64,14.79,-10)]):
  a.box(f'rolled chart {i}',[x-2.04,y,z-.42],[x+2.04,y+.77,z+.42],'parchment',(0,tilt,0))
  a.box(f'twine binding {i}',[x-.16,y-.015,z-.47],[x+.16,y+.80,z+.47],'rope',(0,tilt,0))
  a.box(f'paper roll core {i}',[x+1.94,y+.21,z-.18],[x+2.09,y+.53,z+.18],'leather',(0,tilt,0))
 a.box('compass copper housing',[5.77,14.05,-2.10],[7.87,14.51,-.44],'rust')
 a.box('compass rim',[5.91,14.47,-2.11],[7.73,14.68,-.43],'pin')
 a.box('compass pale dial',[6.09,14.66,-1.91],[7.55,14.76,-.61],'bone')
 a.box('magnet needle',[6.19,14.75,-1.36],[7.50,14.81,-1.19],'iron',(0,31,0))
 a.box('magnet red tip',[6.92,14.79,-1.19],[7.29,14.86,-.98],'clay',(0,31,0))
 a.box('inky bottle',[6.55,14.02,2.33],[8.23,15.59,3.89],'jade')
 a.box('bottle collar',[6.88,15.52,2.66],[7.89,16.01,3.59],'iron')
 a.box('dark open mouth',[7.12,15.97,2.87],[7.67,16.04,3.43],'coal')
 a.box('quill stalk',[6.90,15.78,3.04],[7.1,19.94,3.25],'bone',(5,0,-17))
 a.box('inked feather',[7.35,17.58,3.01],[7.94,20.03,3.34],'coal',(5,0,-25))
 a.box('quill sheen',[7.45,18.46,2.96],[7.62,19.83,3.01],'ironlight',(5,0,-25))
 a.finish()

for f in (gold,stash,map_table):f()
