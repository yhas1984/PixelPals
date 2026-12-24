package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Debug
import android.view.WindowManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.PetView
import com.pixelpals.app.core.domain.PetState
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.feature.overlay.behavior.BaseBehavior
import com.pixelpals.app.feature.overlay.behavior.CorgiBehavior
import com.pixelpals.app.feature.overlay.behavior.GingerBehavior
import java.io.File
import java.time.LocalTime
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Offscreen replay. The old APK uses its original 60 Hz home loop and the same desktop entry point. */
@RunWith(AndroidJUnit4::class)
class QuietRenderingTest {
    private val context = IsolatedHomeContext(InstrumentationRegistry.getInstrumentation().targetContext)
    private val prefs = CompanionPreferences(context)
    private val args = InstrumentationRegistry.getArguments()
    private val overnight = args.getString("overnight") == "true"
    private val baseline = args.getString("baseline") == "true"
    private val profile = args.getString("profileQuiet") == "true"
    private val frame = PetView::class.java.getDeclaredMethod("advanceFrame",
        Int::class.javaPrimitiveType, Float::class.javaPrimitiveType).apply { isAccessible = true }
    private fun field(name: String) = PetView::class.java.getDeclaredField(name).apply { isAccessible = true }
    private fun motion(owner: Any) = owner.javaClass.getDeclaredField("motion").run {
        isAccessible = true
        get(owner) as CompanionMotion
    }

