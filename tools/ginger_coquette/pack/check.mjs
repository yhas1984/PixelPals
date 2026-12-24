import fs from 'node:fs'
import assert from 'node:assert/strict'
import {join} from 'node:path'
import './package.mjs'

const dir=process.argv[2]||'docs/companion/ginger-coquette/fase4'
function table(name) {
  const [header,...lines]=fs.readFileSync(join(dir,name+'.csv'),'utf8').trim().split(/\r?\n/)
  const fields=header.split(',')
  return lines.map(line=>{
    const row=line.split(',')
    assert.equal(row.length,fields.length)
    return Object.fromEntries(fields.map((f,i)=>[f,row[i]]))
  })
}
function median(values) {
  const a=values.map(Number).sort((a,b)=>a-b)
  return (a[Math.floor((a.length-1)/2)]+a[Math.floor(a.length/2)])/2
}
const {stages}=JSON.parse(fs.readFileSync(join(dir,'pack','manifest.json')))
const pixels=table('pixels'), samples=table('memory'), sequence=table('sequence')
assert.equal(pixels.length,95)
assert.equal(samples.length,150)
assert.equal(sequence.length,62)
const errors=pixels.reduce((sum,p)=>sum+Number(p.squaredError),0)
const channels=3*pixels.reduce((sum,p)=>sum+Number(p.pixels),0)
console.log('Android PSNR',10*Math.log10(65025*channels/errors),'max p99',Math.max(...pixels.map(p=>+p.p99)))
assert(errors/channels<12)
for(const [age,frames] of Object.entries(stages)) {
  const results=pixels.filter(p=>p.stage===age)
  assert.deepEqual(results.map(r=>r.key),Object.keys(frames))
  for (const p of results) {
    const f=frames[p.key]
    assert.equal(+p.alphaErrors,0)
    assert.equal(+p.bytes,4*f.w*f.h)
    assert(+p.pixels>0 && +p.p99<=20)
    if(p.key!=='P0') assert.equal(+p.ground,p.key[0]==='C'?238:p.key==='M12'?(age==='bebe'?323:301):368)
  }
  const memory=samples.filter(p=>p.stage===age)
  const rows=profile=>memory.filter(p=>p.profile===profile && +p.round>0)
  assert.equal(rows('switch').length,20)
  assert(rows('switch').every(s=>+s.uniqueBitmaps===15))
  const main=rows('shared')[0].bitmapBytes
  assert(+main<5*1024*1024)
  assert(rows('closed').every(p=>p.bitmapBytes===main && +p.uniqueBitmaps===11))
  console.log(age,'profile / MiB retained / median decode ms / PSS MiB / graphics KiB')
  for(const name of new Set(memory.map(p=>p.profile))){
    const group=rows(name)
    assert.equal(group.length,name==='switch'?20:4)
    console.log(name,(Math.max(...group.map(r=>+r.bitmapBytes))/1048576).toFixed(3),
      median(group.map(r=>r.decodeMs)).toFixed(2),(median(group.map(r=>r.pssKiB))/1024).toFixed(2),
      median(group.map(r=>r.graphicsKiB)))
  }
}
assert.deepEqual(sequence.filter(p=>p.action==='Giro').map(p=>p.key),
  Array(2).fill(['M18','M22','M23','M22','M18']).flat())
assert(sequence.filter(p=>p.key==='M23').every(p=>p.mirrored==='false'))
assert.equal(new Set(sequence.filter(p=>p.key.startsWith('C')).map(p=>p.key)).size,24)
assert.match(fs.readFileSync(join(dir,'instrument.log'),'utf8'),/PASS 95 sprites HWUI/)
const pids = fs.readFileSync(join(dir,'isolated/isolated.log'),'utf8').matchAll(/pid=(\d+)/g)
assert.equal(new Set([...pids].map(x=>x[1])).size,6)
for(const profile of ['sheets','software','hardware']) for(const age of Object.keys(stages)) {
  const data=table('isolated/'+profile+'-'+age)
  const core=data.filter(r=>r.profile==='sheets'||r.profile==='shared')
  assert.equal(core.length,5)
  assert.equal(new Set(core.map(r=>r.bitmapBytes)).size,1)
  const switched=data.filter(r=>r.profile==='switch')
  if(profile!=='sheets'){
    assert.equal(switched.length,40)
    assert(switched.every(r=>+r.uniqueBitmaps===15 && +r.bitmapBytes<6*1048576))
    assert(core.every(r=>+r.uniqueBitmaps===11 && +r.bitmapBytes<5*1048576))
  }
  console.log(profile,age,'MiB / first decode ms / median PSS MiB / max switched PSS MiB',
    (+core[0].bitmapBytes/1048576).toFixed(3),Number(core[0].decodeMs).toFixed(2),
    (median(core.slice(1).map(r=>r.pssKiB))/1024).toFixed(2),
    switched.length?(Math.max(...switched.map(r=>r.pssKiB))/1024).toFixed(2):'-')
}
const sw=fs.readFileSync(join(dir,'isolated/sw.hash'),'utf8')
const hw=fs.readFileSync(join(dir,'isolated/hw.hash'),'utf8')
assert.equal(hw,sw)
assert.equal(hw.trim().split('\n').length,sequence.length)
assert.match(fs.readFileSync(join(dir,'film.log'),'utf8'),/PASS film/)
console.log('62 matching HWUI comparisons')
