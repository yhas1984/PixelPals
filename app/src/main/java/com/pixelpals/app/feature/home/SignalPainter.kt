package com.pixelpals.app.feature.home

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import com.pixelpals.app.R
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.feature.care.CarePropPainter
import com.pixelpals.app.feature.care.PetCare3dPreview
import java.lang.ref.WeakReference
import java.util.EnumMap
import kotlin.math.abs
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal fun CareSceneAction.signalLabel(): Int = when (this) {
    CareSceneAction.FEED -> R.string.action_feed
    CareSceneAction.CLEAN -> R.string.action_clean
    CareSceneAction.REST -> R.string.action_rest
    CareSceneAction.PET -> R.string.care_scene_pet
    CareSceneAction.PLAY -> R.string.action_play
    CareSceneAction.MEDICINE -> R.string.action_medicine
}

/** A miniature of the actual care tool, inside the existing room or overlay bounds. */
internal class SignalPainter(private val pet: PetType) {
    private val art: EnumMap<CareSceneAction, Bitmap> = EnumMap(CareSceneAction::class.java)
    private val paint: Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val fallback: CarePropPainter = CarePropPainter()
    private val box: RectF = RectF()
    private val hit: RectF = RectF()

    suspend fun load(context: Context): Unit {
        for (action: CareSceneAction in CareSceneAction.entries) {
            if (action == CareSceneAction.MEDICINE) continue
            SignalIcons.load(context, pet, action)?.let { art[action] = it }
        }
    }

    fun contains(x: Float, y: Float, signal: CompanionSignals?): Boolean =
        signal != null && signal.seconds >= .3f && signal.seconds < signal.duration - .25f && hit.contains(x, y)

    fun draw(canvas: Canvas, signal: CompanionSignals, x: Float, y: Float, size: Float, left: Boolean): Unit {
        hit.setEmpty()
        val action: CareSceneAction = signal.action ?: return
        val t: Float = signal.seconds
        val enter: Float = ((t - .2f) / .34f).coerceIn(0f, 1f)
        val exit: Float = ((signal.duration - t) / .32f).coerceIn(0f, 1f)
        val scale: Float = minOf(enter * (2f - enter), exit * exit)
        val side: Float = if (left) -1f else 1f
        val radius: Float = size * .154f
        val cx: Float = x + side * size * (if (pet == PetType.GINGER) .366f else .424f)
        val cy: Float = y - size * (.408f + .014f * sin(t * 4f))
        canvas.save()
        canvas.translate(cx, cy)
        canvas.scale(radius, radius)
        for (i: Int in 0..1) {
            val dot: Float = ((t - i * .1f) * 8f).coerceIn(0f, 1f) * exit
            pearl(canvas, -side * (.92f - i * .17f), 1.35f - i * .37f, (.108f + .073f * i) * dot)
        }
        if (scale > .01f) {
            canvas.scale(scale, scale)
            pearl(canvas, 0f, 0f, 1f)
            if (scale > .65f) {
                val target = radius * 1.22f
                hit.set(cx - target, cy - target, cx + target, cy + target)
            }
            when (action) {
                CareSceneAction.PLAY -> canvas.translate(0f, -.15f * abs(sin(6f * t)))
                CareSceneAction.CLEAN -> canvas.rotate(11f * sin(t * 10f))
                CareSceneAction.PET -> canvas.rotate(14f * sin(t * 5f), 0f, .4f)
                CareSceneAction.FEED -> canvas.translate(0f, .055f * sin(t * 6f))
                CareSceneAction.REST -> canvas.rotate(4f * sin(t * 2f))
                else -> Unit
            }
            val icon: Bitmap? = art[action]
            if (icon == null) fallback.draw(canvas, action, 0f, 0f, 1.48f, pet = pet)
            else {
                val k: Float = .83f / maxOf(icon.width, icon.height)
                val w: Float = icon.width * k
                val h: Float = icon.height * k
                box.set(-w, -h, w, h)
                paint.color = Color.WHITE
                canvas.drawBitmap(icon, null, box, paint)
            }
        }
        canvas.restore()
    }

    private fun pearl(canvas: Canvas, x: Float, y: Float, radius: Float): Unit {
        if (radius <= 0f) return
        paint.color = 0x4633234B
        canvas.drawCircle(x, y + .08f * radius, radius * 1.05f, paint)
        paint.color = 0xffc7adc0.toInt()
        canvas.drawCircle(x, y, radius, paint)
        paint.color = 0xfffff8e9.toInt()
        canvas.drawCircle(x, y, radius * .95f, paint)
        paint.color = Color.WHITE
        canvas.drawCircle(x, y - .05f * radius, radius * .88f, paint)
    }
}

/** Only painters own the pixels. Care scenes and tools still get their private full cells. */
internal object SignalIcons {
    private val lock = Mutex()
    private val icons = mutableMapOf<Pair<PetType?, CareSceneAction>, WeakReference<Bitmap>>()

    suspend fun load(context: Context, pet: PetType, action: CareSceneAction): Bitmap? {
        val centered = action == CareSceneAction.CLEAN || action == CareSceneAction.PET
        val key = (if (centered) null else pet) to action
        return lock.withLock {
            icons[key]?.get()?.let { return@withLock it }
            val icon = if (centered) withContext(Dispatchers.IO) {
                val cell = PetCare3dPreview.loadIcon(context, pet, action) ?: return@withContext null
                // Preserve the exact source rectangle previously selected at draw time.
                val dx = cell.width / 3
                val dy = cell.height / 3
                Bitmap.createBitmap(cell, dx, dy, cell.width - 2 * dx, cell.height - 2 * dy).also {
                    if (it !== cell) cell.recycle()
                }
            } else PetCare3dPreview.loadIcon(context, pet, action)
            if (icon != null) icons[key] = WeakReference(icon)
            icon
        }
    }
}