    @Test fun restClockAndWakeAcrossBothSurfaces(): Unit =
        verifyRest(listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI))

    @Test fun secondGroupKeepsRestAndWakeTiming(): Unit =
        verifyRest(listOf(PetType.MOKI, PetType.TARO, PetType.PATITO))

    @Test fun flyersKeepRestAndWakeTiming(): Unit =
        verifyRest(listOf(PetType.BLOOP, PetType.ANGEL, PetType.DIABLILLO))

    @Test fun fourthGroupKeepsRestAndWakeTiming(): Unit =
        verifyRest(listOf(PetType.YUKI, PetType.MENTA, PetType.TELA))

    /** Advance only the two rest clocks between actual view samples. Render the end of the
     * night on each surface and verify that the dream changes before the regular wake path. */
    private fun overnightCheck(room: HomeSceneView, sleep: ScheduledPetSleep, label: String) {
        val home = motion(room)
        val desktop = motion(sleep)
        val before = home.elapsed
        val initial = desktop.elapsed
        repeat(8 * 36_000) {
            home.advanceScheduledRest(true, .1f)
            sleep.advanceSettledStep(.1f)
        }
        assertEquals(label, before + 28_800f, home.elapsed, .01f)
        assertEquals(label, initial + 28_800f, desktop.elapsed, .01f)
        val first = Bitmap.createBitmap(1000, 760, Bitmap.Config.ARGB_8888)
        val second = Bitmap.createBitmap(1000, 760, Bitmap.Config.ARGB_8888)
        try {
            for (inRoom in listOf(true, false)) {
                fun sample(bitmap: Bitmap) {
                    bitmap.eraseColor(0)
                    val canvas = Canvas(bitmap)
                    if (inRoom) room.draw(canvas) else sleep.draw(canvas, 288f, 100f, false, null)
                }
                sample(first)
                repeat(80) {
                    if (inRoom) room.advanceScene(100) else sleep.advanceSettledStep(.1f)
                }
                sample(second)
                assertFalse("$label frozen after eight hours, inRoom=$inRoom", first.sameAs(second))
            }
        } finally {
            first.recycle()
            second.recycle()
        }
    }

    private fun verifyRest(pets: List<PetType>): Unit = runBlocking {
        val report = File(context.cacheDir, "quiet.csv")
        if (profile) report.writeText("pet,stage,room_draws,room_cpu_ns,desktop_frames,desktop_cpu_ns,approach_steps_100ms\n")
        val bitmap = Bitmap.createBitmap(1000, 760, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        try {
            prefs.reducedMotion = false
            for (stage in PetStage.entries) for (pet in pets) {
                withContext(Dispatchers.Main) {
                    val hour = LocalTime.now().hour
                    prefs.restSchedule = prefs.restSchedule.copy(enabled = true, followDoNotDisturb = false,
                        startMinute = (hour + 22) % 24 * 60, endMinute = (hour + 2) % 24 * 60)
                    val room = HomeSceneView(context).apply {
                        reviewHour = 14
                        if (pet == PetType.YUKI) temperatureReader = { 34f }
                    }
                    val view = context.replayDesktop(pet, stage)
                    try {
                        room.layout(0, 0, 1000, 760)
                        room.loadPet(pet, stage)
                        view.layoutParams = WindowManager.LayoutParams().apply {
                            width = 360; height = 360; x = 340; y = view.bounds.floor
                        }
                        view.layout(0, 0, 360, 360)
                        view.draw(canvas)
                        val actor = field("behaviorLazy").get(view) as BaseBehavior
                        val sleep = (field("scheduledSleepDelegate").get(view) as Lazy<*>).value as ScheduledPetSleep
                        val loading = BaseBehavior::class.java.getDeclaredField("isLoading").apply { isAccessible = true }
                        withTimeout(12_000) {
                            while (loading.getBoolean(actor) || CompanionBond.supports(pet) && actor.bodyLanguage == null ||
                                !field("statusLoaded").getBoolean(view) ||
                                actor is GingerBehavior && !actor.hasBondArtwork) delay(25)
                        }
                        if (pet == PetType.YUKI) view.onBatteryTemperatureChanged(34f)
                        view.state = PetState.IDLE
                        if (actor is CorgiBehavior) actor.resumeAfterCare(false, false) else actor.reset()
                        field("isAnimating").setBoolean(view, true)
                        fun desktop() { frame.invoke(view, 6, 1f / 60) }
                        // Menta can still be crossing the whole screen. Bound simulated time
                        // independently of wall time while allowing asynchronous loading.
                        var approachSteps = 0
                        withTimeout(12_000) {
                            while (!sleep.active) {
                                check(++approachSteps <= 1800) { "$pet $stage failed to settle within 180 seconds" }
                                desktop()
                                if (approachSteps % 10 == 0) delay(10)
                            }
                        }
                        repeat(50) { desktop(); room.advanceScene(100) }
                        val homeMotion = motion(room)
                        val desktopMotion = motion(sleep)
                        val label = "$pet $stage"
                        assertEquals(label, CompanionActivity.REST, homeMotion.activity)
                        assertEquals(label, CompanionActivity.REST, desktopMotion.activity)
                        if (!baseline) assertEquals(label, 80L, room.quietFrameDelayMs())
                        val before = homeMotion.elapsed
                        val initial = desktopMotion.elapsed
                        room.draw(canvas)
                        val start = Debug.threadCpuTimeNanos()
                        val durationMs = if (profile) 6000L else 1000L
                        var elapsed = 0L
                        var draws = 0
                        while (elapsed < durationMs) {
                            // At 60 Hz the delay is rounded up to a vsync boundary.
                            val delay = when {
                                !baseline -> room.quietFrameDelayMs()
                                pet == PetType.TELA -> 33L
                                else -> 0L
                            }
                            val frames = maxOf(1L, (delay * 60 + 999) / 1000)
                            val end = minOf(durationMs, ((elapsed * 60 + 500) / 1000 + frames) * 1000 / 60)
                            room.advanceScene(end - elapsed)
                            room.draw(canvas)
                            draws++
                            elapsed = end
                        }
                        val roomCpu = Debug.threadCpuTimeNanos() - start
                        assertEquals(label, before + durationMs / 1000f, homeMotion.elapsed, .002f)
                        val rate = if (!baseline) 12 else if (pet == PetType.TELA) 30 else 60
                        assertEquals(label, (durationMs * rate / 1000).toInt(), draws)
                        val count = if (profile) 1800 else 20
                        field("bubbleTimer").setFloat(view, 750f)
                        field("treasureReactionTimer").setFloat(view, .75f)
                        val desktopStart = Debug.threadCpuTimeNanos()
                        repeat(count) { desktop() }
                        val desktopCpu = Debug.threadCpuTimeNanos() - desktopStart
                        assertEquals(label, initial + count / 10f, desktopMotion.elapsed, .02f)
                        assertEquals(0f, field("treasureReactionTimer").getFloat(view), 0f)
                        assertTrue(field("bubbleTimer").getFloat(view) <= 0f)
                        assertTrue(sleep.active)
                        if (profile) report.appendText("$pet,$stage,$draws,$roomCpu,$count,$desktopCpu,$approachSteps\n")
                        if (overnight) overnightCheck(room, sleep, label)
                        prefs.restSchedule = prefs.restSchedule.copy(enabled = false)
                        room.advanceScene(67)
                        desktop()
                        assertEquals(label, CompanionActivity.WAKE, homeMotion.activity)
                        assertEquals(label, CompanionActivity.WAKE, desktopMotion.activity)
                        if (!baseline) assertEquals(label, 0L, room.quietFrameDelayMs())
                        repeat(30) { desktop() }
                        assertFalse(label, sleep.active)
                    } finally {
                        view.releaseReplay()
                        room.releasePet()
                    }
                }
            }
        } finally {
            bitmap.recycle()
            context.clearPreferences()
        }
    }
}
