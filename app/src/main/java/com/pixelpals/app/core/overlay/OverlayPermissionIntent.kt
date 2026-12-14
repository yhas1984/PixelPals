package com.pixelpals.app.core.overlay

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings

/**
 * Intent to the overlay-permission toggle for THIS app. Without the
 * `package:` data some OEMs open the general app list and the user has to
 * hunt for PixelPals (QA 2.6.0 on OnePlus).
 */
object OverlayPermissionIntent {
    fun packageUri(packageName: String): String = "package:$packageName"

    fun create(context: Context): Intent = Intent(
        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
        Uri.parse(packageUri(context.packageName)),
    )

    /** Fallback if an OEM has no overlay-permission screen at all. */
    fun appDetails(context: Context): Intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.parse(packageUri(context.packageName)),
    )
}
