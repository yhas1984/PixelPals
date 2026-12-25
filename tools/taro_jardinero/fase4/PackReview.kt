package com.pixelpals.qa.tarojardinero4

import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.motion.*
import com.pixelpals.app.core.visuals.SpecialMomentPainter
import com.pixelpals.app.core.domain.PetType.TARO
import com.pixelpals.app.feature.home.*
import com.pixelpals.app.core.care.scene.*
import com.pixelpals.app.feature.care.CarePropPainter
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
        val node=RenderNode("gardener")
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
                        val pack=GardenerPack(assets,true)
                        gallery(surface,pack)
                        contacts(surface,pack)
                    }
                    else isolated(surface)
                }
                finish(-1,Bundle().apply { putString("result","PASS $mode $stage pid=${android.os.Process.myPid()}") })
                return
            }
            val pack=GardenerPack(assets)
            verify(pack)
            SurfaceQA(1280,768).use { surface ->

                gallery(surface,pack)
            }
            finish(-1,Bundle().apply { putString("result","PASS 126 sprites HWUI ${android.os.Build.MODEL}") })
        } catch(e: Throwable) {
            finish(0,Bundle().apply { putString("failure",android.util.Log.getStackTraceString(e)) })
        }
    }

    private fun verify(pack: GardenerPack) {
        File(dir,"pixels.csv").printWriter().use { out ->
            out.println("stage,key,bytes,alphaErrors,pixels,squaredError,p99,max,ground")
            for(age in ages) {
                val keys=(0..39).filter { it !in listOf(14,15,30,31) }.map { "M$it" }+listOf("G2","G4")
                for((id,source) in mapOf("M14" to "M13","M15" to "M12","G1" to "M12","G3" to "M13","M30" to "M2","M31" to "M3")) {
                    val original=pack.load(age,source)
                    check(pack.load(age,id).bitmap===original.bitmap)
                }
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
                    for(anchor in listOf("mouth","shell","paw")){
                        val point=pack.point(age,key,anchor) ?: continue
                        val color=dst.getPixel((point.x*s).toInt(),(point.y*s).toInt())
                        check(Color.alpha(color)>200) { "$age $key $anchor $color" }
                    }
                    check(alpha==0 && count>0) { "$age $key alpha=$alpha" }
                    check(bottom==sprite.ground) { "$age $key bottom=$bottom" }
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
                val y=(i/8)*94
                c.drawBitmap(b,null,Rect(x,y,x+90,y+90),filter)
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
            val pack=GardenerPack(assets,mode=="hardware")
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
                measure("desktopTurn",0) { active+pack.group(stage,"turn") }
                measure("social",0) { active+pack.group(stage,"front_social") }
                measure("touch",0) { active+pack.group(stage,"touch") }
                measure("wheel",0) { active+pack.group(stage,"curiosity") }
                measure("shell",0) { active+pack.group(stage,"hide","peek") }
                measure("sleep",0) { pack.group(stage,"sleep") }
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

    private val props=CarePropPainter()
    private fun care(c:Canvas,pack:GardenerPack,age:String,key:String,x:Float,y:Float,side:Float) {
        val n=key.drop(1).toInt()
        val action=CareSceneAction.values()[n/4]
        val p=when(n) { 0 -> .22f; 4 -> .04f; 21 -> .32f; else -> .55f }
        val beat=CarePlayChoreography.sample(p,CarePlayVariation.DIRECT)
        val sprite=pack.load(age,key)
        // The moss extends to +1.24 radii on the right and +.30 below its origin.
        if(action==CareSceneAction.REST) props.draw(c,action,x-side*.0528f,y-side*.072f,side*.88f,pet=TARO)
        sprite.draw(c,filter,x,y,side,false)
        if(action==CareSceneAction.REST)return
        val anchor=when(action) {
            CareSceneAction.PLAY -> "paw"
            CareSceneAction.PET,CareSceneAction.CLEAN -> "shell"
            else -> "mouth"
        }
        val point=requireNotNull(pack.point(age,key,anchor))
        val at=CarePoint(x+(point.x-.5f)*side,y+(point.y-sprite.pivotY)*side)
        val size=side*when(action) {
            CareSceneAction.PLAY -> .28f
            CareSceneAction.FEED -> .22f
            CareSceneAction.MEDICINE -> .20f
            else -> .30f
        }
        val wave=sin(p*6f*Math.PI.toFloat())
        var amount=1f
        val tool=when(action) {
            CareSceneAction.FEED -> {
                val distance = (1f - p/.27f).coerceIn(0f,1f)
                amount = ((.32f-p)/.17f).coerceIn(0f,1f)
                CarePoint(at.x + side*.32f*distance,at.y + side*(.02f+.10f*distance))
            }
            CareSceneAction.PLAY -> {
                props.toyRotation = 720f*p
                CarePoint(at.x+side*(.125f+.023f*beat.travel),min(at.y+side*(.055f-.06f*beat.lift),y-size*.5f))
            }
            CareSceneAction.PET -> CarePoint(at.x+side*(.035f*wave-.065f),at.y-side*.05f)
            CareSceneAction.CLEAN -> CarePoint(at.x+side*(.043f*wave-.042f),at.y)
            CareSceneAction.MEDICINE -> {
                val distance = (1f - p/.25f).coerceIn(0f,1f) + ((p-.46f)/.22f).coerceIn(0f,1f)
                amount = ((.51f-p)/.16f).coerceIn(0f,1f)
                val target = CarePoint(at.x+side*.31f*distance,at.y+side*.08f*distance)
                CareSpoonGeometry.originAt(target,size)
            }
            CareSceneAction.REST -> error("Moss drawn behind Taro")
        }
        props.draw(c,action,tool.x,tool.y,size,amount,TARO)
    }

    private fun contacts(surface: SurfaceQA, pack: GardenerPack) {
        val art=PinwheelArtwork()
        val toy=load("taro_toy.webp")
        for (key in listOf("M36","M37","M38","M39","C0","C4","C6","C9","C14","C19","C21","badge")) {
            val bg=Color.rgb(39,42,65)
            val shot=surface.render { c ->
                c.drawColor(bg)
                for ((i,age) in ages.withIndex()) for (flip in listOf(false,true)) {
                    val stage=if(i==0) PetStage.BABY else PetStage.ADULT
                    val floor=if(flip) 734f else 352f
                    val center=320f+i*640
                    val size=320f*(if(i==0) .74f else 1f)
                    c.save()
                    if(flip)c.scale(-1f,1f,center,floor)
                    when {
                        key.startsWith("C") -> care(c,pack,age,key,center,floor,size)
                        key=="badge" -> {
                            val e=InstinctExpression(TARO,stage,EmotionalEffect(CompanionEmotion.CURIOUS,.8f,SpecialKind.REDISCOVER))
                            repeat(12){ e.advance(.04f) }
                            pack.load(age,"M"+e.frame).draw(c,filter,center,floor,size,false)
                            SpecialMomentPainter.drawInstinct(c,TARO,center+size*76/336,
                                floor-size*145/336,size,e,null,flip)
                        }
                        else -> {
                            val x=center-size*.25f
                            pack.load(age,key).draw(c,filter,x,floor,size,false)
                            val angle=TaroPinwheel.angle((key.last()-'6')*.36f,null,stage)
                            if (flip) {
                                props.toyRotation=angle
                                props.draw(c,CareSceneAction.PLAY,x+size*.59f,floor-size*.56f,size*.31f,pet=TARO)
                            } else {
                                val cx=x+size*.72f
                                val r=.44f*size
                                art.draw(c,toy,RectF(cx-r,floor-2*r,cx+r,floor),true,angle)
                            }
                        }
                    }
                    c.restore()
                }
            }
            for(x in listOf(8,632,648,1272)) for(y in 0 until 768)check(shot.getPixel(x,y)==bg) { "$key edge $x $y" }
            for(y in listOf(0,382,767)) for(x in 0 until 1280)check(shot.getPixel(x,y)==bg) { "$key edge $x $y" }
            shot.save("contact-$key.png")
            shot.recycle()
        }
        toy.recycle()
    }

    private fun gallery(surface: SurfaceQA, pack: GardenerPack) {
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
                    label("TARO    /    JARDINERO",198f,45f,22f)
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
            for(id in pack.clip("idle")) sample("Observación",id,false,260)
            for(left in listOf(false,true)) {
                for(id in pack.clip("walk"))sample("Marcha",id,left,150)
                for((id,flip) in pack.turn()) sample("Giro",id,flip xor left,80)
            }
            for((clip,title) in listOf("turn" to "Giro de escritorio","hide" to "Al caparazón",
                "peek" to "Asomarse","front_social" to "Saludo","touch" to "Contacto",
                "sleep" to "Sueño","curiosity" to "Curiosidad")) {
                for(id in pack.clip(clip)) sample(title,id,false,380)
            }
            for((j,action) in listOf("Comida","Juego","Caricias","Limpieza","Descanso","Medicina").withIndex()) {
                for (i in 0..3) sample(action,"C${j*4+i}",false,500)
            }
            sample("Retrato","P0",false,1200)
        }
    }
}
