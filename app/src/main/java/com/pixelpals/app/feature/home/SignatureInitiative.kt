package com.pixelpals.app.feature.home

import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.status.PetMood
import com.pixelpals.app.status.PetStatusSnapshot

/** A null rhythm on a visit means the player asked for the original choreography. */
internal enum class SignatureRhythm(val tempo: Float, val amplitude: Float) {
    GENTLE(.84f, .74f), CURIOUS(1f, 1f), LIVELY(1.13f, 1.12f)
}

internal data class SignatureContext(
    val personality: LearnedPersonality,
    val feeling: EmotionalEffect?,
    val habit: CareSceneAction?,
    val familiar: Boolean,
    val hour: Int,
    val memory: FurnitureMemory = FurnitureMemory(),
)

/** Only eligible, visible room time accrues. Reconsider context at a free pause, never during a gesture. */
internal class SignatureInitiative(private val pet: PetType, private val stage: PetStage) {
    private enum class Interest(val energy: Int) { ACTIVE(61), EXPLORE(54), QUIET(46) }
    private val interest: Interest = when (pet) {
        PetType.CORGI, PetType.GINGER, PetType.YUKI, PetType.DIABLILLO, PetType.PATITO -> Interest.ACTIVE
        PetType.LUMI, PetType.MOKI, PetType.TELA, PetType.TARO -> Interest.EXPLORE
        PetType.BLOOP, PetType.ANGEL, PetType.MENTA -> Interest.QUIET
    }
    private val baby: Boolean = stage == PetStage.BABY
    private val energyFloor: Int = interest.energy + if (baby) 4 else 0
    private var visibleSeconds: Float = 0f
    private var nextCheck: Float = EARLIEST

    fun eligible(status: PetStatusSnapshot?, energy: Int): Boolean =
        status != null && minOf(energy, status.energy) >= energyFloor && InstinctExpression.eligible(pet, status)

    fun elapse(seconds: Float): Unit {
        visibleSeconds += seconds.coerceIn(0f, .1f)
    }

    val ready: Boolean get() = visibleSeconds >= nextCheck

    fun defer(): Unit {
        visibleSeconds = 0f
        nextCheck = EARLIEST
    }

    fun consider(status: PetStatusSnapshot, energy: Int, context: SignatureContext?): SignatureRhythm? {
        if (!ready || !eligible(status, energy)) return null
        nextCheck = visibleSeconds + 4f
        if (context == null) return null
        val available: Int = minOf(energy, status.energy)
        val quietHour: Boolean = context.hour < 7 || context.hour >= 21
        val feeling: EmotionalEffect? = context.feeling
        val excitement: Float = when (feeling?.emotion) {
            CompanionEmotion.EXCITED -> feeling.strength
            CompanionEmotion.SERENE -> -feeling.strength
            CompanionEmotion.CLOSE -> -.5f * feeling.strength
            CompanionEmotion.CURIOUS, null -> 0f
        }
        val temperament: Float = with(context.personality) { strength * (play - calm - .4f * affection) }
        val enthusiasm: Float = when (status.mood) {
            PetMood.EXCITED -> .75f
            PetMood.BORED -> .4f
            else -> 0f
        }
        // The remembered tone only guides a neutral moment. Current feelings take priority.
        val recall: Float = if (feeling == null && status.mood == PetMood.HAPPY) when (context.memory.feeling) {
            CompanionEmotion.EXCITED -> .55f
            CompanionEmotion.SERENE, CompanionEmotion.CLOSE -> -.4f
            else -> 0f
        } else 0f
        val drive: Float = recall * context.memory.intensity + excitement + .65f * temperament + enthusiasm + (available - 75) / 40f
        val wait: Float = delay(context, quietHour, drive)
        if (visibleSeconds < wait) return null
        return when {
            quietHour || available < 60 || drive < -.32f -> SignatureRhythm.GENTLE
            drive >= .5f && available >= 70 -> SignatureRhythm.LIVELY
            else -> SignatureRhythm.CURIOUS
        }
    }

    private fun delay(context: SignatureContext, quiet: Boolean, drive: Float): Float {
        val base: Float = if (baby) 59f else 73f
        val affinity: Float = when (interest) {
            Interest.ACTIVE -> drive * 11f - (if (quiet) 29f else 0f)
            Interest.EXPLORE -> if (context.feeling?.emotion == CompanionEmotion.CURIOUS)
                16f * context.feeling.strength else drive * 5f
            Interest.QUIET -> (if (quiet) 10f else 0f) - drive * 7f
        }
        val routine: Float = when (context.habit) {
            CareSceneAction.PLAY -> if (interest == Interest.ACTIVE) 10f else 4f
            CareSceneAction.PET -> if (interest == Interest.QUIET) 9f else -5f
            CareSceneAction.FEED, CareSceneAction.REST -> -19f
            else -> 0f
        }
        val learned: Float = if (context.familiar) 18f else 0f
        val preference: Float = if (context.memory.favorite) 9f else 0f
        return (base - affinity - routine - learned - preference).coerceIn(EARLIEST, 125f)
    }

    companion object {
        private const val EARLIEST: Float = 32f
        const val COOLDOWN_MS: Long = 150_000L
    }
}
