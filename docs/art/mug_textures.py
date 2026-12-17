"""Generate the Copper Mug's own 1.12 material tiles from scratch, with PIL."""
from pathlib import Path
from PIL import Image,ImageDraw
from random import Random
import math
folder=Path('src/main/resources/assets/necrocraft/textures/blocks/mug')
folder.mkdir(exist_ok=True,parents=True)
tones=dict(iron='4f4947', oak='8e4926', copper='ac5b29', brass='e8a84f', wax='ffda93', fire='ff9c18', core='fffcd8', dark='28222b', walnut='562d1e', cherry='702f20', mahogany='481c15', bark='583927', maple='b57239', gold='ffe08a', stone='776763', ash='524543', basalt='393039', linen='f3d9b6', parchment='ceab76', claret='8b2029', plum='502039', silk='d03927', moss='657644', teal='245158', blue='355982', verdigris='488b79', bone='dec6a0', hay='d0983a', apple='ce3021', meat='a03a29', clay='bd6438', wine='4a1326', honey='db7b28', jade='154738', water='478697', silver='a9a9ad', glass='548593', coal='261d1e', leather='6c3620', sack='9c7345')
def rgb(s):return tuple(bytes.fromhex(s))
def at(c,v):return tuple(min(255,max(0,int(j+v))) for j in c)
def texture(name,base):
    r=Random(name); c=rgb(base); img=Image.new('RGB',(16,16)); px=img.load()
    grain=name in 'oak walnut cherry mahogany bark maple leather'.split()
    metal=name in 'iron silver brass copper gold dark'.split()
    fabric=name in 'sack linen claret plum silk'.split()
    for y in range(16):
        for x in range(16):
            shade=r.randint(-9,9)
            if grain:
                shade+=Random(name+str(y)+str(int((x+(y*7)%9)/10))).randint(-17,13)
                if (y in (4,11) and x%11<8):shade-=17
                if y==0:shade+=24
                if y==15:shade-=27
            if metal:
                shade+=12*math.sin((y+x*.34)*.8)
                if x*y==0:shade+=41
                if x==15 or y==15:shade-=27
            if fabric:shade+=(x%2*4+y%2*6)-6+11*math.cos(x*1.1)
            if name in ('glass','water','wine','jade','honey') and (x+y)%11 in (2,3):shade+=29
            if name=='fire':shade+=87*y/16
            px[x,y]=at(c,shade)
    return img
tiles={k:texture(k,v) for k,v in tones.items()}
atlas=Image.new('RGB',(128,16))
for n,img in enumerate(list(tiles.values())[:8]):atlas.paste(img,(n*16,0))
atlas.save(folder/'wheels.png')
for name,img in tiles.items():img.save(folder/(name+'.png'))

# Embroidered, painted and engraved panels.
for name,key in [('goblet','claret'),('crest','teal'),('kilim','claret'),('chart','parchment'),('dial','linen'),('script','linen'),('checker','parchment'),('mirror','blue'),('growth','maple'),('brocade','plum'),('world','teal'),('reed','sack'),('slate','basalt')]:
    img=tiles[key].resize((32,32),Image.Resampling.NEAREST)
    d=ImageDraw.Draw(img);r=Random(name)
    ink='#41221f';thread='#e4aa59';bright='#ffda91'
    if name in ('goblet','crest','kilim','brocade'):
        for i,k in [(0,ink),(1,thread),(3,'#b5733a')]:d.rectangle((i,i,31-i,31-i),outline=k)
        for x in (4,27):
            for y in (4,27):d.polygon(((x-2,y),(x,y-2),(x+2,y),(x,y+2)),fill=bright)
        if name=='goblet':
            d.rectangle((19,10,26,19),outline=thread,width=2)
            d.rectangle((8,9,21,23),fill=ink,outline=bright,width=2)
            for x in (12,16):d.line((x,11,x,20),fill=thread,width=2)
            for x in (10,15,19):d.ellipse((x-2,6,x+2,10),fill=bright)
        else:
            for a in range(10,0,-3):d.line(((16-a,16),(16,16-a),(16+a,16),(16,16+a),(16-a,16)),thread,width=1)
            for i in range(6,27,4):
                for j in (2,29):d.point((i,j),bright);d.point((j,i),bright)
    if name in ('chart','world'):
        for x,y in [(10,12),(21,19),(8,25),(27,4)]:
            for i in range(24):
                u=x+r.randint(-4,4);v=y+r.randint(-4,4)
                d.rectangle((u,v,u+2,v+2),r.choice(['#738049','#9a8b57','#ae9a63']))
        if name=='chart':
            d.line([(0,2),(4,7),(3,12),(14,18),(15,27),(22,31)],'#366069',width=2)
            d.line([(20,7),(25,12)],'#972220',width=2);d.line([(25,7),(20,12)],'#972220',width=2)
            d.rectangle((1,1,30,30),outline=ink)
    if name=='dial':
        for i in range(12):
            a=math.pi*i/6;x=15+round(12*math.sin(a));y=15+round(12*math.cos(a))
            d.rectangle((x,y,x+1,y+1),ink)
        d.line([(10,11),(16,16),(23,6)],ink,width=2)
    if name in ('script','slate'):
        for y in range(5,28,4):
            for x in range(4,26,5):d.line((x,y,x+r.randint(1,4),y),bright if name=='slate' else ink)
        if name=='script':d.ellipse((21,22,28,29),fill='#a03125')
    if name=='checker':
        for y in range(8):
            for x in range(8):
                if (y+x)%2:d.rectangle((x*4,y*4,x*4+3,y*4+3),ink)
    if name=='mirror':
        for a,b in [(11,1),(14,3),(20,2),(37,5),(45,2)]:d.line([(0,a),(a,0)],'#a5c5b7',width=b)
    if name=='growth':
        for i in range(2,16,4):d.ellipse((16-i,16-i,16+i,16+i),outline=ink)
    if name=='reed':
        for y in range(0,32,4):
            for x in range(-(y%8),32,8):
                d.line((x,y,x+6,y),'#e7b874');d.line((x+1,y+3,x+7,y+3),ink)
    img.save(folder/(name+'.png'))
