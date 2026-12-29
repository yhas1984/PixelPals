package com.pixelpals.app.feature.rewards

import android.content.Intent
import android.net.Uri
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import androidx.core.content.IntentCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.pixelpals.app.R
import com.pixelpals.app.core.ads.AppOpenAdController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

internal fun Fragment.previewInvite(postcard: Intent? = null) {
    val context = requireContext()
    val message = getString(R.string.invite_message) + "\nhttps://play.google.com/store/apps/details?id=com.pixelpals.app"
    val send = (postcard ?: Intent(Intent.ACTION_SEND).setType("text/plain")).putExtra(Intent.EXTRA_TEXT, message)
    val owner = viewLifecycleOwner
    owner.lifecycleScope.launch {
        try {
            val claimed = RewardCenter.status(null).invited
            if (!isResumed) return@launch
            val content = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                val padding = (20 * resources.displayMetrics.density).toInt()
                setPadding(padding, padding / 2, padding, 0)
                IntentCompat.getParcelableExtra(send, Intent.EXTRA_STREAM, Uri::class.java)?.let { image ->
                    addView(ImageView(context).apply {
                        adjustViewBounds = true
                        contentDescription = getString(R.string.home_share)
                        setImageURI(image)
                    }, -1, -2)
                }
                addView(TextView(context).apply {
                    text = message
                    textSize = 16f
                    setTextColor(context.getColor(R.color.text_primary))
                    setTextIsSelectable(true)
                })
                addView(TextView(context).apply {
                    setPadding(0, padding, 0, padding)
                    setText(if (claimed) R.string.invite_claimed else R.string.invite_condition)
                    setTextColor(context.getColor(R.color.text_secondary))
                })
            }
            val dialog = MaterialAlertDialogBuilder(context, R.style.PixelPalsStoreDialog)
                .setTitle(R.string.invite_title)
                .setView(ScrollView(context).apply { addView(content) })
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.invite_choose) { _, _ ->
                    owner.lifecycleScope.launch choose@{
                        try {
                            val token = if (claimed) null else RewardCenter.reserve(RewardKind.INVITE)
                            if (!isResumed) return@choose
                            AppOpenAdController.getInstance(context).pauseForReward()
                            startActivity(InviteReceiver.chooser(context, send, token))
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            Toast.makeText(context, R.string.invite_unavailable, Toast.LENGTH_LONG).show()
                        }
                    }
                }.show()
            owner.lifecycle.addObserver(object : androidx.lifecycle.DefaultLifecycleObserver {
                override fun onDestroy(owner: androidx.lifecycle.LifecycleOwner) = dialog.dismiss()
            }.also { observer -> dialog.setOnDismissListener { owner.lifecycle.removeObserver(observer) } })
        } catch (_: android.database.SQLException) {
            Toast.makeText(context, R.string.invite_unavailable, Toast.LENGTH_LONG).show()
        }
    }
}
