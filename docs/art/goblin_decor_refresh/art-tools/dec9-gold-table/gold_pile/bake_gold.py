"""Bake the NecroCraft gold-pile-only visual update (Python + Pillow)."""
from pathlib import Path
from io import BytesIO
import json, gzip, math, base64, uuid
from PIL import Image,ImageDraw
root=Path(__file__).resolve().parent
N=128
name="goblin_prop_gold_pile"
atlas=Image.new("RGBA",(N,N))
d=ImageDraw.Draw(atlas)
uv={}
es=[]
def ident(n):return str(uuid.uuid5(uuid.NAMESPACE_URL,"necrocraft/gold-pile/v2/"+n))
def base(n,x,y,w,h,c):
 d.rectangle((x,y,x+w-1,y+h-1),fill=c);uv[n]=[x,y,x+w,y+h]
def metal(n,y,c,shadow,hi,edge,stamp):
 # Top stamp: one deliberately broad bevel, a tiny hammered mark, no noise.
 x=1
 base(n+'top',x,y,24,14,c)
 d.line((x,y,x+23,y),fill=hi)
 d.line((x,y+1,x,y+12),fill=edge)
 d.line((x+1,y+13,x+23,y+13),fill=shadow)
 d.line((x+23,y+2,x+23,y+12),fill=shadow)
 d.line((x+4,y+3,x+13,y+3),fill=edge)
 d.line((x+15,y+10,x+20,y+10),fill=shadow)
 d.line((x+11,y+5,x+14,y+5),fill=shadow)
 d.line((x+10,y+6,x+10,y+8),fill=shadow)
 d.line((x+11,y+9,x+13,y+9),fill=shadow)
 d.point((x+14,y+8),fill=stamp)
 d.point((x+12,y+7),fill=stamp)
 x=28
 base(n+'side',x,y,24,8,shadow)
 d.rectangle((x,y,x+23,y+5),fill=c)
 d.line((x+1,y,x+22,y),fill=edge)
 d.line((x+5,y+5,x+10,y+5),fill=stamp)
 d.point((x+18,y+4),fill=stamp)
 d.line((x+1,y+7,x+21,y+7),fill=shadow)
 x=54
 base(n+'bevel',x,y,18,7,edge)
 d.line((x+2,y,x+15,y),fill=hi)
 d.line((x+1,y+6,x+16,y+6),fill=c)
metal('harvest',1,'#b8872d','#85551d','#f6cc63','#d7a744','#ac7629')
metal('honey',18,'#c29239','#925f28','#f8d679','#e0b253','#b48333')
metal('dark',35,'#98702e','#6d4924','#d4aa53','#b78a40','#91642a')
metal('pale',52,'#c49a48','#91652d','#ffe191','#e6bb60','#a97937')
base('cloth',2,72,32,24,'#332e25')
d.rectangle((2,73,33,75),fill='#473c2d')
d.rectangle((2,93,33,95),fill='#281f1b')
for p in [(4,78,12,78),(7,80,19,80),(12,90,26,90),(14,88,29,88),(24,76,28,76),(28,92,32,92)]:
 d.line(p,fill='#41362a')
base('fray',36,72,24,8,'#42392b')
d.line((37,72,57,72),fill='#574737')
for i in (3,7,12,18,21):d.line((36+i,75,36+i,78),fill='#70563b')
base('coinTop',63,72,12,12,'#bd923e')
d.rectangle((64,73,73,82),outline='#e6bb52')
d.point((64,82),fill='#906525');d.line((68,76,68,80),fill='#966626')
d.line((68,76,70,77),fill='#966626');d.point((69,79),fill='#f3c764')
base('coinEdge',76,72,12,6,'#906527');d.line((76,72,87,72),fill='#ca9744')
base('under',89,72,9,9,'#6c4926')
faces=('north','east','south','west','up','down')
def cube(key,lo,hi,tex,yaw=0,origin=None,extra=None):
 es.append(dict(name=key,uuid=ident(key),type='cube',**{'from':list(lo),'to':list(hi)},origin=origin or [(a+b)/2 for a,b in zip(lo,hi)],rotation=[0,yaw,0],box_uv=False,faces={f:dict(uv=uv[(extra or {}).get(f,tex)],texture=0) for f in faces}))
