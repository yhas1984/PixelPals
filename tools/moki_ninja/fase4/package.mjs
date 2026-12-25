import fs from 'node:fs'
import {join} from 'node:path'
import {createHash} from 'node:crypto'
import assert from 'node:assert/strict'


const root='docs/companion/moki-ninja-bambu'
const work=process.argv[2]
const out=process.argv[3]||root+'/fase4'
const pack=join(out,'pack')
const read=file=>fs.readFileSync(file,'utf8').trim().split(/\r?\n/)
const sha=buf=>createHash('sha256').update(buf).digest('hex')
const table=file=>{
  const [head,...lines]=read(file)
  return new Map(lines.map(row=>{
    const values=row.split(',')
    return [values[0],Object.fromEntries(head.split(',').map((field,i)=>[field,i?+values[i]:values[i]]))]
  }))
}
const bounds=new Map()
for(const phase of [2,3])for(const line of read(root+'/fase'+phase+'/medidas.csv').slice(1)){
  const [age,k,x,y,r,b]=line.split(',')
  bounds.set(age+'-'+k,[+x,+y,+r,+b])
}
const anchors=new Map()
for(const line of read(root+'/fase3/anclajes.csv').slice(1)){
  const [age,action,n,x,y]=line.split(',')
  const key=age+'-C'+n
  const point=action==='clean'?'body':action==='pet'?'head':'mouth'
  anchors.set(key,{...anchors.get(key),[point]:[x/256,y/256]})
}
const clips={}
for(const row of read(root+'/fase3/clips.csv').slice(1)){
  const [action,key,ms]=row.split(',')
  ;(clips[action]??=[]).push([key,+ms])
}
const manifest={version:1,look:'moki_ninja_bambu',mirrorAim:false,
  turn:[['G1',false],['G2',false],['G3',false],['G2',true],['G1',true]],
  clips,stages:{bebe:{},adulto:{}}}
const modes=['lossless','95','90','85','selected']
const metrics=work?null:table(join(out,'metrics.csv'))
const mix=[]
const totals=[]
if(work)fs.mkdirSync(pack,{recursive:true})
const range=(key,n)=>Array.from({length:n},(_,i)=>key+i)
for(const profile of (work?[384,288,240,'mix']:['mix'])){
  const banks=work?Object.fromEntries((profile==='mix'?[384,288,240]:[profile]).map(s=>[s,table(join(work,String(s),'metrics.csv'))])):null
  const sums=modes.map(()=>({bytes:0,sse:0,n:0}))
  for(const [age,frames] of Object.entries(manifest.stages)){
    for(const key of [...range('M',20),'G1','G2','G3',...range('C',24),'P0']){
      const id=age+'-'+key
      const n=+key.slice(1)
      const fast=key[0]==='G'||key[0]==='M'&&(n>=4&&n<=11||n>=17)
      const strike=key==='M14'||key==='M15'
      const size=profile==='mix'?(strike?384:fast?240:288):profile
      const row=work?banks[size].get(id):metrics.get(id)
      const {x,y,w,h,side,ground}=row
      assert.equal(side,key[0]==='C'?256:key==='P0'?128:size)
      const q=key==='P0'||strike?95:fast?85:90
      for(const [j,quality] of [0,95,90,85,q].entries()){
        sums[j].bytes+=row['b'+quality]
        sums[j].sse+=row['sse'+quality]
        sums[j].n+=row['n'+quality]
      }
      if(profile!=='mix')continue
      mix.push(row)
      const dest=join(pack,id+'.webp')
      if(work)fs.copyFileSync(join(work,String(size),String(q),id+'.webp'),dest)
      const data=fs.readFileSync(dest)
      assert.equal(data.length,row['b'+q])
      assert(x>=0&&y>=0&&w>0&&h>0&&x+w<=side&&y+h<=side)
      const native=key[0]==='C'?256:key==='P0'?128:384
      const [left,top,right,bottom]=bounds.get(id)??[0,0,128,128]
      const entry={side,x,y,w,h,q,ground,pivot:bottom/native,sha256:sha(data),...anchors.get(id)}
      if(key!=='P0'){
        assert(Math.abs(ground-side*entry.pivot)<=1,id)
        assert(x<=left*side/native && y<=top*side/native && x+w>=right*side/native && y+h>=bottom*side/native,id)
      }
      if(key[0]==='M'&&n>=8&&n<=11)entry.wall=right/native
      if(key==='M13')entry.approach=right/native+.045
      if(key==='M14'){
        entry.tip=age==='bebe'?[.947,.628]:[.875,.694]
        assert(frames.M13.approach<entry.tip[0])
      }
      if(key==='M15')entry.retract=(age==='bebe'?[327,233.5]:[337,263]).map(v=>v/native)
      frames[key]=entry
    }
  }
  for(const [j,sum] of sums.entries()){
    totals.push([profile,modes[j],sum.bytes,sum.sse?(10*Math.log10(65025*sum.n/sum.sse)).toFixed(3):'exact'])
  }
}
assert.equal(mix.length,96)
const json=JSON.stringify(manifest)+'\n'
if(work){
  fs.writeFileSync(join(out,'metrics.csv'),[Object.keys(mix[0]),...mix.map(Object.values)].join('\n')+'\n')
  fs.writeFileSync(join(out,'profiles.csv'),['motion,quality,webpBytes,psnrDb',...totals].join('\n')+'\n')
  fs.writeFileSync(join(pack,'manifest.json'),json)
}
assert.equal(fs.readFileSync(join(pack,'manifest.json'),'utf8'),json)
assert.equal(fs.readdirSync(pack).length,97)
assert.deepEqual(read(join(out,'profiles.csv')).slice(-5),totals.slice(-5).map(String))
console.log('Pack',totals.at(-1)[2]+Buffer.byteLength(json),'bytes, including manifest',Buffer.byteLength(json))
