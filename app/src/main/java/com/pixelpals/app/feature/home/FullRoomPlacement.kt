package com.pixelpals.app.feature.home

import android.content.Context
import android.view.Gravity
import android.widget.ScrollView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.pixelpals.app.R
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.database.HomeDecorationEntity
import com.pixelpals.app.feature.store.showStoreActions

/** Explicitly store the chosen occupant. Merely opening or cancelling never changes a room. */
internal class FullRoomPlacement {
    private var active: AlertDialog? = null

    fun dismiss() {
        active?.dismiss()
        active = null
    }

    private fun present(dialog: AlertDialog) {
        dismiss()
        active = dialog
        dialog.setOnDismissListener { if (active === dialog) active = null }
        dialog.showStoreActions()
    }

    fun show(
        context: Context,
        pet: PetType,
        incoming: Decoration,
        placements: List<HomeDecorationEntity>,
        model: CompanionViewModel,
        onPlaced: () -> Unit = {},
    ) {
        if (model.pet.value != pet || !HomeGrid.full(placements) ||
            placements.any { it.petId != pet.name.lowercase() || it.decorationId == incoming.id }) return
        val title = DecorationPresentation.title(context, incoming, pet)
        val column = HomeUi.column(context)
        column.addView(HomeUi.text(context, context.getString(R.string.home_full_hint, title), 15f))
        val depths = context.resources.getStringArray(R.array.home_depth_names)
        val sides = context.resources.getStringArray(R.array.home_side_names)
        for (slot in placements.sortedBy { it.row * HomeGrid.COLUMNS + it.column }) {
            val item = DecorationCatalog.find(slot.decorationId) ?: continue
            val outgoing = DecorationPresentation.title(context, item, pet)
            val where = context.getString(R.string.home_named_slot, depths[slot.row], sides[slot.column])
            column.addView(HomeUi.button(context, "$outgoing\n$where") {
                if (pet != model.pet.value) {
                    dismiss()
                    return@button
                }
                present(MaterialAlertDialogBuilder(context, R.style.PixelPalsStoreDialog)
                    .apply {
                        val config = context.resources.configuration
                        if (config.screenHeightDp >= 620 || config.fontScale <= 1.2f) {
                            setTitle(R.string.home_swap_title)
                        }
                    }
                    .setMessage(context.getString(R.string.home_swap_message, outgoing, title, where))
                    .setNegativeButton(android.R.string.cancel, null)
                    .setPositiveButton(R.string.home_swap_confirm) { _, _ ->
                        if (model.pet.value != pet || model.busy.value) {
                            Toast.makeText(context, R.string.home_layout_changed, Toast.LENGTH_LONG).show()
                            return@setPositiveButton
                        }
                        model.perform {
                            val applied = model.pet.value == pet &&
                                model.repository.replaceInFullRoom(pet, incoming.id, slot)
                            if (applied && model.pet.value == pet) onPlaced()
                            val result = if (applied) context.getString(R.string.home_swap_done, outgoing)
                                else context.getString(R.string.home_layout_changed)
                            Toast.makeText(context.applicationContext, result, Toast.LENGTH_LONG).show()
                        }
                    }.create())
            }.apply {
                isSingleLine = false
                ellipsize = null
                gravity = Gravity.START or Gravity.CENTER_VERTICAL
            })
        }
        present(MaterialAlertDialogBuilder(context, R.style.PixelPalsStoreDialog)
            .setTitle(R.string.home_full_title)
            .setView(ScrollView(context).apply { addView(column) })
            .setNegativeButton(R.string.home_keep_stored, null)
            .create())
    }
}
