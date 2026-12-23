package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.BatteryManager
import android.os.Debug
import android.os.Process
import android.os.SystemClock
import android.view.WindowManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.PetView
import com.pixelpals.app.core.domain.PetState
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.database.CompanionHomeEntity
import com.pixelpals.app.database.HomeDecorationEntity
import com.pixelpals.app.feature.overlay.behavior.BaseBehavior
import com.pixelpals.app.feature.overlay.behavior.GingerBehavior
import com.pixelpals.app.status.CareAction
import com.pixelpals.app.status.PetMood
import com.pixelpals.app.status.PetStatusSnapshot
import java.io.File
import java.lang.ref.WeakReference
import java.lang.reflect.Field
import java.lang.reflect.Method
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Accelerate visible time by default. Pass -e paced true to draw every frame at 20 Hz. */
@RunWith(AndroidJUnit4::class)
class CompanionEnduranceTest {
    private val context = IsolatedHomeContext(InstrumentationRegistry.getInstrumentation().targetContext)
    private val report = File(context.cacheDir, "companion-endurance.csv")
    private val paced: Boolean = InstrumentationRegistry.getArguments().getString("paced") == "true"
    private val profiling = InstrumentationRegistry.getArguments().getString("profileLoops") == "true"
    private val roomHour = InstrumentationRegistry.getArguments().getString("roomHour")?.toInt()
        ?.also { require(it in 0..23) }
    private val battery: BatteryManager = context.getSystemService(BatteryManager::class.java)
    private fun field(name: String): Field = PetView::class.java.getDeclaredField(name).apply { isAccessible = true }
    private val update: Method = PetView::class.java.getDeclaredMethod("update", Float::class.javaPrimitiveType)
        .apply { isAccessible = true }
    private val activeSeconds: Field = field("activeSecondsAccumulator")
    private val statusLoaded: Field = field("statusLoaded")

    @After fun cleanup(): Unit = context.clearPreferences()

