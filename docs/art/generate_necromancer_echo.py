#!/usr/bin/env python3
"""Build a fully editable Blockbench echo mesh and its embedded/in-game pixel texture."""
from base64 import b64encode
from io import BytesIO
from pathlib import Path
import json
import random
from uuid import uuid5, NAMESPACE_URL
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "src/main/resources/assets/necrocraft"
WIDTH, HEIGHT = 128, 64
tex = Image.new("RGBA", (WIDTH, HEIGHT))
draw = ImageDraw.Draw(tex)
palette = {
    # name: ambient, lighter weave, bright edge. Eight-pixel tiles are padded on every side.
    "inside": ((14, 14, 24), (29, 22, 43), (46, 34, 72)),
    "void": ((26, 22, 46), (38, 29, 65), (57, 48, 102)),
    "fabric": ((39, 31, 72), (55, 42, 94), (81, 60, 127)),
    "dark_fabric": ((29, 25, 55), (47, 39, 80), (67, 55, 109)),
    "skin": ((28, 27, 55), (44, 44, 74), (60, 62, 94)),
    "trim": ((83, 64, 136), (126, 111, 178), (163, 147, 209)),
    "silver": ((130, 116, 179), (183, 170, 223), (215, 210, 250)),
    "eye": ((136, 179, 241), (199, 236, 255), (246, 254, 255)),
    "veil": ((57, 41, 92), (70, 53, 121), (92, 75, 156)),
    "seam": ((54, 43, 99), (80, 68, 127), (122, 102, 171)),
    "thread": ((122, 94, 195), (167, 146, 235), (206, 192, 254)),
}
tiles = {}
for i, (name, shades) in enumerate(palette.items()):
    x, y = 12 * (i % 8) + 2, 12 * (i // 8) + 2
    tiles[name] = [x, y, x + 8, y + 8]
    draw.rectangle((x-1, y-1, x+8, y+8), fill=shades[0])
    rnd = random.Random(3518+i)
    for py in range(8):
        for px in range(8):
            n = rnd.randrange(11)
            c = shades[2 if n == 0 else 1 if n < 4 else 0]
            if name in ("trim", "silver", "thread") and (px == 0 or py == 0 or px == 7):
                c = shades[2 if py != 7 else 1]
            if name == "eye":
                c = shades[2 if 1 <= py <= 5 and 1 <= px < 7 else 1]
            draw.point((x+px, y+py), fill=(*c, 255))
    if name == "fabric":
        draw.line((x+1, y+7, x+4, y+4), fill=(*shades[1], 255))
        draw.line((x+4, y+4, x+4, y+2), fill=(*shades[1], 255))
        draw.point((x+5, y+1), fill=(*shades[2], 255))

def uid(s):
    return str(uuid5(NAMESPACE_URL, "necromancer-echo-v2/" + s))

FACES = ("north", "east", "south", "west", "up", "down")
elements, groups, byname = [], [], {}

def group(name, origin, parent=None):
    gu = uid("group:" + name)
    core = dict(name=name, uuid=gu, origin=origin, rotation=[0,0,0], color=0, export=True,
                visibility=True, isOpen=True, locked=False)
    groups.append(dict(core, children=[]))
    inline = dict(core, children=[])
    if parent:
        byname[parent]["children"].append(inline)
    byname[name] = inline
    return inline

def cube(name, g, lo, hi, material, *, front=None, top=None, sides=None, pivot=None, roll=0):
    cu = uid("cube:" + name)
    colors = [front or material, sides or material, material, sides or material, top or material, material]
    elements.append(dict(name=name, uuid=cu, type="cube", box_uv=False, autouv=0, color=0,
                         render_order="default", from_=lo, to=hi, origin=pivot or [round((a+b)/2,3) for a,b in zip(lo,hi)],
                         rotation=[0,0,roll], export=True, locked=False,
                         faces={face:dict(uv=tiles[color],texture=0) for face,color in zip(FACES,colors)}))
    elements[-1]["from"] = elements[-1].pop("from_")
    byname[g]["children"].append(cu)

root = group("drift", [0,0,0])
group("torso", [0, 15, 0], "drift")
group("hood", [0, 26, 0], "torso")
group("arm_l", [-5, 24, 0], "torso")
group("arm_r", [5, 24, 0], "torso")
group("leg_l", [-2.0, 12, 0], "drift")
group("leg_r", [2.0, 12, 0], "drift")
group("mantle", [0, 24, 2.4], "torso")
group("hem_l", [-2.25, 12, 2.7], "mantle")
group("hem_r", [2.25, 12, 2.7], "mantle")

cube("cloak_core", "torso", [-4.6,13,-2.5], [4.6,26,2.55], "fabric", sides="dark_fabric", top="veil")
cube("cloak_knot", "torso", [-.88,21.5,-2.9], [.88,24,-2.49], "thread", top="silver")
cube("rib_l", "torso", [-4.9,14,-2.72], [-4.06,22.7,-2.44], "seam", front="trim")
cube("rib_r", "torso", [4.06,14,-2.72], [4.9,22.7,-2.44], "seam", front="trim")
cube("rib_lower", "torso", [-3.35,12.5,-2.83], [3.35,13.55,-2.48], "seam", front="trim")
cube("fold_l", "torso", [-3.7,11.4,-2.5], [-1.4,16,-2.45], "dark_fabric")
cube("fold_r", "torso", [1.4,11.4,-2.5], [3.7,16,-2.45], "dark_fabric")

cube("black_face", "hood", [-3.35,25.25,-3.15], [3.35,31.9,3.3], "inside")
cube("hood_back", "hood", [-3.95,25.5,1.9], [3.95,32.7,3.9], "fabric", top="veil")
cube("hood_ceiling", "hood", [-3.9,31.15,-3.22], [3.9,33.05,3.5], "veil", front="silver", sides="trim")
cube("hood_ridge", "hood", [-2.9,33.06,-2.5], [2.9,33.75,2.9], "fabric", front="trim", top="veil")
for side in ("l","r"):
    def mirror(l,r): return (l,r) if side == "l" else (-r,-l)
    l,r = mirror(-4.05,-2.8)
    cube("hood_frame_"+side, "hood", [l,25.25,-3.45], [r,31.6,3.4], "veil", front="silver", sides="trim")
    l,r = mirror(-3.9,-2.6)
    cube("hood_chin_"+side, "hood", [l,24.8,-3.68], [r,26.8,1.4], "fabric", front="trim")
    l,r = mirror(-2.01,-.53)
    cube("pale_eye_"+side, "hood", [l,28.6,-3.33], [r,29.61,-3.1], "eye")
    l,r = mirror(-7.3,-4.65)
    a = "arm_"+side
    cube("padded_shoulder_"+side, a, [l,21,-2.35], [r,25.3,2.38], "veil", sides="trim", top="trim")
    l,r = mirror(-6.85,-4.82)
    cube("arm_"+side, a, [l,14.6,-1.7], [r,22,1.75], "dark_fabric", top="veil", front="fabric")
    l,r = mirror(-6.87,-4.79)
    cube("cuff_"+side, a, [l,13.65,-1.88], [r,15,1.87], "seam", front="trim")
    l,r = mirror(-6.47,-5.07)
    cube("hand_"+side, a, [l,11.75,-1.32], [r,14,1.15], "skin", front="trim")
    l,r = mirror(-3.65,-.45)
    leg = "leg_"+side
    cube("leg_cloth_"+side, leg, [l,3.25,-1.95], [r,13.3,2.15], "dark_fabric", front="fabric")
    l,r = mirror(-3.46,-.62)
    cube("soft_boot_"+side, leg, [l,.7,-3.14], [r,3.75,1.8], "void", front="trim")
    l,r = mirror(-4.15,-.15)
    cube("lower_mantle_"+side, "hem_"+side, [l,3.7,2.66], [r,13.2,3.58], "fabric", sides="seam")
    l,r = mirror(-4,-2.15)
    cube("ripped_hem_"+side, "hem_"+side, [l,1.7,2.75], [r,5.1,3.74], "dark_fabric", front="trim")
    l,r = mirror(-3.95,-3.25)
    cube("mantle_hem_stitch_"+side, "hem_"+side, [l,4.35,3.59], [r,12.3,3.79], "seam", front="trim")
cube("upper_mantle", "mantle", [-5.0,12,2.42], [5,24.55,3.45], "fabric", sides="seam")
cube("spine_stitch", "mantle", [-.52,13.6,3.46], [.52,24.1,3.60], "seam", top="trim")
cube("mantle_sig", "mantle", [-1.03,20.15,3.47], [1.03,22.2,3.71], "silver", roll=45)
cube("mantle_piping_l", "mantle", [-4.62,13.8,3.42], [-4.22,23.5,3.64], "trim")
cube("mantle_piping_r", "mantle", [4.22,13.8,3.42], [4.62,23.5,3.64], "trim")

def clip(name, duration, bone_specs):
    obj = dict(name=name, uuid=uid("clip:"+name), length=duration, loop="loop", override=False, anim_time_update="",
               blend_weight="", start_delay="", loop_delay="", snapping=24, selected=name=="shadow_glide", animators={})
    for bone, channels in bone_specs.items():
        keys=[]
        for channel, values in channels.items():
            for i,(time, vector) in enumerate(values):
                keys.append(dict(uuid=uid(f"{name}:{bone}:{channel}:{i}"), time=time, channel=channel,
                                 data_points=[dict(zip("xyz",vector))], interpolation="catmullrom"))
        obj["animators"][byname[bone]["uuid"]] = dict(name=bone, type="bone", rotation_global=False, keyframes=keys)
    return obj

def samples(*v): return list(zip((0,.3,.6,.9,1.2),v))
def continuous(a,b,chan="rotation"): return {chan:samples(a,b,a,b,a)}
glide = clip("shadow_glide",1.2,{
    "drift":{"position":samples((0,0.2,0),(0,1.05,0),(0,.2,0),(0,1.05,0),(0,.2,0)),
             "rotation":samples((-7,0,-1),(-9,0,2),(-7,0,1),(-9,0,-2),(-7,0,-1))},
    "torso":{"rotation":samples((-3,2,0),(-5,0,2),(-2,-2,0),(-4,0,-2),(-3,2,0))},
    "hood":{"rotation":samples((3,-3,-1),(6,-1,-1),(4,4,0),(5,1,1),(3,-3,-1))},
    "arm_l":{"rotation":samples((12,0,-7),(3,-1,-10),(-13,0,-5),(-1,1,-9),(12,0,-7))},
    "arm_r":{"rotation":samples((-13,0,7),(-1,1,9),(12,0,5),(3,-1,10),(-13,0,7))},
    "leg_l":{"rotation":samples((-12,2,-2),(0,0,-1),(11,0,1),(1,0,0),(-12,2,-2))},
    "leg_r":{"rotation":samples((11,-2,2),(1,0,0),(-12,0,-1),(0,0,1),(11,-2,2))},
    "mantle":{"rotation":samples((12,0,0),(17,1,-1),(12,0,0),(17,-1,1),(12,0,0))},
    "hem_l":{"rotation":samples((7,0,1),(3,2,0),(7,0,-2),(12,-1,0),(7,0,1))},
    "hem_r":{"rotation":samples((7,0,-1),(12,1,0),(7,0,2),(3,-2,0),(7,0,-1))},
})
still = clip("shadow_hover",1.2,{
    "drift":continuous((0,.05,0),(0,1.3,0),"position"),
    "hood":continuous((1,2,-1),(4,-2,1)),
    "arm_l":continuous((3,0,-5),(6,2,-6)),
    "arm_r":continuous((3,0,5),(6,-2,6)),
    "mantle":continuous((7,-1,0),(12,1,0)),
    "hem_l":continuous((4,1,-1),(8,0,1)),
    "hem_r":continuous((7,-1,1),(3,0,-1)),
})
blob=BytesIO(); tex.save(blob,format="PNG")
data=blob.getvalue()
model=dict(meta=dict(format_version="5.0", model_format="free", box_uv=False), name="Necromancer ritual echo",
           model_identifier="necromancer_echo", visible_box=[2,2,1], resolution=dict(width=WIDTH,height=HEIGHT),
           elements=elements, groups=groups, outliner=[root], textures=[dict(name="necromancer_echo.png", id="0",
           width=WIDTH,height=HEIGHT,uv_width=WIDTH,uv_height=HEIGHT, particle=False, file_format="png",
           render_mode="default", visible=True, internal=True, uuid=uid("texture"),
           source="data:image/png;base64,"+b64encode(data).decode())], animations=[glide,still])
out=ASSETS/"models/entity/necromancer_echo.bbmodel"; out.parent.mkdir(parents=True,exist_ok=True)
out.write_text(json.dumps(model,indent=2)+"\n",encoding="utf-8")
skin=ASSETS/"textures/entity/necromancer_echo.png"; skin.parent.mkdir(parents=True,exist_ok=True)
skin.write_bytes(data)
print(f"{len(elements)} cuboids, {len(groups)} bones, {len(model['animations'])} animation clips.")
