import fs from 'node:fs'
import {execFileSync} from 'node:child_process'
import assert from 'node:assert/strict'

const folders = ['angel_mensajero','diablillo_pirata','yuki_aviador','menta_princesa','tela_costurera']
const expected = [16,10,16,16,40]
const root = 'app/src/main/assets/'
let frames = 0, bytes = 0, margin = Infinity
function decode(path, width, height) {
    const data = execFileSync('magick',[path,'-alpha','extract','-depth','8','gray:-'],{maxBuffer: 8 << 20})
    assert.equal(data.length,width*height,path)
    return data
}
for (const [pos,folder] of folders.entries()) for (const stage of ['baby','adult']) {
    const dir = 'looks/'+folder+'/'+stage+'/'
    const files = fs.readdirSync(root+dir)
    assert.equal(files.length,5,dir)
    for (const file of files) bytes += fs.statSync(root+dir+file).size
    const portrait = decode(root+dir+'portrait.webp',320,320)
    assert.ok(portrait.some(a=>a>180))
    portrait.forEach((a,i)=>{ if(a>20)assert.ok(Math.min(i%320,319-i%320,Math.floor(i/320),319-Math.floor(i/320))>=16,dir) })
    for (const key of ['motion','care_v1']) {
        const path = dir+key
        const spec = JSON.parse(fs.readFileSync(root+path+'.json'))
        const {columns,rows,frameWidth:side,frameCount:count} = spec
        assert.equal(spec.petId,folder.split('_')[0])
        assert.equal(spec.atlasPath,path+'.webp')
        assert.equal(count,key==='care_v1'?24:expected[pos]+(pos===4&&stage==='adult'?3:0))
        assert.deepEqual(spec.frames.map(f=>f.index),Array.from({length:count},(_,i)=>i))
        assert.equal(spec.frameHeight,side)
        if(key==='care_v1')assert.equal(spec.anchors.length,count)
        for (const clip of spec.clips) {
            assert.ok(clip.frames.length && clip.frames.every(i=>i>=0 && i<count),path)
            assert.ok((clip.frameDurationMs??100)>0)
        }
        const alpha = decode(root+spec.atlasPath,side*columns,side*rows)
        for (let i=0;i<rows*columns;i++) {
            let pixels = 0
            for (let y=0;y<side;y++) for (let x=0;x<side;x++) {
                const a=alpha[(Math.floor(i/columns)*side+y)*side*columns+i%columns*side+x]
                if(a>20)margin=Math.min(margin,x,y,side-x-1,side-y-1)
                if(a>=128)pixels++
            }
            assert.ok(i<count ? pixels>side*side*.015 : pixels===0,path+' frame '+i)
        }
        frames+=count
    }
}
assert.ok(margin>=3)
console.log({frames,bytes,margin})
