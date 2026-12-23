package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.WindowManager
import android.widget.Button
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.PetView
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.database.CompanionHomeEntity
import com.pixelpals.app.feature.care.CorgiCareCloudView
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
class CompanionInitiativeRenderingTest {
    private val context = IsolatedHomeContext(InstrumentationRegistry.getInstrumentation().targetContext)
    private val pets = listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI)
    private val prefs = CompanionPreferences(context).apply {
        reducedMotion = false
        restSchedule = restSchedule.copy(enabled = false, followDoNotDisturb = false)
    }

    @After fun cleanup() = context.clearPreferences()

    private fun status(pet: PetType) = PetStatusSnapshot(pet.name.lowercase(), 91, 75, 74, 80, 35,
        PetMood.HAPPY, 1, 10, CareAction.PLAY, 1)

    private fun View.sizeForTest(w: Int, h: Int) {
        measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        layout(0, 0, w, h)
    }

    private fun Bitmap.save(name: String) {
        File(context.cacheDir, name).outputStream().use { check(compress(Bitmap.CompressFormat.PNG, 100, it)) }
    }

    @Test fun roomInvitesOnceWithoutGrantingCareAndDropsStaleButtons(): Unit = runBlocking {
        val sheet = Bitmap.createBitmap(1000, 1140, Bitmap.Config.ARGB_8888)
        try {
            withContext(Dispatchers.Main) {
                val canvas = Canvas(sheet)
                for ((i, pet) in pets.withIndex()) for ((j, stage) in PetStage.entries.withIndex()) {
                    val actions = mutableListOf<CareSceneAction>()
                    val scene = HomeSceneView(context).apply { reviewSeed = 42; reviewHour = 14 }
                    val room = InvitationRoom(scene, actions::add)
                    val prompt = room.getChildAt(1) as Button
                    val snapshot = status(pet)
                    val home = CompanionHomeEntity(snapshot.petId, playCount = if (j == 0) 4 else 0,
                        touchCount = if (j == 0) 0 else 4)
                    try {
                        scene.loadPet(pet, stage)
                        scene.home = home
                        scene.invitationStatus = snapshot
                        scene.bond = snapshot.bond
                        scene.initiative = CompanionInitiative(pet, InvitationMemory(), { 0L }, { 14 })
                        room.sizeForTest(1000, 760)
                        repeat(180) { scene.advanceScene(100) }
                        assertEquals(View.GONE, prompt.visibility)
                        for (frame in 0..1200) {
                            scene.advanceScene(100)
                            if (prompt.visibility == View.VISIBLE) break
                        }
                        assertEquals("$pet $stage", View.VISIBLE, prompt.visibility)
                        val expected = if (j == 0) Invitation.GAME else Invitation.CUDDLE
                        assertEquals(expected, scene.pendingInvitation())
                        assertEquals(expected.action, scene.signals?.action)
                        assertTrue(prompt.text.contains(context.getString(expected.label(pet))))
                        assertTrue(actions.isEmpty())
                        assertSame(home, scene.home)
                        repeat(6) { scene.advanceScene(50) }
                        room.sizeForTest(1000, 760)
                        canvas.save()
                        canvas.translate(500f * j, 380f * i)
                        canvas.scale(.5f, .5f)
                        room.draw(canvas)
                        canvas.restore()
                        if (j == 0) {
                            prompt.performClick()
                            prompt.performClick()
                            assertEquals(listOf(expected.action), actions)
                        } else {
                            scene.isEditing = true
                            prompt.performClick()
                            assertTrue(actions.isEmpty())
                        }
                        assertEquals(View.GONE, prompt.visibility)
                    } finally { scene.releasePet() }
                }
            }
            sheet.save("initiative-home.png")
        } finally { sheet.recycle() }
    }

    @Test fun desktopWaitsForTapAndOnlyHighlightsTheRequestedAction(): Unit = runBlocking {
        val sheet = Bitmap.createBitmap(840, 1080, Bitmap.Config.ARGB_8888)
        sheet.eraseColor(0xff28253b.toInt())
        val canvas = Canvas(sheet)
        // Lumi places the playable star relative to the actual overlay canvas.
        val window = Bitmap.createBitmap(360, 360, Bitmap.Config.ARGB_8888)
        val update = PetView::class.java.getDeclaredMethod("update", Float::class.javaPrimitiveType).apply { isAccessible = true }
        val behaviorField = PetView::class.java.getDeclaredField("behaviorLazy").apply { isAccessible = true }
        val loading = BaseBehavior::class.java.getDeclaredField("isLoading").apply { isAccessible = true }
        try {
            withContext(Dispatchers.Main) {
                for ((index, pet) in pets.withIndex()) {
                    val view = PetView(context, 1080, 2400, 288, pet)
                    view.layoutParams = WindowManager.LayoutParams().apply { width = 360; height = 360; y = view.bounds.floor }
                    view.sizeForTest(360, 360)
                    view.draw(Canvas(window))
                    val behavior = behaviorField.get(view) as BaseBehavior
                    try {
                        withTimeout(10_000) {
                            while (loading.getBoolean(behavior) || view.routineToy?.loaded == false ||
                                (behavior is GingerBehavior && !behavior.hasBondArtwork)) delay(25)
                        }
                        val snapshot = status(pet)
                        val history = InvitationMemory()
                        val offers = mutableListOf<CareSceneAction?>()
                        val home = CompanionHomeEntity(snapshot.petId, playCount = 5)
                        view.petStatus = snapshot
                        view.setCompanionHome(home)
                        view.onCareAffordance = { offers.add(it) }
                        view.initiative = CompanionInitiative(pet, history, { 0L }, { 12 })
                        view.resumeAnimation()
                        view.hideBubble()
                        view.isCareCloudOpen = { true }
                        repeat(210) { update.invoke(view, .1f) }
                        assertNull(view.initiative?.active)
                        view.isCareCloudOpen = { false }
                        view.hideBubble()
                        // Keep the final half-second and the entire offer in PetView. Random naps
                        // during a minute of simulated roaming can legitimately restart warmup.
                        repeat(195) { view.initiative!!.advance(.1f, snapshot, home, false) }
                        assertNull(view.initiative?.active)
                        (view.layoutParams as WindowManager.LayoutParams).y = view.bounds.floor
                        if (behavior is CorgiBehavior) behavior.resumeAfterCare(false, false, true)
                        else behavior.reset()
                        for (frame in 0..100) {
                            update.invoke(view, .05f)
                            if (view.initiative?.active != null) break
                        }
                        assertEquals("$pet", Invitation.GAME, view.initiative?.active)
                        assertNotNull("$pet story", view.initiative?.story)
                        assertTrue(offers.isEmpty())
                        assertSame(snapshot, view.petStatus)
                        repeat(10) { update.invoke(view, .05f) }
                        canvas.save()
                        canvas.translate(0f, index * 360f)
                        window.eraseColor(android.graphics.Color.TRANSPARENT)
                        view.draw(Canvas(window))
                        canvas.drawBitmap(window, 0f, 0f, null)
                        if (pet == PetType.LUMI) repeat(58) { update.invoke(view, .05f) }
                        view.performClick()
                        assertEquals("$pet selection", listOf(CareSceneAction.PLAY), offers)
                        assertNull(view.initiative?.active)
                        val cloud = CorgiCareCloudView(context, pet, CareSceneAction.entries, onAction = {}, onDismiss = {})
                        cloud.suggest(offers.single())
                        val density = context.resources.displayMetrics.density
                        cloud.sizeForTest((152 * density).toInt(), (136 * density).toInt())
                        cloud.updateActions(CareSceneAction.entries, setOf(CareSceneAction.MEDICINE))
                        repeat(6) { assertEquals(it == CareSceneAction.PLAY.ordinal, cloud.getChildAt(it).isActivated) }
                        canvas.translate(392f, 0f)
                        canvas.scale(2.6f / density, 2.6f / density)
                        cloud.draw(canvas)
                        canvas.restore()
                    } finally {
                        view.pauseAnimation()
                        behavior.destroy()
                    }
                }
            }
            sheet.save("initiative-desktop.png")
        } finally { window.recycle(); sheet.recycle() }
    }
}
