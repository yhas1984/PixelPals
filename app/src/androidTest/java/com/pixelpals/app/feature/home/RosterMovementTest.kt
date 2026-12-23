package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.motion.SeededPetRandom
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.feature.overlay.behavior.BaseBehavior
import com.pixelpals.app.feature.overlay.behavior.PetBehaviorFactory
import com.pixelpals.app.feature.overlay.behavior.TestPetBridge
import java.io.File
import kotlin.math.hypot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Test
import org.junit.runner.RunWith

/** Moving cameras keep the actor in view. Distances are measured before camera translation. */
@RunWith(AndroidJUnit4::class)
class RosterMovementTest {
    // Optional 10 Hz strips for reviewing tempo between the eight contact samples.
    private val playback = InstrumentationRegistry.getArguments().getString("motionPlayback") == "true"
    private val sampleCount = if (playback) 64 else 8
    private val context = IsolatedHomeContext(InstrumentationRegistry.getInstrumentation().targetContext)
    private val roomActor = HomeSceneView::class.java.getDeclaredMethod("drawCompanion", Canvas::class.java)
        .apply { isAccessible = true }
    private val loading = BaseBehavior::class.java.getDeclaredField("isLoading").apply { isAccessible = true }
    private val rows = StringBuilder("pet,stage,host,sample,tick,x,y,distance,frame,left,top,right,bottom,area,edge\n")
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        color = Color.WHITE
        textSize = 14f
    }
    private val groups = listOf(
        listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI),
        listOf(PetType.MOKI, PetType.TARO, PetType.PATITO),
        listOf(PetType.BLOOP, PetType.ANGEL, PetType.DIABLILLO),
        listOf(PetType.YUKI, PetType.MENTA, PetType.TELA)
    )

    @Test fun compareMovementOnBothSurfaces(): Unit = runBlocking {
        try {
            CompanionPreferences(context).apply {
                reducedMotion = false
                restSchedule = restSchedule.copy(enabled = false, followDoNotDisturb = false)
            }
            check(groups.flatten().toSet() == PetType.entries.toSet())
            withContext(Dispatchers.Main) {
                for ((index, pets) in groups.withIndex()) for (desktop in listOf(false, true)) {
                    if (playback) renderStrips(index, pets, desktop) else renderGroup(index, pets, desktop)
                }
            }
        } finally {
            File(context.cacheDir, "movement.csv").writeText(rows.toString())
            context.clearPreferences()
        }
    }

    @Test fun climbingAndDashingRetainFractionalPixels(): Unit = runBlocking {
        withContext(Dispatchers.Main) {
            for (stage in PetStage.entries) {
                val pet = PetType.DIABLILLO
                val bridge = TestPetBridge(context, pet, 192, PetArtworkScale.forPet(pet, stage), pet, stage)
                val actor = PetBehaviorFactory.create(pet, bridge, SeededPetRandom(12)) as BaseBehavior
                try {
                    withTimeout(12_000) { while (loading.getBoolean(actor)) delay(25) }
                    val enter = actor.javaClass.getDeclaredMethod("startClimbing", Boolean::class.javaPrimitiveType)
                        .apply { isAccessible = true }
                    for (hz in listOf(30, 60, 120, 144)) {
                        val params = bridge.getWindowParams()
                        params.y = 1200
                        enter.invoke(actor, false)
                        val frames = mutableSetOf<Int>()
                        repeat(hz) {
                            actor.updateIdle(1f / hz)
                            frames += bridge.currentFrame
                        }
                        check(params.y in 1079..1081 && frames == setOf(4, 5, 6)) {
                            "$stage $hz Hz climb y=${params.y} frames=$frames"
                        }
                        params.x = 100
                        actor.onFling(800f, 0f)
                        repeat(hz / 2) { actor.updateIdle(1f / hz) }
                        check(params.x in 379..381) { "$stage $hz Hz dash x=${params.x}" }
                    }
                } finally { actor.destroy() }
            }
        }
    }

    private suspend fun renderStrips(index: Int, pets: List<PetType>, desktop: Boolean) {
        val board = Bitmap.createBitmap(8 * 256, 8 * 256, Bitmap.Config.ARGB_8888)
        val sheet = Canvas(board)
        val host = if (desktop) "desktop" else "home"
        try {
            for ((i, pet) in pets.withIndex()) for ((j, stage) in PetStage.entries.withIndex()) {
                board.eraseColor(if (desktop) Color.rgb(32, 38, 58) else Color.rgb(43, 37, 61))
                val run = Run(pet, stage, host, sheet, 0f)
                try { if (desktop) run.desktop() else run.home() } finally { run.tile.recycle() }
                val sequence = 12 * index + 4 * i + (if (desktop) 2 else 0) + j
                File(context.cacheDir, "sequence-$sequence.png").outputStream().use {
                    check(board.compress(Bitmap.CompressFormat.PNG, 100, it))
                }
            }
        } finally { board.recycle() }
    }

    private suspend fun renderGroup(index: Int, pets: List<PetType>, desktop: Boolean) {
        val board = Bitmap.createBitmap(1400, 1000, Bitmap.Config.ARGB_8888)
        val sheet = Canvas(board)
        val host = if (desktop) "desktop" else "home"
        try {
            board.eraseColor(Color.rgb(38, 37, 58))
            val captions = if (desktop) List(8) { "+${it * 150} ms" }
                else listOf("Salida", "Giro", "Paso 1", "Paso 2", "Paso 3", "Paso 4", "Frenada", "Llegada")
            captions.forEachIndexed { column, text -> sheet.drawText(text, 155f + column * 160, 24f, paint) }
            for ((i, pet) in pets.withIndex()) for ((j, stage) in PetStage.entries.withIndex()) {
                val y = 33f + (i * 2 + j) * 160
                sheet.drawText(pet.name, 8f, y + 71, paint)
                sheet.drawText(if (stage == PetStage.BABY) "Bebé" else "Adulto", 8f, y + 91, paint)
                val run = Run(pet, stage, host, sheet, y)
                try { if (desktop) run.desktop() else run.home() } finally { run.tile.recycle() }
            }
            File(context.cacheDir, "motion-$host-$index.png").outputStream().use {
                check(board.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
        } finally { board.recycle() }
    }

    private inner class Run(val pet: PetType, val stage: PetStage, val host: String, val sheet: Canvas, val row: Float) {
        val side = if (host == "desktop") PetArtworkScale.overlayWindowSize(pet, 192, stage) else 360
        val tile = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
        private val canvas = Canvas(tile)
        private val pixels = IntArray(side * side)
        private var column = 0

        private fun record(tick: Int, x: Float, y: Float, distance: Float, frame: Int) {
            tile.getPixels(pixels, 0, side, 0, 0, side, side)
            var left = side
            var right = -1
            var top = side
            var bottom = -1
            var area = 0
            var edge = 0
            for (i in pixels.indices) {
                if (pixels[i] ushr 24 < 128) continue
                val u = i % side
                val v = i / side
                left = minOf(left, u)
                right = maxOf(right, u)
                top = minOf(top, v)
                bottom = maxOf(bottom, v)
                if (u == 0 || v == 0 || u == side - 1 || v == side - 1) edge++
                area++
            }
            rows.appendLine("$pet,$stage,$host,$column,$tick,$x,$y,$distance,$frame,$left,$top,$right,$bottom,$area,$edge")
            check(edge == 0) { "$pet $stage $host $column touches boundary ($edge)" }
            check(area > 0) { "$pet $stage $host $column empty" }
            if (pet == PetType.GINGER && stage == PetStage.BABY && (frame in 4..18 || host == "home")) {
                // Check faint detached lines above the ears, below the opaque threshold.
                val stray = (0 until (top - 6).coerceAtLeast(0) * side).any { pixels[it] ushr 24 >= 12 }
                check(!stray) { "$host kitten sample $column has a strip above the ears" }
            }
            val half = (if (host == "desktop") side * .29f else 80f) * if (playback) 1.4f else 1f
            val cx = if (playback) 128f + 256 * (column % 8) else 190f + 160 * column
            val cy = if (playback) 142f + 256 * (column / 8) else row + 80
            if (playback) {
                val view = if (host == "desktop") "Escritorio" else "Inicio"
                val age = if (stage == PetStage.BABY) "Bebé" else "Adulto"
                sheet.drawText("$pet    ·    $view    /    $age", cx - 110, cy - 116, paint)
            }
            sheet.drawBitmap(tile, null, RectF(cx - half, cy - half, cx + half, cy + half), paint)
            column++
            tile.eraseColor(Color.TRANSPARENT)
        }

        suspend fun home() {
            val scene = HomeSceneView(context).apply { reviewSeed = 42; reviewHour = 14; layout(0, 0, 1000, 760) }
            try {
                scene.loadPet(pet, stage)
                fun read(name: String) = HomeSceneView::class.java.getDeclaredField(name).apply { isAccessible = true }.get(scene)
                val motion = read("motion") as CompanionMotion
                val web = (read("web") as TelaHomeWeb).takeIf { pet == PetType.TELA }
                if (web != null) web.hunt(1) else motion.visitPoint(175f, motion.y)
                val size = CompanionRestPreview.HOME_ACTOR_SIZE * PetArtworkScale.speciesSize(pet, stage)
                for (tick in 0..800) {
                    if (tick > 0) scene.advanceScene(20)
                    val distance = web?.distanceTravelled ?: motion.distanceTravelled
                    val x = web?.x ?: motion.x
                    val y = web?.y ?: motion.y
                    val sample = if (playback) tick == column * 5 else when (column) {
                        0 -> true
                        1 -> if (web == null) motion.isTurning && motion.turnElapsed >= motion.turnDurationSeconds * .45f else tick >= 12
                        in 2..5 -> distance >= size * (.10f + (column - 2) * .105f)
                        6 -> if (web == null) x <= 181f else distance >= 145f
                        else -> if (web == null) !motion.isApproaching else web.isEating
                    }
                    if (!sample) continue
                    canvas.save()
                    canvas.translate(180f - x, (if (web == null) 311f else 180f) - y)
                    roomActor.invoke(scene, canvas)
                    canvas.restore()
                    record(tick, x, y, distance, -1)
                    if (column == sampleCount) break
                }
                check(column == sampleCount) { "$pet $stage home $column ${motion.activity} ${motion.x} ${web?.distanceTravelled}" }
            } finally { scene.releasePet() }
        }

        suspend fun desktop() {
            val bridge = TestPetBridge(context, pet, 192, PetArtworkScale.forPet(pet, stage), pet, stage)
            bridge.layout(0, 0, side, side)
            val params = bridge.getWindowParams()
            params.y = bridge.groundY
            bridge.updateWindowLayout(params)
            val actor = PetBehaviorFactory.create(pet, bridge, SeededPetRandom(12)) as BaseBehavior
            try {
                withTimeout(12_000) { while (loading.getBoolean(actor)) delay(25) }
                var distance = 0f
                var started = -1
                for (tick in 0..3600) {
                    val x = params.x
                    val y = params.y
                    actor.updateIdle(1f / 60)
                    if (tick < 4) continue
                    val step = hypot((params.x - x).toFloat(), (params.y - y).toFloat())
                    distance += step
                    if (started < 0 && distance >= 4f) started = tick
                    if (started < 0 || tick - started != column * (if (playback) 6 else 9)) continue
                    actor.onDraw(canvas, side / 2f, side / 2f)
                    record(tick, params.x.toFloat(), params.y.toFloat(), distance, bridge.currentFrame)
                    if (column == sampleCount) break
                }
                if (pet == PetType.MENTA) check(distance > 30f) { "Slow departure ($distance)" }
                check(column == sampleCount) { "$pet $stage desktop $column ${bridge.state} $distance" }
            } finally { actor.destroy() }
        }
    }
}
