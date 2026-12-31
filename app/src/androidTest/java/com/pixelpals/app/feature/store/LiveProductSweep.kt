package com.pixelpals.app.feature.store

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RenderNode
import android.os.Debug
import android.os.ParcelFileDescriptor
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import android.view.View
import android.view.ViewTreeObserver
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.PetService
import com.pixelpals.app.PetView
import com.pixelpals.app.data.catalog.CosmeticCatalog
import com.pixelpals.app.data.catalog.CosmeticEquipment
import com.pixelpals.app.feature.home.ExtraMotionPainter
import com.pixelpals.app.feature.home.HomeSceneView
import java.io.File
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

/**
 * Only for CosmeticEquipmentDeviceTest's disposable installation. Keep the actual Activity or
 * application overlay attached. Read only the test app's view, never the contents of the launcher.
 * The art pass and the three timed passes run separately. A stopped pair must be repeated in full.
 */
internal class LiveProductSweep(
    context: Context,
    private val pass: String,
    private val launcher: suspend () -> Unit,
    private val roomOnly: Boolean = false,
) {
    private val output = File(context.filesDir, if (roomOnly) "rooms/$pass" else "live/$pass").apply { mkdirs() }
    val products = listOf("touch_bloom", "touch_ripple", "trail_honey", "trail_comet",
        "aura_lanterns", "aura_prism").map { requireNotNull(CosmeticCatalog.findById(context, it)) }
    private val empty = CosmeticEquipment()
    private val modes = listOf("off" to empty) + products.map { it.id to empty.equip(it) } +
        listOf("max" to CosmeticEquipment(touch = products[1], trail = products[3], animated = products[5]))
    private val power = context.getSystemService(PowerManager::class.java)
    fun done(key: String) = File(output, "$key.ok").isFile
    fun complete(key: String) = File(output, "$key.ok").writeText(if (roomOnly) "home" else "home,desktop")

    private suspend fun visible(view: View) {
        if (view is PetView) launcher() else check(view.hasWindowFocus()) { "Home lost focus" }
        check(view.isAttachedToWindow && view.isHardwareAccelerated && view.isShown &&
            view.windowVisibility == View.VISIBLE && PetService.isOwnAppForeground == (view is HomeSceneView))
        check(power.isInteractive && power.currentThermalStatus < PowerManager.THERMAL_STATUS_SEVERE)
    }

    private class Host(val view: View) {
        private fun field(name: String) = view.javaClass.getDeclaredField(name).apply { isAccessible = true }
        private val aura = if (view is PetView) field("equippedCosmetic") else null
        private val painter = field("accents").get(view) as ExtraMotionPainter
        val motion = painter.motion
        private fun coord(name: String) = motion.javaClass.getDeclaredField(name).apply { isAccessible = true }
        private val anchorX = coord("anchorX")
        private val anchorY = coord("anchorY")
        private val previousSize = coord("previousSize")
        fun select(value: CosmeticEquipment) {
            when (view) {
                is HomeSceneView -> view.equipment = value
                is PetView -> {
                    painter.configure(value)
                    aura!!.set(view, value.animated)
                }
            }
        }

        // Reuse the anchor of the first real draw, including Moki's wall coordinates. The
        // samples and touch are synthetic. Do not inject a tap into the underlying application.
        fun stimulate(left: Boolean, now: Long = SystemClock.uptimeMillis()) {
            motion.touch?.let { check(motion.trigger(it.trigger, left, now - 160)) }
            if (motion.trail == null) return
            val x = anchorX.getFloat(motion)
            val y = anchorY.getFloat(motion)
            val size = previousSize.getFloat(motion)
            if (!x.isFinite() || size <= 0f) return
            motion.clearTrail()
            val dx = if (left) .123f else -.123f
            for (i in 3 downTo 0) motion.sample(x + dx * size * i, y, size, now - 37L * i)
        }

        suspend fun commit() {
            val committed = CompletableDeferred<Unit>()
            view.viewTreeObserver.registerFrameCommitCallback { committed.complete(Unit) }
            view.invalidate()
            withTimeout(2300) { committed.await() }
        }
    }

    /** Isolate active-effect UI thread work from the GPU and other apps, on unchanged poses. */
    fun commands(view: View, label: String, position: Int) {
        check(!view.isAttachedToWindow && pass == "cost")
        val host = Host(view)
        val homeTime = if (view is HomeSceneView)
            view.javaClass.getDeclaredField("activeTime").apply { isAccessible = true }.getLong(view) else null
        val node = RenderNode("pilot").apply { setPosition(0, 0, view.width, view.height) }
        val record = File(output, "matrix.tsv")
        val rows = StringBuilder()
        fun issue(n: Int) {
            repeat(n) {
                val canvas = node.beginRecording()
                try { view.draw(canvas) } finally { node.endRecording() }
            }
        }
        try {
            for (round in -1..2) {
                for ((slot, offset) in listOf(0, 1, 7, 2, 6, 3, 5, 4).withIndex()) {
                    val (id, value) = modes[(offset + position + (round + 1) * 3) % 8]
                    host.select(value)
                    issue(3)
                    val now = homeTime ?: SystemClock.uptimeMillis()
                    host.stimulate(position % 2 == 0, now)
                    val frames = 48
                    val start = Debug.threadCpuTimeNanos()
                    issue(if (round < 0) 8 else frames)
                    val cpu = Debug.threadCpuTimeNanos() - start
                    if (round < 0) continue
                    check(cpu > 0 && (value.touch == null && value.trail == null ||
                        host.motion.active(homeTime ?: SystemClock.uptimeMillis()))) { "$label $id inactive" }
                    rows.appendLine("$label\t$round\t$slot\t$id\t$frames\t$cpu")
                }
            }
            record.appendText(rows.toString())
        } finally {
            node.discardDisplayList()
            host.select(empty)
        }
    }

    suspend fun inspect(view: View, key: String, initial: CosmeticEquipment) {
        visible(view)
        val host = Host(view)
        val filter = (view as? PetView)?.cosmeticColorFilter
        try {
            if (view is PetView) view.cosmeticColorFilter = null
            if (pass == "art") pictures(host, key) else benchmark(host, key)
            visible(view)
        } finally {
            host.select(initial)
            if (view is PetView) view.cosmeticColorFilter = filter
            view.invalidate()
        }
    }

    private suspend fun pictures(host: Host, key: String) {
        val view = host.view
        val width = view.width
        val height = view.height
        val cellH = if (view is PetView) 352 else 300
        val cellW = if (view is PetView) 352 else 460
        val frame = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val pixels = Canvas(frame)
        val before = IntArray(width * height)
        val after = IntArray(before.size)
        val sheet = Bitmap.createBitmap(cellW * 3, cellH * 2, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        val ink = Paint(Paint.FILTER_BITMAP_FLAG)
        val scale = minOf((cellW - 4f) / width, (cellH - 4f) / height)
        val dx = (cellW - (scale * width).toInt()) / 2
        val dy = (cellH - (scale * height).toInt()) / 2
        // An untriggered touch keeps the overlay's badge at the same inset. Unequipping
        // every slot would count the moving badge as visible pixels of the product.
        val reference = if (view is PetView) empty.equip(products.first()) else empty
        val rows = StringBuilder("id,delta,attempt,committed\n")
        fun render(data: IntArray) {
            frame.eraseColor(0)
            view.draw(pixels)
            frame.getPixels(data, 0, width, 0, 0, width, height)
        }
        try {
            for ((i, product) in products.withIndex()) {
                var changes = 0
                var attempt = 0
                val value = empty.equip(product)
                while (changes < 10 && ++attempt <= 7) {
                    visible(view)
                    host.select(value)
                    host.commit()
                    val left = (i + key.take(2).toInt()) % 2 == 0
                    host.stimulate(left)
                    host.commit()
                    val active = value.animated != null || host.motion.active(SystemClock.uptimeMillis())
                    // Snapshot the augmented view and its reference on the same UI turn.
                    render(after)
                    host.select(reference)
                    check(!host.motion.active(SystemClock.uptimeMillis()))
                    render(before)
                    if (active) changes = before.indices.count { before[it] != after[it] }
                    if (changes >= 10) {
                        frame.setPixels(after, 0, width, 0, 0, width, height)
                        val x = (i % 3) * cellW
                        val y = (i / 3) * cellH
                        ink.color = if (left) 0xff28253a.toInt() else 0xffefe9d2.toInt()
                        canvas.drawRect(x.toFloat(), y.toFloat(), (x + cellW).toFloat(), (y + cellH).toFloat(), ink)
                        val dst = Rect(x + dx, y + dy, x + dx + (width * scale).toInt(), y + dy + (height * scale).toInt())
                        canvas.drawBitmap(frame, null, dst, ink)
                        rows.appendLine("${product.id},$changes,$attempt,true")
                    } else delay(240)
                }
                check(changes >= 10) { "$key ${product.id} not visible" }
            }
            withContext(Dispatchers.IO) {
                File(output, "$key.png").outputStream().use { check(sheet.compress(Bitmap.CompressFormat.PNG, 100, it)) }
                File(output, "$key.csv").writeText(rows.toString())
            }
        } finally {
            frame.recycle()
            sheet.recycle()
        }
    }

    private suspend fun benchmark(host: Host, key: String) {
        val view = host.view
        val rotation = key.take(2).toInt() + when (pass) { "reverse" -> 3; "rotate" -> 5; else -> 0 }
        val order = listOf(0, 1, 7, 2, 6, 3, 5, 4).map { (it + rotation) % 8 }
        val rows = StringBuilder("id,pid,ms,cpuMs,mainUs,draws,thermal,pssKb,nativeKb,graphicsKb,active,startNs,endNs\n")
        val times = StringBuilder("intended,completed,deadline\n")
        val counter = view.viewTreeObserver
        var draws = 0
        val onDraw = ViewTreeObserver.OnDrawListener { draws++ }
        counter.addOnDrawListener(onDraw)
        try {
            for ((n, index) in order.withIndex()) {
                visible(view)
                val (id, value) = modes[index]
                host.select(value)
                host.commit()
                host.stimulate(n % 2 == 0)
                host.commit()
                val active = (value.touch == null && value.trail == null) ||
                    host.motion.active(SystemClock.uptimeMillis())
                val first = draws
                val startCpu = Process.getElapsedCpuTime()
                val main = Debug.threadCpuTimeNanos()
                val begin = System.nanoTime()
                delay(480L)
                val end = System.nanoTime()
                val mainUs = (Debug.threadCpuTimeNanos() - main) / 1000
                val cpu = Process.getElapsedCpuTime() - startCpu
                val elapsed = (end - begin) / 1_000_000L
                val frames = draws - first
                val info = Debug.MemoryInfo().also { Debug.getMemoryInfo(it) }
                val graphics = info.getMemoryStat("summary.graphics")
                val native = info.getMemoryStat("summary.native-heap")
                rows.appendLine("$id,${Process.myPid()},$elapsed,$cpu,$mainUs,$frames,${power.currentThermalStatus}," +
                    "${info.totalPss},$native,$graphics,$active,$begin,$end")
                if (n % 2 == 1) withContext(Dispatchers.IO) {
                    // HWUI retains only the recent frames. Store app timing counters, never window titles.
                    val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
                    val fd = automation.executeShellCommand("dumpsys gfxinfo ${view.context.packageName} framestats")
                    ParcelFileDescriptor.AutoCloseInputStream(fd).bufferedReader().useLines { lines ->
                        var intended = -1
                        var completed = -1
                        var deadline = -1
                        for (line in lines) {
                            if (line.startsWith("Flags,")) {
                                val fields = line.split(',')
                                intended = fields.indexOf("IntendedVsync")
                                completed = fields.indexOf("FrameCompleted")
                                deadline = fields.indexOf("FrameDeadline")
                            } else if (line.startsWith("0,") && intended >= 0 && completed >= 0) {
                                val fields = line.split(',')
                                val t = fields.getOrNull(intended)?.toLongOrNull() ?: continue
                                val finish = fields.getOrNull(completed)?.toLongOrNull() ?: continue
                                val due = fields.getOrNull(deadline)?.toLongOrNull() ?: 0L
                                if (finish > t && finish < Long.MAX_VALUE) times.appendLine("$t,$finish,$due")
                            }
                        }
                    }
                }
            }
        } finally {
            if (counter.isAlive) counter.removeOnDrawListener(onDraw)
        }
        withContext(Dispatchers.IO) {
            File(output, "$key.csv").writeText(rows.toString())
            File(output, "$key-frames.csv").writeText(times.toString())
        }
    }
}
