#!/usr/bin/env python3
"""Regenerate the v3 visible attack and cape changes from the previous .bbmodel."""
import copy, itertools, json, math, sys, uuid
from pathlib import Path
import numpy as np
from scipy.spatial.transform import Rotation

src,out=map(Path,sys.argv[1:3])
d=json.loads(src.read_bytes()); old=copy.deepcopy(d)
g={g['name']:g for g in d['groups']}; gids={g['uuid']:g['name'] for g in d['groups']}
elements={e['uuid']:e for e in d['elements']}
clips={a['name']:a for a in d['animations']}
parents={}; item_bones={}
def visit(item,p=None):
    if isinstance(item,str):
        item_bones[item]=p
        return
    name=gids[item['uuid']]
    parents[name]=p
    for ch in item['children']:visit(ch,name)
for tree in d['outliner']:visit(tree)
assert parents['cloak']=='body' and parents['cloakLow']=='cloak' and parents['staff']=='armA'
namespace=uuid.UUID('93ee9ab3-f067-489f-843a-a7633d8a56a9')
def tval(n): return f'{n:.5f}'.rstrip('0').rstrip('.') if abs(n)>1e-8 else '0'
def poses(text):
    return [tuple(float(f) for f in line.split()) for line in text.split(';')]
def setkeys(animation,bone,rows,ch='rotation'):
    if isinstance(rows,str): rows=poses(rows)
    assert rows and rows[0][0]==0 and max(row[0] for row in rows) <=clips[animation]['length']*20+1e-6,(animation,bone)
    assert all(len(r)==4 for r in rows) and all(a[0]<b[0] for a,b in zip(rows,rows[1:]))
    animators=clips[animation]['animators']
    k=animators.setdefault(g[bone]['uuid'],dict(name=bone,type='bone',rotation_global=False,quaternion_interpolation=False,keyframes=[]))
    k['keyframes']=[f for f in k['keyframes'] if f['channel']!=ch]
    k['keyframes']+= [dict(channel=ch,data_points=[{axis:tval(val) for axis,val in zip('xyz',v)}],uuid=str(uuid.uuid5(namespace,f'{animation}:{bone}:{ch}:{tick}')),time=tick/20,color=-1,interpolation='linear') for tick,*v in rows]
def gather(animation,bone,ch):
    a=clips[animation]['animators'].get(g[bone]['uuid'],{})
    return [(f['time']*20,*[float(f['data_points'][0][axis]) for axis in 'xyz']) for f in a.get('keyframes',[]) if f['channel']==ch]
def ease(t):return t*t*(3-2*t)
def clamp(x,b):return max(-b,min(b,x))
def sample(keys,t,default=(0.,0.,0.)):
    if not keys:return np.array(default)
    if t<=keys[0][0]:return np.array(keys[0][1:])
    for a,b in zip(keys,keys[1:]):
        if t<=b[0]:
            f=ease((t-a[0])/(b[0]-a[0]))
            return np.array([a[i]+(b[i]-a[i])*f for i in [1,2,3]])
    return np.array(keys[-1][1:])
arm_matrix_cache={}
def apply_local(v,bone,anim,t):
    # Forge drawGroup calls translate, rotate-Z, rotate-Y, rotate-X, scale.
    # scipy's extrinsic lowercase xyz creates precisely Rz * Ry * Rx.
    pivot=np.array(g[bone]['origin'])
    R=Rotation.from_euler('xyz',sample(gather(anim,bone,'rotation'),t)+np.array(g[bone].get('rotation',[0,0,0])),degrees=True)
    shift=sample(gather(anim,bone,'position'),t)
    scl=sample(gather(anim,bone,'scale'),t,(1.,1.,1.))
    return R.apply((v-pivot)*scl)+pivot+shift
def point(v,bone,anim,t,stop=None):
    v=np.array(v)
    while bone is not None and bone!=stop:
        v=apply_local(v,bone,anim,t)
        bone=parents[bone]
    return v