def bar(key,x,y,z,w,h,l,yaw,n):
 # Double step on the shoulder with continuous outlines; shallow round-form bevels
 # resolve even at 32x icon and do not require unsupported Blockbench mesh primitives.
 o=[x,y,z]
 cube(key+' / dark underside',[x-w/2+.12,y,z-l/2+.10],[x+w/2-.12,y+.18,z+l/2-.10],'under',yaw,o)
 cube(key+' / body',[x-w/2,y+.18,z-l/2],[x+w/2,y+h-.38,z+l/2],n+'side',yaw,o,{'up':n+'bevel','down':'under'})
 cube(key+' / stepped shoulder',[x-w/2+.20,y+h-.40,z-l/2+.13],[x+w/2-.20,y+h-.17,z+l/2-.13],n+'bevel',yaw,o,{'up':n+'bevel'})
 cube(key+' / struck top',[x-w/2+.42,y+h-.19,z-l/2+.27],[x+w/2-.42,y+h,z+l/2-.27],n+'side',yaw,o,{'up':n+'top'})
def coin(key,x,y,z,w,yaw):
 o=[x,y,z]
 cube(key+' / octagonal coin',[x-w*.5,y,z-w*.34],[x+w*.5,y+.20,z+w*.34],'coinEdge',yaw,o,{'up':'coinTop'})
 cube(key+' / stepped edge',[x-w*.37,y+.01,z-w*.48],[x+w*.37,y+.205,z+w*.48],'coinEdge',yaw,o,{'up':'coinTop'})
# Ragged folded mining cloth with a recess around the surrounding coins.
cube("dark fabric, main field",[-9.57,0,-7.10],[9.45,.19,7.12],'cloth',0)
cube("frayed front",[-10.27,.02,-7.23],[-9.39,.23,5.78],'fray',0)
cube("frayed corner",[7.55,.02,5.91],[10.20,.17,7.77],'fray',-9)
cube("left fabric fold",[-9.18,.16,5.52],[-4.43,.41,5.94],'cloth',7)
cube("back fabric fold",[.01,.17,6.06],[7.6,.34,6.41],'cloth',-6)
# Left cluster built with broad bars of alternating weight and value. Not one solid pyramid.
grp=[
('L1 rear',-4.45,.19,-4.29,6.35,1.67,2.95,6,'dark'),
('L1 middle',-4.27,.19,-1.25,7.05,1.79,3.12,-3,'harvest'),
('L1 forward',-4.76,.19,1.79,6.30,1.68,2.87,7,'honey'),
('L1 short outlier',-6.03,.20,4.05,4.35,1.40,2.12,17,'dark'),
('L2 rear',-4.18,1.86,-3.12,6.08,1.71,2.70,-5,'honey'),
('L2 front',-4.62,1.97,-.31,6.40,1.58,2.83,4,'harvest'),
('L3 shifted',-4.78,3.53,-1.78,5.81,1.67,2.80,8,'pale'),
('L4 cap',-4.76,5.19,-1.54,4.76,1.51,2.22,-10,'harvest'),
# Right cluster: staggered against open seams, with one broad base angled away from its neighbour.
('R1 back',3.24,.19,-1.88,5.97,1.59,2.71,12,'harvest'),
('R1 big front',3.65,.19,1.12,6.40,1.75,2.95,-10,'dark'),
('R1 leading edge',3.82,.19,3.97,5.84,1.61,2.61,4,'harvest'),
('R2 near',3.52,1.79,2.46,5.76,1.62,2.73,-4,'honey'),
('R2 behind',3.03,1.77,-.35,5.66,1.58,2.53,17,'dark'),
('R3 cap',3.06,3.37,1.3,5.24,1.61,2.58,8,'honey'),
# Odd bars laid just outside the two piles; the bright surfaces stay concentrated above.
('loose assayed bar',7.45,.18,-4.65,4.34,1.41,2.28,-29,'honey'),
('overlapping short bar',6.35,1.45,-4.04,3.74,1.25,2.00,14,'dark'),
('front exposed bar',-.52,.21,-5.71,4.48,1.34,2.10,-30,'pale'),
]
for p in grp:bar(*p)
for i,(x,y,z,w,r) in enumerate([(-9.02,.18,-3.33,1.52,13),(-8.46,.17,-4.85,1.44,-18),(-9.28,.16,2.92,1.65,24),(-4.9,.32,5.8,1.63,-9),(-3.44,.27,6.53,1.33,16),(7.47,.21,5.55,1.71,27),(9.18,.12,3.7,1.52,-4),(2.75,.20,-5.91,1.61,7),(4.65,.18,-5.92,1.45,23)]):
 coin(f'scattered coin {i+1}',x,y,z,w,r)
