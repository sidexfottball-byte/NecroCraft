"""Wall paintings and hanging mineral spikes for new Plague vaults."""
from plague_assets import root, textures, Image, ImageDraw, random, write, block, cube, tile

chapters = {
    'expedition': [[(3,25),(3,11),(8,5),(13,11),(13,25)],[(19,23),(19,11),(24,7),(29,11),(29,23)],[(6,17),(10,17)],[(22,16),(26,16)],[(10,27),(23,27)]],
    'valve': [[(3,18),(10,18),(10,23),(27,23),(27,16),(30,16)],[(14,6),(20,6),(24,10),(24,15),(20,19),(14,19),(10,15),(10,10),(14,6)],[(12,13),(22,13)],[(17,8),(17,17)]],
    'thread': [[(3,6),(29,6)],[(8,6),(8,13),(4,18),(8,25),(12,18),(8,13)],[(16,6),(19,13),(16,26),(12,20)],[(24,6),(24,11)],[(24,16),(28,21),(24,27),(20,21),(24,16)]],
    'burial': [[(4,21),(8,17),(24,17),(28,21),(28,26),(4,26),(4,21)],[(9,14),(9,8),(13,4),(19,4),(23,8),(23,14)],[(13,9),(14,10)],[(19,9),(18,10)],[(13,21),(19,21)]],
    'flood': [[(16,4),(22,12),(22,16),(19,19),(13,19),(10,16),(10,12),(16,4)],[(3,23),(8,21),(14,24),(20,21),(28,23)],[(3,28),(8,26),(14,29),(20,26),(28,28)]],
    'wall': [[(26,4),(26,26),(30,26)],[(13,10),(17,12),(18,17),(15,21),(10,21),(7,17),(8,12),(13,10)],[(8,13),(4,10),(2,12)],[(7,17),(4,16),(2,19)],[(10,21),(6,25),(3,25)],[(17,12),(20,7),(23,7)],[(18,16),(22,13),(24,14)],[(16,20),(21,22),(23,25)]],
    'bow': [[(10,4),(17,7),(21,12),(22,16),(21,20),(17,25),(10,28)],[(10,4),(6,16),(10,28)],[(5,16),(29,16)],[(25,12),(29,16),(25,20)]],
    'sword': [[(10,20),(22,5),(28,4),(27,10),(15,24),(10,20)],[(12,22),(25,7)],[(8,17),(17,26)],[(11,22),(5,28),(8,30),(14,25)]],
    'rescue': [[(20,5),(27,4),(26,11)],[(26,5),(16,16),(20,19),(15,23),(10,20),(4,27)],[(3,18),(9,14),(13,15)],[(24,22),(28,20),(30,21)]]
}

def facing(name, model):
    write(f'blockstates/{name}.json', {'variants':{f'facing={f}':{'model':f'necrocraft:{model}','y':i*90}
          for i,f in enumerate(('north','east','south','west'))}})

for chapter, marks in chapters.items():
    name = 'plague_story_' + chapter
    ink = Image.new('L',(32,32)); draw=ImageDraw.Draw(ink)
    for stroke in marks:
        draw.line(stroke,fill=255,width=2,joint='curve')
    draw.point([(2,9),(5,4),(28,28),(27,29),(30,23)],fill=150)
    pigment=Image.new('RGBA',ink.size); rng=random.Random(name)
    for y in range(32):
        for x in range(32):
            a=ink.getpixel((x,y))
            if a and rng.random()>.085:
                n=rng.randrange(-44,24)
                pigment.putpixel((x,y),(209+n,169+n,110+n,a))
    pigment.save(textures/(name+'.png'))
    plate=cube([0,0,15.75],[16,16,16],'paint',('north',))
    write(f'models/block/{name}.json',{'parent':'block/block','ambientocclusion':False,
          'textures':{'paint':f'necrocraft:blocks/{name}','particle':'#paint'},'elements':[plate]})
    write(f'models/item/{name}.json',{'parent':'item/generated','textures':{'layer0':f'necrocraft:blocks/{name}'}})
    facing(name,name)

for name in ('plague_captive_slump','plague_captive_hang','plague_seated_remains'):
    facing(name,'lair_chained_skeleton')
    write(f'models/item/{name}.json',{'parent':'necrocraft:block/lair_chained_skeleton'})

tile('mineral',lambda x,y,r:(57+(n:=r.randrange(23)+(x%8==0)*11),67+n,48+n))
block('plague_dripstone',{'rock':'mineral'},[cube(a,b,'rock') for a,b in [
    ([7,1,7],[9,6,9]),([6,6,6],[10,10,10]),([4,10,5],[12,13,11]),([3,13,3],[13,16,13]),
    ([3,8,8],[6,13,10]),([10,5,5],[12,11,7])]])
block('plague_dripstone_root',{'rock':'mineral'},[cube([3,0,3],[13,16,13],'rock'),
    cube([2,2,5],[4,14,10],'rock'),cube([12,4,5],[14,16,11],'rock')])

# Bronze fitting embedded flush with the arena rim, distinct from its green lights.
tile('anchor',lambda x,y,r: (151,111,57) if (x in range(7,25) and y in range(7,25) and (x in (7,8,23,24) or y in (7,8,23,24))) or (x in (14,15,16,17) and y in range(9,23)) else (42+(n:=r.randrange(23)),50+n,37+n))
block('plague_harpoon_anchor',{'metal':'anchor'},[cube([0,0,0],[16,16,16],'metal')])

item=Image.new('RGBA',(32,32)); d=ImageDraw.Draw(item)
d.line([(5,26),(25,6)],fill='#201e1a',width=6)
d.line([(5,26),(25,6)],fill='#9a673c',width=3)
d.line([(5,26),(25,6)],fill='#c39452',width=1)
d.polygon([(21,5),(29,2),(27,11),(23,13),(24,9),(19,11)],fill='#aebdb2',outline='#323d39')
d.line([(8,27),(15,27),(18,24),(18,20),(16,18)],fill='#d2b17b',width=2)
d.line([(3,24),(8,29)],fill='#76634a',width=3)
item.save(root/'textures/items/plague_harpoon.png')
write('models/item/plague_harpoon.json',{'parent':'item/handheld','textures':{'layer0':'necrocraft:items/plague_harpoon'}})
write('recipes/plague_harpoon.json',{'type':'minecraft:crafting_shaped','pattern':['  I',' SI','RS '],
      'key':{'I':{'item':'minecraft:iron_ingot'},'S':{'item':'minecraft:stick'},'R':{'item':'minecraft:string'}},
      'result':{'item':'necrocraft:plague_harpoon'}})
