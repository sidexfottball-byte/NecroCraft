"""Generate the in-game pixel atlas and a static mockup using that exact artwork."""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

root=Path(__file__).resolve().parents[2]
asset=root/'src/main/resources/assets/necrocraft/textures/gui/queen_health.png'
atlas=Image.new('RGBA',(256,128))
styles=[('CRIMSON QUEEN',(239,139,124),(91,41,56),(234,119,116),(170,41,75),(241,175,149)),
        ('PLAGUE QUEEN',(198,221,138),(63,81,49),(197,233,126),(84,142,66),(219,233,162)),
        ('VOID QUEEN',(207,160,241),(76,48,105),(206,150,251),(119,52,180),(228,183,255)),
        ('ABYSS QUEEN',(194,217,242),(55,72,99),(218,234,249),(86,120,160),(171,205,229))]
shape=[(0,12),(5,7),(9,6),(13,1),(226,1),(230,6),(234,7),(239,12),(234,17),(230,18),(226,22),(13,22),(9,18),(5,17)]
for i,(_,light,mid,_,_,_) in enumerate(styles):
    im=Image.new('RGBA',(240,24)); d=ImageDraw.Draw(im)
    d.polygon([(x,y+1) for x,y in shape],fill='#0b0810')
    d.polygon(shape,fill=mid,outline=light)
    d.rectangle((20,3,219,20),fill='#18111e')
    d.line((22,20,217,20),fill=mid)
    d.rectangle((21,13,218,19),fill=mid)
    d.rectangle((22,14,217,18),fill='#090710')
    for x in (10,229):
        d.polygon([(x,4),(x+7,8),(x+9,12),(x+6,16),(x,20),(x-6,16),(x-9,12),(x-7,8)],fill='#1b1420',outline=light)
        d.point((x,5),fill='#fff0d0')
    # Left relief: spider and four pairs of legs.
    d.rectangle((9,10,11,14),fill=light); d.point((10,9),fill=light)
    for k in (8,10,13,15):
        d.line([(5,k),(7,11 if k<12 else 13),(8,11 if k<12 else 13)],fill=light)
        d.line([(15,k),(13,11 if k<12 else 13),(12,11 if k<12 else 13)],fill=light)
    if i==0: d.polygon([(229,7),(232,12),(229,17),(226,12)],fill=light)
    if i==1:
        for p in ((229,9),(226,14),(232,14)): d.ellipse((p[0]-1,p[1]-1,p[0]+1,p[1]+1),fill=light)
    if i==2:
        d.polygon([(229,6),(230,10),(234,12),(230,13),(229,17),(228,13),(224,12),(228,10)],fill=light)
    if i==3:
        d.line((225,12,233,12),fill=light); d.line((229,8,229,16),fill=light)
        d.line((226,9,232,15),fill=light); d.line((226,15,232,9),fill=light)
    atlas.paste(im,(0,i*32))
atlas.save(asset,optimize=True)

out=Image.new('RGB',(1040,526),'#110d18'); d=ImageDraw.Draw(out)
font=lambda size: ImageFont.load_default(size=size)
d.rounded_rectangle((15,15,1024,510),radius=18,outline='#513746',width=2)
d.text((46,30),'NECROCRAFT  /  SPIDER QUEEN BOSS BARS',font=font(26),fill='#f8d49e')
d.text((47,68),'Four frames, four emblems  •  pale trail marks recent damage',font=font(16),fill='#c6a9b9')
for i,(name,light,_,high,low,trail) in enumerate(styles):
    hp=[.84,.63,.39,.26][i]; lag=[.92,.78,.58,.42][i]
    bar=atlas.crop((0,i*32,240,i*32+24)).resize((960,96),Image.Resampling.NEAREST)
    b=ImageDraw.Draw(bar); x=88; span=784
    b.rectangle((x,56,x+round(lag*span)-1,75),fill=trail)
    for j in range(20):
        c=tuple(round(high[k]+(low[k]-high[k])*j/19) for k in range(3))
        b.line((x,56+j,x+round(hp*span)-1,56+j),fill=c)
    b.text((94,10),name,font=font(24),fill=light)
    b.text((865,10),f'{round(hp*100)}%',font=font(24),fill='#fff2da',anchor='rt')
    out.paste(bar,(40,96+i*101),bar)
out.save(root/'build/queen-health-preview.png',optimize=True)
