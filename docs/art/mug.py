"""An original, hand-authored set of 80 Copper Mug models.
From root: python3 docs/art/mug.py (Python 3 + Pillow). Vanilla Java Block JSON,
editable in Blockbench. Preserves all existing IDs, blockstates and recipes.
"""
from pathlib import Path
import math,json,copy
import sys
sys.dont_write_bytecode=True
import mug_textures

base=Path('src/main/resources/assets/necrocraft/models')
materials=base.parent/'textures/blocks/mug'
registry=Path('docs/art/tavern_furniture_list.txt').read_text().splitlines()
display=json.loads((base/'block/tavern_chair.json').read_text())['display']
built={}

def box(t,x,y,z,w,h,d,angle=0,axis='z'):
    """Centre horizontally, stand on y; units are 1/16 of a block."""
    assert min(w,h,d)>0 and (materials/(t+'.png')).exists(),(t,w,h,d)
    f={'texture':'#'+t,'uv':[0,0,16,16]}
    e={'from':[x-w/2,y,z-d/2],'to':[x+w/2,y+h,z+d/2],
       'faces':{k:f for k in ('north','south','east','west','up','down')}}
    if angle:e['rotation']={'angle':angle,'axis':axis,'origin':[x,y+h*.5,z]}
    if t in ('core','fire'):e['shade']=False
    parts.append(e)
def stack(x,y,z,*layers):
    for t,w,h,*extra in layers:
        box(t,x,y,z,w,h,extra[0] if extra else w)
        y+=h
def write(name,directory='block'):
    # Separate overlapping parallel faces, even on small bevels.
    for i,b in enumerate(parts):
        if 'rotation' in b:continue
        for a in parts[:i]:
            if 'rotation' in a:continue
            for ax in range(3):
                if not all(min(a['to'][k],b['to'][k])-max(a['from'][k],b['from'][k])>.001 for k in range(3) if k!=ax):continue
                for side,offset in [('from',.025),('to',-.025)]:
                    if abs(a[side][ax]-b[side][ax])<.001 and b['to'][ax]-b['from'][ax]>.1:b[side][ax]+=offset
    textures={}
    for e in parts:
        key=e['faces']['north']['texture'][1:]
        textures[key]='necrocraft:blocks/mug/'+key
        for k in ('from','to'):e[k]=[round(v,4) for v in e[k]]
        if 'rotation' in e:e['rotation']['origin']=[round(v,4) for v in e['rotation']['origin']]
        assert min(e['from'])>=-16 and max(e['to'])<=32
    textures['particle']=next(iter(textures.values()))
    model={'textures':textures,'elements':parts,'display':display}
    path=base/directory/('tavern_'+name+'.json')
    assert path.exists(),path
    path.write_text(json.dumps(model,separators=(',',':')))
    built[name]=len(parts)
    parts.clear()

parts=[]
A=(-1,1)
def feet(h,s=5,t='walnut',z=5,w=1.6):
    for i in A:
        for j in A:
            stack(8+i*s,0,8+j*z,('iron',w+.45,.7),(t,w,h-1.6),('copper',w+.3,.4),(t,w+.55,.5))
def basepost(h,w=10):
    stack(8,0,8,('iron',w,1),('walnut',w*.73,.7),('brass',w*.45,.45),('cherry',w*.32,h-4.1),('copper',w*.45,.45),('walnut',w*.58,.6),('oak',w*.82,.9))
def bottle(x,y,z,t='jade',s=1):
    stack(x,y,z,(t,2*s,2.4*s),(t,1.58*s,.55*s),(t,.92*s,1.12*s),('brass',1.2*s,.27*s),('maple',.84*s,.42*s))
    box('parchment',x,y+.56*s,z-s,1.48*s,1.22*s,.1)
def flame(x,y,z,on,s=1):
    box('coal',x,y,z,.27*s,.57*s,.27*s)
    if on:
        box('fire',x,y+.26*s,z,1.12*s,1.2*s,1.12*s)
        box('core',x+.12*s,y+1.36*s,z,.6*s,.9*s,.6*s,22.5)
def taper(x,y,z,h,on=True):
    stack(x,y,z,('copper',2.45,.38),('brass',2.8,.22),('wax',1.45,h))
    box('wax',x+.43,y+h-.65,z-.68,.41,1.16,.45)
    flame(x,y+h+.6,z,on)
def book(x,y,z,w=4):
    box('leather',x,y,z,w+.45,.4,w*.78)
    for i in A:box('script',x+i*w*.25,y+.38,z,w*.51,.56,w*.7,i*22.5)
def tread(y,w=16,d=14,n=4):
    for k in range(n):
        box(['oak','cherry','oak','walnut'][k%4],8,y,8-d/2+(k+.5)*d/n,w,1.38,d/n-.045)
def linked(name):
    top=parts[:];write(name+'_top')
    return top
def close(name,top):
    left=parts[:];write(name+'_legs_l')
    right=copy.deepcopy(left)
    for e in right:
        e['from'][0],e['to'][0]=16-e['to'][0],16-e['from'][0]
        if 'rotation' in e:
            r=e['rotation'];r['origin'][0]=16-r['origin'][0];r['angle']*=-1
    parts.extend(right);write(name+'_legs_r')
    parts.extend(top+left+right);write(name+'_item')
def panel(t,x,y,z,w,h):
    box('walnut',x,y,z,w,h,1.15)
    box(t,x,y+.55,z-.6,w-1.1,h-1.1,.19)
    for s in A:
        box('copper',x+s*(w/2-.4),y,z-.6,.45,h,.4)
        for k in (.52,h-.52):box('brass',x+s*(w/2-.4),y+k-.21,z-.85,.41,.42,.25)
