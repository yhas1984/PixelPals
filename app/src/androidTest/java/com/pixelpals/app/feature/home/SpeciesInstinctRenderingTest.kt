package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View
import android.view.WindowManager
import com.pixelpals.app.PetView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.motion.FlightGesture
import com.pixelpals.app.core.motion.SeededPetRandom
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.database.HomeDecorationEntity
import com.pixelpals.app.feature.overlay.behavior.BaseBehavior
import com.pixelpals.app.feature.overlay.behavior.PetBehaviorFactory
import com.pixelpals.app.feature.overlay.behavior.TestPetBridge
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SpeciesInstinctRenderingTest {
    private val context = IsolatedHomeContext(InstrumentationRegistry.getInstrumentation().targetContext)
    private val pets = listOf(PetType.MOKI, PetType.TARO, PetType.PATITO)
    private val flyers = listOf(PetType.BLOOP, PetType.ANGEL, PetType.DIABLILLO)
    private val poses = mapOf(PetType.MOKI to listOf(13, 14), PetType.TARO to listOf(36, 38),
        PetType.PATITO to listOf(9, 6))

    @Test fun desktopClockRespectsTheCareCloudAndInterruptsAnActiveOuting() = runBlocking {
        fun field(name: String) = PetView::class.java.getDeclaredField(name).apply { isAccessible = true }
        val update = PetView::class.java.getDeclaredMethod("update", Float::class.javaPrimitiveType)
            .apply { isAccessible = true }
        val bitmap = Bitmap.createBitmap(266, 266, Bitmap.Config.ARGB_8888)
        try {
            CompanionPreferences(context).apply {
                reducedMotion = false
                restSchedule = restSchedule.copy(enabled = false, followDoNotDisturb = false)
            }
            withContext(Dispatchers.Main) {
                for (pet in pets + flyers) for (stage in PetStage.entries) {
                    val side = PetArtworkScale.overlayWindowSize(pet, 192, stage)
                    val view = context.replayDesktop(pet, stage, 192, SeededPetRandom(12))
                    try {
                        view.layoutParams = WindowManager.LayoutParams().apply {
                            width = side
                            height = side
                            x = 340
                            y = if (pet in flyers) 550 else view.bounds.floor - 24
                        }
                        view.layout(0, 0, side, side)
                        view.draw(Canvas(bitmap))
                        val actor = view.awaitInstinctActor()
                        view.petStatus = TestPetBridge(context, pet).petStatus
                        view.hideBubble()
                        field("isAnimating").setBoolean(view, true)
                        field("ambientBubbleCooldown").setFloat(view, 100f)
                        field("lastTimeGreetingCheckAt").setLong(view, System.currentTimeMillis())
                        var cloud = true
                        view.isCareCloudOpen = { cloud }
                        repeat(480) {
                            update.invoke(view, .032f)
                            assertFalse(actor.instinctActive)
                        }
                        cloud = false
                        for (tick in 1..1300) {
                            update.invoke(view, .032f)
                            if (actor.instinctActive) break
                        }
                        assertTrue("$pet $stage never started", actor.instinctActive)
                        repeat(14) { update.invoke(view, .032f) }
                        view.draw(Canvas(bitmap))
                        assertTrue(actor.instinctActive)
                        cloud = true
                        update.invoke(view, .032f)
                        assertFalse(actor.instinctActive)
                        if (pet in flyers) {
                            assertNull(requireNotNull(view.instinctStory).chapter)
                            assertEquals(com.pixelpals.app.core.motion.InstinctChapter.DISCOVERY,
                                CompanionPreferences(context).story(pet).begin(false))
                            assertNull(view.instinctRitual)
                            assertNull(view.instinctExpression)
                            assertEquals(1f, view.animAlpha, .001f)
                        }
                        repeat(40) { update.invoke(view, .032f) }
                        if (pet == PetType.PATITO) assertEquals(view.groundY, view.windowY)
                    } finally {
                        view.releaseReplay()
                    }
                }
            }
        } finally {
            bitmap.recycle()
            context.clearPreferences()
        }
    }

    @Test fun rasterPinwheelsKeepTheFootAndPotFixed() {
        val painter = PinwheelArtwork()
        val bitmap = Bitmap.createBitmap(192, 192, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val rect = android.graphics.RectF(0f, 0f, 192f, 192f)
        try {
            for (starter in listOf(false, true)) {
                val file = if (starter) "starters/taro_toy" else "decor/pinwheel"
                val art = context.assets.open("home3d/$file.webp").use { android.graphics.BitmapFactory.decodeStream(it) }
                fun render(angle: Float): IntArray {
                    bitmap.eraseColor(Color.TRANSPARENT)
                    painter.draw(canvas, art, rect, starter, angle)
                    return IntArray(192 * 192).also { bitmap.getPixels(it, 0, 192, 0, 0, 192, 192) }
                }
                val still = render(0f)
                val bottom = (if (starter) 132 else 163) * 192
                for (angle in listOf(42f, 110f, 238f)) {
                    val moved = render(angle)
                    assertTrue(still.indices.count { still[it] != moved[it] } > 500)
                    assertArrayEquals(still.copyOfRange(bottom, still.size), moved.copyOfRange(bottom, moved.size))
                }
                art.recycle()
            }
        } finally { bitmap.recycle() }
    }

    @Test fun bothAgesCanFinishTheirOwnOutingOnBothSurfaces() = runBlocking {
        renderOutings(pets, "instincts.png")
    }

    @Test fun bothAgesShareTheirFlightGesturesAcrossSurfaces() = runBlocking {
        renderOutings(flyers, "flight-gestures.png")
    }

    private fun sampleFrames(pet: PetType, stage: PetStage): List<Int> = when (pet) {
        PetType.BLOOP -> if (stage == PetStage.BABY) listOf(4, 5) else listOf(6, 2)
        PetType.ANGEL -> listOf(10, if (stage == PetStage.BABY) 12 else 9)
        PetType.DIABLILLO -> listOf(7, 8)
        else -> poses.getValue(pet)
    }

    private suspend fun renderOutings(group: List<PetType>, name: String) {
        val sheet = Bitmap.createBitmap(1250, 1812, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        canvas.drawColor(Color.rgb(38, 37, 58))
        val label = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 19f }
        try {
            withContext(Dispatchers.Main) {
                CompanionPreferences(context).reducedMotion = false
                val scene = HomeSceneView(context).apply { reviewSeed = 42 }
                scene.measure(View.MeasureSpec.makeMeasureSpec(350, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(266, View.MeasureSpec.EXACTLY))
                scene.layout(0, 0, 350, 266)
                for ((i, pet) in group.withIndex()) for ((j, stage) in PetStage.entries.withIndex()) {
                    canvas.save()
                    canvas.translate(0f, (2 * i + j) * 302f)
                    val age = if (stage == PetStage.BABY) "Bebé" else "Adulto"
                    canvas.drawText("$pet · $age    /    Inicio", 10f, 24f, label)
                    canvas.drawText("Escritorio", 720f, 24f, label)
                    canvas.translate(0f, 32f)
                    scene.placements = if (pet == PetType.TARO)
                        listOf(HomeDecorationEntity("taro", "pinwheel", 4, 2)) else emptyList()
                    scene.loadPet(pet, stage)
                    val action = requireNotNull(scene.instinct)
                    val expected = sampleFrames(pet, stage)
                    var slot = 0
                    for (tick in 1..6000) {
                        scene.advanceScene(32)
                        if (slot < 2 && action.frame == expected[slot] && (action.flight?.phase ?: 1f) >= .5f) {
                            canvas.save()
                            canvas.translate(slot * 354f, 0f)
                            canvas.clipRect(0, 0, 350, 266)
                            scene.draw(canvas)
                            canvas.restore()
                            slot++
                        }
                        if (slot == 2 && !action.active) break
                    }
                    assertEquals("$pet $stage room", 2, slot)
                    assertFalse(action.active)
                    desktop(canvas, pet, stage)
                    canvas.restore()
                }
                scene.releasePet()
            }
            File(context.cacheDir, name).outputStream().use {
                check(sheet.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
        } finally {
            sheet.recycle()
            context.clearPreferences()
        }
    }

    private suspend fun desktop(canvas: Canvas, pet: PetType, stage: PetStage) {
        val bridge = TestPetBridge(context, pet, 192, PetArtworkScale.forPet(pet, stage), pet, stage)
        val side = PetArtworkScale.overlayWindowSize(pet, 192, stage)
        val expected = sampleFrames(pet, stage)
        bridge.layout(0, 0, side, side)
        val actor = PetBehaviorFactory.create(pet, bridge, SeededPetRandom(12)) as BaseBehavior
        try {
            val field = BaseBehavior::class.java.getDeclaredField("isLoading").apply { isAccessible = true }
            withTimeout(10_000) {
                while (field.getBoolean(actor) || pet in flyers && actor.resourceIds.isNotEmpty() && !actor.readyForInstinct) delay(25)
            }
            var started = false
            for (tick in 1..800) {
                actor.updateIdle(.032f)
                if (actor.tryStartInstinct()) {
                    started = true
                    break
                }
            }
            assertTrue("$pet $stage desktop start", started)
            val origin = bridge.windowX
            var slot = 0
            var lifted = false
            for (tick in 1..600) {
                actor.updateIdle(.032f)
                if (pet == PetType.MOKI && actor.instinctActive && bridge.currentFrame == 13 && tick % 4 == 0)
                    checkInsect(bridge, actor)
                if (bridge.windowY < bridge.groundY - 5) lifted = true
                val gesture: FlightGesture? = (actor as? com.pixelpals.app.feature.overlay.behavior.FlyingBehavior)?.gesture
                if (slot < 2 && bridge.currentFrame == expected[slot] && (gesture?.phase ?: 1f) >= .5f) {
                    canvas.save()
                    canvas.translate(710f + slot * 270f, (266 - side) / 2f)
                    canvas.clipRect(0, 0, side, side)
                    actor.onDraw(canvas, side / 2f, side / 2f)
                    canvas.restore()
                    slot++
                }
                if (actor.instinctActive) {
                    assertEquals(1f, kotlin.math.abs(bridge.animScaleX), .001f)
                    assertEquals(1f, bridge.animScaleY, .001f)
                }
                if (slot == 2 && !actor.instinctActive) break
            }
            assertEquals("$pet $stage desktop poses", 2, slot)
            assertFalse(actor.instinctActive)
            if (pet == PetType.PATITO) {
                assertTrue(lifted)
                assertNotEquals(origin, bridge.windowX)
                assertEquals(bridge.groundY, bridge.windowY)
            } else assertEquals("$pet $stage return", origin, bridge.windowX)
        } finally {
            actor.destroy()
        }
    }

    private fun checkInsect(bridge: TestPetBridge, actor: BaseBehavior) {
        val bitmap = Bitmap.createBitmap(280, 280, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        // The extra 20px are outside the window. Keep its actual pivot for vertical fitting.
        canvas.translate(20f, 20f)
        val rotation = bridge.animRotation
        val pixels = IntArray(280 * 280)
        try {
            for (angle in listOf(0f, 90f, -90f, 180f)) {
                bridge.animRotation = angle
                bitmap.eraseColor(Color.TRANSPARENT)
                actor.onDraw(canvas, 120f, 120f)
                bitmap.getPixels(pixels, 0, 280, 0, 0, 280, 280)
                assertTrue("Insect visible on wall $angle", pixels.any { it == 0xffffce59.toInt() })
                assertFalse("Clipping on wall $angle", pixels.indices.any {
                    (it % 280 !in 20..259 || it / 280 !in 20..259) && Color.alpha(pixels[it]) > 16
                })
            }
        } finally {
            bridge.animRotation = rotation
            bitmap.recycle()
        }
    }
}
