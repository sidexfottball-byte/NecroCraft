"""Bake the five old captive/bone props with 128px textures, preserving stock rigs.

Usage: python bake_cages.py [--base path/to/vanilla-checkout] [--out path/to/staging]
Dependencies: Pillow and NumPy. The source checkout is read-only; don't run the
legacy global exporter over these resources after applying.
"""
import argparse,base64,copy,gzip,io,json,math,uuid
from pathlib import Path
import numpy as np
from PIL import Image,ImageDraw
KINDS={'hanging':'lair','bones':'lair','cage':'camp','skulls':'camp','pen':'camp'}
HUNG={'hanging','cage','skulls'}
FACES=('north','east','south','west','up','down')
# Dark, forged metal and weathered oak match the updated lamp/cart. Texture
# patterns use a few large marks, rather than moving pixel-noise in the game.
PAL={
    'bone':('#b6ad8d','#ccc3a2','#8d866e'),
    'bone_dark':('#9c997d','#b2ad90','#777661'),
    'bone_light':('#c3b797','#d7c9a9','#9f9376'),
    'crown':('#bcb18f','#d1c4a3','#8b8369'),
    'tooth':('#cebf9f','#dfd0b0','#a7997e'),
    'void':('#312b23','#413629','#231e17'),
    'iron':('#55584e','#777968','#3c423a'),
    'iron_dark':('#3f443e','#5d6357','#282d29'),
    'stud':('#807a66','#a29b80','#5d5e50'),
    'wood_v':('#72513a','#8a664c','#52392b'),
    'wood_h':('#7d583f','#947157','#553e31'),
    'end_grain':('#836346','#a5815b','#5a4431'),
    'rope':('#85704c','#a18b63','#5d5038'),
    'cloth':('#6e443a','#8a5b4c','#4e342e'),
    'cloth_dark':('#57433a','#71574b','#3b302a'),
    'gravel':('#554d3e','#746851','#38322a'),
    'stone':('#656358','#7d7869','#4a4940'),
    'moss':('#5d5f47','#76775a','#434936'),
    'leather':('#6d5340','#8a6c54','#4d3d32'),
    'brass':('#8d7854','#ab9569','#5c523d'),
}
def make_atlas(kind):
    tex=Image.new('RGBA',(128,128))
    d=ImageDraw.Draw(tex)
    uv={}
    for i,(name,(base,hi,lo)) in enumerate(PAL.items()):
        x=i%6*20+2;y=i//6*20+2
        d.rectangle((x-2,y-2,x+17,y+17),fill=base)
        uv[name]=[x,y,x+16,y+16]
        rect=lambda a,b,c,e,col:d.rectangle((x+a,y+b,x+c,y+e),fill=col)
        line=lambda points,col:d.line([(x+a,y+b) for a,b in points],fill=col,width=1)
        if name.startswith('wood'):
            for row,a,b,c in [(1,0,8,hi),(3,2,12,lo),(6,6,15,hi),(8,1,5,lo),(9,5,13,lo),(11,0,6,hi),(13,7,15,lo),(15,1,12,lo)]:
                line([(row,a),(row,b)] if name.endswith('v') else [(a,row),(b,row)],c)
            # relief stripe and split knots
            if name.endswith('v'):
                line([(10,2),(9,5),(10,7),(10,11)],lo);line([(11,5),(11,9)],hi)
            else:
                line([(2,10),(5,9),(7,10),(11,10)],lo);line([(5,11),(9,11)],hi)
        elif name=='end_grain':
            for a,b,c,e,k in [(0,0,15,15,lo),(2,2,13,13,hi),(4,3,12,12,lo),(6,5,10,10,hi),(7,7,8,9,lo)]:
                d.rectangle((x+a,y+b,x+c,y+e),outline=k)
        elif name.startswith('iron') or name in ('stud','brass'):
            rect(0,0,15,0,hi);rect(0,15,15,15,lo)
            rect(0,1,1,7,hi);rect(13,9,15,14,lo);line([(7,1),(9,1)],base)
            line([(3,7),(5,7),(7,6),(8,6)],hi);rect(1,10,3,12,'#675340' if name=='iron' else lo)
            line([(8,13),(10,13)],lo);rect(10,3,11,4,lo)
        elif name in ('bone','bone_dark','bone_light','crown','tooth'):
            rect(0,0,15,1,hi);rect(0,14,15,15,lo)
            rect(0,2,2,7,hi);rect(13,8,15,13,lo)
            if name=='crown':
                line([(3,1),(3,4),(5,4),(5,8),(7,10)],lo)
                line([(5,8),(3,10),(3,12)],lo);line([(10,5),(11,5),(11,7)],hi)
                rect(10,11,12,12,lo)
            elif name!='tooth':
                line([(6,4),(6,9),(7,10)],hi);line([(10,9),(11,9),(11,12)],lo)
        elif name=='rope':
            for q in range(-12,20,4):
                for v in range(16):
                    u=q+v//2
                    if 0<=u<16:d.point((x+u,y+v),fill=lo)
                    if 0<=u+1<16:d.point((x+u+1,y+v),fill=hi)
        elif name.startswith('cloth') or name=='leather':
            rect(0,0,1,15,lo);rect(14,0,15,15,lo);rect(4,1,5,11,hi)
            for j in range(1,15,3):rect(j,1,j+1,1,hi)
            line([(10,4),(10,9),(9,13)],lo);rect(6,13,9,14,lo)
        elif name in ('gravel','stone','moss'):
            for a,b,c,e,col in [(1,2,4,3,hi),(0,3,2,5,hi),(5,5,8,8,lo),(7,8,10,9,lo),(12,1,15,4,lo),(12,11,15,15,lo),(4,12,6,14,hi),(0,10,2,12,lo),(10,8,11,9,hi)]:
                rect(a,b,c,e,col)
        elif name=='void':
            rect(0,0,15,1,hi);rect(0,14,15,15,lo)
    return tex,uv

