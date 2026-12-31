import { packBanks } from './banks.mjs'
import assert from 'node:assert/strict'

// Fixed hover camera. Preserve wing clearance and leave room for the articulated wrist.
function position({age,key,i,side,src}){
  const baby=age==='baby'
  const motion=key[0]==='M'
  let ground=motion ? side-10 : Math.round(.93*side)
  let h=motion ? side-20 : ground-10
  if(motion){
    if(i===3)h-=baby?4:6
    if(i===6){h-=24;ground-=12}
    if(i===14){h-=14;ground-=7}
  }else if(i>=16){
    h-=(baby?[12,31,24,44,10,10,10,10]:[20,40,39,69,19,19,19,19])[i-16]
  }
  const w=Math.min(side-12,Math.ceil(h*src.rect.w/src.rect.h))
  return {x:Math.round((side-w)/2),y:ground-h,w,h}
}
// The generated light at the centre of each upright ring used to bake in a white patch.
// Key out only neutral highlights inside the ellipse. Keep the amber rim, hair and wings.
function prepare({key,frame,side}){
  if(!key.startsWith('M'))return
  const i=+key.slice(1)
  const center=([4,5,7].includes(i) ? .62 : i===6 ? .555 : .5)*side
  const start=Math.floor(center-side*.105)
  // Limit the key to the top of the curls. Handle both atlas sizes and the 320px portrait.
  let top=side
  for(let x=start;x<center+side*.105;x++){
    for(let y=0;y<top;y++)if(frame[4*(y*side+x)+3]>150)top=y
  }
  for(let x=start;x<center+side*.105;x++){
    for(let y=top+Math.round(.017*side);y<top+.06*side;y++){
      const p=4*(y*side+x)
      const gold=frame[p]-frame[p+2]
      if(frame[p+2]>130 && gold<98){
        const hair=Math.min(1,Math.max(0,((y-top)/side-.051)*110))
        frame[p+3]=Math.round(frame[p+3]*Math.max(hair,(gold-66)/32))
      }
    }
  }
}

const eyes={
  baby:[[89,63],[89,64],[89,62],[90,69],[122,64],[127,65],[114,70],[122,65],
    [89,61],[95,61],[89,61],[90,65],[90,62]],
  adult:[[96,59],[96,59],[96,59],[100,67],[132,62],[141,63],[120,73],[138,64],
    [96,59],[102,59],[96,59],[98,63],[97,59]]
}
const mouths={
  baby:[[106,100],[106,93],[99,83],[95,80],[86,85],[95,82],[89,83],[85,87]],
  adult:[[122,111],[121,108],[109,96],[112,97],[100,89],[106,86],[100,90],[100,88]]
}
const optics={}
function annotate({age,key,i,data,box,side,json}){
  const baby=age==='baby'
  if(key[0]==='M'){
    if(i>12)return
    const [x,y]=eyes[age][i]
    assert(data[(y*side+x)*4+3]>215,age+key+' eye centre')
    const scaled=[x,y].map(v=>Math.round(v/side*192))
    ;(optics[age]??=[]).push(...scaled)
    return 'eyes@192:'+scaled.join(':')
  }
  const a=json.anchors[i]
  let anchor,point
  if(i<4||i>=20){
    anchor='mouth'
    point=mouths[age][i<4?i:i-16]
  }else if(i>=8&&i<12){
    anchor='head'
    point=baby?[80,49]:[96,42]
  }else if(i>=4&&i<8||i>=12&&i<16){
    anchor='body'
    point=baby?[80,100]:[96,105]
  }else return
  const [x,y]=point
  assert(data[(y*side+x)*4+3]>206,age+key+' '+anchor)
  a[anchor]=point.map(v=>+(v/side).toFixed(6))
  return anchor+':'+a[anchor].join(':')
}
packBanks({art:'docs/companion/angel-director-de-orquesta',look:'angel_director',banks:[
  {id:'M',name:'motion',filename:'motion.webp'},
  {id:'C',name:'care_v1',filename:'care_v1.webp'}],
  portrait:{size:320,key:'M0',file:'portrait.webp'},position,annotate,prepare})
console.log(optics)
