package com.pixelpals.app.core.motion

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import kotlin.math.PI
import kotlin.math.sin

/** Visual direction only. Persistence and eligibility belong to the host. */
internal enum class SpecialKind { ANNIVERSARY, AFFECTION, REDISCOVER }

internal data class PauseAccent(val kind: Kind, val strength: Float, val special: SpecialKind? = null) {
    enum class Kind { SETTLE, NESTLE, INSPECT, PLAY }
}

/** A gesture borrows the current footprint. Native travel resumes from the same pose and distance. */
internal class PauseGesture(
    val pet: PetType,
    stage: PetStage,
    val gentle: Boolean,
    val accent: PauseAccent? = null,
    val chapter: InstinctChapter? = null,
    val ritual: PauseRitual? = null,
) {
    val baby: Boolean = stage == PetStage.BABY
    val scene: PauseScene? = chapter?.let { PauseScene(pet, baby, it) }
    private val poses: IntArray = ritual?.poses ?: scene?.poses ?: when (pet) {
        PetType.YUKI -> when {
            gentle -> if (baby) intArrayOf(0, 1, 3, 0) else intArrayOf(0, 2, 3, 0)
            baby -> intArrayOf(0, 1, 11, 3, 8, 8, 10, 0)
            else -> intArrayOf(0, 2, 9, 9, 8, 10, 0)
        }
        // Only coiled poses. Frames 4–15 are distance-driven locomotion.
        PetType.MENTA -> when {
            gentle -> if (baby) intArrayOf(0, 1, 3, 0) else intArrayOf(0, 2, 1, 0)
            baby -> intArrayOf(0, 1, 2, 1, 3, 2, 1, 0)
            else -> intArrayOf(0, 2, 1, 2, 3, 0)
        }
        PetType.TELA -> when {
            gentle -> if (baby) intArrayOf(0, 1, 2, 0) else intArrayOf(0, 2, 3, 0)
            baby -> intArrayOf(0, 1, 33, 2, 33, 1, 0)
            else -> intArrayOf(0, 2, 33, 33, 2, 3, 0)
        }
        else -> error("No pause gesture for $pet")
    }
    private val response: IntArray? = when (accent?.kind) {
        PauseAccent.Kind.SETTLE -> when (pet) {
            PetType.YUKI -> if (baby) intArrayOf(0, 1, 3, 3, 0) else intArrayOf(0, 2, 3, 3, 0)
            PetType.MENTA -> if (baby) intArrayOf(0, 2, 3, 3, 1, 0) else intArrayOf(0, 1, 3, 3, 0)
            else -> if (baby) intArrayOf(0, 1, 33, 33, 1, 0) else intArrayOf(0, 2, 3, 3, 0)
        }
        PauseAccent.Kind.NESTLE -> when (pet) {
            PetType.YUKI -> if (baby) intArrayOf(0, 1, 8, 8, 3, 0) else intArrayOf(0, 9, 9, 10, 0)
            PetType.MENTA -> if (baby) intArrayOf(0, 1, 2, 2, 3, 0) else intArrayOf(0, 2, 1, 1, 0)
            else -> if (baby) intArrayOf(0, 33, 1, 33, 1, 0) else intArrayOf(0, 1, 33, 2, 0)
        }
        PauseAccent.Kind.INSPECT -> when (pet) {
            PetType.YUKI -> if (baby) intArrayOf(0, 1, 2, 1, 2, 0) else intArrayOf(0, 2, 2, 1, 0)
            PetType.MENTA -> if (baby) intArrayOf(0, 2, 1, 2, 1, 0) else intArrayOf(0, 1, 2, 1, 0)
            else -> if (baby) intArrayOf(0, 2, 1, 2, 3, 0) else intArrayOf(0, 3, 2, 1, 0)
        }
        PauseAccent.Kind.PLAY -> when (pet) {
            PetType.YUKI -> if (baby) intArrayOf(0, 11, 8) else intArrayOf(0, 9, 8)
            PetType.MENTA -> if (baby) intArrayOf(0, 2, 1) else intArrayOf(0, 1, 2)
            else -> if (baby) intArrayOf(0, 33, 1) else intArrayOf(0, 2, 33)
        }
        null -> null
    }
    private val responseDuration: Float = when (accent?.kind) {
        PauseAccent.Kind.SETTLE -> 1.8f + .7f * accent.strength
        PauseAccent.Kind.NESTLE -> 1.55f + .65f * accent.strength
        PauseAccent.Kind.INSPECT -> 1.65f + .45f * accent.strength
        PauseAccent.Kind.PLAY -> .85f - .28f * accent.strength
        null -> 0f
    } * if (baby) 1.12f else 1f
    private val playDuration: Float = ritual?.duration ?: scene?.duration ?: when (pet) {
        PetType.YUKI -> if (gentle) 1.65f else if (baby) 2.85f else 2.35f
        PetType.MENTA -> if (gentle) 1.90f else if (baby) 2.55f else 3.10f
        else -> if (gentle) 1.85f else if (baby) 2.95f else 3.35f
    }
    val plays: Boolean = accent == null || accent.kind == PauseAccent.Kind.PLAY
    val duration: Float = responseDuration + if (plays) playDuration else 0f
    private var elapsed: Float = 0f
    val momentProgress: Float get() = (elapsed / duration).coerceIn(0f, 1f)
    val responding: Boolean get() = elapsed < responseDuration
    val progress: Float get() = if (responding) elapsed / responseDuration
        else ((elapsed - responseDuration) / playDuration).coerceIn(0f, 1f)
    val frame: Int get() {
        val clip: IntArray = if (responding) requireNotNull(response) else poses
        return clip[(progress * clip.size).toInt().coerceAtMost(clip.lastIndex)]
    }
    // Adult Yuki's happy cells use a wider camera (205–208 px tall vs 228 at rest).
    // Both clips end at row 233. Preserve that support while matching the idle camera.
    val cameraScale: Float get() = if (pet == PetType.YUKI && !baby && frame in 8..11) 228f / 206f else 1f
    val ground: Float get() = if (pet == PetType.YUKI && !baby) 233f / 256f else .90f

    // Positive rotation follows the mint leaf. Turn around the base of the coil.
    val tilt: Float get() {
        if (pet != PetType.MENTA) return 0f
        val angle: Float = progress * PI.toFloat()
        if (responding) return when (accent?.kind) {
            PauseAccent.Kind.SETTLE -> 1.5f * sin(angle)
            PauseAccent.Kind.NESTLE -> (if (baby) 6f else 4f) * sin(angle)
            PauseAccent.Kind.INSPECT -> (if (baby) 7f else 5f) * sin(angle) * sin(angle * 2f)
            else -> -4f * sin(angle)
        }
        ritual?.let { return it.lean(progress) }
        scene?.let { return it.lean(progress) }
        return sin(angle) * sin(angle * if (baby && !gentle) 4f else 2f) *
            if (gentle) 3f else if (baby) 8f else 6f
    }

    fun advance(dt: Float): Boolean {
        elapsed += dt.coerceIn(0f, .1f)
        return elapsed < duration
    }

    companion object {
        const val STORY_ENERGY: Int = 60
        fun supports(pet: PetType): Boolean = pet == PetType.YUKI || pet == PetType.MENTA || pet == PetType.TELA
    }
}

