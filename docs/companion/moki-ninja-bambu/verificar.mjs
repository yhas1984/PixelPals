// Desde esta carpeta, ejecutar node verificar.mjs con ImageMagick 7 disponible.
import {execFileSync} from "node:child_process";
import assert from "node:assert/strict";

const poses = ['M0','M5','M10','M14','M17','C19'];
function sheet(file, side) {
  const size = execFileSync("magick", ["identify", "-format", "%wx%h", file], {encoding:"utf8"});
  assert.equal(size, 3*side+"x"+2*side);
  const bytes = execFileSync("magick", [file, "-depth", "8", "RGBA:-"], {maxBuffer: 8e6});
  assert.equal(bytes.length, 24*side*side);
  return (pose,x,y,c=3) => bytes[4*((Math.floor(pose/3)*side+y)*side*3+(pose%3)*side+x)+c];
}

// M14. Centro vertical de la última columna rojiza visible a la derecha del hocico.
function tip(image,side) {
  const pose=poses.indexOf('M14');
  for(let x=511;x>380;x--) {
    const ys=[];
    for(let y=0;y<512;y++) {
      const channel=c=>image(pose,Math.floor((x+.5)*side/512),Math.floor((y+.5)*side/512),c);
      if(channel(3)>120 && channel(0)>1.3*channel(1)) ys.push(y);
    }
    if(ys.length) return [x,(ys[0]+ys.at(-1))/2];
  }
  throw Error("No se encontró la punta de la lengua en M14");
}

// Componentes con conectividad de ocho vecinos. Se trabaja sobre una copia de la máscara.
function components(mask) {
  const size=512, queue=new Uint32Array(mask.length);
  let count=0;
  for(let i=0;i<mask.length;i++) {
    if(!mask[i]) continue;
    count++; mask[i]=0; queue[0]=i;
    let end=1;
    for(let j=0;j<end;j++) {
      const current=queue[j], x=current%size, y=Math.floor(current/size);
      for(let dy=-1;dy<=1;dy++) for(let dx=-1;dx<=1;dx++){
        if(x+dx<0 || x+dx>=size || y+dy<0 || y+dy>=size) continue;
        const adjacent=current+dy*size+dx;
        if(mask[adjacent]) { mask[adjacent]=0; queue[end++]=adjacent; }
      }
    }
  }
  return count;
}

function measure(base, ninja, k) {
  let left=512, top=512, right=0, bottom=0, floor=0, edge=0, intersection=0, union=0;
  const mask=new Uint8Array(512*512);
  for(let y=0;y<512;y++) for(let x=0;x<512;x++) {
    const u=Math.floor((x+.5)*.75), v=Math.floor((y+.5)*.75);
    const old=base(k,u,v)>12, alpha=ninja(k,x,y), active=alpha>12;
    if(old) floor=Math.max(floor,v+1);
    if(active) {
      left=Math.min(left,x); right=Math.max(right,x+1);
      top=Math.min(top,y); bottom=Math.max(bottom,y+1);
      mask[y*512+x]=1;
    }
    if(alpha && (x===0 || y===0 || x===511 || y===511)) edge++;
    if(old && active) intersection++;
    if(old || active) union++;
  }
  return {left,top,right,bottom,floor,edge,regions:components(mask),
    margin:Math.min(left,top,512-right,512-bottom),iou:100*intersection/union};
}

console.log("etapa,pose,x0,y0,x1,y1,margen_px512,borde_con_alfa,regiones,base_inferior_px384,ninja_inferior_px384,desvio_px384,iou_pct");
const sizes=[];
for(const age of ['bebe','adulto']){
  const base=sheet('base-'+age+'.png',384), ninja=sheet('ninja-'+age+'.png',512);
  const [x0,y0]=tip(base,384), [x1,y1]=tip(ninja,512);
  console.error(age, "M14 · punta en celda de 512 px", [x0,y0], "→", [x1,y1]);
  assert(Math.abs(x1-x0)<=2, age+' · alcance horizontal');
  for(const [k,id] of poses.entries()){
    const {left,top,right,bottom,floor,edge,regions,margin,iou}=measure(base,ninja,k);
    const delta=bottom*.75-floor;
    console.log([age,id,left,top,right,bottom,margin,edge,regions,floor,bottom*.75,delta,iou.toFixed(2)].join(','));
    assert.equal(edge,0); assert.equal(regions,1); assert(margin>=8);
    assert(Math.abs(delta)<=2);
    const span=Math.max(right-left,bottom-top);
    if(age==='bebe') sizes[k]=span*.72;
    else assert(sizes[k]<span, id+' · tamaño del bebé');
  }
}
