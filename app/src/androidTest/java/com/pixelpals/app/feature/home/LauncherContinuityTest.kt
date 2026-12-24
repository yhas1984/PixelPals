package com.pixelpals.app.feature.home

import android.os.SystemClock
import com.pixelpals.app.core.visuals.CorgiExplorer
import android.os.Debug
import android.os.Process
import android.view.MotionEvent
import android.content.Context
import com.pixelpals.app.feature.care.CorgiCareCloudView
import com.pixelpals.app.feature.overlay.behavior.TestPetBridge
import com.pixelpals.app.core.domain.PetState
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
import com.pixelpals.app.core.motion.PauseAccent
import com.pixelpals.app.core.motion.PauseGesture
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
    private val loaded = PetView::class.java.getDeclaredField("statusLoaded").apply { isAccessible = true }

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

    private fun clouds(): List<CorgiCareCloudView> =
        WindowInspector.getGlobalWindowViews().filterIsInstance<CorgiCareCloudView>()

    private fun touch(view: View, action: Int, x: Float = 0f, y: Float = 0f,
                      down: Long = SystemClock.uptimeMillis()) {
        val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, x, y, 0)
        try { assertTrue(view.dispatchTouchEvent(event)) } finally { event.recycle() }
    }

    private suspend fun exerciseCloud(view: PetView) {
        fun open() {
            assertTrue(view.performClick())
            assertTrue(view.isCareCloudOpen?.invoke() == true)
        }
        open()
        await("outside cloud") { clouds().singleOrNull()?.isShown == true }
        touch(clouds().single(), MotionEvent.ACTION_OUTSIDE)
        await("outside dismiss") { clouds().isEmpty() && view.isCareCloudOpen?.invoke() == false }
        open()
        await("drag cloud") { clouds().singleOrNull()?.isShown == true }
        val down = SystemClock.uptimeMillis()
        val x = view.windowX + view.width / 2f
        val y = view.windowY + view.height / 2f
        val dx = if (x > view.screenWidth / 2f) -110f else 110f
        val dy = if (y > view.screenHeight / 2f) -120f else 120f
        touch(view, MotionEvent.ACTION_DOWN, x, y, down)
        delay(65)
        touch(view, MotionEvent.ACTION_MOVE, x + dx, y + dy, down)
        delay(90)
        assertEquals(PetState.DRAGGING, view.state)
        assertTrue(clouds().isEmpty())
        touch(view, MotionEvent.ACTION_MOVE, x + dx, y + dy, down)
        delay(80)
        touch(view, MotionEvent.ACTION_UP, x + dx, y + dy, down)
        await("release") { view.state == PetState.IDLE }
        assertFalse(view.isCareCloudOpen?.invoke() == true)
        open()
        await("handoff cloud") { clouds().singleOrNull()?.isShown == true }
    }

    /** Monitor only the disposable process, including its instrumentation and visible rendering. */
    private suspend fun observe(out: File, label: String, host: String, ready: () -> Boolean) {
        val start = Process.getElapsedCpuTime()
        val elapsed = await("$label $host", 105_000L, ready)
        val cpu = Process.getElapsedCpuTime() - start
        out.appendText("$label,$host,$elapsed,$cpu,${Debug.getPss()},${Debug.getNativeHeapAllocatedSize() / 1024}\n")
    }

    /** Short real-window samples complement the accelerated visits. Only the test package is changed. */
    /** Record just this application's view while attached. Never capture the user's wallpaper,
     * icons, notifications or other apps underneath the overlay. */
    private suspend fun captureArt(view: View, name: String) {
        check(view.isAttachedToWindow && view.isShown && view.width > 0 && view.height > 0)
        val frame = android.graphics.Bitmap.createBitmap(view.width, view.height, android.graphics.Bitmap.Config.ARGB_8888)
        try {
            view.draw(android.graphics.Canvas(frame))
            withContext(Dispatchers.IO) {
                val pixels = IntArray(frame.width * frame.height)
                frame.getPixels(pixels, 0, frame.width, 0, 0, frame.width, frame.height)
                check(pixels.count { it ushr 24 >= 128 } > 300) { "$name empty" }
                File(context.cacheDir, "$name.png").outputStream().use {
                    check(frame.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it))
                }
            }
        } finally { frame.recycle() }
    }

    /** Opt in only on the owned, isolated pilot after the shop purchase. */
    @Test fun explorerOnLauncher(): Unit = runBlocking {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue(context.packageName == "com.pixelpals.app.backupqaexplorer7" &&
            context.packageName == args.getString("disposablePackage"))
        check(Settings.canDrawOverlays(context) && !PetService.isRunning)
        val repo = com.pixelpals.app.core.services.AppServices.repository(context)
        val pet = PetType.CORGI
        check(repo.isCosmeticOwned(CorgiExplorer.PRODUCT))
        val seconds = args.getString("seconds")?.toInt() ?: 60
        require(seconds in 1..60)
        val dir = File(context.filesDir, "phase7").apply { mkdirs() }
        val selected = args.getString("pair")
        val metrics = ExplorerFrameMetrics(dir, seconds, selected)
        var matched = false
        val previous = CorgiExplorer.equipped(pet)
        val growth = PetGrowthStore(context)
        val age = growth.stageOf(pet)
        try {
            repeat(if (seconds == 60) 3 else 1) { run ->
                for (stage in PetStage.entries) for (look in listOf(run == 1, run != 1)) {
                    val key = "${run+1},$stage,$look"
                    if (selected != null && selected != key.replace(',', '-')) continue
                    matched = true
                    check(growth.debugSetStage(pet, stage))
                    repo.equipLook(pet, com.pixelpals.app.core.visuals.PetLook.EXPLORER, look)
                    lateinit var desktop: PetView
                    try {
                        ActivityScenario.launch(CompanionSettingsActivity::class.java).use { scenario ->
                            lateinit var room: HomeSceneView
                            scenario.onActivity { activity ->
                                activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                                room = HomeSceneView(activity).apply { reviewSeed = 42; reviewHour = 14 }
                                activity.setContentView(InvitationRoom(room) { fail("unexpected care") })
                                PetService.requestPetChange(activity, pet)
                            }
                            withContext(Dispatchers.Main) {
                                try {
                                    await("$key hidden") {
                                        windows().singleOrNull()?.let { it.petType == pet && !it.isShown &&
                                            loaded.getBoolean(it) && !animating.getBoolean(it) } == true && PetService.isOwnAppForeground
                                    }
                                    desktop = windows().single()
                                    assertEquals(stage, desktop.petStage)
                                    desktop.petStatus = TestPetBridge(context, pet).petStatus
                                    room.invitationStatus = desktop.petStatus
                                    room.loadPet(pet, stage)
                                    await("focus") { room.isShown && room.hasWindowFocus() }
                                    room.resume()
                                    assertEquals(look, room.explorerPortrait != null)
                                    metrics.measure(room, "$key,home") { room.hasWindowFocus() && !desktop.isShown }
                                } finally {
                                    room.pause()
                                    room.releasePet()
                                }
                            }
                        }
                        withContext(Dispatchers.Main) {
                            await("$key visible") { !PetService.isOwnAppForeground && desktop.isShown && animating.getBoolean(desktop) }
                            check((desktop.layoutParams as WindowManager.LayoutParams).type == WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY)
                            val actor = desktop.awaitInstinctActor()
                            val sheet = BaseBehavior::class.java.getDeclaredField("spriteSheetBitmap").apply { isAccessible = true }
                            assertNotNull(sheet.get(actor))
                            val dressed = BaseBehavior::class.java.getDeclaredField("lookCells").apply { isAccessible = true }
                            assertEquals(look, dressed.get(actor) != null)
                            if (look) assertSame(withContext(Dispatchers.IO) {
                                requireNotNull(CorgiExplorer.motion(context.assets, stage)).first()
                            }, sheet.get(actor))
                            metrics.measure(desktop, "$key,desktop") {
                                !PetService.isOwnAppForeground && animating.getBoolean(desktop) && clouds().isEmpty()
                            }
                            if (seconds < 60) {
                                captureArt(desktop, "launcher-$stage-$look")
                                exerciseCloud(desktop)
                                touch(clouds().single(), MotionEvent.ACTION_OUTSIDE)
                                await("dismiss") { clouds().isEmpty() }
                            }
                        }
                    } finally {
                        withContext(Dispatchers.Main) {
                            PetService.stopPet(context)
                            await("$key stopped") { !PetService.isRunning && windows().isEmpty() && clouds().isEmpty() }
                        }
                    }
                }
            }
            check(matched)
        } finally {
            growth.debugSetStage(pet, age)
            repo.equipLook(pet, com.pixelpals.app.core.visuals.PetLook.EXPLORER, previous)
        }
    }

    @Test fun rosterWindowsAndProcessCost(): Unit = runBlocking {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue(context.packageName == args.getString("disposablePackage"))
        check(context.packageName.startsWith("com.pixelpals.app.backupqa") && !PetService.isRunning)
        check(Settings.canDrawOverlays(context))
        val out = File(context.cacheDir, "roster-windows.csv")
        out.writeText("pet,stage,host,wall_ms,cpu_ms,draws,pss_kib,native_kib,windows,clouds\n")
        val only = args.getString("onlyCase")
        val cases = PetStage.entries.flatMap { stage -> PetType.entries.map { it to stage } }
            .filter { (pet, stage) -> only == null || "$pet,$stage" == only }
        check(cases.isNotEmpty())
        val prefs = CompanionPreferences(context)
        prefs.reducedMotion = false
        prefs.restSchedule = prefs.restSchedule.copy(enabled = false, followDoNotDisturb = false)
        for ((pet, stage) in cases) {
            val label = "$pet,$stage"
            check(PetGrowthStore(context).debugSetStage(pet, stage))
            lateinit var desktop: PetView
            suspend fun measure(host: String, view: View) {
                val overlay = view === desktop
                var draws = 0
                val counter = android.view.ViewTreeObserver.OnDrawListener { draws++ }
                val observer = view.viewTreeObserver
                observer.addOnDrawListener(counter)
                val wall = SystemClock.elapsedRealtime()
                val cpu = Process.getElapsedCpuTime()
                try {
                    repeat(6) {
                        delay(250)
                        check(view.isShown && animating.getBoolean(desktop) == overlay) { "$label $host visibility" }
                        check(desktop.isShown == overlay && clouds().isEmpty())
                    }
                    val elapsed = SystemClock.elapsedRealtime() - wall
                    val used = Process.getElapsedCpuTime() - cpu
                    val pss = Debug.getPss()
                    val native = Debug.getNativeHeapAllocatedSize() / 1024
                    check(draws > 0) { "$label $host stopped" }
                    check(windows().single() === desktop)
                    out.appendText("$label,$host,$elapsed,$used,$draws,$pss,$native,1,0\n")
                    if (args.getString("captureArt") == "true") captureArt(view, "art-$pet-$stage-$host")
                } finally {
                    if (observer.isAlive) observer.removeOnDrawListener(counter)
                }
            }
            try {
                ActivityScenario.launch(CompanionSettingsActivity::class.java).use { scenario ->
                    lateinit var room: HomeSceneView
                    scenario.onActivity { activity ->
                        room = HomeSceneView(activity)
                        activity.setContentView(InvitationRoom(room) { fail("$label unexpected care") })
                        PetService.requestPetChange(activity, pet)
                    }
                    withContext(Dispatchers.Main) {
                        try {
                            await("$label hidden") {
                                windows().singleOrNull()?.let { it.petType == pet && !it.isShown &&
                                    !animating.getBoolean(it) && loaded.getBoolean(it) } == true && PetService.isOwnAppForeground
                            }
                            desktop = windows().single()
                            assertEquals(stage, desktop.petStage)
                            desktop.petStatus = TestPetBridge(context, pet).petStatus
                            room.invitationStatus = desktop.petStatus
                            room.loadPet(pet, stage)
                            await("$label focus") { room.isShown && room.hasWindowFocus() }
                            measure("room", room)
                        } finally {
                            room.pause()
                            room.releasePet()
                        }
                    }
                }
                withContext(Dispatchers.Main) {
                    await("$label visible") { !PetService.isOwnAppForeground && desktop.isShown && animating.getBoolean(desktop) }
                    check((desktop.layoutParams as WindowManager.LayoutParams).type == WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY)
                    measure("desktop", desktop)
                    check(desktop.performClick())
                    await("$label cloud") { clouds().singleOrNull()?.isShown == true }
                    touch(clouds().single(), MotionEvent.ACTION_OUTSIDE)
                    await("$label outside") { clouds().isEmpty() && desktop.isCareCloudOpen?.invoke() == false }
                    check(desktop.performClick())
                    await("$label second cloud") { clouds().singleOrNull()?.isShown == true }
                }
            } finally {
                withContext(Dispatchers.Main) {
                    PetService.stopPet(context)
                    await("$label stopped") { !PetService.isRunning && windows().isEmpty() && clouds().isEmpty() }
                }
            }
            out.appendText("$label,stopped,,,,,,0,0\n")
        }
    }

    @Test fun instinctsOnLauncher(): Unit =
        verifyLauncher(listOf(PetType.MOKI, PetType.TARO, PetType.PATITO))

    @Test fun flyersOnLauncher(): Unit =
        verifyLauncher(listOf(PetType.BLOOP, PetType.ANGEL, PetType.DIABLILLO))

    @Test fun fourthGroupOnLauncher(): Unit =
        verifyLauncher(listOf(PetType.YUKI, PetType.MENTA, PetType.TELA))

    private fun PetView.pauseGesture(): PauseGesture? =
        (behavior.get(this) as? BaseBehavior)?.pauseRoutine?.gesture

    private fun verifyLauncher(group: List<PetType>): Unit = runBlocking {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue(context.packageName == args.getString("disposablePackage"))
        check(context.packageName.startsWith("com.pixelpals.app.backupqa") && !PetService.isRunning)
        check(Settings.canDrawOverlays(context))
        val prefs = CompanionPreferences(context)
        prefs.reducedMotion = false
        prefs.restSchedule = prefs.restSchedule.copy(enabled = false, followDoNotDisturb = false)
        val store = context.getSharedPreferences("pixelpals_companion", Context.MODE_PRIVATE)
        val out = File(context.cacheDir, "instinct-launcher.csv")
        out.writeText("pet,stage,host,latency_ms,cpu_ms,pss_kib,native_kib\n")
        val onlyCase: String? = args.getString("onlyCase")
        require(onlyCase == null || group.any { pet -> PetStage.entries.any { "$pet,$it" == onlyCase } })
        for (stage in PetStage.entries) for (pet in group) {
            val label = "$pet,$stage"
            if (onlyCase != null && onlyCase != label) continue
            // Start each age with the same completed chapter, even when retrying a single case.
            val key: String = InstinctStory.keyFor(pet)
            store.edit().putString(key, "DISCOVERY:${System.currentTimeMillis() - 3_600_000L}").apply()
            check(PetGrowthStore(context).debugSetStage(pet, stage))
            lateinit var desktop: PetView
            fun seed(origin: CareSceneOrigin, action: CareSceneAction) {
                // Start after the cross-host 45s grace period. Both rendering clocks run in real time.
                CompanionResponses(store, pet) { System.currentTimeMillis() - 65_000L }
                    .remember(origin, action, false)
            }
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
                                    } == true && PetService.isOwnAppForeground && clouds().isEmpty()
                                }
                                val view = windows().single()
                                if (pass == 1) desktop = view else assertSame(desktop, view)
                                assertEquals(stage, desktop.petStage)
                                assertEquals(false, desktop.isCareCloudOpen?.invoke())
                                await("status") { loaded.getBoolean(view) }
                                // Hold the health variables constant across all ages and hosts.
                                desktop.petStatus = TestPetBridge(context, pet).petStatus
                                scene.invitationStatus = desktop.petStatus
                                scene.loadPet(pet, stage)
                                await("$label room focus") { scene.isShown && scene.hasWindowFocus() }
                                if (pass == 1) seed(CareSceneOrigin.ROOM, CareSceneAction.PET)
                                else {
                                    observe(out, label, "room") {
                                        if (PauseGesture.supports(pet)) {
                                            val gesture = scene.instinct?.gesture
                                            gesture?.responding == true && gesture.accent?.kind == PauseAccent.Kind.PLAY
                                        } else scene.instinct?.expression?.effect?.emotion == CompanionEmotion.EXCITED
                                    }
                                    assertFalse(desktop.isShown)
                                    assertNull(desktop.instinctExpression)
                                    assertNull(desktop.pauseGesture())
                                    assertNull(prefs.emotions(pet).snapshot(System.currentTimeMillis()))
                                    await("$label play") { scene.instinct?.chapter != null }
                                    assertEquals(label, com.pixelpals.app.core.motion.InstinctChapter.SHARED_PRACTICE,
                                        scene.instinct?.chapter)
                                    assertEquals(0L, scene.quietFrameDelayMs())
                                    await("$label finish", 45_000L) { scene.instinct?.active == false }
                                    assertEquals(label, "SHARED_PRACTICE", store.getString(key, null)?.substringBefore(':'))
                                }
                            } finally {
                                scene.pause()
                                scene.releasePet()
                            }
                        }
                    }
                    withContext(Dispatchers.Main) {
                        val shown = await("$label launcher") {
                            !PetService.isOwnAppForeground && desktop.isShown && animating.getBoolean(desktop)
                        }
                        assertSame(desktop, windows().single())
                        assertEquals(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                            (desktop.layoutParams as WindowManager.LayoutParams).type)
                        if (pass == 1) {
                            out.appendText("$label,visible,$shown,,,\n")
                            observe(out, label, "desktop") {
                                if (PauseGesture.supports(pet)) {
                                    val gesture = desktop.pauseGesture()
                                    gesture?.responding == true && gesture.accent?.kind == PauseAccent.Kind.NESTLE
                                } else desktop.instinctExpression?.effect?.emotion == CompanionEmotion.CLOSE
                            }
                            assertNull(prefs.emotions(pet).snapshot(System.currentTimeMillis()))
                            delay(650)
                            exerciseCloud(desktop)
                            assertNull(desktop.pauseGesture())
                            seed(CareSceneOrigin.OVERLAY, CareSceneAction.PLAY)
                        } else {
                            repeat(24) {
                                delay(100)
                                assertTrue(desktop.isShown && clouds().isEmpty())
                                assertNull(desktop.instinctExpression)
                                assertNull(desktop.pauseGesture())
                            }
                            assertTrue(desktop.performClick())
                            await("$label stop with cloud") { clouds().singleOrNull()?.isShown == true }
                        }
                    }
                }
            } finally {
                withContext(Dispatchers.Main) {
                    PetService.stopPet(context)
                    await("$label stopped") { !PetService.isRunning && windows().isEmpty() && clouds().isEmpty() }
                }
            }
            out.appendText("$label,clean,0,,,\n")
        }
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
