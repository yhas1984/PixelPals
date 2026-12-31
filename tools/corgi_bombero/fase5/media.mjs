import {execFileSync} from "node:child_process"
import {readFileSync as file,writeFileSync as save,copyFileSync as cp,realpathSync} from "node:fs"
const run=realpathSync(process.argv[2])
const out="docs/companion/corgi-bombero/fase-5/oneplus/"
const src=run+"/screens/perfil/"
const check=(v,id)=>{ if(!v)throw Error(id) }
const rows=name=>file(src+name+".csv","utf8").trim().split("\n").slice(1).map(s=>s.split(","))
const trace=rows('integracion')
const owners=rows('owners')
check(owners.length===8 && owners.every(row=>row.slice(7).join()==="true,true,true"),"Cierre incompleto")
for (const name of ["integracion","owners"]) cp(src+name+".csv",out+name+".csv")
const report=["stage,host,heading,samples,poses,desktopLiftPx"]
const encode=["-pix_fmt","yuv420p","-c:v","libx264","-threads","4","-preset","veryfast","-crf","15","-movflags","+faststart"]
const ff=(...args)=>execFileSync("ffmpeg",["-nostdin","-hide_banner","-loglevel","error","-y","-filter_complex_threads","2",...args],{stdio:"inherit"})
const clips=[]
for (const side of ["right","left"]) {
    const files=[]
    const layers=[]
    let ix=0
    for(const host of ["home","desktop"]) for(const age of ["BABY","ADULT"]) {
        const part=trace.filter(r=>r[0]===age && r[1]===host && r[2]===side)
        check(new Set(part.map(row=>row[4])).size===7 && part.every((r,i)=>+r[3]===+part[0][3]+i),"Faltan poses")
        const start=+part[0][3]
        const lift=Math.max(...part.map(r=>+r[6]))
        report.push([age,host,side,part.length,7,host==='desktop'?lift:''].join(","))
        files.push("-framerate","25","-start_number",""+start,"-i",src+age+"-"+host+"-"+side+"-%02d.png")
        layers.push("["+ix+":v]scale=600:-2:flags=lanczos,setsar=1,tpad=stop_mode=clone:stop_duration=2,trim=end_frame=42[b"+ix+"]")
        ix++
    }
    const label=(title,x,y,size,color)=>"drawtext=fontfile=/usr/share/fonts/truetype/lato/Lato-Bold.ttf:text='"+title+"':fontsize="+size+":x="+x+":y="+y+":fontcolor="+color
    layers.push("[b0][b1][b2][b3]xstack=inputs=4:layout=0_0|608_0|0_504|608_504:fill=0x101c32,"+
        "pad=1248:878:20:78:0x101c32,"+[
            label("INICIO    /    Persecución",20,21,24,"0xffcd6c"),
            label("Bebé",20,51,19,"0xfff6df"),label("Adulto",628,51,19,"0xfff6df"),
            label("CORGI BOMBERO     ·     ONEPLUS NE2213",802,27,19,"0x9de8d9"),
            label("ESCRITORIO    /    Impulso lateral",20,546,22,"0xffcd6c")
        ].join(",")+"[v]")
    const path=run+"/"+side+".mp4"
    ff(...files,"-filter_complex",layers.join(";"),"-map","[v]",...encode,path)
    clips.push("file '"+path+"'")
}
save(out+"saltos.csv",report.join("\n")+"\n")
save(run+"/saltos.txt",clips.join("\n")+"\n")
ff("-f","concat","-safe","0","-i",run+"/saltos.txt","-c","copy","-movflags","+faststart",out+"saltos.mp4")
ff("-ss","0.80","-i",out+"saltos.mp4","-frames:v","1",out+"saltos.png")
ff("-framerate","25/2","-i",src+"growth-%03d.png",...encode,out+"evolucion.mp4")
for(const i of ["012","051","072","112"]) cp(src+"growth-"+i+".png",out+"growth-"+i+".png")
for(const movie of ["saltos","evolucion","rescate","cuidados"]) ff("-xerror","-i",out+movie+".mp4","-f","null","-")
console.log(report.join("\n"))
