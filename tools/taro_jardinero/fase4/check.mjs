import './package.mjs'
import fs from 'node:fs'
import assert from 'node:assert/strict'
const dir='docs/companion/taro-jardinero/fase4'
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
assert.equal(pixels.length,126)
assert.equal(panels.length,87)
assert(panels.every((p,i)=> +p.index===i && p.durationMs>0 && /^[0-9a-f]{64}$/.test(p.sha256)))
assert.deepEqual(panels,table('hardware'))
assert.equal(load('instrument.log').match(/result=PASS/g).length,8)
assert.equal(new Set([...load('instrument.log').matchAll(/pid=(\d+)/g)].map(m=>m[1])).size,7)
const keys=new Set(panels.map(p=>p.key))
assert.equal(keys.size,69)
assert.equal(Object.keys(manifest.aliases).length,6)
assert.deepEqual(manifest.turn.map(([key])=>key),['G1','G2','G3','G4','G3','G2','G1'])
assert.deepEqual([...new Set(manifest.clips.play.map(([key])=>key))],['C4','C5','C6','C7'])
for(const clip of Object.values(manifest.clips))for(const [key] of clip)assert(keys.has(key))
for (const key of ['G1','G2','G3','G4','M4','M11']) {
  assert.deepEqual(new Set(panels.filter(p=>p.key===key).map(p=>p.mirrored)),new Set(['true','false']))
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
  assert.equal(Object.values(frames).reduce((sum,f)=>sum+['mouth','shell','paw'].filter(k=>k in f).length,0),20)
  for(const key of keys)assert(frames[manifest.aliases[key]?.[0]??key])
  assert.equal(Object.keys(frames).length,63)
  assert.equal(new Set(rows.map(r=>r.key)).size,Object.keys(frames).length)
  const bytes=keys=>[...new Set(keys.map(k=>manifest.aliases[k]?.[0]??k))]
    .reduce((n,k)=>n+4*frames[k].w*frames[k].h,0)
  const moving=[...manifest.clips.idle,...manifest.clips.walk].map(([key])=>key)
  const mse=mean(rows.map(p=>+p.squaredError))/(3*mean(rows.map(p=>+p.pixels)))
  const panelsMse=mean(panels.map(p=>+(age==='bebe'?p.babyError:p.adultError)))/(300*316*2*3)
  console.log(age,'PSNR codec',db(mse),'dB, display',db(panelsMse),'dB, max p99',Math.max(...rows.map(p=>+p.p99)))
  for(const mode of ['sheets','software','hardware']){
    const data=table(mode+'-'+age)
    const baseline=mode==='sheets'
    const main=data.slice(0,5)
    assert(main.every(p=>p.stage===age && +p.uniqueBitmaps===(baseline?2:12)))
    const memory=+main[0].bitmapBytes
    assert(main.every(p=>+p.bitmapBytes===memory))
    if (baseline) assert.equal(memory,29884416)
    const pp=median(main.slice(1).map(p=>+p.pssKiB))/1024
    console.log(mode,mb(memory),'MiB, PSS',pp.toFixed(2),'MiB, first ms',(+main[0].decodeMs).toFixed(2))
    if(baseline)continue
    const get=profile=>data.find(p=>p.profile===profile)
    if(mode==='software'){
      assert.equal(memory,bytes(moving))
      assert.equal(+get("all").bitmapBytes,bytes([...keys]))
    }
    assert.equal(+get('closed').bitmapBytes,memory)
    assert.equal(+get('all').uniqueBitmaps,63)
    for(const [name,count] of Object.entries({turn:16,desktopTurn:14,social:16,touch:14,wheel:16,shell:20,sleep:4,portrait:1}))
      assert.equal(+get(name).uniqueBitmaps,count)
    for(let i=0;i<6;i++)assert.equal(+get('care'+i).uniqueBitmaps,16)
    const switches=data.filter(p=>p.profile==='switch')
    assert.equal(switches.length,24)
    assert(switches.every(p=>+p.uniqueBitmaps===16))
    const active=data.filter(p=>p.profile!=='all')
    assert(active.every(p=>+p.bitmapBytes<4*1048576))
    assert(+get('all').bitmapBytes<12*1048576)
    console.log(data.slice(5,22).map(p=>p.profile+'='+mb(p.bitmapBytes)).join(' '))
    console.log('switch peak bitmap',mb(Math.max(...switches.map(p=>+p.bitmapBytes))),'PSS',(Math.max(...switches.map(p=>+p.pssKiB))/1024).toFixed(2))
  }
}
