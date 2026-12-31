package com.pixelpals.app

import android.app.ApplicationExitInfo
import android.app.KeyguardManager
import android.content.ComponentCallbacks2
import android.content.Intent
import android.os.Debug
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import android.provider.Settings
import android.view.View
import android.view.ViewTreeObserver
import android.view.inspector.WindowInspector
import androidx.test.core.app.ActivityScenario
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.services.AppServices
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.data.prefs.PetGrowthStore
import com.pixelpals.app.data.prefs.SelectedPetStore
import com.pixelpals.app.feature.home.CompanionPreferences
import com.pixelpals.app.feature.home.HomeSceneView
import com.pixelpals.app.feature.home.awaitInstinctActor
import com.pixelpals.app.feature.overlay.behavior.BaseBehavior
import java.lang.ref.WeakReference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test

/** Only run against the disposable wardrobe fixture, with the launcher free. */
@SdkSuppress(minSdkVersion = 30)
@Suppress("DEPRECATION")
class DesktopResilienceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext.applicationContext as PixelPalsApplication
    private val store = SelectedPetStore(app)
    private val report = app.filesDir.resolve("recovery.csv")

    @Before fun isolated() {
        assumeTrue(app.packageName == "com.pixelpals.app.backupqaall12" &&
            InstrumentationRegistry.getArguments().getString("resilience") == "yes")
        val revoked = InstrumentationRegistry.getArguments().getString("revoked") == "yes"
        check(Settings.canDrawOverlays(app) != revoked && !PetService.isRunning)
        checkLauncher()
    }

    private fun checkLauncher() {
        val device = UiDevice.getInstance(instrumentation)
        val launcher = device.executeShellCommand(
            "cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME"
        ).trim().substringAfterLast('\n').substringBefore('/')
        check(launcher.contains('.') && ' ' !in launcher)
        repeat(5) {
            val top = device.executeShellCommand("dumpsys activity activities").lineSequence()
                .firstOrNull { "topResumedActivity=" in it }
            if (top != null && " $launcher/" in top) return
            SystemClock.sleep(120)
        }
        error("Launcher is not in front")
    }

    private fun desktop() = WindowInspector.getGlobalWindowViews().filterIsInstance<PetView>()

    private suspend fun await(label: String, timeout: Long = 12000, ready: () -> Boolean) {
        val start = SystemClock.elapsedRealtime()
        while (!ready()) {
            check(SystemClock.elapsedRealtime() - start < timeout) { "Timeout waiting for $label" }
            delay(40)
        }
    }

    private suspend fun stop() = withContext(Dispatchers.Main) {
        PetService.stopPet(app)
        await("service stop") { !PetService.isRunning && desktop().isEmpty() }
        check(!store.isPetEnabled() && store.attachedPid() == null)
    }

    private suspend fun visiblePet() = withContext(Dispatchers.Main) {
        await("visible desktop") {
            !PetService.isOwnAppForeground && desktop().singleOrNull()?.isShown == true
        }
        desktop().single().also { it.awaitInstinctActor() }
    }

    /** Finish instrumentation while attached. The next invocation runs in another process. */
    @Test fun recordLiveSession(): Unit = runBlocking {
        CompanionPreferences(app).apply {
            hasSeenIntroduction = true
            reducedMotion = false
            restSchedule = restSchedule.copy(enabled = false, followDoNotDisturb = false)
        }
        val pet = PetLook.COQUETTE.pet
        store.save(pet)
        ActivityScenario.launch(MainActivity::class.java).use { screen ->
            screen.onActivity { PetService.requestPetChange(it, pet) }
            withContext(Dispatchers.Main) {
                await("attachment") { desktop().size == 1 && store.attachedPid() == Process.myPid() }
            }
        }
        check(visiblePet().petType == pet)
        app.filesDir.resolve("desktop-session").writeText("${Process.myPid()},${System.currentTimeMillis()}")
    }

    @Test fun recoverOnceAndRespectManualHide(): Unit = runBlocking {
        val (pid, at) = app.filesDir.resolve("desktop-session").readText().split(",")
        check(pid.toInt() != Process.myPid() && store.attachedPid() == pid.toInt())
        check(store.isPetEnabled() && store.load() == PetLook.COQUETTE.pet)
        try {
            ActivityScenario.launch(CompanionSettingsActivity::class.java).use { screen ->
                // Only the reason is synthetic. The previous PID, timestamps, prefs and window are real.
                screen.onActivity { activity ->
                    DesktopRecovery.onLaunch(activity) {
                        DesktopRecovery.Exit(pid.toInt(), ApplicationExitInfo.REASON_LOW_MEMORY, at.toLong())
                    }
                }
                withContext(Dispatchers.Main) {
                    await("recovered window") { desktop().size == 1 && store.attachedPid() == Process.myPid() }
                }
                screen.onActivity { DesktopRecovery.onLaunch(it) { null } }
            }
            val pet = visiblePet()
            check(pet.petType == PetLook.COQUETTE.pet && PetLook.COQUETTE.equipped())
            app.startService(Intent(app, PetService::class.java).setAction(PetService.ACTION_HIDE))
            withContext(Dispatchers.Main) {
                await("manual hide") { !pet.isShown && store.attachedPid() == null }
                check(store.isPetEnabled() && desktop().single() === pet)
            }
            app.startService(Intent(app, PetService::class.java).setAction(PetService.ACTION_SHOW))
            check(visiblePet() === pet && store.attachedPid() == Process.myPid())
        } finally { stop() }
    }

    @Test fun missingHistoryAndVoluntaryStopStayOff() {
        for (history in listOf<() -> DesktopRecovery.Exit?>(
            { null }, { throw SecurityException("No exit history") },
            { DesktopRecovery.Exit(Process.myPid(), ApplicationExitInfo.REASON_USER_REQUESTED, System.currentTimeMillis()) },
        )) {
            store.setPetEnabled(true)
            store.recordAttachment(true)
            instrumentation.runOnMainSync {
                DesktopRecovery.onLaunch(app, history)
                check(!store.isPetEnabled() && store.attachedPid() == null && !PetService.isRunning)
            }
        }
    }

    @Test fun revokedPermissionPreventsRestore() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("revoked") == "yes")
        val (pid, at) = app.filesDir.resolve("desktop-session").readText().split(",")
        check(store.attachedPid() == pid.toInt() && pid.toInt() != Process.myPid())
        instrumentation.runOnMainSync {
            DesktopRecovery.onLaunch(app) {
                DesktopRecovery.Exit(pid.toInt(), ApplicationExitInfo.REASON_LOW_MEMORY, at.toLong())
            }
            check(!store.isPetEnabled() && store.attachedPid() == null && !PetService.isRunning)
            check(desktop().isEmpty())
        }
    }

    /** After the reverse pass every pet is back at its baby stage. */
    @Test fun wardrobeAfterRelaunch(): Unit = runBlocking {
        val last = report.readLines().last().split(",")
        check(last.first().toInt() != Process.myPid() && last.last() == "2")
        val repository = AppServices.repository(app)
        check(store.load() == PetLook.EXPLORER.pet && !store.isPetEnabled())
        for (look in PetLook.entries) {
            check(repository.isCosmeticOwned(look.product))
            check(look.equipped() == (look == PetLook.allFor(look.pet).first()))
            check(PetGrowthStore(app).stageOf(look.pet) == PetStage.BABY)
        }
        check(repository.getCoinBalance(null) == PetLook.entries.last().price)
    }

    /** The operator controls the screen. This test never dismisses a lock or changes its policy. */
    @Test fun screenOffAndBack(): Unit = runBlocking {
        assumeTrue(InstrumentationRegistry.getArguments().getString("screenCycle") == "external")
        val power = app.getSystemService(PowerManager::class.java)
        val keyguard = app.getSystemService(KeyguardManager::class.java)
        val animation = PetView::class.java.getDeclaredField("isAnimating").apply { isAccessible = true }
        val trace = app.filesDir.resolve("screen-cycle.csv")
        trace.writeText("event,pid,elapsed_ms,interactive,locked,shown,animating\n")
        fun record(event: String, view: PetView) {
            trace.appendText(listOf(event, Process.myPid(), SystemClock.elapsedRealtime(), power.isInteractive,
                keyguard.isKeyguardLocked, view.isShown, animation.getBoolean(view)).joinToString(",") + "\n")
        }
        try {
            ActivityScenario.launch(MainActivity::class.java).use { screen ->
                screen.onActivity { PetService.requestPetChange(it, store.load()) }
                withContext(Dispatchers.Main) { await("attached") { desktop().size == 1 } }
            }
            val pet = visiblePet()
            checkLauncher()
            withContext(Dispatchers.Main) {
                check(animation.getBoolean(pet))
                record("ready", pet)
                await("screen off", 60000) { !power.isInteractive && !pet.isShown && !animation.getBoolean(pet) }
                record("paused", pet)
                app.onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL)
                await("screen on", 150000) { power.isInteractive }
                if (keyguard.isKeyguardLocked) {
                    record("locked", pet)
                    await("unlock", 150000) {
                        if (!keyguard.isKeyguardLocked) true else {
                            check(!pet.isShown && !animation.getBoolean(pet))
                            false
                        }
                    }
                }
                await("resume", 35000) { pet.isShown && animation.getBoolean(pet) }
                check(desktop().single() === pet && store.isPetEnabled())
                trimAndDraw(pet)
                record("resumed", pet)
            }
            checkLauncher()
        } finally { stop() }
    }

    private suspend fun trimAndDraw(host: View): Int {
        var draws = 0
        val observer = host.viewTreeObserver
        val listener = ViewTreeObserver.OnDrawListener { draws++ }
        observer.addOnDrawListener(listener)
        try {
            app.onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW)
            check(BaseBehavior.cachedEntryCount() == 0)
            app.onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL)
            app.onLowMemory()
            host.invalidate()
            await("frames after trim") { draws >= 2 }
            check(host.isShown && host.isAttachedToWindow)
            return draws
        } finally {
            if (observer.isAlive) observer.removeOnDrawListener(listener)
        }
    }

    @Test fun bothSurfacesKeepDrawingAfterTrim(): Unit = runBlocking {
        val checkpoints = app.filesDir.resolve("released.csv")
        checkpoints.writeText("round,pid,pss_kib,native_kib,retained_views\n")
        report.writeText("pid,look,stage,room_draws,desktop_draws,room_pss_kib,desktop_pss_kib,round\n")
        val order = PetLook.entries.flatMap { look -> PetStage.entries.map { look to it } }
        val retired = mutableListOf<WeakReference<View>>()
        for ((round, visits) in listOf(order, order.reversed()).withIndex()) {
            for ((look, stage) in visits) visit(look, stage, round + 1, retired)
            repeat(8) {
                if (retired.any { it.get() != null }) {
                    delay(300)
                    System.gc()
                    System.runFinalization()
                }
            }
            val alive = retired.count { it.get() != null }
            checkpoints.appendText(listOf(round + 1, Process.myPid(), Debug.getPss(),
                Debug.getNativeHeapAllocatedSize() / 1024, alive).joinToString(",") + "\n")
            check(alive == 0) { "$alive views survived release" }
        }
    }

    private suspend fun visit(look: PetLook, stage: PetStage, round: Int, retired: MutableList<WeakReference<View>>) {
        checkLauncher()
        if (!look.equipped()) AppServices.repository(app).equipLook(look.pet, look, true)
        check(look.equipped() && PetGrowthStore(app).debugSetStage(look.pet, stage))
        store.save(look.pet)
        var roomDraws = 0
        var roomMemory = 0L
        try {
            ActivityScenario.launch(MainActivity::class.java).use { screen ->
                lateinit var activity: MainActivity
                screen.onActivity { activity = it; PetService.requestPetChange(it, look.pet) }
                withContext(Dispatchers.Main) {
                    val room = activity.findViewById<HomeSceneView>(R.id.companionScene)
                    retired.add(WeakReference(room))
                    await("home $look $stage") {
                        room.hasWindowFocus() && room.isPetLoaded && room.pet == look.pet && room.showPet &&
                            desktop().singleOrNull()?.isShown == false
                    }
                    check(HomeSceneView::class.java.getDeclaredField("currentStage").apply {
                        isAccessible = true
                    }.get(room) == stage)
                    roomDraws = trimAndDraw(room)
                    check(room.isPetLoaded && room.showPet)
                    roomMemory = Debug.getPss()
                }
            }
            val pet = visiblePet()
            retired.add(WeakReference(pet))
            check(pet.petType == look.pet && pet.petStage == stage)
            val desktopDraws = withContext(Dispatchers.Main) {
                app.onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN)
                trimAndDraw(pet)
            }
            checkLauncher()
            report.appendText("${Process.myPid()},$look,$stage,$roomDraws,$desktopDraws,$roomMemory,${Debug.getPss()},$round\n")
        } finally { stop() }
    }
}
