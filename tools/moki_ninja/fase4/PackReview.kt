package com.pixelpals.qa.mokininja4

import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.motion.MokiHunt
import com.pixelpals.app.core.visuals.MokiInsect
import android.app.Instrumentation
import android.graphics.*
import android.media.ImageReader
import android.os.Bundle
import android.os.Debug
import android.os.SystemClock
import java.io.File
import java.io.PrintWriter
import kotlin.math.*

private val ages = listOf("bebe","adulto")
private val filter = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)

// Capture Android's hardware drawing path without requesting an overlay or opening a window.
private class SurfaceQA(val width: Int, val height: Int): AutoCloseable {
    private val reader=ImageReader.newInstance(width,height,PixelFormat.RGBA_8888,3)
    private fun renderer()=HardwareRenderer().apply {
        setSurface(reader.surface)
        isOpaque=true
    }
    private var renderer=renderer()
    fun render(draw: (Canvas)->Unit): Bitmap {
        val node=RenderNode("ninja")
        node.setPosition(0,0,width,height)
        val canvas=node.beginRecording()
        check(canvas.isHardwareAccelerated)
        try { draw(canvas) } finally { node.endRecording() }
        repeat(3) { attempt ->
            if (attempt!=0) {
                renderer.destroy()
                renderer=renderer()
            }
            renderer.start()
            renderer.setContentRoot(node)
            val result=renderer.createRenderRequest().setVsyncTime(System.nanoTime()).setWaitForPresent(true).syncAndDraw()
            val deadline=SystemClock.elapsedRealtime()+250
            do {
                reader.acquireNextImage()?.use {
                    val p=it.planes.first()
                    check(p.pixelStride==4 && p.rowStride==4*width)
                    return Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888).apply { copyPixelsFromBuffer(p.buffer) }
                }
                SystemClock.sleep(4)
            } while (SystemClock.elapsedRealtime()<deadline)
            check(attempt<2) { "HWUI result=$result enabled=${HardwareRenderer.isDrawingEnabled()}" }
        }
        error("No image")
    }
    override fun close() {
        renderer.destroy()
        reader.close()
    }
}

class PackReview: Instrumentation() {
    private val assets get()=targetContext.assets
    private val dir get()=targetContext.filesDir
    private fun load(file: String) = assets.open(file).use { requireNotNull(BitmapFactory.decodeStream(it)) }
    private fun Bitmap.save(file: String) = File(dir,file).outputStream().buffered().use {
        check(compress(Bitmap.CompressFormat.PNG,100,it))
    }
    private var mode="review"
    private var stage="bebe"
    override fun onCreate(arguments: Bundle?) {
        super.onCreate(arguments)
        mode=arguments?.getString("mode") ?: mode
        stage=arguments?.getString("stage") ?: stage
        start()
    }
    override fun onStart() {
        try {
            if(mode!="review") {
                require(stage in ages && mode in listOf("sheets","software","hardware","film"))
                SurfaceQA(1280,768).use { surface ->
                    if (mode=="film") {
                        val pack=NinjaPack(assets,true)
                        gallery(surface,pack)
                        contacts(surface,pack)
                    }
                    else isolated(surface)
                }
                finish(-1,Bundle().apply { putString("result","PASS $mode $stage pid=${android.os.Process.myPid()}") })
                return
            }
            val pack=NinjaPack(assets)
            verify(pack)
            SurfaceQA(1280,768).use { surface ->

                gallery(surface,pack)
            }
            finish(-1,Bundle().apply { putString("result","PASS 96 sprites HWUI ${android.os.Build.MODEL}") })
        } catch(e: Throwable) {
            finish(0,Bundle().apply { putString("failure",android.util.Log.getStackTraceString(e)) })
        }
    }

