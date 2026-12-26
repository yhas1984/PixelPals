import {readdirSync,readFileSync} from "node:fs"
import {crc32} from "node:zlib"
const root="build/bloop-ilusionista/fase4/android/captures/"
const paths=readdirSync(root,{recursive:true}).filter(x=>x.endsWith(".png"))
for(const path of paths){
    const data=readFileSync(root+path)
    if(data.toString("hex",0,8)!=="89504e470d0a1a0a") throw Error(path)
    let off=8
    while(off<data.length){
        const next=off+12+data.readUInt32BE(off)
        if(next>data.length || crc32(data.subarray(off+4,next-4))!==data.readUInt32BE(next-4)) throw Error(path)
        off=next
    }
    if(data.toString("ascii",off-8,off-4)!=="IEND") throw Error(path)
}
if(paths.length!==1900) throw Error("Faltan capturas en la revisión de Bloop, total "+paths.length)
console.log(paths.length,"PNG verificados")
for(const [dir,log,cols] of [["care","samples",5],["magic","flight",4]]){
    const rows=readFileSync(root+dir+"/"+log+".csv","utf8").trim().split("\n").slice(1)
    for(const row of rows){
        const parts=row.split(",")
        if(dir==="care" && parts[3]==="true")continue
        const n=parts[cols-1].padStart(dir==="care"?2:3,"0")
        const file=dir+"/"+parts.slice(0,3).join("-")+"-"+n+".png"
        if(!paths.includes(file))throw Error(file)
    }
}
