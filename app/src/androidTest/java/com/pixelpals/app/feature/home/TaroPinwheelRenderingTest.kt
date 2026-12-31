package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.MotionEvent
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.core.visuals.TaroWardrobe
import com.pixelpals.app.database.HomeDecorationEntity
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Test

class TaroPinwheelRenderingTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val collection = context.packageName == "com.pixelpals.app.backupqacollection2" &&
        InstrumentationRegistry.getArguments().getString("disposablePackage") == context.packageName
    private val record = collection || context.packageName == "com.pixelpals.app.backupqataromolino"
    private val movie = record && InstrumentationRegistry.getArguments().getString("renderPinwheel") == "true"
    private val layouts = listOf(
        HomeDecorationEntity("taro", "ball", 0, 2),
        HomeDecorationEntity("taro", "pinwheel", 4, 0),
        HomeDecorationEntity("taro", "pinwheel", 2, 1),
    )

    @Test fun fromTheRealToyToASecondGustOrAQuietReturn() = runBlocking {
        withContext(Dispatchers.Main) {
            for (stage in PetStage.entries) for (toy in layouts.take(if (movie) 1 else layouts.size)) {
                val isolated = IsolatedHomeContext(context)
                val scene = HomeSceneView(isolated).apply {
                    layout(0, 0, 1000, 760)
                    reviewSeed = 376
                    reviewHour = if (toy.column == 4) 21 else 14
                    placements = if (toy.column == 2) listOf(toy,
                        HomeDecorationEntity("taro", "fern", 1, 1),
                        HomeDecorationEntity("taro", "ceramic_bowl", 3, 1)) else listOf(toy)
                }
                val image = Bitmap.createBitmap(1000, 760, Bitmap.Config.ARGB_8888)
                try {
                    if (collection) PetLook.CARTOGRAPHER.saveSelection(isolated, true)
                    for (look in listOf(false, true)) {
                        scene.loadPet(PetType.TARO, stage)
                        check(scene.switchGardener(look) { true })
                        check((scene.gardenerArt != null) == look)
                        if (collection && look) {
                            val art = requireNotNull(scene.gardenerArt)
                            check(art.look == PetLook.CARTOGRAPHER)
                            val pose = art.motion[16]
                            val color = pose.getPixel((pose.width * art.puff.x).toInt(), (pose.height * art.puff.y).toInt())
                            check(android.graphics.Color.alpha(color) > 160 &&
                                android.graphics.Color.red(color) > android.graphics.Color.green(color) + 25)
                        }
                        exercise(scene, image, toy, "$stage-" + if (look) "LOOK" else "BASE")
                        if (!movie && toy.column == 4) spontaneous(scene, image)
                    }
                    check(scene.playWithToy(toy.decorationId))
                    scene.previewReducedMotion = true
                    scene.advanceScene(50)
                    check(scene.objectPlay == null && !scene.playWithToy(toy.decorationId))
                    scene.previewReducedMotion = false
                    check(scene.playWithToy(toy.decorationId))
                    scene.placements = emptyList()
                    check(scene.objectPlay == null && scene.requestedToy == null)
                } finally {
                    if (collection) TaroWardrobe.restore(context)
                    scene.releasePet()
                    image.recycle()
                    isolated.clearPreferences()
                }
            }
        }
    }

    private fun spontaneous(scene: HomeSceneView, image: Bitmap) {
        val canvas = Canvas(image)
        val instinct = checkNotNull(scene.instinct)
        scene.onObject = { error("Restarted a spontaneous visit") }
        scene.onPet = { error("Opened care") }
        var answered = false
        var sawReaction = false
        for (tick in 1..3000) {
            scene.advanceScene(50)
            if (answered && !instinct.active) break
            val wheel = instinct.wheelPlay?.pinwheel ?: continue
            if (wheel.offering) {
                scene.draw(canvas)
                check(!answered && scene.performAccessibilityAction(com.pixelpals.app.R.id.companionRoomPlay, null))
                answered = wheel.answered
            }
            if (answered && wheel.frame == (if (wheel.baby) 19 else 38)) {
                scene.draw(canvas)
                sawReaction = true
            }
        }
        check(answered && sawReaction && !instinct.active && scene.requestedToy == null)
    }

    /** Dispatch to a detached view only. The optional export samples its clock every 50 ms. */
    private suspend fun exercise(scene: HomeSceneView, image: Bitmap, toy: HomeDecorationEntity, key: String) {
        check(!scene.isAttachedToWindow)
        val canvas = Canvas(image)
        val folder = if (movie) File(context.filesDir, "pinwheel/$key").apply { mkdirs() } else null
        val rows = StringBuilder("n,ms,phase,pose,x,y,time,rotation,puff,offering,answered,breeze,hub_x,hub_y\n")
        val milestones = floatArrayOf(.35f, .52f, .75f, .93f, 1.14f, 1.54f, 2.56f, 2.99f,
            3.40f, 3.86f, 4.12f, 4.45f, 4.89f, 5.19f)
        var sample = 0
        var opened = 0
        var starts = 0
        scene.onPet = { opened++ }
        scene.onObject = {
            check(it.id == toy.decorationId && scene.playWithToy(it.id))
            starts++
        }
        fun tap(x: Float, y: Float, at: Long, hold: Long = 50L, drag: Boolean = false) {
            fun send(action: Int, delay: Long, dx: Float = 0f) {
                val touch = MotionEvent.obtain(at, at + delay, action, x + dx, y, 0)
                try { scene.dispatchTouchEvent(touch) } finally { touch.recycle() }
            }
            send(MotionEvent.ACTION_DOWN, 0)
            if (drag) send(MotionEvent.ACTION_MOVE, 25, 30f)
            send(MotionEvent.ACTION_UP, hold)
        }
        scene.draw(canvas)
        tap(HomeGrid.centerX(toy.column), HomeGrid.centerY(toy.row), 0)
        val play = checkNotNull(scene.objectPlay) { "$key $toy tap" }
        val wheel = checkNotNull(play.pinwheel)
        val shouldAnswer = toy.column != 2
        var tested = false
        var n = 0
        for (tick in 1..700) {
            scene.advanceScene(50)
            check(!scene.isAttachedToWindow)
            val ms = tick * 50L
            val active = play.pose.active
            val finished = scene.objectPlay == null
            val checkpoint = active && sample < milestones.size && wheel.seconds >= milestones[sample]
            if (movie || checkpoint || finished) scene.draw(canvas)
            if (folder != null) {
                val phase = if (finished) "END" else if (active) "ACTION" else "APPROACH"
                val frame = if (active) wheel.frame else -1
                val x = if (active) (play.pose.x + play.lean).toString() else ""
                val y = if (active) play.pose.y.toString() else ""
                rows.appendLine("$n,$ms,$phase,$frame,$x,$y,${wheel.seconds},${wheel.rotation},${wheel.puff},${wheel.offering},${wheel.answered},${wheel.breeze},${wheel.hubX},${wheel.hubY}")
                withContext(Dispatchers.IO) { save(image, File(folder, "$n.jpg")) }
                n++
            }
            if (finished) break
            if (checkpoint) {
                if (record && !movie && (!collection || key.endsWith("-LOOK"))) save(image, File(context.cacheDir, "taro-$key-${toy.column}-$sample.jpg"))
                sample++
            }
            if (!tested && wheel.seconds >= 2.80f) {
                check(wheel.offering)
                tap(wheel.hubX, wheel.hubY, ms, drag = true)
                tap(wheel.hubX, wheel.hubY, ms + 100, hold = 1500)
                check(wheel.offering && starts == 1 && opened == 0)
                when (toy.column) {
                    0 -> tap(wheel.hubX, wheel.hubY, ms + 1800)
                    4 -> check(scene.performAccessibilityAction(com.pixelpals.app.R.id.companionRoomPlay, null))
                }
                check(wheel.answered == shouldAnswer && scene.objectPlay === play)
                if (shouldAnswer) check(!wheel.answerInvitation())
                tested = true
            }
        }
        check(tested && sample == milestones.size && scene.objectPlay == null && scene.requestedToy == null) {
            "$key $toy sample=$sample t=${wheel.seconds} tested=$tested"
        }
        check(starts == 1 && opened == 0 && toy in scene.placements)
        check(wheel.answered == shouldAnswer && !wheel.offering && wheel.rotation % 360f == 0f)
        if (folder != null) File(folder, "frames.csv").writeText(rows.toString())
    }

    private fun save(image: Bitmap, file: File) {
        file.outputStream().buffered().use { check(image.compress(Bitmap.CompressFormat.JPEG, 94, it)) }
    }
}
