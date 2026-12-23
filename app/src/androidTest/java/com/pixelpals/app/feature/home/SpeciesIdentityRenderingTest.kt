package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.os.SystemClock
import android.view.WindowManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.PetView
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.domain.PetState
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.PetRandom
import com.pixelpals.app.core.motion.SeededPetRandom
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.database.CompanionHomeEntity
import com.pixelpals.app.feature.overlay.behavior.BaseBehavior
import com.pixelpals.app.feature.overlay.behavior.CorgiBehavior
import com.pixelpals.app.feature.overlay.behavior.GingerBehavior
import com.pixelpals.app.feature.overlay.behavior.LumiBehavior
import com.pixelpals.app.status.CareAction
import com.pixelpals.app.status.PetMood
import com.pixelpals.app.status.PetStatusSnapshot
import java.io.File
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Sample the two real canvases with a synthetic invitation clock. Never opens a system window. */
@RunWith(AndroidJUnit4::class)
class SpeciesIdentityRenderingTest {
    private val context = IsolatedHomeContext(InstrumentationRegistry.getInstrumentation().targetContext)
    private val record = InstrumentationRegistry.getArguments().getString("identityVideo") == "true"
    private fun field(name: String) = PetView::class.java.getDeclaredField(name).apply { isAccessible = true }
    private val update = PetView::class.java.getDeclaredMethod("update", Float::class.javaPrimitiveType)
        .apply { isAccessible = true }
    private enum class Scene { WELCOME, GAME, WAIT, CUDDLE, TIRED }

