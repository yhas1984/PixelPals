import { pack } from './series.mjs'
import assert from 'node:assert/strict'

// Track cyan near the expected tail, well away from eyes and chest. Ignore the white star.
function locateOrb(data,meta,name) {
  const {w,x,y,side,orb}=meta
  let cx=orb[0]*side,cy=orb[1]*side
  for(const radius of [0.14,0.091,0.082]) {
    let n=0,sx=0,sy=0
    for(let i=0;i<data.length;i+=4) {
      if(data[i+3]<160 || data[i+1]<100 || data[i+2]<100 || data[i]+65>Math.min(data[i+1],data[i+2]))continue
      const px=x+(i/4)%w+0.5, py=y+Math.floor(i/4/w)+0.5
      if((px-cx)**2+(py-cy)**2>(side*radius)**2)continue
      n++;sx+=px;sy+=py
    }
    assert(n>=85,name+' orb: '+n)
    cx=sx/n;cy=sy/n
  }
  meta.orb=[cx,cy].map(v=>+(v/side).toFixed(7))
  const distance=Math.hypot(cx-orb[0]*side,cy-orb[1]*side)
  assert(distance<side*.13,name+' orb shift '+distance)
  return distance.toFixed(2)
}

pack({art:'docs/companion/lumi-del-alba', look:'lumi_del_alba', metric:'orb_shift_px',
  annotate:({data,meta,name})=>meta.orb ? locateOrb(data,meta,name) : ''})
