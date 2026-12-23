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
import com.pixelpals.app.core.care.scene.CareSceneOrigin
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.InstinctChapter
import com.pixelpals.app.core.motion.InstinctChapter.*
import com.pixelpals.app.core.motion.SeededPetRandom
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.database.HomeDecorationEntity
import com.pixelpals.app.feature.overlay.behavior.BaseBehavior
import com.pixelpals.app.feature.overlay.behavior.TestPetBridge
import java.io.File
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class InstinctStoryRenderingTest {
    private val context = IsolatedHomeContext(InstrumentationRegistry.getInstrumentation().targetContext)
    private val preferences = CompanionPreferences(context)
    private val store = context.getSharedPreferences("pixelpals_companion", Context.MODE_PRIVATE)
    private val pets = listOf(PetType.MOKI, PetType.TARO, PetType.PATITO)
    private fun field(name: String) = PetView::class.java.getDeclaredField(name).apply { isAccessible = true }
    private val update = PetView::class.java.getDeclaredMethod("update", Float::class.javaPrimitiveType)
        .apply { isAccessible = true }

    @Test fun staleHostsAndCancellationsCannotSkipChaptersOrTeachEmotions() {
        try {
            for (pet in pets) {
                val first = preferences.story(pet)
                val second = preferences.story(pet)
                assertEquals(DISCOVERY, first.begin(false))
                first.cancel()
                assertNull(first.finish())
                assertEquals(DISCOVERY, second.begin(true))
                assertEquals(DISCOVERY, first.begin(false))
                assertEquals(CompanionEmotion.CLOSE, second.finish()?.emotion)
                assertNull(first.finish())
                assertNull(second.finish())
                assertEquals(PRACTICE, first.begin(false))
                assertNull(first.finish())
                assertEquals(CONFIDENCE, second.begin(false))
                assertEquals(CompanionEmotion.CLOSE, second.finish()?.emotion)
                assertNull(first.begin(true))
                assertNull(first.finish())
                assertNull(preferences.emotions(pet).snapshot(System.currentTimeMillis()))
            }
            preferences.restoreEmotions(emptyList(), System.currentTimeMillis())
            for (pet in pets) assertEquals(DISCOVERY, preferences.story(pet).begin(false))
        } finally {
            context.clearPreferences()
        }
    }

    @Test fun bothDirectionsAcrossViewsAtBothAges() = runBlocking {
        val sheet = Bitmap.createBitmap(1080, 1920, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        val label = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 19f }
        try {
            preferences.apply {
                reducedMotion = false
                restSchedule = restSchedule.copy(enabled = false, followDoNotDisturb = false)
            }
            withContext(Dispatchers.Main) {
                for (startAtHome in listOf(true, false)) {
                    canvas.drawColor(Color.rgb(38, 37, 58))
                    val titles = listOf("Descubrimiento", "Práctica", "Confianza")
                    for ((i, pet) in pets.withIndex()) for ((j, stage) in PetStage.entries.withIndex()) {
                        val key = InstinctStory.keyFor(pet)
                        store.edit().remove(key).apply()
                        for ((index, chapter) in listOf(DISCOVERY, PRACTICE, CONFIDENCE).withIndex()) {
                            val home = (chapter != PRACTICE) == startAtHome
                            canvas.save()
                            canvas.translate(index * 360f, (2 * i + j) * 320f)
                            val age = if (stage == PetStage.BABY) "bebé" else "adulto"
                            val host = if (home) "Inicio" else "Escritorio"
                            canvas.drawText("$pet $age · $host", 8f, 20f, label)
                            canvas.drawText(titles[index], 8f, 43f, label)
                            canvas.translate(0f, 50f)
                            if (home) room(canvas, pet, stage, chapter) else desktop(canvas, pet, stage, chapter)
                            canvas.restore()
                            assertEquals("$pet $stage $host", chapter.name, store.getString(key, null)?.substringBefore(':'))
                        }
                        assertNull(preferences.story(pet).begin(false))
                        assertNull(preferences.emotions(pet).snapshot(System.currentTimeMillis()))
                    }
                    val name = if (startAtHome) "room-story.png" else "desktop-story.png"
                    File(context.cacheDir, name).outputStream().use {
                        check(sheet.compress(Bitmap.CompressFormat.PNG, 100, it))
                    }
                }
            }
        } finally {
            sheet.recycle()
            context.clearPreferences()
        }
    }

    @Test fun dailyRitualsReturnWithoutSpendingAStoryOrTeachingThemselves() = runBlocking {
        val sheet = Bitmap.createBitmap(1240, 1830, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        val label = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 18f }
        canvas.drawColor(Color.rgb(38, 37, 58))
        try {
            preferences.reducedMotion = false
            preferences.restSchedule = preferences.restSchedule.copy(enabled = false, followDoNotDisturb = false)
            withContext(Dispatchers.Main) {
                for ((i, pet) in pets.withIndex()) for ((j, stage) in PetStage.entries.withIndex()) {
                    canvas.save()
                    canvas.translate(0f, (2 * i + j) * 305f)
                    val age = if (stage == PetStage.BABY) "bebé" else "adulto"
                    canvas.drawText("$pet $age · Inicio", 8f, 24f, label)
                    canvas.drawText("Al volver", 364f, 24f, label)
                    canvas.drawText("Escritorio", 746f, 24f, label)
                    canvas.drawText("Al volver", 1010f, 24f, label)
                    canvas.translate(0f, 30f)
                    val habits = preferences.habits(pet)
                    val now = java.time.ZonedDateTime.now()
                    for (home in listOf(true, false)) {
                        // Independent copies of the same three-day history, one for each first host.
                        val edit = store.edit()
                        habits.clearInstinct(edit)
                        edit.apply()
                        for (ago in 3L downTo 1L) {
                            val at = now.minusDays(ago).toInstant().toEpochMilli()
                            CompanionResponses(store, pet) { at }.remember(
                                if (ago == 2L) CareSceneOrigin.ROOM else CareSceneOrigin.OVERLAY, CareSceneAction.PLAY, false)
                        }
                        if (home) room(canvas, pet, stage, null) else {
                            canvas.save()
                            canvas.translate(690f, 0f)
                            desktop(canvas, pet, stage, null)
                            canvas.restore()
                        }
                        val check = preferences.habits(pet)
                        val time = System.currentTimeMillis()
                        assertEquals(3, check.current(time)?.days)
                        assertEquals(0L, check.lastResponse())
                        assertNull(check.startInstinct(time, preferences.restSchedule, 90) { error("Repeated ritual") })
                        assertFalse(store.contains(InstinctStory.keyFor(pet)))
                        assertNull(preferences.emotions(pet).snapshot(time))
                    }
                    canvas.restore()
                }
            }
            File(context.cacheDir, "instinct-rituals.png").outputStream().use {
                check(sheet.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
        } finally {
            sheet.recycle()
            context.clearPreferences()
        }
    }

    private fun expectedRitual(pet: PetType): CompanionRitual = when (pet) {
        PetType.MOKI -> CompanionRitual.LOOKOUT
        PetType.TARO -> CompanionRitual.PINWHEEL
        else -> CompanionRitual.ROUND_TRIP
    }

    private fun capture(pet: PetType, chapter: InstinctChapter?, frame: Int, tick: Int): Boolean = when (pet) {
        PetType.MOKI -> frame == when (chapter) { DISCOVERY -> 2; PRACTICE, null -> 13; else -> 14 }
        PetType.TARO -> frame == when (chapter) { DISCOVERY -> 36; PRACTICE -> 37; else -> 38 }
        else -> if (chapter == DISCOVERY) frame == 11 else tick >= 15 && frame == if (chapter == PRACTICE) 9 else 4
    }

    private suspend fun room(canvas: Canvas, pet: PetType, stage: PetStage, chapter: InstinctChapter?) {
        val scene = HomeSceneView(context).apply {
            layout(0, 0, 350, 266)
            onInvitation = {}
            invitationStatus = TestPetBridge(context, pet).petStatus
            if (pet == PetType.TARO && stage == PetStage.ADULT)
                placements = listOf(HomeDecorationEntity("taro", "pinwheel", 4, 2))
            reviewSeed = 42
        }
        try {
            scene.loadPet(pet, stage)
            if (chapter == null) {
                repeat(1500) { scene.advanceScene(32) }
                assertNull(scene.instinct?.ritual)
                scene.loadPet(pet, stage)
            }
            scene.reviewSeed = null
            val action = requireNotNull(scene.instinct)
            var seen = false
            var tick = 0
            for (step in 1..4000) {
                scene.advanceScene(32)
                if (action.chapter == null && action.ritual == null) {
                    if (tick > 0) break
                    continue
                }
                assertEquals(chapter, action.chapter)
                if (chapter == null) assertEquals(expectedRitual(pet), action.ritual)
                tick++
                if (!seen && capture(pet, chapter, action.frame ?: -1, tick)) {
                    canvas.save()
                    canvas.clipRect(0, 0, 350, 266)
                    scene.draw(canvas)
                    canvas.restore()
                    seen = true
                }
            }
            assertTrue("$pet $stage $chapter home", seen)
            assertNull(action.chapter)
            assertEquals(chapter == null || chapter == CONFIDENCE || chapter == SHARED_PRACTICE,
                action.expression?.effect?.emotion == CompanionEmotion.CLOSE)
            if (chapter == null) {
                repeat(22) { scene.advanceScene(32) }
                canvas.save()
                canvas.translate(356f, 0f)
                canvas.clipRect(0, 0, 350, 266)
                scene.draw(canvas)
                canvas.restore()
            }
        } finally {
            scene.releasePet()
        }
    }

    private suspend fun desktop(canvas: Canvas, pet: PetType, stage: PetStage, chapter: InstinctChapter?) {
        val view = context.replayDesktop(pet, stage, 192, SeededPetRandom(12))
        val window = Bitmap.createBitmap(240, 240, Bitmap.Config.ARGB_8888)
        try {
            view.layoutParams = WindowManager.LayoutParams().apply {
                width = 240
                height = 240
                x = 340
                y = view.bounds.floor - 24
            }
            view.layout(0, 0, 240, 240)
            view.draw(Canvas(window))
            val actor = field("behaviorLazy").get(view) as BaseBehavior
            val loading = BaseBehavior::class.java.getDeclaredField("isLoading").apply { isAccessible = true }
            withTimeout(10_000) {
                while (loading.getBoolean(actor) || !field("statusLoaded").getBoolean(view)) delay(25)
            }
            val status = TestPetBridge(context, pet).petStatus
            view.petStatus = status
            view.hideBubble()
            field("isAnimating").setBoolean(view, true)
            field("ambientBubbleCooldown").setFloat(view, 100f)
            field("lastTimeGreetingCheckAt").setLong(view, System.currentTimeMillis())
            var seen = false
            var tick = 0
            val story = requireNotNull(view.instinctStory)
            var origin = 0
            if (chapter == null) {
                view.isCareCloudOpen = { true }
                repeat(480) { update.invoke(view, .032f) }
                assertNull(view.instinctRitual)
                view.isCareCloudOpen = { false }
            }
            for (step in 1..3000) {
                update.invoke(view, .032f)
                if (story.chapter == null && view.instinctRitual == null) {
                    if (tick > 0) break
                    continue
                }
                assertEquals(chapter, story.chapter)
                if (chapter == null) assertEquals(expectedRitual(pet), view.instinctRitual)
                if (tick == 0) origin = view.windowX
                tick++
                if (!seen && capture(pet, chapter, view.currentFrame, tick)) {
                    window.eraseColor(Color.TRANSPARENT)
                    view.draw(Canvas(window))
                    // This window travels with Patito. Keep its actual elevation above the floor.
                    val top = if (pet == PetType.PATITO) 38f + view.windowY - view.groundY else 12f
                    canvas.drawBitmap(window, 60f, top, null)
                    seen = true
                }
            }
            assertTrue("$pet $stage $chapter desktop frame=${view.currentFrame} ticks=$tick", seen)
            assertNull(story.chapter)
            assertFalse(actor.instinctActive)
            assertEquals(chapter == null || chapter == CONFIDENCE || chapter == SHARED_PRACTICE,
                view.instinctExpression?.effect?.emotion == CompanionEmotion.CLOSE)
            if (chapter == null) {
                if (pet == PetType.PATITO) {
                    assertEquals(origin, view.windowX)
                    assertEquals(view.groundY, view.windowY)
                }
                repeat(22) { update.invoke(view, .032f) }
                window.eraseColor(Color.TRANSPARENT)
                view.draw(Canvas(window))
                canvas.drawBitmap(window, 308f, if (pet == PetType.PATITO) 38f else 12f, null)
            }
            assertEquals(status, view.petStatus)
        } finally {
            view.releaseReplay()
            window.recycle()
        }
    }

    @Test fun interruptedBabySceneIsRetriedAndAnAdultContinuesOnDesktop() = runBlocking {
        val bitmap = Bitmap.createBitmap(360, 266, Bitmap.Config.ARGB_8888)
        try {
            preferences.apply {
                reducedMotion = false
                restSchedule = restSchedule.copy(enabled = false, followDoNotDisturb = false)
            }
            withContext(Dispatchers.Main) {
                for (pet in pets) {
                    val scene = HomeSceneView(context).apply {
                        layout(0, 0, 350, 266)
                        onInvitation = {}
                        invitationStatus = TestPetBridge(context, pet).petStatus
                        reviewSeed = 42
                    }
                    try {
                        scene.loadPet(pet, PetStage.BABY)
                        repeat(1500) { scene.advanceScene(32) }
                        assertFalse(store.contains(InstinctStory.keyFor(pet)))
                        scene.loadPet(pet, PetStage.BABY)
                        scene.reviewSeed = null
                        for (step in 1..4000) {
                            scene.advanceScene(32)
                            if (scene.instinct?.chapter != null) break
                        }
                        assertEquals(DISCOVERY, scene.instinct?.chapter)
                        scene.dispatchWindowVisibilityChanged(android.view.View.INVISIBLE)
                        assertNull(scene.instinct?.chapter)
                        scene.pause()
                        assertNull(scene.instinct?.chapter)
                        assertFalse(store.contains(InstinctStory.keyFor(pet)))
                    } finally {
                        scene.releasePet()
                    }
                    room(Canvas(bitmap), pet, PetStage.BABY, DISCOVERY)
                    CompanionResponses(store, pet) { System.currentTimeMillis() - 65_000L }
                        .remember(CareSceneOrigin.ROOM, CareSceneAction.PLAY, true)
                    desktop(Canvas(bitmap), pet, PetStage.ADULT, SHARED_PRACTICE)
                    assertNull(preferences.emotions(pet).snapshot(System.currentTimeMillis()))
                    assertEquals(CONFIDENCE, preferences.story(pet).begin(false))
                    store.edit().remove(InstinctStory.keyFor(pet)).apply()
                    desktop(Canvas(bitmap), pet, PetStage.BABY, DISCOVERY)
                    CompanionResponses(store, pet) { System.currentTimeMillis() - 65_000L }
                        .remember(CareSceneOrigin.OVERLAY, CareSceneAction.PLAY, true)
                    room(Canvas(bitmap), pet, PetStage.ADULT, SHARED_PRACTICE)
                    assertNull(preferences.emotions(pet).snapshot(System.currentTimeMillis()))
                    assertEquals(CONFIDENCE, preferences.story(pet).begin(false))
                }
            }
        } finally {
            bitmap.recycle()
            context.clearPreferences()
        }
    }
}
