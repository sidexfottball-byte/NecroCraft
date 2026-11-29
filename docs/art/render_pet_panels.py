from pathlib import Path
from math import cos, sin, pi
from functools import lru_cache
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[2]
GUI = ROOT/'src/main/resources/assets/necrocraft/textures/gui'
BUILD = ROOT/'build'
BUILD.mkdir(exist_ok=True)
S=3
COLORS=['#ed8294','#efa979','#94bde2','#92c39b','#c49be5']
PAPER='#f0d7af'
GOLD='#d9a56d'

def points(seq): return [(round(x*S),round(y*S)) for x,y in seq]

@lru_cache(maxsize=None)
def tile(i):
    im=Image.new('RGBA',(48*S,48*S)); d=ImageDraw.Draw(im)
    def oval(box,**kw): d.ellipse(tuple(round(v*S) for v in box),**kw)
    def line(coords,fill,width=1): d.line(points(coords),fill=fill,width=round(width*S),joint='curve')
    def shape(coords,fill,outline='#ffe3af'): d.polygon(points(coords),fill=fill,outline=outline,width=S)
    c=COLORS[i%5]
    if i>=15:
        # Transparent FX: fine gold crescent and travelling highlight.
        for r,a in [(21,48),(20,86),(19,205),(18,75)]:
            d.arc((int((24-r)*S),int((24-r)*S),int((24+r)*S),int((24+r)*S)),
                  218,318,fill=(255,206,121,a),width=S)
        d.arc((5*S,5*S,43*S,43*S), 253,280,fill='#fff0c8',width=S)
        shape([(24,1),(26,5),(24,8),(22,5)],'#fff1c9')
        return im.resize((48,48),Image.Resampling.LANCZOS)
    oval((2,3,46,47),fill='#170e1a',outline='#644337',width=S)
    oval((3,2,45,44),fill='#644337',outline='#f0c38b',width=S)
    oval((6,5,42,41),fill='#312332',outline='#ad744e',width=S)
    for r in range(15,0,-1): oval((24-r,23-r,24+r,23+r),fill=(38+(15-r),26+(15-r),43+(15-r)))
    for a in range(8):
        x=24+19*cos(a*pi/4); y=23+19*sin(a*pi/4)
        shape([(x,y-1),(x+1,y),(x,y+1),(x-1,y)],GOLD,GOLD)
    for j in range(24):
        a=j*pi/12
        line([(24+17*cos(a),23+17*sin(a)),(24+18*cos(a),23+18*sin(a))], '#795345')
    d.arc((4*S,3*S,44*S,43*S),205,297,fill='#ffe5ab',width=S)
    if i==0:
        shape([(24,34),(12,22),(13,16),(18,13),(24,17),(30,13),(35,16),(36,22)],c)
        line([(15,24),(20,24),(23,19),(26,27),(28,23),(33,23)],'#fff4d2')
    elif i==1:
        shape([(19,25),(29,11),(35,10),(34,17),(23,29)],c)
        line([(16,22),(26,32)],'#ffe3af',2); line([(20,28),(14,34)],GOLD,3)
    elif i==2:
        shape([(24,11),(34,15),(33,26),(29,32),(24,35),(18,32),(14,26),(14,15)],c)
        shape([(24,15),(29,23),(24,30),(19,23)],'#42546e')
    elif i==3:
        shape([(13,32),(17,18),(28,11),(37,12),(31,19),(26,19),(29,21),(24,26),(20,25),(20,28)],c)
        line([(13,33),(29,16)],'#fff8d4');line([(11,26),(17,25)],c)
    elif i==4:
        for k in range(4):
            a=k*pi/2; x=24+9*cos(a);y=23+9*sin(a)
            shape([(x,y-5),(x+6,y),(x,y+5),(x-6,y)],c)
        shape([(24,16),(31,23),(24,30),(17,23)],'#6a4e91')
        line([(21,23),(27,23)],'#fff4d2',2);line([(24,20),(24,26)],'#fff4d2',2)
    elif i==5: # A spark inside a crescent
        shape([(27,10),(16,16),(13,24),(19,32),(28,35),(34,29),(25,28),(21,23),(23,16)],c)
        shape([(30,12),(32,17),(37,19),(32,21),(30,26),(28,21),(23,19),(28,17)],'#fff0b4')
    elif i==6: # Eye
        shape([(10,23),(17,16),(24,14),(31,16),(38,23),(31,30),(24,32),(17,30)],c)
        oval((19,17,29,29),fill='#412337',outline='#ffdb99',width=S)
        oval((23,20,26,23),fill='#ffedbd')
    elif i==7: # Hourglass
        shape([(14,12),(34,12),(30,19),(25,23),(30,28),(34,34),(14,34),(18,28),(23,23),(18,19)],'#364358')
        shape([(18,15),(30,15),(24,22)],c);shape([(18,31),(24,26),(30,31)],c)
    elif i==8: # Twin echoes
        shape([(14,17),(22,11),(29,18),(25,24),(20,20),(14,26),(10,22)],c)
        shape([(21,27),(28,20),(35,26),(38,23),(38,30),(30,35)],'#426252')
        line([(19,28),(23,24),(27,27)],'#f8e8b7',1.4)
    elif i==9: # Crown
        shape([(12,16),(20,21),(24,12),(28,21),(36,16),(32,31),(16,31)],c)
        line([(17,28),(31,28)],'#42304f',1.4);oval((22,22,26,26),fill='#ffe5a1')
    elif i==10: # Sword slot
        shape([(14,27),(30,10),(36,10),(36,16),(20,33)],'#b3c6d8')
        line([(13,24),(24,35)],'#e1ac71',2);line([(18,30),(13,35)],'#ac7756',2)
    elif i==11: # Helmet
        shape([(13,21),(17,14),(24,11),(31,14),(35,21),(34,32),(28,32),(28,24),(20,24),(20,32),(14,32)],'#bd9d86')
        line([(15,21),(33,21)],'#fff0cd')
    elif i==12: # Breastplate
        shape([(14,13),(20,12),(24,18),(28,12),(34,13),(38,22),(33,25),(32,34),(16,34),(15,25),(10,22)],'#8eacc4')
        line([(16,23),(24,28),(32,23)],'#e1eef3',1.5)
    elif i==13: # Legguards
        shape([(15,13),(33,13),(35,33),(27,34),(24,23),(21,34),(13,33)],'#9cb09b')
        line([(16,18),(32,18)],'#f4e9bf',1.5)
    elif i==14: # Boots
        shape([(12,15),(20,15),(22,25),(23,32),(10,32),(10,28),(14,25)],'#ab8bab')
        shape([(27,15),(35,15),(34,25),(38,28),(38,32),(25,32),(26,25)],'#ab8bab')
    return im.resize((48,48),Image.Resampling.LANCZOS)

