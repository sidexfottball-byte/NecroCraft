// Stone Idol roles (guardian / thrower), painted on the role textures in Blockbench.
let seed=5;const rnd=()=>((seed=(seed*16807)%2147483647)/2147483647);
const blotch=(col,a,n,maxw)=>(ctx,x,y,w,h)=>{ctx.fillStyle=col;ctx.globalAlpha=a;for(let i=0;i<n;i++){const bw=1+Math.floor(rnd()*maxw),bh=1+Math.floor(rnd()*maxw);ctx.fillRect(x+Math.floor(rnd()*w),y+Math.floor(rnd()*h),bw,bh);}};
const crack=(col,a)=>(ctx,x,y,w,h)=>{ctx.fillStyle=col;ctx.globalAlpha=a;let cx=x+Math.floor(rnd()*w),cy=y;while(cy<y+h){ctx.fillRect(cx,cy,1,1);cy++;if(rnd()<.45)cx+=rnd()<.5?-1:1;}};
const MOSS='#5f8a3a',MOSS2='#8fc04f',DARKMOSS='#34501f',DUST='#d8c38f',CRACK='#14110e',EMBER_G='#9dff5a',EMBER_R='#ff7a2a';
const body=['torso_1','shoulder_1','shoulder_2','head_1','crown_1','chin_1','block_1','block_2','palm_1','palm_2','plate_1','plate_2','plate_3','plate_4','rock_1','rock_2','rock_3'];
const faces=(names,fn)=>names.flatMap(n=>PH.faces.map(f=>[n,f,fn]));
PH.paint('stone_idol_guardian',[
 ...faces(body,blotch(MOSS,.7,2,3)),...faces(body,blotch(DARKMOSS,.6,1,2)),
 ['torso_1','up',blotch(MOSS2,.9,9,3)],['shoulder_1','up',blotch(MOSS2,.9,5,2)],['shoulder_2','up',blotch(MOSS2,.9,5,2)],['crown_1','up',fill(MOSS,.8)],['torso_1','north',at(MOSS2,.8,0,0,15,1)],
 ...faces(['ember_1'],fill(EMBER_G,1)),
 ['eye_1','north',fill('#d8ff9a',1)],
]);
seed=9;
PH.paint('stone_idol_thrower',[
 ...faces(body,crack(CRACK,.85)),...faces(body,crack(CRACK,.7)),
 ...faces(body,blotch(DUST,.6,6,3)),
 ['torso_1','north',all([crack(CRACK,.9),crack(CRACK,.9)])],
 ...faces(['chip_1','chip_2','chip_3','chip_4'],fill(DUST,.55)),
 ['torso_1','down',fill(DUST,.7)],['palm_1','down',fill(DUST,.7)],['palm_2','down',fill(DUST,.7)],
 ...faces(['ember_1'],fill(EMBER_R,1)),
]);
PH.show('stone_idol_guardian');

