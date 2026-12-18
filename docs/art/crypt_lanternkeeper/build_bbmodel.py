import base64, io, json, sys, uuid
sys.path.insert(0, __import__("os").path.dirname(__import__("os").path.abspath(__file__)))
from model import BONES, CUBES, ANIMS, box_uv_faces, cube_size, make_texture, TEX_W, TEX_H

out_dir = sys.argv[1]
ns = uuid.UUID("7d1c3b52-0000-4000-8000-00000000c0de")
U = lambda s: str(uuid.uuid5(ns, s))

tex = make_texture()
tex.save(f"{out_dir}/crypt_lanternkeeper.png")
buf = io.BytesIO(); tex.save(buf, "PNG")
src = "data:image/png;base64," + base64.b64encode(buf.getvalue()).decode()

elements = []
for name, bone, f, t, off in CUBES:
    size = cube_size((name, bone, f, t, off))
    faces = {k: {"uv": v, "texture": 0} for k, v in box_uv_faces(size, off).items()}
    elements.append({
        "name": name, "box_uv": True, "rescale": False, "locked": False,
        "render_order": "default", "allow_mirror_modeling": True,
        "from": list(f), "to": list(t), "autouv": 0, "color": 0,
        "origin": [(f[i] + t[i]) / 2 for i in range(3)],
        "uv_offset": list(off), "faces": faces, "type": "cube", "uuid": U("cube:" + name)})

def group(bname):
    pivot = [b for b in BONES if b[0] == bname][0][2]
    children = [U("cube:" + c[0]) for c in CUBES if c[1] == bname]
    children += [group(b[0]) for b in BONES if b[1] == bname]
    return {"name": bname, "origin": list(pivot), "rotation": [0, 0, 0], "color": 0,
            "uuid": U("bone:" + bname), "export": True, "mirror_uv": False, "isOpen": True,
            "locked": False, "visibility": True, "autouv": 0, "children": children}

outliner = [group(b[0]) for b in BONES if b[1] is None]

animations = []
for aname, a in ANIMS.items():
    animators = {}
    for bname, chans in a["bones"].items():
        kfs = []
        for ch, keys in chans.items():
            for (tm, v, interp) in keys:
                kfs.append({"channel": ch, "data_points": [{"x": f"{v[0]:g}", "y": f"{v[1]:g}", "z": f"{v[2]:g}"}],
                            "uuid": U(f"kf:{aname}:{bname}:{ch}:{tm}"), "time": tm, "color": -1,
                            "interpolation": interp})
        animators[U("bone:" + bname)] = {"name": bname, "type": "bone", "keyframes": kfs}
    animations.append({"uuid": U("anim:" + aname), "name": f"animation.crypt_lanternkeeper.{aname}",
                       "loop": a["loop"], "override": False, "length": a["length"], "snapping": 20,
                       "selected": False, "anim_time_update": "", "blend_weight": "", "start_delay": "",
                       "loop_delay": "", "animators": animators})

model = {
    "meta": {"format_version": "4.10", "model_format": "modded_entity", "box_uv": True},
    "name": "crypt_lanternkeeper", "model_identifier": "", "modded_entity_entity_class": "EntityCryptLanternkeeper",
    "modded_entity_version": "1.12", "modded_entity_flip_y": True,
    "visible_box": [1, 2, 0], "variable_placeholders": "", "variable_placeholder_buttons": [],
    "timeline_setups": [], "unhandled_root_fields": {},
    "resolution": {"width": TEX_W, "height": TEX_H},
    "elements": elements, "outliner": outliner,
    "textures": [{"path": "", "name": "crypt_lanternkeeper.png", "folder": "", "namespace": "", "id": "0",
                  "width": TEX_W, "height": TEX_H, "uv_width": TEX_W, "uv_height": TEX_H, "particle": False,
                  "use_as_default": False, "layers_enabled": False, "render_mode": "default",
                  "render_sides": "auto", "frame_time": 1, "frame_order_type": "loop", "frame_order": "",
                  "frame_interpolate": False, "visible": True, "internal": True, "saved": False,
                  "uuid": U("texture"), "relative_path": "", "source": src}],
    "animations": animations,
}
json.dump(model, open(f"{out_dir}/crypt_lanternkeeper.bbmodel", "w"), indent=1)
print("ok", len(elements), "cubes", len(animations), "anims")
