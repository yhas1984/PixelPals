package com.pixelpals.app.feature.home

import android.view.View
import android.widget.Button
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.R
import com.pixelpals.app.database.CompanionHomeEntity
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** The first-home guide switches to the desktop action only after care and while visible. */
@RunWith(AndroidJUnit4::class)
class FirstHomeGuideDesktopActionTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val preferences = CompanionPreferences(context)
    private var originalPet: String? = null
    private var originalCare: Boolean = false

    @Before fun prepare(): Unit {
        originalPet = preferences.firstHomePet
        originalCare = preferences.hasCompletedFirstHomeCare
        preferences.finishFirstHome()
        preferences.beginFirstHome("corgi")
    }

    @After fun restore(): Unit {
        preferences.finishFirstHome()
        originalPet?.let { pet ->
            preferences.beginFirstHome(pet)
            if (originalCare) preferences.completeFirstHomeCare(pet)
        }
    }

    @Test fun guideSuggestsDesktopOnlyAfterCareAndWhileVisible() {
        instrumentation.runOnMainSync {
            val home = CompanionHomeEntity("corgi", nickname = "Copito", adoptedAt = 1L)
            var desktop: Int = 0
            val guide = FirstHomeGuideView(context, {}, { desktop++ })
            guide.render(home, false)
            assertEquals(View.VISIBLE, guide.visibility)
            assertFalse("care is still pending", guide.suggestsDesktop)

            preferences.completeFirstHomeCare("corgi")
            guide.render(home, false)
            assertTrue("the guide should take over the desktop call to action", guide.suggestsDesktop)
            guide.findViewById<Button>(R.id.firstHomeAction).performClick()
            assertEquals(1, desktop)

            guide.render(home, true)
            assertEquals(View.GONE, guide.visibility)
            assertFalse("a travelling guide cannot show the action", guide.suggestsDesktop)
            guide.render(home, false)
            guide.visibility = View.GONE
            assertFalse("a skipped guide cannot show the action", guide.suggestsDesktop)
        }
    }

    @Test fun unfinishedGuideOnlyHidesGrowthForItsOwnPet() {
        val isolated = IsolatedHomeContext(context)
        try {
            val prefs = CompanionPreferences(isolated)
            assertFalse(prefs.canShowGrowthFor("ginger"))
            prefs.hasSeenIntroduction = true
            prefs.beginFirstHome("corgi")
            assertFalse(prefs.canShowGrowthFor("corgi"))
            assertTrue(prefs.canShowGrowthFor("ginger"))
            assertTrue(prefs.canShowGrowthFor("lumi"))
            prefs.finishFirstHome()
            assertTrue(prefs.canShowGrowthFor("corgi"))
        } finally {
            isolated.clearPreferences()
        }
    }
}
