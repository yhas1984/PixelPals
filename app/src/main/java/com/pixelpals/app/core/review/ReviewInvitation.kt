package com.pixelpals.app.core.review

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.view.Window
import android.view.WindowManager
import android.widget.Toast
import androidx.core.view.ViewCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.pixelpals.app.R
import com.pixelpals.app.databinding.DialogReviewInvitationBinding
import com.pixelpals.app.feature.home.HomeUi

internal class ReviewInvitation(
    private val activity: FragmentActivity,
    private val openListing: () -> Boolean = { PlayReviewLauncher.openStoreListing(activity) },
) {
    fun show(portrait: ReviewPortrait, preview: Boolean = false, onClose: () -> Unit = {}): Dialog? {
        if (activity.isFinishing || activity.isDestroyed || activity.supportFragmentManager.isStateSaved) return null
        val dialog = Dialog(activity)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val ui = DialogReviewInvitationBinding.inflate(dialog.layoutInflater)
        ui.root.background = GradientDrawable().apply {
            cornerRadius = HomeUi.dp(activity, 28).toFloat()
            setColor(activity.getColor(R.color.surface_elevated))
        }
        ui.reviewIllustration.bind(portrait)
        ui.reviewHeading.text = activity.getString(R.string.review_heading, portrait.name)
        ViewCompat.setAccessibilityHeading(ui.reviewHeading, true)
        val store = ReviewInvitationStore(activity)
        ui.reviewOpen.setOnClickListener {
            if (openListing()) {
                if (!preview) store.stop()
                dialog.dismiss()
            } else {
                Toast.makeText(activity, R.string.review_listing_unavailable, Toast.LENGTH_LONG).show()
            }
        }
        ui.reviewLater.setOnClickListener { dialog.dismiss() }
        ui.reviewNever.setOnClickListener {
            if (!preview) store.stop()
            dialog.dismiss()
        }
        dialog.setContentView(ui.root)
        dialog.setCanceledOnTouchOutside(true)
        val window = dialog.window ?: return null
        window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        window.setDimAmount(.50f)
        val available = activity.window.decorView.width - HomeUi.dp(activity, 32)
        window.setLayout(minOf(available, HomeUi.dp(activity, 364)), WindowManager.LayoutParams.WRAP_CONTENT)
        try {
            dialog.show()
        } catch (_: WindowManager.BadTokenException) {
            return null
        }
        val observer = object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) = dialog.dismiss()
        }
        activity.lifecycle.addObserver(observer)
        dialog.setOnDismissListener {
            activity.lifecycle.removeObserver(observer)
            onClose()
        }
        return dialog
    }
}
