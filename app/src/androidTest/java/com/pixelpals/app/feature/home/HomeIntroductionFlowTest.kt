package com.pixelpals.app.feature.home

import android.app.Activity
import android.app.Instrumentation
import android.content.IntentFilter
import android.graphics.Bitmap
import android.view.View
import android.os.Build
import androidx.core.view.drawToBitmap
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.isCompletelyDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import com.pixelpals.app.BuildConfig
import android.os.SystemClock
import android.widget.Button
import android.widget.TextView
import android.widget.EditText
import androidx.appcompat.app.AlertDialog
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import com.pixelpals.app.MainActivity
import com.pixelpals.app.R
import com.pixelpals.app.core.services.AppServices
import com.pixelpals.app.database.CompanionHomeEntity
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.feature.onboarding.CompanionCarouselDialogFragment
import com.pixelpals.app.feature.onboarding.OnboardingPetAnimationView
import com.pixelpals.app.navigation.PixelPalsDestination
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Changes selection/onboarding fixtures: disposable emulator or explicitly isolated QA package only. */
@RunWith(AndroidJUnit4::class)
class HomeIntroductionFlowTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val disposableBuild = BuildConfig.DEBUG && context.packageName == "com.pixelpals.app.backupqafirstdesk"

    @Before fun prepare(): Unit = runBlocking {
        assumeTrue(disposableBuild || Build.FINGERPRINT.contains("generic") || Build.MODEL.contains("Emulator") || Build.HARDWARE == "ranchu")
        context.getSharedPreferences("pixelpals_selection", 0).edit().clear().commit()
        CompanionPreferences(context).hasSeenIntroduction = false
        CompanionPreferences(context).finishFirstHome()
        CompanionPreferences(context).userName = ""
        AppServices.companions(context).dao.saveHome(CompanionHomeEntity("corgi"))
    }

    private fun awaitDialog(scenario: ActivityScenario<MainActivity>): AlertDialog {
        var dialog: AlertDialog? = null
        val deadline = SystemClock.elapsedRealtime() + 5_000L
        while (dialog == null && SystemClock.elapsedRealtime() < deadline) {
            scenario.onActivity { activity ->
                val fragment = activity.supportFragmentManager.findFragmentByTag(PixelPalsDestination.HOME.fragmentTag)
                if (fragment is LivingHomeFragment) dialog = LivingHomeFragment::class.java.getDeclaredField("introductionDialog")
                    .apply { isAccessible = true }.get(fragment) as? AlertDialog
            }
            if (dialog == null) SystemClock.sleep(50)
        }
        return requireNotNull(dialog)
    }

    private fun awaitCarousel(scenario: ActivityScenario<MainActivity>): CompanionCarouselDialogFragment {
        var found: CompanionCarouselDialogFragment? = null
        val deadline = SystemClock.elapsedRealtime() + 10_000L
        while (found == null && SystemClock.elapsedRealtime() < deadline) {
            scenario.onActivity { activity ->
                val home = activity.supportFragmentManager.findFragmentByTag(PixelPalsDestination.HOME.fragmentTag)
                if (home is LivingHomeFragment) {
                    found = home.childFragmentManager.findFragmentByTag(CompanionCarouselDialogFragment.TAG)
                        as? CompanionCarouselDialogFragment
                }
            }
            if (found == null) SystemClock.sleep(50)
        }
        return requireNotNull(found)
    }

    private fun carouselButton(carousel: CompanionCarouselDialogFragment): Button =
        carousel.requireDialog().findViewById(R.id.onboarding_adopt_button)

    private fun carouselList(carousel: CompanionCarouselDialogFragment): RecyclerView =
        carousel.requireDialog().findViewById(R.id.onboarding_carousel)

    private fun awaitNameDialog(scenario: ActivityScenario<MainActivity>): PetNameDialogFragment {
        var found: PetNameDialogFragment? = null
        val deadline = SystemClock.elapsedRealtime() + 5_000L
        while (found == null && SystemClock.elapsedRealtime() < deadline) {
            scenario.onActivity { activity ->
                val home = activity.supportFragmentManager.findFragmentByTag(PixelPalsDestination.HOME.fragmentTag)
                if (home is LivingHomeFragment) {
                    found = home.childFragmentManager.findFragmentByTag(PetNameDialogFragment.TAG) as? PetNameDialogFragment
                }
            }
            if (found == null) SystemClock.sleep(50)
        }
        return requireNotNull(found)
    }

    /** Waits until the settled page actually shows its official rest scene. */
    private fun awaitRestPreviewReady(
        scenario: ActivityScenario<MainActivity>,
        position: Int,
    ): Boolean {
        var ready = false
        val deadline = SystemClock.elapsedRealtime() + 8_000L
        while (!ready && SystemClock.elapsedRealtime() < deadline) {
            scenario.onActivity { activity ->
                val home = activity.supportFragmentManager.findFragmentByTag(PixelPalsDestination.HOME.fragmentTag)
                if (home is LivingHomeFragment) {
                    val carousel = home.childFragmentManager.findFragmentByTag(CompanionCarouselDialogFragment.TAG)
                        as? CompanionCarouselDialogFragment ?: return@onActivity
                    val list = carousel.requireDialog().findViewById<RecyclerView>(R.id.onboarding_carousel)
                    val holder = list.findViewHolderForAdapterPosition(position) ?: return@onActivity
                    val preview = holder.itemView.findViewById<OnboardingPetAnimationView>(
                        R.id.onboarding_pet_animation,
                    )
                    ready = preview.isRestPreviewShown && list.scrollState == RecyclerView.SCROLL_STATE_IDLE
                }
            }
            if (!ready) SystemClock.sleep(50)
        }
        return ready
    }

    private fun cancelNameDialog(scenario: ActivityScenario<MainActivity>) {
        val naming = awaitNameDialog(scenario)
        scenario.onActivity {
            (naming.requireDialog() as AlertDialog).getButton(AlertDialog.BUTTON_NEGATIVE).performClick()
        }
        instrumentation.waitForIdleSync()
    }

    private fun capture(view: View, name: String) {
        if (!disposableBuild) return
        val full = view.drawToBitmap()
        val width = minOf(540, full.width)
        val image = Bitmap.createScaledBitmap(full, width, full.height * width / full.width, true)
        context.openFileOutput("$name.png", 0).use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
        if (image !== full) image.recycle()
        full.recycle()
    }

    @Test fun shortScreenKeepsCarouselAndAdoptionReachableWithLargeText() {
        instrumentation.runOnMainSync {
            val config = android.content.res.Configuration(context.resources.configuration).apply {
                fontScale = 1.8f
                screenWidthDp = 320
                screenHeightDp = 480
            }
            val large = context.createConfigurationContext(config)
            val root = android.view.LayoutInflater.from(large)
                .inflate(R.layout.fragment_onboarding_carousel, null)
            fun exact(dp: Int) = View.MeasureSpec.makeMeasureSpec(HomeUi.dp(large, dp), View.MeasureSpec.EXACTLY)
            root.measure(exact(320), exact(480))
            root.layout(0, 0, root.measuredWidth, root.measuredHeight)
            val pages = root.findViewById<RecyclerView>(R.id.onboarding_carousel)
            val adopt = root.findViewById<Button>(R.id.onboarding_adopt_button)
            assertTrue(pages.height >= large.resources.getDimensionPixelSize(R.dimen.onboarding_page_min_height))
            assertTrue(adopt.height > 0 && adopt.bottom <= root.height)
        }
    }

    @Test fun desktopDiscoveryBeforeCareAndAfterSkipping() {
        assumeTrue(!android.provider.Settings.canDrawOverlays(context))
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            val carousel = awaitCarousel(scenario)
            assertTrue(awaitRestPreviewReady(scenario, 0))
            onView(withId(R.id.onboarding_desktop_title)).inRoot(isDialog()).check(matches(isCompletelyDisplayed()))
            scenario.onActivity {
                capture(carousel.requireDialog().window!!.decorView, "first")
                carouselButton(carousel).performClick()
            }
            cancelNameDialog(scenario)
            val invitation = onView(withId(R.id.firstHomeDesktop))
            invitation.check(matches(isCompletelyDisplayed()))
            scenario.onActivity {
                assertFalse(CompanionPreferences(context).hasCompletedFirstHomeCare)
                assertFalse(it.findViewById<Button>(R.id.homeDesktopAction).isShown)
                capture(it.window.decorView, "home")
            }
            onView(withId(R.id.firstHomeSkip)).check(matches(isCompletelyDisplayed()))
            invitation.perform(click())
            onView(withText(R.string.home_permission_open)).inRoot(isDialog()).check { view, error ->
                if (error != null) throw error
                capture(view.rootView, "permission")
            }
            onView(withText(R.string.home_permission_later)).inRoot(isDialog()).perform(click())
            invitation.check(matches(isCompletelyDisplayed()))
            onView(withId(R.id.firstHomeSkip)).perform(click())
            assertNull(CompanionPreferences(context).firstHomePet)
            onView(withId(R.id.homeDesktopAction)).check(matches(isCompletelyDisplayed()))
            scenario.onActivity {
                assertFalse(it.findViewById<Button>(R.id.firstHomeDesktop).isShown)
                capture(it.window.decorView, "return")
            }
            // Verify the settings handoff without changing permissions on the device.
            val filter = IntentFilter(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION).apply {
                addDataScheme("package")
                addDataSchemeSpecificPart(context.packageName, android.os.PatternMatcher.PATTERN_LITERAL)
            }
            val monitor = instrumentation.addMonitor(
                filter, Instrumentation.ActivityResult(Activity.RESULT_CANCELED, null), true,
            )
            try {
                onView(withId(R.id.homeDesktopAction)).perform(click())
                assertEquals(0, monitor.hits)
                onView(withText(R.string.home_permission_open)).inRoot(isDialog()).perform(click())
                assertEquals(1, monitor.hits)
                onView(withId(R.id.homeDesktopAction)).check(matches(isCompletelyDisplayed()))
            } finally {
                instrumentation.removeMonitor(monitor)
            }
        }
    }

    @Test fun newUserCarouselSurvivesRecreationAndAdoptsDefaultCompanion() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            val initial = awaitCarousel(scenario)
            scenario.onActivity {
                assertTrue(initial.requireDialog().isShowing)
                assertFalse("First-run carousel must not be dismissible", initial.isCancelable)
                assertFalse(CompanionPreferences(context).hasSeenIntroduction)
                // Corgi is the first page and the default adoption.
                assertEquals(
                    context.getString(R.string.onboarding_adopt, context.getString(R.string.pet_name_corgi)),
                    carouselButton(initial).text.toString(),
                )
            }
            scenario.recreate()
            val restored = awaitCarousel(scenario)
            scenario.onActivity {
                assertTrue(restored.requireDialog().isShowing)
                assertFalse(CompanionPreferences(context).hasSeenIntroduction)
                carouselButton(restored).performClick()
            }
            instrumentation.waitForIdleSync()
            assertTrue(CompanionPreferences(context).hasSeenIntroduction)
            assertEquals("corgi", CompanionPreferences(context).firstHomePet)
            cancelNameDialog(scenario)
            // Once adopted, recreating must not bring the carousel back.
            scenario.recreate()
            instrumentation.waitForIdleSync()
            scenario.onActivity { activity ->
                val home = activity.supportFragmentManager.findFragmentByTag(PixelPalsDestination.HOME.fragmentTag)
                if (home is LivingHomeFragment) {
                    assertNull(home.childFragmentManager.findFragmentByTag(CompanionCarouselDialogFragment.TAG))
                }
            }
        }
    }

    @Test fun arrowsSelectWithoutSwipingAndRespectBothEnds() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            val carousel = awaitCarousel(scenario)
            val pages = com.pixelpals.app.core.onboarding.OnboardingCarouselPolicy.pages
            for (index in pages.indices) {
                assertTrue("Preview $index", awaitRestPreviewReady(scenario, index))
                scenario.onActivity {
                    val root = carousel.requireDialog()
                    val previous = root.findViewById<View>(R.id.onboarding_previous)
                    val next = root.findViewById<View>(R.id.onboarding_next)
                    assertEquals(index > 0, previous.isEnabled)
                    assertEquals(index < pages.lastIndex, next.isEnabled)
                    assertEquals(context.getString(R.string.onboarding_adopt,
                        context.getString(pages[index].displayNameResId)), carouselButton(carousel).text.toString())
                    if (index < pages.lastIndex) next.performClick() else previous.performClick()
                }
            }
            assertTrue(awaitRestPreviewReady(scenario, pages.lastIndex - 1))
            scenario.onActivity { carouselButton(carousel).performClick() }
            cancelNameDialog(scenario)
            assertEquals(pages[pages.lastIndex - 1].name.lowercase(), CompanionPreferences(context).firstHomePet)
        }
    }

    @Test fun carouselAdoptsThePageTheUserSwipedTo() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            val carousel = awaitCarousel(scenario)
            // Walk every page, including recycled holders. Each must reveal its
            // official rest preview instead of staying on the static sprite.
            val pages = com.pixelpals.app.core.onboarding.OnboardingCarouselPolicy.pages
            pages.forEachIndexed { index, pet ->
                if (index > 0) {
                    scenario.onActivity { carouselList(carousel).smoothScrollToPosition(index) }
                }
                val label = context.getString(
                    R.string.onboarding_adopt,
                    context.getString(pet.displayNameResId),
                )
                val deadline = SystemClock.elapsedRealtime() + 5_000L
                var visibleLabel = ""
                while (SystemClock.elapsedRealtime() < deadline) {
                    scenario.onActivity { visibleLabel = carouselButton(carousel).text.toString() }
                    if (visibleLabel == label) break
                    SystemClock.sleep(50)
                }
                assertEquals("Adopt must follow page $index", label, visibleLabel)
                assertTrue("Page $index ($pet) must show its rest preview", awaitRestPreviewReady(scenario, index))
                scenario.onActivity { capture(carousel.requireDialog().findViewById(R.id.onboarding_carousel), "page$index") }
            }
            // Return to Bloop and adopt the selected page.
            scenario.onActivity { carouselList(carousel).smoothScrollToPosition(1) }
            val deadline = SystemClock.elapsedRealtime() + 5_000L
            val bloopLabel = context.getString(
                R.string.onboarding_adopt,
                context.getString(R.string.pet_name_bloop),
            )
            var label = ""
            while (SystemClock.elapsedRealtime() < deadline) {
                scenario.onActivity { label = carouselButton(carousel).text.toString() }
                if (label == bloopLabel) break
                SystemClock.sleep(50)
            }
            assertEquals("Adopt must follow the settled carousel page", bloopLabel, label)
            assertTrue(awaitRestPreviewReady(scenario, 1))
            scenario.onActivity { carouselButton(carousel).performClick() }
            instrumentation.waitForIdleSync()
            assertTrue(CompanionPreferences(context).hasSeenIntroduction)
            assertEquals("bloop", CompanionPreferences(context).firstHomePet)
            cancelNameDialog(scenario)
        }
    }

    @Test fun legacySelectionWithoutTimestampGetsWelcomeWithoutRenaming() {
        context.getSharedPreferences("pixelpals_selection", 0).edit().putString("selected_pet", "CORGI").putBoolean("pet_enabled", false).commit()
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            val dialog = awaitDialog(scenario)
            scenario.onActivity {
                assertEquals(context.getString(R.string.home_welcome), dialog.findViewById<TextView>(android.R.id.message)?.text)
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
            }
            instrumentation.waitForIdleSync()
            assertTrue(CompanionPreferences(context).hasSeenIntroduction)
            assertNull(CompanionPreferences(context).firstHomePet)
            assertNull(UiDevice.getInstance(instrumentation).findObject(By.pkg(context.packageName).clazz("android.widget.EditText")))
        }
    }

    @Test fun firstHomeGuideResumesTheRightPetAndCanBeSkipped(): Unit {
        val preferences = CompanionPreferences(context)
        preferences.beginFirstHome("corgi")
        instrumentation.runOnMainSync {
            var cares: Int = 0
            var desktop: Int = 0
            fun createGuide(): FirstHomeGuideView = FirstHomeGuideView(context, { cares++ }, { desktop++ })
            val blank = CompanionHomeEntity("corgi")
            val named = blank.copy(nickname = "Copito", adoptedAt = 1L)
            val guide: FirstHomeGuideView = createGuide()
            guide.render(blank, false)
            guide.findViewById<Button>(R.id.firstHomeDesktop).performClick()
            assertEquals(1, desktop)
            guide.findViewById<android.widget.Button>(R.id.firstHomeAction).performClick()
            assertEquals(1, cares)
            guide.render(named, false)
            guide.findViewById<android.widget.Button>(R.id.firstHomeAction).performClick()
            assertEquals(2, cares)
            assertFalse("Opening care does not complete the guide", preferences.hasCompletedFirstHomeCare)
            preferences.completeFirstHomeCare("ginger")
            assertFalse(preferences.hasCompletedFirstHomeCare)
            preferences.completeFirstHomeCare("corgi")
            val restored: FirstHomeGuideView = createGuide()
            restored.render(named, false)
            assertTrue(CompanionPreferences(context).hasCompletedFirstHomeCare)
            assertEquals(View.GONE, restored.findViewById<Button>(R.id.firstHomeAction).visibility)
            restored.findViewById<Button>(R.id.firstHomeDesktop).performClick()
            assertEquals(2, desktop)
            assertEquals("Declining permission must leave the invitation available", "corgi", preferences.firstHomePet)
            restored.render(named, true)
            assertEquals(android.view.View.GONE, restored.visibility)
            restored.render(CompanionHomeEntity("ginger"), false)
            assertEquals(android.view.View.GONE, restored.visibility)
            restored.render(named, false)
            restored.findViewById<android.widget.Button>(R.id.firstHomeSkip).performClick()
            assertNull(preferences.firstHomePet)
            assertEquals(android.view.View.GONE, restored.visibility)
        }
    }

    @Test fun firstAffectionAdvancesOnlyAfterCompletionAndSurvivesRecreation(): Unit = runBlocking {
        val preferences = CompanionPreferences(context)
        preferences.hasSeenIntroduction = true
        preferences.beginFirstHome("corgi")
        AppServices.companions(context).dao.saveHome(CompanionHomeEntity("corgi", nickname = "Copito", adoptedAt = 1L))
        val coordinator = AppServices.careScenes(context)
        fun awaitCondition(predicate: () -> Boolean) {
            val deadline: Long = SystemClock.elapsedRealtime() + 10_000L
            while (!predicate() && SystemClock.elapsedRealtime() < deadline) SystemClock.sleep(50)
            assertTrue("First-home condition was not reached", predicate())
        }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            fun clickAffection() {
                awaitCondition {
                    var ready: Boolean = false
                    scenario.onActivity { activity ->
                        val button = activity.findViewById<android.widget.Button>(R.id.firstHomeAction)
                        ready = button?.text == context.getString(R.string.home_guide_pet)
                    }
                    ready
                }
                scenario.onActivity { it.findViewById<android.widget.Button>(R.id.firstHomeAction).performClick() }
            }
            clickAffection()
            awaitCondition { coordinator.session.value?.request?.action == com.pixelpals.app.core.care.scene.CareSceneAction.PET }
            scenario.recreate()
            assertFalse("An interrupted caricia must not advance the guide", preferences.hasCompletedFirstHomeCare)
            awaitCondition { coordinator.session.value == null }
            clickAffection()
            awaitCondition { preferences.hasCompletedFirstHomeCare }
            scenario.recreate()
            awaitCondition {
                var ready: Boolean = false
                scenario.onActivity { activity ->
                    val desktop = activity.findViewById<Button>(R.id.firstHomeDesktop)
                    ready = desktop?.isShown == true && desktop.text == context.getString(R.string.home_desktop) &&
                        activity.findViewById<Button>(R.id.firstHomeAction)?.visibility == View.GONE
                }
                ready
            }
            assertEquals("corgi", preferences.firstHomePet)
        }
    }

    @Test fun namingKeepsDraftAndPetAcrossRecreationAndValidatesBeforeSaving(): Unit = runBlocking {
        CompanionPreferences(context).hasSeenIntroduction = true
        val dao = AppServices.companions(context).dao
        dao.saveHome(CompanionHomeEntity("ginger", nickname = "Ginger original"))
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val home = activity.supportFragmentManager.findFragmentByTag(PixelPalsDestination.HOME.fragmentTag) as LivingHomeFragment
                PetNameDialogFragment.create(PetType.CORGI, "").showNow(home.childFragmentManager, PetNameDialogFragment.TAG)
                val nameDialog = (home.childFragmentManager.findFragmentByTag(PetNameDialogFragment.TAG) as PetNameDialogFragment).requireDialog() as AlertDialog
                val input = requireNotNull(nameDialog.findViewById<EditText>(R.id.petNameDraft))
                input.setText("   ")
                nameDialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
                assertTrue(nameDialog.isShowing)
                assertNotNull(input.error)
                input.setText("  Copito  ")
                input.setSelection(4)
            }
            scenario.recreate()
            scenario.onActivity { activity ->
                val home = activity.supportFragmentManager.findFragmentByTag(PixelPalsDestination.HOME.fragmentTag) as LivingHomeFragment
                val nameDialog = (home.childFragmentManager.findFragmentByTag(PetNameDialogFragment.TAG) as PetNameDialogFragment).requireDialog() as AlertDialog
                val input = requireNotNull(nameDialog.findViewById<EditText>(R.id.petNameDraft))
                assertEquals("  Copito  ", input.text.toString())
                assertEquals(4, input.selectionStart)
                com.pixelpals.app.data.prefs.SelectedPetStore(context).save(PetType.GINGER)
                nameDialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
                assertFalse(input.isEnabled)
            }
            val deadline = SystemClock.elapsedRealtime() + 5_000L
            while (dao.getHome("corgi")?.nickname != "Copito" && SystemClock.elapsedRealtime() < deadline) kotlinx.coroutines.delay(50)
            assertEquals("Copito", dao.getHome("corgi")?.nickname)
            assertEquals("Ginger original", dao.getHome("ginger")?.nickname)
            instrumentation.waitForIdleSync()
            scenario.onActivity { activity ->
                val home = activity.supportFragmentManager.findFragmentByTag(PixelPalsDestination.HOME.fragmentTag) as LivingHomeFragment
                assertNull(home.childFragmentManager.findFragmentByTag(PetNameDialogFragment.TAG))
            }
        }
    }
}
