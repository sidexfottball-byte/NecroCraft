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
 # Local 32x14 swatches; do not recolor the original support or hardware.
 def metal(name,col,row,colors,style):
  x,y=col*32,84+row*14
  a.uv[name]=[x,y,x+32,y+14]
  d=a.draw
  base,hi,lo,shadow=colors
  d.rectangle((x,y,x+31,y+13),fill=base)
  if style=='lip':
   d.line((x,y,x+31,y),fill=hi)
   d.line((x,y+1,x+31,y+1),fill=hi)
   d.line((x,y+11,x+31,y+11),fill=lo)
   d.line((x,y+12,x+31,y+13),fill=shadow,width=2)
   for u,w in [(2,4),(12,5),(21,3),(28,2)]:
    d.line((x+u,y+3,x+u+w,y+3),fill=hi)
    d.line((x+u+1,y+4,x+u+2,y+4),fill=hi)
   for u in (3,15,28):
    d.point((x+u,y+8),fill=lo)
  elif style=='soot':
   d.polygon([(x,y+10),(x+5,y+8),(x+12,y+9),(x+16,y+7),(x+25,y+9),(x+31,y+7),(x+31,y+13),(x,y+13)],fill=lo)
   d.line((x,y+13,x+31,y+13),fill=shadow)
   for u,v in [(3,6),(8,4),(14,6),(21,5),(26,4)]:
    d.line((x+u,y+v,x+u+3,y+v),fill=shadow)
  elif style=='hammer':
   d.line((x,y+1,x+31,y+1),fill=hi)
   d.line((x,y+13,x+31,y+13),fill=lo)
   for u,v in [(3,4),(10,9),(16,6),(24,9),(28,5)]:
    d.line((x+u,y+v,x+u+2,y+v),fill=hi)
    d.line((x+u+1,y+v+1,x+u+3,y+v+1),fill=lo)
  elif style=='stud':
   d.rectangle((x+1,y+1,x+30,y+12),fill=base)
   d.rectangle((x+3,y+2,x+27,y+4),fill=hi)
   d.rectangle((x+5,y+10,x+28,y+12),fill=shadow)
  else:
   d.line((x,y+1,x+31,y+1),fill=hi)
   d.line((x,y+12,x+31,y+13),fill=shadow,width=2)
 metal('vat iron',0,0,('#525a57','#626b64','#434a46','#363a36'),'hammer')
 metal('dark forged iron',1,0,('#4b5350','#5b645f','#414845','#343935'),'hammer')
 metal('smoked side',2,0,('#414642','#595f56','#303532','#202521'),'soot')
 metal('forged belly band',3,0,('#5c625b','#788074','#4b534a','#363d36'),'band')
 metal('used rim',0,1,('#656c62','#9a9d8b','#4a514c','#363d37'),'lip')
 metal('rim burnish',1,1,('#7e8372','#9fa28c','#5b6257','#444c44'),'lip')
 metal('iron rivet',2,1,('#777c70','#a0a38d','#585f52','#404741'),'stud')
 metal('vat underside',3,1,('#333a34','#444b41','#252a25','#1c241f'),'soot')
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
 a.b('bottom',[-4.1,13.15,-4.1],[4.1,15.05,4.1],'vat underside')
 a.ring('lower belly',14.6,17.30,5.18,2.0,'smoked side')
 a.ring('lower forge band',16.70,17.29,5.45,.64,'forged belly band')
 ap=6.43*.41421356
 for i in range(8):
  rot=(0,i*45,0)
  a.b(f'cast belly_{i}',[-ap,17.0,4.76],[ap,23.87,6.43],'vat iron' if i%2==0 else 'dark forged iron',rot,[0,0,0])
  a.b(f'pressed stud {i}',[-.29,22.09,6.34],[.29,22.67,6.61],'iron rivet',rot,[0,0,0])
 ap=7.27*.41421356
 for i in range(8):
  a.b(f'pounded rim_{i}',[-ap,23.5,5.68],[ap,25.23,7.27],'used rim',(0,45*i,0),[0,0,0],faces={'up':'rim burnish','down':'vat underside'})
 a.b('opaque stew base',[-4.74,23.60,-4.74],[4.74,24.06,4.74],'broth')
 a.b('cross fitted stew surface',[-2.31,23.63,-5.39],[2.31,24.07,5.39],'oil',(0,90,0))
 for x,z in [(-2.8,-1.8),(.9,2.25),(3.0,-2.3)]:
  a.b(f'floating herb {x}',[x-.45,24.03,z-.36],[x+.45,24.24,z+.36],'oil',(0,21,0))
 a.b('ladle shaft',[1.4,22.73,-3.04],[2.26,30.28,-2.15],'wood',(11,0,-26),[1.8,23.9,-2.58])
 a.b('ladle handle cap',[1.19,28.82,-3.28],[2.44,30.26,-1.94],'cut',(11,0,-26),[1.8,23.9,-2.58])
 a.fit()

if __name__=='__main__':
 cauldron()
