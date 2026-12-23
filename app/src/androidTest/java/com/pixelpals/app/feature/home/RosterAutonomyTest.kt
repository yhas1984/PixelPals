package com.pixelpals.app.feature.home

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.WindowManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.PetView
import com.pixelpals.app.core.domain.PetState
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.motion.SeededPetRandom
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.database.CompanionHomeEntity
import com.pixelpals.app.database.HomeDecorationEntity
import com.pixelpals.app.feature.overlay.behavior.FlyingBehavior
import com.pixelpals.app.feature.overlay.behavior.GingerBehavior
import com.pixelpals.app.status.CareAction
import com.pixelpals.app.status.PetMood
import com.pixelpals.app.status.PetStatusSnapshot
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

/** Sample autonomous decisions after today's story, without forcing a pose or advancing a cooldown. */
@RunWith(AndroidJUnit4::class)
class RosterAutonomyTest {
    private val context = IsolatedHomeContext(InstrumentationRegistry.getInstrumentation().targetContext)
    private val store = context.getSharedPreferences("pixelpals_companion", Context.MODE_PRIVATE)
    private val record = InstrumentationRegistry.getArguments().getString("recordAutonomy") == "true"
    private val roster = listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI, PetType.MOKI, PetType.TARO,
        PetType.PATITO, PetType.BLOOP, PetType.ANGEL, PetType.DIABLILLO, PetType.YUKI, PetType.MENTA, PetType.TELA)
    private val rows = StringBuilder("pet,stage,host,startsMs,decisions\n")
    private val errors = mutableListOf<String>()
    private val label = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { textSize = 13f }
    private val field = HomeSceneView::class.java.getDeclaredField("actor").apply { isAccessible = true }
    private val plan = DailyRoutine::class.java.getDeclaredField("plan").apply { isAccessible = true }
    private val update = PetView::class.java.getDeclaredMethod("update", Float::class.javaPrimitiveType)
        .apply { isAccessible = true }
    private fun desktopField(name: String) = PetView::class.java.getDeclaredField(name).apply { isAccessible = true }
    @After fun cleanup(): Unit = context.clearPreferences()

    @Test fun social(): Unit = sample(0)
    @Test fun ground(): Unit = sample(1)
    @Test fun flight(): Unit = sample(2)
    @Test fun pauses(): Unit = sample(3)

    private fun sample(group: Int): Unit = runBlocking {
        check(roster.toSet() == PetType.entries.toSet())
        CompanionPreferences(context).apply {
            reducedMotion = false
            restSchedule = restSchedule.copy(enabled = false, followDoNotDisturb = false)
        }
        val sheet = if (record) Bitmap.createBitmap(2048, 2048, Bitmap.Config.ARGB_8888) else null
        try {
            withContext(Dispatchers.Main) {
                for (i in group * 3 until group * 3 + 3) for ((j, stage) in PetStage.entries.withIndex()) {
                    val pet = roster[i]
                    val status = PetStatusSnapshot(pet.name.lowercase(), 91, 85, 80, 90, 35,
                        PetMood.HAPPY, 1, 10, CareAction.PLAY, 1)
                    val home = CompanionHomeEntity(status.petId)
                    val index = 4 * i + j
                    val key = InstinctStory.keyFor(pet)
                    val completed = "CONFIDENCE:${System.currentTimeMillis()}"
                    store.edit().putString(key, completed).apply()
                    room(pet, stage, sheet, index, home, status)
                    desktop(pet, stage, sheet, index + 2, home, status)
                    check(store.getString(key, null) == completed) { "$pet advanced a closed chapter" }
                }
            }
        } finally {
            sheet?.recycle()
            File(context.cacheDir, "autonomy-$group.csv").writeText(rows.toString())
        }
        check(errors.isEmpty()) { errors.joinToString() }
    }

    private fun seed(routine: DailyRoutine?) {
        if (routine == null) return
        DailyRoutine::class.java.getDeclaredField("random").apply { isAccessible = true }.set(routine, SeededPetRandom(23))
        DailyRoutine::class.java.getDeclaredField("hour").apply { isAccessible = true }.set(routine, { 14 })
    }

    private fun daily(routine: DailyRoutine): String? =
        if (routine.current == null) null else (plan.get(routine) as? Enum<*>)?.name

    private suspend fun room(pet: PetType, stage: PetStage, sheet: Bitmap?, index: Int,
                             home: CompanionHomeEntity, status: PetStatusSnapshot) {
        val scene = HomeSceneView(context)
        val frame = Bitmap.createBitmap(1000, 760, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(frame)
        try {
            scene.layout(0, 0, 1000, 760)
            scene.reviewHour = 14
            if (!CompanionBond.supports(pet)) scene.reviewSeed = 42
            scene.temperatureReader = { 34f }
            scene.onInvitation = {}
            scene.loadPet(pet, stage)
            scene.reviewSeed = null
            scene.home = home
            scene.invitationStatus = status
            scene.setMemoryHistory(pet, emptyList())
            seed(scene.routine)
            if (pet == PetType.TARO) scene.placements = listOf(HomeDecorationEntity(status.petId, "pinwheel", 4, 2))
            val area = field.get(scene) as RectF
            var now = 100_000L
            scene.elapsedRealtime = { now }
            if (CompanionBond.supports(pet)) {
                scene.initiative = CompanionInitiative(pet, InvitationMemory(SeededPetRandom(19)), { now }, { 14 })
                val motion = HomeSceneView::class.java.getDeclaredField("motion").apply { isAccessible = true }
                    .get(scene) as CompanionMotion
                CompanionMotion::class.java.getDeclaredField("selector").apply { isAccessible = true }
                    .set(motion, CompanionIntentSelector(kotlin.random.Random(42)))
            }
            val routine = scene.routine
            observe(pet, stage, sheet, index, false, {
                now += 50L
                scene.advanceScene(50L)
                val instinct = scene.instinct
                if (routine != null) daily(routine) else if (instinct?.active == true)
                    instinct.expression?.effect?.emotion?.name ?: instinct.gesture?.accent?.kind?.name ?:
                        (instinct.gesture?.gentle ?: instinct.flight?.gentle)?.let { if (it) "GENTLE" else "ACTIVE" }
                        ?: pet.name
                else null
            }) { out ->
                scene.draw(canvas)
                val x = (area.centerX() - 208).toInt().coerceIn(0, 584)
                val y = (area.centerY() - 208).toInt().coerceIn(0, 344)
                out.drawBitmap(frame, android.graphics.Rect(x, y, x + 416, y + 416), RectF(0f, 0f, 226f, 226f), label)
            }
            check(status == scene.invitationStatus)
            scene.pause()
            check(scene.instinct?.active != true)
        } finally { scene.releasePet(); frame.recycle() }
    }

    private suspend fun desktop(pet: PetType, stage: PetStage, sheet: Bitmap?, index: Int,
                                home: CompanionHomeEntity, status: PetStatusSnapshot) {
        val view = context.replayDesktop(pet, stage, 192, SeededPetRandom(12))
        val side = PetArtworkScale.overlayWindowSize(pet, 192, stage)
        val window = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(window)
        try {
            view.windowX = 340
            view.windowY = if (pet in roster.subList(6, 9)) 560 else view.bounds.floor
            view.layoutParams = WindowManager.LayoutParams(side, side).apply { x = view.windowX; y = view.windowY }
            view.layout(0, 0, side, side)
            view.draw(canvas)
            val actor = view.awaitInstinctActor()
            if (actor is GingerBehavior) withTimeout(5000) { while (!actor.hasBondArtwork) delay(25) }
            view.setCompanionHome(home, emptyList())
            view.petStatus = status
            view.onBatteryTemperatureChanged(34f)
            view.state = PetState.IDLE
            actor.reset()
            view.hideBubble()
            desktopField("isAnimating").setBoolean(view, true)
            view.onCareAffordance = { error("Autonomous care") }
            val routine = view.routine
            seed(routine)
            var now = 100_000L
            if (routine != null) view.initiative = CompanionInitiative(pet,
                InvitationMemory(SeededPetRandom(19)), { now }, { 14 })
            observe(pet, stage, sheet, index, true, {
                now += 50L
                update.invoke(view, .05f)
                if (routine != null) daily(routine)
                else view.instinctExpression?.effect?.emotion?.name ?: actor.pauseRoutine?.gesture?.accent?.kind?.name ?:
                    (actor.pauseRoutine?.gesture?.gentle ?: (actor as? FlyingBehavior)?.gesture?.gentle)?.let {
                        if (it) "GENTLE" else "ACTIVE"
                    } ?: if (actor.instinctActive) pet.name else null
            }) { out ->
                window.eraseColor(Color.TRANSPARENT)
                view.draw(canvas)
                out.drawBitmap(window, null, RectF(0f, 0f, 226f, 226f), label)
            }
            check(status == view.petStatus)
            view.pauseAnimation()
            check(!actor.instinctActive && view.instinctExpression == null)
        } finally { view.releaseReplay(); window.recycle() }
    }

    private fun observe(pet: PetType, stage: PetStage, sheet: Bitmap?, index: Int, desktop: Boolean,
                        tick: () -> String?, draw: (Canvas) -> Unit) {
        val host = if (desktop) "Escritorio" else "Inicio"
        val age = if (stage == PetStage.BABY) "Bebé" else "Adulto"
        val canvas = sheet?.let(::Canvas)
        sheet?.eraseColor(Color.rgb(33, 37, 58))
        val choices = mutableListOf<String>()
        val times = mutableListOf<Int>()
        var playing = false
        var left = 0
        var frame = 0
        for (i in 1..24_000) {
            val decision = tick()
            if (!playing && decision != null) {
                choices += decision
                times += 50 * i
                if (choices.size <= 3) left = if (choices.size == 3) 20 else 22
            }
            playing = decision != null
            if (left > 0 && canvas != null && (50 * i - times.last()) % 100 == 0) {
                canvas.save()
                canvas.translate(frame % 8 * 256f, frame / 8 * 256f)
                label.color = Color.WHITE
                canvas.drawText("$pet · $host · $age", 8f, 18f, label)
                label.color = Color.rgb(255, 215, 149)
                val time = "${times.last() / 1000}s"
                canvas.drawText(time, 246f - label.measureText(time), 18f, label)
                canvas.translate(15f, 26f)
                canvas.clipRect(0f, 0f, 226f, 226f)
                draw(canvas)
                canvas.restore()
                frame++
                left--
            }
            if (choices.size == 6) break
        }
        rows.appendLine("$pet,$age,$host,${times.joinToString("|")},${choices.joinToString("|")}")
        val minimum = if (CompanionBond.supports(pet)) 3 else 4
        if (choices.size < 6 || choices.toSet().size < minimum || choices.zipWithNext().any { it.first == it.second }) {
            errors += "$pet $age $host $choices"
        }
        if (sheet != null) check(frame == 64) { "$pet $age $host only $frame samples" }
        if (sheet != null) File(context.cacheDir, "sequence-$index.png").outputStream().use {
            check(sheet.compress(Bitmap.CompressFormat.PNG, 100, it))
        }
    }
}
