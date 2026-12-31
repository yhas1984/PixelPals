package com.pixelpals.app.feature.store

import android.animation.ValueAnimator
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import android.os.Debug
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.view.FrameMetrics
import android.view.View
import android.view.ViewTreeObserver
import android.view.Window
import android.view.animation.LinearInterpolator
import android.view.inspector.WindowInspector
import android.widget.Button
import android.widget.ImageView
import androidx.core.view.descendants
import androidx.core.widget.NestedScrollView
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.google.android.material.tabs.TabLayout
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.action.ViewActions.swipeLeft
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import com.pixelpals.app.MainActivity
import com.pixelpals.app.R
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.services.AppServices
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.core.visuals.CorgiExplorer
import com.pixelpals.app.core.visuals.PetMotionAtlas
import com.pixelpals.app.core.visuals.PetStageVisuals
import com.pixelpals.app.data.prefs.PetGrowthStore
import com.pixelpals.app.data.prefs.SelectedPetStore
import com.pixelpals.app.feature.home.CompanionPreferences
import com.pixelpals.app.feature.home.DecorationCatalog
import com.pixelpals.app.feature.home.HomeSceneView
import com.pixelpals.app.feature.home.StoreRoomResources
import com.pixelpals.app.feature.home.StoreRoomArt
import com.pixelpals.app.feature.home.HomeEnvironment
import com.pixelpals.app.feature.home.StoreDecorationStage
import com.pixelpals.app.navigation.PixelPalsDestination
import com.pixelpals.app.navigation.StoreSection
import java.io.File
import java.lang.ref.WeakReference
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

