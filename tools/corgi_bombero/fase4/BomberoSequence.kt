package com.pixelpals.app.feature.home

import android.content.res.AssetManager
import android.graphics.Bitmap
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.BomberoSheets
import com.pixelpals.app.core.visuals.MotionSheetCache
import com.pixelpals.app.feature.care.CarePoseLoader
import com.pixelpals.app.feature.care.CarePosePack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Un gesto reserva únicamente las hojas que usa y comparte el movimiento con el anfitrión. */
internal class BomberoSequence private constructor() : AutoCloseable {
    private val use = MotionSheetCache.Use()
    private val banks = arrayOfNulls<Bitmap>(4)
    private var care: CarePosePack? = null
    val firstCare get() = care?.firstFrame ?: 0
    val resident get() = banks.filterNotNull()
    operator fun get(index: Int) = checkNotNull(banks[index])
    override fun close() {
        use.close()
        care?.takeUnless { it.shared }?.bitmap?.recycle()
        care = null
        banks.fill(null)
    }
    companion object {
        suspend fun open(assets: AssetManager, stage: PetStage, cue: BomberoMotion.Cue): BomberoSequence {
            val result = BomberoSequence()
            try {
                return withContext(Dispatchers.IO) {
                    if (cue != BomberoMotion.Cue.CONFIANZA) {
                        val far = cue == BomberoMotion.Cue.VUELTA
                        result.banks[if (far) 1 else 0] = BomberoSheets.obtain(assets,stage,result.use,
                            if (far) "bombero_i" else "bombero")
                    }
                    if (cue != BomberoMotion.Cue.SALTO && cue != BomberoMotion.Cue.VUELTA)
                        result.banks[2] = BomberoSheets.obtain(assets,stage,result.use)
                    if (cue == BomberoMotion.Cue.CONFIANZA) {
                        val row=CarePoseLoader.load(assets,PetType.CORGI,stage,CareSceneAction.PET)
                        result.care=row
                        result.banks[3]=row.bitmap
                    }
                    result
                }
            } catch (error: Throwable) {
                result.close()
                throw error
            }
        }
    }
}
