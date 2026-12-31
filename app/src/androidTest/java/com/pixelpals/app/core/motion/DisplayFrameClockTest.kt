package com.pixelpals.app.core.motion

import android.view.Choreographer
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class DisplayFrameClockTest {
    @Test fun activeEffectsShareOneClockAndCancelOnPause() = runBlocking {
        withContext(Dispatchers.Main) {
            val delivered = mutableListOf<Long>()
            val finished = CompletableDeferred<Unit>()
            val frames = Choreographer.getInstance()
            lateinit var clock: DisplayFrameClock
            clock = DisplayFrameClock { time ->
                delivered.add(time)
                clock.schedule(FrameCadence.AMBIENT, alignAmbient = true)
                clock.schedule(FrameCadence.AMBIENT, alignAmbient = true)
                if (delivered.size == 31) {
                    clock.cancel()
                    frames.postFrameCallback {
                        frames.postFrameCallback { finished.complete(Unit) }
                    }
                }
            }
            try {
                clock.schedule()
                withTimeout(5_000) { finished.await() }
                assertEquals(31, delivered.size)
                // Recovering one late pulse can shorten a gap by at most 8.5 ms.
                check(delivered.zipWithNext().all { (a, b) -> b - a >= 23_500_000L })
                assertFalse(clock.queued)
            } finally { clock.cancel() }
        }
    }

    @Test fun inputWakesOnTheNextDisplayFrameAndCancellationStopsDelivery() = runBlocking {
        withContext(Dispatchers.Main) {
            val frames = Choreographer.getInstance()
            val delivered = mutableListOf<Long>()
            val expected = mutableListOf<Long>()
            val finished = CompletableDeferred<Unit>()
            lateinit var clock: DisplayFrameClock
            clock = DisplayFrameClock { time ->
                delivered.add(time)
                if (delivered.size <= 12) {
                    // Input arrives while the next animation update is still far away.
                    clock.schedule(1000)
                    frames.postFrameCallback { expected.add(it) }
                    clock.expedite()
                    clock.expedite()
                    clock.schedule()
                } else {
                    clock.schedule()
                    clock.cancel()
                    frames.postFrameCallback {
                        frames.postFrameCallback { finished.complete(Unit) }
                    }
                }
            }
            try {
                clock.schedule()
                withTimeout(5_000) { finished.await() }
                assertEquals(13, delivered.size)
                assertEquals(expected, delivered.drop(1))
                assertFalse(clock.queued)
            } finally {
                clock.cancel()
            }
        }
    }

    @Test fun activeAndQuietIntervalsRemainBoundedOnTheDevice() = runBlocking {
        withContext(Dispatchers.Main) {
            val webPause = FrameCadence.homeInterval(0L, interacting = false, calm = true,
                restingOnWeb = true, animateWebPause = true)
            val intervals = listOf(FrameCadence.ACTIVE, FrameCadence.AMBIENT, webPause, 83L, 100L)
            val samples = mutableListOf<String>()
            for (interval in intervals) {
                val times = mutableListOf<Long>()
                val finished = CompletableDeferred<Unit>()
                lateinit var clock: DisplayFrameClock
                clock = DisplayFrameClock {
                    times.add(it)
                    if (times.size == 31) finished.complete(Unit) else clock.schedule(interval)
                }
                try {
                    clock.schedule()
                    withTimeout(10_000) { finished.await() }
                    val deltas = times.zipWithNext { a, b -> (b - a) / 1000 }
                    check(deltas.size == 30 && deltas.all { it >= (interval - 1) * 1000 })
                    samples.add("$interval," + deltas.joinToString("|"))
                } finally {
                    clock.cancel()
                }
            }
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            if (context.packageName in setOf("com.pixelpals.app.backupqaall12", "com.pixelpals.app.backupqaproducts")) {
                withContext(Dispatchers.IO) {
                    context.filesDir.resolve("looks-clock.csv").writeText(
                        "interval_ms,gaps_us\n" + samples.joinToString("\n", postfix = "\n")
                    )
                }
            }
        }
    }
}
