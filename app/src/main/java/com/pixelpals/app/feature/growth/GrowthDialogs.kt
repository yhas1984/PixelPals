package com.pixelpals.app.feature.growth

import android.content.Context
import androidx.appcompat.app.AlertDialog
import com.pixelpals.app.R

/** Shared user-confirmed evolution dialog; cancelling changes nothing. */
object GrowthDialogs {
    fun showConfirmEvolution(context: Context, petName: String, onConfirm: () -> Unit): AlertDialog =
        AlertDialog.Builder(context)
            .setTitle(context.getString(R.string.growth_confirm_title_format, petName))
            .setMessage(R.string.growth_confirm_message)
            .setPositiveButton(R.string.growth_action_evolve) { _, _ -> onConfirm() }
            .setNegativeButton(R.string.growth_action_keep_baby, null)
            .show()
}
