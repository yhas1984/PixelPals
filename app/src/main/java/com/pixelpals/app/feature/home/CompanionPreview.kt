package com.pixelpals.app.feature.home

import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.data.catalog.CosmeticEquipment
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

object CompanionPreview {
    fun create(fragment: Fragment, pet: PetType, equipment: CosmeticEquipment = CosmeticEquipment(),
               plainPreview: Boolean = false): HomeSceneView {
        val scene: HomeSceneView = HomeSceneView(fragment.requireContext())
        scene.equipment = equipment
        scene.isClickable = false
        scene.minimumHeight = HomeUi.dp(fragment.requireContext(), 180)
        scene.beginLoad()
        fragment.viewLifecycleOwner.lifecycleScope.launch {
            try {
                scene.loadPet(pet, plainPreview = plainPreview)
                scene.contentDescription = fragment.getString(com.pixelpals.app.R.string.store_pet_preview_description,
                    fragment.getString(pet.displayNameResId))
            } catch (exception: CancellationException) { throw exception
            } catch (_: Exception) { scene.contentDescription = fragment.getString(com.pixelpals.app.R.string.care_scene_assets_error) }
        }
        return scene
    }
}
