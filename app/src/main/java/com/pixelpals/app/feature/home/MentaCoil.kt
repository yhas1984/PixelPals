package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.Rect
import android.graphics.RectF
import com.pixelpals.app.core.motion.GroundGait
import com.pixelpals.app.core.visuals.AtlasOutfit
import kotlin.math.cos
import kotlin.math.sin

/** Skin the neck between a rigid head and a planted lower coil. The curl at
 * the opposite edge follows a separate joint, leaving the collar on the neck. */
internal class MentaCoil(source: Pair<Bitmap, Rect>, baby: Boolean, outfit: AtlasOutfit?) {
    private val silk = outfit == AtlasOutfit.SILK_DANCER
    private val princess = outfit != null
    // Anatomical landmarks in the normalized 256-unit cell, also valid for the smaller outfit atlas.
    private val nose = when {
        baby && silk -> PointF(132f, 119f)
        silk -> PointF(128f, 80f)
        baby && princess -> PointF(133f, 122f)
        baby -> PointF(132f, 112f)
        princess -> PointF(123f, 96f)
        else -> PointF(119f, 81f)
    }
    private val tip = when {
        baby && silk -> PointF(73f, 150f)
        silk -> PointF(76f, 119f)
        baby && princess -> PointF(85f, 152f)
        baby -> PointF(82f, 142f)
        princess -> PointF(83f, 125f)
        else -> PointF(78f, 112f)
    }
    private val image = Bitmap.createBitmap(source.first, source.second.left, source.second.top,
        source.second.width(), source.second.height())
    private val neck = FloatArray(65 * 65)
    private val curl = FloatArray(neck.size)
    private val vertices = FloatArray(2 * neck.size)
    init {
        val split = when {
            silk && baby -> 91f
            baby -> 104f
            else -> 98f
        }
        for (i in neck.indices) {
            val x = i % 65 * 4f
            val y = i / 65 * 4f
            // The narrow transparent gap between the jaw and curl is lower in the baby art.
            val tail = (1f - GroundGait.progress(x - split, 8f)) *
                GroundGait.progress(y - tip.y + 12f, 6f)
            val bend = when {
                silk -> GroundGait.progress(y - nose.y - if (baby) 32f else 24f, if (baby) 60f else 82f)
                princess -> GroundGait.progress(y - nose.y - 7f, 71f)
                else -> GroundGait.progress(y - nose.y - 20f, if (baby) 63f else 77f)
            }
            neck[i] = (1f - tail) * (1f - bend)
            curl[i] = tail * (1f - GroundGait.progress(y - tip.y - 4f, if (baby) 34f else 47f))
        }
    }

    fun fit(target: RectF, cell: RectF): MentaFit {
        val scale = cell.width() / 256f
        val ground = target.bottom - target.height() * .04f
        return MentaFit(cell.left + nose.x * scale - target.centerX(), ground - cell.top - nose.y * scale,
            cell.left + tip.x * scale - target.centerX(), ground - cell.top - tip.y * scale, princess)
    }

    fun draw(c: Canvas, cell: RectF, paint: Paint, play: MentaStonePlay) {
        val scale = cell.width() / 256f
        val angle = play.tilt * (Math.PI.toFloat() / 180f)
        val sine = sin(angle)
        val cosine = cos(angle) - 1f
        for (i in neck.indices) {
            val x = i % 65 * 4f
            val y = i / 65 * 4f
            val dx = (x - nose.x) * scale
            val dy = (y - nose.y) * scale
            val head = neck[i]
            val tail = curl[i] * play.tailWave
            vertices[i * 2] = cell.left + x * scale + head * (play.headX + dx * cosine - dy * sine) - 7f * tail
            vertices[i * 2 + 1] = cell.top + y * scale + head * (play.headY + dx * sine + dy * cosine) - 12f * tail
        }
        c.drawBitmapMesh(image, 64, 64, vertices, 0, null, 0, paint)
    }
}
