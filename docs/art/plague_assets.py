"""Generate the Plague vault block models and their pixel-art textures."""
import json
import math
import random
from pathlib import Path
from PIL import Image, ImageDraw
from model_faces import clean_faces

root = Path(__file__).resolve().parents[2] / 'src/main/resources/assets/necrocraft'
textures = root / 'textures/blocks'
faces = ('down', 'up', 'north', 'south', 'west', 'east')


def write(path, data):
    if path.startswith('models/block/'):
        data = clean_faces(data)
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
write('blockstates/plague_moat.json', {'variants': {'normal': {'model': 'necrocraft:plague_acid'}}})
write('models/item/plague_moat.json', {'parent': 'necrocraft:block/plague_acid'})
write('blockstates/plague_pit.json', {'variants': {'normal': {'model': 'necrocraft:plague_acid'}}})
write('models/item/plague_pit.json', {'parent': 'necrocraft:block/plague_acid'})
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
block('plague_husk', {'shell':'husk'}, [cube([0,0,0],[16,16,16],'shell',faces,faces)])
def husk(x,y,r):
    groove=(y+int(3*math.sin(x/7)))%13
    ridge=0 if groove<3 else 22 if groove<5 else 9
    n=r.randrange(14)+ridge
    return 52+n,62+n,32+int(.65*n)
tile('husk',husk)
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

def grate(x,y,t=None):
    slot = 4 < x < 27 and 2 <= y % 8 <= 5
    n = (x*13 + y*7) & 7
    if t is None:
        return (14+n,19+n,15+n,255) if slot else (49+n,56+n,48+n,255)
    pulse = (.5+.5*math.sin(y*math.pi/8-t))**2
    if slot:
        return 54+197*pulse,30+158*pulse,13+50*pulse,255
    return 75+n,59+n,37+n,255

tile('overflow_grate', lambda x,y,r: grate(x,y)[:3])
animated('overflow_warning', 16, 2, grate)
channel='plague_overflow_channel'
for suffix,material in (('dry','overflow_grate'),('warning','overflow_warning')):
    name=channel+'_'+suffix
    write(f'models/block/{name}.json', {'parent':'block/block','ambientocclusion':False,
        'textures':{'metal':f'necrocraft:blocks/plague_{material}','particle':'#metal'},
        'elements':[cube([0,0,0],[16,1,16],'metal',faces[1:])]})
write(f'blockstates/{channel}.json',{'variants':{f'phase={i}':{'model':'necrocraft:'+model}
    for i,model in enumerate((channel+'_dry',channel+'_warning','plague_acid'))}})
write(f'models/item/{channel}.json',{'parent':f'necrocraft:block/{channel}_dry'})

latch='plague_overflow_latch'
for cut,suffix in ((False,'armed'),(True,'cut')):
    height=5 if cut else 11
    write(f'models/block/{latch}_{suffix}.json', {'parent':'block/block','textures':{
        'body':'necrocraft:blocks/plague_iron','handle':'necrocraft:blocks/plague_lightstone' if cut else 'minecraft:blocks/hardened_clay_stained_orange',
        'particle':'#body'},'elements':[
            cube([3,2,14],[13,14,16],'body'), cube([6,4,12],[10,12,14],'body'),
            cube([7,height,9],[9,height+2,13],'body'), cube([5,height-1,8],[11,height+3,10],'handle')]})
write(f'blockstates/{latch}.json',{'variants':{
    f'facing={face},lit={lit}':{'model':f'necrocraft:{latch}_{suffix}','y':i*90}
    for i,face in enumerate(('north','east','south','west')) for lit,suffix in (('false','armed'),('true','cut'))}})
write(f'models/item/{latch}.json',{'parent':f'necrocraft:block/{latch}_armed'})

def tether_glint(x,y,t):
    wave = (.5 + .5*math.sin((x+y)*math.pi/12 - t))**3
    n = ((x*19 + y*7) & 7)
    return 129 + 82*wave+n, 150 + 88*wave+n, 125 + 90*wave+n, 255

