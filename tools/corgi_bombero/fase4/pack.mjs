import {readFileSync as file,writeFileSync as save,copyFileSync as copy,mkdirSync as mkdir,statSync} from "node:fs"
const docs="docs/companion/corgi-bombero/"
const target=docs+"fase-4/pack/"
const build="build/corgi-bombero/fase4/encode/"
const read=p=>JSON.parse(file(p,'utf8'))
const anchors=read(docs+'fase-3/anclajes.json')
const index={version:1,pet:"corgi",design:"bombero",grid:256,stages:{}}
let bytes=0
for(const [age,id,side] of [['bebe','baby',176],['adulto','adult',208]]) {
  const folder=age==="bebe"?"app/src/main/assets/pets/corgi/baby/":"app/src/carePreview/assets/pets/corgi/"
  const out=target+id+"/"
  mkdir(out,{recursive:true})
  const meta=index.stages[id]={side,files:{},jaw:anchors.mordida[age],reverseJaw:anchors.reverso[age]}
  for(const [bank,key] of Object.entries({movimiento:"corgi_motion_v2",cuidados:"care_v1",opuesto:"opuesto",salto:"bombero","salto-i":"bombero_i"})) {
    const quality=bank==="movimiento" || bank==="opuesto" ? 94 : 90
    const path=build+age+"-"+bank+"-"+side+"-"+quality+".webp"
    const size=statSync(path).size
    const frames=bank==="cuidados"?24:bank==="movimiento"?23:9
    meta.files[key]={frames,cols:frames===9?3:4,bytes:size,quality}
    copy(path,out+key+".webp")
    bytes+=size
    if(frames===9) continue
    const original=read(folder+key+".json")
    const {version,petId,columns,rows,frameCount,clips}=original
    const spec={version,petId,columns,rows,frameCount,clips,
      frames:original.frames.map(({index,name})=>({index,name})),
      atlasPath:"looks/corgi_bombero/"+id+"/"+key+".webp",frameWidth:side,frameHeight:side,
      pivot:{x:side/2,y:Math.round(original.pivot.y*side/256)},
      renderHints:{filterBitmap:true,innerTransparentPaddingPx:4,recommendedBleedInsetPx:0,
                   preserveFrameAnchors:true,useFrameOccupancyNormalization:false,drawScale:1}}
    if(frames===24) Object.assign(spec,{anchors:anchors.cuidados[age],careActions:original.careActions})
    save(out+key+".json",JSON.stringify(spec)+"\n")
    bytes+=statSync(out+key+".json").size
  }
}
save(target+"manifest.json",JSON.stringify(index)+"\n")
bytes+=statSync(target+"manifest.json").size
if(bytes>2*1024*1024)throw Error('Paquete superior a 2 MiB')
console.log('Paquete con metadatos',bytes)
