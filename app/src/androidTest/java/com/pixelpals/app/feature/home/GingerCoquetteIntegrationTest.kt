package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.HardwareRenderer
import android.graphics.RenderNode
import android.graphics.PixelFormat
import android.media.ImageReader
import android.os.SystemClock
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
import com.pixelpals.app.core.visuals.GingerCoquette
import com.pixelpals.app.database.CompanionHomeEntity
import com.pixelpals.app.feature.care.CarePoseLoader
import com.pixelpals.app.feature.care.CareSceneRenderer
import com.pixelpals.app.feature.care.SpeciesCareRenderer
import com.pixelpals.app.feature.care.PetCare3dPreview
import com.pixelpals.app.feature.evolution.EvolutionCopy
import com.pixelpals.app.feature.evolution.EvolutionCutsceneView
import com.pixelpals.app.feature.evolution.EvolutionSpritesLoader
import com.pixelpals.app.feature.overlay.behavior.BaseBehavior
import com.pixelpals.app.feature.overlay.behavior.GingerBehavior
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
class GingerCoquetteIntegrationTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val selection = IsolatedHomeContext(context)
    private val pet = PetType.GINGER
    private val folder = File(context.filesDir, "coquette")
    private val dark = Color.rgb(38, 38, 58)

    private fun tile(w: Int, h: Int) = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    private fun Bitmap.save(name: String) {
        folder.mkdirs()
        File(folder, "$name.png").outputStream().use { assertTrue(compress(Bitmap.CompressFormat.PNG, 100, it)) }
    }

    private suspend fun select(enabled: Boolean) = withContext(Dispatchers.IO) {
        GingerCoquette.saveSelection(selection, enabled)
    }

    private fun review(block: suspend () -> Unit): Unit = runBlocking {
        try {
            select(false)
            withContext(Dispatchers.Main) { block() }
        } finally {
            GingerCoquette.restore(context)
            selection.clearPreferences()
        }
    }

    @Test fun previewsKeepTheHomeCameraAndShareCellsWhenEquippedLater() = review {
        for (stage in PetStage.entries) {
            val original = checkNotNull(HomeLocomotion.fittingFrames(context, pet, stage, false))
            val home = HomeLocomotion.load(context, pet, stage, coquetteEnabled = false)
            val sheet = HomeLocomotion::class.java.getDeclaredField("sprites").apply { isAccessible = true }
                .get(home) as HomeSpriteFrames
            val target = android.graphics.RectF(0f, 0f, 360f, 360f)
            val paint = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)
            val frames = if (stage == PetStage.BABY) listOf(0, 4, 5, 6, 7, 18) else GingerCoquette.previewFrames
            fun source(sprites: HomeSpriteFrames, index: Int): Bitmap {
                val frame = (HomeSpriteFrames::class.java.getDeclaredField("frames").apply { isAccessible = true }
                    .get(sprites) as List<*>)[index]!!
                fun read(key: String) = frame.javaClass.getDeclaredField(key).apply { isAccessible = true }.get(frame)
                val cell = read("cell") as android.graphics.Rect
                return Bitmap.createBitmap(read("bitmap") as Bitmap, cell.left, cell.top, cell.width(), cell.height())
            }
            for (frame in frames) {
                val index = GingerCoquette.previewIndex(frame)
                assertTrue("$stage source $frame", source(sheet, frame).sameAs(source(original, index)))
                val homeBounds = android.graphics.RectF().also { sheet.bounds(target, frame, it) }
                val previewBounds = android.graphics.RectF().also { original.bounds(target, index, it) }
                assertEquals("$stage camera $frame", homeBounds, previewBounds)
                val a = tile(360, 360)
                val b = tile(360, 360)
                sheet.draw(Canvas(a), paint, target, frame)
                original.draw(Canvas(b), paint, target, index)
                // Bilinear sampling can round differently at a nonzero atlas origin.
                fun bytes(image: Bitmap) = java.nio.ByteBuffer.allocate(image.byteCount)
                    .also { image.copyPixelsToBuffer(it) }.array()
                val left = bytes(a)
                val right = bytes(b)
                val error = left.indices.sumOf { kotlin.math.abs((left[it].toInt() and 255) - (right[it].toInt() and 255)) }
                val energy = left.sumOf { it.toInt() and 255 }
                assertTrue("$stage original $frame error=$error total=$energy", energy > 0 && error * 1000L <= energy)
                a.recycle()
                b.recycle()
            }
            val preview = checkNotNull(GingerCoquette.preview(context.assets, stage))
            val art = checkNotNull(GingerCoquette.load(context.assets, stage))
            GingerCoquette.previewFrames.forEachIndexed { index, frame -> assertSame(preview[index], art.motion[frame]) }
        }
    }

    @Test fun changingLookPreservesMotionAndRestoresOriginalOnBothSurfaces() = review {
        for (stage in PetStage.entries) {
            val view = HomeSceneView(context).apply {
                layout(0, 0, 1000, 760)
                reviewSeed = 42
                reviewHour = 14
                home = CompanionHomeEntity("ginger")
            }
            try {
                view.loadPet(pet, stage)
                view.advanceScene(50)
                val motion = HomeSceneView::class.java.getDeclaredField("motion").apply { isAccessible = true }
                val actor = motion.get(view) as CompanionMotion
                val baseDuration = actor.turnDurationSeconds
                val before = tile(1000, 760).also { view.draw(Canvas(it)) }
                val plain = desktop(stage, null)
                assertFalse(view.switchCoquette(true) { false })
                assertFalse(GingerCoquette.equipped(pet))
                select(true)
                assertTrue(view.switchCoquette(true) { true })
                assertSame(actor, motion.get(view))
                assertEquals(.50f, actor.turnDurationSeconds, .001f)
                assertFalse(GingerCoquette.equipped(PetType.CORGI))
                val art = withContext(Dispatchers.IO) { checkNotNull(GingerCoquette.load(context.assets, stage)) }
                assertSame(art, view.coquetteArt)
                val preview = checkNotNull(GingerCoquette.preview(context.assets, stage))
                assertEquals(8, preview.size)
                assertEquals(1_843_200, preview.distinct().sumOf { it.allocationByteCount })
                for (frame in listOf(0, 4, 5, 6, 7, 18, 22, 23)) {
                    assertSame(art.motion[frame], preview[GingerCoquette.previewIndex(frame)])
                }
                val dressed = tile(1000, 760).also { view.draw(Canvas(it)) }
                assertFalse(before.sameAs(dressed))
                dressed.save("home-${stage.id}")
                val overlay = desktop(stage, art.motion.first())
                assertFalse(plain.sameAs(overlay))
                overlay.save("desktop-${stage.id}")
                select(false)
                assertTrue(view.switchCoquette(false) { true })
                assertNull(view.coquetteArt)
                assertEquals(baseDuration, actor.turnDurationSeconds, .001f)
                assertSame(actor, motion.get(view))
                assertTrue(before.sameAs(tile(1000, 760).also { view.draw(Canvas(it)) }))
                assertTrue(plain.sameAs(desktop(stage, null)))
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
        val behavior = GingerBehavior(bridge, SeededPetRandom(8))
        try {
            val loading = BaseBehavior::class.java.getDeclaredField("isLoading").apply { isAccessible = true }
            withTimeout(10000) { while (loading.getBoolean(behavior)) delay(16) }
            val sheet = BaseBehavior::class.java.getDeclaredField("spriteSheetBitmap").apply { isAccessible = true }
            if (expected != null) {
                assertSame(expected, sheet.get(behavior))
                assertSame(behavior.coquetteArt, GingerCoquette.load(context.assets, stage))
            } else assertNull(behavior.coquetteArt)
            val result = tile(width * 4, width)
            val canvas = Canvas(result)
            val cell = tile(width, width)
            listOf(0, 10, 18, 6).forEachIndexed { index, frame ->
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
                    val art = withContext(Dispatchers.IO) { checkNotNull(GingerCoquette.load(context.assets, stage)) }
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
                    assertSame(art, (source.get(controller) as HomeLocomotion).coquette)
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
        val actor = GingerBehavior(bridge, SeededPetRandom(8))
        try {
            withTimeout(10000) { while (actor.coquetteArt == null) delay(16) }
            return checkNotNull(actor.careBaselineOffsetY)
        } finally {
            actor.destroy()
        }
    }

    // Filtering against a row at y=0 vs. y=768 may round a channel differently.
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
        assertTrue("$label $changed pixels, total absolute difference $distance", changed <= 5 && distance < 500)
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
                scene.advance(scene.timing.durationMs - elapsed)
                full.eraseColor(0)
                overlay.eraseColor(0)
                desktop.draw(Canvas(full), pack, scene, false, false, desktopSize = size, desktopBaselineOffsetY = baseline)
                desktop.draw(Canvas(overlay), row, scene, false, false, desktopSize = size, desktopBaselineOffsetY = baseline)
                compareRows(full, overlay, "$stage recovery $action")
                row.bitmap.recycle()
            }
            sheet.save("care-${stage.id}")
        }
    }

    @Test fun evolutionKeepsLookAcrossStagesAndOwnsItsSprites() = review {
        select(true)
        GingerCoquette.restore(selection)
        val sprites = EvolutionSpritesLoader.load(context, pet)
        try {
            assertEquals(500, sprites.baby.width)
            assertEquals(384, sprites.adult.width)
            val view = EvolutionCutsceneView(context, EvolutionCopy.create(context, "Ginger"))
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
                assertNotNull(room.coquetteArt)
                assertTrue(GingerCoquette.equipped(pet))
            }
        } finally {
            room.releasePet()
        }
    }

    @Test fun climbingAndPlayingKeepTheSameDress() = review {
        select(true)
        for (stage in PetStage.entries) {
            val view = HomeSceneView(context).apply {
                layout(0, 0, 1000, 760)
                reviewSeed = 17
                reviewHour = 14
                home = CompanionHomeEntity("ginger")
                placements = listOf(com.pixelpals.app.database.HomeDecorationEntity("ginger", "yarn", 3, 2))
            }
            try {
                view.loadPet(pet, stage)
                val look = checkNotNull(view.coquetteArt)
                val yarn = checkNotNull(com.pixelpals.app.feature.care.GingerYarnArt.load(context, stage))
                assertSame(look, yarn.locomotion.coquette)
                val sheet = tile(1500, 1520)
                val canvas = Canvas(sheet)
                var index = 0
                fun capture() {
                    assertSame(look, view.coquetteArt)
                    canvas.save()
                    canvas.translate(index % 3 * 500f, index / 3 * 380f)
                    canvas.scale(.5f, .5f)
                    canvas.clipRect(0, 0, 1000, 760)
                    view.draw(canvas)
                    canvas.restore()
                    index++
                }
                view.exploreTree()
                val visit = checkNotNull(view.treeVisit)
                val seen = mutableSetOf<GingerTreeVisit.Phase>()
                val phases = setOf(GingerTreeVisit.Phase.ASCEND_LOW, GingerTreeVisit.Phase.LAND_MID,
                    GingerTreeVisit.Phase.ASCEND_TOP, GingerTreeVisit.Phase.PERCH,
                    GingerTreeVisit.Phase.DESCEND, GingerTreeVisit.Phase.LAND_FLOOR)
                for (tick in 0..1500) {
                    if (visit.phase == GingerTreeVisit.Phase.DONE) break
                    view.advanceScene(32)
                    val at = if (visit.phase == GingerTreeVisit.Phase.PERCH) 1.25f else .15f
                    if (visit.phase in phases && visit.elapsed >= at && seen.add(visit.phase)) capture()
                }
                assertEquals(phases, seen)
                assertEquals(GingerTreeVisit.Phase.DONE, visit.phase)
                assertTrue(view.playWithToy("yarn"))
                val hits = mutableSetOf<GingerYarnPlay.Phase>()
                for (tick in 0..1800) {
                    view.advanceScene(24)
                    val phase = view.yarnPlayPhase
                    if (phase == null && hits.isNotEmpty()) break
                    if (phase != null && phase != GingerYarnPlay.Phase.DONE && hits.add(phase)) capture()
                }
                assertEquals(GingerYarnPlay.Phase.entries.toSet() - GingerYarnPlay.Phase.DONE, hits)
                assertNull(view.yarnPlayPhase)
                sheet.save("tree-yarn-${stage.id}")
                sheet.recycle()
                val strip = tile(1280, 320)
                val screen = Canvas(strip)
                screen.drawColor(dark)
                val paint = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)
                val actor = CompanionMotion()
                listOf("blink", "yawn", "groom", "tail").forEachIndexed { n, clip ->
                    val left = n * 320f
                    yarn.locomotion.draw(screen, paint, android.graphics.RectF(left, 0f, left + 320f, 320f),
                        actor, false, clip, if (clip == "yawn") .94f else .42f)
                }
                strip.save("gestures-${stage.id}")
            } finally {
                view.releasePet()
            }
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
                    val art = checkNotNull(home.coquetteArt)
                    val side = PetArtworkScale.overlayWindowSize(pet, 240, stage)
                    desktop.layout(0, 0, side, side)
                    val image = tile(1000, 760)
                    val canvas = Canvas(image)
                    desktop.draw(canvas)
                    val actor = desktop.awaitInstinctActor()
                    assertSame(art, actor.coquetteArt)
                    val bytes = (art.motion + art.face + art.portrait).distinct().sumOf { it.allocationByteCount }
                    assertTrue(bytes < 7 * 1024 * 1024)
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

    @Test fun frontBowStaysOnTheSameSideWhenTurningInEitherDirection() = review {
        select(true)
        for (stage in PetStage.entries) {
            val art = HomeLocomotion.load(context, pet, stage)
            val sheet = tile(1200, 480)
            val canvas = Canvas(sheet)
            canvas.drawColor(dark)
            val paint = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)
            val target = android.graphics.RectF(0f, 0f, 240f, 240f)
            for ((row, left) in listOf(false, true).withIndex()) {
                val actor = CompanionMotion(turnDurationSeconds = art.turnDurationSeconds,
                    turnCommitSeconds = art.turnCommitSeconds, gingerPostures = true)
                actor.finishExcursion(left)
                actor.context = CompanionIntentContext(hasToy = true)
                actor.beginIntent(CompanionIntent.PLAY)
                fun tick(dt: Float) = actor.advance(dt, if (left) 860f else 140f, 650f, 1f, 0, toyFacesLeft = !left)
                tick(0f)
                repeat(5) { index ->
                    tick(if (index == 0) .05f else .10f)
                    assertTrue(actor.isTurning)
                    canvas.save()
                    canvas.translate(index * 240f, row * 240f)
                    if (actor.turnFromFacingLeft) canvas.scale(-1f, 1f, 120f, 240f)
                    art.draw(canvas, paint, target, actor, false)
                    canvas.restore()
                }
                tick(.06f)
                assertFalse(actor.isTurning)
                assertEquals(!left, actor.isFacingLeft)
            }
            val front = Bitmap.createBitmap(sheet, 480, 0, 240, 240)
            assertTrue(front.sameAs(Bitmap.createBitmap(sheet, 480, 240, 240, 240)))
            assertFalse(front.sameAs(Bitmap.createBitmap(sheet, 240, 0, 240, 240)))
            sheet.save("turn-"+stage.id)
        }
    }

    @androidx.test.filters.SdkSuppress(minSdkVersion = 29)
    @Test fun hardwareHostsAndDesktopYarn() = review {
        select(true)
        folder.mkdirs()
        val csv = File(folder, "hardware.csv")
        csv.writeText("stage,profile,pssKiB,graphicsKiB\n")
        val isolated = IsolatedHomeContext(context)
        try {
            SurfaceQA(1536, 768).use { surface ->
                for (stage in PetStage.entries) {
                    val home = HomeSceneView(context).apply {
                        layout(0, 0, 1000, 760)
                        reviewSeed = 17
                        reviewHour = 14
                        this.home = CompanionHomeEntity("ginger")
                    }
                    val size = 300
                    val side = PetArtworkScale.overlayWindowSize(pet, size, stage)
                    val desktop = isolated.replayDesktop(pet, stage, size)
                    try {
                        home.loadPet(pet, stage)
                        desktop.layout(0, 0, side, side)
                        desktop.draw(Canvas(tile(side, side)))
                        val actor = desktop.awaitInstinctActor()
                        assertSame(home.coquetteArt, actor.coquetteArt)
                        val yarn = checkNotNull(com.pixelpals.app.feature.care.GingerYarnArt.load(context, stage))
                        assertSame(actor.coquetteArt, yarn.locomotion.coquette)
                        val play = GingerYarnPlay(500f, 600f, 660f, kotlin.random.Random(42), kitten = stage == PetStage.BABY)
                        val paint = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)
                        val clock = CompanionMotion()
                        val height = size * PetArtworkScale.speciesSize(pet, stage)
                        suspend fun frame(label: String, withYarn: Boolean) {
                            val image = surface.render { canvas ->
                                canvas.drawColor(dark)
                                canvas.save()
                                canvas.clipRect(0, 0, 1000, 760)
                                home.draw(canvas)
                                canvas.restore()
                                canvas.save()
                                canvas.translate(1268f - side / 2f, 0f)
                                canvas.clipRect(0, 0, side, side)
                                desktop.draw(canvas)
                                canvas.restore()
                                if (withYarn) {
                                    val scale = height / GingerYarnPlay.PET_HEIGHT
                                    val x = 1190f
                                    val y = 677f
                                    yarn.drawPet(canvas, clock, x, y, height, play, paint)
                                    yarn.drawBall(canvas, x + (play.ballX - play.x) * scale,
                                        y - play.ballLift * scale, height * .32f, 0f, paint)
                                }
                            }
                            if (label == "yarn") image.save("hardware-${stage.id}")
                            image.recycle()
                            System.gc()
                            delay(200)
                            val info = android.os.Debug.MemoryInfo()
                            android.os.Debug.getMemoryInfo(info)
                            val graphics = info.getMemoryStat("summary.graphics")
                            csv.appendText("${stage.id},$label,${info.totalPss},$graphics\n")
                        }
                        frame("first", false)
                        home.exploreTree()
                        repeat(300) {
                            if (home.treeVisit?.phase != GingerTreeVisit.Phase.PERCH) home.advanceScene(40)
                        }
                        check(home.treeVisit?.phase == GingerTreeVisit.Phase.PERCH)
                        repeat(40) {
                            if (play.phase != GingerYarnPlay.Phase.LAND_HIT) play.advance(.032f)
                        }
                        check(play.phase == GingerYarnPlay.Phase.LAND_HIT)
                        frame("yarn", true)
                        frame("after", false)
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

@android.annotation.TargetApi(29)
private class SurfaceQA(private val width: Int, private val height: Int): AutoCloseable {
    private val reader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 3)
    private val packed by lazy { java.nio.ByteBuffer.allocate(width * height * 4) }
    private fun renderer() = HardwareRenderer().apply {
        setSurface(reader.surface)
        isOpaque = true
    }
    private var renderer = renderer()
    fun render(draw: (Canvas) -> Unit): Bitmap {
        val node = RenderNode("coquette")
        node.setPosition(0, 0, width, height)
        val canvas = node.beginRecording()
        check(canvas.isHardwareAccelerated)
        try { draw(canvas) } finally { node.endRecording() }
        repeat(3) { attempt ->
            if (attempt != 0) {
                renderer.destroy()
                renderer = renderer()
            }
            renderer.start()
            renderer.setContentRoot(node)
            val result = renderer.createRenderRequest().setVsyncTime(System.nanoTime()).setWaitForPresent(true).syncAndDraw()
            val deadline = SystemClock.elapsedRealtime() + 250
            do {
                reader.acquireNextImage()?.use {
                    val plane = it.planes.first()
                    val stride = width * 4
                    check(plane.pixelStride == 4 && plane.rowStride >= stride)
                    val src = plane.buffer
                    val pixels = if (plane.rowStride == stride) src else {
                        packed.clear()
                        repeat(height) { y ->
                            val offset = y * plane.rowStride
                            src.limit(offset + stride).position(offset)
                            packed.put(src)
                        }
                        packed.rewind()
                        packed
                    }
                    return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
                        copyPixelsFromBuffer(pixels)
                    }
                }
                SystemClock.sleep(4)
            } while (SystemClock.elapsedRealtime() < deadline)
            check(attempt < 2) { "HWUI result=$result enabled=${HardwareRenderer.isDrawingEnabled()}" }
        }
        error("No image")
    }
    override fun close() {
        renderer.destroy()
        reader.close()
    }
}