    private fun verify(pack: NinjaPack) {
        File(dir,"pixels.csv").printWriter().use { out ->
            out.println("stage,key,bytes,alphaErrors,pixels,squaredError,p99,max,ground")
            for(age in ages) {
                val keys=(0..19).map { "M$it" }+listOf("G1","G2","G3")
                for(key in keys+(0..23).map { "C$it" }+"P0") {
                    val ref=load("ref/$age-$key.png")
                    val sprite=pack.load(age,key)
                    val s=sprite.side
                    val dst=Bitmap.createBitmap(s,s,Bitmap.Config.ARGB_8888)
                    val b=sprite.bitmap
                    Canvas(dst).drawBitmap(b,null,Rect(sprite.x,sprite.y,sprite.x+b.width,sprite.y+b.height),null)
                    val first=IntArray(s*s)
                    val second=IntArray(s*s)
                    ref.getPixels(first,0,s,0,0,s,s)
                    dst.getPixels(second,0,s,0,0,s,s)
                    var alpha=0
                    var count=0
                    var error=0L
                    var bottom=0
                    val hist=IntArray(256)
                    for (i in first.indices) {
                        val a=first[i] ushr 24
                        if (a!=second[i] ushr 24) alpha++
                        if (a==0) continue
                        if (a>38) bottom=i/s+1
                        if (s!=128) check(i%s in 4 until s-4 && i/s in 4 until s-4)
                        count++
                        var diff=0
                        for (shift in 0..16 step 8) {
                            val d=abs(((first[i] ushr shift) and 255)-((second[i] ushr shift) and 255))*a/255
                            error+=d*d
                            diff=max(diff,d)
                        }
                        hist[diff]++
                    }
                    var sum=0
                    val p99=hist.indices.first { sum+=hist[it]; sum>=count*.99 }
                    out.println("$age,$key,${b.allocationByteCount},$alpha,$count,$error,$p99,${hist.indexOfLast { it>0 }},$bottom")
                    for(anchor in listOf("mouth","head","body","tip")){
                        val point=pack.point(age,key,anchor) ?: continue
                        val color=dst.getPixel((point.x*s).toInt(),(point.y*s).toInt())
                        check(Color.alpha(color)>200) { "$age $key $anchor $color" }
                        if(anchor=="tip") check(Color.red(color)>1.3f*Color.green(color))
                    }
                    check(alpha==0 && count>0) { "$age $key alpha=$alpha" }
                    check(bottom==sprite.ground) { "$age $key bottom=$bottom" }
                    ref.recycle()
                    dst.recycle()
                }
            }
        }
        check(runCatching { pack.load("bebe","M20") }.isFailure)
    }

    private fun usage(out: PrintWriter, stage: String, kind: String, round: Int, ms: Double,
                      bitmaps: List<Bitmap>, surface: SurfaceQA) {
        val distinct=bitmaps.distinct()
        val capture = surface.render { c ->
            c.drawColor(Color.DKGRAY)
            for ((i,b) in distinct.withIndex()) {
                val x=(i%8)*155
                val y=(i/8)*140
                c.drawBitmap(b,null,Rect(x,y,x+134,y+134),filter)
            }
        }
        check(capture.getPixel(1270,760) == Color.DKGRAY) { "Empty benchmark frame" }
        capture.recycle()
        Runtime.getRuntime().gc()
        SystemClock.sleep(80)
        val info=Debug.MemoryInfo()
        Debug.getMemoryInfo(info)
        out.println("$stage,$kind,$round,$ms,${distinct.size},${distinct.sumOf { it.allocationByteCount }},${info.totalPss},${info.getMemoryStat("summary.graphics")}")
    }

