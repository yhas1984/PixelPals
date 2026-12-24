import fs from 'node:fs'
import assert from 'node:assert/strict'
const dir=process.argv[2] || 'docs/companion/ginger-coquette/fase2'
function table(name) {
  const [header,...data]=fs.readFileSync(dir+'/'+name+'.csv','utf8').trim().split(/\r?\n/)
  const fields=header.split(',')
  return data.map(line=>{
    const row=line.split(',')
    assert.equal(row.length,fields.length)
    return Object.fromEntries(fields.map((k,i)=>[k,row[i]]))
  })
}
const cells=table('control'), trace=table('frames')
assert.equal(cells.length,25)
assert.equal(trace.length,2400)
for(const cell of cells){
  assert.equal(+cell.look_bottom,368)
  assert(+cell.margin>=4)
}
for(const age of ['bebe','adulta']){
  const keys=new Set(cells.filter(c=>c.age===age).map(c=>c.key))
  assert.equal(keys.size,age==='bebe'?12:13)
  for(const host of ['Inicio','Escritorio']){
    const rows=trace.filter(r=>r.age===age&&r.host===host)
    assert.equal(rows.length,600)
    assert.deepEqual(new Set(rows.map(r=>r.look)),keys)
    const start=host==='Inicio'?0:12000
    rows.forEach((r,i)=>{
      assert.equal(+r.ms,start+20*i)
      assert([r.x,r.y,r.angle].every(n=>Number.isFinite(+n)))
      if(r.action!=='Giro')assert.equal(r.base,r.look)
    })
    for(const [from,to,count] of [[0,800,1],[1300,2900,2],[3400,4200,1]]){
      const ids=rows.slice(from/20,to/20).map(r=>r.look).filter((k,i,a)=>k!==a[i-1])
      assert.deepEqual(ids,Array(count).fill(['M4','M5','M6','M7']).flat())
    }
    for(const from of [800,2900]){
      const group=rows.slice(from/20,from/20+25)
      assert.equal(new Set(group.map(r=>r.x)).size,1)
      assert.deepEqual(group.map(r=>r.look),['M18','T22','T23','T22','M18'].flatMap(k=>Array(5).fill(k)))
      assert.equal(new Set(group.slice(0,15).map(r=>r.mirror)).size,1)
      assert(group.slice(15).every(r=>r.mirror!==group[0].mirror))
    }
    for(const ms of [7100,10460])assert.equal(rows[ms/20].look,age==='bebe'?'M2':'M21')
    for(const ms of [8620,11980])assert.equal(rows[ms/20].look,'M18')
    console.log(age,host,keys.size,'poses, 600 muestras correctas')
  }
}
