import {readFileSync,writeFileSync,copyFileSync} from "node:fs"
import {join} from "node:path"
const root="build/patito-marinero/fase3/android"
const docs="docs/companion/patito-marinero/fase3"
const tests="app/src/androidTest/java/com/pixelpals/app/feature/home"
const read=path=>readFileSync(path,"utf8")
if(!read(join(root,"app/build.gradle.kts")).includes('applicationIdSuffix = ".backupqamarino3"')) throw Error("Isolated project required")
const point=(x,y)=>[x/256,y/256]
for(const baby of [true,false]){
    const age=baby?"bebe":"adulto"
    const folder=baby?"app/src/main/assets/pets/patito/baby":"app/src/carePreview/assets/pets/patito"
    const pack=JSON.parse(read(join(folder,"care_v1.json")))
    const feed=baby?[[210,181],[205,199],[200,137],[200,140]]:[[216,187],[186,147],[188,149],[191,146]]
    const dose=baby?[[185,126],[186,115],[188,113],[187,118]]:[[179,137],[170,133],[183,124],[181,124]]
    pack.anchors.forEach((a,i)=>{
        a.ground=point(128,238)
        if(i<4) a.mouth=point(...feed[i])
        if(i>=20) a.mouth=point(...dose[i-20])
        if(i>=8 && i<12) a.head=point(123,baby?48:82)
        if(i>=12 && i<16) a.body=point(115,baby?172:178)
    })
    writeFileSync(join(docs,"anclajes-"+age+".json"),JSON.stringify(pack.anchors,null,2)+"\n")
    writeFileSync(join(root,folder,"care_v1.json"),JSON.stringify(pack))
    for(const [key,file] of [["cuidados","care_v1"],["movimiento","patito_motion_v2"]])
        copyFileSync(join(docs,key+"-"+age+".png"),join(root,folder,file+".png"))
}
copyFileSync("tools/patito_marinero/fase3/MarineroReviewTest.kt",join(root,tests,"MarineroReviewTest.kt"))

// Always reapply from the clean working sources, never to the normal app.
const preview=read("tools/patito_marinero/fase3/preview.patch")
for (const [,file] of preview.matchAll(/^--- a\/(app\/src\/(?:main|androidTest)\/java\/[\w/]+\.kt)$/gm))
    copyFileSync(file,join(root,file))
