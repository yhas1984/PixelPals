import { packBanks } from './banks.mjs'
import assert from 'node:assert/strict'

// Neutral coil, horizontal slither and vertical travel have different pivots.
function position({age,key,i,side,src}){
  const baby=age==='baby'
  const motion=key[0]==='M'
  let floor=Math.round(side*.935)
  let h=baby?130:153
  if(motion){
    if(i<4){
      floor=baby?167:176
      h=baby?138:160
    }else if(i<12){
      floor=baby?130:142
      h=Math.ceil((baby?149:160)*src.rect.h/src.rect.w)
    }else{
      h=baby?144:160
      floor=(side+h)/2
    }
  }else if(i===4)h-=baby?25:38
  else if(i>=16&&i<=19) h-=[0,6,19,23][i-16]
  const w=Math.min(side-10,Math.ceil(h*src.rect.w/src.rect.h))
  return {x:Math.round((side-w)/2),y:floor-h,w,h}
}
// Mouth, forehead and back points in native pixels. Keep anchors tied to the encoded cells.
const mouths={
  baby:[[110,129],[86,96],[84,79],[90,75],[111,135],[92,83],[103,78],[89,81],[95,81],[91,76],[98,90],[79,85],[96,85],[92,80],[94,80],[86,85],[97,87],[104,94],[96,104],[91,112],[98,84],[95,76],[94,70],[94,87]],
  adult:[[144,105],[106,89],[110,82],[100,84],[135,141],[119,87],[128,76],[120,81],[108,80],[114,78],[120,77],[109,79],[110,78],[115,94],[116,76],[107,77],[107,85],[117,99],[111,105],[102,111],[110,77],[111,72],[104,62],[109,79]]
}
const heads={
  baby:[[90,36],[80,31],[79,31],[78,31],[95,58],[80,33],[78,32],[79,32],[71,30],[80,31],[80,32],[80,31],[74,32],[80,32],[80,32],[80,32],[80,33],[81,38],[90,49],[89,52],[80,32],[80,32],[80,32],[80,32]],
  adult:[[123,39],[106,41],[108,40],[108,40],[123,79],[105,39],[109,38],[110,39],[111,39],[111,39],[111,39],[103,39],[98,41],[112,41],[110,40],[102,41],[100,38],[112,45],[111,58],[106,64],[96,41],[101,41],[94,41],[102,40]]
}
function annotate({age,key,i,side,data,box,json}){
  const opaque=([x,y])=>data[(y*side+x)*4+3]>165
  if(key.startsWith('M')){
    if(i===0){
      json.clips.find(c=>c.id==='sleep').frames=[3]
      const [nose,curl]=age==='baby'?[[91,82],[50,103]]:[[96,60],[57,89]]
      assert(opaque(nose)&&opaque(curl),age+' perch')
      return 'nose:'+nose.join(':')+' curl:'+curl.join(':')
    }
    return 'support:'+(box.y+box.h)
  }
  const a=json.anchors[i]
  const set=(name,point)=>{
    assert(opaque(point),age+key+' '+name+' '+point)
    a[name]=point.map(v=>+(v/side).toFixed(6))
    return name+':'+point.join(':')
  }
  a.ground=[.5,+(Math.round(.935*side)/side).toFixed(6)]
  return [set('mouth',mouths[age][i]),set('head',heads[age][i]),
    set('body',[side/2,Math.round(.788*side)])].join(' ')
}
packBanks({art:'docs/companion/menta-bailarina-de-seda',look:'menta_bailarina',banks:[
  {id:'M',name:'motion',filename:'motion.webp'},
  {id:'C',name:'care_v1',filename:'care_v1.webp'}],
  portrait:{size:320,key:'M0',file:'portrait.webp'},position,annotate})
