// Node + ImageMagick 7. Build complete motion and care atlases on the original camera.
import { readFileSync, writeFileSync, mkdirSync, statSync } from 'node:fs'
import { execFileSync } from 'node:child_process'
import { join } from 'node:path'
import assert from 'node:assert/strict'
import { magick, sha256, slices } from './sheets.mjs'

const read = f => JSON.parse(readFileSync(f))
function bounds(frame, w, h, threshold=100) {
  let x=w,y=h,r=-1,b=-1
  for(let i=3;i<frame.length;i+=4) if(frame[i]>=threshold){
    const p=(i-3)/4,col=p%w,row=Math.floor(p/w)
    x=Math.min(x,col); r=Math.max(r,col); y=Math.min(y,row); b=Math.max(b,row)
  }
  assert(r>x && b>y)
  return {x,y,w:r-x+1,h:b-y+1}
}
const rgba = f => magick(f,'-depth','8','rgba:-')
function cell(sheet, columns, side, index, input){
  const offset = (index%columns + Math.floor(index/columns)*side*columns)*side*4
  const buffer = input ?? Buffer.alloc(side*side*4)
  for(let y=0;y<side;y++){
    const i=offset+y*side*columns*4
    if(input) buffer.copy(sheet,i,y*side*4,(y+1)*side*4)
    else sheet.copy(buffer,y*side*4,i,i+side*4)
  }
  return buffer
}
function encode(data,w,h,dest,q=79) {
  execFileSync('magick',['-size',w+'x'+h,'-depth','8','rgba:-','-strip','-quality',String(q),
    '-define','webp:method=5','-define','webp:alpha-quality=100',dest],
    { input:data, env:{...process.env,MAGICK_THREAD_LIMIT:'1'} })
  const image=rgba(dest)
  assert.equal(image.length,data.length)
  return image
}
function fit(source,side,target){
  const {path,rect,alpha}=source
  const {x,y,w,h}=rect
  const size=target.w+'x'+target.h
  const crop=w+'x'+h+'+'+x+'+'+y
  const s=Math.min(target.w/w,target.h/h)
  const rw=Math.round(w*s),rh=Math.round(h*s)
  const left=Math.round(target.x+(target.w-rw)/2)
  const top=target.y+target.h-rh
  assert(left>=1 && left+rw<side && top>=1 && top+rh<side,path+' '+JSON.stringify(target))
  const image=magick(path,'-crop',crop,'+repage','-channel','A','-level',alpha+'%,99%','+channel',
    '-filter','Mitchell','-resize',size,'-gravity','northwest','-background','none',
    '-extent',side+'x'+side+'-'+left+'-'+top,'-depth','8','rgba:-')
  assert.equal(image.length,side*side*4)
  return image
}
export function packBanks({art,look,banks,portrait,position,annotate,prepare,render}){
  const provenance=read(art+'/fuentes/origen.json')
  const sources=new Map()
  for(const {file,frames,alpha=19,ages=provenance.order,grid=provenance.grid,skip=[]} of provenance.sheets){
    const [cols,rows]=grid.split('x').map(Number)
    const path=art+'/fuentes/'+file
    assert.equal(cols*rows,ages.length*frames.length)
    slices(path,cols,rows,Math.round(alpha*2.55)+5).forEach((rect,i)=>{
      const key=frames[i%frames.length]
      if(!key||skip.includes(i))return
      const name=ages[Math.floor(i/frames.length)]+'-'+key
      assert(!sources.has(name),name)
      sources.set(name,{file,index:i,path,rect,alpha})
    })
  }
  // Articulated looks render a full cell at build time instead of fitting a single cutout.
  const source=(age,key)=>sources.get(age+'-'+key) ?? render?.source(age,key)
  const inApp=process.argv.includes('--app')
  const dest=(inApp?'app/src/main/assets/looks/':'build/coleccion-02/')+look
  const evidence=['age,pose,source,index,x,y,w,h,landmark']
  const files={},meta={}
  for(const age of provenance.order){
    const dir=join(dest,age)
    const folder=join(provenance.poses,age)
    mkdirSync(dir,{recursive:true})
    const frames=meta[age]={}
    for(const {id,name,filename} of banks){
      const json=read(join(folder,name+'.json'))
      const {frameCount,frameWidth:side,columns,rows}=json
      assert(side===json.frameHeight && frameCount<=columns*rows)
      const w=side*columns,h=side*rows
      const base=rgba(join('app/src/main/assets',json.atlasPath))
      assert.equal(base.length,w*h*4)
      const out=Buffer.alloc(base.length)
      for(let i=0;i<frameCount;i++){
        const key=id+i
        const src=source(age,key)
        assert(src,age+'-'+key)
        const box=bounds(cell(base,columns,side,i),side,side)
        const frame=render ? render.cell(age,key,side) : fit(src,side,position({age,key,box,side,i,src}))
        assert.equal(frame.length,side*side*4)
        prepare?.({age,key,side,frame})
        cell(out,columns,side,i,frame)
      }
      const result=encode(out,w,h,join(dir,filename))
      json.atlasPath='looks/'+look+'/'+age+'/'+filename
      for(let i=0;i<frameCount;i++){
        const key=id+i,src=source(age,key)
        const data=cell(result,columns,side,i)
        const box=bounds(data,side,side)
        const edge=bounds(data,side,side,1)
        assert(edge.x>0 && edge.y>0 && edge.x+edge.w<side && edge.y+edge.h<side,age+'-'+key+' edge')
        const note=annotate({age,key,i,data,box,side,json}) ?? ''
        evidence.push([age,key,src.file,src.index,box.x,box.y,box.w,box.h,note].join(','))
        frames[key]={file:filename,side,x:i%columns*side,y:Math.floor(i/columns)*side}
      }
      writeFileSync(join(dir,name+'.json'),JSON.stringify(json)+'\n')
      for(const path of [filename,name+'.json']) files[age+'/'+path]=sha256(join(dir,path))
    }
    const {size,key,file}=portrait
    const box=bounds(rgba(join(folder,file)),size,size)
    const icon=render ? render.cell(age,key,size) : fit(source(age,key),size,box)
    prepare?.({age,key,side:size,frame:icon})
    const image=encode(icon,size,size,join(dir,file),88)
    const p=bounds(image,size,size,1)
    assert(p.x>1 && p.y>1 && p.x+p.w<size-1 && p.y+p.h<size-1)
    files[age+'/'+file]=sha256(join(dir,file))
  }
  const file=path=>statSync(join(dest,path)).size
  const bytes=Object.keys(files).reduce((n,f)=>n+file(f),0)
  const reports=inApp?art:dest
  writeFileSync(join(reports,'poses.js'),'const bank = '+JSON.stringify(meta)+'\n')
  writeFileSync(join(reports,'atlas.csv'),evidence.join('\n')+'\n')
  writeFileSync(join(reports,'huellas.json'),JSON.stringify(files,null,2)+'\n')
  console.log(look,bytes,'bytes',evidence.length-1,'poses')
}
