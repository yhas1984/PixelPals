package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.care.scene.CareSceneController
import com.pixelpals.app.core.care.scene.CareSceneMode
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.motion.SeededPetRandom
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.feature.care.CarePoseLoader
import com.pixelpals.app.feature.care.PetCare3dPreview
import com.pixelpals.app.feature.care.SpeciesCareRenderer
import com.pixelpals.app.feature.overlay.behavior.DuckBehavior
import com.pixelpals.app.feature.overlay.behavior.TestPetBridge
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Test

class MarineroReviewTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val pet = PetType.PATITO
    private val size = 240

    private suspend fun baseline(stage: PetStage, side: Int): Float = withContext(Dispatchers.Main) {
        val bridge = TestPetBridge(context, pet, size, PetArtworkScale.forPet(pet, stage), pet, stage)
        bridge.layout(0, 0, side, side)
        val actor = DuckBehavior(bridge, SeededPetRandom(12))
        try {
            withTimeout(8000) {
                while (actor.careBaselineOffsetY == null) delay(25)
                checkNotNull(actor.careBaselineOffsetY)
            }
        } finally { actor.destroy() }
    }

    @Test fun care(): Unit = runBlocking {
        check(context.packageName == "com.pixelpals.app.backupqamarino3")
        val dir = File(context.cacheDir, "care").apply { mkdirs() }
        val report = File(dir, "samples.csv")
        report.writeText("stage,host,action,reduced,sample,timeMs,cell,edgePixels\n")
        val renderer = SpeciesCareRenderer()
        renderer.bloop3d = checkNotNull(PetCare3dPreview.load(context, pet))
        val frame = SpeciesCareRenderer::class.java.getDeclaredField("frame").apply { isAccessible = true }
        for (stage in PetStage.entries) {
            val pack = CarePoseLoader.load(context.assets, pet, stage)
            try {
                val side = PetArtworkScale.overlayWindowSize(pet, size, stage)
                val floor = baseline(stage, side)
                for (desktop in listOf(false, true)) {
                    val host = if (desktop) "desktop" else "home"
                    val w = if (desktop) side else 540
                    val h = if (desktop) side else 380
                    val panel = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    val pixels = IntArray(w * h)
                    val canvas = Canvas(panel)
                    val seen = mutableSetOf<Int>()
                    for (action in CareSceneAction.entries) for (reduced in listOf(false, true)) {
                        for (step in 0..40 step (if (reduced) 20 else 1)) {
                            val scene = CareSceneController(action, CareSceneMode.AUTOMATIC, pack.spec.timings.getValue(action))
                            val ms = scene.timing.durationMs * step / 40
                            scene.advance(ms)
                            panel.eraseColor(0)
                            renderer.draw(canvas, pack, scene, reduced, false,
                                desktopSize = if (desktop) size else null,
                                desktopBaselineOffsetY = if (desktop) floor else null)
                            val cell = frame.getInt(renderer)
                            if (!reduced) seen.add(cell)
                            panel.getPixels(pixels, 0, w, 0, 0, w, h)
                            val edge = pixels.indices.count { i ->
                                (i < w || i >= w * (h - 1) || i % w == 0 || i % w == w - 1) && pixels[i] ushr 24 >= 32
                            }
                            check(edge == 0) { "$stage $host $action t=$ms touches edge ($edge pixels)" }
                            check(pixels.any { it ushr 24 > 200 })
                            report.appendText("$stage,$host,$action,$reduced,$step,$ms,$cell,$edge\n")
                            if (!reduced) File(dir, "$stage-$host-$action-${step.toString().padStart(2, '0')}.png")
                                .outputStream().use { check(panel.compress(Bitmap.CompressFormat.PNG, 100, it)) }
                        }
                    }
                    panel.recycle()
                    check(seen.size == 24) { "$stage $host missing ${(0..23).toSet() - seen}" }
                }
            } finally { pack.bitmap.recycle() }
        }
    }
}
