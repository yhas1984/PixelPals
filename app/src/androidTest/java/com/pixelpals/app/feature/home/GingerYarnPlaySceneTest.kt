package com.pixelpals.app.feature.home

import android.view.View
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.database.HomeDecorationEntity
import com.pixelpals.app.database.CompanionHomeEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** The play intent with Ginger's yarn ball must run the custom routine for both growth stages. */
@RunWith(AndroidJUnit4::class)
class GingerYarnPlaySceneTest {
    private val context = IsolatedHomeContext(InstrumentationRegistry.getInstrumentation().targetContext)

    @Before fun enableMotion(): Unit {
        val preferences = CompanionPreferences(context)
        preferences.restSchedule = preferences.restSchedule.copy(enabled = false, followDoNotDisturb = false)
        preferences.reducedMotion = false
    }

    @After fun restoreMotion(): Unit {
        context.clearPreferences()
    }

    @Test fun tappingTheYarnBallBringsGingerToPlayInTheRoom() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        for (stage in listOf(PetStage.BABY, PetStage.ADULT)) {
            instrumentation.runOnMainSync {
                val scene = HomeSceneView(context)
                scene.home = CompanionHomeEntity("ginger", favoriteObject = "ball")
                scene.placements = listOf(HomeDecorationEntity("ginger", "ball", 1, 2), HomeDecorationEntity("ginger", "yarn", 3, 2))
                runBlocking { scene.loadPet(PetType.GINGER, stage) }
                scene.measure(
                    View.MeasureSpec.makeMeasureSpec(400, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(304, View.MeasureSpec.EXACTLY),
                )
                scene.layout(0, 0, 400, 304)
                assertTrue("$stage: tapping the yarn must be accepted", scene.playWithToy("yarn"))
                var guard = 0
                while (scene.yarnPlayPhase == null && guard++ < 800) scene.advanceScene(50)
                assertNotNull("$stage: tapping the yarn must reach yarn play", scene.yarnPlayPhase)
                assertEquals("yarn", scene.playingYarnId)
                assertEquals("ball", scene.home?.favoriteObject)
                var end = 0
                while (end++ < 1200 && scene.yarnPlayPhase != null) scene.advanceScene(50)
                assertNull("$stage: the yarn routine must finish", scene.yarnPlayPhase)
                scene.releasePet()
            }
        }
    }

    @Test fun playIntentWithYarnBallRunsTheFelineRoutineForBabyAndAdult() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        for (stage in listOf(PetStage.BABY, PetStage.ADULT)) {
            instrumentation.runOnMainSync {
                val scene = HomeSceneView(context)
                scene.placements = listOf(HomeDecorationEntity("ginger", "ball", 1, 2))
                runBlocking { scene.loadPet(PetType.GINGER, stage) }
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
                assertTrue("$stage: Ginger must start the yarn routine when playing", sawYarnPlay)
                assertEquals("$stage: still playing", CompanionActivity.PLAY, scene.activity)
                var end = 0
                while (end++ < 600 && scene.yarnPlayPhase != null) scene.advanceScene(50)
                assertNull("$stage: the yarn routine must finish", scene.yarnPlayPhase)
                scene.releasePet()
            }
        }
    }
}
