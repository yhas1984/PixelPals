package com.pixelpals.app.feature.home

import androidx.annotation.StringRes
import com.pixelpals.app.R
import com.pixelpals.app.core.care.PetCondition
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.care.scene.isMedicineAvailable
import com.pixelpals.app.status.CareAction
import com.pixelpals.app.status.PetStatusSnapshot

internal const val VISIT_ENERGY: Int = 35

/** Shared by direct taps, the furniture picker and the species-specific action. */
internal enum class FurnitureBlock(@StringRes val message: Int) {
    ENERGY(R.string.home_visit_energy),
    SICK(R.string.home_visit_sick),
    RECOVERING(R.string.home_visit_recovering),
    HIBERNATING(R.string.home_visit_hibernating),
    SLEEPING(R.string.home_visit_sleeping),
    BEDTIME(R.string.home_visit_bedtime),
    WAKING(R.string.home_visit_waking),
    PLAYING(R.string.home_visit_playing),
    EATING(R.string.home_visit_eating),
    COOLING(R.string.home_visit_cooling),
    VISITING(R.string.home_visit_visiting),
    LOADING(R.string.home_visit_loading),
    UNAVAILABLE(R.string.home_visit_unavailable),
    REDUCED(R.string.home_visit_reduced),
    EDITING(R.string.home_visit_editing),
    AWAY(R.string.home_visit_away);

    fun care(status: PetStatusSnapshot?, now: Long): CareSceneAction? {
        if (status == null) return null
        return when (this) {
            ENERGY -> if (status.energy < VISIT_ENERGY) CareSceneAction.REST else null
            // The first basic care wakes a hibernating pet. PET only changes the bond.
            HIBERNATING -> if (status.condition == PetCondition.HIBERNATING) CareSceneAction.REST else null
            SICK, RECOVERING -> when {
                status.condition != PetCondition.SICK && status.condition != PetCondition.RECOVERING -> null
                isMedicineAvailable(status, now) -> CareSceneAction.MEDICINE
                status.energy < VISIT_ENERGY -> CareSceneAction.REST
                status.dominantSuggestion == CareAction.FEED -> CareSceneAction.FEED
                status.dominantSuggestion == CareAction.CLEAN -> CareSceneAction.CLEAN
                else -> CareSceneAction.REST
            }
            else -> null
        }
    }
}