def rotation_world(bone,anim,t):
    result=Rotation.identity()
    while bone is not None:
        m=Rotation.from_euler('xyz',sample(gather(anim,bone,'rotation'),t)+np.array(g[bone].get('rotation',[0,0,0])),degrees=True)
        result=m*result
        bone=parents[bone]
    return result
def unit(v):
    v=np.array(v,float); return v/np.linalg.norm(v)

# The cape's hinges stay at the back anchor. A negative X pitch flexes the
# hanging sheet backwards. Yaw/roll are tiny LOCAL motions: the entire cape
# already inherits the boss's real torso swing and takes off with his spine.
for anim in clips:
    for bone,base,pitch,cap,yfactor,ylim,zfactor,zlim in [
        ('cloak',3,.36,20,.075,3.8,.18,2.4),
        ('cloakLow',2,.42,24,.13,5.5,.20,3.7)
    ]:
        old_keys=gather(anim,bone,'rotation')
        if not old_keys:old_keys=[(0,0,0,0),(clips[anim]['length']*20,0,0,0)]
        setkeys(anim,bone,[(t,-(base+min(cap,abs(x)*pitch)),clamp(y*yfactor,ylim),clamp(z*zfactor,zlim)) for t,x,y,z in old_keys])
# Match the float/dive and recurrent flight joins exactly where the renderer
# bypasses the blend; all other established motion data stays in place.
for joint in ['cloak','cloakLow']:
    a=gather('dive',joint,'rotation')[-1]
    k=gather('land',joint,'rotation')
    if k[0][1:]!=a[1:]:setkeys('land',joint,[(0,*a[1:]),*k[1:]])
# Anchor the sword on the actual centre of its owning gauntlet's palm.
# Moving this joint origin while preserving cube positions changes only the
# wrist pivot at runtime/Blockbench, not the geometry or the resting pose.
g['staff']['origin']=[-10.3,13.5,0.]
staff_tip=np.array([-10.25,51,0.])
staff_origin=np.array(g['staff']['origin'])
blade_axis=unit(staff_tip-staff_origin)
# Match Blockbench key names, but author the sword trajectory in model space
# and derive the wrist rotation from the current root+torso+shoulder matrices.
# Four samples per game tick only on this wrist track yield continuous
# silhouette arcs even when a short cut's contact is 4 ticks after wind-up.
def travel(anim,targets,freq=2):
    goals=poses(targets)
    n=goals[-1][0]
    assert n==clips[anim]['length']*20
    old_q=Rotation.identity()
    last_euler=np.zeros(3)
    keys=[]
    for i in range(round(n*freq)+1):
        t=i/freq
        # Desired vector is from actual current grip pivot to a metered
        # target relative to the boss's feet, in model block units.
        target=16*sample(goals,t)
        grip=point(staff_origin,'armA',anim,t)
        parent_q=rotation_world('armA',anim,t)
        if i==0 or i==round(n*freq):
            target_q=Rotation.identity()
        else:
            local=parent_q.inv().apply(unit(target-grip))
            # On recovery near neutral, blend the aim (not the whole rotation)
            # toward the blade's rest axis so the endpoint cannot jerk.
            return_blend=ease(min(1,(n-t)/2.75))
            start_blend=ease(min(1,t/1.5))
            local=unit(blade_axis+(local-blade_axis)*return_blend*start_blend)
            before=old_q.apply(blade_axis)
            v=np.cross(before,local)
            ang=math.atan2(np.linalg.norm(v),np.dot(before,local))
            target_q=Rotation.from_rotvec(unit(v)*ang)*old_q if np.linalg.norm(v)>1e-9 else old_q
            # Ease away residual hilt roll on the last quarter of recovery.
            if t>n-5:
                va=np.cross(blade_axis,local)
                shortest=Rotation.from_rotvec(unit(va)*math.atan2(np.linalg.norm(va),np.dot(blade_axis,local))) if np.linalg.norm(va)>1e-9 else Rotation.identity()
                twist=(shortest*target_q.inv()).as_rotvec()
                target_q=Rotation.from_rotvec(twist*.22*ease((t-(n-5))/5))*target_q
        e0=target_q.as_euler('xyz',degrees=True)
        e1=np.array([e0[0]+180,180-e0[1],e0[2]+180])
        near=lambda a:a+360*np.round((last_euler-a)/360)
        e=min((near(e0),near(e1)),key=lambda a:np.linalg.norm(a-last_euler))
        keys.append((t,*e));last_euler=e;old_q=target_q
    setkeys(anim,'staff',keys)

