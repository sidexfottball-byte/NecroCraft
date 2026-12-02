"""Export the Grey Lair's cuboid puzzle fixtures to Minecraft and Blockbench."""
import base64
import json
import uuid
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "src/main/resources/assets/necrocraft"
SOURCES = ROOT / "models/blockbench"
COLORS = {
    "slate": "abyss_control_slate",
    "iron": "abyss_control_iron",
    "shadow": "abyss_control_dark",
    "glass": "abyss_control_crystal",
    "light": "abyss_control_glow",
    "relief": "abyss_control_bolt",
}
FACES = ("north", "east", "south", "west", "up", "down")


def cube(name, start, end, texture):
    return {"name": name, "from": start, "to": end,
            "faces": {face: {"texture": "#" + texture} for face in FACES}}


def save(name, parts, blockbench=True):
    textures = {key: "necrocraft:blocks/" + value for key, value in COLORS.items()}
    game = {"parent": "block/block", "textures": {"particle": textures["slate"], **textures},
            "elements": parts}
    path = ASSETS / "models/block" / (name + ".json")
    path.write_text(json.dumps(game, indent=2) + "\n", encoding="utf-8")
    if not blockbench:
        return
    names = list(COLORS)
    embedded = []
    for key, filename in COLORS.items():
        image = (ASSETS / "textures/blocks" / (filename + ".png")).read_bytes()
        embedded.append({"name": filename + ".png", "id": str(names.index(key)),
                         "namespace": "necrocraft", "folder": "blocks",
                         "width": 16, "height": 16, "uv_width": 16, "uv_height": 16,
                         "uuid": str(uuid.uuid5(uuid.NAMESPACE_URL, filename)),
                         "source": "data:image/png;base64," + base64.b64encode(image).decode("ascii")})
    elements = []
    for index, part in enumerate(parts):
        element = {**part, "type": "cube", "uuid": str(uuid.uuid5(uuid.NAMESPACE_URL, f"{name}/{index}"))}
        x0, y0, z0 = part["from"]
        x1, y1, z1 = part["to"]
        uv = {"north": [16-x1,16-y1,16-x0,16-y0], "south": [x0,16-y1,x1,16-y0],
              "east": [16-z1,16-y1,16-z0,16-y0], "west": [z0,16-y1,z1,16-y0],
              "up": [x0,z0,x1,z1], "down": [x0,16-z1,x1,16-z0]}
        element["faces"] = {face: {"uv": uv[face], "texture": names.index(info["texture"][1:])}
                            for face, info in part["faces"].items()}
        elements.append(element)
    project = {"meta": {"format_version": "4.10", "model_format": "java_block", "box_uv": False},
               "name": name, "resolution": {"width": 16,"height": 16}, "elements": elements,
               "outliner": [element["uuid"] for element in elements], "textures": embedded}
    (SOURCES / (name + ".bbmodel")).write_text(json.dumps(project, indent=2) + "\n", encoding="utf-8")


base = [cube("Stone base", [1,0,1], [15,2,15], "slate"),
        cube("Bevelled bed", [3,2,3], [13,4,13], "iron")]
mirror = base + [cube("Pivot", [6,4,6], [10,6,10], "iron"),
                 cube("Mirror body", [3,6,3], [13,11,13], "shadow"),
                 cube("Silver facing", [4,7,2.95], [12,10.95,4.1], "glass"),
                 cube("Silver side", [11.9,7,4.1], [13.05,10.95,12], "glass"),
                 cube("North port", [6.9,9,0], [9.1,10.6,3.8], "light"),
                 cube("East port", [12.4,9,6.9], [16,10.6,9.1], "light"),
                 cube("Front compass inlay", [7,10.98,3.3], [9,11.38,7.9], "relief"),
                 cube("Side compass inlay", [8.8,10.98,7.2], [12.7,11.4,8.7], "relief")]
save("abyss_mirror_pedestal", mirror)

for name, lens in (("abyss_beam_source", "light"), ("abyss_beam_receiver", "glass")):
    pieces = base + [cube("Stone socket", [3,4,4], [13,13,12], "slate"),
                     cube("Recessed face", [4.5,6.1,3.1], [11.5,11.6,4], "shadow"),
                     cube("Lens guard", [5.5,7.2,2.1], [10.5,11.4,3.15], "iron"),
                     cube("Glass prism", [6.7,8.3,1.35], [9.3,10.7,2.14], lens),
                     cube("Cap", [4,13,5], [12,14,11], "iron"),
                     cube("Lock", [7,14,7], [9,14.4,9], "relief")]
    save(name, pieces)
    if name.endswith("receiver"):
        save(name+"_on", [piece if piece["name"]!="Glass prism" else
                          cube("Charged prism", piece["from"],piece["to"],"light") for piece in pieces], False)

glyphs = [
    ("..#..", ".#.#.", "#...#", ".#.#.", "..#.."),
    ("..#..", ".###.", "#####", "..#..", "..#.."),
    ("#...#", ".#.#.", "..#..", ".#.#.", "#...#"),
]
panel = [cube("Carved slate", [1,0,1], [15,1.2,15], "slate"),
         cube("Recessed inscription", [3,1.19,3], [13,1.37,13], "shadow")]
for x,z in [(2,2),(2,13),(13,2),(13,13)]:
    panel.append(cube("Rivet",[x,1.1,z],[x+1,1.48,z+1],"iron"))
save("abyss_rune_blank", panel)
for index, glyph in enumerate(glyphs):
    for suffix, texture in (("", "relief"), ("_lit", "light")):
        tiles = [cube("Carved mark", [4+c*1.6,1.32,4+r*1.6], [5.6+c*1.6,1.55,5.6+r*1.6], texture)
                 for r,row in enumerate(glyph) for c,bit in enumerate(row) if bit=="#"]
        save(f"abyss_rune_{index}{suffix}", panel+tiles, not suffix)

celestial = [
    ("..#..", ".###.", "#####", ".....", "....."),
    (".###.", "#####", "#####", "#####", ".###."),
    (".....", ".....", "#####", ".###.", "..#.."),
    ("#####", "....#", "..###", ".....", "..#.."),
]
for index,glyph in enumerate(celestial):
    tiles=[cube("Engraved symbol",[4+c*1.6,1.35,4+r*1.6],[5.6+c*1.6,1.56,5.6+r*1.6],"relief")
           for r,row in enumerate(glyph) for c,bit in enumerate(row) if bit=="#"]
    save(f"abyss_sun_tablet_{index}",panel+tiles)

blockstates = ASSETS / "blockstates"
for name in ("abyss_mirror_pedestal", "abyss_beam_source", "abyss_beam_receiver"):
    variants = {}
    for y, facing in enumerate(FACES[:4]):
        for lit in (False,True):
            key = f"facing={facing},lit={str(lit).lower()}"
            variants[key] = {"model": "necrocraft:" + name + ("_on" if lit and name.endswith("receiver") else ""), "y": y*90}
    (blockstates / (name + ".json")).write_text(json.dumps({"variants": variants}, indent=2)+"\n", encoding="utf-8")
runes = {f"kind={kind}": {"model": "necrocraft:" + model}
         for kind,model in enumerate(["abyss_rune_blank"] +
                                     [f"abyss_rune_{i}" for i in range(3)] +
                                     [f"abyss_rune_{i}_lit" for i in range(3)] +
                                     [f"abyss_sun_tablet_{i}" for i in range(4)])}
(blockstates / "abyss_rune_plate.json").write_text(json.dumps({"variants": runes},indent=2)+"\n",encoding="utf-8")
