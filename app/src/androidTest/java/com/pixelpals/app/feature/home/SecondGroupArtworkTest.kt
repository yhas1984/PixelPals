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
import com.pixelpals.app.feature.care.SpeciesCareRenderer
import com.pixelpals.app.feature.overlay.behavior.BaseBehavior
import com.pixelpals.app.feature.overlay.behavior.PetAtlasSpec
import com.pixelpals.app.feature.overlay.behavior.PetBehaviorFactory
import com.pixelpals.app.feature.overlay.behavior.TestPetBridge
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Read-only review of the packaged banks. Never selects a pet or opens an overlay window. */
@RunWith(AndroidJUnit4::class)
class SecondGroupArtworkTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val banks = mapOf(PetType.MOKI to "moki_sheet_v1", PetType.TARO to "taro_motion_v2",
        PetType.PATITO to "patito_motion_v2")
    private val side = 240
    private val tile = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
    private val surface = Canvas(tile)
    private val pixels = IntArray(side * side)
    private val sheet = Bitmap.createBitmap(side * 6, (side + 28) * 6, Bitmap.Config.ARGB_8888)
    private val output = Canvas(sheet)
    private val details = Bitmap.createBitmap(side * 6, (side + 28) * 4, Bitmap.Config.ARGB_8888)
    private val detailCanvas = Canvas(details)
    private val strike = Bitmap.createBitmap(side * 4, (side + 28) * 4, Bitmap.Config.ARGB_8888)
    private val strikeCanvas = Canvas(strike)
    private val margin = 32
    private val padded = side + 2 * margin
    private val clipping = Bitmap.createBitmap(padded * 4, padded + 28, Bitmap.Config.ARGB_8888)
    private val risks = mapOf(PetType.MOKI to listOf(14, 17, 19), PetType.TARO to listOf(9, 12, 13, 14, 15, 22),
        PetType.PATITO to listOf(13, 14, 15))
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        color = Color.WHITE
        textSize = 16f
    }
    private val rows = StringBuilder("pet,stage,surface,pose,left,top,right,bottom,edge_px,bottom128,last_row_max_alpha\n")
    private var row = 0
    private val babyExtent = mutableMapOf<String, Int>()

    @Test fun renderBothStagesWithoutChangingTheProfile(): Unit = runBlocking {
        output.drawColor(Color.rgb(38, 37, 58))
        detailCanvas.drawColor(Color.rgb(38, 37, 58))
        strikeCanvas.drawColor(Color.rgb(38, 37, 58))
        try {
            for (pet in banks.keys) for (stage in listOf(PetStage.BABY, PetStage.ADULT)) {
                renderRoom(pet, stage)
                renderCare(pet, stage)
                renderDesktop(pet, stage)
                row++
            }
            File(context.cacheDir, "group-stages.png").outputStream().use {
                check(sheet.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
            File(context.cacheDir, "group-details.png").outputStream().use {
                check(details.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
            File(context.cacheDir, "group-clipping.png").outputStream().use {
                check(clipping.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
            File(context.cacheDir, "group-strike.png").outputStream().use {
                check(strike.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
            File(context.cacheDir, "group-poses.csv").writeText(rows.toString())
        } finally {
            tile.recycle()
            sheet.recycle()
            details.recycle()
            clipping.recycle()
            strike.recycle()
        }
    }

    private suspend fun renderRoom(pet: PetType, stage: PetStage) {
        val home = HomeLocomotion.load(context, pet, stage)
        val motion = CompanionMotion()
        val width = 208f * PetArtworkScale.speciesSize(pet, stage)
        val ground = 203.68f
        val target = RectF(120f - width / 2f, ground - width * .96f, 120f + width / 2f, ground + width * .04f)
        for ((column, clip) in listOf("idle", "walk", "turn", "play").withIndex()) {
            val seconds = when {
                column == 0 -> 0f
                pet == PetType.PATITO && clip == "play" -> .72f
                else -> .38f
            }
            home.draw(surface, paint, target, motion, false, clip, seconds)
            measure(pet, stage, "home", clip, column)
        }
        if (pet == PetType.MOKI) {
            for (step in 0..3) {
                home.draw(surface, paint, target, motion, false, "play", step * .125f)
                captureStrike(stage, 13 + step, true)
                measure(pet, stage, "home", "strike_${13 + step}")
            }
        }
        if (pet == PetType.TARO) {
            for ((clip, indices) in listOf("walk" to 4..11, "turn" to 12..15)) {
                val duration = home.clipDurationSeconds(clip) / indices.count()
                for ((step, index) in indices.withIndex()) {
                    home.draw(surface, paint, target, motion, false, clip, (step + .5f) * duration)
                    measure(pet, stage, "home", "${clip}_$index")
                }
            }
        }
        if (pet == PetType.PATITO) {
            for (step in 0..5) {
                val time = (step * 130 + 1) / 1000f
                home.draw(surface, paint, target, motion, false, "walk", time)
                val caption = if (stage == PetStage.BABY) "Bebé" else "Adulto"
                detail(if (stage == PetStage.BABY) 2 else 3, step, "Inicio · $caption · ${10 + step}")
                measure(pet, stage, "home", "walk_${10 + step}")
                // Control for sampling a neighbouring cell through linear filtering.
                home.draw(surface, Paint(paint).apply { isFilterBitmap = false }, target, motion, false, "walk", time)
                measure(pet, stage, "home_nearest", "walk_${10 + step}")
                for (probe in listOf(144, 208, 232)) {
                    val left = (side - probe) / 2f
                    val box = RectF(left, 4f, left + probe, 4f + probe)
                    home.draw(surface, paint, box, motion, false, "walk", time)
                    measure(pet, stage, "home_$probe", "walk_${10 + step}")
                }
            }
        }
        repeat(40) { motion.advanceScheduledRest(true, .1f) }
        home.draw(surface, paint, target, motion, false)
        measure(pet, stage, "home", "rest", 4)
    }

    private suspend fun renderCare(pet: PetType, stage: PetStage) {
        val pack = CarePoseLoader.load(context.assets, pet, stage)
        try {
            assertEquals(PetStageVisuals.assetFolder(pet, stage) + "/care_v1.png", pack.spec.atlas.atlasPath)
            val desktop = SpeciesCareRenderer()
            for (action in CareSceneAction.entries) {
                val scene = CareSceneController(action, CareSceneMode.AUTOMATIC, pack.spec.timings.getValue(action))
                scene.advance(scene.timing.durationMs / 2)
                CareSceneRenderer().draw(surface, pack, scene, reducedMotion = false, gentle = false)
                measure(pet, stage, "care", action.name)
                desktop.draw(surface, pack, scene, reduced = false, gentle = false, desktopSize = 192,
                    desktopBaselineOffsetY = 76f)
                measure(pet, stage, "desktop_care", action.name)
            }
        } finally {
            pack.bitmap.recycle()
        }
    }

    private suspend fun renderDesktop(pet: PetType, stage: PetStage): Unit = withContext(Dispatchers.Main) {
        val size = 192
        assertEquals(side, PetArtworkScale.overlayWindowSize(pet, size, stage))
        val bridge = TestPetBridge(context, pet, size, PetArtworkScale.forPet(pet, stage), pet, stage)
        bridge.layout(0, 0, side, side)
        val actor = PetBehaviorFactory.create(pet, bridge, SeededPetRandom(12)) as BaseBehavior
        try {
            val field = BaseBehavior::class.java.getDeclaredField("spriteSheetSpec").apply { isAccessible = true }
            withTimeout(10_000) { while (field.get(actor) == null) delay(25) }
            val spec = field.get(actor) as PetAtlasSpec
            assertEquals(PetStageVisuals.assetFolder(pet, stage) + "/" + banks.getValue(pet) + ".png", spec.atlasPath)
            val idle = (spec.clip("idle") ?: requireNotNull(spec.clip("perch_loop"))).frames.first()
            // Isolate source framing with neutral transforms, including less frequently used cells.
            for (index in 0 until spec.frameCount) {
                bridge.currentFrame = index
                actor.onDraw(surface, side / 2f, side / 2f)
                if (pet == PetType.MOKI && index in 13..16) captureStrike(stage, index, false)
                val slot = risks.getValue(pet).indexOf(index)
                if (stage == PetStage.BABY && slot >= 0) {
                    detail(if (pet == PetType.TARO) 1 else 0, if (pet == PetType.PATITO) slot + 3 else slot,
                        "Escritorio · $pet · $index")
                }
                measure(pet, stage, "desktop", index.toString(), if (index == idle) 5 else null)
                if (pet == PetType.MOKI) {
                    for (angle in listOf(90f, 180f, 270f)) {
                        bridge.animRotation = angle
                        actor.onDraw(surface, side / 2f, side / 2f)
                        if (stage == PetStage.BABY && angle == 90f && index in listOf(13, 14, 17, 19)) {
                            inspectWindow(actor, index)
                        }
                        measure(pet, stage, "desktop_rotated", "${index}_${angle.toInt()}")
                    }
                    bridge.animRotation = 0f
                }
            }
        } finally {
            actor.destroy()
        }
    }

    private fun captureStrike(stage: PetStage, index: Int, home: Boolean) {
        val x = (index - 13) * side.toFloat()
        val line = (if (stage == PetStage.BABY) 0 else 2) + (if (home) 0 else 1)
        val y = line * (side + 28f)
        val caption = if (stage == PetStage.BABY) "Bebé" else "Adulto"
        val host = if (home) "Inicio" else "Escritorio"
        strikeCanvas.drawBitmap(tile, x, y, null)
        strikeCanvas.drawText("$host · $caption · $index", x + 12, y + side + 16, paint)
    }

    // Skia can round filtered samples one level apart after an integer translation.
    // Compare the stored premultiplied channels before getPixels' alpha expansion.
    private fun sameSample(a: Int, b: Int): Boolean {
        if (a == b) return true
        val alpha = Color.alpha(a)
        val other = Color.alpha(b)
        if ((alpha > 16) != (other > 16) || kotlin.math.abs(alpha - other) > 1) return false
        fun close(x: Int, y: Int) = kotlin.math.abs((x * alpha + 127) / 255 - (y * other + 127) / 255) <= 1
        return close(Color.red(a), Color.red(b)) && close(Color.green(a), Color.green(b)) &&
            close(Color.blue(a), Color.blue(b))
    }

    // Keep the laid-out view and pivot unchanged. Only the diagnostic canvas has extra space.
    private fun inspectWindow(actor: BaseBehavior, index: Int) {
        val bitmap = Bitmap.createBitmap(padded, padded, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(bitmap)
            canvas.translate(margin.toFloat(), margin.toFloat())
            actor.onDraw(canvas, side / 2f, side / 2f)
            val extra = IntArray(padded * padded)
            bitmap.getPixels(extra, 0, padded, 0, 0, padded, padded)
            tile.getPixels(pixels, 0, side, 0, 0, side, side)
            for (i in pixels.indices) {
                val reference = extra[(i / side + margin) * padded + i % side + margin]
                check(sameSample(pixels[i], reference)) { "Moki $index changed at ${i % side},${i / side}" }
            }
            val lost = extra.indices.count {
                Color.alpha(extra[it]) > 16 && (it / padded !in margin until margin + side ||
                    it % padded !in margin until margin + side)
            }
            assertEquals("Moki frame $index at 90 degrees", 0, lost)
            val out = Canvas(clipping)
            out.translate(padded.toFloat() * listOf(13, 14, 17, 19).indexOf(index), 0f)
            out.drawRect(0f, 0f, padded.toFloat(), clipping.height.toFloat(),
                Paint().apply { color = Color.rgb(72, 39, 57) })
            val start = margin.toFloat()
            out.drawRect(start, start, start + side, start + side, Paint().apply { color = Color.rgb(38, 37, 58) })
            out.drawBitmap(bitmap, 0f, 0f, null)
            out.drawText("Moki · $index · 90° · $lost px fuera", start, padded + 16f, paint)
        } finally {
            bitmap.recycle()
        }
    }

    private fun detail(line: Int, column: Int, label: String) {
        val x = column * side.toFloat()
        val y = line * (side + 28f)
        detailCanvas.drawBitmap(tile, x, y, null)
        detailCanvas.drawText(label, x + 12, y + side + 16, paint)
    }

    private fun measure(pet: PetType, stage: PetStage, host: String, pose: String, column: Int? = null) {
        tile.getPixels(pixels, 0, side, 0, 0, side, side)
        var left = side
        var top = side
        var right = -1
        var bottom = -1
        var solidBottom = -1
        var edge = 0
        for (i in pixels.indices) {
            if (Color.alpha(pixels[i]) <= 16) continue
            val x = i % side
            val y = i / side
            left = minOf(left, x)
            top = minOf(top, y)
            right = maxOf(right, x)
            bottom = maxOf(bottom, y)
            if (Color.alpha(pixels[i]) >= 128) solidBottom = y
            if (x == 0 || y == 0 || x == side - 1 || y == side - 1) edge++
        }
        check(right >= left && bottom >= top) { "Empty $pet $stage $host $pose" }
        // A baby can be rounder than a stretched adult. Measure the longest dimension,
        // including the tail, without distorting individual poses to match an aspect ratio.
        if (host in listOf("home", "desktop", "care", "desktop_care")) {
            val key = "$pet/$host/$pose"
            val extent = maxOf(right - left, bottom - top) + 1
            if (stage == PetStage.BABY) babyExtent[key] = extent
            else check(babyExtent.getValue(key) < extent * .92f) {
                "$key baby ${babyExtent[key]} should be clearly smaller than adult $extent"
            }
        }
        if (pet == PetType.TARO && host == "home" && (pose.startsWith("walk_") || pose.startsWith("turn_"))) {
            check(solidBottom in 200..204 && edge == 0) { "Taro $stage $pose lost ground contact at $solidBottom" }
        }
        if (pet == PetType.MOKI && (host == "desktop" || host == "desktop_rotated")) {
            assertEquals("Moki $stage $pose touches the viewport", 0, edge)
        }
        if (pet == PetType.MOKI && (pose == "strike_13" || pose == "13")) {
            // The orange iris must lead the body on the same side as the extended tongue.
            val eyes = pixels.indices.filter {
                val color = pixels[it]
                Color.alpha(color) > 160 && Color.red(color) > 170 &&
                    Color.green(color) in 90..200 && Color.blue(color) < 70
            }
            check(eyes.map { it % side }.average() > (left + right) / 2.0) { "$stage $host aim faces backwards" }
        }
        if (pet == PetType.PATITO && (pose.startsWith("walk_") || (host == "desktop" && pose.toInt() in 10..15))) {
            check(solidBottom >= 0 && bottom - solidBottom <= 3) { "Stray pixels below $stage $host $pose" }
        }
        val lastAlpha = (0 until side).maxOf { Color.alpha(pixels[bottom * side + it]) }
        rows.appendLine("$pet,$stage,$host,$pose,$left,$top,$right,$bottom,$edge,$solidBottom,$lastAlpha")
        if (column != null) {
            val x = column * side.toFloat()
            val y = row * (side + 28f)
            output.drawBitmap(tile, x, y, null)
            val caption = when (column) {
                0 -> "$pet · " + if (stage == PetStage.BABY) "Bebé" else "Adulto"
                1 -> "Inicio · Paseo"
                2 -> "Inicio · Giro"
                3 -> "Inicio · Juego"
                4 -> "Inicio · Descanso"
                else -> "Escritorio · Reposo"
            }
            output.drawText(caption, x + 12, y + side + 16, paint)
        }
        tile.eraseColor(Color.TRANSPARENT)
    }
}
