package com.pixelpals.app.feature.home

import android.content.Intent
import android.os.Process
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.debug.HomeMotionPreviewActivity
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Real window control for the software canvas benchmark. Records draws, not GPU presentation. */
@LargeTest
@RunWith(AndroidJUnit4::class)
class HomeDisplayProfileTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun scene(view: View): HomeSceneView? {
        if (view is HomeSceneView) return view
        if (view is ViewGroup) for (i in 0 until view.childCount) {
            scene(view.getChildAt(i))?.let { return it }
        }
        return null
    }

    @Test fun settledRestInRealWindow() {
        val report = File(context.cacheDir, "display-rest.csv")
        report.writeText("pet,hardware,draw_intervals,wall_ms,process_cpu_ms,scene_ms\n")
        val motionField = HomeSceneView::class.java.getDeclaredField("motion").apply { isAccessible = true }
        for (pet in listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI)) {
            val intent = Intent(context, HomeMotionPreviewActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("pet", pet.name)
            ActivityScenario.launch<HomeMotionPreviewActivity>(intent).use { scenario ->
                val loaded = CountDownLatch(1)
                val finished = CountDownLatch(1)
                lateinit var room: HomeSceneView
                lateinit var motion: CompanionMotion
                var prepared = false
                var draws = 0
                var wall = 0L
                var cpu = 0L
                var elapsed = 0f
                val listener = ViewTreeObserver.OnDrawListener {
                    if (room.pet == pet && room.isPetLoaded && room.isShown) {
                        if (loaded.count != 0L) loaded.countDown()
                        else if (prepared && finished.count != 0L && motion.activity == CompanionActivity.REST && motion.elapsed >= 3f) {
                            if (draws++ == 0) {
                                wall = SystemClock.elapsedRealtime()
                                cpu = Process.getElapsedCpuTime()
                                elapsed = motion.elapsed
                            } else if (SystemClock.elapsedRealtime() - wall >= 3000L) {
                                wall = SystemClock.elapsedRealtime() - wall
                                cpu = Process.getElapsedCpuTime() - cpu
                                elapsed = motion.elapsed - elapsed
                                finished.countDown()
                            }
                        }
                    }
                }
                scenario.onActivity { activity ->
                    room = requireNotNull(scene(activity.window.decorView))
                    room.reviewHour = 14
                    room.placements = emptyList()
                    room.energy = 10
                    room.viewTreeObserver.addOnDrawListener(listener)
                    room.invalidate()
                }
                try {
                    assertTrue("$pet loading", loaded.await(12, TimeUnit.SECONDS))
                    scenario.onActivity {
                        motion = motionField.get(room) as CompanionMotion
                        motion.settleWithoutMovement(true)
                        repeat(40) { room.advanceScene(100) }
                        prepared = true
                    }
                    assertTrue("$pet stopped drawing", finished.await(12, TimeUnit.SECONDS))
                    assertEquals("$pet sleep clock", wall.toFloat(), elapsed * 1000, 300f)
                    report.appendText("$pet,${room.isHardwareAccelerated},${draws - 1},$wall,$cpu,${(elapsed * 1000).toInt()}\n")
                } finally {
                    scenario.onActivity { room.viewTreeObserver.removeOnDrawListener(listener) }
                }
            }
        }
    }

    @Test fun compareRoomLighting() {
        val file = File(context.cacheDir, "display-profile.csv")
        file.writeText("pet,hour,hardware,draw_intervals,wall_ms,process_cpu_ms\n")
        val reverse = InstrumentationRegistry.getArguments().getString("reverse") == "true"
        for (pet in listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI)) {
            val intent = Intent(context, HomeMotionPreviewActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("pet", pet.name)
            ActivityScenario.launch<HomeMotionPreviewActivity>(intent).use { scenario ->
                for (hour in if (reverse) listOf(22, 14) else listOf(14, 22)) {
                    val finished = CountDownLatch(1)
                    lateinit var room: HomeSceneView
                    var count = 0
                    var wall = 0L
                    var cpu = 0L
                    var hardware = false
                    val listener = ViewTreeObserver.OnDrawListener {
                        if (room.pet == pet && room.isPetLoaded && room.isShown) {
                            count++
                            if (count == 30) {
                                hardware = room.isHardwareAccelerated
                                wall = SystemClock.elapsedRealtime()
                                cpu = Process.getElapsedCpuTime()
                            }
                            if (count == 150) {
                                cpu = Process.getElapsedCpuTime() - cpu
                                wall = SystemClock.elapsedRealtime() - wall
                                finished.countDown()
                            }
                        }
                    }
                    scenario.onActivity { activity ->
                        room = requireNotNull(scene(activity.window.decorView))
                        room.reviewHour = hour
                        room.viewTreeObserver.addOnDrawListener(listener)
                        room.invalidate()
                    }
                    try {
                        assertTrue("$pet $hour stopped drawing", finished.await(20, TimeUnit.SECONDS))
                    } finally {
                        scenario.onActivity { room.viewTreeObserver.removeOnDrawListener(listener) }
                    }
                    file.appendText("$pet,$hour,$hardware,120,$wall,$cpu\n")
                }
            }
        }
    }
}
