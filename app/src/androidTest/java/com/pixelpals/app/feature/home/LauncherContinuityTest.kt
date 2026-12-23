package com.pixelpals.app.feature.home

import android.os.SystemClock
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inspector.WindowInspector
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.CompanionSettingsActivity
import com.pixelpals.app.PetService
import com.pixelpals.app.PetView
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.care.scene.CareSceneOrigin
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.data.prefs.PetGrowthStore
import com.pixelpals.app.feature.overlay.behavior.BaseBehavior
import java.io.File
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Opt in on a disposable install only. The runner starts on the launcher with overlay access. */
@SdkSuppress(minSdkVersion = 29)
@RunWith(AndroidJUnit4::class)
class LauncherContinuityTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val report = File(context.cacheDir, "launcher.csv")
    private val waits = File(context.cacheDir, "waiting.csv")
    private val behavior = PetView::class.java.getDeclaredField("behaviorLazy").apply { isAccessible = true }
    private val bubble = PetView::class.java.getDeclaredField("bubbleText").apply { isAccessible = true }
    private val animating = PetView::class.java.getDeclaredField("isAnimating").apply { isAccessible = true }

    private fun windows(): List<PetView> = buildList {
        fun collect(view: View) {
            if (view is PetView) add(view)
            if (view is ViewGroup) repeat(view.childCount) { collect(view.getChildAt(it)) }
        }
        WindowInspector.getGlobalWindowViews().forEach(::collect)
    }

    private suspend fun await(label: String, timeout: Long = 20_000L, condition: () -> Boolean): Long {
        val start = SystemClock.elapsedRealtime()
        while (!condition()) {
            if (SystemClock.elapsedRealtime() - start > timeout) {
                fail("$label foreground=${PetService.isOwnAppForeground} running=${PetService.isRunning} " +
                    "views=${windows().map { listOf(it.petType, it.isShown, it.state, it.reactions?.active) }}")
            }
            delay(40)
        }
        return SystemClock.elapsedRealtime() - start
    }

    @Test fun serviceHidesAndRemembersBothWays(): Unit = runBlocking {
        assumeTrue(context.packageName == InstrumentationRegistry.getArguments().getString("disposablePackage"))
        check(context.packageName.startsWith("com.pixelpals.app.backupqa") && !PetService.isRunning)
        check(Settings.canDrawOverlays(context))
        CompanionPreferences(context).apply {
            reducedMotion = false
            restSchedule = restSchedule.copy(enabled = false, followDoNotDisturb = false)
        }
        report.writeText("pet,stage,passes,overlay_ms,desktop_recall_ms,home_recall_ms,windows_after_stop\n")
        waits.writeText("pet,stage,elapsed_ms,can_invite,can_signal,bubble,routine,invitation,reaction,eligible\n")
        for (stage in PetStage.entries) for (pet in listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI)) {
            val label = "$pet $stage"
            check(PetGrowthStore(context).debugSetStage(pet, stage))
            lateinit var desktop: PetView
            var shown = 0L
            var echo = 0L
            var recalled = 0L
            try {
                for (pass in 1..2) {
                    ActivityScenario.launch(CompanionSettingsActivity::class.java).use { scenario ->
                        lateinit var scene: HomeSceneView
                        scenario.onActivity { activity ->
                            scene = HomeSceneView(activity)
                            activity.setContentView(InvitationRoom(scene) { fail("$label unexpected care") })
                            if (pass == 1) PetService.requestPetChange(activity, pet)
                        }
                        withContext(Dispatchers.Main) {
                            try {
                                await("$label hidden") {
                                    windows().singleOrNull()?.let { view ->
                                        view.petType == pet && !view.isShown && !animating.getBoolean(view)
                                    } == true && PetService.isOwnAppForeground
                                }
                                val view = windows().single()
                                if (pass == 1) desktop = view else assertSame(label, desktop, view)
                                assertEquals(stage, desktop.petStage)
                                assertFalse(desktop.isCareCloudOpen?.invoke() == true)
                                scene.invitationStatus = desktop.petStatus
                                scene.loadPet(pet, stage)
                                await("$label room focus") { scene.isShown && scene.hasWindowFocus() }
                                if (pass == 1) {
                                    // Inject the encounter only. The visible host must claim and draw its own echo.
                                    requireNotNull(scene.responses).remember(CareSceneOrigin.ROOM, CareSceneAction.PET, false)
                                } else {
                                    recalled = await("$label room recall") { scene.reactions?.active == ContextCue.REMEMBER }
                                    assertEquals(CareSceneAction.PLAY, scene.reactions?.response)
                                    assertFalse(desktop.isShown)
                                    assertNull(desktop.reactions?.active)
                                    delay(600)
                                }
                            } finally {
                                scene.pause()
                                scene.releasePet()
                            }
                        }
                    }
                    withContext(Dispatchers.Main) {
                        val latency = await("$label launcher") {
                            !PetService.isOwnAppForeground && desktop.isShown && animating.getBoolean(desktop)
                        }
                        assertSame(desktop, windows().single())
                        assertEquals(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                            (desktop.layoutParams as WindowManager.LayoutParams).type)
                        if (pass == 1) {
                            shown = latency
                            // 20 seconds is a latency marker, not the expiration of the three-minute memory.
                            val trace = StringBuilder()
                            val start = SystemClock.elapsedRealtime()
                            try {
                                echo = await("$label desktop recall", SharedFeeling.LIFETIME) {
                                    val actor = behavior.get(desktop) as? BaseBehavior
                                    trace.appendLine(listOf(pet, stage, SystemClock.elapsedRealtime() - start,
                                        actor?.canInvite, actor?.canSignal, bubble.get(desktop) != null,
                                        desktop.routine?.busy, desktop.initiative?.presenting, desktop.reactions?.active,
                                        desktop.reactions?.canRespond).joinToString(","))
                                    desktop.reactions?.active == ContextCue.REMEMBER
                                }
                            } finally {
                                waits.appendText(trace.toString())
                            }
                            assertEquals(CareSceneAction.PET, desktop.reactions?.response)
                            delay(650)
                            requireNotNull(desktop.responses).remember(CareSceneOrigin.OVERLAY, CareSceneAction.PLAY, false)
                        } else {
                            repeat(30) {
                                delay(100)
                                assertTrue(desktop.isShown)
                                assertNotEquals(ContextCue.REMEMBER, desktop.reactions?.active)
                                assertNotEquals(ContextCue.GRATITUDE, desktop.reactions?.active)
                                assertNotEquals(ContextCue.WELCOME, desktop.reactions?.active)
                            }
                        }
                        assertFalse(desktop.isCareCloudOpen?.invoke() == true)
                    }
                }
            } finally {
                withContext(Dispatchers.Main) {
                    PetService.stopPet(context)
                    await("$label stopped") { !PetService.isRunning && windows().isEmpty() }
                }
            }
            report.appendText("$pet,$stage,2,$shown,$echo,$recalled,0\n")
        }
    }
}
