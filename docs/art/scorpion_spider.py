"""Standalone Scorpion Spider reference model and turnaround; no game assets."""
import base64, io, json, math, random, uuid
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont
import parasite_spider as geo
from spider_incubator import add, sub, dot, cross, unit, render

OUT=Path(__file__).resolve().parents[2]/'build/scorpion-spider'
N=64
# Use the common editable cube and closed-loft constructors with a fresh project.
geo.S=1; geo.atlas=Image.new('RGBA',(N,N)); geo.tiles={}; geo.glow={}; geo.elements=[]; geo.surfaces=[]; geo.owners=[]
geo.uid=lambda key:str(uuid.uuid5(uuid.NAMESPACE_URL,'necrocraft/scorpion-spider/'+key))
pal={
 'shell':[(26,21,24),(41,32,38),(53,44,52),(69,55,59),(86,72,78),(105,89,90)],
 'plate':[(36,30,39),(48,41,57),(61,50,68),(77,63,82),(94,80,98),(122,104,121)],
 'under':[(26,22,22),(35,30,31),(49,39,42),(57,48,53),(75,61,62),(95,77,75)],
 'moss':[(43,45,24),(54,63,30),(72,88,31),(94,114,34),(122,142,45),(153,174,57)],
 'venom':[(57,86,17),(80,124,21),(103,165,25),(138,198,30),(166,226,40),(204,252,62)],
 'sting':[(109,156,22),(136,187,27),(165,219,34),(185,238,41),(213,251,57),(233,255,90)],
}

def tile(kind,j=0):
    j%=4; key=(kind,j)
    if key in geo.tiles:return geo.tiles[key]
    k=len(geo.tiles); x,y=k%8*8,k//8*8; assert y<N
    uv=[x,y,x+8,y+8]; geo.tiles[key]=uv
    im=Image.new('RGBA',(8,8));d=ImageDraw.Draw(im);em=Image.new('L',(8,8));ed=ImageDraw.Draw(em)
    rng=random.Random(str(key)); palette=pal.get(kind,pal['shell'])
    for b in range(8):
        for a in range(8):
            c=palette; v=rng.choices(range(6),weights=(1,3,7,5,3,1))[0]
            vein=(kind=='vein' and (a in (3,4) or (a in (2,5) and (b+j)%5==0)))
            moss=(kind in ('mottled','joint','vein') and (a+2*b+j)%11<3)
            if vein:c=pal['venom'];v=min(5,v+1);ed.point((a,b),fill=180)
            elif moss:c=pal['moss']
            if kind=='sting':ed.point((a,b),fill=220)
            elif kind=='venom':ed.point((a,b),fill=135)
            d.point((a,b),fill=c[v])
    if kind=='eyes':
        for a,b,w in [(0,3,2),(6,3,2),(1,6,2),(5,6,2)]:
            d.rectangle((a,b,a+w-1,b),fill=(191,241,61));ed.rectangle((a,b,a+w-1,b),fill=255)
        for a,b in [(0,2),(7,2),(1,5),(6,5)]:d.point((a,b),fill=(112,163,32))
    if kind=='cheek':
        a=1 if j==0 else 6; d.point((a,3),fill=(145,197,47));ed.point((a,3),fill=215)
    geo.atlas.paste(im,(x,y));
    if em.getbbox():geo.glow[tuple(uv)]=em
    return uv
geo.tile=tile
box,group,limb,loft=geo.box,geo.group,geo.limb,geo.loft
root=group('Паук-Скорпион')
body=group('Панцирь',(0,14,2),root)
box(body,'Грудь',(-7.3,8.5,-11),(7.3,17.1,4.5),'shell')
box(body,'Брюшко',(-8.1,9.3,.5),(8.1,18.3,19.5),{'default':'under','south':'vein'})
for i,(y,z,w,d) in enumerate([(18.0,2.4,6.45,3.8),(19.6,8.65,7.45,3.45),(19.9,14.55,7.05,3.1),(18.75,18.7,5.75,2.0)]):
    box(body,f'Спинная пластина {i+1}',(-w,y-1.6,z-d),(w,y+2.25,z+d),{'default':'mottled','up':'vein','north':'vein'})
    for s,tag in ((-1,'Л'),(1,'П')):
        x=s*(w-.58);box(body,f'Боковая накладка {tag}{i+1}',(x-1.05,y-3.1,z-d+.65),(x+1.05,y+.6,z+d-.55),'plate')
