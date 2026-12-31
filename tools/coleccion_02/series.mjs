// Pack age-specific clothing in the geometry of the original motion bank.
import { readFileSync, writeFileSync, mkdirSync, statSync } from 'node:fs'
import assert from 'node:assert/strict'
import { magick, sha256, slices } from './sheets.mjs'

export function pack({art,look,annotate=()=>'',metric='contact',portraitFrame='M0',trimHeight=false}) {
  const source = JSON.parse(readFileSync(art+'/fuentes/origen.json'))
  const output = (process.argv.includes('--app')?'app/src/main/assets/looks/':'build/coleccion-02/')+look
  const manifest = JSON.parse(readFileSync(source.poses+'/manifest.json'))
  manifest.look=look
  const evidence=['pose,sheet,index,left,top,width,height,scale_w,scale_h,bytes,'+metric]
  const cells=new Map()
  mkdirSync(output,{recursive:true})
  for (const {file,frames,alpha=17} of source.sheets) {
    const path=art+'/fuentes/'+file
    const [cols,rows]=source.grid.split('x').map(Number)
    assert.equal(cols*rows,source.order.length*frames.length)
    slices(path,cols,rows,Math.round(alpha*2.55)+5).forEach((rect,i)=>{
      const k=frames[i%frames.length]
      if(!k)return
      const name=source.order[Math.floor(i/frames.length)]+'-'+k
      assert(!cells.has(name),name)
      cells.set(name,{file,path,i,rect,alpha})
    })
  }
  assert.equal(cells.size,Object.values(manifest.stages).reduce((total,stage)=>total+Object.keys(stage).length-1,0))

  let bytes=0
  for(const [age,frames] of Object.entries(manifest.stages))for(const [key,meta] of Object.entries(frames)) {
    const name=age+'-'+key
    const portrait=key==='P0'
    const {file,path,i,rect,alpha}=cells.get(portrait?age+'-'+portraitFrame:name)
    const dest=output+'/'+name+'.webp'
    const crop=rect.w+'x'+rect.h+'+'+rect.x+'+'+rect.y
    const {w,h:maxHeight}=meta
    const border=portrait?10:4
    const width=Math.min(w-border, Math.round((maxHeight-border)*rect.w/rect.h*1.07))
    const height=Math.min(maxHeight-border,Math.round((w-border)*rect.h/rect.w*1.07))
    // Some replacement outfits drop a tall hat. Keep two clear rows below the feet.
    const h=trimHeight&&!portrait?height+border:maxHeight
    meta.h=h
    const size=portrait?'118x118':width+'x'+height+'!'
    meta.q=portrait?89:78
    magick(path,'-crop',crop,'+repage','-channel','A','-level',alpha+'%,99%','+channel',
      '-filter','Mitchell','-resize',size,'-gravity','center','-background','none','-extent',w+'x'+h,
      '-strip','-quality',String(meta.q),'-define','webp:method=5','-define','webp:alpha-quality=100',dest)
    const data=magick(dest,'-depth','8','rgba:-')
    assert.equal(data.length,w*h*4,name)
    for(let p=0;p<w*h;p++)if(p<w || p>=w*(h-1) || p%w===0 || p%w===w-1)assert.equal(data[p*4+3],0,name)
    const shift=annotate({data,meta,name,age,key}) ?? ''
    meta.sha256=sha256(dest)
    const n=statSync(dest).size
    const sx=portrait ? 118/Math.max(rect.w,rect.h) : width/rect.w
    const sy=portrait ? sx : height/rect.h
    assert(Math.abs(sx/sy-1)<.08,name+' distorted')
    evidence.push([name,file,i,rect.x,rect.y,rect.w,rect.h,sx.toFixed(3),sy.toFixed(3),n,shift].join(','))
    bytes+=n
  }
  const json=output+'/manifest.json'
  writeFileSync(json,JSON.stringify(manifest)+'\n')
  if(process.argv.includes('--app')){
    writeFileSync(art+'/poses.js','const bank = '+JSON.stringify(manifest.stages,[...source.order,
      ...new Set(Object.values(manifest.stages).flatMap(Object.keys)),'side','x','y','w','h','orb','pivot','tip','0','1'])+'\n')
    writeFileSync(art+'/atlas.csv',evidence.join('\n')+'\n')
  }
  console.log(output,sha256(json),bytes+statSync(json).size,'bytes')
}
