import {execFileSync} from "node:child_process"
import {writeFileSync} from "node:fs"
const docs="docs/companion/bloop-ilusionista/"
const images=["previa","hardware","compacto","farol","magia","desktop","home"]
const report=["panel,changedPixels,left,top,right,bottom"]
for(const name of images) {
    const file=i=>docs+"fase"+i+"/oneplus/"+name+".png"
    const size=i=>execFileSync("magick",["identify","-format","%w %h",file(i)]).toString()
    if(size(4)!==size(5))throw Error(name)
    const [width,height]=size(5).split(" ").map(Number)
    const pixels=i=>execFileSync("magick",[file(i),"-depth","8","rgba:-"],{maxBuffer:width*height*4+100})
    const a=pixels(4), b=pixels(5)
    let count=0,x0=width,y0=height,x1=0,y1=0
    for(let i=0;i<width*height;i++) {
        if(a.readUInt32LE(i*4)===b.readUInt32LE(i*4))continue
        const x=i%width, y=Math.floor(i/width)
        count++
        x0=Math.min(x,x0);x1=Math.max(x,x1)
        y0=Math.min(y,y0);y1=Math.max(y,y1)
    }
    report.push([name,count,...(count?[x0,y0,x1,y1]:["","","",""])].join(","))
}
writeFileSync(docs+"fase5/oneplus/diferencias.csv",report.join("\n")+"\n")
