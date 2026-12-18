// Builds editable Blockbench projects (box UV, same layout as the game's code models) for the E-gate mobs.
const fs=require('fs'),path=require('path'),crypto=require('crypto');
const base=path.join(__dirname,'..','..');
const java=fs.readFileSync(path.join(base,'src/main/java/studio/osx2/necrocraft/client/MetroMobRender.java'),'utf8').replace(/\r/g,'');
const tex=path.join(base,'src/main/resources/assets/necrocraft/textures/entity');
const uuid=()=>crypto.randomUUID();
function png(n){return {name:n+'.png',path:'',folder:'',namespace:'',id:'0',width:128,height:128,uv_width:128,uv_height:128,particle:false,use_as_default:false,layers_enabled:false,sync_to_project:'',render_mode:'default',render_sides:'auto',frame_time:1,frame_order_type:'loop',frame_order:'',frame_interpolate:false,visible:true,internal:true,saved:true,uuid:uuid(),source:'data:image/png;base64,'+fs.readFileSync(path.join(tex,n+'.png')).toString('base64')};}
function cube(name,ax,ay,az,w,h,d,u,v,inf){
  const c={name,box_uv:true,rescale:false,locked:false,light_emission:0,render_order:'default',allow_mirror_modeling:true,
    from:[-(ax+w),24-(ay+h),az],to:[-ax,24-ay,az+d],autouv:0,color:0,origin:[0,0,0],uv_offset:[u,v],faces:{},type:'cube',uuid:uuid()};
  if(inf)c.inflate=inf;
  for(const f of ['north','east','south','west','up','down'])c.faces[f]={uv:[0,0,0,0],texture:0};
  return c;
}
function classBlock(cls){const i=java.indexOf('class '+cls+' extends Geometry');const j=java.indexOf('@Override public void render',i);return java.slice(i,j);}
function fromJava(cls){
  const src=classBlock(cls),pivot={},parent={},els=[];
  for(const m of src.matchAll(/(\w+)=part\((-?\d+),(-?\d+),(-?\d+)\);/g))pivot[m[1]]=[+m[2],+m[3],+m[4]];
  for(const m of src.matchAll(/(\w+)\.addChild\((\w+)\);/g))parent[m[2]]=m[1];
  const abs=n=>{let p=pivot[n].slice();if(parent[n]){const q=abs(parent[n]);p=p.map((v,i)=>v+q[i]);}return p;};
  const counts={};
  for(const m of src.matchAll(/(\w+)\.setTextureOffset\((\d+),(\d+)\)\.addBox\((-?\d+),(-?\d+),(-?\d+),(\d+),(\d+),(\d+),grow\(\)\);/g)){
    const p=abs(m[1]);counts[m[1]]=(counts[m[1]]||0)+1;
    els.push(cube(m[1]+'_'+counts[m[1]],p[0]+ +m[4],p[1]+ +m[5],p[2]+ +m[6],+m[7],+m[8],+m[9],+m[2],+m[3],0));
  }
  return els;
}
function idol(){
  // Every box of the idol at its resting place, once per texture island (mirrored hands share one).
  const B={torso:[0,0,15,12,10],shoulder:[0,25,10,5,12],crown:[0,43,9,3,9],head:[0,56,8,6,7],chin:[0,71,10,3,7],block:[54,0,7,9,8],
    plate:[54,20,8,3,9],palm:[54,36,6,4,7],finger:[54,50,2,3,3],rock:[54,58,4,6,4],chip:[54,70,2,3,2],collar:[0,84,7,4,6],
    seal:[0,98,6,6,1],eye:[24,98,5,1,1],ember:[40,98,2,2,2],edge:[54,98,1,6,1],tip:[62,98,1,3,1],ray:[70,98,1,1,1]};
  const at=[['torso',0,0,0],['chin',0,6.6,0],['head',0,-9,0],['crown',0,-12.4,0],['chip',-3,-14,0],['eye',0,-9,-3.35],
    ['collar',0,0,-2.75],['seal',0,0,-5.55],['edge',3.35,0,-6],['ember',0,0,-6.4],
    ['shoulder',-9,-4,0],['plate',-8.4,-6.8,-.4],['rock',-11,-9,.5],['shoulder',9,-4,0],['plate',9.6,-6.8,-.4],['chip',11,-6,-1],
    ['rock',-11,8,0],['block',-11,14,-.8],['plate',-11,11,-.8],['palm',-11,18,-1],['finger',-13.25,20,-3],['finger',-11,20,-3],['finger',-8.75,20,-3],['tip',-13,15,-4.65],
    ['rock',11,8,0],['block',11,14,-.8],['palm',11,18,-1],['finger',13.25,20,-3],['finger',11,20,-3],['finger',8.75,20,-3],['tip',13,15,-4.65],['ray',0,16,-5]];
  const used={},els=[];
  for(const [n,x,y,z] of at){const [u,v,w,h,d]=B[n];used[n]=(used[n]||0)+1;
    els.push(cube(n+'_'+used[n],x-w/2+0,y-h/2+0,z-d/2,w,h,d,u,v,0));}
  // the idle figure stands high above the origin: sink it onto the grid floor
  for(const e of els){e.from[1]-=0;e.to[1]-=0;}
  return els;
}
function project(name,els,textures){
  return {meta:{format_version:'4.10',creation_time:Math.floor(Date.now()/1000),model_format:'free',box_uv:true},name,model_identifier:'',
    visible_box:[1,1,0],variable_placeholders:'',variable_placeholder_buttons:[],unhandled_marker_colors:[],
    resolution:{width:128,height:128},elements:els,outliner:els.map(e=>e.uuid),textures,animations:[]};
}
const out=path.join(base,'models','blockbench');
const set=[['metro_clicker',fromJava('Clicker'),['metro_clicker','metro_clicker_runner','metro_clicker_elder']],
 ['metro_coupler',fromJava('Coupler'),['metro_coupler','metro_coupler_switchman','metro_coupler_foreman']],
 ['stone_idol',idol(),['stone_idol','stone_idol_guardian','stone_idol_thrower']]];
for(const [n,els,tx] of set){
  const p=project(n,els,tx.map(png));fs.writeFileSync(path.join(out,n+'.bbmodel'),JSON.stringify(p));
  console.log(n,els.length,'cubes');
}
