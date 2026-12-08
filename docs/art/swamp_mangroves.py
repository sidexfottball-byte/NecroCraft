"""Generate original 16px mangrove assets for the Forge 1.12.2 backport."""
import json
import sys
from pathlib import Path
from random import Random
from PIL import Image

ASSETS = Path(__file__).resolve().parents[2] / 'src/main/resources/assets/necrocraft'
R = Random(8652)
DARK_WOOD = {
    'mangrove_bark': (.52, .66, .72),
    'mangrove_end': (.44, .60, .69),
    'mangrove_planks': (.58, .72, .81),
    'mangrove_leaves': (.83, .91, .99),
    'muddy_mangrove_roots': (.56, .68, .75),
}


def data(path, value):
    if '--textures-only' in sys.argv:
        return
    p = ASSETS / (path + '.json')
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(json.dumps(value, indent=2) + '\n', encoding='utf-8')


def texture(name, paint):
    image = Image.new('RGBA', (16, 16))
    for y in range(16):
        for x in range(16):
            c = paint(x, y)
            if c is None:
                continue
            n = R.randint(-7, 7)
            shade = DARK_WOOD.get(name, (1, 1, 1))
            image.putpixel((x, y), tuple(round(max(0, min(255, v+n))*f) for v, f in zip(c, shade)) + (255,))
    image.save(ASSETS / 'textures/blocks' / (name + '.png'))


def block(name, model, variants=None):
    data('models/block/' + name, model)
    data('blockstates/' + name, {'variants': variants or {'normal': {'model': 'necrocraft:' + name}}})
    data('models/item/' + name, {'parent': 'necrocraft:block/' + name})


def cube(name, paint):
    texture(name, paint)
    block(name, {'parent': 'block/cube_all', 'textures': {'all': 'necrocraft:blocks/' + name}})


texture('mangrove_bark', lambda x, y: [(63, 45, 37), (84, 60, 44), (97, 70, 50), (74, 49, 39)][(x*5 + (y//5 if x%3==0 else 0))%4])
texture('mangrove_end', lambda x, y: [(97, 54, 43), (143, 75, 58), (161, 88, 63)][0 if min(x,y,15-x,15-y)<2 else 1 + (max(abs(x-7),abs(y-7))%2)])
block('mangrove_log', {'parent':'block/cube_column', 'textures':{'side':'necrocraft:blocks/mangrove_bark','end':'necrocraft:blocks/mangrove_end'}},
      {'axis=y':{'model':'necrocraft:mangrove_log'}, 'axis=x':{'model':'necrocraft:mangrove_log','x':90,'y':90}, 'axis=z':{'model':'necrocraft:mangrove_log','x':90}})
cube('mangrove_planks', lambda x,y: (81,43,33) if y%4==0 or (x+(y//4)*5)%16==0 else ((137,73,55) if y%4==1 else (118,60,46)))
cube('mangrove_leaves', lambda x,y: None if R.random() < .18 else [(49,67,39),(69,87,46),(78,98,51),(56,77,47)][(x//2+y//2)%4])
cube('swamp_mud', lambda x,y: [(47,44,43),(65,59,53),(59,55,49)][(x//2+y//3)%3])
cube('muddy_mangrove_roots', lambda x,y: (100,70,48) if (x+y//4)%6<2 else (54,48,42))

faces = {f:{'texture':'#wood'} for f in ('up','down','north','south','east','west')}
root = {'parent':'block/block','textures':{'wood':'necrocraft:blocks/mangrove_bark','particle':'necrocraft:blocks/mangrove_bark'},
        'elements':[{'from': a, 'to': b, 'faces': faces} for a,b in [([4,0,5],[11,16,11]),([2,0,2],[5,11,6]),([10,5,10],[14,16,14]),([5,1,11],[9,9,15]),([6,8,2],[9,16,5])]]}
block('mangrove_roots',root)
data('recipes/mangrove_planks', {'type':'minecraft:crafting_shapeless','ingredients':[{'item':'necrocraft:mangrove_log','data':0}],
                                  'result':{'item':'necrocraft:mangrove_planks','count':4}})
