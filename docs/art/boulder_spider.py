
"""Build the Boulder Spider's two silhouettes, 64px atlas, and animated game mesh."""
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
MODEL=ROOT/"models/blockbench/boulder_spider.bbmodel"
LENGTHS={"idle":40,"walk":24,"dormant":1,"unfold":16,"ram":29,"slam":25,"hurt":9,"death":20,"fold":10}
KEYS={
    "unfold":[(0,0),(2,.04),(5,.29),(9,.77),(13,1.05),(16,1)],
    "ram":[(0,0),(4,-.50),(8,-1),(10,-.77),(13,1),(16,.86),(20,.52),(24,-.19),(29,0)],
    "slam":[(0,0),(4,-.40),(9,-.92),(11,-1),(13,1),(16,.48),(20,.07),(25,0)],
    "hurt":[(0,0),(2,1),(5,-.35),(9,0)],
    "death":[(0,0),(4,.17),(9,.56),(15,.91),(20,1)],
}

def ease_curve(clip,tick):
    for (a,start),(b,end) in zip(KEYS[clip],KEYS[clip][1:]):
        if tick<=b:
            t=(tick-a)/(b-a)
            return start+(end-start)*t*t*(3-2*t)
    return KEYS[clip][-1][1]

def pose(clip,tick):
    if clip=="fold":
        return pose("unfold",16*(1-tick/LENGTHS["fold"]))
    unfold=ease_curve(clip,tick) if clip=="unfold" else 0 if clip=="dormant" else 1
    impact=ease_curve(clip,tick) if clip in ("ram","slam","hurt") else 0
    dead=ease_curve(clip,tick) if clip=="death" else 0
    tucked=1-unfold
    walk=clip=="walk"
    cycle=math.tau*tick/LENGTHS[clip]
    breath=.37*(1-math.cos(cycle)) if clip=="idle" else .28*(1-math.cos(2*cycle)) if walk else 0
    shell_left=1-ease_curve("unfold",max(0,(tick-1)*16/15)) if clip=="unfold" else tucked
    shell_right=1-ease_curve("unfold",max(0,(tick-3)*16/13)) if clip=="unfold" else tucked
    skid=max(0,1-abs(tick-20)/7) if clip=="ram" else 0
    crouch=-.87*max(0,-impact) if clip=="ram" else 0
    root_pitch=(9 if clip=="ram" else 7 if clip=="slam" else -7)*impact
    root_drop=-.26*max(0,impact) if clip=="ram" else -.36*max(0,impact)
    result={
        "boulder":((root_pitch,0,18*dead),(0,breath+root_drop+crouch-2.7*dead-1.6*tucked,-1.2*skid),
                   (1-.26*tucked,1-.30*tucked,1-.23*tucked)),
        "abdomen":((5*tucked+7*impact,1.85*dead,0),(0,0,0)),
        "left_shell":((13*shell_left,-11*shell_left,-23*shell_left-4*impact),(1.45*shell_left,-1.7*shell_left,-5.7*shell_left)),
        "right_shell":((10*shell_right,11*shell_right,25*shell_right+6*impact),(-1.4*shell_right,-1.65*shell_right,-5.4*shell_right)),
        "crest":((39*tucked+12*impact,4*tucked,8*tucked),(0,-1.7*tucked,1.9*tucked)),
        "head":((7*tucked-8*impact,0,0),(0,-3.3*tucked,1.9*tucked+.8*min(0,impact)-.68*max(0,impact))),
        "inner_eyes":((0,0,0),(0,0,1.15*tucked),(1-.99*tucked,1-.99*tucked,1)),
    }
    for side,sign in (("L",-1),("R",1)):
        result[side+"_fang"]=((6*tucked+9*impact,0,0),(0,0,0),(1-.88*tucked,1-.88*tucked,1))
        for i in range(1,5):
            delay=(i-1)*1.15+(.65 if side=="R" else 0)
            leg_tuck=1-ease_curve("unfold",max(0,(tick-delay)*16/(16-delay))) if clip=="unfold" else tucked
            phase=cycle+math.pi*(i+(side=="L"))
            swing=math.sin(phase) if walk else 0
            lift=max(0,math.cos(phase)) if walk else 0
            wind=min(0,impact)
            hit=max(0,impact)
            first=i==1
            if clip=="slam" and i<3:
                pitch=-31*wind-23*hit
                yaw=sign*(-17*wind+10*hit)
            elif clip=="ram" and first:
                pitch=-22*wind-28*hit
                yaw=sign*(-14*wind-7*hit)
            else:
                pitch=-3*wind-3*hit
                yaw=sign*9*hit
            result[f"{side}_hip_{i}"]=(
                (pitch+12*skid, yaw+sign*(18*swing+38*leg_tuck+11*skid), sign*(11*lift-30*leg_tuck+35*dead)),
                (-1.6*sign*leg_tuck,1.3*leg_tuck, .95*leg_tuck if i<=2 else -.95*leg_tuck),
                (1-.76*leg_tuck,1-.76*leg_tuck,1-.76*leg_tuck))
            result[f"{side}_knee_{i}"]=(
                (4*swing+(20*hit if first else 0)-12*skid,0,sign*(-16*lift+15*leg_tuck+16*dead)),(0,0,0))
            result[f"{side}_toe_{i}"]=((0,0,sign*(6*lift+12*dead)),(0,0,0))
    return result

