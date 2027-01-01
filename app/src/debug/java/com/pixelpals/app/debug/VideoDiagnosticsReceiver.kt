package com.pixelpals.app.debug

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.pixelpals.app.core.services.AppServices
import com.pixelpals.app.feature.rewards.RewardCenter
import com.pixelpals.app.feature.rewards.report
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Explicit, shell-only debug command. Neither the broadcast nor Logcat carries the report. */
class VideoDiagnosticsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != "com.pixelpals.app.debug.VIDEO_REPORT" || !isOrderedBroadcast) return
        val pending = goAsync()
        AppServices.applicationScope.launch(Dispatchers.IO) {
            try {
                val report = RewardCenter.videos.snapshot().report()
                context.cacheDir.resolve("video-report.json").writeText(report)
                pending.resultCode = Activity.RESULT_OK
            } catch (_: Exception) {
                pending.resultCode = Activity.RESULT_CANCELED
            } finally {
                pending.finish()
            }
        }
    }
}