# The true sword shoulder leads the visual cue. First a high left diagonal
# down across the front, then a different level returning sweep from right
# to left. The free hand stays down and pulls back for counterbalance.
setkeys('cleave','body','0 0 0 0;5 -11 23 -6;9 -8 42 -10;11 -3 39 -8;14 13 -15 7;17 17 -54 12;20 -5 -64 9;23 8 19 -6;25 12 50 -11;28 0 0 0')
setkeys('cleave','armA','0 1 0 -7;5 31 9 -34;9 80 13 -39;11 91 5 -33;14 71 -16 -18;17 73 13 -19;20 81 20 -28;23 81 -17 -31;25 53 -5 -40;28 1 0 -7')
setkeys('cleave','armB','0 0 0 8;5 -11 -7 17;9 -24 -15 22;11 -17 -15 18;14 -23 15 14;17 -15 20 24;20 -22 22 17;23 -25 -15 20;25 -15 -10 15;28 0 0 8')
setkeys('cleave','head','0 0 0 0;5 -4 -18 3;9 -3 -28 6;11 1 -24 6;14 -5 11 -3;17 -6 33 -5;20 -6 39 -5;23 -1 -13 3;25 2 -29 4;28 0 0 0')
travel('cleave','0 -.65 3.2 0;3 -1.1 3.8 -.1;6 -1.8 4.0 -.6;9 -2.35 3.75 -.7;11 -2.65 3.35 -1.05;12 -1.84 2.45 -2.2;14 .12 1.56 -3.1;17 2.55 1.25 -1.75;19 2.7 2.1 -.72;20 2.6 2.28 -1.08;21 1.82 2.27 -2.28;23 -.3 2.06 -3.0;25 -2.82 1.91 -1.05;26 -2.37 2.58 -.65;28 -.65 3.2 0')

# Tip plants at ground on impact rather than passing deep through a block,
# while the shoulders carry a readable vertical draw and recovery.
setkeys('slam','armA','0 0 0 -6;6 60 7 -18;10 96 10 -16;12 105 3 -14;14 65 -9 -14;17 49 -6 -16;20 26 -6 -11;24 0 0 -6')
setkeys('slam','armB','0 1 0 7;6 18 -9 21;10 44 -12 23;12 45 -15 27;14 22 -6 20;17 13 -6 16;24 0 0 7')
travel('slam','0 -.65 3.2 0;6 -1.48 3.8 -1.04;10 -.71 4.82 -.66;12 -.78 4.65 -1.2;14 -.94 .16 -2.22;17 -.98 .32 -2.24;20 -1.05 2.5 -1.4;24 -.65 3.2 0')

