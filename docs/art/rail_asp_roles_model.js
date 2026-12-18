const fs=require('fs'),path=require('path'),crypto=require('crypto');
const base=process.argv[2];
const j=JSON.parse(fs.readFileSync(path.join(base,'src/main/resources/assets/necrocraft/models/entity/rail_asp.bbmodel'),'utf8'));
const tex=path.join(base,'src/main/resources/assets/necrocraft/textures/entity');
const t0=j.textures[0];
j.textures=[t0];
['rail_asp_scout','rail_asp_bruiser'].forEach((n,i)=>{
  const t=JSON.parse(JSON.stringify(t0));t.name=n+'.png';t.id=String(i+1);t.uuid=crypto.randomUUID();
  t.source='data:image/png;base64,'+fs.readFileSync(path.join(tex,n+'.png')).toString('base64');t.path='';
  j.textures.push(t);
});
j.name='rail_asp_roles';
fs.writeFileSync(path.join(base,'models','blockbench','rail_asp_roles.bbmodel'),JSON.stringify(j));
console.log('ok',j.textures.map(t=>t.name+' '+t.width+'x'+t.height));