head=group('Голова',(0,14,-13.5),root)
box(head,'Челюсть',(-4.55,7.35,-18.05),(4.55,13.4,-12.1),'under')
box(head,'Глазная пластина',(-6.0,10.05,-19.0),(6,18.2,-9.6),{'default':'shell','north':('eyes',0),'east':('cheek',0),'west':('cheek',1),'up':'plate'})
box(head,'Надбровье',(-5.65,17.65,-19.27),(5.65,18.95,-15.1),'mottled')
for s,tag in ((-1,'Л'),(1,'П')):
    x=s*3.97
    limb(head,'Малый передний крюк '+tag,[((x,10.6,-17.35),1.53,1.58),((s*4.86,8.42,-20.3),1.5,1.49),((s*5.11,4.26,-22.58),.88,.89),((s*4.91,2.94,-23.28),.12,.14)],['plate','mottled','venom'])
    box(head,'Клык '+tag,(s*1.65-.32,6.55,-18.45),(s*1.65+.32,10.49,-17.71),'under')
    for i,(bx,bz,kx,ky,kz,fx,fz) in enumerate([(5.0,-11.2,12.85,19.4,-16.3,19.85,-25.5),(6.1,-6.5,17.8,22.0,-10.65,25.25,-13.25),(6.65,.45,18.6,21.3,1.7,24.2,5.5),(6.75,7.95,15.95,20.15,12.75,20.8,24.7)]):
        a=(s*bx,12.7,bz);b=(s*kx,ky,kz);c=(s*fx,.27,fz)
        g=group(f'Лапа {tag}{i+1}',a,root);k=group(f'Голень {tag}{i+1}',b,g)
        limb(g,f'Бедро {tag}{i+1}',[(a,2.15,2.33),(tuple(u+.81*(v-u) for u,v in zip(a,b)),2.35,2.28),(b,2.01,2.0)],['shell','plate'])
        def lerp(t):return tuple(u+t*(v-u) for u,v in zip(b,c))
        limb(k,f'Когтистая голень {tag}{i+1}',[(lerp(-.035),2.09,2.15),(lerp(.13),2.11,2.18),(lerp(.58),1.71,1.80),
              (lerp(.66),1.79,1.84),(lerp(.78),1.03,1.2),(c,.17,.22)],['plate','mottled','venom','moss','venom'])

# A single articulated tail curls up from the rump and back towards the head.
path=[(0,16.3,16.5),(0,19.7,20.25),(0,25.3,24.5),(0,31.8,25.4),(0,37.1,22.8),
      (0,40.5,18.7),(0,41.05,13.1),(0,39.75,7.75),(0,37.15,3.6),(0,33.2,.92)]
parent=group('Изогнутый хвост',path[0],root)
R=[(-.65,-1),(-1,-.60),(-1,.60),(-.65,1),(.65,1),(1,.60),(1,-.60),(.65,-1)]
for i,(p,q) in enumerate(zip(path,path[1:])):
    g=group(f'Сегмент хвоста {i+1}',p,parent); parent=g
    t=unit(sub(q,p));n=cross(t,(1,0,0)); w=3.12-.105*i; h=2.84-.087*i
    def ring(d,f):return [add(p,(a*w*f,t[1]*d+n[1]*b*h*f,t[2]*d+n[2]*b*h*f)) for a,b in R]
    l=math.dist(p,q); before=len(geo.surfaces)
    loft(g,f'Хвостовая броня {i+1}',[ring(-.74,.77),ring(.35,1),ring(l-.64,.96),ring(l+.65,.74)],['under','plate','shell'])
    # Bright central underside stripe across the articulated rings, like the front/rear view on the sheet.
    e=geo.elements[-1]
    for band in range(3):
        uv=tile('vein',i+band); f=e['faces'][f'f{band}_7']; a,b,A,B=uv
        f['uv']=dict(zip(f['vertices'],[(a,b),(A,b),(A,B),(a,B)])); idx=before+band*8+7
        geo.surfaces[idx]=(geo.surfaces[idx][0],uv)
