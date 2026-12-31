import {readFileSync as file,writeFileSync as save,copyFileSync as copy,realpathSync,existsSync} from "node:fs"
import {resolve} from "node:path"
const integration=process.argv.includes('--fase5')
const compact=integration||process.argv.includes('--fase4')
const base=integration?"build/corgi-bombero/fase5/android/":compact?"build/corgi-bombero/fase4/android/":"build/corgi-bombero/fase3/android/"
const packageSuffix=integration?'backupqabombero5':compact?'backupqabombero4':'backupqabombero3'
const docs="docs/companion/corgi-bombero/fase-3/"
const tests="app/src/androidTest/java/com/pixelpals/app/feature/home/"
const read=p=>file(p,"utf8")
const rows=read(docs+"medidas.csv").trim().split("\n").slice(1).map(s=>s.split(",")).sort((a,b)=>a[2]-b[2])
if(realpathSync(base+"app/src")!==resolve(base+"app/src") ||
  !read(base+"app/build.gradle.kts").includes('applicationIdSuffix = ".'+packageSuffix+'"'))throw Error("La copia no está aislada")
if (rows.length!==148 || rows.some(r=>Number(r[9])<6))throw Error("Revisar márgenes")
for(const baby of rows.filter(r=>r[0]==='bebe')){
  const adult=rows.find(r=>r[0]==='adulto' && r[1]===baby[1] && r[2]===baby[2])
  if(!adult || [7,8].some(i=>baby[i]*.73>=Number(adult[i])))throw Error('Proporciones '+baby)
}
const anchors={},jaws={},other={}
for(const age of ["bebe","adulto"]){
  const folder=age==="bebe"?"app/src/main/assets/pets/corgi/baby/":"app/src/carePreview/assets/pets/corgi/"
  const spec=JSON.parse(read(folder+"care_v1.json"))
  for (const [type,size] of [["cuidados",24],["movimiento",23],["salto",9],["salto-i",9],["opuesto",9]]) {
    const cells=rows.filter(r=>r[0]===age && r[1]===type)
    if(cells.length!==size||cells.some((r,i)=>+r[2]!==i)) throw Error(type)
  }
  spec.anchors=rows.filter(r=>r[0]===age && r[1]==="cuidados").map(r=>{
    const [, , , , , , , , , ,ground,x,y,hx,hy,bx,by]=r.map(Number)
    const pt=(x,y)=>[x/256,y/256].map(n=>{if(!(n>0&&n<1))throw Error(r);return n})
    return {mouth:pt(x,y),head:pt(hx,hy),body:pt(bx,by),ground:pt(128,ground)}
  })
  anchors[age]=spec.anchors
  const indices=[0,2,3,10,11,12,13,20,21,22]
  jaws[age]=Object.fromEntries(rows.filter(r=>r[0]===age&&r[1]==='movimiento'&&indices.includes(+r[2])).map(r=>[r[2],[+r[11],+r[12]]]))
  other[age]=Object.fromEntries(rows.filter(r=>r[0]===age&&r[1]==='opuesto').map(r=>[indices[r[2]],[r[2]==8?256-r[11]:+r[11],+r[12]]]))
  other[age][22]=jaws[age][22]
  if(compact) continue
  save(base+folder+"care_v1.json",JSON.stringify(spec))
  for(const [name,out] of Object.entries({cuidados:"care_v1",movimiento:"corgi_motion_v2",salto:"bombero","salto-i":"bombero_i",opuesto:"opuesto"}))
    copy(docs+name+"-"+age+".png",base+folder+out+".png")
}
if (!compact) save(docs+'anclajes.json',JSON.stringify({cuidados:anchors,mordida:jaws,reverso:other},null,2)+"\n")
function stage(path,...changes){
  let code=read(path)
  for(const [a,b] of changes) {
    const next=code.replace(a,b)
    if(code===next)throw Error(path+' '+a)
    code=next
  }
  save(base+path,code)
}
const main="app/src/main/java/com/pixelpals/app/"
if (!integration) {
const jawMap=(age,poses=jaws)=>'mapOf('+Object.entries(poses[age]).map(([k,[x,y]])=>k+' to Jaw('+x+'f, '+y+'f)').join(', ')+')'
stage(main+'feature/home/CorgiBonePlay.kt',
  [/private val adultJaw = mapOf\([\s\S]*?fun slotY/, 'private val adultJaw = '+jawMap('adulto')+'\n        private val puppyJaw = '+jawMap('bebe')+'\n        fun slotY'],
  ['if (baby) 34f else 59f','if (baby) 50f else 60f'],
  ['if (baby) 244f else 229f','if (baby) '+jaws.bebe[3][1]+'f else '+jaws.adulto[3][1]+'f'],
  ['private val adultJaw =','private val farAdult = '+jawMap('adulto',other)+'\n        private val farBaby = '+jawMap('bebe',other)+'\n        private val adultJaw ='],
  ['(if (baby) puppyJaw else adultJaw).getValue(frame)','(if (facingLeft) (if (baby) farBaby else farAdult) else if (baby) puppyJaw else adultJaw).getValue(frame)'],
)
// El dibujo de mordida ya sale sin el montículo de tierra del Corgi base.
stage(main+'feature/home/CorgiBoneNose.kt', [/        if \(!baby\) \{[\s\S]*?        canvas.drawBitmap/,'        canvas.drawBitmap'])
stage(main+'core/motion/CorgiExpression.kt',['if (stage == PetStage.BABY) 2 else 0','2'])
}
for(const name of ["BondReactionTest","ContextRenderingTest"]){
  stage(tests+name+".kt",["listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI)","listOf(PetType.CORGI)"],
    ...name==="BondReactionTest"?[[/1080, 1440/g,"1080, 480"],[/720, 1440/g,"720, 480"],["180, overlayPetType = pet","180, com.pixelpals.app.core.motion.PetArtworkScale.forPet(pet, stage), overlayPetType = pet"],["if (stage == PetStage.BABY) 2 else 0, bridge.currentFrame","2, bridge.currentFrame"]]:[])
}
stage(tests+"CorgiBoneRenderingTest.kt",["backupqabone2",packageSuffix],["listOf(false, true)","listOf(false)"],
  ['var sample = 0',`var sample = 0
        val film = if (record && key.endsWith("-2-false")) Bitmap.createBitmap(620,380,Bitmap.Config.ARGB_8888) else null
        var index = 0`],
  ['scene.advanceScene(40)',`scene.advanceScene(40)
            if (film != null && visit.phase==SignatureVisit.Phase.ACTION) {
                val stage = key.substringBefore('-')
                val view = Canvas(film)
                view.translate(0f,-272f)
                scene.draw(view)
                val dest=File(context.cacheDir,"bombero").apply { mkdirs() }
                File(dest,stage+"-hueso.csv").appendText(listOf(index,tick,visit.progress,bone.frame,bone.facingLeft,bone.held,bone.answered,bone.mouthX,bone.mouthY).joinToString(",")+"\\n")
                File(dest,stage+"-HUESO-"+index.toString().padStart(3,'0')+".jpg").outputStream().use {
                    check(film.compress(Bitmap.CompressFormat.JPEG,96,it))
                }
                index++
            }`],
  ['check(sample == milestones.size', 'film?.recycle()\n        check(sample == milestones.size'])
for(const name of ['BomberoReviewTest','BomberoMotion']) {
  const src="tools/corgi_bombero/fase3/"+name+".kt"
  if(existsSync(src))copy(src,base+tests+name+".kt")
}
if (integration) process.exit(0)
const care=main+"feature/care/"
copy("tools/corgi_bombero/fase3/BomberoTools.kt",base+care+"BomberoTools.kt")
stage(care+'CareSceneRenderer.kt',
  ['if (scene != null && target != null && action != CareSceneAction.REST) drawProp(canvas, scene, target, reducedMotion, pack.stage)',
   `if (scene != null && target != null && action != CareSceneAction.REST) {
            val art = preview3d
            when {
                art != null && scene.hasContact && action == CareSceneAction.FEED ->
                    BomberoTools.bowl(canvas, art, paint, rect.left + pack.spec.anchors[0].mouth.x * rect.width(),
                        rect.top + rect.height() * .93f, rect.width())
                art != null && scene.hasContact && action == CareSceneAction.MEDICINE ->
                    BomberoTools.medicine(canvas, art, paint, rect, pack, progress, reducedMotion, false)
                else -> drawProp(canvas, scene, target, reducedMotion, pack.stage)
            }
        }`],
  ['val size = propSize * PetArtworkScale.growthScale(PetType.CORGI, stage)',`val size = when {
            preview3d == null -> propSize * PetArtworkScale.growthScale(PetType.CORGI, stage)
            scene.action == CareSceneAction.PET -> {
                y -= actor.height() * .052f / canvas.height
                actor.width() * .57f
            }
            scene.action == CareSceneAction.CLEAN -> {
                y -= actor.height() * .035f / canvas.height
                actor.width() * .65f
            }
            scene.action == CareSceneAction.PLAY -> {
                if (scene.hasContact) {
                    x += (if (x > .5f) 1f else -1f) * .047f * actor.width() / canvas.width
                    y += .032f * actor.width() / canvas.height
                }
                actor.width() * .178f
            }
            else -> propSize * PetArtworkScale.growthScale(PetType.CORGI, stage)
        }`])
stage(care+'CorgiDesktopCareRenderer.kt',
  ['drawPreviewOrProp(canvas, action, bowlX,',`val art = preview3d
                if (art != null) BomberoTools.bowl(canvas, art, previewPaint, bowlX, baseline, size)
                else drawPreviewOrProp(canvas, action, bowlX,`],
  ['size * .26f)', 'size * (if (preview3d == null) .26f else .57f))'],
  ['bodyY + pose.propOffsetY * size, size * .29f, pose)', 'bodyY + (pose.propOffsetY - .035f) * size, size * (if (preview3d == null) .29f else .65f), pose)'],
  ['val mouth = pack.spec.anchors[frame].mouth',`val art = preview3d
                if (art != null) {
                    val t = elapsedMs.toFloat() / CorgiAdditionalCareMotion.getTiming(action).durationMs
                    BomberoTools.medicine(canvas, art, previewPaint, destination, pack, t, reducedMotion, true)
                } else {
                val mouth = pack.spec.anchors[frame].mouth`],
  ['spoonSize, pose)', 'spoonSize, pose)\n                }'])
stage(main+'feature/home/HomeLocomotion.kt',
  ['private val boneNose: CorgiBoneNose? = null,',`private val boneNose: CorgiBoneNose? = null,
    private val reverseNose: CorgiBoneNose? = null,
    private val reverseArt: Bitmap? = null,`],
  ['val cells = corgiCells(bitmap, spec, look?.motion)',`val cells = corgiCells(bitmap, spec, look?.motion)
                val reverse = if (plainPortrait || look != null) null else
                    context.assets.open("$folder/opuesto.png").use { BitmapFactory.decodeStream(it) }`],
  ['boneNose = if (plainPortrait)',`reverseArt = reverse,
                    reverseNose = reverse?.let { CorgiBoneNose(it to Rect(512,0,768,256),stage==PetStage.BABY) },
                    boneNose = if (plainPortrait)`],
  ['if (frame == CorgiBonePlay.NOSE && boneNose != null) {',`val nose = if(play.facingLeft) reverseNose else boneNose
        if (play.facingLeft && reverseArt != null && frame != CorgiBonePlay.NOSE) {
            sprites.cellBounds(target,frame,standingCell)
            canvas.save()
            if (frame >= 21) canvas.scale(-1f,1f,target.centerX(),target.centerY())
            if (frame == 22) sprites.draw(canvas,paint,target,frame)
            else {
                val slot = when (frame) { 0 -> 0; 2 -> 1; in 10..13 -> frame-7; 20 -> 7; 21 -> 8; else -> error("Frame $frame") }
                val xx=slot%3*256
                val yy=slot/3*256
                canvas.drawBitmap(reverseArt,Rect(xx,yy,xx+256,yy+256),standingCell,paint)
            }
            canvas.restore()
        } else if (frame == CorgiBonePlay.NOSE && nose != null) {`],
  ['boneNose.draw(canvas,','nose.draw(canvas,'],['boneNose.mapJaw(jaw,','nose.mapJaw(jaw,'])
stage(main+'feature/home/CorgiBonePainter.kt',
  ['canvas.rotate(play?.tilt',`val low = play?.frame == CorgiBonePlay.NOSE
        if (low && play != null) {
            val scale = width / (if (stage == PetStage.BABY) 88f else 122f)
            val dir = if (play.facingLeft) -1f else 1f
            canvas.scale(dir*scale,scale)
            canvas.clipOutPath(if(stage == PetStage.BABY) puppyLip else adultLip)
            canvas.scale(dir/scale,1f/scale)
        }
        canvas.rotate(play?.tilt`],
  ['if (held) canvas.clipOutPath(grip)', 'if (held && !low) canvas.clipOutPath(grip)'],
  ['private val grip =',`private val adultLip = Path().apply {
        moveTo(-20f,-32f); lineTo(-16f,-12f); quadTo(-10f,-12f,-3f,-5f)
        quadTo(3f,1f,9f,-3f); lineTo(13f,0f); quadTo(25f,1f,25f,-15f); lineTo(26f,-34f); close()
    }
    private val puppyLip = Path().apply {
        moveTo(-17f,-32f); lineTo(-13f,-13f); quadTo(-7f,-6f,-2f,-5f)
        quadTo(9f,-5f,16f,-12f); lineTo(16f,-32f); close()
    }
    private val grip =`])
// La pelota del escritorio tiene una ventana propia. Ajuste de radio, rodadura y agarre por talla.
stage(main+"core/care/scene/CorgiFetchMotion.kt",
  ['groundInWindow - bodySize * .10f','groundInWindow - bodySize * .076f'],
  ['(plan.bodySize * .10f)','(plan.bodySize * .076f)'])
stage(care+'CorgiFetchBallOverlay.kt',
  ['plan.direction * lift * .24f', 'plan.direction * (plan.bodySize * (if (pose.careFrame == 0) .16f else .094f) - lift * .14f)'],
  ['val gripY = floor - lift * .65f','val gripY = floor - (lift - plan.bodySize*.04f).coerceAtLeast(0f)'])
copy("tools/corgi_bombero/fase3/BomberoDiscovery.kt",base+main+"feature/home/BomberoDiscovery.kt")
stage(main+'feature/overlay/behavior/CorgiBehavior.kt',
  ['private fun updateDig() {',`private val discovery by lazy { com.pixelpals.app.feature.home.BomberoDiscovery() }

    override fun drawAtlasOverlay(canvas: Canvas, halfSize: Float, frameIndex: Int) {
        if (frameIndex == FRAME_BONE) discovery.draw(canvas,0f,(2f*frameGround-1f)*halfSize,
            2f*halfSize, if (reducedMotionEnabled) 1f else modeTimer-1.65f)
    }

    private fun updateDig() {`])
