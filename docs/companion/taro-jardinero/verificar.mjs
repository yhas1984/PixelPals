// Desde esta carpeta, ejecutar node verificar.mjs con ImageMagick 7 disponible.
import {execFileSync} from "node:child_process";
import assert from "node:assert/strict";

const poses = ['M24','M4','M25','M19','M21','M33'];
function sheet(file, side) {
  const size = execFileSync("magick", ["identify", "-format", "%wx%h", file], {encoding:"utf8"});
  assert.equal(size, 3*side+"x"+2*side);
  const bytes = execFileSync("magick", [file, "-depth", "8", "RGBA:-"], {maxBuffer: 8e6});
  assert.equal(bytes.length, 24*side*side);
  return (pose,x,y,c=3) => bytes[4*((Math.floor(pose/3)*side+y)*side*3+(pose%3)*side+x)+c];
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

function measure(base, jardinero, k) {
  let left=512, top=512, right=0, bottom=0, floor=0, edge=0, intersection=0, union=0;
  const mask=new Uint8Array(512*512);
  for(let y=0;y<512;y++) for(let x=0;x<512;x++) {
    const u=Math.floor((x+.5)*.75), v=Math.floor((y+.5)*.75);
    const old=base(k,u,v)>12, alpha=jardinero(k,x,y), active=alpha>12;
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

console.log("etapa,pose,x0,y0,x1,y1,margen_px512,borde_con_alfa,regiones,base_inferior_px384,jardinero_inferior_px384,desvio_px384,iou_pct");
const sizes=[];
for(const age of ['bebe','adulto']){
  const base=sheet('base-'+age+'.png',384), jardinero=sheet('jardinero-'+age+'.png',512);
  for(const [k,id] of poses.entries()){
    const {left,top,right,bottom,floor,edge,regions,margin,iou}=measure(base,jardinero,k);
    const delta=bottom*.75-floor;
    console.log([age,id,left,top,right,bottom,margin,edge,regions,floor,bottom*.75,delta,iou.toFixed(2)].join(','));
    assert.equal(edge,0); assert.equal(regions,1); assert(margin>=8);
    assert(Math.abs(delta)<=.5);
    if(age==='bebe') sizes[k]=[(right-left)*.74,(bottom-top)*.74];
    else {
      assert(sizes[k][0]<right-left, id+' · anchura del bebé');
      assert(sizes[k][1]<bottom-top, id+' · altura del bebé');
    }
  }
}
