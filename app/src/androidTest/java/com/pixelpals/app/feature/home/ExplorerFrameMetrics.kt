package com.pixelpals.app.feature.home

import android.os.Debug
import android.os.ParcelFileDescriptor
import android.os.Process
import android.view.View
import android.view.ViewTreeObserver
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Sample the rolling HWUI buffer before it wraps. Only our package has an active window. */
internal class ExplorerFrameMetrics(private val dir: File, private val seconds: Int, pair: String?) {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val csv = File(dir, "frames-$seconds" + (pair?.let { "-$it" } ?: "") + ".csv").apply {
        writeText("run,stage,look,host,wall_ms,cpu_ms,draws,frames,p95_us,over_16ms,missed_deadlines,pss_kib,native_kib,graphics_kib\n")
    }

    private suspend fun sample(start: Long, end: Long, frames: MutableMap<Long, Pair<Long, Boolean>>) =
        withContext(Dispatchers.IO) {
            val command = "dumpsys gfxinfo " + instrumentation.targetContext.packageName + " framestats"
            val fd = instrumentation.uiAutomation.executeShellCommand(command)
            ParcelFileDescriptor.AutoCloseInputStream(fd).bufferedReader().useLines { lines ->
                var intended = -1
                var complete = -1
                var deadline = -1
                for (line in lines) {
                    if (line.startsWith("Flags,")) {
                        val columns = line.split(',')
                        intended = columns.indexOf("IntendedVsync")
                        complete = columns.indexOf("FrameCompleted")
                        deadline = columns.indexOf("FrameDeadline")
                    } else if (line.startsWith("0,") && intended >= 0 && complete >= 0) {
                        val row = line.split(',')
                        val vsync = row.getOrNull(intended)?.toLongOrNull() ?: continue
                        if (vsync !in start until end || vsync in frames) continue
                        val finish = row.getOrNull(complete)?.toLongOrNull() ?: continue
                        val budget = row.getOrNull(deadline)?.toLongOrNull() ?: Long.MAX_VALUE
                        if (finish > vsync && finish < Long.MAX_VALUE && finish <= System.nanoTime())
                            frames[vsync] = (finish - vsync) to (budget > vsync && finish > budget)
                    }
                }
            }
        }

    suspend fun measure(view: View, key: String, valid: () -> Boolean) {
        delay(3000)
        check(view.isHardwareAccelerated && valid()) { key }
        val frames = mutableMapOf<Long, Pair<Long, Boolean>>()
        var draws = 0
        val listener = ViewTreeObserver.OnDrawListener { draws++ }
        val tree = view.viewTreeObserver
        tree.addOnDrawListener(listener)
        val start = System.nanoTime()
        val end = start + seconds * 1_000_000_000L
        val cpu = Process.getElapsedCpuTime()
        try {
            while (System.nanoTime() < end) {
                delay(((end - System.nanoTime()) / 1_000_000).coerceIn(1, 850))
                check(view.isShown && view.isAttachedToWindow && valid()) { key }
                sample(start, end, frames)
            }
        } finally {
            if (tree.isAlive) tree.removeOnDrawListener(listener)
        }
        val elapsed = (System.nanoTime() - start) / 1_000_000
        val used = Process.getElapsedCpuTime() - cpu
        delay(80)
        sample(start, end, frames)
        withContext(Dispatchers.IO) {
            val memory = Debug.MemoryInfo().also { Debug.getMemoryInfo(it) }
            val durations = frames.values.map { it.first }.sorted()
            check(draws > 0 && durations.isNotEmpty()) { "$key draws=$draws frames=" + durations.size }
            val p95 = durations[(durations.size * 95 - 1) / 100] / 1000
            val slow = durations.count { it > 16_666_667 }
            val late = frames.values.count { it.second }
            val native = Debug.getNativeHeapAllocatedSize() / 1024
            val graphics = memory.getMemoryStat("summary.graphics")
            csv.appendText("$key,$elapsed,$used,$draws," + durations.size +
                ",$p95,$slow,$late," + memory.totalPss + ",$native,$graphics\n")
            File(dir, key.replace(',', '-') + "-$seconds.txt").writeText(durations.joinToString("\n"))
        }
    }
}
