import { packBanks } from './banks.mjs'
import { pose, createRig } from './tela-rig.mjs'
import assert from 'node:assert/strict'
const art='docs/companion/tela-relojera'
function annotate({age,key,i,side,data,box,json}){
  const p=pose(age,key)
  assert.equal(p.legs.length,8)
  // Every toe centre must survive WebP and remain distinct, including the curled sleep.
  const toes=p.legs.map(({x,y,r})=>{
    if(p.turn===180)return [-x,160-y,r]
    if(p.turn===-90)return [y-80,80-x,r]
    return [x,y,r]
  })
  let minGap=Infinity
  for(const [j,[x,y,r]] of toes.entries()){
    const u=Math.round((80+x)*side/160),v=Math.round(y*side/160)
    assert(data[(v*side+u)*4+3]>230,age+key+' toe '+j)
    for(const [a,b,t] of toes.slice(j+1))minGap=Math.min(minGap,Math.hypot(x-a,y-b)/(r+t))
  }
  assert(minGap>.8,age+key+' toe spacing')
  const marks='8 toes gap:'+minGap.toFixed(3)
  const floor=box.y+box.h
  if(key.startsWith('M')){
    json.frameDetails[i].source=art+'/fuentes/'+(p.baby?'01':'02')+'.png'
    json.frameDetails[i].sourceCell=p.face
    if(!p.turn)assert(Math.abs(floor-153)<=1,age+key+' floor')
    return marks+' support:'+floor
  }
  const a=json.anchors[i]
  function set(name,x,y){
    a[name]=[x/160,y/160].map(n=>+n.toFixed(5))
    const [u,v]=a[name].map(n=>Math.round(n*side))
    assert(data[(v*side+u)*4+3]>165,age+key+' '+name)
    return name+':'+u+':'+v
  }
  a.ground=[.5,153/160]
  const angle=p.tilt*Math.PI/180
  const mx=p.face===3?.1:p.face===7?(p.baby?.19:-.16):0
  const my=[.34,.34,.34,.33,.365,.36,.33,.32,.35,.34,.36,.25][p.face]
  return [set('mouth',80+p.headX+mx*p.hw*Math.cos(angle)-my*p.hh*Math.sin(angle),
    p.headY+mx*p.hw*Math.sin(angle)+my*p.hh*Math.cos(angle)),
    set('head',80+p.headX+Math.sin(angle)*p.hh*.34,p.headY-p.hh*.34),
    set('body',80+p.bibX,p.bibY+5),marks].join(' ')
}
packBanks({art,look:'tela_relojera',banks:[
  {id:'M',name:'motion',filename:'motion.webp'},
  {id:'C',name:'care_v1',filename:'care_v1.webp'}],
  portrait:{size:320,key:'M0',file:'portrait.webp'},render:createRig(art),annotate})