sting=group('Салатовое жало',path[-1],parent)
limb(sting,'Гранёное жало',[(path[-1],1.92,1.92),((0,31.3,-1.45),2.05,1.78),((0,28.75,-3.35),1.45,1.31),
     ((0,26.25,-3.87),.86,.80),((0,23.05,-4.01),.11,.16)],['venom','sting','sting','sting'])
limb(sting,'Капля под жалом',[((0,22.32,-4.0),.09,.09),((0,21.25,-4.0),.22,.19),((0,20.96,-4.0),.07,.08)],['venom','sting'])


def export():
    OUT.mkdir(parents=True,exist_ok=True)
    atlas=geo.atlas; buf=io.BytesIO(); atlas.save(buf,format='PNG'); png=buf.getvalue()
    model={'meta':{'format_version':'4.10','model_format':'free','box_uv':False},'name':'NecroCraft – Паук-Скорпион',
           'resolution':{'width':N,'height':N},'elements':geo.elements,'outliner':[root],
           'textures':[{'name':'scorpion_spider_atlas.png','uuid':geo.uid('atlas'),'id':'0','width':N,'height':N,'uv_width':N,'uv_height':N,
                        'mode':'bitmap','visible':True,'saved':True,'source':'data:image/png;base64,'+base64.b64encode(png).decode()}]}
    (OUT/'scorpion-spider.bbmodel').write_text(json.dumps(model,ensure_ascii=False,separators=(',',':')),encoding='utf-8')
    sheet=Image.new('RGB',(1410,855),'#1c1c21'); d=ImageDraw.Draw(sheet); font=ImageFont.load_default
    d.text((24,12),'Паук-Скорпион',font=font(size=51),fill='#edf4dc')
    d.text((28,80),'NecroCraft  /  Приспешник Зелёной Матки',font=font(size=22),fill='#bdd391')
    def panel(x,y,w,h,view,label,shadow=False):
        cam=unit(view); right=unit(cross([0,1,0],cam)); up=cross(cam,right); points=[p for quad,_ in geo.surfaces for p in quad]
        rr=[dot(p,right) for p in points]; uu=[dot(p,up) for p in points]
        zoom=min((w-32)/(max(rr)-min(rr)),(h-59)/(max(uu)-min(uu)))
        r=(max(rr)+min(rr))/2;u=(max(uu)+min(uu))/2-10/zoom
        focus=[r*a+u*b for a,b in zip(right,up)]
        im=render((w,h),cam,zoom,focus,shadow=shadow,surface=(geo.surfaces,atlas,geo.glow)); sheet.paste(im,(x,y))
        d.rectangle((x,y,x+w-1,y+h-1),outline='#61664e');d.text((x+12,y+h-28),label,font=font(size=17),fill='#e8eccf')
    panel(24,118,821,700,(-.68,.54,-1),'Основной ракурс',True)
    for i,(view,label) in enumerate([((0,.026,-1),'Спереди'),((1,.026,0),'Сбоку'),((0,.026,1),'Сзади'),
                                    ((.001,1,.023),'Сверху'),((.001,-1,-.023),'Снизу')]):
        panel(865+i%2*263,118+i//2*235,252,225,view,label)
    sheet.save(OUT/'scorpion-spider-preview.png',optimize=True)

if __name__=='__main__':export()
