import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { join } from "node:path";

function csv(name) {
    return readFileSync(join(process.argv[2],name+".csv"),"utf8").trim().split(/\r?\n/).slice(1).map(s=>s.split(","));
}
const cells=csv("control"), samples=csv("frames");
assert.equal(cells.length,46);
assert.equal(samples.length,3000);
for (const stage of ["bebe","adulto"]) {
    const poses=cells.filter(row=>row[0]===stage);
    const keys=new Set(poses.map(row=>row[1]));
    assert.equal(keys.size,23);
    for(const [,key,changed,alpha,edge,,drift] of poses){
        assert(+changed>3500 && +alpha===0 && +edge===0 && +drift===0,key);
    }
    const frames=samples.filter(row=>row[1]===stage);
    assert.equal(frames.length,1500);
    assert.deepEqual(new Set(frames.map(row=>row[2])),keys);
    for(let i=0;i<frames.length;i++) assert.equal(+frames[i][0],20*i);
    for(let i=0;i<500;i++){
        const [ms,,key,flip,label,x]=frames[i];
        const mirror=frames[i+500];
        assert.equal(mirror[2],key);
        assert.notEqual(mirror[3],flip);
        assert.equal(mirror[4],label);
        assert(Math.abs(+x + Number(mirror[5])) < 0.0001);
        if(label==="Marcha") assert.equal(key,"M"+(10+Math.floor((+ms%2120)/130)%4));
    }
    function sequence(from,to) {
        return frames.filter(([ms])=>+ms>=from&&+ms<to).map(row=>row[2])
          .filter((key,i,a)=>i===0||key!==a[i-1]).join(" ");
    }
    for (const start of [1560,3680]) assert.equal(sequence(start,start+560),"M0 M20 M21 M22 M21 M20 M0");
    assert.equal(sequence(5800,10000),"M0 M15 M16 M17 C16 C17 C18 C19 C18 C17 C16 M17 M16 M15 M0");
    assert.equal(sequence(20000,22800),"M17 M18 M19 M18 M17");
    assert.equal(sequence(22800,25800),"C8 C9 C10 C9 C10 C11");
    console.log(stage,"OK",keys.size,"poses,",frames.length,"samples. Walk:",sequence(0,1560));
}
