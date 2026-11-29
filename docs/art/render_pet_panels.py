from pathlib import Path
from math import cos, sin, pi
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

def tile(i):
    im=Image.new('RGBA',(48*S,48*S)); d=ImageDraw.Draw(im)
    def oval(box,**kw): d.ellipse(tuple(round(v*S) for v in box),**kw)
    def line(coords,fill,width=1): d.line(points(coords),fill=fill,width=round(width*S),joint='curve')
    def shape(coords,fill,outline='#ffe3af'): d.polygon(points(coords),fill=fill,outline=outline,width=S)
    c=COLORS[i%5]
    oval((2,3,46,47),fill='#170e1a',outline='#644337',width=S)
    oval((3,2,45,44),fill='#644337',outline='#f0c38b',width=S)
    oval((6,5,42,41),fill='#312332',outline='#ad744e',width=S)
    for r in range(15,0,-1): oval((24-r,23-r,24+r,23+r),fill=(38+(15-r),26+(15-r),43+(15-r)))
    for a in range(8):
        x=24+19*cos(a*pi/4); y=23+19*sin(a*pi/4)
        shape([(x,y-1),(x+1,y),(x,y+1),(x-1,y)],GOLD,GOLD)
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
    else:
        vertices=[]
        for k in range(12):
            a=(k+.4*i)*pi/6; r=14 if k%2==0 else [6,9,5,8,7][i-5]
            vertices.append((24+r*cos(a),23+r*sin(a)))
        shape(vertices,c)
        oval((19,18,29,28),fill='#45304d',outline='#ffe3af',width=S)
        shape([(24,19),(28,23),(24,27),(20,23)],'#fff3cd')
    return im.resize((48,48),Image.Resampling.LANCZOS)

atlas=Image.new('RGBA',(240,96))
for i in range(10): atlas.paste(tile(i),(i%5*48,i//5*48))
atlas.save(GUI/'pet_medallions.png',optimize=True)

leather=Image.open(GUI/'player_skill_gilding.png').convert('RGBA').crop((0,0,456,392))

def mock(tree, gear=False):
    img=Image.new('RGB',(1120,580),'#17101c'); d=ImageDraw.Draw(img)
    def p(x,y): return (round(x*2+8),round(y*2+8))
    def label(x,y,s,n=9,color=PAPER): d.text(p(x,y),s,font=ImageFont.load_default(size=n*2),fill=color,anchor='mm')
    def panel(x,y,w,h):
        art=leather.resize((w*2,h*2),Image.Resampling.LANCZOS);img.paste(art,p(x,y),art)
    def btn(x,y,w,h,s,active=False):
        a,b=p(x,y);d.rounded_rectangle((a,b,a+w*2,b+h*2),radius=12,fill='#5d4046' if active else '#362633',outline='#d6a976' if active else '#8f674f',width=2)
        d.rounded_rectangle((a+4,b+4,a+w*2-4,b+h*2-4),radius=9,outline='#85614f',width=1)
        if s:label(x+w/2,y+h/2,s,8)
    def emblem(i,x,y,size=36):
        art=tile(i).resize((size*2,size*2),Image.Resampling.LANCZOS); img.paste(art,p(x-size/2,y-size/2),art)
    def floor(x,y):
        a,b=p(x,y); d.ellipse((a-78,b-21,a+78,b+21),outline='#a7785c',width=2)
        for i in range(12):
            xx=a+78*cos(i*pi/6); yy=b+21*sin(i*pi/6)
            d.polygon([(xx-3,yy),(xx,yy-4),(xx+3,yy),(xx,yy+4)],fill=GOLD)
    def parrot(x,y):
        a,b=p(x,y)
        def poly(coords,c): d.polygon([(a+3*xx,b+3*yy) for xx,yy in coords],fill=c)
        poly([(-8,5),(-13,24),(-3,16),(1,6)],'#658bb4');poly([(-12,-1),(-7,-10),(4,-9),(11,-2),(8,12),(-8,12)],'#5aaf9d')
        poly([(-10,2),(-29,-5),(-26,3),(-12,11)],'#4d799f');poly([(6,0),(22,-12),(17,0),(8,6)],'#6eacc1')
        poly([(-5,-10),(-2,-20),(10,-20),(13,-11),(6,-6)],'#65c9ae');poly([(10,-14),(17,-11),(11,-7)],'#dbc186')
        poly([(5,-17),(9,-17),(9,-13),(5,-13)],'#fff0c4');poly([(7,-16),(9,-16),(9,-14),(7,-14)],'#2f2736')
    panel(0,0,552,270)
    if tree:
        label(276,19,'PET SKILL TREE  /  ZOMBIE',12)
        panel(14,38,326,187);panel(350,38,188,187)
        btn(26,48,143,23,'ATTRIBUTES',True);btn(183,48,143,23,'SPECIES SKILLS')
        for i,(x,y) in enumerate(zip([61,119,177,235,293],[103,146,163,146,103])):
            a,b=p(x,83); xx,yy=p(177,83);d.line((a,b,xx,yy),fill='#ab795c',width=2);d.line((a,b,a,p(x,y-15)[1]),fill=COLORS[i],width=2)
            btn(x-23,y-16,46,39,'',i==2);emblem(i,x,y+3,31);label(x,y+28,['2 / 4','1 / 4','3 / 4','0 / 4','1 / 3'][i],8)
        label(177,209,'Soul level: 12  ·  Skill points: 4',9)
        label(444,53,'DEFENSE',10,COLORS[2]);floor(444,139);emblem(2,444,105,44)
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
        else: parrot(100,108)
        label(99,161,'20 / 20 HP' if gear else '6 / 6 HP',10);btn(27,184,144,26,'SKILL TREE')
        for i,s in enumerate(['FOLLOW ME','STAY HERE','GUARD THIS SPOT','FOLLOW WITHOUT FIGHTING']):btn(206+i%2*160,48+i//2*26,150,23,s,i==0)
        btn(206,102,150,23,'SKILLS: AUTOMATIC',True);btn(366,102,150,23,'SECOND WIND')
        if gear:
            label(361,137,'EQUIPMENT',9,GOLD)
            for i,name in enumerate(['SWORD','HELMET','CHEST','LEGS','BOOTS']):
                lx=214+i*61;btn(lx,150,51,34,'',i<3);emblem(1 if i==0 else 2,lx+25,167,25);label(lx+25,191,name,8)
            label(361,206,'Left click: give held item   /   Right click: take back',8)
        else:
            btn(206,132,310,25,'AERIAL SCOUTING',True);label(361,177,'Manual camera · works only with room to fly',8)
        btn(365,233,154,23,'RECALL THIS PET');btn(30,233,125,23,'CLOSE')
    label(276,278,'STATIC UI MOCKUP  /  NOT A MINECRAFT SCREENSHOT',8,'#bca6b8')
    return img

mock(True).save(BUILD/'pet-tree-preview.png',optimize=True)
mock(False).save(BUILD/'pet-command-preview.png',optimize=True)
mock(False, True).save(BUILD/'pet-gear-preview.png',optimize=True)
