"""Generate the Plague vault block models and their pixel-art textures."""
import json
import math
import random
from pathlib import Path
from PIL import Image, ImageDraw

root = Path(__file__).resolve().parents[2] / 'src/main/resources/assets/necrocraft'
textures = root / 'textures/blocks'
faces = ('down', 'up', 'north', 'south', 'west', 'east')


def write(path, data):
    (root / path).write_text(json.dumps(data, indent=2) + '\n')


def cube(a, b, tex, sides=faces, cull=()):
    return {'from': a, 'to': b, 'faces': {side: dict(texture='#' + tex,
            **({'cullface': side} if side in cull else {})) for side in sides}}


def block(name, materials, elements, shading=True):
    tex = {k: 'necrocraft:blocks/plague_' + v for k, v in materials.items()}
    tex['particle'] = '#' + next(iter(materials))
    for piece in elements:
        if not shading:
            piece['shade'] = False
    write(f'blockstates/{name}.json', {'variants': {'normal': {'model': f'necrocraft:{name}'}}})
    write(f'models/block/{name}.json', {'parent': 'block/block', 'ambientocclusion': shading,
                                      'textures': tex, 'elements': elements})
    write(f'models/item/{name}.json', {'parent': f'necrocraft:block/{name}'})


block('plague_lantern', {'core': 'core', 'iron': 'iron'}, [
    cube([4, 3, 4], [12, 12.5, 12], 'core'),
    cube([3, 2, 3], [13, 4, 13], 'iron'),
    cube([3, 12, 3], [13, 14, 13], 'iron'),
    cube([6.5, 14, 6.5], [9.5, 16, 9.5], 'iron'),
    *(cube([x, 4, z], [x+1, 12, z+1], 'iron') for x in (3, 12) for z in (3, 12)),
    cube([3.4, 7, 3.4], [12.6, 8, 12.6], 'iron'),
], False)
block('plague_lightstone', {'light': 'lightstone'}, [cube([0, 0, 0], [16, 16, 16], 'light', faces, faces)], False)
block('plague_acid', {'liquid': 'acid'}, [cube([0, 0, 0], [16, 14, 16], 'liquid', faces[1:], faces[2:])], False)
block('plague_cocoon', {'silk': 'silk'}, [
    cube([6, 0, 6], [10, 2, 10], 'silk'), cube([4.5, 2, 4.5], [11.5, 4, 11.5], 'silk'),
    cube([3, 4, 3], [13, 10, 13], 'silk'), cube([4, 10, 4], [12, 13, 12], 'silk'),
    cube([5, 13, 5], [11, 15, 11], 'silk'), cube([7, 15, 7], [9, 16, 9], 'silk'),
])

for name, vanilla in [('plague_moss', 'cobblestone_mossy'), ('plague_brick', 'stonebrick_mossy'),
                      ('plague_cracked', 'stonebrick_cracked')]:
    element = cube([0, 0, 0], [16, 16, 16], 'stone', faces, faces)
    for i, face in enumerate(faces):
        element['faces'][face]['tintindex'] = i
    write(f'blockstates/{name}.json', {'variants': {'normal': {'model': f'necrocraft:{name}'}}})
    write(f'models/block/{name}.json', {'parent': 'block/block',
          'textures': {'stone': f'minecraft:blocks/{vanilla}', 'particle': '#stone'}, 'elements': [element]})
    write(f'models/item/{name}.json', {'parent': 'block/cube_all', 'textures': {'all': f'minecraft:blocks/{vanilla}'}})


def color(rgb):
    return tuple(max(0, min(255, int(x))) for x in rgb)


def tile(n, draw):
    image = Image.new('RGB', (32, 32))
    rng = random.Random(122 + len(n))
    for y in range(32):
        for x in range(32):
            image.putpixel((x, y), color(draw(x, y, rng)))
    image.save(textures / ('plague_' + n + '.png'))


def metal(x, y, rng):
    edge = max(0, 3 - min(x, 31-x, y, 31-y)) * 12
    n = rng.randrange(17) + edge
    return 12+n, 18+n, 14+n


