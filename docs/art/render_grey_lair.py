"""Offline detail sheet using the standard lair builder's export and baked fixture models."""
import csv, json, math
from functools import lru_cache
from pathlib import Path
from PIL import Image, ImageChops, ImageDraw, ImageEnhance, ImageFont
from model_faces import FACES, default_uv

project=Path(__file__).resolve().parents[2]; build=project/'build'
assets=project/'src/main/resources/assets/necrocraft'
rows=[(int(x),int(y),int(z),name,variant,int(meta)) for x,y,z,name,variant,meta
      in csv.reader((build/'grey-lair-layout.csv').open())]

def dot(a,b): return sum(x*y for x,y in zip(a,b))
def sub(a,b): return tuple(x-y for x,y in zip(a,b))
def unit(a): return tuple(x/math.sqrt(dot(a,a)) for x in a)
def cross(a,b): return (a[1]*b[2]-a[2]*b[1],a[2]*b[0]-a[0]*b[2],a[0]*b[1]-a[1]*b[0])

sides={'up':((7,6,2,3),(0,1,0)), 'down':((0,1,5,4),(0,-1,0)), 'north':((3,2,1,0),(0,0,-1)),
       'south':((6,7,4,5),(0,0,1)), 'east':((2,6,5,1),(1,0,0)), 'west':((7,3,0,4),(-1,0,0))}

@lru_cache(None)
def model(name,variant):
    info=json.loads((assets/'blockstates'/f'{name}.json').read_text())['variants']
    item=info.get(f'facing={variant}') or info.get(f'tile={variant}') or info['normal']
    mesh=json.loads((assets/'models/block'/(item['model'].split(':')[1]+'.json')).read_text())
    mats={k:Image.open(assets/'textures'/(v.split(':')[1]+'.png')).convert('RGBA') for k,v in mesh['textures'].items() if ':' in v}
    theta=math.radians(item.get('y',0)); s,c=math.sin(theta),math.cos(theta)
    def rotate(p,center=.5):
        x,y,z=p; return (center+(x-center)*c-(z-center)*s,y,center+(x-center)*s+(z-center)*c)
    out=[]
    for e in mesh['elements']:
        x,y,z=[t/16 for t in e['from']]; X,Y,Z=[t/16 for t in e['to']]
        pts=[(x,y,z),(X,y,z),(X,Y,z),(x,Y,z),(x,y,Z),(X,y,Z),(X,Y,Z),(x,Y,Z)]
        def part_rotate(p,normal=False):
            if 'rotation' not in e: return p
            data=e['rotation']; a='xyz'.index(data['axis']); i,j=(a+1)%3,(a+2)%3
            origin=[0,0,0] if normal else [t/16 for t in data['origin']]
            th=math.radians(data['angle']); C,S=math.cos(th),math.sin(th)
            q=list(p); u,v=p[i]-origin[i],p[j]-origin[j]
            q[i]=origin[i]+u*C-v*S; q[j]=origin[j]+u*S+v*C
            return q
        for face,prop in e['faces'].items():
            idx,n=sides[face]; tex=mats[prop['texture'][1:]]
            u,v,U,V=[t/16 for t in prop.get('uv',default_uv(e,face))]
            _,_,a,arev,b,brev=FACES[face]
            uv=tuple((U if ((pts[i][a]==e['to'][a]/16)!=arev) else u,
                      V if ((pts[i][b]==e['to'][b]/16)!=brev) else v) for i in idx)
            out.append((tuple(rotate(part_rotate(pts[i])) for i in idx),rotate(part_rotate(n,True),0),tex,uv))
    return out

stone={'stonebrick':('#675d54','#615a52','#656052','#5d564f'),'prismarine':('#5b6d65','#566962','#4f605b'),
       'cobblestone':('#696464',),'stained_hardened_clay':('#65546b',),'purpur_block':('#695e73',),
       'quartz_block':('#96918b',),'red_nether_brick':('#664b48',),'obsidian':('#33303d',),
       'gold_block':('#87744b',),'sea_lantern':('#a9c1bc',),'lair_lamp':('#c58c5a',)}

