import assert from "node:assert/strict";
import { execFileSync } from "node:child_process";
import { readFileSync, writeFileSync, copyFileSync, renameSync } from "node:fs";
import { join } from "node:path";

// Run from the repository root. Supplying the device files directory also builds the movie.
const out = "docs/companion/corgi-explorador/fase3";
const source = process.argv[2];
const ages = {bebe:"app/src/main/assets/pets/corgi/baby", adulto:"app/src/carePreview/assets/pets/corgi"};
const banks = {M:"corgi_motion_v2", C:"care_v1"};
const read = file => readFileSync(file, "utf8");
const sheets = Object.entries(ages).flatMap(([age,dir]) => Object.entries(banks).map(([bank,name]) => ({
    age, dir, bank, name, file:age+"-"+name+".png", spec:JSON.parse(read(join(dir,name+".json")))
})));
function pixels(file) {
    const bytes = execFileSync("magick",[file,"-depth","8","rgba:-"],{maxBuffer:8*1024*1024});
    assert.equal(bytes.length,1024*1536*4);
    return bytes;
}
function verify(sheet,log) {
    const {dir,age,bank,name,file,spec} = sheet;
    const original = pixels(join(dir,name+".png"));
    const dressed = pixels(join(out,file));
    assert.deepEqual([spec.frameWidth,spec.frameHeight,spec.columns,spec.rows],[256,256,4,6]);
    assert.equal(spec.frameCount, bank==="M"?23:24);
    for(const clip of spec.clips) assert(clip.frames.every(i => i>=0 && i<spec.frameCount));
    for(let i=0;i<24;i++) {
        const id=age+","+bank+i;
        let changed=0, bottom=0;
        for(let y=0;y<256;y++) for(let x=0;x<256;x++) {
            const j=((Math.floor(i/4)*256+y)*1024+i%4*256+x)*4;
            const a=original[j+3];
            assert.equal(dressed[j+3],a,id);
            if(i===spec.frameCount || x===0 || y===0 || x===255 || y===255) assert.equal(a,0,id);
            if(a>12) bottom=y+1;
            if(a>219 && original.readUInt32LE(j)!==dressed.readUInt32LE(j)) changed++;
            if(age==="bebe" && bank==="M" && (i===1 || i===9)) {
                assert.equal(dressed.readUInt32LE(j),dressed.readUInt32LE((y*1024+x)*4),id);
            }
        }
        if(i===spec.frameCount) continue;
        assert(changed>3500,id);
        const row=log.get(id);
        assert(row && row[0]>3500,id);
        assert.deepEqual(row.slice(1),[0,0,bottom,0],id);
        log.delete(id);
    }
    console.log(file, spec.frameCount, "OK");
}

const care=sheets.filter(s=>s.bank==="C").map(s=>s.spec.clips);
assert.deepEqual(care[0],care[1]);
const sequence=[];
for(const side of ["R","L"]) {
    for(const clip of care[0]) {
        assert.equal(clip.frameDurationMs,500);
        for(const index of clip.frames) sequence.push([side,"C"+index,clip.id]);
    }
    // A contact sheet in index order, not a new animation clip.
    for(let i=0;i<23;i++) sequence.push([side,"M"+i,"gallery"]);
}
assert.equal(new Set(sequence.map(([side,key])=>side+key)).size,94);
const timeline=["ms,orientation,key,clip",...sequence.map((entry,i)=>[500*i,...entry].join(","))].join("\n")+"\n";
const movie=join(out,"comparativa.mp4");
if(source) {
    for(const file of [...sheets.map(s=>s.file),"control.csv"]) copyFileSync(join(source,file),join(out,file));
    copyFileSync(join(source,"panels","RC6.png"),join(out,"juego.png"));
    copyFileSync(join(source,"panels","RC13.png"),join(out,"aseo.png"));
    writeFileSync(join(out,"secuencia.csv"),timeline);
    const input=Buffer.concat(sequence.map(([side,key])=>readFileSync(join(source,"panels",side+key+".png"))));
    execFileSync("ffmpeg",["-v","error","-y","-f","image2pipe","-framerate","2","-c:v","png","-i","-",
        "-an","-vf","fps=24,format=yuv420p","-c:v","libx264","-threads","4","-crf","14","-g","12","-movflags","+faststart",movie+".tmp.mp4"],{input,timeout:60000});
    renameSync(movie+".tmp.mp4",movie);
}
assert.equal(read(join(out,"secuencia.csv")),timeline);
const rows=read(join(out,"control.csv")).trim().split(/\r?\n/).slice(1);
assert.equal(rows.length,94);
const log=new Map(rows.map(line=>{
    const [age,key,...values]=line.split(",");
    return [age+","+key,values.map(Number)];
}));
for(const sheet of sheets) verify(sheet,log);
assert.equal(log.size,0);
const info=JSON.parse(execFileSync("ffprobe",["-v","error","-of","json","-show_streams",movie]));
assert.equal(info.streams.length,1);
const video=info.streams[0];
assert.deepEqual([video.width,video.height,+video.duration,+video.nb_frames],[960,640,sequence.length/2,sequence.length*12]);
console.log("94 cells, 2 empty reserves, 94 review panels,",video.duration,"seconds");
