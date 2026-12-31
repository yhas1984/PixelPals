import { pack } from './series.mjs'
import assert from 'node:assert/strict'

// Measured in the encoded crop. The front pad is lower than the nose and the far hand.
// Tip and retract are inside the pink bulb, not on its barely visible outer contour.
const landmarks={
  bebe: { M8:[190,100], M9:[180,90], M10:[129,78], M11:[113,68], M14:[345,85], M15:[270,69] },
  adulto: { M8:[189,74], M9:[187,67], M10:[138,62], M11:[97,57], M14:[296,64], M15:[296,65] }
}

function annotate({data,meta,key,name,age}) {
  if(key!=='P0'&&!['M8','M9','M10','M11'].includes(key)){
    // Fit narrow bodies to the authored floor after aspect-ratio protection in the encoder.
    let last=meta.h-1
    while(last>0 && !data.subarray(last*meta.w*4,(last+1)*meta.w*4).some((v,i)=>i%4===3 && v>=128))last--
    const delta=meta.ground-last-1-meta.y
    if(delta>1)meta.y+=Math.min(delta,meta.side-meta.h-meta.y)
  }
  const {w,x,y,side}=meta
  const p=landmarks[age][key]
  // Mouth position in the aim and extended frames keeps the jaw stable during the lunge.
  if(key==='M13')meta.snout=(x+(age==='bebe'?213:196))/side
  if(key==='M14')meta.snout=(x+(age==='bebe'?250:211))/side
  if(!p)return
  const pixel=4*(p[0]+p[1]*w)
  const [r,g,b,a]=data.subarray(pixel,pixel+4)
  const tongue=key==='M14'||key==='M15'
  assert(a>225 && (tongue ? r>g+40 && r>b+15 : g>r && g>80),name+' missed contact '+[r,g,b,a])
  const point=[(x+p[0]+.5)/side,(y+p[1]+.5)/side].map(v=>+v.toFixed(7))
  if(tongue)meta[key==='M14'?'tip':'retract']=point
  else meta.pad=point
  return point.map(v=>v.toFixed(4)).join(':')
}
pack({art:'docs/companion/moki-guardabosques',look:'moki_guardabosques',annotate})
