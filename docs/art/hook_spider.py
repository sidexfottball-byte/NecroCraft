
"""Build the Hook Spider, faceted hook, and their game meshes."""
import argparse
import base64
import io
import json
import math
import random
import uuid
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

from shieldbearer_animation import export
from grey_spider_textures import weather


ROOT=Path(__file__).resolve().parents[2]
BODY=ROOT/"models/blockbench/hook_spider.bbmodel"
HOOK=ROOT/"models/blockbench/hook_spider_hook.bbmodel"
LENGTHS={"idle":40,"walk":24,"aim":9,"fire":14,"pull":52,"recover":10,"bite":19,"hurt":9,"death":20}
CURVES={
    # tick, body pitch, head pitch, mouth opening, body recoil, front leg lift
    "aim":[(0,0,0,0,0,0),(3,-3,-5,9,.35,4),(7,-6,-12,20,.84,10),(9,-5,-11,22,.95,11)],
    "fire":[(0,-5,-11,22,.95,11),(2,9,12,43,-.95,-12),(5,5,7,30,-.24,-3),(10,1,1,24,.02,3),(14,0,0,16,.20,0)],
    "pull":[(0,0,4,22,0,0),(4,-15,-7,28,1.6,15),(9,-10,-3,26,1.15,10),
            (15,-16,-7,30,1.95,15),(22,-12,-2,23,1.45,12),
            (28,-15,-5,25,1.85,14),(34,-11,-1,22,1.28,10),
            (42,-16,-6,26,1.92,15),(49,-9,-1,18,1.08,8),(52,-3,0,15,.2,2)],
    "recover":[(0,-3,0,15,.2,2),(4,5,0,7,.40,-4),(10,0,0,0,0,0)],
    "bite":[(0,0,0,0,0,0),(5,-10,-11,37,.9,12),(8,-9,-8,40,.35,10),
            (10,12,16,5,-1.62,-15),(13,6,8,2,-.68,-7),(19,0,0,0,0,0)],
    "hurt":[(0,0,0,0,0,0),(2,-9,-7,18,.80,12),(5,4,3,7,-.14,-4),(9,0,0,0,0,0)],
    "death":[(0,0,0,0,0,0),(5,-4,-7,25,.20,12),(12,4,11,30,.55,-22),(20,6,14,26,.55,-30)],
}

def curve(rows,tick):
    for left,right in zip(rows,rows[1:]):
        if tick<=right[0]:
            t=(tick-left[0])/(right[0]-left[0])
            return np.array(left[1:])+(np.array(right[1:])-left[1:])*t*t*(3-2*t)
    return rows[-1][1:]

def pose(clip,tick):
    cycle=math.tau*tick/LENGTHS[clip]
    dead=tick/LENGTHS[clip] if clip=="death" else 0
    body,head,jaw,recoil,lift=curve(CURVES[clip],tick) if clip in CURVES else (0,0,0,0,0)
    breath=.22*(1-math.cos(cycle)) if clip=="idle" else .18*(1-math.cos(2*cycle)) if clip=="walk" else 0
    anchored=max(0,lift/15) if clip=="pull" else 0
    result={
       "hook_spider":((body*.62,0,25*dead),(0,breath-2.7*dead-.55*anchored,recoil*.62)),
       "abdomen":((body*.70,0,-12*dead),(0,breath*.35,recoil*.25)),
       "head":((head,0,0),(0,0,recoil*.55)),
       "jaw":((-jaw*.45,0,0),(0,-jaw*.035,0)),
    }
    for side,sign in (("L",-1),("R",1)):
        result[side+"_fang"]=((-jaw*.44,sign*jaw*.37,-sign*jaw*.26),(0,0,0))
        for i in range(1,5):
            phase=cycle+math.pi*(i+(side=="L"))
            swing=math.sin(phase) if clip=="walk" else 0
            knee=max(0,math.cos(phase)) if clip=="walk" else 0
            brace=lift*(1 if i<=2 else .42)
            plant=anchored*(1 if i<=2 else -1)
            result[f"{side}_hip_{i}"]=(
                (brace-6*plant,sign*(17*swing+brace*.42+8*plant),sign*(9*knee-1.5*brace+32*dead)),(0,0,0))
            result[f"{side}_knee_{i}"]=((4*swing-brace+6*plant,0,sign*(-16*knee+15*dead+3*anchored)),(0,0,0))
            result[f"{side}_toe_{i}"]=((0,0,sign*(6*knee+9*dead)),(0,0,0))
    return result

