package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.SeededPetRandom
import com.pixelpals.app.core.motion.CompanionAbsence
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.feature.overlay.behavior.BaseBehavior
import com.pixelpals.app.feature.overlay.behavior.CorgiBehavior
import com.pixelpals.app.feature.overlay.behavior.GingerBehavior
import com.pixelpals.app.feature.overlay.behavior.LumiBehavior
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
class HomeExpressionsRenderingTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val pets = listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI)

    @Test fun returnAfterReleaseUsesRealClipsAndRespectsAccessibility(): Unit = runBlocking {
        val isolated = IsolatedHomeContext(context)
        val sheet = Bitmap.createBitmap(1200, 1440, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        val label = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 14f }
        try {
            CompanionPreferences(isolated).reducedMotion = false
            withContext(Dispatchers.Main) {
                var row = 0
                for (pet in pets) for (stage in PetStage.entries) {
                    var clock = 0L
                    val scene = HomeSceneView(isolated).apply {
                        reviewSeed = 42
                        elapsedRealtime = { clock }
                        layout(0, 0, 1000, 760)
                    }
                    try {
                        scene.loadPet(pet, stage)
                        scene.pause()
                        clock += 5_000L
                        scene.resume()
                        scene.advanceScene(10)
                        assertNull(scene.expressionClip)
                        scene.pause()
                        scene.releasePet()
                        clock += CompanionAbsence.RETURN_AFTER_MS
                        scene.resume()
                        scene.loadPet(pet, stage)
                        scene.advanceScene(10)
                        val expected = when (pet) {
                            PetType.CORGI -> "INVITE"
                            PetType.GINGER -> "groom"
                            else -> "magic"
                        }
                        assertEquals("$pet $stage", expected, scene.expressionClip)
                        val step = when (pet) {
                            PetType.CORGI -> 350
                            PetType.GINGER -> 240
                            else -> 600
                        }
                        repeat(5) { column ->
                            if (column > 0) repeat(step / 10) { scene.advanceScene(10) }
                            canvas.save()
                            canvas.translate(column * 240f, row * 240f)
                            canvas.clipRect(0f, 0f, 240f, 240f)
                            canvas.save()
                            canvas.scale(.78f, .78f)
                            canvas.translate(-346f, -380f)
                            scene.draw(canvas)
                            canvas.restore()
                            canvas.drawRect(0f, 218f, 240f, 240f, Paint().apply { color = 0xfffaf5ec.toInt() })
                            canvas.drawText("$pet $stage   +${column * step} ms", 8f, 234f, label)
                            canvas.restore()
                        }
                        scene.previewReducedMotion = true
                        scene.advanceScene(20)
                        assertNull(scene.expressionClip)
                        scene.previewReducedMotion = false
                        scene.energy = 20
                        scene.onCareCompleted(pet.name.lowercase(), com.pixelpals.app.core.care.scene.CareSceneAction.PET)
                        scene.advanceScene(20)
                        assertNull(scene.expressionClip)
                        row++
                    } finally {
                        scene.releasePet()
                    }
                }
            }
            File(context.cacheDir, "companion-expressions.png").outputStream().use {
                check(sheet.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
        } finally {
            sheet.recycle()
            isolated.clearPreferences()
        }
    }

    @Test fun desktopGreetingsUseSpeciesPosesAndPreserveUserInput(): Unit = runBlocking {
        withContext(Dispatchers.Main) {
            for (stage in PetStage.entries) for (pet in pets) {
                val bridge = TestPetBridge(context, pet, 180, overlayPetType = pet, petStage = stage)
                val random = SeededPetRandom(81)
                val behavior = when (pet) {
                    PetType.CORGI -> CorgiBehavior(bridge, random)
                    PetType.GINGER -> GingerBehavior(bridge, random)
                    PetType.LUMI -> LumiBehavior(bridge, random)
                    else -> error("Unsupported test actor")
                }
                try {
                    val loading = BaseBehavior::class.java.getDeclaredField("isLoading").apply { isAccessible = true }
                    withTimeout(10_000) { while (loading.getBoolean(behavior)) delay(25) }
                    behavior.onCompanionReturn()
                    val frames = mutableSetOf<Int>()
                    val bows = mutableSetOf<Int>()
                    repeat(60) {
                        behavior.updateIdle(1f / 60f)
                        frames += bridge.currentFrame
                        if (behavior is CorgiBehavior && behavior.isBowing) bows += bridge.currentFrame
                    }
                    val pose = when (pet) {
                        PetType.CORGI -> if (stage == PetStage.BABY) 2 else 0
                        PetType.GINGER -> 1
                        else -> 36
                    }
                    assertTrue("$pet $stage missing welcome pose in $frames", pose in frames)
                    if (behavior is CorgiBehavior) {
                        assertTrue("$stage missing bow in $bows", pose in bows)
                        if (stage == PetStage.ADULT) assertFalse(2 in frames)
                    }
                    behavior.onInteract()
                    behavior.updateInteracting(.1f)
                    if (behavior is CorgiBehavior) assertEquals(8, bridge.currentFrame)
                    assertFalse("$pet $stage greeting overrode the touch", bridge.currentFrame == pose)
                } finally {
                    behavior.destroy()
                }
            }
        }
    }

    @Test fun shortDesktopCrossingsStillLeaveTimeForActionsAndTouch(): Unit = runBlocking {
        withContext(Dispatchers.Main) {
            for (stage in PetStage.entries) {
                val bridge = TestPetBridge(context, PetType.CORGI, 600, overlayPetType = PetType.CORGI, petStage = stage)
                val dog = CorgiBehavior(bridge, SeededPetRandom(81))
                try {
                    val loading = BaseBehavior::class.java.getDeclaredField("isLoading").apply { isAccessible = true }
                    withTimeout(10_000) { while (loading.getBoolean(dog)) delay(25) }
                    val frames = mutableSetOf<Int>()
                    repeat(60 * 40) {
                        dog.updateIdle(1f / 60f)
                        frames += bridge.currentFrame
                        assertTrue(bridge.getWindowParams().x in 0..480)
                    }
                    assertTrue("No action after turns for $stage: $frames", frames.any { it == 2 || it == 3 || it == 17 })
                    dog.onInteract()
                    dog.updateInteracting(.2f)
                    assertEquals(8, bridge.currentFrame)
                    dog.onInteract()
                    dog.updateInteracting(.45f)
                    assertEquals(22, bridge.currentFrame)
                    dog.advanceScheduledRestTransition(.01f, true)
                    dog.updateInteracting(.05f)
                    assertEquals(0, bridge.currentFrame)
                    assertEquals(0f, bridge.animRotation, 0f)
                } finally {
                    dog.destroy()
                }
            }
        }
    }
}
