package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.MotionEvent
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.core.visuals.NinjaArt
import com.pixelpals.app.core.visuals.MokiWardrobe
import com.pixelpals.app.database.HomeDecorationEntity
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Test

class MokiTerrariumRenderingTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val collection = context.packageName == "com.pixelpals.app.backupqacollection2" &&
        InstrumentationRegistry.getArguments().getString("disposablePackage") == context.packageName
    private val record = collection || context.packageName == "com.pixelpals.app.backupqamokitierra"
    private val movie = record && InstrumentationRegistry.getArguments().getString("renderTerrarium") == "true"
    private val edges = listOf("oak_shelf", "fern", "linen_bed", "ball", "ceramic_bowl", "mushrooms")
        .mapIndexed { i, id -> HomeDecorationEntity("moki", id, i % 2 * 4, i / 2) }

    @Test fun fourGripsThenOneStrikeOrEscapeEvenInTheLastCorner() = runBlocking {
        withContext(Dispatchers.Main) {
            val rooms = if (movie) listOf(0) else listOf(1, 2, 6)
            for (stage in PetStage.entries) for (count in rooms) {
                val isolated = IsolatedHomeContext(context)
                val scene = HomeSceneView(isolated).apply {
                    layout(0, 0, 1000, 760)
                    reviewSeed = 376
                    reviewHour = if (count == 1) 21 else 14
                    placements = edges.take(count)
                }
                val image = Bitmap.createBitmap(1000, 760, Bitmap.Config.ARGB_8888)
                try {
                    if (collection) {
                        // Startup may refresh reward previews during the first load. Exercise the isolated wardrobe.
                        PetLook.RANGER.saveSelection(isolated, true)
                        check(PetLook.RANGER.equipped())
                    }
                    scene.loadPet(PetType.MOKI, stage)
                    for (look in listOf(false, true)) {
                        check(scene.switchNinja(look) { true })
                        check((scene.ninjaArt != null) == look)
                        if (collection && look) verifyContacts(requireNotNull(scene.ninjaArt))
                        if (movie) renderDetached(scene, image, "$stage-" + if (look) "LOOK" else "BASE")
                        else exercise(scene, image, count, "$stage-$count-$look")
                    }
                } finally {
                    if (collection) MokiWardrobe.restore(context)
                    scene.releasePet()
                    image.recycle()
                    isolated.clearPreferences()
                }
            }
        }
    }

    private fun verifyContacts(art: NinjaArt) {
        check(art.look == PetLook.RANGER)
        val marks = requireNotNull(art.contacts)
        fun checkPoint(frame: Int, x: Float, y: Float, tongue: Boolean) {
            val sprite = art.motion[frame]
            val color = sprite.getPixel((x * sprite.width).toInt(), (y * sprite.height).toInt())
            val red = android.graphics.Color.red(color)
            val green = android.graphics.Color.green(color)
            check(android.graphics.Color.alpha(color) > 160 && if (tongue) red > green + 25 else green > red) {
                "Missed contact on frame $frame ($x, $y)"
            }
        }
        marks.pads.forEachIndexed { index, pad -> checkPoint(8 + index, pad.x, pad.y, false) }
        checkPoint(14, art.tip.x, art.tip.y, true)
        checkPoint(15, marks.curled.x, marks.curled.y, true)
    }

    /** Fixed 50 ms steps. No activity, window, presentation clock or device input. */
    private suspend fun renderDetached(scene: HomeSceneView, image: Bitmap, key: String) {
        check(!scene.isAttachedToWindow)
        val folder = File(context.filesDir, "terrarium/$key").apply { mkdirs() }
        val canvas = Canvas(image)
        val rows = StringBuilder("n,ms,phase,pose,x,y,grip,bug_x,bug_y,offering,answered,striking,perch_x,perch_y\n")
        var care = 0
        scene.onPet = { care++ }
        scene.draw(canvas)
        fun tap(x: Float, y: Float, at: Long) {
            for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
                val touch = MotionEvent.obtain(at, at + if (action == MotionEvent.ACTION_DOWN) 0 else 40, action, x, y, 0)
                try { scene.dispatchTouchEvent(touch) } finally { touch.recycle() }
            }
        }
        val spot = scene.signatureSpot
        tap(spot.x, spot.floor - .4f * spot.width, 0L)
        val visit = checkNotNull(scene.signatureVisit)
        val play = checkNotNull(visit.terrarium)
        var n = 0
        for (tick in 1..700) {
            scene.advanceScene(50)
            if (scene.signatureVisit == null) break
            check(!scene.isAttachedToWindow)
            val ms = tick * 50L
            val phase = visit.phase
            val pose = if (visit.pose.active) play.frame else -1
            val x = if (visit.pose.active) (visit.pose.x + visit.offsetX).toString() else ""
            val y = if (visit.pose.active) (visit.pose.y + visit.floorOffset - visit.lift).toString() else ""
            rows.appendLine("$n,$ms,$phase,$pose,$x,$y,${play.grip},${play.insectX},${play.insectY},${play.offering},${play.answered},${play.striking},${play.perchX},${play.perchY}")
            scene.draw(canvas)
            withContext(Dispatchers.IO) {
                File(folder, "$n.jpg").outputStream().buffered().use {
                    check(image.compress(Bitmap.CompressFormat.JPEG, 92, it))
                }
            }
            n++
            if (!play.answered && play.seconds >= 4.18f) {
                tap(play.insectX, play.insectY, ms)
                check(play.answered && care == 0 && scene.signatureVisit === visit)
            }
        }
        check(visit.phase == SignatureVisit.Phase.DONE && play.answered && care == 0)
        scene.draw(canvas)
        tap(500f, 550f, 40000L)
        check(care == 1)
        File(folder, "frames.csv").writeText(rows.toString())
    }

    private fun exercise(scene: HomeSceneView, image: Bitmap, count: Int, key: String) {
        val canvas = Canvas(image)
        scene.draw(canvas)
        val spot = scene.signatureSpot
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val touch = MotionEvent.obtain(0L, 50L, action, spot.x, spot.floor - .27f * spot.width, 0)
            try { scene.dispatchTouchEvent(touch) } finally { touch.recycle() }
        }
        val visit = checkNotNull(scene.signatureVisit) { "Terrarium tap lost $key" }
        val tank = checkNotNull(visit.terrarium)
        val milestones = listOf(.865f, 1.13f, 1.42f, 1.70f, 2.54f, 2.82f, 4.18f, 4.49f, 4.77f, 4.94f, 5.19f, 6.60f, 7.63f, 8.00f)
        var care = 0
        scene.onPet = { care++ }
        var sample = 0
        for (tick in 0..900) {
            if (scene.signatureVisit == null) break
            scene.advanceScene(40)
            if (sample >= milestones.size || tank.seconds < milestones[sample]) continue
            scene.draw(canvas)
            when (sample) {
                in 0..3 -> {
                    check(tank.grip == sample && !tank.catchInsect())
                    check(tank.gripX in 0f..1000f && tank.gripY in 0f..760f)
                }
                4 -> check(tank.perched && !tank.offering && tank.frame == 0)
                5 -> check(tank.frame == 0 && tank.camouflage > .9f)
                6 -> {
                    check(tank.offering)
                    fun send(action: Int, ms: Long, dx: Float = 0f) {
                        val tap = MotionEvent.obtain(100L, 100L + ms, action, tank.insectX + dx, tank.insectY, 0)
                        try { scene.dispatchTouchEvent(tap) } finally { tap.recycle() }
                    }
                    send(MotionEvent.ACTION_DOWN, 0)
                    send(MotionEvent.ACTION_MOVE, 25, 30f)
                    send(MotionEvent.ACTION_UP, 60)
                    send(MotionEvent.ACTION_DOWN, 0)
                    send(MotionEvent.ACTION_UP, 1500)
                    check(tank.offering && scene.signatureVisit === visit && care == 0)
                    when (count) {
                        1 -> {
                            send(MotionEvent.ACTION_DOWN, 0)
                            send(MotionEvent.ACTION_UP, 60)
                        }
                        6 -> check(scene.performAccessibilityAction(com.pixelpals.app.R.id.companionRoomPlay, null))
                    }
                    check(tank.answered == (count != 2) && scene.signatureVisit === visit && care == 0)
                }
                7 -> if (tank.answered) check(tank.frame == 13 && !tank.catchInsect())
                8, 9 -> if (tank.answered) {
                    check(tank.striking && tank.frame == sample + 6) { "$key ${tank.seconds}, ${tank.frame}" }
                    check(tank.insectX in 0f..1000f && tank.insectY in 0f..760f)
                } else check(!tank.striking && tank.offering)
                10 -> if (tank.answered) check(tank.frame == 16 && tank.bugAlpha == 0f)
                11 -> check(!tank.offering && tank.bugAlpha == 0f && tank.perched)
                12 -> check(tank.frame == 18)
                13 -> check(tank.frame == 19 && tank.lift == 0f)
            }
            if (record && (!collection || key.endsWith("-true"))) File(context.cacheDir, "moki-$key-$sample.jpg").outputStream().use {
                check(image.compress(Bitmap.CompressFormat.JPEG, 96, it))
            }
            sample++
        }
        check(sample == milestones.size && visit.phase == SignatureVisit.Phase.DONE) { key }
        check(visit.objectX == spot.x && visit.offsetX == 0f)
    }
}
