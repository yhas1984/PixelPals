package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.RenderNode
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
import com.pixelpals.app.core.visuals.LumiAstral
import com.pixelpals.app.database.CompanionHomeEntity
import com.pixelpals.app.feature.care.CarePoseLoader
import com.pixelpals.app.feature.care.CareSceneRenderer
import com.pixelpals.app.feature.care.SpeciesCareRenderer
import com.pixelpals.app.feature.care.PetCare3dPreview
import com.pixelpals.app.feature.evolution.EvolutionCopy
import com.pixelpals.app.feature.evolution.EvolutionCutsceneView
import com.pixelpals.app.feature.evolution.EvolutionSpritesLoader
import com.pixelpals.app.feature.overlay.behavior.BaseBehavior
import com.pixelpals.app.feature.overlay.behavior.LumiBehavior
import com.pixelpals.app.feature.overlay.behavior.TestPetBridge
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
class LumiAstralIntegrationTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val selection = IsolatedHomeContext(context)
    private val pet = PetType.LUMI
    private val folder = File(context.filesDir, "astral")
    private val dark = Color.rgb(38, 38, 58)

    private fun tile(w: Int, h: Int) = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    private fun Bitmap.save(name: String) {
        folder.mkdirs()
        File(folder, "$name.png").outputStream().use { assertTrue(compress(Bitmap.CompressFormat.PNG, 100, it)) }
    }

    private suspend fun select(enabled: Boolean) = withContext(Dispatchers.IO) {
        LumiAstral.saveSelection(selection, enabled)
    }

    private fun review(block: suspend () -> Unit): Unit = runBlocking {
        try {
            select(false)
            withContext(Dispatchers.Main) { block() }
        } finally {
            LumiAstral.restore(context)
            selection.clearPreferences()
        }
    }

    @Test fun changingLookPreservesMotionAndRestoresOriginalOnBothSurfaces() = review {
        for (stage in PetStage.entries) {
            val view = HomeSceneView(context).apply {
                layout(0, 0, 1000, 760)
                reviewSeed = 42
                reviewHour = 14
                home = CompanionHomeEntity("lumi")
            }
            try {
                view.loadPet(pet, stage)
                view.advanceScene(50)
                val motion = HomeSceneView::class.java.getDeclaredField("motion").apply { isAccessible = true }
                val actor = motion.get(view) as CompanionMotion
                val baseDuration = actor.turnDurationSeconds
                val before = tile(1000, 760).also { view.draw(Canvas(it)) }
                val plain = desktop(stage, null)
                assertFalse(view.switchAstral(true) { false })
                assertFalse(LumiAstral.equipped(pet))
                select(true)
                assertTrue(view.switchAstral(true) { true })
                assertSame(actor, motion.get(view))
                assertEquals(baseDuration, actor.turnDurationSeconds, .001f)
                assertFalse(LumiAstral.equipped(PetType.CORGI))
                val art = withContext(Dispatchers.IO) { checkNotNull(LumiAstral.load(context.assets, stage)) }
                assertSame(art, view.astralArt)
                assertEquals(40, art.motion.distinct().size)
                assertSame(art.motion[12], art.motion[15])
                assertSame(art.motion[13], art.motion[42])
                assertSame(art.motion[34], art.motion[35])
                assertNull(art.orbs[14])
                val dressed = tile(1000, 760).also { view.draw(Canvas(it)) }
                assertFalse(before.sameAs(dressed))
                dressed.save("home-${stage.id}")
                val overlay = desktop(stage, art.motion.first())
                assertFalse(plain.sameAs(overlay))
                overlay.save("desktop-${stage.id}")
                select(false)
                assertTrue(view.switchAstral(false) { true })
                assertNull(view.astralArt)
                assertEquals(baseDuration, actor.turnDurationSeconds, .001f)
                assertSame(actor, motion.get(view))
                assertTrue(before.sameAs(tile(1000, 760).also { view.draw(Canvas(it)) }))
                assertTrue(plain.sameAs(desktop(stage, null)))
            } finally {
                view.releasePet()
            }
        }
    }

    @Test fun changingLookDoesNotRecycleAnOriginalStillOnScreen() = review {
        val loading = BaseBehavior::class.java.getDeclaredField("isLoading").apply { isAccessible = true }
        val sheet = BaseBehavior::class.java.getDeclaredField("spriteSheetBitmap").apply { isAccessible = true }
        for (stage in PetStage.entries) {
            val size = 200
            val width = PetArtworkScale.overlayWindowSize(pet, size, stage)
            suspend fun createActor(): LumiBehavior {
                val bridge = TestPetBridge(context, pet, size, PetArtworkScale.forPet(pet, stage), pet, stage)
                bridge.layout(0, 0, width, width)
                val actor = LumiBehavior(bridge, SeededPetRandom(8))
                withTimeout(10000) { while (loading.getBoolean(actor)) delay(16) }
                return actor
            }
            select(false)
            val visible = createActor()
            try {
                val original = sheet.get(visible) as Bitmap
                val outgoing = createActor()
                try {
                    assertSame(original, sheet.get(outgoing))
                    select(true)
                    val dressed = createActor()
                    try {
                        assertNotNull(dressed.astralArt)
                    } finally {
                        dressed.destroy()
                    }
                } finally {
                    outgoing.destroy()
                }
                assertFalse("Shared original recycled for $stage", original.isRecycled)
                visible.onDraw(Canvas(tile(width, width)), width / 2f, width / 2f)
            } finally {
                visible.destroy()
            }
        }
    }

    private suspend fun desktop(stage: PetStage, expected: Bitmap?): Bitmap {
        val size = 200
        val width = PetArtworkScale.overlayWindowSize(pet, size, stage)
        val bridge = TestPetBridge(context, pet, size, PetArtworkScale.forPet(pet, stage), pet, stage)
        bridge.layout(0, 0, width, width)
        val behavior = LumiBehavior(bridge, SeededPetRandom(8))
        try {
            val loading = BaseBehavior::class.java.getDeclaredField("isLoading").apply { isAccessible = true }
            withTimeout(10000) { while (loading.getBoolean(behavior)) delay(16) }
            val sheet = BaseBehavior::class.java.getDeclaredField("spriteSheetBitmap").apply { isAccessible = true }
            if (expected != null) {
                assertSame(expected, sheet.get(behavior))
                assertSame(behavior.astralArt, LumiAstral.load(context.assets, stage))
            } else assertNull(behavior.astralArt)
            val result = tile(width * 4, width)
            val canvas = Canvas(result)
            val cell = tile(width, width)
            listOf(0, 10, 14, 38).forEachIndexed { index, frame ->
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
                    val art = withContext(Dispatchers.IO) { checkNotNull(LumiAstral.load(context.assets, stage)) }
                    val sheet = BaseBehavior::class.java.getDeclaredField("spriteSheetBitmap").apply { isAccessible = true }
                    assertSame(art.motion.first(), sheet.get(actor))
                    capture(0)
                    val sleep = PetView::class.java.getDeclaredField("scheduledSleepDelegate").apply { isAccessible = true }
                    val controller = (sleep.get(view) as Lazy<*>).value as ScheduledPetSleep
                    withTimeout(10000) {
                        while (!controller.update(.05f, true, restRequested = true)) delay(25)
                    }
                    repeat(95) { controller.update(.05f, true, restRequested = true) }
                    assertTrue(controller.settled)
                    val source = ScheduledPetSleep::class.java.getDeclaredField("art").apply { isAccessible = true }
                    assertSame(art, (source.get(controller) as HomeLocomotion).astral)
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

    private suspend fun careBaseline(stage: PetStage, size: Int, side: Int): Float {
        val bridge = TestPetBridge(context, pet, size, PetArtworkScale.forPet(pet, stage), pet, stage)
        bridge.layout(0, 0, side, side)
        val actor = LumiBehavior(bridge, SeededPetRandom(8))
        try {
            withTimeout(10000) { while (actor.astralArt == null) delay(16) }
            return checkNotNull(actor.careBaselineOffsetY)
        } finally {
            actor.destroy()
        }
    }

    // The same source is checked byte for byte. Filtering at a different atlas offset
    // can round a sample differently. Require mean error below 0.01 of 255 per channel.
    private fun compareRows(expected: Bitmap, actual: Bitmap, label: String) {
        if (expected.sameAs(actual)) return
        val width = actual.width
        val height = actual.height
        fun pixels(image: Bitmap) = IntArray(width * height).also { image.getPixels(it, 0, width, 0, 0, width, height) }
        val a = pixels(expected)
        val b = pixels(actual)
        var changed = 0
        var distance = 0L
        for (i in a.indices) {
            if (a[i] == b[i]) continue
            changed++
            for (shift in 0..24 step 8) {
                val x = a[i] ushr shift and 255
                val y = b[i] ushr shift and 255
                distance += kotlin.math.abs(x - y)
            }
        }
        File(folder, "differences.log").appendText("$label $changed $distance\n")
        assertTrue("$label $changed pixels, total absolute difference $distance", distance.toDouble() / (4 * width * height) < .01)
    }

    @Test fun allCareActionsUseTheEquippedStage() = review {
        select(true)
        folder.mkdirs()
        File(folder, "differences.log").writeText("")
        val props = PetCare3dPreview.load(context, pet)
        for (stage in PetStage.entries) {
            val pack = CarePoseLoader.load(context.assets, pet, stage)
            assertEquals(192, pack.cellSize)
            val home = CareSceneRenderer().apply { bloop3d = props }
            val desktop = SpeciesCareRenderer().apply { bloop3d = props }
            val size = 200
            val window = PetArtworkScale.overlayWindowSize(pet, size, stage)
            val baseline = careBaseline(stage, size, window)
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
                val row = CarePoseLoader.load(context.assets, pet, stage, action)
                assertEquals(192, row.cellSize)
                assertEquals(if (action == CareSceneAction.REST) 6 else 4, row.sourceFrames?.size)
                // Compare exact source pixels before the Android sampler rounds the transformed UVs.
                checkNotNull(row.sourceFrames).forEachIndexed { slot, frame ->
                    val columns = row.bitmap.width / 192
                    val source = Bitmap.createBitmap(pack.bitmap, frame % 4 * 192, frame / 4 * 192, 192, 192)
                    val cell = Bitmap.createBitmap(row.bitmap, slot % columns * 192, slot / columns * 192, 192, 192)
                    assertTrue("$stage $action C$frame pixels", source.sameAs(cell))
                    source.recycle()
                    cell.recycle()
                }
                assertEquals(pack.spec.anchors, row.spec.anchors)
                desktop.draw(Canvas(overlay), row, scene, false, false, desktopSize = size, desktopBaselineOffsetY = baseline)
                val full = tile(window, window)
                desktop.draw(Canvas(full), pack, scene, false, false, desktopSize = size, desktopBaselineOffsetY = baseline)
                compareRows(full, overlay, "$stage $action")
                if (action == CareSceneAction.REST) {
                    overlay.save("bed-"+stage.id)
                    assertTrue((0 until window).all { overlay.getPixel(it, window - 1) ushr 24 == 0 })
                    assertTrue((0 until room.width).all { room.getPixel(it, room.height - 1) == room.getPixel(0, 0) })
                }
                val x = (index % 3) * 400f
                val y = (index / 3) * (320f + window)
                canvas.drawBitmap(room, x, y, null)
                canvas.drawBitmap(overlay, x + (400 - window) * .5f, y + 320f, null)
                val steps = if (action == CareSceneAction.REST) listOf(82, 87, 92, 97, 100) else listOf(100)
                var last = elapsed
                for (percent in steps) {
                    val now = scene.timing.durationMs * percent / 100
                    scene.advance(now - last)
                    last = now
                    full.eraseColor(0)
                    overlay.eraseColor(0)
                    desktop.draw(Canvas(full), pack, scene, false, false, desktopSize = size, desktopBaselineOffsetY = baseline)
                    desktop.draw(Canvas(overlay), row, scene, false, false, desktopSize = size, desktopBaselineOffsetY = baseline)
                    compareRows(full, overlay, "$stage recovery $action $percent")
                }
                row.bitmap.recycle()
                full.recycle()
            }
            pack.bitmap.recycle()
            sheet.save("care-${stage.id}")
        }
    }

    @Test fun evolutionKeepsLookAcrossStagesAndOwnsItsSprites() = review {
        select(true)
        LumiAstral.restore(selection)
        val sprites = EvolutionSpritesLoader.load(context, pet)
        try {
            assertEquals(500, sprites.baby.width)
            assertEquals(384, sprites.adult.width)
            val view = EvolutionCutsceneView(context, EvolutionCopy.create(context, "Lumi"))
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
                assertNotNull(room.astralArt)
                assertTrue(LumiAstral.equipped(pet))
            }
        } finally {
            room.releasePet()
        }
    }

    @Test fun sharedBitmapBudgetInBothHosts() = review {
        select(true)
        folder.mkdirs()
        val csv = File(folder, "memory.csv")
        csv.writeText("stage,profile,lookBytes,extraCareBytes,pssKiB,graphicsKiB\n")
        val isolated = IsolatedHomeContext(context)
        try {
            for (stage in PetStage.entries) {
                val home = HomeSceneView(context).apply { layout(0, 0, 1000, 760) }
                val desktop = isolated.replayDesktop(pet, stage, 240)
                try {
                    home.loadPet(pet, stage)
                    val art = checkNotNull(home.astralArt)
                    val side = PetArtworkScale.overlayWindowSize(pet, 240, stage)
                    desktop.layout(0, 0, side, side)
                    val image = tile(1000, 760)
                    val canvas = Canvas(image)
                    desktop.draw(canvas)
                    val actor = desktop.awaitInstinctActor()
                    assertSame(art, actor.astralArt)
                    val bytes = (art.motion + art.portrait).distinct().sumOf { it.allocationByteCount }
                    assertTrue(bytes < 8 * 1024 * 1024)
                    suspend fun record(label: String, extra: Int) {
                        home.draw(canvas)
                        desktop.draw(canvas)
                        System.gc()
                        delay(160)
                        val info = android.os.Debug.MemoryInfo()
                        android.os.Debug.getMemoryInfo(info)
                        val graphics = info.getMemoryStat("summary.graphics")
                        csv.appendText("${stage.id},$label,$bytes,$extra,${info.totalPss},$graphics\n")
                    }
                    record("home+desktop", 0)
                    val care = CarePoseLoader.load(context.assets, pet, stage)
                    record("homeCare", care.bitmap.allocationByteCount)
                    care.bitmap.recycle()
                    repeat(2) { pass ->
                        for (action in CareSceneAction.entries) {
                            val row = CarePoseLoader.load(context.assets, pet, stage, action)
                            assertTrue(row.bitmap.allocationByteCount <= 1152 * 1024)
                            record("desktop-$action-$pass", row.bitmap.allocationByteCount)
                            row.bitmap.recycle()
                        }
                    }
                    record("after", 0)
                    assertFalse(art.motion.any { it.isRecycled })
                    image.recycle()
                } finally {
                    desktop.releaseReplay()
                    home.releasePet()
                }
            }
        } finally {
            isolated.clearPreferences()
        }
    }

    @Test fun turnRestAndMagicKeepTheirOwnOrbCoordinates() = review {
        select(true)
        for (stage in PetStage.entries) {
            val sprites = HomeLocomotion.load(context, pet, stage)
            val art = checkNotNull(sprites.astral)
            val paint = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)
            val clock = CompanionMotion()
            val sheet = tile(1400, 840)
            sheet.eraseColor(dark)
            val canvas = Canvas(sheet)
            val box = android.graphics.RectF(0f, 0f, 280f, 280f)
            fun row(y: Int, name: String, times: List<Float>) {
                times.forEachIndexed { i, time ->
                    canvas.save()
                    canvas.translate(i * 280f, y * 280f)
                    sprites.draw(canvas, paint, box, clock, false, name, time, effectSeconds = time, bond = 80)
                    canvas.restore()
                }
            }
            row(0, "turn", listOf(.03f, .40f, .75f, 1.08f, 1.45f))
            row(1, "sleep", listOf(0f, 1.4f, 2f, 3f, 3.5f))
            row(2, "magic", listOf(.2f, .8f, 1.45f, 2.1f, 2.45f))
            sheet.save("sequence-${stage.id}")
            for ((i, orb) in art.orbs.withIndex()) {
                if (i == 14) continue
                val point = checkNotNull(orb)
                val cell = art.motion[i]
                assertTrue("$stage $i", cell.getPixel((point.u * cell.width).toInt(),
                    (point.v * cell.height).toInt()) ushr 24 > 128)
            }
        }
    }

    @Test fun hardwareTreeAndDesktopMagic() = review {
        select(true)
        folder.mkdirs()
        val csv = File(folder, "hardware.csv")
        csv.writeText("stage,profile,pssKiB,graphicsKiB\n")
        val isolated = IsolatedHomeContext(context)
        try {
            CompanionPreferences(isolated).apply {
                reducedMotion = false
                restSchedule = restSchedule.copy(enabled = false, followDoNotDisturb = false)
            }
            SurfaceQA(1536, 768).use { surface ->
                for (stage in PetStage.entries) {
                    val home = HomeSceneView(context).apply {
                        layout(0, 0, 1000, 760)
                        reviewSeed = 17
                        reviewHour = 14
                        this.home = CompanionHomeEntity("lumi")
                    }
                    val size = 300
                    val side = PetArtworkScale.overlayWindowSize(pet, size, stage)
                    val desktop = isolated.replayDesktop(pet, stage, size)
                    try {
                        home.loadPet(pet, stage)
                        desktop.layout(0, 0, side, side)
                        desktop.draw(Canvas(tile(side, side)))
                        val actor = desktop.awaitInstinctActor()
                        assertSame(home.astralArt, actor.astralArt)
                        assertNotNull(actor.astralArt)
                        desktop.layoutParams = WindowManager.LayoutParams().apply { width = side; height = side }
                        val behavior = actor as LumiBehavior
                        // A clip alone leaves Canvas.width at 1536. The star uses the physical viewport.
                        val window = RenderNode("desktop").apply { setPosition(0, 0, side, side) }
                        val update = PetView::class.java.getDeclaredMethod("update", Float::class.javaPrimitiveType)
                            .apply { isAccessible = true }
                        val sprites = HomeLocomotion.load(context, pet, stage)
                        val paint = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)
                        val clock = CompanionMotion()
                        val target = android.graphics.RectF(1100f, 388f, 1440f, 728f)
                        suspend fun frame(label: String, phase: Float? = null) {
                            val image = surface.render { canvas ->
                                canvas.drawColor(dark)
                                canvas.save()
                                canvas.clipRect(0, 0, 1000, 760)
                                home.draw(canvas)
                                canvas.restore()
                                canvas.save()
                                canvas.translate(1268f - side / 2f, 0f)
                                canvas.clipRect(0, 0, side, side)
                                val local = window.beginRecording()
                                try { desktop.draw(local) } finally { window.endRecording() }
                                canvas.drawRenderNode(window)
                                canvas.restore()
                                if (phase != null) {
                                    sprites.draw(canvas, paint, target, clock, false, "magic", phase,
                                        effectSeconds = phase, bond = 70)
                                }
                            }
                            if (label == "magic") {
                                image.save("hardware-${stage.id}")
                                val catchAction = com.pixelpals.app.R.id.desktopCatchStar
                                assertTrue(desktop.performAccessibilityAction(catchAction, null))
                                assertFalse(desktop.performAccessibilityAction(catchAction, null))
                                desktop.pauseAnimation()
                            }
                            image.recycle()
                            System.gc()
                            delay(200)
                            val info = android.os.Debug.MemoryInfo()
                            android.os.Debug.getMemoryInfo(info)
                            val graphics = info.getMemoryStat("summary.graphics")
                            csv.appendText("${stage.id},$label,${info.totalPss},$graphics\n")
                        }
                        frame("first")
                        assertTrue(home.useSignature())
                        repeat(450) {
                            val visit = home.signatureVisit
                            if (visit?.phase != SignatureVisit.Phase.ACTION || visit.progress < .45f) home.advanceScene(40)
                        }
                        assertEquals(SignatureVisit.Phase.ACTION, home.signatureVisit?.phase)
                        desktop.petStatus = com.pixelpals.app.status.PetStatusSnapshot("lumi", 91, 80, 74, 80, 35,
                            com.pixelpals.app.status.PetMood.HAPPY, 1, 10, com.pixelpals.app.status.CareAction.PLAY, 1)
                        desktop.resumeAnimation()
                        desktop.hideBubble()
                        behavior.onContextPose(ContextPose.MAGIC)
                        repeat(29) { update.invoke(desktop, .05f) }
                        assertTrue(behavior.isCasting)
                        assertEquals(38, desktop.currentFrame)
                        frame("magic", 1.45f)
                        repeat(350) { if (home.signatureVisit != null) home.advanceScene(40) }
                        assertNull(home.signatureVisit)
                        repeat(30) { update.invoke(desktop, .05f) }
                        assertFalse(behavior.isCasting)
                        frame("after")
                    } finally {
                        desktop.releaseReplay()
                        home.releasePet()
                    }
                }
            }
        } finally {
            isolated.clearPreferences()
        }
    }
}
