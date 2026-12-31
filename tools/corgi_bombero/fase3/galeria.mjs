import {readFileSync, realpathSync, writeFileSync, mkdtempSync} from "node:fs"
import {pathToFileURL} from "node:url"
import {execFileSync} from "node:child_process"

const dir=realpathSync(process.argv[2])
const out=realpathSync("docs/companion/corgi-bombero/"+(process.argv.includes('--fase5')?'fase-5':process.argv.includes('--fase4')?"fase-4":"fase-3")+"/oneplus")
const profile=mkdtempSync(dir+"/visor-")
const measures=age=>readFileSync(dir+'/screens/bombero/'+age+'-hueso.csv','utf8').trim().split('\n').map(l=>l.split(','))
const rows=['BABY','ADULT']
function sheet(name,title,shots,light=false) {
    const n=shots.length, w=n*294+76, h=light?914:name==="hueso"?716:768
    const ageName=['Bebé','Adulto']
    const tiles=rows.map((age,j)=>{
        const marks=measures(age)
        const content=shots.map(([caption,key,x=0,y=0])=>{
            const bone=typeof key==='number'
            const f=bone?'HUESO-'+marks.find(r=>+r[2]>=key)[0].padStart(3,'0')+'.jpg':key+'.png'
            const file='screens/bombero/'+age+'-'+f
            const move=bone?'':key.includes('home-')?'left:-134px;bottom:44px':key.includes('desktop-')?'left:-8px;bottom:-22px':
                'left:'+(-168+x)+'px;bottom:'+(-4+y)+'px'
            return '<figure class="'+(bone?'bone':'')+'"><img style="'+move+'" src="'+file+'"><figcaption>'+caption+'</figcaption></figure>'
        }).join('')
        return '<article><h2>'+ageName[j]+'</h2><section>'+content+'</section></article>'
    }).join('')
    const html=dir+'/'+name+'.html'
    writeFileSync(html,`<!doctype html><meta charset="utf-8"><style>
    *{box-sizing:border-box;margin:0}body{background:#101d31;color:#fdf4e6;padding:27px 38px;font:18px Lato,sans-serif}
    header{display:flex;align-items:center;gap:22px;border-bottom:1px solid #485164;padding:0 0 15px}
    h1{font-size:30px;font-weight:900}small{color:#ffd26e;font-size:16px;font-weight:900;letter-spacing:2px}
    span{margin-left:auto;color:#98ddd8;font-weight:700;font-size:17px}article{margin-top:16px}h2{font-size:22px;margin-bottom:8px}
    section{display:grid;grid-template-columns:repeat(${n},284px);gap:10px}
    figure{height:${light?338:name==="hueso"?239:265}px;background:${light?'#f7e6cc':'#243853'};border-radius:16px;position:relative;overflow:hidden}
    img{position:absolute}figcaption{text-align:center;background:${light?'#ecd5b4':'#203149'};color:${light?'#633925':'#fdf4e6'};position:absolute;bottom:0;left:0;right:0;font-weight:700;font-size:17px;line-height:36px}
    figure.bone img{height:203px;left:-2%;top:0}
    </style><header><small>CORGI BOMBERO</small><h1>${title}</h1><span>PixelPals  ·  OnePlus NE2213</span></header>${tiles}`)
    execFileSync('/usr/bin/google-chrome',['--headless','--disable-background-networking','--disable-dev-shm-usage','--disable-gpu',
        '--user-data-dir='+profile,'--window-size='+w+','+h,'--screenshot='+out+'/'+name+'.png',pathToFileURL(html).href],{stdio:['ignore','ignore','pipe']})
}
sheet("muestra","Gestos y juego",[["Salto","SALTO-21",10,-23],["Encuentra el hueso","RASTRO-43"],["Choca la pata","SALUDO-32"],["Confianza","CONFIANZA-36"]])
sheet("cuidados","Cuidados en Inicio",[["Comida","home-FEED-04"],["Caricia","home-PET-20"],["Aseo","home-CLEAN-16"],["Medicina","home-MEDICINE-12"]],true)
sheet("hueso","De la búsqueda a la entrega",[["Lo encuentra",.08],["Lo trae",.36],["Espera tu toque",.49],["Lo devuelve",.94]])