def turned(p,o,r):
    a=[x-y for x,y in zip(p,o)]
    for i,d in enumerate(r):
        p1,p2=(i+1)%3,(i+2)%3
        c,s=math.cos(math.radians(d)),math.sin(math.radians(d))
        a[p1],a[p2]=a[p1]*c-a[p2]*s,a[p1]*s+a[p2]*c
    return [x+y for x,y in zip(a,o)]

def vertices(e):
    x1,y1,z1=e['from'];x2,y2,z2=e['to']
    f=[[(x2,y2,z1),(x1,y2,z1),(x1,y1,z1),(x2,y1,z1)],[(x2,y2,z2),(x2,y2,z1),(x2,y1,z1),(x2,y1,z2)],
       [(x1,y2,z2),(x2,y2,z2),(x2,y1,z2),(x1,y1,z2)],[(x1,y2,z1),(x1,y2,z2),(x1,y1,z2),(x1,y1,z1)],
       [(x1,y2,z1),(x2,y2,z1),(x2,y2,z2),(x1,y2,z2)],[(x1,y1,z2),(x2,y1,z2),(x2,y1,z1),(x1,y1,z1)]]
    o=e['origin'];r=e['rotation']
    if any(r):f=[[turned(v,o,r) for v in side] for side in f]
    return f

def in_order(node,cubes):
    for c in node['children']:
        if isinstance(c,str):yield cubes[c]
        else:yield from in_order(c,cubes)

def walk(node):
    yield node
    for c in node['children']:
        if isinstance(c,dict):yield from walk(c)

def mesh(node,cubes):
    q=[]
    for idx in node['children']:
        if not isinstance(idx,str):continue
        e=cubes[idx]
        for side,pts in zip(FACES,vertices(e)):
            a,b,c,d=e['faces'][side]['uv']
            for p,(u,v) in zip(pts,[(a,b),(c,b),(c,d),(a,d)]):
                q.extend([*(round(v,3) for v in p),u/128,v/128])
    return q

def texture_mat(kind,e,i,face):
    m=e['name']; x,y,z=[b-a for a,b in zip(e['from'],e['to'])]
    if m=='bone':
        if x>5 and y>=4 and z>=5:return 'crown'
        if y>3*x and y>3*z:return 'bone_light' if i%4==0 else 'bone_dark'
        return ('bone','bone','bone_dark','bone_light')[i%4]
    if m=='wood':
        if y>2.5*x and y>2.5*z:return 'end_grain' if face in ('up','down') else 'wood_v'
        return 'wood_h'
    if m=='steel':
        return 'iron_dark' if y>=max(x,z)*3 else 'iron'
    if m=='black':return 'gravel' if kind=='bones' and x>10 else 'void'
    return {'tooth':'tooth','red':'cloth','red2':'cloth_dark','rope':'rope','gold':'brass',
            'leather':'leather','leather2':'leather'}.get(m,'stone')

