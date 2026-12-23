package com.pixelpals.app.core.stage

/** A single activity from the baby diary, independent of the rolling adult personality. */
enum class ChildhoodActivity {
    PET, PLAY, FEED;

    companion object {
        fun fromName(name: String?): ChildhoodActivity? = entries.firstOrNull { it.name == name }
    }
}

/** Persisted growth record for one pet; included in the progress backup. */
data class PetGrowthState(
    val petId: String,
    val stage: PetStage,
    val careMask: Int = 0,
    val startedAt: Long = 0L,
    val evolvedAt: Long = 0L,
    val childhood: ChildhoodActivity? = null,
)
