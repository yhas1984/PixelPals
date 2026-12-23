package com.pixelpals.app.feature.home

import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.motion.GroundGait
import com.pixelpals.app.core.motion.DuckGait
import com.pixelpals.app.core.motion.CorgiGait
import com.pixelpals.app.core.domain.PetType

/** Restrained secondary motion; the source frames provide the actual anatomy and steps. */
internal data class HomeGait(val bounce: Float, val sway: Float, val isFloating: Boolean = false) {
    companion object {
        private val FLOAT: HomeGait = HomeGait(0f, .5f, true)
        private val CRAWL: HomeGait = HomeGait(.6f, .4f)
        private val WALK: HomeGait = HomeGait(1.6f, .7f)
        private val WADDLE: HomeGait = HomeGait(2.4f, 2f)
        // Use the physical actor width after growth, independently of atlas padding.
        fun cycles(pet: PetType, distance: Float, size: Float): Float = when (pet) {
            PetType.CORGI -> CorgiGait.phaseAt(distance, size)
            PetType.PATITO -> DuckGait.phaseAt(distance, size)
            else -> {
                val adult = CompanionRestPreview.HOME_ACTOR_SIZE * PetArtworkScale.speciesSize(pet)
                GroundGait.phase(distance, 105f * size / adult)
            }
        }

        fun forPet(pet: PetType): HomeGait = when (pet) {
            PetType.BLOOP, PetType.ANGEL, PetType.DIABLILLO -> FLOAT
            PetType.MOKI, PetType.TARO, PetType.MENTA, PetType.TELA -> CRAWL
            PetType.YUKI, PetType.PATITO -> WADDLE
            else -> WALK
        }
    }
}
