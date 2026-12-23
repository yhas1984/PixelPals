package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.SystemClock
import android.view.MotionEvent
import android.view.WindowManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.PetView
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.care.scene.CareSceneResult
import com.pixelpals.app.feature.care.GingerYarnDesktopFrame
import com.pixelpals.app.core.domain.PetState
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.stage.PetStage
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RosterTransitionTest {
    private val context = IsolatedHomeContext(InstrumentationRegistry.getInstrumentation().targetContext)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { textSize = 14f }
    private val roster = listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI, PetType.MOKI, PetType.TARO,
        PetType.PATITO, PetType.BLOOP, PetType.ANGEL, PetType.DIABLILLO, PetType.YUKI, PetType.MENTA, PetType.TELA)
    private val rows = StringBuilder("pet,stage,host,restMs,samePose\n")
    private val record = InstrumentationRegistry.getArguments().getString("recordTransitions") == "true"

    @After fun cleanup(): Unit = context.clearPreferences()

    @Test fun interruptedRestStartsFromTheDisplayedPose(): Unit = runBlocking {
        CompanionPreferences(context).reducedMotion = false
        check(roster.toSet() == PetType.entries.toSet())
        val board = if (record) Bitmap.createBitmap(2048, 2048, Bitmap.Config.ARGB_8888) else null
        try {
            withContext(Dispatchers.Main) {
                for ((i, pet) in roster.withIndex()) for ((j, stage) in PetStage.entries.withIndex()) {
                    val art = HomeLocomotion.load(context, pet, stage)
                    for (desktop in listOf(false, true)) {
                        val run = Run(pet, stage, desktop, art)
                        try {
                            run.prepare()
                            for (ms in listOf(150, 550, 1850, 6000)) run.compare(ms)
                            run.resumeRestDuringWake()
                            if (board != null) run.film(board, 4 * i + (if (desktop) 2 else 0) + j)
                        } finally { run.release() }
                    }
                }
            }
        } finally {
            board?.recycle()
            File(context.cacheDir, "transitions.csv").writeText(rows.toString())
        }
        check(",false" !in rows) { "A wake skipped ahead to an unreached rest pose. See transitions.csv" }
    }

    private inner class Run(val pet: PetType, val stage: PetStage, val desktop: Boolean, val art: HomeLocomotion) {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        private val sleep = if (desktop) ScheduledPetSleep(context, pet, scope, stage) else null
        private val motion = if (sleep == null) CompanionMotion(gingerPostures = art.gingerPosturePack,
            gingerRestArtwork = art.gingerRestPack) else ScheduledPetSleep::class.java.getDeclaredField("motion")
            .apply { isAccessible = true }.get(sleep) as CompanionMotion
        private val host = if (desktop) "desktop" else "home"
        private val a = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)
        private val b = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)
        private val empty = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)
        private val size = PetArtworkScale.speciesSize(pet, stage) *
            (if (desktop) 176f * art.desktopSizeAdjustment else 202f)
        private val ground = if (desktop) 201f + size * .04f else 230f
        private val target = RectF(128f - size / 2f, ground - size, 128f + size / 2f, ground)

        suspend fun prepare() {
            if (sleep == null) return
            ScheduledPetSleep::class.java.getDeclaredField("art").apply { isAccessible = true }.set(sleep, art)
            withTimeout(5000) { while (!sleep.update(0f, true, restRequested = true)) delay(20) }
        }

        private fun tick(rest: Boolean, dt: Float) {
            if (sleep != null) sleep.update(dt, true, restRequested = rest)
            else if (!motion.advanceScheduledRest(rest, dt)) motion.advanceScheduledWake(dt)
        }

        private fun render(bitmap: Bitmap) {
            bitmap.eraseColor(Color.TRANSPARENT)
            art.draw(Canvas(bitmap), paint, target, motion, false)
        }

        fun compare(ms: Int) {
            motion.finishExcursion(false)
            // A previously loaded desktop clock must start a fresh entry.
            sleep?.wakeForInteraction()
            repeat(ms / 50) { tick(true, .05f) }
            check(motion.activity == CompanionActivity.REST)
            render(a)
            check(!a.sameAs(empty)) { "$pet $stage $host missing body" }
            tick(false, 0f)
            check(motion.activity == CompanionActivity.WAKE)
            render(b)
            rows.appendLine("$pet,$stage,$host,$ms,${a.sameAs(b)}")
            repeat(30) { tick(false, .05f) }
            check(motion.activity == CompanionActivity.OBSERVE && sleep?.active != true)
        }

        fun resumeRestDuringWake() {
            repeat(40) { tick(true, .05f) }
            repeat(4) { tick(false, .05f) }
            check(motion.activity == CompanionActivity.WAKE)
            render(a)
            val elapsed = motion.elapsed
            tick(true, 0f)
            render(b)
            check(motion.activity == CompanionActivity.WAKE && motion.elapsed == elapsed && a.sameAs(b)) {
                "$pet $stage $host restarted a wake already in progress"
            }
            repeat(30) { tick(true, .05f) }
            check(motion.activity == CompanionActivity.REST)
            repeat(30) { tick(false, .05f) }
            check(motion.activity == CompanionActivity.OBSERVE && sleep?.active != true)
        }

        fun film(board: Bitmap, index: Int) {
            val out = Canvas(board)
            val hostLabel = if (desktop) "Escritorio" else "Inicio"
            val age = if (stage == PetStage.BABY) "Bebé" else "Adulto"
            board.eraseColor(if (desktop) Color.rgb(32, 38, 58) else Color.rgb(43, 37, 61))
            for (frame in 0 until 64) {
                val rest = frame in 1..2 || frame in 13..52
                repeat(3) { tick(rest, .05f) }
                if (sleep?.active == true) {
                    a.eraseColor(Color.TRANSPARENT)
                    sleep.draw(Canvas(a), 176f, 73f, false, null)
                } else render(a)
                val x = frame % 8 * 256f
                val y = frame / 8 * 256f
                out.drawBitmap(a, x, y, null)
                paint.color = Color.WHITE
                out.drawText(pet.name, x + 14, y + 20, paint)
                out.drawText("$hostLabel  ·  $age", x + 14, y + 38, paint)
                paint.color = Color.BLACK
            }
            File(context.cacheDir, "sequence-$index.png").outputStream().use {
                check(board.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
        }
        fun release() { scope.cancel(); a.recycle(); b.recycle(); empty.recycle() }
    }

    @Test fun hidingEitherHostEndsTheCurrentPress(): Unit = runBlocking {
        val failures = mutableListOf<String>()
        val pending = PetView::class.java.getDeclaredField("isTouchPending").apply { isAccessible = true }
        val own = PetView::class.java.getDeclaredField("behaviorOwnsTouch").apply { isAccessible = true }
        val tracker = PetView::class.java.getDeclaredField("velocityTracker").apply { isAccessible = true }
        withContext(Dispatchers.Main) {
            for (pet in roster) for (stage in PetStage.entries) {
                val view = context.replayDesktop(pet, stage, 192)
                val scene = HomeSceneView(context).apply { reviewSeed = 42; layout(0, 0, 1000, 760) }
                try {
                    scene.loadPet(pet, stage)
                    var taps = 0
                    scene.setOnClickListener { taps++ }
                    touch(scene, MotionEvent.ACTION_DOWN, 500f)
                    scene.pause()
                    view.layoutParams = WindowManager.LayoutParams(240, 240).apply { x = 340; y = 1100 }
                    view.layout(0, 0, 240, 240)
                    view.resumeAnimation()
                    view.awaitInstinctActor()
                    touch(view, MotionEvent.ACTION_DOWN, 110f)
                    check(pending.getBoolean(view) || own.getBoolean(view))
                    view.pauseAnimation()
                    if (pending.getBoolean(view) || own.getBoolean(view) || tracker.get(view) != null)
                        failures += "$pet $stage stale touch"
                    scene.resume()
                    touch(scene, MotionEvent.ACTION_UP, 500f)
                    if (taps > 0) failures += "$pet $stage stale room tap"
                    view.resumeAnimation()
                    if (touch(view, MotionEvent.ACTION_UP, 110f)) failures += "$pet $stage stale desktop release"
                    touch(view, MotionEvent.ACTION_DOWN, 110f)
                    touch(view, MotionEvent.ACTION_MOVE, 220f)
                    view.pauseAnimation()
                    if (view.state == PetState.DRAGGING) failures += "$pet $stage stuck drag"
                } finally { view.releaseReplay(); scene.releasePet() }
            }
        }
        check(failures.isEmpty()) { "${failures.size} failures: ${failures.take(5)}" }
    }

    @Test fun careEndsAutonomousPlayButPreservesRest(): Unit = runBlocking {
        val field = HomeSceneView::class.java.getDeclaredField("motion").apply { isAccessible = true }
        withContext(Dispatchers.Main) {
            for (pet in roster) for (stage in PetStage.entries) {
                val scene = HomeSceneView(context).apply { reviewSeed = 42; layout(0, 0, 1000, 760) }
                try {
                    scene.loadPet(pet, stage)
                    val motion = field.get(scene) as CompanionMotion
                    motion.context = CompanionIntentContext(hasToy = true)
                    motion.finishExcursion(false)
                    motion.approachToy()
                    motion.advance(.05f, motion.x, 500f, 1f, 80, toyY = motion.y)
                    check(motion.activity == CompanionActivity.PLAY) { "$pet $stage setup" }
                    val x = motion.x
                    val y = motion.y
                    scene.beginCarePresentation()
                    scene.onCareCompleted(pet.name.lowercase(), CareSceneAction.PET)
                    check(motion.activity == CompanionActivity.OBSERVE && motion.x == x && motion.y == y) {
                        "$pet $stage resumed old game or moved"
                    }
                    motion.advanceScheduledRest(true, .05f)
                    scene.beginCarePresentation()
                    check(motion.activity == CompanionActivity.REST) { "$pet $stage interrupted sleep" }
                } finally { scene.releasePet() }
            }
        }
    }

    @Test fun gingerKeepsHerLastYarnHeadingAfterCare(): Unit = runBlocking {
        val apply = PetView::class.java.getDeclaredMethod("applyYarnFrame", GingerYarnDesktopFrame::class.java)
            .apply { isAccessible = true }
        val finish = PetView::class.java.getDeclaredMethod("finishDesktopCare", CareSceneAction::class.java,
            CareSceneResult::class.java).apply { isAccessible = true }
        withContext(Dispatchers.Main) {
            for (stage in PetStage.entries) {
                val view = context.replayDesktop(PetType.GINGER, stage, 192)
                try {
                    view.layoutParams = WindowManager.LayoutParams(240, 240).apply { x = 340; y = view.bounds.floor }
                    view.layout(0, 0, 240, 240)
                    view.resumeAnimation()
                    val actor = view.awaitInstinctActor()
                    for (left in listOf(false, true)) {
                        apply.invoke(view, GingerYarnDesktopFrame(340f, view.bounds.floor.toFloat(), 300f, 600f, 0f, left))
                        finish.invoke(view, CareSceneAction.PLAY, null)
                        repeat(6) {
                            check(actor.facingLeft == left) { "Ginger $stage heading changed at $it" }
                            actor.updateIdle(1f / 60)
                        }
                    }
                } finally { view.releaseReplay() }
            }
        }
    }

    private fun touch(view: android.view.View, action: Int, x: Float): Boolean {
        val now = SystemClock.uptimeMillis()
        val event = MotionEvent.obtain(now, now, action, x, 120f, 0)
        return try { view.onTouchEvent(event) } finally { event.recycle() }
    }
}
