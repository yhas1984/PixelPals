import fs from 'node:fs'
import {join} from 'node:path'
import {createHash} from 'node:crypto'
import assert from 'node:assert/strict'
import {care} from './anchors.mjs'

const root='docs/companion/lumi-guardian-astral'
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
const orbs=new Map(read(root+'/fase3/orbes.csv').slice(1).map(l=>{
  const [age,k,,,,,,x,y]=l.split(',')
  return [age+'-'+k,x?[+x,+y]:null]
}))
for(const line of read(root+'/fase2/medidas.csv').slice(1)){
  const [age,k,,,x,y]=line.split(',')
  if(['flexion','cola_baja'].includes(k))
    orbs.set((age==='BABY'?'bebe':'adulto')+'-'+(k==='flexion'?'S0':'S1'),[(+x+.5)/384,(+y+.5)/384])
}
orbs.set('adulto-M38',[285/384,152/384])
orbs.get('adulto-C14')[0]=1-orbs.get('adulto-C14')[0]
const manifest={version:1,look:'lumi_guardian_astral',aliases:{M15:'M12',M35:'M34'},
  turn:[['M12',true],['M13',true],['M14',false],['M13',false],['M12',false]],
  rest:['M32','S0','M33','S1','M34'],stages:{bebe:{},adulto:{}}}
const modes=['lossless','95','90','85','selected']
const metrics=work?null:table(join(out,'metrics.csv'))
const mix=[]
const totals=[]
if(work)fs.mkdirSync(pack,{recursive:true})
const range=(key,n)=>Array.from({length:n},(_,i)=>key+i)
for(const profile of (work?[384,288,240,'mix']:['mix'])){
  const banks=work?Object.fromEntries((profile==='mix'?[288,240]:[profile]).map(s=>[s,table(join(work,String(s),'metrics.csv'))])):null
  const sums=modes.map(()=>({bytes:0,sse:0,n:0}))
  for(const [age,frames] of Object.entries(manifest.stages)){
    for(const key of [...range('M',40),'S0','S1',...range('C',24),'P0']){
      const id=age+'-'+key
      const n=+key.slice(1)
      const fast=key[0]==='M'&&(n>=4&&n<=11||n>=16&&n<=23||n>=28&&n<=31)
      const size=profile==='mix'?(fast?240:288):profile
      if (!work && key in manifest.aliases) continue
      const row=work?banks[size].get(id):metrics.get(id)
      const {x,y,w,h,side,ground}=row
      assert.equal(side,key[0]==='C'?256:key==='P0'?128:size)
      if(key in manifest.aliases){
        if(work){
          // PNG timestamps vary. Compare the placement and the lossless RGBA encodings.
          const target=age+'-'+manifest.aliases[key]
          assert.deepEqual({...row,name:target},banks[size].get(target))
          const exact=name=>fs.readFileSync(join(work,String(size),'0',name+'.webp'))
          assert(exact(id).equals(exact(target)))
        }
        continue
      }
      const q=key==='P0'?95:fast||key[0]==='C'&&n>=4&&n<=7?85:90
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
      assert.equal(ground,({128:123,240:230,256:238,288:276})[side])
      const orb=orbs.get(id)
      assert(orb?.length===2||key==='M14'||key==='P0')
      const entry={side,x,y,w,h,q,sha256:sha(data),orb}
      if(key[0]==='C'){
        const [mx,my,hx,hy]=care[age][n].map(v=>v/200)
        entry.mouth=[mx,my]
        entry.head=[hx,hy]
      }
      frames[key]=entry
    }
  }
  for(const [j,sum] of sums.entries()){
    totals.push([profile,modes[j],sum.bytes,sum.sse?(10*Math.log10(65025*sum.n/sum.sse)).toFixed(3):'exact'])
  }
}
assert.equal(mix.length,130)
const json=JSON.stringify(manifest)+'\n'
if(work){
  fs.writeFileSync(join(out,'metrics.csv'),[Object.keys(mix[0]),...mix.map(Object.values)].join('\n')+'\n')
  fs.writeFileSync(join(out,'profiles.csv'),['motion,quality,webpBytes,psnrDb',...totals].join('\n')+'\n')
  fs.writeFileSync(join(pack,'manifest.json'),json)
}
assert.equal(fs.readFileSync(join(pack,'manifest.json'),'utf8'),json)
assert.equal(fs.readdirSync(pack).length,131)
assert.deepEqual(read(join(out,'profiles.csv')).slice(-5),totals.slice(-5).map(String))
console.log('Pack',totals.at(-1)[2]+Buffer.byteLength(json),'bytes, including manifest',Buffer.byteLength(json))