def wood_back(h,t):
    for i in A:
        x=8+i*5
        stack(x,8,12.5,('walnut',1.72,h-9),('copper',2,.52),('brass',1.15,.9))
    panel(t,8,10,12.5,9,h-10)
    box('oak',8,h-.6,12.5,10,.81,2)
def side_arms(y):
    for i in A:
        x=8+i*6.28
        stack(x,y,3.8,('cherry',1.55,3.25),('brass',1.9,.58))
        box('walnut',x,y+3.72,8,2,1.09,11.3)
        box('copper',x,y+3.68,3.3,2.2,1.23,1.4)

# Seats and long modular pieces.
feet(8.5,4.35,z=4)
tread(8.5,11,11,3);wood_back(17,'crest')
for i in A:box('oak',8+i*4.4,3.5,8,1,.87,8)
write('chair')
for i in A:
    box('oak',8+i*2.7,.32,8,1.7,8.25,5.75,i*22.5)
    box('iron',8+i*4,0,8,2.17,.92,6.12)
box('walnut',8,3,8,9,1.15,1.4)
stack(8,8,8,('walnut',8,.65),('maple',9,1.3),('leather',8.2,.55))
write('stool')
for name in ['bench','settle','table','bar_counter']:
    y={'bench':7.6,'settle':6.8,'table':13.9,'bar_counter':13.12}[name]
    tread(y,16,10 if y<10 else 14.8)
    for i in A:box('walnut',8,y-1.43,8+i*(3.25 if y<10 else 5.3),16,1.52,1.22)
    if name=='settle':
        box('claret',8,8,7.5,15.92,1,8.4)
        panel('brocade',8,8.1,12.4,16,7.25)
        box('cherry',8,15.22,12.4,16,.75,2)
    if name=='bar_counter':
        box('walnut',8,0,8,16,13.2,11.8)
        for i in range(5):box('oak' if i%2 else 'cherry',1.6+i*3.2,.75,2,3.08,11.6,.64)
        panel('goblet',8,3.4,1.5,7.6,8.2)
        box('brass',8,2,.75,16,.61,.67);box('iron',8,.22,1.8,16,.94,1.2)
    if name=='table':
        box('kilim',8,15.27,8,15.96,.21,6)
        for i in A:box('copper',8,13.95,8+i*7.35,16,.62,.34)
    top=linked(name)
    h=y-.13
    for i in A:
        z=8+i*(3.45 if y<10 else 5.18)
        stack(1.46,0,z,('iron',2.52,.78),('cherry',2,h-1.59),('copper',2.4,.81))
    box('oak',1.45,2,8,1.54,1.23,8 if y<10 else 11)
    if name=='settle':box('oak',1,8.15,12.2,2,7.9,2.39)
    close(name,top)
feet(5,5.25,z=4.5)
stack(8,5,8,('walnut',13,2.5,11),('copper',13.2,.46,11.3),('claret',11.5,2.97,10))
side_arms(9);wood_back(17.4,'kilim');write('armchair')
basepost(11.9,8)
for i in A:box('brass',8,4,8+i*3.3,8,.55,.72);box('iron',8+i*3.6,4.1,8,.81,.62,6.8)
stack(8,11.9,8,('cherry',9,.85),('brass',9.2,.4),('brocade',8.56,1.34));write('bar_stool')
stack(8,0,8,('basalt',14.6,1.61,13),('ash',13.4,1.3,12),('walnut',11.5,3.2,10.4),('brass',12,.6,11),('kilim',11,1.8,10.6))
side_arms(6.6);wood_back(18.5,'goblet')
for i in range(5):box('brass',4+i*2,18.3,12.5,1.15,3-abs(2-i),1.25,45)
write('throne')
basepost(13.45,11)
for i in A:
    box('walnut',8,13.4,8+i*5.8,8.6,1.51,2.64)
    box('walnut',8+i*5.8,13.4,8,2.64,1.51,8.6)
    for j in A:box('oak',8+i*4.2,13.34,8+j*4.2,3.94,1.65,3.94,45,'y')
stack(8,13.4,8,('oak',10,1.58),('crest',8.3,.24));write('round_table')
feet(12,4,z=3.63);tread(12.45,12,11,3);box('cherry',8,8,8,10,4.7,8)
panel('leather',8,8,4,9,4);box('brass',8,9.3,3,1.53,1.2,.65);write('side_table')
feet(11.8,6,z=4.8)
box('walnut',8,8.9,8,14,3.2,9.3);tread(11.8,15.68,12)
for i in A:panel('oak',8+i*3.6,9,3.1,6.87,2.89);box('brass',8+i*3.6,9.97,2.04,1.23,.84,.64)
book(6.2,13.2,7.5,7);stack(13,13.17,10,('jade',2.32,1.8),('brass',1.6,.48));box('linen',12.23,14.58,10,.74,3.55,.47,22.5);write('desk')
def wheel(x,y,z,r,axis='z',t='oak'):
    for i in range(8):
        a=math.pi*i/4;c=math.cos(a);s=math.sin(a)
        u=r*c;v=r*s
        angle=45 if i%4==1 else -45 if i%4==3 else 0
        w,h=(r*.24,r*.86) if i%4!=2 else (r*.86,r*.24)
        if axis=='z':box(t,x+u,y+v-h/2,z,w,h,.86,angle)
        else:box(t,x,y+v-h/2,z+u,.86,h,w,-angle,'x')
    for s in A:
        if axis=='z':box('copper',x,y-r,z,.63,r*2,.55,s*45)
        else:box('copper',x,y-r,z,.55,r*2,.63,s*45,'x')
    box('brass',x,y-.62,z,1.34,1.24,1.34)
