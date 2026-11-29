"""Static illustration of the exchange screen and world altar, not Minecraft capture."""
from pathlib import Path
from math import cos, sin
from PIL import Image, ImageDraw, ImageFont, ImageFilter

root=Path(__file__).resolve().parents[2]
assets=root/'src/main/resources/assets/necrocraft/textures'
canvas=Image.new('RGB',(1100,490),'#110b17')
d=ImageDraw.Draw(canvas)
font=lambda size: ImageFont.load_default(size=size)
gold='#f8d99b'; paper='#dfc8ac'; dim='#b39bb6'
d.text((26,18),'NECROCRAFT  /  EQUIVALENT EXCHANGE',font=font(25),fill=gold)
d.text((27,51),'Complete Final Selection to awaken the altar',font=font(15),fill=dim)
atlas=Image.open(assets/'gui/player_skill_gilding.png').convert('RGBA')
menu=atlas.crop((0,0,456,392)).resize((652,362),Image.Resampling.LANCZOS)
canvas.paste(menu,(24,84),menu)
def center(x,y,text,size=17,color=paper):
    d.text((x,y),text,font=font(size),anchor='mm',fill=color)
def sprite(stem,xy,size):
    im=Image.open(assets/f'items/queen_void_{stem}.png').convert('RGBA').resize((size,size),Image.Resampling.NEAREST)
    canvas.paste(im,xy,im)
center(350,110,'Equivalent Exchange',23,gold)
sprite('essence',(235,134),30)
center(364,147,'Price: 1 × Void Essence',17)
for i,(label,count) in enumerate((('Void Silk',2),('Diamonds',4),('XP Bottles',12))):
    x=52+i*204; y=182
    d.rounded_rectangle((x,y,x+188,y+124),radius=14,fill=('#634428' if i==1 else '#392a28'),outline=(gold if i==1 else '#9e744c'),width=2)
    d.rounded_rectangle((x+4,y+4,x+184,y+120),radius=11,outline=('#ab8151' if i==1 else '#65503d'))
    cx=x+94
    if i==0: sprite('woven_silk',(cx-19,y+12),38)
    elif i==1:
        d.polygon([(cx-17,y+24),(cx-7,y+14),(cx+8,y+14),(cx+17,y+24),(cx,y+49)],fill='#62dccd',outline='#c6fff3',width=2)
        d.line((cx-17,y+24,cx+17,y+24),fill='#cefff1',width=2)
        d.line((cx-6,y+24,cx,y+45,cx+6,y+24),fill='#278c8b',width=2)
    else:
        d.rounded_rectangle((cx-12,y+25,cx+12,y+49),radius=6,fill='#a2b956',outline='#e2d6c2',width=2)
        d.rectangle((cx-5,y+18,cx+5,y+27),fill='#d9b894'); d.rectangle((cx-6,y+14,cx+6,y+18),fill='#a28467')
    center(cx,y+69,label); center(cx,y+95,f'×{count}',19,gold)
center(350,330,'Choose first. Confirm before the essence is spent.',16,paper)
for x,label in ((70,'Confirm'),(370,'Cancel')):
    d.rounded_rectangle((x,361,x+260,409),radius=10,fill='#4d382d',outline='#b18552',width=2)
    center(x+130,385,label,17,gold)
alt=Image.new('RGBA',(380,362),'#23182d'); a=ImageDraw.Draw(alt)
a.rounded_rectangle((1,1,378,360),radius=15,outline='#9274a2',width=2)
a.polygon([(25,321),(90,218),(291,218),(354,321)],fill='#332740',outline='#694772')
glow=Image.new('RGBA',alt.size)
def signal(draw,n):
    draw.ellipse((103,257,277,309),outline='#e3ac65',width=n+2)
    draw.arc((118,264,262,302),12,297,fill='#b787ed',width=n+2)
    draw.arc((98,49,282,249),24,322,fill=gold,width=n+2)
    draw.arc((114,65,266,230),116,365,fill='#d0e9fd',width=n+1)
    for x in (146,234):
        draw.line([(x-16,182),(x,151),(x+16,182)],fill=gold,width=n+2)
        draw.arc((x-18,172,x+18,191),0,180,fill=gold,width=n+2)
    draw.line((130,151,250,151),fill=gold,width=n+3)
    draw.line((190,101,190,207),fill=gold,width=n+3)
    draw.line((166,207,214,207),fill=gold,width=n+3)
    draw.polygon([(190,83),(198,97),(190,111),(182,97)],fill='#d9edff')
    for k in range(21):
        angle=k*2.39996; x=190+105*cos(angle); y=152+83*sin(angle)
        draw.ellipse((x-1,y-1,x+1,y+1),fill=gold)
signal(ImageDraw.Draw(glow),9)
alt=Image.alpha_composite(alt,glow.filter(ImageFilter.GaussianBlur(12)))
signal(ImageDraw.Draw(alt),0)
ImageDraw.Draw(alt).text((190,335),'ALTAR / GOLDEN SCALES',font=font(17),fill=gold,anchor='mm')
canvas.paste(alt,(700,84),alt)
center(550,470,'Illustrated preview • game inventory icons for essence and silk • not an in-game screenshot',14,dim)
canvas.save(root/'build/equivalent-exchange-preview.png',optimize=True)
