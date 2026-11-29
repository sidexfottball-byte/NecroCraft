from pathlib import Path
from argparse import ArgumentParser
from PIL import Image,ImageDraw

root=Path(__file__).resolve().parents[2]
items=root/'src/main/resources/assets/necrocraft/textures/items'
palettes={
    'queen':('#381a2b','#743445','#c55b64','#ee9090','#ffdfc4'),
    'queen_plague':('#202b17','#40532a','#7c9b42','#bacb61','#f0efae'),
    'queen_void':('#271b3d','#503575','#9361be','#c996eb','#f0d5ff'),
    'queen_abyss':('#171e2e','#2f3f58','#586c99','#92afd3','#d3e8ff'),
}

def sprite(kind,p):
    im=Image.new('RGBA',(16,16)); d=ImageDraw.Draw(im)
    def poly(pts,c): d.polygon(pts,fill=p[c])
    def line(pts,c,w=1): d.line(pts,fill=p[c],width=w)
    if kind=='silk':
        fibers = (
            [(2,10),(4,11),(6,11),(8,10),(9,8),(9,5),(11,3),(14,2)],
            [(2,13),(4,13),(7,12),(10,10),(11,8),(11,6),(13,4),(14,4)],
            [(5,14),(8,13),(11,12),(13,10),(13,8),(14,7)],
        )
        for pts in fibers:
            line(pts,1,2)
        for i,pts in enumerate(fibers):
            line(pts,3 if i != 1 else 4)
        line([(3,10),(5,11),(7,10),(8,9)],4)
        line([(11,11),(12,10),(13,8)],4)
        d.point([(14,2),(2,13),(5,14)],fill=p[2])
    elif kind=='woven_silk':
        # A folded strip with a rolled hem and open between-thread notches.
        poly([(2,9),(3,6),(6,4),(11,2),(13,2),(14,4),(14,6),
              (12,8),(11,10),(11,12),(9,14),(4,14),(2,12)],0)
        poly([(3,9),(4,6),(11,3),(13,3),(13,6),(10,9),(10,11),(8,13),(4,13),(3,12)],2)
        poly([(4,7),(11,4),(13,4),(12,6),(8,8),(7,10),(4,11),(3,10)],3)
        line([(4,7),(6,6),(8,5),(10,4),(11,4)],4)
        line([(4,11),(7,11),(9,9),(11,8),(12,7)],1)
        d.point([(5,8),(7,7),(9,6),(11,5),(6,10),(8,9),(10,7)],fill=p[4])
        d.point([(6,8),(8,7),(10,6),(5,10),(7,9),(9,8)],fill=p[2])
        line([(4,12),(5,13),(7,13),(9,12),(10,11)],3)
        d.point([(4,14),(6,14),(8,14)],fill=p[2])
        d.point([(5,14),(7,14)],fill=(0,0,0,0))
    else:
        poly([(9,1),(10,4),(13,7),(14,10),(12,13),(9,15),(5,14),(2,11),(2,8),(5,5)],0)
        poly([(8,3),(9,5),(12,7),(13,10),(11,13),(7,14),(4,12),(3,9),(5,6)],2)
        poly([(8,4),(7,7),(9,8),(11,8),(12,10),(10,12),(7,13),(5,11),(5,8)],3)
        poly([(8,6),(7,9),(8,10),(7,12),(6,11),(6,9)],4)
        line([(10,12),(12,10),(12,8)],1)
        d.point((13,3),fill=p[3]); d.point((12,2),fill=p[4])
    return im

if __name__=='__main__':
    parser = ArgumentParser(description='Render NecroCraft silk textures.')
    parser.add_argument('--include-essence',action='store_true',help='Also regenerate the unchanged essence artwork.')
    options = parser.parse_args()
    kinds = ('silk','woven_silk','essence') if options.include_essence else ('silk','woven_silk')
    for stem,palette in palettes.items():
        for kind in kinds:
            sprite(kind,palette).save(items/f'{stem}_{kind}.png')
