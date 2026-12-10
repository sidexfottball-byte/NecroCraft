"""Refinish the three old goblin models while retaining their block IDs and collision."""
from PIL import Image,ImageDraw
from pathlib import Path
import copy,json
out=Path(__file__).resolve().parent
src=out.parent/'base/src/main/resources/assets/necrocraft/models/block'
games=out/'game-assets/assets/necrocraft'
textures=games/'textures/blocks';textures.mkdir(parents=True,exist_ok=True)
modeldir=games/'models/block';modeldir.mkdir(parents=True,exist_ok=True)
def tile(name,base,color1,color2,marks):
 im=Image.new('RGB',(16,16),base);d=ImageDraw.Draw(im)
 d.line((0,0,15,0),fill=color1);d.line((0,15,15,15),fill=color2)
 for rec,color in marks:d.line(rec,fill=color,width=1)
 im.save(textures/('goblin_field_'+name+'.png'))
tile('oak','#795139','#ad7c55','#492e24',[
 ((1,1,1,9),'#5f3d2c'),((3,4,3,14),'#986849'),((5,2,5,7),'#965f3d'),
 ((7,0,7,5),'#654331'),((7,8,7,14),'#ae7e58'),((10,2,10,9),'#56372c'),
 ((13,5,13,14),'#a16d47'),((15,1,15,13),'#523629'),((10,8,11,11),'#56372c')])
tile('cut','#966b49','#a47a51','#4c3227',[
 ((1,1,14,1,14,14,1,14,1,1),'#61442f'),((4,4,11,4,11,11,4,11,4,4),'#744b35'),
 ((6,6,9,6,9,9,6,9,6,6),'#b2875b'),((8,7,8,1),'#64442f')])
tile('iron','#454a40','#76796a','#2e342d',[
 ((1,2,1,11),'#686b5a'),((13,7,13,10),'#65543f'),((4,12,8,12),'#67715f'),((5,4,7,4),'#786450')])
tile('iron_edge','#788072','#a09e83','#4b5247',[
 ((6,2,6,14),'#949784'),((9,1,9,12),'#617066'),((13,12,13,13),'#a58c64')])
tile('bone','#afa38a','#d2c6a9','#827460',[
 ((4,4,5,4,5,7),'#786a56'),((11,2,12,3,11,4),'#c3ba9e'),((1,10,5,12,5,14),'#94826c'),
 ((11,11,12,11,12,14),'#bcb093'),((7,8,9,9),'#d0bea0')])
tile('dark','#2e302a','#443e33','#1d201c',[
 ((2,3,2,13),'#40382e'),((7,2,9,2),'#594f40'),((9,12,12,12),'#383029')])
tile('tooth','#d2c39f','#ece1bf','#a19478',[
 ((5,2,5,5),'#e2d3b1'),((7,12,8,14),'#b3a581')])
tile('rope','#8a7355','#b29262','#634f38',[
 ((0,3,15,3),'#a18256'),((0,5,15,5),'#644f38'),((0,7,15,7),'#ad8d61'),((0,12,15,12),'#685138')])
tile('rivet','#8d8166','#bbb48d','#655a47',[
 ((1,5,4,5),'#ac9c72'),((10,12,14,12),'#74634e')])
materials={'wood':'oak','grain':'cut','bone':'bone','black':'iron','tooth':'tooth','edge':'iron_edge','rope':'rope','socket':'dark','rivet':'rivet'}
FACE=('north','east','south','west','up','down')
def box(name,a,b,t,rot=None):
 el={'name':name,'from':a,'to':b,'faces':{f:{'uv':[0,0,16,16], 'texture':'#'+t} for f in FACE}}
 if rot:el['rotation']=copy.deepcopy(rot)
 if t=='wood':
  for f in ('up','down'):el['faces'][f]['texture']='#grain'
 return el
def tint(el,t):
 for f,data in el['faces'].items():data.update(uv=[0,0,16,16],texture='#'+('grain' if t=='wood' and f in ('up','down') else t))
