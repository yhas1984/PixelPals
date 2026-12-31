// Cámara local de 256 unidades, origen en el suelo. La imagen y su mandíbula
// comparten pivote, escala y sentido. Las coordenadas de boca están en el PNG.
const durations = {marcha: 3200, giro: 2400, descanso: 8880, hueso: 7500};
const total = Object.values(durations).reduce((a,b) => a+b);
const clamp = x => Math.min(1,Math.max(0,x));
function ease(x) {
  x=clamp(x);
  return x*x*x*(x*(6*x-15)+10);
}
const pulse = x => x<=0 || x>=1 ? 0 : Math.sin(Math.PI*x);

function drawData(age, source, index, name, scale, mirror, origin, anchor, offset=0) {
  const sheet = sheets[age][source] || sheets.comun[source];
  const rect = sheet.cells[index], k = mirror ? -scale : scale;
  const x = offset - origin * k, y = -rect.b * scale;
  const jaw = anchor && [x+k*anchor[0], y+scale*anchor[1]];
  return {sheet, rect, index, name, k, scale, x, y, jaw,
          left:x+k*(mirror?rect.r:rect.l), right:x+k*(mirror?rect.l:rect.r),
          top:y+scale*rect.t};
}

// El frontal de referencia nunca se invierte. Los dos M21 ya están orientados.
function turn(age, step, dir) {
  const baby = age==='bebe', i = dir===1 ? step : 6-step;
  const left = i>3, p = Math.min(i,6-i);
  const target = (baby?[46,32,16,0]:[56,38,18,0])[p] * (left?-1:1);
  if(p===2) {
    const idx = (baby?2:0)+(left?1:0);
    const mouth = [[394,320],[252,320],[405,301],[242,302]][idx];
    return drawData(age,'frente',idx,'M21',baby?.331:.313,false,mouth[0],mouth,target);
  }
  const mouth = (baby?[[344,285],[313,302],[260,296]]:[[356,281],[299,289],[224,283]])[p===3?2:p];
  return drawData(age,left?'giro-i':'base',p===3?2:p,['M0','M20','','M22'][p],
                  baby?.478:.466,left,mouth[0],mouth,target);
}

function stride(age, index, dir) {
  const baby = age==='bebe';
  const mouth = (baby?[[454,311],[440,310],[458,313],[442,312]]:
                     [[501,305],[461,305],[505,279],[462,279]])[index];
  // Una misma cámara para todo el ciclo. Los cambios de altura son los dibujados.
  const scale = (baby?.421:.510)*.996*.84;
  return drawData(age,dir===1?'marcha-d':'marcha-i',index,'M'+(10+index),scale,
                  dir<0,mouth[0],mouth,dir*(baby?49:66));
}

function bend(age, dir, low) {
  const baby = age==='bebe', left = dir<0;
  if(low) {
    const mouth = baby?[378,385]:[left?366:374,376];
    return drawData(age,'gestos',left?4:3,'M3',baby?.419:.448,left,mouth[0],mouth,dir*(baby?50:60));
  }
  const mouth = left ? (baby?[494,419]:[530,428]) : (baby?[370,342]:[358,374]);
  const scale = left?(baby?.310:.304):(baby?.462:.446);
  return drawData(age,left?'reverso':'gestos',left?(baby?2:0):2,'M2',scale,left,
                  mouth[0],mouth,dir*(baby?51:59));
}

