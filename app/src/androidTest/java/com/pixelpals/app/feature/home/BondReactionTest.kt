package com.pixelpals.app.feature.home

import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.BondMoment
import com.pixelpals.app.core.motion.CompanionAbsence
import com.pixelpals.app.core.motion.SeededPetRandom
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.database.CompanionHomeEntity
import com.pixelpals.app.feature.overlay.behavior.*
import java.io.File
import java.util.Locale
import kotlinx.coroutines.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BondReactionTest {
    private val context = IsolatedHomeContext(InstrumentationRegistry.getInstrumentation().targetContext)
    private val pets = listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI)
    private val actions = listOf(CareSceneAction.PET, CareSceneAction.PLAY, CareSceneAction.FEED)
    private val clips = listOf(listOf("LOOK", "INVITE", "SNIFF"), listOf("blink", "tail", "groom"),
        listOf("front_social", "magic", "meal_glow"))

    @After fun cleanup() = context.clearPreferences()

    @Test fun careAndLearnedReturnsUseTheCurrentPetAndKeepSleepQuiet(): Unit = runBlocking {
        CompanionPreferences(context).reducedMotion = false
        val sheet = Bitmap.createBitmap(1080, 1440, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        try {
            withContext(Dispatchers.Main) {
                for ((i, pet) in pets.withIndex()) for ((j, stage) in PetStage.entries.withIndex()) {
                    var clock = 0L
                    val scene = HomeSceneView(context).apply {
                        reviewSeed = 42
                        elapsedRealtime = { clock }
                        layout(0, 0, 1000, 760)
                    }
                    val id = pet.name.lowercase()
                    try {
                        scene.loadPet(pet, stage)
                        val home = CompanionHomeEntity(id, touchCount = 8, playCount = 3)
                        scene.home = home
                        scene.bond = 35
                        scene.pause()
                        clock += CompanionAbsence.RETURN_AFTER_MS
                        scene.resume()
                        scene.advanceScene(10)
                        assertEquals("$pet $stage return", clips[i][0], scene.expressionClip)
                        for ((k, action) in actions.withIndex()) {
                            scene.onCareCompleted(id, action)
                            scene.advanceScene(10)
                            assertEquals("$pet $stage $action", clips[i][k], scene.expressionClip)
                            repeat(if (pet == PetType.LUMI) 32 else 8) { scene.advanceScene(50) }
                            canvas.save()
                            canvas.translate(k * 360f, (2 * i + j) * 240f)
                            canvas.clipRect(0f, 0f, 360f, 240f)
                            canvas.scale(.60f, .60f)
                            canvas.translate(-200f, -290f)
                            scene.draw(canvas)
                            canvas.restore()
                        }
                        scene.onCareCompleted(id, CareSceneAction.REST)
                        assertNull(scene.expressionClip)
                        scene.onCareCompleted("other", CareSceneAction.PET)
                        scene.advanceScene(10)
                        assertNull(scene.expressionClip)
                        scene.isUnwell = true
                        scene.onCareCompleted(id, CareSceneAction.PLAY)
                        scene.advanceScene(50)
                        assertNull(scene.expressionClip)
                        assertSame(home, scene.home)
                        assertEquals(35, scene.bond)
                    } finally { scene.releasePet() }
                }
            }
            File(context.cacheDir, "bond-home.png").outputStream().use {
                check(sheet.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
        } finally { sheet.recycle() }
    }

    @Test fun desktopReactsToCareUsingSpeciesArtworkWithoutASecondInteraction(): Unit = runBlocking {
        val sheet = Bitmap.createBitmap(720, 1440, Bitmap.Config.ARGB_8888)
        sheet.eraseColor(0xff28253b.toInt())
        val canvas = Canvas(sheet)
        try {
            withContext(Dispatchers.Main) {
                for ((i, pet) in pets.withIndex()) for ((j, stage) in PetStage.entries.withIndex()) {
                    val bridge = TestPetBridge(context, pet, 180, overlayPetType = pet, petStage = stage)
                    val behavior = PetBehaviorFactory.create(pet, bridge, SeededPetRandom(81))
                    val loading = BaseBehavior::class.java.getDeclaredField("isLoading").apply { isAccessible = true }
                    try {
                        // Ginger loads the seated gestures separately from the movement sheet.
                        withTimeout(10_000) {
                            while (loading.getBoolean(behavior) ||
                                (behavior is GingerBehavior && !behavior.hasBondArtwork)) delay(25)
                        }
                        val original = bridge.petStatus
                        for ((column, action) in actions.withIndex()) {
                            bridge.state = com.pixelpals.app.core.domain.PetState.IDLE
                            bridge.getWindowParams().let { it.y = bridge.groundY; bridge.updateWindowLayout(it) }
                            if (behavior is CorgiBehavior) behavior.resumeAfterCare(false, false, true)
                            else behavior.reset()
                            behavior.onBondMoment(requireNotNull(BondMoment.afterCare(action)))
                            val frames = mutableSetOf<Int>()
                            repeat(when (pet) { PetType.CORGI -> 42; PetType.LUMI -> 96; else -> 26 }) {
                                behavior.updateIdle(1f / 60f)
                                frames += bridge.currentFrame
                            }
                            when (pet) {
                                PetType.CORGI -> if (action == CareSceneAction.PLAY) {
                                    assertTrue((behavior as CorgiBehavior).isBowing)
                                    assertEquals(if (stage == PetStage.BABY) 2 else 0, bridge.currentFrame)
                                } else assertTrue("$action $stage $frames", (if (column == 0) 22 else 3) in frames)
                                PetType.GINGER -> if (action == CareSceneAction.FEED) assertTrue(1 in frames)
                                    else assertEquals(clips[i][column], GingerBehavior::class.java.getDeclaredField("gesture")
                                        .apply { isAccessible = true }.get(behavior))
                                PetType.LUMI -> assertTrue("$action $stage $frames", listOf(24, 36, 24)[column] in frames)
                                else -> error("Unsupported test pet")
                            }
                            canvas.save()
                            canvas.translate(column * 240f, (2 * i + j) * 240f)
                            canvas.clipRect(0f, 0f, 240f, 240f)
                            behavior.onDraw(canvas, 120f, 120f)
                            canvas.restore()
                        }
                        assertSame(original, bridge.petStatus)
                    } finally { behavior.destroy() }
                }
            }
            File(context.cacheDir, "bond-desktop.png").outputStream().use {
                check(sheet.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
        } finally { sheet.recycle() }
    }

    @Test fun greetingsKeepBothNamesAndDistinctLocalizedReactions() {
        for (locale in listOf("es", "en")) {
            val localized = context.createConfigurationContext(Configuration(context.resources.configuration).apply {
                setLocale(Locale.forLanguageTag(locale))
            })
            val greetings = mutableSetOf<String>()
            for (pet in pets) {
                for (action in actions) {
                    val greeting = CompanionGreetings.home(localized, "Sol", "Ana", 70, pet, BondMoment.afterCare(action))
                    assertTrue(greeting.contains("Sol") && greeting.contains("Ana"))
                    greetings += greeting
                }
                assertNotEquals(CompanionGreetings.bubble(pet, BondMoment.PET, 34),
                    CompanionGreetings.bubble(pet, BondMoment.PET, 35))
            }
            assertEquals(9, greetings.size)
        }
    }
}
