"""Render the HUD atlas and a labeled still using the actual frame artwork."""
from math import cos, sin, pi, hypot
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont, ImageFilter

ROOT = Path(__file__).resolve().parents[2]
ATLAS = ROOT / 'src/main/resources/assets/necrocraft/textures/gui/queen_health.png'
STYLE = [
    ('CRIMSON QUEEN', '#faad88', '#992b49', '#42192c', '#ea7774', '#aa294b', '#f1af95'),
    ('PLAGUE QUEEN', '#d9f486', '#5a753a', '#263125', '#c5e97e', '#548e42', '#dbe9a2'),
    ('VOID QUEEN', '#ddafff', '#744193', '#321e50', '#ce96fb', '#7734b4', '#e4b7ff'),
    ('ABYSS QUEEN', '#cfe9fc', '#526e98', '#1b2a45', '#daeaf9', '#5678a0', '#abcde5'),
]
SCALE = 4

def design(row):
    name, ice, metal, dark, *_ = STYLE[row]
    im = Image.new('RGBA', (260*SCALE, 32*SCALE))
    d = ImageDraw.Draw(im)
    def pts(points): return [(round(x*SCALE), round(y*SCALE)) for x,y in points]
    def poly(points, fill): d.polygon(pts(points), fill=fill)
    def line(points, ink, weight=.4): d.line(pts(points),fill=ink,width=max(1,round(SCALE*weight)),joint='curve')
    def ellipse(x,y,w,h,ink,outline=None): d.ellipse((round((x-w)*SCALE),round((y-h)*SCALE),round((x+w)*SCALE),round((y+h)*SCALE)),fill=ink,outline=outline,width=2)
    def gem(x,y,w,h,ink): poly([(x,y-h),(x+w,y),(x,y+h),(x-w,y)],ink)
    hull=[(18,3),(32,5),(226,5),(236,2),(248,6),(259,15),(255,22),(241,27),(227,28),(33,28),(20,30),(5,23),(1,16),(6,8)]
    poly([(x,y+1) for x,y in hull], '#090611')
    poly(hull,'#16101e'); line(hull+[hull[0]],metal,1.1)
    poly([(30,7),(230,7),(240,5),(251,13),(248,20),(233,26),(30,26),(24,20),(24,12)],dark)
    line([(32,6.5),(224,6.5),(237,3.6),(246,7)],ice,.42)
    line([(31,25.8),(231,25.8),(247,21),(253,16)],ice,.50)
    line([(38,16.6),(232,16.6),(237,19),(233,24.4),(38,24.4)],metal,.57)
    poly([(38,18),(233.9,18),(233.9,23.9),(38,23.9)],'#0a0812')
    for x in range(42,224,8): line([(x,19.4),(x-1.8,22.8)],dark,.32)
    for j in range(3):
        line([(231+j*3,8-j*.45),(240+j*2,12),(233+j*3,17.5)],metal,.50)
        line([(229+j*2.7,15),(236+j*3,18),(231+j*3,22)],metal,.42)
    gem(246,14,4.5,5.1,metal); gem(246,13.7,2.25,2.7,ice)
    # Gothic medallion: isolated silhouette is retained at narrow GUI scales.
    shadow=Image.new('RGBA',im.size); sh=ImageDraw.Draw(shadow)
    sh.ellipse((4*SCALE,1*SCALE,33*SCALE,30*SCALE),fill=ice+'88')
    im=Image.alpha_composite(im,shadow.filter(ImageFilter.GaussianBlur(2.1*SCALE))); d=ImageDraw.Draw(im)
    badge=[(18,.6),(25,3),(29,6),(33,10),(35,15.8),(31,20),(28,25),(23,28),(18,31),(13,28),(8,25),(5,21),(1,16),(4,10),(8,6),(12,3)]
    poly(badge,'#130e1c'); line(badge+[badge[0]],metal,1.4); line(badge+[badge[0]],ice,.38)
    ellipse(18,16,11.6,11.7,dark,metal)
    ellipse(18,16,10.2,10.3,'#130e1c',ice)
    web=[(18+9*cos(k*pi/4),16+9*sin(k*pi/4)) for k in range(8)]
    for i,p in enumerate(web):
        line([(18,16),p],metal,.27)
        q=web[(i+1)%8]
        line([p,((p[0]+q[0])/2*.89+18*.11,(p[1]+q[1])/2*.89+16*.11),q],metal,.34)
    gem(18,2.6,1.9,1.8,ice); gem(18,29,1.7,1.4,ice)
    if row==0:
        # Faceted crimson fang crown.
        poly([(11,9),(15,11),(18,7.3),(21,11),(25,9),(23.3,18),(18,24),(12.7,18)],metal)
        poly([(13,11),(16,13),(18,9),(20,13),(23,11),(21,17),(18,20.4),(15,17)],ice)
        gem(18,15.8,2.4,3.2,'#fff0d7'); gem(18,16,1.2,1.9,'#a52d51')
        line([(13,17),(14,21),(16.7,23)],ice,.7); line([(23,17),(22,21),(19.3,23)],ice,.7)
    elif row==1:
        # Thorn cage around three venom beads.
        line([(13,23),(10.9,17),(13,12),(16,10)],ice,.65); line([(23,23),(25.1,17),(23,12),(20,10)],ice,.65)
        for x,y,r in [(18,12.6,2.8),(14.7,18.5,2),(21.3,18.5,2)]:
            gem(x,y,r,r+1.4,metal); gem(x,y-.2,r*.7,r,ice); gem(x,y-.9,.65,1,'#f9ffe0')
        poly([(15,23),(18,20.5),(21,23),(18,25)],metal)
    elif row==2:
        # Rift eye and rotating-star motif (static metal relief).
        poly([(18,6.7),(20,12.2),(27,16),(20,19.7),(18,25.3),(16,19.7),(9,16),(16,12.2)],metal)
        gem(18,16,7.6,3.8,ice); gem(18,16,4.1,3.1,dark); gem(18,16,1.28,2.6,'#f7e6ff')
        gem(18,10,1,1.6,ice); gem(18,22,1,1.6,ice)
    else:
        # Moonlit compass with a hollow center.
        for k in range(8):
            a=k*pi/4; r=8.5 if k%2==0 else 6.4
            p=(18+cos(a)*r,16+sin(a)*r)
            line([(18,16),p],ice,.8)
            line([p,(18+cos(a)*5.2+sin(a)*1.7,16+sin(a)*5.2-cos(a)*1.7)],metal,.5)
        gem(18,16,3.9,4.5,ice); gem(18,16,2.4,2.9,dark); gem(18,16,1,1.6,'#effcff')
    return im.resize((520,64),Image.Resampling.LANCZOS)

