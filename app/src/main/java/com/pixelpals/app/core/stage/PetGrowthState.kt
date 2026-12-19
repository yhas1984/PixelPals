package com.pixelpals.app.core.stage

/** Persisted growth record for one pet; included in the progress backup. */
data class PetGrowthState(
    val petId: String,
    val stage: PetStage,
    val careMask: Int = 0,
    val startedAt: Long = 0L,
    val evolvedAt: Long = 0L,
)
