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
import com.pixelpals.app.core.care.scene.CareSceneOrigin
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.InstinctChapter
import com.pixelpals.app.core.motion.InstinctChapter.*
import com.pixelpals.app.core.motion.PauseAccent
import com.pixelpals.app.core.motion.PauseGesture
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.motion.SeededPetRandom
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.feature.overlay.behavior.TestPetBridge
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PauseStoryRenderingTest {
    private val context = IsolatedHomeContext(InstrumentationRegistry.getInstrumentation().targetContext)
    private val prefs = CompanionPreferences(context)
    private val store = context.getSharedPreferences("pixelpals_companion", Context.MODE_PRIVATE)
    private val pets = listOf(PetType.YUKI, PetType.MENTA, PetType.TELA)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        color = Color.WHITE
        textSize = 17f
    }
    private fun field(name: String) = PetView::class.java.getDeclaredField(name).apply { isAccessible = true }
    private val update = PetView::class.java.getDeclaredMethod("update", Float::class.javaPrimitiveType)
        .apply { isAccessible = true }
    private val moments = listOf(.16f, .32f, .45f, .55f, .68f, .82f)
    private var sequence: Canvas? = null
    private val actorField = HomeSceneView::class.java.getDeclaredField("actor").apply { isAccessible = true }
    private fun record(pet: PetType) = store.getString(InstinctStory.keyFor(pet), null)

    @Before fun prepare() {
        prefs.reducedMotion = false
        prefs.restSchedule = prefs.restSchedule.copy(enabled = false, followDoNotDisturb = false)
    }
    @After fun release() = context.clearPreferences()

    @Test fun learnedRitualsInRoom() = rituals(true)
    @Test fun learnedRitualsOnDesktop() = rituals(false)

    private fun learn(pet: PetType) {
        val habits = prefs.habits(pet)
        val edit = store.edit()
        habits.clearInstinct(edit)
        edit.putString(InstinctStory.keyFor(pet), "DISCOVERY:${System.currentTimeMillis() - 3_600_000L}").apply()
        val now = java.time.ZonedDateTime.now()
        for (ago in 3L downTo 1L) {
            val at = now.minusDays(ago).toInstant().toEpochMilli()
            CompanionResponses(store, pet) { at }.remember(
                if (ago == 2L) CareSceneOrigin.ROOM else CareSceneOrigin.OVERLAY, CareSceneAction.PLAY, false)
        }
    }

    private fun rituals(inRoom: Boolean): Unit = runBlocking {
        val strip = Bitmap.createBitmap(1380, 1470, Bitmap.Config.ARGB_8888)
        sequence = Canvas(strip).apply { drawColor(0xff26253a.toInt()) }
        val host = if (inRoom) "inicio" else "escritorio"
        try {
            withContext(Dispatchers.Main) {
                for ((i, pet) in pets.withIndex()) for ((j, stage) in PetStage.entries.withIndex()) {
                    sequence?.drawText(pet.name + if (stage == PetStage.BABY) " · Bebé" else " · Adulto",
                        10f, (i * 2 + j) * 245f + 18f, paint)
                    learn(pet)
                    val checkpoint = record(pet)
                    if (inRoom) home(pet, stage, null, null) else desktop(pet, stage, null, null)
                    val now = System.currentTimeMillis()
                    val habits = prefs.habits(pet)
                    assertEquals(3, habits.current(now)?.days)
                    assertEquals(0L, habits.lastResponse())
                    assertNull(prefs.emotions(pet).snapshot(now))
                    assertEquals(checkpoint, record(pet))
                    assertNull(habits.startInstinct(now, prefs.restSchedule, 90) { error("Repeated ritual") })
                    if (stage == PetStage.BABY) {
                        if (inRoom) desktop(pet, PetStage.ADULT, PRACTICE, null)
                        else home(pet, PetStage.ADULT, PRACTICE, null)
                    }
                }
            }
            File(context.cacheDir, "ritual-$host.png").outputStream().use {
                check(strip.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
        } finally {
            sequence = null
            strip.recycle()
        }
    }

    @Test fun interruptionKeepsTodaysReservationAndLeavesTheStoryAlone(): Unit = runBlocking {
        withContext(Dispatchers.Main) {
            for (pet in pets) for (inRoom in listOf(true, false)) {
                learn(pet)
                val previous = record(pet)
                if (inRoom) home(pet, PetStage.BABY, null, null, interrupt = true)
                else desktop(pet, PetStage.ADULT, null, null, interrupt = true)
                assertEquals(previous, record(pet))
                if (inRoom) desktop(pet, PetStage.ADULT, PRACTICE, null)
                else home(pet, PetStage.ADULT, PRACTICE, null)
            }
        }
    }

    @Test fun startInRoom() = render(true)
    @Test fun startOnDesktop() = render(false)

    private fun render(roomFirst: Boolean): Unit = runBlocking {
        val board = Bitmap.createBitmap(1160, 1570, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(board)
        canvas.drawColor(0xff26253a.toInt())
        val strip = Bitmap.createBitmap(1380, 1470, Bitmap.Config.ARGB_8888)
        sequence = Canvas(strip).apply { drawColor(0xff26253a.toInt()) }
        val names = listOf("Descubrimiento", "Práctica", "Práctica compartida", "Dominio")
        val prefix = if (roomFirst) "inicio" else "escritorio"
        try {
            withContext(Dispatchers.Main) {
                for ((i, pet) in pets.withIndex()) for ((j, stage) in PetStage.entries.withIndex()) {
                    val y = 63f + (i * 2 + j) * 250f
                    sequence?.drawText(pet.name + if (stage == PetStage.BABY) " · Bebé" else " · Adulto",
                        10f, (i * 2 + j) * 245f + 18f, paint)
                    canvas.drawText(pet.name, 12f, y + 112f, paint)
                    canvas.drawText(if (stage == PetStage.BABY) "Bebé" else "Adulto", 12f, y + 136f, paint)
                    store.edit().remove(InstinctStory.keyFor(pet)).apply()
                    var discovery: String? = null
                    for ((k, chapter) in listOf(DISCOVERY, PRACTICE, SHARED_PRACTICE, CONFIDENCE).withIndex()) {
                        val room = (chapter == DISCOVERY || chapter == CONFIDENCE) == roomFirst
                        if (chapter == SHARED_PRACTICE) {
                            // Compare the two variants from the exact same discovery checkpoint.
                            store.edit().putString(InstinctStory.keyFor(pet), requireNotNull(discovery)).apply()
                            CompanionResponses(store, pet) { System.currentTimeMillis() - 65_000L }
                                .remember(if (room) CareSceneOrigin.OVERLAY else CareSceneOrigin.ROOM, CareSceneAction.PLAY, true)
                        }
                        val x = 132f + k * 255f
                        if (i == 0 && j == 0) {
                            canvas.drawText(names[k], x, 24f, paint)
                            canvas.drawText(if (room) "Inicio" else "Escritorio", x, 47f, paint)
                        }
                        canvas.save()
                        canvas.translate(x, y)
                        if (room) home(pet, stage, chapter, canvas) else desktop(pet, stage, chapter, canvas)
                        canvas.restore()
                        assertEquals(chapter.name, record(pet)?.substringBefore(':'))
                        if (chapter == DISCOVERY) discovery = record(pet)
                        assertNull(prefs.emotions(pet).snapshot(System.currentTimeMillis()))
                    }
                    assertNull(prefs.story(pet).begin(false))
                }
            }
        } finally {
            File(context.cacheDir, "story-$prefix.png").outputStream().use {
                check(board.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
            File(context.cacheDir, "dominio-$prefix.png").outputStream().use {
                check(strip.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
            sequence = null
            strip.recycle()
            board.recycle()
        }
    }

    @Test fun interruptedBabyRetriesAndAdultContinuesAcrossHosts(): Unit = runBlocking {
        withContext(Dispatchers.Main) {
            for (pet in pets) {
                home(pet, PetStage.BABY, DISCOVERY, null, interrupt = true)
                assertNull(record(pet))
                desktop(pet, PetStage.BABY, DISCOVERY, null)
                val saved = requireNotNull(record(pet))
                desktop(pet, PetStage.ADULT, PRACTICE, null, interrupt = true)
                assertEquals(saved, record(pet))
                home(pet, PetStage.ADULT, PRACTICE, null)
                desktop(pet, PetStage.ADULT, CONFIDENCE, null)
                assertNull(prefs.story(pet).begin(false))
            }
        }
    }

    private fun follow(pet: PetType, chapter: InstinctChapter?, current: () -> PauseGesture?,
                       tick: () -> Unit, interrupt: (() -> Unit)?, draw: (Boolean) -> Unit) {
        val previous = record(pet)
        val gesture = requireNotNull(current()) { "$pet $chapter did not begin" }
        assertEquals(chapter, gesture.chapter)
        assertEquals(chapter == null, gesture.ritual != null)
        assertEquals(chapter == SHARED_PRACTICE, gesture.responding)
        var captured = false
        for (frame in 1..220) {
            if (current() !== gesture) break
            assertEquals(previous, record(pet))
            val moment = if (chapter == null) .72f else if (chapter == CONFIDENCE) .82f else if (chapter == DISCOVERY) .38f else .65f
            val capture = !captured && !gesture.responding && gesture.progress >= moment
            draw(capture)
            if (capture) {
                captured = true
                if (interrupt != null) {
                    interrupt()
                    assertNull(current())
                    assertEquals(previous, record(pet))
                    return
                }
            }
            tick()
        }
        assertTrue(captured)
        if (chapter == null) assertEquals(previous, record(pet))
        else assertEquals(chapter.name, record(pet)?.substringBefore(':'))
        if (chapter == null || chapter == CONFIDENCE || chapter == SHARED_PRACTICE) {
            assertEquals(PauseAccent.Kind.NESTLE, current()?.accent?.kind)
            repeat(90) { tick() }
        }
        assertNull(current())
    }

    private fun sample(pet: PetType, stage: PetStage, gesture: PauseGesture, index: Int): RectF? {
        if (sequence == null || (gesture.ritual == null && gesture.chapter != CONFIDENCE) || index !in moments.indices ||
            gesture.progress < moments[index]) return null
        val x = index * 230f
        val y = (2 * pets.indexOf(pet) + if (stage == PetStage.BABY) 0 else 1) * 245f + 21f
        return RectF(x, y, x + 224f, y + 224f)
    }

    private suspend fun home(pet: PetType, stage: PetStage, chapter: InstinctChapter?,
                             board: Canvas?, interrupt: Boolean = false) {
        val scene = HomeSceneView(context).apply {
            layout(0, 0, 1000, 760)
            temperatureReader = { 34f }
            reviewSeed = 7
            reviewHour = 14
            onInvitation = {}
            invitationStatus = TestPetBridge(context, pet).petStatus
        }
        val room = Bitmap.createBitmap(1000, 760, Bitmap.Config.ARGB_8888)
        try {
            scene.loadPet(pet, stage)
            scene.reviewSeed = null
            val actor = actorField.get(scene) as RectF
            val outing = requireNotNull(scene.instinct)
            for (tick in 1..4500) {
                scene.advanceScene(32)
                if (outing.gesture != null) break
            }
            assertEquals("$pet $stage room", chapter, outing.chapter)
            val stop: (() -> Unit)? = if (!interrupt) null else ({
                if (pet == PetType.TELA) assertTrue(scene.huntFly()) else scene.pause()
            })
            var moment = 0
            follow(pet, chapter, { outing.gesture }, { scene.advanceScene(32) }, stop) { capture ->
                val cell = sample(pet, stage, requireNotNull(outing.gesture), moment)
                if (cell != null || capture && board != null) {
                    scene.draw(Canvas(room))
                    val x = (actor.centerX().toInt() - 168).coerceIn(0, 664)
                    val y = (actor.centerY().toInt() - 168).coerceIn(0, 424)
                    val crop = Rect(x, y, x + 336, y + 336)
                    if (capture) board?.drawBitmap(room, crop, RectF(0f, 0f, 248f, 248f), paint)
                    if (cell != null) {
                        sequence?.drawBitmap(room, crop, cell, paint)
                        moment++
                    }
                }
            }
            if (!interrupt && (chapter == null || board != null && chapter == CONFIDENCE)) assertEquals(moments.size, moment)
            assertNull(outing.chapter)
        } finally {
            scene.releasePet()
            room.recycle()
        }
    }

    private suspend fun desktop(pet: PetType, stage: PetStage, chapter: InstinctChapter?,
                                board: Canvas?, interrupt: Boolean = false) {
        val side = PetArtworkScale.overlayWindowSize(pet, 192, stage)
        val view = context.replayDesktop(pet, stage, 192, SeededPetRandom(12))
        val tile = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(tile)
        try {
            view.layoutParams = WindowManager.LayoutParams().apply {
                width = side
                height = side
                x = 340
                y = view.bounds.floor - 24
            }
            view.layout(0, 0, side, side)
            view.draw(canvas)
            val actor = view.awaitInstinctActor()
            val status = TestPetBridge(context, pet).petStatus
            view.petStatus = status
            view.hideBubble()
            view.onBatteryTemperatureChanged(34f)
            field("isAnimating").setBoolean(view, true)
            field("lastTimeGreetingCheckAt").setLong(view, System.currentTimeMillis())
            val minutes = field("activeSecondsAccumulator")
            var cloud = false
            view.isCareCloudOpen = { cloud }
            for (tick in 1..7200) {
                if (tick % 1000 == 0) minutes.setFloat(view, 0f)
                update.invoke(view, .032f)
                if (actor.instinctActive) break
            }
            val story = requireNotNull(view.instinctStory)
            assertEquals("$pet $stage desktop", chapter, story.chapter)
            val x = view.windowX
            val y = view.windowY
            val inset = (side - view.petSpriteSize) / 2
            val pixels = IntArray(side * side)
            val stop: (() -> Unit)? = if (!interrupt) null else ({
                if (pet == PetType.YUKI) view.onBatteryTemperatureChanged(42f) else cloud = true
                update.invoke(view, .032f)
                Unit
            })
            var moment = 0
            follow(pet, chapter, { actor.pauseRoutine?.gesture }, { update.invoke(view, .032f) }, stop) { capture ->
                assertEquals(x, view.windowX)
                assertEquals(y, view.windowY)
                tile.eraseColor(Color.TRANSPARENT)
                view.draw(canvas)
                tile.getPixels(pixels, 0, side, 0, 0, side, side)
                var visible = 0
                for (i in pixels.indices) {
                    if (Color.alpha(pixels[i]) < 8) continue
                    check(i % side in inset until side - inset && i / side in inset until side - inset) {
                        "$pet $stage $chapter at ${i % side},${i / side} t=${actor.pauseRoutine?.gesture?.progress}"
                    }
                    visible++
                }
                assertTrue(visible > 250)
                sample(pet, stage, requireNotNull(actor.pauseRoutine?.gesture), moment)?.let { cell ->
                    sequence?.drawBitmap(tile, null, cell, paint)
                    moment++
                }
                if (capture) board?.drawBitmap(tile, null, RectF(0f, 0f, 248f, 248f), paint)
            }
            if (!interrupt && (chapter == null || board != null && chapter == CONFIDENCE)) assertEquals(moments.size, moment)
            assertNull(story.chapter)
            assertEquals(status, view.petStatus)
        } finally {
            view.releaseReplay()
            tile.recycle()
        }
    }
}
