
"""Build the Hammer Spider and solve the hammer linkage for each pose."""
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
MODEL=ROOT/"models/blockbench/hammer_spider.bbmodel"
LENGTHS={"idle":40,"walk":24,"slam":20,"stuck":32,"recover":14,"hurt":9,"death":20}
# tick, wrist reach from shoulder, wrist height relative to shoulder, head pitch, body pitch, crouch
CURVES={
    "slam":[(0,12.95,-1.7,-19,0,0),(5,11.4,1.3,-29,-3,-.25),(10,8.1,6.45,-40,-7,-.4),
            (15,7.8,8.25,-44,-10,-.62),(17,10.3,7.2,-28,-7,-.40),(19,15.2,.3,-6,-2,-.12),
            (20,15.9,-5.15,0,0,0)],
    "stuck":[(0,15.9,-5.15,0,0,0),(4,15.42,-5.02,6,6,-.52),(9,15.72,-5.20,-2,3,-.26),
             (17,15.9,-5.15,0,0,0),(22,15.55,-4.95,5,8,-.52),(27,15.83,-5.13,0,0,0),
             (32,15.9,-5.15,0,0,0)],
    "recover":[(0,15.9,-5.15,0,0,0),(4,15.4,1.16,-21,-4,.32),(9,13.7,-.35,-25,-1,.17),
               (14,12.95,-1.7,-19,0,0)],
    "hurt":[(0,12.95,-1.7,-19,0,0),(2,12.36,-.30,-12,-8,.42),(5,13.1,-2.0,-22,3,-.12),
            (9,12.95,-1.7,-19,0,0)],
    "death":[(0,12.95,-1.7,-19,0,0),(6,13.05,1.65,-27,-6,.30),(12,13.8,-3.0,12,10,-1.45),
             (20,13.9,-4.4,21,6,-2.15)],
}

def curve(rows,tick):
    for a,b in zip(rows,rows[1:]):
        if tick<=b[0]:
            t=(tick-a[0])/(b[0]-a[0])
            return np.array(a[1:])+(np.array(b[1:])-a[1:])*t*t*(3-2*t)
    return rows[-1][1:]

def hinge_angles(distance,height,hammer_tilt):
    upper,lower=9.6,10.15
    radius=min(upper+lower-.005,math.hypot(distance,height))
    shoulder=math.atan2(height,distance)+math.acos((upper*upper+radius*radius-lower*lower)/(2*upper*radius))
    elbow=-math.acos((radius*radius-upper*upper-lower*lower)/(2*upper*lower))
    return math.degrees(shoulder),math.degrees(elbow),hammer_tilt-math.degrees(shoulder+elbow)