atlas=Image.new('RGBA',(528,288))
for i in range(4): atlas.paste(design(i),(0,72*i))
atlas.save(ATLAS,optimize=True)

out=Image.new('RGB',(1152,635),'#100c17'); d=ImageDraw.Draw(out)
font=lambda n:ImageFont.load_default(size=n)
d.rounded_rectangle((20,18,1130,615),radius=23,outline='#614258',width=2)
d.text((56,39),'NECROCRAFT / QUEEN HEALTH',font=font(32),fill='#ffdfad')
d.text((58,86),'Four reliefs  ·  Phase gems  ·  Shimmer and damage trail',font=font(18),fill='#c8b0c5')
from PIL import ImageColor
for i,(name,ice,metal,dark,hi,lo,trail) in enumerate(STYLE):
    hp=[.84,.62,.39,.23][i]; lag=[.93,.78,.52,.36][i]; phase=[1,1,2,3][i]
    bar=atlas.crop((0,i*72,520,i*72+64)).resize((1040,128),Image.Resampling.LANCZOS)
    b=ImageDraw.Draw(bar); x=152; span=784; end=x+round(hp*span)
    b.rectangle((end,72,x+round(lag*span),95),fill=trail)
    h,l=ImageColor.getrgb(hi),ImageColor.getrgb(lo)
    for j in range(24):
        ink=tuple(round(h[k]+(l[k]-h[k])*j/23) for k in range(3))
        b.line((x,72+j,end,72+j),fill=ink)
    for j in range(8):
        p=(.16+i*.071+j*.139)%1
        xx=x+round(span*p)
        if xx+7<end:
            yy=78+round(4*sin(j*1.4+i)); b.line((xx,yy,xx+6,yy),fill=ice,width=2)
    b.line((end,74,end,93),fill='#ffead4',width=3)
    for j in range(1,4):
        xx=(181+(j-1)*8)*4
        b.polygon([(xx,29),(xx+5,39),(xx,49),(xx-5,39)],fill=ice if j==phase else metal)
    b.text((157,27),name,font=font(27),fill=ice)
    b.text((925,27),f'{round(100*hp)}%',font=font(27),fill='#fff0db',anchor='rt')
    out.paste(bar,(56,112+i*118),bar)
(ROOT/'build').mkdir(exist_ok=True)
out.save(ROOT/'build/queen-health-dynamic-preview.png',optimize=True)
