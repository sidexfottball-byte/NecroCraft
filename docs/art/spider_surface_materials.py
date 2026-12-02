"""Rebuild the five spiders' plate shading and transparent emissive masks."""
from pathlib import Path

from PIL import Image, ImageChops

import acid_spider as acid
import crystal_spider as crystal
import parasite_spider as parasite
import spider_incubator as incubator


OUT = Path(__file__).resolve().parents[2] / 'src/main/resources/assets/necrocraft/textures/entity'

# Per-spider RGB changes keep each creature's existing accent color.
SHELL_TONE = {
    'acid_spider': (4, 19, 18),
    'crystal_spider': (8, 13, 23),
    'incubator': (27, 16, 5),
    'incubator_brood': (22, 10, 4),
    'parasite_spider': (9, 18, 8),
    'scorpion_spider': (24, 6, 32),
}
VEIN_TONE = {
    'acid_spider': (32, 19, -10),
    'crystal_spider': (-7, 17, 26),
    'incubator': (44, 13, 3),
    'incubator_brood': (32, 13, 3),
    'parasite_spider': (-5, 28, 17),
    'scorpion_spider': (27, 13, -7),
}

def export(name, source, masks, tile):
    base = source.copy()
    glow = Image.new('RGBA', base.size)
    for (x,y,X,Y), mask in masks.items():
        layer = source.crop((x,y,X,Y))
        layer.putalpha(ImageChops.multiply(layer.getchannel('A'), mask))
        glow.paste(layer, (x,y))
    for y in range(base.height):
        for x in range(base.width):
            r,g,b,a = source.getpixel((x,y))
            if not a:
                continue
            u,v = (x % tile) / (tile-1), (y % tile) / (tile-1)
            green = g > r*1.14 and g > 65
            ridge = (1-v)*.10 + (.038 if u < .16 else -.04 if u > .81 else 0)
            flake = ((x*23 + y*13) % 17 - 8) * (1.0 if green else .53)
            colors = (r*(.94+ridge)+flake, g*(1.01+ridge)+flake, b*(1.09+ridge)+flake)
            if name in SHELL_TONE:
                tone=VEIN_TONE[name] if green else SHELL_TONE[name]
                raised=(.68+.32*(1-v)) if green else (.28+.58*(1-v)+(.18 if u<.24 else 0))
                colors=tuple(channel+shift*raised for channel,shift in zip(colors,tone))
            color = tuple(max(0,min(255,round(value))) for value in colors)
            base.putpixel((x,y), (*color,a))
            if a==255 and green and g>120:
                strength = min(210,round((g-119)*1.57 * (.68 if (x+y*2)%7<2 else 1)))
                glow.putpixel((x,y), (*color,max(strength,glow.getpixel((x,y))[3])))
    base.save(OUT / (name+'.png'))
    glow.save(OUT / (name+'_pulse.png'))

def acid_flow():
    flow=Image.new('RGBA',acid.atlas.size)
    for (kind,_), (x,y,X,Y) in acid.tiles.items():
        if kind not in ('liquid','meniscus','bronze','face','cheek'):
            continue
        tile=acid.atlas.crop((x,y,X,Y))
        for v in range(tile.height):
            for u in range(tile.width):
                r,g,b,a=tile.getpixel((u,v))
                if a and (kind in ('liquid','meniscus') or (kind=='bronze' and g>71) or g>138):
                    tile.putpixel((u,v),(160+min(80,g//3),250,52,a))
                else:
                    tile.putpixel((u,v),(0,0,0,0))
        flow.paste(tile,(x,y))
    flow.save(OUT/'acid_spider_flow.png')


if __name__ == '__main__':
    export('acid_spider', acid.atlas, acid.masks, 16)
    acid_flow()
    export('crystal_spider', crystal.atlas, crystal.masks, 16)
    export('incubator', incubator.atlas, incubator.eye_tiles, 16)
    export('parasite_spider', parasite.atlas, parasite.glow, 16)
    brood = parasite.atlas.copy()
    recolored = []
    for y in range(brood.height):
        for x in range(brood.width):
            r,g,b,a = brood.getpixel((x,y))
            recolored.append((min(255,round(r*1.21+g*.12)),round(g*.89),round(b*.78),a) if a else (r,g,b,a))
    brood.putdata(recolored)
    export('incubator_brood', brood, parasite.glow, 16)
    # The Scorpion source reconfigures the Parasite geometry builder.
    import scorpion_spider as scorpion
    export('scorpion_spider', scorpion.geo.atlas, scorpion.geo.glow, 8)
