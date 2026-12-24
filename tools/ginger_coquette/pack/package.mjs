import fs from 'node:fs'
import assert from 'node:assert/strict'
import {createHash} from 'node:crypto'
import {join} from 'node:path'

const out = process.argv[2] || 'docs/companion/ginger-coquette/fase4'
const work = process.argv[3]
const pack = join(out,'pack')
const hash = data => createHash('sha256').update(data).digest('hex')
const read = file => fs.readFileSync(file)
const manifest = {version:1, look:'ginger_coquette', stages:{bebe:{},adulta:{}}}
if(work) {
  fs.mkdirSync(pack,{recursive:true})
  fs.copyFileSync(join(work,'metrics.csv'),join(out,'metrics.csv'))
}
const [head,...lines] = read(join(out,'metrics.csv')).toString().trim().split(/\r?\n/)
const fields = head.split(',')
const modes = ['lossless','95','90','85','pack']
const totals = Object.fromEntries(modes.map(m=>[m,{bytes:0,sse:0,n:0}]))
for (const line of lines) {
  const values = line.split(',')
  assert.equal(values.length,fields.length)
  const row = Object.fromEntries(fields.map((f,i)=>[f,i<2?values[i]:Number(values[i])]))
  const {stage,key,left,top,width,height,ground} = row
  const side = key[0]==='C'?256:key[0]==='P'?128:384
  const pose = +key.slice(1)
  const jump = key[0]==='M' && pose>=8 && pose<=15
  const reserve = stage==='adulta' && ['M2','M3'].includes(key)
  const q = key==='P0'?95:jump||reserve?85:90
  const file = stage+'-'+key+'.webp'
  if (work) fs.copyFileSync(join(work,String(q),file),join(pack,file))
  const data = read(join(pack,file))
  assert.equal(data.length,row['b'+q])
  assert(left>=0 && top>=0 && width>0 && height>0 && left+width<=side && top+height<=side)
  if (side!==128) assert.equal(ground,side===256?238:key==='M12'?(stage==='bebe'?323:301):368)
  manifest.stages[stage][key]={x:left,y:top,w:width,h:height,q,sha256:hash(data)}
  for(const mode of modes) {
    const col = mode==='pack'?q:mode
    const t = totals[mode]
    t.bytes+=row['b'+col]
    t.sse+=row['sse'+col]
    t.n+=row['n'+col]
  }
}
const range=(key,n)=>Array.from({length:n},(_,i)=>key+i)
for (const [age,cells] of Object.entries(manifest.stages)) {
  const motion=age==='bebe'?[...range('M',19),'T22','T23']:range('M',24)
  assert.deepEqual(Object.keys(cells),[...motion,...range('C',24),'P0'])
}
assert.equal(lines.length,95)
const json=JSON.stringify(manifest)+'\n'
const dest=join(pack,'manifest.json')
if(work) fs.writeFileSync(dest,json)
assert.equal(read(dest).toString(),json)
assert.equal(fs.readdirSync(pack).length,96)
for(const [mode,t] of Object.entries(totals)) {
  const size=t.bytes+Buffer.byteLength(json)
  console.log(mode,size,'bytes including manifest,',t.sse?(10*Math.log10(65025*t.n/t.sse)).toFixed(2)+' dB':'lossless')
  if(mode==='pack') assert(size<=2*1024*1024)
}
