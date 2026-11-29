"""Illustrated states of the grip HUD, not Minecraft frames. Requires Pillow."""
from pathlib import Path
import random
from PIL import Image, ImageDraw, ImageFont, ImageFilter, ImageColor

W, H = 1120, 570
im = Image.new('RGB', (W, H), '#17101d')
d = ImageDraw.Draw(im)
for y in range(H):
    d.line((0,y,W,y), fill=(28-y//70,18-y//110,31-y//100))
rng = random.Random(912)
for _ in range(300):
    x,y = rng.randrange(W),rng.randrange(H)
    d.point((x,y), fill=rng.choice(('#533746','#74505b','#453142')))

def txt(x,y,s,size=18,color='#f3dec2',anchor=None):
    d.text((x,y),s,font=ImageFont.load_default(size=size),fill=color,anchor=anchor)

def gem(draw,x,y,r,color):
    draw.polygon(((x-r,y),(x,y-r),(x+r,y),(x,y+r)),fill=color)

def panel(x,y,energy,value,title,hint,time,phase):
    w,h=490,144
    d.rounded_rectangle((x+4,y+7,x+w+4,y+h+7),radius=21,fill='#0f0a13')
    d.rounded_rectangle((x,y,x+w,y+h),radius=20,fill='#30202c',outline='#b5815e',width=2)
    d.rounded_rectangle((x+5,y+5,x+w-5,y+h-5),radius=16,outline='#775244',width=1)
    d.rounded_rectangle((x+14,y+13,x+w-14,y+h-13),radius=12,fill='#241824')
    gem(d,x+25,y+26,5,energy);gem(d,x+w-25,y+26,5,energy)
    txt(x+w//2,y+25,title,21,energy,'mm')
    txt(x+w-25,y+51,f'{value}%',19,'#ffe5c2','ra')
    bx,by,bw=x+28,y+78,w-56
    for side in (1,-1):
        fx=bx+16 if side==1 else bx+bw-16
        if value==100: fx-=side*10
        d.polygon(((fx-side*10,by-23),(fx+side*12,by-23),(fx+side*6,by-7),(fx+side*13,by-2),(fx-side*3,by-9)),fill='#ecd0a6')
        d.line((fx-side*7,by-21,fx+side*3,by-10),fill='#9c6557',width=2)
    d.rounded_rectangle((bx-2,by-2,bx+bw+2,by+18),radius=7,fill='#aa7960')
    d.rounded_rectangle((bx,by,bx+bw,by+16),radius=5,fill='#472d3d')
    fill=round(bw*value/100)
    if fill:
        rgba=ImageColor.getrgb(energy)
        glow=Image.new('RGBA',im.size)
        g=ImageDraw.Draw(glow)
        g.rectangle((bx,by,bx+fill,by+16),fill=(*rgba,110))
        im.paste(glow.filter(ImageFilter.GaussianBlur(8)),(0,0),glow.filter(ImageFilter.GaussianBlur(8)))
        d.rounded_rectangle((bx,by,bx+fill,by+16),radius=5,fill=tuple(int(v*.74) for v in rgba))
        d.line((bx+5,by+2,bx+fill-3,by+2),fill=energy,width=2)
        for wx in range(bx+phase,bx+fill,65):
            end=min(wx+29,bx+fill)
            if end>wx: d.polygon(((wx,by+12),(wx+min(7,end-wx),by+5),(end,by+5),(max(wx,end-7),by+12)),fill=energy)
        gem(d,bx+fill,by+8,7,'#fff1ca')
        for i in range(8):
            sx=min(x+w-18,bx+fill+rng.randint(-12,17));sy=by+rng.choice((-10,-5,20,24))
            gem(d,sx,sy,1+i%3,energy)
    txt(x+28,y+110,hint,17,energy)
    if time is not None:
        txt(x+w-26,y+110,f'{time} s',17,'#f3dec2','ra')
        d.line((bx,y+130,bx+bw,y+130),fill='#62434c',width=3)
        if time: d.line((bx,y+130,bx+round(bw*time/4),y+130),fill=energy,width=3)

txt(44,25,'NECROCRAFT  /  QUEEN GRIP',30)
txt(1076,37,'0.3.17  /  HUD PREVIEW',17,'#bd9b85','ra')
for x,y,idx,energy,val,title,hint,time,phase in [
    (44,106,'01   GRABBED','#d27589',8,'CLICK LMB QUICKLY!','Faster! Meter is draining',4,4),
    (586,106,'02   FAST SERIES','#ffbf74',62,'CLICK LMB QUICKLY!','Keep that pace!',2,21),
    (44,348,'03   MISSED THE WINDOW','#ee6e76',29,'THE FANGS CLOSED IN','Time ran out',0,11),
    (586,348,'04   ESCAPED','#8be3c4',100,'YOU BROKE FREE!','The fangs open',None,33),
]:
    txt(x+2,y-24,idx,16,energy)
    panel(x,y,energy,val,title,hint,time,phase)
txt(W//2,H-30,'ILLUSTRATED HUD STATES  /  NOT AN IN-GAME SCREENSHOT',15,'#b99189','mm')
out=Path('build/queen-grip-0.3.17-preview.png')
out.parent.mkdir(exist_ok=True)
im.save(out,optimize=True)
