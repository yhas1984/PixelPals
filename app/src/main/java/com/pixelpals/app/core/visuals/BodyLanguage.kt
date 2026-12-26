package com.pixelpals.app.core.visuals

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.RectF
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.BodyMotion
import com.pixelpals.app.core.motion.BodyRig
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.feature.overlay.behavior.PetAtlasSpec

/** The actor owns the mesh and the small set of isolated pose textures. */
internal class BodyLanguage private constructor(
    private val cells: Map<Int, Bitmap>,
    private val rigs: Map<Int, BodyRig>,
    private val motion: BodyMotion,
    private val pet: PetType,
) {
    private var frame: Int = -1
    private var rig: BodyRig? = null
    private var pinPaws: Boolean = false

    fun prepare(index: Int, elapsed: Float, energy: Int, bond: Int, gesture: String? = null, suspension: Float = 1f): Boolean {
        // Even an identity mesh samples differently from drawBitmap on a software canvas.
        // Start on the exact same pixels as the static accessibility pose.
        if (elapsed <= 0f || !elapsed.isFinite() || energy <= 25) return false
        frame = index
        val joints: BodyRig = rigs[index] ?: return false
        rig = joints
        pinPaws = pet == PetType.CORGI && index == 0 && gesture != "carry"
        motion.sample(index, elapsed, energy, bond, gesture, suspension)
        joints.pose(motion)
        return true
    }

    /** Follow a landmark through the same two triangles as the texture. */
    fun mapPoint(u: Float, v: Float, out: PointF): Unit {
        val points: FloatArray = requireNotNull(rig).vertices
        val x: Float = u * BodyRig.GRID
        val y: Float = v * BodyRig.GRID
        val stride: Int = (BodyRig.GRID + 1) * 2
        val i: Int = y.toInt() * stride + x.toInt() * 2
        val dx: Float = x - x.toInt()
        val dy: Float = y - y.toInt()
        fun coordinate(axis: Int): Float {
            val a: Int = i + axis
            val start: Float = points[a]
            val end: Float = points[a + stride + 2]
            val offset: Float = if (dx > dy) points[a + 2] else points[a + stride]
            return (start * (1f - maxOf(dx, dy)) + end * minOf(dx, dy) + offset * kotlin.math.abs(dx - dy)) / BodyRig.SIZE
        }
        out.set(coordinate(0), coordinate(1))
    }

    fun draw(canvas: Canvas, cell: RectF, paint: Paint): Unit {
        val texture: Bitmap = requireNotNull(cells[frame])
        val joints: BodyRig = requireNotNull(rig)
        canvas.save()
        if (pinPaws) {
            // A stationary mesh still filters the texture differently from the standing sprite.
            val seam: Float = cell.top + cell.height() * joints.plantedY / BodyRig.SIZE
            canvas.save()
            canvas.clipRect(cell.left, seam, cell.right, cell.bottom)
            canvas.drawBitmap(texture, null, cell, paint)
            canvas.restore()
            canvas.clipOutRect(cell.left, seam, cell.right, cell.bottom)
        }
        canvas.translate(cell.left, cell.top)
        canvas.scale(cell.width() / BodyRig.SIZE, cell.height() / BodyRig.SIZE)
        canvas.drawBitmapMesh(texture, BodyRig.GRID, BodyRig.GRID, joints.vertices, 0, null, 0, paint)
        canvas.restore()
    }

    companion object {
        /** Called on the atlas loading dispatcher only. Never copy or decode bitmaps in onDraw. */
        fun load(pet: PetType?, stage: PetStage, spec: PetAtlasSpec, atlas: Bitmap, inset: Int = 0,
                 cells: List<Bitmap>? = null): BodyLanguage? {
            val poses: List<Int> = when (pet) {
                PetType.CORGI -> if (stage == PetStage.BABY) listOf(0, 2, 22) else listOf(0, 22)
                PetType.GINGER -> listOf(0, 15, 16)
                PetType.LUMI -> listOf(0, 1, 2, 3, 24, 25, 26, 27)
                else -> return null
            }
            if (poses.last() >= spec.frameCount) return null
            val width: Int = atlas.width / spec.columns
            val height: Int = atlas.height / spec.rows
            val textures: Map<Int, Bitmap> = poses.associateWith { frame ->
                if (cells != null) {
                    val cell = cells[frame]
                    if (inset == 0) cell else Bitmap.createBitmap(cell, inset, inset,
                        cell.width - 2 * inset, cell.height - 2 * inset)
                } else Bitmap.createBitmap(atlas, (frame % spec.columns) * width + inset,
                    (frame / spec.columns) * height + inset, width - inset * 2, height - inset * 2)
            }
            val rigs: Map<Int, BodyRig> = if (pet == PetType.LUMI) {
                val fox: BodyRig = BodyRig.create(pet, stage, 0)
                poses.associateWith { fox }
            } else poses.associateWith { BodyRig.create(pet, stage, it) }
            return BodyLanguage(textures, rigs, BodyMotion(pet, stage), pet)
        }
    }
}
