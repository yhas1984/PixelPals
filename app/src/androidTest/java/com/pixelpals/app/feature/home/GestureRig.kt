package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.PointF
import android.graphics.RectF
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.LumiOrb
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** Test-only articulation of the real resting cells. Each joint has a fixed rest pivot.
 * Paw targets are in source coordinates, independent of the two destination cameras. */
internal class GestureRig(pet: PetType, stage: PetStage, private val dressed: Boolean, val orb: LumiOrb?) {
    val score = GestureScore(pet, stage)
    private val young = score.young
    private val dog = pet == PetType.CORGI
    private val cat = pet == PetType.GINGER
    private val neckX = if (dog) 218f else if (cat) 177f else 143f
    private val neckY = if (dog) (if (young) 267f else 247f) else if (young) 243f else 218f
    private val baseX = if (dog) 110f else if (cat) 261f else if (young) 245f else 237f
    private val baseY = if (dog) (if (young) 279f else 245f) else if (cat) 342f else 285f
    val nearX = if (dog) (if (young) 194f else 219f) else if (cat) (if (young && !dressed) 158f else 151f) else 122f
    val farX = if (dog) (if (young) 237f else 264f) else if (cat) (if (young && !dressed) 208f else 199f) else 162f
    val pawY = if (cat && young && !dressed) 371f else 356f
    val rearX = if (dog) 110f else if (cat) 104f else 231f
    private val vertices = FloatArray(COUNT * 2)
    private val maskHead = FloatArray(COUNT)
    private val maskTail = FloatArray(COUNT)
    private val maskPaw = FloatArray(COUNT)
    private val maskSplit = FloatArray(COUNT)
    private val maskTorso = FloatArray(COUNT)
    private val maskGaze = FloatArray(COUNT)
    private val trail = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val arc = Path()
    private val trace = Path()
    private val sweep = PathMeasure()
    private val tip = FloatArray(2)
    val orbPoint = PointF()
    val near = PointF()
    val far = PointF()
    val rear = PointF()
    var draws = 0
    val cell = RectF()
    var minAreaRatio = 1f
    var maxAreaRatio = 1f
    var sourceWidth = 0
    var source: Bitmap? = null
    val previous = Array(8) { PointF() }
    // The positions follow the timeline, never the number of frames drawn.
    private val trailScore = GestureScore(pet, stage)

    init {
        check((pet == PetType.LUMI) == (orb != null))
        for (i in 0 until COUNT) {
            val x = i % STRIDE * STEP
            val y = i / STRIDE * STEP
            val w = when {
                dog -> smooth((151f - x) / 55f) * smooth((baseY + 28f - y) / 68f) * smooth((y - baseY + 129f) / 70f)
                cat -> smooth((x - 232f) / 54f) * smooth((373f - y) / 58f)
                else -> {
                    val edge = 215f + 24f * smooth((226f - y) / 68f)
                    val cloak = if (dressed) smooth((279f - y) / 58f) else smooth((344f - y) / 66f)
                    smooth((x - edge + 37f) / 74f) * cloak * smooth((y - 27f) / 102f)
                }
            }
            maskTail[i] = w
            val front = if (dog) smooth((x - 96f) / 120f) else 1f
            maskHead[i] = smooth((neckY + 36f - y) / 79f) * (1f - w) * front
            maskTorso[i] = (1f - maskHead[i]) * (1f - w) * front * smooth((341f - y) / 74f)
            if (cat || dog) {
                val lift = smooth((y - if (dog) 285f else 281f) / 66f)
                val inner = if (dog) smooth((x - (nearX - 41f)) / 33f)
                    else smooth((x - nearX + 35f) / 32f) * smooth((farX + 37f - x) / 35f)
                maskPaw[i] = lift * inner
                maskSplit[i] = smooth((x - nearX - 3f) / (farX - nearX - 6f))
            } else {
                // Both eyes track the same point. Keep the nose, chest gem and ears stationary in head space.
                val eyeY = if (dressed && !young) 165f else 183f
                maskGaze[i] = smooth((48f - abs(y - eyeY)) / 27f) * smooth((83f - abs(x - 126f)) / 38f)
            }
        }
    }

