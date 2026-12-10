from PIL import Image,ImageDraw
from pathlib import Path
import base64,math,gzip,io,json,uuid,random
OUT=Path(__file__).resolve().parent
BASE=OUT/'game-assets/assets/necrocraft'
def save(path,data):
    path.parent.mkdir(parents=True,exist_ok=True)
    path.write_bytes(data)
def png(im):
    fp=io.BytesIO(); im.save(fp,format='PNG'); return fp.getvalue()
def uid(*names):return str(uuid.uuid5(uuid.NAMESPACE_URL,'necrocraft/goblin/v2/'+'/'.join(names)))
def rgb(c):return tuple(bytes.fromhex(c))
def shift(c,d): return tuple(min(255,max(0,a+d)) for a in c)
class Build:
 def __init__(self,name):
    self.name=name;self.elements=[];self.emissive=set();self.tex=Image.new('RGBA',(128,128));self.rng=random.Random(20261209)
    self.tiles={}
 def mat(self,name,col,style='iron',motif=None):
    i=len(self.tiles);x,y=(i%8)*16,(i//8)*16
    c=rgb(col);d=ImageDraw.Draw(self.tex)
    d.rectangle((x,y,x+15,y+15),fill=c)
    d.line((x,y,x+15,y),fill=shift(c,21));d.line((x,y+15,x+15,y+15),fill=shift(c,-15))
    if style=='wood':
        for i in range(9):
            x1=x+self.rng.randrange(16);y1=y+self.rng.randrange(1,13);ln=self.rng.randrange(3,11)
            d.line((x1,y1,x1,min(y+14,y1+ln)),fill=shift(c,self.rng.choice((-17,-11,13,21))))
    elif style=='stone':
        d.polygon([(x,y+3),(x+4,y+1),(x+10,y+2),(x+8,y+7),(x+4,y+7),(x,y+9)],fill=shift(c,11))
        d.polygon([(x+9,y+11),(x+13,y+8),(x+15,y+8),(x+15,y+15),(x+6,y+15)],fill=shift(c,-17))
        d.line((x+3,y+7,x+4,y+12,x+7,y+13),fill=shift(c,-23))
    elif style=='cloth':
        for i in range(1,15,2):
            d.line((x+1,y+i,x+14,y+i),fill=shift(c,self.rng.choice((-8,-4,4,7))))
        d.line((x+1,y+2,x+1,y+13),fill=shift(c,-15))
        d.line((x+14,y+2,x+14,y+13),fill=shift(c,-10))
    elif style=='coal':
        d.polygon([(x+1,y+7),(x+5,y+4),(x+9,y+4),(x+13,y+8),(x+10,y+12),(x+5,y+12)],fill=shift(c,28))
        d.polygon([(x+4,y+8),(x+6,y+5),(x+10,y+6),(x+12,y+8),(x+8,y+10),(x+6,y+11)],fill=(239,140,55))
        d.line((x+5,y+8,x+8,y+7,x+10,y+8),fill=(255,198,94))
        d.point((x+3,y+11),fill=(198,67,27));d.point((x+13,y+3),fill=(193,83,36))
    else:
        d.line((x+1,y+2,x+1,y+13),fill=shift(c,13));d.line((x+14,y+4,x+14,y+14),fill=shift(c,-15))
        d.line((x+2,y+4,x+5,y+4),fill=shift(c,25));d.point((x+12,y+11),fill=shift(c,17))
    if motif=='pick':
        pal=(177,151,103)
        d.line([(x+4,y+12),(x+10,y+6)],fill=(36,32,26),width=3);d.line([(x+4,y+12),(x+10,y+6)],fill=pal,width=2)
        d.line([(x+5,y+5),(x+9,y+5),(x+12,y+7),(x+12,y+10)],fill=pal,width=2)
    self.tiles[name]=[x,y,x+16,y+16];return name
 def box(self,n,a,b,t,rot=(0,0,0),glow=False,override=None):
    a=list(a);b=list(b); ident=uid(self.name,n)
    d=dict(name=n,box_uv=False,rescale=False,locked=False,light_emission=0,render_order='default',allow_mirror_modeling=True,**{'from':a,'to':b},autouv=0,color=0,origin=[(i+j)/2 for i,j in zip(a,b)],rotation=rot,
      faces={f:dict(uv=self.tiles[(override or {}).get(f,t)],texture=0) for f in ('north','east','south','west','up','down')},type='cube',uuid=ident)
    self.elements.append(d)
    if glow:self.emissive.add(ident)
 def write(self,icon):
    texture=png(self.tex)
    doc=dict(meta=dict(format_version='4.9',model_format='free',box_uv=False),name='goblin_prop_'+self.name,resolution={'width':128,'height':128},elements=self.elements,
      outliner=[dict(name=self.name,uuid=uid(self.name,'root'),origin=[0,0,0],export=True,isOpen=True,children=[e['uuid'] for e in self.elements])],
      textures=[dict(path='',name='goblin_prop_'+self.name+'.png',id='0',width=128,height=128,uv_width=128,uv_height=128,uuid=uid(self.name,'texture'),source='data:image/png;base64,'+base64.b64encode(texture).decode(),internal=True,saved=True,visible=True)])
    stem='goblin_prop_'+self.name
    save(OUT/'model'/f'{stem}.bbmodel',json.dumps(doc,separators=(',',':')).encode())
    q,g=[],[]
    for e in self.elements:
      x0,y0,z0=e['from'];x1,y1,z1=e['to']
      assert x0<x1 and y0<y1 and z0<z1,e
      verts=[[(x1,y1,z0),(x0,y1,z0),(x0,y0,z0),(x1,y0,z0)],[(x1,y1,z1),(x1,y1,z0),(x1,y0,z0),(x1,y0,z1)],[(x0,y1,z1),(x1,y1,z1),(x1,y0,z1),(x0,y0,z1)],[(x0,y1,z0),(x0,y1,z1),(x0,y0,z1),(x0,y0,z0)],[(x0,y1,z0),(x1,y1,z0),(x1,y1,z1),(x0,y1,z1)],[(x0,y0,z1),(x1,y0,z1),(x1,y0,z0),(x0,y0,z0)]]
      dest=g if e['uuid'] in self.emissive else q
      for f,vs in zip(e['faces'],verts):
        u,v,s,t=e['faces'][f]['uv']
        # stay just inside atlas texel bounds to avoid fixed-function bleeding
        u,v,s,t=u+.01,v+.01,s-.01,t-.01
        for xyz,(uu,vv) in zip(vs,[(u,v),(s,v),(s,t),(u,t)]):
          p=[a-b for a,b in zip(xyz,e['origin'])]
          for i,a in enumerate(map(math.radians,e['rotation'])):
            j,k=(i+1)%3,(i+2)%3; aa,bb=p[j],p[k];p[j],p[k]=aa*math.cos(a)-bb*math.sin(a),aa*math.sin(a)+bb*math.cos(a)
          dest.extend([round(a+b,4) for a,b in zip(p,e['origin'])]+[uu/128,vv/128])
    assert (len(q)+len(g))==len(self.elements)*120
    rig={'bones':[{'n':self.name,'p':-1,'o':[0,0,0],'r':[0,0,0],'q':q,'g':g}],'anims':{}}
    save(BASE/'models/entity'/f'{stem}.json.gz',gzip.compress(json.dumps(rig,separators=(',',':')).encode(),mtime=0))
    save(BASE/'textures/entity'/f'{stem}.png',texture)
    save(BASE/'textures/items'/f'{stem}.png',png(icon))
    print(f'{self.name}: {len(self.elements)} cubes, {len(q)//20}/{len(g)//20} quads')
def icon(kind):
 im=Image.new('RGBA',(16,16));d=ImageDraw.Draw(im)
 P=lambda pts,c:d.polygon(pts,fill='#'+c)
 if kind=='brazier':
    P([(1,7),(3,5),(13,5),(15,7),(12,10),(4,10)],'3e4640')
    P([(3,7),(5,6),(11,6),(13,7),(11,8),(5,8)],'8b4027')
    P([(4,7),(5,5),(6,6),(8,4),(9,6),(11,5),(12,7)],'bf582e')
    P([(5,7),(7,6),(8,5),(9,6),(11,7)],'ee9f47')
    P([(3,9),(5,9),(5,12),(3,14),(2,14)],'545950')
    P([(11,9),(13,9),(14,14),(12,14),(11,12)],'545950')
    d.line((3,8,12,8),fill='#777265')
 elif kind=='banner_pole':
    P([(2,14),(14,14),(15,15),(1,15)],'605c51')
    d.line((7,2,7,14),fill='#835337',width=2);d.line((2,3,13,3),fill='#556052')
    P([(3,4),(12,4),(12,11),(9,10),(8,12),(6,11),(5,12),(3,11)],'774235')
    d.line((4,5,4,9),fill='#b39059');d.line((11,5,11,9),fill='#b39059')
    d.line((6,8,9,5,10,7),fill='#b39059')
 elif kind=='rune_stone':
    P([(1,13),(4,11),(12,11),(15,13),(13,15),(2,15)],'565848')
    P([(4,13),(4,6),(6,2),(8,1),(10,2),(12,5),(12,13)],'686458')
    P([(9,3),(11,5),(11,12),(9,13)],'46493e')
    d.line([(6,10),(6,5),(9,5),(9,7),(6,7)],fill='#8eae72')
    d.point((8,9),fill='#8eae72')
 else:
    P([(1,11),(2,7),(8,4),(13,4),(15,7),(14,10),(7,13),(2,13)],'544435')
    P([(2,10),(3,7),(9,5),(13,5),(14,7),(12,9),(7,12),(3,12)],'667045')
    P([(10,5),(13,5),(14,7),(12,8),(10,7)],'aa9576')
    d.line((4,8,7,7,8,9,5,10),fill='#959261')
 return im
def brazier():
 b=Build('brazier');B=b.box
 b.mat('leg','41483d');b.mat('foot','383d34');b.mat('rim','555a4b');b.mat('rust','654d3c')
 b.mat('soot','2c302a');b.mat('cinder','373630','stone');b.mat('ash','514c43','stone')
 b.mat('coal','a14124','coal');b.mat('hot','ae4a24','coal');b.mat('pin','807662')
 for i,x in enumerate((-1,1)):
    for j,z in enumerate((-1,1)):
      X,Z=6.2*x,6.2*z
      B(f'flared foot {i}{j}',[X-1.33,0,Z-1.33],[X+1.33,.8,Z+1.33],'foot')
      B(f'bent leg {i}{j}',[X-1.06,.4,Z-.89],[X+.93,10.1,Z+.84],'leg',(-z*13,0,x*13))
      B(f'leg join {i}{j}',[x*5.2-.84,5.2,z*5.2-.85],[x*5.2+.84,6.66,z*5.2+.85],'rim')
 for n,p in enumerate(((-5.6,5.6),(-5.6,-5.6),(5.6,5.6),(5.6,-5.6))):
    X,Z=p;B(f'corner clasp {n}',[X-.52,11.1,Z-.52],[X+.52,15.1,Z+.52],'rim')
 B('firepot base',(-4.7,8.55,-4.7),(4.7,9.65,4.7),'soot')
 B('sloping bowl lower',(-5.35,9.45,-5.35),(5.35,10.5,5.35),'leg')
 B('sloping bowl upper',(-6.13,10.3,-6.13),(6.13,11.6,6.13),'soot')
 B('ash bed',(-5.4,11.2,-5.4),(5.4,11.67,5.4),'ash')
 for i,(a,c) in enumerate([((-6.55,11.41,-6.5),(6.55,13.75,-5.20)),((-6.55,11.41,5.20),(6.55,13.75,6.5)),((-6.55,11.41,-5.21),(-5.20,13.75,5.21)),((5.20,11.41,-5.21),(6.55,13.75,5.21))]):
    B(f'forged bowl wall {i}',a,c,'leg')
    aa=(a[0]-.1,13.48,a[2]-.1);cc=(c[0]+.1,14.26,c[2]+.1)
    B(f'heavy rolled lip {i}',aa,cc,'rim')
 for s in (-1,1):
   for x in (-4,-2,0,2,4):
    za,zb=sorted((s*6.48,s*6.79));B(f'rivets {s} {x}',(x-.22,12.03,za),(x+.22,12.53,zb),'pin')
   for z in (-3,0,3):
    xa,xb=sorted((s*6.48,s*6.78));B(f'side bolts {s} {z}',(xa,12.09,z-.23),(xb,12.56,z+.23),'rust')
 for i,(x,z,dx,dz,h) in enumerate([(-3.56,-2.4,1.1,1.45,1.25),(-1.15,-2.66,1.25,1.4,.85),(1.33,-2.1,1.21,1.03,1.3),(3.55,-2.51,1.13,1.34,1.25),(-3.46,.46,1.47,1.22,1.5),(-.64,.34,1.54,1.39,1.68),(2.05,.22,1.23,1.28,1.4),(3.58,1.89,1.1,1.2,.9),(-3.1,3.0,1.1,1.25,.9),(-.86,3.25,1.24,1.0,1.14),(1.71,2.5,1.42,1.25,1.0)]):
    B(f'charcoal chunk {i}',(x-dx,11.58,z-dz),(x+dx,11.58+h,z+dz),'cinder' if i%2 else 'soot',(0,((i*19)%33)-16,0))
    if i in (0,2,4,5,6,8,10):
      B(f'ember seam {i}',(x-dx*.54,11.58+h-.12,z-dz*.46),(x+dx*.47,11.58+h+.016,z+dz*.35),'hot' if i in (5,10) else 'coal',(0,((i*19)%33)-16,0),glow=True)
 b.write(icon('brazier'))

def flag():
 b=Build('banner_pole');B=b.box
 b.mat('stone','575345','stone');b.mat('stone2','666052','stone')
 b.mat('oak','6f482e','wood');b.mat('oak2','805238','wood');b.mat('iron','42473c')
 b.mat('iron2','656957');b.mat('rust','68523a');b.mat('cloth','753c31','cloth');b.mat('cloth2','63372d','cloth');b.mat('trim','8a6941','cloth')
 b.mat('mark','773e32','cloth','pick');b.mat('thread','a88956')
 B('plinth long',(-5.3,0,-4.33),(5.3,1.65,4.33),'stone')
 B('plinth feet',(-4.23,0,-5.07),(4.23,1.67,5.07),'stone2')
 B('plinth shoulder',(-4.3,1.57,-4.13),(4.21,3.81,4.18),'stone2')
 B('post iron shoe',(-1.81,3.47,-1.74),(1.82,5.5,1.75),'iron')
 B('old-growth post',(-1.28,4.2,-1.25),(1.31,52.2,1.25),'oak',override={'north':'oak2'})
 B('raised splice',(-1.38,21.8,.63),(-1.13,27.7,1.34),'oak2')
 for i,y in enumerate((6.9,24.1,36.8,49.8)):
    B(f'forged collar {i}',(-1.54,y,-1.53),(1.56,y+.96,1.55),'iron')
    for s in (-1,1):
      a,c=sorted((s*1.46,s*1.77));B(f'pin {i} {s}',(-.22,y+.27,a),(.29,y+.68,c),'iron2')
 B('crossbar',(-7.85,47.9,-1),(7.85,49.28,.91),'oak')
 B('bar stay left',(-2.62,42.8,-.65),(-1.52,49.1,.63),'iron',(0,0,-22))
 B('bar stay right',(1.52,42.8,-.65),(2.62,49.1,.63),'iron',(0,0,22))
 for s in (-1,1):
    a,c=sorted((s*7.17,s*8.14));B(f'bar capped {s}',(a,47.62,-1.21),(c,49.51,1.07),'iron2')
 B('flag finial square',(-1.25,52.04,-1.22),(1.26,54.19,1.23),'iron')
 B('flag finial upper',(-.77,54.1,-.71),(.79,56.68,.73),'iron2')
 B('flag finial tip',(-.4,56.58,-.34),(.39,58.2,.35),'iron')
 for i,x in enumerate((-5.9,-3.2,0,3.2,5.9)):
    B(f'thread loop {i}',(x-.4,45.4,-.96),(x+.38,49.15,.18),'trim')
 B('weathered leather canvas',(-6.52,29.1,-.69),(6.52,46.5,-.08),'cloth')
 B('border left',(-6.52,28.55,-.76),(-5.86,46.47,.026),'trim')
 B('border right',(5.86,29.01,-.76),(6.52,46.46,.026),'trim')
 B('strengthened top hem',(-6.52,45.6,-.74),(6.53,46.56,.01),'cloth2')
 B('blazon front and back',(-4.55,33.1,-.76),(4.55,43.7,.015),'mark',override={'east':'cloth','west':'cloth','up':'cloth','down':'cloth'})
 for i,(x,lb,ub,h) in enumerate([(-6.52,-5.47,29.25,26.56),(-5.47,-3.7,29.4,25.6),(-3.7,-1.7,29.55,27.6),(-1.7,0,29.42,28.3),(0,1.75,29.42,26.45),(1.75,4.1,29.41,25.43),(4.1,6.52,29.37,27.55)]):
    B(f'torn cloth tail {i}',(x,h,-.675),(lb,ub,-.092),'cloth2' if i%3==0 else 'cloth')
 for i in range(6):
    x=-4.8+1.75*i
    B(f'hand stitch {i}',(x,45.65,-.782),(x+.3,45.98,-.734),'thread')
 b.write(icon('banner_pole'))

def rune():
 b=Build('rune_stone');B=b.box
 b.mat('base','5b5b4b','stone');b.mat('stone','666358','stone')
 b.mat('fleck','766e5e','stone');b.mat('shadow','464b40','stone');b.mat('moss','50563c','stone')
 b.mat('low','47573e','stone');b.mat('rune','819568');b.mat('rune_glow','a3bf7d')
 B('step foundation',(-6.9,0,-6.6),(6.9,1.7,6.45),'base')
 B('step broken layer',(-5.8,1.55,-5.6),(5.75,3.43,5.74),'stone')
 B('step upper',(-4.8,3.22,-4.59),(4.7,5.75,4.76),'shadow')
 B('altar chips northwest',(-7.1,.05,-4.63),(-5.27,1.25,-2.03),'moss')
 B('altar chips southeast',(6.2,.02,1.85),(8.06,1.4,4.4),'moss')
 B('pillar lower wedge',(-4.21,5.4,-3.64),(4.09,13.9,3.57),'stone')
 B('pillar main',(-3.75,13.85,-3.55),(3.76,22.8,3.38),'stone',override={'south':'fleck','east':'shadow'})
 B('pillar upper taper',(-3.14,22.57,-3.24),(3.12,30.4,3.04),'stone')
 B('crown left',(-2.93,29.98,-2.78),(1.98,33.49,2.77),'fleck')
 B('crown jagged tip',(-2.09,32.83,-1.64),(.68,36.17,1.64),'stone')
 B('fault on right',(3.8,8.2,-1.85),(4.79,12.51,.92),'shadow')
 B('shoulder fragment',(-4.23,16.66,-.59),(-3.68,19.77,1.75),'shadow')
 B('moss shelf',(-4.95,4.66,-3.48),(-3.81,7.15,-1.33),'moss')
 for s in (-1,1):
   depth={-1:(-3.665,-3.547),1:(3.365,3.45)}
   for i,(x,y,x1,y1) in enumerate([(-2.1,15,-1.46,21.9),(-1.6,21.08,1.55,21.9),(1.03,18.65,1.55,21.33),(-1.45,18.42,1.2,19.15),(.14,16.01,.89,16.72),(1.08,15,1.89,15.73)]):
     a,c=depth[s];B(f'carved trench {s} {i}',(x-.13,y-.13,a),(x1+.13,y1+.13,c),'low')
     if i<4:
       za,zb=(a-.026,a+.015) if s<0 else (c-.015,c+.026)
       B(f'old green inlay {s} {i}',(x,y,za),(x1,y1,zb),'rune')
   # keep only a tiny fleck luminous so the rune is legible without saturating the scene
   a,c=depth[s];za,zb=(a-.029,a+.007) if s<0 else (c-.007,c+.029)
   B(f'weak rune light {s}',(.18,16.13,za),(.77,16.59,zb),'rune_glow',glow=True)
 b.write(icon('rune_stone'))

def roll():
 b=Build('bedroll');B=b.box
 b.mat('hide','624b37','cloth');b.mat('hide2','806447','cloth')
 b.mat('mat','726346','cloth');b.mat('tuft','817555','cloth')
 b.mat('blanket','586544','cloth');b.mat('blanket2','697450','cloth')
 b.mat('trim','9a8b62','cloth');b.mat('pillow','a49373','cloth');b.mat('pillow_dark','796b54','cloth')
 b.mat('buckle','6b6d5c')
 B('hide bottom',(-7.1,.05,-11.8),(7.1,.7,11.8),'hide')
 B('rough bedding',(-6.8,.67,-11.35),(6.81,1.55,11.24),'mat')
 B('soft moss blanket',(-6.62,1.35,-5.6),(6.45,2.26,10.98),'blanket')
 B('blanket top loose fold',(-6.55,2.13,-6.02),(6.46,2.73,-4.1),'blanket2')
 B('left draped edge',(-6.88,.9,-4.17),(-5.94,2.15,10.74),'blanket')
 B('right draped edge',(5.83,.9,-4.16),(6.82,2.19,10.48),'blanket2')
 B('stitched foot hem',(-6.69,1.38,9.51),(6.53,2.32,10.82),'trim')
 B('headrest flat',(-4.66,1.37,-10.55),(4.65,2.25,-6.76),'pillow_dark')
 B('stuffed pillow',(-4.05,2.03,-10.03),(4.03,3.09,-7.06),'pillow')
 B('pillow seam',(-3.85,2.05,-7.12),(3.86,2.7,-6.65),'trim')
 for i,x in enumerate((-4.25,4.17)):
   B(f'old packing strap {i}',(x-.24,.68,10.79),(x+.32,2.67,11.32),'hide2')
   B(f'strap buckle {i}',(x-.48,1.73,11.14),(x+.56,2.53,11.54),'buckle')
 for i,z in enumerate(range(-10,11,2)):
   for s in (-1,1):
     xa,xb=sorted((s*6.84,s*(7.61+(i%3)*.16)))
     B(f'sewn fringe {s} {i}',(xa,.24,z-.36),(xb,.74,z+.33),'hide2' if i%3 else 'tuft')
 for i,x in enumerate(range(-5,6,2)):
   B(f'blanket repair stitches {i}',(x,2.22,6.05),(x+.74,2.34,6.33),'trim')
 b.write(icon('bedroll'))
if __name__=='__main__':
 brazier();flag();rune();roll()
