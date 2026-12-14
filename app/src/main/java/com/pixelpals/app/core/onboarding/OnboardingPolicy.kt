package com.pixelpals.app.core.onboarding

import com.pixelpals.app.core.domain.PetType

/**
 * First-run choice: the seven companions that need no purchase. Premium pets
 * stay in the store; onboarding never preselects or imposes one of these.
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
