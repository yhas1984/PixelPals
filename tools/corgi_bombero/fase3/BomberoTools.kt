package com.pixelpals.app.feature.care

import android.graphics.*
import com.pixelpals.app.core.care.scene.CareSceneAction

/** Anclajes del prototipo. Las herramientas de 512 px incluyen margen para arrastrar. */
internal object BomberoTools {
    fun bowl(canvas: Canvas, art: PetCare3dPreview.Art, paint: Paint, nose: Float, floor: Float, cell: Float) {
        val x = nose + cell * .052f
        val s = cell * .247f
        PetCare3dPreview.drawFitted(canvas, art.bowl,
            RectF(x - s/2, floor - .60f*s, x + s/2, floor + .40f*s), paint)
    }

    fun medicine(canvas: Canvas, art: PetCare3dPreview.Art, paint: Paint, rect: RectF,
                 pack: CarePosePack, t: Float, reduced: Boolean, desktop: Boolean) {
        // La cuchara se retira antes de tragar, sin seguir la cabeza hacia arriba.
        val end = if (desktop) .55f else .50f
        val p = if (reduced) .12f else t
        if (p >= end) return
        val contact = pack.spec.anchors[21].mouth
        val size = rect.width()
        val approach = ((.245f - p) / .245f).coerceIn(0f,1f)
        val exit = ((p - end + .11f) / .11f).coerceIn(0f,1f)
        val distance = (approach + exit)
        val s = size * .82f
        // El centro del extremo rosa ocupa aproximadamente (214, 291) en el original.
        val x = rect.left + size * (contact.x + .042f + .125f * distance)
        val y = rect.top + size * (contact.y + .008f + .16f * distance)
        val alpha = paint.alpha
        paint.alpha = (alpha * minOf(1f, p / .09f, 1f-exit)).toInt()
        canvas.drawBitmap(art.iconFor(CareSceneAction.MEDICINE), null,
            RectF(x-.418f*s,y-.568f*s,x+.582f*s,y+.432f*s),paint)
        paint.alpha = alpha
    }
}
