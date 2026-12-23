package com.pixelpals.app.feature.home

import android.os.SystemClock
import com.pixelpals.app.core.care.PetCondition
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.CorgiExpression
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.status.CareAction
import com.pixelpals.app.status.PetStatusSnapshot
import kotlin.math.PI
import kotlin.math.sin

/** Session-only pacing, shared by both surfaces. Never persists or grants care. */
internal class SignalHistory {
    private val next: LongArray = LongArray(PetType.entries.size)
    fun claim(pet: PetType, now: Long): Boolean {
        if (now < next[pet.ordinal]) return false
        next[pet.ordinal] = now + 120_000L
        return true
    }
    companion object {
        val shared: SignalHistory = SignalHistory()
    }
}

/** Needs use the repository's recommendation. Social signals follow existing invitations. */
internal class CompanionSignals(
    private val pet: PetType,
    private val stage: PetStage,
    private val history: SignalHistory = SignalHistory.shared,
    private val clock: () -> Long = SystemClock::elapsedRealtime,
) {
    private val id: String = pet.name.lowercase()
    private var candidate: CareSceneAction? = null
    private var visible: Float = 0f
    private var expiresAt: Long = 0L
    var action: CareSceneAction? = null
        private set
    var seconds: Float = 0f
        private set
    val isNeed: Boolean get() = action == CareSceneAction.FEED || action == CareSceneAction.CLEAN ||
        action == CareSceneAction.REST
    val poseTime: Float get() = seconds * if (stage == PetStage.BABY) 1.12f else 1f
    val duration: Float get() = if (isNeed) 4.6f else 2.8f
    val light: Float get() = when (action) {
        CareSceneAction.REST -> 1f - .72f * sin(PI.toFloat() * seconds / duration)
        CareSceneAction.FEED -> 1f + .5f * sin(PI.toFloat() * seconds / duration)
        else -> 1f
    }

    fun need(status: PetStatusSnapshot?): CareSceneAction? {
        if (status == null || status.petId != id || !CompanionBond.supports(pet) || status.energy <= 25 ||
            (status.condition != PetCondition.HEALTHY && status.condition != PetCondition.AT_RISK)) return null
        return when (status.dominantSuggestion) {
            CareAction.FEED -> CareSceneAction.FEED
            CareAction.CLEAN -> CareSceneAction.CLEAN
            CareAction.REST -> CareSceneAction.REST
            else -> null
        }
    }

    /** Revalidate at input time too, including a tap arriving between two frames. */
    fun currentNeed(status: PetStatusSnapshot?): CareSceneAction? =
        action?.takeIf { isNeed && it == need(status) && clock() < expiresAt }

    fun invalidateNeed(status: PetStatusSnapshot?): Unit {
        if (isNeed && currentNeed(status) == null) clear()
    }

    fun clear(): Unit {
        candidate = null
        visible = 0f
        action = null
        seconds = 0f
    }

    fun invite(offer: Invitation): Unit {
        clear()
        action = offer.action
        expiresAt = clock() + (duration * 1000).toLong()
    }

    /** A busy actor can finish a stride. A signal may only start from a planted pose. */
    fun advance(delta: Float, status: PetStatusSnapshot?, planted: Boolean, offer: Invitation?): Boolean {
        val dt: Float = delta.coerceIn(0f, .1f)
        val requested: CareSceneAction? = need(status)
        if (action != null) {
            seconds += dt
            if (seconds >= duration || clock() >= expiresAt ||
                (if (isNeed) requested != action else offer?.action != action || requested != null)) clear()
            return false
        }
        if (candidate != requested) {
            candidate = requested
            visible = 0f
        }
        if (requested == null || offer != null) return false
        visible += dt
        // Even a fully bonded pet only stands still for two seconds during GREET.
        if (!planted || visible < 1.9f) return false
        visible = 0f
        val now: Long = clock()
        if (!history.claim(pet, now)) return false
        action = requested
        expiresAt = now + (duration * 1000).toLong()
        seconds = 0f
        return true
    }

    /** The same source cells are used by both cameras. A look back closes the request. */
    val frame: Int get() {
        val t: Float = poseTime
        return when (pet) {
            PetType.CORGI -> when {
                action == CareSceneAction.REST && t in .5f..<2.2f -> CorgiExpression.BLINK.frameAt(t - .5f)
                action == CareSceneAction.FEED && t in .65f..<1.45f -> CorgiExpression.SNIFF.frameAt(t - .65f)
                t in 1.9f..<3f && action != CareSceneAction.REST -> CorgiExpression.LOOK.frameAt(t - 1.9f)
                else -> 0
            }
            PetType.GINGER -> when {
                action == CareSceneAction.CLEAN && (t in .6f..<1.05f || t in 1.28f..<1.8f) -> 1
                action != CareSceneAction.REST && t in 2.1f..<2.67f -> 16
                else -> 0
            }
            PetType.LUMI -> when {
                action == CareSceneAction.REST && t in .9f..<2.25f -> 2
                action == CareSceneAction.REST && t in .5f..<2.6f -> 1
                action == CareSceneAction.CLEAN && t in .8f..<1.35f -> 2
                t in 2.1f..<2.33f -> 2
                t in 2.33f..<3f -> 3
                else -> 0
            }
            else -> 0
        }
    }
    val gingerYawn: Boolean get() = pet == PetType.GINGER && action == CareSceneAction.REST && poseTime in .4f..<2.2f
    val gesture: String? get() = when {
        frame != 0 -> null
        action == CareSceneAction.CLEAN -> "shake"
        action == CareSceneAction.FEED -> "sniff"
        action == CareSceneAction.REST -> "drowsy"
        else -> null
    }
    val jointTime: Float get() = when (frame) {
        22 -> poseTime - 2.2f
        16 -> poseTime - 1.91f
        else -> poseTime
    }
}