def add(o,*args):o['elements'].append(box(*args))
for kind in ('stake','pike','spikes'):
 k='goblin_'+kind
 model=json.loads((src/(k+'.json')).read_text())
 model['textures']={'particle':'necrocraft:blocks/goblin_field_oak', **{m:'necrocraft:blocks/goblin_field_'+n for m,n in materials.items()}}
 for i,e in enumerate(model['elements']):
  raw=e['faces']['north']['texture'][1:]
  tint(e,raw)
 if kind=='stake':
  tint(model['elements'][3],'edge')
  add(model,'forged lower sleeve',[1.65,1.35,1.65],[14.35,1.88,14.35],'black')
  add(model,'square shoulder collar',[3.63,4.92,3.63],[12.35,6.17,12.35],'black')
  add(model,'upper forged point root',[5.15,10.75,5.15],[10.85,13.20,10.85],'black')
  add(model,'point shoulder',[5.95,13.12,5.95],[10.05,15.10,10.05],'black')
  add(model,'point mid',[6.75,14.9,6.75],[9.25,16.65,9.25],'edge')
  add(model,'point glint',[7.45,16.38,7.45],[8.55,18.05,8.55],'edge')
  for x in (4.6,10.5):
   for z in (1.45,14.24):
    add(model,'blunt square rivet',[x,1.79,z],[x+.75,2.77,z+.34],'rivet')
 if kind=='pike':
  for i in (7,8,9):tint(model['elements'][i],'socket')
  for x in (4.26,10.9):
   add(model,'weathered cheek',[x,19.1,4.65],[x+.8,21.10,7.95],'bone')
  add(model,'old brow ridge',[4.62,22.43,4.16],[11.37,23.36,5.16],'bone')
  add(model,'tapered cranium cap',[5.08,23.94,5.15],[10.94,24.77,10.62],'bone')
  add(model,'jaw hinge',[5.3,17.05,7.18],[10.7,18.42,8.65],'bone')
  add(model,'frayed binding',[5.94,15.16,6.01],[10.07,15.78,10.10],'rope')
  add(model,'wound binding',[5.94,16.38,6.01],[10.07,17.01,10.10],'rope')
  add(model,'lower square iron buckle',[7.21,13.22,6.02],[8.55,14.65,6.29],'rivet')
 if kind=='spikes':
  es=model['elements']
  for i in range(2,len(es),2):
   sh=es[i]; tip=es[i+1];x,y,z=sh['from'];X,Y,Z=sh['to'];rt=sh.get('rotation')
   tint(tip,'edge')
   xx=(x+X)/2; zz=(z+Z)/2
   tip['to'][1]=tip['from'][1]+2.35
   add(model,'forged cap',[x-.16,Y-.55,z-.16],[X+.16,Y+.92,Z+.16],'black',rt)
   add(model,'forged taper',[xx-.64,Y+.72,zz-.64],[xx+.64,Y+2.10,zz+.64],'edge',rt)
   add(model,'square tip',[xx-.27,Y+1.94,zz-.27],[xx+.28,Y+3.46,zz+.28],'edge',rt)
   add(model,'worn lash grip',[x-.05,2.63,z-.05],[X+.05,3.48,Z+.05],'rope',rt)
  for x,z in [(1.4,8),(14.6,8),(8,1.4),(8,14.6)]:
   add(model,'base staple',[x-.56,2.12,z-.56],[x+.56,2.69,z+.56],'rivet')
 for e in model['elements']:
  assert all(-16<=v<=32 for v in [*e['from'],*e['to']])
  assert all(a<b for a,b in zip(e['from'],e['to']))
  assert all(d['texture'][1:] in materials for d in e['faces'].values())
 (modeldir/(k+'.json')).write_text(json.dumps(model,separators=(',',':'),ensure_ascii=False)+'\n')
 print(k,len(model['elements']))
