package com.pixelpals.app.feature.home

import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Button
import android.widget.TextView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.PetView
import com.pixelpals.app.core.domain.PetState
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.stage.ChildhoodActivity
import com.pixelpals.app.data.prefs.PetGrowthStore
import com.pixelpals.app.database.CompanionHomeEntity
import com.pixelpals.app.database.CompanionJournalEntity
import com.pixelpals.app.feature.overlay.behavior.BaseBehavior
import com.pixelpals.app.feature.overlay.behavior.CorgiBehavior
import com.pixelpals.app.feature.overlay.behavior.GingerBehavior
import com.pixelpals.app.status.CareAction
import com.pixelpals.app.status.PetMood
import com.pixelpals.app.status.PetStatusSnapshot
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import kotlinx.coroutines.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PersonalityRenderingTest {
    private val context = IsolatedHomeContext(InstrumentationRegistry.getInstrumentation().targetContext)
    private val pets = listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI)
    private val actions = listOf("PLAY", "PET", "FEED")
    private val types = listOf(Temperament.PLAYFUL, Temperament.AFFECTIONATE, Temperament.CALM)
    private val clips = listOf(listOf("INVITE","LOOK","SNIFF"), listOf("tail","blink","groom"),
        listOf("magic","front_social","meal_glow"))
    private val prefs = CompanionPreferences(context).apply {
        reducedMotion = false
        restSchedule = restSchedule.copy(enabled = false, followDoNotDisturb = false)
    }

    @After fun cleanup() = context.clearPreferences()

    private fun history(pet: PetType, action: String) = (1L..8L).map { day ->
        val time = LocalDate.now().minusDays(day).atTime(12, 0).atZone(ZoneId.systemDefault())
        CompanionJournalEntity("$pet-$action-$day", pet.name.lowercase(), "care", action, time.toInstant().toEpochMilli())
    }

    private fun status(pet: PetType) = PetStatusSnapshot(pet.name.lowercase(), 91, 75, 74, 80, 35,
        PetMood.HAPPY, 1, 10, CareAction.PLAY, 1)

    private fun View.position(w: Int, h: Int = 0) {
        measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, if (h == 0) View.MeasureSpec.UNSPECIFIED else View.MeasureSpec.EXACTLY))
        layout(0, 0, w, measuredHeight)
    }

    private fun Bitmap.save(name: String) {
        File(context.cacheDir, name).outputStream().use { check(compress(Bitmap.CompressFormat.PNG, 100, it)) }
    }

    private fun PersonalityView.toggle(): Button = (getChildAt(0) as ViewGroup).getChildAt(0) as Button

    @Test fun childhoodPanelRemainsReadableAcrossRecreationAndHidesForLegacyAdults() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val store = PetGrowthStore(context)
            val now = System.currentTimeMillis()
            val profile = LearnedPersonality(Temperament.AFFECTIONATE, 6, 0f, 1f, 0f)
            val panel = PersonalityView(context)
            val memory = panel.getChildAt(4) as TextView
            panel.render(PetType.CORGI, profile)
            panel.toggle().performClick()
            assertEquals(View.GONE, memory.visibility)
            for (pet in pets) {
                store.beginBaby(pet, now - 9 * 86_400_000L)
                panel.render(pet, profile)
                if (memory.visibility != View.VISIBLE) panel.toggle().performClick()
                assertTrue(memory.text.contains(context.getString(com.pixelpals.app.R.string.childhood_learning)))
                store.completeEvolution(pet, now - 86_400_000L, ChildhoodActivity.PLAY)
                panel.render(pet, profile)
                panel.position((context.resources.displayMetrics.density * 328).toInt())
                assertTrue(memory.text.contains(context.getString(com.pixelpals.app.R.string.childhood_title)))
                assertEquals(View.VISIBLE, memory.visibility)
                assertEquals(memory.text.length, memory.layout.getLineEnd(memory.lineCount - 1))
                assertNotNull(memory.compoundDrawables[0])
                if (pet == PetType.GINGER) {
                    val sheet = Bitmap.createBitmap(panel.width, panel.height, Bitmap.Config.ARGB_8888)
                    try {
                        panel.draw(Canvas(sheet))
                        sheet.save("childhood-panel.png")
                    } finally { sheet.recycle() }
                }
            }
        }
    }

    @Test fun timeSpecificRitualWinsThenTheCurrentPersonalityOverridesOldTotals() {
        val local = LocalDate.now()
        val zone = ZoneId.systemDefault()
        fun at(day: Long, hour: Int) = local.minusDays(day).atTime(hour, 30).atZone(zone).toInstant().toEpochMilli()
        for (pet in pets) {
            val id = pet.name.lowercase()
            val snapshot = status(pet)
            val old = CompanionHomeEntity(id, playCount = 100)
            val rows = (1L..8L).map { CompanionJournalEntity("touch$it", id, "care", "PET", at(it, 9)) } +
                (1L..3L).map { CompanionJournalEntity("game$it", id, "care", "PLAY", at(it, 18)) }
            fun offer(hour: Int, energy: Int): Invitation? {
                val memory = CompanionMemory(pet, prefs) { at(0, hour) }
                memory.history = rows
                assertEquals(Temperament.AFFECTIONATE, memory.personality.temperament)
                val controller = CompanionInitiative(pet, InvitationMemory(), { 0L }, { hour })
                val current = snapshot.copy(energy = energy)
                repeat(210) { controller.advance(.1f, current, old, true, memory) }
                return controller.active
            }
            assertEquals(Invitation.CUDDLE, offer(13, 75))
            assertEquals(Invitation.GAME, offer(18, 75))
            assertEquals(Invitation.CUDDLE, offer(18, 44))
            assertNull(offer(18, 24))
        }
    }

    @Test fun panelExplainsProgressAndResetsBetweenPetsInBothLanguages() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            for (locale in listOf("es","en")) {
                val local = context.createConfigurationContext(Configuration(context.resources.configuration).apply {
                    setLocale(Locale.forLanguageTag(locale))
                    fontScale = 1.5f
                })
                val panel = PersonalityView(local)
                val details = panel.getChildAt(1) as TextView
                panel.render(PetType.CORGI, LearnedPersonality.initial)
                assertEquals(View.GONE, details.visibility)
                panel.toggle().performClick()
                assertTrue(details.text.contains("0") && details.text.contains("3"))
                val profile = LearnedPersonality.derive(PetType.CORGI, history(PetType.CORGI, "PET"), System.currentTimeMillis())
                panel.render(PetType.CORGI, profile)
                panel.position((local.resources.displayMetrics.density * 280).toInt())
                assertEquals(View.VISIBLE, details.visibility)
                assertTrue(details.text.contains("8"))
                assertFalse(details.text.contains("%"))
                assertTrue(details.layout.getLineEnd(details.lineCount - 1) == details.text.length)
                panel.render(PetType.GINGER, LearnedPersonality.initial)
                assertEquals(View.GONE, details.visibility)
                panel.render(PetType.TARO, LearnedPersonality.initial)
                assertEquals(View.VISIBLE, panel.visibility)
                assertEquals(View.GONE, details.visibility)
                val taro = LearnedPersonality.derive(PetType.TARO, history(PetType.TARO, "PLAY"), System.currentTimeMillis())
                panel.render(PetType.TARO, taro)
                panel.toggle().performClick()
                assertEquals(View.VISIBLE, details.visibility)
                assertTrue(details.text.contains(local.getString(com.pixelpals.app.R.string.nature_other_play)))
            }
        }
    }

    @Test fun diaryAndChildhoodRemainDistinctInBothLanguages() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            for (language in listOf("es", "en")) {
                val local = IsolatedHomeContext(context.createConfigurationContext(Configuration(context.resources.configuration).apply {
                    setLocale(Locale.forLanguageTag(language))
                }))
                val width = HomeUi.dp(local, 324)
                val space = HomeUi.dp(local, 8)
                val panels = mutableListOf<PersonalityView>()
                val store = PetGrowthStore(local)
                val now = System.currentTimeMillis()
                try {
                    for ((index, pet) in PetType.entries.withIndex()) {
                        val childhood = ChildhoodActivity.entries[index % 3]
                        val recent = ChildhoodActivity.entries[(index + 1) % 3]
                        check(store.beginBaby(pet, now - 30 * 86_400_000L))
                        check(store.completeEvolution(pet, now - 12 * 86_400_000L, childhood))
                        val profile = LearnedPersonality.derive(pet, history(pet, recent.name), now)
                        val panel = PersonalityView(local)
                        panel.render(pet, profile)
                        panel.toggle().performClick()
                        panel.position(width)
                        val memory = panel.getChildAt(4) as TextView
                        assertEquals(View.VISIBLE, memory.visibility)
                        assertTrue(memory.text.contains(local.getString(com.pixelpals.app.R.string.childhood_title)))
                        assertEquals(recent.name, profile.temperament.gesture?.name)
                        assertEquals(childhood, store.childhood(pet))
                        for (child in listOf(1, 3, 4)) {
                            val text = panel.getChildAt(child) as TextView
                            assertTrue(text.visibility == View.VISIBLE && text.text.isNotBlank())
                            assertEquals(text.text.length, text.layout.getLineEnd(text.lineCount - 1))
                            assertEquals(0, text.layout.getEllipsisCount(text.lineCount - 1))
                        }
                        if (pet !in pets && panels.size < 3) panels.add(panel)
                    }
                    val bitmap = Bitmap.createBitmap((width + space) * 3 + space,
                        panels.maxOf { it.height } + space * 2, Bitmap.Config.ARGB_8888)
                    try {
                        bitmap.eraseColor(Color.rgb(31, 35, 54))
                        val canvas = Canvas(bitmap)
                        canvas.translate(space.toFloat(), space.toFloat())
                        for (panel in panels) {
                            panel.draw(canvas)
                            canvas.translate((width + space).toFloat(), 0f)
                        }
                        bitmap.save("panels-$language.png")
                    } finally { bitmap.recycle() }
                } finally { local.clearPreferences() }
            }
        }
    }

    @Test fun roomReflectsDifferentHistoriesWithoutChangingStageOrStatus(): Unit = runBlocking {
        val sheet = Bitmap.createBitmap(1320, 1770, Bitmap.Config.ARGB_8888)
        sheet.eraseColor(Color.WHITE)
        val canvas = Canvas(sheet)
        val tile = Bitmap.createBitmap(1000, 760, Bitmap.Config.ARGB_8888)
        try {
            withContext(Dispatchers.Main) {
                for ((i, pet) in pets.withIndex()) for (stage in PetStage.entries) {
                    val scene = HomeSceneView(context).apply { reviewSeed = 42; reviewHour = 14 }
                    val snapshot = status(pet)
                    val home = CompanionHomeEntity(snapshot.petId, playCount = 100, touchCount = 100, feedCount = 100)
                    try {
                        for ((j, action) in actions.withIndex()) {
                            scene.loadPet(pet, stage)
                            scene.home = home
                            scene.bond = 35
                            scene.invitationStatus = snapshot
                            scene.setMemoryHistory(pet, history(pet, action))
                            scene.position(1000, 760)
                            assertEquals(types[j], scene.personality.temperament)
                            for (frame in 0..800) {
                                scene.advanceScene(50)
                                if (scene.expressionClip != null) break
                            }
                            assertEquals("$pet $stage $action", clips[i][j], scene.expressionClip)
                            assertSame(snapshot, scene.invitationStatus)
                            assertSame(home, scene.home)
                            if (stage == PetStage.BABY) continue
                            repeat(if (pet == PetType.LUMI) 28 else 8) { scene.advanceScene(50) }
                            scene.draw(Canvas(tile))
                            val panel = PersonalityView(context)
                            panel.render(pet, scene.personality)
                            panel.toggle().performClick()
                            panel.position(1000)
                            canvas.save()
                            canvas.translate(j * 440f + 5, i * 590f + 5)
                            canvas.scale(.43f, .43f)
                            canvas.drawBitmap(tile, 0f, 0f, null)
                            canvas.translate(0f, 768f)
                            panel.draw(canvas)
                            canvas.restore()
                        }
                    } finally { scene.releasePet() }
                }
            }
            sheet.save("personality-home.png")
        } finally { tile.recycle(); sheet.recycle() }
    }

    @Test fun desktopAdaptsToTheSameHistoryWithoutOpeningTheCloud(): Unit = runBlocking {
        val sheet = Bitmap.createBitmap(1080, 1080, Bitmap.Config.ARGB_8888)
        sheet.eraseColor(0xff28253b.toInt())
        val canvas = Canvas(sheet)
        val window = Bitmap.createBitmap(360, 360, Bitmap.Config.ARGB_8888)
        val update = PetView::class.java.getDeclaredMethod("update", Float::class.javaPrimitiveType).apply { isAccessible = true }
        fun field(name: String) = PetView::class.java.getDeclaredField(name).apply { isAccessible = true }
        val loading = BaseBehavior::class.java.getDeclaredField("isLoading").apply { isAccessible = true }
        try {
            withContext(Dispatchers.Main) {
                for ((i, pet) in pets.withIndex()) {
                    val view = PetView(context, 1080, 2400, 288, pet)
                    view.layoutParams = WindowManager.LayoutParams().apply { width = 360; height = 360; y = view.bounds.floor }
                    view.position(360, 360)
                    view.draw(Canvas(window))
                    val behavior = field("behaviorLazy").get(view) as BaseBehavior
                    try {
                        withTimeout(10_000) {
                            while (loading.getBoolean(behavior) || !field("statusLoaded").getBoolean(view) ||
                                (behavior is GingerBehavior && !behavior.hasBondArtwork)) delay(25)
                        }
                        val snapshot = status(pet)
                        val home = CompanionHomeEntity(snapshot.petId, playCount = 100, touchCount = 100, feedCount = 100)
                        view.petStatus = snapshot
                        view.onCareAffordance = { fail("Unexpected cloud") }
                        prefs.markSeen(pet, System.currentTimeMillis())
                        view.resumeAnimation()
                        for ((j, action) in actions.withIndex()) {
                            view.setCompanionHome(home, history(pet, action))
                            assertEquals(types[j], view.personality.temperament)
                            view.state = PetState.IDLE
                            if (behavior is CorgiBehavior) behavior.resumeAfterCare(false, false, true)
                            else behavior.reset()
                            view.hideBubble()
                            field("ambientBubbleCooldown").setFloat(view, 0f)
                            field("lastTimeGreetingCheckAt").setLong(view, System.currentTimeMillis())
                            val frames = mutableSetOf<Int>()
                            repeat(if (pet == PetType.LUMI) 85 else 32) {
                                update.invoke(view, 1f / 60f)
                                frames += view.currentFrame
                            }
                            when (pet) {
                                PetType.CORGI -> if (action == "PLAY") {
                                    assertTrue((behavior as CorgiBehavior).isBowing)
                                    assertEquals(if (view.petStage == PetStage.BABY) 2 else 0, view.currentFrame)
                                } else assertTrue("$action $frames", (if (action == "PET") 22 else 3) in frames)
                                PetType.GINGER -> if (action == "FEED") assertTrue(1 in frames)
                                    else assertEquals(clips[i][j], GingerBehavior::class.java.getDeclaredField("gesture")
                                        .apply { isAccessible = true }.get(behavior))
                                PetType.LUMI -> assertTrue("$action $frames", listOf(36, 24, 24)[j] in frames)
                                else -> error("Unsupported test pet")
                            }
                            assertNull(view.initiative?.active)
                            assertSame(snapshot, view.petStatus)
                            window.eraseColor(Color.TRANSPARENT)
                            view.draw(Canvas(window))
                            canvas.drawBitmap(window, j * 360f, i * 360f, null)
                        }
                    } finally { view.pauseAnimation(); behavior.destroy() }
                }
            }
            sheet.save("personality-desktop.png")
        } finally { window.recycle(); sheet.recycle() }
    }
}
