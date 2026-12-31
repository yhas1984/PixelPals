package com.pixelpals.app.feature.home

import android.graphics.*
import android.media.ImageReader
import android.os.Debug
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.*
import com.pixelpals.app.feature.care.CarePoseLoader
import com.pixelpals.app.feature.overlay.behavior.PetAlphaHitMask
import com.pixelpals.app.feature.overlay.behavior.PetAtlasSpec
import com.pixelpals.app.feature.overlay.behavior.TestPetBridge
import com.pixelpals.app.feature.overlay.behavior.CorgiBehavior
import com.pixelpals.app.core.motion.*
import kotlinx.coroutines.*
import org.json.JSONObject
import org.junit.Test
import java.io.File
import kotlin.math.*

class BomberoMemoryTest {
    private val runner = InstrumentationRegistry.getInstrumentation()
    private val context = runner.targetContext
    private val files = context.assets
    private val out = File(context.cacheDir,"perfil").apply {
        check(context.packageName == "com.pixelpals.app.backupqabombero4")
        mkdirs()
    }
    private val motion = "corgi_motion_v2"
    private val banks = listOf(motion,"care_v1","opuesto","bombero","bombero_i")
    private val pet = PetType.CORGI
    private fun reference(stage: PetStage, key: String) =
        runner.context.assets.open("reference/${stage.id}/$key.png").use { checkNotNull(BitmapFactory.decodeStream(it)) }
    private fun spec(stage: PetStage): PetAtlasSpec =
        files.open("looks/corgi_bombero/${stage.id}/$motion.json").bufferedReader().use {
            PetAtlasSpec.fromJson(JSONObject(it.readText()))
        }
    private fun save(b: Bitmap,name: String) {
        File(out,"$name.png").outputStream().use { check(b.compress(Bitmap.CompressFormat.PNG,100,it)) }
    }

    @Test fun masksAndRows() = runBlocking {
        val report = File(out,"mascaras.csv")
        report.writeText("stage,bank,pose,side,iou,bottomDeltaPx\n")
        val strips=File(out,"filas.csv")
        strips.writeText("stage,action,first,bytes,maxAlphaDelta,maxColorDelta\n")
        for (stage in PetStage.entries) {
            val side=BomberoSheets.side(stage)
            val atlas=spec(stage)
            val care=CarePoseLoader.load(files,pet,stage)
            for(key in banks) {
                val cols = if(key==motion || key=="care_v1") 4 else 3
                val count = if(key==motion) 23 else if(cols==4) 24 else 9
                val dimensions=atlas.copy(columns=cols,rows=if(cols==4) 6 else 3,frameCount=count)
                val old=reference(stage,key)
                val use=MotionSheetCache.Use()
                val fresh=if (key=="care_v1") care.bitmap else BomberoSheets.obtain(files,stage,use,key)
                val a=PetAlphaHitMask.fromBitmap(old,dimensions.copy(frameWidth=256,frameHeight=256))
                val b=PetAlphaHitMask.fromBitmap(fresh,dimensions)
                for(i in 0 until count) {
                    var union=0; var intersection=0
                    for(y in 0 until 256) for(x in 0 until 256) {
                        val original=a.isOpaque(i,x,y)
                        val scaled=b.isOpaque(i,(2*x+1)*side/512,(2*y+1)*side/512)
                        if (original || scaled) union++
                        if (original && scaled) intersection++
                    }
                    val iou=intersection.toDouble()/union
                    val dy=abs(a.opaqueBottom(i)-b.opaqueBottom(i)*256f/side)
                    report.appendText("$stage,$key,$i,$side,$iou,$dy\n")
                    check(iou>.97 && dy<=2.1f) { "$stage $key $i - $iou / $dy" }
                }
                old.recycle()
                use.close()
            }
            val full=care.bitmap
            val pixels=IntArray(side*side*4)
            val other=IntArray(pixels.size)
            for(action in CareSceneAction.entries) {
                val row=CarePoseLoader.load(files,pet,stage,action)
                check(row.firstFrame==care.spec.getFrame(action,0L)/4*4)
                check(row.bitmap.height==side && row.bitmap.width==side*4)
                full.getPixels(pixels,0,full.width,0,row.firstRow*side,full.width,side)
                row.bitmap.getPixels(other,0,full.width,0,0,full.width,side)
                var alphaError=0
                var colorError=0
                for(i in pixels.indices){
                    val p=pixels[i]; val q=other[i]
                    if(p==q) continue
                    val alpha=Color.alpha(p)
                    alphaError=max(alphaError,abs(alpha-Color.alpha(q)))
                    val d=maxOf(abs(Color.red(p)-Color.red(q)),abs(Color.green(p)-Color.green(q)),abs(Color.blue(p)-Color.blue(q)))
                    colorError=max(colorError,(d*alpha+127)/255)
                }
                strips.appendText("$stage,$action,${row.firstFrame},${row.bitmap.allocationByteCount},$alphaError,$colorError\n")
                row.bitmap.recycle()
                check(alphaError==0 && colorError<=2) { "$stage $action color=$colorError alpha=$alphaError" }
            }
            full.recycle()
        }
    }