animated('tether_glint', 16, 2, tether_glint)
tile('tether_slack', lambda x,y,r: (111+r.randrange(16), 115+r.randrange(13), 87+r.randrange(13)))
variants = {}
for loose in (False, True):
    for axis in range(3):
        model_name = f'plague_tether_{axis}' + ('_loose' if loose else '')
        if axis == 2:
            a,b = ([7,7,7],[9,21,9]) if loose else ([7.25,0,7.25],[8.75,24,8.75])
            pieces = [cube(a,b,'silk')]
        else:
            pieces = []
            for lo,hi,y in ([(0,4,7),(4,12,4),(12,16,7)] if loose else [(0,16,7)]):
                a,b = ([7,y,lo],[9,y+2,hi]) if axis==0 else ([lo,y,7],[hi,y+2,9])
                pieces.append(cube(a,b,'silk'))
        write(f'models/block/{model_name}.json', {'parent':'block/block','ambientocclusion':False,'textures':{
            'silk':'necrocraft:blocks/plague_tether_'+('slack' if loose else 'glint'),'particle':'#silk'},'elements':pieces})
        variants[f'axis={axis},loose={str(loose).lower()}'] = {'model':'necrocraft:'+model_name}
write('blockstates/plague_tether.json',{'variants':variants})
write('models/item/plague_tether.json',{'parent':'necrocraft:block/plague_tether_0'})
write('models/block/plague_gallery_cocoon_loose.json',{'parent':'block/block','textures':{
    'silk':'necrocraft:blocks/plague_silk','particle':'#silk'},'elements':[
    cube([6,13,6],[10,16,10],'silk'),cube([4,10,4],[12,13,12],'silk'),
    cube([3,5,4],[5,11,12],'silk'),cube([11,3,4],[13,11,12],'silk'),
    cube([5,8,10],[11,11,13],'silk')]})
write('blockstates/plague_gallery_cocoon.json',{'variants':{
    f'axis={axis},loose={str(loose).lower()}':{'model':'necrocraft:'+('plague_gallery_cocoon_loose' if loose else 'plague_cocoon')}
    for axis in range(3) for loose in (False,True)}})
write('models/item/plague_gallery_cocoon.json',{'parent':'necrocraft:block/plague_cocoon'})

