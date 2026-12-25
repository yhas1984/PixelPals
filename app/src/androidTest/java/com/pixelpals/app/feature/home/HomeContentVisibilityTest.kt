package com.pixelpals.app.feature.home

import android.graphics.Rect
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ScrollView
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import android.view.KeyEvent
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import com.pixelpals.app.CompanionSettingsActivity
import com.pixelpals.app.R
import com.pixelpals.app.feature.care.CareScenePanel
import com.pixelpals.app.feature.growth.GrowthCardView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Real home controls must reveal the scene they open from below the fold. */
class HomeContentVisibilityTest {
    @Test fun decoratingFromBelowTheRoomRevealsThePlacementScene(): Unit = withHome { scenario, fragment ->
        scrollToBottom(scenario, fragment)
        scenario.onActivity {
            val scene: View = fragment.requireView().findViewById(R.id.companionScene)
            assertFalse("Fixture starts with the room outside the viewport", scene.getGlobalVisibleRect(Rect()))
            descendants(fragment.requireView()).filterIsInstance<Button>()
                .single { it.text == it.context.getString(R.string.home_decorate) }.performClick()
        }
        // Opening the editor already reveals the room. Wait for Back itself before
        // checking the scroll position, including on devices with predictive Back.
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        val deadline = SystemClock.elapsedRealtime() + 3000L
        var editing = true
        while (editing && SystemClock.elapsedRealtime() < deadline) {
            scenario.onActivity {
                editing = fragment.requireView().findViewById<HomeSceneView>(R.id.companionScene).isEditing
            }
            if (editing) SystemClock.sleep(30)
        }
        assertRevealed(scenario, fragment) { it.findViewById(R.id.companionScene) }
        scenario.onActivity {
            assertFalse(fragment.requireView().findViewById<HomeSceneView>(R.id.companionScene).isEditing)
        }
    }

    @Test fun onlyTheVisibleEditorHandlesBack(): Unit = withHome { scenario, fragment ->
        scenario.onActivity { activity ->
            val room = fragment.requireView().findViewById<HomeSceneView>(R.id.companionScene)
            val manager = activity.supportFragmentManager
            val dispatcher = activity.onBackPressedDispatcher
            room.isEditing = true
            assertTrue(dispatcher.hasEnabledCallbacks())
            manager.beginTransaction().hide(fragment)
                .setMaxLifecycle(fragment, Lifecycle.State.STARTED).commitNow()
            assertFalse(dispatcher.hasEnabledCallbacks())
            manager.beginTransaction().show(fragment)
                .setMaxLifecycle(fragment, Lifecycle.State.RESUMED).commitNow()
            assertTrue(dispatcher.hasEnabledCallbacks())
            dispatcher.onBackPressed()
            assertFalse(room.isEditing)
            assertFalse(dispatcher.hasEnabledCallbacks())
        }
    }

    @Test fun careFromBelowTheRoomRevealsItsPanel(): Unit = withHome { scenario, fragment ->
        scrollToBottom(scenario, fragment)
        scenario.onActivity { fragment.requireView().findViewById<Button>(R.id.companionCare).performClick() }
        assertRevealed(scenario, fragment) { root -> descendants(root).filterIsInstance<CareScenePanel>().single() }
    }

    @Test fun exclusiveActionRevealsAndStartsTheCurrentPetsVisit(): Unit = withHome(reduceMotion = false) { scenario, fragment ->
        scrollToBottom(scenario, fragment)
        scenario.onActivity {
            val root = fragment.requireView()
            val room = root.findViewById<HomeSceneView>(R.id.companionScene)
            val button = descendants(root).filterIsInstance<Button>().single {
                it.text == root.context.getString(SignatureSpot.action(room.pet))
            }
            assertTrue(button.isShown && button.isEnabled)
            room.reviewSeed = 17
            room.energy = 80
            room.isUnwell = false
            button.performClick()
            assertTrue(room.signatureVisit != null || room.treeVisit != null)
        }
        assertRevealed(scenario, fragment) { it.findViewById(R.id.companionScene) }
    }

