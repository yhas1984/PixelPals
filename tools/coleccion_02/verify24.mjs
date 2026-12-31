// Run from the repository root with the QA build and the two independent wardrobe reports.
import { readFileSync, readdirSync, statSync, writeFileSync, mkdirSync, copyFileSync } from 'node:fs'
import { execFileSync } from 'node:child_process'
import { join } from 'node:path'
import assert from 'node:assert/strict'
import { sha256 } from './sheets.mjs'

const [wardrobe,session,dest]=process.argv.slice(2)
assert(wardrobe && session && dest, 'node tools/coleccion_02/verify24.mjs WARDROBE RUN OUTPUT')
mkdirSync(dest,{recursive:true})
const file=name=>join(dest,name)
const copy=(from,list)=>list.forEach(name=>copyFileSync(join(from,name),file(name)))
const read=path=>readFileSync(path,'utf8').trim()
const rows=path=>{
  const [header,...lines]=read(path).split(/\r?\n/)
  const names=header.split(',')
  return lines.map(line=>{
    const values=line.split(',')
    assert.equal(values.length,names.length,path)
    return Object.fromEntries(names.map((k,i)=>[k,/^\d+$/.test(values[i])?Number(values[i]):values[i]]))
  })
}
const distinct=list=>new Set(list).size
const report=phase=>{
  assert.match(read(join(wardrobe,phase+'.log')),/OK \(1 test\)/)
  const data=rows(join(wardrobe,phase+'.csv'))
  assert.equal(data.length,24)
  assert.equal(distinct(data.map(r=>r.pid)),1)
  assert.equal(distinct(data.map(r=>r.product)),24)
  assert.equal(distinct(data.map(r=>r.pet)),12)
  for(const entry of data){
    const pair=data.filter(r=>r.pet===entry.pet)
    assert.equal(pair.length,2)
    assert.equal(pair.filter(r=>r.equipped==='true').length,1)
    assert.equal(entry.phase,phase)
    assert.equal(entry.stage,'ADULT')
    assert.equal(entry.owned,'true')
    assert.equal(entry.balance,data[0].balance)
  }
  return data
}
const first=report('buy'),second=report('reopen')
assert.notEqual(first[0].pid,second[0].pid)
const qa='build/coleccion-02/android'
const apk=join(qa,'app/build/outputs/apk/debug/app-debug.apk')
const records=['collection,pet,look,product,coins,files,asset_bytes']
const catalogue=read('app/src/main/java/com/pixelpals/app/core/visuals/PetLook.kt')
const outfits=[...catalogue.matchAll(/^    ([A-Z_]+)\(PetType\.([A-Z]+), ("look_[a-z_]+"|CorgiExplorer.PRODUCT), (\d+|CorgiExplorer.PRICE),/gm)]
assert.equal(outfits.length,24)
const names=outfits.map(m=>m[1])
const total=[0,0],cost=[0,0]
const html=read('docs/monetizacion/personalizacion/coleccion-02/index.html')
const prices=[...html.matchAll(/aria-label="[^"]+ · (\d+) monedas"/g)].map(m=>Number(m[1]))
assert.equal(prices.length,12)
for(const [i,[,name,pet,product,value]] of outfits.entries()){
  const id=name==='EXPLORER'?'look_corgi_explorer':JSON.parse(product)
  const a=first.find(r=>r.product===id)
  const b=second.find(r=>r.product===id)
  const group=i<12?0:1
  assert(a && b && a.pet===pet && b.pet===pet && a.price===b.price && a.balance===b.balance)
  if(name!=='EXPLORER')assert.equal(Number(value),a.price,id)
  if(group===1)assert.equal(prices[i-12],a.price,id)
  assert.equal(a.equipped,String(group===1))
  assert.equal(b.equipped,String(group===0))
  const dir='assets/looks/'+id.slice(5)
  const root=join('app/src/main',dir)
  const paths=readdirSync(root,{recursive:true}).sort().filter(f=>statSync(join(root,f)).isFile())
  let bytes=0
  for(const f of paths){
    const data=readFileSync(join(root,f))
    assert(data.equals(execFileSync('unzip',['-p',apk,join(dir,f)],{maxBuffer:10e6})),id+'/'+f)
    bytes+=data.length
  }
  total[group]+=bytes
  cost[group]+=a.price
  records.push([group+1,pet,name,id,a.price,paths.length,bytes].join(','))
}
writeFileSync(file('inventario.csv'),records.join('\n')+'\n')
writeFileSync(file('apk.sha256'),sha256(apk)+'  app-debug.apk\n')
copy(wardrobe,['buy.csv','reopen.csv','buy.log','reopen.log'])
copy(qa,['jvm.csv'])
console.log('Assets and coins',total,cost)

// Archived individual runs were recorded at their respective integration milestones.
const casesPaths=['corgi-bombero/fase-7',...[...read('docs/monetizacion/personalizacion/coleccion-02/README.md')
  .matchAll(/\[Visor\]\(\.\.\/\.\.\/\.\.\/companion\/([^/]+)\/index.html\)/g)].map(m=>m[1])]
assert.equal(casesPaths.length,12)
const history=['look,rounds,visits,active_samples,elapsed_ms,shop_pss_peak_kib,home_pss_peak_kib,desktop_pss_peak_kib,closed_motion_kib,closed_views']
for(const [i,path] of casesPaths.entries()){
  const dir=join('docs/companion',path,'oneplus')
  const name=names[12+i]
  const all=rows(join(dir,'looks-soak.csv'))
  const shop=rows(join(dir,'memory.csv')).filter(r=>r.host==='shop')
  const active=all.filter(r=>r.host!=='released')
  const checks=all.filter(r=>r.host==='released')
  assert.equal(distinct(all.map(r=>r.pid)),1,name)
  assert.equal(checks.length,5,name)
  assert.equal(active.length,80,name)
  assert(active.every(r=>r.look===name),name)
  assert(checks.every(r=>r.old_home+r.old_desktop+r.previous_motion_kib===0),name)
  assert(shop.length>=2,name)
  for(const end of checks)for(const host of ['home','desktop'])for(const stage of ['BABY','ADULT']){
    const series=active.filter(r=>r.round===end.round&&r.host===host&&r.stage===stage)
    assert.deepEqual(series.map(r=>r.sample),[1,2,3,4],name)
  }
  const maxPss=arr=>Math.max(...arr.map(r=>r.pss_kib))
  history.push([name,5,20,active.length,checks.at(-1).elapsed_ms,maxPss(shop),
    maxPss(active.filter(r=>r.host==='home')),maxPss(active.filter(r=>r.host==='desktop')),0,0].join(','))
}
writeFileSync(file('individuales.csv'),history.join('\n')+'\n')
if(session==='inventory')process.exit(0)
assert.match(read(join(session,'results.log')),/OK \(1 test\)/)
const data=rows(join(session,'looks-soak.csv'))
const visits=rows(join(session,'looks-timing.csv'))
const checks=data.filter(r=>r.host==='released')
const pid=data[0].pid
const rounds=2
const cases=rounds*names.length*2*2
assert.equal(checks.length,rounds)
assert.equal(visits.length,cases)
assert.equal(data.length,cases*4+rounds)
assert(data.every(r=>r.pid===pid))
assert(visits.every(r=>r.pid===pid))
const mib=v=>(v/1024).toFixed(2)
const peak=(arr,key)=>mib(Math.max(...arr.map(r=>r[key])))
const groups=['round,look,stage,host,wall_ms,draws,bitmap_MiB,pss_peak_MiB,native_peak_MiB,graphics_peak_MiB']
const gallery=[]
for(let round=1;round<=rounds;round++){
  const final=checks[round-1]
  assert.equal(final.round,round)
  assert.equal(final.old_home+final.old_desktop+final.previous_motion_kib,0,'Retained at checkpoint '+round)
  for(const name of names)for(const stage of ['BABY','ADULT'])for(const host of ['home','desktop']){
    const matches=r=>r.round===round&&r.look===name&&r.host===host&&r.stage===stage
    const samples=data.filter(matches),timing=visits.filter(matches)
    const key=[round,name,stage,host].join(',')
    assert.deepEqual(samples.map(r=>r.sample),[1,2,3,4],key)
    assert.equal(timing.length,1,key)
    const t=timing[0]
    assert.equal(samples[3].wall_ms,t.wall_ms,key)
    assert(t.draws>1&&t.draws>=samples[2].draws&&t.draws<=samples[3].draws,key)
    assert.equal(t.gaps_us.split('|').length,t.draws-1,key)
    assert.equal(distinct(samples.map(r=>r.bitmap_kib)),1,key)
    assert(samples[0].bitmap_kib>0,key)
    const path=join(session,'looks-proof',key+'.png')
    assert(statSync(path).size>500,key)
    gallery.push({round,name,stage,host,path})
    groups.push([key,t.wall_ms,t.draws,...['bitmap_kib','pss_kib','native_kib','graphics_kib'].map(k=>peak(samples,k))].join(','))
  }
  console.log('Round',round,'elapsed (s)',final.elapsed_ms/1000,'PSS (MiB)',mib(final.pss_kib))
}
writeFileSync(file('resumen.csv'),groups.join('\n')+'\n')
copy(session,['looks-soak.csv','looks-timing.csv','results.log'])
for(const host of ['home','desktop']){
  const samples=data.filter(r=>r.host===host)
  console.log(host,'PID',pid,'samples',samples.length,'peaks (MiB)',
    ...['bitmap_kib','pss_kib','native_kib','graphics_kib'].map(k=>peak(samples,k)))
  // Each row shows both collections on the same pet. Four images
  // per pet: baby and adult from the first round, then baby and adult from the second.
  for(const offset of [0,6]){
    const files=[]
    for(let i=offset;i<offset+6;i++){
      for(const look of [names[i],names[i+12]]){
        for(const round of [1,2])for(const stage of ['BABY','ADULT']){
          files.push(gallery.find(r=>r.round===round&&r.host===host&&r.name===look&&r.stage===stage).path)
        }
      }
    }
    const size=host==='home'?'300x228':'208x208'
    execFileSync('magick',['montage',...files,'-tile','8x6','-geometry',size+'+4+5','-background','#263047',file(host+'-'+(offset?2:1)+'.png')],{env:{...process.env,MAGICK_THREAD_LIMIT:'1'}})
  }
}

const strings=['strings_restored_looks','strings_outfits','strings_wardrobe'].map(name=>
  read('app/src/main/res/values-es/'+name+'.xml')).join('\n')
const results=names.map((name,i)=>{
  const title=strings.match(new RegExp('<string name="'+name.toLowerCase()+'_title">([^<]+)</string>'))
  assert(title,'Missing title '+name)
  const [,pet,,product,coins]=records[i+1].split(',')
  const entry={pet,title:title[1],product,coins:+coins}
  for(const host of ['home','desktop'])entry[host]=['BABY','ADULT'].map(stage=>{
    const readings=data.filter(r=>r.host===host&&r.stage===stage&&r.look===name)
    return {bitmap:peak(readings,'bitmap_kib'),pss:peak(readings,'pss_kib')}
  })
  return entry
})
writeFileSync(file('datos.js'),'const looks = '+JSON.stringify(results,null,1)+'\n')