def mural(kind):
    name = 'plague_glyph_' + kind
    ink = Image.new('L',(32,32))
    draw = ImageDraw.Draw(ink)
    if kind == 'fang':
        draw.polygon([(7,7),(13,4),(23,5),(26,10),(24,15),(20,20),(16,27),(13,29),
                      (12,27),(15,22),(17,16),(16,12),(13,10),(9,13),(6,12)],fill=255)
        draw.line([(8,15),(14,14),(13,19)],fill=255,width=2)
    elif kind == 'paw':
        draw.polygon([(5,10),(9,8),(12,11),(11,17),(7,16)],fill=255)
        draw.polygon([(13,7),(16,4),(19,7),(19,14),(14,15)],fill=255)
        draw.polygon([(22,8),(26,7),(28,11),(24,16),(21,14)],fill=255)
        draw.polygon([(7,22),(11,19),(13,16),(18,17),(21,19),(26,22),(24,27),(19,26),(15,29),(10,27)],fill=255)
    elif kind == 'skull':
        draw.polygon([(8,8),(13,5),(20,5),(25,8),(27,14),(24,19),(22,21),(22,27),
                      (10,27),(10,21),(7,19),(5,14)],fill=255)
        draw.polygon([(8,12),(13,13),(14,16),(11,18),(8,16)],fill=0)
        draw.polygon([(18,16),(20,13),(24,12),(24,16),(22,18)],fill=0)
        draw.polygon([(16,17),(18,21),(14,21)],fill=0)
        for x in (13,17,20): draw.line((x,24,x,27),fill=0,width=1)
    elif kind == 'eye':
        draw.polygon([(3,16),(10,9),(17,7),(25,11),(29,16),(23,22),(15,24),(8,21)],outline=255,width=2)
        draw.polygon([(16,10),(20,16),(16,22),(12,16)],fill=255)
    elif kind == 'crown':
        draw.polygon([(5,8),(11,16),(16,6),(21,16),(27,8),(24,24),(8,24)],outline=255,width=2)
        draw.line((9,27,23,27),fill=255,width=2)
    else:
        draw.polygon([(16,13),(5,6),(4,16),(11,22),(16,17),(21,22),(28,16),(27,6)],outline=255,width=2)
        draw.line((16,9,16,26),fill=255,width=2)
    # Short marks around the glyph suggest hand-painted script, not a plaque or a font.
    draw.line([(4,24),(6,26),(6,29)],fill=255,width=1)
    draw.line([(26,23),(28,21),(28,19)],fill=255,width=1)
    draw.point([(4,20),(28,25),(11,3)],fill=255)
    pigment = Image.new('RGBA',ink.size)
    rng = random.Random(name)
    for y in range(32):
        for x in range(32):
            if ink.getpixel((x,y)) and rng.random() > .075:
                dust = rng.randrange(-37,24) - (16 if y in (10,21) else 0)
                pigment.putpixel((x,y),color((197+dust,161+dust,107+dust,255)))
    pigment.save(textures / (name+'.png'))
    for suffix, img in (('',pigment),('_set',pigment.copy())):
        if suffix:
            for y in range(32):
                for x in range(32):
                    r,g,b,a = img.getpixel((x,y))
                    if a: img.putpixel((x,y),(min(255,r+28),min(255,g+43),min(255,b+32),255))
            d = ImageDraw.Draw(img)
            for x in (10,15,20): d.rectangle((x,30,x+1,31), fill='#e4e6a0')
            img.save(textures / (name+suffix+'.png'))
        pl = cube([0,0,15.75],[16,16,16],'paint',('north',))
        write(f'models/block/{name+suffix}.json',{'parent':'block/block','ambientocclusion':False,
              'textures':{'paint':f'necrocraft:blocks/{name+suffix}','particle':'#paint'},'elements':[pl]})
    write(f'blockstates/{name}.json', {'variants':{
        f'facing={face},mark={mark}': {'model': 'necrocraft:'+variant,'y':index*90}
        for index,face in enumerate(('north','east','south','west'))
        for mark,variant in enumerate((name,'plague_glyph_cover',name+'_set'))}})
    write(f'models/item/{name}.json',{'parent':'item/generated','textures':{'layer0':f'necrocraft:blocks/{name}'}})


for glyph in ('fang','paw','skull','eye','crown','moth'):
    mural(glyph)

cover = Image.new('RGBA',(32,32))
rim = ImageDraw.Draw(cover)
rim.polygon([(2,5),(5,2),(27,2),(30,5),(30,27),(27,30),(5,30),(2,27)],fill='#7e7561',outline='#292923',width=2)
rim.rectangle((6,6,26,26),fill='#524e43',outline='#a09477')
rim.rectangle((11,12,21,21),fill='#38372f',outline='#b39764',width=2)
rim.line((13,17,19,17),fill='#dfbf83',width=2)
for x,y in ((5,5),(26,5),(5,26),(26,26)): rim.rectangle((x,y,x+1,y+1),fill='#c4b798')
cover.save(textures/'plague_glyph_cover.png')
face = cube([0,0,15.75],[16,16,16],'paint',('north',))
write('models/block/plague_glyph_cover.json',{'parent':'block/block','ambientocclusion':False,
      'textures':{'paint':'necrocraft:blocks/plague_glyph_cover','particle':'#paint'},'elements':[face]})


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


def pipe_model(name, pieces, **extra):
    write(f'models/block/{name}.json', {'parent': 'block/block', 'textures': dict(tex, **extra), 'elements': pieces})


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
def flow_window(x, y, t, phase):
    if min(x, y, 31-x, 31-y) < 3:
        return 55, 94, 73, 255
    wave = 0 if phase == 0 else (.5+.5*math.cos(t - (phase-1)*math.pi/2 -(x+y)*.135))**3
    bubble = 24 if phase and (x*19 + y*11) % 59 < 3 else 0
    return 18+85*wave, 31+186*wave+bubble, 26+105*wave, 255