    @Test fun handoffAndRelease() = runBlocking {
        val log=File(out,"propietarios.csv")
        log.writeText("change,stage,order,motionBytes,reverseBytes,maskBytes,recycled\n")
        repeat(24) { i ->
            val stage=PetStage.entries[i%2]
            val home=MotionSheetCache.Use()
            val overlay=MotionSheetCache.Use()
            val first=if(i%4<2) home else overlay
            val second=if(first===home) overlay else home
            val a=BomberoSheets.obtain(files,stage,first)
            val b=BomberoSheets.obtain(files,stage,second)
            val alt=BomberoSheets.obtain(files,stage,home,"opuesto")
            check(a===b && a!==alt)
            val info="$i,$stage,${if(first===home) "home" else "desktop"},${a.allocationByteCount},${alt.allocationByteCount},${PetAlphaHitMask.fromBitmap(a,spec(stage)).byteCount}"
            first.close()
            check(!b.isRecycled && alt.isRecycled==(first===home))
            second.close()
            check(alt.isRecycled && a.isRecycled)
            log.appendText("$info,true\n")
        }
        // Confirmar el préstamo entre los dos consumidores nativos, no solo en el lector.
        for(stage in PetStage.entries) {
            val host=MotionSheetCache.Use()
            val room=HomeLocomotion.load(context,pet,stage,motionUse=host)
            val shared=room.reviewAtlas
            withContext(Dispatchers.Main) {
                val bridge=TestPetBridge(context,pet,240,PetArtworkScale.forPet(pet,stage),pet,stage)
                bridge.layout(0,0,300,300)
                val actor=CorgiBehavior(bridge,SeededPetRandom(7))
                try {
                    withTimeout(8000){while(actor.careBaselineOffsetY==null)delay(20)}
                    val field=actor.javaClass.superclass.getDeclaredField("spriteSheetBitmap").apply { isAccessible=true }
                    check(field.get(actor)===shared)
                    room.releasePrivateRest()
                    host.close()
                    check(!shared.isRecycled)
                } finally { actor.destroy() }
            }
            check(shared.isRecycled)
        }
    }

    private fun bytes(vararg b: Bitmap) = b.distinct().sumOf { it.allocationByteCount }
    @Test fun allocations() = runBlocking {
        val log=File(out,"memoria.csv")
        log.writeText("run,stage,scenario,phase3Bytes,phase4Bytes\n")
        repeat(3) { run ->
            for(stage in PetStage.entries) {
                val m=reference(stage,motion)
                val d=reference(stage,motion)
                val r=reference(stage,"opuesto")
                val c=reference(stage,"care_v1")
                val jump=reference(stage,"bombero")
                val far=reference(stage,"bombero_i")
                val previous=bytes(m,c,jump,far)
                val oldRoom=bytes(m,c,r)
                val oldDesktop=bytes(d)
                val oldPanel=bytes(c)
                listOf(m,c,d,r,jump,far).forEach { it.recycle() }
                val home=MotionSheetCache.Use()
                val overlay=MotionSheetCache.Use()
                val here=BomberoSheets.obtain(files,stage,home)
                val there=BomberoSheets.obtain(files,stage,overlay)
                val reverse=BomberoSheets.obtain(files,stage,home,"opuesto")
                val rest=CarePoseLoader.load(files,pet,stage,CareSceneAction.REST)
                fun record(id:String,old:Int,current:Int) {
                    log.appendText("$run,$stage,$id,$old,$current\n")
                    check(current<old)
                }
                record("home",oldRoom,bytes(here,reverse,rest.bitmap))
                record("desktop",oldDesktop,bytes(there))
                record("together",oldRoom+oldDesktop,bytes(here,there,reverse,rest.bitmap))
                rest.bitmap.recycle()
                val full=CarePoseLoader.load(files,pet,stage)
                record("panel",oldPanel,bytes(full.bitmap))
                full.bitmap.recycle()
                for(action in CareSceneAction.entries) {
                    val row=CarePoseLoader.load(files,pet,stage,if(action==CareSceneAction.PLAY) CareSceneAction.FEED else action)
                    record("desktop_$action",oldDesktop+oldPanel,bytes(there,row.bitmap))
                    row.bitmap.recycle()
                }
                for(cue in BomberoMotion.Cue.entries) {
                    BomberoSequence.open(files,stage,cue).use { banks ->
                        record("cue_$cue",previous,bytes(*banks.resident.toTypedArray()))
                    }
                }
                home.close()
                overlay.close()
            }
        }
    }

