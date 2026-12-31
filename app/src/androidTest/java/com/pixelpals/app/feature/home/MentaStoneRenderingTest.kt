package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.MotionEvent
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.database.HomeDecorationEntity
import com.pixelpals.app.core.visuals.AtlasOutfit
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Test

class MentaStoneRenderingTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val collection = context.packageName == "com.pixelpals.app.backupqacollection2" &&
        InstrumentationRegistry.getArguments().getString("disposablePackage") == context.packageName
    private val outfit = if (collection) AtlasOutfit.SILK_DANCER else AtlasOutfit.PRINCESS
    private val record = collection || context.packageName == "com.pixelpals.app.backupqamentastone"
    private val movie = record && InstrumentationRegistry.getArguments().getString("renderStone") == "true"
    private val edges = listOf("oak_shelf", "fern", "linen_bed", "ball", "ceramic_bowl", "mushrooms")
        .mapIndexed { i, id -> HomeDecorationEntity("menta", id, i % 2 * 4, i / 2) }

    @Test fun slitherOntoTheStoneAndInviteTheButterflyOnce() = runBlocking {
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
                AtlasOutfit.restore(isolated)
                try {
                    for (look in listOf(false, true)) {
                        outfit.saveSelection(look)
                        scene.loadPet(PetType.MENTA, stage)
                        check(scene.atlasOutfit == if (look) outfit else null)
                        val key = "$stage-" + if (look) "LOOK" else "BASE"
                        exercise(scene, image, key, count, look)
                    }
                } finally {
                    AtlasOutfit.restore(context)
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
        val visit = checkNotNull(scene.signatureVisit) { "$key $count stone tap" }
        val play = checkNotNull(visit.stone)
        check(play.princess == look) { "$key wardrobe" }
        val folder = if (movie) File(context.filesDir, "stone/$key").apply { mkdirs() } else null
        val rows = StringBuilder("n,ms,phase,pose,time,x,y,noseX,noseY,tailX,tailY,wingX,wingY,reveal,tilt,offering,answered,reply\n")
        val times = floatArrayOf(.69f, 1.31f, 1.94f, 2.40f, 2.94f, 3.28f)
        val replies = if (count == 2) floatArrayOf(.26f, .77f, 1.14f, 1.51f, 2.14f, 2.69f)
            else floatArrayOf(.52f, 1.16f, 1.87f, 2.55f, 3.25f, 4.64f)
        var sample = 0
        var n = 0
        for (tick in 1..900) {
            scene.advanceScene(50)
            check(!scene.isAttachedToWindow)
            val ms = tick * 50L
            val checkpoint = when {
                visit.phase == SignatureVisit.Phase.BOARD -> sample == 0 && visit.crossing >= .30f || sample == 1 && visit.crossing >= .73f
                play.active && sample in 2..7 -> play.seconds >= times[sample - 2]
                play.active && sample in 8..13 -> play.reply >= replies[sample - 8]
                visit.phase == SignatureVisit.Phase.DISMOUNT -> sample == 14 && visit.crossing >= .31f || sample == 15 && visit.crossing >= .76f
                else -> false
            }
            if (checkpoint || movie) scene.draw(canvas)
            if (folder != null) {
                val phase = visit.phase
                val pose = if (play.playing) play.frame else -1
                val x = if (play.active) play.actorX.toString() else ""
                val y = if (play.active) play.ground.toString() else ""
                rows.appendLine("$n,$ms,$phase,$pose,${play.seconds},$x,$y,${play.noseX},${play.noseY},${play.tailX},${play.tailY},${play.butterflyX},${play.butterflyY},${play.reveal},${play.tilt},${play.offering},${play.answered},${play.reply}")
                withContext(Dispatchers.IO) { save(image, File(folder, "$n.jpg")) }
                n++
            }
            if (checkpoint) {
                if (record && !movie && (!collection || look)) save(image, File(context.cacheDir, "menta-$key-$count-$sample.jpg"))
                if (sample == 5) {
                    tap(scene, play.butterflyX, play.butterflyY, ms)
                    check(!play.answered && opened == 0 && scene.signatureVisit === visit)
                }
                if (sample == 6) check(play.reveal == 1f && play.offering)
                if (sample == 7) {
                    check(play.offering && visit.invitationLabel != null)
                    val x = play.butterflyX
                    val y = play.butterflyY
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
                        check(!play.invite() && visit.invitationLabel == null)
                        tap(scene, x, y, ms + 2020)
                        check(opened == 0 && scene.signatureVisit === visit) { "$key $count repeated tap opened care" }
                    }
                }
                if (sample == 9 && play.answered && visit.baby) {
                    check(play.onTail && kotlin.math.abs(play.butterflyX - play.tailX) < .01f)
                    check(kotlin.math.abs(play.butterflyY - play.tailY) < .01f)
                }
                if (sample == 11 && play.answered) {
                    check(play.onNose && kotlin.math.abs(play.butterflyX - play.noseX) < .01f)
                    check(kotlin.math.abs(play.butterflyY - play.noseY) < .01f)
                }
                sample++
            }
            if (scene.signatureVisit == null) break
        }
        check(sample == 16 && visit.phase == SignatureVisit.Phase.DONE && opened == 0) {
            "$key count=$count phase=${visit.phase} sample=$sample opened=$opened"
        }
        check(play.frame == 0 && play.stoneX == spot.x && play.width == spot.width)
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