def source(model):
    atlas=Image.new("RGB",(64,64),(70,67,71))
    tiles={}
    specs=[
        ("slate",(106,102,107),False),("ridge",(131,124,128),True),
        ("dark",(80,77,82),False),("crag",(94,89,92),True),
        ("moss",(104,99,94),True),("joint",(58,55,59),False),
        ("limb",(92,86,90),True),("toe",(75,69,70),True),
        ("brow",(112,106,108),False),("head",(89,85,89),False),
        ("seam",(48,44,47),False),("fang",(106,99,95),False),
        ("eye",(242,239,229),False)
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
            for j in range(2):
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
    atlas=weather(atlas,"boulder_spider")
    atlas.save(texture)
    binary=io.BytesIO()
    atlas.save(binary,format="PNG")
    def uid(name):return str(uuid.uuid5(uuid.NAMESPACE_URL,"necrocraft/boulder/"+name))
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

    root=group("boulder",(0,0,0))
    abdomen=group("abdomen",(0,9,4),root)
    left=group("left_shell",(-4.4,11,5),abdomen)
    right=group("right_shell",(4.4,11,5),abdomen)
    crest=group("crest",(0,13,5),abdomen)
    head=group("head",(0,8,-7),root)
    inner=group("inner_eyes",(0,9,-12),head)
    cube("Black stone thorax",abdomen,(0,8.35,-1.6),(14.6,7.2,12.4),"joint","crag")
    cube("Belly rock",abdomen,(0,8.4,7.15),(16.4,8.15,16.9),"dark","crag",(6,0,0))
    cube("Rough back base",abdomen,(-.1,12.1,7.5),(19.75,6.42,16.15),"crag","slate",(-5,0,0))
    cube("Rear weathered plate",abdomen,(0,12.45,13.2),(11.3,6.1,6.9),"crag","ridge",(-14,0,0))
    cube("Mossy shoulder mantle",abdomen,(0,11.8,-1.95),(12.2,3.8,7.3),"moss","slate",(10,0,0))

    for s,shell in ((-1,left),(1,right)):
        side="L" if s<0 else "R"
        cube(side+" Large flared flank rock",shell,(s*8.15,12.25,5.25),(6.0,7.25,12.8),"crag","slate",(8,s*4,-s*17))
        cube(side+" Mossy lower shoulder",shell,(s*8.7,10.75,-.26),(5.5,5.6,6.1),"moss","slate",(-8,s*9,-s*13))
        cube(side+" Crag ridge",shell,(s*7.35,15.1,7.4),(4.5,6.8,7.2),"crag","ridge",(12,s*11,-s*22))
        cube(side+" Lower rear fracture",shell,(s*6.73,9.95,12.25),(4.4,5.02,6.1),"dark","moss",(5,-s*14,s*17))
        cube(side+" Split front rock",shell,(s*7.45,8.35,-4.75),(5.5,5.25,4.6),"crag","slate",(7,s*10,-s*16))
    cube("Spine lower slab",crest,(.15,15.2,2.1),(8.05,4.35,7.5),"slate","ridge",(15,-6,-5))
    cube("Central wedge",crest,(.2,18.42,5.65),(6.45,7.35,7.6),"crag","ridge",(26,8,-10))
    cube("Cap fracture",crest,(1.15,20.44,6.95),(5.25,2.55,5.8),"moss","slate",(14,11,-11))
    cube("Green vein ledge",crest,(-2.87,16.63,3.15),(2.4,4.45,5.98),"moss","slate",(22,6,-13))

    cube("Head cuboid",head,(0,8.8,-9.6),(9.05,5.35,6.9),"head","slate",(-4,0,0))
    cube("Front brow",head,(0,11.05,-11.2),(9.4,1.47,3.75),"brow","slate",(-6,0,0))
    cube("Face shadow",head,(0,8.64,-13.02),(7.7,3.4,.31),"seam")
    for s in (-1,1):
        side="L" if s<0 else "R"
        cube(side+" Cheek cut",head,(s*3.86,8.66,-12.47),(1.2,2.85,1.45),"head","brow",(0,0,-s*11))
        cube(side+" Outer eye",head,(s*2.85,8.72,-13.21),(1.05,.74,.16),"eye",glow=True)
        cube(side+" Inner eye",inner,(s*1.17,8.29,-13.29),(.68,.77,.17),"eye",glow=True)
        cube(side+" Upper glint",inner,(s*2.05,10.02,-13.02),(.42,.43,.20),"eye",glow=True)
        fang=group(side+"_fang",(s*3.03,7.2,-11.9),head)
        beam(side+" Angular fang",fang,(s*3.08,7.14,-11.8),(s*2.56,4.55,-13.50),1.46,1.22,"fang","brow")
    legs=[
        ((6.2,8.25,-6.8),(11.8,11.1,-11.8),(16.2,4.8,-16.2),(17.4,.55,-17.8)),
        ((7.0,8.75,-2.5),(14.05,12.2,-5.75),(18.8,5.45,-8.70),(20.3,.57,-9.55)),
        ((7.4,9.25,3.55),(15.1,12.7,4.5),(21.2,5.05,6.55),(22.55,.57,7.1)),
        ((7.5,9.35,9.2),(13.75,11.8,11.55),(18.75,4.9,15.45),(19.95,.58,16.8)),
    ]
    for s in (-1,1):
        side="L" if s<0 else "R"
        for i,coords in enumerate(legs,1):
            a,b,c,d=[(s*x,y,z) for x,y,z in coords]
            upper=group(f"{side}_hip_{i}",a,root)
            lower=group(f"{side}_knee_{i}",b,upper)
            toe=group(f"{side}_toe_{i}",c,lower)
            cube(f"{side} Dark hip {i}",upper,a,(3.7,3.35,3.5),"joint","crag")
            beam(f"{side} Stone femur {i}",upper,a,b,3.22,2.83,"limb","slate")
            cube(f"{side} Knee outcrop {i}",lower,b,(3.6,2.75,3.17),"moss","ridge",(9,s*10,s*13))
            beam(f"{side} Mossy shin {i}",lower,b,c,2.75,2.54,"limb","ridge")
            beam(f"{side} Dark tarsus {i}",toe,c,d,1.95,1.98,"toe","moss")
            cube(f"{side} Ground pad {i}",toe,d,(1.67,1.1,1.75),"toe","limb",(0,s*11,0))
    project=dict(meta=dict(format_version="4.10",model_format="free",box_uv=False),name="boulder_spider",
                 model_identifier="boulder_spider",resolution=dict(width=64,height=64),
                 elements=elems,outliner=[root],textures=[dict(name=texture.name,path="",uuid=uid("texture"),
                 id="0",mode="bitmap",source="data:image/png;base64,"+base64.b64encode(binary.getvalue()).decode(),
                 visible=True,saved=True,width=64,height=64,uv_width=64,uv_height=64,render_mode="default")])
    model.write_text(json.dumps(project,indent=2)+"\n",encoding="utf-8")
    return texture

if __name__=="__main__":
    options=argparse.ArgumentParser(description=__doc__)
    options.add_argument("--model",type=Path,default=MODEL)
    model=options.parse_args().model
    export(model,source(model),asset_name="boulder_spider",signature=0x424F5531,
           lengths=LENGTHS,pose_at=pose,knots=KEYS)
