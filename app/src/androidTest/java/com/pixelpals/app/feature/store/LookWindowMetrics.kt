package com.pixelpals.app.feature.store

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import android.system.Os
import android.system.OsConstants
import android.view.FrameMetrics
import android.view.SurfaceControl
import android.view.View
import android.view.Window
import androidx.annotation.RequiresApi
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Android 16. Optional instrumentation for the disposable 24-look soak only. */
@RequiresApi(36)
internal class LookWindowMetrics(private val context: Context) {
    private val frames = File(context.filesDir, "looks-display.csv")
    private val stats = File(context.filesDir, "looks-power.csv")
    private val ticks = Os.sysconf(OsConstants._SC_CLK_TCK)
    private val battery = context.getSystemService(BatteryManager::class.java)
    private var registration: SurfaceControl.OnJankDataListenerRegistration? = null
    private var initial = emptyMap<String, LongArray>()
    private var startMs = 0L
    private var startCpu = 0L
    private val frequency = arrayListOf<String>()
    private val frameTimes = arrayListOf<SurfaceControl.JankData>()
    private val render = File(context.filesDir, "looks-render.csv")
    private var window: Window? = null
    private val stages = ArrayList<FrameMetrics>()
    private var lost: Int = 0
    private var visit = 0L
    private val listener = Window.OnFrameMetricsAvailableListener { source, data, dropped ->
        if (source === window) {
            lost += dropped
            stages.add(FrameMetrics(data))
        }
    }

    /** Only the targeted Home test records window stages alongside SurfaceControl. */
    fun listen(target: Window) {
        check(window == null)
        if (!render.exists() || render.length() == 0L) {
            render.writeText("pid,round,look,stage,host,vsync,wait_ns,animation_ns,layout_ns,draw_ns,sync_ns,issue_ns,swap_ns,gpu_ns,total_ns,budget_ns,lost\n")
        }
        window = target
    }

    init {
        frames.writeText("pid,round,look,stage,host,vsync,mask,actual_ns,budget_ns\n")
        stats.writeText("pid,round,look,stage,host,t0_ms,t1_ms,cpu_ms,plugged,level,temp_deci_c,mv,charge_uah,current_ua,average_ua,energy_nwh,threads0,threads1,common,hz,cycles\n")
    }

    /** Differences only for surviving threads. Check coverage against process CPU before estimating. */
    private fun snapshot(): Map<String, LongArray> {
        val tasks = File("/proc/self/task")
        val times = mutableMapOf<String, LongArray>()
        for (id in tasks.list().orEmpty()) {
            val text = try {
                File(tasks, "$id/time_in_state").readText()
            } catch (_: IOException) {
                continue
            } catch (_: SecurityException) {
                continue
            }
            val values = LongArray(256)
            var cluster = ""
            var index = 0
            val learn = frequency.isEmpty()
            for (row in text.lineSequence()) {
                if (row.startsWith("cpu")) cluster = row.trim()
                else if (row.isNotBlank()) {
                    if (learn) frequency.add(cluster + "_" + row.substringBefore(' '))
                    values[index++] = row.substringAfter(' ').trim().toLong()
                }
            }
            if (index > 0 && index == frequency.size) times[id] = values.copyOf(index)
        }
        if (frequency.isNotEmpty() && !File(context.filesDir, "looks-khz.txt").exists()) {
            File(context.filesDir, "looks-khz.txt").writeText(frequency.joinToString("|") + "\n")
        }
        return times
    }

    suspend fun begin(host: View) {
        frameTimes.clear()
        // Overlay visits have no Activity window. Never reuse the preceding Home timings.
        stages.clear()
        lost = 0
        initial = withContext(Dispatchers.IO) { snapshot() }
        startCpu = Process.getElapsedCpuTime()
        startMs = SystemClock.elapsedRealtime()
        val current = ++visit
        registration = checkNotNull(host.rootSurfaceControl).registerOnJankDataListener(context.mainExecutor) {
            if (current == visit) frameTimes.addAll(it)
        }
        window?.addOnFrameMetricsAvailableListener(listener, Handler(Looper.getMainLooper()))
    }

    fun close() {
        visit++
        window?.removeOnFrameMetricsAvailableListener(listener)
        window = null
        registration?.removeAfter(0L)
        registration = null
    }

    suspend fun finish(key: String) {
        val endMs = SystemClock.elapsedRealtime()
        val used = Process.getElapsedCpuTime() - startCpu
        registration?.flush()
        val final = withContext(Dispatchers.IO) { snapshot() }
        // Give the compositor its final callbacks before the host window goes away.
        delay(100)
        close()
        val state = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        fun field(name: String) = state?.getIntExtra(name, -1) ?: -1
        val power = listOf(field(BatteryManager.EXTRA_PLUGGED), field(BatteryManager.EXTRA_LEVEL),
            field(BatteryManager.EXTRA_TEMPERATURE), field(BatteryManager.EXTRA_VOLTAGE),
            battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER),
            battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW),
            battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_AVERAGE),
            battery.getLongProperty(BatteryManager.BATTERY_PROPERTY_ENERGY_COUNTER)).joinToString(",")
        val records = frameTimes.toList()
        // A callback already queued at removal can still arrive while the IO worker writes.
        val windowFrames = stages.toList()
        val dropped = lost
        withContext(Dispatchers.IO) {
            val prefix = "${Process.myPid()},$key"
            if (windowFrames.isNotEmpty()) {
                val fields = intArrayOf(FrameMetrics.FRAME_TIMELINE_VSYNC_ID, FrameMetrics.UNKNOWN_DELAY_DURATION,
                    FrameMetrics.ANIMATION_DURATION, FrameMetrics.LAYOUT_MEASURE_DURATION, FrameMetrics.DRAW_DURATION,
                    FrameMetrics.SYNC_DURATION, FrameMetrics.COMMAND_ISSUE_DURATION, FrameMetrics.SWAP_BUFFERS_DURATION,
                    FrameMetrics.GPU_DURATION, FrameMetrics.TOTAL_DURATION, FrameMetrics.DEADLINE)
                render.appendText(buildString {
                    for (data in windowFrames) {
                        append(prefix)
                        for (id in fields) append(',').append(data.getMetric(id))
                        append(',').append(dropped).append('\n')
                    }
                })
            }
            val sum = LongArray(frequency.size)
            var common = 0
            for ((id, before) in initial) {
                val after = final[id] ?: continue
                if (after.indices.any { after[it] < before[it] }) continue
                common++
                for (i in after.indices) sum[i] += after[i] - before[i]
            }
            val counts = "${initial.size},${final.size},$common,$ticks,${sum.joinToString("|")}"
            stats.appendText("$prefix,$startMs,$endMs,$used,$power,$counts\n")
            frames.appendText(buildString {
                for (record in records) {
                    append(prefix).append(',').append(record.vsyncId).append(',').append(record.jankType)
                    append(',').append(record.actualAppFrameTimeNanos).append(',').append(record.scheduledAppFrameTimeNanos)
                    append('\n')
                }
            })
        }
    }
}
