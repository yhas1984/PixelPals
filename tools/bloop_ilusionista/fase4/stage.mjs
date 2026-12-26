import {readFileSync, writeFileSync, copyFileSync,mkdirSync,statSync,realpathSync} from "node:fs"
import {resolve} from "node:path"
const root="build/bloop-ilusionista/fase4/android/"
const docs="docs/companion/bloop-ilusionista/fase4/"
const read=p=>readFileSync(p,"utf8")
if(realpathSync(root+"app/src")!==resolve(root+"app/src") ||
    !read(root+"app/build.gradle.kts").includes('applicationIdSuffix = ".backupqailusion4"')) throw Error("Falta copia independiente")
const tests=root+"app/src/androidTest/assets/source/"
mkdirSync(tests,{recursive:true})
const sizes=["etapa,banco,pngOriginal,webp84,webp90,webp94"]
const clip=(id,frames,frameDurationMs,loop=true)=>({id,frames,frameDurationMs,loop})
for(const [age,side,field,cell] of [["bebe",176,352,160],["adulto",192,320,208]]){
    const dir="pets/bloop/"+(age==="bebe"?"baby/":"")
    const folder="app/src/carePreview/assets/"+dir
    const pack=docs+"pack/"+age+"/"
    mkdirSync(pack,{recursive:true})
    const care=JSON.parse(read(folder+"care_v1.json"))
    care.anchors=JSON.parse(read(docs+"../fase3/anclajes-"+age+".json"))
    if(care.anchors.length!==24) throw Error(age)
    care.frameWidth=care.frameHeight=cell
    care.pivot={x:cell/2,y:Math.round(238*cell/256)}
    care.renderHints.innerTransparentPaddingPx=cell/16
    care.atlasPath=dir+"ilusionista_care_v1.webp"
    const motion={
        version:2,petId:"bloop",atlasPath:dir+"ilusionista_motion_v2.webp",
        frameWidth:side,frameHeight:side,columns:4,rows:3,frameCount:12,pivot:{x:side/2,y:side/2},
        renderHints:{filterBitmap:true,recommendedBleedInsetPx:0,useFrameOccupancyNormalization:false,drawScale:field/384},
        frames:"float peek boo giggle shy tender poof sleep breeze glide drowsy tucked".split(" ").map((name,index)=>({index,name})),
        clips:[clip("idle",[0,0,0,8,0,0,1,6,0,0,0,8,0,0],650),clip("walk",[9],150),
               clip("play",[3,2],450),clip("sleep",[10,7,11],400,false),clip("wake",[11,7,10],400,false)]
    }
    for(const [bank,json,name,src] of [["movimiento",motion,"bloop_motion_v2","fase2/atlas"],["cuidados",care,"care_v1","fase3/cuidados"]]){
        const source=docs+"../"+src+"-"+age+".png"
        const webp=q=>root+"../encode/"+bank+"-"+age+"-"+q+".webp"
        sizes.push([age,bank,...[source,...[84,90,94].map(webp)].map(p=>statSync(p).size)].join(","))
        copyFileSync(source,tests+bank+"-"+age+".png")
        const file=json.atlasPath.slice(dir.length)
        writeFileSync(pack+name+".json",JSON.stringify(json)+"\n")
        copyFileSync(webp(90),pack+file)
        for(const f of [file,name+".json"]) copyFileSync(pack+f,root+folder+f)
    }
}
writeFileSync(docs+"peso.csv",sizes.join("\n")+"\n")
function preview(name, edits){
    const path="app/src/main/java/com/pixelpals/app/"+name+".kt"
    let code=read(path)
    for(const [a,b] of edits){
        if(!code.includes(a))throw Error(name+" "+a)
        code=code.replace(a,b)
    }
    writeFileSync(root+path,code)
}
const sheet="com.pixelpals.app.core.visuals.BloopSheet"
preview("feature/overlay/behavior/BaseBehavior",[
    ["val baseSpecPath: String", "val targetSprite = bridge.petSpriteSize\n        val baseSpecPath: String"],
    ["val spec = PetAtlasSpec.fromJson(JSONObject(specJson))", "var spec = PetAtlasSpec.fromJson(JSONObject(specJson))"],
    ["var atlasBitmap = if (PatitoSailor.owns",`var atlasBitmap = if (${sheet}.owns(resolvedAtlasPath)) ${sheet}.desktop(context.assets, resolvedAtlasPath, spec.frameWidth, targetSprite)
                        else if (PatitoSailor.owns`],
    ["var hitMask = HIT_MASK_CACHE.get(resolvedAtlasPath)",`val maskKey = if (${sheet}.owns(resolvedAtlasPath)) {
                        val side = requireNotNull(atlasBitmap).width / spec.columns
                        spec = spec.copy(frameWidth = side, frameHeight = side, pivot = PetAtlasPivot(side / 2, side / 2))
                        resolvedAtlasPath + "#" + side
                    } else resolvedAtlasPath
                    var hitMask = HIT_MASK_CACHE.get(maskKey)`],
    ["HIT_MASK_CACHE.put(resolvedAtlasPath, hitMask)", "HIT_MASK_CACHE.put(maskKey, hitMask)"],
    ["!PatitoSailor.owns(spriteSheetSpec?.atlasPath)",`!${sheet}.owns(spriteSheetSpec?.atlasPath) && !PatitoSailor.owns(spriteSheetSpec?.atlasPath)`]
])
preview("feature/overlay/behavior/BloopBehavior",[
    ["loadFramesAsync()", 'loadSpriteSheetAssetAsync("pets/bloop/bloop_motion_v2.json")'],
    ["frames.isEmpty()","spriteSheetBitmap == null"],["frames.isEmpty()","spriteSheetBitmap == null"]
])
preview("feature/overlay/behavior/FlyingBehavior",[
    ["bridge.spriteScale * spriteAtlasDrawScale","bridge.spriteScale * (if (species == PetType.BLOOP) 1f else spriteAtlasDrawScale)"],
    ["FlightGesturePainter.draw(canvas, it, halfSize * 2f)","FlightGesturePainter.draw(canvas, it, halfSize * 2f / (if (species == PetType.BLOOP) spriteAtlasDrawScale else 1f))"]
])
preview("feature/home/HomeLocomotion",[
    ["private fun drawFlight(","internal fun drawFlight("],
    ["referenceBounds: List<Rect>? = null,","private val flightScale: Float = 1f,\n    referenceBounds: List<Rect>? = null,"],
    ["val size: Float = standingCell.width()","val size: Float = standingCell.width() * flightScale"],
    ["val bitmap: Bitmap = if (sailor)",`val bitmap: Bitmap = if (${sheet}.owns(atlasPath)) ${sheet}.motion(context.assets, atlasPath)
                else if (sailor)`],
    ["val anchor: PointF? = if (json.optJSONObject",`if (${sheet}.owns(atlasPath)) {
                val field = 384f * spec.renderHints.drawScale
                val scale = .8f * field * 2f / (if (stage == PetStage.BABY) 504f else 496f)
                val pivot = PointF(width / 2f, height * (.5f + 128f / field))
                val frames = (0 until spec.frameCount).map {
                    val x = it % spec.columns * width
                    val y = it / spec.columns * height
                    bitmap to Rect(x, y, x + width, y + height)
                }
                val cloud = HomeSpriteFrames(sleep.frames.map { frames[it] }, pivot, scale)
                return@withContext HomeLocomotion(pet, frames, withWake, false, anchor = pivot,
                    cellScale = scale, flightScale = 384f / field,
                    frameMirrors = List(spec.frameCount) { it == 9 },
                    restArtwork = HomeRestArtwork(cloud, sleep.frames.indices.toList(), false))
            }
            val anchor: PointF? = if (json.optJSONObject`]
])
preview("core/visuals/SailorRegion",[
    ['@Suppress("DEPRECATION")',`fun isBloop(spec: PetAtlasSpec): Boolean = spec.petId == "bloop" &&
        spec.atlasPath.endsWith("/ilusionista_care_v1.webp") && spec.columns == 4 && spec.rows == 6

    @Suppress("DEPRECATION")`],
    ["require(supports(spec) && first","require((supports(spec) || isBloop(spec)) && first"]
])
preview("feature/care/CarePoseSpec",[
    ["action != null && SailorRegion.supports(spec.atlas)","action != null && (SailorRegion.supports(spec.atlas) || SailorRegion.isBloop(spec.atlas))"]
])
preview("core/visuals/FlightGesturePainter",[
    ["drawWisps(canvas, t, pulse, action.accents.takeIf { it > 0 } ?: 3)",`if (action.frame == 6) {
                    // Destello junto a la chistera durante el truco, separado de los ojos.
                    canvas.save()
                    canvas.translate(if (action.baby) -.23f else -.15f, -.23f - .11f * t)
                    drawLight(canvas, pulse * .045f, outlined = true)
                    canvas.restore()
                } else drawWisps(canvas, t, pulse, action.accents.takeIf { it > 0 } ?: 3)`],
    ["bubble(canvas, center, y, size)",`bubble(canvas, center, y, size)
        repeat(2) { index ->
            val theta = PI.toFloat() * (index + (t - .5f) * 2f)
            canvas.save()
            canvas.translate(center + size * 1.36f * cos(theta), y + size * 1.30f * sin(theta))
            drawLight(canvas, size * .29f, outlined = true)
            canvas.restore()
        }`]
])
preview("feature/home/SignaturePainter",[
    ["val x: Float = 96f + 58f * strength","val x: Float = 96f - 43f * strength"],
    ["c.drawCircle(x - 19f, y + 19f + sin(15f * t) * 8f, 5f, paint)",`c.drawCircle(x - 19f, y + 19f + sin(15f * t) * 8f, 5f, paint)
        tint(0xffffd66b.toInt(), strength)
        repeat(3) { i ->
            val a = 7f * t + i * 2f * PI.toFloat() / 3f
            val sx = x + 26f * cos(a)
            val sy = y + 22f * sin(a)
            val r = 6f * strength
            c.drawOval(sx - r, sy - r * .27f, sx + r, sy + r * .27f, paint)
            c.drawOval(sx - r * .27f, sy - r, sx + r * .27f, sy + r, paint)
        }`]
])
preview("feature/care/SpeciesCareRenderer",[
    ["private var sailor: Boolean = false","private var adultIllusion = false\n    private var sailor: Boolean = false"],
    ["sailor = com.pixelpals","adultIllusion = pet == PetType.BLOOP && pack.stage == PetStage.ADULT\n        sailor = com.pixelpals"],
    ["PetCare3dPreview.drawFitted(canvas, previewToolBitmap(art, action), box, previewPaint)",`if (pet == PetType.BLOOP && scene.hasContact && action == CareSceneAction.MEDICINE) {
            val mouth = point(anchors.mouth)
            canvas.save()
            canvas.rotate(58f, mouth.x, mouth.y)
            PetCare3dPreview.drawFitted(canvas, art.spoon, box, previewPaint)
            canvas.restore()
            return
        }
        PetCare3dPreview.drawFitted(canvas, previewToolBitmap(art, action), box, previewPaint)
        if (pet == PetType.BLOOP && action == CareSceneAction.PLAY && !reduced && scene.hasContact && !scene.isCancelled) {
            // La burbuja sale del juguete, roza la manita y se convierte en una estrella.
            val t = ((scene.progress - .09f) / .77f).coerceIn(0f, 1f)
            if (t <= 0f || t >= 1f) return
            val arrive = (t / .56f).coerceAtMost(1f)
            val rise = ((t - .56f) / .44f).coerceIn(0f, 1f)
            val hand = point(CarePoint(anchors.body.x + (if (adultIllusion) .205f else .266f), if (adultIllusion) .43f else .56f))
            val x = pos.x + (hand.x - pos.x) * arrive + subjectWidth * (.04f * (1f - arrive) * sin(t * PI.toFloat()) + .08f * rise)
            val y = pos.y + (hand.y - pos.y) * arrive - subjectWidth * (.10f * (1f - arrive) + .28f * rise)
            val radius = subjectWidth * .057f * sin(PI.toFloat() * t)
            if (radius < .5f) return
            previewPaint.color = 0x92aff6ff.toInt()
            canvas.drawCircle(x,y,radius,previewPaint)
            previewPaint.color = 0xffffe182.toInt()
            canvas.drawOval(x-radius,y-radius*.23f,x+radius,y+radius*.23f,previewPaint)
            canvas.drawOval(x-radius*.23f,y-radius,x+radius*.23f,y+radius,previewPaint)
            previewPaint.color = Color.WHITE
            canvas.drawCircle(x-radius*.43f,y-radius*.49f,radius*.20f,previewPaint)
        }`],
    ["PetType.BLOOP -> if (pack.stage == PetStage.BABY) .29f else .10f","PetType.BLOOP -> if (pack.stage == PetStage.BABY) .29f else .19f"],
    ["CareSceneAction.FEED, CareSceneAction.MEDICINE -> .30f",`CareSceneAction.FEED -> if (pet == PetType.BLOOP) .265f else .30f
            CareSceneAction.MEDICINE -> if (pet == PetType.BLOOP) .38f else .30f`],
    ["if (reduced || (sailor && action == CareSceneAction.FEED))","if (reduced || (sailor && action == CareSceneAction.FEED) || (pet == PetType.BLOOP && (action == CareSceneAction.FEED || action == CareSceneAction.MEDICINE)))"],
    ["if (sailor)\n                    CarePoint(stageCenterX",`if (pet == PetType.BLOOP)
                    CarePoint(it.x - size * .099f, it.y + size * (if (adultIllusion) .079f else .098f))
                else if (sailor)
                    CarePoint(stageCenterX`],
    ["if (sailor)\n                    CarePoint(it.x + interactionDirection",`if (pet == PetType.BLOOP)
                    CarePoint(it.x + size * .047f, it.y - size * .026f)
                else if (sailor)
                    CarePoint(it.x + interactionDirection`],
    ["CarePoint(it.x + interactionDirection * size * .05f, it.y - size * .13f)",`if (pet == PetType.BLOOP)
                CarePoint(it.x + interactionDirection * size * .035f, it.y - size * .064f)
                else CarePoint(it.x + interactionDirection * size * .05f, it.y - size * .13f)`]
])
preview("feature/home/InstinctExpression",[
    ["CompanionEmotion.SERENE -> if (baby) intArrayOf(0, 1, 0) else intArrayOf(0, 5, 0)","CompanionEmotion.SERENE -> intArrayOf(0, 1, 0)"]
])
const roomTest="app/src/androidTest/java/com/pixelpals/app/feature/home/RoomObjectReviewTest.kt"
const room=read(roomTest)
    .replace("capture(scenario, pet, stage, report)",'for (toy in listOf("pinwheel", "star_toy")) capture(scenario, pet, stage, report, toy)')
    .replace("stage: PetStage, report: File)","stage: PetStage, report: File, toy: String)")
    .replace('else -> "pinwheel"', 'else -> toy')
    .replace('val key = "$pet-$stage"', 'val key = "$pet-$stage" + if (toy == "star_toy") "-star" else ""')
writeFileSync(root+roomTest,room)