def draw_icon(rig,tex,kind,sz=32):
    big=sz*4
    deg=math.radians(-32 if kind=='hanging' else 32);tilt=math.radians(17 if kind in HUNG else 26)
    ca,sa,cb,sb=math.cos(deg),math.sin(deg),math.cos(tilt),math.sin(tilt)
    def view(p):
        x,y,z=p
        xx=x*ca+z*sa;zz=-x*sa+z*ca
        return [-xx,y*cb+zz*sb,zz*cb-y*sb]
    allq=[]
    for idx,b in enumerate(rig['bones']):
        q=b['q']
        def transform(p):
            at=idx
            while at>=0:
                node=rig['bones'][at]
                p=turned(p,node['o'],node['r'])
                at=node['p']
            return p
        for f in range(0,len(q),20):
            p=[transform(q[u:u+3]) for u in range(f,f+20,5)]
            uvs=[q[u+3:u+5] for u in range(f,f+20,5)]
            n=-np.cross(np.subtract(p[1],p[0]),np.subtract(p[3],p[0]))
            v=np.linalg.norm(n)
            if v<1e-8: continue
            lit=.76+.24*max(-.5,min(1.,float(np.dot(n/v,[-.32,.8,-.5]))))
            allq.append((list(map(view,p)),uvs,lit))
    ps=[p for f,_,_ in allq for p in f]
    lo=np.min(ps,axis=0);hi=np.max(ps,axis=0);ctr=(lo+hi)/2
    scale=(big-14)/max((hi-lo)[:2])
    out=np.zeros((big,big,4),dtype=np.uint8);depth=np.full((big,big),np.inf)
    texture=np.array(tex)
    for ps,uvs,lit in allq:
        p=np.array(ps);p[:,:2]=(p[:,:2]-ctr[:2])*[scale,-scale]+big/2
        for ids in ([0,1,2],[0,2,3]):
            t=p[ids];xx0,yy0=np.maximum(0,np.floor(t.min(axis=0)[:2])).astype(int)
            xx1,yy1=np.minimum(big,np.ceil(t.max(axis=0)[:2])).astype(int)
            if xx1<=xx0 or yy1<=yy0:continue
            t0,t1,t2=t;a=t1-t0;b=t2-t0
            den=a[0]*b[1]-a[1]*b[0]
            if abs(den)<1e-9:continue
            yy,xx=np.mgrid[yy0:yy1,xx0:xx1];xx=xx+.5-t0[0];yy=yy+.5-t0[1]
            s=(xx*b[1]-yy*b[0])/den;f=(a[0]*yy-a[1]*xx)/den;d=t0[2]+s*a[2]+f*b[2]
            D=depth[yy0:yy1,xx0:xx1];valid=(s>=0)&(f>=0)&(s+f<=1)&(d<D)
            if not np.any(valid):continue
            a0,a1,a2=np.array(uvs)[ids]
            ua=np.clip(((a0+np.stack([s[valid],f[valid]],axis=1)@np.array([a1-a0,a2-a0]))*128).astype(int),0,127)
            rgb=texture[ua[:,1],ua[:,0]].astype(float);rgb[:,:3]*=lit
            Z=out[yy0:yy1,xx0:xx1];Z[valid]=rgb.astype(np.uint8);D[valid]=d[valid]
    return Image.fromarray(out,'RGBA').resize((sz,sz),Image.Resampling.LANCZOS)