windows = []
for i in range(5):
    name = f'plague_pipe_window_{i}'
    if i == 0:
        tile('pipe_window_0', lambda x,y,r: flow_window(x,y,0,0)[:3])
    else:
        animated(f'pipe_window_{i}', 24, 1, lambda x,y,t: flow_window(x,y,t,i))
    pieces = [cube([5,6.25,3.98],[11,9.75,4.0],'glass',('north',)),
              cube([5,6.25,12],[11,9.75,12.02],'glass',('south',)),
              cube([3.98,6.25,5],[4,9.75,11],'glass',('west',)),
              cube([12,6.25,5],[12.02,9.75,11],'glass',('east',)),
              cube([5,12,5],[11,12.02,11],'glass',('up',)),
              cube([5,3.98,5],[11,4,11],'glass',('down',))]
    for piece in pieces:
        piece['shade'] = False
        for side in piece['faces'].values():
            side['uv'] = [0,0,16,16]
    pipe_model(name, pieces, glass=f'necrocraft:blocks/{name}')
    windows.append({'when': {'flow': str(i)}, 'apply': {'model': f'necrocraft:{name}'}})
write('blockstates/plague_pipe.json', {'multipart': [
    {'apply': {'model': 'necrocraft:plague_pipe_body'}}, *connections, *windows]})
write('models/item/plague_pipe.json', {'parent': 'necrocraft:block/plague_pipe_body'})

# Pump hardware: moving and idle models share the same frame and fittings.
def gauge_face():
    frames = 24
    img = Image.new('RGB', (32, 32), '#b9b18b')
    draw = ImageDraw.Draw(img)
    draw.ellipse((1, 1, 30, 30), fill='#d7cb9e', outline='#574d3f', width=2)
    for i in range(9):
        a = math.radians(145 + 32 * i)
        c, s = math.cos(a), math.sin(a)
        draw.line((16+11*c, 16+11*s, 16+13*c, 16+13*s), fill='#784339' if i >= 7 else '#313a34', width=2)
    sheet = Image.new('RGB', (32, 32 * frames))
    for i in range(frames):
        frame = img.copy()
        ink = ImageDraw.Draw(frame)
        a = -1.05 + .23 * math.sin(2 * math.pi * i / frames)
        ink.line((16, 16, 16+11*math.cos(a),16+11*math.sin(a)), fill='#9b3e36', width=2)
        ink.ellipse((14, 14, 18, 18), fill='#302c27')
        sheet.paste(frame, (0, i*32))
    sheet.save(textures / 'plague_pump_dial.png')
    a = math.radians(145)
    draw.line((16,16,16+11*math.cos(a),16+11*math.sin(a)), fill='#9b3e36', width=2)
    draw.ellipse((14,14,18,18), fill='#302c27')
    img.save(textures / 'plague_pump_dial_idle.png')
    write('textures/blocks/plague_pump_dial.png.mcmeta', {'animation': {'frametime': 2, 'interpolate': True}})


gauge_face()
def pump_liquid(x, y, t):
    wave = .5 + .5 * math.sin((x + 2*y) * math.pi / 8 - t + .45 * math.sin(y * math.pi / 8))
    return 35 + 34*wave, 111 + 80*wave, 51 + 40*wave, 255


animated('pump_liquid', 20, 2, pump_liquid)
tile('pump_liquid_idle', lambda x,y,r: (15+r.randrange(7), 35+r.randrange(8), 31+r.randrange(8)))
tile('pump_handle', lambda x,y,r: (107+r.randrange(42), 61+r.randrange(34), 38+r.randrange(23)))


