import {readFileSync as file,writeFileSync as save,copyFileSync as cp,realpathSync,readdirSync} from "node:fs"
const docs="docs/companion/corgi-bombero/"
const integrated=process.argv.includes('--fase5')
const phase=integrated?'fase-5':'fase-4'
const out=docs+phase+"/oneplus/"
const visual=realpathSync(process.argv[2])
const memory=realpathSync(integrated?process.argv[2]:process.argv[3]||process.argv[2])
const src=memory+"/screens/perfil/"
const text=f=>file(f,"utf8").trim()
const check=(value,id)=>{ if(!value)throw Error(id) }
// No publicar una comparación entre la app de prueba y una exportación posterior distinta.
const pack=docs+'fase-4/pack/'
const index=JSON.parse(text(pack+'manifest.json'))
const files=['manifest.json']
for (const stage of ['baby','adult']) {
    const meta=index.stages[stage]
    const banks=Object.entries(meta.files)
    check(banks.length===5 && banks.reduce((total,[,v])=>total+v.frames,0)===74,stage)
    for (const [name,info] of banks) {
        const path=stage+'/'+name+'.webp'
        check(file(pack+path).length===info.bytes,path)
        files.push(path)
    }
    files.push(stage+'/care_v1.json',stage+'/corgi_motion_v2.json')
}
let size=0
for (const path of files) {
    const data=file(pack+path)
    size+=data.length
    for (const dir of new Set([visual,memory])) {
        check(data.equals(file(dir+'/../app/src/main/assets/looks/corgi_bombero/'+path)),path)
    }
}
check(size<=2*1024*1024 && readdirSync(pack,{recursive:true}).length===files.length+2,'Contenido del paquete')
console.log('Paquete verificado en bytes',size)
if (integrated) check(/OK \(15 tests\)/.test(text(visual+'/tests.log')),'Integración incompleta')
else check(/OK \((7|11) tests\)/.test(text(visual+'/tests.log')) && /OK \((4|11) tests\)/.test(text(memory+'/tests.log')),'Revisar el registro')
const rows=f=>text(src+f+'.csv').split('\n').slice(1).map(s=>s.split(','))
const median=a=>a.slice().sort((x,y)=>x-y)[1]
const stat=(xs)=>[Math.min(...xs),median(xs),Math.max(...xs)]
const owners=rows('propietarios'), masks=rows('mascaras'), strips=rows('filas'), mem=rows('memoria'), hw=rows('hardware')
check(owners.length===24 && owners.every(a=>a.at(-1)==="true"),'Liberación')
check(strips.length===12 && strips.every(a=>a[4]==0 && a[5]<=2),'Filas')
check(masks.length===148 && masks.every(a=>+a[4]>.97 && +a[5]<=2.1),'Siluetas')
check(mem.length===90 && hw.length===24,'Número de recorridos')
for(const name of ["samples","gestos"]) {
    check(text(out+name+'.csv')===text(docs+'fase-3/oneplus/'+name+'.csv'),name)
}
const report=['stage,scenario,phase3Bytes,phase4Bytes,savedPercent']
const gpu=['stage,pack,metric,minKiB,medianKiB,maxKiB']
for (const stage of ['BABY','ADULT']) {
    const bone=name=>text(docs+name+'/oneplus/'+stage+'-hueso.csv').split('\n').slice(1).map(s=>s.split(','))
    const orig=bone('fase-3'), after=bone(phase)
    check(orig.length===after.length && orig.every((a,i)=>a.slice(0,7).join()==after[i].slice(0,7).join()),"Tiempo del hueso")
    const error=Math.max(...orig.map((a,i)=>Math.hypot(+a[7]-after[i][7],+a[8]-after[i][8])))
    check(error<1,'Mordida')
    const data=mem.filter(a=>a[1]===stage)
    const cases=new Set(data.map(a=>a[2]))
    check(cases.size===15,'Cobertura')
    for (const id of cases){
        const values=data.filter(a=>a[2]===id)
        const old=+values[0][3], now=+values[0][4]
        check(values.length===3 && values.every(a=>a[3]==old && a[4]==now && now<old),id)
        report.push([stage,id,old,now,(100*(1-now/old)).toFixed(2)].join(','))
    }
    for (const pack of ['png','webp']){
        cp(src+stage+'-'+pack+'.png',out+stage+'-'+pack+'.png')
        const samples=hw.filter(r=>r[1]===stage&&r[2]===pack)
        for(const [id,index] of [['pss',4],['graphics',5],['native',6]]){
            const deltas=[0,1,2].map(n=>{
                const run=samples.filter(r=>r[0]==n)
                check(run.length===2 && run[0][3]==='blank' && run[1][3]==='drawn','Lectura de memoria')
                const combined=data.find(r=>r[0]==n && r[2]==='together')
                check(+run[0][7]===0 && run[1][7]===combined[pack==='png'?3:4],'Atlas de la captura')
                const delta=(+run[1][index]-run[0][index])/(index===6?1024:1)
                check(Number.isFinite(delta),'Métrica ausente')
                return Math.round(delta)
            })
            gpu.push([stage,pack,id,...stat(deltas)].join(','))
        }
    }
    console.log(stage,'desviación del hueso',error)
}
for (const key of ["memoria","hardware","mascaras","filas","propietarios"])cp(src+key+'.csv',out+key+'.csv')
cp(memory+'/tests.log',out+'pruebas-memoria.log')
save(out+'resumen.csv',report.join('\n')+'\n')
save(out+'deltas.csv',gpu.join('\n')+'\n')
console.log('IoU mínimo',Math.min(...masks.map(r=>+r[4])),'Cambio de suelo',Math.max(...masks.map(r=>+r[5])))
console.log(gpu.join('\n'))
