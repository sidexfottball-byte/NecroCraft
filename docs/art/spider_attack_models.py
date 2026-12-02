"""Export editable Blockbench cuboids and the identical in-game spider effects."""
import base64
import gzip
import io
import json
import random
import struct
import uuid
from pathlib import Path

from PIL import Image, ImageDraw
from spider_incubator import add, rot, sub


ROOT = Path(__file__).resolve().parents[2]
ART = ROOT / 'docs/art/spider-attacks'
ASSETS = ROOT / 'src/main/resources/assets/necrocraft'
PALETTE = [(36, 84, 16), (87, 181, 32), (149, 238, 50), (223, 255, 110),
           (22, 107, 46), (89, 217, 101), (182, 255, 163), (174, 193, 145),
           (232, 241, 197), (147, 205, 59), (104, 144, 30), (211, 251, 118)]
FACES = ('north', 'east', 'south', 'west', 'up', 'down')
INDICES = ((3, 2, 1, 0), (2, 6, 5, 1), (6, 7, 4, 5), (7, 3, 0, 4), (7, 6, 2, 3), (0, 1, 5, 4))

# Each cuboid is centered around the effect origin, in Minecraft model pixels.
MODELS = {
    'acid_jet': [
        ('body', (-1.94,-1.68,-5), (2.04,1.74,3.8), 1),
        ('leading glob', (-1.34,-1.2,3.57), (1.28,1.11,6.2), 2),
        ('tip', (-.65,-.57,5.97), (.68,.55,7.3), 3),
        ('surface highlight', (-1.15,1.76,-1.4), (.57,2.05,3.35), 2),
        ('body side', (1.48,-.64,-3.9), (2.48,.81,2.5), 2),
        ('stepped trail', (-1.32,-1.16,-10), (1.49,1.17,-4.76), 1),
        ('trailing filament', (-.8,-.52,-15.8), (.95,.63,-10.03), 0),
        ('suspended bead', (2.8,-1.55,-8.7), (3.85,-.49,-7.2), 2),
        ('suspended bead 2', (-3.19,.12,-12.1), (-2.22,1.05,-10.85), 2),
    ],
    'crystal_bolt': [
        ('faceted core', (-1.7,-1.7,-4.75), (1.7,1.7,4.48), 4),
        ('upper facet', (-.83,1.69,-3.7), (.83,1.91,3.6), 6),
        ('right facet', (1.69,-1.05,-3.12), (1.96,.97,2.97), 5),
        ('tip facet', (-1.26,-1.26,4.29), (1.26,1.26,6.19), 5),
        ('tip 1', (-.82,-.82,5.99), (.82,.82,7.5), 5),
        ('tip 2', (-.41,-.41,7.32), (.41,.41,8.6), 6),
        ('tail facet', (-1.24,-1.24,-6.2), (1.24,1.24,-4.63), 5),
        ('tail tip', (-.56,-.56,-7.18), (.56,.56,-6.04), 4),
    ],
    'acid_splash': [
        ('crown', (-3.7,-.8,-2.4), (3.7,1.25,2.4), 2),
        ('arm left', (-6.5,1.3,-1.05), (-1.4,2.4,.3), 1),
        ('arm right', (2.6,1.3,-.25), (6.2,3.1,1), 2),
        ('arm front', (-.45,.95,2.42), (1.4,2.4,5.55), 1),
        ('drop high', (4.4,4.3,1.6), (5.7,5.7,2.8), 3),
        ('drop left', (-6.4,3.4,1.6), (-5.35,4.7,2.76), 2),
        ('drop back', (-1.35,4.3,-3.9), (-.32,5.65,-2.92), 3),
    ],
    'crystal_spikes': [
        ('central base', (-2.1,0,-2.1), (2.1,5.5,2.1), 4),
        ('central shaft', (-1.5,5.52,-1.5), (1.5,8,1.5), 5),
        ('central point', (-.75,8.02,-.75), (.75,9.5,.75), 6),
        ('left crystal', (-4.65,0,1.3), (-2.44,3.6,3.4), 5),
        ('left point', (-4.25,3.62,1.6), (-2.8,5.05,3), 6),
        ('right crystal', (2.53,0,-3.2), (4.35,2.85,-1.2), 4),
        ('right point', (2.9,2.87,-2.94), (4,4.25,-1.54), 5),
    ],
    'cocoon_cast': [
        ('silken shell', (-2.5,-2.55,-3), (2.5,2.55,3.3), 7),
        ('rounded front', (-1.83,-1.83,3.03), (1.83,1.83,4.35), 7),
        ('seal', (-.97,-.97,4.19), (.97,.97,5.13), 8),
        ('rounded back', (-1.72,-1.72,-4.41), (1.72,1.72,-2.86), 7),
        ('tail knot', (-.67,-.67,-5.34), (.67,.67,-4.23), 8),
        ('crossed silk left', (-2.75,-.53,-2.55), (-2.45,.53,2.54), 8),
        ('crossed silk top', (-.48,2.49,-2.78), (.48,2.75,2.86), 8),
    ],
    'parasite_pulse': [
        ('left slash', (-4.3,.1,-.4), (-2.3,2.05,.45), 9),
        ('right slash', (2.05,-.3,.18), (3.4,1.4,1.32), 11),
        ('center fang', (-.8,1.8,-1.25), (.53,3.35,-.24), 11),
        ('low fleck', (-.5,-1.7,1.16), (.47,-.66,2.2), 9),
    ],
}

