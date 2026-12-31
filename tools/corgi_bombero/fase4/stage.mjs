import {execFileSync} from "node:child_process"
import {readFileSync as file,writeFileSync as save,copyFileSync as copy,mkdirSync as mkdir,cpSync,realpathSync,existsSync} from "node:fs"
import {resolve} from "node:path"
const integration=process.argv.includes('--fase5')
const base=integration?"build/corgi-bombero/fase5/android/":"build/corgi-bombero/fase4/android/"
const docs="docs/companion/corgi-bombero/"
const tools="tools/corgi_bombero/fase4/"
const main="app/src/main/java/com/pixelpals/app/"
const tests="app/src/androidTest/java/com/pixelpals/app/feature/home/"
const home=main+"feature/home/"
const care=main+"feature/care/"
const core=main+"core/visuals/"
const overlay=main+"feature/overlay/behavior/"
const read=p=>file(p,"utf8")
if(realpathSync(base+"app/src")!==resolve(base+"app/src") ||
  !read(base+"app/build.gradle.kts").includes(integration?'applicationIdSuffix = ".backupqabombero5"':'applicationIdSuffix = ".backupqabombero4"'))throw Error("La copia no está aislada")
// Reconstruir primero la coreografía aprobada. Las siguientes adaptaciones solo afectan a la copia de prueba.
execFileSync(process.execPath,["tools/corgi_bombero/fase3/stage.mjs",integration?"--fase5":"--fase4"])
const sheets="com.pixelpals.app.core.visuals.BomberoSheets"
function edit(path,...changes){
  let code=read(base+path)
  for(const [a,b] of changes) {
    const next=code.replace(a,b)
    if(code===next)throw Error(path+' '+a)
    code=next
  }
  save(base+path,code)
}
function fresh(path,...changes){
  copy(path,base+path)
  edit(path,...changes)
}
const pack=docs+"fase-4/pack/"
if(!integration)cpSync(pack,base+"app/src/main/assets/looks/corgi_bombero",{recursive:true})
for(const [age,id,where] of [['bebe','baby','main/assets/pets/corgi/baby/'],['adulto','adult','carePreview/assets/pets/corgi/']]){
  if(!integration)for(const key of ['care_v1','corgi_motion_v2'])copy(pack+id+"/"+key+".json",base+"app/src/"+where+key+".json")
  const old=base+"app/src/androidTest/assets/reference/"+id+"/"
  mkdir(old,{recursive:true})
  for (const [source,key] of Object.entries({movimiento:"corgi_motion_v2",cuidados:"care_v1",opuesto:"opuesto",salto:"bombero","salto-i":"bombero_i"}))
    copy(docs+"fase-3/"+source+"-"+age+".png",old+key+".png")
}
if (!integration) {
copy(tools+"BomberoSheets.kt",base+core+"BomberoSheets.kt")
edit(home+"HomeLocomotion.kt",
  ['private val jawPoint = PointF()',`internal val reviewAtlas = frames.first().first
    private val reverseSource = Rect()
    private val jawPoint = PointF()`],
  ['canvas.drawBitmap(reverseArt,Rect(xx,yy,xx+256,yy+256),standingCell,paint)',
    'reverseSource.set(xx,yy,xx+256,yy+256)\n                canvas.drawBitmap(reverseArt,reverseSource,standingCell,paint)'],
  ["else if (BloopSheet.owns(atlasPath))",`else if (${sheets}.owns(atlasPath)) ${sheets}.obtain(context.assets, stage, motionUse)
                else if (BloopSheet.owns(atlasPath))`],
  ['context.assets.open("$folder/opuesto.png").use { BitmapFactory.decodeStream(it) }',sheets+'.obtain(context.assets, stage, motionUse, "opuesto")'],
  ['Rect(512,0,768,256)','Rect(2*width,0,3*width,width)'],
  ['val xx=slot%3*256','val side=reverseArt.width/3\n                val xx=slot%3*side'],
  ['val yy=slot/3*256','val yy=slot/3*side'],['xx+256,yy+256','xx+side,yy+side'])
fresh(overlay+"BaseBehavior.kt",
  ['else if (BloopSheet.owns(resolvedAtlasPath))',`else if (${sheets}.owns(resolvedAtlasPath)) ${sheets}.obtain(context.assets,stage,use)
                        else if (BloopSheet.owns(resolvedAtlasPath))`])
fresh(core+"SailorRegion.kt",
  ['fun supports(spec:',`fun isBombero(spec: PetAtlasSpec): Boolean = spec.petId=="corgi" &&
        BomberoSheets.owns(spec.atlasPath) && spec.atlasPath.endsWith("/care_v1.webp") &&
        spec.columns==4 && spec.rows==6 && spec.frameCount==24

    fun supports(spec:`],
  ['require((supports(spec) ||','require((isBombero(spec) || supports(spec) ||'])
fresh(home+"HomeRestArtwork.kt",
  ['if (explorer != null) {',`if (SailorRegion.isBombero(spec)) {
                val strip = SailorRegion.read(context.assets,spec,16,4)
                if (strip != null) {
                    val side=spec.frameWidth
                    val frames = List(4) { i -> strip to Rect(i*side,0,(i+1)*side,side) }
                    return HomeRestArtwork(HomeSpriteFrames(frames, PointF(side*.5f,side*.93f),
                        com.pixelpals.app.core.motion.CorgiArtworkScale.SEATED_CARE_CELL),
                        sequence.indices.toList(),false,privateImage=strip)
                }
            }
            if (explorer != null) {`])
fresh(care+"CarePoseSpec.kt",
  ['if (action != null && (SailorRegion.supports',`if (action != null && SailorRegion.isBombero(spec.atlas)) {
            val first = spec.getFrame(action,0L)/4*4
            val strip = SailorRegion.read(assets,spec.atlas,first,4)
            if (strip!=null) return@withContext CarePosePack(spec,strip,stage,firstRow=first/4)
        }
        if (action != null && (SailorRegion.supports`])
// El escritorio atrapa la pelota con C0–2, aunque el juego del panel usa C4–7.
fresh(care+"CorgiDesktopCare.kt",
  ['CarePoseLoader.load(context.assets, PetType.CORGI, stage)',`CarePoseLoader.load(context.assets, PetType.CORGI, stage,
                    if (action==CareSceneAction.PLAY) CareSceneAction.FEED else action)`])
for(const renderer of ['CareSceneRenderer','CorgiDesktopCareRenderer']) {
  edit(care+renderer+'.kt',[/frame \/ (atlas|spec)\.columns/g,'(frame / $1.columns - pack.firstRow)'])
}
edit(care+"CorgiFetchBallOverlay.kt",['spriteSize * .30f','spriteSize * .226f'])
// El borde de la cuchara deja a la vista la nariz. El mango se retira antes de tragar.
edit(care+'BomberoTools.kt',['size * .82f','size * .705f'],['contact.y + .008f','contact.y + .028f'])
}
edit(tests+'BomberoMotion.kt',
  ['val banks: List<Bitmap>','val banks: BomberoSequence'],
  ['val x = pose.index%cols*256',`val bank = banks[pose.atlas]
        val side = bank.width / cols
        val index = if(pose.atlas==3) pose.index-banks.firstCare else pose.index
        val x = index%cols*side`],
  ['val y = pose.index/cols*256','val y = index/cols*side'],
  ['source.set(x,y,x+256,y+256)','source.set(x,y,x+side,y+side)'],
  ['canvas.drawBitmap(banks[pose.atlas],','canvas.drawBitmap(bank,'])
