package com.pixelpals.qa.lumiastral3

import android.app.Instrumentation
import android.content.res.AssetManager
import android.graphics.*
import android.os.Bundle
import com.pixelpals.app.core.domain.PetType.LUMI
import com.pixelpals.app.core.motion.*
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.LumiMagicPainter as Fx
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
            val ages=File(dir,"orbes.csv").printWriter().use { out ->
                out.println("etapa,pose,x0,y0,x1,y1,margen,u,v")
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
    val shadow=Paint(Paint.ANTI_ALIAS_FLAG).apply { color=0x39211d32 }
    val type=Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface=Typeface.create("sans-serif-medium",Typeface.NORMAL)
        textAlign=Paint.Align.CENTER
    }
    val bg=assets.load("lumi_cozy.webp")
    val tree=assets.load("lumi_signature.webp")
    val painter=SignaturePainter()
    val panels=File(dir,"panels").apply { mkdirs() }
    val movie=File(dir,"movie").apply { mkdirs() }
    val titles=mapOf("idle" to "En calma","walk" to "Marcha","turn" to "Giro",
        "hop_up" to "Impulso","hop_down" to "Aterrizaje","pounce" to "Salto de juego",
        "front_social" to "Saludo","sleep" to "Sueño","magic" to "Magia",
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
        label("LUMI    /    GUARDIÁN ASTRAL",194f,39f,22f)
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
                    out.println("$name,$key,${(clip.frameDurationSeconds*1000).roundToInt()}")
                    if (!seen.add(key)) continue
                    header(titles.getValue(name)+"   ·   "+key)
                    for (row in 0..1) {
                        val top=65f+284*row
                        paint.color=if (row==0) 0xff30304b.toInt() else 0xfff9edd8.toInt()
                        canvas.drawRoundRect(14f,top,1186f,top+278,20f,20f,paint)
                        label(if(row==0)"Original" else "Astral",126f,top+148,24f,
                            if(row==0)Color.WHITE else 0xff34324d.toInt())
                        for ((j,a) in ages.withIndex()) {
                            a.draw(canvas,paint,key,438f+j*480f,top+262,286f*a.growth,base=row==0)
                        }
                    }
                    save(File(panels,"$key.png"),true)
                }
            }
        }
        check(seen.size==64)
    }

    private fun actor(a:Atlas,key:String,x:Float,floor:Float,size:Float,t:Float,
                      flip:Boolean=false,magic:Float=0f,effect:String="",p:Float=0f,tilt:Float=0f) {
        val center=floor-size*(368/384f-.5f)
        val orb=a.orbs[key]
        val quiet=effect=="night"
        val intensity=Fx.intensity(if(magic>0f)1f else .75f,88,85,quiet)
        canvas.save()
        canvas.rotate(tilt,x,floor)
        if(flip)canvas.scale(-1f,1f,x,center)
        if(orb!=null)Fx.drawAura(canvas,x,center,size,t,intensity,false,orb.x,orb.y)
        a.draw(canvas,paint,key,x,floor,size)
        if(orb!=null) {
            val ox=x+(orb.x-.5f)*size
            val oy=center+(orb.y-.5f)*size
            Fx.drawMotes(canvas,x,center,size,t,intensity,false,orb.x,orb.y,magic)
            when(effect) {
                "heart" -> Fx.drawAffection(canvas,x+.29f*size,center-.21f*size,size,p)
                "spark","meal" -> Fx.drawMealGlow(canvas,ox,oy,size,p)
                "night" -> Fx.drawFarewell(canvas,ox,oy,size,p)
                "trail" -> Fx.drawTrail(canvas,x,center,size,false,t)
            }
        }
        canvas.restore()
    }

    private class Visit(val a:Atlas) {
        val motion=CompanionMotion()
        val web=TelaHomeWeb()
        val spot=SignatureSpot(342f,650f,202f)
        val visit=SignatureVisit(LUMI,a.stage,spot)
        val size=290f*a.growth
        init {
            motion.finishExcursion(true,625f,650f)
            visit.start(motion,web)
        }
    }
    private fun visit(v:Visit,t:Float):String {
        val motion=v.motion
        val visit=v.visit
        val a=v.a
        val size=v.size
        val x=motion.x+visit.offsetX
        val y=motion.y-visit.lift
        painter.draw(canvas,tree,v.spot,LUMI,visit,false)
        val action=visit.pose.active
        val walking=motion.speed>1f && !motion.isTurning
        val phase=visit.pose.posePhase
        val key=when {
            action -> "M"+(24+min(3,(phase*4).toInt()))
            motion.isTurning -> "M14"
            walking -> "M"+(4+(motion.distanceTravelled/(105*a.growth)*8).toInt()%8)
            else -> "M0"
        }
        val mirror=if(walking)motion.isFacingLeft else !motion.isFacingLeft
        actor(a,key,x,y,size,t,mirror,effect=if(action)"spark" else if(walking)"trail" else "",
            p=phase,tilt=if(action)visit.pose.tilt else 0f)
        painter.draw(canvas,tree,v.spot,LUMI,visit,true)
        return key+"-"+visit.phase.name
    }
    fun run():Int {
        val visits=ages.map { Visit(it) }
        val brains=ages.map { a ->
            LumiMotionController(SeededPetRandom(42),a.growth).apply {
                setSpec(LumiMotionSpec(a.motion))
                updateViewport(1000,760,290f)
                check(startInteraction()=="front_social")
            }
        }
        val drawn=mutableSetOf<String>()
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
                    check(paint.alpha==255) { "Transparent artwork at frame $frame" }
                    canvas.drawBitmap(bg,0f,0f,paint)
                    val key=draw(i,a,frame*.04f)
                    canvas.restore()
                    label(if(a.baby)"Bebé" else "Adulto",left+293,620f,23f)
                    drawn.add(key.substringBefore('-'))
                    key
                }
                out.println("$frame,${frame*40},$scene,${keys.joinToString(",")}")
                save(File(movie,"$frame.jpg"))
                frame++
            }
            // First tap greets, second casts. Use the actual controller clock and an explicit star catch.
            for (step in 0 until 158) {
                if(step==92)brains.forEach { check(it.startInteraction()=="magic") }
                val cast=step>=92
                shot(if(cast)"magic" else "social",if(cast)"Atrapar la estrella" else "Saludo y cariño") { i,a,t ->
                    val brain=brains[i]
                    val key="M"+brain.getPose().frameIndex
                    actor(a,key,500f,650f,308f*a.growth,t,magic=brain.magicProgress,
                        effect=if(!cast)"heart" else "",p=brain.socialProgress)
                    if(cast){
                        val time=min(step-92,42)*.04f
                        val x=500f+146f*sin(time*2f)
                        val y=650f-306f+36f*sin(time*3f)
                        if(step<134)Fx.drawPlayStar(canvas,x,y,time)
                        else Fx.drawAffection(canvas,x,y,430f,(step-134)/24f)
                    }
                    brain.update(.04f,false)
                    key
                }
            }
            for (id in listOf("hop_up","hop_down","pounce")) {
                val clip=ages.first().motion.getValue(id)
                val n=(clip.durationSeconds*25).roundToInt()
                repeat(n) { j ->
                    val u=j.toFloat()/n
                    val p=when(id) { "hop_up"->u/2; "hop_down"->.5f+u/2; else->u }
                    val flight=if(id=="pounce") ((p-.24f)/.51f).coerceIn(0f,1f) else ((p-.12f)/.51f).coerceIn(0f,1f)
                    val height=4*flight*(1-flight)*(if(id=="pounce")70f else 114f)
                    shot(id,titles.getValue(id)) { _,a,t ->
                        val key="M"+clip.frames[(u*clip.frames.size).toInt()]
                        val x=395f+210f*flight
                        canvas.drawOval(x-74,641f,x+74,657f,shadow)
                        actor(a,key,x,650f-height*a.growth,300f*a.growth,t)
                        key
                    }
                }
            }
            var safety=0
            while(visits.any { it.visit.phase!=SignatureVisit.Phase.DONE }) {
                check(++safety<450)
                shot("tree","Árbol luminoso") { i,_,t -> visit(visits[i],t) }
                for (v in visits) if(v.visit.phase!=SignatureVisit.Phase.DONE)
                    v.visit.advance(.04f,v.motion,v.web,1f,v.size)
            }
            for ((effect,title) in listOf("meal" to "Después de comer","night" to "Buenas noches")) {
                repeat(90) { j ->
                    val p=j/90f
                    shot(effect,title) { _,a,t ->
                        val key=if(effect=="meal")"M"+(24+BodyMotion.lumiGreetingFrame(j*.04f))
                            else "M"+(if(p<.28f) 0 else if(p<.6f) 1 else if(p<.8f) 2 else 3)
                        actor(a,key,500f,650f,300f*a.growth,t,effect=effect,p=p)
                        key
                    }
                }
            }
            for(i in 16..31)check("M$i" in drawn)
            for(i in 36..39)check("M$i" in drawn)
        }
        return frame
    }
}