for i in A:
    for j in A:
        x=8+i*6.6;z=8+j*4.1
        wheel(x,2.25,z,1.97,'x','iron')
        box('oak',x,3,z,1.24,10.4,1.24)
for h in [3.7,11.6]:
    tread(h,13.4,10.1,3)
    for i in A:box('brass',8,h+1.18,8+i*5.08,14,.86,.61)
bottle(11,5.08,7);bottle(5,5.08,8,'wine')
box('copper',8,13,12.44,14,.78,1.72);write('serving_cart')

# Wine cellar. Stepped casks, hand-cut staves and brewing hardware.
def tub(w,d,y,h,t='oak',liquid='dark',z=8,edge='iron'):
    for j in A:
        box(t,8,y,z+j*(d/2-.54),w-1.6,h,1.08)
        box(t,8+j*(w/2-.53),y,z,1.06,h,d-1.6)
        for k in (h*.19,h*.77):
            box(edge,8,y+k,z+j*d/2,w,.68,.39)
            box(edge,8+j*w/2,y+k,z,.39,.68,d)
        for i in A:box('brass',8+i*(w/2-1.45),y+h*.77+.09,z+j*(d/2+.24),.4,.51,.22)
    box(liquid,8,y,z,w-1.97,h*.83,d-1.97)
def keg(x,y,z,w,d):
    # Octagonal cask with faceted shoulders; hoops follow the same contour.
    def drum(t,r,cz,th):
        box(t,x,y+(w-r)/2,cz,r*.711,r,th)
        box(t,x,y+(w-r*.711)/2,cz,r,r*.711,th-.03)
        box(t,x,y+(w-r*.858)/2,cz,r*.858,r*.858,th-.06,45)
    drum('oak',w*.82,z,d)
    for i in A:
        drum('iron',w*.87,z+i*d*.36,d*.13)
        box('brass',x,y+w*.41,z+i*d*.36,w*.89,w*.09,d*.067)
    box('growth',x,y+w*.21,z-d/2,w*.58,w*.58,.15)
    box('copper',x,y+w*.36,z-d/2-.23,w*.23,w*.23,.66)
    box('brass',x,y+w*.23,z-d/2-.48,w*.15,w*.21,.38)
for i in A:box('walnut',8+i*3,0,8,2,4.2,10.8)
box('oak',8,1,8,9,.94,2)
keg(8,3.45,8.5,10,9.8);write('keg')
for i in A:box('walnut',8,.07,8+i*4.74,15.2,1.35,1.4);keg(8+i*3.58,1.05,8.6,6.83,11.4)
keg(8,6.86,8.6,6.75,11.4);write('keg_stack')
tub(10,10,.12,11,liquid='wine');box('maple',10.7,7.5,6.5,.87,6.05,1,-22.5);write('barrel_open')
for i in range(5):box('cherry' if i%2 else 'oak',8,.45+i*3,8,13.43,2.88,13.43)
for i in A:
    for j in A:box('walnut',8+6.54*i,0,8+6.54*j,1.55,15.84,1.55)
    box('maple',8,0,8+i*6.92,1.8,16,.91,45*i)
for y in (.22,14.4):box('iron',8,y,8,14.68,1.21,14.68)
box('script',10,7,1.01,4,4,.34);write('crate')
def frame(w,d,z,s):
    for i in A:box('walnut',8+i*(w/2-.56),0,z,1.12,15.8,d)
    for y in s:box('oak',8,y,z,w,1,d+.21)
    box('mahogany',8,.24,z+d/2-.5,w-1,15,.98)
    box('brass',8,14.59,z-d/2,w,.37,.31)
frame(15.85,9.9,8,[0,5,10,15])
for row in range(3):
    for c in range(4):
        x=3.12+c*3.24;y=1.3+row*5;t=['jade','wine','honey'][(row+c)%3]
        box(t,x,y,8.25,2.48,2.48,6.8,45)
        box(t,x,y+.51,4.25,1.36,1.36,1.67)
        box('maple',x,y+.72,3.3,1,.97,.45)
write('wine_rack')
for on,sfx in [(False,'_off'),(True,'_on')]:
    for k in ('cupboard','wardrobe'):
        clothes=k=='wardrobe'
        frame(15.9,10.93,8.46,[.21,3.43,15] if clothes else [.2,7.7,15])
        if on:
            if clothes:
                box('brass',8,13.45,7,13.8,.52,.7)
                for i,t in enumerate(('claret','blue','teal','linen')):
                    box(t,3.35+i*3.07,5+(i%2),7,2.45,8.8-(i%2),4)
                    box('leather',3.35+i*3.07,10,7,2.59,.66,4.3)
            else:
                for i,t in enumerate(('jade','honey','wine','teal')):
                    bottle(3.43+i*3,8.7,5.5,t)
                for k2 in range(5):box('linen',8,1.2+k2*.85,7.5,7.9,.65,6)
        for i in A:
            if on:
                box('walnut',8+7.13*i,1.36,-.4,1.16,13.28,7)
                box('brass',8+6.42*i,7.36,-2.62,.65,1.03,.82)
            else:
                panel('brocade' if clothes else 'oak',8+3.46*i,1.36,2.33,6.78,13.3)
                for y in (3,12):box('iron',8+5.73*i,y,1.45,2.38,.67,.4)
                box('brass',8+i,7.1,1.27,.79,1.54,.66)
        write(k+sfx)
    tub(14.1,9.72,.24,8,'walnut','coal')
    if on:
        box('claret',8,7.1,8,11.4,.44,7)
        for x,z in [(5,7),(9,9),(10.2,6)]:box('gold',x,7.58,z,2.03,.5,2.03,45,'y')
        panel('cherry',8,8,12.51,14.3,8.32)
        box('brass',8,15.13,11.5,2.63,1.14,.91)
    else:
        stack(8,8.2,8,('oak',14.25,2,10),('cherry',14.3,1.63,8),('oak',14,.95,6))
        for i in A:box('iron',8+4.9*i,8,8,1.24,4.94,10.3)
    box('brass',8,6,2.75,2.51,2.3,.73);box('coal',8,6.44,2.32,.62,1.22,.33)
    write('chest'+sfx)