def lightstone(x, y, rng):
    cell = min(x, y, 31-x, 31-y)
    seam = (y + x // 3 + int(3 * math.sin(x / 3))) % 14
    n = rng.randrange(19)
    if cell < 4 or seam > 4:
        return 18+n, 41+n, 22+n
    return 63+n*2, 210+n*2, 36+n*3


tile('iron', metal)
tile('lightstone', lightstone)
tile('silk', lambda x, y, r: tuple(c + r.randrange(14) + (34 if (y+x//3)%8 < 2 else 0)
                                       for c in (100, 105, 77)))


def animated(name, frames, tick, draw):
    image = Image.new('RGBA', (32, 32 * frames))
    for f in range(frames):
        for y in range(32):
            for x in range(32):
                image.putpixel((x, 32*f+y), color(draw(x, y, f*2*math.pi/frames)))
    image.save(textures / f'plague_{name}.png')
    write(f'textures/blocks/plague_{name}.png.mcmeta', {'animation': {'frametime': tick, 'interpolate': True}})


def acid(x, y, t):
    w = (math.sin(x*math.pi/8 + y*math.pi/16 + t) + math.sin(y*math.pi/8 - t * 2)) / 2
    ripple = 80 if abs(w - .55) < .07 else 0
    return 27 + 18*w + ripple, 149 + 51*w + ripple, 27 + 29*w + ripple*.45, 203 + 22*w


def flame(x, y, t):
    w = max(0, 1 - math.hypot(x-16+math.sin(y*.25+t)*3, (y-17)*.62)/15)
    return 31 + 199*w, 119 + 139*w, 31 + 126*w, 255


animated('acid', 16, 2, acid)
animated('core', 12, 2, flame)

def pipe_metal(x, y, rng):
    n = rng.randrange(13)
    return 38+n, 43+n, 41+n


def pipe_rim(x, y, rng):
    n = rng.randrange(19)
    return (94+n, 75+n, 47+n) if (x+y)%9 < 4 else (48+n, 99+n, 79+n)


tile('pipe_iron', pipe_metal)
tile('pipe_rim', pipe_rim)
materials = {'iron': 'pipe_iron', 'rim': 'pipe_rim'}
tex = {k: 'necrocraft:blocks/plague_' + v for k, v in materials.items()}
tex['particle'] = '#iron'


def pipe_model(name, pieces):
    write(f'models/block/{name}.json', {'parent': 'block/block', 'textures': tex, 'elements': pieces})


joint = [cube([5, 4, 5], [11, 12, 11], 'iron'), cube([4, 5, 4], [12, 11, 12], 'rim'),
         cube([4, 6, 4], [12, 10, 12], 'iron')]
pipe_model('plague_pipe_body', joint)
connections = []
for face, axis, positive in [('down', 1, False), ('up', 1, True), ('north', 2, False),
                             ('south', 2, True), ('west', 0, False), ('east', 0, True)]:
    def section(lo, hi, edge, mat, ends=True):
        a, b = [edge]*3, [16-edge]*3
        a[axis], b[axis] = (16-hi, 16-lo) if positive else (lo, hi)
        opposite = {'down':'up', 'up':'down', 'north':'south', 'south':'north', 'west':'east', 'east':'west'}
        sides = faces if ends else [f for f in faces if f not in (face, opposite[face])]
        return cube(a, b, mat, sides)
    name = f'plague_pipe_{face}'
    pipe_model(name, [section(0, 5, 5.5, 'iron', False), section(1, 2.7, 4, 'rim'),
                      section(0, 1, 5, 'rim', False)])
    connections.append({'when': {face: 'true'}, 'apply': {'model': f'necrocraft:{name}'}})
write('blockstates/plague_pipe.json', {'multipart': [
    {'apply': {'model': 'necrocraft:plague_pipe_body'}}, *connections]})
write('models/item/plague_pipe.json', {'parent': 'necrocraft:block/plague_pipe_body'})