def rotate(p,o,r):
 a=[p[i]-o[i] for i in range(3)]
 for i,t in enumerate(map(math.radians,r)):
  j,k=(i+1)%3,(i+2)%3;b,c=a[j],a[k];a[j],a[k]=b*math.cos(t)-c*math.sin(t),b*math.sin(t)+c*math.cos(t)
 return [round(a[i]+o[i],4) for i in range(3)]
q=[]
for e in es:
 x,y,z=e['from']; X,Y,Z=e['to']
 c=[[(X,Y,z),(x,Y,z),(x,y,z),(X,y,z)],[(X,Y,Z),(X,Y,z),(X,y,z),(X,y,Z)],[(x,Y,Z),(X,Y,Z),(X,y,Z),(x,y,Z)],[(x,Y,z),(x,Y,Z),(x,y,Z),(x,y,z)],[(x,Y,z),(X,Y,z),(X,Y,Z),(x,Y,Z)],[(x,y,Z),(X,y,Z),(X,y,z),(x,y,z)]]
 for f,pts in zip(faces,c):
  u,v,U,V=e['faces'][f]['uv']
  for p,a,b in zip(pts,[u,U,U,u],[v,v,V,V]):q.extend(rotate(p,e['origin'],e['rotation'])+[a/N,b/N])
