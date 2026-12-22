package com.pixelpals.app.feature.home

import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.domain.PetType

/** Notifications always carry an explicit target and a supported needs action. */
internal data class HomeCareReminder(val pet: PetType, val action: CareSceneAction) {
    companion object {
        fun parse(petId: String?, actionName: String): HomeCareReminder? {
            val pet = PetType.entries.firstOrNull { it.name.lowercase() == petId } ?: return null
            val action = CareSceneAction.entries.firstOrNull { it.careAction?.name == actionName } ?: return null
            return HomeCareReminder(pet, action)
        }
    }
}
