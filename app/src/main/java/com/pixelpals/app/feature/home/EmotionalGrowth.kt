package com.pixelpals.app.feature.home

import com.pixelpals.app.core.motion.BondMoment
import com.pixelpals.app.core.stage.ChildhoodActivity
import com.pixelpals.app.core.stage.GrowthRules
import com.pixelpals.app.core.stage.PetStage

/** Presentation only. Never decides whether care, evolution or rewards are available. */
internal data class EmotionalGrowth(
    val stage: PetStage,
    val independence: Float,
    val childhood: ChildhoodActivity?,
    val evolvedAt: Long,
) {
    val invitationSpacing: Float get() = 1f + independence * .35f
    val outingSpacing: Float get() = 1.12f - independence * .30f
    val childhoodMoment: BondMoment? get() = when (childhood) {
        ChildhoodActivity.PET -> BondMoment.PET
        ChildhoodActivity.PLAY -> BondMoment.PLAY
        ChildhoodActivity.FEED -> BondMoment.FEED
        null -> null
    }

    fun canReminisce(now: Long): Boolean = childhood != null && stage == PetStage.ADULT &&
        now - evolvedAt in 0L until GrowthRules.MILLIS_PER_DAY

    companion object {
        fun derive(stage: PetStage, startedAt: Long, evolvedAt: Long, childhood: ChildhoodActivity?,
                   now: Long, sharedDays: Int): EmotionalGrowth? {
            if (startedAt !in 1L..now) return null
            val experience: Float = (sharedDays / 7f).coerceIn(0f, 1f)
            if (stage == PetStage.BABY) {
                val age: Float = fraction(now - startedAt)
                return EmotionalGrowth(stage, .25f * age + .20f * experience, null, 0L)
            }
            if (evolvedAt !in startedAt..now) return null
            return EmotionalGrowth(stage, .50f + .30f * fraction(now - evolvedAt) + .20f * experience,
                childhood, evolvedAt)
        }

        private fun fraction(duration: Long): Float =
            (duration.toFloat() / GrowthRules.REQUIRED_AGE_MS).coerceIn(0f, 1f)
    }
}
