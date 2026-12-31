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

class TelaLoomRenderingTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val collection = context.packageName == "com.pixelpals.app.backupqacollection2" &&
        InstrumentationRegistry.getArguments().getString("disposablePackage") == context.packageName
    private val outfit = if (collection) AtlasOutfit.CLOCKMAKER else AtlasOutfit.SEAMSTRESS
    private val record = collection || context.packageName == "com.pixelpals.app.backupqatelaloom"
    private val movie = record && InstrumentationRegistry.getArguments().getString("renderLoom") == "true"
    private val edges = listOf("oak_shelf", "fern", "linen_bed", "ball", "ceramic_bowl", "mushrooms")
        .mapIndexed { i, id -> HomeDecorationEntity("tela", id, i % 2 * 4, i / 2) }

    @Test fun spinASilkHeartAndSpringFromTheWebOnce() = runBlocking {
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
                        scene.loadPet(PetType.TELA, stage)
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

    @Test fun feedingInterruptsTheWeaveAndRestoresTheUpperFly() = runBlocking {
        withContext(Dispatchers.Main) {
            for (stage: PetStage in PetStage.entries) {
                val isolated: IsolatedHomeContext = IsolatedHomeContext(context)
                val scene: HomeSceneView = HomeSceneView(isolated).apply {
                    layout(0, 0, 1000, 760)
                    reviewSeed = 376
                    reviewHour = 14
                }
                AtlasOutfit.restore(isolated)
                try {
                    outfit.saveSelection(collection)
                    scene.loadPet(PetType.TELA, stage)
                    check(scene.atlasOutfit == if (collection) outfit else null)
                    check(scene.useSignature())
                    val play: TelaLoomPlay = checkNotNull(scene.signatureVisit?.loom)
                    var ticks: Int = 0
                    while (!play.offering && ticks++ < 500) scene.advanceScene(50)
                    val fly: WebPoint = TelaHomeWeb.NODES[TelaHomeWeb.FLY_NODES[2]]
                    check(play.offering && play.flyY(fly) < 0f)
                    var requested: Int = -1
                    scene.onWebHuntRequested = { requested = it }
                    tap(scene, fly.x, fly.y, 1000L)
                    check(requested == -1)
                    check(scene.huntFly(0) && scene.signatureVisit == null)
                    scene.cancelWebHunt()
                    tap(scene, fly.x, fly.y, 2000L)
                    check(requested == 2)
                    check(!scene.performAccessibilityAction(com.pixelpals.app.R.id.companionRoomPlay, null))
                } finally {
                    AtlasOutfit.restore(context)
                    scene.releasePet()
                    isolated.clearPreferences()
                }
            }
        }
    }

    /** Exercise the room and both art banks without opening an activity or sending device input. */
    private suspend fun exercise(scene: HomeSceneView, image: Bitmap, key: String, count: Int, look: Boolean) {
        check(!scene.isAttachedToWindow)
        var hunts: Int = 0
        scene.onWebHuntRequested = { hunts++ }
        val canvas = Canvas(image)
        val spot = scene.signatureSpot
        var opened = 0
        scene.onPet = { opened++ }
        scene.onObject = { opened++ }
        scene.draw(canvas)
        tap(scene, spot.x, spot.floor - .40f * spot.width, 0L)
        val visit = checkNotNull(scene.signatureVisit) { "$key $count loom tap" }
        val play = checkNotNull(visit.loom)
        check(play.seamstress == (look && !collection) && play.clockmaker == (look && collection)) { "$key wardrobe" }
        val folder = if (movie) File(context.filesDir, "loom/$key").apply { mkdirs() } else null
        val rows = StringBuilder("n,ms,phase,pose,time,x,y,stitch,sag,lift,roll,offering,answered,reply\n")
        val times: FloatArray = floatArrayOf(.41f, 1.80f, 3.42f, 5.55f, 6.61f, 6.97f)
        val replies: FloatArray = if (count == 2) floatArrayOf(.11f, .29f, .47f, .65f, .86f, 1.04f)
            else if (visit.baby) floatArrayOf(.16f, .68f, 1.13f, 1.48f, 1.91f, 2.44f)
            else floatArrayOf(.16f, .66f, .93f, 1.21f, 1.67f, 2.44f)
        var sample = 0
        var n = 0
        for (tick in 1..900) {
            scene.advanceScene(50)
            check(!scene.isAttachedToWindow)
            val ms = tick * 50L
            if (play.active && play.stitch == 1f && !play.answered) {
                check(kotlin.math.abs(play.roll) < .001f && play.lift == 0f && play.spring == 0f)
            }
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
                val x = if (play.playing) play.x.toString() else ""
                val y = if (play.playing) play.feet.toString() else ""
                rows.appendLine("$n,$ms,$phase,$pose,${play.seconds},$x,$y,${play.stitch},${play.spring},${play.lift},${play.roll},${play.offering},${play.answered},${play.reply}")
                withContext(Dispatchers.IO) { save(image, File(folder, "$n.jpg")) }
                n++
            }
            if (checkpoint) {
                if (record && !movie && (!collection || look)) save(image, File(context.cacheDir, "tela-$key-$count-$sample.jpg"))
                if (sample == 5) {
                    tap(scene, 500f, play.jewelY, ms)
                    check(!play.answered && opened == 0 && scene.signatureVisit === visit)
                }
                if (sample == 6) check(play.stitch == 1f && play.offering)
                if (sample == 7) {
                    check(play.offering && visit.invitationLabel != null)
                    val x = 500f
                    val y = play.jewelY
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
                        check(!play.pluck() && visit.invitationLabel == null)
                        tap(scene, x, y, ms + 2020)
                        check(opened == 0 && scene.signatureVisit === visit) { "$key $count repeated tap opened care" }
                    }
                }
                if (sample == 8 && play.answered) check(play.spring > 20f && play.lift == 0f)
                if (sample == 9 && play.answered) check(play.lift > 42f)
                if (sample == 10 && play.answered && !visit.baby) check(kotlin.math.abs(play.roll) in 130f..230f)
                if (sample == 11 && play.answered && visit.baby) check(play.lift > 35f)
                sample++
            }
            if (scene.signatureVisit == null) break
        }
        check(hunts == 0 && sample == 16 && visit.phase == SignatureVisit.Phase.DONE && opened == 0) {
            "$key count=$count phase=${visit.phase} sample=$sample opened=$opened"
        }
        check(play.frame == -1 && !play.playing && play.spot == spot)
        check(visit.offsetX == 0f && visit.lift == 0f && !play.offering)
        scene.draw(canvas)
        tap(scene, 500f, 520f, 50000L)
        check(opened == 1)
        val fly: WebPoint = TelaHomeWeb.NODES[TelaHomeWeb.FLY_NODES.first()]
        tap(scene, fly.x, fly.y, 51000L)
        check(hunts == 1)
        if (folder != null) File(folder, "frames.csv").writeText(rows.toString())
    }

    private fun save(image: Bitmap, file: File) {
        file.outputStream().buffered().use { check(image.compress(Bitmap.CompressFormat.JPEG, 94, it)) }
    }
}
