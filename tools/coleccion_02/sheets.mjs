// Pack original transparent sheets. Run from repository root with Node and ImageMagick 7.
import { readFileSync } from 'node:fs'
import { execFileSync } from 'node:child_process'
import { createHash } from 'node:crypto'
import assert from 'node:assert/strict'

export const magick = (...args) => execFileSync('magick', args, {
  maxBuffer: 16*1024*1024, env: {...process.env, MAGICK_THREAD_LIMIT:'1'}
})
export const sha256 = path => createHash('sha256').update(readFileSync(path)).digest('hex')
// Find an empty scanline near each nominal grid line. Never cut into an ear or whisker.
export function slices(file, cols, rows, threshold = 12) {
  const [w,h] = magick('identify','-format','%w %h', file).toString().split(' ').map(Number)
  const alpha = magick(file,'-alpha','extract','-depth','8','gray:-')
  assert.equal(alpha.length, w*h)
  const lines = (size,n,clear) => Array.from({length:n+1}, (_,i) => {
    if (i===0 || i===n) return i===0 ? 0 : size
    const base = Math.round(i*size/n)
    for (let d=0; d<size/n/6; d++) for (const p of [base+d,base-d]) {
      if (clear(p-1) && clear(p)) return p
    }
    throw Error('Overlapping cells at '+file+' / '+base)
  })
  const xs = lines(w,cols,x=>{
    for(let i=x;i<alpha.length;i+=w) if(alpha[i]>=threshold)return false
    return true
  })
  const regions = []
  for (let c=0;c<cols;c++) {
    const ys=lines(h,rows,y=>!alpha.subarray(y*w+xs[c],y*w+xs[c+1]).some(a=>a>=threshold))
    for (let r=0;r<rows;r++) {
      let x1=w,x2=-1,y1=h,y2=-1
      for(let y=ys[r];y<ys[r+1];y++) for(let x=xs[c];x<xs[c+1];x++) {
        if(alpha[y*w+x]<threshold)continue
        x1=Math.min(x1,x); x2=Math.max(x2,x); y1=Math.min(y1,y); y2=Math.max(y2,y)
      }
      assert(x1>0 && y1>0 && x2<w-1 && y2<h-1 && x2-x1>100 && y2-y1>100, file+' '+[c,r,x1,x2,y1,y2])
      regions[r*cols+c]={x:x1-1,y:y1-1,w:x2-x1+3,h:y2-y1+3}
    }
  }
  return regions
}