png=BytesIO();atlas.save(png,format='PNG');data=png.getvalue()
bb=dict(meta=dict(format_version='4.9',model_format='free',box_uv=False),name=name,resolution=dict(width=N,height=N),elements=es,outliner=[dict(name='gold_pile',origin=[0,0,0],uuid=ident('root'),export=True,isOpen=True,children=[e['uuid'] for e in es])],textures=[dict(id='0',name=name+'.png',uuid=ident('atlas'),path='',folder='',namespace='',internal=True,saved=True,visible=True,width=N,height=N,uv_width=N,uv_height=N,source='data:image/png;base64,'+base64.b64encode(data).decode())])
rig=dict(bones=[dict(n='gold_pile',p=-1,o=[0,0,0],r=[0,0,0],q=q,g=[])],anims={})
basepath=root/'game-assets/assets/necrocraft'
outputs={root/'model'/(name+'.bbmodel'):json.dumps(bb,separators=(',',':')).encode(),basepath/'models/entity'/(name+'.json.gz'):gzip.compress(json.dumps(rig,separators=(',',':')).encode(),mtime=0),basepath/'textures/entity'/(name+'.png'):data}
for p,content in outputs.items():p.parent.mkdir(parents=True,exist_ok=True);p.write_bytes(content)
# Regression: same texture bytes, opaque UV samples, finite normalized quads, consistent tree.
assert len(set(bb['outliner'][0]['children']))==len(es)
assert len(q)==120*len(es) and all(math.isfinite(v) for v in q)
assert all(0<=v<=1 for i,v in enumerate(q) if i%5>=3)
for rect in uv.values():assert atlas.crop(rect).split()[-1].getextrema()==(255,255)
print('validated',len(es),'elements',len(q)//20,'quads,',len(data),'byte texture')

# Isometric item sprite generated from the exported mesh using the actual atlas.
# Optional numpy only for the icon; core Blockbench/PNG/runtime baking uses Pillow.
def render(size):
 import numpy as np
 geom=np.asarray(q,dtype=float).reshape(-1,4,5)
 cam=np.array([.53,.67,-.65]);cam=cam/np.linalg.norm(cam)
 right=np.array([-cam[2],0,cam[0]]);right=right/np.linalg.norm(right)
 up=np.cross(right,cam)
 if up[1]<0:up=-up
 raw=geom[:,:,:3]@np.array([right,-up,cam]).T
 xylo=raw[:,:,:2].min((0,1));xyhi=raw[:,:,:2].max((0,1))
 scale=(size*.83)/max(xyhi-xylo)
 raw[:,:,:2]=(raw[:,:,:2]-(xyhi+xylo)/2)*scale+size*.5
 color=np.zeros((size,size,4),dtype=np.uint8);depth=np.full((size,size),-np.inf)
 img=np.array(atlas)
 light=np.array([-.45,.84,-.30])
 for i,(pts,rawp) in enumerate(zip(geom,raw)):
  normal=np.cross(pts[1,:3]-pts[0,:3],pts[2,:3]-pts[0,:3]);ln=np.linalg.norm(normal)
  if ln==0:continue
  normal/=ln
  if np.dot(normal,cam)<0:normal=-normal
  shade=.65+.35*max(.0,np.dot(normal,light))
  for tri in ((0,1,2),(0,2,3)):
   p,t,r=[rawp[j] for j in tri];u,v,w=[pts[j,3:] for j in tri]
   A=t-p;B=r-p;det=A[0]*B[1]-A[1]*B[0]
   if abs(det)<1e-5:continue
   lo=np.floor(np.minimum(np.minimum(p,t),r)[:2]).astype(int).clip(0,size-1)
   hi=np.ceil(np.maximum(np.maximum(p,t),r)[:2]).astype(int).clip(0,size-1)
   X,Y=np.meshgrid(np.arange(lo[0],hi[0]+1)+.5,np.arange(lo[1],hi[1]+1)+.5)
   dx=X-p[0];dy=Y-p[1]
   a=(dx*B[1]-dy*B[0])/det;b=(A[0]*dy-A[1]*dx)/det
   z=p[2]+a*A[2]+b*B[2]
   old=depth[lo[1]:hi[1]+1,lo[0]:hi[0]+1]
   ok=(a>=-1e-5)&(b>=-1e-5)&(a+b<=1.00001)&(z>old)
   if not np.any(ok):continue
   U=((u[0]+a*(v[0]-u[0])+b*(w[0]-u[0]))*N).astype(int).clip(0,N-1)
   V=((u[1]+a*(v[1]-u[1])+b*(w[1]-u[1]))*N).astype(int).clip(0,N-1)
   px=img[V[ok],U[ok]].copy()
   # Texture coordinates on a shared atlas cell's far edge might sample its
   # transparent gutter under floating point rounding; only material writes depth.
   usable=px[:,3]>0
   sel=np.flatnonzero(ok)
   ok.reshape(-1)[sel[~usable]]=False
   px=px[usable]
   px[:,:3]=np.round(px[:,:3]*shade).astype(np.uint8)
   old[ok]=z[ok]
   color[lo[1]:hi[1]+1,lo[0]:hi[0]+1][ok]=px
 return Image.fromarray(color)
try:
 sprite=render(96).resize((32,32),Image.Resampling.LANCZOS)
 icon=basepath/'textures/items'/(name+'.png')
 icon.parent.mkdir(parents=True,exist_ok=True);sprite.save(icon)
 assert sprite.getbbox() and sprite.size==(32,32)
 render(480).save(root/'gold-preview-transparent.png')
except ModuleNotFoundError:
 print('Optional: install numpy to bake item icon and preview.')
