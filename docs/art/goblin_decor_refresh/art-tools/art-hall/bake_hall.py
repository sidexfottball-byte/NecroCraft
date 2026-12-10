"""NecroCraft's hall furnishings – generates editable models and Minecraft resources. Requires Pillow."""
from pathlib import Path
from PIL import Image,ImageDraw
import math,uuid,io,json,gzip,base64,random
root=Path(__file__).resolve().parent
assets=root/'game-assets/assets/necrocraft'
rst=Path(__file__).resolve().parent
as_json=lambda x:json.dumps(x,separators=(',',':')).encode()
def png(im):
 f=io.BytesIO();im.save(f,format='PNG');return f.getvalue()
def out(p,b):
 p.parent.mkdir(parents=True,exist_ok=True);p.write_bytes(b)
def rgb(s):return tuple(bytes.fromhex(s))
def sh(c,d):return tuple(max(0,min(255,n+d)) for n in c)
def new_id(n):return str(uuid.uuid5(uuid.NAMESPACE_URL,'necrocraft/goblin-hall/v1/'+n))
class Kit:
 def __init__(self,n):
    self.n=n;self.el=[];self.g=set();self.img=Image.new('RGBA',(128,128));self.pr=random.Random(88432);self.p={}
    mats=[('oak','755137','wood'),('oak_dark','533b2a','wood'),('oak_light','936947','wood'),('end','886041','end'),
          ('iron','454b40','iron'),('pin','79745d','iron'),('iron_dark','333932','iron'),('rope','93805c','weave'),
          ('stone','5c594e','stone'),('moss','52563c','stone'),('rust','74513c','iron'),('red','784238','weave'),
          ('red_dark','60312c','weave'),('edge','a17d51','weave'),('parch','9a7850','hide'),('leather','745738','hide'),
          ('leather2','564234','hide'),('hide_gray','827365','hide'),('bone','b8a483','stone'),('bone_low','9a866e','stone'),
          ('eye','aa9a66','iron'),('black','362e28','iron'),('green','586344','weave'),('brocade','7d4539','mark'),
          ('gold','a18250','iron')]
    for key,c,style in mats:self.mat(key,c,style)
 def mat(self,k,h,style):
    n=len(self.p);x,y=n%8*16,n//8*16;c=rgb(h);d=ImageDraw.Draw(self.img)
    d.rectangle((x,y,x+15,y+15),fill=c)
    d.line((x,y,x+15,y),fill=sh(c,15));d.line((x,y+15,x+15,y+15),fill=sh(c,-14))
    if style=='wood':
       for a in range(9):
          dx=self.pr.randrange(16);dy=self.pr.randrange(1,13);l=self.pr.randrange(3,12)
          d.line((x+dx,y+dy,x+dx,y+min(14,dy+l)),fill=sh(c,self.pr.choice([-21,-15,12,22])))
       d.line([(x+8,y+7),(x+7,y+9),(x+8,y+11)],fill=sh(c,-23))
    if style=='end':
       for a in (2,5):d.rectangle((x+a,y+a,x+15-a,y+15-a),outline=sh(c,-19))
       d.point((x+8,y+8),fill=sh(c,23))
    if style=='weave':
       for a in range(2,15,3):
          d.line((x+2,y+a,x+13,y+a),fill=sh(c,self.pr.choice((-9,-5,6,12))))
       d.line((x+1,y+3,x+1,y+13),fill=sh(c,-13));d.line((x+14,y+2,x+14,y+13),fill=sh(c,13))
    if style in ('stone','hide'):
       d.polygon([(x,y+3),(x+3,y+1),(x+10,y+2),(x+8,y+5),(x+4,y+7),(x,y+7)],fill=sh(c,16))
       d.polygon([(x+9,y+10),(x+13,y+8),(x+15,y+7),(x+15,y+15),(x+5,y+15)],fill=sh(c,-16))
       d.line([(x+1,y+9),(x+2,y+10),(x+4,y+10),(x+6,y+12)],fill=sh(c,-21))
       if style=='hide':
          for q in range(1,15,3):d.point((x+2,y+q),fill=sh(c,27))
    if style=='iron':
       d.line((x+1,y+2,x+1,y+13),fill=sh(c,17));d.line((x+14,y+4,x+14,y+14),fill=sh(c,-16))
       d.line((x+3,y+3,x+6,y+3),fill=sh(c,20));d.point((x+11,y+12),fill=sh(c,12))
    if style=='mark':
       d.line((x+1,y+1,x+14,y+1),fill='#9d7953'); d.line((x+1,y+14,x+14,y+14),fill='#9d7953')
       d.line([(x+4,y+12),(x+10,y+5)],fill='#d0ac6d',width=2)
       d.line([(x+5,y+5),(x+9,y+5),(x+12,y+7),(x+12,y+10)],fill='#d0ac6d',width=2)
    self.p[k]=[x,y,x+16,y+16]
 def box(self,n,a,b,k,rot=(0,0,0),glow=False,pivot=None,top=None):
    a=list(a);b=list(b)
    assert all(i<j for i,j in zip(a,b)),(n,a,b)
    ident=new_id(self.n+'/'+n)
    p=pivot or [(x+y)/2 for x,y in zip(a,b)]
    self.el.append(dict(name=n,uuid=ident,type='cube',box_uv=False,autouv=0,from_=a,to=b,rotation=rot,origin=p,faces={f:{'uv':self.p[top if top and f in ('up','down') else k],'texture':0} for f in ('north','east','south','west','up','down')}))
    self.el[-1]['from']=self.el[-1].pop('from_')
    if glow:self.g.add(ident)
 def emit(self):
    name='goblin_prop_'+self.n
    tex=png(self.img)
    model=dict(meta=dict(format_version='4.9',model_format='free',box_uv=False),name=name,resolution=dict(width=128,height=128),elements=self.el,
      outliner=[dict(name=self.n,uuid=new_id(self.n+'/root'),origin=[0,0,0],export=True,isOpen=True,children=[e['uuid'] for e in self.el])],
      textures=[dict(path='',name=name+'.png',id='0',width=128,height=128,uv_width=128,uv_height=128,uuid=new_id(self.n+'/tex'),source='data:image/png;base64,'+base64.b64encode(tex).decode(),internal=True,saved=True,visible=True)])
    q,g=[],[]
    for e in self.el:
      x,y,z=e['from'];a,b,c=e['to'];o=e['origin'];rot=list(map(math.radians,e['rotation']))
      fs=[[(a,b,z),(x,b,z),(x,y,z),(a,y,z)],[(a,b,c),(a,b,z),(a,y,z),(a,y,c)],[(x,b,c),(a,b,c),(a,y,c),(x,y,c)],[(x,b,z),(x,b,c),(x,y,c),(x,y,z)],[(x,b,z),(a,b,z),(a,b,c),(x,b,c)],[(x,y,c),(a,y,c),(a,y,z),(x,y,z)]]
      dst=g if e['uuid'] in self.g else q
      for f,pts in zip(e['faces'],fs):
        u,v,s,t=e['faces'][f]['uv'];u+=.01;v+=.01;s-=.01;t-=.01
        for xyz,(uu,vv) in zip(pts,[(u,v),(s,v),(s,t),(u,t)]):
          p=[k-j for k,j in zip(xyz,o)]
          for i,zr in enumerate(rot):
            l,r=(i+1)%3,(i+2)%3; v1,v2=p[l],p[r]
            p[l]=v1*math.cos(zr)-v2*math.sin(zr);p[r]=v1*math.sin(zr)+v2*math.cos(zr)
          dst.extend([round(k+j,4) for k,j in zip(p,o)]+[round(uu/128,7),round(vv/128,7)])
    assert len({e['uuid'] for e in self.el})==len(self.el)
    assert len(q)+len(g)==120*len(self.el)
    out(root/'model'/f'{name}.bbmodel',as_json(model))
    out(assets/'models/entity'/f'{name}.json.gz',gzip.compress(as_json({'bones':[{'n':self.n,'p':-1,'o':[0,0,0],'r':[0,0,0],'q':q,'g':g}],'anims':{}}),mtime=0))
    out(assets/'textures/entity'/f'{name}.png',tex);out(assets/'textures/items'/f'{name}.png',png(icon(self.n)))
    print(self.n,len(self.el),len(q)//20,len(g)//20)
def icon(name):
 im=Image.new('RGBA',(16,16));d=ImageDraw.Draw(im)
 def p(pts,c):d.polygon(pts,fill='#'+c)
 def r(coords,c):d.rectangle(coords,fill='#'+c)
 if name=='totem':
   r((3,14,12,15),'626053');r((7,5,8,14),'765039');r((2,7,13,8),'6c4e36')
   r((3,9,4,11),'7e493c');r((11,9,12,11),'7e493c')
   p([(4,4),(3,2),(4,1),(6,3),(9,3),(11,1),(12,2),(11,4),(11,5),(9,7),(6,7),(4,5)],'ae9b78')
   r((5,4,6,4),'40332a');r((9,4,10,4),'40332a');r((7,5,8,5),'706454')
 elif name=='rack':
   r((2,3,3,14),'805639');r((12,3,13,14),'805639');r((1,4,14,5),'9b6e49')
   p([(4,6),(8,6),(8,11),(7,12),(4,11)],'9b7c56');r((5,7,5,10),'70563e')
   p([(10,6),(11,6),(11,9),(10,11),(9,10)],'754637')
   r((1,14,4,14),'4b473b');r((11,14,14,14),'4b473b')
 elif name in ('throne','great_throne'):
   g=name=='great_throne'
   r((2 if g else 3,13,13 if g else 12,15),'625d4d')
   p([(4,4),(6,2 if g else 3),(9,2 if g else 3),(11,4),(11,12),(4,12)],'754d33')
   r((6,4,9,10),'875044');r((5,10,10,11),'a66a51')
   r((2,8,4,12),'624733');r((11,8,13,12),'624733')
   r((3,7,4,8),'ada086');r((11,7,12,8),'ada086')
   if g:
      p([(2,9),(1,4),(2,3),(4,7),(4,12),(2,12)],'9e8a67');p([(13,9),(14,4),(13,3),(11,7),(11,12),(13,12)],'9e8a67')
      r((6,3,9,4),'b39865')
 return im
def skull(K,n,x,y,z,s=1,glow=False):
 B=K.box
 def part(desc,a,b,k,g=False):B(n+' '+desc,(x+a[0]*s,y+a[1]*s,z+a[2]*s),(x+b[0]*s,y+b[1]*s,z+b[2]*s),k,glow=g)
 part('cranium',(-2.7,1.68,-2),(2.7,4.9,2.05),'bone')
 part('brow',(-3,3.26,-2.34),(3,4.17,.2),'bone_low')
 part('stepped crown',(-2.12,4.8,-1.63),(2.11,5.28,1.71),'bone')
 for a in (-1,1):
  part(f'cheek {a}',(a*2-.65,.85,-2.14),(a*2+.65,2.1,.4),'bone_low')
  part(f'eye socket {a}',(a*1.28-.66,2.35,-2.23),(a*1.28+.66,3.26,-1.97),'black')
  if glow:part(f'low glint {a}',(a*1.28-.23,2.46,-2.25),(a*1.28+.22,2.74,-2.20),'eye',True)
 part('nasal slot',(-.47,1.49,-2.23),(.44,2.34,-1.96),'black')
 part('upper jaw',(-1.22,.88,-2.15),(1.23,1.65,-.3),'bone')
 for i in (-1,0,1):
  part(f'worn tooth {i}',(i*.63-.22,.14,-1.96),(i*.63+.22,.98,-1.45),'bone_low' if i==1 else 'bone')
def rivet(K,n,x,y,z,scale=1):
 K.box(n,(x-.23*scale,y-.23*scale,z-.12*scale),(x+.23*scale,y+.23*scale,z+.14*scale),'pin')
def totem():
 K=Kit('totem');B=K.box
 B('chipped plinth',(-4.08,0,-4),(4.08,2.63,3.98),'stone');B('foundation moss',(-4.49,0,1.5),(-3.66,1.08,3.84),'moss')
 B('post shoe',(-2.39,2.44,-2.39),(2.38,4.73,2.38),'iron_dark')
 B('split pole grain',(-1.95,3.99,-1.94),(1.95,43.77,1.98),'oak',top='end')
 B('weathered pole splinter',(-2,11,-1.33),(-1.63,28,-.65),'oak_light')
 for y in (8.0,20.3,30.1):
  B('iron hoop '+str(y),(-2.28,y,-2.27),(2.29,y+1.32,2.26),'iron')
  rivet(K,'hoop front bolt '+str(y),0,y+.68,-2.34)
 B('crossbar notched oak',(-11.88,32.81,-1.31),(11.88,35.09,1.25),'oak_dark',top='end')
 for s in (-1,1):
  X=s*7.05;H=s*10.05
  B(f'crossbar brace {s}',(s*2.53-.55,27.35,-.63),(s*2.53+.55,34.65,.7),'oak',(0,0,-s*33))
  B(f'end ferrule {s}',(s*10.81-.71,32.74,-1.43),(s*10.81+.71,35.24,1.43),'iron')
  B(f'hanging trinket cord {s}',(H-.21,24.6,-.29),(H+.21,33.47,.34),'rope')
  skull(K,f'outer bone charm {s}',H,20,-.15,.76)
  B(f'tattered clan strip {s}',(X-1.39,24.1,-1.13),(X+1.42,33.55,-.62),'red')
  B(f'torn hem {s}',(X-1.08,21.77,-1.09),(X+.29,24.42,-.65),'red_dark')
  B(f'stripe strap {s}',(X-1.41,29.75,-1.23),(X+1.44,30.21,-1.02),'edge')
  B(f'bone horn shaft {s}',(s*5-.86,48.8,-1),(s*5+.86,55.18,1),'bone_low',(0,0,-s*34))
  B(f'bone horn tip {s}',(s*7.28-.52,53.25,-.68),(s*7.28+.52,58.05,.67),'bone',(0,0,-s*18))
 B('head backing carved oak',(-4.73,40.35,-1.99),(4.73,52.48,2.77),'oak_dark')
 skull(K,'big guardian skull',0,39.55,-1.82,2.24,True)
 skull(K,'little votive bone',0,11.98,-2.4,.86)
 K.emit()

def rack():
 K=Kit('rack');B=K.box
 for s in (-1,1):
   X=s*13.02
   B(f'foot support {s}',(X-1.39,0,-4.6),(X+1.38,1.77,4.61),'oak_dark',top='end')
   B(f'iron base cap {s}',(X-1.32,1.27,-1.32),(X+1.35,3.12,1.32),'iron_dark')
   B(f'rough timber upright {s}',(X-1.03,1.3,-.98),(X+1.01,29.7,.99),'oak',top='end')
   B(f'angled kickstand {s}',(X-.65,1.05,1.07),(X+.64,7.93,2.25),'oak_dark',(-23,0,0))
   B(f'wood head taper {s}',(X-.82,28.9,-.81),(X+.78,30.94,.8),'oak_light',top='end')
   B(f'clamped brace {s}',(X-.19 if s<0 else X-3.2,20.2,-.64),(X+3.2 if s<0 else X+.18,25.29,.67),'oak_dark',(0,0,-s*27))
   B(f'crossbar binding {s}',(X-1.4,23.63,-1.29),(X+1.39,26.39,1.27),'iron')
   rivet(K,f'front brace bolt {s}',X,25,-1.32)
 B('drying crossbeam',(-14.92,24.5,-.8),(14.92,26.08,.79),'oak_light',top='end')
 B('lower stretcher',(-12.7,3.2,.3),(12.67,4.52,1.46),'oak_dark')
 B('heavy hide left shoulder',(-10.5,19.75,-.56),(-1.75,24.47,.45),'parch')
 B('heavy hide broad centre',(-10.31,10.22,-.53),(-1.37,20.29,.52),'leather')
 B('hide coarse stripe',(-9.16,10.45,-.83),(-8.03,19.92,-.52),'leather2')
 B('hide lighter fold',(-4.55,11.12,-.79),(-3.52,20.22,-.49),'parch')
 B('hide lower rag',(-8.06,6.24,-.52),(-3.62,10.44,.55),'leather')
 B('torn hide tip',(-7.33,5.58,-.51),(-5.03,6.66,.51),'hide_gray')
 B('hide stitched patch',(-8.2,13,-.93),(-5.77,15.55,-.67),'hide_gray')
 for z in range(3):
   B(f'small stitches {z}',(-8.27,13.48+z*.67,-.963),(-7.99,13.67+z*.67,-.918),'rope')
 for x in (-9.28,-3.32,1.44,5.16,9.55):
   B(f'rope loop {x}',(x-.23,22.11,-.91),(x+.23,26.66,.72),'rope')
 for x in (1.4,5.0,9.5):
   B(f'forged hook drop {x}',(x-.18,19.84,-.94),(x+.28,24.5,-.46),'iron')
   B(f'hook curve {x}',(x-.18,19.44,-1.84),(x+.28,20.29,-.49),'iron_dark')
   B(f'hook tip {x}',(x-.18,20.09,-1.85),(x+.28,21.03,-1.36),'iron')
 B('red oiled bundle',(1.05,13.25,-1.36),(3.01,20.23,1.43),'red_dark',(0,8,-8))
 B('brown wrapped hide',(4.06,11.7,-1.3),(6.66,20.22,1.22),'hide_gray',(0,-7,6))
 B('bundle tied leather',(4.02,16.02,-1.54),(6.75,17.03,1.49),'rope')
 skull(K,'drying bone charm',9.95,13.88,-.52,.77)
 K.emit()

def throne(great):
 K=Kit('great_throne' if great else 'throne');B=K.box
 # The King renderer applies THRONE_SIZE. Geometry below stays at legacy authored scale.
 X=17.3 if great else 8.7;Z=11 if great else 7.9;D=-8.8 if great else -6.45
 ht=51 if great else 34;W=28.9 if great else 12.15
 B('chipped stone dais',(-W,0,-13 if great else -8.7),(W,1.63,15 if great else 8.95),'stone')
 B('top plinth footing',(-W+.96,1.49,-12.3 if great else -8),(W-.96,2,14.2 if great else 8.23),'moss')
 if great:
   B('runner woven foundation',(-9,0,-22),(9,.68,-12.85),'red_dark')
   B('runner bound edge',(-9,.59,-21.95),(-8.2,.74,-12.88),'edge')
   B('runner bound second edge',(8.2,.59,-21.95),(9,.74,-12.88),'edge')
   B('runner central motif',(-4.5,.66,-19.15),(4.5,.78,-15.08),'brocade')
 B('oak seat apron',(-X,2,D+.12),(X,6.98,Z),'oak_dark',top='end')
 B('seat oak frame lip',(-X-.36,6.51,D-.14),(X+.35,7.17,Z+.22),'oak')
 B('seat padded velvet cushion',(-X+.74,7,D),(X-.73,8.99,Z-1.3),'red',top='red')
 B('seat front welt',(-X+.64,7.33,D-.23),(X-.63,8.12,D+.18),'edge')
 back=7.25 if great else 5.2
 B('backrest oak core',(-X,7,back),(X,ht,Z+.32),'oak')
 B('back velvet inset',(-X+.99,10,back-.51),(X-.98,ht-4.2,back+.16),'red_dark')
 B('back patterned cloth',(-X*.61,12,back-.62),(X*.61,ht-5,back-.47),'red')
 B('back heraldic crest',(-X*.44,ht*.51,back-.72),(X*.44,ht*.78,back-.60),'brocade')
 B('back headboard upper beam',(-X+.45,ht-2.15,back-.28),(X-.44,ht+.20,Z+.51),'oak_dark')
 for s in (-1,1):
   pos=s*(19.7 if great else 9.45);b=2.25 if great else 1.45
   Y=16.12 if great else 14.8
   B(f'forward carved upright {s}',(pos-b,2,D-.12),(pos+b,Y-1,D+2*b),'oak',top='end')
   B(f'armrest iron bound front {s}',(pos-b-.16,Y-2.8,D-.27),(pos+b+.2,Y-1.55,D+2*b+.2),'iron')
   B(f'armrest sanded wood {s}',(pos-b,Y-2,D-.3),(pos+b,Y,back+2.13),'oak_light')
   rivet(K,f'front leg rivet {s}',pos,Y-2.16,D-.30,1.2 if great else 1)
   S=s*(20.7 if great else 8.8);k=2.52 if great else 1.27
   B(f'wide back upright {s}',(S-k,1.86,back-.47),(S+k,ht+4.73,Z+1.11),'oak_dark',top='end')
   for i,y in enumerate(([13,27,42] if great else [13,21,28])):
      B(f'back collar {s} {i}',(S-k-.25,y,back-.71),(S+k+.25,y+1.65,Z+1.31),'iron')
      rivet(K,f'collar rivet {s} {i}',S,y+.83,back-.78)
   skull(K,f'old armrest trophy {s}',pos,Y-.11,D+1.83,1.11 if great else .76)
   y=ht+3.15
   B(f'crown outer horn root {s}',(S-1.03,y,back+.22),(S+1.03,y+(8.76 if great else 7.62),back+2.38),'bone_low',(0,0,-s*17))
   xx=S+s*(2.65 if great else 1.71)
   B(f'crown outer horn point {s}',(xx-.67,y+5.1,back+.64),(xx+.66,y+(13.81 if great else 12.5),back+2),'bone',(0,0,-s*18))
   xx=s*(13.2 if great else 4.2)
   B(f'crown inner angled tusk {s}',(xx-.92,ht-1.55,back+.04),(xx+.92,ht+(14.25 if great else 9),back+1.92),'bone_low',(0,0,-s*(37 if great else 34)))
   if great:
      sid=s*26.75
      B(f'clan wing standard {s}',(sid-3.34,38,back+.98),(sid+3.33,40.29,Z+.53),'oak',top='end')
      B(f'ceremonial patched hanging {s}',(sid-2.83,18.05,back+.92),(sid+2.84,38.43,back+1.51),'red_dark')
      B(f'king standard insignia {s}',(sid-1.83,25.41,back+.79),(sid+1.84,34.21,back+.95),'brocade')
      B(f'king standard tear {s}',(sid-.72,14.8,back+.94),(sid+1.58,18.22,back+1.47),'red')
      for i,x in enumerate((sid-2.43,sid+.12,sid+2.39)):
         B(f'rope lacing hanger {s} {i}',(x-.19,35.8,back+.83),(x+.19,40.17,back+1.17),'rope')
      B(f'treasure small stacked ingots {s}',(sid-2.55,1.98,-8.1),(sid+2.54,3.06,-5.11),'gold')
      B(f'treasure bar {s}',(sid-.99,2.94,-7.41),(sid+1.03,4.01,-5.39),'gold',(0,s*19,0))
      skull(K,f'dais votive bone {s}',sid,1.97,2.05,.88)
 skull(K,'king back crest' if great else 'chief back crest',0,ht-.85,back+.44,2.06 if great else 1.36)
 K.emit()
if __name__=='__main__':
 totem();rack();throne(False);throne(True)
