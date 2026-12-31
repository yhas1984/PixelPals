package com.pixelpals.app.feature.home

import android.graphics.*
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.care.scene.*
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.*
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.PetStageVisuals
import com.pixelpals.app.feature.care.*
import com.pixelpals.app.feature.overlay.behavior.CorgiBehavior
import com.pixelpals.app.feature.overlay.behavior.TestPetBridge
import java.io.File
import kotlinx.coroutines.*
import org.junit.Test

class BomberoReviewTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val pet = PetType.CORGI
    private val dir = File(context.cacheDir,"bombero").apply {
        check(context.packageName == "com.pixelpals.app.backupqabombero3")
        mkdirs()
    }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val size = 240

    private suspend fun floor(stage: PetStage, side: Int): Float = withContext(Dispatchers.Main) {
        val bridge = TestPetBridge(context, pet, size, PetArtworkScale.forPet(pet,stage), pet, stage)
        bridge.layout(0,0,side,side)
        val actor = CorgiBehavior(bridge, SeededPetRandom(7))
        try {
            withTimeout(8000) {
                while(actor.careBaselineOffsetY == null) delay(25)
                checkNotNull(actor.careBaselineOffsetY)
            }
        } finally { actor.destroy() }
    }

    private fun save(bitmap: Bitmap, id: String) {
        File(dir,"$id.png").outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG,100,it)) }
    }

    private fun Bitmap.edges(): Int {
        var count=0
        for(x in 0 until width) for(y in intArrayOf(0,height-1)) if(getPixel(x,y) ushr 24 >= 32) count++
        for(y in 1 until height-1) for(x in intArrayOf(0,width-1)) if(getPixel(x,y) ushr 24 >= 32) count++
        return count
    }

    private fun load(stage: PetStage, bank: String) = context.assets.open(
        PetStageVisuals.assetFolder(pet,stage)+"/$bank.png"
    ).use { requireNotNull(BitmapFactory.decodeStream(it)) }

    @Test fun discovery() = runBlocking {
        withContext(Dispatchers.Main) {
            for(stage in PetStage.entries) {
                val side = PetArtworkScale.overlayWindowSize(pet,size,stage)
                val bridge = TestPetBridge(context,pet,size,PetArtworkScale.forPet(pet,stage),pet,stage)
                bridge.layout(0,0,side,side)
                val actor = CorgiBehavior(bridge,SeededPetRandom(7))
                val panel = Bitmap.createBitmap(side,side,Bitmap.Config.ARGB_8888)
                try {
                    withTimeout(8000) { while(actor.careBaselineOffsetY == null) delay(25) }
                    for (index in listOf(4,5,8)) {
                        bridge.currentFrame=index
                        panel.eraseColor(0)
                        actor.onDraw(Canvas(panel),side*.5f,side*.5f)
                        check(panel.edges()==0)
                        val pixels=IntArray(side*side)
                        panel.getPixels(pixels,0,side,0,0,side,side)
                        check(pixels.count{Color.alpha(it)>180}>1500)
                        save(panel,"$stage-discovery-$index")
                        // El degradado de la funda se aclara al reducir la textura.
                        // Buscar contraste cian en la zona del juguete, independientemente de la luminosidad.
                        val rubber=pixels.indices.count { i ->
                            val c = pixels[i]
                            i/side > side*.56f && i%side > side*.55f && Color.alpha(c)>180 &&
                                Color.green(c)>95 && minOf(Color.green(c),Color.blue(c))-Color.red(c)>45
                        }
                        check(if(index==5) rubber>12 else rubber==0) { "$stage M$index turquoise=$rubber" }
                    }
                } finally { actor.destroy(); panel.recycle() }
            }
        }
    }

    @Test fun care() = runBlocking {
        val home = CareSceneRenderer()
        val desk = CorgiDesktopCareRenderer()
        val preview = checkNotNull(PetCare3dPreview.load(context,pet))
        home.bloop3d = preview
        desk.preview3d = preview
        var clips=0
        val report = File(dir,"samples.csv")
        report.writeText("stage,host,action,reduced,sample,timeMs,cell,edgePixels\n")
        for(stage in PetStage.entries) {
            val pack = CarePoseLoader.load(context.assets, pet, stage)
            val motion = load(stage,"corgi_motion_v2")
            val side = PetArtworkScale.overlayWindowSize(pet,size,stage)
            val base = floor(stage,side)
            val growth = PetArtworkScale.growthScale(pet,stage)
            try {
                for (desktop in listOf(false,true)) {
                    val host = if(desktop) "desktop" else "home"
                    val panel = Bitmap.createBitmap(if(desktop)side else 540, if(desktop)side else 380,Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(panel)
                    val world = Bitmap.createBitmap(680,side,Bitmap.Config.ARGB_8888)
                    val layer = Canvas(world)
                    val toy = CarePropPainter()
                    val seen=mutableSetOf<Int>()
                    val pixels=IntArray(panel.width*panel.height)
                    for (act in CareSceneAction.entries) for (reduced in listOf(false,true)) {
                        val plan=CorgiFetchMotion.createPlan(CarePoint(0f,0f),PetBounds(0,370,0,0),
                            size,false,reduced,stage,side*.5f+base)
                        val timing=if(!desktop) pack.spec.timings.getValue(act) else when(act) {
                            CareSceneAction.FEED -> CorgiFeedingMotion.timing
                            CareSceneAction.PLAY -> plan.timing
                            CareSceneAction.PET -> pack.spec.timings.getValue(act)
                            else -> CorgiAdditionalCareMotion.getTiming(act)
                        }
                        val scene=CareSceneController(act,CareSceneMode.AUTOMATIC,timing)
                        for (i in 0..40 step (if(reduced)20 else 1)) {
                            val ms=timing.durationMs*i/40
                            scene.advance(ms-scene.animationMs)
                            panel.eraseColor(0)
                            var frame=pack.spec.getFrame(act,if(reduced)0L else ms)
                            if(!desktop) {
                                home.draw(canvas,pack,scene,reduced,false)
                                if(!reduced) seen.add(frame)
                            } else if(act==CareSceneAction.PLAY){
                                val pose=CorgiFetchMotion.getPose(plan,ms)
                                val ball=CorgiFetchFrame.fromPose(plan,pose,pack.spec.anchors[pose.careFrame])
                                frame=pose.careFrame
                                val regular=pose.regularFrame
                                if(regular!=null) {
                                    val s=size*growth*.996f*CorgiArtworkScale.originalFrame(regular)
                                    val top=side*.5f+base-s*CorgiArtworkScale.ORIGINAL_GROUND
                                    val left=(side-s)*.5f
                                    val x=regular%4*256; val y=regular/4*256
                                    canvas.drawBitmap(motion,Rect(x,y,x+256,y+256),RectF(left,top,left+s,top+s),paint)
                                } else desk.draw(canvas,pack,size,ms,false,reduced,act,frame,base)
                                // El balón tiene su propia ventana. Conservar todo el recorrido en coordenadas del mundo.
                                world.eraseColor(0)
                                layer.drawBitmap(panel,pose.petX,pose.petY,paint)
                                val x=ball.ball.x+(side-size)*.5f
                                val y=ball.ball.y
                                val d=plan.bodySize*.226f
                                val saveCount=layer.saveLayerAlpha(x-d,y-d,x+d,y+d,(ball.alpha*204).toInt())
                                layer.rotate(ball.rotation,x,y)
                                toy.draw(layer,CareSceneAction.PLAY,x,y,d*.86f)
                                layer.restoreToCount(saveCount)
                            } else {
                                desk.draw(canvas,pack,size,ms,false,reduced,act,baselineOffsetY=base)
                                frame=when(act){
                                    CareSceneAction.FEED -> if(reduced)0 else CorgiFeedingMotion.frameAt(ms)
                                    CareSceneAction.PET -> frame
                                    else -> CorgiAdditionalCareMotion.getPose(act,ms,reduced).frame
                                }
                            }
                            val picture=if(desktop && act==CareSceneAction.PLAY) world else panel
                            val edge=panel.edges()+if(picture===world) world.edges() else 0
                            panel.getPixels(pixels,0,panel.width,0,0,panel.width,panel.height)
                            check(pixels.count { it ushr 24 >= 180 }>1500)
                            if(edge>0) clips++
                            report.appendText("$stage,$host,$act,$reduced,$i,$ms,$frame,$edge\n")
                            if(!reduced) save(picture,"$stage-$host-$act-"+i.toString().padStart(2,'0'))
                        }
                    }
                    if(!desktop) check(seen.size==24) { "$stage missing: "+((0..23).toSet()-seen) }
                    panel.recycle()
                    world.recycle()
                }
            } finally { pack.bitmap.recycle(); motion.recycle() }
        }
        check(clips==0) { "$clips muestras en el borde" }
    }

    @Test fun motionAndTouch() {
        val samples = File(dir,"gestos.csv")
        samples.writeText("stage,action,sample,ms,atlas,frame,xInCells,heightInCells,edgePixels\n")
        val panel = Bitmap.createBitmap(620,380,Bitmap.Config.ARGB_8888)
        val canvas = Canvas(panel)
        for(stage in PetStage.entries) {
            val banks = listOf("bombero","bombero_i","corgi_motion_v2","care_v1").map { load(stage,it) }
            val scale = PetArtworkScale.growthScale(pet,stage)
            val player = BomberoMotion(stage,256*scale,320f,310f,banks)
            try {
                for (cue in BomberoMotion.Cue.entries) {
                    val fixed=player.sample(cue,0,true)
                    for(t in 0..2400 step 5) check(player.sample(cue,t,true)==fixed)
                    panel.eraseColor(0)
                    player.draw(canvas,cue,0,true)
                    check(panel.edges()==0)
                    save(panel,"$stage-$cue-fixed")
                    val frames=mutableSetOf<Int>()
                    var apex=0f
                    for(i in 0 until 60) {
                        val t = i*40
                        if(cue == BomberoMotion.Cue.SALUDO && t==1120) {
                            val x=310f+67f*scale
                            val y=320f-94f*scale
                            check(!player.touch(400,x,y) && !player.touch(t,x,y,true))
                            check(!player.touch(t,0f,0f))
                            check(player.touch(t,x,y) && !player.touch(t,x,y))
                        }
                        panel.eraseColor(0)
                        val p=player.draw(canvas,cue,t,false)
                        val edge=panel.edges()
                        check(edge==0 && p.up>=0f)
                        if (p.atlas<2 && p.index in 2..4) check(p.up>0f) else check(p.up==0f)
                        frames.add(p.index)
                        apex=maxOf(apex,p.up)
                        samples.appendText("$stage,$cue,$i,$t,${p.atlas},${p.index},${p.dx},${p.up},$edge\n")
                        save(panel,"$stage-$cue-"+i.toString().padStart(2,'0'))
                    }
                    if(cue==BomberoMotion.Cue.SALTO || cue==BomberoMotion.Cue.VUELTA) {
                        check(frames==(0..6).toSet() && apex>.25f)
                    }
                }
            } finally { banks.forEach { it.recycle() } }
        }
        panel.recycle()
    }
}
