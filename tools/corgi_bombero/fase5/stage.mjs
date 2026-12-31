import {execFileSync} from "node:child_process"
import {readFileSync, writeFileSync, copyFileSync, realpathSync} from "node:fs"
import {resolve} from "node:path"
const base="build/corgi-bombero/fase5/android/"
const target=base+"app/src/androidTest/java/com/pixelpals/app/feature/home/"
if(realpathSync(base+"app/src")!==resolve(base+"app/src") ||
    !readFileSync(base+"app/build.gradle.kts","utf8").includes('applicationIdSuffix = ".backupqabombero5"'))throw Error("Copia incorrecta")
// The app under test uses the working tree verbatim. Only adapt the isolated instrumentation.
for(const folder of ['main','debug','carePreview'])
    execFileSync('rsync',['-r','--exclude=keys.env','--exclude=gradle.properties','app/src/'+folder,base+'app/src/'])
execFileSync(process.execPath,['tools/corgi_bombero/fase4/stage.mjs','--fase5'])
for (const name of ['BomberoReviewTest','BomberoMemoryTest','CorgiBoneRenderingTest','BondReactionTest','ContextRenderingTest']) {
    const path=target+name+'.kt'
    let data=readFileSync(path,'utf8').replaceAll("backupqabombero4","backupqabombero5")
    const decl="class "+name+" {"
    if(!data.includes(decl))throw Error(name)
    data=data.replace(decl,decl+'\n    @org.junit.Before fun selectBombero() { com.pixelpals.app.core.visuals.TrialAppearance.show(com.pixelpals.app.core.visuals.PetLook.FIREFIGHTER, false, 600_000) }\n    @org.junit.After fun unselectBombero() { com.pixelpals.app.core.visuals.TrialAppearance.show(null, false, 0) }')
    if(name==="BomberoReviewTest")data=data.replace("reduced,stage,side*.5f+base)","reduced,stage,side*.5f+base,firefighter=true)")
    if(name==="BomberoMemoryTest")data=data.replace("val shared=room.reviewAtlas",'val shared=room.identityFrame!!.first')
        .replace("record(\"desktop\",oldDesktop,bytes(there))","record(\"desktop\",oldDesktop,bytes(there,reverse))")
        .replace("oldDesktop+oldPanel,bytes(there,row.bitmap)","oldDesktop+oldPanel,bytes(there,reverse,row.bitmap)")
    if(name==="CorgiBoneRenderingTest")data=data.replace("check(scene.switchExplorer(look) { true })","check(scene.wearingFirefighter)")
    writeFileSync(path,data)
}
copyFileSync('tools/corgi_bombero/fase5/BomberoIntegrationTest.kt',target+'BomberoIntegrationTest.kt')
