// Role cues for the E gate: the clicker runner/elder, switchman/foreman, idol guardian/thrower, young asps.
// Synthesised from nothing: node docs/art/role_sounds.js [path to ffmpeg]
const fs=require('fs'),path=require('path'),os=require('os'),{execFileSync}=require('child_process');
const ffmpeg=process.argv[2]||path.join(process.env.LOCALAPPDATA,'ffmpeg','ffmpeg-9.0.1-essentials_build','bin','ffmpeg.exe');
const out=path.join(__dirname,'..','..','src','main','resources','assets','necrocraft','sounds','roles');
const RATE=44100,TAU=Math.PI*2;let seed=11;
const noise=()=>((seed=(seed*16807)%2147483647)/2147483647)*2-1;
const midi=n=>440*Math.pow(2,(n-69)/12);
function tape(sec){const data=new Float64Array(Math.round(sec*RATE));return{data,seconds:sec,add(at,len,fn){const s=Math.round(at*RATE),c=Math.round(len*RATE);for(let i=0;i<c&&s+i<data.length;i++)data[s+i]+=fn(i/RATE,i);}};}
const lowpass=cut=>{let y=0;const a=1-Math.exp(-TAU*cut/RATE);return x=>(y+=a*(x-y));};
const saw=p=>2*(p-Math.floor(p+.5));
function tick(t,at,gain,cut){const k=lowpass(cut||2500);t.add(at,.07,s=>{const n=noise();return gain*(n-k(n))*Math.exp(-s*80);});}
function sweep(t,at,len,from,to,gain){let low=0,band=0;t.add(at,len,s=>{const f=2*Math.sin(Math.PI*(from*Math.pow(to/from,s/len))/RATE);low+=f*band;const h=noise()-low-.3*band;band+=f*h;return gain*band*Math.sin(Math.PI*Math.min(1,s/len));});}
function boom(t,at,len,pitch,gain){let ph=0;const r=lowpass(220);t.add(at,len,s=>{ph+=pitch*(1+Math.exp(-s*9))/RATE;return gain*Math.exp(-s*4/len)*Math.min(1,s*200)*(Math.sin(TAU*ph)+r(noise())*2.5);});}
function bell(t,at,note,gain,len){const f=midi(note);t.add(at,len,s=>gain*Math.exp(-s*4/len)*Math.min(1,s*400)*(Math.sin(TAU*f*s)+.5*Math.sin(TAU*f*2.76*s)*Math.exp(-s*3)+.25*Math.sin(TAU*f*5.4*s)*Math.exp(-s*6)));}
function clang(t,at,note,gain){bell(t,at,note,gain,.7);bell(t,at,note+7,gain*.6,.5);tick(t,at,gain*.8,1500);}
function growl(t,at,len,hz,gain){let ph=0;const soft=lowpass(700);t.add(at,len,s=>{ph+=(hz+hz*.08*Math.sin(TAU*14*s))/RATE;return gain*Math.min(1,s/.06)*Math.min(1,(len-s)/.2)*soft(saw(ph)+noise()*.45);});}
const E=(sec,fn)=>{const t=tape(sec);fn(t);return t;};
const SOUNDS={
 runner_skitter:()=>E(.45,t=>{for(let i=0;i<7;i++)tick(t,i*.045,.45,4200);sweep(t,0,.3,5000,9000,.18);}),
 elder_rally:()=>E(1.2,t=>{bell(t,0,50,.55,1.1);bell(t,.02,57,.3,1);boom(t,0,.8,70,.35);sweep(t,0,.4,300,1800,.2);}),
 hook_throw:()=>E(.7,t=>{sweep(t,0,.25,700,4800,.35);for(let i=0;i<5;i++)tick(t,.12+i*.05,.35,1800);clang(t,.4,64,.35);}),
 foreman_rally:()=>E(1.3,t=>{clang(t,0,52,.5);clang(t,.35,47,.45);boom(t,.35,.9,58,.4);}),
 idol_guard:()=>E(1.4,t=>{boom(t,0,1.3,38,.7);growl(t,.1,1,48,.25);}),
 idol_throw:()=>E(.9,t=>{sweep(t,0,.22,500,3800,.4);boom(t,.2,.6,52,.7);for(let i=0;i<4;i++)tick(t,.25+i*.05,.3,900);}),
 asp_scout:()=>E(.8,t=>{sweep(t,0,.6,3000,9000,.35);tick(t,.02,.35,3000);}),
 asp_bruiser:()=>E(1,t=>{growl(t,0,.9,52,.55);boom(t,.0,.5,40,.4);}),
};
fs.mkdirSync(out,{recursive:true});
for(const [name,make] of Object.entries(SOUNDS)){
 const t=make();let peak=0;for(const v of t.data)peak=Math.max(peak,Math.abs(v));
 const scale=.89/peak,wav=Buffer.alloc(44+t.data.length*2);
 wav.write('RIFF',0);wav.writeUInt32LE(36+t.data.length*2,4);wav.write('WAVEfmt ',8);wav.writeUInt32LE(16,16);
 wav.writeUInt16LE(1,20);wav.writeUInt16LE(1,22);wav.writeUInt32LE(RATE,24);wav.writeUInt32LE(RATE*2,28);
 wav.writeUInt16LE(2,32);wav.writeUInt16LE(16,34);wav.write('data',36);wav.writeUInt32LE(t.data.length*2,40);
 t.data.forEach((v,i)=>wav.writeInt16LE(Math.round(v*scale*32767),44+i*2));
 const temp=path.join(os.tmpdir(),`necro_role_${name}.wav`);fs.writeFileSync(temp,wav);
 execFileSync(ffmpeg,['-y','-loglevel','error','-i',temp,'-c:a','libvorbis','-q:a','3',path.join(out,name+'.ogg')]);
 fs.unlinkSync(temp);console.log(name,t.seconds.toFixed(1)+'s',fs.statSync(path.join(out,name+'.ogg')).size);
}
