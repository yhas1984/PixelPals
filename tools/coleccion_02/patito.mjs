import { packBanks } from './banks.mjs'
import assert from 'node:assert/strict'

const baby = [[.76,.72],[.73,.85],[.8,.46],[.78,.44],[.89,.5],[.86,.45],[.875,.402],[.88,.458]]
const adult = [[.82,.61],[.76,.955],[.81,.44],[.81,.44],[.81,.35],[.78,.35],[.875,.335],[.88,.35]]
const waves = {}
function position({age,box,side,i,key,src}){
  // Match height when standing. Reserve horizontal room for the side vent, bill and outer feathers.
  if(age==='adult' && key==='C1')return {x:38,y:84,w:178,h:124}
  const motion=key[0]==='M'
  const swimming=motion && i<4
  const walk=motion && (i===8 || i>=10)
  const h=walk?(age==='baby'?166:165):box.h
  const margin=motion?4:8
  const center=walk ? side/2 : box.x+box.w/2
  const w=Math.min(Math.floor(2*Math.min(center-margin,side-margin-center)),
    Math.ceil(h*src.rect.w/src.rect.h),swimming?box.w+6:side)
  const ground=walk?(age==='baby'?179:205):box.y+box.h
  return {x:Math.round(center-w/2),y:ground-h,w,h}
}
function annotate({age,key,i,data,box,side,json}){
  const {x,y,w,h}=box
  if(key[0]==='M'){
    if(i===8||i>=10)assert(Math.abs(y+h-(age==='baby'?179:205))<=2,age+key+' foot')
    if(i>=4)return
    // Find the median of the water band crossing the body. Ignore the checked hood and splashes.
    const rows=[]
    for(let py=y+Math.floor(h*.65);py<y+h;py++){
      for(let px=x+Math.round(w*.22);px<x+w*.78;px++){
        const [r,g,b,a]=data.subarray((py*side+px)*4,(py*side+px+1)*4)
        if(a>75 && b>r+15 && g>r+12 && b>=g-10)rows.push(py)
      }
    }
    assert(rows.length>35,age+key+' missing wave '+rows.length)
    const wake=+((rows[Math.floor(rows.length/2)]+.5)/side).toFixed(5)
    ;(waves[age]??=[]).push(wake)
    return 'wake:'+wake
  }
  const point=([u,v])=>[+((x+w*u)/side).toFixed(5),+((y+h*v)/side).toFixed(5)]
  const anchor=json.anchors[i]
  let note=''
  if(i<4 || i>=20){
    anchor.mouth=point((age==='baby'?baby:adult)[i<4?i:i-16])
    if(i===1)assert(anchor.mouth[1]>.8,age+' feeding pose above seeds')
    note='mouth:'+anchor.mouth.join(':')
  }else if(i>=8&&i<12){
    anchor.head=point([.57,i===10?.23:.20])
    note='head:'+anchor.head.join(':')
  }else if(i>=12&&i<16){
    anchor.body=point([.42,.66])
    note='body:'+anchor.body.join(':')
  }
  if(note){
    const [u,v]=anchor[note.split(':')[0]]
    assert(data[(Math.floor(v*side)*side+Math.floor(u*side))*4+3]>180,age+key+' '+note)
  }
  return note
}
packBanks({art:'docs/companion/patito-de-lluvia',look:'patito_de_lluvia',banks:[
  {id:'M',name:'patito_motion_v2',filename:'lluvia_patito_motion_v2.webp'},
  {id:'C',name:'care_v1',filename:'lluvia_care_v1.webp'}],
  portrait:{size:384,key:'M8',file:'evolution.webp'},position,annotate})
console.log(waves)
