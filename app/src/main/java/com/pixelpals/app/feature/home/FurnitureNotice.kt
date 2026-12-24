package com.pixelpals.app.feature.home

import android.view.View
import com.google.android.material.snackbar.Snackbar
import com.pixelpals.app.R
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.feature.care.CareScenePanel

/** Give the player time to choose a care action, without interrupting the room. */
internal fun HomeSceneView.createVisitNotice(
    parent: View,
    reason: FurnitureBlock,
    onCare: (CareSceneAction) -> Unit,
): Snackbar {
    val owner = pet
    val name = home?.takeIf { it.petId == owner.name.lowercase() }?.nickname
        ?.takeIf { it.isNotBlank() } ?: context.getString(owner.displayNameResId)
    val message = context.getString(reason.message, name, energy, VISIT_ENERGY)
    fun currentCare(): CareSceneAction? = reason.care(
        invitationStatus?.takeIf { it.petId == owner.name.lowercase() }, System.currentTimeMillis()
    )
    val action = currentCare()
    val notice = Snackbar.make(parent, message, if (action == null) Snackbar.LENGTH_LONG else 8000)
        .setTextMaxLines(5)
    if (action != null) {
        val label = if (reason == FurnitureBlock.HIBERNATING) R.string.home_visit_wake else CareScenePanel.label(action)
        notice.setAction(label) {
            if (pet == owner && visitBlock() == reason && currentCare() == action) onCare(action)
        }
    }
    return notice
}
