from PIL import Image,ImageDraw
import base64,gzip,io,json,uuid,math
from pathlib import Path
R=Path(__file__).resolve().parent
NS=uuid.NAMESPACE_URL
def uid(n):return str(uuid.uuid5(NS,'necrocraft/goblin_utility/'+n))
def rotate(p,o,r):
 a=[i-j for i,j in zip(p,o)]
 for i,t in enumerate(map(math.radians,r)):
  j,k=(i+1)%3,(i+2)%3; x,y=a[j],a[k];a[j]=x*math.cos(t)-y*math.sin(t);a[k]=x*math.sin(t)+y*math.cos(t)
 return [round(x+y,4) for x,y in zip(a,o)]
P=[
('wood','#785136','#926444','#533923'),('oak','#916242','#a87950','#6b4a33'),('cut','#9d7250','#ba8c65','#765132'),('wood2','#62412b','#7a5137','#483221'),
('iron','#454c43','#777c6b','#2d342d'),('iron2','#343b35','#565e51','#272d29'),('brass','#9d7b4b','#bca369','#6b563b'),('rope','#927748','#b09662','#695534'),
('gold','#c29a44','#edc362','#8e6a30'),('gold2','#a67b35','#c89e49','#775424'),('cloth','#917949','#ac9360','#645232'),('rust','#734736','#94634c','#59342a'),
('leather','#692f2c','#8c4736','#482825'),('hide','#ad9467','#c8b181','#796548'),('bone','#bcab83','#d4c59e','#8f7d5d'),('dark','#342b27','#584737','#211e1c'),
('broth','#656a3a','#81854f','#45472b'),('oil','#4d5332','#767a44','#393d27'),('ruby','#8a4941','#b25d53','#573430'),('stone','#696358','#817c65','#4a473f'),
('straw','#b19759','#d0b379','#836d41'),('fabric','#87544a','#a97058','#634039'),('bottle','#536750','#759175','#3b5040'),('embers','#a84d23','#e88b37','#785438')]
class Model:
 def __init__(self,k):
  self.k=k;self.tex=Image.new('RGBA',(128,128));self.draw=ImageDraw.Draw(self.tex);self.es=[];self.uv={}
  for i,(n,c,h,l) in enumerate(P):
   x,y=i%4*32,i//4*14
   self.uv[n]=[x,y,x+32,y+14]
   d=self.draw;d.rectangle((x,y,x+31,y+13),fill=c)
   d.line((x,y,x+31,y),fill=h);d.line((x,y+13,x+31,y+13),fill=l)
   for j in range(5):
    u=x+(3+7*j+i)%24;v=y+2+(j*5+i)%10;d.line((u,v,u+3+j%3,v),fill=h if j%3==0 else l)
   if n in ('wood','wood2','oak','cut','straw'):
    d.line((x+3,y+8,x+12,y+8),fill=h);d.line((x+13,y+6,x+24,y+6),fill=l);d.point((x+19,y+3),fill=l)
   if n in ('cloth','hide','fabric'):
    for j in range(7):d.point((x+2+j*4,y+11-j%2),fill=h if j%2==0 else l)
   if n in ('broth','oil'):
    d.line([(x+2,y+7),(x+11,y+6),(x+19,y+8),(x+28,y+4)],fill=h)
 def b(self,n,a,b,mat,rot=(0,0,0),o=None,faces=None, glow=False):
  self.es.append(dict(name=n,type='cube',**{'from':a,'to':b},origin=o or [(x+y)/2 for x,y in zip(a,b)],rotation=list(rot),uuid=uid(self.k+'/'+n),box_uv=False,autouv=0,faces={f:dict(uv=self.uv[(faces or {}).get(f,mat)],texture=0) for f in ('north','east','south','west','up','down')},light_emission=0))
  if glow:self.es[-1]['glow']=True
 def ring(self,n,y,Y,r,w,t, trim=False):
  # Eight independent octagon plates, four on the axes and four short diagonal faces.
  ap=r*.41421356
  for i in range(8):
   self.b(f'{n}_{i}',[-ap,y,r-w],[ap,Y,r],t,(0,i*45,0),[0,0,0],faces={'up':'iron' if trim else t})
 def fit(self):
  name='goblin_prop_'+self.k
  out=io.BytesIO();self.tex.save(out,format='PNG'); png=out.getvalue()
  q=[];g=[];surf=[]
  for e in self.es:
   glow=e.pop('glow',False); x,y,z=e['from'];X,Y,Z=e['to']
   corners=[[(X,Y,z),(x,Y,z),(x,y,z),(X,y,z)],[(X,Y,Z),(X,Y,z),(X,y,z),(X,y,Z)],[(x,Y,Z),(X,Y,Z),(X,y,Z),(x,y,Z)],[(x,Y,z),(x,Y,Z),(x,y,Z),(x,y,z)],[(x,Y,z),(X,Y,z),(X,Y,Z),(x,Y,Z)],[(x,y,Z),(X,y,Z),(X,y,z),(x,y,z)]]
   for j,(f,ps) in enumerate(zip(e['faces'],corners)):
    a,b,c,d=e['faces'][f]['uv']; pp=[rotate(p,e['origin'],e['rotation']) for p in ps]
    for xyz,(u,v) in zip(pp,[(a,b),(c,b),(c,d),(a,d)]):(g if glow else q).extend(xyz+[u/128,v/128])
    rgb=self.tex.getpixel(((a+c)//2,(b+d)//2))
    if j in (0,1,4):
     shade=[.73,.88,0,0,1.0,0][j]
     surf.append((pp,tuple(int(shade*t) for t in rgb[:3])+(255,)))
  m=dict(meta=dict(format_version='4.9',model_format='free',box_uv=False),name=name,resolution=dict(width=128,height=128),elements=self.es,outliner=[dict(name=self.k,origin=[0,0,0],uuid=uid(self.k),export=True,isOpen=True,children=[e['uuid'] for e in self.es])],textures=[dict(id='0',uuid=uid(self.k+'/texture'),path='',folder='',namespace='',internal=True,saved=True,visible=True,name=name+'.png',width=128,height=128,uv_width=128,uv_height=128,source='data:image/png;base64,'+base64.b64encode(png).decode())])
  rig={'bones':[{'n':self.k,'p':-1,'o':[0,0,0],'r':[0,0,0],'q':q,'g':g}],'anims':{}}
  base=R/'game-assets/assets/necrocraft'
  def write(p,blob):
   p.parent.mkdir(parents=True,exist_ok=True);p.write_bytes(blob)
  assert len(q)+len(g)==120*len(self.es)
  write(R/'model'/(name+'.bbmodel'),json.dumps(m,separators=(',',':')).encode())
  write(base/('textures/entity/'+name+'.png'),png)
  write(base/('models/entity/'+name+'.json.gz'),gzip.compress(json.dumps(rig,separators=(',',':')).encode(),mtime=0))
  out=base/('textures/items/'+name+'.png');out.parent.mkdir(parents=True,exist_ok=True)
  ico(surf).save(out)
  print(self.k,len(self.es),(len(q)+len(g))//20)
def ico(surf):
 def pr(p):
  x,y,z=p;return .87*x+.54*z,-.86*y+.26*x-.41*z
 pts=[pr(p) for ps,c in surf for p in ps]; x,X=min(p[0] for p in pts),max(p[0] for p in pts);y,Y=min(p[1] for p in pts),max(p[1] for p in pts);s=53/max(X-x,Y-y)
 im=Image.new('RGBA',(64,64));d=ImageDraw.Draw(im)
 for ps,c in sorted(surf,key=lambda t:sum(.5*x+.49*y-.80*z for x,y,z in t[0])):
  d.polygon([(32+s*(u-(x+X)/2),32+s*(v-(y+Y)/2)) for u,v in map(pr,ps)],fill=c)
 return im.resize((32,32),Image.Resampling.LANCZOS)
def skull(a,name,x,y,z,s=1):
 def b(n,l,h,t):a.b(name+n,[x+l[0]*s,y+l[1]*s,z+l[2]*s],[x+h[0]*s,y+h[1]*s,z+h[2]*s],t)
 b('cranium',[-2.3,0,-1.8],[2.3,3.2,1.8],'bone');b('brow',[-2.5,-.31,-2.0],[2.5,1.05,.3],'bone')
 for side in (-1,1):
  b('socket'+str(side),[side*1.11-.52,.18,-2.07],[side*1.11+.52,1.1,-1.95],'dark')
  b('jaw'+str(side),[side*.9-.62,-1.05,-1.77],[side*.9+.62,.20,-.59],'bone')
 for i in range(3):b('chip'+str(i),[-.83+i*.62,-1.38,-1.83],[-.39+i*.62,-1.02,-.94],'bone')
 b('nose',[-.3,-.52,-2.09],[.33,.03,-1.96],'dark')
def cauldron():
 a=Model('cauldron')
 for s in (-1,1):
  p=16*s
  a.b(f'oak upright {s}',[p-1.37,0,-1.31],[p+1.37,33.55,1.31],'wood')
  a.b(f'rock foot {s}',[p-2.1,0,-2.04],[p+2.1,1.4,2.04],'stone')
  for t in (-1,1):
   a.b(f'fork {s} {t}',[p-.66,31.4,-.70],[p+.66,38.4,.70],'oak',(0,0,t*26),[p,31.4,0],faces={'up':'cut'})
  a.b(f'post iron strap {s}',[p-1.5,30.82,-1.52],[p+1.5,32.02,1.52],'iron')
 for i in range(3):
  a.b(f'beam course {i}',[-18.6,33.05+i*.43,-1.04],[18.8,33.47+i*.43,1.04],['wood2','oak','wood'][i])
 for s in (-1,1):
  for j in range(6):
   dx=s*(5.4-.24*j)
   a.b(f'chain {s} {j}',[dx-.32,25.1+1.40*j,-.34],[dx+.32,26.77+1.40*j,.34],['iron','iron2'][j%2],(0,(j%2)*45,s*12))
  a.b(f'rim handle {s}',[s*6-.59,23.0,-.91],[s*6+.59,26.06,.91],'iron2')
 a.b('bottom',[-4.1,13.15,-4.1],[4.1,15.05,4.1],'iron2')
 a.ring('lower belly',14.6,17.30,5.18,2.0,'iron2')
 a.ring('cast belly',17.0,23.87,6.43,1.67,'iron')
 a.ring('pounded rim',23.5,25.23,7.27,1.59,'iron2',True)
 a.b('opaque stew base',[-4.74,23.60,-4.74],[4.74,24.06,4.74],'broth')
 a.b('cross fitted stew surface',[-2.31,23.63,-5.39],[2.31,24.07,5.39],'oil',(0,90,0))
 for x,z in [(-2.8,-1.8),(.9,2.25),(3.0,-2.3)]:
  a.b(f'floating herb {x}',[x-.45,24.03,z-.36],[x+.45,24.24,z+.36],'oil',(0,21,0))
 a.b('ladle shaft',[1.4,22.73,-3.04],[2.26,30.28,-2.15],'wood',(11,0,-26),[1.8,23.9,-2.58])
 a.b('ladle handle cap',[1.19,28.82,-3.28],[2.44,30.26,-1.94],'cut',(11,0,-26),[1.8,23.9,-2.58])
 a.fit()
def loot():
 a=Model('loot')
 a.b('old leather under pile',[-10,0,-6.3],[11,.30,8],'leather')
 for i,(y,x,z) in enumerate([(.26,8.5,5.6),(1.57,6.90,4.51),(3.17,5.1,3.40),(4.77,3.35,2.41)]):
  a.b(f'mixed coin bed {i}',[-x,y,-z],[x,y+1.64,z],['gold2','gold','gold2','gold'][i],(0,[6,-10,7,-8][i],0))
 for i,(x,y,z) in enumerate([(-8.6,.3,-4.9),(-5,.31,6.6),(4,.3,5),(-6.5,1.72,2.7),(4,3.24,-1.6),(-2.7,4.7,1.1),(0,6.4,-1.45),(2.1,6.40,1.2)]):
  a.b(f'fat stamped coin {i}',[x-1,y,z-.84],[x+1,y+.45,z+.84],('gold','gold2')[i%2],(0,(i-3)*13,0))
 for i,(y,Y,d) in enumerate([(0,2,3.1),(1.7,7.1,3.7),(6.9,9.75,3.24),(9.7,11.1,2.4),(10.85,12.86,1.18)]):
  a.b(f'creased bank sack {i}',[6.9-d,y,3.6-d],[6.9+d,Y,3.6+d],'cloth',(0,-18,0),[6.9,1,3.6])
 a.b('tightened rope collar',[5.54,10.50,2.16],[8.25,11.10,5.05],'rope',(0,-18,0),[6.9,1,3.6])
 a.b('bow cord',[7.75,10.28,1.79],[8.78,10.96,2.62],'rope',(0,-18,-23),[7.97,10.75,2.43])
 o=[-6.4,3,-.6]
 for n,l,h,t in [('edge',[-7.06,3,-1.02],[-5.74,15.6,-.18],'iron'),('spine',[-6.68,5,-1.20],[-6.1,15.4,-.99],'iron2'),('hilt',[-8.54,14.92,-1.48],[-4.25,16.03,.25],'brass'),('grip',[-6.95,15.9,-1.03],[-5.91,19.18,-.11],'leather'),('pommel',[-7.16,19.06,-1.17],[-5.7,20.29,.05],'brass')]:
  a.b('discarded sword '+n,l,h,t,(0,0,22),o)
 a.b('cup foot',[-1.46,6.39,-2.3],[1.26,6.97,.71],'brass')
 a.b('cup stem',[-.45,6.9,-1.35],[.29,8.82,-.24],'brass')
 a.b('dented cup',[-1.55,8.7,-2.2],[1.58,11.12,.89],'gold2')
 a.b('cup lip',[-1.83,10.66,-2.49],[1.81,11.36,1.11],'brass')
 a.b('cup dark interior',[-1.27,11.34,-1.93],[1.23,11.38,.57],'dark')
 a.b('loose garnet',[3.72,5.82,-4.13],[5.59,7.35,-2.31],'ruby',(12,25,12))
 skull(a,'small skull',7.8,1.35,-4.5,.65)
 a.fit()
def drum():
 a=Model('drum')
 for x in (-5.9,5.9):
  for z in (-5.9,5.9):
   a.b(f'oak foot {x} {z}',[x-.90,0,z-.94],[x+.91,4.05,z+.90],'wood2')
 a.ring('drum shell',3.4,14.85,7.42,1.53,'leather')
 a.ring('lower weathered hoop',3.08,4.91,7.97,1.22,'iron2',True)
 a.ring('upper weathered hoop',13.69,15.28,7.97,1.24,'iron2',True)
 # Overlapping strips of stretched leather inside the eight-sided rim.
 a.b('asshide center',[-3.07,15.15,-7.29],[3.07,15.79,7.30],'hide')
 a.b('asshide broad',[-7.24,15.15,-3.05],[7.25,15.80,3.08],'hide')
 a.b('asshide diagonal',[-5.23,15.14,-5.2],[5.24,15.76,5.18],'hide')
 for i in range(8):
  for j in (-1,1):
   # Rotate around drum center after building the diagonal braid explicitly in local Z.
   for n in range(6):
    y=4.8+n*1.36
    x=j*(1.22+.17*n)
    a.b(f'binding {i} {j} {n}',[x-.27,y,7.58],[x+.46,y+1.43,7.99],'rope',(0,i*45,0),[0,0,0])
  for y in (4.16,14.4):a.b(f'casting rivet {i} {y}',[-.36,y,7.93],[.36,y+.55,8.19],'brass',(0,i*45,0),[0,0,0])
 for i,s in enumerate((-1,1)):
  x=s*2.14;o=[x,16.12,0]
  a.b(f'beater ash {s}',[x-.38,15.72,-5.93],[x+.39,16.44,5.7],'wood',(0,s*24,0),o)
  a.b(f'beater tone head {s}',[x-1.05,15.75,-6.74],[x+1.07,17.38,-4.79],'bone',(0,s*24,0),o)
 skull(a,'war drum mask',0,5.36,-8.0,.84)
 a.fit()
def scarecrow():
 a=Model('scarecrow')
 a.b('weathered oak spine',[-1.17,0,-1.16],[1.21,31.5,1.15],'wood2',faces={'up':'cut'})
 a.b('crooked arms',[-13,22.68,-1.1],[13,24.77,1.06],'wood',(0,0,-4))
 a.b('sackcloth body',[-4.81,12.9,-2.4],[4.88,24.71,2.4],'cloth')
 a.b('chest linen square',[-4,16.75,-2.57],[-.5,21.49,-2.37],'hide')
 a.b('patched crimson coat',[.36,17.42,-2.62],[3.85,23.13,-2.35],'fabric',(0,0,-6))
 a.b('rope belt',[-5.02,14.99,-2.74],[5.11,16.35,2.74],'rope')
 a.b('loose fray belt end',[.97,11.14,-2.64],[1.69,15.53,-2.22],'rope',(0,0,21))
 for i,(x,y) in enumerate([(-3.9,8.43),(-1.36,5.92),(1.68,8.61)]):
  a.b(f'torn leather tail {i}',[x,y,-2.45],[x+1.81,13.58,-1.97],['fabric','leather','cloth'][i],(0,0,(-11+i*10)))
 for s in (-1,1):
  x=s*8.5
  a.b(f'remnant sleeve {s}',[x-2.98,20.84,-1.78],[x+2.98,25.92,1.78],'cloth',(0,0,s*6))
  a.b(f'sleeve leather hem {s}',[x-2.4,20.3,-1.80],[x+2.4,21.3,1.79],'fabric',(0,0,s*6))
  for j in (-1,0,1):
   xx=s*12.13+j*.6
   a.b(f'straw fingers {s} {j}',[xx-.23,18.24+j*.48,-.36],[xx+.23,23.10,.36],'straw',(0,0,s*(13+j*8)))
  a.b(f'dangling trophy bone {s}',[s*11.34-.49,14.75,-.68],[s*11.34+.49,21.82,.31],'bone',(0,0,-s*10))
 skull(a,'trophy skull',0,28.40,0,1.68)
 a.b('tattered hood back',[-4.58,28.39,2.06],[4.67,36.80,4.19],'leather',(0,-6,0))
 a.b('hood roof',[-4.69,34.0,-3.97],[4.65,36.95,4.31],'fabric',(0,-6,0))
 a.b('folded hood tip',[-2.65,36.20,-1.27],[2.62,41.37,2.86],'leather',(-22,0,-10))
 a.b('hood flap',[-4.58,30.01,-3.27],[-3.25,35.64,3.08],'leather',(0,0,-8))
 a.b('hood flap other',[3.39,30.02,-3.02],[4.60,35.76,3.17],'leather',(0,0,8))
 a.b('hood stitch pale',[-3.6,35.01,-4.10],[-2.53,35.23,-3.92],'rope',(0,0,-6))
 a.fit()
if __name__=='__main__':
 for f in (cauldron,loot,drum,scarecrow):f()
