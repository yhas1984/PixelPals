package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.MotionEvent
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.database.HomeDecorationEntity
import com.pixelpals.app.core.visuals.BloopIllusionist
import com.pixelpals.app.core.visuals.BloopIceCream
import com.pixelpals.app.core.visuals.BloopWardrobe
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Test

class BloopLanternRenderingTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val collection = context.packageName == "com.pixelpals.app.backupqacollection2" &&
        InstrumentationRegistry.getArguments().getString("disposablePackage") == context.packageName
    private val garment = if (collection) BloopIceCream else BloopIllusionist
    private val record = collection || context.packageName == "com.pixelpals.app.backupqabloopleft"
    private val movie = record && InstrumentationRegistry.getArguments().getString("renderLantern") == "true"
    private val edges = listOf("oak_shelf", "fern", "linen_bed", "ball", "ceramic_bowl", "mushrooms")
        .mapIndexed { i, id -> HomeDecorationEntity("bloop", id, i % 2 * 4, i / 2) }

    @Test fun hideInTheGlassAndCallBothAgesBackWithAndWithoutTheHat() = runBlocking {
        val prior = if (collection) BloopWardrobe.active(PetType.BLOOP) else null
        try {
            prior?.saveSelection(false)
            renderBothStages()
        } finally {
            prior?.saveSelection(true)
        }
    }

    private suspend fun renderBothStages() {
        withContext(Dispatchers.Main) {
            for (stage in PetStage.entries) for (count in (if (movie) listOf(0) else listOf(0, 1, 2, 6))) {
                val isolated = IsolatedHomeContext(context)
                val scene = HomeSceneView(isolated).apply {
                    layout(0, 0, 1000, 760)
                    reviewSeed = 376
                    reviewHour = if (count == 1) 21 else 14
                    placements = edges.take(count)
                }
                val image = Bitmap.createBitmap(1000, 760, Bitmap.Config.ARGB_8888)
                try {
                    for (look in listOf(false, true)) {
                        garment.preview(look)
                        scene.loadPet(PetType.BLOOP, stage)
                        val key = "$stage-" + if (look) "LOOK" else "BASE"
                        exercise(scene, image, key, count, look)
                    }
                } finally {
                    garment.preview(false)
                    scene.releasePet()
                    image.recycle()
                    isolated.clearPreferences()
                }
            }
        }
    }

    private fun tap(scene: HomeSceneView, x: Float, y: Float, at: Long, hold: Long = 50L,
                    drag: Boolean = false, cancel: Boolean = false) {
        fun send(action: Int, delay: Long, dx: Float = 0f) {
            val touch = MotionEvent.obtain(at, at + delay, action, x + dx, y, 0)
            try { scene.dispatchTouchEvent(touch) } finally { touch.recycle() }
        }
        send(MotionEvent.ACTION_DOWN, 0)
        if (drag) send(MotionEvent.ACTION_MOVE, 25, 30f)
        send(if (cancel) MotionEvent.ACTION_CANCEL else MotionEvent.ACTION_UP, hold)
    }

    /** Exercise the room and both art banks without opening an activity or sending device input. */
    private suspend fun exercise(scene: HomeSceneView, image: Bitmap, key: String, count: Int, look: Boolean) {
        check(!scene.isAttachedToWindow)
        val canvas = Canvas(image)
        val spot = scene.signatureSpot
        var opened = 0
        scene.onPet = { opened++ }
        scene.onObject = { opened++ }
        scene.draw(canvas)
        tap(scene, spot.x, spot.floor - .40f * spot.width, 0L)
        val visit = checkNotNull(scene.signatureVisit) { "$key $count lantern tap" }
        check(visit.illusionist == look)
        if (collection) check(scene.ghostLook == if (look) garment.look else null)
        val play = checkNotNull(visit.lantern)
        val folder = if (movie) File(context.filesDir, "lantern/$key").apply { mkdirs() } else null
        val rows = StringBuilder("n,ms,phase,pose,time,x,y,inside,scale,tilt,offering,answered,reply\n")
        val times = floatArrayOf(.41f, .88f, 1.48f, 1.75f, 2.22f, 2.52f, 2.98f)
        val replies = floatArrayOf(.22f, .51f, .86f, 1.18f, 1.40f, 1.78f)
        var sample = 0
        var n = 0
        for (tick in 1..900) {
            scene.advanceScene(50)
            check(!scene.isAttachedToWindow)
            val ms = tick * 50L
            val checkpoint = when {
                visit.phase == SignatureVisit.Phase.BOARD -> sample == 0 && visit.crossing >= .50f
                play.active && sample in 1..7 -> play.seconds >= times[sample - 1]
                play.active && sample in 8..13 -> play.reply >= replies[sample - 8]
                visit.phase == SignatureVisit.Phase.DISMOUNT -> sample == 14 && visit.crossing >= .31f || sample == 15 && visit.crossing >= .76f
                else -> false
            }
            if (checkpoint || movie) scene.draw(canvas)
            if (folder != null) {
                val phase = visit.phase
                val pose = if (play.playing) play.frame else -1
                val x = if (play.active) play.x.toString() else ""
                val y = if (play.active) play.y.toString() else ""
                rows.appendLine("$n,$ms,$phase,$pose,${play.seconds},$x,$y,${play.inside},${play.scale},${play.tilt},${play.offering},${play.answered},${play.reply}")
                withContext(Dispatchers.IO) { save(image, File(folder, "$n.jpg")) }
                n++
            }
            if (checkpoint) {
                if (record && !movie && (!collection || look)) save(image, File(context.cacheDir, "bloop-$key-$count-$sample.jpg"))
                if (sample == 5) {
                    tap(scene, play.glassX, play.glassY, ms)
                    check(!play.answered && opened == 0 && scene.signatureVisit === visit)
                }
                if (sample == 6) check(play.inside > .99f && play.scale < .65f)
                if (sample == 7) {
                    check(play.offering && visit.invitationLabel != null)
                    val x = play.glassX
                    val y = play.glassY
                    tap(scene, x, y, ms, drag = true)
                    tap(scene, x, y, ms + 100, hold = 1500)
                    tap(scene, x, y, ms + 1800, cancel = true)
                    check(play.offering && scene.signatureVisit === visit && opened == 0)
                    when (count) {
                        1 -> check(scene.performAccessibilityAction(com.pixelpals.app.R.id.companionRoomPlay, null))
                        0, 6 -> tap(scene, x, y, ms + 1900)
                    }
                    check(play.answered == (count != 2) && scene.signatureVisit === visit)
                    if (play.answered) {
                        check(!play.callBack() && visit.invitationLabel == null)
                        tap(scene, x, y, ms + 2020)
                        check(opened == 0 && scene.signatureVisit === visit) { "$key $count repeated tap opened care" }
                    }
                }
                sample++
            }
            if (scene.signatureVisit == null) break
        }
        check(sample == 16 && visit.phase == SignatureVisit.Phase.DONE && opened == 0) {
            "$key count=$count phase=${visit.phase} sample=$sample opened=$opened"
        }
        check(play.frame == 0 && play.scale == 1f && play.inside == 0f)
        check(visit.offsetX == 0f && visit.lift == 0f && !play.offering)
        scene.draw(canvas)
        tap(scene, 500f, 520f, 50000L)
        check(opened == 1)
        if (folder != null) File(folder, "frames.csv").writeText(rows.toString())
    }

    private fun save(image: Bitmap, file: File) {
        file.outputStream().buffered().use { check(image.compress(Bitmap.CompressFormat.JPEG, 94, it)) }
    }
}