/** In-process timings on the isolated store build. No live billing. */
@SdkSuppress(minSdkVersion = 31)
class StoreJourneyBenchmarkTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val device by lazy { UiDevice.getInstance(instrumentation) }
    private val samples = mutableListOf<Long>()
    private val firstFrames = mutableListOf<LongArray>()
    private var profileTabs = false
    private val phases = intArrayOf(
        FrameMetrics.TOTAL_DURATION, FrameMetrics.DEADLINE, FrameMetrics.UNKNOWN_DELAY_DURATION,
        FrameMetrics.INPUT_HANDLING_DURATION, FrameMetrics.ANIMATION_DURATION,
        FrameMetrics.LAYOUT_MEASURE_DURATION, FrameMetrics.DRAW_DURATION,
        FrameMetrics.SYNC_DURATION, FrameMetrics.COMMAND_ISSUE_DURATION,
        FrameMetrics.SWAP_BUFFERS_DURATION, FrameMetrics.GPU_DURATION,
    )
    private var late = 0
    private var missed = 0
    private var capturing = false
    private var lastVsync = Long.MIN_VALUE
    private val monitor = Window.OnFrameMetricsAvailableListener { _, metrics, dropped ->
        val vsync = metrics.getMetric(FrameMetrics.INTENDED_VSYNC_TIMESTAMP)
        if (capturing && vsync != lastVsync) {
            lastVsync = vsync
            val ns = metrics.getMetric(FrameMetrics.TOTAL_DURATION)
            if (ns > 0) {
                samples.add(ns)
                if (profileTabs && firstFrames.size < 3) {
                    firstFrames.add(LongArray(phases.size) { metrics.getMetric(phases[it]) })
                }
                if (ns > metrics.getMetric(FrameMetrics.DEADLINE)) late++
            }
            missed += dropped
        }
    }
    private val worker = HandlerThread("StoreMetrics")
    private lateinit var listener: Handler
    private lateinit var screen: ActivityScenario<MainActivity>

    @Test fun openRoomDirectly() = measureEntry(StoreSection.DECORATIONS)

    @Test fun switchStoreTabs() = measureEntry(StoreSection.COSMETICS)

    @Test fun roomFallbackAppearsOnlyAfterAnUnsuccessfulLoad() {
        instrumentation.runOnMainSync {
            val stage = StoreDecorationStage(context)
            stage.layout(0, 0, 320, 240)
            val room = StoreRoomArt(PetType.CORGI, PetStage.BABY, HomeEnvironment.COZY)
            val bed = requireNotNull(DecorationCatalog.find("linen_bed"))
            fun frame(): Bitmap = Bitmap.createBitmap(320, 240, Bitmap.Config.ARGB_8888).also {
                stage.draw(Canvas(it))
            }
            val empty = frame()
            stage.bind(room.copy(loading = true), bed, null, true)
            assertTrue(empty.sameAs(frame()))
            stage.bind(room, bed, null, true)
            assertFalse(empty.sameAs(frame()))
            stage.clearArtwork()
            assertTrue(empty.sameAs(frame()))
        }
    }

    @Test fun rapidTapsReleaseHiddenPagesAndStillAllowSwiping() {
        assumeTrue(context.packageName == "com.pixelpals.app.debug.backupqarewards")
        CompanionPreferences(context).hasSeenIntroduction = true
        SelectedPetStore(context).save(PetType.CORGI)
        val intent = MainActivity.createIntent(context, PixelPalsDestination.STORE, StoreSection.COSMETICS)
        ActivityScenario.launch<MainActivity>(intent).use {
            screen = it
            await("extras") { a -> isReady(a, StoreSection.COSMETICS) }
            committed(StoreSection.DECORATIONS)
            committed(StoreSection.COINS)
            committed(StoreSection.COSMETICS)
            await("release inactive tabs") { a ->
                val pages = a.store().childFragmentManager.fragments.filter { page -> page.view != null }
                pages.size == 1 && pages.single().isResumed && isReady(a, StoreSection.COSMETICS)
            }
            for (section in listOf(StoreSection.COINS, StoreSection.DECORATIONS)) {
                onView(withId(R.id.storePager)).perform(swipeLeft())
                await("swipe to $section") { a ->
                    val pager = a.findViewById<ViewPager2>(R.id.storePager)
                    pager.scrollState == ViewPager2.SCROLL_STATE_IDLE &&
                        a.store().getCurrentSection() == section && isReady(a, section)
                }
            }
        }
    }

    /** Measure actual tab selections, including the pager motion and destination rendering. */
    private fun measureEntry(entry: StoreSection) {
        assumeTrue(context.packageName == "com.pixelpals.app.debug.backupqarewards")
        profileTabs = true
        val pause = InstrumentationRegistry.getArguments().getString("tabPauseMs")?.toLong() ?: 150L
        CompanionPreferences(context).hasSeenIntroduction = true
        SelectedPetStore(context).save(PetType.CORGI)
        assertTrue(PetGrowthStore(context).debugSetStage(PetType.CORGI, PetStage.BABY))
        val intent = MainActivity.createIntent(context, PixelPalsDestination.STORE, entry)
        worker.start()
        listener = Handler(worker.looper)
        try {
            val start = SystemClock.elapsedRealtimeNanos()
            ActivityScenario.launch<MainActivity>(intent).use {
                screen = it
                val opening = committed(entry, start)
                report("entry $entry $opening")
                Thread.sleep(350)
                memory(0)
                if (entry == StoreSection.DECORATIONS) {
                    capture("direct")
                    return@use
                }
                screen.onActivity { a -> a.window.addOnFrameMetricsAvailableListener(monitor, listener) }
                try {
                    val route = listOf(StoreSection.DECORATIONS, StoreSection.COINS, StoreSection.COSMETICS,
                        StoreSection.COINS, StoreSection.DECORATIONS, StoreSection.COSMETICS)
                    repeat(3) { lap ->
                        for ((index, section) in route.withIndex()) {
                            onMonitor {
                                samples.clear()
                                firstFrames.clear()
                                late = 0
                                missed = 0
                                capturing = true
                            }
                            val elapsed = committed(section)
                            Thread.sleep(150)
                            onMonitor { capturing = false }
                            report("switch $lap $index $section $elapsed $late $missed " + samples.joinToString(","))
                            report("phases $lap $index $section " + firstFrames.joinToString(" ") { it.joinToString(",") })
                            if (lap == 0 && index < 3) capture("switch-${section.name.lowercase()}")
                            if (pause > 150) Thread.sleep(pause - 150)
                        }
                        memory(lap + 1)
                    }
                    screen.onActivity { a -> a.navigate(PixelPalsDestination.HOME) }
                    await("home after switching") { it.homeScene()?.isPetLoaded == true }
                } finally {
                    screen.onActivity { a -> a.window.removeOnFrameMetricsAvailableListener(monitor) }
                }
            }
        } finally {
            worker.quitSafely()
        }
    }

    private fun committed(section: StoreSection, start: Long? = null): Long {
        val complete = CountDownLatch(1)
        var elapsed = 0L
        screen.onActivity { a ->
            val pager = a.findViewById<ViewPager2>(R.id.storePager)
            val tabs = a.findViewById<TabLayout>(R.id.storeTabs)
            val from = start ?: SystemClock.elapsedRealtimeNanos()
            pager.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
                override fun onPreDraw(): Boolean {
                    if (pager.currentItem != section.pageIndex || pager.scrollState != ViewPager2.SCROLL_STATE_IDLE ||
                        !isReady(a, section)) return true
                    pager.viewTreeObserver.removeOnPreDrawListener(this)
                    pager.viewTreeObserver.registerFrameCommitCallback {
                        elapsed = (SystemClock.elapsedRealtimeNanos() - from) / 1_000_000L
                        complete.countDown()
                    }
                    return true
                }
            })
            if (start == null) requireNotNull(tabs.getTabAt(section.pageIndex)).select()
            else pager.invalidate()
        }
        assertTrue("No complete frame for $section", complete.await(8, TimeUnit.SECONDS))
        return elapsed
    }

    private fun isReady(a: MainActivity, section: StoreSection): Boolean {
        val page = a.store().childFragmentManager.fragments.firstOrNull { it.isResumed }?.view ?: return false
        if (!page.isShown || page.width == 0) return false
        return when (section) {
            StoreSection.COSMETICS -> page.findViewById<ImageView>(R.id.lookIcon)?.drawable != null &&
                page.findViewById<Button>(R.id.openExplorer)?.isShown == true
            StoreSection.COINS -> page.findViewById<android.widget.TextView>(R.id.dailyProgressLabel)
                ?.let { it.isShown && it.text.contains("58") } == true
            StoreSection.DECORATIONS -> {
                val list = page.findViewById<RecyclerView>(R.id.decorList) ?: return false
                val scene = list.findViewById<StoreDecorationStage>(R.id.decorScene) ?: return false
                scene.room?.portrait != null && scene.room?.backdrop != null && scene.hasSprite &&
                    list.childCount >= 2 && !list.hasPendingAdapterUpdates() &&
                    (1 until list.childCount).all { list.getChildAt(it).findViewById<StoreDecorationStage>(R.id.decorThumb).hasSprite }
            }
        }
    }

    @Test fun portraitCosts() = runBlocking {
        assumeTrue(context.packageName == "com.pixelpals.app.debug.backupqarewards")
        for (stage in PetStage.entries) for (pet in PetType.entries) {
            val look = requireNotNull(PetLook.forPet(pet))
            val start = SystemClock.elapsedRealtimeNanos()
            val dressed = look.showcasePortrait(context, stage)
            val middle = SystemClock.elapsedRealtimeNanos()
            val plain = renderExtraPose(context, pet, stage)
            val end = SystemClock.elapsedRealtimeNanos()
            val reused = renderExtraPose(context, pet, stage)
            val warm = SystemClock.elapsedRealtimeNanos()
            assertTrue(reused === plain)
            assertNotNull(dressed)
            report("portrait $pet $stage ${(middle-start)/1000} ${(end-middle)/1000} " +
                "${plain.width}x${plain.height} ${plain.allocationByteCount} ${dressed?.allocationByteCount} ${(warm-end)/1000}")
        }
    }

    @Test fun basePortraitMatchesFullIdlePose() = runBlocking {
        assumeTrue(context.packageName == "com.pixelpals.app.debug.backupqarewards")
        for (stage in PetStage.entries) for (pet in PetType.entries) {
            check(PetLook.forPet(pet)?.equipped() != true)
            val expected = com.pixelpals.app.feature.home.HomeLocomotion.load(context, pet, stage).extraPose()
            val thumbnail = renderExtraPose(context, pet, stage)
            assertTrue("$pet $stage", expected.sameAs(thumbnail))
            report("identical $pet $stage")
        }
    }

    @Test fun corgiPreviewOnlyLoadsDisplayedFrames() {
        assumeTrue(context.packageName == "com.pixelpals.app.debug.backupqarewards")
        val assets = context.assets
        val used = mutableSetOf(0)
        repeat(640) { ms ->
            used.add(com.pixelpals.app.core.motion.CorgiGait.frameAt(ms * .44f, 640f))
            used.add(com.pixelpals.app.core.motion.CorgiTurnMotion.poseAt(ms / 1000f).frame)
        }
        assertEquals(used.sorted(), CorgiExplorer.previewFrames)
        for (stage in PetStage.entries) {
            val dressed = requireNotNull(CorgiExplorer.preview(assets, stage, true))
            val plain = requireNotNull(CorgiExplorer.preview(assets, stage, false))
            val full = requireNotNull(CorgiExplorer.motion(assets, stage))
            val folder = PetStageVisuals.assetFolder(PetType.CORGI, stage)
            val base = requireNotNull(PetMotionAtlas.decode(assets, "$folder/corgi_motion_v2.png"))
            assertEquals(used.size, dressed.size)
            assertEquals(used.size, plain.size)
            used.forEach { index ->
                val slot = CorgiExplorer.previewIndex(index)
                val reference = android.graphics.Bitmap.createBitmap(
                    base, index % 4 * 256, index / 4 * 256, 256, 256)
                assertTrue("$stage plain $index", plain[slot].sameAs(reference))
                assertTrue("$stage dressed $index", dressed[slot].sameAs(full[index]))
            }
            report("corgi $stage ${base.allocationByteCount} ${full.sumOf { it.allocationByteCount }} " +
                "${plain.sumOf { it.allocationByteCount }} ${dressed.sumOf { it.allocationByteCount }}")
        }
    }

    @Test fun decorationImagesSurviveRecyclingWithoutDuplicatingOrMixingPets() = runBlocking {
        assumeTrue(context.packageName == "com.pixelpals.app.debug.backupqarewards")
        withContext(Dispatchers.Main) {
            val images = StoreRoomResources(context, this)
            val pet = PetType.CORGI
            val bed = "linen_bed"
            val card = async(start = CoroutineStart.UNDISPATCHED) { images.sprite(pet, bed) }
            val dialog = async(start = CoroutineStart.UNDISPATCHED) { images.sprite(pet, bed) }
            card.cancel()
            val first = requireNotNull(dialog.await())
            assertSame(first, images.sprite(pet, bed))
            assertEquals(1, images.thumbnails.putCount())
            val catalogue = DecorationCatalog.all.associate { it.id to requireNotNull(images.sprite(pet, it.id)) }
            for (item in DecorationCatalog.all.asReversed()) {
                assertSame(item.id, catalogue.getValue(item.id), images.sprite(pet, item.id))
            }
            assertEquals(catalogue.size, images.thumbnails.putCount())
            assertEquals(0, images.thumbnails.evictionCount())
            val other = requireNotNull(images.sprite(PetType.GINGER, bed))
            assertNotSame(first, other)
            assertFalse(first.isRecycled)
            assertTrue(images.thumbnails.size() <= images.thumbnails.maxSize())
        }
    }

    /** Measure both scroll directions over the full catalogue, including the first cold pass. */
    @Test fun decorationTours() {
        assumeTrue(context.packageName == "com.pixelpals.app.debug.backupqarewards")
        val pet = PetType.CORGI
        CompanionPreferences(context).hasSeenIntroduction = true
        SelectedPetStore(context).save(pet)
        assertTrue(PetGrowthStore(context).debugSetStage(pet, PetStage.BABY))
        val intent = MainActivity.createIntent(context, PixelPalsDestination.STORE, StoreSection.DECORATIONS)
        worker.start()
        listener = Handler(worker.looper)
        try {
            ActivityScenario.launch<MainActivity>(intent).use {
                screen = it
                await("room") { a ->
                    val list = a.findViewById<RecyclerView>(R.id.decorList) ?: return@await false
                    val scene = list.findViewById<com.pixelpals.app.feature.home.StoreDecorationStage>(R.id.decorScene)
                    scene?.room?.portrait != null && scene.room?.backdrop != null &&
                        list.canScrollVertically(1) && !list.isAnimating && !list.hasPendingAdapterUpdates()
                }
                Thread.sleep(500)
                screen.onActivity { a -> a.window.addOnFrameMetricsAvailableListener(monitor, listener) }
                try {
                    memory(0)
                    for (lap in 1..4) {
                        scroll(StoreSection.DECORATIONS, lap, fullCatalogue = true)
                        memory(lap)
                        screen.onActivity { a ->
                            val cache = requireNotNull(a.store().roomResources).thumbnails
                            report("thumbnails $lap ${cache.size()} ${cache.putCount()} ${cache.evictionCount()}")
                        }
                    }
                    repeat(2) { Runtime.getRuntime().gc(); Thread.sleep(420) }
                    memory(5)
                    if (InstrumentationRegistry.getArguments().getString("storeScreenshots") == "true") {
                        capture("room-top")
                        for (position in listOf(4, 10, 16, 23)) {
                            screen.onActivity { a ->
                                val list = a.findViewById<RecyclerView>(R.id.decorList)
                                (list.layoutManager as androidx.recyclerview.widget.LinearLayoutManager)
                                    .scrollToPositionWithOffset(position, 0)
                            }
                            capture("room-$position")
                        }
                    }
                } finally {
                    screen.onActivity { a -> a.window.removeOnFrameMetricsAvailableListener(monitor) }
                }
            }
        } finally {
            worker.quitSafely()
        }
    }

    @Test fun fiveStoreTours() {
        assumeTrue(context.packageName in listOf("com.pixelpals.app.debug.backupqashopbase", "com.pixelpals.app.debug.backupqarewards") ||
            context.packageName == "com.pixelpals.app.backupqaproducts" &&
                context.packageName == InstrumentationRegistry.getArguments().getString("disposablePackage"))
        val wallet = AppServices.repository(context)
        val before = runBlocking { wallet.getCoinBalance(null) }
        CompanionPreferences(context).hasSeenIntroduction = true
        SelectedPetStore(context).save(PetType.CORGI)
        assertTrue(PetGrowthStore(context).debugSetStage(PetType.CORGI, PetStage.BABY))
        worker.start()
        listener = Handler(worker.looper)
        try {
            runBlocking { wallet.grantCoins(null, 194 - before) }
            val intent = MainActivity.createIntent(context, PixelPalsDestination.STORE, StoreSection.COSMETICS)
            repeat(3) { opening ->
                val start = SystemClock.elapsedRealtime()
                ActivityScenario.launch<MainActivity>(intent).use {
                    screen = it
                    await("opening") { activity ->
                        val state = activity.store().getStoreViewModel().uiState.value
                        val button = activity.findViewById<Button>(R.id.openExplorer)
                        !state.isInitialLoading && state.activeOperation == null && state.balance == 194 &&
                            button?.isShown == true && button.isEnabled &&
                            activity.findViewById<ImageView>(R.id.lookIcon)?.drawable != null
                    }
                    report("open $opening ${SystemClock.elapsedRealtime() - start}")
                    await("portrait") { activity ->
                        val list = activity.findViewById<RecyclerView>(R.id.storeList)
                        val rows = (list?.adapter as? CosmeticCatalogAdapter)?.currentList
                        rows?.filterIsInstance<CosmeticCatalogRow.Item>()?.firstOrNull()?.portrait != null
                    }
                    report("ready $opening ${SystemClock.elapsedRealtime() - start}")
                    if (opening == 2) tours()
                }
            }
            assertEquals(194, runBlocking { wallet.getCoinBalance(null) })
        } finally {
            worker.quitSafely()
            runBlocking { wallet.grantCoins(null, before - wallet.getCoinBalance(null)) }
        }
    }

    private fun tours() {
        screen.onActivity { it.window.addOnFrameMetricsAvailableListener(monitor, listener) }
        val rooms = mutableListOf<WeakReference<View>>()
        try {
            memory(0)
            for (lap in 1..5) {
                for (section in StoreSection.entries) {
                    screen.onActivity { it.store().selectSection(section) }
                    await(section.name) { activity ->
                        val store = activity.store()
                        val view = page(store, section) ?: return@await false
                        store.getCurrentSection() == section && view.isShown && view.height > 0 &&
                            (section != StoreSection.COSMETICS || activity.findViewById<Button>(R.id.openExplorer)?.isShown == true)
                    }
                    Thread.sleep(360)
                    if (lap == 1) capture(section.name.lowercase())
                    if (section == StoreSection.COSMETICS) {
                        screen.onActivity { it.findViewById<Button>(R.id.openExplorer).performClick() }
                        await("fitting") {
                            val room = fitting() ?: return@await false
                            if (!room.ready) return@await false
                            rooms.add(WeakReference(room))
                            true
                        }
                        if (lap == 1) capture("fitting")
                        pressBack()
                        await("dismissed") { fitting() == null }
                    }
                    if (section == StoreSection.COINS) {
                        // Only the redesigned version has a separate Buy selector.
                        screen.onActivity { activity ->
                            val id = context.resources.getIdentifier("buyCoins", "id", context.packageName)
                            if (id != 0) activity.findViewById<Button>(id).performClick()
                        }
                        await("price list") { it.findViewById<RecyclerView>(R.id.coinList)?.childCount == 4 }
                        if (lap == 1) capture("buy")
                    }
                    scroll(section, lap)
                }
                memory(lap)
            }
            Runtime.getRuntime().gc()
            Thread.sleep(420)
            Runtime.getRuntime().gc()
            Thread.sleep(420)
            report("retained ${rooms.count { it.get() != null }} of ${rooms.size}")
            memory(6)
            if (InstrumentationRegistry.getArguments().getString("storeRetention") == "true") {
                measureStoreExit()
            }
        } finally {
            screen.onActivity { it.window.removeOnFrameMetricsAvailableListener(monitor) }
        }
    }

    /** Compare the same activity, including a real return from Home, without retaining its old views. */
    private fun measureStoreExit() {
        val roots = mutableListOf<WeakReference<View>>()
        var resources: WeakReference<Any>? = null
        screen.onActivity { activity ->
            val store = activity.store()
            resources = WeakReference(requireNotNull(store.roomResources))
            for (page in store.childFragmentManager.fragments) {
                val root = page.view as? android.view.ViewGroup ?: continue
                report("page ${page.javaClass.simpleName} ${root.descendants.count()} ${page.isResumed}")
                roots.add(WeakReference(root))
            }
            activity.navigate(PixelPalsDestination.HOME)
        }
        await("home") { it.homeScene()?.isPetLoaded == true }
        Thread.sleep(2100)
        memory(7)
        repeat(2) { Runtime.getRuntime().gc(); Thread.sleep(420) }
        report("hidden ${roots.count { it.get() != null }} of ${roots.size}")
        report("resourcesHeld ${resources?.get() != null}")
        assertNull("Room resources retained after closing the store", resources?.get())
        assertTrue("Store tabs retained after closing the store", roots.none { it.get() != null })
        memory(8)
        screen.onActivity { it.navigate(PixelPalsDestination.STORE) }
        await("restored furniture") {
            val list = it.findViewById<RecyclerView>(R.id.decorList)
            it.store().getCurrentSection() == StoreSection.DECORATIONS && list?.isShown == true &&
                list.findViewById<com.pixelpals.app.feature.home.StoreDecorationStage>(R.id.decorScene)
                    ?.room?.portrait != null
        }
        screen.onActivity { it.store().selectSection(StoreSection.COSMETICS) }
        await("return to Extras") { it.findViewById<View>(R.id.openExplorer)?.isShown == true }
        Thread.sleep(800)
        repeat(2) { Runtime.getRuntime().gc(); Thread.sleep(420) }
        memory(9)
        screen.onActivity { assertFalse(requireNotNull(it.homeScene()).isPetLoaded) }
        val returning = SystemClock.elapsedRealtime()
        screen.onActivity { it.navigate(PixelPalsDestination.HOME) }
        await("home reloaded") { it.homeScene()?.let { room ->
            room.isPetLoaded && room.isShown && room.pet == PetType.CORGI
        } == true }
        report("reloaded ${SystemClock.elapsedRealtime() - returning}")
        screen.onActivity { it.navigate(PixelPalsDestination.STORE) }
        await("Extras after Home") { it.findViewById<View>(R.id.openExplorer)?.isShown == true }
        screen.onActivity { it.navigate(PixelPalsDestination.HOME) }
        Thread.sleep(1100)
        screen.onActivity { assertTrue(requireNotNull(it.homeScene()).isPetLoaded) }
    }

    private fun MainActivity.homeScene(): HomeSceneView? {
        val home = supportFragmentManager.findFragmentByTag(PixelPalsDestination.HOME.fragmentTag)
        return (home?.view as? android.view.ViewGroup)?.descendants?.filterIsInstance<HomeSceneView>()?.firstOrNull()
    }

    private fun fitting() = WindowInspector.getGlobalWindowViews().filterIsInstance<android.view.ViewGroup>()
        .flatMap { it.descendants.filterIsInstance<LookFittingRoom>().toList() }.firstOrNull { it.isShown }

    private fun capture(name: String) {
        if (InstrumentationRegistry.getArguments().getString("storeScreenshots") != "true") return
        Thread.sleep(450)
        assertEquals(context.packageName, device.currentPackageName)
        val directory = File(context.getExternalFilesDir(null), "benchmark").apply { mkdirs() }
        assertTrue(device.takeScreenshot(File(directory, "$name.png")))
    }

    private fun onMonitor(action: () -> Unit) {
        val done = CountDownLatch(1)
        listener.post { action(); done.countDown() }
        assertTrue(done.await(4, TimeUnit.SECONDS))
    }

    private fun scroll(section: StoreSection, lap: Int, fullCatalogue: Boolean = false) {
        onMonitor {
            samples.clear()
            late = 0
            missed = 0
            capturing = true
        }
        val finished = CountDownLatch(1)
        var range = 0
        var reachedEnd = false
        screen.onActivity { activity ->
            val list = requireNotNull(page(activity.store(), section))
            var previous = 0
            val distance = ((if (fullCatalogue) 3000 else 560) * list.resources.displayMetrics.density).toInt()
            ValueAnimator.ofInt(0, distance, 0).apply {
                duration = if (fullCatalogue) 3_600 else 1_000
                interpolator = LinearInterpolator()
                addUpdateListener {
                    val offset = it.animatedValue as Int
                    list.scrollBy(0, offset - previous)
                    previous = offset
                    if (list.canScrollVertically(-1)) range++
                    if (fullCatalogue && !list.canScrollVertically(1)) reachedEnd = true
                }
                addListener(object : android.animation.AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: android.animation.Animator) { finished.countDown() }
                })
                start()
            }
        }
        assertTrue(finished.await(5, TimeUnit.SECONDS))
        Thread.sleep(110)
        onMonitor { capturing = false }
        if (fullCatalogue) {
            assertTrue("Scroll did not reach the last card", reachedEnd && range > 0)
            screen.onActivity { assertFalse(it.findViewById<View>(R.id.decorList).canScrollVertically(-1)) }
        }
        report("frames $lap ${section.name} $range $late $missed " + samples.joinToString(","))
    }

    private fun memory(lap: Int) {
        val info = Debug.MemoryInfo().apply { Debug.getMemoryInfo(this) }
        report("memory $lap ${info.totalPss} ${info.getMemoryStat("summary.native-heap")} " +
            "${info.getMemoryStat("summary.graphics")} ${info.getMemoryStat("summary.java-heap")}")
    }

    private fun page(store: StoreFragment, section: StoreSection): View? {
        val root = store.childFragmentManager.fragments.firstOrNull { it.isResumed }?.view as? android.view.ViewGroup
            ?: return null
        if (section == StoreSection.COSMETICS) return root.findViewById(R.id.storeList)
        return if (root is NestedScrollView) root else root.descendants.firstOrNull { it is NestedScrollView || it is RecyclerView }
    }

    private fun MainActivity.store() = supportFragmentManager
        .findFragmentByTag(PixelPalsDestination.STORE.fragmentTag) as StoreFragment

    private fun await(label: String, condition: (MainActivity) -> Boolean) {
        repeat(340) {
            var ready = false
            screen.onActivity { ready = condition(it) }
            if (ready) return
            Thread.sleep(32)
        }
        fail("Timeout waiting for $label")
    }

    private fun report(metric: String) {
        instrumentation.sendStatus(2, Bundle().apply { putString("storeMetric", metric) })
    }
}
