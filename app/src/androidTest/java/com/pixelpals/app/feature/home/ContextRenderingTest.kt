package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.MotionEvent
import android.view.WindowManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.PetView
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.domain.PetState
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.feature.overlay.behavior.BaseBehavior
import com.pixelpals.app.feature.overlay.behavior.CorgiBehavior
import com.pixelpals.app.feature.overlay.behavior.GingerBehavior
import com.pixelpals.app.status.CareAction
import com.pixelpals.app.status.PetMood
import com.pixelpals.app.status.PetStatusSnapshot
import java.io.File
import kotlinx.coroutines.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ContextRenderingTest {
    private val context = IsolatedHomeContext(InstrumentationRegistry.getInstrumentation().targetContext)
    private val pets = listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI)
    private val prefs = CompanionPreferences(context).apply {
        reducedMotion = false
        restSchedule = restSchedule.copy(enabled = false, followDoNotDisturb = false)
    }
    private var clock = 0L
    private val update = PetView::class.java.getDeclaredMethod("update", Float::class.javaPrimitiveType)
        .apply { isAccessible = true }
    private fun field(name: String) = PetView::class.java.getDeclaredField(name).apply { isAccessible = true }
    @After fun cleanup() = context.clearPreferences()

    // Home and the overlay receive separate, overlapping streams. Time before ACTION_DOWN
    // belongs to the greeting, not to the subsequent long-press decision.
    private val starts = java.util.IdentityHashMap<android.view.View, Long>()

    private fun signal(view: android.view.View, action: Int, x: Float) {
        if (action == MotionEvent.ACTION_DOWN) check(starts.put(view, clock) == null)
        val down = checkNotNull(starts[view])
        check(down <= clock)
        val event = MotionEvent.obtain(down, clock, action, x, if (view is PetView) 150f else 500f, 0)
        try {
            assertTrue(view.onTouchEvent(event))
        } finally {
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) starts.remove(view)
            event.recycle()
        }
    }

    private suspend fun room(pet: PetType, stage: PetStage): HomeSceneView {
        val view = HomeSceneView(context)
        view.reviewHour = 14
        view.reviewSeed = 42
        view.elapsedRealtime = { clock }
        view.layout(0, 0, 1000, 760)
        view.loadPet(pet, stage)
        view.bond = 75
        view.onPet = { fail("A stroke opened care") }
        return view
    }

    private suspend fun desktop(pet: PetType, canvas: Canvas): PetView {
        val view = context.replayDesktop(pet, PetStage.ADULT, size = 240, random = greetingRandom(pet))
        view.layoutParams = WindowManager.LayoutParams().apply {
            width = 300; height = 300; x = 340; y = view.bounds.floor
        }
        view.layout(0, 0, 300, 300)
        view.draw(canvas)
        val actor = field("behaviorLazy").get(view) as BaseBehavior
        withTimeout(12_000) {
            while (actor.bodyLanguage == null || !field("statusLoaded").getBoolean(view) ||
                actor is GingerBehavior && !actor.hasBondArtwork) delay(25)
        }
        view.petStatus = PetStatusSnapshot(pet.name.lowercase(), 91, 85, 80, 90, 75,
            PetMood.HAPPY, 1, 10, CareAction.PLAY, 1)
        view.onCareAffordance = { fail("Unexpected cloud") }
        view.state = PetState.IDLE
        if (actor is CorgiBehavior) actor.resumeAfterCare(false, false) else actor.reset()
        view.hideBubble()
        field("isAnimating").setBoolean(view, true)
        field("contextHour").setInt(view, 14)
        field("contextMinute").setLong(view, System.currentTimeMillis() / 60_000L)
        field("ambientBubbleCooldown").setFloat(view, 40f)
        field("lastTimeGreetingCheckAt").setLong(view, System.currentTimeMillis())
        return view
    }

    @Test fun strokesNeverOpenCareAndNormalTapsStillDoAtBothStages(): Unit = runBlocking {
        val bitmap = Bitmap.createBitmap(1000, 760, Bitmap.Config.ARGB_8888)
        withContext(Dispatchers.Main) {
            for ((i, pet) in pets.withIndex()) for (stage in PetStage.entries) {
                val view = room(pet, stage)
                try {
                    view.draw(Canvas(bitmap))
                    clock = 0L
                    signal(view, MotionEvent.ACTION_DOWN, 440f)
                    clock += 300
                    signal(view, MotionEvent.ACTION_MOVE, 560f)
                    view.advanceScene(50)
                    assertEquals("$pet $stage", ContextCue.STROKE, view.reactions?.active)
                    clock += 500
                    signal(view, MotionEvent.ACTION_MOVE, 440f)
                    signal(view, MotionEvent.ACTION_UP, 440f)
                    view.advanceScene(50)
                    assertEquals("$pet $stage", ContextCue.CUDDLE, view.reactions?.active)
                    assertEquals(listOf("wag", "blink", "front_social")[i], view.expressionClip)
                    var clicks = 0
                    view.onPet = { clicks++ }
                    signal(view, MotionEvent.ACTION_DOWN, 500f)
                    signal(view, MotionEvent.ACTION_UP, 500f)
                    assertEquals(1, clicks)
                    view.previewReducedMotion = true
                    view.onUserPresent()
                    view.advanceScene(50)
                    assertNull(view.reactions?.active)
                    assertNull(view.expressionClip)
                    view.previewReducedMotion = false
                    view.onCareCompleted(pet.name.lowercase(), CareSceneAction.PLAY)
                    view.energy = 20
                    repeat(75) { view.advanceScene(50) }
                    assertNull(view.reactions?.active)
                } finally { view.releasePet() }
            }
        }
        bitmap.recycle()
    }

    @Test fun unlockAcrossAtlasReloadAndCompletedPlayUseSeparateGestures(): Unit = runBlocking {
        withContext(Dispatchers.Main) {
            for ((i, pet) in pets.withIndex()) {
                val scene = room(pet, PetStage.BABY)
                try {
                    clock = 0L
                    scene.pause()
                    scene.releasePet()
                    clock = 75_000L
                    scene.onUserPresent()
                    scene.resume()
                    scene.loadPet(pet, PetStage.BABY)
                    scene.advanceScene(50)
                    assertEquals("$pet after unlock", ContextCue.WELCOME, scene.reactions?.active)
                    assertEquals(listOf("INVITE", "curious", "front_social")[i], scene.expressionClip)
                    scene.onCareCompleted(pet.name.lowercase(), CareSceneAction.PLAY)
                    scene.advanceScene(50)
                    assertEquals(listOf("INVITE", "tail", "magic")[i], scene.expressionClip)
                    for (step in 1..160) {
                        clock += 50L
                        scene.advanceScene(50)
                        if (scene.reactions?.active == ContextCue.SETTLE) break
                    }
                    assertEquals("$pet after play", ContextCue.SETTLE, scene.reactions?.active)
                    assertEquals(listOf("BLINK", "groom", "idle")[i], scene.expressionClip)
                    scene.isEditing = true
                    assertNull(scene.reactions?.active)
                    scene.onUserPresent()
                    scene.isEditing = false
                    scene.advanceScene(50)
                    assertNull(scene.reactions?.active)
                } finally { scene.releasePet() }
            }
        }
    }

    @Test fun greetingAndDragInTheActualViews(): Unit = runBlocking {
        val capture = InstrumentationRegistry.getArguments().getString("captureContext") == "true"
        val output = File(context.cacheDir, "context-motion")
        if (capture) output.mkdirs()
        val sheet = Bitmap.createBitmap(900, 680, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        val label = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 21f }
        val tile = Bitmap.createBitmap(300, 300, Bitmap.Config.ARGB_8888)
        val surface = Canvas(tile)
        val rooms = mutableListOf<HomeSceneView>()
        val desktops = mutableListOf<PetView>()
        try {
            withContext(Dispatchers.Main) {
                for (pet in pets) {
                    rooms += room(pet, PetStage.ADULT)
                    desktops += desktop(pet, surface)
                }
                rooms.forEach { it.onUserPresent() }
                desktops.forEach { it.onUserPresent() }
            }
            val snapshots = desktops.map { it.petStatus }
            for (tick in 0 until 100) {
                clock = tick * 50L
                sheet.eraseColor(0xff242333.toInt())
                canvas.drawText(if (tick < 45) "Inicio   ·   Saludo" else "Inicio   ·   Caricias", 22f, 29f, label)
                canvas.drawText(if (tick < 45) "Escritorio   ·   Saludo" else "Escritorio   ·   Arrastre", 22f, 372f, label)
                withContext(Dispatchers.Main) {
                    for ((i, scene) in rooms.withIndex()) {
                        val view = desktops[i]
                        if (tick == 45) {
                            signal(scene, MotionEvent.ACTION_DOWN, 440f)
                            signal(scene, MotionEvent.ACTION_MOVE, 560f)
                            signal(view, MotionEvent.ACTION_DOWN, 115f)
                        }
                        if (tick == 54) {
                            signal(scene, MotionEvent.ACTION_MOVE, 440f)
                            signal(scene, MotionEvent.ACTION_UP, 440f)
                        }
                        if (tick >= 45) signal(view, MotionEvent.ACTION_MOVE,
                            if (tick < 74) 180f + (tick - 45) * 5f else 320f - (tick - 73) * 5f)
                        scene.advanceScene(50)
                        update.invoke(view, .05f)
                        if (tick == 1) {
                            assertEquals("Home ${pets[i]}", ContextCue.WELCOME, scene.reactions?.active)
                            assertEquals("Desktop ${pets[i]}", ContextCue.WELCOME, view.reactions?.active)
                        }
                        if (tick == 57) {
                            assertEquals("Home ${pets[i]}", ContextCue.CUDDLE, scene.reactions?.active)
                            assertEquals(PetState.DRAGGING, view.state)
                            assertTrue(requireNotNull(view.reactions).trailingLeft)
                            assertTrue("${pets[i]} drag at tick $tick", requireNotNull(view.reactions).dragSeconds > 0f)
                            assertNull(view.reactions.active)
                            assertSame(snapshots[i], view.petStatus)
                        }
                        if (tick == 78) assertFalse(requireNotNull(view.reactions).trailingLeft)
                        if (capture || tick == 0 || tick == 44 || tick == 57) {
                            canvas.save()
                            canvas.translate(i * 300f, 40f)
                            canvas.clipRect(2f, 0f, 298f, 300f)
                            canvas.translate(-350f, -360f)
                            scene.draw(canvas)
                            canvas.restore()
                            tile.eraseColor(Color.TRANSPARENT)
                            view.draw(surface)
                            canvas.drawBitmap(tile, i * 300f, 380f, null)
                        }
                    }
                }
                if (capture) File(output, tick.toString().padStart(3, '0') + ".jpg").outputStream().use {
                    check(sheet.compress(Bitmap.CompressFormat.JPEG, 97, it))
                }
            }
            withContext(Dispatchers.Main) {
                for (view in desktops) {
                    signal(view, MotionEvent.ACTION_CANCEL, 160f)
                    assertEquals(0f, requireNotNull(view.reactions).dragSeconds, 0f)
                    view.pauseAnimation()
                    assertEquals(0f, requireNotNull(view.reactions).dragSeconds, 0f)
                }
            }
        } finally {
            withContext(Dispatchers.Main) {
                rooms.forEach { it.releasePet() }
                desktops.forEach { it.releaseReplay() }
            }
            sheet.recycle()
            tile.recycle()
        }
    }
}
