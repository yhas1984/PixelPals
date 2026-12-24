package com.pixelpals.qa.gingercoquette2

import android.app.Instrumentation
import android.graphics.*
import android.os.Bundle
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.*
import com.pixelpals.app.core.motion.GingerPostureMotion.Transition
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.feature.home.CompanionMotion
import com.pixelpals.app.feature.home.CompanionRestPreview
import com.pixelpals.app.feature.home.HomeGait
import java.io.File
import java.util.Locale
import kotlin.math.*

private val ginger = PetType.GINGER
private data class Sample(val frame:Int,val label:String,val flip:Boolean=false,val x:Float=0f,
                          val y:Float=0f,val rotation:Float=0f,val look:String="M$frame")

private fun motion(ms:Int, actor:Frames, desktop:Boolean, size:Float):Sample {
    val stride = if (desktop) .88f*size else 105f*size/CompanionRestPreview.HOME_ACTOR_SIZE
    fun walk(t:Int, cycles:Int, start:Int, right:Boolean):Sample {
        val duration=800*cycles
        val p=(t+.1f)/duration
        val progress=if (desktop) p*p*(3-2*p) else GroundGait.cruiseProgress(t+.1f,duration.toFloat(),100f)
        val distance=stride*cycles*progress
        val phase=if(desktop) distance/(size*.22f) else HomeGait.cycles(ginger,distance,size)*4
        val wave=sin(phase*Math.PI.toFloat())
        val moving=if(desktop) 4*p*(1-p) else 1f
        val sign=if(right) 1 else -1
        val gait=HomeGait.forPet(ginger)
        return Sample(4+phase.toInt()%4,"Marcha",right,stride*start+sign*distance,
            -abs(wave)*moving*(if(desktop)1.8f else gait.bounce),
            wave*sign*moving*(if(desktop)1.2f else gait.sway))
    }
    fun turn(t:Int, right:Boolean):Sample {
        val pose=GingerTurnMotion.poseAt((t+1)/1000f)
        return Sample(if(actor.baby) 18 else pose.frame,"Giro",pose.mirrored xor right,
            if(right) stride else -stride,look=if(pose.frame==18)"M18" else "T${pose.frame}")
    }
    fun sit(t:Int, up:Boolean=false):Sample {
        val direction=if(up) Transition.STAND_UP else Transition.SIT_DOWN
        return Sample(GingerPostureMotion.poseAt(direction,(t+1)/1000f).frame,if(up)"Se levanta" else "Se sienta")
    }
    fun sleep(t:Int, seated:Boolean):Sample {
        if (actor.baby && !seated && t<660) return sit(t)
        return Sample(if(actor.baby) 2 else GingerRestMotion.restFrame((t+1)/1000f,seated),"Descanso")
    }
    fun wake(t:Int):Sample {
        if(!actor.baby) return Sample(GingerRestMotion.wakeFrame((t+1)/1000f,21),"Despertar")
        val unfold=((CompanionMotion.WAKE_SECONDS-GingerPostureMotion.DURATION_SECONDS)*1000).roundToInt()
        val end=if(desktop) 840 else unfold
        if(t>=end) return sit(t-end,true)
        return Sample(when {
            t<(if(desktop) 240 else unfold/3) -> 2
            t<(if(desktop) 660 else unfold*2/3) -> 3
            else -> 0
        },"Despertar")
    }
    val raw=when {
        ms<800 -> walk(ms,1,0,false)
        ms<1300 -> turn(ms-800,false)
        ms<2900 -> walk(ms-1300,2,-1,true)
        ms<3400 -> turn(ms-2900,true)
        ms<4200 -> walk(ms-3400,1,1,false)
        ms<4860 -> sit(ms-4200)
        ms<5340 -> Sample(0,"Sentada")
        ms<7140 -> sleep(ms-5340,true)
        ms<8640 -> wake(ms-7140)
        ms<8940 -> Sample(18,"De pie")
        ms<10500 -> sleep(ms-8940,false)
        else -> wake(ms-10500)
    }
    return if(desktop) raw.copy(flip=!raw.flip,x=-raw.x,rotation=-raw.rotation) else raw
}

class Review: Instrumentation() {
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val folder:File get()=targetContext.filesDir
    override fun onCreate(arguments:Bundle?) { super.onCreate(arguments); start() }
    override fun onStart() {
        val result=Bundle()
        try {
            render()
            result.putString("result","PASS · 1200 frames · two ages · two profiles")
            finish(-1,result)
        } catch(e:Throwable) {
            result.putString("failure",e.stackTraceToString().take(1600))
            finish(0,result)
        }
    }