/** Hosts share the checkpoint, never the pose or elapsed time of the other view. */
internal interface PauseChapters {
    fun begin(afterPlay: Boolean, energy: Int = 100): InstinctChapter?
    fun finishPause(): PauseAccent?
    fun cancel()
}

/** Per-view alternation. Only a completed, uninterrupted scene commits a chapter. */
internal class PauseRoutine(
    private val pet: PetType,
    private val stage: PetStage,
    private val clock: InstinctClock,
    private val story: PauseChapters? = null,
    private val canTellStory: () -> Boolean = { true },
    private val claimRitual: () -> Boolean = { false },
    private val recall: (Int) -> PauseAccent? = { null },
    private val claim: () -> PauseAccent? = { null },
) {
    var gesture: PauseGesture? = null
        private set
    var waiting: Boolean = false
        private set
    private var gentleNext: Boolean = false

    fun cancel(): Unit {
        if (gesture?.chapter != null) story?.cancel()
        gesture = null
        waiting = false
        clock.onHostHidden()
    }

    /** A direct answer uses only the planted poses, without booking a story or a ritual. */
    fun respond(accent: PauseAccent): Unit = start(accent, gentle = true)

    fun inspect(): Unit {
        start(PauseAccent(PauseAccent.Kind.INSPECT, .85f), gentle = true)
    }

    private fun start(accent: PauseAccent?, gentle: Boolean, chapter: InstinctChapter? = null,
                      ritual: PauseRitual? = null): Unit {
        gesture = PauseGesture(pet, stage, gentle && chapter == null, accent, chapter, ritual)
        waiting = false
        clock.started()
    }

    fun advance(dt: Float, allowed: Boolean, stopped: Boolean, energy: Int): Boolean {
        if (!allowed || energy < 45) {
            cancel()
            return false
        }
        val current: PauseGesture? = gesture
        if (current != null) {
            if (!stopped || energy < PauseGesture.STORY_ENERGY && !current.gentle ||
                (current.chapter != null || current.ritual != null) && !canTellStory()) {
                cancel()
                return false
            }
            if (current.advance(dt)) return true
            if (current.plays) gentleNext = !current.gentle
            val closing: PauseAccent? = when {
                current.ritual != null -> PauseAccent(PauseAccent.Kind.NESTLE, 1f)
                current.chapter != null -> story?.finishPause()
                else -> null
            }
            // A closing greeting does not generate a new emotion, claim, or cooldown.
            gesture = closing?.let { PauseGesture(pet, stage, gentle = true, accent = it) }
            return gesture != null
        }
        waiting = clock.due(dt, true)
        if (!waiting || !stopped) return false
        // Claim only once the visible host can begin. A quiet response preserves alternation.
        val accent: PauseAccent? = claim()
        val gentle: Boolean = when (accent?.kind) {
            null -> gentleNext
            PauseAccent.Kind.PLAY -> false
            else -> true
        }
        val afterPlay: Boolean = accent?.kind == PauseAccent.Kind.PLAY
        val ready = (accent == null || afterPlay) && energy >= PauseGesture.STORY_ENERGY && canTellStory()
        // Reserve only once stopped. A pending emotional response keeps its own turn.
        if (ready && accent == null && claimRitual()) {
            start(null, gentle = false, ritual = PauseRitual(pet, stage))
            return true
        }
        if (ready && accent == null) recall(energy)?.let {
            start(it, gentle = it.kind != PauseAccent.Kind.PLAY)
            return true
        }
        val chapter = if (ready) story?.begin(afterPlay, energy) else null
        if (ready && accent == null && chapter == null && story != null) {
            val choice: IdleActivity = clock.idle.choose(stage, energy)
            clock.idle.started(choice)
            val kind: PauseAccent.Kind? = when (choice) {
                IdleActivity.LOOK -> PauseAccent.Kind.INSPECT
                IdleActivity.RELAX -> PauseAccent.Kind.SETTLE
                IdleActivity.CONNECT -> PauseAccent.Kind.NESTLE
                IdleActivity.OUTING -> null
            }
            if (kind != null) {
                start(PauseAccent(kind, .65f), gentle = true)
                return true
            }
        }
        start(accent, energy < PauseGesture.STORY_ENERGY || gentle, chapter)
        return true
    }
}
