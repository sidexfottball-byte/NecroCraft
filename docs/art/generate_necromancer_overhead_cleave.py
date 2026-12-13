#!/usr/bin/env python3
"""Regenerate only the overhead cleave clip from the preceding .bbmodel."""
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

# Feet plant while the sword shoulder takes a short step and loads the blade
# above the skull. The second lift is shorter, and lands before the stance resets.
setkeys('cleave','body','0 0 0 0;4 -5 5 -2;8 -11 8 -4;10 -9 7 -3;12 1 4 0;14 12 0 3;16 18 -1 4;18 1 2 0;20 -9 1 -3;21 -4 1 -1;23 13 -2 1;25 15 -2 2;28 0 0 0')
setkeys('cleave','armA','0 1 0 -7;4 42 -5 -12;8 134 -3 -12;10 157 -3 -10;11 146 -3 -8;12 118 -3 -6;14 86 -3 -4;16 62 -2 -5;17 64 -3 -8;18 115 -3 -10;20 151 -3 -11;21 134 -3 -9;23 84 -3 -4;25 60 -2 -7;28 1 0 -7')
setkeys('cleave','armB','0 0 0 8;4 -9 2 11;8 -21 4 15;10 -22 3 19;12 -10 3 16;14 23 0 21;16 11 0 18;18 -6 3 14;20 -21 4 17;23 27 1 23;25 15 0 18;28 0 0 8')
setkeys('cleave','head','0 0 0 0;4 -2 -4 0;8 6 -6 2;10 7 -6 2;12 2 -3 1;14 -9 0 -2;16 -11 1 -2;20 6 -1 2;22 -2 1 0;23 -10 2 -1;28 0 0 0')
setkeys('cleave','root','0 0 0 0;5 -.3 -.8 .3;9 -.2 -.5 -.3;11 0 0 -.8;14 .2 -1.05 -1.4;16 .2 -1.6 -1.3;20 .1 -.65 -.8;23 .2 -1.3 -1.45;25 .2 -1.65 -1.14;28 0 0 0','position')
setkeys('cleave','legA','0 0 0 0;5 -12 0 -3;8 4 0 -5;10 21 -2 -6;12 14 -1 -5;14 7 0 -6;16 4 0 -5;20 8 -1 -5;23 10 0 -5;25 6 0 -4;28 0 0 0')
setkeys('cleave','legB','0 0 0 0;5 13 0 4;9 -7 0 4;12 -14 2 5;14 -17 0 5;16 -15 0 5;20 -9 1 5;23 -13 0 5;25 -8 0 4;28 0 0 0')
travel('cleave','0 -.65 3.2 0;3 -.82 3.42 -.49;5 -.84 4.12 -.79;8 -.8 5.42 -.4;10 -.78 5.55 .25;11 -.72 4.99 -.85;12 -.68 4.37 -2.13;14 -.50 1.41 -3.58;16 -.56 .54 -3.02;17 -.59 .75 -2.68;18 -.68 3.43 -2.13;20 -.74 5.45 -.22;21 -.70 4.66 -1.7;23 -.46 1.22 -3.77;25 -.56 .67 -3.08;26 -.57 1.42 -2.59;28 -.65 3.2 0')
for t in [0,5,8,10,12,14,16,18,20,21,23,25,26,28]:
    v=point(staff_tip,'staff','cleave',t)/16
    print(t,*[round(x,3) for x in v])
for t in [10,20]:
    x,y,z=point(staff_tip,'staff','cleave',t)/16
    assert y>4.5 and abs(x)<1.1
for t in [14,23]:
    x,y,z=point(staff_tip,'staff','cleave',t)/16
    assert 0.75<y<2.1 and z<-2.9 and abs(x)<1
assert all(point(staff_tip,'staff','cleave',t/4)[1]/16>.12 for t in range(113))
assert {k:v for k,v in d.items() if k!='animations'} == {k:v for k,v in old.items() if k!='animations'}
assert [a for a in d['animations'] if a['name']!='cleave']==[a for a in old['animations'] if a['name']!='cleave']
out.write_text(json.dumps(d,ensure_ascii=False,indent=2)+'\n',encoding='utf-8')
