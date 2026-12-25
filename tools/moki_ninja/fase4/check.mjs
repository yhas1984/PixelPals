import './package.mjs'
import fs from 'node:fs'
import assert from 'node:assert/strict'
const dir='docs/companion/moki-ninja-bambu/fase4'
const load=name=>fs.readFileSync(dir+'/'+name,'utf8')
function table(name){
  const [header,...lines]=load(name+'.csv').trim().split(/\r?\n/)
  return lines.map(line=>{
    const row=line.split(',')
    const fields=header.split(',')
    assert.equal(fields.length,row.length)
    return Object.fromEntries(fields.map((f,i)=>[f,row[i]]))
  })
}
const mean=a=>a.reduce((x,y)=>x+y,0)/a.length
const median=a=>mean(a.sort((x,y)=>x-y).slice(Math.floor((a.length-1)/2),Math.floor(a.length/2)+1))
const mb=v=>(v/1048576).toFixed(2)
const db=mse=>(10*Math.log10(255*255/mse)).toFixed(2)
const manifest=JSON.parse(load('pack/manifest.json'))
const pixels=table('pixels'), panels=table('sequence')
assert.equal(pixels.length,96)
assert.equal(panels.length,67)
assert.deepEqual(panels,table('hardware'))
assert.equal(load('instrument.log').match(/result=PASS/g).length,8)
assert.equal(new Set([...load('instrument.log').matchAll(/pid=(\d+)/g)].map(m=>m[1])).size,7)
const keys=new Set(panels.map(p=>p.key))
assert.equal(keys.size,48)
assert.equal(manifest.mirrorAim,false)
assert.deepEqual([...new Set(manifest.clips.play.map(([key])=>key))],['C4','C8','C9','C11'])
for(const clip of Object.values(manifest.clips))for(const [key] of clip)assert(keys.has(key))
for(const key of ['M13','M14','M15','M16']){
  assert.deepEqual(panels.filter(p=>p.key===key).map(p=>p.mirrored),['false','true'])
}
for(const row of pixels) {
  const sprite=manifest.stages[row.stage][row.key]
  assert.equal(+row.alphaErrors,0)
  assert.equal(+row.bytes,sprite.w*sprite.h*4)
  assert(keys.has(row.key))
  assert.equal(+row.ground,sprite.ground)
}
for(const [age,frames] of Object.entries(manifest.stages)){
  const rows=pixels.filter(r=>r.stage===age)
  assert.equal(Object.values(frames).reduce((sum,f)=>sum+['mouth','body','head'].filter(k=>k in f).length,0),20)
  assert.equal(frames.M14.side,384)
  assert.equal(frames.M15.side,384)
  assert(frames.M13.approach<frames.M14.tip[0])
  for(const key of ['M8','M9','M10','M11'])assert(frames[key].wall>0.6 && frames[key].wall<1)
  assert.equal(new Set(rows.map(r=>r.key)).size,Object.keys(frames).length)
  const mse=mean(rows.map(p=>+p.squaredError))/(3*mean(rows.map(p=>+p.pixels)))
  const panelsMse=mean(panels.map(p=>+(age==='bebe'?p.babyError:p.adultError)))/(300*316*2*3)
  console.log(age,'PSNR codec',db(mse),'dB, display',db(panelsMse),'dB, max p99',Math.max(...rows.map(p=>+p.p99)))
  for(const mode of ['sheets','software','hardware']){
    const data=table(mode+'-'+age)
    const baseline=mode==='sheets'
    const main=data.slice(0,5)
    assert(main.every(p=>p.stage===age && +p.uniqueBitmaps===(baseline?2:8)))
    const memory=+main[0].bitmapBytes
    assert(main.every(p=>+p.bitmapBytes===memory))
    if (baseline) assert.equal(memory,18087936)
    const pp=median(main.slice(1).map(p=>+p.pssKiB))/1024
    console.log(mode,mb(memory),'MiB, PSS',pp.toFixed(2),'MiB, first ms',(+main[0].decodeMs).toFixed(2))
    if(baseline)continue
    const get=profile=>data.find(p=>p.profile===profile)
    assert.equal(+get('closed').bitmapBytes,memory)
    assert.equal(+get('all').uniqueBitmaps,48)
    for(const [name,count] of Object.entries({turn:11,corner:12,camo:9,hunt:12,drag:11,sleep:4,portrait:1}))
      assert.equal(+get(name).uniqueBitmaps,count)
    for(let i=0;i<6;i++)assert.equal(+get('care'+i).uniqueBitmaps,12)
    const switches=data.filter(p=>p.profile==='switch')
    assert.equal(switches.length,24)
    assert(switches.every(p=>+p.uniqueBitmaps===12))
    const active=data.filter(p=>p.profile!=='all')
    assert(active.every(p=>+p.bitmapBytes<2*1048576))
    assert(+get('all').bitmapBytes<8*1048576)
    console.log(data.slice(5,20).map(p=>p.profile+'='+mb(p.bitmapBytes)).join(' '))
    console.log('switch peak bitmap',mb(Math.max(...switches.map(p=>+p.bitmapBytes))),'PSS',(Math.max(...switches.map(p=>+p.pssKiB))/1024).toFixed(2))
  }
}