edit(tests+"BomberoReviewTest.kt",
  ['backupqabombero3','backupqabombero4'],
  ['fun motionAndTouch() {','fun motionAndTouch() = runBlocking {'],
  ['PetStageVisuals.assetFolder(pet,stage)+"/$bank.png"',sheets+'.path(stage,bank)'],
  ['val pack = CarePoseLoader.load(context.assets, pet, stage)','val panelPack = CarePoseLoader.load(context.assets, pet, stage)'],
  ['val plan=CorgiFetchMotion.createPlan',`val pack=if(!desktop) panelPack else CarePoseLoader.load(context.assets,pet,stage,
                            if(act==CareSceneAction.PLAY) CareSceneAction.FEED else act)
                        if (desktop) check(pack.bitmap.height==pack.spec.atlas.frameHeight)
                        val plan=CorgiFetchMotion.createPlan`],
  ['val x=regular%4*256; val y=regular/4*256','val cell=motion.width/4; val x=regular%4*cell; val y=regular/4*cell'],
  ['Rect(x,y,x+256,y+256)','Rect(x,y,x+cell,y+cell)'],
  ['                    }\n                    if(!desktop) check(seen','                        if(desktop) pack.bitmap.recycle()\n                    }\n                    if(!desktop) check(seen'],
  ['pack.bitmap.recycle(); motion.recycle()', 'panelPack.bitmap.recycle(); motion.recycle()'],
  [/            val banks = listOf[\s\S]*?val fixed=player.sample/,`            val scale = PetArtworkScale.growthScale(pet,stage)
            for(cue in BomberoMotion.Cue.entries) {
                BomberoSequence.open(context.assets,stage,cue).use { banks ->
                    val player = BomberoMotion(stage,256*scale,320f,310f,banks)
                    val fixed=player.sample`],
  ['} finally { banks.forEach { it.recycle() } }','}'])
for(const name of ["BomberoSequence","BomberoMemoryTest"]) {
  if(existsSync(tools+name+".kt"))copy(tools+name+".kt",base+tests+name+".kt")
}
