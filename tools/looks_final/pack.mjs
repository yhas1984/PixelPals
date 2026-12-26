import fs from 'node:fs'
import {execFileSync} from 'node:child_process'
import assert from 'node:assert/strict'

// Pack illustrated sheets into Android assets. Preserve existing cell cameras and clip indices.
const work = 'build/looks-final'
const lookNames = {angel:'mensajero',diablillo:'pirata',yuki:'aviador',menta:'princesa',tela:'costurera'}
const magick = (args, input) => execFileSync('magick', args, {input, maxBuffer: 128 << 20})
const rgba = (w,h) => ['-size',w+'x'+h,'-depth','8','rgba:-']
const image = file => {
    const [w,h] = magick(['identify','-format','%w %h',file]).toString().split(' ').map(Number)
    const data = magick([file,'-alpha','on','-depth','8','rgba:-'])
    assert.equal(data.length,w*h*4)
    return {w,h,data}
}
function bounds(w,h) {
    return {left:w,right:-1,top:h,bottom:-1,area:0}
}
function add(b,x,y) {
    b.left=Math.min(b.left,x); b.right=Math.max(b.right,x)
    b.top=Math.min(b.top,y); b.bottom=Math.max(b.bottom,y); b.area++
}
function dims(b) {
    return [b.right-b.left+1,b.bottom-b.top+1]
}
function reference(img,cols,rows,n) {
    const {w,h,data}=img
    const cw=w/cols,ch=h/rows
    const x0=n%cols*cw,y0=Math.floor(n/cols)*ch
    const b=bounds(w,h)
    for (let y=Math.ceil(y0);y<y0+ch;y++) for(let x=Math.ceil(x0);x<x0+cw;x++)
        if(data[4*(y*w+x)+3]>=80) add(b,x,y)
    assert.ok(b.area>0,n+' empty original')
    const [bw,bh]=dims(b)
    return {cx:((b.left+b.right+1)/2-x0)/cw,cy:((b.top+b.bottom+1)/2-y0)/ch,
        bottom:(b.bottom+1-y0)/ch,width:bw/cw,height:bh/ch}
}
// Track alpha islands, so extending wings and thin tails can cross nominal grid lines.
function split(img,cols,rows,count,label) {
    const {w,h,data}=img
    const cw=w/cols,ch=h/rows
    const components=[]
    const tags=new Int32Array(w*h),queue=new Int32Array(w*h)
    let id=0
    for(let i=0;i<tags.length;i++) {
        if(tags[i]||data[i*4+3]<80)continue
        const b=bounds(w,h)
        tags[i]=++id;queue[0]=i;let end=1
        for(let at=0;at<end;at++){
            const cur=queue[at],x=cur%w,y=Math.floor(cur/w)
            if(data[4*cur+3]>=72)add(b,x,y)
            for(let yy=Math.max(0,y-1);yy<=Math.min(h-1,y+1);yy++)
                for(let xx=Math.max(0,x-1);xx<=Math.min(w-1,x+1);xx++){
                    const next=yy*w+xx
                    if(!tags[next]&&data[next*4+3]>35){tags[next]=id;queue[end++]=next}
                }
        }
        if(b.area<cw*ch*.0005)continue
        const x=(b.left+b.right+1)/2,y=(b.top+b.bottom+1)/2
        components.push({...b,id,x,y,index:Math.floor(x/cw)+cols*Math.floor(y/ch)})
    }
    const cells=[]
    for(let i=0;i<count;i++){
        const x0=(i%cols+.5)*cw,y0=(Math.floor(i/cols)+.5)*ch
        const box=bounds(w,h)
        const found=components.filter(c=>c.index===i).sort((a,b)=>b.area-a.area)
        const main=found[0]
        if(!main || main.area<cw*ch*.035 || main.right-main.left>cw*1.14 || main.bottom-main.top>ch*1.16) {
            console.log('CHECK',label,i,found.map(c=>[c.left,c.top,c.right,c.bottom,c.area]))
            cells.push(null);continue
        }
        const keep=new Set()
        for(const c of found) {
            if(c!==main && (c.area<cw*ch*.001 || Math.abs(c.x-x0)>.49*cw || Math.abs(c.y-y0)>.5*ch)) continue
            add(box,c.left,c.top); add(box,c.right,c.bottom);keep.add(c.id)
        }
        if (box.left<1||box.right>=w-1||box.top<1||box.bottom>=h-1) console.log('EDGE',label,i)
        const [width,height]=dims(box)
        const raw=Buffer.alloc(width*height*4)
        for(let y=0;y<height;y++)for(let x=0;x<width;x++){
            const j=(box.top+y)*w+box.left+x
            if(keep.has(tags[j])) data.copy(raw,4*(y*width+x),4*j,4*j+4)
        }
        cells.push({width,height,raw})
    }
    return cells
}
function encode(data,w,h,file){
    magick([...rgba(w,h),'-define','webp:method=5','-quality','90',file],data)
}
function pack(label) {
    const [pet,age,care]=label.split('-')
    const file=work+'/raw/'+label+'.png'
    assert.ok(fs.existsSync(file),file)
    const base=work+'/ref/'+label
    const spec=JSON.parse(fs.readFileSync(base+'.json'))
    const {columns:cols,rows,frameCount:count}=spec
    const original=image(base+'.png')
    const source=image(file)
    const matte = {"yuki-baby-care":190,"menta-adult":150}[label]
    if(matte)for(let i=3;i<source.data.length;i+=4)source.data[i]=Math.max(0,Math.round((source.data[i]-matte)*255/(255-matte)))
    const cells=split(source,cols,rows,count,label)
    const baby=age==='baby'
    const side=care ? (baby?160:192) : pet==='tela'?160:(baby?176:192)
    const size=side*cols
    const atlas=Buffer.alloc(size*rows*side*4)
    const folder='looks/'+pet+'_'+lookNames[pet]+'/'+age
    const out='app/src/main/assets/'+folder
    fs.mkdirSync(out,{recursive:true})
    const prefix=care?'care_v1':'motion'
    let complete=true
    for(let i=0;i<count;i++){
        const cell=cells[i]
        if(!cell){complete=false;continue}
        const ref=reference(original,cols,rows,i)
        const {width:w,height:h,raw}=cell
        let ratio=ref.height/h
        if(ref.width>ref.height*1.1)ratio=ref.width/w
        // Match the source camera, allowing room for a hat and a margin for filtering.
        const factor=side*Math.min(.94/w,.94/h,ratio)
        const fw=Math.round(w*factor),fh=Math.round(h*factor)
        const left=Math.round(Math.max(3,Math.min(side-fw-3,ref.cx*side-fw/2)))
        const byBottom=care || pet==='yuki'|| pet==='tela' && (i<12||i>=32)
        const y=byBottom?ref.bottom*side-fh:ref.cy*side-fh/2
        const top=Math.round(Math.max(3,Math.min(side-fh-3,y)))
        const scaled=magick([...rgba(w,h),'-resize',fw+'x'+fh+'!','-depth','8','rgba:-'],raw)
        for(let r=0;r<fh;r++){
            const to=((Math.floor(i/cols)*side+top+r)*size+(i%cols)*side+left)*4
            scaled.copy(atlas,to,fw*r*4,fw*(r+1)*4)
        }
        if(!care && i===0) {
            magick([...rgba(w,h),'-resize','284x284','-gravity','center','-background','none','-extent','320x320','-quality','92',out+'/portrait.webp'],raw)
        }
        if(Math.abs(Math.log((fw/fh)/(ref.width/ref.height)))>.32)
            console.log('SHAPE',label,i,fw,fh,Math.round(ref.width*side),Math.round(ref.height*side))
    }
    if(!complete){process.exitCode=1;return}
    spec.atlasPath=folder+'/'+prefix+'.webp'
    if(spec.pivot)spec.pivot={x:Math.round(spec.pivot.x*side/spec.frameWidth),y:Math.round(spec.pivot.y*side/spec.frameHeight)}
    spec.frameHeight=spec.frameWidth=side
    spec.renderHints={...spec.renderHints,innerTransparentPaddingPx:3,filterBitmap:true,recommendedBleedInsetPx:1}
    delete spec.previewPath
    delete spec.qualityExceptions
    delete spec.contactAnchors
    spec.frames = spec.frames.map(({index,name}) => ({index,name}))
    if(pet==='diablillo'&&!baby&&!care){
        spec.clips.find(x=>x.id==='play').frames=[0,1]
    }
    encode(atlas,size,side*rows,out+'/'+prefix+'.webp')
    fs.writeFileSync(out+'/'+prefix+'.json',JSON.stringify(spec)+'\n')
    console.log('OK',label,count)
}
const labels=Object.keys(lookNames).flatMap(pet=>['baby','adult'].flatMap(stage=>[pet+'-'+stage,pet+'-'+stage+'-care']))
for (const label of process.argv.length===2 ? labels : process.argv.slice(2)) {
    assert.ok(labels.includes(label),label)
    pack(label)
}
