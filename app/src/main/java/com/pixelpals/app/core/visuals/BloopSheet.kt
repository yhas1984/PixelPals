package com.pixelpals.app.core.visuals

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.lang.ref.WeakReference

/** The two hosts may overlap during a handoff. Neither owns the pixels exclusively. */
internal object BloopSheet {
    private val shared: MutableMap<String, WeakReference<Bitmap>> = mutableMapOf<String, WeakReference<Bitmap>>()

    fun owns(path: String?): Boolean = BloopIllusionist.owns(path) && path?.endsWith("/ilusionista_motion_v2.webp") == true

    // Only downsample cold launches. A live full-size sheet costs no extra pixels to reuse.
    @Synchronized
    fun desktop(assets: AssetManager, path: String, cell: Int, sprite: Int): Bitmap {
        require(owns(path))
        shared[path]?.get()?.takeUnless { it.isRecycled }?.let { return it }
        val side: Int = (sprite / 10 * 8).coerceIn(64, cell)
        if (side == cell) return motion(assets, path)
        val key: String = "$path#$side"
        shared[key]?.get()?.takeUnless { it.isRecycled }?.let { return it }
        val options: BitmapFactory.Options = BitmapFactory.Options().apply {
            inScaled = true
            inDensity = cell
            inTargetDensity = side
        }
        val bitmap: Bitmap = assets.open(path).use { requireNotNull(BitmapFactory.decodeStream(it, null, options)) }
        check(bitmap.width == side * 4 && bitmap.height == side * 3 && bitmap.hasAlpha())
        shared[key] = WeakReference(bitmap)
        return bitmap
    }

    @Synchronized
    fun motion(assets: AssetManager, path: String): Bitmap {
        require(owns(path))
        shared[path]?.get()?.takeUnless { it.isRecycled }?.let { return it }
        val bitmap: Bitmap = requireNotNull(PetMotionAtlas.decode(assets, path))
        shared[path] = WeakReference(bitmap)
        return bitmap
    }
}
