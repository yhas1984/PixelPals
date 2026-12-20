package com.pixelpals.app.feature.home

import android.content.Context
import android.view.View
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.database.HomeDecorationEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** The play intent with Ginger's yarn ball must run the custom feline pounce/chase routine. */
@RunWith(AndroidJUnit4::class)
class GingerYarnPlaySceneTest {
    private var originalReducedMotion: Boolean = false

    @Before fun enableMotion(): Unit {
        val preferences = CompanionPreferences(InstrumentationRegistry.getInstrumentation().targetContext)
        originalReducedMotion = preferences.reducedMotion
        preferences.reducedMotion = false
    }

    @After fun restoreMotion(): Unit {
        CompanionPreferences(InstrumentationRegistry.getInstrumentation().targetContext).reducedMotion = originalReducedMotion
    }

    @Test fun playIntentWithYarnBallRunsTheFelineRoutine() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context: Context = ApplicationProvider.getApplicationContext()
        instrumentation.runOnMainSync {
            val scene = HomeSceneView(context)
            scene.placements = listOf(HomeDecorationEntity("ginger", "ball", 1, 2))
            runBlocking { scene.loadPet(PetType.GINGER) }
            scene.measure(
                View.MeasureSpec.makeMeasureSpec(400, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(304, View.MeasureSpec.EXACTLY),
            )
            scene.layout(0, 0, 400, 304)
            scene.requestMotionReview(CompanionIntent.PLAY)
            var guard = 0
            var sawYarnPlay = false
            while (guard++ < 600 && !sawYarnPlay) {
                scene.advanceScene(50)
                if (scene.yarnPlayPhase != null) sawYarnPlay = true
            }
            assertTrue("Ginger must start the yarn routine when playing", sawYarnPlay)
            assertEquals(CompanionActivity.PLAY, scene.activity)
            var end = 0
            while (end++ < 600 && scene.yarnPlayPhase != null) scene.advanceScene(50)
            assertNull("the yarn routine must finish", scene.yarnPlayPhase)
            scene.releasePet()
        }
    }
}