for books in (False,True):
    frame(16,6.8,11.9,[0,7.52,15])
    for y in [1,8.52]:
        if books:
            for i,t in enumerate(('claret','leather','teal','plum','maple','jade','wine','blue')):
                x=2.19+i*1.65;h=4.34+((i+int(y))%3)*.84
                box(t,x,y,11.41,1.53,h,4.97)
                for v in (.54,h-1):box('brass',x,y+v,8.92,1.55,.29,.12)
        else:
            for i,t in enumerate(('jade','wine','honey','glass')):bottle(3.21+i*3.27,y,10.84,t,1.15 if y==1 else .83)
    write('bookshelf' if books else 'shelf')

# Lights. The large wheels have independent inventory miniatures; world rings
# and individual chain links live in client/TavernChandelier.java.
for on,sfx in [(False,'_off'),(True,'_on')]:
    for name in ['chandelier','iron_chandelier']:
        t='iron' if name=='iron_chandelier' else 'copper'
        stack(8,10.1,8,(t,2,1.4),('brass',3,.63),(t,2,2.13),('copper',5,.76),(t,7,.98))
        # Collar, toggle tab and rivets are baked into the original block.
        box('fire' if on else 'dark',8,10.36,6.74,1.02,.92,.66)
        for i in A:
            for j in A:box('brass',8+2.55*i,14.58,8+2.55*j,.61,.77,.61)
        write(name+sfx)
        if on:
            for i in A:
                box(t,8,3,8+i*6,7,1.42,1.18)
                box(t,8+i*6,3,8,1.18,1.42,7)
                box('iron',8+i*2.7,4,8,.64,9.2,.7,i*45)
                taper(8,4.4,8+i*6,2.17);taper(8+i*6,4.4,8,2.17)
                for j in A:box(t,8+i*4.59,3.14,8+j*4.59,4.24,1.36,1.16,-45*i*j,'y')
            stack(8,11,8,(t,1,3.44),('brass',3.13,.77))
            if t=='iron':
                for i in A:
                    box('brass',8,5.5,8+i*2.6,6,.89,.73)
                    box('brass',8+i*2.6,5.5,8,.73,.89,6)
            write(name,'item')
    for hanging in (True,False):
        y=2 if hanging else 7
        if hanging:
            stack(8,10.5,8,('iron',1.22,5),('copper',3.78,.5))
            box('brass',8,12,8,2.3,2.3,.78,45)
        else:basepost(7,7.7)
        stack(8,y,8,('iron',5.49,.74),('brass',5,.56),('fire' if on else 'glass',3.8,4.4),('copper',5.83,.69),('iron',4.72,.91),('copper',3.68,.86),('brass',2.24,.5))
        for i in A:
            for j in A:box('iron',8+i*1.95,y+1.23,8+j*1.95,.59,4.64,.59)
            box('brass',8,y+3.03,8+i*2.04,1.34,1.34,.33,45)
            box('copper',8,y+2,8+i*2.03,.43,3.28,.34)
        write(('hanging_lantern' if hanging else 'floor_lamp')+sfx)
    stack(8,0,8,('iron',6,.87),('copper',4.8,.66),('brass',1.45,6.8),('copper',2.31,.77))
    for i in A:
        box('brass',8+2.22*i,3.41,8,.67,5.73,.8,-45*i)
        taper(8+4.13*i,8,8,2.5,on)
    taper(8,8.9,8,3.7,on);write('candelabra'+sfx)
    stack(8,0,8,('iron',6.2,.86),('brass',4.92,1),('walnut',2.34,5.52),('brass',3,.76),('copper',2.12,2.63),('brass',5.82,.74))
    for x,z,h in [(6.4,8,2.3),(9.5,8,1.5),(8,9.24,3.2)]:taper(x,11.5,z,h,on)
    write('candle_stand'+sfx)
    stack(8,0,8,('copper',6.76,.49),('brass',7.23,.32))
    taper(7,1,7,2.52,on);taper(9.2,1,9,1.52,on);write('candle_plate'+sfx)
    panel('iron',8,5.11,14.52,4.1,8.4)
    box('brass',8,5.74,12,1.47,4.12,1.46,-45,'x')
    taper(8,8.72,10.58,3.51,on);write('sconce'+sfx)
    panel('leather',8,2.1,14.4,3.6,10.53)
    box('iron',8,6.2,12.1,3,.84,4.44)
    box('oak',8,3.2,11,1.55,7.52,1.55,-22.5,'x')
    stack(8,9.9,9.76,('brass',2.6,.65),('iron',3.14,1.44),('copper',3.6,.62))
    flame(8,12.6,9.76,on,1.65);write('torch_bracket'+sfx)
    feet(6.6,4.32,z=4.32)
    stack(8,5.76,8,('basalt',9,1.2),('iron',11,1.6),('brass',12,.5),('iron',12.23,1.02),('coal',10,.57))
    for i in A:
        for j in A:
            box('copper',8+5.43*i,9,8+5.43*j,1,2.87,1)
            flame(8+2.31*i,10.54,8+2.43*j,on,1.36)
    flame(8,10.5,8,on,2.32);write('brazier'+sfx)