    @Test fun homeActionsShareOnePanelAboveInformation(): Unit = withHome { scenario, fragment ->
        scenario.onActivity {
            val root = fragment.requireView()
            val actions = root.findViewById<ViewGroup>(R.id.homeActionsPanel)
            val buttons = descendants(root).filterIsInstance<Button>().toList()
            for (label in listOf(
                R.string.home_care, SignatureSpot.action(root.findViewById<HomeSceneView>(R.id.companionScene).pet), R.string.home_decorate,
                R.string.home_share, R.string.home_desktop, R.string.home_rename,
            )) {
                val button = buttons.single { it.id != R.id.firstHomeDesktop && it.text == root.context.getString(label) }
                var ancestor = button.parent
                while (ancestor is ViewGroup && ancestor !== actions) ancestor = ancestor.parent
                assertEquals("${root.context.getString(label)} belongs to the actions panel", actions, ancestor)
            }
            val column = actions.parent as ViewGroup
            val growth = descendants(root).filterIsInstance<GrowthCardView>().single()
            assertTrue(
                "all actions sit above the growth information",
                column.indexOfChild(actions) in 0 until column.indexOfChild(growth),
            )
        }
    }

    private fun withHome(reduceMotion: Boolean = true, block: (ActivityScenario<CompanionSettingsActivity>, LivingHomeFragment) -> Unit): Unit {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val preferences = CompanionPreferences(instrumentation.targetContext)
        val reduced: Boolean = preferences.reducedMotion
        val introduced: Boolean = preferences.hasSeenIntroduction
        preferences.reducedMotion = reduceMotion
        preferences.hasSeenIntroduction = true
        try {
            ActivityScenario.launch(CompanionSettingsActivity::class.java).use { scenario ->
                val fragment = LivingHomeFragment()
                scenario.onActivity { activity ->
                    activity.supportFragmentManager.beginTransaction()
                        .replace(R.id.companionSettings, fragment).commitNow()
                }
                var ready: Boolean = false
                val deadline: Long = SystemClock.elapsedRealtime() + 5_000L
                while (!ready && SystemClock.elapsedRealtime() < deadline) {
                    scenario.onActivity {
                        val model = ViewModelProvider(fragment)[CompanionViewModel::class.java]
                        val scroll = fragment.requireView() as ScrollView
                        ready = model.world.value.home != null && model.status.value != null &&
                            scroll.findViewById<HomeSceneView>(R.id.companionScene).isPetLoaded &&
                            scroll.getChildAt(0).height > scroll.height
                    }
                    if (!ready) SystemClock.sleep(40)
                }
                assertTrue("Home data and layout must be ready before the interaction", ready)
                // Keep the room genuinely below the fold on tall API 35
                // displays. Without this tail, scrolling to the measured
                // child height can clamp while the scene is still visible.
                scenario.onActivity { activity ->
                    val scroll = fragment.requireView() as ScrollView
                    val content = scroll.getChildAt(0) as ViewGroup
                    content.addView(View(activity), ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        (scroll.height * 2).coerceAtLeast(1_200),
                    ))
                }
                instrumentation.waitForIdleSync()
                block(scenario, fragment)
            }
        } finally {
            preferences.reducedMotion = reduced
            preferences.hasSeenIntroduction = introduced
        }
    }

    private fun scrollToBottom(scenario: ActivityScenario<CompanionSettingsActivity>, fragment: LivingHomeFragment): Unit {
        scenario.onActivity {
            val scroll = fragment.requireView() as ScrollView
            scroll.scrollTo(0, scroll.getChildAt(0).height)
        }
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
    }

    private fun assertRevealed(scenario: ActivityScenario<CompanionSettingsActivity>, fragment: LivingHomeFragment,
                               target: (View) -> View): Unit {
        var revealed: Boolean = false
        val deadline: Long = SystemClock.elapsedRealtime() + 5_000L
        while (!revealed && SystemClock.elapsedRealtime() < deadline) {
            scenario.onActivity {
                val scroll: View = fragment.requireView()
                val child: View = target(scroll)
                val viewport = Rect()
                val visible = Rect()
                val location = IntArray(2)
                child.getLocationOnScreen(location)
                revealed = scroll.getGlobalVisibleRect(viewport) && child.getGlobalVisibleRect(visible) &&
                    location[1] >= viewport.top && location[1] <= viewport.top + 2
            }
            if (!revealed) SystemClock.sleep(40)
        }
        assertTrue("The opened scene starts at the visible top of the home", revealed)
    }

    private fun descendants(view: View): Sequence<View> = sequence {
        yield(view)
        if (view is ViewGroup) for (index: Int in 0 until view.childCount) yieldAll(descendants(view.getChildAt(index)))
    }
}
