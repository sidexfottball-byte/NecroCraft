"""Illustrated phase guide. This is not a Minecraft screenshot."""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFilter
import math, random

root=Path(__file__).resolve().parents[2]
width,height=1056,350
base=Image.new('RGB',(width,height),'#100b19')
for phase,(label,col) in enumerate(zip(('01 / SILVER RING','02 / DODGE TO GOLD','03 / FACET SHATTERS'),('#c7e3ff','#ffd795','#bb82f2'))):
    off=phase*352
    tile=Image.new('RGB',(352,350),'#110e1f')
    d=ImageDraw.Draw(tile)
    for y in range(350):
        t=y/350
        d.line((0,y,352,y),fill=(int(13+16*t),int(10+10*t),int(23+23*t)))
    for i in range(10):
        x=i*66-116
        d.line((176+(x-176)*.18,192,x,350),fill='#3a2a4c',width=1)
    for y in (200,211,226,245,274,318): d.line((0,y,352,y),fill='#342741')
    d.rounded_rectangle((8,7,343,341),12,outline='#966b9b',width=2)
    d.rounded_rectangle((12,11,339,337),10,outline='#46304f')
    glow=Image.new('RGBA',tile.size); g=ImageDraw.Draw(glow)
    g.ellipse((115,34,236,218),outline='#a568ff',width=10)
    g.ellipse((88,255,231,303),outline='#8ab7ff' if phase==0 else '#fa5059',width=8)
    if phase: g.ellipse((218,258,328,296),outline='#ffbf69',width=8)
    tile=Image.alpha_composite(tile.convert('RGBA'),glow.filter(ImageFilter.GaussianBlur(10)))
    d=ImageDraw.Draw(tile)
    d.ellipse((114,34,237,219),outline='#ab7bd1',width=2)
    d.ellipse((122,44,229,209),outline='#ddd4ff',width=2)
    d.ellipse((88,255,231,303),outline='#c7e3ff' if phase==0 else '#ff686e',width=3)
    d.ellipse((99,261,219,297),outline='#5879a7' if phase==0 else '#a34262')
    if phase:
        d.ellipse((218,258,328,296),outline='#ffdf9b',width=3)
        d.ellipse((226,263,321,291),outline='#ac773f')
        for x in (223,234,245): d.line(((x-5,269),(x,275),(x-5,280)),fill='#ffe1a5',width=2)
    for j in range(3):
        a=1.5+j*2.094; x=176+62*math.cos(a); y=90+61*math.sin(a)
        d.polygon(((x,y-8),(x+5,y),(x,y+8),(x-5,y)),fill='#a35bda' if phase<2 or j else '#ffe5ad',outline='#e5c4ff')
    if phase<2:
        d.rectangle((161,79,190,107),fill='#8b72ba',outline='#dec3ff')
        d.rectangle((157,109,193,158),fill='#5e4785',outline='#b99ae9')
        d.polygon(((157,111),(144,117),(135,156),(145,160),(158,126)),fill='#8470b5',outline='#c9b3f6')
        arm=((192,111),(208,117),(218,151),(208,158),(193,128)) if phase==0 else ((192,112),(204,103),(218,73),(228,78),(215,116),(200,126))
        d.polygon(arm,fill='#9868c7',outline='#e3b9fa')
        d.rectangle((159,159,174,200),fill='#53416d',outline='#937ab0')
        d.rectangle((177,159,193,200),fill='#51416e',outline='#937ab0')
        d.line((168,92,174,92), fill='#eff2ff',width=2); d.line((181,92,186,92),fill='#eff2ff',width=2)
    else:
        rng=random.Random(14)
        for j in range(30):
            a=rng.uniform(0,math.tau); r=rng.uniform(12,98); x=176+math.cos(a)*r; y=125+math.sin(a)*r; s=rng.uniform(2,9)
            d.polygon(((x,y-s),(x+s*.65,y),(x,y+s),(x-s*.65,y)),fill=('#bc90fa','#cce9ff','#ffe4a3')[j%3])
    d.text((23,319),label,fill=col)
    base.paste(tile.convert('RGB'),(off,0))
path=root/'build/mirror-storyboard.png'
base.save(path,optimize=True)
print(path)
