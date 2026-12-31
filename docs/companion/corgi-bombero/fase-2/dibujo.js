const names = {marcha:'Marcha',giro:'Giro',descanso:'Descanso',hueso:'Juego con el hueso'};
const colors={noche:'#182741',luz:'#fff3df',hogar:'#ffe3bb'};
const canvas=document.querySelector('#prueba');
const g=canvas.getContext('2d',{alpha:false});
const room=new Image();
room.src='../../../../app/src/main/assets/home3d/backdrops/corgi_cozy.webp';
const images=[room];
for(const set of Object.values(sheets)) for(const sheet of Object.values(set)){
  const im=new Image();
  im.src=sheet.src;
  sheet.im=im;
  images.push(im);
}
const ready=Promise.all(images.map(im=>im.decode()));

function box(c,x,y,w,h,r,color){
  c.beginPath();c.roundRect(x,y,w,h,r);c.fillStyle=color;c.fill();
}
function oval(c,x,y,w,h,color) {
  c.beginPath();c.ellipse(x,y,w,h,0,0,Math.PI*2);c.fillStyle=color;c.fill();
}
function label(c,word,x,y,size,color,weight=600,align='left'){
  c.font=weight+' '+size+'px system-ui, sans-serif';c.textAlign=align;
  c.fillStyle=color;c.fillText(word,x,y);
}
function sprite(c,p) {
  const {sheet,rect:r}=p;
  c.save();
  c.translate(p.x,p.y);c.scale(p.k,p.scale);
  c.drawImage(sheet.im,r.x,r.y,r.w,sheet.side,0,0,r.w,sheet.side);
  c.restore();
}

// Curvas, goma central y escotadura del labio de CorgiBonePainter.
const bone=new Path2D('M66 33H190C202 -13 274 9 235 53C274 91 209 131 190 81H66C47 131 -18 91 21 53C-18 9 54 -13 66 33Z');
const grip=new Path2D('M-130 -58H130V58H-130Z M-23 -32Q-21 -9 0 -11Q21 -9 23 -32Z');
const aperture = "M-72 -52H72V52H-72Z ";
const adultLip = new Path2D(aperture+"M-20 -32L-16 -12Q-10 -12 -3 -5Q3 1 9 -3L13 0Q25 1 25 -15L26 -34Z");
const puppyLip = new Path2D(aperture+"M-17 -32L-13 -13Q-7 -6 -2 -5Q9 -5 16 -12L16 -32Z");
function gradient(c,y,y2,colors){
  const grad=c.createLinearGradient(0,y,0,y2);
  colors.forEach((s,i)=>grad.addColorStop(i/(colors.length-1),s));
  return grad;
}
function toy(c,v){
  c.save();
  c.translate(v.x,v.y);
  // En M3 el hocico descansa sobre la parte superior de la goma.
  if(v.low){
    c.scale(v.dir,1);
    c.clip(v.baby?puppyLip:adultLip,"evenodd");
    c.scale(v.dir,1);
  }
  c.rotate(v.angle);c.scale(v.width/256,v.width/256*(1-.16*v.bite));
  if(v.held&&!v.low) c.clip(grip,'evenodd');
  c.translate(-128,-56);
  c.fillStyle=gradient(c,8,106,['#ffefb8','#fffcdb','#ffd68b','#c4753a']);
  c.fill(bone);c.lineJoin='round';c.lineWidth=5;c.strokeStyle='#793e20';c.stroke(bone);
  for(const x of [34,222]){
    oval(c,x-3,21,8,4,'#ffffffe6');oval(c,x-9,61,4.5,3,'#ffffffe6');
    oval(c,x,78,4,4,'#e3874380');oval(c,x+11,72,3,3,'#e3874380');
  }
  box(c,85,30,86,54,9,gradient(c,30,84,['#9af5d9','#33c9bc','#159da4','#135773']));
  c.lineWidth=4;c.strokeStyle='#165465';c.stroke();
  for(const x of [94,104,152,162]){
    box(c,x-2,35,4,44,2,'#004e6480');box(c,x+1,34,4,33,2,'#e2ffeb9d');
  }
  box(c,112,37,32,4,2,'#ffffff99');c.restore();
}