def panel(size, focus, camera, scale, support, fixtures):
    w,h=size; im=Image.new('RGBA',size,'#211d26'); d=ImageDraw.Draw(im)
    for y in range(h):
        k=y/h; d.line((0,y,w,y),fill=(int(32-9*k),int(29-9*k),int(39-8*k)))
    cam=unit(camera); right=unit((-cam[2],0,cam[0])); up=cross(right,cam)
    def proj(p):
        q=sub(p,focus); return w*.5+dot(q,right)*scale,h*.52-dot(q,up)*scale
    quads=[]
    def add(pts,n,tex=None,uv=None,color=None):
        if dot(n,cam)<=.00001: return
        pts2=[proj(p) for p in pts]
        if max(x for x,y in pts2)<0 or min(x for x,y in pts2)>=w or max(y for x,y in pts2)<0 or min(y for x,y in pts2)>=h: return
        quads.append((sum(dot(p,cam) for p in pts)/4,pts2,tex,uv,color,n))
    blocks={(x,y,z):(kind,meta) for x,y,z,kind,variant,meta in rows if support(x,y,z,kind) and kind not in ('web','lair_red_torch','spider_gate') and not kind.startswith('grey_')}
    for (x,y,z),(name,meta) in blocks.items():
        pal=stone.get(name,('#655b55',)); pts=[(x,y,z),(x+1,y,z),(x+1,y+1,z),(x,y+1,z),(x,y,z+1),(x+1,y,z+1),(x+1,y+1,z+1),(x,y+1,z+1)]
        for ids,n in sides.values():
            if (x+n[0],y+n[1],z+n[2]) in blocks: continue
            col=tuple(bytes.fromhex(pal[meta%len(pal)][1:])); ripple=.92+((x*43+y*67+z*13)%17)/100
            dim=max(.51, .91-math.dist((x+.5,y+.5,z+.5),focus)*.032)
            shade=(.95+n[1]*.19+n[2]*.08+n[0]*.05)*ripple*dim
            add(tuple(pts[i] for i in ids),n,color=tuple(min(255,int(c*shade)) for c in col))
    for x,y,z,name,var,_ in rows:
        if not name.startswith('grey_') or not fixtures(x,y,z,name): continue
        for pts,n,tex,uv in model(name,var):
            add(tuple((a+x,b+y,c+z) for a,b,c in pts),n,tex,uv)
    for _,pts,tex,uv,col,n in sorted(quads,key=lambda f:f[0]):
        if tex is None:
            d.polygon(pts,fill=col,outline=tuple(int(c*.83) for c in col)); continue
        px=max(0,math.floor(min(x for x,y in pts))); py=max(0,math.floor(min(y for x,y in pts)))
        sx=min(w,math.ceil(max(x for x,y in pts))); sy=min(h,math.ceil(max(y for x,y in pts)))
        if sx<=px or sy<=py: continue
        a,b,_,c=[(x-px,y-py) for x,y in pts]; dx,dy=sub(b,a); ex,ey=sub(c,a); det=dx*ey-ex*dy
        if abs(det)<.01: continue
        def coeff(t0,t1,t2,k):
            m=((t1-t0)*ey-(t2-t0)*dy)/det; p=((t2-t0)*dx-(t1-t0)*ex)/det
            return k*m,k*p,k*(t0-m*a[0]-p*a[1])
        u,v=zip(*(uv[i] for i in (0,1,3)))
        part=tex.transform((sx-px,sy-py),Image.Transform.AFFINE,coeff(*u,tex.width)+coeff(*v,tex.height),Image.Resampling.NEAREST)
        mask=Image.new('L',part.size); ImageDraw.Draw(mask).polygon([(x-px,y-py) for x,y in pts],fill=255)
        alpha=ImageChops.multiply(part.getchannel('A'),mask); shade=.78+.30*max(0,dot(n,unit((-.8,1,-.4))))
        rgb=ImageEnhance.Brightness(part.convert('RGB')).enhance(shade); rgb.putalpha(alpha)
        im.alpha_composite(rgb,(px,py))
    return im.convert('RGB')

husk=next((x,y,z) for x,y,z,n,v,m in rows if n=='grey_large_husk')
sail=next((x,y,z) for x,y,z,n,v,m in rows if n=='grey_web_sail')
crown=next((x,y,z) for x,y,z,n,v,m in rows if n=='grey_web_crown' and v=='4')
x,y,z=husk
im1=panel((438,426),(x+.54,y+.36,z+.5),(-1,.50,-.65),142,
          lambda a,b,c,n: abs(c-z)<5 and (b==0 or a>=x+2 and b<5),lambda a,b,c,n:n=='grey_large_husk')
x,y,z=sail
im2=panel((438,426),(x+.5,y+.8,z+.5),(-1,.07,-.20),104,
          lambda a,b,c,n: a>=x+1 and abs(c-z)<6 and y-3<=b<=y+4 or b==y+4 and a>=x-3 and abs(c-z)<5,
          lambda a,b,c,n:abs(c-z)<3 and abs(a-x)<2)
x,y,z=crown
im3=panel((438,426),(x+.5,y+.25,z+.5),(.30,-.69,-1),35,
          lambda a,b,c,n: c>=z+7 and b>=y-7 or b>=y+4 and c>=z-4,
          lambda a,b,c,n:abs(c-z)<6)
x,y,z=next((x,y,z) for x,y,z,n,v,m in rows if n=='grey_cage_lamp')
im4=panel((438,426),(x+.6,y-.05,z+.5),(-1,-.16,-.20),62,
          lambda a,b,c,n: abs(c-z)<6 and (a>=x+1 or b==y+1 and a>=x-2),
          lambda a,b,c,n:abs(c-z)<5 and abs(a-x)<2)

im=Image.new('RGB',(972,1182),'#15141c'); d=ImageDraw.Draw(im)
font=ImageFont.load_default
muted='#aaa6b5'; paper='#efdfc4'
d.text((35,23),'Логово Серого паука',font=font(size=45),fill=paper)
d.text((38,83),'NecroCraft 0.3.47  /  Офлайн-рендер по игровой геометрии',font=font(size=20),fill=muted)
for i,(render,title,caption) in enumerate(((im1,'Сброшенный панцирь','Две оболочки разного размера в боковых нишах'),
        (im2,'Паутина-парус','Каска и щит, застрявшие в нитях'),(im4,'Боковая ниша','Два подвесных кокона, каменный шип и фонарь'),
        (im3,'Паутинный венец','Узор из нитей над боевой площадкой'))):
    x=33+466*(i%2); y=125+522*(i//2)
    im.paste(render,(x,y)); d.rectangle((x,y,x+437,y+425),outline='#605260',width=2)
    d.text((x+1,y+442),title,font=font(size=27),fill=paper)
    d.text((x+1,y+484),caption,font=font(size=15),fill=muted)
im.save(build/'grey-spider-interior-0.3.47.png',optimize=True)
