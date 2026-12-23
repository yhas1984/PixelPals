package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.WindowManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.care.scene.CarePoint
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.care.scene.CorgiFetchMotion
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.PetBounds
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.motion.SeededPetRandom
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.feature.care.CarePoseLoader
import com.pixelpals.app.feature.care.CarePropPainter
import com.pixelpals.app.feature.care.CorgiDesktopCareRenderer
import com.pixelpals.app.feature.care.CorgiFetchFrame
import com.pixelpals.app.feature.care.GingerYarnArt
import com.pixelpals.app.feature.care.GingerYarnDesktopPlan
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
import org.junit.Test
import org.junit.runner.RunWith

/** Compare the same camera at both ages. Measure opaque ink before adding labels or furniture. */
@RunWith(AndroidJUnit4::class)
class RosterProportionTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val groups = listOf(
        listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI),
        listOf(PetType.MOKI, PetType.TARO, PetType.PATITO),
        listOf(PetType.BLOOP, PetType.ANGEL, PetType.DIABLILLO),
        listOf(PetType.YUKI, PetType.MENTA, PetType.TELA)
    )
    private val babyFloor = mutableMapOf<PetType, Int>()
    private val areas = mutableMapOf<Pair<PetType, String>, MutableMap<PetStage, Int>>()
    private val rows = StringBuilder("pet,stage,pose,width,height,area,edge,bottom\n")
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        color = Color.WHITE
        textSize = 15f
    }
    private val loading = BaseBehavior::class.java.getDeclaredField("isLoading").apply { isAccessible = true }
    private val atlas = BaseBehavior::class.java.getDeclaredField("spriteSheetSpec").apply { isAccessible = true }

    @Test fun showBothViewsAtEachStage(): Unit = runBlocking {
        val isolated = IsolatedHomeContext(context)
        try {
            withContext(Dispatchers.Main) {
                val prefs = CompanionPreferences(isolated)
                prefs.restSchedule = prefs.restSchedule.copy(enabled = false, followDoNotDisturb = false)
                for ((group, pets) in groups.withIndex()) {
                    val board = Bitmap.createBitmap(1360, 1020, Bitmap.Config.ARGB_8888)
                    try {
                        board.eraseColor(0xff26253a.toInt())
                        val sheet = Canvas(board)
                        for ((row, pet) in pets.withIndex()) for ((column, stage) in PetStage.entries.withIndex()) {
                            sheet.save()
                            sheet.translate(column * 680f, row * 340f)
                            val age = if (stage == PetStage.BABY) "Bebé" else "Adulto"
                            sheet.drawText("${pet.name} · $age · Inicio", 12f, 24f, paint)
                            sheet.drawText("Escritorio", 495f, 24f, paint)
                            sheet.translate(0f, 36f)
                            drawViews(isolated, pet, stage, sheet)
                            sheet.restore()
                        }
                        File(context.cacheDir, "views-$group.png").outputStream().use {
                            check(board.compress(Bitmap.CompressFormat.PNG, 100, it))
                        }
                    } finally { board.recycle() }
                }
            }
        } finally { isolated.clearPreferences() }
    }

    private suspend fun drawViews(isolated: IsolatedHomeContext, pet: PetType, stage: PetStage, sheet: Canvas) {
        val room = HomeSceneView(isolated).apply { reviewSeed = 42; reviewHour = 14; layout(0, 0, 400, 304) }
        val overlay = isolated.replayDesktop(pet, stage, 192)
        val side = PetArtworkScale.overlayWindowSize(pet, 192, stage)
        val window = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
        try {
            room.loadPet(pet, stage)
            sheet.save()
            sheet.clipRect(0, 0, 400, 304)
            room.draw(sheet)
            sheet.restore()
            val expected = CompanionRestPreview.HOME_ACTOR_SIZE * PetArtworkScale.speciesSize(pet, stage)
            check(kotlin.math.abs(room.renderedActorSize - expected) < .01f) { "$pet $stage room scale" }
            overlay.layoutParams = WindowManager.LayoutParams().apply {
                width = side
                height = side
                x = 340
                y = overlay.bounds.floor
            }
            overlay.layout(0, 0, side, side)
            val canvas = Canvas(window)
            overlay.draw(canvas)
            overlay.awaitInstinctActor()
            window.eraseColor(Color.TRANSPARENT)
            overlay.draw(canvas)
            val pixels = IntArray(side * side)
            window.getPixels(pixels, 0, side, 0, 0, side, side)
            check(pixels.count { it ushr 24 >= 128 } > 300) { "$pet $stage desktop empty" }
            sheet.drawBitmap(window, 540f - side / 2f, 152f - side / 2f, paint)

            overlay.hideBubble()
            window.eraseColor(Color.TRANSPARENT)
            overlay.draw(canvas)
            window.getPixels(pixels, 0, side, 0, 0, side, side)
            overlay.showBubble("👀")
            window.eraseColor(Color.TRANSPARENT)
            overlay.draw(canvas)
            val reaction = IntArray(pixels.size)
            window.getPixels(reaction, 0, side, 0, 0, side, side)
            val changed = pixels.indices.filter { pixels[it] != reaction[it] }
            check(changed.isNotEmpty() && changed.all {
                pixels[it] ushr 24 < 128 && it % side in 1 until side - 1 && it / side in 1 until side - 1
            }) { "$pet $stage reaction clipped or obscuring the body" }
        } finally {
            room.releasePet()
            overlay.releaseReplay()
            window.recycle()
        }
    }

    @Test fun compareTheTwoAgesAtOneCamera(): Unit = runBlocking {
        check(groups.flatten().sortedBy { it.ordinal } == PetType.entries)
        for ((group, pets) in groups.withIndex()) {
            val board = Bitmap.createBitmap(1240, 1000, Bitmap.Config.ARGB_8888)
            val sheet = Canvas(board)
            try {
                board.eraseColor(0xff26253a.toInt())
                listOf("Inicio", "Paseo", "Juego", "Descanso", "Escritorio", "Movimiento", "Sueño").forEachIndexed { i, text ->
                    sheet.drawText(text, 143f + 158 * i, 26f, paint)
                }
                for ((i, pet) in pets.withIndex()) for ((j, stage) in PetStage.entries.withIndex()) {
                    val tile = Sample(pet, stage, sheet, 32f + (i * 2 + j) * 160)
                    try { tile.render() } finally { tile.bitmap.recycle() }
                }
                File(context.cacheDir, "roster-$group.png").outputStream().use {
                    check(board.compress(Bitmap.CompressFormat.PNG, 100, it))
                }
            } finally { board.recycle() }
        }
        File(context.cacheDir, "roster.csv").writeText(rows.toString())
        check(areas.size == PetType.entries.size * 7)
        for ((key, byStage) in areas) {
            val ratio = byStage.getValue(PetStage.BABY).toFloat() / byStage.getValue(PetStage.ADULT)
            check(ratio in .35f.. .87f) { "$key baby/adult opaque area = $ratio" }
        }
    }

    private inner class Sample(val pet: PetType, val stage: PetStage, val sheet: Canvas, val y: Float) {
        private val side = PetArtworkScale.overlayWindowSize(pet, 192, stage)
        private val center = side / 2f
        val bitmap = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
        private val canvas = Canvas(bitmap)
        private val pixels = IntArray(side * side)

        private fun capture(column: Int, pose: String) {
            bitmap.getPixels(pixels, 0, side, 0, 0, side, side)
            var left = side
            var right = -1
            var top = side
            var bottom = -1
            var area = 0
            var edge = 0
            for (index in pixels.indices) {
                if (pixels[index] ushr 24 < 128) continue
                val x = index % side
                val row = index / side
                if (x == 0 || x == side - 1 || row == 0 || row == side - 1) edge++
                left = minOf(left, x)
                right = maxOf(right, x)
                top = minOf(top, row)
                bottom = maxOf(bottom, row)
                area++
            }
            check(area > 0) { "$pet $stage $pose empty" }
            check(edge == 0) { "$pet $stage $pose touches the viewport ($edge pixels)" }
            if (pose == "desktop_idle" && pet in groups.first()) {
                if (stage == PetStage.BABY) babyFloor[pet] = bottom
                else check(kotlin.math.abs(babyFloor.getValue(pet) - bottom) <= 7) {
                    "$pet changed floor across ages: ${babyFloor[pet]} vs $bottom"
                }
            }
            areas.getOrPut(pet to pose) { mutableMapOf() }[stage] = area
            rows.appendLine("$pet,$stage,$pose,${right-left+1},${bottom-top+1},$area,$edge,$bottom")
            val x = 106f + column * 158f
            // A wider overlay window (adult Bloop) must not shrink its contents on the board.
            val half = side * .29f
            sheet.drawBitmap(bitmap, null, RectF(x + 79 - half, y + 79 - half, x + 79 + half, y + 79 + half), paint)
            bitmap.eraseColor(Color.TRANSPARENT)
        }

        suspend fun render() {
            sheet.drawText(pet.name, 9f, y + 77f, paint)
            sheet.drawText(if (stage == PetStage.BABY) "Bebé" else "Adulto", 9f, y + 98f, paint)
            val baseline = withContext(Dispatchers.Main) { desktop() }
            if (pet == PetType.CORGI || pet == PetType.GINGER) desktopContact(baseline)
            val art = HomeLocomotion.load(context, pet, stage)
            val motion = CompanionMotion()
            val scale = PetArtworkScale.speciesSize(pet, stage)
            fun target(size: Float, floor: Float) = RectF(center - size / 2, floor - .96f * size,
                center + size / 2, floor + .04f * size)
            val room = target(208f * scale, center + 83.68f)
            for ((i, clip) in listOf("idle", "walk", "play").withIndex()) {
                val name = if (pet == PetType.TELA && i == 0) "walk" else clip
                art.draw(canvas, paint, room, motion, false, name, if (i == 0) 0f else .38f)
                capture(i, "home_$clip")
            }
            repeat(40) { motion.advanceScheduledRest(true, .1f) }
            art.draw(canvas, paint, room, motion, false)
            capture(3, "home_rest")
            art.draw(canvas, paint, target(192f * scale * art.desktopSizeAdjustment, center + baseline), motion, false)
            capture(6, "desktop_rest")
        }

        // Compose the independent prop window at the same logical coordinates as PetView.
        private suspend fun desktopContact(baseline: Float) {
            val start = CarePoint(400f, 600f)
            val bounds = PetBounds(0, 900, 0, 600)
            val ground = 96f + baseline
            val body = 192f * PetArtworkScale.growthScale(pet, stage)
            if (pet == PetType.CORGI) {
                val pack = CarePoseLoader.load(context.assets, pet, stage)
                try {
                    val plan = CorgiFetchMotion.createPlan(start, bounds, 192, false, false, stage, ground)
                    val elapsed = plan.catchMs + 300L
                    val pose = CorgiFetchMotion.getPose(plan, elapsed)
                    val anchor = pack.spec.anchors[pose.careFrame]
                    val frame = CorgiFetchFrame.fromPose(plan, pose, anchor)
                    val x = center + frame.ball.x - frame.pet.x - 96f
                    val y = center + frame.ball.y - frame.pet.y - 96f
                    val cell = body * com.pixelpals.app.core.motion.CorgiArtworkScale.CARE_CELL
                    val mouthX = center + (anchor.mouth.x - .5f) * cell
                    val mouthY = center + baseline + (anchor.mouth.y - anchor.ground.y) * cell
                    val distance = kotlin.math.hypot(x - mouthX, y - mouthY)
                    check(x > mouthX && y > mouthY && distance in body * .05f..body * .105f) {
                        "$stage ball must touch the muzzle without covering the eyes"
                    }
                    CorgiDesktopCareRenderer().draw(canvas, pack, 192, elapsed, false, false,
                        CareSceneAction.PLAY, pose.careFrame, baseline)
                    CarePropPainter().draw(canvas, CareSceneAction.PLAY, x, y, body * .30f * .86f)
                } finally { pack.bitmap.recycle() }
            } else {
                val art = requireNotNull(GingerYarnArt.load(context, stage))
                val plan = GingerYarnDesktopPlan.create(start, bounds, 192, false, ground, stage)
                val play = GingerYarnPlay(plan.startWorldX, GingerYarnPlay.FLOOR_Y, plan.ballStartWorldX,
                    kotlin.random.Random(11), kitten = stage == PetStage.BABY)
                var remaining = 120
                while (play.phase != GingerYarnPlay.Phase.LAND_HIT && remaining-- > 0) play.advance(1f / 60)
                check(play.phase == GingerYarnPlay.Phase.LAND_HIT)
                art.drawPet(canvas, CompanionMotion(), center, center + baseline, body, play, paint)
                val x = center + plan.centerX(play.ballX) - plan.centerX(play.x)
                val y = center + plan.ballCenterY(play.ballLift) - plan.petWindowY(play.y) - 96f
                art.drawBall(canvas, x, y + body * .20f, body * .40f, play.ballRotation, paint)
                art.ball.recycle()
            }
            File(context.cacheDir, "contact-$pet-$stage.png").outputStream().use {
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
            bitmap.eraseColor(Color.TRANSPARENT)
        }

        private suspend fun desktop(): Float {
            val bridge = TestPetBridge(context, pet, 192, PetArtworkScale.forPet(pet, stage), pet, stage)
            bridge.layout(0, 0, side, side)
            val actor = PetBehaviorFactory.create(pet, bridge, SeededPetRandom(12)) as BaseBehavior
            try {
                withTimeout(12_000) { while (loading.getBoolean(actor)) delay(25) }
                val spec = atlas.get(actor) as? PetAtlasSpec
                fun frame(vararg clips: String, fallback: Int): Int =
                    clips.firstNotNullOfOrNull { spec?.clip(it)?.frames?.firstOrNull() } ?: fallback
                bridge.currentFrame = frame("idle", "perch_loop", fallback = 0)
                actor.onDraw(canvas, center, center)
                capture(4, "desktop_idle")
                if (pet in groups.first() && stage == PetStage.BABY) {
                    val body = pixels.indices.filter { it % 4 == 0 && pixels[it] ushr 24 >= 240 }
                    val hits = body.count { actor.hitTest(it % side + .5f, it / side + .5f, side, side) == true }
                    check(body.isNotEmpty() && hits >= body.size * .95f) { "$pet hit mask covers $hits of ${body.size}" }
                }
                val baseline = actor.careBaselineOffsetY ?: 192f * .46f
                bridge.currentFrame = frame("walk", "crawl_loop", "right", "glide", "hover", fallback = 1)
                actor.onDraw(canvas, center, center)
                capture(5, "desktop_motion")
                return baseline
            } finally { actor.destroy() }
        }
    }
}
