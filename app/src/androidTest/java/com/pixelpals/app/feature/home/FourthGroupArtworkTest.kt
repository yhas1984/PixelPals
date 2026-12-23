package com.pixelpals.app.feature.home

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
import com.pixelpals.app.feature.care.CarePosePack
import com.pixelpals.app.feature.care.SpeciesCareRenderer
import com.pixelpals.app.feature.care.PetCare3dPreview
import com.pixelpals.app.feature.care.YukiMeltArtLoader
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

/** Render the six variants before asserting so failed comparisons also leave visual evidence. */
@RunWith(AndroidJUnit4::class)
class FourthGroupArtworkTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val pets = listOf(PetType.YUKI, PetType.MENTA, PetType.TELA)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        color = Color.WHITE
        textSize = 15f
    }
    private val measurements = StringBuilder("pet,stage,host,pose,width,height,area16,edge16,left,top,right,bottom\n")
    private val care = StringBuilder("pet,stage,action,reduced,props,time_ms,host,width,height,outside16,outside128,max_overflow,edges\n")
    private val findings = mutableListOf<String>()
    private val babyHeights = mutableMapOf<String, Int>()
    private val regressions = mutableListOf<String>()

    private fun board(width: Int, height: Int): Bitmap =
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply { eraseColor(0xff26253a.toInt()) }

    private fun save(bitmap: Bitmap, name: String): Unit {
        File(context.cacheDir, "fourth-$name.png").outputStream().use {
            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
        }
    }

    @Test fun auditBothSurfaces(): Unit = runBlocking {
        val bodies = board(6 * 250, 6 * 264)
        val panels = board(4 * 320, 6 * 246)
        val objects = board(4 * 212, 3 * 222)
        val feeding = board(4 * 320, 6 * 246)
        val thermal = board(4 * 320, 2 * 246)
        val rooms = board(1500, 800)
        val bounds = board(1210, 4 * 350)
        try {
            Other3dArtwork.preloadDreams(context)
            withTimeout(12_000) {
                while ((0..2).any { Other3dArtwork.dreamCloud(it) == null }) delay(25)
            }
            for ((i, pet) in pets.withIndex()) {
                drawObjects(Canvas(objects), pet, i)
                for ((j, stage) in listOf(PetStage.BABY, PetStage.ADULT).withIndex()) {
                    val sample = Sample(pet, stage, (2 * i + j) * 264)
                    try {
                        val baseline = withContext(Dispatchers.Main) { sample.desktop(Canvas(bodies)) }
                        sample.room(Canvas(bodies), baseline)
                        sample.carePanels(Canvas(feeding), Canvas(panels), Canvas(thermal), Canvas(bounds), baseline)
                        withContext(Dispatchers.Main) { sample.drawScene(Canvas(rooms), i, j) }
                    } finally { sample.tile.recycle() }
                }
            }
            save(bodies, "stages")
            save(panels, "panels")
            save(objects, "objects")
            save(feeding, "feeding")
            save(thermal, "heat")
            save(rooms, "rooms")
            save(bounds, "bounds")
            File(context.cacheDir, "fourth-overflow.txt").writeText(findings.joinToString("\n"))
            File(context.cacheDir, "fourth-poses.csv").writeText(measurements.toString())
            File(context.cacheDir, "fourth-care.csv").writeText(care.toString())
            check(findings.isEmpty()) { findings.take(5).joinToString() }
            check(regressions.isEmpty()) { regressions.take(5).joinToString() }
            check(care.lines().count { it.isNotBlank() } == 1 + 6 * 3 * 2 * 6 * 2 * 21)
        } finally {
            listOf(bodies, feeding, panels, objects, thermal, rooms, bounds).forEach { it.recycle() }
        }
    }

    private fun drawObjects(output: Canvas, pet: PetType, row: Int): Unit {
        for ((column, name) in listOf("bed", "bowl", "toy", "signature").withIndex()) {
            val path = "home3d/starters/${pet.name.lowercase()}_$name.webp"
            val image = context.assets.open(path).use { requireNotNull(BitmapFactory.decodeStream(it)) }
            try {
                output.drawBitmap(image, 10f + 212 * column, 222f * row, paint)
                output.drawText("$pet · $name", 10f + 212 * column, 210f + 222 * row, paint)
            } finally { image.recycle() }
        }
    }

    private inner class Sample(val pet: PetType, val stage: PetStage, val y: Int) {
        private val scale = PetArtworkScale.speciesSize(pet, stage)
        private val side = PetArtworkScale.overlayWindowSize(pet, 192, stage)
        private val center = side / 2f
        val tile: Bitmap = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
        private val canvas = Canvas(tile)
        private val label = "$pet " + if (stage == PetStage.BABY) "bebé" else "adulto"
        private val pixels = IntArray(side * side)

        private fun measure(host: String, pose: String): Unit {
            tile.getPixels(pixels, 0, side, 0, 0, side, side)
            var left = side
            var top = side
            var right = -1
            var bottom = -1
            var edge = 0
            var area = 0
            for (i in pixels.indices) {
                if (pixels[i] ushr 24 <= 16) continue
                val x = i % side
                val row = i / side
                left = minOf(left, x)
                top = minOf(top, row)
                right = maxOf(right, x)
                bottom = maxOf(bottom, row)
                if (x == 0 || row == 0 || x == side - 1 || row == side - 1) edge++
                area++
            }
            check(area > 0) { "$label $host $pose empty" }
            val key = "$pet $host $pose"
            if (edge != 0) regressions.add("$label $key touches window")
            if ((host == "desktop" && pose == "0") || host == "home" || host == "desktop_body") {
                val height = bottom - top + 1
                if (stage == PetStage.BABY) babyHeights[key] = height
                else if (babyHeights.getValue(key) > height * .92f)
                    regressions.add("$key baby ${babyHeights[key]} / adult $height")
            }
            measurements.appendLine(listOf(pet, stage, host, pose, right - left + 1, bottom - top + 1,
                area, edge, left, top, side - right - 1, side - bottom - 1).joinToString(","))
        }

        private fun capture(output: Canvas, column: Int, name: String): Unit {
            output.drawBitmap(tile, column * 250f + 5, y.toFloat(), null)
            output.drawText("$label · $name", column * 250f + 6, y + 253f, paint)
        }

        suspend fun desktop(output: Canvas): Float {
            val bridge = TestPetBridge(context, pet, 192, PetArtworkScale.forPet(pet, stage), pet, stage)
            bridge.layout(0, 0, side, side)
            val actor = PetBehaviorFactory.create(pet, bridge, SeededPetRandom(12)) as BaseBehavior
            val field = BaseBehavior::class.java.getDeclaredField("spriteSheetSpec").apply { isAccessible = true }
            val bank = when (pet) {
                PetType.TELA -> if (stage == PetStage.BABY) "tela_motion_v2" else "tela_rest_v2"
                else -> pet.name.lowercase() + "_sheet_v1"
            }
            try {
                withTimeout(12_000) { while (field.get(actor) == null) delay(25) }
                val spec = field.get(actor) as PetAtlasSpec
                check(spec.atlasPath == PetStageVisuals.assetFolder(pet, stage) + "/$bank.png")
                val sheet = board(8 * 180, ((spec.frameCount + 7) / 8) * 195)
                try {
                    val grid = Canvas(sheet)
                    for (index in 0 until spec.frameCount) {
                        bridge.currentFrame = index
                        for (mirror in listOf(false, true)) {
                            tile.eraseColor(Color.TRANSPARENT)
                            canvas.save()
                            if (mirror) canvas.scale(-1f, 1f, center, center)
                            actor.onDraw(canvas, center, center)
                            canvas.restore()
                            measure(if (mirror) "mirror" else "desktop", index.toString())
                            if (mirror) continue
                            if (index == 0) capture(output, 4, "Escritorio")
                            val x = index % 8 * 180f
                            val top = index / 8 * 195f
                            grid.drawBitmap(tile, null, RectF(x, top, x + 180, top + 180), paint)
                            grid.drawText(index.toString(), x + 80, top + 192, paint)
                        }
                    }
                    save(sheet, "${pet.name.lowercase()}-${stage.id}")
                } finally { sheet.recycle() }
                bridge.currentFrame = 0
                return actor.careBaselineOffsetY ?: 192 * .46f
            } finally { actor.destroy() }
        }

        suspend fun room(output: Canvas, baseline: Float): Unit {
            val home = HomeLocomotion.load(context, pet, stage)
            val motion = CompanionMotion()
            fun draw(width: Float, ground: Float, clip: String?, time: Float = 0f) {
                val box = RectF(center - width / 2, center + ground - width * .96f,
                    center + width / 2, center + ground + width * .04f)
                tile.eraseColor(Color.TRANSPARENT)
                home.draw(canvas, paint, box, motion, false, clip, time)
            }
            val first = if (pet == PetType.TELA) "walk" else "idle"
            for ((index, clip) in listOf(first, "walk", "play").withIndex()) {
                draw(208f * scale, 83.68f, clip, if (index == 0) 0f else .38f)
                measure("home", if (index == 0) "initial" else clip)
                capture(output, index, listOf("Inicio", "Paseo", "Clip de juego")[index])
            }
            repeat(40) { motion.advanceScheduledRest(true, .1f) }
            draw(208f * scale, 83.68f, null)
            measure("home", "rest")
            capture(output, 3, "Descanso")
            draw(192f * scale * home.desktopSizeAdjustment, baseline, null)
            measure("desktop_body", "rest")
            capture(output, 5, "Sueño")
        }

        suspend fun drawScene(sheet: Canvas, column: Int, row: Int): Unit {
            val scene = HomeSceneView(context).apply {
                reviewSeed = 7
                reviewHour = 14
                temperatureReader = { 34f }
            }
            try {
                scene.loadPet(pet, stage)
                scene.layout(0, 0, 1000, 760)
                if (pet == PetType.TELA) check(scene.huntFly(1))
                repeat(100) { scene.advanceScene(16) }
                sheet.save()
                sheet.translate(500f * column, 400f * row)
                sheet.drawText(label, 6f, 396f, paint)
                sheet.scale(.5f, .5f)
                sheet.clipRect(0, 0, 1000, 760)
                scene.draw(sheet)
                sheet.restore()
            } finally { scene.releasePet() }
        }

        // Preserve the viewport dimensions but expose pixels that Android would clip.
        private fun drawBoundaries(sheet: Canvas, pack: CarePosePack, art: PetCare3dPreview.Art, baseline: Float) {
            if (pet == PetType.TELA) return
            val top = y / 264 * 350f
            val border = Paint().apply { color = Color.CYAN; style = Paint.Style.STROKE; strokeWidth = 1f }
            val renderer = SpeciesCareRenderer()
            for (column in 0..(if (pet == PetType.YUKI) 2 else 1)) {
                val desktop = column != 0
                val viewWidth = if (desktop) side else 320
                val viewHeight = if (desktop) side else 220
                val image = Bitmap.createBitmap(viewWidth + 80, viewHeight + 80, Bitmap.Config.ARGB_8888)
                try {
                    val surface = object : Canvas(image) {
                        override fun getWidth(): Int = viewWidth
                        override fun getHeight(): Int = viewHeight
                    }
                    surface.translate(40f, 40f)
                    val action = if (column == 2) CareSceneAction.PLAY else CareSceneAction.REST
                    renderer.bloop3d = if (column == 2) null else art
                    val scene = CareSceneController(action, CareSceneMode.AUTOMATIC, pack.spec.timings.getValue(action))
                    scene.advance(if (column == 2) 2250L else scene.timing.durationMs / 2)
                    renderer.draw(surface, pack, scene, false, false, desktopSize = if (desktop) 192 else null,
                        desktopBaselineOffsetY = if (desktop) baseline else null)
                    val left = 400f * column
                    sheet.drawBitmap(image, left, top, null)
                    sheet.drawRect(left + 40, top + 40, left + 40 + viewWidth, top + 40 + viewHeight, border)
                    val title = listOf("Inicio · cama", "Escritorio · cama", "Escritorio · juego sin 3D")[column]
                    sheet.drawText("$label · $title", left + 40, top + 333, paint)
                } finally { image.recycle() }
            }
        }

        suspend fun carePanels(feeding: Canvas, panels: Canvas, thermal: Canvas, bounds: Canvas, baseline: Float): Unit {
            val pack = CarePoseLoader.load(context.assets, pet, stage)
            val panel = Bitmap.createBitmap(320, 220, Bitmap.Config.ARGB_8888)
            try {
                check(pack.spec.atlas.atlasPath == PetStageVisuals.assetFolder(pet, stage) + "/care_v1.png")
                val art = requireNotNull(PetCare3dPreview.load(context, pet))
                drawBoundaries(bounds, pack, art, baseline)
                ThirdGroupCareProbe(side, side, 192, baseline, findings).measure(pack, care, panels, art)
                ThirdGroupCareProbe(320, 220, issues = findings).measure(pack, care, panels, art)
                ThirdGroupCareProbe(240, 240, issues = findings).measure(pack, care, panels, art)
                val renderer = CareSceneRenderer().apply { bloop3d = art }
                val surface = Canvas(panel)
                val top = y / 264 * 246f
                fun capture(sheet: Canvas, column: Int, title: String) {
                    sheet.drawBitmap(panel, column * 320f, top, null)
                    sheet.drawText("$label · $title", column * 320f + 8, top + 237, paint)
                }
                val feed = CareSceneAction.FEED
                val clip = requireNotNull(pack.spec.atlas.clip("feed"))
                for ((column, index) in clip.frames.distinct().withIndex()) {
                    val scene = CareSceneController(feed, CareSceneMode.AUTOMATIC, pack.spec.timings.getValue(feed))
                    scene.advance(clip.frames.indexOf(index) * clip.frameDurationMs.toLong())
                    panel.eraseColor(Color.TRANSPARENT)
                    renderer.draw(surface, pack, scene, false, false)
                    capture(feeding, column, "Comer $index")
                }
                for ((column, action) in listOf(CareSceneAction.FEED, CareSceneAction.PLAY,
                    CareSceneAction.CLEAN, CareSceneAction.REST).withIndex()) {
                    val scene = CareSceneController(action, CareSceneMode.AUTOMATIC, pack.spec.timings.getValue(action))
                    scene.advance(scene.timing.durationMs / 2)
                    panel.eraseColor(Color.TRANSPARENT)
                    renderer.draw(surface, pack, scene, false, false)
                    capture(panels, column, listOf("Comer", "Jugar", "Limpieza", "Descanso")[column])
                }
                if (pet == PetType.YUKI) {
                    val melt = requireNotNull(YukiMeltArtLoader.load(context.assets, stage))
                    try {
                        check(melt.stage == stage)
                        for ((i, time) in listOf(0f, .16f, .48f, .80f).withIndex()) {
                            panel.eraseColor(Color.TRANSPARENT)
                            renderer.draw(surface, pack, null, false, false, yukiMelt = melt, yukiMeltSeconds = time)
                            capture(thermal, i, if (i == 0) "Normal" else "Calor $time s")
                        }
                    } finally { melt.bitmap.recycle() }
                }
            } finally {
                panel.recycle()
                pack.bitmap.recycle()
            }
        }
    }
}