# During whirlwind, let the body take the rotation and keep a relatively
# steady local cutting blade. Three hit ticks retain distinct shoulder recoil
# without the spectacle of a full sword roll through its own hand and body.
setkeys('spin','armA','0 0 0 -6;5 29 5 -27;9 55 5 -37;13 62 -6 -67;16 63 -6 -80;19 59 0 -72;22 62 -7 -80;25 56 1 -67;28 64 -9 -81;33 34 -2 -47;40 0 0 -6')
setkeys('spin','staff','0 0 0 0;5 -14 2 -17;9 -28 4 -52;13 -39 -3 -142;16 -38 -3 -151;19 -40 2 -145;22 -37 -5 -154;25 -41 -4 -138;28 -41 -6 -155;33 -24 0 -93;40 0 0 0')
# Strengthen arm cues during magic (timer, ground effects and hit logic remain original).
setkeys('summon','armA','0 0 0 -6;9 21 7 -20;17 47 11 -18;23 105 12 -23;28 141 8 -31;34 116 5 -28;41 56 5 -19;48 0 0 -6')
setkeys('summon','armB','0 0 0 6;9 37 -9 14;17 74 -14 13;23 110 -9 31;28 148 -7 48;34 116 3 35;41 51 3 21;48 0 0 6')
setkeys('beam','armB','0 0 0 7;7 38 25 21;14 61 19 5;19 70 11 8;22 87 7 11;24 82 2 7;28 78 1 12;36 0 0 7')
# The five skirt panels and their belt are hip pieces, not chest pieces.
# Keep the visible mesh and UVs, re-bind them to the pelvis frame, and flex
# each side independently to let its corresponding thigh rise cleanly.
def node_for(name,items):
    for item in items:
        if not isinstance(item,dict):continue
        if gids[item['uuid']]==name:return item
        found=node_for(name,item.get('children',[]))
        if found is not None:return found
    return None

def bind_group(name,pivot,parent,contents):
    model=copy.deepcopy(g['root'])
    id=str(uuid.uuid5(namespace, 'rig:'+name))
    model.update(name=name,uuid=id,origin=pivot,isOpen=False)
    d['groups'].append(model); g[name]=model; gids[id]=name; parents[name]=parent
    item=dict(uuid=id,isOpen=False,children=contents)
    return item

body=node_for('body',d['outliner'])
root=node_for('root',d['outliner'])
owned={elements[x]['name']:x for x in body['children'] if isinstance(x,str) and x in elements}
drop=[owned['belt']]+[owned['fauld'+str(i)] for i in range(5)]
body['children']=[x for x in body['children'] if isinstance(x,dict) or x not in drop]
root['children'].append(bind_group('hipBelt',[0,17,0],'root',[owned['belt'],
    bind_group('skirtA',[-3.65,15.5,-4.05],'hipBelt',[owned['fauld0'],owned['fauld1']]),
    bind_group('skirtCenter',[0,15.5,-4.05],'hipBelt',[owned['fauld2']]),
    bind_group('skirtB',[3.5,15.5,-4.05],'hipBelt',[owned['fauld3'],owned['fauld4']])
]))
for name in ['skirtA','skirtCenter','skirtB']:
    child=node_for(name,d['outliner'])
    for id in child['children']:item_bones[id]=name
item_bones[owned['belt']]='hipBelt'
for anim,clip in clips.items():
    a=gather(anim,'legA','rotation')
    b=gather(anim,'legB','rotation')
    length=round(clip['length']*20)
    if not a and not b:continue
    for joint,k in [('skirtA',0),('skirtCenter',1),('skirtB',2)]:
        keys=[]
        for i in range(0,length+1):
            A=sample(a,i)[0]
            B=sample(b,i)[0]
            angle=(A,max(A,B)*.67,B)[k]
            # Only bend forward, never crouch into the knee. Two packed
            # plates ride their own leg, while the central one splits the lift.
            pitch=1.5+min(46,max(0,angle)*.98)
            keys.append((i,pitch,0,0))
        setkeys(anim,joint,keys)
# Preserve static mesh contents, texture and geometry. Only bindings added.
assert all(d[k]==v for k,v in old.items() if k not in {'animations','groups','outliner'})
assert all(a==b for a,b in zip(d['groups'],old['groups']) if a['name']!='staff')
assert all({k:v for k,v in a.items() if k!='animators'}=={k:v for k,v in b.items() if k!='animators'} for a,b in zip(d['animations'],old['animations']))
assert all(not a['name'].startswith('fx_') for c in d['animations'] for a in c['animators'].values())
tmp=out.with_suffix('.bbmodel.part')
tmp.write_text(json.dumps(d,ensure_ascii=False,separators=(',',':'))+'\n',encoding='utf-8')
assert json.loads(tmp.read_bytes())==d
tmp.replace(out)
