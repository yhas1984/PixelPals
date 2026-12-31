package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.domain.PetState
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.CorgiLeap
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.motion.SeededPetRandom
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.BomberoSheets
import com.pixelpals.app.core.visuals.MotionSheetCache
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.database.HomeDecorationEntity
import com.pixelpals.app.feature.care.CarePoseLoader
import com.pixelpals.app.feature.evolution.EvolutionCopy
import com.pixelpals.app.feature.evolution.EvolutionCutsceneView
import com.pixelpals.app.feature.evolution.EvolutionSpritesLoader
import com.pixelpals.app.feature.overlay.behavior.CorgiBehavior
import com.pixelpals.app.feature.overlay.behavior.TestPetBridge
import java.io.File
import kotlinx.coroutines.*
import org.junit.After
import org.junit.Before
import org.junit.Test

class BomberoIntegrationTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val pet = PetType.CORGI
    private val out = File(context.cacheDir, "perfil")
    private val events = File(out, "integracion.csv")

    @Before fun select() {
        check(context.packageName == "com.pixelpals.app.backupqabombero5")
        out.mkdirs()
        if (!events.exists()) events.writeText("stage,host,side,tick,frame,x,y\n")
        com.pixelpals.app.core.visuals.TrialAppearance.show(com.pixelpals.app.core.visuals.PetLook.FIREFIGHTER, false, 600_000)
    }

    @After fun reset() = com.pixelpals.app.core.visuals.TrialAppearance.show(null, false, 0)

    private fun save(bitmap: Bitmap, id: String) {
        File(out, "$id.png").outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
    }

    @Test fun roomFetch() = runBlocking {
        withContext(Dispatchers.Main) {
            for (stage in PetStage.entries) for (column in listOf(0, 4)) {
                val isolated = IsolatedHomeContext(context)
                val room = HomeSceneView(isolated).apply {
                    layout(0, 0, 1000, 760)
                    reviewSeed = 376
                    reviewHour = 14
                    placements = listOf(HomeDecorationEntity("corgi", "ball", column, 1))
                }
                val image = Bitmap.createBitmap(1000, 760, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(image)
                val direction = if (column == 4) "left" else "right"
                try {
                    room.loadPet(pet, stage)
                    check(room.wearingFirefighter && room.explorerPortrait == null)
                    room.draw(canvas)
                    check(room.playWithToy("ball")) { "ball unavailable $stage" }
                    val frames = mutableSetOf<Int>()
                    var tick = 0
                    var seen = false
                    var closed = false
                    for (step in 0..700) {
                        room.advanceScene(40)
                        val play = room.ballPlay
                        if (play == null) {
                            if (seen) { closed = true; break }
                            continue
                        }
                        val jump = checkNotNull(play.leap)
                        if (!seen) withTimeout(3000) { while (!jump.ready) delay(10) }
                        seen = true
                        if (!play.jumping) continue
                        check(play.facingLeft == (column == 4))
                        val frame = jump.clock.frame(play.jumpTime)
                        frames.add(frame)
                        events.appendText("$stage,home,$direction,$tick,$frame,${play.x},${play.y}\n")
                        room.draw(canvas)
                        save(image, "$stage-home-$direction-${tick.toString().padStart(2, '0')}")
                        tick++
                    }
                    check(closed && frames == (0..6).toSet()) { "Home $stage $direction $frames closed=$closed" }
                } finally {
                    room.releasePet()
                    image.recycle()
                    isolated.clearPreferences()
                }
            }
        }
    }

    @Test fun launcherFlingBothWays() = runBlocking {
        withContext(Dispatchers.Main) {
            val size = 240
            for (stage in PetStage.entries) for (dir in listOf(1, -1)) {
                val side = PetArtworkScale.overlayWindowSize(pet, size, stage)
                val bridge = TestPetBridge(context, pet, size, PetArtworkScale.forPet(pet, stage), pet, stage)
                bridge.layout(0, 0, side, side)
                bridge.getWindowParams().apply { x = 420; y = bridge.groundY }
                bridge.updateWindowLayout(bridge.getWindowParams())
                val actor = CorgiBehavior(bridge, SeededPetRandom(7))
                val bitmap = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
                val world = Bitmap.createBitmap(1000, 460, Bitmap.Config.ARGB_8888)
                val direction = if (dir < 0) "left" else "right"
                try {
                    withTimeout(8000) { while (actor.careBaselineOffsetY == null) delay(20) }
                    check(actor.firefighterReverse != null)
                    val frames = mutableSetOf<Int>()
                    val job = actor.javaClass.getDeclaredField("leap").apply { isAccessible = true }
                    actor.onFling(3500f * dir, 0f)
                    val leap = checkNotNull(job.get(actor) as? com.pixelpals.app.core.visuals.FirefighterLeap)
                    withTimeout(3000) { while (!leap.ready) delay(10) }
                    var peak = 0
                    var total = 0
                    var hits = 0
                    val pixels = IntArray(side * side)
                    for (step in 0..80) {
                        actor.updateInteracting(.04f)
                        bitmap.eraseColor(0)
                        actor.onDraw(Canvas(bitmap), side * .5f, side * .5f)
                        val elapsed = actor.javaClass.getDeclaredField("leapTime").apply { isAccessible = true }.getFloat(actor)
                        if (elapsed < 0f) {
                            if (bridge.state == PetState.IDLE) break
                            continue
                        }
                        val height = bridge.groundY - bridge.windowY
                        val frame = leap.clock.frame(elapsed)
                        peak = maxOf(peak, height)
                        frames.add(frame)
                        bitmap.getPixels(pixels, 0, side, 0, 0, side, side)
                        var opaque = 0
                        for (i in pixels.indices) if (Color.alpha(pixels[i]) >= 128) {
                            val x = i % side
                            val y = i / side
                            check(x in 1 until side-1 && y in 1 until side-1) { "edge $stage $frame" }
                            opaque++
                            if (x % 6 == 0 && y % 6 == 0) {
                                total++
                                if (actor.hitTest(x + .5f, y + .5f, side, side) == true) hits++
                            }
                        }
                        check(opaque > 1500)
                        Canvas(world).apply {
                            drawColor(0xff223653.toInt())
                            drawBitmap(bitmap, bridge.windowX.toFloat() - 50, 440f - side - height, null)
                        }
                        events.appendText("$stage,desktop,$direction,$step,$frame,${bridge.windowX},$height\n")
                        save(world, "$stage-desktop-$direction-${step.toString().padStart(2, '0')}")
                    }
                    check(total > 100 && hits >= total * .97) { "touch $stage $direction $hits/$total" }
                    check(frames == (0..6).toSet() && peak > 30 && bridge.windowY == bridge.groundY && !leap.ready)
                    check(bridge.state == PetState.IDLE && (bridge.windowX - 420) * dir > 60)
                    actor.advanceScheduledRestTransition(0f, true)
                    actor.onFling(-3500f * dir, 0f)
                    check(job.get(actor) == null)
                } finally {
                    actor.destroy()
                    bitmap.recycle()
                    world.recycle()
                }
            }
        }
    }

    @Test fun integratedAtlasLifetime() = runBlocking {
        val log = File(out, "owners.csv")
        log.writeText("round,stage,firstClosed,motionBytes,reverseBytes,restBytes,jumpBytes,sharedAfterFirst,recycledAfterLast,jumpReleased\n")
        repeat(8) { i ->
            val stage = PetStage.entries[i % 2]
            val use = MotionSheetCache.Use()
            val room = HomeLocomotion.load(context, pet, stage, motionUse = use)
            val shared = requireNotNull(room.identityFrame).first
            val far = requireNotNull(room.firefighter).opposite.reverse
            val rest = room.javaClass.getDeclaredField("restArtwork").apply { isAccessible = true }.get(room)
            val strip = rest.javaClass.getDeclaredField("privateImage").apply { isAccessible = true }.get(rest) as Bitmap
            val homeFirst = i % 4 < 2
            withContext(Dispatchers.Main) {
                val bridge = TestPetBridge(context, pet, 240, PetArtworkScale.forPet(pet, stage), pet, stage)
                bridge.layout(0, 0, 300, 300)
                val actor = CorgiBehavior(bridge, SeededPetRandom(7))
                var closed = false
                try {
                    withTimeout(8000) { while (actor.careBaselineOffsetY == null) delay(15) }
                    val main = actor.javaClass.superclass.getDeclaredField("spriteSheetBitmap").apply { isAccessible = true }
                    check(main.get(actor) === shared && actor.firefighterReverse?.reverse === far)
                    actor.onFling(if (homeFirst) 3500f else -3500f, 0f)
                    val loading = actor.javaClass.getDeclaredField("leap").apply { isAccessible = true }
                    val leap = loading.get(actor) as com.pixelpals.app.core.visuals.FirefighterLeap
                    withTimeout(5000) { while (!leap.ready) delay(10) }
                    val jump = leap.javaClass.getDeclaredField("sheet").apply { isAccessible = true }.get(leap) as Bitmap
                    val sizes = listOf(shared, far, strip, jump).joinToString(",") { it.allocationByteCount.toString() }
                    fun releaseRoom() {
                        room.releasePrivateRest()
                        use.close()
                        check(strip.isRecycled)
                    }
                    fun releaseDesktop() {
                        actor.destroy()
                        closed = true
                        check(jump.isRecycled)
                    }
                    if (homeFirst) releaseRoom() else releaseDesktop()
                    check(!shared.isRecycled && !far.isRecycled)
                    if (homeFirst) releaseDesktop() else releaseRoom()
                    check(shared.isRecycled && far.isRecycled)
                    val order = if (homeFirst) "home" else "desktop"
                    log.appendText("$i,$stage,$order,$sizes,true,true,true\n")
                } finally {
                    if (!closed) actor.destroy()
                    use.close()
                }
            }
        }
    }

    @Test fun evolutionAndWardrobe() = runBlocking {
        check(PetLook.savedFor(pet) == null)
        check(!BomberoSheets.equipped(PetType.GINGER))
        val art = EvolutionSpritesLoader.load(context, pet)
        val image = Bitmap.createBitmap(480, 880, Bitmap.Config.ARGB_8888)
        try {
            withContext(Dispatchers.Main) {
                val view = EvolutionCutsceneView(context, EvolutionCopy.create(context, "Corgi"))
                view.layout(0, 0, image.width, image.height)
                view.setSprites(art.baby, art.adult)
                val time = view.javaClass.getDeclaredField("elapsedBeforeMs").apply { isAccessible = true }
                for (i in 0..120) {
                    time.setLong(view, i * 80L)
                    view.draw(Canvas(image))
                    save(image, "growth-${i.toString().padStart(3, '0')}")
                }
                view.stop()
            }
            for (stage in PetStage.entries) {
                val client = MotionSheetCache.Use()
                val walk = HomeLocomotion.load(context, pet, stage, motionUse = client)
                checkNotNull(walk.firefighter)
                val source = if (stage == PetStage.BABY) art.baby else art.adult
                val (atlas, rect) = checkNotNull(walk.identityFrame)
                val cell = Bitmap.createBitmap(atlas, rect.left, rect.top, rect.width(), rect.height())
                check(cell.sameAs(source))
                cell.recycle()
                walk.releasePrivateRest()
                client.close()
                check(!source.isRecycled)
                val original = HomeLocomotion.load(context, pet, stage, plainPortrait = true)
                check(original.firefighter == null && original.explorer == null)
                com.pixelpals.app.core.visuals.TrialAppearance.show(null, false, 0)
                val explorer = HomeLocomotion.load(context, pet, stage, explorerEnabled = true)
                check(explorer.firefighter == null && explorer.explorer != null)
                explorer.releasePrivateRest()
                val normal = CarePoseLoader.load(context.assets, pet, stage)
                check(!BomberoSheets.owns(normal.spec.atlas.atlasPath))
                normal.bitmap.recycle()
                com.pixelpals.app.core.visuals.TrialAppearance.show(com.pixelpals.app.core.visuals.PetLook.FIREFIGHTER, false, 600_000)
            }
            check(PetLook.savedFor(pet) == null)
        } finally {
            image.recycle()
            art.baby.recycle()
            art.adult.recycle()
        }
    }
}
