package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.view.FrameMetrics
import android.view.MotionEvent
import android.view.PixelCopy
import android.view.ViewTreeObserver
import android.view.Window
import android.view.WindowManager
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.MainActivity
import com.pixelpals.app.PetService
import com.pixelpals.app.R
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.navigation.PixelPalsDestination
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Test

/** Only in the disposable build. Android drives the visible Home fragment at normal speed. */
class FurnitureScreen {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val args = InstrumentationRegistry.getArguments()
    private val setup = MotionAudit()
    // Short, interruptible windows on a shared device. Only fast-forward the walk to/from the prop.
    private val contact = args.getString("series") == "contact"
    private val root = File(context.filesDir, "furniture")
    private val log = File(root, "events.txt")
    private val actorField = HomeSceneView::class.java.getDeclaredField("actor").apply { isAccessible = true }
    private val stageField = HomeSceneView::class.java.getDeclaredField("currentStage").apply { isAccessible = true }

    @Test fun live(): Unit = runBlocking {
        check(context.packageName == "com.pixelpals.app.backupqafurniture" && !PetService.isRunning)
        root.mkdirs()
        CompanionPreferences(context).apply {
            hasSeenIntroduction = true
            finishFirstHome()
            reducedMotion = false
            restSchedule = restSchedule.copy(enabled = false, followDoNotDisturb = false)
        }
        val cases = PetLook.entries.flatMap { look ->
            PetStage.entries.flatMap { stage -> listOf(false, true).map { Triple(look, stage, it) } }
        }
        val indices = args.getString("indices")?.split(",")?.map(String::toInt) ?: cases.indices.toList()
        val modes = if (contact) listOf("visual") else args.getString("passes", "timing,visual").split(",")
        val run = args.getString("series", "live")
        check(run.matches(Regex("[a-z0-9]+")) && modes.all { it in listOf("timing", "visual") })
        val errors = mutableListOf<String>()
        for (index in indices) {
            val (look, stage, worn) = cases[index]
            val name = "${look.pet}_${stage}_" + if (worn) "LOOK" else "BASE"
            val jobs = modes.flatMap { mode ->
                val variants = if (look.pet == PetType.TARO) listOf(name, name + "_WATER") else listOf(name)
                variants.map { File(root, "$run/$mode/$it") to (mode == "visual") }
            }.filterNot { File(it.first, "done.txt").exists() }
            if (jobs.isEmpty()) continue
            log.appendText("BEGIN $index $name\n")
            setup.select(look, stage, worn)
            try {
                ActivityScenario.launch<MainActivity>(MainActivity.createIntent(context, PixelPalsDestination.HOME)).use { screen ->
                    lateinit var activity: MainActivity
                    screen.onActivity {
                        activity = it
                        it.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                    withContext(Dispatchers.Main) {
                        val scene = awaitRoom(activity, look, stage)
                        check(setup.homeLook(scene, look) == worn) { "look mismatch $name" }
                        scene.reviewHour = if (index % 4 == 1 || index % 4 == 2) 21 else 14
                        for ((folder, visual) in jobs) {
                            delay(if (contact) 250L else 420L)
                            checkFocus(scene)
                            check(scene.pet == look.pet && stageField.get(scene) == stage && setup.homeLook(scene, look) == worn)
                            log.appendText("PASS $index $run ${folder.parentFile!!.name} ${folder.name}\n")
                            folder.mkdirs()
                            runVisit(activity, scene, folder, visual)
                            log.appendText("DONE $index $run ${folder.parentFile!!.name} ${folder.name}\n")
                        }
                    }
                }
            } catch (e: Exception) {
                val message = "FAIL $index $name ${e.message} ${e.stackTrace.firstOrNull()}"
                log.appendText(message + "\n")
                if (e.message?.contains("FOCUS") == true || e.message?.contains("load") == true ||
                    e.message?.contains("block=LOADING") == true) throw e
                errors.add(message)
            }
        }
        log.appendText("FINISHED $run errors=${errors.size}\n")
        check(errors.isEmpty()) { errors.joinToString() }
    }

    private suspend fun awaitRoom(activity: MainActivity, look: PetLook, stage: PetStage): HomeSceneView {
        repeat(220) {
            val room = activity.findViewById<HomeSceneView>(R.id.companionScene)
            if (room != null && room.isShown && room.isPetLoaded && room.hasWindowFocus() &&
                room.width > 0 && room.pet == look.pet && stageField.get(room) == stage) return room
            delay(60)
        }
        error("load failed ${look.pet} $stage")
    }

    private fun checkFocus(scene: HomeSceneView) {
        check(scene.isAttachedToWindow && scene.isShown && scene.hasWindowFocus() && scene.isHardwareAccelerated) { "FOCUS lost" }
    }

    private suspend fun tap(activity: MainActivity, room: HomeSceneView, x: Float, y: Float) {
        val pos = IntArray(2)
        room.getLocationInWindow(pos)
        val start = SystemClock.uptimeMillis()
        for (action in intArrayOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            checkFocus(room)
            val event = MotionEvent.obtain(start, SystemClock.uptimeMillis(), action,
                pos[0] + x * room.width / 1000f, pos[1] + y * room.height / 760f, 0)
            try { check(activity.dispatchTouchEvent(event)) { "touch rejected $x $y" } } finally { event.recycle() }
            if (action == MotionEvent.ACTION_DOWN) delay(50)
        }
    }

    private fun target(room: HomeSceneView): Pair<Float, Float>? {
        val visit = room.signatureVisit
        room.objectPlay?.pinwheel?.let { if (it.offering) return it.hubX to it.hubY }
        if (visit?.phase != SignatureVisit.Phase.ACTION) return null
        visit.bone?.let { if (it.offering) return it.mouthX to it.mouthY }
        visit.tree?.let { if (it.offering) return it.starX to it.starY }
        visit.terrarium?.let { if (it.offering) return it.insectX to it.insectY }
        visit.pond?.let { if (it.offering) return it.bubbleX to it.bubbleY }
        visit.lantern?.let { if (it.offering) return it.glassX to it.glassY }
        visit.harp?.let { if (it.offering) return it.stringX(2) to it.stringY(2) }
        visit.box?.let { if (it.offering) return it.starX to it.starY }
        visit.sled?.let { if (it.offering) return it.flakeX to it.flakeY }
        visit.stone?.let { if (it.offering) return it.butterflyX to it.butterflyY }
        visit.loom?.let { if (it.offering) return 500f to it.jewelY }
        return null
    }

    private fun answered(room: HomeSceneView): Boolean {
        val v = room.signatureVisit ?: return room.objectPlay?.pinwheel?.answered == true
        return v.bone?.answered ?: v.tree?.answered ?: v.terrarium?.answered ?: v.pond?.answered ?:
            v.lantern?.answered ?: v.harp?.answered ?: v.box?.answered ?: v.sled?.boosted ?:
            v.stone?.answered ?: v.loom?.answered ?: false
    }

    private fun phase(room: HomeSceneView): String = room.treeVisit?.phase?.name ?: room.signatureVisit?.phase?.name ?:
        room.objectPlay?.let { if (it.pose.active) "ACTION" else "APPROACH" } ?: "IDLE"

    private suspend fun runVisit(activity: MainActivity, room: HomeSceneView, folder: File, visual: Boolean) {
        val bounds = Rect()
        check(room.getLocalVisibleRect(bounds) && bounds.width() == room.width && bounds.height() == room.height) {
            "room clipped $bounds ${room.width}x${room.height}"
        }
        val pos = IntArray(2)
        room.getLocationInWindow(pos)
        bounds.offset(pos[0], pos[1])
        val wheel = room.pet == PetType.TARO && !folder.name.endsWith("_WATER")
        val cat = room.pet == PetType.GINGER
        val spot = room.signatureSpot
        val obj = room.placements.firstOrNull { it.decorationId in listOf("ball","pinwheel") }
        val point = when {
            cat -> 134f to 290f
            wheel -> HomeGrid.centerX(checkNotNull(obj).column) to HomeGrid.centerY(obj.row)
            else -> spot.x to (spot.floor - .40f * spot.width)
        }
        val trace = Trace(activity.window, room, folder, visual, bounds)
        var offeredAt = 0L
        var answeredAt = 0L
        val end: Long
        trace.start()
        try {
            tap(activity, room, point.first, point.second)
            val signature = room.signatureVisit
            val climb = room.treeVisit
            val play = room.objectPlay
            check(if (cat) climb != null else if (wheel) play?.pinwheel != null else signature != null) {
                "missed fixture $point block=${room.visitBlock()} activity=${room.activity} energy=${room.energy}"
            }
            if (contact) {
                var steps = 0
                while (phase(room) == "APPROACH" && ++steps < 600) room.advanceScene(32)
                check(phase(room) !in setOf("IDLE", "APPROACH")) { "approach failed" }
            }
            while (phase(room) != "IDLE") {
                checkFocus(room)
                if (contact && phase(room) == "RETURN") {
                    var steps = 0
                    while (phase(room) == "RETURN" && ++steps < 600) room.advanceScene(32)
                    break
                }
                val ms = trace.elapsed()
                check(ms < 49000L) { "timeout ${phase(room)}" }
                if (answeredAt == 0L) target(room)?.let { target ->
                    if (offeredAt == 0L) offeredAt = ms
                    if (ms - offeredAt >= 345) {
                        tap(activity, room, target.first, target.second)
                        checkFocus(room)
                        check(answered(room)) { "missed invitation at $target phase=${phase(room)} block=${room.visitBlock()}" }
                        answeredAt = trace.elapsed()
                    }
                }
                delay(22)
            }
            end = trace.elapsed()
            checkFocus(room)
            check(if (cat) climb?.phase == GingerTreeVisit.Phase.DONE else if (wheel) play?.pose?.active == false
                else signature?.phase == SignatureVisit.Phase.DONE) {
                "interrupted at $end phase=${signature?.phase ?: climb?.phase} block=${room.visitBlock()} energy=${room.energy}"
            }
            check(cat || folder.name.endsWith("_WATER") || answeredAt > 0L) { "no invitation" }
            delay(if (contact) 175L else 360L)
            checkFocus(room)
            check(room.signatureVisit == null && room.treeVisit == null && room.objectPlay == null && room.frameScheduled)
        } finally {
            trace.stop()
        }
        check(!visual || trace.n > 20) { "PixelCopy error ${trace.n}/${trace.failed}" }
        val hz = room.display.refreshRate
        File(folder, "done.txt").writeText("end=$end offer=$offeredAt answer=$answeredAt hz=$hz hour=${room.reviewHour} width=${room.width} height=${room.height} captured=${trace.n} failed=${trace.failed}\n")
    }

    private inner class Trace(val window: Window, val room: HomeSceneView, val folder: File,
                              val visual: Boolean, val bounds: Rect) {
        private val worker = HandlerThread("FurnitureQA").apply { start() }
        private val handler = Handler(worker.looper)
        private val begin = SystemClock.uptimeMillis()
        fun elapsed(): Long = SystemClock.uptimeMillis() - begin
        private val origin = System.nanoTime()
        private val frames = StringBuilder("ns,total,gpu,deadline,draw,missedCallbacks\n")
        private val draws = StringBuilder("ms,phase,x,y\n")
        private val images = StringBuilder("ms,phase,n\n")
        private val actor = actorField.get(room) as android.graphics.RectF
        private var next = 0L
        @Volatile private var busy = false
        @Volatile var n = 0
        @Volatile var failed = 0
        private val pixels = if (visual) Bitmap.createBitmap(640, 486, Bitmap.Config.ARGB_8888) else null
        private val metrics = Window.OnFrameMetricsAvailableListener { _, data, skipped ->
            frames.append(data.getMetric(FrameMetrics.INTENDED_VSYNC_TIMESTAMP) - origin).append(',')
                .append(data.getMetric(FrameMetrics.TOTAL_DURATION)).append(',')
                .append(data.getMetric(FrameMetrics.GPU_DURATION)).append(',')
                .append(data.getMetric(FrameMetrics.DEADLINE)).append(',')
                .append(data.getMetric(FrameMetrics.DRAW_DURATION)).append(',').append(skipped).append('\n')
        }
        private val listener = ViewTreeObserver.OnDrawListener {
            val time = elapsed()
            val label = phase(room)
            draws.append(time).append(',').append(label).append(',').append(actor.centerX()).append(',')
                .append(actor.bottom).append('\n')
            if (pixels != null && !busy && time >= next && room.hasWindowFocus()) {
                next = time + if (contact) 105L else 75L
                busy = true
                PixelCopy.request(window, bounds, pixels, { result ->
                    try {
                        if (result == PixelCopy.SUCCESS) {
                            File(folder, "$n.jpg").outputStream().buffered().use { pixels.compress(Bitmap.CompressFormat.JPEG, 90, it) }
                            images.append(time).append(',').append(label).append(',').append(n++).append('\n')
                        } else failed++
                    } finally { busy = false }
                }, handler)
            }
        }
        fun start() {
            if (!visual || contact) window.addOnFrameMetricsAvailableListener(metrics, handler)
            room.viewTreeObserver.addOnDrawListener(listener)
        }
        suspend fun stop() {
            if (room.viewTreeObserver.isAlive) room.viewTreeObserver.removeOnDrawListener(listener)
            if (!visual || contact) window.removeOnFrameMetricsAvailableListener(metrics)
            while (busy) delay(15)
            worker.quitSafely()
            withContext(Dispatchers.IO) {
                worker.join()
                pixels?.recycle()
                File(folder, "draws.csv").writeText(draws.toString())
                if (visual) File(folder, "images.csv").writeText(images.toString())
                if (!visual || contact) File(folder, "frames.csv").writeText(frames.toString())
            }
        }
    }
}