def pose(clip,tick):
    length=LENGTHS[clip]
    s=math.sin(math.tau*tick/length)
    step=math.tau*tick/length
    dead=tick/length if clip=="death" else 0
    if clip in CURVES:
        reach,height,tilt,body,crouch=curve(CURVES[clip],tick)
    else:
        reach=12.95+(.63 if clip=="walk" else .18)*s
        height=-1.7+(.55 if clip=="walk" else .17)*s
        tilt=-19+2.2*s
        body=(1.9 if clip=="walk" else 1.15)*s
        crouch=(.18 if clip=="walk" else .10)*(1-math.cos(step*2))
    shoulder,elbow,wrist=hinge_angles(reach,height,tilt)
    wind=math.sin(math.pi*tick/20) if clip=="slam" else 0
    brace=math.sin(math.pi*tick/32)**2 if clip=="stuck" else wind
    values={
        "hammer_spider":((0,0,-12*dead-5*wind),(.58*wind,crouch,0)),
        "abdomen":((body,0,3*dead),(0,0,0)),
        "head":((-body*.34,0,-4*dead),(0,0,0)),
        "hammer_shoulder":((shoulder,0,0),(0,0,0)),
        "hammer_elbow":((elbow,0,0),(0,0,0)),
        "hammer_head":((wrist,0,0),(0,0,0)),
    }
    for side,sign in (("L",-1),("R",1)):
        values[side+"_fang"]=((max(0,-body)*1.3,sign*body*.58,-sign*body*.7),(0,0,0))
        for i in range(1,5):
            if side=="R" and i==1: continue
            phase=step+math.pi*(i+(side=="L"))
            swing=math.sin(phase) if clip=="walk" else 0
            lift=max(0,math.cos(phase)) if clip=="walk" else 0
            plant=brace*(1 if i<=2 else -1)
            values[f"{side}_hip_{i}"]=((-body*.95,sign*(swing*14+plant*12),sign*(7*lift-body*.31+31*dead+5*brace)),(0,0,0))
            values[f"{side}_knee_{i}"]=((4*swing+body*.24,0,sign*(-14*lift+body*.35+27*dead-7*brace)),(0,0,0))
            values[f"{side}_toe_{i}"]=((0,0,sign*(7*lift+10*dead)),(0,0,0))
    return values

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
        ("eye",(252,239,219),False),("split",(118,110,120),False),
        ("band",(104,95,101),False),("edge",(152,139,139),False)
    ]
    for n,(name,color,_) in enumerate(specs):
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
        if name=="split":
            for points in [
                ((4,0),(5,4),(8,5),(7,8),(9,11),(10,15)),
                ((8,5),(11,6),(13,5),(15,8)),((7,8),(4,10),(3,13),(0,14)),
            ]:
                p.line([(xx+1,yy) for xx,yy in points],fill=(155,146,153),width=1)
                p.line(points,fill=(48,43,51),width=1)
        atlas.paste(tile,(x,y))
        tiles[name]=[x+.10,y+.10,x+15.90,y+15.90]
    model.parent.mkdir(parents=True,exist_ok=True)
    texture=model.with_suffix(".png")
    atlas=weather(atlas,"hammer_spider")
    atlas.save(texture)
    binary=io.BytesIO()
    atlas.save(binary,format="PNG")
    def uid(name):return str(uuid.uuid5(uuid.NAMESPACE_URL,"necrocraft/hammer/"+name))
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


    root=group("hammer_spider",(0,0,0))
    abdomen=group("abdomen",(0,8.5,4),root)
    head=group("head",(0,8,-7.2),root)

    cube("Dark abdomen core",abdomen,(0,8.7,6.35),(14.6,8.6,17.1),"dark","crag")
    cube("Stone thorax",abdomen,(0,8.2,-2.8),(13.5,6.65,11.4),"joint","crag")
    cube("Low rear cap",abdomen,(0,10.5,13.1),(12.8,7.25,4.7),"crag","slate",(-11,0,0))
    cube("Neck plate",abdomen,(0,12.2,-3.2),(10.5,2.1,5.6),"crag","ridge",(-8,0,0))
    for sign in (-1,1):
        a="L" if sign<0 else "R"
        cube(a+" Shoulder armor",abdomen,(sign*6.8,11.5,5.6),(5.5,6.6,10),"crag","slate",(-6,sign*6,-sign*17))
        for i,(y,z) in enumerate([(14.05,1.3),(15.1,5.6),(14.7,10.1)]):
            cube(f"{a} Dorsal tile {i+1}",abdomen,(sign*2.35,y,z),(4.55,3.0,4.24),"crag","ridge",(5-i*4,sign*2,-sign*4))

    cube("Head core",head,(0,8.5,-8.7),(9.05,6.32,7.1),"head","slate",(-3,0,0))
    cube("Brow slab",head,(0,11.8,-9.6),(10.0,1.61,4.95),"brow","ridge",(-9,0,0))
    cube("Central brow ridge",head,(0,12.5,-10.07),(5.3,1.12,2.82),"slate","ridge",(-10,0,0))
    cube("Face shadow",head,(0,8.7,-12.22),(8.2,4.0,.38),"seam")
    for s in (-1,1):
        k="L" if s<0 else "R"
        cube(k+" Stone cheek",head,(s*4.02,8.72,-11.65),(1.6,3.5,1.64),"head","brow",(0,0,-s*10))
        cube(k+" Outer eye",head,(s*3.0,9.0,-12.53),(1.15,1.05,.26),"eye",glow=True)
        cube(k+" Inner eye",head,(s*1.08,8.38,-12.59),(.87,.86,.27),"eye",glow=True)
        cube(k+" Top eye",head,(s*1.64,10.45,-12.44),(.51,.53,.20),"eye",glow=True)
        fang=group(k+"_fang",(s*2.95,7.20,-11.45),head)
        beam(k+" Chiseled fang",fang,(s*2.95,7.28,-11.40),(s*2.65,4.37,-12.63),1.35,1.2,"fang","brow")
        beam(k+" Fang point",fang,(s*2.65,4.36,-12.60),(s*2.12,3.82,-12.86),.73,.74,"fang")
    legs=[
        ((5.8,8.1,-6.8),(11.3,11.1,-11.6),(15.9,5.1,-15.0),(17.2,.6,-16.2)),
        ((7.0,9.1,-2.8),(13.9,13.0,-5.8),(18.0,5.8,-8.2),(19.65,.55,-9.1)),
        ((7.38,8.78,3.65),(14.1,12.7,4.8),(19.8,5.3,6.4),(21.0,.54,7.0)),
        ((6.75,8.75,8.1),(12.8,10.9,11.0),(17.35,5.04,14.4),(18.65,.52,15.8)),
    ]
    for s in (-1,1):
        side="L" if s<0 else "R"
        for i,coords in enumerate(legs,1):
            if s==1 and i==1: continue
            a,b,c,d=[(s*x,y,z) for x,y,z in coords]
            upper=group(f"{side}_hip_{i}",a,root)
            lower=group(f"{side}_knee_{i}",b,upper)
            toe=group(f"{side}_toe_{i}",c,lower)
            thick=3.12 if i<4 else 2.67
            cube(f"{side} Dark hip {i}",upper,a,(3.9,3.45,3.61),"joint","crag")
            beam(f"{side} Slab femur {i}",upper,a,b,thick,thick*.92,"limb","slate")
            cube(f"{side} Knee outcrop {i}",lower,b,(thick+.48,thick*.87,thick),"crag","ridge",(10,s*9,s*10))
            beam(f"{side} Armored shin {i}",lower,b,c,thick*.86,thick*.82,"limb","ridge")
            beam(f"{side} Dark tarsus {i}",toe,c,d,thick*.55,thick*.61,"toe","fang")
            cube(f"{side} Ground pad {i}",toe,d,(thick*.52,1.10,1.46),"toe","limb",(0,s*12,0))

    a=(7.65,9.3,-3.1)
    b=(a[0],a[1],a[2]-9.6)
    c=(b[0],b[1],b[2]-10.15)
    shoulder=group("hammer_shoulder",a,root)
    elbow=group("hammer_elbow",b,shoulder)
    hammer=group("hammer_head",c,elbow)
    cube("Ballast shoulder socket",shoulder,a,(5.1,5.4,4.7),"joint","crag")
    beam("Upper hammer arm",shoulder,a,b,4.85,4.05,"limb","ridge")
    cube("Iron upper coupler",elbow,b,(5.1,4.58,2.8),"band","edge")
    beam("Massive lower arm",elbow,b,c,4.35,4.25,"limb","ridge")
    cube("Collar below wrist",elbow,(c[0],c[1],c[2]+2.25),(5.07,5.29,1.75),"band","edge")
    for xoff in (-1.35,1.35):
        cube(f"Coupler studs {xoff}",elbow,(b[0]+xoff,b[1]+2.38,b[2]),(.69,.46,.75),"edge")
    cube("Hammer carbon core",hammer,(c[0],c[1]+.02,c[2]-.1),(6.75,7.31,6.51),"joint","crag")
    cube("Cracked striking block",hammer,c,(7.52,7.66,6.97),"split","ridge")
    cube("Iron hoop",hammer,(c[0],c[1]+2.43,c[2]),(8.10,1.32,7.22),"band","edge")
    cube("Bottom striking edge",hammer,(c[0],c[1]-3.72,c[2]),(7.76,.86,7.09),"split","ridge")
    for xoff in (-2.82,0,2.82):
        cube(f"Hammer hoop rivet {xoff}",hammer,(c[0]+xoff,c[1]+2.44,c[2]-3.77),(.81,.67,.40),"edge","brow")
    for s in (-1,1):
        k="L" if s<0 else "R"
        for zoff in (-1.98,1.98):
            cube(f"{k} Hoop side rivet {zoff}",hammer,(c[0]+s*4.15,c[1]+2.39,c[2]+zoff),(.30,.64,.78),"edge","brow")
        cube(k+" Chipped impact corner",hammer,(c[0]+s*3.19,c[1]-3.12,c[2]-3.12),(1.25,1.43,1.2),"split","ridge",(0,s*12,s*9))

    project=dict(meta=dict(format_version="4.10",model_format="free",box_uv=False),name="hammer_spider",
                 model_identifier="hammer_spider",resolution=dict(width=64,height=64),
                 elements=elems,outliner=[root],textures=[dict(name=texture.name,path="",uuid=uid("texture"),
                 id="0",mode="bitmap",source="data:image/png;base64,"+base64.b64encode(binary.getvalue()).decode(),
                 visible=True,saved=True,width=64,height=64,uv_width=64,uv_height=64,render_mode="default")])
    model.write_text(json.dumps(project,indent=2)+"\n",encoding="utf-8")
    return texture



if __name__=="__main__":
    opts=argparse.ArgumentParser(description=__doc__)
    opts.add_argument("--model",type=Path,default=MODEL)
    model=opts.parse_args().model
    export(model,source(model),asset_name="hammer_spider",signature=0x48414D31,
           lengths=LENGTHS,pose_at=pose,knots=CURVES)
