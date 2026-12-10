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
def drum():
 a=Model('drum')
 def tile(n,col,row,base):
  x,y=col*32,84+row*14
  a.uv[n]=[x,y,x+32,y+14]
  a.draw.rectangle((x,y,x+31,y+13),fill=base)
  return x,y
 d=a.draw
 for idx,(nm,base) in enumerate((('drumskin','#d9be86'),('drumskin edge','#ccb078'),('skin side','#9b774f'))):
  x,y=tile(nm,idx,0,base)
  if idx<2:
   d.rectangle((x+1,y+1,x+30,y+12),fill=('#ddc38e','#d2b780')[idx])
   for u,v,w in [(4,4,4),(12,9,3),(18,4,5),(21,8,2),(27,11,3),(6,11,2)]:
    d.line((x+u,y+v,x+u+w,y+v),fill=('#c6a674','#bb9b67')[idx])
   for u,v,w in [(1,6,3),(9,2,4),(22,6,3),(26,3,3)]:
    d.line((x+u,y+v,x+u+w,y+v),fill=('#e8cd99','#ddc08c')[idx])
  else:
   d.line((x,y,x+31,y),fill='#d3b581',width=2)
   d.line((x,y+12,x+31,y+12),fill='#674f38',width=2)
 x,y=tile('weathered hoop',3,0,'#555b54')
 d.line((x,y+1,x+31,y+1),fill='#84897a',width=2)
 d.line((x,y+12,x+31,y+12),fill='#333932',width=2)
 for u,v,w in [(2,5,4),(12,4,2),(19,7,3),(27,5,3)]:
  d.line((x+u,y+v,x+u+w,y+v),fill='#777e70')
 for idx,(nm,base,hi,lo) in enumerate((
   ('tight braid','#ac915c','#d4b77a','#735b38'),
   ('braid shadow','#8c754b','#bfa068','#5c492f'),
   ('old red shell','#733e36','#905148','#532d28'),
   ('old red shell dark','#6c3832','#874b42','#4d2925'))):
  x,y=tile(nm,idx,1,base)
  if idx<2:
   d.line((x+1,y,x+1,y+13),fill=hi,width=3)
   d.line((x+30,y,x+30,y+13),fill=lo,width=3)
   for v in (1,5,9):
    d.line((x+3,y+v,x+25,y+v+2),fill=hi)
    d.line((x+4,y+v+1,x+24,y+v+3),fill=lo)
  else:
   d.line((x,y+1,x+31,y+1),fill=hi,width=2)
   d.line((x,y+12,x+31,y+12),fill=lo,width=2)
   for u,v,w in [(3,4,6),(15,8,4),(24,5,5),(8,10,3)]:
    d.line((x+u,y+v,x+u+w,y+v),fill=lo)
 def diagonal(n,p,q,cl):
  delta=[q[i]-p[i] for i in range(3)]
  L=sum(x*x for x in delta)**.5
  c=[(p[i]+q[i])*.5 for i in range(3)]
  X=math.degrees(math.asin(delta[2]/L))
  Z=math.degrees(math.atan2(-delta[0],delta[1]))
  a.b(n,[c[0]-.23,c[1]-L/2,c[2]-.20],[c[0]+.23,c[1]+L/2,c[2]+.20],cl,(X,0,Z),c)
 for x in (-5.9,5.9):
  for z in (-5.9,5.9):
   a.b(f'oak foot {x} {z}',[x-.90,0,z-.94],[x+.91,4.05,z+.90],'wood2')
 for i in range(8):
  ap=7.42*.41421356
  a.b(f'drum shell_{i}',[-ap,3.4,5.89],[ap,14.85,7.42],'old red shell' if i%2==0 else 'old red shell dark',(0,45*i,0),[0,0,0])
 a.ring('lower weathered hoop',3.08,4.91,7.97,1.22,'weathered hoop',True)
 a.ring('upper weathered hoop',13.69,15.28,7.97,1.24,'weathered hoop',True)
 # Overlapping strips of stretched leather inside the eight-sided rim.
 a.b('asshide center',[-3.07,15.15,-7.29],[3.07,15.79,7.30],'skin side',faces={'up':'drumskin'})
 a.b('asshide broad',[-7.24,15.15,-3.05],[7.25,15.80,3.08],'skin side',faces={'up':'drumskin'})
 a.b('asshide diagonal',[-5.23,15.14,-5.2],[5.24,15.76,5.18],'skin side',faces={'up':'drumskin edge'})
 for i in range(8):
  rot=(0,i*45,0)
  for j in (-1,1):
   r=7.59 if j==-1 else 7.83
   p=[j*1.83,4.76,r]; q=[-j*1.83,13.87,r]
   diagonal(f'cross lacing {i} {j}',rotate(p,[0,0,0],rot),rotate(q,[0,0,0],rot),'tight braid' if j==1 else 'braid shadow')
   for k,(x,y) in enumerate(((p[0],4.64),(q[0],13.41))):
    a.b(f'braid knot {i} {j} {k}',[x-.31,y,r-.24],[x+.31,y+.61,r+.24],'tight braid',rot,[0,0,0])
  for y in (4.16,14.4):a.b(f'casting rivet {i} {y}',[-.36,y,7.93],[.36,y+.55,8.19],'brass',(0,i*45,0),[0,0,0])
 for i,s in enumerate((-1,1)):
  x=s*2.14;o=[x,16.12,0]
  a.b(f'beater ash {s}',[x-.38,15.72,-5.93],[x+.39,16.44,5.7],'wood',(0,s*24,0),o)
  a.b(f'beater tone head {s}',[x-1.05,15.75,-6.74],[x+1.07,17.38,-4.79],'bone',(0,s*24,0),o)
 skull(a,'war drum mask',0,5.36,-8.0,.84)
 a.fit()

if __name__=='__main__':
 drum()
