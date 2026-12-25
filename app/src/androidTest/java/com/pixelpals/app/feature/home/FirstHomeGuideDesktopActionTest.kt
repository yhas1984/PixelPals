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

/** The first-home guide offers the desktop before and after the optional care. */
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

    @Test fun guideOffersDesktopBeforeAndAfterCareWhileVisible() {
        instrumentation.runOnMainSync {
            val home = CompanionHomeEntity("corgi", nickname = "Copito", adoptedAt = 1L)
            var desktop: Int = 0
            val guide = FirstHomeGuideView(context, {}, { desktop++ })
            guide.render(home, false)
            assertEquals(View.VISIBLE, guide.visibility)
            val action = guide.findViewById<Button>(R.id.firstHomeDesktop)
            assertEquals(View.VISIBLE, action.visibility)
            action.performClick()
            assertEquals(1, desktop)

            preferences.completeFirstHomeCare("corgi")
            guide.render(home, false)
            assertEquals(View.VISIBLE, action.visibility)
            assertEquals(View.GONE, guide.findViewById<Button>(R.id.firstHomeAction).visibility)
            action.performClick()
            assertEquals(2, desktop)

            guide.render(home, true)
            assertEquals(View.GONE, guide.visibility)
            guide.render(home, false)
            guide.findViewById<Button>(R.id.firstHomeSkip).performClick()
            guide.render(home, false)
            assertEquals(View.GONE, guide.visibility)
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
