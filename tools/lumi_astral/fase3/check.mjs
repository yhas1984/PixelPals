import fs from 'node:fs'
import assert from 'node:assert/strict'
import path from 'node:path'

const src=process.argv[2] ?? 'docs/companion/lumi-guardian-astral/fase3'
const read=file=>fs.readFileSync(path.join(src,file),'utf8').trim().split(/\r?\n/).slice(1).map(r=>r.split(','))
const rows=read('orbes.csv'), clips=read('clips.csv'), video=read('timeline.csv')
assert.equal(rows.length,128)
assert.equal(new Set(clips.map(c=>c[1])).size,64)
assert.equal(clips.filter(c=>c[1].startsWith('C')).reduce((n,c)=>n+Number(c[2]),0),24000)
for(const age of ['bebe','adulto']){
  const cells=new Map(rows.filter(r=>r[0]===age).map(c=>[c[1],c.slice(2)]))
  assert.equal(cells.size,64)
  for(const key of new Set(clips.map(c=>c[1]))){
    const [x0,y0,x1,y1,m,u,v]=cells.get(key).map(Number)
    const n=key.startsWith('M')?384:256
    assert.ok(m>=10 && y1===(n===384?368:238),age+key)
    if(key==='M14') assert.equal(u+v,0)
    else assert.ok(u*n>x0 && u*n<x1 && v*n>y0 && v*n<y1,age+key)
  }
  const orb=[36,37,38,39].map(i=>cells.get('M'+i).slice(-2).map(Number))
  const max=Math.max(...orb.flatMap(([x,y])=>orb.map(([a,b])=>384*Math.hypot(x-a,y-b))))
  assert.ok(max<4)
  console.log(age,'magic orb max displacement',max.toFixed(2),'px')
  const seen=video.map(r=>r[age==='bebe'?3:4])
  for(const k of ['M26-ACTION','M14-RETURN','M37','M38','M29','M19','M21'])assert.ok(seen.includes(k),age+k)
}
for (const [i,row] of video.entries()) {
  assert.equal(Number(row[0]),i)
  assert.equal(Number(row[1]),i*40)
  if (process.argv[2]) assert.ok(fs.statSync(path.join(src,'movie',i+'.jpg')).size>1000)
}
console.log('PASS',video.length,'frames, 128 poses')