    private fun render() {
        val actors=File(folder,"control.csv").printWriter().use { out ->
            out.println("age,key,height,margin,original_bottom,look_bottom")
            PetStage.entries.map { Frames(it,targetContext.assets,out) }
        }
        actors.forEach { actor ->
            val qa=Bitmap.createBitmap(4*CELL,((actor.poses.size+3)/4)*CELL,Bitmap.Config.ARGB_8888)
            val canvas=Canvas(qa)
            canvas.drawColor(0xff292536.toInt())
            actor.poses.entries.forEachIndexed { i,(key,image) ->
                val box=cell(i)
                canvas.drawBitmap(image,null,box,paint)
                label(canvas,key,box.left+6f,box.top+25f,18f,Color.WHITE)
            }
            save(qa,File(folder,"qa-${actor.name}.png"))
            qa.recycle()
        }
        val screen=Bitmap.createBitmap(1120,620,Bitmap.Config.ARGB_8888)
        val canvas=Canvas(screen)
        val dir=File(folder,"movie").apply { mkdirs() }
        File(folder,"frames.csv").printWriter().use { out ->
            out.println("ms,age,host,action,base,look,mirror,x,y,angle")
            for (ms in 0 until 24000 step 20) {
                val desktop=ms>=12000
                val ink=if(desktop) 0xff402938.toInt() else 0xfffdf5ec.toInt()
                val accent=if(desktop) 0xff932d51.toInt() else 0xffffb3ca.toInt()
                val host=if(desktop)"Escritorio" else "Inicio"
                canvas.drawColor(if(desktop) 0xfffff8f2.toInt() else 0xff282537.toInt())
                label(canvas,"Ginger Coquette",24f,42f,28f,ink)
                label(canvas,"PixelPals   /   $host    ·    ${ms/1000}s",830f,40f,19f,accent)
                actors.forEachIndexed { index,actor ->
                    val left=24f+index*552
                    val size=(if(desktop) 200f else CompanionRestPreview.HOME_ACTOR_SIZE)*PetArtworkScale.growthScale(ginger,actor.stage)
                    val s=motion(ms%12000,actor,desktop,size)
                    out.println("$ms,${actor.name},$host,${s.label},M${s.frame},${s.look},${s.flip},${s.x},${s.y},${s.rotation}")
                    label(canvas,if(actor.baby)"BEBÉ   /   70 %" else "ADULTA   /   100 %",left,87f,17f,accent)
                    label(canvas,s.label,left+378f,87f,18f,ink)
                    for (row in 0..1) {
                        val base=310f+row*253
                        val dressed=row==1
                        val key=if(dressed)s.look else "M${s.frame}"
                        paint.color=if(desktop)0x35453942 else 0x40ffffff
                        canvas.drawLine(left,base,left+514,base,paint)
                        label(canvas,if(dressed)"Coquette" else "Original",left,base+22,16f,ink)
                        label(canvas,key,left+472,base+22,16f,accent)
                        val width=size*GingerArtworkScale.CELL*GingerArtworkScale.frame(s.frame)
                        val ground=width*GingerArtworkScale.GROUND
                        val target=RectF(-width/2,-ground,width/2,width-ground)
                        check(abs(s.x)+width*.53f < 257)
                        canvas.save()
                        canvas.translate(left+257+s.x,base+s.y)
                        canvas.rotate(s.rotation)
                        if(s.flip)canvas.scale(-1f,1f)
                        if(dressed)canvas.drawBitmap(actor.poses.getValue(key),null,target,paint)
                        else {
                            if(actor.baby && s.frame>=4)canvas.clipRect(target.left,target.top+width*16/CELL,target.right,target.bottom)
                            canvas.drawBitmap(actor.original,cell(s.frame),target,paint)
                        }
                        canvas.restore()
                    }
                }
                save(screen,File(dir,String.format(Locale.ROOT,"%04d.png",ms/20)))
            }
        }
    }
    private fun label(canvas:Canvas,value:String,x:Float,y:Float,size:Float,color:Int) {
        paint.color=color
        paint.textSize=size
        paint.typeface=Typeface.DEFAULT_BOLD
        canvas.drawText(value,x,y,paint)
    }
    private fun save(bitmap:Bitmap,file:File) {
        file.outputStream().buffered().use { check(bitmap.compress(Bitmap.CompressFormat.PNG,100,it)) }
    }
}