    @Test fun compareBothSurfaces(): Unit = runBlocking {
        try {
            CompanionPreferences(context).apply {
                reducedMotion = false
                restSchedule = restSchedule.copy(enabled = false, followDoNotDisturb = false)
            }
            for (stage in PetStage.entries) {
                for (pet in listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI)) {
                    withContext(Dispatchers.Main) { sample(pet, stage) }
                }
            }
        } finally {
            context.clearPreferences()
        }
    }

    private suspend fun sample(pet: PetType, stage: PetStage) {
        // Give Lumi enough room for a long walk that used to preempt the tired gesture.
        val random = if (pet == PetType.LUMI) object : PetRandom by SeededPetRandom(42) {
            override fun nextFloat() = .75f
            override fun nextBoolean() = true
        } else SeededPetRandom(42)
        val view = context.replayDesktop(pet, stage, random = random)
        val window = Bitmap.createBitmap(360, 360, Bitmap.Config.ARGB_8888)
        val recording = if (record) Bitmap.createBitmap(500, 600, Bitmap.Config.ARGB_8888) else null
        val sheet = Bitmap.createBitmap(1600, 1640, Bitmap.Config.ARGB_8888)
        sheet.eraseColor(0xff28253b.toInt())
        val canvas = Canvas(sheet)
        val label = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = -1; textSize = 20f }
        val snapshot = PetStatusSnapshot(pet.name.lowercase(), 91, 75, 74, 80, 55,
            PetMood.HAPPY, 1, 10, CareAction.PLAY, 1)
        val home = CompanionHomeEntity(snapshot.petId, playCount = 5)
        try {
            view.layoutParams = WindowManager.LayoutParams().apply {
                width = 360
                height = 360
                x = 340
                y = view.bounds.floor
            }
            view.layout(0, 0, 360, 360)
            view.draw(Canvas(window))
            val behavior = field("behaviorLazy").get(view) as BaseBehavior
            view.setCompanionHome(home, emptyList())
            withTimeout(12_000) {
                while (behavior.bodyLanguage == null || !field("statusLoaded").getBoolean(view) ||
                    behavior is GingerBehavior && !behavior.hasBondArtwork) delay(25)
            }
            assertEquals(stage, view.petStage)
            for (event in Scene.entries) {
                val status = if (event == Scene.TIRED) snapshot.copy(energy = 42) else snapshot
                // reviewSeed suppresses ambient cues, including TIRED, on the real home canvas.
                val room = HomeSceneView(context).apply { reviewHour = 14 }
                val accepted = mutableListOf<CareSceneAction>()
                val suggested = mutableListOf<CareSceneAction?>()
                val prompt = InvitationRoom(room, accepted::add).getChildAt(1)
                view.onCareAffordance = { suggested.add(it) }
                try {
                    room.layout(0, 0, 1000, 760)
                    room.loadPet(pet, stage)
                    room.home = home
                    room.energy = status.energy
                    room.bond = status.bond
                    room.invitationStatus = status
                    view.petStatus = status
                    view.state = PetState.IDLE
                    if (event == Scene.TIRED && pet == PetType.LUMI) {
                        (view.layoutParams as WindowManager.LayoutParams).x = 60
                    }
                    view.hideBubble()
                    view.reactions?.leave()
                    view.routine?.interrupt()
                    behavior.reset()
                    if (behavior is CorgiBehavior) behavior.resumeAfterCare(false, false, true)
                    field("isAnimating").setBoolean(view, true)
                    field("ambientBubbleCooldown").setFloat(view, 100f)
                    field("lastTimeGreetingCheckAt").setLong(view, System.currentTimeMillis())
                    field("activeSecondsAccumulator").setFloat(view, 0f)
                    field("contextMinute").setLong(view, System.currentTimeMillis() / 60_000L)
                    field("contextHour").setInt(view, 14)
                    // Desktop input expires on elapsedRealtime. Earlier video encodes and loads
                    // must not consume this scenario's five-second response deadline.
                    val now = SystemClock.elapsedRealtime()
                    var time = now
                    room.elapsedRealtime = { time }
                    val game = event == Scene.GAME || event == Scene.WAIT
                    fun initiative() = CompanionInitiative(pet, InvitationMemory(), { time }, { 14 }).also {
                        if (game) repeat(205) { _ -> it.advance(.1f, status, home, false) }
                    }
                    room.initiative = initiative()
                    view.initiative = initiative()
                    val homeCues = mutableSetOf<ContextCue>()
                    val desktopCues = mutableSetOf<ContextCue>()
                    for (actor in listOfNotNull(room.reactions, view.reactions)) {
                        if (event == Scene.WELCOME) actor.unlocked(now)
                        if (event == Scene.CUDDLE) {
                            actor.stroke(now - 750L, false)
                            actor.stroke(now, false)
                        }
                    }
                    fun step() {
                        time += 50
                        room.advanceScene(50)
                        update.invoke(view, .05f)
                        room.reactions?.active?.let(homeCues::add)
                        view.reactions?.active?.let(desktopCues::add)
                    }
                    if (game) {
                        for (i in 0..160) {
                            if (room.initiative?.active != null && view.initiative?.active != null) break
                            step()
                        }
                        assertEquals("$pet $stage room", Invitation.GAME, room.initiative?.active)
                        assertEquals("$pet $stage desktop", Invitation.GAME, view.initiative?.active)
                    }
                    if (event == Scene.WAIT) repeat(199) { step() }
                    val frames = recording?.let { File(context.cacheDir, "identity/$pet-$stage/$event").apply { mkdirs() } }
                    val top = event.ordinal * 328f
                    canvas.drawText("$pet   $stage     $event     /     0.3 s     0.9 s     1.6 s     2.5 s     3.6 s     4.8 s", 12f, top + 23f, label)
                    var elapsed = 0
                    for ((i, frame) in listOf(6, 18, 32, 50, 72, 96).withIndex()) {
                        for (tick in elapsed + 1..frame) {
                            step()
                            if (recording != null && frames != null) {
                                recording.eraseColor(0xff28253b.toInt())
                                val video = Canvas(recording)
                                video.save()
                                video.scale(.5f, .5f)
                                room.draw(video)
                                video.restore()
                                window.eraseColor(0)
                                view.draw(Canvas(window))
                                video.save()
                                video.translate(160f, 380f)
                                video.scale(.5f, .5f)
                                video.drawBitmap(window, 0f, 0f, null)
                                video.restore()
                                video.drawText("$pet   $stage     /     $event", 15f, 585f, label)
                                File(frames, "$tick.jpg").outputStream().use {
                                    check(recording.compress(Bitmap.CompressFormat.JPEG, 92, it))
                                }
                            }
                        }
                        elapsed = frame
                        if (behavior is LumiBehavior && (event == Scene.TIRED || event == Scene.WAIT)) {
                            assertFalse("$stage $event second star at $frame", behavior.isCasting)
                            assertNotEquals("magic", room.expressionClip)
                        }
                        canvas.save()
                        canvas.translate(i * 266f, top + 30f)
                        canvas.scale(.263f, .263f)
                        room.draw(canvas)
                        canvas.restore()
                        window.eraseColor(0)
                        view.draw(Canvas(window))
                        canvas.save()
                        canvas.translate(i * 266f + 84f, top + 229f)
                        canvas.scale(.27f, .27f)
                        canvas.drawBitmap(window, 0f, 0f, null)
                        canvas.restore()
                    }
                    assertTrue(accepted.isEmpty() && suggested.isEmpty())
                    val expected = when (event) {
                        Scene.WELCOME -> ContextCue.WELCOME
                        Scene.WAIT -> ContextCue.SETTLE
                        Scene.CUDDLE -> ContextCue.CUDDLE
                        Scene.TIRED -> ContextCue.TIRED
                        Scene.GAME -> null
                    }
                    if (expected != null) {
                        assertTrue("$pet $stage $event room $homeCues", expected in homeCues)
                        assertTrue("$pet $stage $event desktop $desktopCues", expected in desktopCues)
                    } else {
                        prompt.performClick()
                        prompt.performClick()
                        view.performClick()
                        assertEquals(listOf(CareSceneAction.PLAY), accepted)
                        assertEquals(listOf(CareSceneAction.PLAY), suggested)
                        assertFalse(room.initiative!!.gameTimedOut)
                        assertFalse(view.initiative!!.gameTimedOut)
                    }
                    assertNull(room.initiative?.active)
                    assertNull(view.initiative?.active)
                    assertSame(status, view.petStatus)
                } finally { room.releasePet() }
            }
            File(context.cacheDir, "identity-$pet-$stage.png").outputStream().use {
                check(sheet.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
        } finally {
            view.releaseReplay()
            sheet.recycle()
            recording?.recycle()
            window.recycle()
        }
    }
}