    private fun baseline(age: String, round: Int, out: PrintWriter, surface: SurfaceQA) {
        val start=System.nanoTime()
        val files=listOf("movimiento","cuidados")
        val bitmaps=files.map { load("$it-$age.png") }
        usage(out,age,"sheets",round,(System.nanoTime()-start)/1e6,bitmaps,surface)
    }
    private fun isolated(surface: SurfaceQA) {
        File(dir,"$mode-$stage.csv").printWriter().use { out ->
            out.println("stage,profile,round,decodeMs,uniqueBitmaps,bitmapBytes,pssKiB,graphicsKiB")
            val pack=NinjaPack(assets,mode=="hardware")
            fun measure(profile: String, round: Int, load: ()->List<Sprite>) {
                val start=System.nanoTime()
                val frames=load()
                usage(out,stage,profile,round,(System.nanoTime()-start)/1e6,frames.map { it.bitmap },surface)
            }
            for(round in 0..4) {
                if(mode=="sheets") baseline(stage,round,out,surface)
                else measure("shared",round) {
                    val home=pack.motion(stage)
                    val desktop=pack.motion(stage)
                    check(home.zip(desktop).all { it.first===it.second })
                    home+desktop
                }
            }
            if (mode!="sheets") {
                val active=pack.motion(stage)
                measure("turn",0) { active+pack.turn().map { pack.load(stage,it.first) } }
                measure("corner",0) { active+pack.group(stage,"corner_turn") }
                measure("camo",0) { active+pack.group(stage,"camouflage") }
                measure("hunt",0) { active+pack.group(stage,"tongue_strike") }
                measure("drag",0) { active+pack.group(stage,"drag_resist","fling_land") }
                measure("sleep",0) { pack.care(stage,4) }
                for (i in 0..5) measure("care$i",0) { active+pack.care(stage,i) }
                measure("closed",0) { active }
                measure("portrait",0) { listOf(pack.load(stage,"P0")) }
                measure("all",0) { pack.all(stage) }
            }
            if (mode!="sheets") {
                for(i in 1..12) for (a in ages) {
                    val start=System.nanoTime()
                    val frames=pack.motion(a)+pack.care(a,i%6)
                    usage(out,a,"switch",i,(System.nanoTime()-start)/1e6,frames.map { it.bitmap },surface)
                }
            }
        }
    }

    // Reserve room for the whole insect (body, wings and approach), even at a wall.
    private fun contacts(surface: SurfaceQA, pack: NinjaPack) {
        for (frame in listOf(8,9,10,11,13,14,15,16)) {
            val bg=Color.rgb(39,42,65)
            val shot=surface.render { c ->
                c.drawColor(bg)
                val guide=Paint().apply { color=Color.rgb(114,168,159); strokeWidth=2f }
                for ((i,age) in ages.withIndex()) for (flip in listOf(false,true)) {
                    val stage=if(i==0) PetStage.BABY else PetStage.ADULT
                    val floor=if(flip) 734f else 352f
                    val wall=620f+i*640
                    val size=350f*(if(i==0) .72f else 1f)
                    c.save()
                    if(flip)c.scale(-1f,1f,wall-300,floor)
                    c.drawLine(wall-600,floor+2,wall,floor+2,guide)
                    c.drawLine(wall+2,floor-336,wall+2,floor+2,guide)
                    val sprite=pack.load(age,"M$frame")
                    if(frame<=11) {
                        require(sprite.wall in .6f..1f)
                        sprite.draw(c,filter,wall-(sprite.wall-.5f)*size,floor,size,false)
                    } else {
                        val hunt=MokiHunt(stage)
                        while(hunt.frame!=frame) check(hunt.advance(.02f))
                        val insect=MokiInsect(stage)
                        val tip=requireNotNull(pack.point(age,"M14","tip"))
                        check(tip.x==insect.tipU && tip.y==insect.tipV)
                        val cx=wall-(tip.x-.5f+.07f)*size
                        sprite.draw(c,filter,cx,floor,size,false)
                        val strike=pack.load(age,"M14")
                        val clearance=pack.load(age,"M13").approach
                        check(clearance in .75f..tip.x)
                        insect.draw(c,hunt,cx+(tip.x-.5f)*size,floor+(tip.y-strike.pivotY)*size,
                            size,cx+(clearance-.5f)*size)
                        check(hunt.insectVisible==(frame==13))
                    }
                    c.restore()
                }
            }
            // Outside the two guides each background strip must remain untouched.
            for(x in listOf(12,628,652,1268)) for(y in 0 until 768)check(shot.getPixel(x,y)==bg)
            shot.save("contact-$frame.png")
            shot.recycle()
        }
    }

