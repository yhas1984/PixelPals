package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.view.MotionEvent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.LumiOrb
import com.pixelpals.app.core.visuals.PetMotionAtlas
import com.pixelpals.app.feature.overlay.behavior.PetAlphaHitMask
import com.pixelpals.app.feature.overlay.behavior.PetAtlasSpec
import org.json.JSONObject
import com.pixelpals.app.database.HomeDecorationEntity
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CompanionDetailTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun babyGingerMatteIsTransparentOnlyInTheFourReviewedGaps() {
        val path = "pets/ginger/baby/ginger_motion_v2.png"
        val poses = listOf(0, 1, 16, 18)
        val sheet = Bitmap.createBitmap(1280, 640, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        canvas.drawColor(0xff19191b.toInt())
        val brush = Paint(Paint.FILTER_BITMAP_FLAG)
        for (sample in listOf(1, 2)) {
            val raw = context.assets.open(path).use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })!!
            }
            val visible = requireNotNull(PetMotionAtlas.decode(context.assets, path, sample))
            val size = 384 / sample
            val before = IntArray(size * size)
            val after = IntArray(size * size)
            try {
                if (sample == 1) {
                    val spec = context.assets.open(path.replace(".png", ".json")).bufferedReader().use {
                        PetAtlasSpec.fromJson(JSONObject(it.readText()))
                    }
                    val mask = PetAlphaHitMask.fromBitmap(visible, spec)
                    assertFalse(mask.isOpaque(0, 258, 251))
                    assertFalse(mask.isOpaque(1, 228, 261))
                    assertFalse(mask.isOpaque(16, 235, 250))
                    assertFalse(mask.isOpaque(18, 236, 200))
                    assertTrue(mask.isOpaque(0, 150, 156)) // eye
                    assertTrue(mask.isOpaque(1, 233, 250)) // whisker
                    assertTrue(mask.isOpaque(0, 278, 257)) // cream tail
                    assertTrue(mask.isOpaque(16, 257, 246))
                }
                for (frame in 0..18) {
                    val x = frame % 4 * size
                    val y = frame / 4 * size
                    raw.getPixels(before, 0, size, x, y, size, size)
                    visible.getPixels(after, 0, size, x, y, size, size)
                    val column = poses.indexOf(frame)
                    if (column < 0) {
                        assertArrayEquals(before, after)
                        continue
                    }
                    var removed = 0
                    for (i in before.indices) {
                        if (before[i] == after[i]) continue
                        val localX = (i % size) * sample
                        val localY = (i / size) * sample
                        assertTrue("Unexpected change at $frame $localX,$localY",
                            if (frame == 18) localX in 186..268 && localY in 142..230
                            else localX in 216..300 && localY in 224..278)
                        assertTrue(Color.alpha(after[i]) <= Color.alpha(before[i]))
                        if (Color.alpha(after[i]) == 0) removed++
                    }
                    assertTrue("Missing correction for $frame at $sample", removed * sample * sample > 100)
                    if (sample == 1) {
                        for ((row, atlas) in listOf(raw, visible).withIndex()) {
                            val target = Rect(0, 0, 320, 320).apply { offset(column * 320, row * 320) }
                            canvas.drawBitmap(atlas, Rect(x, y, x + size, y + size), target, brush)
                        }
                    }
                }
            } finally {
                raw.recycle()
                visible.recycle()
            }
        }
        save(sheet, "ginger-matte.png")
        sheet.recycle()
    }

    @Test fun gingerStaysPlantedAndStillWithReducedMotion(): Unit = runBlocking {
        val sheet = Bitmap.createBitmap(1500, 1200, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        canvas.drawColor(0xff242333.toInt())
        val brush = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        // Match the native decoded cell exactly to isolate joint movement from filtering.
        val width = 192f / .7f
        val bottom = 265f + width * .04f
        val target = RectF(150f - width / 2f, bottom - width, 150f + width / 2f, bottom)
        val motion = CompanionMotion(gingerPostures = true)
        fun floor(tile: Bitmap): Int = (299 downTo 0).first { y ->
            (100..200).any { x -> Color.alpha(tile.getPixel(x, y)) > 128 }
        }
        try {
            for ((row, stage) in PetStage.entries.withIndex()) {
                val bank = HomeLocomotion.load(context, PetType.GINGER, stage)
                val seated = Bitmap.createBitmap(300, 300, Bitmap.Config.ARGB_8888)
                val tile = Bitmap.createBitmap(300, 300, Bitmap.Config.ARGB_8888)
                try {
                    bank.draw(Canvas(seated), brush, target, motion, false)
                    for ((offset, clip) in listOf("tail", "yawn").withIndex()) {
                        val duration = bank.clipDurationSeconds(clip)
                        assertTrue(duration > 1f)
                        for (column in 0..4) {
                            tile.eraseColor(Color.TRANSPARENT)
                            bank.draw(Canvas(tile), brush, target, motion, false, clip, duration * column / 4f)
                            canvas.drawBitmap(tile, column * 300f, (2 * row + offset) * 300f, brush)
                            assertEquals("$stage $clip $column", column == 0 || column == 4, seated.sameAs(tile))
                            assertEquals(floor(seated).toDouble(), floor(tile).toDouble(), 2.0)
                            if (clip == "tail") {
                                for (y in 0..299) for (x in 128..299) {
                                    assertEquals(seated.getPixel(x, y), tile.getPixel(x, y))
                                }
                            }
                        }
                        tile.eraseColor(Color.TRANSPARENT)
                        bank.draw(Canvas(tile), brush, target, motion, true, clip, duration / 2f)
                        assertTrue(seated.sameAs(tile))
                    }
                } finally {
                    seated.recycle()
                    tile.recycle()
                }
            }
        } finally {
            save(sheet, "ginger-gestures.png")
            sheet.recycle()
        }
    }

    @Test fun adultLumiHasClearGapsDuringGreetingAndMagicOnBothSurfaces() {
        val path = "pets/lumi/lumi_motion_v2.png"
        val spec = context.assets.open(path.replace(".png", ".json")).bufferedReader().use {
            PetAtlasSpec.fromJson(JSONObject(it.readText()))
        }
        val frames = listOf(24, 25, 26, 27, 36, 37, 38, 39)
        for (sample in 1..2) {
            val raw = context.assets.open(path).use {
                requireNotNull(BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }))
            }
            val atlas = requireNotNull(PetMotionAtlas.decode(context.assets, path, sample))
            val size = spec.frameWidth / sample
            val sheet = Bitmap.createBitmap(4 * size, 2 * size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(sheet)
            canvas.drawColor(0xff272538.toInt())
            try {
                val mask = if (sample == 1) PetAlphaHitMask.fromBitmap(atlas, spec) else null
                val before = IntArray(size * size)
                val after = IntArray(size * size)
                for (frame in 0 until spec.frameCount) {
                    val x = frame % spec.columns * size
                    val y = frame / spec.columns * size
                    raw.getPixels(before, 0, size, x, y, size, size)
                    atlas.getPixels(after, 0, size, x, y, size, size)
                    val tile = frames.indexOf(frame)
                    if (tile < 0) {
                        assertArrayEquals("Unexpected edit in frame $frame", before, after)
                        continue
                    }
                    fun checkPoint(px: Int, py: Int, solid: Boolean) {
                        val i = py / sample * size + px / sample
                        val label = "frame $frame at $px,$py sample $sample"
                        if (solid) {
                            assertTrue(label, Color.alpha(after[i]) > 200)
                            assertEquals(label, before[i], after[i])
                        } else assertEquals(label, 0, Color.alpha(after[i]))
                        if (mask != null) assertEquals(label, solid, mask.isOpaque(frame, px, py))
                    }
                    if (frame in 24..27) {
                        checkPoint(194, 338, false)
                        if (frame == 26) checkPoint(180, 338, false) else {
                            checkPoint(146, 360, false)
                            checkPoint(172, 350, true)
                        }
                        checkPoint(126, 346, true)
                        checkPoint(274, 186, true)
                    } else {
                        checkPoint(230, 338, false)
                        if (frame == 37 || frame == 38) {
                            checkPoint(246, 262, false)
                            checkPoint(154, 364, false)
                            checkPoint(196, 364, false)
                        } else checkPoint(170, 346, false)
                        checkPoint(140, 354, true)
                        checkPoint(256, 352, true)
                        checkPoint(294, 148, true)
                    }
                    val left = tile % 4 * size
                    val top = tile / 4 * size
                    canvas.drawBitmap(atlas, Rect(x, y, x + size, y + size),
                        Rect(left, top, left + size, top + size), null)
                }
                save(sheet, "lumi-matte-$sample.png")
            } finally {
                sheet.recycle()
                atlas.recycle()
                raw.recycle()
            }
        }
    }

    @Test fun allLumiLandmarksHaveCyanOrbPixelsInTheActualAtlas() {
        for (stage in PetStage.entries) {
            val folder = if (stage == PetStage.BABY) "baby/" else ""
            val atlas = context.assets.open("pets/lumi/${folder}lumi_motion_v2.png").use { BitmapFactory.decodeStream(it)!! }
            try {
                for (index in 0 until 40) {
                    val orb = LumiOrb.at(stage, index)
                    val x = index % 8 * 384 + (orb.u * 384f).toInt()
                    val y = index / 8 * 384 + (orb.v * 384f).toInt()
                    var cyan = 0
                    for (dy in -18..18) for (dx in -18..18) {
                        val color = atlas.getPixel(x + dx, y + dy)
                        if (Color.alpha(color) > 150 && Color.green(color) - Color.red(color) > 90 &&
                            Color.blue(color) - Color.red(color) > 90) cyan++
                    }
                    assertTrue("$stage frame $index at $x $y has $cyan cyan pixels", cyan > 350)
                }
            } finally { atlas.recycle() }
        }
    }

    @Test fun chaseUsesLiveHitTargetAndReleasesOnInterruption(): Unit = runBlocking {
        val isolated = IsolatedHomeContext(context)
        val sheet = Bitmap.createBitmap(1000, 1200, Bitmap.Config.ARGB_8888)
        try {
            CompanionPreferences(isolated).reducedMotion = false
            withContext(Dispatchers.Main) {
                val canvas = Canvas(sheet)
                for ((col, stage) in PetStage.entries.withIndex()) {
                    val scene = HomeSceneView(isolated).apply { reviewSeed = 17; layout(0, 0, 1000, 760) }
                    val slot = HomeDecorationEntity("corgi", "ball", if (col == 0) 1 else 3, 2)
                    try {
                        scene.loadPet(PetType.CORGI, stage)
                        scene.placements = listOf(slot)
                        fun begin() {
                            scene.requestMotionReview(CompanionIntent.PLAY)
                            var remaining = 240
                            while (scene.ballPlay == null && remaining-- > 0) scene.advanceScene(50)
                            assertNotNull("No chase for $stage", scene.ballPlay)
                        }
                        begin()
                        val play = requireNotNull(scene.ballPlay)
                        var tapped: String? = null
                        scene.onObject = { tapped = it.id }
                        for ((row, fraction) in listOf(.04f, .12f, .25f, .45f, .62f, .94f).withIndex()) {
                            while (play.seconds < fraction * play.duration) {
                                assertSame(play, scene.ballPlay)
                                scene.advanceScene(10)
                            }
                            canvas.save()
                            canvas.translate(col * 500f, row * 200f)
                            canvas.clipRect(0f, 0f, 500f, 200f)
                            canvas.scale(.5f, .5f)
                            canvas.translate(0f, -360f)
                            scene.draw(canvas)
                            canvas.restore()
                            if (row == 1) {
                                val tapX = play.ballX
                                val tapY = play.ballY
                                for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
                                    if (action == MotionEvent.ACTION_UP) repeat(2) { scene.advanceScene(100) }
                                    val event = MotionEvent.obtain(0, 1, action, tapX, tapY, 0)
                                    try { scene.onTouchEvent(event) } finally { event.recycle() }
                                }
                                assertEquals("ball", tapped)
                            }
                        }
                        repeat(20) { scene.advanceScene(50) }
                        assertNull(scene.ballPlay)
                        assertEquals(listOf(slot), scene.placements)
                        assertEquals(CompanionActivity.OBSERVE, scene.activity)
                        begin()
                        scene.isEditing = true
                        assertNull(scene.ballPlay)
                        scene.isEditing = false
                        begin()
                        scene.previewReducedMotion = true
                        scene.advanceScene(25)
                        assertNull(scene.ballPlay)
                        scene.previewReducedMotion = false
                        begin()
                        scene.placements = emptyList()
                        assertNull(scene.ballPlay)
                    } finally { scene.releasePet() }
                }
            }
            save(sheet, "corgi-ball.png")
        } finally { sheet.recycle(); isolated.clearPreferences() }
    }

    @Test fun idleDetailsUseOnlyCurrentStagePacks(): Unit = runBlocking {
        val sheet = Bitmap.createBitmap(1200, 1200, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        val brush = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        try {
            canvas.drawColor(0xfffaf5ec.toInt())
            var row = 0
            for (pet in listOf(PetType.GINGER, PetType.CORGI, PetType.LUMI)) for (stage in PetStage.entries) {
                val bank = HomeLocomotion.load(context, pet, stage)
                val motion = CompanionMotion()
                val target = RectF(0f, -23f, 222f, 199f)
                val snapshots = mutableListOf<Bitmap>()
                try {
                    for (column in 0..4) {
                        val tile = Bitmap.createBitmap(240, 200, Bitmap.Config.ARGB_8888)
                        snapshots.add(tile)
                        val clip = when (pet) {
                            PetType.GINGER -> listOf("idle", "curious", "groom", "stalk", "walk")[column]
                            PetType.LUMI -> "magic"
                            else -> null
                        }
                        val seconds = if (pet == PetType.LUMI) .52f * column else .5f
                        if (pet == PetType.CORGI) {
                            val time = listOf(0f, .3f, .55f, 1.37f, 1.55f)[column]
                            while (motion.elapsed < time) motion.advance(.01f, 500f, 500f, 1f, 0)
                        }
                        bank.draw(Canvas(tile), brush, target, motion, false, clip, seconds, effectSeconds = seconds)
                        canvas.drawBitmap(tile, column * 240f, row * 200f, null)
                    }
                    assertFalse("$stage $pet has no gesture", snapshots[0].sameAs(snapshots[1]))
                    if (pet == PetType.CORGI) {
                        for (tile in snapshots.drop(1)) {
                            for (y in 158..199) for (x in 0..239) assertEquals(snapshots.first().getPixel(x, y), tile.getPixel(x, y))
                        }
                    }
                } finally { snapshots.forEach { it.recycle() } }
                row++
            }
            save(sheet, "companion-details.png")
        } finally { sheet.recycle() }
    }

    private fun save(sheet: Bitmap, name: String) {
        File(context.cacheDir, name).outputStream().use { check(sheet.compress(Bitmap.CompressFormat.PNG, 100, it)) }
    }
}
