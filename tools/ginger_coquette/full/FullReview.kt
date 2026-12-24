package com.pixelpals.qa.gingercoquette3

import android.app.Instrumentation
import android.graphics.*
import android.os.Bundle
import com.pixelpals.app.core.motion.GingerArtworkScale
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.feature.home.*
import com.pixelpals.qa.gingercoquette2.cell
import java.io.*
import kotlin.random.Random

class FullReview : Instrumentation() {
    override fun onCreate(arguments: Bundle?) {
        super.onCreate(arguments)
        start()
    }

    override fun onStart() {
        try {
            val dir = targetContext.filesDir
            val ages = listOf(PetStage.BABY, PetStage.ADULT).map { Atlas(it,targetContext.assets) }
            File(dir,"cells.csv").printWriter().use { out ->
                out.println("stage,key,left,top,right,bottom,target,margin")
                ages.forEach { it.prepare(dir,out) }
            }
            val review = Sequence(ages,dir)
            review.gallery()
            val n = review.room()
            finish(-1,Bundle().apply { putString("result","PASS $n room frames on ${android.os.Build.MODEL}") })
        } catch (e: Throwable) {
            finish(0,Bundle().apply { putString("failure",android.util.Log.getStackTraceString(e)) })
        }
    }
}

private class Sequence(val ages: List<Atlas>, val dir: File) {
    val assets = ages.first().assets
    val movie = File(dir,"movie").apply { mkdirs() }
    val panels = File(dir,"panels").apply { mkdirs() }
    val image = Bitmap.createBitmap(1280,720,Bitmap.Config.ARGB_8888)
    val canvas = Canvas(image)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        textAlign = Paint.Align.CENTER
    }
    fun label(text: String, x: Float, y: Float, size: Float, hex: String = "#fff2df") {
        ink.color = Color.parseColor(hex)
        ink.textSize = size
        canvas.drawText(text,x,y,ink)
    }

    fun header(title: String) {
        image.eraseColor(Color.rgb(38,30,51))
        label("GINGER   /   COQUETTE",175f,42f,21f,"#ffb2b2")
        label(title,640f,43f,30f)
        label("Bebé    × 0,70      /      Adulta",1090f,42f,22f)
    }

    fun gallery() {
        val drawn = mutableSetOf<String>()
        val titles = mapOf("groom" to "Aseo","stalk" to "Acecho","pounce" to "Salto",
            "land" to "Aterrizaje","touch_drag" to "En brazos","feed" to "Comida",
            "play" to "Juego","pet" to "Caricias","clean" to "Limpieza","rest" to "Descanso","medicine" to "Medicina")
        fun clips(a: Atlas) = listOf("groom","stalk","pounce","land","touch_drag").map {
            a.motion.getValue(it)
        } + a.care
        val sequence = clips(ages.first())
        check(sequence == clips(ages.last()))
        File(dir,"clips.csv").printWriter().use { out ->
            out.println("clip,key,ms")
            for (clip in sequence) {
                val care = clip in ages.first().care
                val side = if (care) 256 else 384
                for (i in clip.frames) {
                    val key = (if (care) "C" else "M") + i
                    out.println("${clip.id},$key,${clip.ms}")
                    val file = File(panels,"$key.png")
                    if (!drawn.add(key)) continue
                    header(titles.getValue(clip.id) + "   ·   $key")
                    for (j in 0..1) {
                        val cy = 226f+322*j
                        ink.color = Color.parseColor(if (j==0) "#3e354e" else "#fee4d9")
                        canvas.drawRoundRect(20f,cy-154,1260f,cy+154,28f,28f,ink)
                        label(if (j==0) "Original" else "Coquette",141f,cy+6,25f,
                            if (j==0) "#f5d6cd" else "#743b48")
                        for ((k,a) in ages.withIndex()) {
                            val original = if (care) a.originalCare else a.native.original
                            val x = 485f+475*k
                            val w = 314f*a.growth
                            val top = cy+142-w*(if (care) 238f/256 else GingerArtworkScale.GROUND)
                            val dest = RectF(x-w/2,top,x+w/2,top+w)
                            if (j==0) canvas.drawBitmap(original,cell(i,side),dest,paint)
                            else canvas.drawBitmap(a.poses.getValue(key),null,dest,paint)
                        }
                    }
                    image.write(file)
                }
            }
        }
    }
    private val room = assets.load("ginger_cozy.webp")
    private val tree = assets.load("ginger_cat_tree.webp")
    private val yarn = assets.load("ginger_toy.webp")
    private val treeRect = with(GingerCatTree) { RectF(IMAGE_LEFT,IMAGE_TOP,IMAGE_RIGHT,IMAGE_BOTTOM) }
    private val pendant = RectF(166f,332f,226f,401f)

    private fun drawTree(angle: Float) {
        canvas.save()
        canvas.clipOutRect(pendant)
        canvas.drawBitmap(tree,null,treeRect,paint)
        canvas.restore()
        canvas.save()
        canvas.rotate(angle,193f,pendant.top)
        canvas.clipRect(pendant)
        canvas.drawBitmap(tree,null,treeRect,paint)
        canvas.restore()
    }

    private fun drawBall(play: GingerYarnPlay) {
        val x = play.ballX
        val y = play.ballCenterY(550f)
        canvas.save()
        canvas.rotate(play.ballRotation,x,y)
        canvas.drawBitmap(yarn,null,RectF(x-72.5f,y-72.5f,x+72.5f,y+72.5f),paint)
        canvas.restore()
    }

    private fun actor(a: Atlas, x: Float, y: Float, left: Boolean, clip: String, seconds: Float): Int {
        val frame = a.motion.getValue(if (clip=="idle") "sit" else clip).at(seconds)
        val size = GingerYarnPlay.PET_HEIGHT*a.growth*GingerArtworkScale.CELL*GingerArtworkScale.frame(frame)
        val top = y-size*GingerArtworkScale.GROUND
        val dest = RectF(x-size/2,top,x+size/2,top+size)
        canvas.save()
        if (!left) canvas.scale(-1f,1f,x,y)
        val box = RectF(a.boxes.getValue("M$frame"))
        val transform = Matrix()
        transform.setRectToRect(RectF(0f,0f,384f,384f),dest,Matrix.ScaleToFit.FILL)
        transform.mapRect(box)
        check(canvas.clipBounds.contains(box.left.toInt(),box.top.toInt(),box.right.toInt(),box.bottom.toInt())) {
            "Clipped ${a.name} M$frame $box"
        }
        canvas.drawBitmap(a.poses.getValue("M$frame"),null,dest,paint)
        canvas.restore()
        return frame
    }

    fun room(): Int {
        val visits = ages.map { GingerTreeVisit(435f,650f,it.stage) }
        // Place the yarn on the free side of the floor, away from the base of the tree.
        val slot = 525f
        val plays = ages.map { GingerYarnPlay(GingerYarnPlay.standX(slot,it.stage),620f,
            slot,Random(42),roomStage=it.stage) }
        var n = 0
        File(dir,"timeline.csv").printWriter().use { out ->
            out.println("frame,stage,scene,phase,key,x,y,swing,ballX,ballY,hits")
            for (climb in listOf(true,false)) {
                val scene = if (climb) "tree" else "yarn"
                var done = false
                while (!done) {
                    check(n < 900)
                    header(if (climb) "Trepador" else "Ovillo")
                    done = true
                    ages.forEachIndexed { k,a ->
                        val v = visits[k]
                        val p = plays[k]
                        val origin = 12f+634*k
                        val zoom = 620f/770
                        canvas.save()
                        canvas.clipRect(origin,68f,origin+620f,668f)
                        canvas.translate(origin - (if (climb) 0f else 192f*zoom),668f-zoom*750)
                        canvas.scale(zoom,zoom)
                        canvas.drawBitmap(room,null,RectF(0f,0f,1000f,760f),paint)
                        drawTree(if (climb) v.pompomDegrees else 0f)
                        if (!climb) drawBall(p)
                        val phase = if (climb) v.phase.name else p.phase.name
                        val x = if (climb) v.x else p.x
                        val y = if (climb) v.y else p.y
                        val frame = if (climb) actor(a,x,y,v.facingLeft,v.clip,v.clipSeconds)
                            else actor(a,x,y,p.facingLeft,p.clip,p.clipSeconds)
                        canvas.restore()
                        val title = if (k==0) "Bebé" else "Adulta"
                        label("$title    ·    M$frame",origin+310f,703f,22f)
                        out.println("$n,${a.name},$scene,$phase,M$frame,$x,$y,${v.pompomDegrees},${p.ballX},${p.ballCenterY(550f)},${p.hitsDone}")
                        if (phase!="DONE") done = false
                        if (climb) v.advance(.04f) else p.advance(.04f)
                    }
                    image.write(File(movie,n.toString().padStart(4,'0')+".jpg"),true)
                    n++
                }
            }
        }
        check(visits.all { it.x==it.startX && it.y==it.startY })
        check(plays.all { it.hitsDone==it.hitCount && it.ballX==it.ballStartX && it.ballCenterY(550f)==550f })
        return n
    }
}
