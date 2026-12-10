"""Generate vanilla 1.12 model JSON for the nine bridge and ore-lift parts."""
from pathlib import Path
import math
from goblin_chains import BASE, box, ring, output
ROOT='necrocraft:blocks/'
METAL={k:ROOT+'goblin_chain_'+v for k,v in [('particle','iron'),('iron','iron'),('edge','edge'),('bolt','bolt')]}
MATS=dict(METAL,wood='blocks/log_big_oak',end='blocks/log_big_oak_top',plank='blocks/planks_spruce')
KINDS=('straight','rise','fall','tee','bridle','shoe','crosshead','tackle','cradle')

def timber(lo,hi):
 q=box(lo,hi,'wood')
 for f in ('north','south'):q['faces'][f]['texture']='#end'
 return q

def plate(lo,hi):return box(lo,hi,'iron',rim=True)
def pin(lo,hi):return box(lo,hi,'bolt')
def horizontal(angle=0):
 elems=[]
 for q in ring(4)+ring(12,True):
    a,b=q['from'],q['to']
    x0,x1=a[1],b[1]
    y0,y1=16-b[0],16-a[0]
    if angle:
        x0=round(8+(x0-8)*math.sqrt(2),3)
        x1=round(8+(x1-8)*math.sqrt(2),3)
        y0+=8;y1+=8
    elem=plate([x0,y0,a[2]],[x1,y1,b[2]])
    if angle:elem['rotation']={'origin':[8,16,8],'axis':'z','angle':angle}
    elems.append(elem)
 return elems

def arbor():
 arr=[timber([0,0,0],[16,16,16]),
      plate([3,5,-.4],[13,13,16.4]),plate([2.4,6,2],[13.6,12,14]),
      plate([0,7,5.25],[16,10,10.75]),pin([-.25,7,6],[1.5,10,10]),
      pin([14.5,7,6],[16.25,10,10])]
 return arr

def shoe():
 arr=[timber([0,0,0],[16,16,16]),plate([3.5,0,-.8],[12.5,2,16.8]),
      plate([3.5,14,-.8],[12.5,16.5,16.8]),plate([3.5,1,-.8],[12.5,15,1.2]),
      plate([3.5,1,14.8],[12.5,15,16.8])]
 # Strap arches up through the old rail to meet the hanger fork, keeping the underlying beam solid.
 arr.extend([plate([6.2,15,6],[9.8,29,10]),plate([4.7,27,6.5],[11.3,30,9.5]),
     plate([4.7,29,6.5],[6.5,32,9.5]),plate([9.5,29,6.5],[11.3,32,9.5]),
     pin([5.4,28.5,7],[10.6,30,9])])
 for y in (4,11):
     for x in (4.1,10.5):arr.extend([pin([x,y,-1.1],[x+1.4,y+1.4,.15]),pin([x,y,15.85],[x+1.4,y+1.4,17.1])])
 return arr

def tackle():
 arr=[plate([3,13,2],[13,16,14]),plate([3,4,3],[5,14,13]),
      plate([11,4,3],[13,14,13]),plate([5,4,5],[11,12,11]),
      plate([6.5,0,6.5],[9.5,6,9.5]),pin([2.25,7,6],[13.75,9.6,10])]
 return arr

def cradle():
 arr=[box([0,0,0],[16,3,16],'plank'),timber([0,3,0],[16,7,3]),
      timber([0,3,13],[16,7,16]),timber([0,3,3],[3,7,13]),
      timber([13,3,3],[16,7,13]),plate([2,4,2],[14,6,14])]
 for x in (3,11):
    arr.extend([plate([x,0,1.3],[x+2,2,14.7]),plate([x,5,4],[x+2,13,6]),plate([x,5,10],[x+2,13,12]),
                plate([x,11,5],[x+2,14,11])])
 arr.extend([plate([4,12,7],[12,14,9]),plate([6.5,13,6.5],[9.5,16,9.5])])
 return arr

def main():
 t=horizontal()+ring(3,True)
 b=horizontal()+ring(12,True)+[plate([6,0,6],[10,10,10]),pin([4.3,4,5.9],[11.7,6,10.1])]
 models=(horizontal(),horizontal(45),horizontal(-45),t,b,shoe(),arbor(),tackle(),cradle())
 output('blockstates/goblin_rig.json',{'variants':{'kind='+k:{'model':'necrocraft:goblin_rig_'+k} for k in KINDS}})
 for k,e in zip(KINDS,models):
    output('models/block/goblin_rig_'+k+'.json',{'ambientocclusion':False,'textures':MATS,'elements':e})
    output('models/item/goblin_rig_'+k+'.json',{'parent':'necrocraft:block/goblin_rig_'+k,
      'display':{'gui':{'rotation':[30,225,0],'scale':[.52,.52,.52]},
                 'fixed':{'scale':[.55,.55,.55]},'ground':{'translation':[0,2,0],'scale':[.3,.3,.3]}}})
if __name__=='__main__':main()
