// Shared helpers for painting the E-gate role textures inside Blockbench (run in the page after the project is loaded).
window.PH={
 tex(name){return Texture.all.find(t=>t.name===name+'.png');},
 cube(n){return Cube.all.find(c=>c.name===n);},
 rectOf(cube,face){const u=cube.faces[face].uv;return {x:Math.min(u[0],u[2]),y:Math.min(u[1],u[3]),w:Math.abs(u[2]-u[0]),h:Math.abs(u[3]-u[1])};},
 paint(name,ops){const t=this.tex(name);
  t.edit(canvas=>{const ctx=canvas.getContext('2d');
   for(const [cn,face,fn] of ops){const c=this.cube(cn);if(!c){console.warn('no cube',cn);continue;}const r=this.rectOf(c,face);
    ctx.save();ctx.beginPath();ctx.rect(r.x,r.y,r.w,r.h);ctx.clip();fn(ctx,r.x,r.y,r.w,r.h);ctx.restore();}
  },{method:'canvas',no_undo:true});},
 show(name){const t=this.tex(name);Cube.all.forEach(c=>c.applyTexture(t,true));},
 take(names){const files=names.map(n=>({name:n+'.png',data:this.tex(n).getDataURL()}));
  location.href='http://127.0.0.1:8799/take#'+encodeURIComponent(JSON.stringify({files}));},
 // all six faces of the cubes whose names start with a prefix
 faces:['north','south','east','west','up','down'],
 each(prefix,fn){return PH.faces.flatMap(f=>Cube.all.filter(c=>c.name.startsWith(prefix)).map(c=>[c.name,f,fn]));},
};
window.fill=(col,a)=>(ctx,x,y,w,h)=>{ctx.globalAlpha=a;ctx.fillStyle=col;ctx.fillRect(x,y,w,h);};
window.at=(col,a,dx,dy,dw,dh)=>(ctx,x,y,w,h)=>{ctx.globalAlpha=a;ctx.fillStyle=col;ctx.fillRect(x+dx,y+dy,dw,dh);};
window.all=(arr)=>(ctx,x,y,w,h)=>arr.forEach(f=>f(ctx,x,y,w,h));
window.frame=(col,a)=>all([at(col,a,0,0,999,1),(ctx,x,y,w,h)=>{ctx.globalAlpha=a;ctx.fillStyle=col;ctx.fillRect(x,y+h-1,w,1);ctx.fillRect(x,y,1,h);ctx.fillRect(x+w-1,y,1,h);}]);