    private fun memory(): String {
        val info=Debug.MemoryInfo()
        Debug.getMemoryInfo(info)
        return "${info.totalPss},${info.getMemoryStat("summary.graphics")},${Debug.getNativeHeapAllocatedSize()}"
    }

    /** Sin Activity en primer plano. El búfer de salida y los dos clientes viven hasta la última lectura. */
    @Test fun hardware() = runBlocking {
        val csv=File(out,"hardware.csv")
        csv.writeText("run,stage,pack,point,pssKiB,graphicsKiB,nativeBytes,atlasBytes,retries\n")
        repeat(3) { run ->
            for(stage in PetStage.entries) for (version in if(run%2==0) listOf("png","webp") else listOf("webp","png")) {
                val width=1024; val height=256
                val node=RenderNode("Bombero")
                node.setPosition(0,0,width,height)
                val buffers=ImageReader.newInstance(width,height,PixelFormat.RGBA_8888,3)
                val renderer=HardwareRenderer()
                val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                val owner=MotionSheetCache.Use()
                val overlay=MotionSheetCache.Use()
                val own=mutableListOf<Bitmap>()
                var size=0
                var retries=0
                fun mark(state:String) = csv.appendText("$run,$stage,$version,$state,${memory()},$size,$retries\n")
                fun submit(images: List<Bitmap>?, capture:Boolean=false) {
                    val canvas=node.beginRecording(width,height)
                    check(canvas.isHardwareAccelerated)
                    canvas.drawColor(0xff223653.toInt())
                    images?.forEachIndexed { column, b ->
                        val cols=if(column==1) 3 else 4
                        val side=b.width/cols
                        val frame=when(column){0->0; 1->3; 2->22; else->if(b.height==side) 3 else 19}
                        val x=frame%cols*side; val y=frame/cols*side
                        val margin=if(stage==PetStage.BABY) 34 else 0
                        val left=column*256+margin
                        val extent=256-2*margin
                        canvas.drawBitmap(b,Rect(x,y,x+side,y+side),Rect(left,256-extent,left+extent,256),paint)
                    }
                    node.endRecording()
                    // Avanzar al siguiente refresco. Un envío descartado nunca cuenta como captura.
                    var flags: Int
                    var attempt=0
                    do {
                        Thread.sleep(24)
                        flags=renderer.createRenderRequest().setVsyncTime(System.nanoTime())
                            .setWaitForPresent(true).syncAndDraw()
                        if(flags==HardwareRenderer.SYNC_FRAME_DROPPED) retries++
                    } while(flags==HardwareRenderer.SYNC_FRAME_DROPPED && ++attempt<4)
                    check(flags == HardwareRenderer.SYNC_OK || flags == HardwareRenderer.SYNC_REDRAW_REQUESTED) { "Renderer result=$flags" }
                    requireNotNull(buffers.acquireNextImage()).use { img ->
                        if (capture) {
                            val p=img.planes.single()
                            check(p.pixelStride==4 && p.rowStride>=4*width) { "Stride ${p.pixelStride} / ${p.rowStride}" }
                            val result=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888)
                            // El controlador añade relleno al final de las filas del búfer de salida.
                            val rgba=java.nio.ByteBuffer.allocateDirect(width*height*4)
                            val plane=p.buffer
                            for(y in 0 until height) {
                                plane.limit(y*p.rowStride+width*4)
                                plane.position(y*p.rowStride)
                                rgba.put(plane)
                            }
                            rgba.rewind()
                            result.copyPixelsFromBuffer(rgba)
                            for (i in 0..3) {
                                val pixels=IntArray(256*256)
                                result.getPixels(pixels,0,256,i*256,0,256,256)
                                check(pixels.count { Color.red(it)>135 }>1400) { "Empty $stage $version $i" }
                            }
                            save(result,"$stage-$version")
                            result.recycle()
                        }
                    }
                }
                try {
                    renderer.setOpaque(true)
                    renderer.setSurface(buffers.surface)
                    renderer.setContentRoot(node)
                    renderer.start()
                    repeat(3) { submit(null) }
                    mark("blank")
                    val images=if(version=="png") {
                        listOf(motion,"opuesto",motion,"care_v1").map { reference(stage,it).also(own::add) }
                    } else {
                        listOf(BomberoSheets.obtain(files,stage,owner),
                            BomberoSheets.obtain(files,stage,owner,"opuesto"),
                            BomberoSheets.obtain(files,stage,overlay),
                            CarePoseLoader.load(files,pet,stage,CareSceneAction.REST).bitmap.also(own::add))
                    }
                    size=images.distinct().sumOf { it.allocationByteCount }
                    repeat(5) { submit(images) }
                    mark("drawn")
                    if (run==0) submit(images,true)
                    submit(null)
                } finally {
                    node.discardDisplayList()
                    renderer.destroy()
                    buffers.close()
                    own.forEach { it.recycle() }
                    owner.close()
                    overlay.close()
                }
            }
        }
    }
}
