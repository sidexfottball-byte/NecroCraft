// Metro Clicker roles, painted on the role textures in Blockbench.
const LIME='#e6ff5a',BONE='#ece4c6';
const feet=PH.faces.flatMap(f=>[0,1,2,3,4,5].map(i=>['leg'+i+'_3',f]));
PH.paint('metro_clicker_runner',[
 ['body_1','up',all([at(LIME,.95,3,0,1,12),at(LIME,.95,6,0,1,12)])],
 ['body_1','east',at(LIME,.95,0,1,12,1)],['body_1','west',at(LIME,.95,0,1,12,1)],
 ['body_2','up',frame(LIME,.8)],
 ['head_1','north',all([at('#ffffd0',1,1,1,2,1),at('#ffffd0',1,5,1,2,1)])],
 ...feet.map(([c,f])=>[c,f,fill(LIME,.5)]),
]);
PH.paint('metro_clicker_elder',[
 ['body_1','up',all([at(BONE,.92,0,2,10,2),at(BONE,.92,0,5,10,2),at(BONE,.92,0,8,10,2)])],
 ['body_1','east',all([at(BONE,.9,2,0,1,5),at(BONE,.9,8,0,1,5)])],['body_1','west',all([at(BONE,.9,2,0,1,5),at(BONE,.9,8,0,1,5)])],
 ['body_2','up',frame(BONE,.85)],
 ['head_1','north',all([at('#ff3a2a',1,1,1,2,2),at('#ff3a2a',1,5,1,2,2),at('#ffb090',1,1,1,1,1),at('#ffb090',1,6,1,1,1)])],
 ['head_1','up',at(BONE,.9,3,0,2,6)],
 ...PH.each('top_1',fill(BONE,.55)),...PH.each('jaw_1',fill(BONE,.55)),
 ...feet.map(([c,f])=>[c,f,fill(BONE,.55)]),
]);