atlas=Image.new('RGBA',(240,192))
for i in range(16): atlas.paste(tile(i),(i%5*48,i//5*48))
atlas.save(GUI/'pet_medallions.png',optimize=True)

leather=Image.open(GUI/'player_skill_gilding.png').convert('RGBA').crop((0,0,456,392))

def mock(tree, gear=False, phase=.31):
    img=Image.new('RGB',(1120,580),'#17101c'); d=ImageDraw.Draw(img)
    def p(x,y): return (round(x*2+8),round(y*2+8))
    def label(x,y,s,n=9,color=PAPER): d.text(p(x,y),s,font=ImageFont.load_default(size=n*2),fill=color,anchor='mm')
    def panel(x,y,w,h):
        art=leather.resize((w*2,h*2),Image.Resampling.LANCZOS);img.paste(art,p(x,y),art)
    def btn(x,y,w,h,s,active=False):
        a,b=p(x,y);d.rounded_rectangle((a,b,a+w*2,b+h*2),radius=12,fill='#5d4046' if active else '#362633',outline='#d6a976' if active else '#8f674f',width=2)
        d.rounded_rectangle((a+4,b+4,a+w*2-4,b+h*2-4),radius=9,outline='#85614f',width=1)
        if s:label(x+w/2,y+h/2,s,8)
    def emblem(i,x,y,size=36,shine=False):
        art=tile(i).resize((size*2,size*2),Image.Resampling.LANCZOS); img.paste(art,p(x-size/2,y-size/2),art)
        if shine:
            art=tile(15).rotate(-phase*360,resample=Image.Resampling.BICUBIC).resize((size*2+8,size*2+8),Image.Resampling.LANCZOS)
            img.paste(art,p(x-size/2-2,y-size/2-2),art)
    def floor(x,y):
        a,b=p(x,y); d.ellipse((a-78,b-21,a+78,b+21),outline='#a7785c',width=2)
        for i in range(12):
            xx=a+78*cos(i*pi/6); yy=b+21*sin(i*pi/6)
            d.polygon([(xx-3,yy),(xx,yy-4),(xx+3,yy),(xx,yy+4)],fill=GOLD)
        for i in range(9):
            t=phase*2*pi+i*.54;xx=a+(72-i*2)*cos(t);yy=b-11-((phase*24+i*5)%35)+13*sin(t)
            r=2 if i%3 else 3
            d.polygon([(xx-r,yy),(xx,yy-r),(xx+r,yy),(xx,yy+r)],fill='#ffe4a7' if i<2 else '#a77956')
    def parrot(x,y):
        a,b=p(x,y)
        def poly(coords,c): d.polygon([(a+3*xx,b+3*yy) for xx,yy in coords],fill=c)
        poly([(-8,5),(-13,24),(-3,16),(1,6)],'#658bb4');poly([(-12,-1),(-7,-10),(4,-9),(11,-2),(8,12),(-8,12)],'#5aaf9d')
        poly([(-10,2),(-29,-5),(-26,3),(-12,11)],'#4d799f');poly([(6,0),(22,-12),(17,0),(8,6)],'#6eacc1')
        poly([(-5,-10),(-2,-20),(10,-20),(13,-11),(6,-6)],'#65c9ae');poly([(10,-14),(17,-11),(11,-7)],'#dbc186')
        poly([(5,-17),(9,-17),(9,-13),(5,-13)],'#fff0c4');poly([(7,-16),(9,-16),(9,-14),(7,-14)],'#2f2736')
    panel(0,0,552,270)
    for x in (28,524):
        a,b=p(x,19)
        d.line((a-18,b,a+18,b),fill='#b18660',width=2)
        d.polygon([(a-5,b),(a,b-5),(a+5,b),(a,b+5)],fill='#f5c784')
    if tree:
        label(276,19,'PET SKILL TREE  /  ZOMBIE',12)
        panel(14,38,326,187);panel(350,38,188,187)
        btn(26,48,143,23,'ATTRIBUTES',True);btn(183,48,143,23,'SPECIES SKILLS')
        for i,(x,y) in enumerate(zip([61,119,177,235,293],[103,146,163,146,103])):
            a,b=p(x,83); xx,yy=p(177,83);d.line((a,b,xx,yy),fill='#ab795c',width=2);d.line((a,b,a,p(x,y-15)[1]),fill=COLORS[i],width=2)
            btn(x-23,y-16,46,39,'',i==2);emblem(i,x,y+3,33 if i==2 else 31,i==2);label(x,y+28,['2 / 4','1 / 4','3 / 4','0 / 4','1 / 3'][i],8)
        a,b=p(177,83+phase*58)
        d.polygon([(a-4,b),(a,b-6),(a+4,b),(a,b+6)],fill='#ffedc4')
        label(177,209,'Soul level: 12  ·  Skill points: 4',9)
        label(444,53,'DEFENSE',10,COLORS[2]);floor(444,139);emblem(2,444,105,48,True)
        label(444,156,'Level 1  ·  Cost: 1 point',8);btn(361,171,166,21,'PREVIEW',True);btn(361,196,166,21,'RAISE RANK')
        btn(26,234,132,23,'BACK');btn(174,234,152,23,'KEY BINDS')
    else:
        label(276,19,'PET COMMANDS  /  '+('ZOMBIE' if gear else 'PARROT'),12)
        panel(14,35,170,190);panel(194,35,344,190)
        label(99,54,'FOLLOW ME',9,GOLD);floor(99,137)
        if gear:
            a,b=p(99,113)
            d.rectangle((a-28,b-24,a+28,b+23),fill='#6a919f',outline='#b8dbd8',width=3)
            d.rectangle((a-21,b-57,a+21,b-21),fill='#768c63',outline='#bed1a3',width=3)
            d.rectangle((a-22,b-57,a+22,b-45),fill='#acc6cc')
            d.rectangle((a-14,b-40,a-6,b-34),fill='#263b35');d.rectangle((a+6,b-40,a+14,b-34),fill='#263b35')
            d.rectangle((a-26,b+23,a-5,b+43),fill='#434a70');d.rectangle((a+5,b+23,a+26,b+43),fill='#434a70')
        else: parrot(100+4*sin(2*pi*phase),108+6*cos(2*pi*phase))
        label(99,161,'20 / 20 HP' if gear else '6 / 6 HP',10);btn(27,184,144,26,'SKILL TREE')
        for i,s in enumerate(['FOLLOW ME','STAY HERE','GUARD THIS SPOT','FOLLOW WITHOUT FIGHTING']):btn(206+i%2*160,48+i//2*26,150,23,s,i==0)
        btn(206,102,150,23,'SKILLS: AUTOMATIC',True);btn(366,102,150,23,'SECOND WIND')
        if gear:
            label(361,137,'EQUIPMENT',9,GOLD)
            for i,name in enumerate(['SWORD','HELMET','CHEST','LEGS','BOOTS']):
                lx=214+i*61;btn(lx,150,51,34,'',i<3);emblem(10+i,lx+25,167,27,i==2);label(lx+25,191,name,8)
            label(361,206,'Left click: give held item   /   Right click: take back',8)
        else:
            btn(206,132,310,25,'AERIAL SCOUTING',True);label(361,177,'Manual camera · works only with room to fly',8)
        btn(365,233,154,23,'RECALL THIS PET');btn(30,233,125,23,'CLOSE')
    label(276,278,'STATIC UI MOCKUP  /  NOT A MINECRAFT SCREENSHOT',8,'#bca6b8')
    return img

mock(True).save(BUILD/'pet-tree-preview.png',optimize=True)
mock(False).save(BUILD/'pet-command-preview.png',optimize=True)
mock(False, True).save(BUILD/'pet-gear-preview.png',optimize=True)

# The chat gets a static storyboard; the shimmer itself runs in the mod.
strip=Image.new('RGB',(1120,202),'#211723'); pen=ImageDraw.Draw(strip)
pen.text((560,18),'MEDALLION MOTION  /  THREE FRAMES',font=ImageFont.load_default(size=17),anchor='mm',fill=PAPER)
for panel_index,phase in enumerate((.14,.40,.68)):
    left=14+371*panel_index
    pen.rounded_rectangle((left,35,left+350,184),radius=16,fill='#312331',outline='#986f52',width=2)
    scene=mock(True,phase=phase)
    tile_frame=scene.crop((306,222,419,388)).resize((82,120),Image.Resampling.LANCZOS)
    strip.paste(tile_frame,(left+28,52))
    pen.text((left+223,110),('01  IGNITE','02  GLIDE','03  SETTLE')[panel_index],
             font=ImageFont.load_default(size=19),anchor='mm',fill=PAPER)
strip.save(BUILD/'pet-motion-storyboard.png',optimize=True)
