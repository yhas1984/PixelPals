package com.pixelpals.app.data.catalog

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.annotation.DrawableRes
import com.pixelpals.app.R

/** One source of artwork for the shop's readiness check, both live views and the fitting room. */
internal enum class PilotAura(val id: String, @DrawableRes val resource: Int, val motifs: Int) {
    LANTERNS("aura_lanterns", R.drawable.extra_lanterns, 2),
    PRISM("aura_prism", R.drawable.extra_prism, 3);

    fun render(context: Context): Bitmap? {
        return try {
            val drawable = context.getDrawable(resource)?.mutate() ?: return null
            val bitmap = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
            drawable.setBounds(0, 0, bitmap.width, bitmap.height)
            drawable.draw(Canvas(bitmap))
            // Both pieces have a solid centre. A transparent placeholder is not deliverable.
            bitmap.takeIf { it.getPixel(48, 48) ushr 24 >= 128 }
        } catch (_: RuntimeException) {
            // Resource decoding may fail independently of the bundled catalogue.
            null
        }
    }

    companion object {
        fun find(id: String): PilotAura? = entries.firstOrNull { it.id == id }
    }
}
