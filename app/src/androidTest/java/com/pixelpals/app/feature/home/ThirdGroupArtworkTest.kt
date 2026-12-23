package com.pixelpals.app.feature.home

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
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
import com.pixelpals.app.feature.care.PetCare3dPreview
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
import org.junit.Test
import org.junit.runner.RunWith

/** Read-only portrait and silhouette review, using the same window and source cameras as the app. */
@RunWith(AndroidJUnit4::class)
class ThirdGroupArtworkTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val counts: Map<PetType, Int> = mapOf(PetType.BLOOP to 8, PetType.ANGEL to 16, PetType.DIABLILLO to 10)
    private val paint: Paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 15f
    }
    private val report: StringBuilder = StringBuilder("pet,stage,host,pose,side,width,height,left,top,right,bottom,edge16,edge128,area16\n")
    private val careRows: StringBuilder = StringBuilder("pet,stage,action,reduced,props,time_ms,host,width,height,outside16,outside128,max_overflow,edges\n")
    private val preview: Bitmap = Bitmap.createBitmap(1600, 800, Bitmap.Config.ARGB_8888)
    private val panel: Bitmap = Bitmap.createBitmap(320, 220, Bitmap.Config.ARGB_8888)
    private val panels: Bitmap = Bitmap.createBitmap(960, 440, Bitmap.Config.ARGB_8888)
    private val details: Bitmap = Bitmap.createBitmap(1250, 1000, Bitmap.Config.ARGB_8888)
    private val summary: Bitmap = Bitmap.createBitmap(6 * CELL, 6 * (CELL + LABEL), Bitmap.Config.ARGB_8888)
    private val sheet: Canvas = Canvas(summary)
    private var row: Int = 0
    private val babyBodies = mutableMapOf<String, Pair<Int, Int>>()
    private val issues = mutableListOf<String>()

    @Test fun compareStagesAcrossSurfaces(): Unit = runBlocking {
        panels.eraseColor(Color.rgb(38, 37, 58))
        details.eraseColor(Color.rgb(38, 37, 58))
        Canvas(details).drawRect(0f, 500f, 1250f, 1000f, Paint().apply { color = Color.rgb(248, 242, 231) })
        preview.eraseColor(Color.rgb(38, 37, 58))
        sheet.drawColor(Color.rgb(38, 37, 58))
        try {
            Other3dArtwork.preloadDreams(context)
            withTimeout(12_000) {
                while ((0..2).any { Other3dArtwork.dreamCloud(it) == null }) delay(25)
            }
            exportObjects()
            for ((pet, count) in counts) for (stage in PetStage.entries) {
                val sample: Sample = Sample(pet, stage)
                try { sample.review(count) } finally { sample.release() }
                row++
            }
            File(context.cacheDir, "third-panels.png").outputStream().use {
                check(panels.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
            File(context.cacheDir, "third-stage.png").outputStream().use {
                check(summary.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
            File(context.cacheDir, "third-poses.csv").writeText(report.toString())
            File(context.cacheDir, "third-care.csv").writeText(careRows.toString())
            File(context.cacheDir, "third-details.png").outputStream().use {
                check(details.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
            File(context.cacheDir, "third-care.png").outputStream().use {
                check(preview.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
            check(issues.isEmpty()) { issues.take(10).joinToString() }
        } finally {
            panel.recycle()
            panels.recycle()
            details.recycle()
            summary.recycle()
            preview.recycle()
        }
    }

    private fun exportObjects() {
        val board: Bitmap = Bitmap.createBitmap(4 * 212, 3 * 224, Bitmap.Config.ARGB_8888)
        val output: Canvas = Canvas(board)
        output.drawColor(Color.rgb(38, 37, 58))
        val labels: List<String> = listOf("bed", "bowl", "toy", "signature")
        try {
            for ((line, pet) in counts.keys.withIndex()) for ((column, name) in labels.withIndex()) {
                val path: String = "home3d/starters/${pet.name.lowercase()}_$name.webp"
                val sprite: Bitmap = context.assets.open(path).use { requireNotNull(BitmapFactory.decodeStream(it)) }
                check(sprite.width == 192 && sprite.height == 192)
                output.drawBitmap(sprite, 10f + column * 212, 6f + line * 224, paint)
                output.drawText("$pet · $name", 10f + column * 212, 216f + line * 224, paint)
                sprite.recycle()
            }
            File(context.cacheDir, "third-objects.png").outputStream().use {
                check(board.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
        } finally { board.recycle() }
    }

    private inner class Sample(val pet: PetType, val stage: PetStage) {
        private val side: Int = PetArtworkScale.overlayWindowSize(pet, SIZE, stage)
        private val bitmap: Bitmap = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
        private val canvas: Canvas = Canvas(bitmap)
        private val pixels: IntArray = IntArray(side * side)
        private val motion: CompanionMotion = CompanionMotion()
        private val center: Float = side / 2f
        private val label: String = "$pet · " + if (stage == PetStage.BABY) "Bebé" else "Adulto"
        private fun target(width: Float, baseline: Float): RectF =
            RectF(center - width / 2f, center + baseline - width * .96f,
                center + width / 2f, center + baseline + width * .04f)

        suspend fun review(count: Int) {
            val home: HomeLocomotion = HomeLocomotion.load(context, pet, stage)
            val baseline: Float = withContext(Dispatchers.Main) { reviewDesktop(count) }
            val scale: Float = PetArtworkScale.speciesSize(pet, stage)
            val room: RectF = target(208f * scale, 83.68f)
            for ((column, clip) in listOf("idle", "walk", "play", "turn").withIndex()) {
                home.draw(canvas, paint, room, motion, false, clip, if (column == 0) 0f else .38f)
                record("home", clip, if (column < 3) column else null)
            }
            repeat(40) { motion.advanceScheduledRest(true, .1f) }
            home.draw(canvas, paint, room, motion, false)
            record("home", "rest", 3)
            home.draw(canvas, paint, target(SIZE * scale * home.desktopSizeAdjustment, baseline), motion, false)
            record("desktop_body", "rest", 5)
            reviewCare(baseline)
        }

        private suspend fun reviewDesktop(count: Int): Float {
            val bridge: TestPetBridge = TestPetBridge(context, pet, SIZE, PetArtworkScale.forPet(pet, stage), pet, stage)
            bridge.layout(0, 0, side, side)
            val actor = PetBehaviorFactory.create(pet, bridge, SeededPetRandom(12)) as BaseBehavior
            try {
                awaitArtwork(actor, count)
                for (index in 0 until count) {
                    bridge.currentFrame = index
                    actor.onDraw(canvas, center, center)
                    if (pet == PetType.DIABLILLO && stage == PetStage.BABY) {
                        val x: Float = 250f * (index % 5) + 5f
                        val y: Float = 250f * (index / 5) + 5f
                        Canvas(details).drawBitmap(bitmap, x, y, null)
                        record("desktop", index.toString(), if (index == 0) 4 else null)
                        canvas.save()
                        canvas.scale(-1f, 1f, center, center)
                        actor.onDraw(canvas, center, center)
                        canvas.restore()
                        Canvas(details).drawBitmap(bitmap, x, y + 500f, null)
                        record("desktop_mirrored", index.toString())
                    } else {
                        record("desktop", index.toString(), if (index == 0) 4 else null)
                    }
                }
                bridge.currentFrame = 0
                return actor.careBaselineOffsetY ?: SIZE * .46f
            } finally { actor.destroy() }
        }

        private suspend fun awaitArtwork(actor: BaseBehavior, count: Int) {
            val atlas: String? = when {
                pet == PetType.ANGEL -> "angel_sheet_v4"
                pet == PetType.DIABLILLO && stage == PetStage.BABY -> "diablillo_frames"
                else -> null
            }
            val field = BaseBehavior::class.java.getDeclaredField(if (atlas == null) "frames" else "spriteSheetSpec")
                .apply { isAccessible = true }
            withTimeout(12_000) {
                if (atlas == null) {
                    while ((field.get(actor) as List<*>).count { it != null } != count) delay(25)
                } else {
                    while (field.get(actor) == null) delay(25)
                    val spec: PetAtlasSpec = field.get(actor) as PetAtlasSpec
                    check(spec.frameCount == count && spec.atlasPath == PetStageVisuals.assetFolder(pet, stage) + "/$atlas.png")
                }
            }
        }

        private suspend fun reviewCare(baseline: Float) {
            val pack = CarePoseLoader.load(context.assets, pet, stage)
            try {
                check(pack.spec.atlas.atlasPath == PetStageVisuals.assetFolder(pet, stage) + "/care_v1.png")
                val art: PetCare3dPreview.Art = requireNotNull(PetCare3dPreview.load(context, pet))
                ThirdGroupCareProbe(side, side, SIZE, baseline, issues).measure(pack, careRows, Canvas(preview), art)
                ThirdGroupCareProbe(320, 220, issues = issues).measure(pack, careRows, Canvas(preview), art)
                ThirdGroupCareProbe(240, 240, issues = issues).measure(pack, careRows, Canvas(preview), art)
                val desktop: SpeciesCareRenderer = SpeciesCareRenderer().apply { bloop3d = art }
                val room: CareSceneRenderer = CareSceneRenderer().apply { bloop3d = art }
                for (action in CareSceneAction.entries) for (reduced in listOf(false, true)) {
                    val scene: CareSceneController = CareSceneController(action, CareSceneMode.AUTOMATIC, pack.spec.timings.getValue(action))
                    scene.advance(scene.timing.durationMs / 2)
                    val name: String = action.name + if (reduced) "_reduced" else ""
                    room.draw(canvas, pack, scene, reducedMotion = reduced, gentle = false)
                    record("home_care", name)
                    if (action == CareSceneAction.REST && !reduced) {
                        panel.eraseColor(Color.TRANSPARENT)
                        room.draw(Canvas(panel), pack, scene, reducedMotion = false, gentle = false)
                        Canvas(panels).drawBitmap(panel, row / 2 * 320f, row % 2 * 220f, null)
                    }
                    desktop.draw(canvas, pack, scene, reduced = reduced, gentle = false, desktopSize = SIZE,
                        desktopBaselineOffsetY = baseline)
                    record("desktop_care", name)
                }
            } finally { pack.bitmap.recycle() }
        }

        private fun record(host: String, pose: String, column: Int? = null) {
            bitmap.getPixels(pixels, 0, side, 0, 0, side, side)
            var left = side
            var top = side
            var right = -1
            var bottom = -1
            var edge = 0
            var solid = 0
            for (i in pixels.indices) {
                val alpha: Int = pixels[i] ushr 24
                if (alpha <= 16) continue
                val x: Int = i % side
                val y: Int = i / side
                left = minOf(x, left)
                right = maxOf(x, right)
                top = minOf(y, top)
                bottom = maxOf(y, bottom)
                if (x == 0 || y == 0 || x == side - 1 || y == side - 1) {
                    edge++
                    if (alpha >= 128) solid++
                }
            }
            check(right >= left) { "$label $host $pose empty" }
            if (edge > 0) issues.add("$label $host $pose touches edge")
            val area = pixels.count { (it ushr 24) > 16 }
            if (column != null) {
                val key = "$pet/$host/$pose"
                val height = bottom - top + 1
                if (stage == PetStage.BABY) babyBodies[key] = height to area
                else {
                    val (babyHeight, babyArea) = babyBodies.getValue(key)
                    if (babyHeight >= height * .9f || babyArea >= area * .9f) issues.add("$key growth")
                }
            }
            report.appendLine(listOf(pet, stage, host, pose, side, right - left + 1, bottom - top + 1,
                left, top, side - right - 1, side - bottom - 1, edge, solid, area).joinToString(","))
            if (column != null) capture(column)
            bitmap.eraseColor(Color.TRANSPARENT)
        }

        private fun capture(column: Int) {
            val x: Float = column * CELL.toFloat()
            val y: Float = row * (CELL + LABEL).toFloat()
            val offset: Float = (CELL - side) / 2f
            val caption: String = listOf("Inicio", "Paseo", "Juego", "Descanso", "Escritorio", "Sueño")[column]
            sheet.drawBitmap(bitmap, x + offset, y + offset, paint)
            sheet.drawText("$label · $caption", x + 8, y + CELL + 15, paint)
        }

        fun release(): Unit = bitmap.recycle()
    }

    private companion object {
        const val SIZE: Int = 192
        const val CELL: Int = 270
        const val LABEL: Int = 24
    }
}
