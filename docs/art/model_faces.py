"""Remove competing coplanar quads in axis-aligned Minecraft JSON elements."""
import argparse
import json
from pathlib import Path

# (normal axis, positive normal, u axis and reversal, v axis and reversal)
FACES={'west':(0,False,2,False,1,True), 'east':(0,True,2,True,1,True),
       'down':(1,False,0,False,2,True), 'up':(1,True,0,False,2,False),
       'north':(2,False,0,True,1,True), 'south':(2,True,0,False,1,True)}
ROOT=Path(__file__).resolve().parents[2]/'src/main/resources/assets/necrocraft/models/block'
LEGACY=('lair_spider_idol','lair_torch','lair_wall_torch')


def rectangle(e,u,v):
    a,b=e['from'],e['to']
    return a[u],a[v],b[u],b[v]


def intersection(a,b):
    r=max(a[0],b[0]),max(a[1],b[1]),min(a[2],b[2]),min(a[3],b[3])
    return r if r[0]<r[2] and r[1]<r[3] else None


def subtract(a,b):
    r=intersection(a,b)
    if r is None: return [a]
    x,y,X,Y=a; u,v,U,V=r
    return [p for p in ((x,y,u,Y),(U,y,X,Y),(u,y,U,v),(u,V,U,Y)) if p[0]<p[2] and p[1]<p[3]]


def default_uv(e,face):
    _,_,u,ur,v,vr=FACES[face]
    x,y,X,Y=rectangle(e,u,v)
    return [16-X if ur else x,16-Y if vr else y,16-x if ur else X,16-y if vr else Y]


def crop_face(e,face,p):
    _,_,u,ur,v,vr=FACES[face]
    a,b=e['from'].copy(),e['to'].copy()
    a[u],a[v],b[u],b[v]=p
    old=e['faces'][face]; uv=old.get('uv',default_uv(e,face))
    x,y,X,Y=rectangle(e,u,v); l,t,r,d=p
    f,g=(l-x)/(X-x),(r-x)/(X-x); h,i=(t-y)/(Y-y),(d-y)/(Y-y)
    if ur: f,g=1-g,1-f
    if vr: h,i=1-i,1-h
    U,V=uv[2]-uv[0],uv[3]-uv[1]
    result=[uv[0]+U*f,uv[1]+V*h,uv[0]+U*g,uv[1]+V*i]
    return {**e,'from':a,'to':b,'faces':{face:{**old,'uv':[round(j,7) for j in result]}}}


def face_planes(elements):
    planes={}
    for i,e in enumerate(elements):
        if 'rotation' in e: continue
        for side in e['faces']:
            axis,positive,u,_,v,_=FACES[side]
            key=side,e['to' if positive else 'from'][axis]
            planes.setdefault(key,[]).append((i,rectangle(e,u,v)))
    return planes


def clean_faces(model):
    elements=model.get('elements',[]); clipped={}
    for (side,_),group in face_planes(elements).items():
        # Later elements are the details laid over earlier base elements.
        for k,(i,rect) in enumerate(group):
            pieces=[rect]
            for _,other in group[k+1:]:
                pieces=[r for p in pieces for r in subtract(p,other)]
            if pieces!=[rect]:
                if elements[i]['faces'][side].get('rotation',0): raise ValueError(f'Rotated UV needs manual clipping: {side}')
                clipped[i,side]=[crop_face(elements[i],side,part) for part in pieces]
    if not clipped: return model
    out=[]
    for i,e in enumerate(elements):
        keep={side:f for side,f in e['faces'].items() if (i,side) not in clipped}
        if keep: out.append({**e,'faces':keep})
        for side in e['faces']: out.extend(clipped.get((i,side),()))
    return {**model,'elements':out}


def overlap_count(model):
    return sum(bool(intersection(a,b)) for group in face_planes(model.get('elements',[])).values()
               for k,(_,a) in enumerate(group) for _,b in group[k+1:])


if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--fix-legacy',action='store_true',help='repair hand-authored original lair models')
    args=parser.parse_args()
    if args.fix_legacy:
        for name in LEGACY:
            path=ROOT/f'{name}.json'; original=json.loads(path.read_text()); fixed=clean_faces(original)
            if fixed!=original: path.write_text(json.dumps(fixed,separators=(',',':'))+'\n')
    paths=sorted(p for p in ROOT.glob('*.json') if p.stem.startswith(('grey_','lair_','plague_')))
    failures={p.stem:n for p in paths if (n:=overlap_count(json.loads(p.read_bytes())))}
    if failures: raise SystemExit(f'Overlapping axis-aligned faces: {failures}')
    print(f'{len(paths)} dungeon models: no overlapping axis-aligned faces with the same normal')