# Iconography, music and tableware
for sword in (False,True):
    box('walnut',8,14,9,1.71,1.42,14)
    box('brass',8,13.8,2.1,2.24,1.88,1.17)
    for z in [4.1,11.76]:box('iron',8,11.55,z,.76,2.82,.72)
    box('cherry',8,3.54,8,1.6,8.56,11.63)
    for i in A:
        box('crest' if sword else 'goblet',8+i*.86,3.95,8,.23,7.88,10.47)
        if sword:
            box('silver',8+i*1.05,6,8,.2,5,.87,-45,'x')
            box('brass',8+i*1.06,5.63,9.78,.23,2.56,.63,45,'x')
    for z in [2.67,13.33]:box('iron',8,3.45,z,2.14,8.94,.83)
    write('sign_sword' if sword else 'sign_mug')
for i in A:
    for j in A:box('oak',8+5.25*i,.07,8+2.55*j,1.51,13.75,1.33,-22.5*j,'x')
panel('slate',8,3.29,6,12.42,11.58);box('maple',8,2.63,5.42,13.32,.83,2.25)
box('linen',6.2,3.45,4.87,2.42,.34,.37);write('menu_board')
panel('oak',8,4.6,14.18,7.63,8.3)
stack(8,3.7,11.24,('bone',2.45,3.24,2.51),('linen',4.42,3.12,3.58))
for i in A:
    box('coal',8+1.23*i,7.23,9.45,1.17,1.22,.31,45)
    box('bone',8+3.68*i,7.92,12,1.25,6.65,1.36,-45*i)
    for x,h in [(3.2,2.6),(5.83,3.98)]:box('parchment',8+i*x,7.3+x,12,.83,h,.86,-22.5*i)
write('antlers')
panel('leather',8,.37,14.17,6.64,10.41)
box('copper',8,.98,13.23,.37,5.11,.48);box('brass',8,1.6,13,1.52,1.52,.62,45)
panel('dial',8,5.1,13.45,8.5,8.5);box('walnut',8,13.33,13.46,9.28,.8,2.45)
write('wall_clock')
for on,sfx in [(False,'_off'),(True,'_on')]:
    stack(8,0,8,('iron',4.26,.56),('oak',3.97,3.22),('brass',4.34,.49),('linen' if on else 'dark',3.56,.21))
    for y in [1,3.3]:box('copper',10.7,y,8,2,.56,.64)
    box('brass',11.52,1.14,8,.66,2.38,.71)
    if on:
        for i in A:box('linen',8+i,4.26,8,.9,.61,1.28)
        box('wax',7.4,3.22,5.97,.59,1.34,.54)
    write('mug'+sfx)
    stack(8,0,8,('clay',8.49,.47),('linen',10.53,.39),('teal',10.06,.22),('linen',8.64,.18))
    if on:
        box('meat',8,1.24,8,5.83,1.05,3.33,22.5,'y')
        box('bone',10.72,1.59,6.9,2.56,.63,.77,22.5,'y')
        for x,z in [(6,5),(5,7),(9,10.65)]:box('moss',x,1.25,z,1.53,.88,1.76,45,'y')
    write('plate'+sfx)
stack(8,0,5.62,('walnut',6.62,1.3,6.6),('maple',7.55,.71,6.84),('dark',2.4,.15,2.29))
box('leather',8,1,11.12,2.17,1.26,9.13)
for i in [-1,0,1]:box('brass',8+i*.58,2.28,9.27,.17,.22,12.55)
for i in A:
    for j in (13.47,14.86):box('bone',8+i*1.29,1.55,j,.86,.54,.64)
write('lute')
stack(8,0,8,('walnut',14.82,.56),('teal',13.77,.22))
for i in A:
    box('brass',8,.55,8+6.84*i,14.54,.41,.69);box('maple',8+6.84*i,.56,8,.81,.62,13.41)
for i,(x,z) in enumerate([(6,6),(10,8),(5,11)]):
    box('bone',x,.77,z,1.88,1.88,1.88)
    for j in range(i+1):box('coal',x-.49+j*.48,2.65,z-.48+j*.48,.34,.09,.34)
write('dice_board')

# Sleeping quarters
feet(3.43,5.77,z=5.59)
stack(8,3.43,8,('walnut',14,1.7,13.77),('linen',13.4,1.88),('kilim',13.1,.64,9))
box('claret',8,5.24,5.9,13.52,2.42,9.51);box('brocade',8,7.63,5.7,13.4,.19,7.95)
box('linen',8,7,12.2,10,1.72,3.78)
panel('oak',8,4.67,14.62,14,7.3)
for i in A:stack(8+i*6,0,14.54,('cherry',1.45,11.87),('brass',1.64,.88))
write('bed')
for i in range(7):box('hay' if i%2 else 'sack',2+i*2,0,8,1.99,2.53+i%3*.41,13.12)
box('moss',8,3.25,6.9,10.98,.71,9.86);box('parchment',8,3.4,12.3,10.72,1.55,3.59)
for i in A:box('leather',8+i*5,0,8,.72,3.53,13.66)
write('hay_bed')
for i in A:
    box('walnut',8,.19,8+3.4*i,9,1.14,1.25)
    for j in A:box('oak',8+j*5.25,.78,8+3.4*i,3.11,1.18,1.27,j*22.5)
