// Combina muestras nativas sin interpolar imágenes ni reconstruir fases intermedias.
import { readFileSync, readdirSync, writeFileSync, copyFileSync, mkdirSync, realpathSync } from 'node:fs'
import { execFileSync } from 'node:child_process'
import { resolve } from 'node:path'
const run=realpathSync(process.argv[2])
const cache=run+'/screens/bombero/'
const integration=process.argv.includes("--fase5")
const compact=process.argv.includes('--fase4')
const out=resolve("docs/companion/corgi-bombero/"+(process.argv.includes('--fase5')?'fase-5':compact?"fase-4":"fase-3")+"/oneplus")
const files=readdirSync(cache)
const care=readFileSync(cache+'samples.csv','utf8').trim().split('\n').slice(1).map(l=>l.split(','))
const moves=readFileSync(cache+'gestos.csv','utf8').trim().split('\n').slice(1).map(l=>l.split(','))
function check(value,error) { if(!value) throw new Error(error) }
check((integration?/OK \(15 tests\)/:compact?/OK \((7|11) tests\)/:/OK \(7 tests\)/).test(readFileSync(run+'/tests.log','utf8')),'Ensayo incompleto')
check(care.length===1056 && moves.length===600 && care.concat(moves).every(r=>r.at(-1)==='0'),'Muestras o bordes')
mkdirSync(out,{recursive:true})
for (const name of ['gestos.csv','samples.csv']) copyFileSync(cache+name,out+'/'+name)
for (const area of ['home','desktop']) copyFileSync(run+'/screens/bond-'+area+'.png',out+'/vinculo-'+area+'.png')
copyFileSync(run+'/tests.log',out+'/pruebas.log')
const colors={bg:'0x101c32',card:'0x233655',ink:'0xfff6df',gold:'0xffcc63',accent:'0x9de8d9'}
const label=(str,x,y,size,c=colors.ink)=>"drawtext=fontfile=/usr/share/fonts/truetype/lato/Lato-Bold.ttf:text='"+str+"':x="+x+":y="+y+":fontsize="+size+":fontcolor="+c
const box=(x,y,w,h,c)=>"drawbox=x="+x+":y="+y+":w="+w+":h="+h+":c="+c+":t=fill"
const runFF=args=>execFileSync('ffmpeg',['-hide_banner','-loglevel','error','-y','-filter_complex_threads','2',...args],{stdio:'inherit'})
const stages=['BABY','ADULT']
for (const stage of stages) {
    for (const index of [4,5,8]) {
        const name=stage+'-discovery-'+index+'.png'
        copyFileSync(cache+name,out+'/'+name)
    }
    const raw=readFileSync(cache+stage+'-hueso.csv','utf8')
    const samples=raw.trim().split('\n').map(l=>l.split(','))
    check(samples[0][2]==0 && samples.at(-1)[2]>.99 && samples.at(-1)[5]==='false'
        && samples.some(s=>s[6]==='true' && s[5]==='true') &&
        samples.every((s,i)=>s[0]==i && +s[1]===+samples[0][1]+i &&
        files.includes(stage+'-HUESO-'+String(i).padStart(3,'0')+'.jpg')), 'Faltan muestras de '+stage)
    writeFileSync(out+'/'+stage+'-hueso.csv','sample,tick,progress,frame,facingLeft,held,answered,mouthX,mouthY\n'+raw)
}
function scene(id,title,part,hosts) {
    const bone=id==='HUESO', isCare=hosts.length===2, width=isCare?1400:1280, height=isCare?916:510
    const frames=bone?Math.max(...stages.map(age=>files.filter(f=>f.startsWith(age+'-HUESO-')).length)):60
    if(bone) check(frames>165,'Grabación incompleta del hueso')
    const duration=!isCare?frames/25:Math.max(...hosts.map(h=>ms(h)))/1000
    function ms(host) { return Number(care.find(r=>r[1]===host && r[2]===id && r[3]==='false' && r[4]==='40')[5]) }
    const build=['-f','lavfi','-i','color=c='+colors.bg+':size='+width+'x'+height+':rate=25:d='+duration]
    const graph=[], layout=[label("CORGI  /  BOMBERO",22,23,20,colors.gold),label(title,'(w-text_w)/2',15,32),
      label("ONEPLUS   •   "+part,'w-text_w-22',23,18,colors.accent)]
    const pad=isCare?680:620, gap=width/2
    for (let i=0;i<2;i++) {
        const x=i*gap+10
        layout.push(label(i?'Adulto':'Bebé',x+pad/2+'-text_w/2',70,24,colors.ink))
        layout.push(box(x,110,pad,380,colors.card))
        if(isCare) layout.push(box(x,508,pad,388,colors.card))
    }
    graph.push('[0:v]'+layout.join(',')+'[bg]')
    let last='bg', k=0
    for (const host of hosts) for(const [col,stage] of stages.entries()) {
        k++
        const input = cache+stage+'-'+(host?host+'-':'')+id+(bone?'-%03d.jpg':'-%02d.png')
        const fps = isCare?'40000/'+ms(host):'25'
        build.push('-framerate',fps,'-i',input)
        graph.push('['+k+':v]format=rgba,tpad=stop_mode=clone:stop_duration='+duration+',fps=25[fg'+k+']')
        let x=gap*col+10+pad/2, y=host==='desktop'?702:300
        graph.push('['+last+'][fg'+k+']overlay=x='+x+'-w/2:y='+y+'-h/2:shortest=1[out'+k+']')
        last='out'+k
    }
    if(isCare) {
        const text=[]
        for (let i=0;i<2;i++) for (const [j,h] of ['INICIO','ESCRITORIO'].entries())
            text.push(label(h,gap*i+29,j?528:130,16,colors.accent))
        graph.push('['+last+']'+text.join(',')+'[end]')
        last='end'
    }
    runFF([...build,'-filter_complex',graph.join(';'),'-map','['+last+']','-an','-frames:v',String(Math.round(duration*25)),
        '-c:v','libx264','-threads','4','-preset','veryfast','-crf','15','-pix_fmt','yuv420p',run+'/'+id+'.mp4'])
    console.log(id,duration)
    return "file '"+id+".mp4'"
}
function movie(name,clips,hosts) {
    const list=clips.map(([id,title],i)=>scene(id,title,(i+1)+' / '+clips.length,hosts))
    writeFileSync(run+'/tomas.txt',list.join('\n')+'\n')
    runFF(['-f','concat','-safe','0','-i',run+'/tomas.txt','-c','copy','-movflags','+faststart',out+'/'+name+'.mp4'])
    runFF(['-i',out+'/'+name+'.mp4','-f','null','-'])
}
movie('rescate',[['SALTO','Salto de ida'],['VUELTA','Salto de vuelta'],['RASTRO','Encuentra el rastro'],
    ['SALUDO','Choca la pata'],['CONFIANZA','Barriga arriba'],['HUESO','Te trae el hueso']],[''])
movie('cuidados',[['FEED','Comida'],['PLAY','Juego'],['PET','Caricia'],['CLEAN','Aseo'],['REST','Descanso'],['MEDICINE','Medicina']],['home','desktop'])
