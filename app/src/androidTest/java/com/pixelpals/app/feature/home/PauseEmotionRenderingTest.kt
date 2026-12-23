package com.pixelpals.app.feature.home

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.view.WindowManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.PetView
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.care.scene.CareSceneMode
import com.pixelpals.app.core.care.scene.CareSceneOrigin
import com.pixelpals.app.core.care.scene.CareSceneRequest
import com.pixelpals.app.core.care.scene.CareSceneResult
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.PauseAccent
import com.pixelpals.app.core.motion.PauseGesture
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.motion.SeededPetRandom
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.database.HomeDecorationEntity
import com.pixelpals.app.feature.overlay.behavior.TestPetBridge
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PauseEmotionRenderingTest {
    private val context = IsolatedHomeContext(InstrumentationRegistry.getInstrumentation().targetContext)
    private val store = context.getSharedPreferences("pixelpals_companion", Context.MODE_PRIVATE)
    private val prefs = CompanionPreferences(context)
    private val pets = listOf(PetType.YUKI, PetType.MENTA, PetType.TELA)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        color = Color.WHITE
        textSize = 17f
    }
    private val cases = listOf(
        CareSceneAction.FEED to PauseAccent.Kind.SETTLE,
        CareSceneAction.PET to PauseAccent.Kind.NESTLE,
        null to PauseAccent.Kind.INSPECT,
        CareSceneAction.PLAY to PauseAccent.Kind.PLAY,
    )
    private fun field(name: String) = PetView::class.java.getDeclaredField(name).apply { isAccessible = true }
    private val update = PetView::class.java.getDeclaredMethod("update", Float::class.javaPrimitiveType)
        .apply { isAccessible = true }

    @Test fun roomRemembersDesktopCareAndExploration() = render(true)
    @Test fun desktopRemembersRoomCareAndExploration() = render(false)

    private fun pending(pet: PetType) = prefs.emotions(pet).snapshot(System.currentTimeMillis())

    private fun seed(pet: PetType, stage: PetStage, room: Boolean, action: CareSceneAction?) {
        val origin = if (room && action != null) CareSceneOrigin.OVERLAY else CareSceneOrigin.ROOM
        val events = CompanionResponses(store, pet) { System.currentTimeMillis() - if (room && action == null) 210_000L else 65_000L }
        if (action == null) {
            events.emotions.explored(origin)
        } else {
            val status = TestPetBridge(context, pet).petStatus
            val request = CareSceneRequest("$pet-$stage-$action", "review", pet, action, origin, CareSceneMode.MANUAL)
            events.completed(request, CareSceneResult.Completed(status, status))
            assertNull(prefs.emotions(pet).claim(origin, true))
        }
        assertEquals(action?.let(CompanionEmotion::after) ?: CompanionEmotion.CURIOUS, pending(pet)?.emotion)
    }

    private fun render(room: Boolean): Unit = runBlocking {
        val sheet = Bitmap.createBitmap(1200, 1540, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        canvas.drawColor(0xff26253a.toInt())
        val host = if (room) "Inicio" else "Escritorio"
        canvas.drawText(host, 10f, 27f, paint)
        listOf("Serenidad", "Cercanía", "Curiosidad", "Entusiasmo", "Juego").forEachIndexed { i, label ->
            canvas.drawText(label, 165f + 210f * i, 27f, paint)
        }
        try {
            prefs.reducedMotion = false
            prefs.restSchedule = prefs.restSchedule.copy(enabled = false, followDoNotDisturb = false)
            withContext(Dispatchers.Main) {
                for ((i, pet) in pets.withIndex()) for ((j, stage) in PetStage.entries.withIndex()) {
                    canvas.save()
                    canvas.translate(0f, 38f + (i * 2 + j) * 250f)
                    canvas.drawText(pet.name, 10f, 112f, paint)
                    canvas.drawText(if (stage == PetStage.BABY) "Bebé" else "Adulto", 10f, 135f, paint)
                    for ((k, case) in cases.withIndex()) {
                        val (action, expected) = case
                        seed(pet, stage, room, action)
                        canvas.save()
                        canvas.translate(128f + 210f * k, 18f)
                        if (room) home(canvas, pet, stage, expected) else desktop(canvas, pet, stage, expected)
                        assertNull(pending(pet))
                        canvas.restore()
                    }
                    canvas.restore()
                }
            }
        } finally {
            File(context.cacheDir, "emotion-$host.png").outputStream().use {
                sheet.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
            sheet.recycle()
            context.clearPreferences()
        }
    }

    private fun observe(pet: PetType, expected: PauseAccent.Kind, current: () -> PauseGesture?,
                        step: () -> Unit, draw: (Float) -> Unit) {
        val gesture = requireNotNull(current()) { "$pet $expected missing" }
        assertEquals("$pet", expected, gesture.accent?.kind)
        assertNull(pending(pet))
        for (tick in 1..100) {
            if (gesture.progress >= .49f) break
            step()
        }
        assertTrue(gesture.responding)
        assertSame(gesture, current())
        draw(0f)
        if (expected == PauseAccent.Kind.PLAY) {
            for (tick in 1..150) {
                if (!gesture.responding && gesture.progress >= .54f) break
                step()
            }
            assertSame(gesture, current())
            assertFalse(gesture.responding)
            assertFalse(gesture.gentle)
            draw(210f)
        }
        if (expected == PauseAccent.Kind.PLAY) {
            assertNotNull(gesture.chapter)
            for (tick in 1..160) {
                if (current() !== gesture) break
                step()
            }
            assertEquals(PauseAccent.Kind.NESTLE, current()?.accent?.kind)
        } else assertNull(gesture.chapter)
        repeat(96) { step() }
        assertNull(current())
        assertNull(pending(pet))
    }

    private suspend fun home(canvas: Canvas, pet: PetType, stage: PetStage, expected: PauseAccent.Kind) {
        val status = TestPetBridge(context, pet).petStatus
        val scene = HomeSceneView(context).apply {
            layout(0, 0, 1000, 760)
            temperatureReader = { 34f }
            reviewSeed = 7
            onInvitation = {}
            invitationStatus = status
        }
        val room = Bitmap.createBitmap(1000, 760, Bitmap.Config.ARGB_8888)
        try {
            scene.loadPet(pet, stage)
            repeat(520) { scene.advanceScene(32) }
            assertNotNull(pending(pet))
            scene.pause()
            scene.reviewSeed = null
            scene.resume()
            scene.invitationStatus = status.copy(hygiene = 15)
            repeat(520) { scene.advanceScene(32) }
            assertNotNull(pending(pet))
            scene.invitationStatus = status
            if (pet == PetType.YUKI) {
                scene.temperatureReader = { 42f }
                scene.pause()
                scene.resume()
            } else scene.energy = 20
            repeat(620) { scene.advanceScene(32) }
            assertNotNull(pending(pet))
            scene.temperatureReader = { 34f }
            scene.energy = 80
            for (tick in 1..4000) {
                scene.advanceScene(32)
                if (scene.instinct?.gesture != null) break
            }
            val actor = HomeSceneView::class.java.getDeclaredField("actor").apply { isAccessible = true }.get(scene) as RectF
            observe(pet, expected, { scene.instinct?.gesture }, { scene.advanceScene(32) }) { left ->
                scene.draw(Canvas(room))
                val x = (actor.centerX().toInt() - 166).coerceIn(0, 668)
                val y = (actor.centerY().toInt() - 166).coerceIn(0, 428)
                canvas.drawBitmap(room, Rect(x, y, x + 332, y + 332), RectF(left, 0f, left + 208f, 208f), paint)
            }
        } finally {
            scene.releasePet()
            room.recycle()
        }
    }

    private suspend fun desktop(canvas: Canvas, pet: PetType, stage: PetStage, expected: PauseAccent.Kind) {
        val view = context.replayDesktop(pet, stage, 192, SeededPetRandom(12))
        val side = PetArtworkScale.overlayWindowSize(pet, 192, stage)
        val tile = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
        try {
            view.layoutParams = WindowManager.LayoutParams().apply {
                width = side
                height = side
                x = 340
                y = view.bounds.floor - 24
            }
            view.layout(0, 0, side, side)
            view.draw(Canvas(tile))
            val actor = view.awaitInstinctActor()
            val status = TestPetBridge(context, pet).petStatus
            view.petStatus = status
            view.hideBubble()
            view.onBatteryTemperatureChanged(34f)
            field("isAnimating").setBoolean(view, true)
            field("lastTimeGreetingCheckAt").setLong(view, System.currentTimeMillis())
            var cloud = true
            view.isCareCloudOpen = { cloud }
            repeat(500) { update.invoke(view, .032f) }
            assertNotNull(pending(pet))
            cloud = false
            if (pet == PetType.YUKI) {
                view.onBatteryTemperatureChanged(42f)
                repeat(620) { update.invoke(view, .032f) }
                assertNotNull(pending(pet))
                view.onBatteryTemperatureChanged(34f)
            }
            val minutes = field("activeSecondsAccumulator")
            for (tick in 1..7200) {
                if (tick % 1000 == 0) minutes.setFloat(view, 0f)
                update.invoke(view, .032f)
                if (actor.instinctActive) break
            }
            val x = view.windowX
            val y = view.windowY
            observe(pet, expected, { actor.pauseRoutine?.gesture }, { update.invoke(view, .032f) }) { left ->
                assertEquals(x, view.windowX)
                assertEquals(y, view.windowY)
                tile.eraseColor(Color.TRANSPARENT)
                view.draw(Canvas(tile))
                val inset = (side - view.petSpriteSize) / 2
                val pixels = IntArray(side * side)
                tile.getPixels(pixels, 0, side, 0, 0, side, side)
                var visible = 0
                for (i in pixels.indices) {
                    if (Color.alpha(pixels[i]) < 8) continue
                    check(i % side in inset until side - inset && i / side in inset until side - inset) {
                        "$pet $stage $expected at ${i % side},${i / side}"
                    }
                    visible++
                }
                assertTrue(visible > 250)
                canvas.drawBitmap(tile, null, RectF(left, 0f, left + 208f, 208f), paint)
            }
            assertEquals(status, view.petStatus)
        } finally {
            tile.recycle()
            view.releaseReplay()
        }
    }

    @Test fun onlyReachingThePlantRecordsCuriosity(): Unit = runBlocking {
        try {
            prefs.reducedMotion = false
            prefs.restSchedule = prefs.restSchedule.copy(enabled = false, followDoNotDisturb = false)
            withContext(Dispatchers.Main) {
                for (pet in pets) for (stage in PetStage.entries) {
                    val scene = HomeSceneView(context).apply {
                        layout(0, 0, 1000, 760)
                        onInvitation = {}
                        temperatureReader = { 34f }
                        invitationStatus = TestPetBridge(context, pet).petStatus
                        placements = listOf(HomeDecorationEntity(pet.name.lowercase(), "fern", 0, 2))
                    }
                    try {
                        scene.loadPet(pet, stage)
                        assertTrue("$pet $stage", scene.pointToDecoration("fern"))
                        assertNull(pending(pet))
                        if (pet == PetType.TELA) {
                            assertTrue(scene.huntFly())
                            assertNull(scene.instinct?.webDestination)
                            scene.cancelWebHunt()
                        } else scene.stopToyPlay()
                        assertNull(pending(pet))
                        assertTrue(scene.pointToDecoration("fern"))
                        for (tick in 1..1400) {
                            scene.advanceScene(32)
                            if (scene.instinct?.gesture != null) break
                        }
                        assertEquals(PauseAccent.Kind.INSPECT, scene.instinct?.gesture?.accent?.kind)
                        val event = requireNotNull(pending(pet))
                        assertEquals(CompanionEmotion.CURIOUS, event.emotion)
                        assertEquals(CareSceneOrigin.ROOM, event.origin)
                        assertNull(prefs.emotions(pet).claim(CareSceneOrigin.OVERLAY, true))
                        CompanionEmotions(store, pet) { event.startedAt + 45_000L }.let {
                            assertEquals(CompanionEmotion.CURIOUS, it.claim(CareSceneOrigin.OVERLAY, true)?.emotion)
                        }
                    } finally { scene.releasePet() }
                }
            }
        } finally { context.clearPreferences() }
    }
}
