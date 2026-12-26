package com.pixelpals.app.core.visuals

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapRegionDecoder
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.feature.overlay.behavior.PetAtlasSpec
import java.io.IOException
import kotlin.math.PI
import kotlin.math.sin
import org.json.JSONObject

/** All joints and paw contacts use the unmirrored 384 px sitting cell. */
internal class GingerIdle private constructor(
    private val baby: Boolean,
    private val sleepy: Bitmap?,
    private val open: Bitmap?,
    private val blink: Bitmap? = null,
) {
    private val tail: Path = Path().apply {
        if (baby) {
            moveTo(298f, 244f)
            quadTo(272f, 243f, 258f, 273f)
            cubicTo(273f, 292f, 297f, 336f, 265f, 373f)
        } else {
            moveTo(243f, 221f)
            cubicTo(241f, 253f, 301f, 306f, 256f, 360f)
        }
        lineTo(384f, 384f)
        lineTo(384f, if (baby) 244f else 221f)
        close()
    }
    private val mask: Path = Path()
    private val camera: Matrix = Matrix()
    private val destination: RectF = RectF()

    fun duration(id: String): Float = when (id) {
        "tail" -> if (baby) 1.25f else 1.65f
        "yawn" -> if (open != null && sleepy != null) 1.8f else 0f
        "blink" -> if (blink != null && sleepy != null) .85f else 0f
        "ear" -> .72f
        else -> 0f
    }

    inline fun drawGesture(canvas: Canvas, paint: Paint, cell: RectF, clip: String, seconds: Float,
        drawSeated: () -> Unit) {
        when (clip) {
            "tail" -> drawTail(canvas, cell, seconds, drawSeated)
            "ear" -> drawEar(canvas, cell, seconds, drawSeated)
            "blink", "yawn" -> if (!drawFace(canvas, paint, cell, seconds, clip == "blink")) drawSeated()
            else -> drawSeated()
        }
    }

    private inline fun drawEar(canvas: Canvas, cell: RectF, seconds: Float, drawSeated: () -> Unit) {
        val t: Float = (seconds / duration("ear")).coerceIn(0f, 1f)
        val angle: Float = -7f * sin(t * PI.toFloat()) * sin(2f * PI.toFloat() * t)
        if (kotlin.math.abs(angle) < .01f) {
            drawSeated()
            return
        }
        val scale: Float = cell.width() / 384f
        val bottom: Float = cell.top + 88f * scale
        val right: Float = cell.left + 148f * scale
        canvas.save()
        canvas.rotate(angle, cell.left + 108f * scale, bottom)
        canvas.clipRect(cell.left, cell.top, right + 6f * scale, bottom + 7f * scale)
        drawSeated()
        canvas.restore()
        canvas.save()
        canvas.clipOutRect(cell.left, cell.top, right, bottom)
        drawSeated()
        canvas.restore()
    }

    /** The base sits behind the haunch. A small overlap there keeps the fur continuous. */
    inline fun drawTail(canvas: Canvas, cell: RectF, seconds: Float, drawSeated: () -> Unit): Unit {
        val progress: Float = (seconds / duration("tail")).coerceIn(0f, 1f)
        val lift: Float = sin(PI.toFloat() * progress)
        val angle: Float = (if (baby) 11f else 9f) * lift * lift
        if (angle < .01f) {
            drawSeated()
            return
        }
        val scale: Float = cell.width() / 384f
        val pivotX: Float = cell.left + scale * (if (baby) 285f else 269f)
        val pivotY: Float = cell.top + scale * (if (baby) 357f else 338f)
        camera.setScale(scale, scale)
        camera.postTranslate(cell.left, cell.top)
        tail.transform(camera, mask)
        canvas.save()
        canvas.rotate(angle, pivotX, pivotY)
        canvas.clipPath(mask)
        drawSeated()
        canvas.restore()
        canvas.save()
        mask.offset((angle * 1.9f + 1f) * scale, 0f)
        canvas.clipOutPath(mask)
        drawSeated()
        canvas.restore()
    }

    /** Keep the baby's ear on the same side. Only her body below the neck needs mirroring. */
    private fun drawFace(canvas: Canvas, paint: Paint, cell: RectF, seconds: Float, blinking: Boolean): Boolean {
        if (seconds < .1f || seconds >= (if (blinking) .75f else 1.65f)) return false
        val yawning: Boolean = !blinking && seconds in .52f..<1.19f
        val pose: Bitmap = when {
            blinking && seconds in .28f..<.57f -> blink
            yawning -> open
            else -> sleepy
        } ?: return false
        val scale: Float = cell.width() / 384f
        val pixel: Float = scale * (if (baby) 1.85f else 1.76f)
        val center: Float = cell.left + scale * (if (baby) 182f else 180f)
        val floor: Float = cell.top + scale * (if (baby) 381f else 368f)
        val contactX: Float = if (baby && yawning) 134f else 125f
        val contactY: Float = if (baby) 239f else 236f
        destination.set(0f, 0f, pose.width * pixel, pose.height * pixel)
        destination.offset(center - contactX * pixel, floor - contactY * pixel)
        if (baby && yawning) {
            val neck: Float = destination.top + 160f * pixel
            canvas.save()
            canvas.clipRect(destination.left, destination.top, destination.right, neck)
            canvas.drawBitmap(pose, null, destination, paint)
            canvas.restore()
            canvas.save()
            canvas.scale(-1f, 1f, center, floor)
            canvas.clipRect(destination.left, neck, destination.right, destination.bottom)
            canvas.drawBitmap(pose, null, destination, paint)
            canvas.restore()
        } else canvas.drawBitmap(pose, null, destination, paint)
        return true
    }

    companion object {
        fun dressed(stage: PetStage, face: List<Bitmap>): GingerIdle =
            GingerIdle(stage == PetStage.BABY, face[0], face[1], face[2])

        // Rows below the first one can sample opaque toes from the preceding row.
        // Frames 4..18 have at least 40 px above the silhouette in the kitten bank.
        fun clipKittenPadding(canvas: Canvas, cell: RectF) {
            val top = cell.top + cell.height() * (16f / 384f)
            canvas.clipRect(cell.left, top, cell.right, cell.bottom)
        }

        /** The tail has its own mask. A full-body pose would also move the face and chest. */
        fun usesBodyMotion(clip: String?): Boolean = clip == null || clip == "ear" || clip == "curious"

        fun load(context: Context, folder: String, stage: PetStage): GingerIdle {
            val baby: Boolean = stage == PetStage.BABY
            return try {
                val spec: PetAtlasSpec = context.assets.open("$folder/care_v1.json").bufferedReader().use {
                    PetAtlasSpec.fromJson(JSONObject(it.readText()))
                }
                val mouth: Int = if (baby) 21 else 22
                if (spec.frameWidth != 256 || spec.frameHeight != 256 || spec.columns != 4 ||
                    spec.frames.getOrNull(16)?.name != "rest_0" ||
                    spec.frames.getOrNull(mouth)?.name != (if (baby) "medicine_1" else "medicine_2")) {
                    return GingerIdle(baby, null, null)
                }
                context.assets.open("$folder/care_v1.png").use { stream ->
                    @Suppress("DEPRECATION")
                    val decoder: BitmapRegionDecoder = BitmapRegionDecoder.newInstance(stream, false)
                        ?: return GingerIdle(baby, null, null)
                    try {
                        GingerIdle(baby, decodePose(decoder, 16), decodePose(decoder, mouth),
                            decodePose(decoder, if (baby) 13 else 9))
                    } finally {
                        decoder.recycle()
                    }
                }
            } catch (_: IOException) {
                GingerIdle(baby, null, null)
            }
        }

        private fun decodePose(decoder: BitmapRegionDecoder, index: Int): Bitmap? {
            val x: Int = index % 4 * 256
            val y: Int = index / 4 * 256
            return decoder.decodeRegion(Rect(x, y, x + 256, y + 256), null)
        }
    }
}
