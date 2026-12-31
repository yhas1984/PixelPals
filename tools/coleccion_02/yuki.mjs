import { packBanks } from './banks.mjs'
import assert from 'node:assert/strict'

// Place every standing pose on the same seat as YukiSledPlay (4% below the blanket).
function position({age,key,i,side,src}){
  const baby=age==='baby'
  const motion=key[0]==='M'
  const floor=Math.round(side*(motion ? .96 : .935))
  let h=floor-8
  if(motion){
    if(i===12) h=Math.round(side*.62)
    if(i===13) h=Math.round(side*.79)
    if(i===15) h-=6
  }else if(i>=16&&i<=19) h-= (baby?[8,12,30,55]:[1,6,24,49])[i-16]
  else if(i===0||i===4)h-= i===4?12:5
  const w=Math.min(side-10,Math.ceil(h*src.rect.w/src.rect.h))
  return {x:Math.round((side-w)/2),y:floor-h,w,h}
}
// Points measured at the two runtime resolutions, 160 and 192 px.
const mouths={
  baby:[[95,99],[86,92],[85,91],[82,90],[98,111],[93,90],[90,85],[82,81],[86,90],[85,91],[89,91],[84,92],[83,88],[83,90],[82,86],[86,90],[88,108],[88,113],[90,118],[95,127],[85,93],[88,91],[85,90],[85,94]],
  adult:[[115,104],[106,92],[85,92],[95,94],[117,118],[102,95],[104,90],[95,87],[94,93],[94,93],[96,93],[96,96],[100,95],[99,95],[105,93],[98,96],[104,96],[105,110],[92,122],[106,131],[100,92],[100,92],[99,89],[99,92]]
}
const hat={
  baby:[[87,29],[71,24],[71,24],[71,24],[74,28],[62,21],[59,21],[71,20],[60,20],[61,22],[64,22],[62,21],[71,22],[71,22],[60,22],[71,22],[71,30],[67,33],[58,58],[42,78],[71,21],[71,21],[71,21],[71,21]],
  adult:[[95,27],[82,23],[83,23],[82,23],[95,36],[62,23],[64,23],[86,23],[69,22],[69,22],[71,23],[68,23],[83,22],[83,22],[70,22],[83,22],[83,25],[81,31],[60,50],[34,85],[83,21],[83,21],[83,21],[83,21]]
}
function annotate({age,key,i,side,data,box,json}){
  const opaque=([x,y])=>data[(y*side+x)*4+3]>165
  if(key.startsWith('M')){
    const base=box.y+box.h
    assert(Math.abs(base-side*.96)<2,age+key+' ground')
    if(i<12)assert(opaque([side/2,base-4]),age+key+' seat')
    return 'support:'+base
  }
  const a=json.anchors[i]
  const set=(name,point)=>{
    assert(opaque(point),age+key+' '+name+' '+point)
    a[name]=point.map(v=>+(v/side).toFixed(6))
    return name+':'+point.join(':')
  }
  a.ground=[.5,+(Math.round(.935*side)/side).toFixed(6)]
  const bodyX=i===18||i===19 ? .69:.5
  return [set('mouth',mouths[age][i]),set('head',hat[age][i]),
    set('body',[Math.round(bodyX*side),Math.round((i>=16&&i<=19 ? .814:.679)*side)])].join(' ')
}
packBanks({art:'docs/companion/yuki-guia-de-montana',look:'yuki_guia',banks:[
  {id:'M',name:'motion',filename:'motion.webp'},
  {id:'C',name:'care_v1',filename:'care_v1.webp'}],
  portrait:{size:320,key:'M0',file:'portrait.webp'},position,annotate})
