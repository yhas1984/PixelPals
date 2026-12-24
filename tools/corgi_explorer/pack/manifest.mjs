import {createHash} from "node:crypto";
import {join} from "node:path";
import {readFileSync,writeFileSync,statSync,readdirSync} from "node:fs";
import assert from "node:assert/strict";
const out=process.argv[2];
const digest=p=>createHash("sha256").update(readFileSync(p)).digest("hex");
const stages={bebe:"app/src/main/assets/pets/corgi/baby",adulto:"app/src/carePreview/assets/pets/corgi"};
const sizes=new Map();
for (const mode of ["A","B"]) {
    const dir=join(out,mode);
    const manifest={schema:1,id:"corgi_explorer",pet:"corgi",format:mode==="A"?"webp":"replacement-strips",stages:{}};
    if(mode==="B") manifest.operation={skipAlpha:0,clearAlpha:1,replaceMinAlpha:2};
    const files=[];
    const register=name=>{
        files.push(name);
        return {file:name,sha256:digest(join(dir,name))};
    };
    for(const [age,base] of Object.entries(stages)){
        const stage={icon:register(age+".webp"),sheets:{}};
        manifest.stages[age==="bebe"?"baby":"adult"]=stage;
        for(const name of ["corgi_motion_v2","care_v1"]){
            const id=age+"-"+name;
            const spec=join(base,name+".json");
            const {frameCount,frameWidth,frameHeight,columns,rows}=JSON.parse(readFileSync(spec));
            assert.deepEqual([frameWidth,frameHeight,columns,rows],[256,256,4,6]);
            assert.equal(frameCount,name==="care_v1"?24:23);
            const sheet={frames:frameCount,specSha256:digest(spec)};
            if(mode==="B") sheet.baseSha256=digest(join(base,name+".png"));
            sheet.parts=mode==="A"?[register(id+".webp")]:Array.from({length:6},(_,i)=>register(id+"-"+i+".webp"));
            stage.sheets[name]=sheet;
        }
    }
    writeFileSync(join(dir,"manifest.json"),JSON.stringify(manifest)+"\n");
    files.push("manifest.json");
    assert.deepEqual(files.sort(),readdirSync(dir).sort());
    let total=0;
    for(const key of ["bebe-corgi_motion_v2","bebe-care_v1","adulto-corgi_motion_v2","adulto-care_v1","bebe.webp","adulto.webp","manifest.json"]){
        const bytes=files.filter(f=>f.startsWith(key)).reduce((n,f)=>n+statSync(join(dir,f)).size,0);
        if(!sizes.has(key)) sizes.set(key,[]);
        sizes.get(key).push(bytes);
        total+=bytes;
    }
    if(!sizes.has("total")) sizes.set("total",[]);
    sizes.get("total").push(total);
}
const csv="asset,full_webp_bytes,replacement_bytes,saving_percent\n"+Array.from(sizes,([key,[a,b]])=>[key,a,b,(100-100*b/a).toFixed(2)].join(",")).join("\n")+"\n";
writeFileSync(join(out,"sizes.csv"),csv);
console.log(csv);
