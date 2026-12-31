package com.pixelpals.app.core.visuals

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.pixelpals.app.core.stage.PetStage

/** Decodificar en el hilo de carga. El último propietario suelta el atlas de su edad. */
internal object BomberoSheets {
    private const val ROOT = "looks/corgi_bombero/"
    private val cache = MotionSheetCache()

    fun owns(path: String) = path.startsWith(ROOT)
    fun path(stage: PetStage, name: String) = "$ROOT${stage.id}/$name.webp"
    fun side(stage: PetStage) = if (stage == PetStage.BABY) 176 else 208

    fun obtain(assets: AssetManager, stage: PetStage, use: MotionSheetCache.Use?,
               name: String = "corgi_motion_v2"): Bitmap {
        val key=path(stage,name)
        val motion = name=="corgi_motion_v2"
        require(motion || name=="opuesto" || name=="bombero" || name=="bombero_i")
        return cache.obtain(key,use) {
            val result = assets.open(key).use { requireNotNull(BitmapFactory.decodeStream(it)) }
            val s=side(stage)
            if (result.width != s*(if(motion) 4 else 3) || result.height != s*(if(motion) 6 else 3)
                || result.config!=Bitmap.Config.ARGB_8888 || !result.hasAlpha()) {
                result.recycle()
                error("Unexpected atlas $key")
            }
            result
        }
    }
}
