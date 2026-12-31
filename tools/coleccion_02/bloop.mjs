import { packBanks } from './banks.mjs'
import assert from 'node:assert/strict'

// Fixed floating camera for expressions, separate rest baselines. Leave the curl and hem visible.
function position({age,side,i,key,src}){
  const baby=age==='baby'
  const motion=key[0]==='M'
  let center=side/2
  let ground=baby?149:173
  let h=baby?130:153
  if(motion){
    if(i===5)center-=baby?9:5
    if(i===6){h=baby?146:168;ground+=9}
    if(i===9){h=baby?126:125;ground-=baby?2:17;center+=baby?9:8}
    if(i===7||i>=10){
      ground=baby?153:174
      h=(baby?[128,0,0,130,124]:[136,0,0,144,125])[i-7]
    }
  }else{
    h=baby?126:163
    ground=baby?149:193
    if(i===17)h-=8
    if(i===18||i===19)h=baby?101:118
    if(i===5)center+=baby?4:1
  }
  const w=Math.min(Math.floor(2*Math.min(center-5,side-5-center)),Math.ceil(h*src.rect.w/src.rect.h))
  return {x:Math.round(center-w/2),y:ground-h,w,h}
}
// Midpoint between the eyes on frames that can enter the lantern, local pixels.
const eyes={
  baby:[[90,75],[95,74],[87,71],[95,78],[85,78],[91,72],[91,67]],
  adult:[[101,63],[95,59],[96,60],[95,62],[92,68],[94,60],[92,57]]
}
const mouths={
  baby:[[89,92],[93,81],[89,86],[84,86],[81,87],[82,88],[81,87],[84,88]],
  adult:[[99,82],[97,81],[96,76],[99,80],[94,82],[93,79],[94,80],[93,83]]
}
const optics={}
function annotate({age,key,i,data,box,side,json}){
  const baby=age==='baby'
  const {h}=box
  if(key[0]==='M'){
    if(i<=5||i===8)assert(Math.abs(h-(baby?128:151))<4,age+key+' height '+h)
    if(i>=7)return
    const point=eyes[age][i]
    assert(data[(point[1]*side+point[0])*4+3]>218)
    const scaled=point.map(x=>Math.round(x/side*192))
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
    point=baby?[81,55]:[101,50]
  }else if(i>=4&&i<8||i>=12&&i<16){
    anchor='body'
    point=baby?[79,108]:[94,119]
  }else return
  const [x,y]=point
  assert(data[(y*side+x)*4+3]>206,age+key+' '+anchor)
  a[anchor]=point.map(v=>+(v/side).toFixed(6))
  return anchor+':'+a[anchor].join(':')
}
packBanks({art:'docs/companion/bloop-heladero',look:'bloop_heladero',banks:[
  {id:'M',name:'bloop_motion_v2',filename:'heladero_motion_v2.webp'},
  {id:'C',name:'care_v1',filename:'heladero_care_v1.webp'}],
  portrait:{size:384,key:'M0',file:'evolution.webp'},position,annotate})
console.log(optics)
