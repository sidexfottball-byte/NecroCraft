
"""Bake the Shieldbearer's Blockbench moves into a lightweight Forge mesh."""
import argparse
import gzip
import json
import math
import shutil
import struct
import uuid
from pathlib import Path

import numpy as np

ROOT = Path(__file__).resolve().parents[2]
MODEL = ROOT / "models/blockbench/shieldbearer.bbmodel"
ASSETS = ROOT / "src/main/resources/assets/necrocraft"
ANGLES = {
    # tick, body pitch, shield yaw, shield roll, front hip pitch, front hip yaw, front knee pitch
    "guard": [(0,0,0,0,0,0,0), (3,3,6,2,-3,3,3), (8,7,-4,-1,3,-4,-8), (16,6,-3,-1,2,-4,-5)],
    "block": [(0,6,-7,-1,2,-4,-5), (2,18,-13,-5,9,-11,-14), (4,8,-6,2,5,-8,-8),
              (6,6,-9,-1,4,-4,-5), (9,3,0,0,0,0,0)],
    "claw": [(0,6,-3,0,2,0,0), (3,-4,-1,0,-9,12,4), (6,-9,47,11,-21,28,12),
             (8,-10,61,14,-28,32,14), (11,10,55,14,39,-6,-27), (15,5,46,9,20,2,-12),
             (18,-2,44,9,-8,13,5), (20,-1,4,1,-1,4,0),
             (24,0,0,0,0,0,0)],
    "shove": [(0,6,-3,0,0,0,0), (3,-5,0,0,-17,12,12), (6,2,41,9,3,-5,-11),
              (12,15,51,13,20,-7,-20), (16,8,47,10,12,-4,-13), (18,3,41,8,6,-1,-5),
              (20,1,3,0,1,0,0), (22,0,0,0,0,0,0)],
    "hurt": [(0,0,0,0,0,0,0), (3,-12,16,6,-14,8,12), (6,3,7,3,7,2,-4),
             (10,0,0,0,0,0,0)],
    "death": [(0,0,0,0,0,0,0), (5,10,12,8,-13,15,12), (11,20,36,19,21,-24,-39),
              (20,13,55,31,32,-32,-53)],
}
LENGTHS = {"idle": 40, "walk": 24, **{name: rows[-1][0] for name, rows in ANGLES.items()}}
CUBE_FACES = {
    "north": (1,0,3,2), "south": (4,5,6,7), "west": (0,4,7,3),
    "east": (5,1,2,6), "up": (7,6,2,3), "down": (0,1,5,4)
}

def rotation(values):
    x,y,z = np.radians(values)
    a = np.array(((1,0,0),(0,np.cos(x),-np.sin(x)),(0,np.sin(x),np.cos(x))))
    b = np.array(((np.cos(y),0,np.sin(y)),(0,1,0),(-np.sin(y),0,np.cos(y))))
    c = np.array(((np.cos(z),-np.sin(z),0),(np.sin(z),np.cos(z),0),(0,0,1)))
    return a @ b @ c

def parameters(rows, tick):
    for left,right in zip(rows, rows[1:]):
        if tick <= right[0]:
            t = (tick-left[0])/(right[0]-left[0])
            return np.array(left[1:])*(1-t*t*(3-2*t)) + np.array(right[1:])*t*t*(3-2*t)
    return rows[-1][1:]

def pose(clip,tick):
    t = tick/LENGTHS[clip]
    cycle = math.tau*t
    body = 0
    shift = 0
    sy = sr = fp = fy = fk = 0
    if clip == "idle":
        body = 1.9*math.sin(cycle)
        shift = .20*(1-math.cos(cycle))
        sy = 1.8*math.sin(cycle)
        sr = .7*math.sin(cycle)
    elif clip == "walk":
        body = 2.7*math.sin(cycle*2)
        shift = .23*(1-math.cos(cycle*2))
        sy = 2.9*math.sin(cycle)
        sr = 1.5*math.sin(cycle)
    else:
        body,sy,sr,fp,fy,fk = parameters(ANGLES[clip],tick)
        if clip == "death":
            shift = -2.4*min(1,t*1.25)
        elif clip == "shove":
            shift = -.50*math.sin(math.pi*t)
        elif clip == "claw":
            shift = .47*math.sin(math.pi*t)
        elif clip in ("guard", "block"):
            shift = -.66*min(1,body/8)
    values = {"shieldbearer": ((body*.31,0,0),(0,shift,0)),
              "carapace": ((body,0,0),(0,0,0)),
              "head": ((-body*.30,0,0),(0,0,0))}
    for side,s in (("L",-1),("R",1)):
        asym = .28 if side == "R" and clip == "claw" else 1
        recoil = max(0, 1-abs(tick-2)/2) if clip=="block" else 0
        values[f"{side}_shield_hinge"] = ((body*.38,-s*sy,-s*sr),(0,0,.68*recoil))
        values[f"{side}_mandible"] = ((0,s*(sy*.32),s*min(8,abs(fp)*.22)),(0,0,0))
        for i in range(1,5):
            if clip == "walk":
                phase = cycle+i*math.pi+(0 if s==1 else math.pi)
                hip = (0,s*17*math.sin(phase),s*8*max(0,math.cos(phase)))
                knee = (-8*math.sin(phase),0,-s*17*max(0,math.cos(phase)))
                toe = (0,0,s*8*max(0,math.cos(phase)))
            elif i == 1:
                hip = (-fp*asym,s*fy*asym,-s*body*.32)
                knee = (-fk*asym,0,s*body*.36)
                toe = (fk*.3,0,0)
            else:
                brace=1.5*body if clip in ("guard","block") else 0
                hip = (-body*.39,s*(fy*.25+brace*.34),-s*body*.57)
                knee = (0,0,s*(body*.69+brace*.24))
                toe = (0,0,s*body*.14)
            values[f"{side}_leg_{i}_hip"] = (hip,(0,0,0))
            values[f"{side}_leg_{i}_knee"] = (knee,(0,0,0))
            values[f"{side}_leg_{i}_foot"] = (toe,(0,0,0))
    return values

