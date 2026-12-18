// Metro Coupler roles, painted on the role textures in Blockbench.
const CYAN='#5fd8ff',STEEL='#c9d6e0',HAZ='#f2c230',DARK='#1a1612';
const hazard=(ctx,x,y,w,h)=>{for(let i=0;i<w;i++)for(let j=0;j<h;j++){ctx.globalAlpha=.92;ctx.fillStyle=((i+j)%4<2)?HAZ:DARK;ctx.fillRect(x+i,y+j,1,1);}};
const chevron=(col)=>(ctx,x,y,w,h)=>{ctx.globalAlpha=1;ctx.fillStyle=col;const cx=Math.floor(w/2);for(let k=0;k<3;k++){ctx.fillRect(x+cx-1-k,y+1+k,1,1);ctx.fillRect(x+cx+k,y+1+k,1,1);}ctx.fillRect(x+cx-1,y+4,2,2);};
PH.paint('metro_coupler_switchman',[
 ['torso_3','north',all([at(CYAN,.85,3,0,2,7),chevron('#ffffff')])],
 ['torso_2','up',frame(CYAN,.8)],
 ['torso_6','north',fill(CYAN,.55)],
 ['head_2','north',at(CYAN,.9,0,0,8,1)],['head_2','up',frame(CYAN,.8)],
 ['head_4','north',fill('#d8f8ff',1)],['head_5','north',fill('#d8f8ff',1)],
 ...PH.each('arm1_3',fill(STEEL,.5)),...PH.each('arm1_4',fill(STEEL,.7)),
 ['hip_2','north',at(CYAN,.8,0,0,10,1)],
]);
PH.paint('metro_coupler_foreman',[
 ['torso_3','north',hazard],['torso_6','north',hazard],['hip_2','north',hazard],
 ['hip_2','east',hazard],['hip_2','west',hazard],
 ...PH.each('head_2',fill(HAZ,.8)),
 ['head_2','up',frame(DARK,.8)],
 ['torso_2','up',all([at(HAZ,.9,0,0,12,2),at(DARK,.7,0,2,12,1)])],
 ['torso_2','north',at(HAZ,.85,0,0,12,1)],
 ['head_4','north',fill('#ff4a2a',1)],['head_5','north',fill('#ff4a2a',1)],
 ...PH.each('arm0_3',fill(HAZ,.35)),...PH.each('arm1_3',fill(HAZ,.35)),
]);
PH.show('metro_coupler_foreman');
