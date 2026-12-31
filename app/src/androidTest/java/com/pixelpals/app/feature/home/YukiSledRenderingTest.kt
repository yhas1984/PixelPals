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

class YukiSledRenderingTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val collection = context.packageName == "com.pixelpals.app.backupqacollection2" &&
        InstrumentationRegistry.getArguments().getString("disposablePackage") == context.packageName
    private val outfit = if (collection) AtlasOutfit.MOUNTAIN_GUIDE else AtlasOutfit.AVIATOR
    private val record = collection || context.packageName == "com.pixelpals.app.backupqayukisled"
    private val movie = record && InstrumentationRegistry.getArguments().getString("renderSled") == "true"
    private val edges = listOf("oak_shelf", "fern", "linen_bed", "ball", "ceramic_bowl", "mushrooms")
        .mapIndexed { i, id -> HomeDecorationEntity("yuki", id, i % 2 * 4, i / 2) }

    @Test fun heatStopsTheRideAndCoolingAllowsANewOne() = runBlocking {
        withContext(Dispatchers.Main) {
            for (stage in PetStage.entries) {
                val isolated = IsolatedHomeContext(context)
                var temperature = 25f
                val scene = HomeSceneView(isolated).apply {
                    layout(0, 0, 1000, 760)
                    reviewSeed = 376
                    temperatureReader = { temperature }
                }
                if (collection) {
                    AtlasOutfit.restore(isolated)
                    outfit.saveSelection(true)
                }
                try {
                    scene.loadPet(PetType.YUKI, stage)
                    check(!scene.isAttachedToWindow && scene.useSignature())
                    val play = requireNotNull(scene.signatureVisit?.sled)
                    for (tick in 1..400) {
                        scene.advanceScene(50)
                        if (play.offering) break
                    }
                    check(play.boost())
                    temperature = 38f
                    repeat(83) { scene.advanceScene(50) }
                    check(scene.signatureVisit == null && !scene.useSignature())
                    if (collection) {
                        check(scene.atlasOutfit == outfit)
                        repeat(20) { scene.advanceScene(50) }
                        captureTemperature(scene, stage, "hot")
                    }
                    temperature = 25f
                    repeat(110) { scene.advanceScene(50) }
                    if (collection) captureTemperature(scene, stage, "cool")
                    check(scene.useSignature())
                    val next = requireNotNull(scene.signatureVisit?.sled)
                    check(!next.boosted && next.objectX == scene.signatureSpot.x)
                } finally {
                    if (collection) AtlasOutfit.restore(context)
                    scene.releasePet()
                    isolated.clearPreferences()
                }
            }
        }
    }

    @Test fun launchFromBothSidesWithAndWithoutTheSnowflake() = runBlocking {
        withContext(Dispatchers.Main) {
            for (stage in PetStage.entries) for (count in (if (movie) listOf(0) else listOf(0, 1, 2, 6))) {
                val isolated = IsolatedHomeContext(context)
                val scene = HomeSceneView(isolated).apply {
                    layout(0, 0, 1000, 760)
                    reviewSeed = 376
                    temperatureReader = { 25f }
                    reviewHour = if (count == 1) 21 else 14
                    placements = edges.take(count)
                }
                val image = Bitmap.createBitmap(1000, 760, Bitmap.Config.ARGB_8888)
                AtlasOutfit.restore(isolated)
                try {
                    for (look in listOf(false, true)) {
                        outfit.saveSelection(look)
                        scene.loadPet(PetType.YUKI, stage)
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
        val visit = checkNotNull(scene.signatureVisit) { "$key $count sled tap" }
        val play = checkNotNull(visit.sled)
        check(play.aviator == look) { "$key wardrobe" }
        val folder = if (movie) File(context.filesDir, "sled/$key").apply { mkdirs() } else null
        val rows = StringBuilder("n,ms,phase,pose,time,x,y,railX,railY,seatX,seatY,pitch,flight,lean,offering,boosted,mounted\n")
        val times = floatArrayOf(.06f, .48f, 1.22f, 1.88f, 2.77f, 3.35f, 3.88f, 4.52f, 5.25f, 5.94f, 6.58f, 7.36f, 8.48f)
        var sample = 0
        var n = 0
        for (tick in 1..900) {
            scene.advanceScene(50)
            check(!scene.isAttachedToWindow)
            val ms = tick * 50L
            val checkpoint = when {
                visit.phase == SignatureVisit.Phase.BOARD -> sample == 0 && visit.crossing >= .29f || sample == 1 && visit.crossing >= .79f
                play.active && sample in 2..14 -> play.seconds >= times[sample - 2]
                visit.phase == SignatureVisit.Phase.DISMOUNT -> sample == 15 && visit.crossing >= .62f
                else -> false
            }
            if (checkpoint || movie) scene.draw(canvas)
            if (folder != null) {
                val phase = visit.phase
                val pose = if (play.playing) play.frame else -1
                val x = if (play.active) play.actorX.toString() else ""
                val y = if (play.active) play.bottom.toString() else ""
                rows.appendLine("$n,$ms,$phase,$pose,${play.seconds},$x,$y,${play.railX},${play.railY},${play.seatX},${play.seatY},${play.pitch},${play.flight},${play.lean},${play.offering},${play.boosted},${play.passenger}")
                withContext(Dispatchers.IO) { save(image, File(folder, "$n.jpg")) }
                n++
            }
            if (checkpoint) {
                if (record && !movie && (!collection || look)) save(image, File(context.cacheDir, "yuki-$key-$count-$sample.jpg"))
                if (sample == 2) {
                    tap(scene, play.flakeX, play.flakeY, ms)
                    check(!play.boosted && opened == 0 && scene.signatureVisit === visit)
                }
                if (sample == 3) check(play.passenger && play.offering)
                if (sample == 4) {
                    check(play.offering && visit.invitationLabel != null)
                    val x = play.flakeX
                    val y = play.flakeY
                    tap(scene, x, y, ms, drag = true)
                    tap(scene, x, y, ms + 100, hold = 1500)
                    tap(scene, x, y, ms + 1800, cancel = true)
                    check(play.offering && scene.signatureVisit === visit && opened == 0)
                    when (count) {
                        1 -> check(scene.performAccessibilityAction(com.pixelpals.app.R.id.companionRoomPlay, null))
                        0, 6 -> tap(scene, x, y, ms + 1900)
                    }
                    check(play.boosted == (count != 2) && scene.signatureVisit === visit)
                    if (play.boosted) {
                        check(!play.boost() && visit.invitationLabel == null)
                        tap(scene, x, y, ms + 2020)
                        check(opened == 0 && scene.signatureVisit === visit) { "$key $count repeated tap opened care" }
                    }
                }
                if (sample == 8) {
                    check(play.passenger && play.flight in 0.45f..0.56f)
                    check(play.groundY - play.railY > if (play.boosted) 165f else 117f)
                    check(play.frame == if (visit.baby) 11 else 8)
                }
                sample++
            }
            if (scene.signatureVisit == null) break
        }
        check(sample == 16 && visit.phase == SignatureVisit.Phase.DONE && opened == 0) {
            "$key count=$count phase=${visit.phase} sample=$sample opened=$opened"
        }
        check(play.frame == 0 && play.objectX == spot.x && play.width == spot.width)
        check(visit.offsetX == 0f && visit.lift == 0f && !play.offering)
        scene.draw(canvas)
        tap(scene, 500f, 520f, 50000L)
        check(opened == 1)
        if (folder != null) File(folder, "frames.csv").writeText(rows.toString())
    }

    private fun captureTemperature(scene: HomeSceneView, stage: PetStage, state: String) {
        val image = Bitmap.createBitmap(1000, 760, Bitmap.Config.ARGB_8888)
        try {
            scene.draw(Canvas(image))
            save(image, File(context.cacheDir, "thermal-$stage-$state.jpg"))
        } finally { image.recycle() }
    }

    private fun save(image: Bitmap, file: File) {
        file.outputStream().buffered().use { check(image.compress(Bitmap.CompressFormat.JPEG, 94, it)) }
    }
}
