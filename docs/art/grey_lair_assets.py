"""Generate baked decorative fixtures for the standard (grey) lair."""
from pathlib import Path
import json, math, random
from PIL import Image, ImageDraw
from model_faces import clean_faces

root=Path(__file__).resolve().parents[2]/'src/main/resources/assets/necrocraft'
faces=('north','south','east','west','up','down')

def save(path,data):
    (root/path).write_text(json.dumps(data,separators=(',',':'))+'\n')

def image(name,im):
    im.save(root/'textures/blocks'/f'{name}.png')

def cube(a,b,mat,sides=faces,uv=None):
    return {'from':a,'to':b,'faces':{f:{'texture':'#'+mat,**({'uv':uv[f]} if uv and f in uv else {})} for f in sides}}

def model(name,mats,parts):
    save(f'models/block/{name}.json',clean_faces({'parent':'block/block','ambientocclusion':False,
         'textures':{**{k:'necrocraft:blocks/'+v for k,v in mats.items()},'particle':'#'+next(iter(mats))},'elements':parts}))

def fixture(name,orient=False):
    variants=({f'facing={face}':{'model':'necrocraft:'+name,'y':i*90}
               for i,face in enumerate(('north','east','south','west'))} if orient else {'normal':{'model':'necrocraft:'+name}})
    save(f'blockstates/{name}.json',{'variants':variants})
    save(f'models/item/{name}.json',{'parent':'necrocraft:block/'+name})

def palette(name,base,noise):
    rng=random.Random(name); im=Image.new('RGB',(16,16)); d=ImageDraw.Draw(im)
    for y in range(16):
        for x in range(16):
            v=rng.randint(-noise,noise)+(5 if y<3 else -7 if y>=13 else 0)
            d.point((x,y),fill=tuple(max(0,min(255,c+v)) for c in base))
    image(name,im)

def husk_parts(scale):
    raw=[]
    def add(a,b,m): raw.append((a,b,m))
    # Two broken, hollowed carapace plates with a narrow empty split between them.
    add((3,0,9),(13,2,15),'inside'); add((4,2,10),(7.5,4,15),'shell')
    add((8.5,2,10),(12,4,15),'shell'); add((5,4,11),(7.5,5,14),'edge')
    add((8.9,4,11),(11,5,14.2),'edge'); add((4,0,5),(12,2.1,10),'shell')
    add((5,2,5.5),(7,3.2,9),'edge'); add((9,2,5.5),(11,3.2,9),'edge')
    add((5.5,0,4),(7,1.15,5.5),'inside'); add((9,0,3.7),(10.5,1.15,5.5),'inside')
    for i,z in enumerate((5.9,7.85,9.8,11.8)):
        for side in (-1,1):
            root,elbow,tip=(4.8,1.8,2.3) if side<0 else (11.2,14.2,13.7)
            extra=(1.15,.45,-.65,-1.45)[i]
            lo,hi=sorted((root,elbow))
            add((lo,1.1,z),(hi,2.25,z+1.05),'shell')
            add((elbow-.55,.55,z+min(0,extra)),(elbow+.55,2.15,z+max(0,extra)+.86),'edge')
            lo,hi=sorted((elbow,tip)); add((lo-.47,.0,z+extra+.25),(hi+.47,.75,z+extra+1.13),'inside')
    def scaled(p): return [round(8+(p[0]-8)*scale,3),round(p[1]*scale,3),round(8+(p[2]-8)*scale,3)]
    return [cube(scaled(a),scaled(b),m) for a,b,m in raw]

def thread(d,p,width=2):
    d.line([(x,y+1) for x,y in p],fill=(116,121,119,255),width=width+1,joint='curve')
    d.line(p,fill=(215,211,189,255),width=width,joint='curve')

