import {readFileSync, writeFileSync, copyFileSync,realpathSync} from "node:fs"
import {resolve} from "node:path"
const root="build/bloop-ilusionista/fase3/android/"
const docs="docs/companion/bloop-ilusionista/fase3/"
const read=p=>readFileSync(p,"utf8")
if(realpathSync(root+"app/src")!==resolve(root+"app/src") ||
    !read(root+"app/build.gradle.kts").includes('applicationIdSuffix = ".backupqailusion3"')) throw Error("Falta copia independiente")
for(const age of ["bebe","adulto"]){
    const folder="app/src/carePreview/assets/pets/bloop/"+(age==="bebe"?"baby/":"")
    const json=JSON.parse(read(folder+"care_v1.json"))
    const rows=read(docs+"medidas.csv").trim().split("\n").filter(l=>l.startsWith(age+","))
    if(rows.length!==24) throw Error(age)
    json.anchors=rows.map((line,i)=>{
        const [,index,,,,base,x,y,hx,hy,bx,by]=line.split(",").map(Number)
        if(index!==i||base!==238) throw Error(line)
        const pt=(a,b)=>[a/256,b/256]
        return {mouth:pt(x,y),head:pt(hx,hy),body:pt(bx,by),ground:pt(128,base)}
    })
    writeFileSync(docs+"anclajes-"+age+".json",JSON.stringify(json.anchors,null,2)+"\n")
    writeFileSync(root+folder+"care_v1.json",JSON.stringify(json))
    copyFileSync(docs+"cuidados-"+age+".png",root+folder+"care_v1.png")
}
function preview(name, edits){
    const path="app/src/main/java/com/pixelpals/app/"+name+".kt"
    let code=read(path)
    for(const [a,b] of edits){
        if(!code.includes(a))throw Error(name+" "+a)
        code=code.replace(a,b)
    }
    writeFileSync(root+path,code)
}
// El corte de los originales y su sustitución de F6 no corresponden al atlas nuevo.
preview("core/visuals/FlightFrames",[
    ["R.drawable.bloop_adult_2d_float,\n                R.drawable.bloop_adult_2d_sleep","R.drawable.bloop_adult_2d_poof,\n                R.drawable.bloop_adult_2d_sleep"],
    ["val masked = id == R.drawable.bloop_baby_2d_poof || id == R.drawable.bloop_adult_2d_tender ||\n            id == R.drawable.bloop_adult_2d_peek || id == R.drawable.diablillo_8","val masked = id == R.drawable.diablillo_8"]
])
preview("feature/home/HomeLocomotion",[
    ["private fun drawFlight(","internal fun drawFlight("],
    ["// The new shy and tender poses",`if (pet == PetType.BLOOP) return HomeLocomotion(pet, frames, bank.clips, false,
                anchor = PointF(192f, 320f), cellScale = .8f * 768f / (if (stage == PetStage.BABY) 504f else 496f),
                restArtwork = HomeRestArtwork.load(context, pet, stage))
            // The new shy and tender poses`]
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
            val hand = point(CarePoint(anchors.body.x + .26f, .43f))
            val x = pos.x + (hand.x - pos.x) * arrive + subjectWidth * .04f * sin(t * PI.toFloat())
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
                    CarePoint(it.x - size * .099f, it.y + size * .098f)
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
