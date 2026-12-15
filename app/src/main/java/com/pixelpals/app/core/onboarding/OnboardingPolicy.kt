package com.pixelpals.app.core.onboarding

import com.pixelpals.app.core.domain.PetType

/**
 * First-run companions that need no purchase. Premium pets stay in the store.
 * [OnboardingCarouselPolicy] decides their presentation order and default.
 */
object OnboardingPolicy {
    val basePets: List<PetType> = listOf(
        PetType.BLOOP,
        PetType.NUBE_MICHI,
        PetType.JELLY,
        PetType.CORGI,
        PetType.GINGER,
        PetType.PATITO,
        PetType.MOKI,
    )

    fun isBasePet(pet: PetType): Boolean = pet in basePets
}