    private fun gallery(surface: SurfaceQA, pack: NinjaPack) {
        val text=Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface=Typeface.create("sans-serif-medium",0)
            textAlign=Paint.Align.CENTER
        }
        fun reference(age: String,key: String): Sprite {
            val side=cellSide(key)
            return Sprite(load("native/$age-$key.png"),0,0,side,pack.load(age,key).pivotY)
        }
        File(dir,if(mode=="film")"hardware.csv" else "sequence.csv").printWriter().use { log ->
            log.println("index,action,key,mirrored,durationMs,babyError,adultError,sha256")
            var n=0
            fun sample(title: String,id: String,flip: Boolean,ms: Int) {
                val pair=ages.map { age ->
                    listOf(reference(age,id),pack.load(age,id))
                }
                val panel=surface.render { c ->
                    c.drawColor(Color.rgb(26,28,53))
                    fun label(v: String,x: Float,y: Float,px: Float) {
                        text.color=Color.rgb(255,230,212)
                        text.textSize=px
                        c.drawText(v,x,y,text)
                    }
                    label("MOKI    /    NINJA DE BAMBÚ",198f,45f,22f)
                    label(title,640f,47f,31f)
                    label("OnePlus    ·    $id",1100f,45f,22f)
                    for (i in 0..3) {
                        val x=i*320f+160
                        label((if (i<2) "Bebé" else "Adulto") + if (i%2==0) "   ·   PNG" else "   ·   WebP",x,91f,21f)
                        val sprite=pair[i/2][i%2]
                        val width=if(id=="P0") 128f else 298f
                        for(row in 0..1) {
                            val top=110f+326*row
                            text.color=if(row==0) Color.rgb(50,49,82) else Color.rgb(250,238,216)
                            c.drawRoundRect(x-156,top,x+156,top+319,20f,20f,text)
                            sprite.draw(c,filter,x,top+(if(id=="P0")224 else 294),width,flip)
                        }
                    }
                }
                check(panel.getPixel(1,1) == Color.rgb(26,28,53)) { "Empty panel $n" }
                for (col in 0..3) {
                    val colors = mutableSetOf<Int>()
                    for (x in 32..288 step 8) for (y in 180..398 step 8)
                        colors += panel.getPixel(col*320+x,y)
                    check(colors.size > 30) { "Empty sprite $n $col" }
                }
                // Compare native PNG to the final display-sized WebP, including resampling.
                val rgba=IntArray(panel.width*panel.height)
                panel.getPixels(rgba,0,panel.width,0,0,panel.width,panel.height)
                fun difference(start:Int):Long {
                    var error=0L
                    for(top in listOf(110,436)) for(y in top+2 until top+318) {
                        for(x in start+10 until start+310) {
                            val offset=y*surface.width+x
                            for(shift in 0..16 step 8) {
                                val d=((rgba[offset] ushr shift) and 255)-((rgba[offset+320] ushr shift) and 255)
                                error+=d*d
                            }
                        }
                    }
                    return error
                }
                val bytes=java.nio.ByteBuffer.allocate(rgba.size*4)
                bytes.asIntBuffer().put(rgba)
                val hash=java.security.MessageDigest.getInstance("SHA-256").digest(bytes.array())
                    .joinToString("") { (it.toInt() and 255).toString(16).padStart(2,'0') }
                if(mode!="film") panel.save("frame-${n.toString().padStart(3,'0')}.png")
                pair.forEach { it.first().bitmap.recycle() }
                log.println("$n,$title,$id,$flip,$ms,${difference(0)},${difference(640)},$hash")
                panel.recycle()
                n++
            }
            for(id in pack.clip("perch_loop")) sample("Observación",id,false,260)
            for(left in listOf(false,true)) {
                for(id in pack.clip("crawl_loop"))sample("Marcha",id,left,150)
                for((id,flip) in pack.turn()) sample("Giro",id,flip xor left,80)
            }
            for(id in pack.clip("corner_turn"))sample("Esquina",id,false,210)
            for(id in pack.clip("camouflage"))sample("Camuflaje",id,false,420)
            for(left in listOf(false,true)) for(id in pack.clip("tongue_strike"))sample("Captura lenta",id,left,440)
            for(i in 17..19)sample("Aterrizaje","M$i",false,320)
            for((j,action) in listOf("Comida","Juego","Caricias","Limpieza","Descanso","Medicina").withIndex()) {
                for (i in 0..3) sample(action,"C${j*4+i}",false,500)
            }
            sample("Retrato","P0",false,1200)
        }
    }
}