ROTATIONS = {
    'acid_jet': {'body': (0,0,18), 'leading glob': (0,0,12), 'tip': (0,0,10),
                 'body side': (0,-5,0), 'stepped trail': (3,-4,-12),
                 'trailing filament': (4,-2,-17), 'suspended bead': (15,23,15)},
    'acid_splash': {'arm left': (0,0,-12), 'arm right': (0,0,18), 'arm front': (-20,0,0),
                    'drop high': (-9,0,26), 'drop left': (16,20,0)},
    'cocoon_cast': {'crossed silk left': (24,0,0), 'crossed silk top': (0,-24,0)},
    'parasite_pulse': {'left slash': (0,0,-31), 'right slash': (0,0,25), 'center fang': (0,0,15)},
}


def uid(name):
    return str(uuid.uuid5(uuid.NAMESPACE_URL, 'necrocraft/spider-attacks/' + name))


def make_atlas():
    atlas = Image.new('RGBA', (64, 64))
    draw = ImageDraw.Draw(atlas)
    rng = random.Random(9181)
    for i, color in enumerate(PALETTE):
        x, y = (i % 4) * 16, (i // 4) * 16
        for u in range(0, 16, 2):
            for v in range(0, 16, 2):
                light = rng.uniform(.86, 1.11) + (15 - v) * .007
                rgb = tuple(min(255, round(channel * light)) for channel in color)
                draw.rectangle((x+u, y+v, x+u+1, y+v+1), fill=rgb)
    return atlas


def export():
    ART.mkdir(exist_ok=True)
    atlas = make_atlas()
    atlas.save(ASSETS / 'textures/entity/spider_attacks.png')
    png = io.BytesIO()
    atlas.save(png, format='PNG')
    texture = 'data:image/png;base64,' + base64.b64encode(png.getvalue()).decode()
    mesh = io.BytesIO()
    mesh.write(b'SFX1' + bytes([len(MODELS)]))
    for model, cuboids in MODELS.items():
        elements = []
        mesh.write(struct.pack('>H', len(cuboids) * 6))
        for name, a, b, color in cuboids:
            x, y, z = a
            X, Y, Z = b
            points = ((x,y,z), (X,y,z), (X,Y,z), (x,Y,z), (x,y,Z), (X,y,Z), (X,Y,Z), (x,Y,Z))
            origin = [0,0,0] if model=='crystal_bolt' else [(low+high)/2 for low,high in zip(a,b)]
            rotation = (0,0,45) if model=='crystal_bolt' else ROTATIONS.get(model,{}).get(name,(0,0,0))
            if any(rotation):
                points = [add(origin,rot(sub(point,origin),rotation)) for point in points]
            u, v = (color % 4) * 16, (color // 4) * 16
            uv = [u+.5, v+.5, u+15.5, v+15.5]
            for indices in INDICES:
                mesh.write(struct.pack('>16f', *(xyz for index in indices for xyz in points[index]), *(value * 4 for value in uv)))
            elements.append(dict(name=name, type='cube', uuid=uid(model+'/'+name), origin=origin,
                                 rotation=rotation, box_uv=False, export=True, **{'from': a, 'to': b},
                                 faces={face: dict(uv=uv, texture=0) for face in FACES}))
        data = dict(meta=dict(format_version='4.10', model_format='free', box_uv=False), name=model,
                    resolution=dict(width=64,height=64), elements=elements,
                    textures=[dict(name='spider_attacks.png', id='0', uuid=uid('texture'), width=64, height=64,
                                   uv_width=64, uv_height=64, mode='bitmap', source=texture, saved=True, visible=True)],
                    outliner=[element['uuid'] for element in elements])
        (ART / (model+'.bbmodel')).write_text(json.dumps(data, indent=2)+'\n', encoding='utf-8')
    (ASSETS / 'models/entity/spider_attacks.mesh.gz').write_bytes(gzip.compress(mesh.getvalue(), mtime=0))


if __name__ == '__main__':
    export()