function actor(c,state,markers=false) {
  const {pose:p,helmet:h,toy:v}=state;
  c.save();c.translate(state.dx||0,state.dy||0);
  const mid=(p.left+p.right)/2, w=(p.right-p.left)*.44;
  oval(c,mid,0,w,7,'#431b1816');oval(c,mid,0,w*.78,4,'#38150a25');
  if(v&&!v.held) oval(c,v.x,v.y+23,49,6,'#431b182c');
  if(h) oval(c,h.hx,0,43,5,'#431b1824');
  sprite(c,p);
  if(h){
    c.save();c.translate(h.hx,h.hy);c.rotate(h.angle);sprite(c,h.hat);c.restore();
  }
  if(v) toy(c,v);
  if(markers) {
    c.fillStyle='#ff5a47';c.fillRect(-142,-.7,284,1.4);
    if(p.jaw) {
      const [x,y]=p.jaw;
      c.beginPath();c.arc(x,y,5,0,Math.PI*2);c.strokeStyle='#fff';c.lineWidth=3;c.stroke();
      c.lineWidth=1.5;c.strokeStyle='#d5352d';c.stroke();
    }
  }
  c.restore();
}

function scene(c,age,clip,t,dir,theme,small,markers) {
  const data=sample(age,clip,t,dir), baby=age==='bebe', light=theme!=='noche';
  c.save();
  box(c,0,0,600,464,24,colors[theme]);c.clip();
  if(theme==='hogar'){
    c.drawImage(room,-8,-4,616,468);
    c.fillStyle='#fff2df36';c.fillRect(0,0,600,464);
  } else {
    const grad=c.createRadialGradient(300,215,5,300,215,358);
    grad.addColorStop(0,light?'#fffdf4':'#354d70');
    grad.addColorStop(1,colors[theme]);
    c.fillStyle=grad;c.fillRect(0,0,600,464);
  }
  const size=(small?80*canvas.width/canvas.getBoundingClientRect().width:290)*(baby?.73:1);
  c.save();c.translate(300,small?290:369);c.scale(size/256,size/256);
  actor(c,data,markers);c.restore();
  box(c,22,22,baby?104:124,44,22,'#14223cef');
  label(c,baby?'Bebé':'Adulto',baby?74:84,52,22,'#fff5de',700,'center');
  if(markers){
    const text=data.pose.name + (data.toy?.held?'  ·  agarre':'');
    box(c,195,406,210,40,20,'#14223cef');label(c,text,300,433,20,'#fff',600,'center');
  }
  c.restore();
}
function caption(clip,t){
  if(clip==='marcha')return t%1600<1040?'Cuatro dibujos por ciclo':'Cambio de dirección';
  if(clip==='giro')return 'Siete poses · 80 ms por pose';
  if(clip==='descanso')return t<940?'Se sienta y cabecea':t<1640?'Se quita el casco':
    t<3240?'Se acomoda':t<6740?'Duerme':t<7940?'Se despierta':'Se prepara para salir';
  return t<1040?'Busca el juguete':t<1540?'Lo recoge':t<3480?'Se acerca':
         t<5000?'Te invita a jugar':t<6840?'Vuelve con el hueso':'Lo deja en su sitio';
}
function render(time,{mode='todo',dir=1,theme='luz',small=false,markers=false,stacked=false}={}){
  const [clip,t]=chapter(time,mode);
  const width=stacked?640:1280, height=stacked?1100:680;
  if(canvas.width!==width){canvas.width=width;canvas.height=height}
  g.fillStyle='#0c1527';g.fillRect(0,0,width,height);
  g.imageSmoothingQuality='high';
  if(stacked){
    label(g,names[clip],20,45,36,'#ffcb59',700);
    label(g,caption(clip,t),20,86,25,'#dbe6f8',500);
    ['bebe','adulto'].forEach((age,i)=>{
      g.save();g.translate(20,110+i*478);scene(g,age,clip,t,dir,theme,small,markers);g.restore();
    });
    box(g,20,1074,600,6,3,'#394762');
    box(g,20,1074,Math.max(1,600*t/durations[clip]),6,3,'#ffcb59');
    return;
  }
  label(g,'PIXELPALS    /    CORGI BOMBERO',32,46,19,'#ffcb59',750);
  label(g,names[clip],30,104,44,'#fff8ea',750);
  label(g,caption(clip,t),1247,97,24,'#c7d5e8',500,'right');
  ['bebe','adulto'].forEach((age,i)=>{
    g.save();g.translate(32+i*616,135);scene(g,age,clip,t,dir,theme,small,markers);g.restore();
  });
  const selected=Object.keys(names).indexOf(clip);
  Object.keys(names).forEach((key,i)=>{
    const x=32+i*307, active=i===selected, color=active?'#ffcb59':'#9dafc8';
    box(g,x,619,295,4,2,'#394762');
    if(active) box(g,x,619,Math.max(1,295*t/durations[key]),4,2,color);
    label(g,'0'+(i+1)+'    '+names[key],x,656,20,color,600);
  });
}