def add_details(kind,nodes,cubes,uv):
    def add(owner,name,mat,a,b,r=(0,0,0),origin=None):
        node=nodes[owner];ident=str(uuid.uuid5(uuid.NAMESPACE_URL,'necrocraft/old-props/'+kind+'/'+name))
        e=dict(name=name,uuid=ident,type='cube',box_uv=False,from_=list(a),to=list(b),origin=list(origin or [(x+y)/2 for x,y in zip(a,b)]),rotation=list(r),
               faces={f:dict(uv=uv[mat],texture=0) for f in FACES})
        e['from']=e.pop('from_');cubes[ident]=e;node['children'].append(ident)
    if kind=='hanging':
        h='hanging_body'
        # Each wrap and knot belongs to the bone it moves with, never to the fixed hook.
        add(h,'wrist manacle','iron_dark',[-1.06,-11.06,-1.05],[1.03,-9.58,1.05])
        add(h,'manacle rivet','stud',[-.34,-10.68,-1.26],[.29,-9.94,-1.02])
        add(h,'wrist trailing cord','rope',[-1.31,-16.1,-.68],[-.65,-9.75,-.22],(0,0,-11))
        add(h,'torn belt','leather',[1.45,-32.68,-1.54],[7.68,-31.72,1.57])
        add(h,'belt hanging fabric','cloth_dark',[2.7,-37.2,-1.55],[4.65,-32.45,-1.15],(0,0,10))
        add(h,'belt short tab','cloth',[4.55,-35.5,-1.55],[5.61,-32.64,-1.15],(0,0,-4))
        add('hanging_arm','arm wrap','rope',[8.19,-28.87,-.64],[9.47,-27.79,.64])
    if kind=='bones':
        # Break the smooth outline with little flat stones; no usable area is enlarged.
        for n,(x,z,y,w,l,r,mat) in enumerate([(-7.6,-5.8,.41,1.15,1.15,16,'stone'),(7.6,6.1,.48,1.03,1.4,-11,'moss'),
            (-7.1,5.7,.50,1.42,1.1,-14,'stone'),(5.1,-5.3,.39,1.2,1.2,24,'gravel'),(.7,-6.45,.58,1.04,.8,-15,'stone'),
            (8.05,-2.9,.38,.75,1.19,19,'moss'),(-4.5,6.46,.4,1.1,.75,-8,'gravel')]):
            add(kind,f'scree {n}',mat,[x-w,.18,z-l],[x+w,y,z+l],(0,r,0))
        add(kind,'discarded hide strap','leather',[-1.5,.36,-5.9],[3.4,.58,-4.94],(0,-14,0))
        add(kind,'strap iron buckle','iron_dark',[2.36,.49,-5.48],[3.62,.70,-4.51],(0,-14,0))
    if kind=='cage':
        b='cage_body'
        # Mounts on the original timbers; dimensions and sway are unchanged by design.
        for s in (-1,1):
            xx=s*6.58
            for h in (-36.8,-16.2):
                add(b,f'front rim strap {s} {h}','iron_dark',[xx-.52,h,-8.07],[xx+.56,h+3.5,-7.58])
                add(b,f'rim strap peen {s} {h}','stud',[xx-.23,h+.51,-8.27],[xx+.26,h+.98,-8.04])
                add(b,f'rear rim strap {s} {h}','iron_dark',[xx-.52,h,7.59],[xx+.56,h+3.5,8.08])
        add(b,'latch plate','iron',[-2.65,-25,-8.18],[-1.1,-22.7,-7.22])
        add(b,'latch notch','void',[-2.12,-24.38,-8.24],[-1.68,-23.2,-8.15])
        add(b,'cracked lower timber lip','wood_h',[-4.6,-38.75,-8.12],[3.8,-38,-7.75])
        add(b,'upper chain clevis','iron_dark',[-1.65,-12.05,-.86],[1.64,-10.91,.87])
    if kind=='skulls':
        b='skulls_body'
        add(b,'knotted cord shoulder','rope',[-.62,-5.18,-.62],[.62,-3.66,.62])
        for i,y in enumerate((-12.6,-22,-33.15)):
            add(b,f'separator knot {i}','rope',[-.8,y-.9,-.7],[.78,y+.65,.69],(0,22+i*15,0))
        add(b,'split cloth tail','cloth_dark',[-1.22,-39.7,-.33],[-.35,-34.5,.15],(0,0,8))
        add(b,'small iron hanger','iron_dark',[-.9,-4.45,-.44],[.9,-3.7,.45])
    if kind=='pen':
        # Every added piece is within the exact original external occupied box.
        for y in (3.0,24.2):
            for s in (-1,1):
                x=s*9.6
                add(kind,f'corner nail band {s} {y}','iron_dark',[x-1.0,y,-10.8],[x+1.0,y+1.5,-9.05])
                for xp in (x-.52,x+.52):
                    add(kind,f'corner nail {xp} {y}','stud',[xp-.16,y+.45,-11.02],[xp+.18,y+.84,-10.8])
        for s in (-1,1):
            z=s*10.0
            add(kind,f'floor broad oak slat {s}','wood_h',[-8.8,2.4,z-.36],[8.8,2.72,z+.36])
            add(kind,f'ceiling beam heel {s}','iron_dark',[-8.8,26.5,z-.32],[8.8,27.15,z+.32])
        for x in (-1.62,1.62):
            add(kind,f'lock plate nail {x}','stud',[x-.16,15.7,-11.72],[x+.16,16.02,-11.58])
        add(kind,'pressed lock escutcheon','iron_dark',[-.93,12.84,-11.72],[.93,16.03,-11.58])
        # Lay a worn cloth inside the cell; leave the prisoner volume and front bars unobstructed.
        add(kind,'prison mat','cloth_dark',[-8.75,2.44,4.15],[-4.02,2.59,8.68],(0,-3,0))

def xyz(q):return [q[i:i+3] for i in range(0,len(q),5)]
def bounds(rig):
    pts=[]
    for i,b in enumerate(rig['bones']):
        for p in xyz(b['q']):
            at=i
            while at>=0:
                n=rig['bones'][at];p=turned(p,n['o'],n['r']);at=n['p']
            pts.append(p)
    return [list(np.min(pts,axis=0)),list(np.max(pts,axis=0))]

