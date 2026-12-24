package com.pixelpals.qa.explorerphase2

import android.app.Instrumentation
import android.graphics.*
import android.os.Bundle
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.CorgiArtworkScale
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.feature.overlay.behavior.PetAtlasSpec
import java.io.File

private val actions: List<CareSceneAction> = listOf(
    CareSceneAction.FEED, CareSceneAction.PLAY, CareSceneAction.PET,
    CareSceneAction.CLEAN, CareSceneAction.REST, CareSceneAction.MEDICINE
)
private val labels: List<String> = listOf("Comida", "Juego", "Caricias", "Aseo", "Descanso", "Medicina")

class AtlasReview : Instrumentation() {
    private val folder: File get() = targetContext.filesDir
    private val paint: Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val spritePaint: Paint = Paint(Paint.FILTER_BITMAP_FLAG)
    override fun onCreate(arguments: Bundle?) {
        super.onCreate(arguments)
        start()
    }
    override fun onStart() {
        val result: Bundle = Bundle()
        try {
            val actors: List<Frames> = File(folder, "control.csv").printWriter().use { writer ->
                writer.println("age,key,changed,alpha_errors,edge_pixels,original_bottom,delta")
                PetStage.entries.map { Frames(targetContext.assets,it,writer,isFullAtlas = true) }
            }
            for (actor in actors) {
                exportAtlas(actor, 'M', actor.motion)
                exportAtlas(actor, 'C', actor.care)
            }
            compareFrames(actors)
            result.putString("result","PASS: 94 cells, 4 PNG round trips, 94 comparison panels")
            finish(-1,result)
        } catch (error: Throwable) {
            result.putString("failure",error.stackTraceToString().take(1800))
            finish(0,result)
        }
    }
    private fun exportAtlas(actor: Frames, bank: Char, spec: PetAtlasSpec) {
        val bitmap: Bitmap = actor.dressed.getValue(bank)
        check(spec.columns == 4 && spec.rows == 6 && spec.frameWidth == CELL && spec.frameHeight == CELL)
        check(spec.clips.all { clip -> clip.frames.all { it in 0 until spec.frameCount } })
        if (bank == 'M') {
            val reserve: Rect = region(23,CELL)
            for (y in reserve.top until reserve.bottom) for (x in reserve.left until reserve.right) {
                check(bitmap.getPixel(x,y) == 0 && actor.plain.getValue(bank).getPixel(x,y) == 0)
            }
        }
        val file: File = File(folder, actor.name + "-" + spec.atlasPath.substringAfterLast('/'))
        save(bitmap,file)
        val decoded: Bitmap = requireNotNull(BitmapFactory.decodeFile(file.path))
        check(decoded.sameAs(bitmap)) { "PNG round trip failed for $file" }
        decoded.recycle()
    }
    private fun compareFrames(actors: List<Frames>) {
        val bitmap: Bitmap = Bitmap.createBitmap(960,640,Bitmap.Config.ARGB_8888)
        val canvas: Canvas = Canvas(bitmap)
        val movie: File = File(folder,"panels").apply { mkdirs() }
        for (bank in listOf('M','C')) for (index in 0 until (if (bank == 'M') 23 else 24)) {
            for (mirror in listOf(false,true)) {
                drawPanel(canvas,bank,index,mirror)
                actors.forEachIndexed { column, actor ->
                    canvas.save()
                    canvas.translate(246f+column*468f,0f)
                    if (mirror) canvas.scale(-1f,1f)
                    drawPair(canvas,actor,bank,index)
                    canvas.restore()
                }
                val side: String = if (mirror) "L" else "R"
                save(bitmap, File(movie,"$side$bank$index.png"))
            }
        }
        bitmap.recycle()
    }
    private fun drawPair(canvas: Canvas, actor: Frames, bank: Char, index: Int) {
        val scale: Float = if (bank=='M') CorgiArtworkScale.ORIGINAL_CELL * CorgiArtworkScale.originalFrame(index)
            else CorgiArtworkScale.careCell(actions[index/4])
        val size: Float = 246f * scale * PetArtworkScale.growthScale(PetType.CORGI,actor.stage)
        val ground: Float = if (bank=='M') CorgiArtworkScale.ORIGINAL_GROUND else actor.care.pivot!!.y / CELL.toFloat()
        val src: Rect = region(index,CELL)
        val dst: RectF = RectF(-size/2,326f-size*ground,size/2,326f+size*(1-ground))
        canvas.drawBitmap(actor.plain.getValue(bank),src,dst,spritePaint)
        dst.offset(0f,266f)
        canvas.drawBitmap(actor.dressed.getValue(bank),src,dst,spritePaint)
    }
    private fun drawPanel(canvas: Canvas,bank: Char,index: Int,light: Boolean) {
        val ink: Int = if (light) Color.rgb(38,42,49) else Color.rgb(247,245,232)
        val accent: Int = if (light) Color.rgb(50,97,76) else Color.rgb(244,204,128)
        canvas.drawColor(if (light) Color.rgb(249,245,233) else Color.rgb(32,35,51))
        fun label(value: String,x: Float,y: Float,size: Float,color: Int) {
            paint.typeface = Typeface.DEFAULT_BOLD
            paint.color = color
            paint.textSize = size
            canvas.drawText(value,x,y,paint)
        }
        val action: String = if (bank == 'C') labels[index/4] else "Movimiento"
        label("Corgi Explorador",28f,42f,28f,ink)
        label("$action   ·   $bank$index",710f,42f,22f,accent)
        label("BEBÉ   /   73 %",30f,89f,16f,accent)
        label("ADULTO   /   100 %",500f,89f,16f,accent)
        for (x in listOf(30f,500f)) {
            label("Original",x,353f,16f,ink)
            label("Explorador",x,619f,16f,ink)
            paint.color = if (light) 0x30000000 else 0x30ffffff
            for (y in listOf(326f,592f)) canvas.drawLine(x,y,x+428f,y,paint)
        }
    }
    private fun save(bitmap: Bitmap,file: File) {
        file.outputStream().buffered().use { check(bitmap.compress(Bitmap.CompressFormat.PNG,100,it)) }
    }
}
