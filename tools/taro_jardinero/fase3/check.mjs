import fs from 'node:fs'
import assert from 'node:assert/strict'
import path from 'node:path'

const src=process.argv[2] ?? 'docs/companion/taro-jardinero/fase3'
const read=file=>fs.readFileSync(path.join(src,file),'utf8').trim().split(/\r?\n/).slice(1).map(r=>r.split(','))
const rows=read('medidas.csv'), clips=read('clips.csv'), video=read('timeline.csv')
assert.equal(rows.length,128)
const ids=new Set(clips.map(c=>c[1]))
assert.equal(ids.size,64)
assert.equal(clips.filter(c=>c[1].startsWith('C')).reduce((n,c)=>n+Number(c[2]),0),24000)
const mapping=age=>new Map(rows.filter(r=>r[0]===age).map(c=>[c[1],c.slice(2).map(Number)]))
const baby=mapping('bebe'), adult=mapping('adulto')
const dimensions=([x,y,r,b])=>[r-x,b-y]
for(const key of ids){
  const adultSize=dimensions(adult.get(key))
  assert.ok(dimensions(baby.get(key)).every((size,i)=>size*.74<adultSize[i]),key)
  if(process.argv[2])assert.ok(fs.statSync(path.join(src,'panels',key+'.png')).size>1000)
}
for(const [col,atlas] of [[3,baby],[4,adult]]){
  assert.equal(atlas.size,64)
  for(const [key,[x,y,r,b,m]] of atlas){
    const n=key.startsWith('M')?384:256
    assert.ok(m>=8 && m===Math.min(x,y,n-r,n-b),key)
    assert.equal(b,n===256?238:368,key)
  }
  const seq=id=>video.filter(v=>v[2]===id).map(v=>v[col])
  const need=(id,keys)=>{for(const key of keys)assert.ok(seq(id).includes(key),id+' '+col+' '+key)}
  need('SERENE',['M0','M1','M2'])
  need('CURIOUS',['M36','M37','M38','M39'])
  need('CLOSE',['M24','M25'])
  need('EXCITED',['M24','M26'])
  need('front_social',['M24','M25','M26','M27'])
  need('touch',['M28','M29','M30','M31'])
  need('hide',['M16','M17','M18','M19'])
  need('peek',['M20','M21','M22','M23'])
  need('garden',['M36','M37','M38','M39'])
  need('watering',['M36-ACTION','M37-ACTION','M38-ACTION','M39-ACTION'])
  assert.ok(seq('watering').some(k=>k.endsWith('-RETURN')))
  for(const [scene,angle] of Object.entries({free:27360,discover:0,practice:18000,shared:36000,confidence:54000,ritual:col===3?22500:33750})){
    const frames=seq(scene)
    assert.equal(frames.length,87)
    const wheel=frames.filter(s=>s.includes('@'))
    assert.equal(wheel.length,37)
    const angles=wheel.map(s=>Number(s.split('@')[1]))
    assert.equal(angles[0],0)
    assert.equal(angles.at(-1),angle)
    if(scene==='discover')assert.equal(Math.max(...angles),4800)
    wheel.forEach((value,i)=>assert.equal(value.split('@')[0],'M'+(36+Math.min(3,Math.floor(i/9)))))
    need(scene,['M12','M13','M14','M15'])
  }
}
for(const [i,row] of video.entries()){
  assert.equal(Number(row[0]),i)
  assert.equal(Number(row[1]),i*40)
  if(process.argv[2])assert.ok(fs.statSync(path.join(src,'movie',i+'.jpg')).size>1000)
}
const points=fs.readFileSync(new URL('../../../docs/companion/taro-jardinero/fase3/anclajes.csv',import.meta.url),'utf8').trim().split(/\r?\n/).slice(1).map(r=>r.split(','))
const anchors=new Set()
for (const [age,clip,index,x,y] of points) {
  const key='C'+index
  const bounds=(age==='bebe'?baby:adult).get(key)
  assert.ok(['bebe','adulto'].includes(age))
  assert.ok(clips.some(c=>c[0]===clip && c[1]===key && clip!=='rest'))
  assert.ok(+x>=bounds[0] && +x<bounds[2] && +y>=bounds[1] && +y<bounds[3],age+key)
  anchors.add(age+key)
}
assert.equal(anchors.size,40)
assert.equal(points.length,40)
const tools=video.filter(r=>r[2].startsWith("care-"))
assert.equal(tools.length,600)
for(const id of ["feed","play","pet","clean","rest","medicine"]){
  const expected=clips.filter(r=>r[0]===id)
  const poses=tools.filter(r=>r[2]==="care-"+id)
  assert.equal(poses.length*40,expected.reduce((t,r)=>t+Number(r[2]),0))
  for(const key of new Set(expected.map(r=>r[1])))assert.ok(poses.some(r=>r[3]===key && r[4]===key),id+key)
}
console.log('PASS',video.length,'fotogramas, 128 poses, 24 s de cuidados')
