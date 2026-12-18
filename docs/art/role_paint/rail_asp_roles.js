// Young Rail Asp roles: the texture is a palette of 15x15 material tiles shared by the whole body,
// so a mark painted on a tile repeats over every scale that uses it.
const tile=(x,y,fn)=>[x+1,y+1,14,14,fn]; // tiles start at (x,y); 1px edge kept
PH.paintTiles=function(name,list){const t=this.tex(name);t.edit(canvas=>{const ctx=canvas.getContext('2d');
  for(const [x,y,w,h,fn] of list){ctx.save();ctx.beginPath();ctx.rect(x,y,w,h);ctx.clip();fn(ctx,x,y,w,h);ctx.restore();}},{method:'canvas',no_undo:true});};
const dot=(col,a,pts)=>(ctx,x,y)=>{ctx.fillStyle=col;ctx.globalAlpha=a;pts.forEach(([dx,dy,w,h])=>ctx.fillRect(x+dx,y+dy,w||1,h||1));};
const MAIN=[[33,1],[65,33],[65,1],[33,17],[17,17],[17,1],[49,17],[49,9+0*0]];
const scales=[[33,1],[65,33],[65,1],[33,17],[17,17],[17,1],[49,17],[49,1],[1,1],[81,33],[113,1]];
const stripe=(col,a)=>(ctx,x,y)=>{ctx.fillStyle=col;ctx.globalAlpha=a;ctx.fillRect(x+7,y,1,15);ctx.fillRect(x+3,y,1,15);};
const scar=(col,a)=>(ctx,x,y)=>{ctx.fillStyle=col;ctx.globalAlpha=a;for(let i=2;i<13;i++){ctx.fillRect(x+i,y+i,1,1);if(i%3==0)ctx.fillRect(x+i+1,y+i,1,1);}};
const studs=(col,a)=>(ctx,x,y)=>{ctx.fillStyle=col;ctx.globalAlpha=a;[[1,1],[12,1],[1,12],[12,12]].forEach(([dx,dy])=>ctx.fillRect(x+dx,y+dy,2,2));};
const both=(...f)=>(ctx,x,y,w,h)=>f.forEach(g=>g(ctx,x,y,w,h));
PH.paintTiles('rail_asp_scout',[
 ...scales.map(([x,y])=>[x,y,15,15,stripe('#eafcff',.9)]),
 [97,17,15,15,(ctx,x,y)=>{ctx.fillStyle='#e8ffff';ctx.globalAlpha=1;ctx.fillRect(x+3,y+3,9,9);}],
 [49,33,15,15,(ctx,x,y)=>{ctx.fillStyle='#ffffff';ctx.globalAlpha=.7;ctx.fillRect(x,y,15,15);}],
]);
PH.paintTiles('rail_asp_bruiser',[
 ...scales.map(([x,y])=>[x,y,15,15,both(scar('#2a0c08',.85),studs('#e2d8b8',.9))]),
 [97,17,15,15,(ctx,x,y)=>{ctx.fillStyle='#ff3a1a';ctx.globalAlpha=1;ctx.fillRect(x+3,y+3,9,9);}],
 [1,17,15,15,fill('#2a0c08',.5)],
]);
PH.show('rail_asp_bruiser');
