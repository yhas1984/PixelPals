package com.pixelpals.app.feature.care

import android.content.res.Configuration
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.WindowMetrics
import androidx.annotation.RequiresApi
import androidx.core.view.doOnAttach
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.pixelpals.app.CompanionSettingsActivity
import com.pixelpals.app.PetService
import com.pixelpals.app.PetView
import com.pixelpals.app.core.care.scene.CarePoint
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CareCloudWindowTest {
    private val companions = listOf(
        PetType.CORGI, PetType.GINGER, PetType.LUMI,
        PetType.MOKI, PetType.TARO, PetType.PATITO,
        PetType.BLOOP, PetType.ANGEL, PetType.DIABLILLO,
        PetType.YUKI, PetType.MENTA, PetType.TELA,
    )

    // Exercise real WindowManager traversal without requesting system overlay permission.
    internal class PanelWindows(private val activity: CompanionSettingsActivity) :
        WindowManager by activity.windowManager {
        val added: MutableList<View> = mutableListOf()

        @RequiresApi(30)
        override fun getCurrentWindowMetrics(): WindowMetrics = activity.windowManager.currentWindowMetrics

        override fun addView(view: View, params: ViewGroup.LayoutParams) {
            (params as WindowManager.LayoutParams).apply {
                type = WindowManager.LayoutParams.TYPE_APPLICATION_PANEL
                token = activity.window.decorView.windowToken
            }
            activity.windowManager.addView(view, params)
            added.add(view)
        }
    }

    @Test fun interruptedDesktopGamesReleasePendingPropsAndCanStartAgain() {
        ActivityScenario.launch(CompanionSettingsActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val windows = PanelWindows(activity)
                val ball = CorgiFetchBallOverlay(activity, windows, 128)
                val yarn = GingerYarnBallOverlay(activity, windows, 128)
                try {
                    repeat(2) {
                        assertTrue(ball.render(CorgiFetchFrame(CarePoint(300f, 600f),
                            CarePoint(400f, 600f), null, false, 0f)))
                        assertTrue(yarn.render(GingerYarnDesktopFrame(300f, 600f, 400f, 600f, 0f, false)))
                        assertTrue(windows.added.none { it.isAttachedToWindow })
                        ball.render(null)
                        yarn.render(null)
                        assertTrue(windows.added.all { it.parent == null })
                    }
                } finally {
                    ball.close()
                    yarn.close()
                }
            }
        }
    }

    @Test fun rapidReopenAndDismissLeaveNoWindowAfterFirstFrame() {
        ActivityScenario.launch(CompanionSettingsActivity::class.java).use { scenario ->
            lateinit var windows: PanelWindows
            lateinit var cloud: CorgiCareCloud
            val opened = CountDownLatch(1)
            scenario.onActivity { activity ->
                windows = PanelWindows(activity)
                cloud = CorgiCareCloud(activity, windows, 128, PetType.CORGI, readStatus = { null }) { _, _ -> }
                cloud.show(300, 600)
                assertFalse(windows.added.single().isAttachedToWindow)
                cloud.show(300, 600)
                cloud.close()
                cloud.close()
                cloud.show(300, 600)
                windows.added.last().doOnAttach { opened.countDown() }
            }
            val attached: Boolean = opened.await(5, TimeUnit.SECONDS)
            scenario.onActivity {
                try {
                    val current: View = windows.added.last()
                    assertTrue("The new cloud must open", attached && current.isAttachedToWindow)
                    assertTrue("Previous clouds must be removed before first draw",
                        windows.added.dropLast(1).all { it.parent == null })
                    val outside = MotionEvent.obtain(0, 0, MotionEvent.ACTION_OUTSIDE, 0f, 0f, 0)
                    try {
                        assertTrue(current.dispatchTouchEvent(outside))
                    } finally {
                        outside.recycle()
                    }
                    assertFalse("Outside tap must dismiss the cloud", current.isAttachedToWindow)
                } finally {
                    cloud.close()
                    windows.added.filter { it.parent != null }.forEach(windows::removeViewImmediate)
                }
            }
        }
    }

    @Test fun closingForAnotherPetReleasesEveryPanelAndInvalidatesItsActions() {
        ActivityScenario.launch(CompanionSettingsActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val windows = PanelWindows(activity)
                val actions = mutableListOf<CareSceneAction>()
                try {
                    repeat(20) {
                        for (pet in companions) {
                            val cloud = CorgiCareCloud(activity, windows, 128, pet, readStatus = { null }) { action, _ ->
                                actions.add(action)
                            }
                            cloud.show(300, 600, CareSceneAction.PLAY)
                            val panel = windows.added.last() as ViewGroup
                            val staleButton = panel.getChildAt(0)
                            cloud.close()
                            staleButton.performClick()
                            assertTrue(actions.isEmpty())
                            assertTrue(panel.parent == null)
                        }
                    }
                    assertEquals(20 * companions.size, windows.added.size)
                    assertTrue(windows.added.all { it.parent == null })
                } finally {
                    windows.added.filter { it.parent != null }.forEach(windows::removeViewImmediate)
                }
            }
        }
    }

    /** Exercise service callbacks with an activity panel, without changing overlay permissions. */
    @Test fun serviceClosesPanelOnHideRotationReplacementAndStop() {
        org.junit.Assume.assumeFalse(PetService.isRunning)
        ActivityScenario.launch(CompanionSettingsActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val windows = PanelWindows(activity)
                for (pet in companions) for (stage in PetStage.entries) {
                    val service = PetService()
                    val view = PetView(activity, 1080, 2400, 240, pet, stage)
                    val cloud = CorgiCareCloud(activity, windows, 128, pet, readStatus = { null }) { _, _ ->
                        throw AssertionError("Unexpected action")
                    }
                    fun set(name: String, value: Any) {
                        PetService::class.java.getDeclaredField(name).apply {
                            isAccessible = true
                            set(service, value)
                        }
                    }
                    fun hide() {
                        PetService::class.java.getDeclaredMethod("applyPetOverlayVisible", Boolean::class.javaPrimitiveType)
                            .apply { isAccessible = true }.invoke(service, false)
                    }
                    fun verify(reason: String, callback: () -> Unit) {
                        set("petView", view)
                        set("careOverlay", cloud)
                        cloud.show(300, 600)
                        val panel = windows.added.last()
                        assertTrue(cloud.isShowing)
                        callback()
                        assertFalse("$pet $stage $reason", cloud.isShowing)
                        assertTrue("$pet $stage $reason", panel.parent == null)
                    }
                    try {
                        set("currentPetType", pet)
                        set("isKeyguardLocked", false)
                        set("isCareRoomVisible", true)
                        verify("room") { hide() }
                        set("isCareRoomVisible", false)
                        set("isScreenOn", false)
                        verify("screen") { hide() }
                        set("isScreenOn", true)
                        verify("configuration") {
                            service.onConfigurationChanged(Configuration(activity.resources.configuration).apply {
                                orientation = Configuration.ORIENTATION_LANDSCAPE
                            })
                        }
                        verify("replacement") {
                            PetService::class.java.getDeclaredMethod("removePetOverlay")
                                .apply { isAccessible = true }.invoke(service)
                        }
                        verify("destroy") { service.onDestroy() }
                    } finally {
                        cloud.close()
                        view.pauseAnimation()
                        val scope = PetView::class.java.getDeclaredField("uiScope").apply { isAccessible = true }
                            .get(view) as kotlinx.coroutines.CoroutineScope
                        scope.coroutineContext[kotlinx.coroutines.Job]?.cancel()
                    }
                }
            }
        }
    }

    @Test fun delayedTapOnReplacedCloudCannotTriggerCareOrCloseNewCloud() {
        ActivityScenario.launch(CompanionSettingsActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val windows = PanelWindows(activity)
                val actions = mutableListOf<CareSceneAction>()
                val answers = mutableListOf<Boolean>()
                val cloud = CorgiCareCloud(activity, windows, 128, PetType.GINGER, readStatus = { null }) { action, answered ->
                    actions.add(action)
                    answers.add(answered)
                }
                try {
                    cloud.show(300, 600, CareSceneAction.PLAY)
                    val old = windows.added.single() as ViewGroup
                    cloud.show(300, 600, CareSceneAction.FEED)
                    val current = windows.added.last() as ViewGroup
                    old.getChildAt(0).performClick()
                    assertTrue(actions.isEmpty())
                    assertTrue(current.parent != null)
                    current.getChildAt(0).performClick()
                    assertEquals(listOf(CareSceneAction.FEED), actions)
                    assertTrue(current.parent == null)
                    cloud.show(300, 600, CareSceneAction.PLAY)
                    (windows.added.last() as ViewGroup).getChildAt(0).performClick()
                    assertEquals(listOf(true, false), answers)
                } finally {
                    cloud.close()
                }
            }
        }
    }
}
