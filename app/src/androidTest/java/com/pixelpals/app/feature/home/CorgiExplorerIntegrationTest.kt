package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.WindowManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.PetView
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.care.scene.CareSceneController
import com.pixelpals.app.core.care.scene.CareSceneMode
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.motion.SeededPetRandom
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.CorgiExplorer
import com.pixelpals.app.database.CompanionHomeEntity
import com.pixelpals.app.feature.care.CarePoseLoader
import com.pixelpals.app.feature.care.CareSceneRenderer
import com.pixelpals.app.feature.care.CorgiDesktopCareRenderer
import com.pixelpals.app.feature.care.PetCare3dPreview
import com.pixelpals.app.feature.evolution.EvolutionCopy
import com.pixelpals.app.feature.evolution.EvolutionCutsceneView
import com.pixelpals.app.feature.evolution.EvolutionSpritesLoader
import com.pixelpals.app.feature.overlay.behavior.BaseBehavior
import com.pixelpals.app.feature.overlay.behavior.CorgiBehavior
import com.pixelpals.app.feature.overlay.behavior.TestPetBridge
import com.pixelpals.app.feature.store.renderExtraPose
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Draw the actual Android renderers without opening a window, granting permissions or growing a pet. */
@RunWith(AndroidJUnit4::class)
class CorgiExplorerIntegrationTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val pet = PetType.CORGI
    private val folder = File(context.filesDir, "explorer")
    private val dark = Color.rgb(38, 38, 58)

    private fun tile(w: Int, h: Int) = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    private fun Bitmap.save(name: String) {
        folder.mkdirs()
        File(folder, "$name.png").outputStream().use { assertTrue(compress(Bitmap.CompressFormat.PNG, 100, it)) }
    }

    private suspend fun select(enabled: Boolean) = withContext(Dispatchers.IO) {
        CorgiExplorer.saveSelection(context, enabled)
    }

    private fun review(block: suspend () -> Unit): Unit = runBlocking {
        val original = CorgiExplorer.equipped(pet)
        try {
            select(false)
            withContext(Dispatchers.Main) { block() }
        } finally {
            select(original)
        }
    }

    @Test fun changingLookPreservesMotionAndRestoresOriginalOnBothSurfaces() = review {
        for (stage in PetStage.entries) {
            val view = HomeSceneView(context).apply {
                layout(0, 0, 1000, 760)
                reviewSeed = 42
                reviewHour = 14
                home = CompanionHomeEntity("corgi")
            }
            try {
                view.loadPet(pet, stage)
                view.advanceScene(50)
                val motion = HomeSceneView::class.java.getDeclaredField("motion").apply { isAccessible = true }
                val actor = motion.get(view)
                val before = tile(1000, 760).also { view.draw(Canvas(it)) }
                val plain = desktop(stage, null)
                assertFalse(view.switchExplorer(true) { false })
                assertFalse(CorgiExplorer.equipped(pet))
                select(true)
                assertTrue(view.switchExplorer(true) { true })
                assertSame(actor, motion.get(view))
                assertFalse(CorgiExplorer.equipped(PetType.GINGER))
                val art = withContext(Dispatchers.IO) { checkNotNull(CorgiExplorer.load(context.assets, stage)) }
                assertSame(art.portrait, view.explorerPortrait)
                assertSame(art.portrait, renderExtraPose(context, pet, stage))
                val dressed = tile(1000, 760).also { view.draw(Canvas(it)) }
                assertFalse(before.sameAs(dressed))
                dressed.save("home-${stage.id}")
                val overlay = desktop(stage, art.motion.first())
                assertFalse(plain.sameAs(overlay))
                overlay.save("desktop-${stage.id}")
                val care = CarePoseLoader.load(context.assets, pet, stage).bitmap
                assertSame(care, withContext(Dispatchers.IO) { CorgiExplorer.care(context.assets, stage) })
                assertEquals(1024 * 1024, art.rest.allocationByteCount)
                val originalRow = Bitmap.createBitmap(care, 0, 4 * 256, 1024, 256)
                try {
                    assertTrue("Sleep and wake must be pixel-identical for $stage", art.rest.sameAs(originalRow))
                } finally {
                    originalRow.recycle()
                }
                select(false)
                assertTrue(view.switchExplorer(false) { true })
                assertNull(view.explorerPortrait)
                assertSame(actor, motion.get(view))
                assertTrue(before.sameAs(tile(1000, 760).also { view.draw(Canvas(it)) }))
                assertTrue(plain.sameAs(desktop(stage, null)))
                assertFalse(CarePoseLoader.load(context.assets, pet, stage).bitmap.sameAs(care))
            } finally {
                view.releasePet()
            }
        }
    }

    private suspend fun desktop(stage: PetStage, expected: Bitmap?): Bitmap {
        val size = 200
        val width = PetArtworkScale.overlayWindowSize(pet, size, stage)
        val bridge = TestPetBridge(context, pet, size, PetArtworkScale.forPet(pet, stage), pet, stage)
        bridge.layout(0, 0, width, width)
        val behavior = CorgiBehavior(bridge, SeededPetRandom(8))
        try {
            val loading = BaseBehavior::class.java.getDeclaredField("isLoading").apply { isAccessible = true }
            withTimeout(10000) { while (loading.getBoolean(behavior)) delay(16) }
            val sheet = BaseBehavior::class.java.getDeclaredField("spriteSheetBitmap").apply { isAccessible = true }
            if (expected != null) assertSame(expected, sheet.get(behavior))
            val result = tile(width * 4, width)
            val canvas = Canvas(result)
            val cell = tile(width, width)
            listOf(0, 10, 20, 6).forEachIndexed { index, frame ->
                bridge.currentFrame = frame
                cell.eraseColor(dark)
                behavior.onDraw(Canvas(cell), width / 2f, width / 2f)
                canvas.drawBitmap(cell, index * width.toFloat(), 0f, null)
                if (index == 0) {
                    assertEquals(false, behavior.hitTest(0f, 0f, width, width))
                    assertTrue((1..9).any { behavior.hitTest(width * .5f, width * it / 10f, width, width) == true })
                }
            }
            return result
        } finally {
            behavior.destroy()
        }
    }

    @Test fun actualPetViewKeepsTheLookDuringScheduledSleep() = review {
        val isolated = IsolatedHomeContext(context)
        select(true)
        try {
            for (stage in PetStage.entries) {
                val size = 240
                val side = PetArtworkScale.overlayWindowSize(pet, size, stage)
                val view = isolated.replayDesktop(pet, stage, size)
                try {
                    view.layoutParams = WindowManager.LayoutParams().apply {
                        width = side
                        height = side
                        y = view.bounds.floor
                    }
                    view.layout(0, 0, side, side)
                    val output = tile(side * 3, side)
                    val canvas = Canvas(output)
                    val frame = tile(side, side)
                    fun capture(index: Int) {
                        frame.eraseColor(dark)
                        view.draw(Canvas(frame))
                        canvas.drawBitmap(frame, index * side.toFloat(), 0f, null)
                    }
                    capture(0)
                    val actor = view.awaitInstinctActor()
                    val art = withContext(Dispatchers.IO) { checkNotNull(CorgiExplorer.load(context.assets, stage)) }
                    val sheet = BaseBehavior::class.java.getDeclaredField("spriteSheetBitmap").apply { isAccessible = true }
                    assertSame(art.motion.first(), sheet.get(actor))
                    capture(0)
                    val sleep = PetView::class.java.getDeclaredField("scheduledSleepDelegate").apply { isAccessible = true }
                    val controller = (sleep.get(view) as Lazy<*>).value as ScheduledPetSleep
                    withTimeout(10000) {
                        while (!controller.update(.05f, true, restRequested = true)) delay(25)
                    }
                    repeat(60) { controller.update(.05f, true, restRequested = true) }
                    assertTrue(controller.settled)
                    val source = ScheduledPetSleep::class.java.getDeclaredField("art").apply { isAccessible = true }
                    assertSame(art, (source.get(controller) as HomeLocomotion).explorer)
                    capture(1)
                    repeat(30) { controller.update(.05f, true, restRequested = false) }
                    assertFalse(controller.active)
                    capture(2)
                    output.save("sleep-${stage.id}")
                } finally {
                    view.releaseReplay()
                }
            }
        } finally {
            isolated.clearPreferences()
        }
    }

    @Test fun allCareActionsUseTheEquippedStage() = review {
        select(true)
        val props = PetCare3dPreview.load(context, pet)
        for (stage in PetStage.entries) {
            val pack = CarePoseLoader.load(context.assets, pet, stage)
            assertTrue(pack.shared)
            val home = CareSceneRenderer().apply { bloop3d = props }
            val desktop = CorgiDesktopCareRenderer().apply { preview3d = props }
            val size = 200
            val window = PetArtworkScale.overlayWindowSize(pet, size, stage)
            val room = tile(400, 320)
            val overlay = tile(window, window)
            val sheet = tile(1200, 2 * (320 + window))
            val canvas = Canvas(sheet)
            canvas.drawColor(dark)
            CareSceneAction.entries.forEachIndexed { index, action ->
                val scene = CareSceneController(action, CareSceneMode.AUTOMATIC, pack.spec.timings.getValue(action))
                val elapsed = scene.timing.durationMs * 2 / 5
                scene.advance(elapsed)
                room.eraseColor(Color.rgb(254, 241, 220))
                home.draw(Canvas(room), pack, scene, false, false)
                overlay.eraseColor(Color.TRANSPARENT)
                desktop.draw(Canvas(overlay), pack, size, elapsed, false, false, action)
                if (action == CareSceneAction.REST) {
                    assertTrue((0 until window).all { overlay.getPixel(it, window - 1) ushr 24 == 0 })
                    assertTrue((0 until room.width).all { room.getPixel(it, room.height - 1) == room.getPixel(0, 0) })
                }
                val x = (index % 3) * 400f
                val y = (index / 3) * (320f + window)
                canvas.drawBitmap(room, x, y, null)
                canvas.drawBitmap(overlay, x + (400 - window) * .5f, y + 320f, null)
            }
            sheet.save("care-${stage.id}")
        }
    }

    @Test fun evolutionKeepsLookAcrossStagesAndOwnsItsSprites() = review {
        select(true)
        CorgiExplorer.restore(context)
        val sprites = EvolutionSpritesLoader.load(context, pet)
        try {
            assertEquals(496, sprites.baby.width)
            assertEquals(408, sprites.adult.width)
            val view = EvolutionCutsceneView(context, EvolutionCopy.create(context, "Corgi"))
            view.layout(0, 0, 540, 960)
            view.setSprites(sprites.baby, sprites.adult)
            EvolutionCutsceneView::class.java.getDeclaredField("elapsedBeforeMs").apply {
                isAccessible = true
                setLong(view, 900L)
            }
            tile(540, 960).also { view.draw(Canvas(it)) }.save("evolution-baby")
            view.showFinalFrame()
            tile(540, 960).also { view.draw(Canvas(it)) }.save("evolution-adult")
        } finally {
            sprites.baby.recycle()
            sprites.adult.recycle()
        }
        val room = HomeSceneView(context)
        try {
            for (stage in listOf(PetStage.BABY, PetStage.ADULT)) {
                room.loadPet(pet, stage)
                assertNotNull(room.explorerPortrait)
                assertTrue(CorgiExplorer.equipped(pet))
            }
        } finally {
            room.releasePet()
        }
    }
}