def source(model, hook_model):
    atlas=Image.new("RGB",(64,64),(70,67,71))
    tiles={}
    specs=[
        ("slate",(106,102,107),False),("ridge",(131,124,128),True),
        ("dark",(80,77,82),False),("crag",(94,89,92),True),
        ("moss",(104,99,94),True),("joint",(58,55,59),False),
        ("limb",(92,86,90),True),("toe",(75,69,70),True),
        ("brow",(112,106,108),False),("head",(89,85,89),False),
        ("seam",(48,44,47),False),("fang",(106,99,95),False),
        ("eye",(242,239,229),False),("web",(177,171,161),False),
        ("leather",(57,37,35),False),("hook",(140,130,119),False)
    ]
    for n,(name,color,moss) in enumerate(specs):
        x,y=16*(n%4),16*(n//4)
        rng=random.Random(9217+71*n)
        tile=Image.new("RGB",(16,16),color)
        p=ImageDraw.Draw(tile)
        for j in range(56 if name!="eye" else 7):
            a,b=rng.randrange(16),rng.randrange(16)
            d=rng.choice((-17,-10,-6,5,9,15))
            rgb=tuple(max(0,min(255,c+d)) for c in color)
            p.rectangle((a,b,min(15,a+rng.randrange(3)),min(15,b+rng.randrange(3))),fill=rgb)
        if name not in ("eye","seam"):
            for ncr in range(2):
                start,yy=rng.randrange(3,14),rng.randrange(16)
                p.line(((start,yy),(start-1,min(15,yy+3)),(start+1,min(15,yy+5))),
                       fill=tuple(max(0,c-22) for c in color),width=1)
        if moss:
            for j in range(1):
                col=rng.choice((1,2,4,11,12,14))
                for row in range(rng.randrange(5,13)):
                    off=rng.choice((-1,0,0,1))
                    d=rng.randrange(-11,10)
                    paint=tuple(c+d for c in (102,106,65) if c+d>=0)
                    p.line(((col+off,row),(col+off+(1 if row<7 else 0),row)),fill=paint)
        atlas.paste(tile,(x,y))
        tiles[name]=[x+.10,y+.10,x+15.90,y+15.90]
    model.parent.mkdir(parents=True,exist_ok=True)
    texture=model.with_suffix(".png")
    atlas=weather(atlas,"hook_spider")
    atlas.save(texture)
    binary=io.BytesIO()
    atlas.save(binary,format="PNG")
    def uid(name):return str(uuid.uuid5(uuid.NAMESPACE_URL,"necrocraft/hook_spider/"+name))
    elems=[]
    def group(name,pivot,parent=None):
        data=dict(name=name,origin=list(pivot),rotation=[0,0,0],uuid=uid(name),
                  isOpen=parent is None,export=True,visibility=True,children=[])
        if parent is not None:parent["children"].append(data)
        return data
    def vec(arr):return [round(float(x),5) for x in arr]
    def cube(name,owner,center,size,mat,top=None,rotation=(0,0,0),glow=False):
        center=np.asarray(center,dtype=float);size=np.asarray(size,dtype=float)
        faces={side:dict(uv=tiles[top if side=="up" and top else mat],texture=0)
               for side in ("north","south","east","west","up","down")}
        data=dict(name=name,type="cube",uuid=uid(name),origin=vec(center),rotation=vec(rotation),
                  box_uv=False,autouv=0,shade=not glow,light_emission=15 if glow else 0,faces=faces,
                  visibility=True,export=True)
        data["from"]=vec(center-size/2);data["to"]=vec(center+size/2)
        elems.append(data)
        owner["children"].append(data["uuid"])
    def beam(name,owner,a,b,width,depth,mat,top=None):
        a,b=np.asarray(a,dtype=float),np.asarray(b,dtype=float)
        if b[1]<a[1]: a,b=b,a
        dx,dy,dz=b-a
        length=np.linalg.norm(b-a)
        cube(name,owner,(a+b)/2,(width,length+.19,depth),mat,top,
             (math.degrees(math.atan2(dz,dy)),0,-math.degrees(math.asin(dx/length))))


    root=group("hook_spider",(0,0,0))
    abdomen=group("abdomen",(0,8,3),root)
    head=group("head",(0,8,-8),root)
    jaw=group("jaw",(0,6,-11.5),head)

    cube("Black thorax",abdomen,(0,7.5,-1.0),(12.8,7.5,11.3),"joint","crag")
    cube("Tapered lower abdomen",abdomen,(0,8.0,6.65),(15.2,7.6,17.4),"dark","crag",(-5,0,0))
    cube("Stone shell base",abdomen,(0,11.1,5.75),(17,5.6,15.8),"crag","slate",(-6,0,0))
    cube("Ridge plate",abdomen,(0,14.4,6.6),(10.1,3.8,10.6),"slate","ridge",(-7,0,0))
    cube("Front plate",abdomen,(0,13.2,-.65),(11,3.4,5.5),"slate","ridge",(14,0,0))
    cube("Rear plate",abdomen,(0,11.4,13.3),(10.6,4.35,4.2),"dark","crag",(-16,0,0))
    for sign in (-1,1):
        a="L" if sign<0 else "R"
        cube(a+" Shoulder armor",abdomen,(sign*6.75,11.8,4.8),(4.4,5.1,9.7),"crag","ridge",(-4,0,-sign*14))
        cube(a+" Rear shoulder",abdomen,(sign*6.4,10.6,10.9),(3.1,4.05,5.4),"moss","slate",(8,sign*9,-sign*23))

    # Thin, real geometry drapes over the crest and both shoulder plates.
    strands=[
        [(-5.3,15.7,1.8),(-.8,16.9,4.4),(4.8,16.6,8.2),(7.7,14.1,11.6)],
        [(-7.3,13.5,11.5),(-4.3,16.0,8.9),(-.8,16.9,4.4),(3.1,15.55,1.25),(6.0,14.6,-1.3)],
        [(-1.6,16.0,11.7),(-4.3,16.0,8.9),(.8,17.05,7.1),(4.8,16.6,8.2),(7.9,13.8,4.8)],
        [(-8.1,12.0,5.6),(-6.3,14.6,4.9),(-.8,16.9,4.4),(4.0,16.0,5.3),(7.9,13.8,4.8)],
        [(-7.3,13.5,11.5),(-9.0,10.75,9.9),(-8.5,11.1,7.7),(-8.1,12.0,5.6)],
        [(7.9,13.8,4.8),(9.05,11.1,6.55),(8.75,11.5,8.7),(7.7,14.1,11.6)],
        [(-6.3,14.6,4.9),(-4.45,15.6,5.6),(-4.3,16.0,8.9)],
        [(4.0,16.0,5.3),(2.6,16.98,7.15),(4.8,16.6,8.2)],
    ]
    for j,path in enumerate(strands):
        for i,(a,b) in enumerate(zip(path,path[1:])):
            beam(f"Silk strand {j+1}.{i+1}",abdomen,a,b,.17 if j<4 else .125,.16,"web")

    cube("Head core",head,(0,8.15,-9.6),(8.85,5.65,7.3),"head","slate",(-4,0,0))
    cube("Heavier stone brow",head,(0,10.63,-11.0),(9.0,1.72,4.05),"brow","ridge",(-7,0,0))
    cube("Mouth pocket",head,(0,7.0,-13.02),(6.2,2.1,1.02),"leather")
    cube("Lower jaw stone",jaw,(0,5.25,-12.24),(5.4,1.27,2.11),"dark","leather")
    for s in (-1,1):
        k="L" if s<0 else "R"
        cube(k+" Bright outer eye",head,(s*3.03,9.36,-13.27),(.94,.90,.17),"eye",glow=True)
        cube(k+" Bright inner eye",head,(s*1.17,8.73,-13.36),(.66,.62,.18),"eye",glow=True)
        cube(k+" Palp",jaw,(s*1.35,5.93,-13.57),(.60,1.42,.70),"fang",rotation=(18,0,s*7))
        fang=group(k+"_fang",(s*3.18,7.9,-12.45),head)
        beam(k+" Base fang",fang,(s*3.26,7.9,-12.38),(s*3.6,5.20,-14.5),1.78,1.56,"fang","brow")
        beam(k+" Inward fang",fang,(s*3.6,5.22,-14.53),(s*2.83,3.62,-15.09),1.19,1.16,"fang","brow")
        beam(k+" Curved tip",fang,(s*2.83,3.65,-15.08),(s*2.14,3.42,-15.58),.67,.66,"hook")
    legs=[
        ((5.80,8.25,-6.8),(11.58,10.10,-11.0),(15.45,4.6,-15.8),(16.4,.53,-17.8)),
        ((7.0,9.1,-2.8),(15.3,15.9,-6.1),(20.49,6.75,-9.1),(22.55,.55,-9.9)),
        ((7.45,9.05,3.42),(15.31,13.18,4.84),(19.9,5.25,8.1),(21.16,.52,8.4)),
        ((6.9,8.8,8.32),(13.50,11.1,11.34),(17.36,5.2,14.69),(18.93,.53,16.5)),
    ]
    for s in (-1,1):
        side="L" if s<0 else "R"
        for i,coords in enumerate(legs,1):
            a,b,c,d=[(s*x,y,z) for x,y,z in coords]
            upper=group(f"{side}_hip_{i}",a,root)
            lower=group(f"{side}_knee_{i}",b,upper)
            toe=group(f"{side}_toe_{i}",c,lower)
            thick=4.05 if i==2 else 3.10 if i==3 else 2.45
            cube(f"{side} Dark hip {i}",upper,a,(3.9,3.25,3.6),"joint","crag")
            beam(f"{side} High femur {i}",upper,a,b,thick,thick*.92,"limb","slate")
            cube(f"{side} Knee outcrop {i}",lower,b,(thick+.45,thick*.78,thick),"crag","ridge",(10,s*9,s*10))
            beam(f"{side} Armored shin {i}",lower,b,c,thick*.86,thick*.82,"limb","ridge")
            beam(f"{side} Dark tarsus {i}",toe,c,d,thick*.55,thick*.61,"toe","moss")
            cube(f"{side} Ground pad {i}",toe,d,(thick*.52,1.10,1.46),"toe","limb",(0,s*12,0))

    def project(where, root):
        data=dict(meta=dict(format_version="4.10",model_format="free",box_uv=False),name=where.stem,
                  model_identifier=where.stem,resolution=dict(width=64,height=64),
                  elements=elems,outliner=[root],textures=[dict(name=texture.name,path="",uuid=uid("texture"),
                  id="0",mode="bitmap",source="data:image/png;base64,"+base64.b64encode(binary.getvalue()).decode(),
                  visible=True,saved=True,width=64,height=64,uv_width=64,uv_height=64,render_mode="default")])
        where.write_text(json.dumps(data,indent=2)+"\n",encoding="utf-8")
    project(model,root)
    elems.clear()
    hook=group("hook",(0,0,0))
    beam("Chitin shank",hook,(0,0,3.1),(0,0,-1.8),1.02,1.10,"hook","brow")
    for index,z in enumerate((2.61,1.76,.92,.16)):
        cube(f"Silk winding {index+1}",hook,(0,0,z),(1.72-index*.11,1.64-index*.10,.41),"web","web",(0,0,-14+index*8))
    # Faceted crescent. Its point curls back toward the cord instead of ending in a straight spike.
    for sign in (-1,1):
        name="Upper" if sign>0 else "Lower"
        path=[(0,.15*sign,-1.0),(0,1.20*sign,-2.2),(0,2.37*sign,-2.6),(0,3.05*sign,-1.97),
              (0,3.22*sign,-.92),(0,2.88*sign,.10),(0,2.35*sign,.65)]
        for idx,(a,b) in enumerate(zip(path,path[1:])):
            width=max(.25,1.15-.15*idx)
            beam(f"{name} hook facet {idx+1}",hook,a,b,width,width*.92,"hook","brow")
    project(hook_model,hook)
    return texture



if __name__=="__main__":
    opts=argparse.ArgumentParser(description=__doc__)
    opts.add_argument("--model",type=Path,default=BODY)
    opts.add_argument("--hook",type=Path,default=HOOK)
    args=opts.parse_args()
    texture=source(args.model,args.hook)
    export(args.model,texture,asset_name="hook_spider",signature=0x48535031,
           lengths=LENGTHS,pose_at=pose,knots=CURVES)
    export(args.hook,texture,asset_name="hook_spider_hook",signature=0x48534B31,
           lengths={"idle":1},pose_at=lambda clip,tick:{"hook":((0,0,0),(0,0,0))},knots={},write_texture=False)
