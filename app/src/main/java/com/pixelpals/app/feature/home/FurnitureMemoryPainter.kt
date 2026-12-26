package com.pixelpals.app.feature.home

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import kotlin.math.PI
import kotlin.math.sin

/** Brief, object-relative marks during contact. A smaller companion mark recalls the nursery. */
internal class FurnitureMemoryPainter {
    private val paint: Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeJoin = Paint.Join.ROUND }
    private val heart: Path = Path().apply {
        moveTo(0f, 16f)
        cubicTo(-24f, 1f, -16f, -22f, 0f, -10f)
        cubicTo(16f, -22f, 24f, 1f, 0f, 16f)
        close()
    }
    private val star: Path = Path().apply {
        moveTo(0f, -19f)
        quadTo(3f, -3f, 17f, 0f)
        quadTo(3f, 3f, 0f, 19f)
        quadTo(-3f, 3f, -17f, 0f)
        quadTo(-3f, -3f, 0f, -19f)
        close()
    }
    private val moon: Path = Path().apply {
        moveTo(1f, -16f)
        cubicTo(-25f, -10f, -13f, 25f, 11f, 12f)
        lineTo(16f, 5f)
        cubicTo(2f, 10f, -6f, -6f, 1f, -16f)
        close()
    }
    private val bud: Path = Path().apply {
        moveTo(-12f, 13f)
        quadTo(-19f, -13f, 15f, -15f)
        quadTo(15f, 14f, -12f, 13f)
        close()
    }

    fun drawSignature(canvas: Canvas, visit: SignatureVisit, stage: PetStage): Unit {
        if (!visit.memory.known || visit.phase != SignatureVisit.Phase.ACTION) return
        val offset: Float = when (visit.pet) {
            PetType.MOKI -> 133f
            PetType.DIABLILLO, PetType.ANGEL, PetType.TARO -> 0f
            else -> -110f
        }
        val lift: Float = if (offset == 0f) 1.18f else .78f
        val x: Float = visit.objectX + visit.spot.direction * offset
        val y = visit.stone?.let { it.perch - 48f } ?: visit.sled?.let { it.seatY - 44f } ?:
            (visit.spot.floor - visit.spot.width * lift)
        draw(canvas, visit.memory, stage, visit.progress, x, y)
    }

    fun drawTree(canvas: Canvas, visit: GingerTreeVisit, stage: PetStage): Unit {
        if (!visit.memory.known || visit.phase != GingerTreeVisit.Phase.PERCH) return
        draw(canvas, visit.memory, stage, (visit.elapsed - .25f) / 1.65f,
            GingerCatTree.TOP_X + 129f, GingerCatTree.TOP_Y - 82f)
    }

    fun drawFurniture(canvas: Canvas, visit: FurnitureVisit, stage: PetStage): Unit {
        if (!visit.memory.known) return
        val progress: Float = when (visit.phase) {
            FurnitureVisit.Phase.PEEK -> visit.pose.progress
            FurnitureVisit.Phase.NAP -> visit.seconds / 2.4f
            else -> return
        }
        // Keep the nap cue beside the pillow, away from furniture directly behind the bed.
        val inset: Float = if (visit.center < 500f) 124f else -124f
        val x: Float = if (visit.bed) visit.center + inset else visit.center
        val y: Float = visit.ground - if (visit.bed) 114f else 182f
        draw(canvas, visit.memory, stage, progress, x, y)
    }

    private fun draw(c: Canvas, memory: FurnitureMemory, stage: PetStage, t: Float, x: Float, y: Float): Unit {
        val feeling: CompanionEmotion = memory.feeling ?: return
        if (t <= 0f || t >= 1f) return
        val pulse: Float = sin(PI.toFloat() * t)
        val size: Float = (.62f + memory.intensity * .48f) * (.68f + .32f * pulse)
        val alpha: Float = (pulse * 1.5f).coerceAtMost(1f)
        val side: Float = if (x < 500f) 1f else -1f
        c.save()
        c.translate(x.coerceIn(44f, 956f), y - 64f * t)
        c.scale(size, size)
        c.rotate(side * (t - .5f) * 24f)
        mark(c, feeling, alpha)
        if (memory.recallsChildhood(stage)) {
            c.translate(25f * side, -14f - 9f * pulse)
            c.scale(.61f, .61f)
            mark(c, checkNotNull(memory.childhood), alpha)
        }
        c.restore()
    }

    private fun mark(c: Canvas, feeling: CompanionEmotion, alpha: Float): Unit {
        val shape: Path = when (feeling) {
            CompanionEmotion.CLOSE -> heart
            CompanionEmotion.SERENE -> moon
            CompanionEmotion.EXCITED -> star
            CompanionEmotion.CURIOUS -> bud
        }
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 6f
        tint(0xff673451.toInt(), .52f * alpha)
        c.drawPath(shape, paint)
        paint.strokeWidth = 3.5f
        tint(0xfffffae9.toInt(), alpha)
        c.drawPath(shape, paint)
        paint.style = Paint.Style.FILL
        tint(when (feeling) {
            CompanionEmotion.CLOSE -> 0xffff6488.toInt()
            CompanionEmotion.SERENE -> 0xff9fafff.toInt()
            CompanionEmotion.EXCITED -> 0xffffb52e.toInt()
            CompanionEmotion.CURIOUS -> 0xff54d9a1.toInt()
        }, alpha)
        c.drawPath(shape, paint)
        tint(0xfffffae9.toInt(), alpha)
        if (feeling == CompanionEmotion.CURIOUS) c.drawLine(-10f, 10f, 6f, -6f, paint)
        if (feeling == CompanionEmotion.CLOSE) c.drawCircle(-8f, -6f, 3f, paint)
    }

    private fun tint(color: Int, alpha: Float): Unit {
        paint.color = color
        paint.alpha = (255f * alpha).toInt().coerceIn(0, 255)
    }
}