box('linen',8,1.35,8,10.75,2.68,6.83)
for i in A:
    box('cherry',8,6.12,8+3.49*i,12.61,.91,1.08)
    box('oak',8+i*5.7,1.43,8,1.13,6.67,7.99)
    for j in range(5):box('maple',3.67+j*2.18,1.41,8+3.49*i,.69,4.8,.72)
box('brocade',6.73,3.82,8,7.4,.62,5.82);write('cradle')

# Hearth, pantry and provisions
def embers(w,z=8):
    stack(8,0,z,('basalt',w,1.06,5),('coal',w-.93,.65,4.3))
    for i in range(5):flame(8+(i-2)*w*.16,1.67,z+(-1)**i*.58,True,.91+(i%3)*.42)
embers(10)
for i in A:
    box('iron',8+i*4,.09,8,1.14,13.06,1.14,-i*22.5,'x')
    box('brass',8+i*3.94,8,8,2.36,1.22,1.26)
box('iron',8,11.91,10.31,9.65,1.14,1.07)
stack(8,4.74,8,('iron',6,.79),('dark',8,3.46),('copper',8.45,.63),('honey',7,.29))
for i in A:box('iron',8+i*3.7,8.55,9.13,.45,4.07,.6,22.5,'x')
write('cooking_pot')
embers(14)
for i in A:stack(8+i*6.23,0,8,('iron',2,.87,4),('walnut',1.15,10.1),('brass',1.54,.74))
box('iron',8,9.4,8,15.77,.73,.77);box('walnut',15.48,7.4,8,.76,2.78,.82)
for i in range(5):box('meat' if i%2 else 'clay',4.56+i*1.73,7.3+abs(2-i)*.37,8,1.71,4.8-abs(2-i)*.74,4.64-abs(i-2)*.73)
write('spit_roast')
def firebox(name,stone,w,d):
    box('basalt',8,0,8.6,w,2,d)
    box('coal',8,2,8+d*.37,w-2,10,1.9)
    for i in A:
        for j in range(4):box(stone if j%2 else 'ash',8+i*(w/2-1.6),2+j*2.26,8.62,3.18,2.23,d-.45)
        box(stone,8+i*(w/2-3),9.38,8.48,3.28,3.73,d-.91,45*i)
    stack(8,11.44,8.6,(stone,w-1.6,2.47,d-.4),('copper',w,.45,d),('basalt',w,1.28,d+.42))
    for i in range(3):
        box('bark',8,2+i*.4,6.4+i*1.44,w-6,1.51,1.22)
        flame(8+(i-1)*2.12,3.31,7.34,True,2.51 if i==1 else 1.77)
    if name=='bread_oven':
        for i in A:box('maple',8+i*1.9,2.03,3.71,3.38,1.76,2.76)
    elif name=='forge':
        for i in range(5):box('iron',4.63+i*1.69,2.06,3.27,.51,5.23,.55)
        box('brass',8,6.76,3.28,10,.63,.65)
    else:
        for i in A:box('iron',8+i*4,2,2.07,.79,4.35,.86)
        box('iron',8,4.17,2,9,.71,.72)
    write(name)
firebox('bread_oven','clay',14,11.9)
firebox('forge','iron',15.7,11.7)
firebox('hearth','stone',16,14.1)
feet(7.43,3.51,z=3.51)
stack(8,7.4,8,('bark',10,1.16),('iron',10.41,.84),('oak',10,1.71),('growth',10,.43))
box('silver',7,11.54,8,4.56,2.43,.44,-22.5);box('leather',10.64,11.67,8,3.52,.99,.73,-22.5)
write('butcher_block')
for i in A:stack(8+i*6,0,8,('iron',1.82,.81,4.1),('walnut',1.45,14.5))
box('oak',8,14,8,14,1.64,1.44)
for i in range(4):
    x=3.62+i*2.89
    box('iron',x,10.88,8,.42,3.63,.43)
    box('bone',x,9.52,8,1.21,2.43,1.28)
    box('meat' if i%2 else 'wine',x,3.18+i%2,8,2.18,6.85-i%2,2.42)
    box('sack',x,8.87,8,2.34,.56,2.54)
write('meat_rack')
box('sack',8,9.4,8,.69,6.6,.67)
for i in range(5):
    x=8+(i-2)*1.12
    box('moss',x,5+i%2,8+(i%2),1.1,6,1.12,(i-2)*22.5)
    box('plum' if i%2 else 'silk',8+(i-2)*1.9,3.35+i%2,8+i%2,1.54,2.58,1.57)
box('brass',8,10,8,3.65,.71,3.51);write('herb_bundle')
tub(10,9,.15,6.33,'reed','sack',edge='leather')
for i in A:
    box('leather',8+i*4.44,5.91,8,.81,4.41,1.15)
    box('maple',8+i*3.39,9.33,8,.82,3.01,1.13,45*i)
box('leather',8,11.28,8,5.32,.81,1.14)
for x,z,t in [(5,6,'apple'),(8,6,'apple'),(11,7,'moss'),(6,9,'moss'),(9,10,'apple')]:
    box(t,x,5.38,z,2.63,2.57,2.58);box('bark',x,7.89,z,.43,.83,.44,22.5)
write('apple_basket')

