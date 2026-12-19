package com.pixelpals.app.core.stage

import com.pixelpals.app.core.domain.PetType

/** Resolves the current visible stage for a pet. */
fun interface PetStageSource {
    fun stageOf(pet: PetType): PetStage
}

/** Default source while no growth state has been activated yet. */
object AdultPetStageSource : PetStageSource {
    override fun stageOf(pet: PetType): PetStage = PetStage.ADULT
}

/** Composition-root switch for the stage source; progression replaces it in part 3. */
object PetStageRegistry {
    @Volatile
    var source: PetStageSource = AdultPetStageSource

    fun stageOf(pet: PetType): PetStage = source.stageOf(pet)
}
