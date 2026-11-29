"""Static UI mock from the in-mod book and gold-panel textures (not a game capture)."""
from pathlib import Path
from math import pi, cos, sin
from PIL import Image, ImageDraw, ImageFont

root = Path(__file__).resolve().parents[2]
assets = root/'src/main/resources/assets/necrocraft/textures/gui'
book = Image.open(assets/'bestiary_book.png').convert('RGBA').resize((640,360))
atlas = Image.open(assets/'player_skill_gilding.png').convert('RGBA').crop((0,0,456,392))
canvas = Image.new('RGBA',(1160,450),'#17101c')
canvas.alpha_composite(book,(15,48))
f = lambda n: ImageFont.load_default(size=n)
d = ImageDraw.Draw(canvas)
ink='#f7e0bc'
colors=['#9eda94','#83d8cd','#d5bd83','#cf9eec','#ffa58e']
def label(x,y,title,size=13,color=ink):
    d.text((x,y),title,font=f(size),fill=color,anchor='mm')
def panel(x,y,w,h):
    canvas.alpha_composite(atlas.resize((w,h),Image.Resampling.LANCZOS),(x,y))
def button(x,y,w,h,title,color=ink):
    d.rounded_rectangle((x,y,x+w,y+h),radius=5,fill='#342229',outline='#a07552')
    label(x+w/2,y+h/2,title,12,color)
label(580,26,'NECROCRAFT  /  SUMMON SHORTCUTS',22)
label(335,84,'SUMMON TREE',17)
panel(90,107,239,209); panel(348,107,242,209)
button(98,120,88,20,'Book of Souls')
d.line((120,141,120,286),fill='#99704a',width=2)
for i,(name,color) in enumerate(zip(('Animals','Companions','Undead','Monsters','Queens'),colors)):
    y=153+i*27
    d.line((120,y+11,137,y+11),fill=color,width=2)
    button(137,y,88,22,name,color)
d.line((230,133,230,292),fill='#79573e',width=2)
for i,name in enumerate(('Zombie','Skeleton','Husk','Stray','Pigman','Wither Skeleton')):
    y=126+i*25
    d.line((230,y+10,240,y+10),fill=colors[2] if not i else '#79573e')
    button(240,y,79,20,name if i<5 else 'Wither Skel.',colors[2] if not i else '#b6a18d')
label(469,130,'Zombie',16,colors[2]); label(469,155,'Mana: 20  /  Army slots: 1')
label(469,177,'Soul unlocked — choose a sector',12,colors[2]); label(469,219,'Wheel sectors [R]')
for i,name in enumerate(('Zombie','Wolf','Spider','—','—')):
    x=364+i*43
    button(x,236,38,35,str(i+1),colors[2] if not i else ink)
    label(x+19,282,name,10)
label(469,302,'LMB: assign  /  RMB: clear',12)
button(91,327,106,20,'Back')
button(348,327,242,24,'Scroll to select  /  Tap R to summon')
# Wheel uses the same proportions and color families as the client geometry.
panel(675,57,460,339)
cx,cy,s=904,210,1.32
names=['Zombie','Wolf','Spider','—','—']
def band(angle,rin,rout,half,color):
    def point(a,r): return (cx+sin(a)*r*s,cy-cos(a)*r*s)
    phases=[angle-half+2*half*i/24 for i in range(25)]
    d.polygon([point(a,rout) for a in phases]+[point(a,rin) for a in reversed(phases)],fill=color)
for i,name in enumerate(names):
    a=i*2*pi/5
    tint=[colors[2],colors[1],colors[3],'#8e735a','#8e735a'][i]
    band(a,24,81,.60,'#180e16'); band(a,26,79,.59,tint if i==0 else '#7b583f')
    band(a,28,77,.58,'#4a3028'); band(a,30,75,.565,'#55404a' if i==0 else '#342630')
    x,y=cx+sin(a)*53*s,cy-cos(a)*53*s
    d.polygon(((x,y-17),(x+8,y-9),(x,y-1),(x-8,y-9)),fill=tint)
    label(x,y-9,str(i+1),10,'#251925'); label(x,y+10,name,12,tint)
band(0,83,86,.085,'#ffce83')
d.ellipse((cx-24,cy-24,cx+24,cy+24),outline='#9a7855',width=2)
label(cx,cy,'R',15); button(775,64,258,24,'SUMMON WHEEL')
button(737,330,334,25,'Zombie  /  20 mana')
label(cx,370,'RMB: recall aimed servant   •   MMB: stay / follow',13,colors[2])
label(580,424,'STATIC UI MOCKUP  /  NOT AN IN-GAME SCREENSHOT',11,'#bda6b8')
(root/'build').mkdir(exist_ok=True)
canvas.convert('RGB').save(root/'build/summon-wheel-preview.png',optimize=True)

# A static storyboard of the new motion, not consecutive frames from Minecraft.
board=Image.new('RGB',(1160,570),'#17101c')
board.paste(canvas.convert('RGB'),(0,0))
d=ImageDraw.Draw(board)
label(580,453,'MOTION STUDY  /  THREE MOMENTS IN A SECTOR CHANGE',14)
for i,(title,angle,pulse) in enumerate((('01  Start',0,1),('02  Glide',.55,.54),('03  Settle',1.25,.06))):
    x=30+375*i
    d.rounded_rectangle((x,477,x+350,550),radius=11,fill='#281c2b',outline='#7b583f')
    xx,yy=x+41,513
    d.ellipse((xx-23,yy-23,xx+23,yy+23),outline='#816046',width=2)
    d.arc((xx-23,yy-23,xx+23,yy+23),angle*57.2958-101,angle*57.2958-79,fill='#ffd084',width=4)
    label(x+143,513,title,15)
    size=max(1,round(8*pulse))
    d.polygon(((x+266,513-size),(x+266+size,513),(x+266,513+size),(x+266-size,513)),fill='#ffe0a1')
board.save(root/'build/summon-motion-preview.png',optimize=True)
