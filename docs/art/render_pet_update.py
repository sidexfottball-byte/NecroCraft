"""Concept image for the pet update; this is not a Minecraft capture."""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[2]
im = Image.new('RGB', (1120, 570))
d = ImageDraw.Draw(im)
for y in range(im.height):
    d.line((0, y, im.width, y), fill=(17 + y//42, 15 + y//65, 28 + y//29))

paper, gold, muted = '#fff0d3', '#e8ae72', '#c9abc6'

def text(x, y, s, size=18, color=paper):
    d.text((x, y), s, font=ImageFont.load_default(size=size), fill=color)


def panel(box, edge='#916344', fill='#241b30', radius=17):
    d.rounded_rectangle(box, radius, fill=fill, outline=edge, width=2)
    a, b, c, e = box
    d.rounded_rectangle((a+4,b+4,c-4,e-4), max(2,radius-4), outline='#553b4c')


def portrait(x, y, kind, k=4):
    art = [
        ['.gggggg.','.gggggg.','.gDggDg.','.ggddgg.','..cccc..','.cccccc.','.gccccg.','..b..b..'],
        ['..wwww..','.wwwwww.','.wDwwDw.','.wwDDww.','..wwww..','..wDDw..','.w.w w.w','..w..w..'],
        ['..rrr...','.ryrr...','..rrrc..','..rccc..','...cccc.','...cbb..','...bb...','....b...'],
        ['........','..dddd..','d.dddd.d','.dddddd.','dDrddrDd','.dddddd.','d.d..d.d','........'],
        ['.pppppp.','.pggggp.','.pgDgDp.','.pggdgp.','..pppp..','.pppppp.','.gppppg.','..p..p..']
    ][kind]
    colors = dict(g='#85b75b', D='#201c2a', d='#5a435d', c='#58c1b7', b='#6356a3', w='#ead8b8', r='#ec6469', y='#ffe28e', p='#e09193')
    for j,row in enumerate(art):
        for i,p in enumerate(row):
            if p in colors:
                d.rectangle((x+i*k,y+j*k,x+(i+1)*k-1,y+(j+1)*k-1), fill=colors[p])


text(36, 25, 'NECROCRAFT  /  0.3.23', 20, gold)
text(36, 54, 'Pet equipment & squad HUD', 33)
text(864, 60, 'DESIGN PREVIEW', 22, muted)
panel((35,113,687,455)); panel((713,113,1085,455))
text(60,133,'01  /  ZOMBIE EQUIPMENT',22,gold)
text(60,169,'Right-click your zombie with gear in hand.',20)
panel((60,219,202,392), fill='#302439')
portrait(83,239,0,12)
text(88,353,'Your zombie',17)
for i, (tile,name) in enumerate(zip(('Sword','Helmet','Chest','Legs','Boots'),range(5))):
    x=227+i*86
    panel((x,231,x+76,310), '#e7b777' if i==0 else '#876158', '#422844' if i==0 else '#32283d', 11)
    atlas=Image.open(ROOT/'src/main/resources/assets/necrocraft/textures/gui/pet_medallions.png').convert('RGBA')
    idx=10+name
    a,b=48*(idx%5),48*(idx//5)
    icon=atlas.crop((a,b,a+48,b+48)).resize((44,44),Image.Resampling.LANCZOS)
    im.paste(icon,(x+16,248),icon)
    text(x+8,320,tile,16,muted)
text(224,363,'LMB: give from hand or bag  /  RMB: take back',16)
text(224,391,'Armor you are wearing stays on you.',17,gold)
text(738,133,'02  /  COMPACT HUD',22,gold)
text(738,169,'Low HP lights up just one tile.',19)
for i, hp in enumerate((1,.32,.86,.73,.94)):
    x,y=743+i%3*68,220+i//3*72
    panel((x,y,x+61,y+65),'#ff9d76' if i==1 else '#856079','#653b50' if i==1 else '#332544',8)
    portrait(x+15,y+10,i)
    d.rectangle((x+9,y+52,x+51,y+55),fill='#513a51')
    d.rectangle((x+9,y+52,x+9+int(42*hp),y+55),fill='#ff917c' if i==1 else '#8ec6a1')
    if i==1: text(x+45,y+4,'!',19,'#ffdc90')
text(738,386,'F8 opens the full squad panel.',18,muted)
panel((35,480,1085,539),fill='#302339')
text(60,498,'03  /  ZOMBIE SKILLS',20,gold)
text(360,499,'Choose an active skill',19)
text(579,499,'>',19,muted)
text(631,499,'Assign key',19,gold)
text(790,499,'>',19,muted)
text(843,499,'Press your key',19)

out=ROOT/'build/pet-update-0.3.23-preview.png'
out.parent.mkdir(exist_ok=True)
im.save(out)
with Image.open(out) as check:
    check.verify()
print(out)
