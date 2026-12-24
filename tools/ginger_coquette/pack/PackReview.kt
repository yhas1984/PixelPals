package com.pixelpals.qa.gingercoquette4

import android.app.Instrumentation
import android.graphics.*
import android.media.ImageReader
import android.os.Bundle
import android.os.Debug
import android.os.SystemClock
import com.pixelpals.app.core.motion.GingerTurnMotion
import java.io.File
import java.io.PrintWriter
import kotlin.math.*

private val ages = listOf("bebe","adulta")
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
        val node=RenderNode("coquette")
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
                    if (mode=="film") gallery(surface,CoquettePack(assets,true))
                    else isolated(surface)
                }
                finish(-1,Bundle().apply { putString("result","PASS $mode $stage pid=${android.os.Process.myPid()}") })
                return
            }
            val pack=CoquettePack(assets)
            verify(pack)
            SurfaceQA(1280,768).use { surface ->
                benchmark(surface)
                gallery(surface,pack)
            }
            finish(-1,Bundle().apply { putString("result","PASS 95 sprites HWUI ${android.os.Build.MODEL}") })
        } catch(e: Throwable) {
            finish(0,Bundle().apply { putString("failure",android.util.Log.getStackTraceString(e)) })
        }
    }

    private fun verify(pack: CoquettePack) {
        File(dir,"pixels.csv").printWriter().use { out ->
            out.println("stage,key,bytes,alphaErrors,pixels,squaredError,p99,max,ground")
            for(age in ages) {
                val keys=if(age=="bebe") (0..18).map { "M$it" }+listOf("T22","T23") else (0..23).map { "M$it" }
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
                    check(alpha==0 && count>0) { "$age $key alpha=$alpha" }
                    if (s!=128) check(bottom==when { s==256 -> 238; key!="M12" -> 368; age=="bebe" -> 323; else -> 301 })
                    ref.recycle()
                    dst.recycle()
                }
            }
        }
        check(runCatching { pack.load("bebe","M21") }.isFailure)
    }

    private fun usage(out: PrintWriter, stage: String, kind: String, round: Int, ms: Double,
                      bitmaps: List<Bitmap>, surface: SurfaceQA) {
        val distinct=bitmaps.distinct()
        val capture = surface.render { c ->
            c.drawColor(Color.DKGRAY)
            for ((i,b) in distinct.withIndex()) {
                val x=(i%6)*210
                val y=(i/6)*180
                c.drawBitmap(b,null,Rect(x,y,x+178,y+178),filter)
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
        val files=listOf("movimiento","cuidados") + if (age=="bebe") listOf("giro") else emptyList()
        val bitmaps=files.map { load("$age-$it.png") }
        usage(out,age,"sheets",round,(System.nanoTime()-start)/1e6,bitmaps,surface)
    }
    private fun grouped(age: String, round: Int, out: PrintWriter, surface: SurfaceQA) {
        val reader=CoquettePack(assets)
        val start=System.nanoTime()
        val home=reader.motion(age)
        val ms=(System.nanoTime()-start)/1e6
        val desktop=reader.motion(age)
        check(home.zip(desktop).all { it.first===it.second })
        val core=home+desktop
        usage(out,age,"shared",round,ms,core.map { it.bitmap },surface)
        fun sample(name: String, next: ()->List<Sprite>) {
            val begin=System.nanoTime()
            val poses=next()
            usage(out,age,name,round,(System.nanoTime()-begin)/1e6,(core+poses).map { it.bitmap },surface)
        }
        sample("jump"){ reader.play(age) }
        sample("sleep"){ reader.sleep(age) }
        for(action in 0..5) sample("care$action"){ reader.care(age,action) }
        sample("closed"){ emptyList() }
    }
    private fun isolated(surface: SurfaceQA) {
        File(dir,"$mode-$stage.csv").printWriter().use { out ->
            out.println("stage,profile,round,decodeMs,uniqueBitmaps,bitmapBytes,pssKiB,graphicsKiB")
            val pack=CoquettePack(assets,mode=="hardware")
            fun measure(profile: String, round: Int, load: ()->List<Sprite>) {
                val start=System.nanoTime()
                val frames=load()
                usage(out,stage,profile,round,(System.nanoTime()-start)/1e6,frames.map { it.bitmap },surface)
            }
            for(round in 0..4) {
                if(mode=="sheets") baseline(stage,round,out,surface)
                else measure("shared",round) { pack.motion(stage)+pack.motion(stage) }
            }
            if (mode!="sheets") {
                measure("playOnly",0) { pack.play(stage) }
                measure("drag",0) { pack.motion(stage)+pack.drag(stage) }
                for(i in 1..20) for (a in ages) {
                    val start=System.nanoTime()
                    val frames=pack.motion(a)+pack.care(a,i%6)
                    usage(out,a,"switch",i,(System.nanoTime()-start)/1e6,frames.map { it.bitmap },surface)
                }
            }
        }
    }

    private fun benchmark(surface: SurfaceQA) {
        File(dir,"memory.csv").printWriter().use { out ->
            out.println("stage,profile,round,decodeMs,uniqueBitmaps,bitmapBytes,pssKiB,graphicsKiB")
            for (round in 0..4) for(age in ages) {
                if(round%2==0) baseline(age,round,out,surface)
                grouped(age,round,out,surface)
                if(round%2==1) baseline(age,round,out,surface)
            }
            val pack=CoquettePack(assets)
            for (i in 1..20) for (a in ages) {
                val group=pack.motion(a)+pack.care(a,i%6)
                usage(out,a,"switch",i,0.0,group.map { it.bitmap },surface)
            }
        }
    }

    private fun gallery(surface: SurfaceQA, pack: CoquettePack) {
        val text=Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface=Typeface.create("sans-serif-medium",0)
            textAlign=Paint.Align.CENTER
        }
        fun reference(age: String,key: String): Sprite {
            val side=cellSide(key)
            return Sprite(load("ref/$age-$key.png"),0,0,side)
        }
        File(dir,"sequence.csv").printWriter().use { log ->
            log.println("index,action,key,mirrored,durationMs")
            var n=0
            fun sample(title: String,id: String,flip: Boolean,ms: Int) {
                val pair=ages.map { age ->
                    val key=when {
                        age=="bebe" && id in listOf("M22","M23") -> "T"+id.drop(1)
                        age=="bebe" && id in listOf("M19","M20","M21") -> "M2"
                        else -> id
                    }
                    listOf(reference(age,key),pack.load(age,key))
                }
                val panel=surface.render { c ->
                    c.drawColor(Color.rgb(45,34,56))
                    fun label(v: String,x: Float,y: Float,px: Float) {
                        text.color=Color.rgb(255,230,212)
                        text.textSize=px
                        c.drawText(v,x,y,text)
                    }
                    label("GINGER    /    COQUETTE",198f,45f,22f)
                    label(title,640f,47f,31f)
                    label("OnePlus    ·    $id",1100f,45f,22f)
                    for (i in 0..3) {
                        val x=i*320f+160
                        label((if (i<2) "Bebé" else "Adulta") + if (i%2==0) "   ·   PNG" else "   ·   WebP",x,91f,21f)
                        val sprite=pair[i/2][i%2]
                        val width=if(id=="P0") 128f else 298f
                        for(row in 0..1) {
                            val top=110f+326*row
                            text.color=if(row==0) Color.rgb(57,48,71) else Color.rgb(255,232,218)
                            c.drawRoundRect(x-156,top,x+156,top+319,20f,20f,text)
                            sprite.draw(c,filter,x,top+294,width,flip)
                        }
                    }
                }
                check(panel.getPixel(1,1) == Color.rgb(45,34,56)) { "Empty panel $n" }
                for (col in 0..3) {
                    val colors = mutableSetOf<Int>()
                    for (x in 32..288 step 8) for (y in 180..398 step 8)
                        colors += panel.getPixel(col*320+x,y)
                    check(colors.size > 30) { "Empty sprite $n $col" }
                }
                panel.save("frame-${n.toString().padStart(3,'0')}.png")
                panel.recycle()
                pair.forEach { it.first().bitmap.recycle() }
                log.println("$n,$title,$id,$flip,$ms")
                n++
            }
            fun walk(left: Boolean) { repeat(4) { sample("Marcha","M${it+4}",!left,135) } }
            fun turn(left: Boolean) {
                repeat(5) {
                    val pose=GingerTurnMotion.poseAt((it+.5f)*.1f)
                    sample("Giro","M${pose.frame}",if(pose.frame==23) false else pose.mirrored xor !left,100)
                }
            }
            walk(true); turn(true); walk(false); turn(false)
            for(i in listOf(18,17,16,0,1,0)) sample("Aseo","M$i",false,360)
            for(i in 8..15) sample("Salto y apoyo","M$i",false,240)
            for(i in 19..21) sample("Descanso adulto","M$i",false,350)
            for(i in listOf(2,3)) sample("Reposo","M$i",false,350)
            for((j,action) in listOf("Comida","Juego","Caricias","Limpieza","Descanso","Medicina").withIndex()) {
                for (i in 0..3) sample(action,"C${j*4+i}",false,500)
            }
            sample("Retrato","P0",false,1200)
        }
    }
}
