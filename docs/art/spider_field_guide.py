"""Render the book's spider portraits and paint the attack icons."""
from pathlib import Path
from PIL import Image, ImageDraw
import spider_incubator as inc
import parasite_spider as par
import acid_spider as acid
import crystal_spider as crystal


ROOT=Path(__file__).resolve().parents[2]/'src/main/resources/assets/necrocraft/textures'
OUT=ROOT/'gui/spider_guide'


def portraits():
    models=[
        ('incubator',list(inc.face_list(None,prop='skip')),inc.eye_tiles),
        ('parasite_spider',par.surfaces,par.glow),
        ('acid_spider',acid.surfaces,acid.masks),
        ('crystal_spider',crystal.surfaces,crystal.masks),
    ]
    import scorpion_spider as scorp
    models.append(('scorpion_spider',scorp.geo.surfaces,scorp.geo.glow))
    for name,quads,glow in models:
        texture=Image.open(ROOT/'entity'/(name+'.png')).convert('RGBA')
        cam=inc.unit((-.67,.52,-1))
        right=inc.unit(inc.cross([0,1,0],cam));up=inc.cross(cam,right)
        vertices=[point for polygon,_ in quads for point in polygon]
        xs=[inc.dot(p,right) for p in vertices];ys=[inc.dot(p,up) for p in vertices]
        focus=[(max(xs)+min(xs))/2*a+(max(ys)+min(ys))/2*b for a,b in zip(right,up)]
        zoom=min(113/(max(xs)-min(xs)),109/(max(ys)-min(ys)))
        view=inc.render((128,128),cam,zoom,focus,shadow=False,surface=(quads,texture,glow))
        d=ImageDraw.Draw(view)
        d.rectangle((1,1,126,126),outline='#a67d50')
        for x,y in ((3,3),(121,3),(3,121),(121,121)):
            d.rectangle((x,y,x+3,y+3),fill='#dbb977')
        view.save(OUT/'portraits'/(name+'.png'))


def icons():
    dark='#2a2029'; gold='#b28757'; ivory='#ede0ab'; green='#b5e85e'
    mint='#75e6b8'; purple='#d5a4ec'; red='#ec946d'
    art={
        'egg': (ivory,[[(12,4),(17,8),(19,15),(16,19),(8,19),(5,15),(8,8)]],[(7,14,17,9),(8,18,18,13)]),
        'charge': (red,[[(6,8),(13,8),(13,4),(21,12),(13,20),(13,16),(7,16)]],[(3,10,7,10),(3,14,6,14)]),
        'fang': (ivory,[[(4,6),(10,8),(8,19)],[(14,8),(20,6),(16,19)]],[(7,5,17,5)]),
        'jump': (green,[[(16,4),(21,5),(21,10),(19,8),(14,12),(12,10),(17,7)]],[(3,19,7,16),(7,16,11,15),(4,15,7,13)]),
        'latch': (green,[[(9,5),(15,5),(17,9),(16,16),(8,16),(7,9)]],[(4,8,2,12),(6,11,3,17),(17,11,20,17),(19,8,21,12),(10,19,14,19)]),
        'jet': (green,[[(4,16),(6,10),(16,6),(20,8),(16,12),(8,14),(6,19)],[(17,13),(20,12),(20,16),(17,17)]],[(3,19,5,20)]),
        'flank': (mint,[[(12,6),(18,6),(18,3),(22,8),(18,13),(18,10),(12,10)],[(12,14),(6,14),(6,11),(2,16),(6,21),(6,18),(12,18)]],[]),
        'burst': (green,[[(12,3),(14,9),(20,6),(17,12),(21,17),(15,16),(12,21),(10,16),(4,19),(7,13),(3,8),(9,9)]],[(5,4,6,5),(19,19,20,20)]),
        'shards': (mint,[[(4,15),(8,6),(10,5),(9,12),(5,17)],[(10,17),(17,5),(20,4),(17,11),(12,19)],[(15,20),(20,13),(21,14),(18,20)]],[]),
        'spikes': (mint,[[(4,19),(6,11),(10,19)],[(9,19),(12,4),(16,19)],[(15,19),(19,9),(21,19)]],[(3,20,21,20)]),
        'armor': (mint,[[(12,3),(20,8),(18,16),(12,21),(6,16),(4,8)]],[(13,5,10,10),(10,10,14,12),(14,12,10,17)]),
        'sting': (purple,[[(7,16),(4,10),(7,5),(13,4),(19,6),(19,12),(16,16),(16,11),(14,8),(9,8),(7,11),(10,16)]],[(15,17,14,20)]),
        'sweep': (red,[[(4,17),(8,7),(14,6),(19,9),(13,9),(10,12),(7,18)]],[(10,18,17,15),(15,18,21,14)]),
        'grip': (purple,[[(4,8),(6,5),(9,6),(7,9),(7,15),(10,18),(8,20),(4,17)],[(20,8),(18,5),(15,6),(17,9),(17,15),(14,18),(16,20),(20,17)]],[(11,9,13,9),(11,12,13,12),(12,13,12,17)]),
        'throw': (purple,[[(4,16),(8,13),(14,12),(16,8),(13,7),(21,4),(20,12),(18,10),(16,15),(8,17),(5,20)]],[(3,12,6,10)]),
    }
    for name,(color,shapes,lines) in art.items():
        icon=Image.new('RGBA',(24,24),dark)
        d=ImageDraw.Draw(icon)
        d.rectangle((0,0,23,23),outline=gold)
        for shape in shapes:d.polygon(shape,fill=color,outline='#160f17')
        for line in lines:d.line(line,fill='#fff0c8',width=1)
        icon.save(OUT/'moves'/(name+'.png'))


if __name__=='__main__':
    for folder in ('portraits','moves'):(OUT/folder).mkdir(parents=True,exist_ok=True)
    portraits()
    icons()