def build(kind,base,out):
    suffix=KINDS[kind];source=json.loads((base/f'models/blockbench/goblin_{suffix}.bbmodel').read_text())
    original={e['uuid']:e for e in source['elements']}
    root=copy.deepcopy(next(r for r in source['outliner'] if r['name']==kind))
    oldAsset=base/'src/main/resources/assets/necrocraft'
    file='goblin_prop_'+kind
    with gzip.open(oldAsset/f'models/entity/{file}.json.gz') as f:oldRig=json.load(f)
    shift=root['origin'][:];shift[1]=shift[1] if kind in HUNG else 0
    def shifted(v):return [round(a-b,5) for a,b in zip(v,shift)]
    root['rotation']=[0,0,0]
    nodes={n['name']:n for n in walk(root)}
    for n in nodes.values():n['origin']=shifted(n['origin'])
    tex,uv=make_atlas(kind)
    cubes={}
    order=[]
    for i,e in enumerate(in_order(root,original)):
        e=copy.deepcopy(e)
        for face in FACES:
            e['faces'][face]['uv']=uv[texture_mat(kind,e,i,face)]
        e['name']=f'{e["name"]} detail {i+1:02}'
        for key in ('from','to','origin'):e[key]=shifted(e[key])
        cubes[e['uuid']]=e;order.append(e['uuid'])
    before={n['name']:mesh(n,cubes) for n in nodes.values()}
    def check(old):
        expected=xyz(old['q']);actual=xyz(before[old['n']])
        assert len(expected)==len(actual),(kind,old['n'],len(expected),len(actual))
        assert all(abs(c-d)<.0011 for a,b in zip(expected,actual) for c,d in zip(a,b)),(kind,old['n'])
    for b in oldRig['bones']:check(b)
    add_details(kind,nodes,cubes,uv)
    rig=copy.deepcopy(oldRig)
    for b in rig['bones']:
        n=nodes[b['n']]
        assert n['origin']==b['o'] and n['rotation']==b['r'],(kind,b,n)
        b['q']=mesh(n,cubes)
    assert rig['anims']==oldRig['anims']
    a,b=bounds(oldRig),bounds(rig)
    if kind=='pen':
        assert np.allclose(a,b,atol=1e-8),(a,b)
    if kind in HUNG:
        assert rig['bones'][0]['o']==[0,0,0] and b[1][1]<=1e-8,(kind,b)
    img=io.BytesIO();tex.save(img,'PNG');png=img.getvalue()
    alist=[]
    for anim in source.get('animations',[]):
        if anim['name'] not in rig['anims']:continue
        anim=copy.deepcopy(anim)
        anim['animators']={k:v for k,v in anim['animators'].items() if k in {n['uuid'] for n in nodes.values()}}
        alist.append(anim)
    texture=copy.deepcopy(source['textures'][0])
    texture.update(path='',name=file+'.png',internal=True,saved=True,
        source='data:image/png;base64,'+base64.b64encode(png).decode(),width=128,height=128,uv_width=128,uv_height=128)
    model=dict(meta=dict(format_version='4.10',model_format='free',box_uv=False),name=file,
        resolution=dict(width=128,height=128),outliner=[root],elements=list(cubes.values()),textures=[texture],animations=alist,
        concept=dict(glow=[]))
    def put(relative,blob):
        p=out/relative;p.parent.mkdir(parents=True,exist_ok=True);p.write_bytes(blob)
    compact=lambda obj:json.dumps(obj,ensure_ascii=False,separators=(',',':')).encode()
    put(f'models/blockbench/{file}.bbmodel',compact(model))
    put(f'assets/necrocraft/models/entity/{file}.json.gz',gzip.compress(compact(rig),mtime=0))
    put(f'assets/necrocraft/textures/entity/{file}.png',png)
    icon=draw_icon(rig,tex,kind);ib=io.BytesIO();icon.save(ib,'PNG')
    put(f'assets/necrocraft/textures/items/{file}.png',ib.getvalue())
    print(f'{kind}: {len(cubes)} cuboids, {sum(len(b["q"])//20 for b in rig["bones"])} faces, '
          f'{len(rig["anims"])} original clips, bounds {[[round(x,2) for x in z] for z in b]}')
def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument('--base',type=Path,default=Path(__file__).resolve().parents[1]/'base')
    p.add_argument('--out',type=Path,default=Path(__file__).resolve().parent)
    a=p.parse_args()
    for kind in KINDS:build(kind,a.base,a.out)
if __name__=='__main__':main()
