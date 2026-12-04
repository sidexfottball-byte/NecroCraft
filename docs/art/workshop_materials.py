"""Original Workshop textures and models. Optional argument saves a texture sheet (not an in-game render)."""
import json
from math import sin
from pathlib import Path
from random import Random
import sys
from PIL import Image, ImageDraw, ImageFont

ASSETS = Path(__file__).resolve().parents[2] / 'src/main/resources/assets/necrocraft'
TEX = 'necrocraft:blocks/'
N = 32
RNG = Random(26053)
FACE_NAMES = ('up', 'down', 'north', 'south', 'west', 'east')


def json_file(folder, name, data):
    p = ASSETS / folder / (name + '.json')
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(json.dumps(data, ensure_ascii=False, indent=2) + '\n', encoding='utf-8')


def texture(name, render):
    im = Image.new('RGB', (N, N))
    im.putdata([tuple(max(0, min(255, round(v))) for v in render(x, y))
                for y in range(N) for x in range(N)])
    im.save(ASSETS / 'textures/blocks' / (name + '.png'))
    return im


def grid(size):
    return [[RNG.uniform(-1, 1) for _ in range(size)] for _ in range(size)]


def noise(a, x, y):
    k = len(a)
    u, v = (x % N)*k/N, (y % N)*k/N
    i, j = int(u), int(v)
    s, t = u-i, v-j
    s, t = s*s*(3-2*s), t*t*(3-2*t)
    return (a[j][i]*(1-s)+a[j][(i+1)%k]*s)*(1-t)+(a[(j+1)%k][i]*(1-s)+a[(j+1)%k][(i+1)%k]*s)*t


a, b, c, d = (grid(k) for k in (3, 7, 15, 32))


def stone(x, y, moss=False):
    y0 = y % 8
    row = y//8
    x0 = (x + (row % 2)*8 + (row//2)*2) % 16
    base = [(109, 112, 111), (118, 117, 109), (111, 114, 118), (121, 119, 111)][row]
    strata = noise(a, x, y)*11 + noise(b, x, y)*8 + noise(c, x, y)*5 + noise(d, x, y)*2
    avg = strata + (2 if x0>10 else -2)
    if y0 == 0 or x0 == 0 or x0 == 1 and y0 in (1, 7):
        val = tuple(49 + .19*v + avg*.44 for v in base)
    elif y0 == 1 or x0 == 1:
        val = tuple(v+12+avg for v in base)
    elif y0 == 7 or x0 == 15:
        val = tuple(v-10+avg for v in base)
    else:
        val = tuple(v+avg for v in base)
    coverage = noise(a, x+8, y+5)*.8 + noise(b, x+3, y+9)*.35 + noise(c, x, y)*.22
    if y0 in (0, 1, 7) or x0 in (0, 1): coverage += .15
    if moss and coverage > .11:
        alpha = min(.91, (coverage-.11)*3.1)
        green = (61+strata, 81+strata, 49+strata*.65)
        val = tuple(v*(1-alpha)+target*alpha for v,target in zip(val,green))
    return val


def wood(x, y):
    row = y//8
    local = y % 8
    joint = (x+row*11+4)%32 in (0, 1)
    flow = y + noise(a, x* .7, y)*2.8 + noise(b, x*.45, y)*1.25
    veins = sin(flow*2.35)*4.5 + sin(flow*4.4)*2.1 + noise(c, x, y)*3.8
    tint = (0, -5, 6, 2)[row]
    bias = (-24 if local==0 or joint else 10 if local==1 else -5 if local==7 else 0)
    return tuple(v + veins + tint + bias for v in (126, 91, 67))


def cube(name):
    json_file('models/block', name, {'parent':'block/cube_all','textures':{'all':TEX+name}})
    json_file('models/item', name, {'parent':'necrocraft:block/'+name})
    json_file('blockstates', name, {'variants':{'normal':{'model':'necrocraft:'+name}}})


panels = []
for name, art in [('workshop_ashlar', stone), ('workshop_mossy_ashlar', lambda x,y:stone(x,y,True)), ('workshop_walnut',wood)]:
    panels.append(texture(name, art))
    cube(name)


def metal(x,y):
    wear = noise(b,x,y)*9 + noise(c,x,y)*4
    edge = 9 if x in (0, 31) or y in (0, 31) else 0
    return (94+wear+edge, 72+wear+edge, 53+wear+edge)


def glass(x,y,lit):
    striation = abs(sin(x*.49+noise(c,x,y)*.4))*9 + noise(b,x,y)*6
    core = max(0,1-((x-16)/20)**2-((y-20)/17)**2)
    if lit:
        return (min(255,168+core*86+striation),95+core*125+striation,37+core*104+striation)
    return (48+core*35+striation,38+core*19+striation,32+core*11+striation)


texture('workshop_lantern_frame',metal)
for lit in (False,True):
    suffix='lit' if lit else 'off'
    pane='workshop_lantern_'+suffix
    panels.append(texture(pane,lambda x,y:glass(x,y,lit)))
    def element(lo,hi,mat):
        return {'from':lo,'to':hi,'faces':{face:{'uv':[0,0,16,16],'texture':'#'+mat} for face in FACE_NAMES}}
    parts=[element([5,2,5],[11,10,11],'pane'), element([4,0,4],[12,2,12],'frame'),
           element([4,10,4],[12,12,12],'frame'),element([6,12,6],[10,14,10],'frame')]
    for x in (4,11):
        for z in (4,11):
            parts.append(element([x,2,z],[x+1,10,z+1],'frame'))
    json_file('models/block',pane,{'parent':'block/block','ambientocclusion':True,
            'textures':{'particle':TEX+'workshop_lantern_frame','frame':TEX+'workshop_lantern_frame','pane':TEX+pane},'elements':parts})
json_file('blockstates','workshop_lantern',{'variants':{'lit=true':{'model':'necrocraft:workshop_lantern_lit'},
                                                         'lit=false':{'model':'necrocraft:workshop_lantern_off'}}})
json_file('models/item','workshop_lantern',{'parent':'necrocraft:block/workshop_lantern_lit'})

if len(sys.argv)>1:
    sheet=Image.new('RGB',(960,305),'#202321'); ctx=ImageDraw.Draw(sheet)
    try:
        title=ImageFont.truetype('DejaVuSans.ttf',22); font=ImageFont.truetype('DejaVuSans.ttf',14)
    except OSError:
        title=font=ImageFont.load_default()
    ctx.text((24,22),'NECROCRAFT  /  WORKSHOP MATERIALS',font=title,fill='#ddd1b9')
    ctx.text((24,55),'Texture sheet  /  not an in-game screenshot',font=font,fill='#aea896')
    for i,(name,im) in enumerate(zip(('Ashlar','Mossy ashlar','Walnut','Lantern glass / off','Lantern glass / on'),panels)):
        x=24+i*186
        sheet.paste(im.resize((160,160),Image.Resampling.NEAREST),(x,93))
        ctx.text((x,268),name,font=font,fill='#ddd1b9')
    sheet.save(sys.argv[1],optimize=True)
