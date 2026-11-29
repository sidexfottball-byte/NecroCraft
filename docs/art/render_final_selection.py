"""Static art direction preview. Marker and shadow coordinates are exported by the Java test."""
from pathlib import Path
from math import pi, sin, cos
from PIL import Image, ImageDraw, ImageFont, ImageFilter

root = Path(__file__).resolve().parents[2]
rows = [tuple(map(float, row.split(','))) for row in (root/'build/final-selection-samples.csv').read_text().splitlines()]
marks = rows[:4]
angles = (20, 110, 225)
font = lambda size: ImageFont.load_default(size=size)
canvas = Image.new('RGB', (1200, 472), '#0b0912')
d = ImageDraw.Draw(canvas)
d.text((25, 18), 'NECROCRAFT / FINAL SELECTION', font=font(27), fill='#ffe0a2')
d.text((25, 54), 'A timed trial in the hidden hall', font=font(15), fill='#b9acc8')
gold, red, ink = '#ffce7e', '#ff7770', '#8f6aaf'
for panel, (title, note) in enumerate((('01 / TAKE THE FLAME','Start at the hearth.'),('02 / LIGHT THE SEALS','Red crosses cost time.'),('03 / RETURN TO HEARTH','Bring the flame back.'))):
    im = Image.new('RGBA',(384,370),'#151021'); d = ImageDraw.Draw(im)
    d.rounded_rectangle((1,1,382,368), radius=15, outline='#85659e', width=2)
    d.rounded_rectangle((5,5,378,364), radius=13, outline='#37294a', width=1)
    d.text((18,13),title,font=font(17),fill=gold)
    d.text((18,334),note,font=font(15),fill='#d3bedf')
    def xy(x,z):
        scale=19+(z+7)*1.04
        return 191+(x-.5)*scale, 204-z*19
    for z in range(-6,7):
        for x in range(-3,5):
            pts=[xy(a,b) for a,b in [(x-.5,z-.5),(x+.5,z-.5),(x+.5,z+.5),(x-.5,z+.5)]]
            d.polygon(pts,fill=('#241b33' if (x+z)%2 else '#2a2039'),outline='#392c48')
    d.line([xy(x,z) for x,z in [(-3.5,-6.5),(-3.5,6.5),(4.5,6.5),(4.5,-6.5),(-3.5,-6.5)]], fill=ink, width=2)
    gl=Image.new('RGBA',im.size)
    def signals(draw,halo):
        for tick,x,z in rows[4:]:
            if tick!=angles[panel] or panel==0: continue
            u,v=xy(x,z); rx,ry=17,12
            draw.ellipse((u-rx,v-ry,u+rx,v+ry), outline=red,width=halo+2)
            draw.line((u-6,v-5,u+6,v+5),fill=red,width=halo+2)
            draw.line((u+6,v-5,u-6,v+5),fill=red,width=halo+2)
        for i,(_,x,z) in enumerate(marks):
            u,v=xy(x,z)
            hot = i==(1 if panel==1 else 0)
            tint=gold if hot or panel==2 else '#84667b'
            r=17 if hot else 11
            draw.ellipse((u-r,v-r*.57,u+r,v+r*.57),outline=tint,width=halo+2)
            if hot: draw.ellipse((u-r-5,v-r*.57-3,u+r+5,v+r*.57+3),outline=gold,width=halo+1)
            points=[(0,7),(-8,2),(-8,-5),(-3,-12),(-2,-4),(4,-15),(4,-5),(8,-8),(10,-1),(7,4),(0,7)]
            draw.line([(u+a,v+b-17) for a,b in points],fill=tint,width=halo+2)
            if hot:
                for k in range(7):
                    a=k*2.4; w=u+18*cos(a); h=v-18+18*sin(a)
                    draw.ellipse((w-1,h-1,w+1,h+1),fill=gold)
            if not halo: draw.text((u,v+18),'H' if i==0 else str(i),anchor='mm',font=font(13),fill=tint)
    signals(ImageDraw.Draw(gl),5)
    im = Image.alpha_composite(im,gl.filter(ImageFilter.GaussianBlur(7)))
    signals(ImageDraw.Draw(im),0)
    canvas.paste(im.convert('RGB'),(12+396*panel,83))
canvas.save(root/'build/final-selection-preview.png',optimize=True)