    private fun smooth(value: Float): Float {
        val x = value.coerceIn(0f, 1f)
        return x * x * (3f - 2f * x)
    }

    private fun transform(pose: GestureScore, onlyTail: Boolean) {
        val headSin = sin(pose.turn)
        val headCos = cos(pose.turn) - 1f
        val tailSin = sin(pose.tail)
        val tailCos = cos(pose.tail) - 1f
        for (i in 0 until COUNT) {
            val tail = maskTail[i]
            if (onlyTail && (i % STRIDE !in 22..25 || i / STRIDE !in 13..16)) continue
            val x = i % STRIDE * STEP
            val y = i / STRIDE * STEP
            val head = maskHead[i]
            val body = maskTorso[i]
            val paw = maskPaw[i]
            val swing = maskSplit[i] * pose.second + (1f - maskSplit[i]) * pose.first
            val tx = (x - baseX).coerceIn(-100f, 100f)
            val ty = (y - baseY).coerceIn(-155f, 126f)
            vertices[i * 2] = x + head * ((x - neckX) * headCos - (y - neckY) * headSin + pose.lean) +
                body * (pose.lean * .84f + pose.advance * .52f) + paw * (pose.advance - swing * .16f) +
                tail * (tx * tailCos - ty * tailSin) + pose.gaze * maskGaze[i] * (if (young) 4f else 1.6f)
            vertices[i * 2 + 1] = y + head * ((x - neckX) * headSin + (y - neckY) * headCos + pose.sink) +
                body * pose.sink * .78f - paw * swing + tail * (tx * tailSin + ty * tailCos)
        }
    }

    /** Same triangle diagonal as BodyLanguage.mapPoint. */
    fun map(x: Float, y: Float, out: PointF) {
        val u = x / STEP
        val v = y / STEP
        val a = (v.toInt() * STRIDE + u.toInt()) * 2
        val dx = u - u.toInt()
        val dy = v - v.toInt()
        val b = a + if (dx > dy) 2 else 2 * STRIDE
        val c = a + 2 * (STRIDE + 1)
        val p = 1f - maxOf(dx, dy)
        val q = abs(dx - dy)
        val r = minOf(dx, dy)
        out.set(vertices[a] * p + vertices[b] * q + vertices[c] * r,
            vertices[a+1] * p + vertices[b+1] * q + vertices[c+1] * r)
    }

    fun seek(millis: Int) {
        score.seek(millis)
        if (orb != null) {
            for (j in previous.indices) {
                trailScore.seek(score.t - 39 * (j+1))
                transform(trailScore, true)
                map(orb.u * 384f, orb.v * 384f, previous[j])
            }
        }
        transform(score, false)
        if (orb != null) map(orb.u * 384f, orb.v * 384f, orbPoint)
        map(nearX, pawY, near)
        map(farX, pawY, far)
        map(rearX, pawY, rear)
    }

    private fun triangle(a: Int, b: Int, c: Int) {
        val area = ((vertices[b] - vertices[a]) * (vertices[c + 1] - vertices[a + 1]) -
            (vertices[c] - vertices[a]) * (vertices[b + 1] - vertices[a + 1])) / (STEP * STEP)
        minAreaRatio = minOf(minAreaRatio, area)
        maxAreaRatio = maxOf(maxAreaRatio, area)
        check(area > 0f) { "${score.pet} ${score.t} ms folded triangle ${a/2%STRIDE},${a/2/STRIDE} $area" }
    }

    fun verifyMesh() {
        for (r in 0 until GRID) for (c in 0 until GRID) {
            val a = 2 * (r * STRIDE + c)
            val d = a + 2 * (STRIDE + 1)
            triangle(a, a+2, d)
            triangle(a, d, a + 2 * STRIDE)
        }
    }

