"""Illustrated flow of the Echo Vault, not an in-game screenshot."""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFilter
from math import cos, sin, tau

out=Path(__file__).resolve().parents[2]/'build/echo-vault-preview.png'
base=Image.new('RGB',(1080,350),'#110d1a')
for i,title in enumerate(('01 / HIDDEN RIFT','02 / THREE SEALS','03 / RETURN GATE')):
    im=Image.new('RGB',(360,350),'#151121')
    d=ImageDraw.Draw(im)
    d.polygon([(25,32),(335,32),(280,205),(80,205)],fill='#241931')
    d.polygon([(80,205),(280,205),(349,320),(11,320)],fill='#292039')
    for y in (216,234,258,292,319): d.line((66, y, 294,y),fill='#594064')
    for x in (31,98,164,230,296,349): d.line((180+(x-180)*.52,205,x,320),fill='#52385e')
    d.rounded_rectangle((8,8,351,342),13,outline='#956b96',width=2)
    d.rounded_rectangle((12,12,347,338),10,outline='#55415f')
    glow=Image.new('RGBA',im.size); g=ImageDraw.Draw(glow)
    colors=('#ffcc77','#c599fa','#c8e7ff')
    def curves(draw,wide):
        if i!=1:
            color='#c796ff' if i==0 else '#a6f5ec'
            for n in (0,13,25): draw.ellipse((107+n,44+n,253-n,246-n),outline=color,width=wide)
            for k in range(32):
                a=k*2.399963; r=9+(k%8)*5; x=180+r*cos(a); y=145+1.56*r*sin(a)
                draw.ellipse((x-2,y-2,x+2,y+2),fill=color)
        else:
            for j,x in enumerate((82,180,278)):
                c=colors[j]; y=145
                draw.ellipse((x-34,y-43,x+34,y+43),outline=c,width=wide)
                if j==0:
                    draw.ellipse((x-10,y-10,x+10,y+10),outline=c,width=wide)
                    for k in range(8):
                        a=k*tau/8
                        draw.line((x+16*cos(a),y+16*sin(a),x+24*cos(a),y+24*sin(a)),fill=c,width=wide)
                elif j==1:
                    p=[(x,y-25),(x+6,y-6),(x+22,y),(x+6,y+6),(x,y+25),(x-6,y+6),(x-22,y),(x-6,y-6),(x,y-25)]
                    draw.line(p,fill=c,width=wide)
                else:
                    draw.arc((x-18,y-21,x+18,y+21),50,306,fill=c,width=wide)
                    draw.arc((x-3,y-20,x+21,y+20),85,275,fill=c,width=wide)
    curves(g,9)
    im=Image.alpha_composite(im.convert('RGBA'),glow.filter(ImageFilter.GaussianBlur(11)))
    d=ImageDraw.Draw(im); curves(d,2)
    d.text((23,318),title,fill='#f0d6ff')
    base.paste(im.convert('RGB'),(360*i,0))
base.save(out,optimize=True)
print(out)