def fixture(suffix, pieces):
    name = 'plague_' + suffix
    indicator = suffix != 'valve'
    variants = {}
    for i, face in enumerate(('north','east','south','west')):
        if indicator:
            for active, variant in [('true',name),('false',name+'_idle')]:
                variants[f'active={active},facing={face}'] = {'model': 'necrocraft:'+variant, 'y': i*90}
        else:
            variants['facing='+face] = {'model': 'necrocraft:'+name, 'y': i*90}
    write(f'blockstates/{name}.json', {'variants': variants})
    for mode in ('', '_idle') if indicator else ('',):
        pipe_model(name+mode, pieces, dial='necrocraft:blocks/plague_pump_dial'+mode,
                   liquid='necrocraft:blocks/plague_pump_liquid'+mode, handle='necrocraft:blocks/plague_pump_handle')
    write(f'models/item/{name}.json', {'parent': 'necrocraft:block/'+name,
        'display': {'gui': {'rotation':[22,155,0], 'translation':[0,0,0], 'scale':[.85,.85,.85]}}})


mount = [cube([3,3,11], [13,13,15], 'iron'), cube([4,4,10], [12,12,12], 'rim'),
         *(cube([x,y,9], [x+1.2,y+1.2,11], 'iron') for x in (4,10.8) for y in (4,10.8))]
wheel = []
for x0,y0,x1,y1 in [(5,13,11,14.6),(5,1.4,11,3),(.9,5,2.7,11),(13.3,5,15.1,11),
                     (2.1,10.8,5.2,13.5),(10.8,10.8,13.9,13.5),(2.1,2.5,5.2,5.2),(10.8,2.5,13.9,5.2)]:
    wheel.append(cube([x0,y0,.85], [x1,y1,3], 'handle'))
wheel += [cube([6.8,2.4,1.25],[9.2,13.6,2.8],'iron'),
    cube([2.4,6.8,1.25],[13.6,9.2,2.8],'iron'), cube([6,6,.5],[10,10,3.6],'rim')]
body = mount + [cube([6.65,6.65,3.6],[9.35,9.35,11],'iron')]
fixture('valve', body)
pipe_model('plague_valve_wheel', wheel, handle='necrocraft:blocks/plague_pump_handle')
pipe_model('plague_valve_display', body + wheel, handle='necrocraft:blocks/plague_pump_handle')
write('models/item/plague_valve_wheel.json', {'parent': 'necrocraft:block/plague_valve_wheel'})
write('models/item/plague_valve.json', {'parent': 'necrocraft:block/plague_valve_display',
      'display': {'gui': {'rotation':[22,155,0], 'translation':[0,0,0], 'scale':[.85,.85,.85]}}})

dial = cube([3.4,3.4,3.4],[12.6,12.6,4.2],'iron')
dial['faces']['north'] = {'texture':'#dial','uv':[0,0,16,16]}
fixture('gauge', mount + [cube([2.2,2.2,4],[13.8,13.8,10],'iron'),
    cube([2.5,2.5,3.6],[13.5,13.5,5],'rim'), dial, cube([6.3,.5,7],[9.7,2.5,11],'rim')])

fixture('sight', [cube([0,4,6],[16,12,13],'iron'), cube([1,3,4],[4,13,13.5],'rim'),
    cube([12,3,4],[15,13,13.5],'rim'), cube([4,4,4.75],[12,12,6],'rim'),
    cube([4.7,5.1,4.2],[11.3,10.9,5.2],'liquid'), cube([4.7,10.3,4],[11.3,10.9,4.2],'rim'),
    cube([4.7,5.1,4],[11.3,5.7,4.2],'rim')])

fixture('outlet', mount + [cube([4,6,3],[12,11,12],'iron'), cube([3.7,5,3],[12.3,11.5,5],'rim'),
    cube([4.5,3.5,2],[11.5,8.4,7],'iron'),
    cube([3.5,2.5,1],[12.5,3.5,8],'rim', ['down','north','south','west','east']),
    cube([3.5,3.5,1],[4.5,5.5,8],'rim'), cube([11.5,3.5,1],[12.5,5.5,8],'rim'),
    cube([4.6,3.51,1.9],[11.4,4.65,2.2],'liquid')])