# Workshops
stack(8,0,8,('bark',8.64,2),('copper',8.89,.71),('iron',9,1.42,6.1),('dark',4.89,3.54,5.22),('iron',8.62,1.14,6),('silver',10,1.52,6.32))
for i in range(3):box('iron',2.45-i,8.29+i*.47,8,1.04,1.51-i*.4,4.52-i)
box('iron',14.11,9.33,8,2.44,1.52,5.89);box('dark',11.61,10.31,7.23,1.53,.1,1.64);write('anvil')
for i in A:box('walnut',8,.2,8+3.46*i,14,1.71,2.36);box('oak',8,1.88,8+i*3.47,2,4.55,2)
box('stone',8,2.3,8,7.81,7.8,5.1)
box('ash',8,2.32,8,7.72,7.72,5.04,45)
box('iron',8,5.75,8,1.14,1.12,10.33)
box('brass',9.17,4.36,2.72,.66,2.57,.79,-45);box('maple',10,4.23,2,1.18,.73,1.78);write('grindstone')
box('walnut',8,0,8,12,.98,7)
for i in A:box('oak',5.61,.96,8+i*1.39,1,5.44,1.17)
wheel(5.61,6.21,8,4.78)
stack(12.53,1,8,('oak',1.22,4.22),('brass',2.32,.42),('linen',2.04,3.37),('copper',2.32,.53),('oak',.74,1.26))
box('parchment',9.72,9.11,8,6.15,.22,.33,-22.5);write('spinning_wheel')
for i in A:box('walnut',8+i*6,.06,3.63,1.56,15.87,2.15)
for y in (1,10,14.4):box('oak',8,y,3.57,13.43,1.14,2.36)
for i in range(10):box('linen' if i%2 else 'hay',3.42+i,4,3.1,.31,10.52,.38)
box('brocade',8,.44,2.38,10.44,8.08,.72);box('maple',8,8.42,2.13,12.12,.73,.77);write('loom')
feet(8.63,5.42,z=3.82);tread(8.56,14.53,10.9,3)
for i,t in enumerate(('wine','jade','glass')):bottle(3.41+i*2.88,9.95,10.6,t,1.02)
box('chart',8,10,6.18,7.87,.14,4.75)
stack(12.36,10,6.15,('iron',3.42,.58),('teal',2.74,2.4),('glass',1.57,1.54),('brass',1.83,.58));write('alchemy_table')
stack(8,0,8,('stone',4.75,.65),('basalt',3.94,1.19),('ash',5.44,1.45),('stone',6.24,1.13),('moss',4.67,.17))
box('bone',9.43,4,8,1.55,5.64,1.64,-22.5);write('mortar')
stack(8,0,8,('walnut',6.35,.86,5),('copper',4.34,.66),('brass',.77,8.43))
box('brass',8,8.66,8,12.2,.56,.63);box('gold',8,8.43,8,1.55,1.56,1.05,45)
for i in A:
    x=8+i*5.13
    for j in A:box('copper',x+j*.92,4.29,8,.35,4.64,.42,j*22.5)
    stack(x,3.35,8,('copper',3.85,.56),('brass',4.83,.38))
write('scales')

# Library, notice board and guild.
panel('oak',8,.52,14.16,15,14.97)
for x,y,t in [(4.61,7.3,'script'),(10.55,6.5,'chart'),(7.5,2.1,'script')]:
    z=13-y*.017
    box(t,x,y,z,4.81,5.76,.17)
    box('apple',x,y+5.34,z-.23,.62,.56,.33)
write('quest_board')
feet(12.21,6,z=5.8,w=1.89);tread(12.17,16,15)
box('chart',8,13.59,8,12.43,.26,11.52)
for i in A:box('parchment',8+i*6.37,13.66,8,1.23,1.27,12.9)
box('dial',11.73,13.88,4.16,2.44,.58,2.43);write('map_table')
stack(8,0,8,('walnut',7.23,.81),('brass',5,.73),('walnut',2.25,2.57),('copper',4.47,.74))
for y,w,h in [(4.8,5,.9),(5.7,7,1),(6.7,8,3.65),(10.35,7,.98),(11.33,5,1.21)]:box('world',8,y,8,w,h,w)
box('brass',8,8.46,8,8.21,.38,8.21)
for i in A:box('copper',8+i*4.43,4.43,8,.66,7.46,.86);box('brass',8+3.42*i,10.62,8,.66,3.66,.86,45*i)
write('globe')
basepost(9.4,8.3);box('walnut',8,9.44,8,11.72,1.14,9.62,-22.5,'x')
box('brass',8,9.45,8,11.82,.38,9.77,-22.5,'x')
box('script',8,10.52,7.76,8.7,.64,7.49,-22.5,'x')
box('oak',8,8.89,3.36,11.5,.9,1);write('lectern')
feet(10.41,5.21,z=5.21);stack(8,10.38,8,('walnut',13,1.16),('brass',14,.54),('checker',12,.24))
for i in A:
    for j in (0,2,3,5,7):
        x=2.75+1.5*j;z=8+i*(5.25 if j in (0,3,7) else 2.25)
        t='bone' if i==1 else 'dark'
        stack(x,12.37,z,(t,1.31,.37),(t,.75,.66+(j==3)*.65),(t,1.08,.57))
