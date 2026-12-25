package com.pixelpals.qa.lumiastral4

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
        val node=RenderNode("astral")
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
                    if (mode=="film") gallery(surface,AstralPack(assets,true))
                    else isolated(surface)
                }
                finish(-1,Bundle().apply { putString("result","PASS $mode $stage pid=${android.os.Process.myPid()}") })
                return
            }
            val pack=AstralPack(assets)
            verify(pack)
            SurfaceQA(1280,768).use { surface ->

                gallery(surface,pack)
            }
            finish(-1,Bundle().apply { putString("result","PASS 130 sprites HWUI ${android.os.Build.MODEL}") })
        } catch(e: Throwable) {
            finish(0,Bundle().apply { putString("failure",android.util.Log.getStackTraceString(e)) })
        }
    }

    private fun verify(pack: AstralPack) {
        File(dir,"pixels.csv").printWriter().use { out ->
            out.println("stage,key,bytes,alphaErrors,pixels,squaredError,p99,max,ground")
            for(age in ages) {
                val keys=(0..39).filterNot { it==15 || it==35 }.map { "M$it" }+listOf("S0","S1")
                check(pack.load(age,"M15")===pack.load(age,"M12"))
                check(pack.load(age,"M35")===pack.load(age,"M34"))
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
                    if(key!="M14" && key!="P0") {
                        val point=requireNotNull(pack.point(age,key,"orb"))
                        val cx=(point.x*s).toInt()
                        val cy=(point.y*s).toInt()
                        val radius=s/24
                        var cyan=0
                        for(y in cy-radius..cy+radius) for(x in cx-radius..cx+radius) {
                            val color=dst.getPixel(x,y)
                            if(Color.green(color)>Color.red(color)+40 && Color.blue(color)>120) cyan++
                        }
                        check(cyan>radius*radius/2) { "$age $key missing orb" }
                    } else check(pack.point(age,key,"orb")==null)
                    if(key.startsWith("C")) for(anchor in listOf("mouth","head")){
                        val point=requireNotNull(pack.point(age,key,anchor))
                        check(Color.alpha(dst.getPixel((point.x*s).toInt(),(point.y*s).toInt()))>200) { "$age $key $anchor" }
                    }
                    check(alpha==0 && count>0) { "$age $key alpha=$alpha" }
                    if (s!=128) check(bottom==when(s) { 256 -> 238; 288 -> 276; else -> 230 })
                    ref.recycle()
                    dst.recycle()
                }
            }
        }
        check(runCatching { pack.load("bebe","M40") }.isFailure)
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
            val pack=AstralPack(assets,mode=="hardware")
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
                measure("magic",0) { active+pack.magic(stage) }
                measure("social",0) { active+pack.social(stage) }
                measure("play",0) { active+pack.play(stage) }
                measure("jump",0) { active+pack.jump(stage) }
                measure("sleep",0) { pack.sleep(stage) }
                for (i in 0..5) measure("care$i",0) { active+pack.care(stage,i) }
                measure("closed",0) { active }
                measure("portrait",0) { listOf(pack.load(stage,"P0")) }
                measure("all",0) { active+pack.magic(stage)+pack.social(stage)+pack.play(stage)+pack.jump(stage)+pack.sleep(stage) }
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

    private fun gallery(surface: SurfaceQA, pack: AstralPack) {
        val text=Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface=Typeface.create("sans-serif-medium",0)
            textAlign=Paint.Align.CENTER
        }
        fun reference(age: String,key: String): Sprite {
            val side=cellSide(key)
            return Sprite(load("native/$age-$key.png"),0,0,side)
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
                    label("LUMI    /    GUARDIÁN ASTRAL",198f,45f,22f)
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
                            sprite.draw(c,filter,x,top+294,width,flip)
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
            for(i in 0..3) sample("En calma","M$i",false,listOf(900,790,180,850)[i])
            for(left in listOf(false,true)) {
                for(i in 4..11)sample("Marcha","M$i",left,130)
                for((id,flip) in listOf(12 to true,13 to true,14 to false,13 to false,15 to false))
                    sample("Giro","M$id",flip xor left,130)
            }
            for(i in 24..27)sample("Saludo","M$i",false,440)
            for(i in 36..39)sample("Magia","M$i",false,620)
            for(i in 16..23)sample("Salto","M$i",false,260)
            for(i in 28..31)sample("Juego","M$i",false,260)
            for(id in listOf("M32","S0","M33","S1","M34","M35"))sample("Sueño",id,false,420)
            for((j,action) in listOf("Comida","Juego","Caricias","Limpieza","Descanso","Medicina").withIndex()) {
                for (i in 0..3) sample(action,"C${j*4+i}",false,500)
            }
            sample("Retrato","P0",false,1200)
        }
    }
}
