import {readFileSync,readdirSync,statSync} from "node:fs";
import {join} from "node:path";
import {execFileSync} from "node:child_process";
import {createHash} from "node:crypto";
import assert from "node:assert/strict";

const root="docs/companion/corgi-explorador/fase4", pack=join(root,"pack");
const manifest=JSON.parse(readFileSync(join(pack,"manifest.json")));
const digest=file=>createHash("sha256").update(readFileSync(file)).digest("hex");
const table=name=>readFileSync(join(root,name+".csv"),"utf8").trim().split(/\r?\n/).slice(1).map(s=>s.split(","));
const files=["manifest.json"];
function read(file,height=1536,width=1024) {
    const bytes=execFileSync("magick",[file,"-depth","8","rgba:-"],{maxBuffer:8*1024*1024});
    assert.equal(bytes.length,height*width*4);
    return bytes;
}
function part(spec,icon=false){
    const file=join(pack,spec.file);
    assert.equal(digest(file),spec.sha256);
    files.push(spec.file);
    return icon?read(file,128,128):read(file,256);
}
const expected={2:99,3:94,12:87,13:276,14:84};
assert.deepEqual(manifest.operation,{skipAlpha:0,clearAlpha:1,replaceMinAlpha:2});
assert.equal(manifest.format,"replacement-strips");
let count=0;
for(const [age,key,dir] of [["bebe","baby","app/src/main/assets/pets/corgi/baby"],["adulto","adult","app/src/carePreview/assets/pets/corgi"]]) {
    const stage=manifest.stages[key];
    part(stage.icon,true);
    for(const name of ["corgi_motion_v2","care_v1"]) {
        const file=join(dir,name);
        const info=stage.sheets[name];
        assert.equal(digest(file+".png"),info.baseSha256);
        assert.equal(digest(file+".json"),info.specSha256);
        assert.equal(JSON.parse(readFileSync(file+".json")).frameCount,info.frames);
        const base=read(file+".png"), image=Buffer.from(base), target=read(join(root,"masters",age+"-"+name+".png"));
        assert.equal(info.parts.length,6);
        for(const [row,spec] of info.parts.entries()) {
            const data=part(spec);
            for(let i=0;i<data.length;i+=4) {
                const alpha=data[i+3];
                if(alpha===0) continue;
                image.writeUInt32LE(alpha===1?0:data.readUInt32LE(i),row*data.length+i);
            }
        }
        assert(image.equals(target),age+" "+name+" failed lossless reconstruction");
        for(let cell=0;cell<24;cell++) {
            let removed=0, bottom=0, prior=0;
            for(let y=0;y<256;y++) for(let x=0;x<256;x++) {
                const j=4*((Math.floor(cell/4)*256+y)*1024+256*(cell%4)+x)+3;
                if(image[j]!==base[j]) {
                    assert.equal(image[j],0);
                    removed++;
                }
                if(x===0||y===0||x===255||y===255) assert.equal(image[j],0);
                if(image[j]>12) bottom=y+1;
                if(base[j]>12) prior=y+1;
            }
            assert.equal(removed,key==="adult"&&name==="care_v1"?expected[cell]??0:0);
            assert.equal(bottom,prior);
            if(cell<info.frames){assert(bottom>0);count++} else assert.equal(bottom,0);
        }
    }
}
assert.equal(count,94);
assert.deepEqual(files.sort(),readdirSync(pack).sort());
const bytes=files.reduce((sum,file)=>sum+statSync(join(pack,file)).size,0);
const [,full,delta]=table("sizes").at(-1);
assert.equal(bytes,+delta);
assert(bytes<=0.7*full && bytes<4*1024*1024);
console.log(count,"cells verified,",bytes,"bytes in",files.length,"files");
const pixels=table("pixels"), load=table("load");
assert.equal(pixels.length,4);
assert(pixels.every(r=>r.slice(2).every(v=>v==="0")));
assert.equal(load.length,56);
for(const mode of ["A","B"]) {
    const times=load.filter(r=>r[3]===mode && +r[0]>0).map(r=>+r[4]/1000).sort((a,b)=>a-b);
    assert.equal(times.length,24);
    console.log(mode,"median ms",(times[11]+times[12])/2,"range",times[0],times.at(-1));
}