write('chess_table')
stack(8,0,8,('walnut',11,1.26,7),('iron',6,.87,5),('oak',1.82,10.87),('sack',4.19,3.51))
box('oak',8,10,8,14,1.41,1.72)
box('reed',8,6.4,8,6.87,6.35,4.75)
box('crest',8,7.16,5.41,5,5,.61)
for i in A:
    box('leather',8+i*5.79,9.55,8,1.83,2.41,2.39)
    box('coal',8+i*.94,14.97,5.87,.63,.53,.2)
write('training_dummy')
for i in A:box('walnut',8+i*6.61,0,13.72,1.37,14.26,1.65)
for y in (2,9):
    box('oak',8,y,13.62,14.86,1.41,1.84)
    box('iron',8,y,11.52,14.18,.69,.62)
for i in range(4):
    x=3.62+i*2.9
    stack(x,.52,12.61,('silver',1.16,8.63,.65),('brass',2.65,.78,.74),('leather',.85,3.45),('copper',1.15,.75))
write('weapon_rack')
basepost(8,9)
stack(8,7.9,8,('iron',7.4,5.1,4.33),('dark',3.89,.53),('silver',4.47,2.9))
box('crest',8,8.21,5.72,4.5,4.5,.52)
box('coal',8,14.24,5.71,3.77,.84,.42)
for i in A:box('silver',8+i*4.53,10.57,8,3.7,2.89,5,22.5*-i)
write('armor_stand')
for i in A:panel('teal' if i==1 else 'claret',8+i*3.56,5.6,13.64,6.51,7.03)
for i in A:
    box('oak',8+i*3.56,3.74,13.55,4.44,4.44,1.16,45)
    box('brass',8+i*3.56,7.19,12.44,2.53,2.53,.69,45)
    box('iron',8+i*3.56,7.81,11.99,1.34,1.34,.53)
write('shield_wall')
stack(4.5,0,8,('iron',5,1.45),('brass',3,.63),('walnut',1.24,13.44),('gold',1.68,.78))
box('oak',9,14.48,8,11,1,1)
box('goblet',9.64,5.13,8,8.19,9.54,.66)
for i in range(4):box('claret',6.6+i*2,4.4-abs(i%2),8,1.81,2.13,.53)
write('banner_pole')
box('brass',8,14.33,14.5,15.81,1.15,1.28)
box('goblet',8,2.35,13.95,12.89,12.52,.66)
for i in range(7):
    box('gold',2.56+i*1.81,1.07,13.93,.44,1.53,.46)
    if i%2==0:box('cherry',2.56+i*1.81,13.79,14.27,1.04,2.2,1.58)
write('tapestry')
panel('mirror',8,1,14.13,9.64,13)
for y in (.63,13.76):
    box('copper',8,y,14,11,1.02,2.24)
    box('brass',8,y-.31,12.67,1.65,1.65,.61,45)
write('wall_mirror')
for i in A:
    x=8+3.86*i
    for j in range(4):box('oak' if j%2 else 'cherry',x-2.67+j*1.78,1,14.12,1.68,13.75,1.31)
    for y in (2,12.12):box('iron',x,y,13.13,7.07,.75,.74)
    box('walnut',x,2.31,13.21,1.13,10,.89,22.5*i)
    box('brass',8+i*1.45,7,12.55,.69,1.84,.85)
write('shutters')

# Utility
feet(8.11,4.1,z=3.91);tread(8.04,11.57,11.5,3)
stack(8,9.43,8,('copper',6.11,.63),('clay',8,1.52),('linen',9.62,1.13),('water',8.63,.22))
box('brass',8,10,12.62,1.3,5,1.11);box('copper',8,14.3,11.36,1.32,.81,3.65);write('wash_basin')
for i in A:box('walnut',8+i*5,.01,8,2.3,2,11.47)
tub(15.62,11.75,1.93,8.15,'oak','water',edge='copper')
box('maple',2.39,10.12,8,3.14,.62,12.58);box('linen',2.63,10.69,5.15,2.41,.84,4.74)
write('bath_tub')
for i in range(3):
    for j in range(2):
        x=3.48+i*4.54;z=5.44+j*5.16
        box('hay',x,.04,z,4.44,13.82-.44*((i+j)%2),5)
        box('reed',x,13.35,z,4.31,.61,4.88)
for y in (2.1,10.73):box('leather',8,y,8,13.92,.93,10.41)
write('hay_bale')
for x,z,h,t in [(4.51,6,6,'sack'),(11.57,7,5.34,'parchment'),(7.76,11.81,7.53,'reed')]:
    stack(x,0,z,(t,6,h*.79),(t,4.64,h*.21),('leather',2.34,.62),(t,3.62,1.05))
    box('claret',x,h*.4,z-3.07,1.63,1.63,.36,45)
write('sack_pile')
for row in range(4):
    for col in range(4-row):
        x=8+(col-(3-row)/2)*3.58;y=row*3.26
        box('bark' if col%2 else 'walnut',x,y,8,3.49,3.24,11.44)
        for i in A:box('growth',x,y+.21,8+5.76*i,2.94,2.82,.11)
for i in A:box('iron',8,0,8+3.62*i,14.45,.84,.83)
write('firewood_stack')
stack(8,0,8,('plum',15.18,.35,12.63),('kilim',14.97,.23,12.49))
for i in A:
    for j in range(13):box('parchment' if j%2 else 'brass',1.39+j*1.11,.08,8+6.85*i,.67,.26,1.43)
write('rug')

targets={p.stem[7:] for p in (base/'block').glob('tavern_*.json')}
assert targets == set(built)-{'chandelier','iron_chandelier'},targets.symmetric_difference(built)
assert len(registry)==80
print(len(registry),'pieces,',len(targets),'block parts,',sum(built.values()),'cuboids')