function rest(age, t, dir) {
  const baby = age==='bebe', left=dir<0;
  const side = left?'reposo-i':'reposo-d';
  const u = Math.min(t, durations.descanso-t);
  if(u<100) return {pose:turn(age,0,dir)};
  // Colocar los pies de delante en la misma marca mientras baja la grupa.
  const index = u<250?0:u<420?1:u<620?2:u<760?3:u<940?4:
    t<1640?5:t<2440?6:t<3240?7:t<6740?8:t<7140?7:t<7540?6:5;
  const toe = (baby?[247,212,205,244,227,212,224,202,192]:
                     [248,253,232,265,251,232,246,222,212])[index];
  const x = (baby?[12,12,12,12,12,12,6,0,-8]:[12,12,12,12,12,12,4,0,-8])[index];
  const pose = drawData(age,side,index,index<5?'M'+(15+index):'C'+(11+index),
                        .96*(baby?.494:.497),left,toe,null,x*dir);
  if(index<5) return {pose};
  const source = left?'reverso':'gestos', idx = left?(baby?3:1):5;
  const r = (left?sheets.comun:sheets[age])[source].cells[idx];
  const scale=(baby?99:94)/(r.r-r.l);
  const hat = drawData(age,source,idx,'casco',scale,left,(r.r+r.l)/2);
  // Tras el cabeceo, el casco se mueve como una pieza rígida. Un solo rebote.
  const flight=clamp((u-940)/495), bounce=pulse((u-1435)/145);
  const hx=dir*(23+121*(1-(1-flight)**2));
  const hy=-128*(1-flight*flight)-51*pulse(flight)-7*bounce;
  return {pose,helmet:{hat,hx,hy,angle:dir*(-.15*(1-flight)+.29*pulse(flight)-.04*bounce)}};
}

function fetchToy(age,t,dir) {
  const outward=ease((t-2100)/1140), backward=ease((t-5240)/1140);
  const travel=outward-backward, walk=182, depth=36;
  const phase = Math.hypot(walk,depth)*(t<5000?outward:backward)/(.44*256);
  const i = Math.floor(phase*4)%4;
  const pickup = bend(age,dir,true);
  let pose;
  if(t<240) pose=bend(age,dir,false);
  else if(t<1420) pose=pickup;
  else if(t<1540) pose=bend(age,dir,false);
  else if(t<2100) pose=turn(age,Math.floor((t-1540)/80),dir);
  else if(t<3240) pose=stride(age,i,-dir);
  else if(t<3480) pose=turn(age,Math.floor((t-3240)/80),-dir);
  else if(t<5000) pose=turn(age,3,dir);
  else if(t<5240) pose=turn(age,4+Math.floor((t-5000)/80),-dir);
  else if(t<6380) pose=stride(age,i,dir);
  else if(t<6540) pose=bend(age,dir,false);
  else if(t<7180) pose=pickup;
  else if(t<7390) pose=bend(age,dir,false);
  else pose=turn(age,0,dir);
  const held=t>=1040 && t<6840, offering=t>=3480 && t<5000;
  const tilt = t<1540 ? 12*dir*(1-ease((t-1040)/500)) :
    t>=6380 ? 12*dir*ease((t-6380)/460) :
    offering ? 8*Math.sin((t-3480)*.006)*pulse((t-3480)/1520) : 3*Math.sin(t*.011);
  const bite = pulse((t-1040)/240)+.65*pulse((t-1290)/180);
  const [x,y]=(held?pose:pickup).jaw;
  return {pose, dx:dir*(walk/2-walk*travel), dy:depth*(travel-.5),
          toy:{x,y,low:pose.name==="M3",baby:age==="bebe",dir,width:age==='bebe'?106.4:107.7,angle:tilt*Math.PI/180,bite,held,offering}};
}

function sample(age,clip,t,dir=1) {
  if(clip==='descanso') return rest(age,t,dir);
  if(clip==='hueso') return fetchToy(age,t,dir);
  const walk=clip==='marcha';
  const length=durations[clip]/2, u=t%length, sign=t>=length&&t<length*2?-dir:dir;
  if(!walk) {
    const segment=Math.min(6,Math.max(0,Math.floor((u-320)/80)));
    return {pose:turn(age,segment,sign)};
  }
  const i=Math.floor(u/130);
  const pose=u<1040 ? stride(age,i%4,sign) : turn(age,Math.floor((u-1040)/80),sign);
  return {pose,dx:sign*.44*256*(2*clamp(u/1040)-1)};
}
function chapter(t,mode) {
  if(mode!=='todo') return [mode,t%durations[mode]];
  t%=total;
  for(const [name,d] of Object.entries(durations)){
    if(t<d) return [name,t];
    t-=d;
  }
}