def borrowed_fixtures():
    # The Green lair meshes stay the same; these copies have no puzzle logic and use a neutral palette.
    for source,name,material,tex in [('plague_cocoon','grey_cocoon','silk','grey_cocoon'),
                                     ('plague_dripstone','grey_dripstone','rock','grey_rock')]:
        data=json.loads((root/'models/block'/f'{source}.json').read_text())
        model(name,{material:tex},data['elements']); fixture(name)
    film=Image.new('RGB',(16,16)); d=ImageDraw.Draw(film); rng=random.Random(44)
    for y in range(16):
        for x in range(16):
            v=rng.randint(-8,8)+(21 if (y+x//7)%6<2 else 0)
            d.point((x,y),fill=(132+v,124+v,105+v))
    image('grey_cocoon',film)
    palette('grey_rock',(92,86,83),16)
    save('blockstates/grey_cage_lamp.json',{'variants':{'normal':{'model':'necrocraft:lair_cage_lamp'}}})
    save('models/item/grey_cage_lamp.json',{'parent':'necrocraft:block/lair_cage_lamp'})

def generate():
    borrowed_fixtures()
    for n,rgb,noise in [('grey_carapace',(100,101,103),13),('grey_carapace_rim',(143,137,123),10),
                         ('grey_carapace_inner',(57,54,52),8),('grey_silk',(183,178,154),7),
                         ('grey_seized_iron',(122,103,84),12),('grey_seized_wood',(105,72,48),10)]:
        palette(n,rgb,noise)
    for name,scale in [('grey_husk',1),('grey_large_husk',1.80)]:
        model(name,{'shell':'grey_carapace','inside':'grey_carapace_inner','edge':'grey_carapace_rim'},husk_parts(scale)); fixture(name,True)
    sail=Image.new('RGBA',(128,128)); d=ImageDraw.Draw(sail)
    edge=[(21,0),(31,25),(47,35),(71,39),(94,25),(107,0),(119,52),(110,84),(87,114),(53,123),(29,100),(12,63)]
    knot=(68,69)
    for i,p in enumerate(edge):
        thread(d,[p,((p[0]+knot[0])/2+2,(p[1]+knot[1])/2+3),knot],2 if i%3==0 else 1)
    for r in (.19,.34,.51,.68,.85,1):
        ring=[(int(knot[0]+(x-knot[0])*r),int(knot[1]+(y-knot[1])*r)) for x,y in edge]
        for a,b in zip(ring,ring[1:]+ring[:1]):
            thread(d,[a,((a[0]+b[0])/2,(a[1]+b[1])/2+2.6*r),b],2 if r==1 else 1)
    image('grey_web_sail',sail)
    uv={'north':[0,0,16,16],'south':[16,0,0,16]}
    sail_parts=[
        cube([-16,-16,11],[32,32,11],'silk',('north','south'),uv),
        # Helmet with open visor, and splintered shield with exposed boss.
        cube([-.5,3.1,7],[7,4.7,11.1],'iron'),cube([0,.6,7.2],[1.35,3.4,11.1],'iron'),
        cube([5.4,.6,7.2],[6.9,3.4,11.1],'iron'),cube([1.35,1.1,9.6],[5.4,3.3,11.1],'dark'),
        cube([13,-4,9.3],[19.9,5.1,11.1],'wood'),cube([13.9,-6.7,9.3],[17.7,-4,11.1],'wood'),
        cube([12.7,4.4,8.9],[20.3,5.35,11.15],'iron'),cube([15.3,-1,8.35],[17.8,1.8,9.45],'iron')]
    for part in sail_parts:
        for side in ('from','to'): part[side][2]-=3
    model('grey_web_sail',{'silk':'grey_web_sail','iron':'grey_seized_iron','wood':'grey_seized_wood','dark':'grey_carapace_inner'},sail_parts)
    fixture('grey_web_sail',True)
    crown=Image.new('RGBA',(192,192)); d=ImageDraw.Draw(crown); center=(96,96)
    ends=[(96,2),(135,12),(160,32),(180,56),(190,96),(180,136),(160,160),(136,180),
          (96,190),(56,180),(32,160),(12,136),(2,96),(12,56),(32,32),(56,12)]
    for i,p in enumerate(ends):
        thread(d,[p,((p[0]+96)/2+1,(p[1]+96)/2-2),center],3 if i%2==0 else 1)
    for j,r in enumerate((.11,.22,.35,.47,.59,.72,.84,.97)):
        ring=[(96+(x-96)*r,96+(y-96)*r) for x,y in ends]
        for a,b in zip(ring,ring[1:]+ring[:1]):
            mx,my=(a[0]+b[0])/2,(a[1]+b[1])/2
            thread(d,[a,(mx+(96-mx)*.095,my+(96-my)*.095),b],2 if j in (2,5,7) else 1)
    for x,z in [(96,96),(32,32),(32,160),(160,32),(160,160)]: d.ellipse((x-3,z-3,x+3,z+3),fill=(222,213,181,255))
    variants={}
    for i in range(9):
        name=f'grey_web_crown_{i}'; x,z=i%3*64,i//3*64
        image(name,crown.crop((x,z,x+64,z+64)))
        elements=[cube([-16,8,-16],[32,8,32],'web',('up','down'),{'up':[0,0,16,16],'down':[0,16,16,0]})]
        if i in (0,2,6,8): elements.append(cube([7.15,8,7.15],[8.85,16,8.85],'silk',tuple(f for f in faces if f!='down')))
        if i==4:
            elements.extend(cube(a,b,'silk') for a,b in [([5,6.6,5],[11,8.65,11]),([6.7,4.3,6.7],[9.3,6.6,9.3]),([7.4,1.7,7.4],[8.6,4.3,8.6])])
        model(name,{'web':name,'silk':'grey_silk'},elements); variants[f'tile={i}']={'model':'necrocraft:'+name}
    save('blockstates/grey_web_crown.json',{'variants':variants})
    save('models/item/grey_web_crown.json',{'parent':'necrocraft:block/grey_web_crown_4'})
    model('grey_web_tether',{'silk':'grey_silk'},[cube([7.15,0,7.15],[8.85,16,8.85],'silk'),
         cube([6.75,2,7.6],[8.1,3.3,9.2],'silk'),cube([7.9,10.6,6.8],[9.22,12.2,8.4],'silk')]); fixture('grey_web_tether')

if __name__=='__main__': generate()
