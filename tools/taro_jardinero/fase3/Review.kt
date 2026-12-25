package com.pixelpals.qa.tarojardinero3

import android.app.Instrumentation
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.feature.care.CarePropPainter
import android.content.res.AssetManager
import android.graphics.*
import android.os.Bundle
import com.pixelpals.app.core.domain.PetType.TARO
import com.pixelpals.app.core.motion.*
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.SpecialMomentPainter
import com.pixelpals.app.feature.home.*
import java.io.File
import kotlin.math.*

class Review : Instrumentation() {
    override fun onCreate(arguments: Bundle?) {
        super.onCreate(arguments)
        start()
    }
    override fun onStart() {
        try {
            val dir=targetContext.filesDir
            val assets=targetContext.assets
            val ages=File(dir,"medidas.csv").printWriter().use { out ->
                out.println("etapa,pose,x0,y0,x1,y1,margen")
                PetStage.entries.map { Atlas(it,assets,out) }
            }
            check(ages.first().care==ages.last().care && ages.first().motion==ages.last().motion)
            val test=Sequence(ages,assets,dir)
            test.gallery()
            val n=test.run()
            finish(-1,Bundle().apply {
                putString("result","PASS model=${android.os.Build.MODEL} atlas=128 panels=64 frames=$n")
            })
        } catch (e:Throwable) {
            finish(0,Bundle().apply { putString("failure",android.util.Log.getStackTraceString(e)) })
        }
    }
}

