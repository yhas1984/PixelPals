package com.pixelpals.app.feature.rewards

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.service.chooser.ChooserResult
import androidx.core.content.IntentCompat
import com.pixelpals.app.core.services.AppServices
import kotlinx.coroutines.launch

class InviteReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val token = intent.data?.takeIf { it.scheme == "pixelpals-invite" && it.host == context.packageName }
            ?.lastPathSegment ?: return
        if (!selectedTarget(intent)) return
        val pending = goAsync()
        AppServices.applicationScope.launch {
            try {
                RewardCenter.deliver(token, RewardKind.INVITE)
            } finally {
                pending.finish()
            }
        }
    }

    internal companion object {
        fun selectedTarget(result: Intent): Boolean {
            val target = if (Build.VERSION.SDK_INT >= 35) {
                val choice = result.getParcelableExtra(Intent.EXTRA_CHOOSER_RESULT, ChooserResult::class.java)
                choice?.takeIf { it.type == ChooserResult.CHOOSER_RESULT_SELECTED_COMPONENT }?.selectedComponent
            } else {
                IntentCompat.getParcelableExtra(result, Intent.EXTRA_CHOSEN_COMPONENT, ComponentName::class.java)
            }
            return target != null && target.packageName.isNotBlank() && target.className.isNotBlank()
        }

        fun chooser(context: Context, message: Intent, token: String?): Intent {
            if (token == null) return Intent.createChooser(message, null)
            // The system fills in the result. The explicit component and one-use URI cannot be replaced.
            val receiver = Intent(context, InviteReceiver::class.java).apply {
                data = Uri.Builder().scheme("pixelpals-invite").authority(context.packageName).appendPath(token).build()
                action = "com.pixelpals.app.INVITE_SELECTED"
            }
            val flags = PendingIntent.FLAG_ONE_SHOT or
                (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            val callback = PendingIntent.getBroadcast(context, 0, receiver, flags)
            return Intent.createChooser(message, null, callback.intentSender)
        }
    }
}
