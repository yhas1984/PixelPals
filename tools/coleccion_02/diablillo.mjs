import { packBanks } from './banks.mjs'
import assert from 'node:assert/strict'

// Frame pairs 0/1 and 2/3 must keep the same apparent body mass through each wingbeat.
function position({age,key,i,side,src}){
  const baby=age==='baby'
  const motion=key[0]==='M'
  let ground=motion ? side-11 : Math.round(.93*side)
  let center=side/2
  let h=motion ? side-22 : ground-10
  if(motion){
    if(i<=1)h=baby?145:168
    if(i===2||i===3)h=baby?144:168
    if(i===2)center+=baby?9:4
    if(i===5)h-=7
    if(i>=7){
      h=baby?139:163
      if(i!==8)center+=baby?17:19
    }
  }else if(i>=16&&i<=19){
    h-=(baby?[0,34,41,44]:[0,34,42,49])[i-16]
  }else if(i===4||i===5||i===7)h-=baby?[19,11,0,10][i-4]:5
  const w=Math.min(side-10-Math.abs(center-side/2)*2,Math.ceil(h*src.rect.w/src.rect.h))
  return {x:Math.round(center-w/2),y:ground-h,w,h}
}
// Source-cell landmarks, measured after replacing the first four poses.
const eyes={
  baby:[[89,67],[89,67],[119,64],[119,64],[132,55],[135,60],[114,55],[61,64],[62,64],[63,66]],
  adult:[[96,56],[96,56],[120,53],[120,53],[140,56],[138,57],[125,54],[68,59],[69,59],[70,60]]
}
const mouths={
  baby:[[103,80],[98,77],[96,74],[96,70],[97,99],[94,82],[91,71],[98,79],[101,73],[99,75],[101,68],[99,77]],
  adult:[[123,84],[122,83],[116,82],[120,86],[118,92],[106,91],[106,84],[116,90],[117,84],[119,78],[116,76],[117,83]]
}
const optics={}
function annotate({key,i,age,side,data,box,json}){
  const baby=age==='baby'
  const opaque=([x,y])=>data[(y*side+x)*4+3]>185
  const to192=p=>p.map(v=>Math.round(v*192/side))
  if(key.startsWith('M')){
    const point=eyes[age][i]
    assert(opaque(point),age+key+' eye')
    const scaled=to192(point)
    ;(optics[age]??=[]).push(...scaled)
    let note='eyes@192:'+scaled.join(':')
    if(i===2||i===3||i===(baby?5:8)){
      const hand=i<=3 ? (baby?[151,107]:[158,101]) : (baby?[159,86]:[15,90])
      assert(opaque(hand),age+key+' contact')
      note+=' '+(i<=3?'grip':'tip')+'@192:'+to192(hand).join(':')
    }
    if(i<=3)assert(Math.abs(box.h-(baby?145:168))<=2,age+key)
    return note
  }
  if(key==='C0'){
    const rest=json.clips.find(c=>c.id==='rest')
    // Keep the five-second clock. The folded wings and the wake are both in the art.
    assert.equal(rest.frames.length*rest.frameDurationMs,5000)
    rest.frameDurationMs=250
    rest.frames=[16,16,17,17,18,18,19,19,19,19,19,19,19,19,19,19,18,17,16,15]
  }
  const a=json.anchors[i]
  const set=(name,point)=>{
    assert(opaque(point),age+key+' '+name+' '+point)
    a[name]=point.map(v=>+(v/side).toFixed(6))
    return name+':'+a[name].join(':')
  }
  a.ground=[.5,+(Math.round(.93*side)/side).toFixed(6)]
  if(i>=16&&i<20)return 'ground:'+a.ground.join(':')
  const note=[set('body',baby?[82,100]:[96,112])]
  if(i<8||i>=20)note.push(set('mouth',mouths[age][i<8?i:i-12]))
  if(i===3||i>=8&&i<12)note.push(set('head',baby?[90,42]:[106,46]))
  return note.join(' ')
}
packBanks({art:'docs/companion/diablillo-estrella-de-rock',look:'diablillo_rock',banks:[
  {id:'M',name:'motion',filename:'motion.webp'},
  {id:'C',name:'care_v1',filename:'care_v1.webp'}],
  portrait:{size:320,key:'M0',file:'portrait.webp'},position,annotate})
console.log(optics)
