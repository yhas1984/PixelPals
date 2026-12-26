package com.pixelpals.app

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import android.os.Process
import android.os.SystemClock
import android.provider.Settings
import com.pixelpals.app.data.prefs.SelectedPetStore

/** Only a visible app launch can recover a previously attached desktop pet. */
internal object DesktopRecovery {
    data class Exit(val pid: Int, val reason: Int, val timestamp: Long)

    fun canResume(
        exit: Exit?,
        attachedPid: Int?,
        enabledAt: Long?,
        currentPid: Int,
        now: Long,
        uptime: Long,
    ): Boolean = exit != null && exit.reason == ApplicationExitInfo.REASON_LOW_MEMORY &&
        exit.pid > 0 && exit.pid == attachedPid && exit.pid != currentPid &&
        enabledAt != null && enabledAt > 0 && exit.timestamp >= enabledAt &&
        exit.timestamp in (now - uptime)..now

    fun onLaunch(context: Context, history: () -> Exit? = { latestExit(context) }) {
        val store = SelectedPetStore(context)
        if (store.isPetEnabled()) {
            val exit = runCatching { history() }.getOrNull()
            val enabledAt = store.getPetEnabledAt()
            if (exit?.reason == ApplicationExitInfo.REASON_USER_REQUESTED &&
                enabledAt != null && exit.timestamp >= enabledAt
            ) {
                store.setPetEnabled(false)
            } else if (!PetService.isRunning && store.hasSavedSelection() &&
                canResume(exit, store.attachedPid(), enabledAt, Process.myPid(),
                    System.currentTimeMillis(), SystemClock.elapsedRealtime()) &&
                runCatching { Settings.canDrawOverlays(context) }.getOrDefault(false)
            ) {
                // Starting consumes the old attachment. Only addView can confirm the next one.
                PetService.requestPetChange(context, store.load())
                return
            }
        }
        PetService.reconcileEnabledState(context)
    }

    private fun latestExit(context: Context): Exit? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        return context.getSystemService(ActivityManager::class.java)
            ?.getHistoricalProcessExitReasons(context.packageName, 0, 1)
            ?.firstOrNull()?.let { Exit(it.pid, it.reason, it.timestamp) }
    }
}
