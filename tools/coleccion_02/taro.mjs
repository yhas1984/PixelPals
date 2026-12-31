import { pack } from './series.mjs'
import assert from 'node:assert/strict'

// Ratios in the visible character, excluding the transparent space previously filled by a hat.
// The six care clips refer to the same contact fields as the original Taro renderer.
const contacts = {
  bebe: {
    mouth: [[.74,.52],[.75,.50],[.74,.51],[.74,.52],[.79,.52],[.77,.48],[.75,.44],[.74,.52]],
    paw: [[.82,.82],[.93,.55],[.92,.52],[.92,.54]],
    shell: [[.23,.56],[.23,.54],[.21,.56],[.21,.59],[.22,.58],[.22,.58],[.22,.58],[.22,.58]]
  },
  adulto: {
    mouth: [[.78,.46],[.78,.45],[.78,.46],[.78,.46],[.79,.40],[.79,.40],[.80,.42],[.79,.45]],
    paw: [[.83,.81],[.92,.48],[.93,.43],[.93,.40]],
    shell: [[.22,.44],[.22,.44],[.22,.42],[.22,.44],[.22,.43],[.22,.43],[.22,.43],[.22,.43]]
  }
}

function annotate({data,meta,name,age,key}){
  if(key==='P0')return
  const {w,h,x,side}=meta
  let first=h, last=-1, left=w, right=-1
  for(let i=3;i<data.length;i+=4)if(data[i]>=128){
    const p=(i-3)/4,r=Math.floor(p/w),c=p%w
    first=Math.min(first,r); last=Math.max(last,r)
    left=Math.min(left,c); right=Math.max(right,c)
  }
  assert(first<last && left<right,name)
  // Place the last opaque row on the original floor instead of lifting the body in the padded crop.
  meta.y=meta.ground-last-1
  assert(meta.y>=0 && meta.y+h<=side, name+' floor '+(meta.ground-last-meta.y))
  if(key==='M16'){
    const [px,py]=age==='bebe'?[187,101]:[222,94]
    const [r,g,b,a]=data.subarray(4*(py*w+px),4*(py*w+px)+4)
    assert(a>225 && r>g+25 && r>b+15,name+' missed the mouth')
    meta.puff=[(x+px+.5)/side,(meta.y+py+.5)/side]
    return 'puff:'+meta.puff.map(v=>v.toFixed(4)).join(':')
  }
  if(!key.startsWith('C'))return
  const n=Number(key.slice(1))
  const field=n<4||n>=20?'mouth':n<8?'paw':n<16?'shell':null
  if(!field)return
  const [u,v]=contacts[age][field][n>=20?n-16:n<4?n:n<8?n-4:n-8]
  const px=Math.round(left+u*(right-left)),py=Math.round(first+v*(last-first))
  assert(data[4*(py*w+px)+3]>=192,name+' contact '+field+' '+px+' '+py)
  const point=[(x+px+.5)/side,(meta.y+py+.5)/side]
  meta[field]=point
  return field+':'+point.map(v=>v.toFixed(4)).join(':')
}
pack({art:'docs/companion/taro-cartografo',look:'taro_cartografo',trimHeight:true,annotate})