    @Test fun bothSurfacesKeepCycling(): Unit = runBlocking {
        CompanionPreferences(context).apply {
            reducedMotion = false
            restSchedule = restSchedule.copy(enabled = false, followDoNotDisturb = false)
        }
        report.writeText("pet,minute,wall_ms,cpu_ms,pss_kib,java_kib,native_kib,charge_uah,level,room_finishes,desktop_finishes\n")
        if (profiling) File(context.cacheDir, "companion-profile.csv").writeText("pet,phase,thread_cpu_ms,calls\n")
        val pets = listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI)
        val reverse = InstrumentationRegistry.getArguments().getString("reverse") == "true"
        for (pet in if (reverse) pets.reversed() else pets) {
            withContext(Dispatchers.Main) { exercise(pet, ::measure) }
        }
    }

    /** Reverse the load order to separate cold process costs from species-specific costs. */
    @Test fun repeatedLoadsReleaseBothViews(): Unit = runBlocking {
        CompanionPreferences(context).apply {
            reducedMotion = false
            restSchedule = restSchedule.copy(enabled = false, followDoNotDisturb = false)
        }
        val pets = listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI)
        val rooms = mutableListOf<WeakReference<HomeSceneView>>()
        val overlays = mutableListOf<WeakReference<PetView>>()
        val file = File(context.cacheDir, "companion-reloads.csv")
        file.writeText("round,pet,loaded_pss_kib,released_pss_kib,java_kib,native_kib,rooms_alive,overlays_alive\n")
        repeat(8) { round ->
            for (pet in if (round % 2 == 0) pets else pets.reversed()) {
                var loaded = 0L
                withContext(Dispatchers.Main) {
                    exercise(pet) { _, scene, view, canvas ->
                        rooms.add(WeakReference(scene))
                        overlays.add(WeakReference(view))
                        repeat(40) {
                            scene.advanceScene(50)
                            update.invoke(view, .05f)
                            scene.draw(canvas)
                            view.draw(canvas)
                        }
                        loaded = Debug.getPss()
                    }
                }
                // Allow async artwork loads and callbacks to drain before checking reachability.
                delay(150)
                System.gc()
                System.runFinalization()
                delay(100)
                val runtime = Runtime.getRuntime()
                file.appendText(listOf(round + 1, pet, loaded, Debug.getPss(),
                    (runtime.totalMemory() - runtime.freeMemory()) / 1024,
                    Debug.getNativeHeapAllocatedSize() / 1024, rooms.count { it.get() != null },
                    overlays.count { it.get() != null }).joinToString(",") + "\n")
            }
        }
        // A single GC request is advisory. Retry before reporting retained views.
        withTimeout(5_000) {
            while (rooms.any { it.get() != null } || overlays.any { it.get() != null }) {
                delay(200)
                System.gc()
            }
        }
    }

    private suspend fun exercise(
        pet: PetType,
        run: suspend (PetType, HomeSceneView, PetView, Canvas) -> Unit,
    ) {
        val scene = HomeSceneView(context)
        val view = PetView(context, 1080, 2400, 288, pet)
        val bitmap: Bitmap = Bitmap.createBitmap(1000, 760, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        try {
            val status = PetStatusSnapshot(pet.name.lowercase(), 91, 75, 74, 80, 35, PetMood.HAPPY, 1, 10, CareAction.PLAY, 1)
            val home = CompanionHomeEntity(status.petId, desktopObject = "fern")
            scene.layout(0, 0, 1000, 760)
            scene.reviewHour = roomHour
            scene.onInvitation = {}
            scene.loadPet(pet, view.petStage)
            scene.home = home
            scene.placements = listOf(HomeDecorationEntity(status.petId, "fern", 4, 2))
            scene.invitationStatus = status
            scene.setMemoryHistory(pet, emptyList())
            view.layoutParams = WindowManager.LayoutParams().apply {
                width = 360
                height = 360
                x = 340
                y = view.bounds.floor
            }
            view.layout(0, 0, 360, 360)
            view.draw(canvas)
            val behavior = field("behaviorLazy").get(view) as BaseBehavior
            view.setCompanionHome(home, emptyList())
            withTimeout(12_000) {
                while (behavior.bodyLanguage == null || !statusLoaded.getBoolean(view) ||
                    view.discovery?.loaded != true || behavior is GingerBehavior && !behavior.hasBondArtwork) delay(25)
            }
            view.petStatus = status
            view.state = PetState.IDLE
            behavior.reset()
            view.hideBubble()
            field("isAnimating").setBoolean(view, true)
            run(pet, scene, view, canvas)
        } finally {
            scene.releasePet()
            view.pauseAnimation()
            (field("behaviorLazy").get(view) as? BaseBehavior)?.destroy()
            (field("uiScope").get(view) as CoroutineScope).cancel()
            bitmap.recycle()
        }
    }

    private suspend fun measure(pet: PetType, scene: HomeSceneView, view: PetView, canvas: Canvas) {
        val room: DailyRoutine = requireNotNull(scene.routine)
        val desktop: DailyRoutine = requireNotNull(view.routine)
        val start: Long = SystemClock.elapsedRealtime()
        var visibleTime: Long = start
        val invitations = InvitationMemory()
        scene.elapsedRealtime = { visibleTime }
        scene.initiative = CompanionInitiative(pet, invitations, { visibleTime }, { 14 })
        view.initiative = CompanionInitiative(pet, invitations, { visibleTime }, { 14 })
        val cpu: Long = Process.getElapsedCpuTime()
        var roomFinishes: Int = 0
        var desktopFinishes: Int = 0
        var firstHalfRoom: Int = 0
        var firstHalfDesktop: Int = 0
        val minutes: Int = if (paced) 1 else 20
        val profile = if (profiling) LoopProfile(pet, context.cacheDir) else null
        for (minute in 0..minutes) {
            if (minute > 0) repeat(12) {
                // Yield to the UI thread, never convert accelerated time into real rewards.
                activeSeconds.setFloat(view, 0f)
                repeat(100) { frame ->
                    visibleTime += 50L
                    val roomBusy: Boolean = room.busy
                    val desktopBusy: Boolean = desktop.busy
                    val roomClosing: Boolean = !roomBusy && room.blocksAmbient
                    val desktopClosing: Boolean = !desktopBusy && desktop.blocksAmbient
                    if (profile == null) {
                        scene.advanceScene(50)
                        update.invoke(view, .05f)
                    } else {
                        profile.time(0) { scene.advanceScene(50) }
                        profile.time(1) { update.invoke(view, .05f) }
                    }
                    if (roomClosing) check(scene.initiative?.active == null) { "$pet interrupted a room pose" }
                    if (desktopClosing) check(view.initiative?.active == null) { "$pet interrupted a desktop pose" }
                    if (roomBusy && !room.busy && room.current != null) roomFinishes++
                    if (desktopBusy && !desktop.busy && desktop.current != null) desktopFinishes++
                    if (paced || frame % 20 == 0) {
                        if (profile == null) {
                            scene.draw(canvas)
                            view.draw(canvas)
                        } else {
                            profile.time(2) { scene.draw(canvas) }
                            profile.time(3) { view.draw(canvas) }
                        }
                    }
                    if (paced) delay((visibleTime - SystemClock.elapsedRealtime()).coerceAtLeast(1L))
                }
                if (!paced) delay(1)
            }
            if (minute == minutes / 2) {
                firstHalfRoom = roomFinishes
                firstHalfDesktop = desktopFinishes
            }
            val runtime: Runtime = Runtime.getRuntime()
            val sample: String = listOf(pet, minute, SystemClock.elapsedRealtime() - start,
                Process.getElapsedCpuTime() - cpu, Debug.getPss(), (runtime.totalMemory() - runtime.freeMemory()) / 1024,
                Debug.getNativeHeapAllocatedSize() / 1024, battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER),
                battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY), roomFinishes, desktopFinishes).joinToString(",")
            withContext(Dispatchers.IO) { report.appendText(sample + "\n") }
        }
        if (profile != null) withContext(Dispatchers.IO) { profile.write() }
        assertTrue("$pet room stopped", roomFinishes > firstHalfRoom)
        assertTrue("$pet desktop stopped", desktopFinishes > firstHalfDesktop)
        if (!paced) assertTrue("$pet slow start", firstHalfRoom > 0 && firstHalfDesktop > 0)
    }

    /** Optional -e profileLoops true. Use -e roomHour 14 or 22 for paired lighting runs. */
    private class LoopProfile(val pet: PetType, val directory: File) {
        private val phases = listOf("room-update", "desktop-update", "room-draw", "desktop-draw")
        private val times = LongArray(4)
        private val calls = IntArray(4)

        inline fun time(index: Int, block: () -> Unit) {
            val start = Debug.threadCpuTimeNanos()
            block()
            times[index] += Debug.threadCpuTimeNanos() - start
            calls[index]++
        }

        fun write() {
            File(directory, "companion-profile.csv").appendText(phases.indices.joinToString("") {
                "$pet,${phases[it]},${times[it] / 1_000_000},${calls[it]}\n"
            })
        }
    }
}
