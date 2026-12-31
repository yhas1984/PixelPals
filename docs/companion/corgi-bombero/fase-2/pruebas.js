// Comprobaciones de los datos que consume el mismo renderizador que usa el visor.
function validate() {
  const cases=[], seen=new Set(), roots=[];
  let samples=0,held=0,margin=Infinity,gripError=0,minGap=Infinity;
  const check=(result,message)=>{if(!result)throw new Error(message)};
  function signature(s){
    const p=s.pose;
    return [p.sheet.src,p.index,p.k,p.x,p.y,s.dx||0,s.dy||0].join('/');
  }
  for(const [clip,d] of Object.entries(durations)){
    for(const dir of [1,-1]){
      const tracks=[[],[]], seq=[[],[]];
      for(let t=0;t<d;t+=5) {
        const height=[];
        for(const [j,age] of ['bebe','adulto'].entries()) {
          const s=sample(age,clip,t,dir),p=s.pose;
          const dx=s.dx||0,dy=s.dy||0, k=290*(j?1:.73)/256;
          const at=age+' '+clip+' '+dir+' '+t;
          function bounds(l,r,top,bottom) {
            const m=Math.min(300+(dx+l)*k,300-(dx+r)*k,369+(dy+top)*k,95-(dy+bottom)*k);
            check(m>0,'Recorte en '+at);margin=Math.min(margin,m);
          }
          bounds(p.left,p.right,p.top,p.y+p.rect.b*p.scale);
          height.push(-p.top*k);
          check(p.y+p.rect.b*p.scale===0,'Apoyo '+at);
          if(p.name==='M22') check(p.k>0 && p.sheet===sheets[age].base,'Frontal '+at);
          if(clip==='marcha' && t%1600<1040){
            check(p.index===Math.floor((t%1600%520)/130),'Paso '+at);
            check(p.sheet===sheets[age][p.k>0?'marcha-d':'marcha-i'],'Costado '+at);
          }
          if(s.helmet){
            const {hat,hx,hy,angle}=s.helmet;
            for (const x of [hat.left,hat.right]) for(const y of [hat.top,0]){
              const u=hx+Math.cos(angle)*x-Math.sin(angle)*y, v=hy+Math.sin(angle)*x+Math.cos(angle)*y;
              bounds(u,u,v,v);
            }
            if(hy===0) {
              const gap=dir===1 ? hx+hat.left-p.right : p.left-(hx+hat.right);
              minGap=Math.min(gap,minGap);check(gap>0,'Casco '+at);
            }
          }
          if(s.toy){
            const v=s.toy;
            check(v.held===(1040<=t&&t<6840),'Ventana '+at);
            check(v.offering===(t>=3480&&t<5000),'Oferta '+at);
            check(v.offering===(p.name==='M22'&&t>=3000),'Presentación '+at);
            const r=v.width*.55;
            bounds(v.x-r,v.x+r,v.y-r,v.y+r);
            if(v.held) {
              const err=Math.hypot(v.x-p.jaw[0],v.y-p.jaw[1]);
              gripError=Math.max(gripError,err);held++;
              check(err<.01,'Agarre '+at);
            }
            if(t===1040||t===6840){
              const prev=sample(age,clip,t-5,dir);
              check(Math.hypot(prev.toy.x+prev.dx-v.x-dx,prev.toy.y+prev.dy-v.y-dy)<.01,'Contacto '+at);
            }
          }
          seen.add(p.sheet.src+'#'+p.index);
          if(s.helmet)seen.add(s.helmet.hat.sheet.src+'#'+s.helmet.hat.index);
          if(seq[j].at(-1)!==p.name) seq[j].push(p.name);
          tracks[j].push([dx,0,dy]);
          samples++;
        }
        check(height[0]<height[1],'Escala bebé '+clip+' '+t);
      }
      for(const [j,age] of ['bebe','adulto'].entries()){
        const a=sample(age,clip,0,dir),b=sample(age,clip,d,dir);
        const loop=clip!=='hueso';
        if(loop) check(signature(a)===signature(b),'Cierre '+clip);
        if(clip==='giro'){
          check(seq[j].join()==='M0,M20,M21,M22,M21,M20,M0,M20,M21,M22,M21,M20,M0','Giro');
        }
        if(clip==='descanso'){
          check(seq[j].join()==='M0,M15,M16,M17,M18,M19,C16,C17,C18,C19,C18,C17,C16,M19,M18,M17,M16,M15,M0','Descanso');
        }
        tracks[j].push([b.dx||0,0,b.dy||0]);
        const name=clip+'-'+age+(dir>0?'-d':'-i');
        roots.push({name,fps:200,loop,in_place:false,gait:{},height_m:1,unit_scale:1/180,positions:{root:tracks[j]}});
        cases.push({name,poses:seq[j],frames:tracks[j].length-1});
      }
    }
  }
  return {samples,held,gripError,margin,minGap,unique:seen.size,cases,roots};
}

// La plancha aísla los dibujos en su apoyo, sin trasladar la cámara de la escena.
function board(theme){
  const cv=document.createElement('canvas'),c=cv.getContext('2d');
  const sections=[['marcha',[0,130,260,390,1600,1730,1860,1990]],
                  ['giro',[320,400,480,560,640,720,800]],
                  ['descanso',[120,270,440,650,840,1200,1730,2500,3400]],
                  ['hueso',[1160,1460,1640,1800,2320,2680,4120,6800]]];
  cv.width=1960;cv.height=2000;
  c.fillStyle='#0c1527';c.fillRect(0,0,cv.width,cv.height);c.imageSmoothingQuality='high';
  for(const [row,[clip,times]] of sections.entries()) {
    const top=row*500,w=(cv.width-40)/times.length;
    label(c,'0'+(row+1)+'    '+names[clip],24,41+top,25,'#ffcb59');
    label(c,'Corgi Bombero     /     Bebé arriba   ·   Adulto abajo',cv.width-24,41+top,20,'#fff',500,'right');
    for(const [i,t] of times.entries()){
      const x=20+(i+.5)*w;
      box(c,x-w/2+3,top+58,w-6,426,12,colors[theme]);
      for(const [j,age] of ['bebe','adulto'].entries()){
        const s=sample(age,clip,t,1);
        c.save();c.translate(x-(s.helmet?(j?26:19):0),top+(j?421:214));
        const scale=(j?1:.73)*(clip==='descanso'?.635:.91);
        c.scale(scale,scale);actor(c,{...s,dx:0,dy:0});c.restore();
        if(j) label(c,s.pose.name+'  ·  '+(t/1000).toFixed(2).replace('.',',')+' s',x,top+466,18,theme==='noche'?'#dce8f6':'#263753',600,'center');
      }
    }
  }
  return cv.toDataURL('image/png').split(',')[1];
}
