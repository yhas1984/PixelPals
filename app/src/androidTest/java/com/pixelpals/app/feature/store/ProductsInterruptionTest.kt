package com.pixelpals.app.feature.store

import android.graphics.Canvas
import android.os.SystemClock
import android.view.View
import android.view.WindowManager
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.BuildConfig
import com.pixelpals.app.PetView
import com.pixelpals.app.core.care.scene.CareSceneOrigin
import com.pixelpals.app.core.domain.PetState
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.data.catalog.CosmeticCatalog
import com.pixelpals.app.data.catalog.CosmeticEffect
import com.pixelpals.app.data.catalog.CosmeticEquipment
import com.pixelpals.app.data.prefs.PetGrowthStore
import com.pixelpals.app.data.prefs.SelectedPetStore
import com.pixelpals.app.feature.home.CompanionBond
import com.pixelpals.app.feature.home.CompanionInitiative
import com.pixelpals.app.feature.home.CompanionMotion
import com.pixelpals.app.feature.home.CompanionPreferences
import com.pixelpals.app.feature.home.ExtraMotionPainter
import com.pixelpals.app.feature.home.HomeSceneView
import com.pixelpals.app.feature.home.InstinctStory
import com.pixelpals.app.feature.home.InvitationMemory
import com.pixelpals.app.feature.home.awaitInstinctActor
import com.pixelpals.app.feature.home.releaseReplay
import com.pixelpals.app.status.CareAction
import com.pixelpals.app.status.PetMood
import com.pixelpals.app.status.PetStatusSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Seed a visible tap and trail at the same instant, then interrupt before either can time out. */
class ProductsInterruptionTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val equipment by lazy {
        fun piece(id: String) = requireNotNull(CosmeticCatalog.findById(context, id))
        CosmeticEquipment(animated = piece("aura_prism"), touch = piece("touch_ripple"), trail = piece("trail_comet"))
    }

    private fun field(owner: Any, name: String) = owner.javaClass.getDeclaredField(name).apply { isAccessible = true }
    private val issues = mutableListOf<String>()

    private fun interrupt(view: View, key: String, action: () -> Unit) {
        val painter = field(view, "accents").get(view) as ExtraMotionPainter
        val now = if (view is PetView) SystemClock.uptimeMillis() else field(view, "activeTime").getLong(view)
        painter.configure(equipment)
        val state = painter.motion
        state.sample(100f, 100f, 200f, now - 20)
        state.sample(140f, 100f, 200f, now)
        check(state.trigger(CosmeticEffect.Trigger.TAP, false, now) && state.count == 1)
        action()
        // Check the seed time. A slow test cannot pass just because the animation has expired.
        if (state.count != 0 || state.progress(now) < 1f) issues.add(key)
        check(state.touch == CosmeticEffect.Touch.RIPPLE && state.trail == CosmeticEffect.Trail.COMET)
    }

    private fun story(view: View, pet: PetType, key: String) {
        if (CompanionBond.supports(pet)) {
            val memory = InvitationMemory()
            val old = if (view is PetView) CareSceneOrigin.ROOM else CareSceneOrigin.OVERLAY
            val new = if (view is PetView) CareSceneOrigin.OVERLAY else CareSceneOrigin.ROOM
            val session = requireNotNull(memory.stories.begin(pet, old, 1000L, true))
            memory.stories.release(session, 1001L)
            val controller = CompanionInitiative(pet, memory, clock = { 1010L })
            val status = PetStatusSnapshot(pet.name.lowercase(), 99, 95, 95, 95, 80, PetMood.HAPPY,
                1, 0, CareAction.PLAY, 0)
            if (view is PetView) view.initiative = controller else (view as HomeSceneView).initiative = controller
            interrupt(view, "$key story") {
                controller.advance(.05f, status, null, true, surface = new, storyAvailable = true)
                check(controller.story?.ticket?.id == session.id)
                view.draw(Canvas())
                check(controller.story?.ticket?.id == session.id)
            }
            controller.acknowledge()
        } else {
            val story = if (view is PetView) requireNotNull(view.instinctStory)
            else requireNotNull((view as HomeSceneView).instinct).let { field(it, "story").get(it) as InstinctStory }
            interrupt(view, "$key chapter") {
                val chapter = requireNotNull(story.begin(false, 95))
                view.draw(Canvas())
                check(story.chapter == chapter)
            }
            story.cancel()
        }
    }

    @Test fun noDecorativeReplayAfterPriorityActions(): Unit = runBlocking {
        assumeTrue(BuildConfig.DEBUG && context.packageName == "com.pixelpals.app.backupqaproducts" &&
            InstrumentationRegistry.getArguments().getString("disposablePackage") == context.packageName)
        CompanionPreferences(context).apply {
            reducedMotion = false
            restSchedule = restSchedule.copy(enabled = false, followDoNotDisturb = false)
        }
        withContext(Dispatchers.Main) {
            for (pet in PetType.entries) {
                SelectedPetStore(context).save(pet)
                val room = HomeSceneView(context).apply {
                    reviewSeed = 42
                    layout(0, 0, 1000, 760)
                    equipment = this@ProductsInterruptionTest.equipment
                }
                try {
                    for (age in listOf(PetStage.BABY, PetStage.ADULT)) {
                        val key = "$pet/$age"
                        check(PetGrowthStore(context).debugSetStage(pet, age))
                        if (age == PetStage.ADULT) interrupt(room, "$key beginLoad") { room.beginLoad() }
                        room.loadPet(pet, age)
                        repeat(12) { room.advanceScene(40) }
                        room.draw(Canvas())
                        interrupt(room, "$key hide") { room.showPet = false }
                        room.showPet = true
                        interrupt(room, "$key travel") { room.isTravelling = true }
                        room.isTravelling = false
                        interrupt(room, "$key edit") { room.isEditing = true }
                        room.isEditing = false
                        interrupt(room, "$key focus") { room.onWindowFocusChanged(false) }
                        room.onWindowFocusChanged(true)
                        val motion = field(room, "motion").get(room) as CompanionMotion
                        interrupt(room, "$key rest") { motion.settleWithoutMovement(true); room.draw(Canvas()) }
                        motion.settleWithoutMovement(false)
                        story(room, pet, "$key home")

                        val side = PetArtworkScale.overlayWindowSize(pet, 288, age)
                        val desktop = PetView(context, 1080, 2412, 288, pet, age).apply {
                            layoutParams = WindowManager.LayoutParams().apply { width = side; height = side }
                            layout(0, 0, side, side)
                        }
                        try {
                            desktop.draw(Canvas())
                            desktop.awaitInstinctActor()
                            field(desktop, "equippedCosmetic").set(desktop, equipment.animated)
                            for (state in listOf(PetState.DRAGGING, PetState.FALLING)) {
                                interrupt(desktop, "$key $state") { desktop.state = state; desktop.draw(Canvas()) }
                            }
                            desktop.state = PetState.IDLE
                            val sleep = (field(desktop, "scheduledSleepDelegate").get(desktop) as Lazy<*>).value!!
                            interrupt(desktop, "$key scheduled") {
                                field(sleep, "active").setBoolean(sleep, true)
                                desktop.draw(Canvas())
                            }
                            field(sleep, "active").setBoolean(sleep, false)
                            interrupt(desktop, "$key care") {
                                field(desktop, "fallbackCareActive").setBoolean(desktop, true)
                                desktop.draw(Canvas())
                            }
                            field(desktop, "fallbackCareActive").setBoolean(desktop, false)
                            story(desktop, pet, "$key desktop")
                            interrupt(desktop, "$key pause") { desktop.pauseAnimation() }
                        } finally { desktop.releaseReplay() }
                    }
                } finally { room.releasePet() }
            }
        }
        check(issues.isEmpty()) { "Stale effects: " + issues.groupingBy { it.substringAfter(' ') }.eachCount() }
    }
}
