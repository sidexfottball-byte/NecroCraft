"""One-time conversion of P4 source models to moving subassemblies. Run on a fresh P4 model set."""
from pathlib import Path
import json
path=Path('src/main/resources/assets/necrocraft')
m=path/'models/block'
tsv=path/'models/mug_moving.tsv'
masks={
 'scales':lambda t,x,y,z,e: y>=3.3 and (x<7.5 or x>8.5 or y>=8.4),
 'mortar':lambda t,x,y,z,e:t=='bone',
 'grindstone':lambda t,x,y,z,e: t in ('stone','ash','brass','maple'),
 'spinning_wheel':lambda t,x,y,z,e:x<10.0 and y>=1.15 and z>7.5 and z<8.5,
 'loom':lambda t,x,y,z,e:t=='maple',
 'butcher_block':lambda t,x,y,z,e:y>11.2 and t in ('silver','leather'),
 'spit_roast':lambda t,x,y,z,e:y>=7.0 and (t in ('meat','clay') or t=='iron' or x>14),
 'globe':lambda t,x,y,z,e:t=='world' or (t=='brass' and y>8.4 and e['to'][0]-e['from'][0]>6),
 'training_dummy':lambda t,x,y,z,e:y>=5,
 'banner_pole':lambda t,x,y,z,e:t in ('claret','goblet'),
 'herb_bundle':lambda t,x,y,z,e:t in ('moss','plum','silk'),
 'sign_mug':lambda t,x,y,z,e:y<12.5,
 'sign_sword':lambda t,x,y,z,e:y<12.5,
}
moves=[]
for name,mask in masks.items():
  for grand in (False,True):
    model=m/('tavern_'+name+('_grand' if grand else '')+'.json')
    if not model.exists():continue
    data=json.loads(model.read_text())
    if not grand:
      model.with_name(model.stem+'_handheld.json').write_text(model.read_text())
    elements=data['elements']
    keep=[]
    chosen=[]
    for e in elements:
      t=e['faces'][next(iter(e['faces']))]['texture'][1:]
      a,b=e['from'],e['to']; x=(a[0]+b[0])/2;y=a[1];z=(a[2]+b[2])/2
      # Banner and sign dimensions come from authored P4 textures; actual positions stay the same between frames.
      if mask(t,x,y/(1.92 if name=='training_dummy' and grand else 1),z,e):
        rotation=e.get('rotation',{'axis':'z','angle':0,'origin':[0,0,0]})
        moves.append('\t'.join(map(str,[name, int(grand),t,*a,*b,rotation['axis'],rotation['angle'],*rotation['origin']])))
        chosen.append(e)
      else:keep.append(e)
    assert keep and chosen, (model,len(keep),len(chosen))
    data['elements']=keep
    model.write_text(json.dumps(data,separators=(',',':'))+'\n')
    item=path/'models/item'/('tavern_'+name+'.json')
    if item.exists() and not grand:
      items=json.loads(item.read_text())
      if items.get('parent')=='necrocraft:block/tavern_'+name:
        items['parent']+='_handheld'
        item.write_text(json.dumps(items,separators=(',',':'))+'\n')
tsv.write_text('\n'.join(moves)+'\n')
