package com.pixelpals.app.core.stage

import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.domain.PetType

/** Product rule for one baby -> adult transition. Pure data, no Android types. */
data class GrowthRule(
    val requiredBond: Int,
    val requiredCare: List<CareSceneAction>,
    val requiredAgeDays: Int,
)

/** Derived growth state for a pet; [ready] is monotonic and [canEvolve] also requires BABY. */
data class GrowthProgress(
    val pet: PetType,
    val stage: PetStage,
    val supported: Boolean,
    val bond: Int,
    val requiredBond: Int,
    val careMask: Int,
    val requiredCare: List<CareSceneAction>,
    val completedCare: List<CareSceneAction>,
    val missingCare: List<CareSceneAction>,
    val daysTogether: Int,
    val requiredDays: Int,
    val daysRemaining: Int,
    val timeReached: Boolean,
    val bondReached: Boolean,
    val careComplete: Boolean,
    val ready: Boolean,
    val canEvolve: Boolean,
    val isAdult: Boolean,
) {
    val bondRemaining: Int get() = (requiredBond - bond).coerceAtLeast(0)
    val careCompletedCount: Int get() = completedCare.size
    val careRequiredCount: Int get() = requiredCare.size

    /** All non-time requirements are met while the week-long time gate is still open. */
    val onlyTimeMissing: Boolean
        get() = supported && !isAdult && bondReached && careComplete && !timeReached
}

sealed interface EvolutionResult {
    data class Evolved(val pet: PetType) : EvolutionResult
    data class AlreadyAdult(val pet: PetType) : EvolutionResult
    data class NotReady(val progress: GrowthProgress) : EvolutionResult
    data object Unsupported : EvolutionResult
}

/**
 * Corgi pilot growth rule: Corgi is ready when it has been together with the user
 * for at least a week (7 complete 24 h days since adoption), has reached Inseparable
 * bond (35) and has experienced the five always-available care actions at least once.
 * MEDICINE is deliberately excluded because it is only offered while sick;
 * CHECK_IN is not a care action. Growth never blocks or gates any activity and is
 * never automatic: the user still confirms and can keep the baby stage indefinitely.
 */
object GrowthRules {
    const val CORGI_REQUIRED_BOND: Int = 35
    const val CORGI_REQUIRED_AGE_DAYS: Int = 7
    const val MILLIS_PER_DAY: Long = 24L * 60L * 60L * 1000L
    const val CORGI_REQUIRED_AGE_MS: Long = CORGI_REQUIRED_AGE_DAYS * MILLIS_PER_DAY
    const val MAX_CARE_MASK: Int = 31

    val BASIC_CARE: List<CareSceneAction> = listOf(
        CareSceneAction.FEED,
        CareSceneAction.PLAY,
        CareSceneAction.PET,
        CareSceneAction.CLEAN,
        CareSceneAction.REST,
    )

    private val CORGI_RULE: GrowthRule = GrowthRule(
        requiredBond = CORGI_REQUIRED_BOND,
        requiredCare = BASIC_CARE,
        requiredAgeDays = CORGI_REQUIRED_AGE_DAYS,
    )

    fun ruleFor(pet: PetType): GrowthRule? = when (pet) {
        PetType.CORGI -> CORGI_RULE
        else -> null
    }

    fun supports(pet: PetType): Boolean = ruleFor(pet) != null

    /**
     * Growth hidden by [GrowthFeature]: unsupported for UI/evolution purposes while the
     * pet still resolves as an Adult through [PetStageRegistry].
     */
    fun disabledProgress(pet: PetType): GrowthProgress = unavailable(pet, PetStage.ADULT)

    /** One bit per supportable care action; MEDICINE and CHECK_IN are 0. */
    fun bitFor(action: CareSceneAction): Int = when (action) {
        CareSceneAction.FEED -> 1
        CareSceneAction.PLAY -> 2
        CareSceneAction.PET -> 4
        CareSceneAction.CLEAN -> 8
        CareSceneAction.REST -> 16
        CareSceneAction.MEDICINE -> 0
    }

    fun requiredMask(pet: PetType): Int =
        ruleFor(pet)?.requiredCare?.fold(0) { mask, action -> mask or bitFor(action) } ?: 0

    /**
     * Pure readiness calculation. [startedAt] is when the baby stage began (adoption)
     * and [now] is the current wall clock; the age gate uses complete 24 h days so it
     * always guarantees a full week regardless of clock time or timezone. A missing
     * [startedAt] (0) is treated as age 0; [com.pixelpals.app.data.prefs.PetGrowthStore]
     * starts the week on first read so legacy records cannot get stuck.
     */
    fun progress(
        pet: PetType,
        stage: PetStage,
        bondPoints: Int,
        careMask: Int,
        startedAt: Long,
        now: Long,
    ): GrowthProgress {
        val rule: GrowthRule? = ruleFor(pet)
        val bond: Int = bondPoints.coerceIn(0, 100)
        if (rule == null) {
            return unavailable(pet, stage).copy(bond = bond)
        }
        val safeMask: Int = careMask and requiredMask(pet)
        val completed: List<CareSceneAction> = rule.requiredCare.filter { action ->
            safeMask and bitFor(action) != 0
        }
        val missing: List<CareSceneAction> = rule.requiredCare.filter { action ->
            safeMask and bitFor(action) == 0
        }
        val requiredMs: Long = rule.requiredAgeDays * MILLIS_PER_DAY
        val elapsedMs: Long = when {
            stage == PetStage.ADULT -> requiredMs
            startedAt > 0L -> (now - startedAt).coerceAtLeast(0L)
            else -> 0L
        }
        val timeReached: Boolean = stage == PetStage.ADULT || elapsedMs >= requiredMs
        val daysTogether: Int = when {
            rule.requiredAgeDays <= 0 -> 0
            timeReached -> rule.requiredAgeDays
            else -> (elapsedMs / MILLIS_PER_DAY).toInt().coerceIn(0, rule.requiredAgeDays - 1)
        }
        val daysRemaining: Int = if (timeReached) 0 else {
            ((requiredMs - elapsedMs + MILLIS_PER_DAY - 1) / MILLIS_PER_DAY).toInt()
        }
        val bondReached: Boolean = bond >= rule.requiredBond
        val careComplete: Boolean = missing.isEmpty()
        val ready: Boolean = timeReached && bondReached && careComplete
        return GrowthProgress(
            pet = pet,
            stage = stage,
            supported = true,
            bond = bond,
            requiredBond = rule.requiredBond,
            careMask = safeMask,
            requiredCare = rule.requiredCare,
            completedCare = completed,
            missingCare = missing,
            daysTogether = daysTogether,
            requiredDays = rule.requiredAgeDays,
            daysRemaining = daysRemaining,
            timeReached = timeReached,
            bondReached = bondReached,
            careComplete = careComplete,
            ready = ready,
            canEvolve = ready && stage == PetStage.BABY,
            isAdult = stage == PetStage.ADULT,
        )
    }

    private fun unavailable(pet: PetType, stage: PetStage): GrowthProgress = GrowthProgress(
        pet = pet,
        stage = stage,
        supported = false,
        bond = 0,
        requiredBond = 0,
        careMask = 0,
        requiredCare = emptyList(),
        completedCare = emptyList(),
        missingCare = emptyList(),
        daysTogether = 0,
        requiredDays = 0,
        daysRemaining = 0,
        timeReached = false,
        bondReached = false,
        careComplete = false,
        ready = false,
        canEvolve = false,
        isAdult = stage == PetStage.ADULT,
    )
}