private class Sequence(val ages:List<Atlas>,assets:AssetManager,val dir:File) {
    val bitmap=Bitmap.createBitmap(1200,640,Bitmap.Config.ARGB_8888)
    val canvas=Canvas(bitmap)
    val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    val careReview=CareReview(assets)
    val type=Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface=Typeface.create("sans-serif-medium",Typeface.NORMAL)
        textAlign=Paint.Align.CENTER
    }
    val bg=assets.load("taro_cozy.webp")
    val potted=assets.load("taro_toy.webp")
    val blades=PinwheelArtwork()
    val watering=assets.load("taro_signature.webp")
    val painter=SignaturePainter()
    val panels=File(dir,"panels").apply { mkdirs() }
    val movie=File(dir,"movie").apply { mkdirs() }
    val titles=mapOf("idle" to "Calma","idle_front" to "De frente","walk" to "Marcha","turn" to "Giro",
        "hide" to "Refugio","peek" to "Salida","front_social" to "Saludo y sorpresa",
        "touch" to "Contacto","sleep" to "Sueño","curiosity" to "Curiosidad",
        "feed" to "Comida","pet" to "Caricias","play" to "Juego","clean" to "Limpieza",
        "medicine" to "Medicina","rest" to "Descanso")
    fun label(value:String,x:Float,y:Float,size:Float,color:Int=0xffffebc5.toInt()) {
        type.textSize=size
        type.color=color
        canvas.drawText(value,x,y,type)
    }
    fun save(file:File,png:Boolean=false) {
        file.outputStream().buffered().use {
            check(bitmap.compress(if(png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG,94,it))
        }
    }
    fun header(title:String) {
        bitmap.eraseColor(0xff171b33.toInt())
        label("TARO    /    JARDINERO",194f,39f,22f)
        label(title,614f,40f,25f,Color.WHITE)
        label("Bebé    ·    Adulto",1030f,39f,21f,0xff8be1ee.toInt())
    }
    fun gallery() {
        val seen=mutableSetOf<String>()
        val first=ages.first()
        File(dir,"clips.csv").printWriter().use { out ->
            out.println("clip,key,ms")
            for ((prefix,group) in listOf("M" to first.motion,"C" to first.care)) {
                for ((name,clip) in group) for (index in clip.frames) {
                    val key=prefix+index
                    out.println("$name,$key,${clip.ms}")
                    if (!seen.add(key)) continue
                    header(titles.getValue(name)+"   ·   "+key)
                    for (row in 0..1) {
                        val top=65f+284*row
                        paint.color=if (row==0) 0xff30304b.toInt() else 0xfff9edd8.toInt()
                        canvas.drawRoundRect(14f,top,1186f,top+278,20f,20f,paint)
                        label(if(row==0)"Original" else "Jardinero",126f,top+148,24f,
                            if(row==0)Color.WHITE else 0xff34324d.toInt())
                        for ((j,a) in ages.withIndex()) {
                            a.draw(canvas,paint,key,438f+j*480f,top+262,262f*a.growth,base=row==0)
                        }
                    }
                    save(File(panels,"$key.png"),true)
                }
            }
        }
        check(seen.size==64)
    }

    private val details=HabitatDetails()

    private fun actor(a:Atlas,key:String,x:Float=500f,y:Float=652f,side:Float=336f*a.growth,
                      mirror:Boolean=false,angle:Float=0f) {
        canvas.save()
        canvas.rotate(angle,x,y)
        if(mirror) canvas.scale(-1f,1f,x,y)
        a.draw(canvas,paint,key,x,y,side)
        canvas.restore()
    }
    private class Visit(val a:Atlas) {
        val motion=CompanionMotion()
        val web=TelaHomeWeb()
        val spot=SignatureSpot(365f,650f,202f)
        val visit=SignatureVisit(TARO,a.stage,spot)
        val size=290f*a.growth
        init {
            motion.finishExcursion(true,645f,650f)
            visit.start(motion,web)
        }
    }
    private fun visit(v:Visit):String {
        val motion=v.motion
        val visit=v.visit
        val a=v.a
        val x=motion.x+visit.offsetX
        val y=motion.y-visit.lift
        painter.draw(canvas,watering,v.spot,TARO,visit,false)
        val action=visit.pose.active
        val walking=motion.speed>1f && !motion.isTurning && visit.contact==0f
        val key=when {
            action -> "M"+requireNotNull(visit.pose.frame)
            walking -> "M"+(4+(motion.distanceTravelled/(105*a.growth)*8).toInt()%8)
            else -> "M0"
        }
        actor(a,key,x,y,v.size,motion.isFacingLeft,if(action)visit.pose.tilt else 0f)
        painter.draw(canvas,watering,v.spot,TARO,visit,true)
        return key+"-"+visit.phase.name
    }

    private val wheel: CarePropPainter = CarePropPainter()
    private fun drawWheel(a:Atlas, step:Int, chapter:InstinctChapter?, ritual:Boolean, desktop:Boolean):String {
        val scale = if (desktop) 300f else 328f
        val size = scale*a.growth
        val direction = if(desktop) -1 else 1
        val watch = (step-25).coerceIn(0,36)
        val isWatching = step in 25..61
        val approach = GroundGait.progress(step.toFloat(),25f)
        val reach = approach - GroundGait.progress((step-66).toFloat(),20f)
        val x = 500f + direction*size*(.35f*reach-.44f)
        val y = 652f
        val turn = step in 62..65
        val travel = if (step < 25) reach else 1f-reach
        val phase = (travel*size*.35f/(105*a.growth)*8).toInt()
        val key = when {
            isWatching -> "M"+(36+min(3,watch/9))
            turn -> "M"+(12+step-62)
            else -> "M"+(4+phase%8)
        }
        actor(a,key,x,y,size,desktop.xor(step>=66))
        val angle = TaroPinwheel.angle(watch*.04f,chapter,if(ritual) a.stage else null)
        if (!desktop) {
            // Fixed destination. Only the blades rotate, including while Taro looks up.
            val center = 500f + size*.63f
            val radius = size*.44f
            val dst = RectF(center-radius,y-2*radius,center+radius,y)
            blades.draw(canvas,potted,dst,true,angle)
        } else if (isWatching) {
            wheel.toyRotation = angle
            canvas.save()
            canvas.scale(-1f,1f,x,y)
            wheel.draw(canvas,CareSceneAction.PLAY,x+size*.59f,y-size*.56f,size*.31f,pet=TARO)
            canvas.restore()
        }
        if(!isWatching) return key
        return "$key@${(angle*100).roundToInt()}"
    }

    fun run():Int {
        var frame=0
        File(dir,"timeline.csv").printWriter().use { out ->
            out.println("frame,ms,scene,bebe,adulto")
            fun shot(scene:String, title:String, draw:(Int,Atlas,Float)->String) {
                header(title)
                val keys=ages.mapIndexed { i,a ->
                    val left=8f+i*598
                    canvas.save()
                    canvas.clipRect(left,65f,left+586,585f)
                    canvas.translate(left+293,65f)
                    canvas.scale(.84f,.84f)
                    canvas.translate(-500f,-110f)
                    check(paint.alpha==255)
                    if(scene=="discover" || scene=="shared" || scene=="ritual") canvas.drawColor(0xff263646.toInt())
                    else canvas.drawBitmap(bg,0f,0f,paint)
                    val key=draw(i,a,frame*.04f)
                    canvas.restore()
                    label(if(a.baby)"Bebé" else "Adulto",left+293,620f,23f)
                    key
                }
                out.println("$frame,${frame*40},$scene,${keys.joinToString(",")}")
                save(File(movie,"$frame.jpg"))
                frame++
            }

            val emotions=listOf(
                Triple(CompanionEmotion.SERENE,"Calma",null),
                Triple(CompanionEmotion.CURIOUS,"Curiosidad",SpecialKind.REDISCOVER),
                Triple(CompanionEmotion.CLOSE,"Cariño",SpecialKind.AFFECTION),
                Triple(CompanionEmotion.EXCITED,"Celebración",SpecialKind.ANNIVERSARY))
            for((cue,title,special) in emotions) {
                val expressions=ages.map { InstinctExpression(TARO,it.stage,EmotionalEffect(cue,.8f,special)) }
                while(expressions.any { it.progress<1f }) {
                    shot(cue.name,title) { i,a,_ ->
                        val e=expressions[i]
                        val key=if(e.progress>=1f)"M0" else "M"+e.frame
                        actor(a,key)
                        val clearance = if(cue == CompanionEmotion.CURIOUS) 76f else 17f
                        SpecialMomentPainter.drawInstinct(canvas,TARO,500f+clearance*a.growth,
                            652f-145f*a.growth,336f*a.growth,e,null)
                        e.advance(.04f)
                        key
                    }
                }
            }
            for (id in listOf("front_social","touch","hide","peek")) {
                val clip = ages.first().motion.getValue(id)
                repeat((clip.frames.size*clip.ms/40f).roundToInt()) { j ->
                    val key="M"+clip.frames[j*40/clip.ms]
                    shot(id,titles.getValue(id)) { _,a,_ ->
                        actor(a,key)
                        key
                    }
                }
            }
            val outings = listOf(
                Triple("free","Brisa libre",null),
                Triple("discover","Primer encuentro",InstinctChapter.DISCOVERY),
                Triple("practice","Práctica",InstinctChapter.PRACTICE),
                Triple("shared","Práctica compartida",InstinctChapter.SHARED_PRACTICE),
                Triple("confidence","Confianza",InstinctChapter.CONFIDENCE),
                Triple("ritual","Ritual del molinillo",null))
            for ((id,title,chapter) in outings) {
                val desktop = id in setOf("discover","shared","ritual")
                repeat(87) { step ->
                    val host = if(desktop) "Escritorio" else "Inicio"
                    shot(id,"$host · $title") { _,a,_ -> drawWheel(a,step,chapter,id=="ritual",desktop) }
                }
            }
            val cues=ages.map { a -> HabitatEncounter(TARO,a.stage).apply {
                elapse(16f)
                begin(500f,652f,310f*a.growth,false)
            }}
            while(cues.any { it.active }) {
                shot("garden","Abejas del invernadero") { i,a,t ->
                    val cue=cues[i]
                    val key=if(cue.active)"M"+cue.frame else "M0"
                    details.draw(canvas,TARO,a.stage,true,t,cue)
                    actor(a,key,side=310f*a.growth,angle=if(cue.active)cue.tilt else 0f)
                    details.draw(canvas,TARO,a.stage,true,t,cue,true)
                    cue.advance(.04f)
                    key
                }
            }
            val visits=ages.map { Visit(it) }
            var safety=0
            while(visits.any { it.visit.phase!=SignatureVisit.Phase.DONE }) {
                check(++safety<450)
                shot("watering","La regadera") { i,_,_ -> visit(visits[i]) }
                for(v in visits) if(v.visit.phase!=SignatureVisit.Phase.DONE)
                    v.visit.advance(.04f,v.motion,v.web,1f,v.size)
            }
            for((id,clip) in ages.first().care) {
                val count=clip.frames.size*clip.ms/40
                repeat(count) { step ->
                    shot("care-"+id,titles.getValue(id)) { _,a,_ ->
                        careReview.draw(canvas,paint,a,id,step.toFloat()/count)
                    }
                }
            }
        }
        return frame
    }
}
