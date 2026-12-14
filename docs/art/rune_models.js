// Run with Node (no packages). One atlas sprite per relic; shared Java and
// Blockbench mesh. Glyphs are authored at slot resolution; 2x bevels for hand view.
const fs=require('fs'), path=require('path'), zlib=require('zlib'), crypto=require('crypto');
const root=path.resolve(__dirname,'../..'), art=path.join(root,'src/main/resources/assets/necrocraft');
const uid=s=>crypto.createHash('sha256').update(s).digest('hex').slice(0,32).replace(/(.{8})(....)(....)(....)(.*)/,'$1-$2-$3-$4-$5');
const u32=n=>{const b=Buffer.alloc(4);b.writeUInt32BE(n>>>0);return b;};
function chunk(tag,data){
  const payload=Buffer.concat([Buffer.from(tag),data]); let crc=-1;
  for(const byte of payload){crc^=byte;for(let i=0;i<8;i++)crc=(crc>>>1)^((crc&1)?0xedb88320:0);}
  return Buffer.concat([u32(data.length),payload,u32(~crc)]);
}
function png(rows){
  const data=Buffer.from(rows.flatMap(r=>[0,...r.flat()]));
  return Buffer.concat([Buffer.from('89504e470d0a1a0a','hex'),
    chunk('IHDR',Buffer.concat([u32(32),u32(32),Buffer.from([8,6,0,0,0])])),
    chunk('IDAT',zlib.deflateSync(data,{level:9})),chunk('IEND',Buffer.alloc(0))]);
}
// Half-width profile, light, secondary, glyph at 10x10, top first.
const runes={
 recovery:['0245577777755420','55fabc','02857d',[
  '....##....','...####...','...####...','.########.','##########','##########','.########.','...####...','...####...','....##....']],
 shadow:['0134656776564310','c481ff','6537dd',[
  '...####...','..######..','.##....##.','##......##','##.#..#.##','##......##','.#..##..#.','..##..##..','...#..#...','....##....']],

 might:['0355667777665540','ff9734','fa4323',[
 '....##....','...####...','...####...','...####...','...####...','....##....','.########.','.#..##..#.','....##....','...####...']],
 life:['0245667777665420','5afa73','12977f',[
 '..........','.###..###.','##.#######','##..######','##########','.########.','..######..','...####...','....##....','..........']],
 wind:['0035666777765430','54fff1','228fdf',[
 '.....###..','....#..##.','.......##.','..######..','..........','########..','........##','...#######','..##......','...##.....']],
 guard:['0467777777665431','ffdc53','e38721',[
 '....##....','.########.','.##....##.','.##.##.##.','.##.##.##.','.##....##.','..##..##..','...####...','....##....','..........']],
 blood:['0123456677776542','ff344e','a60843',[
 '....##....','....##....','...####...','...####...','..######..','.##..####.','.##..####.','.###.####.','..######..','...####...']],
 mana:['0134566776654310','558aff','403add',[
 '....##....','...####...','..##..##..','.##....##.','##..##..##','##..##..##','.##....##.','..##..##..','...####...','....##....']],
 thunder:['0366556777654430','cc83ff','7031dc',[
 '.....####.','....####..','...####...','..####....','.########.','.########.','....####..','...####...','..###.....','.##.......']],
 frost:['0125665775665210','aeeaff','3ea7ff',[
 '....##....','.#..##..#.','..##..##..','..######..','##..##..##','##..##..##','..######..','..##..##..','.#..##..#.','....##....']],
 flame:['0124355677776540','ff6518','da1632',[
 '....##....','....###...','...####...','.#.#####..','.#######.#','##########','####..####','.##....##.','..#..#.#..','....##....']],
 thorns:['0246657777566420','b3f535','438823',[
 '....##....','.#..##..#.','.##.##.##.','.########.','..######..','....##....','.##.##.##.','..######..','....##....','....##....']],
 leap:['0134566776656640','f2f1ff','9197cf',[
 '....##....','...####...','..######..','.###..###.','.##....##.','....##....','...####...','..######..','.###..###.','.##....##.']],
 night:['0345667777776540','a78bff','5033db',[
 '...###....','..###.....','.###...#..','###...###.','###....#..','###.......','.###....#.','.########.','..######..','....##....']],
 phoenix:['0367766666554321','ffba28','ff4521',[
 '#........#','##..##..##','###..#.###','#.######.#','.##.##.##.','..######..','....##....','...####...','..##..##..','....##....']],
 greed:['0045777777775400','32ef99','008e85',[
 '..........','..######..','.##.##.##.','##..##..##','##########','.##.##.##.','..##..##..','...####...','....##....','..........']]
};
const rgb=hex=>[0,2,4].map(i=>parseInt(hex.slice(i,i+2),16));
const mix=(a,b,t)=>a.map((v,i)=>Math.round(v+(b[i]-v)*t));
const ink=rgb('100f21'), white=rgb('ffffec');
const display={
 gui:{rotation:[0,180,0]}, ground:{translation:[0,2,0],scale:[.5,.5,.5]}, fixed:{scale:[.8,.8,.8]}
};
for(const side of ['left','right']){
 display['thirdperson_'+side+'hand']={translation:[0,2,1],scale:[.45,.45,.45]};
 display['firstperson_'+side+'hand']={rotation:[0,25,0],translation:[1,3,0],scale:[.55,.55,.55]};
}
for(const [kind,[profile,light,secondary,glyph]] of Object.entries(runes)){
 const name='rune_'+kind, c=rgb(light), d=rgb(secondary);
 const inside=(x,y)=>Math.abs(x-15.5)<2*Number(profile[Math.floor(y/2)]);
 const lit=(x,y)=>glyph[Math.floor(y/2)-3]?.[Math.floor(x/2)-3]==='#'&&inside(x,y);
 const brass=['might','guard','blood','flame','phoenix','greed'].includes(kind);
 const metal=rgb(brass?'db9140':'8594b7'), glint=rgb(brass?'ffebb2':'e0f6ff');
 function pixel(x,y){
   if(!inside(x,y))return [0,0,0,0];
   const edge=(skip)=>!inside(x-skip,y)||!inside(x,y-skip)||!inside(x+skip,y)||!inside(x,y+skip);
   const top=!inside(x-2,y)||!inside(x,y-2);
   const facet=(x+y)%11<4, cap=Math.abs(x-15.5)<2;
   let a=mix(ink,d,(32-y+x%4)/180);
   if(edge(1))a=ink;
   else if(edge(3)){
     a=top?mix(metal,glint,facet?.84:.35):mix(ink,metal,facet?.66:.43);
     if(cap||y===15||y===16)a=top?mix(c,white,.54):c;
   } else if(edge(4))a=ink;
   else if(edge(5))a=mix(ink,d,.42);
   if(lit(x,y)){
     a=mix(c,d,y/55);
     if(!lit(x,y-1)||!lit(x-1,y))a=mix(c,white,.61);
     else if(!lit(x,y+1))a=mix(c,d,.77);
   } else if(!edge(2)){
     for(const i of [3,2,1])if(lit(x-i,y)||lit(x+i,y)||lit(x,y-i)||lit(x,y+i))a=mix(ink,d,.55/i);
   }
   return [...a,255];
 }
 const rows=Array.from({length:32},(_,y)=>Array.from({length:32},(_,x)=>pixel(x,y)));
 const bytes=png(rows), elements=[];
 // Geometry is built only over opaque pixels. Each face samples its own exact
 // front region (same reading direction on both sides); the edge samples the rim.
 function slab(x,y,w,h,z1,z2,emboss){
   const f={},u=[x,y,x+w,y+h];
   for(const side of ['north','south','west','east','up','down']){
     if(emboss&&(side===(z1<8?'south':'north')))continue;
     const uv=side==='north'||side==='south'?u:emboss?[x,y,x+1,y+1]:[8-profile[y]+.5,y,8-profile[y]+1.5,y+1];
     f[side]={texture:'#relic',uv};
   }
   elements.push({from:[x,16-y-h,z1],to:[x+w,16-y,z2],shade:!emboss,faces:f});
 }
 for(let y=0;y<16;){
   const width=+profile[y];let end=y+1;
   while(end<16&&profile[end]===profile[y])end++;
   if(width)slab(8-width,y,width*2,end-y,6.75,9.25,false);
   y=end;
 }
 // Embossed runes: the back needs a mirrored position, not a mirrored inscription.
 for(let y=3;y<13;y++)for(let x=3;x<13;){
   if(!lit(2*x,2*y)){x++;continue;}
   let end=x+1;while(lit(2*end,2*y))end++;
   slab(x,y,end-x,1,9.25,9.68,true);
   const front=elements[elements.length-1];
   slab(16-end,y,end-x,1,6.32,6.75,true);
   const back=elements[elements.length-1];
   back.faces.north.uv=front.faces.south.uv;
   for(const s of ['up','down','east','west'])back.faces[s].uv=front.faces[s].uv;
   x=end;
 }
 const texture='necrocraft:items/'+name;
 fs.writeFileSync(path.join(art,'textures/items',name+'.png'),bytes);
 fs.writeFileSync(path.join(art,'models/item',name+'.json'),JSON.stringify({
  ambientocclusion:false,textures:{particle:texture,relic:texture},display,elements
 })+'\n');
 const cubes=elements.map((e,i)=>{
   const faces={};
   for(const s of ['north','south','west','east','up','down']){
     faces[s]=e.faces[s]?{texture:0,uv:e.faces[s].uv.map(v=>v*2)}:{texture:null,uv:[0,0,0,0]};
   }
   return {...e,name:(e.shade?'Seal':'Inscription')+' '+i,uuid:uid(name+i),type:'cube',box_uv:false,origin:[8,8,8],faces};
 });
 fs.writeFileSync(path.join(root,'models/blockbench',name+'.bbmodel'),JSON.stringify({
  meta:{format_version:'4.10',model_format:'java_block',box_uv:false},name,
  resolution:{width:32,height:32},elements:cubes,outliner:cubes.map(e=>e.uuid),display,
  textures:[{name:name+'.png',folder:'items',namespace:'necrocraft',id:'0',uuid:uid(name),
   mode:'bitmap',source:'data:image/png;base64,'+bytes.toString('base64')}]
 })+'\n');
}