def export(model,texture,*,asset_name="shieldbearer",signature=0x53484231,lengths=LENGTHS,pose_at=pose,knots=ANGLES,write_texture=True):
    project=json.loads(model.read_text(encoding="utf-8"))
    by_id={el["uuid"]:el for el in project["elements"]}
    groups={}
    geometry={}
    uv=[]
    for node in project["outliner"]:
        def collect(group,parent):
            name=group["name"]
            groups[name]=(group,parent)
            for child in group["children"]:
                if isinstance(child,str):
                    geometry.setdefault(name,[]).append(by_id[child])
                else:
                    collect(child,name)
        collect(node,None)

    chunks={}
    for name,elements in geometry.items():
        vertices=[]
        def add(points,mapping,emissive):
            for k in range(1,len(points)-1):
                for i in (0,k,k+1):
                    vertices.append(points[i])
                    uv.append([mapping[i][0]/64,mapping[i][1]/64,1 if emissive else 0])
        for el in elements:
            origin=np.asarray(el["origin"])
            turn=rotation(el.get("rotation",[0,0,0]))
            if el["type"]=="cube":
                x,y,z=el["from"];u,v,w=el["to"]
                corners=np.asarray(((x,y,z),(u,y,z),(u,v,z),(x,v,z),(x,y,w),(u,y,w),(u,v,w),(x,v,w)))
                corners=origin+(corners-origin)@turn.T
                for direction,face in el["faces"].items():
                    a,b,c,d=face["uv"]
                    add(corners[list(CUBE_FACES[direction])],((a,d),(c,d),(c,b),(a,b)),el.get("light_emission",0)>0)
            else:
                verts={k:origin+turn@np.asarray(v) for k,v in el["vertices"].items()}
                for face in el["faces"].values():
                    keys=face["vertices"]
                    add([verts[k] for k in keys],[face["uv"][k] for k in keys],False)
        chunks[name]=np.asarray(vertices)
    def frame(clip,tick):
        state=pose_at(clip,tick)
        transforms={}
        for name,(group,parent) in groups.items():
            angles,shift,*size=state[name]
            basis=rotation(angles)
            if size:
                basis=basis@np.diag(size[0])
            pivot=np.asarray(group["origin"])
            pos=pivot-basis@pivot+np.asarray(shift)
            if parent:
                pbase,ppos=transforms[parent]
                pos=pbase@pos+ppos
                basis=pbase@basis
            transforms[name]=basis,pos
        return np.concatenate([verts@transforms[name][0].T+transforms[name][1] for name,verts in chunks.items()])

    output=ASSETS/"models/entity"/(asset_name+".mesh.gz")
    with output.open("wb") as file, gzip.GzipFile(fileobj=file,mode="wb",mtime=0) as writer:
        writer.write(struct.pack(">IHB",signature,len(uv),len(lengths)))
        writer.write(np.asarray(uv,dtype=">f4").tobytes())
        for clip,duration in lengths.items():
            writer.write(struct.pack(">B",duration+1))
            for tick in range(duration+1):
                writer.write(frame(clip,tick).astype(">f4").tobytes())
    if write_texture:
        shutil.copyfile(texture,ASSETS/"textures/entity"/(asset_name+".png"))

    animations=[]
    for clip,duration in lengths.items():
        times=sorted(set((list(range(0,duration+1,3))+[duration]) if clip not in knots
                         else [r[0] for r in knots[clip]]+[duration]))
        frames=[pose_at(clip,t) for t in times]
        animators={}
        for name,(group,_) in groups.items():
            keys=[]
            for channel,axis,default in (("rotation",0,(0,0,0)),("position",1,(0,0,0)),("scale",2,(1,1,1))):
                values=[frame[name][axis] if len(frame[name])>axis else default for frame in frames]
                if all(tuple(value)==default for value in values):
                    continue
                for tick,xyz in zip(times,values):
                    x,y,z=xyz
                    keys.append(dict(channel=channel,time=tick/20,uuid=str(uuid.uuid5(uuid.NAMESPACE_URL,f"{asset_name}/{clip}/{name}/{channel}/{tick}")),
                        color=-1,interpolation="catmullrom",data_points=[dict(x=str(round(x,4)),y=str(round(y,4)),z=str(round(z,4)))]))
            if keys:
                animators[group["uuid"]]=dict(name=name,type="bone",keyframes=keys)
        animations.append(dict(uuid=str(uuid.uuid5(uuid.NAMESPACE_URL,asset_name+"/"+clip)),name=clip,
            length=duration/20,loop="loop" if clip in ("idle","walk") else "hold",override=False,
            snapping=20,selected=False,animators=animators))
    project["animations"]=animations
    model.write_text(json.dumps(project,indent=2)+"\n",encoding="utf-8")
    print(f"{len(uv)} vertices. Baked durations at 20 Hz: {lengths}")

if __name__=="__main__":
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--model",type=Path,default=MODEL)
    parser.add_argument("--texture",type=Path,default=MODEL.with_suffix(".png"))
    args=parser.parse_args()
    export(args.model,args.texture)
