import {copyFileSync, mkdirSync, readFileSync, writeFileSync, statSync} from "node:fs"
import {join} from "node:path"
const base="build/patito-marinero/fase4"
const root=join(base,"android")
const docs="docs/companion/patito-marinero/fase4"
const prior=join(docs,"../fase3")
const tool="tools/patito_marinero/fase4"
const tests="app/src/androidTest/java/com/pixelpals/app/feature/home"
const read=path=>readFileSync(path,"utf8")
if(!read(join(root,"app/build.gradle.kts")).includes('applicationIdSuffix = ".backupqamarino4"')) throw Error("Isolated project required")
const refs=join(root,"app/src/androidTest/assets/source")
mkdirSync(refs,{recursive:true})
const table=["stage,bank,cell,sourceBytes,q84,q90,q94"]
for(const baby of [true,false]){
    const age=baby?"bebe":"adulto"
    const size=baby?192:224
    const folder=baby?"app/src/main/assets/pets/patito/baby":"app/src/carePreview/assets/pets/patito"
    const target=join(root,folder)
    const out=join(docs,"pack",age)
    mkdirSync(out,{recursive:true})
    for(const [bank,key] of [["cuidados","care_v1"],["movimiento","patito_motion_v2"]]){
        const name=bank+"-"+age
        const src=join(prior,name+".png")
        const compressed=q=>join(base,"encode",name+"-"+q+".webp")
        table.push([age,bank,size,...[src,compressed(84),compressed(90),compressed(94)].map(path=>statSync(path).size)].join(","))
        copyFileSync(src,join(refs,name+".png"))
        const data=JSON.parse(read(join(folder,key+".json")))
        const file="marinero_"+key+".webp"
        if(data.frameWidth!==256 || data.frameHeight!==256 || data.columns!==4) throw Error("Atlas changed")
        data.atlasPath=data.atlasPath.replace(key+".png",file)
        data.frameWidth=data.frameHeight=size
        for(const axis of ["x","y"]) data.pivot[axis]=Math.round(data.pivot[axis]*size/256)
        data.renderHints.innerTransparentPaddingPx=Math.floor(data.renderHints.innerTransparentPaddingPx*size/256)
        if(bank==="cuidados") data.anchors=JSON.parse(read(join(prior,"anclajes-"+age+".json")))
        writeFileSync(join(out,key+".json"),JSON.stringify(data)+"\n")
        copyFileSync(compressed(90),join(out,file))
        for(const f of [file,key+".json"]) copyFileSync(join(out,f),join(target,f))
    }
}
writeFileSync(join(docs,"peso.csv"),table.join("\n")+"\n")
for(const name of ["MarineroReviewTest","SailorMemoryTest"])
    copyFileSync(join(tool,name+".kt"),join(root,tests,name+".kt"))
for(const file of ["../fase3/preview.patch","memory.patch"]){
    const patch=read(join(tool,file))
    for (const [,path] of patch.matchAll(/^--- a\/(app\/src\/(?:main|androidTest)\/java\/[\w/]+\.kt)$/gm))
        copyFileSync(path,join(root,path))
}
copyFileSync(join(tool,"SailorRegion.kt"),join(root,"app/src/main/java/com/pixelpals/app/core/visuals/SailorRegion.kt"))