    fun draw(canvas: Canvas, bitmap: Bitmap, box: RectF, paint: Paint) {
        cell.set(box)
        source = bitmap
        sourceWidth = bitmap.width
        draws++
        val checkpoint = canvas.save()
        canvas.translate(box.left, box.top)
        canvas.scale(box.width() / 384f, box.height() / 384f)
        if (score.t == 0 || score.t == score.duration) {
            canvas.scale(384f / bitmap.width, 384f / bitmap.height)
            canvas.drawBitmap(bitmap, 0f, 0f, paint)
        } else {
            if (dog || cat) {
                val intensity = if (cat) score.pressure else smooth(score.advance / 10f)
                trail.style = Paint.Style.FILL
                trail.color = 0xff532617.toInt()
                val floor = if (cat) (if (young && !dressed) 376f else 365f) else 366f
                for (j in 0..1) {
                    val paw = if (j == 0) near else far
                    val height = if (j == 0) score.first else score.second
                    val radius = 20f + height * .37f
                    val strength = smooth(height / 16f)
                    trail.alpha = (60f * intensity + 44f * strength).toInt()
                    val y = if (dog && j == 1) floor - 8f else floor
                    canvas.drawOval(paw.x - radius, y - 5f, paw.x + radius, y + 5f, trail)
                }
            }
            canvas.drawBitmapMesh(bitmap, GRID, GRID, vertices, 0, null, 0, paint)
            if (orb != null) traceLight(canvas)
        }
        canvas.restoreToCount(checkpoint)
    }

    private fun traceLight(canvas: Canvas) {
        val k = smooth(score.t / 250f) * smooth((score.duration - score.t) / 270f)
        // The small sparks follow previous orb centres. No game target or catchable star is created.
        val radius = if (young) 26f else 20f
        trail.style = Paint.Style.FILL
        trail.color = 0xff99faff.toInt()
        trail.alpha = (52 * k).toInt()
        canvas.drawCircle(orbPoint.x, orbPoint.y, radius * 1.42f, trail)
        for (j in previous.indices) {
            val node = previous[j]
            val ratio = 1f - j * .105f
            trail.color = if (j % 2 == 0) 0xff95fff6.toInt() else 0xffffe796.toInt()
            trail.alpha = (ratio * 201 * k).toInt()
            canvas.drawCircle(node.x, node.y - (j * j * .45f) * k, ratio * 4.2f, trail)
        }
        trail.style = Paint.Style.STROKE
        trail.strokeWidth = 2.4f
        trail.color = 0xffffdd75.toInt()
        trail.alpha = (220 * k).toInt()
        // A ribbon emerges from the moving orb and curls above the outer ear, behind the gaze.
        val head = smooth((score.t - 150f) / 770f)
        val end = smooth((score.t - 775f) / 643f)
        if (head > end) {
            val x = orbPoint.x
            val y = orbPoint.y
            arc.rewind()
            arc.moveTo(x, y - radius * .55f)
            arc.cubicTo(x + 99f, y - 56f, x + 24f, 16f, 228f, 31f)
            sweep.setPath(arc, false)
            val extent = sweep.length
            trace.rewind()
            sweep.getSegment(extent * end, extent * head, trace, true)
            trail.strokeWidth = 12f
            trail.color = 0xff7cfff8.toInt()
            trail.alpha = (94 * k).toInt()
            canvas.drawPath(trace, trail)
            trail.strokeWidth = 4f
            trail.color = 0xffffeabe.toInt()
            trail.alpha = (225 * k).toInt()
            canvas.drawPath(trace, trail)
            sweep.getPosTan(extent * head, tip, null)
            trail.style = Paint.Style.FILL
            canvas.drawCircle(tip[0], tip[1], 6f * k, trail)
            trail.style = Paint.Style.STROKE
            trail.strokeWidth = 2.4f
        }
        val r = radius + 7f
        canvas.drawArc(orbPoint.x-r, orbPoint.y-r, orbPoint.x+r, orbPoint.y+r,
            195f + score.t * .22f, 110f * k, false, trail)
    }

    companion object {
        const val GRID = 32
        const val STRIDE = GRID + 1
        const val STEP = 384f / GRID
        const val COUNT = STRIDE * STRIDE
    }
}
