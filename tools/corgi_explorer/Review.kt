package com.pixelpals.qa.explorerphase2

import android.app.Instrumentation
import android.graphics.*
import android.os.Bundle
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.*
import com.pixelpals.app.core.motion.CorgiPostureMotion.Transition
import com.pixelpals.app.core.stage.PetStage
import java.io.File
import java.io.PrintWriter
import java.util.Locale
import kotlin.math.*

private const val STEP_MS: Int = 20
private const val DURATION_MS: Int = 20000
private data class Sample(val key: String, val label: String, val flip: Boolean=false,
    val offset: Float=0f, val joint: Float=0f, val idle: Boolean=false)

private fun walk(t: Int,reverse: Boolean): Sample {
    val distance: Float = 0.44f * (t+.1f)/520f
    val facing: Int = if (reverse) -1 else 1
    // The engine expects pixels. GroundGait clamps strides shorter than one pixel.
    val pose: Int = CorgiGait.frameAt(distance*CELL,CELL.toFloat())
    check(pose==10+(t/130)%4) { "Unexpected gait at $t ms: $pose" }
    return Sample("M$pose","Marcha",reverse,(distance-.66f)*facing)
}
private fun turn(t: Int,reverse: Boolean): Sample {
    val pose: CorgiTurnMotion.Pose = CorgiTurnMotion.poseAt((t+1)/1000f)
    return Sample("M"+pose.frame,"Giro",pose.mirrored xor reverse,if (reverse) -.66f else .66f)
}
private fun rest(t: Int): Sample {
    val posture: CorgiPostureMotion = CorgiPostureMotion
    fun frame(direction: Transition,time: Int): String = "M"+posture.poseAt(direction,(time+1)/1000f).frame
    return when {
        t<520 -> Sample(frame(Transition.SIT_DOWN,t),"Se sienta")
        t<3000 -> Sample("C"+(16+((t-520)/400).coerceAtMost(3)),"Descanso")
        t<3680 -> Sample("C"+(19-(t-3000)/170),"Despertar")
        else -> Sample(frame(Transition.STAND_UP,t-3680),"Se levanta")
    }
}
private fun sample(ms: Int): Sample {
    // Two mirrored ten-second takes at 50 Hz.
    val reverse: Boolean = ms>=10000
    val t: Int = ms%10000
    val pose: Sample = when {
        t<1560 -> walk(t,false)
        t<2120 -> turn(t-1560,false)
        t<3680 -> walk(t-2120,true)
        t<4240 -> turn(t-3680,true)
        t<5800 -> Sample("M0","Cola y orejas",false,-.66f,(t-4240)/1000f,true)
        else -> rest(t-5800).copy(offset=-.66f)
    }
    if (!reverse) return pose
    return pose.copy(flip=!pose.flip,offset=-pose.offset)
}
private fun detail(t: Int, age: PetStage): Sample {
    val sit: CorgiPostureMotion = CorgiPostureMotion
    return when {
        t<2800 -> Sample("M"+sit.restingFrame((t+1)/1000f),"Parpadeo")
        t<5800 -> Sample("C"+listOf(8,9,10,9,10,11)[(t-2800)/500],"Caricias")
        t<7100 -> Sample("M0","Expresión",joint=(t-5800)/1000f)
        t<8400 -> Sample("M22","De frente",joint=(t-7100)/1000f)
        t<9200 -> Sample("M3","Olfateo")
        else -> Sample("M2","Juego",joint=if(age==PetStage.BABY) (t-9200)/1000f else 0f)
    }
}
class Review: Instrumentation() {
    private val paint: Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val folder: File get() = targetContext.filesDir
    override fun onCreate(arguments: Bundle?) { super.onCreate(arguments); start() }
    override fun onStart() {
        val result: Bundle = Bundle()
        try {
            runReview()
            result.putString("result","PASS: 46 cells, 1500 frames, both stages")
            finish(-1,result)
        } catch (error: Throwable) {
            result.putString("failure",error.stackTraceToString().take(1800))
            finish(0,result)
        }
    }
    private fun runReview() {
        val actors: List<Frames> = File(folder,"control.csv").printWriter().use { writer ->
            writer.println("age,key,changed,alpha_errors,edge_pixels,original_bottom,delta")
            PetStage.entries.map { Frames(targetContext.assets,it,writer) }
        }
        actors.forEach { actor ->
            sheet(actor,mainKeys,"main")
            sheet(actor,extraKeys,"extra")
        }
        val screen: Bitmap = Bitmap.createBitmap(960,600,Bitmap.Config.ARGB_8888)
        val canvas: Canvas = Canvas(screen)
        val movie: File = File(folder,"movie").apply { mkdirs() }
        File(folder,"frames.csv").printWriter().use { log ->
            log.println("ms,age,key,mirror,label,offset")
            for (ms in 0 until DURATION_MS+10000 step STEP_MS) {
                val captions: List<Sample> = actors.map { actor ->
                    if (ms<DURATION_MS) sample(ms) else detail(ms-DURATION_MS,actor.stage)
                }
                drawFrame(canvas,ms,captions,actors)
                for (i in actors.indices) with(captions[i]) { log.println("$ms,"+actors[i].name+",$key,$flip,$label,$offset") }
                save(screen,File(movie,String.format(Locale.ROOT,"%04d.png",ms/STEP_MS)))
            }
        }
    }
    private fun sheet(actor: Frames,keys: List<String>,name: String) {
        val bitmap: Bitmap = Bitmap.createBitmap(1024,768,Bitmap.Config.ARGB_8888)
        val canvas: Canvas = Canvas(bitmap)
        canvas.drawColor(Color.rgb(38,37,56))
        keys.forEachIndexed { index,key ->
            val rect: Rect = region(index,CELL)
            val source: Rect = region(key.drop(1).toInt(),CELL)
            canvas.drawBitmap(actor.dressed.getValue(key.first()),source,rect,paint)
            text(canvas,key,rect.left+6f,rect.top+21f,14f,Color.LTGRAY)
        }
        save(bitmap,File(folder,actor.name+"-"+name+".png"))
        bitmap.recycle()
    }
    private fun drawFrame(canvas: Canvas,ms: Int,poses: List<Sample>,actors: List<Frames>) {
        val light: Boolean = ms in 10000..19999
        val ink: Int = if (light) Color.rgb(32,43,59) else Color.WHITE
        val accent: Int = if (light) Color.rgb(46,102,77) else Color.rgb(242,206,131)
        canvas.drawColor(if (light) Color.rgb(248,245,236) else Color.rgb(35,36,55))
        text(canvas,"Corgi Explorador",32f,44f,28f,ink)
        text(canvas,poses.first().label,704f,44f,24f,accent)
        text(canvas,"BEBÉ   /   73 %",33f,90f,16f,accent)
        text(canvas,"ADULTO   /   100 %",511f,90f,16f,accent)
        actors.forEachIndexed { i,actor ->
            for (row in 0..1) {
                val baseY: Float = 310f+row*240
                val left: Float = 18f+i*478
                paint.color=if(light) 0x30000000 else 0x30ffffff
                canvas.drawLine(left,baseY,left+444f,baseY,paint)
                text(canvas,if(row==0)"Original" else "Explorador",left+12f,baseY+24f,15f,ink)
                text(canvas,poses[i].key,left+391f,baseY+24f,15f,accent)
                canvas.save()
                canvas.translate(left+222f,baseY)
                drawActor(canvas,actor,poses[i],row==1)
                canvas.restore()
            }
        }
    }
    private fun drawActor(canvas: Canvas,actor: Frames,pose: Sample,wear: Boolean) {
        val key: String = pose.key
        val index: Int = key.drop(1).toInt()
        val atlas: Bitmap = (if(wear) actor.dressed else actor.plain).getValue(key.first())
        val source: Rect = region(index,CELL)
        val size: Float = 198f * PetArtworkScale.growthScale(PetType.CORGI,actor.stage)
        val scale: Float = when {
            key.startsWith('M') -> CorgiArtworkScale.ORIGINAL_CELL * CorgiArtworkScale.originalFrame(index)
            else -> CorgiArtworkScale.careCell(if(index>=16) com.pixelpals.app.core.care.scene.CareSceneAction.REST else com.pixelpals.app.core.care.scene.CareSceneAction.PET)
        }
        val ground: Float = if (key.startsWith('M')) CorgiArtworkScale.ORIGINAL_GROUND else .93f
        val width: Float = size*scale
        val box: RectF = RectF(-width/2,-width*ground,width/2,width*(1-ground))
        canvas.translate(size*pose.offset,0f)
        if (pose.flip) canvas.scale(-1f,1f)
        when {
            pose.idle -> actor.idle.draw(canvas,box,pose.joint) { canvas.drawBitmap(atlas,source,box,paint) }
            pose.joint>0f && actor.mesh(wear).prepare(index,pose.joint,90,90,if(index==2)"bow" else "wag") -> actor.mesh(wear).draw(canvas,box,paint)
            else -> canvas.drawBitmap(atlas,source,box,paint)
        }
    }
    private fun text(canvas: Canvas,value: String,x: Float,y: Float,size: Float,color: Int) {
        paint.color=color
        paint.textSize=size
        paint.typeface=Typeface.DEFAULT_BOLD
        canvas.drawText(value,x,y,paint)
    }
    private fun save(bitmap: Bitmap,file: File) {
        file.outputStream().buffered().use { check(bitmap.compress(Bitmap.CompressFormat.PNG,100,it)) }
    }
}
