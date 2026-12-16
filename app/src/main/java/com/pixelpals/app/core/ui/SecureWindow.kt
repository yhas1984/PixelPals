package com.pixelpals.app.core.ui

import android.os.Build
import android.view.Window

/** Extra defense against tapjacking on sensitive app screens (Android 12+). */
object SecureWindow {
    fun hideOverlayWindows(window: Window) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { window.setHideOverlayWindows(true) }
        }
    }
}
