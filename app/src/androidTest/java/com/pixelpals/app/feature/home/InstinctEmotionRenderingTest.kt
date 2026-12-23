package com.pixelpals.app.feature.home

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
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
import com.pixelpals.app.core.motion.InstinctClock
import com.pixelpals.app.core.motion.PauseAccent
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.motion.SeededPetRandom
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.database.HomeDecorationEntity
import com.pixelpals.app.feature.overlay.behavior.TestPetBridge
import java.io.File
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class InstinctEmotionRenderingTest {
    private val context = IsolatedHomeContext(InstrumentationRegistry.getInstrumentation().targetContext)
    private val preferences = CompanionPreferences(context)
    private val store = context.getSharedPreferences("pixelpals_companion", Context.MODE_PRIVATE)
    private val flyers = listOf(PetType.BLOOP, PetType.ANGEL, PetType.DIABLILLO)
    private val original = listOf(PetType.MOKI, PetType.TARO, PetType.PATITO)
    private fun field(name: String) = PetView::class.java.getDeclaredField(name).apply { isAccessible = true }
    private val update = PetView::class.java.getDeclaredMethod("update", Float::class.javaPrimitiveType)
        .apply { isAccessible = true }

    private fun completed(pet: PetType, stage: PetStage, origin: CareSceneOrigin, action: CareSceneAction) {
        val status = TestPetBridge(context, pet).petStatus
        val request = CareSceneRequest("$pet-$stage-$origin-$action", "render", pet, action, origin, CareSceneMode.MANUAL)
        CompanionResponses(store, pet) { System.currentTimeMillis() - 65_000L }
            .completed(request, CareSceneResult.Completed(status, status))
        assertEquals(CompanionEmotion.after(action), pending(pet))
        assertNull(preferences.emotions(pet).claim(origin, true))
    }

    private fun pending(pet: PetType) = preferences.emotions(pet).snapshot(System.currentTimeMillis())?.emotion

    @Test fun bothHostsConsumeOnlyTheNextVisibleDecision() = render(false)
    @Test fun reverseHandoffUsesTheSamePosesAndPlayContinues() = render(true)

    @Test fun flyersConsumeInBothHosts() = render(false, flyers)
    @Test fun flyersReverseHandoffContinuesIntoFlight() = render(true, flyers)

    /** Real room actors with a repeatable first decision and no forced motion state. */
    @Test fun freshRoomAcknowledgesDesktopPlayBeforeWandering(): Unit = runBlocking {
        val report = File(context.cacheDir, "room-return.csv")
        report.writeText("pet,stage,seed,response_ms,rest_ms,travel_ms\n")
        preferences.reducedMotion = false
        preferences.restSchedule = preferences.restSchedule.copy(enabled = false, followDoNotDisturb = false)
        val motionField = HomeSceneView::class.java.getDeclaredField("motion").apply { isAccessible = true }
        try {
            withContext(Dispatchers.Main) {
                for (pet in PetType.entries.filter(InstinctClock::supportsContinuity)) {
                    for (stage in PetStage.entries) for (seed in listOf(4, 19, 42)) {
                        val scene = HomeSceneView(context)
                        try {
                            scene.reviewSeed = seed
                            scene.temperatureReader = { 34f }
                            scene.layout(0, 0, 1000, 760)
                            scene.onInvitation = { fail("Unexpected invitation") }
                            scene.loadPet(pet, stage)
                            scene.reviewSeed = null
                            scene.invitationStatus = TestPetBridge(context, pet).petStatus
                            val motion = motionField.get(scene) as CompanionMotion
                            val actor = requireNotNull(scene.instinct)
                            CompanionResponses(store, pet) { System.currentTimeMillis() - 65_000L }
                                .remember(CareSceneOrigin.OVERLAY, CareSceneAction.PLAY, false)
                            var rest = 0
                            var travel = 0
                            val tick = (1..600).firstOrNull { index ->
                                scene.advanceScene(50)
                                if (motion.activity == CompanionActivity.REST) rest++
                                if (motion.isApproaching) travel++
                                if (index == 99) check(pending(pet) == CompanionEmotion.EXCITED)
                                actor.expression?.effect?.emotion == CompanionEmotion.EXCITED ||
                                    actor.gesture?.accent?.kind == PauseAccent.Kind.PLAY
                            } ?: error("$pet $stage seed=$seed failed to respond in 30 s, rest=$rest travel=$travel")
                            report.appendText("$pet,$stage,$seed,${tick * 50},${rest * 50},${travel * 50}\n")
                            // Tela waits for a junction. The others have an idle pose on entry.
                            if (pet != PetType.TELA) {
                                assertTrue("$pet $stage seed=$seed tick=$tick", tick in 100..142)
                                assertEquals(0, rest + travel)
                            }
                            assertNull(pending(pet))
                            assertFalse(motion.isTurning)
                            assertEquals(0f, motion.speed, 0f)
                        } finally {
                            scene.releasePet()
                        }
                    }
                }
            }
        } finally {
            context.clearPreferences()
        }
    }

    private fun render(reverse: Boolean, group: List<PetType> = original) = runBlocking {
        val sheet = Bitmap.createBitmap(1250, 1840, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        val label = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 18f }
        canvas.drawColor(Color.rgb(38, 37, 58))
        canvas.drawText(if (reverse) "Inicio · Cercanía" else "Inicio · Curiosidad", 8f, 27f, label)
        canvas.drawText(if (reverse) "Inicio · Serenidad" else "Inicio · Entusiasmo", 362f, 27f, label)
        canvas.drawText(if (reverse) "Escritorio · Curiosidad" else "Escritorio · Cercanía", 718f, 27f, label)
        canvas.drawText(if (reverse) "Escritorio · Entusiasmo" else "Escritorio · Serenidad", 980f, 27f, label)
        try {
            preferences.apply {
                reducedMotion = false
                restSchedule = restSchedule.copy(enabled = false, followDoNotDisturb = false)
            }
            withContext(Dispatchers.Main) {
                for ((i, pet) in group.withIndex()) for ((j, stage) in PetStage.entries.withIndex()) {
                    canvas.save()
                    canvas.translate(0f, 40f + (i * 2 + j) * 300f)
                    val age = if (stage == PetStage.BABY) "Bebé" else "Adulto"
                    canvas.drawText("$pet · $age", 8f, 20f, label)
                    canvas.translate(0f, 26f)
                    if (reverse) {
                        roomAfterCare(canvas, pet, stage, CareSceneAction.PET, 0f)
                        roomAfterCare(canvas, pet, stage, CareSceneAction.FEED, 354f)
                        desktop(canvas, pet, stage, null, 710f)
                        desktop(canvas, pet, stage, CareSceneAction.PLAY, 980f)
                    } else {
                        room(canvas, pet, stage)
                        desktop(canvas, pet, stage, CareSceneAction.PET, 710f)
                        desktop(canvas, pet, stage, CareSceneAction.FEED, 980f)
                    }
                    canvas.restore()
                }
            }
            val prefix = if (group == flyers) "flight-" else ""
            val name = if (reverse) "reverse.png" else "emotions.png"
            File(context.cacheDir, prefix + name).outputStream().use {
                check(sheet.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
        } finally {
            sheet.recycle()
            context.clearPreferences()
        }
    }

    private suspend fun room(canvas: Canvas, pet: PetType, stage: PetStage) {
        val scene = HomeSceneView(context).apply {
            layout(0, 0, 350, 266)
            onInvitation = {}
            invitationStatus = TestPetBridge(context, pet).petStatus
            placements = listOf(HomeDecorationEntity(pet.name.lowercase(), "fern", 0, 2))
        }
        try {
            // Seed only the motion selector. The review surface cannot spend a live emotion.
            scene.reviewSeed = 42
            scene.loadPet(pet, stage)
            scene.reviewSeed = null
            assertTrue(scene.pointToDecoration("fern"))
            assertNull(pending(pet))
            for (tick in 1..900) {
                scene.advanceScene(32)
                if (scene.instinct?.expression != null || scene.instinct?.flight != null) break
            }
            assertEquals(CompanionEmotion.CURIOUS, pending(pet))
            repeat(24) { scene.advanceScene(32) }
            canvas.save()
            canvas.clipRect(0, 0, 350, 266)
            scene.draw(canvas)
            canvas.restore()
            scene.stopToyPlay()
            completed(pet, stage, CareSceneOrigin.OVERLAY, CareSceneAction.PLAY)
            scene.reviewSeed = 42
            scene.loadPet(pet, stage)
            repeat(600) { scene.advanceScene(32) }
            assertEquals(CompanionEmotion.EXCITED, pending(pet))
            scene.loadPet(pet, stage)
            scene.reviewSeed = null
            scene.previewReducedMotion = true
            repeat(600) { scene.advanceScene(32) }
            assertEquals(CompanionEmotion.EXCITED, pending(pet))
            scene.previewReducedMotion = false
            for (tick in 1..3000) {
                scene.advanceScene(32)
                if (scene.instinct?.expression != null) break
            }
            assertEquals("$pet $stage room", CompanionEmotion.EXCITED, scene.instinct?.expression?.effect?.emotion)
            assertNull(pending(pet))
            repeat(9) { scene.advanceScene(32) }
            canvas.save()
            canvas.translate(354f, 0f)
            canvas.clipRect(0, 0, 350, 266)
            scene.draw(canvas)
            canvas.restore()
            repeat(24) { scene.advanceScene(32) }
            assertTrue(scene.instinct?.active == true)
            assertNull(scene.instinct?.expression)
            scene.pause()
            assertFalse(requireNotNull(scene.instinct).active)
            assertNull(preferences.emotions(pet).claim(CareSceneOrigin.OVERLAY, true))
        } finally {
            scene.releasePet()
        }
    }

    private suspend fun roomAfterCare(canvas: Canvas, pet: PetType, stage: PetStage, action: CareSceneAction, x: Float) {
        val status = TestPetBridge(context, pet).petStatus
        val scene = HomeSceneView(context).apply {
            layout(0, 0, 350, 266)
            onInvitation = {}
            invitationStatus = status.copy(hygiene = 15)
            reviewSeed = 42
        }
        try {
            scene.loadPet(pet, stage)
            scene.reviewSeed = null
            completed(pet, stage, CareSceneOrigin.OVERLAY, action)
            repeat(620) { scene.advanceScene(32) }
            assertEquals(CompanionEmotion.after(action), pending(pet))
            scene.invitationStatus = status
            for (tick in 1..3000) {
                scene.advanceScene(32)
                if (scene.instinct?.expression != null) break
            }
            assertEquals(CompanionEmotion.after(action), scene.instinct?.expression?.effect?.emotion)
            assertNull(pending(pet))
            repeat(21) { scene.advanceScene(32) }
            canvas.save()
            canvas.translate(x, 0f)
            canvas.clipRect(0, 0, 350, 266)
            scene.draw(canvas)
            canvas.restore()
            scene.isEditing = true
            assertFalse(requireNotNull(scene.instinct).active)
        } finally {
            scene.releasePet()
        }
    }

    private suspend fun desktop(canvas: Canvas, pet: PetType, stage: PetStage, action: CareSceneAction?, x: Float) {
        val view = context.replayDesktop(pet, stage, 192, SeededPetRandom(12))
        val side = PetArtworkScale.overlayWindowSize(pet, 192, stage)
        val window = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
        try {
            view.layoutParams = WindowManager.LayoutParams().apply {
                width = side
                height = side
                this.x = 340
                y = if (pet in flyers) 550 else view.bounds.floor - 24
            }
            view.layout(0, 0, side, side)
            view.draw(Canvas(window))
            val actor = view.awaitInstinctActor()
            val status = TestPetBridge(context, pet).petStatus
            view.petStatus = status
            view.hideBubble()
            field("isAnimating").setBoolean(view, true)
            field("ambientBubbleCooldown").setFloat(view, 100f)
            field("lastTimeGreetingCheckAt").setLong(view, System.currentTimeMillis())
            val expected = action?.let(CompanionEmotion::after) ?: CompanionEmotion.CURIOUS
            if (action == null) CompanionEmotions(store, pet) { System.currentTimeMillis() - 65_000L }
                .explored(CareSceneOrigin.ROOM)
            else completed(pet, stage, CareSceneOrigin.ROOM, action)
            var cloud = true
            view.isCareCloudOpen = { cloud }
            repeat(480) { update.invoke(view, .032f) }
            assertEquals(expected, pending(pet))
            cloud = false
            for (tick in 1..1300) {
                update.invoke(view, .032f)
                if (view.instinctExpression != null) break
            }
            assertEquals("$pet $stage desktop", expected, view.instinctExpression?.effect?.emotion)
            assertNull(pending(pet))
            repeat(if (action == CareSceneAction.PLAY) 9 else 22) { update.invoke(view, .032f) }
            assertEquals(view.instinctExpression?.frame, view.currentFrame)
            window.eraseColor(Color.TRANSPARENT)
            view.draw(Canvas(window))
            canvas.drawBitmap(window, x, (266 - side) / 2f, null)
            if (action == CareSceneAction.PLAY) {
                repeat(24) { update.invoke(view, .032f) }
                assertNull(view.instinctExpression)
                assertTrue(actor.instinctActive)
            }
            cloud = true
            update.invoke(view, .032f)
            assertNull(view.instinctExpression)
            assertFalse(actor.instinctActive)
            assertNull(preferences.emotions(pet).claim(CareSceneOrigin.ROOM, true))
            assertEquals(status, view.petStatus)
        } finally {
            view.releaseReplay()
            window.recycle()
        }
    }
}
