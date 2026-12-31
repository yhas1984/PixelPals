// Pack original transparent sheets. Run from repository root with Node and ImageMagick 7.
import { readFileSync, writeFileSync, mkdirSync, statSync } from 'node:fs'
import { magick, sha256, slices } from './sheets.mjs'
import assert from 'node:assert/strict'

const art = 'docs/companion/ginger-pintora'
const output = process.argv.includes('--app') ? 'app/src/main/assets/looks/ginger_pintora' : 'build/coleccion-02/ginger_pintora'
const template = JSON.parse(readFileSync('app/src/main/assets/looks/ginger_coquette/manifest.json'))
const manifest = { version: 1, look: 'ginger_pintora', stages: { bebe: {}, adulta: {} } }
const assigned = new Map()
const evidence = ['pose,sheet,index,left,top,width,height,scale_w,scale_h,bytes']
mkdirSync(output, {recursive:true})

for(let sheet=1;sheet<=9;sheet++) {
  const file=art+'/fuentes/0'+sheet+'.png'
  const cells=sheet===9?slices(file,2,2):slices(file,3,4)
  cells.forEach((rect,i)=>{
    const pose=(sheet-1)*6+i%6
    const baby=i<6
    const key=sheet===9 ? ['bebe-M13','bebe-M7',null,'bebe-C5'][i] :
      (baby?'bebe-':'adulta-') + (pose>=24?'C'+(pose-24):baby&&pose>=19?'T'+(pose+3):'M'+pose)
    if (!key || (sheet===4 && i>=3 && i<=5)) return
    assigned.set(key,{sheet,i,rect,file})
  })
}
assert.equal(assigned.size,93)
let bytes=0
for(const [age,frames] of Object.entries(template.stages))for(const [key,base] of Object.entries(frames)) {
  const name=age+'-'+key
  const {sheet,i,rect,file}=assigned.get(key==='P0'?age+'-M0':name)
  const path=output+'/'+name+'.webp'
  const crop=rect.w+'x'+rect.h+'+'+rect.x+'+'+rect.y
  // The old head-shake sprite included speed lines outside the body. Leave room for
  // those lines without stretching the kitten to fill the extra space.
  const {x,y,w,h}=base
  const width=name==='bebe-C14' ? Math.round((h-4)*rect.w/rect.h) : w-4
  const pose=key==='P0' ? ['-resize','118x118','-gravity','center','-background','none','-extent','128x128'] :
    ['-resize',width+'x'+(h-4)+'!', '-gravity','center','-background','none','-extent',w+'x'+h]
  const q=key==='P0'?90:78
  magick(file,'-crop',crop,'+repage','-filter','Mitchell',...pose,'-strip','-quality',String(q),
         '-define','webp:method=5','-define','webp:alpha-quality=100',path)
  const alpha=magick(path,'-alpha','extract','-depth','8','gray:-')
  assert.equal(alpha.length,w*h,name)
  assert(alpha.some(v=>v>240) && !alpha.some((v,i)=>v && (i<w || i>=w*(h-1) || i%w===0 || i%w===w-1)),name)
  manifest.stages[age][key]={x,y,w,h,q,sha256:sha256(path)}
  const size=statSync(path).size
  const sx=key==='P0' ? 118/Math.max(rect.w,rect.h) : width/rect.w
  const sy=key==='P0' ? sx : (h-4)/rect.h
  assert(Math.abs(sx/sy-1)<.12,name+' distorted')
  evidence.push([name,sheet,i,rect.x,rect.y,rect.w,rect.h,sx.toFixed(3),sy.toFixed(3),size].join(','))
  bytes+=size
}
const json=output+'/manifest.json'
writeFileSync(json,JSON.stringify(manifest)+'\n')
if (process.argv.includes('--app')) {
  writeFileSync(art+'/poses.js','const bank = '+JSON.stringify(manifest.stages,['bebe','adulta',
    ...new Set(Object.values(manifest.stages).flatMap(Object.keys)),'x','y','w','h'])+'\n')
}
writeFileSync(art+'/atlas.csv',evidence.join('\n')+'\n')
console.log(output,sha256(json),bytes+statSync(json).size,'bytes')
