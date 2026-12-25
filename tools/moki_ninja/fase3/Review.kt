package com.pixelpals.qa.mokininja3

import android.app.Instrumentation
import android.content.res.AssetManager
import android.graphics.*
import android.os.Bundle
import com.pixelpals.app.core.domain.PetType.MOKI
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
                putString("result","PASS model=${android.os.Build.MODEL} atlas=88 panels=44 frames=$n")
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
    val bg=assets.load("moki_cozy.webp")
    val terrarium=assets.load("moki_signature.webp")
    val painter=SignaturePainter()
    val panels=File(dir,"panels").apply { mkdirs() }
    val movie=File(dir,"movie").apply { mkdirs() }
    val titles=mapOf("perch_loop" to "Observación","crawl_loop" to "Marcha","corner_turn" to "Esquina",
        "camouflage" to "Camuflaje","tongue_strike" to "Lengua","drag_resist" to "Arrastre",
        "fling_land" to "Aterrizaje","extra" to "Juego adicional",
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
        label("MOKI    /    NINJA DE BAMBÚ",194f,39f,22f)
        label(title,614f,40f,25f,Color.WHITE)
        label("Bebé    ·    Adulto",1030f,39f,21f,0xff8be1ee.toInt())
    }
    fun gallery() {
        val seen=mutableSetOf<String>()
        val first=ages.first()
        File(dir,"clips.csv").printWriter().use { out ->
            out.println("clip,key,ms")
            for ((prefix,group) in listOf("M" to first.motion,"C" to first.care)) {
                val extras = if(prefix=="C") mapOf("extra" to Clip(listOf(5,6,7),0)) else emptyMap()
                for ((name,clip) in group+extras) for (index in clip.frames) {
                    val key=prefix+index
                    out.println("$name,$key,${clip.ms}")
                    if (!seen.add(key)) continue
                    header(titles.getValue(name)+"   ·   "+key)
                    for (row in 0..1) {
                        val top=65f+284*row
                        paint.color=if (row==0) 0xff30304b.toInt() else 0xfff9edd8.toInt()
                        canvas.drawRoundRect(14f,top,1186f,top+278,20f,20f,paint)
                        label(if(row==0)"Original" else "Ninja",126f,top+148,24f,
                            if(row==0)Color.WHITE else 0xff34324d.toInt())
                        for ((j,a) in ages.withIndex()) {
                            a.draw(canvas,paint,key,438f+j*480f,top+262,262f*a.growth,base=row==0)
                        }
                    }
                    save(File(panels,"$key.png"),true)
                }
            }
        }
        check(seen.size==44)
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
        val visit=SignatureVisit(MOKI,a.stage,spot)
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
        painter.draw(canvas,terrarium,v.spot,MOKI,visit,false)
        val action=visit.pose.active
        val walking=motion.speed>1f && !motion.isTurning && visit.contact==0f
        val key=when {
            action -> "M"+requireNotNull(visit.pose.frame)
            walking -> "M"+(4+(motion.distanceTravelled/(105*a.growth)*4).toInt()%4)
            visit.contact in .09f.. .87f -> "M17"
            else -> "M0"
        }
        actor(a,key,x,y,v.size,if(key=="M17")visit.phase==SignatureVisit.Phase.BOARD else walking && motion.isFacingLeft,
            if(action)visit.pose.tilt else 0f)
        painter.draw(canvas,terrarium,v.spot,MOKI,visit,true)
        return key+"-"+visit.phase.name
    }

    private fun hunt(a:Atlas,h:MokiHunt,flip:Boolean):String {
        val size=350f*a.growth
        val x=500f
        val y=652f
        val key="M"+h.frame
        canvas.save()
        if(flip)canvas.scale(-1f,1f,x,y)
        actor(a,key,x,y,size)
        val tipX=x+(a.bug.tipU-.5f)*size
        val tipY=y+(a.bug.tipV-a.boxes.getValue("M14").bottom/384f)*size
        val clearance=x+(a.boxes.getValue("M13").right/384f-.5f+.045f)*size
        a.bug.draw(canvas,h,tipX,tipY,size,clearance)
        canvas.restore()
        return key+if(h.insectVisible)"-visible" else "-absent"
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
                    canvas.drawBitmap(bg,0f,0f,paint)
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
                val expressions=ages.map { InstinctExpression(MOKI,it.stage,EmotionalEffect(cue,.8f,special)) }
                while(expressions.any { it.progress<1f }) {
                    shot(cue.name,title) { i,a,_ ->
                        val e=expressions[i]
                        val key=if(e.progress>=1f)"M0" else "M"+e.frame
                        actor(a,key)
                        SpecialMomentPainter.drawInstinct(canvas,MOKI,500f,652f-125f*a.growth,336f*a.growth,e,null)
                        e.advance(.04f)
                        key
                    }
                }
            }
            val camo=ages.first().motion.getValue("camouflage")
            for(id in camo.frames)repeat((camo.ms/40f).roundToInt()) {
                shot("camouflage","Camuflaje") { _,a,_ ->
                    actor(a,"M$id")
                    "M$id"
                }
            }
            for((id,title,chapter) in listOf(
                Triple("discover","Primer encuentro",InstinctChapter.DISCOVERY),
                Triple("escape","La presa escapa",InstinctChapter.PRACTICE),
                Triple("catch","Captura",InstinctChapter.CONFIDENCE),
                Triple("lookout","Ritual de vigilancia",InstinctChapter.SHARED_PRACTICE))) {
                val hunts=ages.map { MokiHunt(it.stage,chapter,id=="lookout") }
                val active=booleanArrayOf(true,true)
                while(active.any { it }) {
                    shot(id,title) { i,a,_ ->
                        if(active[i]) {
                            val key=hunt(a,hunts[i],id=="lookout")
                            active[i]=hunts[i].advance(.04f)
                            key
                        } else {
                            actor(a,"M0",mirror=id=="lookout")
                            "M0"
                        }
                    }
                }
            }
            repeat(58) { j ->
                shot("drag","Arrastre y aterrizaje") { _,a,_ ->
                    val key=when(j) { in 0..15 -> "M17"; in 16..29 -> "M18"; in 30..43 -> "M19"; else -> "M0" }
                    val u=(j/30f).coerceAtMost(1f)
                    actor(a,key,360f+220*u,652f-132*sin(u*3.14159f),300f*a.growth)
                    key
                }
            }
            repeat(50) { j ->
                val key="C"+listOf(4,5,6,7,11)[j/10]
                shot("play","Juego y celebración") { _,a,_ ->
                    actor(a,key,side=282f*a.growth)
                    key
                }
            }
            val cues=ages.map { a -> HabitatEncounter(MOKI,a.stage).apply {
                elapse(16f)
                begin(500f,652f,310f*a.growth,false)
            }}
            while(cues.any { it.active }) {
                shot("garden","Mariposas del invernadero") { i,a,t ->
                    val cue=cues[i]
                    val key=if(cue.active)"M"+cue.frame else "M0"
                    details.draw(canvas,MOKI,a.stage,true,t,cue)
                    actor(a,key,side=310f*a.growth,angle=if(cue.active)cue.tilt else 0f)
                    details.draw(canvas,MOKI,a.stage,true,t,cue,true)
                    cue.advance(.04f)
                    key
                }
            }
            val visits=ages.map { Visit(it) }
            var safety=0
            while(visits.any { it.visit.phase!=SignatureVisit.Phase.DONE }) {
                check(++safety<450)
                shot("terrarium","Visita al terrario") { i,_,_ -> visit(visits[i]) }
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
