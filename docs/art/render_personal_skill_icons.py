"""Regenerate the NecroCraft ritual medallions with Pillow (no external assets)."""
from pathlib import Path
import math
from PIL import Image, ImageDraw, ImageColor, ImageOps

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / 'src/main/resources/assets/necrocraft/textures/gui/personal_skill_medallions.png'
S = 3
N = 64
COLORS = ['#bb81f0', '#f4c56c', '#a397ec', '#ed657d', '#f2aa45', '#82d7ef', '#a991f7', '#ca8aff', '#8bb6fc', '#dba98c', '#db96ff']
INK = '#181020'
CREAM = '#fff1c8'

def rgb(c): return ImageColor.getrgb(c) if isinstance(c, str) else c

def mix(a,b,t): return tuple(round(x*(1-t)+y*t) for x,y in zip(rgb(a),rgb(b)))

def xy(values): return tuple(round(v*S) for v in values)

def paint(index):
    accent=COLORS[index]
    im=Image.new('RGBA',(N*S,N*S)); d=ImageDraw.Draw(im)
    def oval(box,fill=None,outline=None,w=1): d.ellipse(xy(box),fill=fill,outline=outline,width=max(1,round(w*S)))
    def line(pts,c,w=1): d.line([xy(p) for p in pts],fill=c,width=max(1,round(w*S)),joint='curve')
    def arc(box,a,b,c,w=1): d.arc(xy(box),a,b,fill=c,width=max(1,round(w*S)))
    def gem(x,y,r,light=CREAM):
        poly([(x,y-r),(x+r*.7,y),(x,y+r),(x-r*.7,y)],light,mix(light,accent,.7),w=.6,edge='#342035')
    def poly(points,top,bottom=None,w=1.8,edge=INK):
        points=[xy(p) for p in points]
        if bottom is None: d.polygon(points,fill=top)
        else:
            mask=Image.new('L',im.size); ImageDraw.Draw(mask).polygon(points,fill=255)
            y0=min(y for x,y in points); y1=max(y for x,y in points)
            strip=Image.new('RGBA',(1,im.height)); strip.putdata([(*mix(top,bottom,min(1,max(0,(y-y0)/max(y1-y0,1)))),255) for y in range(im.height)])
            im.paste(strip.resize(im.size), (0,0),mask)
        if w: d.line(points+[points[0]],fill=edge,width=round(w*S),joint='curve')
    def spark(x,y,r):
        poly([(x,y-r),(x+.75,y-.7),(x+r*.7,y),(x+.75,y+.7),(x,y+r),(x-.75,y+.7),(x-r*.7,y),(x-.75,y-.7)],CREAM,accent,0)
    # Stamped brass rim with offset bevels, enamel inset and small engraved ticks.
    oval((3,4,61,62),'#100d16'); oval((4,3,60,59),'#5b392a','#281922',2)
    oval((6,5,58,57),'#a87547','#ddad67',1.35)
    arc((6,5,58,57),192,313,'#ffe2a1',1.5); arc((6,5,58,57),22,164,'#6a4033',1.7)
    oval((9,8,55,54),'#211923','#2e1d28',1.4)
    for radius in range(22,0,-1):
        oval((32-radius,31-radius,32+radius,31+radius),mix('#151222',accent,.095+.26*(1-radius/22)**1.65))
    arc((10,9,54,53),22,163,mix('#1b1524',accent,.40),.85)
    for i in range(12):
        a=i*math.pi/6; x=32+24.1*math.cos(a); y=31+24.1*math.sin(a)
        oval((x-.7,y-.7,x+.7,y+.7),'#f0be7c')
    if index==0:  # Rune circle with floating mana crystal.
        oval((13,34,51,49),None,'#52305f',3)
        arc((14,34,50,48),0,360,'#dd9bfc',1.7); arc((20,37,44,45),0,360,'#9e67da',1)
        gem(32,27,15,'#f9ddff')
        line([(28,25),(32,15),(32,31)],'#ffebff',1.05); line([(32,31),(38,27)],'#884fb6',1.35)
        for x,y,r in [(18,29,3),(45,28,3.5),(32,46,2.3)]: spark(x,y,r)
    elif index==1:  # Sun seal and broken curse.
        for i in range(8):
            a=i*math.pi/4; x=32+math.cos(a)*14; y=30+math.sin(a)*14
            gem(x,y,4, '#ffe591')
        oval((19,17,45,43),'#5f3829','#231420',2); oval((21,19,43,41),'#ba6f36','#ffc679',1.6)
        poly([(30,21),(34,21),(34,28),(41,28),(41,32),(34,32),(34,39),(30,39),(30,32),(23,32),(23,28),(30,28)],'#ffffde','#f5ab50',1,'#743320')
        line([(31,43),(29,47),(32,49)],'#ffdb9c',1.3); spark(44,44,3)
    elif index==2:  # Two arrowheads trading places through a rift.
        poly([(13,28),(24,16),(24,21),(40,21),(46,27),(39,31),(35,27),(24,27),(24,33)],'#fff0ff','#a477eb')
        poly([(51,34),(40,46),(40,41),(24,41),(18,35),(25,31),(29,35),(40,35),(40,29)],'#d4d3ff','#6870c5')
        line([(17,28),(23,21),(23,24),(37,24)],'#fff5ff',1.15)
        line([(26,37),(40,38),(45,37)],'#e0deff',1.05); spark(47,18,3); spark(17,44,3)
    elif index==3:  # A faceted blood drop inside an open jaw.
        for x,side in [(14,1),(50,-1)]:
            poly([(x,25),(x+7*side,28),(x+4*side,40),(x+1*side,34)],'#ffecbf','#c9988e',1.4)
        poly([(32,13),(35,22),(42,32),(42,39),(38,45),(32,48),(25,45),(21,40),(21,33),(28,23)],'#ffe0ca','#a4124c',2)
        poly([(32,17),(34,27),(38,34),(38,40),(33,44),(29,43),(31,34)],'#ff957d','#dc3057',0)
        line([(29,25),(25,33),(25,38)],'#fff3da',1.5); spark(44,42,2.6)
    elif index==4:  # Crown with an inset ruby and ceremonial base.
        poly([(16,23),(23,30),(32,16),(41,30),(48,23),(45,42),(19,42)],'#fff1ad','#b6612c')
        line([(18,26),(23,32),(32,20),(41,32),(46,26)],'#fff6ca',1.5)
        poly([(19,39),(45,39),(46,44),(18,44)],'#ffe3a0','#d6833a',1.3)
        gem(32,34,5,'#ffadba'); spark(17,20,3); spark(47,20,3); spark(32,12,2.7)
    elif index==5:  # A bright curved slash with a secondary wake.
        poly([(13,41),(21,42),(35,36),(47,24),(50,16),(44,26),(34,33),(22,37),(16,36)],'#729cd7','#3e7298',1)
        poly([(14,37),(23,36),(36,28),(49,15),(45,25),(38,34),(28,41),(20,44),(13,45),(17,40)],'#f1ffff','#4cb5ec')
        line([(17,41),(25,39),(36,31),(46,21)],'#efffff',1.7); spark(19,23,3.9); spark(44,38,3)
    elif index==6:  # Hooded silhouette emerging from a shadow seal.
        oval((14,40,50,49),None,'#c486f6',1.4)
        poly([(15,43),(20,34),(24,31),(23,26),(26,20),(33,14),(41,22),(43,29),(41,33),(47,38),(50,43),(43,46),(23,46)],'#d5b7ff','#49367e')
        poly([(33,21),(39,26),(40,30),(36,36),(29,36),(26,30),(28,25)],'#301c49','#120e22',1.1)
        line([(29,29),(31,30)],'#fce4ff',1.5); line([(35,30),(37,29)],'#fce4ff',1.5)
        line([(33,36),(32,41),(35,45)],'#a886e6',1.25); spark(16,31,2.8); spark(47,29,2.5)
    elif index==7:
        poly([(16,43),(22,37),(26,40),(40,22),(50,14),(44,29),(28,44),(30,47),(24,49)],'#ffedff','#7d43bd')
        line([(27,41),(41,26),(48,17)],'#ffe9ff',1.4)
        for x,y,r in [(17,23,3),(29,16,4),(45,38,3)]: gem(x,y,r,'#e8beff')
    elif index==8:
        for i,c in enumerate(['#576fae','#9eafff','#e7efff']):
            x=13+i*8; poly([(x,23),(x+7,23),(x+18,31),(x+7,40),(x,40),(x+10,31)],c,mix(c,accent,.67),.9)
        spark(39,17,3); spark(23,46,3)
    elif index==9:
        poly([(15,20),(32,13),(49,20),(47,37),(41,44),(32,50),(22,44),(17,37)],'#ffe7ae','#865058')
        poly([(20,24),(32,19),(44,24),(41,38),(32,45),(23,38)],'#714653','#322133',1)
        line([(22,31),(28,31),(31,25),(34,37),(37,31),(42,31)],'#ffdcab',1.8)
        spark(48,42,3); spark(17,17,3)
    else:  # Amethyst eye opening within a broken web.
        for angle in range(15,360,60):
            a=math.radians(angle)
            line([(32+7*math.cos(a),31+7*math.sin(a)),(32+21*math.cos(a),31+21*math.sin(a))],'#8253aa',.8)
        for r in (14,19):
            for a,b in ((10,75),(100,170),(190,260),(284,351)):
                arc((32-r,31-r,32+r,31+r),a,b,'#d798f1',.8)
        poly([(13,31),(22,24),(28,21),(36,21),(42,24),(51,31),(42,38),(35,41),(29,41),(22,38)],'#ffe9fb','#9670eb',1.8)
        oval((25,23,39,39),'#44236f','#fff1fc',1.25)
        gem(32,31,7,'#f1bdff'); line([(32,27),(32,34)],'#38154f',1.35)
        spark(44,17,3.5); spark(21,44,3); spark(46,43,2.6)
    return im.resize((N,N),Image.Resampling.LANCZOS)

def main():
    atlas=Image.new('RGBA',(1024,128))
    for i in range(len(COLORS)):
        normal=paint(i)
        atlas.paste(normal,(i*N,0))
        locked=ImageOps.colorize(ImageOps.grayscale(normal),'#151019','#b19b92').convert('RGBA'); locked.putalpha(normal.getchannel('A'))
        atlas.paste(locked,(i*N,N))
    atlas.save(OUT,optimize=True)
    print(OUT)

if __name__=='__main__': main()
