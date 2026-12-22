package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.care.scene.CareSceneController
import com.pixelpals.app.core.care.scene.CareSceneMode
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.motion.SeededPetRandom
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.PetStageVisuals
import com.pixelpals.app.feature.care.CarePoseLoader
import com.pixelpals.app.feature.care.CareSceneRenderer
import com.pixelpals.app.feature.overlay.behavior.BaseBehavior
import com.pixelpals.app.feature.overlay.behavior.CorgiBehavior
import com.pixelpals.app.feature.overlay.behavior.GingerBehavior
import com.pixelpals.app.feature.overlay.behavior.LumiBehavior
import com.pixelpals.app.feature.overlay.behavior.PetAtlasSpec
import com.pixelpals.app.feature.overlay.behavior.TestPetBridge
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Render both stages in one process, independent of the installed user's growth records. */
@RunWith(AndroidJUnit4::class)
class CompanionStageRenderingTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val pets = listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI)
    private val side = 240
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    @Test fun stageArtworkMatchesAcrossHomeCareAndDesktop(): Unit = runBlocking {
        val sheet = Bitmap.createBitmap(side * 5, side * pets.size * PetStage.entries.size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        canvas.drawColor(Color.rgb(248, 243, 234))
        var row = 0
        try {
            for (pet in pets) for (stage in PetStage.entries) {
                val tile = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
                try {
                    val home = HomeLocomotion.load(context, pet, stage)
                    val motion = CompanionMotion()
                    val target = RectF(16f, 4f, 224f, 212f)
                    home.draw(Canvas(tile), paint, target, motion, false)
                    record(canvas, tile, row, 0, "$pet $stage")
                    repeat(40) { motion.advanceScheduledRest(true, .1f) }
                    home.draw(Canvas(tile), paint, target, motion, false)
                    record(canvas, tile, row, 1, "REST")
                    renderCare(pet, stage, tile) { action ->
                        record(canvas, tile, row, if (action == CareSceneAction.FEED) 2 else 3, action.name)
                    }
                    renderDesktop(pet, stage, tile)
                    record(canvas, tile, row, 4, "OVERLAY")
                    row++
                } finally {
                    tile.recycle()
                }
            }
            File(context.cacheDir, "companion-stages.png").outputStream().use {
                check(sheet.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
        } finally {
            sheet.recycle()
        }
    }

    private suspend fun renderCare(pet: PetType, stage: PetStage, tile: Bitmap, capture: (CareSceneAction) -> Unit) {
        val pack = CarePoseLoader.load(context.assets, pet, stage)
        try {
            assertEquals(PetStageVisuals.assetFolder(pet, stage) + "/care_v1.png", pack.spec.atlas.atlasPath)
            for (action in listOf(CareSceneAction.FEED, CareSceneAction.MEDICINE)) {
                val scene = CareSceneController(action, CareSceneMode.AUTOMATIC, pack.spec.timings.getValue(action))
                scene.advance(scene.timing.durationMs / if (action == CareSceneAction.FEED) 2 else 4)
                CareSceneRenderer().draw(Canvas(tile), pack, scene, reducedMotion = false, gentle = false)
                capture(action)
            }
        } finally {
            pack.bitmap.recycle()
        }
    }

    private suspend fun renderDesktop(pet: PetType, stage: PetStage, tile: Bitmap) = withContext(Dispatchers.Main) {
        val size = 192
        assertEquals(side, PetArtworkScale.overlayWindowSize(pet, size, stage))
        val bridge = TestPetBridge(context, pet, size, PetArtworkScale.forPet(pet, stage), pet, stage)
        bridge.layout(0, 0, side, side)
        val random = SeededPetRandom(12)
        val behavior = when (pet) {
            PetType.CORGI -> CorgiBehavior(bridge, random)
            PetType.GINGER -> GingerBehavior(bridge, random)
            PetType.LUMI -> LumiBehavior(bridge, random)
            else -> error("Unexpected pet $pet")
        }
        try {
            val field = BaseBehavior::class.java.getDeclaredField("spriteSheetSpec").apply { isAccessible = true }
            withTimeout(10_000) { while (field.get(behavior) == null) delay(25) }
            val spec = field.get(behavior) as PetAtlasSpec
            assertEquals(PetStageVisuals.assetFolder(pet, stage), spec.atlasPath.substringBeforeLast('/'))
            behavior.onDraw(Canvas(tile), side / 2f, side / 2f)
        } finally {
            behavior.destroy()
        }
    }

    private fun record(canvas: Canvas, tile: Bitmap, row: Int, column: Int, label: String) {
        val pixels = IntArray(side * side)
        tile.getPixels(pixels, 0, side, 0, 0, side, side)
        assertTrue("Empty $label in row $row", pixels.count { Color.alpha(it) >= 128 } > 1_500)
        val x = column * side.toFloat()
        val y = row * side.toFloat()
        canvas.drawBitmap(tile, x, y, null)
        canvas.drawText(label, x + 8, y + side - 6, Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 14f })
        tile.eraseColor(Color.TRANSPARENT)
    }
}
