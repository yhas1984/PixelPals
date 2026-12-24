package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.view.WindowManager
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.PetView
import com.pixelpals.app.core.domain.PetState
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.motion.SpecialKind
import com.pixelpals.app.core.stage.ChildhoodActivity
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.data.prefs.PetGrowthStore
import com.pixelpals.app.database.AppDatabase
import com.pixelpals.app.database.CompanionHomeEntity
import com.pixelpals.app.database.CompanionJournalEntity
import com.pixelpals.app.feature.overlay.behavior.CorgiBehavior
import com.pixelpals.app.feature.overlay.behavior.GingerBehavior
import com.pixelpals.app.status.CareAction
import com.pixelpals.app.status.PetMood
import com.pixelpals.app.status.PetStatusSnapshot
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Test
import org.junit.runner.RunWith

/** Real views with independent first openings, backed by an isolated diary and growth store. */
@RunWith(AndroidJUnit4::class)
class RosterBondTest {
    private val target = InstrumentationRegistry.getInstrumentation().targetContext
    private val pets = listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI, PetType.MOKI, PetType.TARO,
        PetType.PATITO, PetType.BLOOP, PetType.ANGEL, PetType.DIABLILLO, PetType.YUKI, PetType.MENTA, PetType.TELA)
    private val labels = listOf("Mimos", "Juego", "Comida")
    private val effects = listOf(CompanionEmotion.CLOSE, CompanionEmotion.EXCITED, CompanionEmotion.SERENE)
    private val day = 86_400_000L
    private val now = System.currentTimeMillis()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { textSize = 15f }
    private val update = PetView::class.java.getDeclaredMethod("update", Float::class.javaPrimitiveType)
        .apply { isAccessible = true }
    private fun field(name: String) = PetView::class.java.getDeclaredField(name).apply { isAccessible = true }
    private val area = HomeSceneView::class.java.getDeclaredField("actor").apply { isAccessible = true }
    private val log = StringBuilder("pet,stage,host,action,days,temperament,latencyMs\n")
    private val sheet = Bitmap.createBitmap(1120, 900, Bitmap.Config.ARGB_8888)
    private val board = Canvas(sheet)

    @Test fun social() = review(0)
    @Test fun ground() = review(1)
    @Test fun flight() = review(2)
    @Test fun pauses() = review(3)

    private fun review(group: Int): Unit = runBlocking {
        check(pets.toSet() == PetType.entries.toSet())
        sheet.eraseColor(Color.rgb(31, 35, 54))
        val db = Room.inMemoryDatabaseBuilder(target, AppDatabase::class.java).build()
        try {
            for (row in 0..2) {
                val pet = pets[3 * group + row]
                val id = pet.name.lowercase()
                val action = ChildhoodActivity.entries[row]
                for (n in 1..4) db.companionDao().remember(
                    CompanionJournalEntity("$id-$n", id, "care", action.name, now - n * day))
                val history = CompanionRepository(target, db).sharedMoments(pet).first()
                check(history.size == 4) { "$pet diary not available" }
                for (desktop in listOf(false, true)) {
                    val context = IsolatedHomeContext(target)
                    try {
                        val growth = PetGrowthStore(context)
                        val prefs = CompanionPreferences(context).apply {
                            reducedMotion = false
                            restSchedule = restSchedule.copy(enabled = false, followDoNotDisturb = false)
                        }
                        check(growth.beginBaby(pet, now - 8 * day))
                        val status = PetStatusSnapshot(id, 91, 85, 80, 90, 35, PetMood.HAPPY, 1, 10, CareAction.PLAY, 1)
                        for (stage in PetStage.entries) {
                            if (stage == PetStage.ADULT) {
                                val learned = db.companionDao().childhoodActivity(id, growth.startedAt(pet), now)
                                check(growth.completeEvolution(pet, now, ChildhoodActivity.fromName(learned)))
                                check(growth.childhood(pet) == action)
                            }
                            val sample = Sample(pet, stage, desktop, row, history, status)
                            withContext(Dispatchers.Main) {
                                label(sample)
                                if (desktop) captureDesktop(context, sample) else captureRoom(context, sample)
                                val second = sample.copy(desktop = !desktop, returning = true)
                                if (desktop) captureRoom(context, second) else captureDesktop(context, second)
                            }
                            check(prefs.emotions(pet).snapshot(System.currentTimeMillis()) == null)
                        }
                    } finally { context.clearPreferences() }
                }
            }
            File(target.cacheDir, "bond-$group.png").outputStream().use {
                check(sheet.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
        } finally {
            db.close()
            sheet.recycle()
            File(target.cacheDir, "bond-$group.csv").writeText(log.toString())
        }
    }

    // Each cell is an independent first opening. The second host must see the same spent date.
    @Test fun specialMoments(): Unit = runBlocking {
        val today = LocalDate.now()
        fun at(daysAgo: Long) = today.minusDays(daysAgo).atTime(14, 15)
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        try {
            for (kind in SpecialKind.entries) for (group in 0..3) {
                // In the first trio rediscovery is an interactive toy, exercised by SignalRenderingTest.
                if (kind == SpecialKind.REDISCOVER && group == 0) continue
                sheet.eraseColor(Color.rgb(31, 35, 54))
                for (row in 0..2) for (stage in PetStage.entries) for (desktop in listOf(false, true)) {
                    val context = IsolatedHomeContext(target)
                    val pet = pets[3 * group + row]
                    val id = pet.name.lowercase()
                    try {
                        val prefs = CompanionPreferences(context).apply {
                            reducedMotion = false
                            restSchedule = restSchedule.copy(enabled = false, followDoNotDisturb = false)
                            markSeen(pet, at(0))
                        }
                        val history = if (kind != SpecialKind.REDISCOVER) emptyList() else listOf(6L, 9L).map {
                            CompanionJournalEntity("play$it", id, "care", "PLAY", at(it))
                        }
                        val status = PetStatusSnapshot(id, 91, 85, 80, 90, 35, PetMood.HAPPY, 1, 10, CareAction.PLAY, 1)
                        val sample = Sample(pet, stage, desktop, row, history, status, special = kind,
                            home = CompanionHomeEntity(id, adoptedAt = at(if (kind == SpecialKind.ANNIVERSARY) 7 else 22)))
                        withContext(Dispatchers.Main) {
                            label(sample)
                            val visit = CompanionMemory(pet, prefs) { at(0) }
                            if (desktop) captureDesktop(context, sample, visit) else captureRoom(context, sample, visit)
                            val second = CompanionMemory(pet, prefs) { at(0) }.apply { this.history = history }
                            check(second.chooseSpecial(sample.home, status) == null)
                        }
                    } finally { context.clearPreferences() }
                }
                File(target.cacheDir, "${kind.name.lowercase()}-$group.png").outputStream().use {
                    check(sheet.compress(Bitmap.CompressFormat.PNG, 100, it))
                }
            }
        } finally { sheet.recycle() }
    }

    private data class Sample(val pet: PetType, val stage: PetStage, val desktop: Boolean, val row: Int,
                              val history: List<CompanionJournalEntity>, val status: PetStatusSnapshot, val returning: Boolean = false,
                              val special: SpecialKind? = null, val home: CompanionHomeEntity = CompanionHomeEntity(status.petId)) {
        val x = (if (desktop) 560 else 0) + if (stage == PetStage.ADULT) 280 else 0
        val y = 300 * row
        val host = if (desktop) "Escritorio" else "Inicio"
        fun readyController() = if (!CompanionBond.supports(pet)) null else
            CompanionInitiative(pet, InvitationMemory(), { 0L }, { 14 }).apply {
                repeat(205) { advance(.1f, status, home, false) }
            }
    }

    private fun label(s: Sample) {
        val age = if (s.stage == PetStage.BABY) "Bebé" else "Adulto"
        paint.color = Color.WHITE
        board.drawText("${s.pet} · ${s.host} · $age", s.x + 12f, s.y + 19f, paint)
        paint.color = Color.rgb(255, 215, 149)
        val source = if (s.stage == PetStage.BABY) "Diario" else "Infancia"
        val title = when (s.special) {
            SpecialKind.ANNIVERSARY -> "Una semana juntos"
            SpecialKind.AFFECTION -> "Cariño"
            SpecialKind.REDISCOVER -> "Juego recordado"
            null -> "$source · ${labels[s.row]}"
        }
        board.drawText(title, s.x + 12f, s.y + 39f, paint)
    }

    private fun checkHandoff(s: Sample, memory: CompanionMemory, tick: () -> Unit, nextChapter: () -> Boolean) {
        check(memory.personality.days == 4 && memory.personality.temperament.gesture?.name == s.history.first().detail)
        check(memory.growth()?.stage == s.stage)
        val social = CompanionBond.supports(s.pet)
        repeat(if (social) 120 else 6000) {
            tick()
            check(memory.active == null) { "Repeated greeting in ${s.host} for ${s.pet}" }
            if (!social && nextChapter()) return
        }
        check(social) { "No regular chapter in ${s.host} for ${s.pet}" }
    }

    private fun waitForMemory(s: Sample, memory: CompanionMemory, tick: () -> Unit, active: (EmotionalEffect) -> Boolean?) {
        check(memory.personality.days == 4 && memory.personality.temperament.gesture?.name == s.history.first().detail)
        val effect = EmotionalEffect(effects[s.row], if (s.stage == PetStage.BABY) .8f else 1f)
        for (i in 1..6000) {
            tick()
            val cue = memory.active
            if (cue != null) {
                check(cue.moment.name == s.history.first().detail)
                check((cue.reunion == Reunion.CHILDHOOD) == (s.stage == PetStage.ADULT))
            } else {
                val matches = active(effect) ?: continue
                check(matches) { "Unexpected expression for ${s.pet} ${s.stage} ${s.host}" }
            }
            log.appendLine("${s.pet},${s.stage},${s.host},${s.history.first().detail},4,${memory.personality.temperament},${i * 50}")
            repeat(if (s.row == 1) 7 else 12) { tick() }
            return
        }
        error("No recall for ${s.pet} ${s.stage} ${s.host}")
    }

    private fun waitForSpecial(s: Sample, tick: () -> Unit, active: () -> SpecialKind?) {
        for (i in 1..6000) {
            tick()
            if (active() == null) continue
            repeat(20) { tick() }
            check(active() == s.special) { "Interrupted ${s.special} for ${s.pet} ${s.stage} ${s.host}" }
            return
        }
        error("Missing ${s.special} for ${s.pet} ${s.stage} ${s.host}")
    }

    private suspend fun captureRoom(context: IsolatedHomeContext, s: Sample, visit: CompanionMemory? = null) {
        val view = HomeSceneView(context)
        val frame = Bitmap.createBitmap(1000, 760, Bitmap.Config.ARGB_8888)
        try {
            view.layout(0, 0, 1000, 760)
            view.onInvitation = {}
            view.reviewHour = 14
            view.temperatureReader = { 34f }
            view.loadPet(s.pet, s.stage)
            view.home = s.home
            view.invitationStatus = s.status
            if (visit != null) {
                view.memory = visit
                view.initiative = s.readyController()
            }
            view.setMemoryHistory(s.pet, s.history)
            if (s.returning) return checkHandoff(s, requireNotNull(view.memory), { view.advanceScene(50L) }) {
                check(view.instinct?.expression == null && view.instinct?.gesture?.accent == null)
                view.instinct?.chapter != null
            }
            if (visit != null) waitForSpecial(s, { view.advanceScene(50L) }) {
                visit.active?.special?.kind ?: view.instinct?.expression?.effect?.special
                    ?: view.instinct?.gesture?.accent?.special
            } else waitForMemory(s, requireNotNull(view.memory), { view.advanceScene(50L) }) {
                expected -> view.instinct?.expression?.effect?.let { it == expected }
                    ?: view.instinct?.gesture?.accent?.let { it == expected.pauseAccent() }
            }
            view.draw(Canvas(frame))
            val bounds = area.get(view) as RectF
            val x = (bounds.centerX() - 208).toInt().coerceIn(0, 584)
            val y = (bounds.centerY() - 208).toInt().coerceIn(0, 344)
            board.drawBitmap(frame, Rect(x, y, x + 416, y + 416), Rect(s.x + 16, s.y + 46, s.x + 264, s.y + 294), paint)
            check(view.invitationStatus == s.status && view.instinct?.chapter == null)
        } finally { view.releasePet(); frame.recycle() }
    }

    private suspend fun captureDesktop(context: IsolatedHomeContext, s: Sample, visit: CompanionMemory? = null) {
        val view = context.replayDesktop(s.pet, s.stage, 192, greetingRandom(s.pet))
        val side = PetArtworkScale.overlayWindowSize(s.pet, 192, s.stage)
        val frame = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
        try {
            view.windowX = 340
            view.windowY = if (s.pet in pets.subList(6, 9)) 560 else view.bounds.floor
            view.layoutParams = WindowManager.LayoutParams(side, side).apply { x = view.windowX; y = view.windowY }
            view.layout(0, 0, side, side)
            view.draw(Canvas(frame))
            val actor = view.awaitInstinctActor()
            if (actor is GingerBehavior) withTimeout(10000) { while (!actor.hasBondArtwork) delay(25) }
            if (visit != null) {
                view.memory = visit
                view.initiative = s.readyController()
            }
            view.setCompanionHome(s.home, s.history)
            view.petStatus = s.status
            view.onBatteryTemperatureChanged(34f)
            view.state = PetState.IDLE
            view.onCareAffordance = { error("Unexpected care") }
            if (actor is CorgiBehavior) actor.resumeAfterCare(false, false, true) else actor.reset()
            view.hideBubble()
            field("isAnimating").setBoolean(view, true)
            field("ambientBubbleCooldown").setFloat(view, 100f)
            field("lastTimeGreetingCheckAt").setLong(view, System.currentTimeMillis())
            if (s.returning) return checkHandoff(s, requireNotNull(view.memory), { update.invoke(view, .05f) }) {
                check(view.instinctExpression == null && actor.pauseRoutine?.gesture?.accent == null)
                view.instinctStory?.chapter != null
            }
            if (visit != null) waitForSpecial(s, { update.invoke(view, .05f) }) {
                visit.active?.special?.kind ?: view.instinctExpression?.effect?.special
                    ?: actor.pauseRoutine?.gesture?.accent?.special
            } else waitForMemory(s, requireNotNull(view.memory), { update.invoke(view, .05f) }) {
                expected -> view.instinctExpression?.effect?.let { it == expected }
                    ?: actor.pauseRoutine?.gesture?.accent?.let { it == expected.pauseAccent() }
            }
            frame.eraseColor(Color.TRANSPARENT)
            view.draw(Canvas(frame))
            board.drawBitmap(frame, null, Rect(s.x + 16, s.y + 46, s.x + 264, s.y + 294), paint)
            check(view.petStatus == s.status && view.instinctStory?.chapter == null)
        } finally { view.releaseReplay(); frame.recycle() }
    }
}
