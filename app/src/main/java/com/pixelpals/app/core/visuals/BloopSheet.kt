package com.pixelpals.app.core.visuals

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory

internal object BloopSheet {
    private val shared = MotionSheetCache()

    fun owns(path: String?): Boolean = BloopWardrobe.fromPath(path) != null && path?.endsWith("_motion_v2.webp") == true

    // Only downsample cold launches. A live full-size sheet costs no extra pixels to reuse.
    fun desktop(assets: AssetManager, path: String, cell: Int, sprite: Int, owner: MotionSheetCache.Use? = null): Bitmap {
        require(owns(path))
        val side = (sprite / 10 * 8).coerceIn(64, cell)
        if (side == cell) return motion(assets, path, owner)
        return shared.obtain("$path#$side", if (BloopWardrobe.fromPath(path)?.previewing == true) null else owner, prefer = path) {
            val options = BitmapFactory.Options().apply {
                inScaled = true
                inDensity = cell
                inTargetDensity = side
            }
            val bitmap = assets.open(path).use { requireNotNull(BitmapFactory.decodeStream(it, null, options)) }
            check(bitmap.width == side * 4 && bitmap.height == side * 3 && bitmap.hasAlpha())
            bitmap
        }
    }

    fun motion(assets: AssetManager, path: String, owner: MotionSheetCache.Use? = null): Bitmap {
        require(owns(path))
        return shared.obtain(path, if (BloopWardrobe.fromPath(path)?.previewing == true) null else owner) {
            requireNotNull(PetMotionAtlas.decode(assets, path))
        }
    }
}
