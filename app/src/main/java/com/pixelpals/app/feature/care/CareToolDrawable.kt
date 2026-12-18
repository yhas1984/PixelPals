package com.pixelpals.app.feature.care

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.feature.home.DecorationCatalog
import com.pixelpals.app.feature.home.DecorationKind
import kotlinx.coroutines.runBlocking

/** Tools in the tray use exactly the same illustrations as the scene. */
class CareToolDrawable(
    private val action: CareSceneAction,
    size: Int,
    private val pet: PetType = PetType.CORGI,
    bedDecorationId: String? = null,
    toyDecorationId: String? = null,
) : Drawable() {
    private val iconPaint: Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private var icon: Bitmap? = null
    private val homeToy = action == CareSceneAction.PLAY &&
        ((pet == PetType.TARO && (toyDecorationId == null || toyDecorationId == "ball")) ||
            (toyDecorationId != "ball" && DecorationCatalog.find(toyDecorationId ?: "")?.kind == DecorationKind.TOY))
    private val homeBed = action == CareSceneAction.REST && bedDecorationId != "linen_bed" &&
        DecorationCatalog.find(bedDecorationId ?: "")?.kind == DecorationKind.BED
    private val painter: CarePropPainter = CarePropPainter().apply {
        this.bedDecorationId = bedDecorationId
        this.toyDecorationId = toyDecorationId
    }
    init {
        setBounds(0, 0, size, size)
    }

    /** Loads the DEBUG Bloop A icon; harmless for other pets or release. */
    fun loadPreviewIcon(context: Context): Unit {
        if (!PetCare3dPreview.enabled(pet)) return
        Thread {
            val loaded: Bitmap? = runBlocking { PetCare3dPreview.loadIcon(context, pet, action) }
            Handler(Looper.getMainLooper()).post { icon = loaded; invalidateSelf() }
        }.start()
    }
    override fun draw(canvas: Canvas): Unit {
        val size = minOf(bounds.width(), bounds.height()).toFloat()
        val bitmap: Bitmap? = icon
        if (bitmap != null) {
            val box = RectF(bounds.exactCenterX() - size / 2f, bounds.exactCenterY() - size / 2f,
                bounds.exactCenterX() + size / 2f, bounds.exactCenterY() + size / 2f)
            PetCare3dPreview.drawFitted(canvas, bitmap, box, iconPaint)
            return
        }
        // Home props use a floor anchor and a larger source viewport than hand tools.
        val scale = if (homeToy) .58f else if (homeBed) .80f else .86f
        val offset = if (homeToy) .08f else if (homeBed) .23f else 0f
        painter.draw(canvas, action, bounds.exactCenterX(), bounds.exactCenterY() + size * offset,
            size * scale, pet = pet)
    }
    override fun setAlpha(alpha: Int): Unit = Unit
    override fun setColorFilter(colorFilter: ColorFilter?): Unit = Unit
    @Deprecated("Deprecated in Android")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
