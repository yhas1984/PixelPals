import fs from 'node:fs'
import assert from 'node:assert/strict'
import path from 'node:path'

const src=process.argv[2] ?? 'docs/companion/moki-ninja-bambu/fase3'
const read=file=>fs.readFileSync(path.join(src,file),'utf8').trim().split(/\r?\n/).slice(1).map(r=>r.split(','))
const rows=read('medidas.csv'), clips=read('clips.csv'), video=read('timeline.csv')
assert.equal(rows.length,88)
const ids=new Set(clips.map(c=>c[1]))
assert.equal(ids.size,44)
assert.equal(clips.filter(c=>c[1].startsWith('C')).reduce((n,c)=>n+Number(c[2]),0),24000)
const mapping=age=>new Map(rows.filter(r=>r[0]===age).map(c=>[c[1],c.slice(2).map(Number)]))
const baby=mapping('bebe'), adult=mapping('adulto')
const span=([x,y,r,b])=>Math.max(r-x,b-y)
for(const key of ids){
  assert.ok(span(baby.get(key))*.72<span(adult.get(key)), key)
  if(process.argv[2])assert.ok(fs.statSync(path.join(src,'panels',key+'.png')).size>1000)
}
for(const [col,atlas] of [[3,baby],[4,adult]]){
  assert.equal(atlas.size,44)
  for(const [key,[x,y,r,b,m]] of atlas){
    const n=key.startsWith('M')?384:256
    assert.ok(m>=8 && m===Math.min(x,y,n-r,n-b),key)
    if(n===256)assert.equal(b,238,key)
  }
  const seq=id=>video.filter(v=>v[2]===id).map(v=>v[col])
  const need=(id,keys)=>{for(const key of keys)assert.ok(seq(id).includes(key),id+' '+col+' '+key)}
  need('camouflage',['M0','M12'])
  need('SERENE',['M0','M1'])
  need('CURIOUS',['M2','M3'])
  need('CLOSE',['M16'])
  need('EXCITED',['M2','M3'])
  need('drag',['M17','M18','M19'])
  need('garden',['M2','M3'])
  need('play',['C5','C6','C7'])
  need('terrarium',['M17-BOARD','M2-ACTION','M17-DISMOUNT'])
  assert.ok(seq('terrarium').some(k=>k.endsWith('-RETURN')))
  assert.ok(!seq('discover').some(k=>k.startsWith('M14')))
  need('escape',['M14-visible'])
  for(const clip of ['catch','lookout']){
    const frames=seq(clip)
    const i=frames.indexOf('M14-absent')
    assert.ok(i>0 && frames[i-1]==='M13-visible')
    need(clip,['M15-absent','M16-absent'])
  }
}
for(const [i,row] of video.entries()){
  assert.equal(Number(row[0]),i)
  assert.equal(Number(row[1]),i*40)
  if(process.argv[2])assert.ok(fs.statSync(path.join(src,'movie',i+'.jpg')).size>1000)
}
const tools=video.filter(r=>r[2].startsWith("care-"))
assert.equal(tools.length,600)
for(const id of ["feed","play","pet","clean","rest","medicine"]){
  const expected=clips.filter(r=>r[0]===id)
  const poses=tools.filter(r=>r[2]==="care-"+id)
  assert.equal(poses.length*40,expected.reduce((t,r)=>t+Number(r[2]),0))
  for(const key of new Set(expected.map(r=>r[1])))assert.ok(poses.some(r=>r[3]===key && r[4]===key),id+key)
}
console.log('PASS',video.length,'fotogramas, 88 poses, 24 s de cuidados')
