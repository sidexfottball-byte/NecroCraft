"""Render a three-frame Void Sense storyboard (illustration, not an in-game capture)."""
from pathlib import Path
from math import sin, cos, pi
from random import Random
from PIL import Image, ImageDraw, ImageFont
from render_personal_skill_icons import paint

ROOT = Path(__file__).resolve().parents[2]
W, H = 1200, 540
im = Image.new('RGB', (W,H))
im.putdata([tuple(round(a+k*b) for a,b in zip((13,11,22),(35,13,55)))
            for y in range(H) for x in range(W)
            for k in [max(0,1-((x-520)/740)**2-((y-215)/380)**2)]])
d = ImageDraw.Draw(im,'RGBA')
font = ImageFont.load_default
rng = Random(290)

def diamond(x,y,r,color):
    d.polygon([(x,y-r),(x+r*.76,y),(x,y+r),(x-r*.76,y)],fill=color)

def spider(x,y,s=1,lit=False):
    shades = ('#3c294c','#6e568a','#b49ad8') if not lit else ('#6d329a','#b47beb','#eed0ff')
    a,b,c=shades
    for side in (-1,1):
        for j in range(4):
            yy=(j-1.5)*8*s
            pts=[(x,y+yy*.5),(x+side*18*s,y+yy*1.2-7*s),(x+side*(27+j%2*4)*s,y+yy+3*s)]
            d.line(pts,fill='#170f22',width=max(1,round(7*s)),joint='curve')
            d.line(pts,fill=b,width=max(1,round(3*s)),joint='curve')
    d.rounded_rectangle((x-12*s,y-18*s,x+12*s,y+5*s),radius=round(7*s),fill=a,outline=b,width=2)
    d.polygon([(x-9*s,y-14*s),(x,y-17*s),(x+9*s,y-14*s),(x+5*s,y-5*s),(x,y-2*s),(x-5*s,y-5*s)],fill=b)
    d.rounded_rectangle((x-9*s,y+1*s,x+9*s,y+15*s),radius=round(4*s),fill=a,outline=b,width=2)
    diamond(x-3.5*s,y+8*s,2.8*s,c); diamond(x+3.5*s,y+8*s,2.8*s,c)

medal = paint(10).resize((108,108),Image.Resampling.LANCZOS)
im.paste(medal,(42,21),medal)
d.text((168,30),'N E C R O C R A F T    /    P E R S O N A L   S K I L L S',fill='#eac38b',font=font(size=17))
d.text((165,49),'VOID SENSE',fill='#fff0d7',font=font(size=57),stroke_width=1)
d.text((170,114),'10 MANA   /   14s COOLDOWN   /   3s TRACE',fill='#d2a7eb',font=font(size=17))
d.line((40,153,1160,153),fill='#92694d',width=1)

for i,(title,note) in enumerate((('The queen hides','Five doubles. Only hits count.'),
                                ('Follow the trace','Only the caster sees the mark.'),
                                ('The fifth strike','Leave the marked bite zone.'))):
    x=40+i*378; y=173
    d.rounded_rectangle((x,y,x+364,y+326),radius=21,fill='#1b1425',outline='#a27357',width=2)
    d.rounded_rectangle((x+4,y+4,x+360,y+322),radius=18,outline='#4e374d',width=1)
    d.text((x+20,y+14),f'0{i+1}',font=font(size=17),fill='#eac38b')
    d.text((x+56,y+9),title,font=font(size=28),fill='#ffe9cd')
    d.rounded_rectangle((x+12,y+55,x+352,y+251),radius=14,fill='#21152f',outline='#53385d')
    cx,cy=x+170,y+159
    for r in (28,50,76,103,131):
        d.ellipse((cx-r,cy-r*.56,cx+r,cy+r*.56),outline=(180,134,214,24),width=1)
    for j in range(12):
        a=j*pi/6; d.line((cx,cy,cx+131*cos(a),cy+73*sin(a)),fill=(194,146,219,19),width=1)
    for j in range(38):
        px=x+rng.randint(24,340); py=y+rng.randint(63,238)
        diamond(px,py,rng.choice([.7,1,1.3,2]),(227,178,254,rng.randint(18,110)))
    if i<2:
        for dx,dy in [(-106,-31),(-33,-55),(73,-54),(-74,19),(1,48)]: spider(cx+dx,cy+dy,.68)
    if i==1:
        ox,oy=cx+99,cy+18
        for r in range(53,13,-1):
            d.ellipse((ox-r,oy-r*.56,ox+r,oy+r*.56),fill=(155,55,254,4))
        for j in range(4):
            d.arc((ox-52,oy-32,ox+52,oy+32),j*90+9,j*90+73,fill='#e49dff',width=2)
        d.ellipse((ox-32,oy-18,ox+32,oy+18),outline='#aa72f3',width=1)
        spider(ox,oy-8,.92,True)
        for j in range(12): diamond(ox+rng.randrange(-43,44),oy+rng.randrange(-35,25),2,'#f8caff')
    player=(cx+47,cy+57)
    if i==2:
        ox,oy=player
        for r in (35,32,20):
            d.ellipse((ox-r,oy-r*.53,ox+r,oy+r*.53),outline='#ce91f9' if r==32 else '#774a9f',width=2)
        spider(cx+99,cy+7,1.32,True)
        for j in range(12): diamond(cx+99+rng.randrange(-60,61),cy+rng.randrange(-38,41),2,'#e7a4ff')
        d.line((ox-8,oy,ox-38,oy+13,ox-31,oy+2),fill='#ffdb93',width=3,joint='curve')
    diamond(*player,6,'#ffdfa1')
    for j in range(5): diamond(x+136+j*23,y+270,6,'#ffd391' if i==2 else '#886098')
    d.text((x+182,y+297),note,font=font(size=17),fill='#e4d3eb',anchor='mm')

d.text((600,521),'STORYBOARD   /   ANIMATED PREVIEW IN THE PLAYER SKILL TREE   /   0.3.20',font=font(size=13),fill='#c9afce',anchor='mm')
out=ROOT/'build/void-sense-storyboard.png'
out.parent.mkdir(exist_ok=True)
im.save(out,optimize=True)
with Image.open(out) as result: result.verify()
print(out)
