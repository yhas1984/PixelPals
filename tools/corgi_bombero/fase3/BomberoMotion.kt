package com.pixelpals.app.feature.home

import android.graphics.*
import com.pixelpals.app.core.stage.PetStage
import kotlin.math.*

/** Motor de prueba. Tiempo en milisegundos, articulación por dibujos y trayectoria en el mundo. */
internal class BomberoMotion(stage: PetStage, val size: Float, val floor: Float, val center: Float,
                            val banks: List<Bitmap>) {
    enum class Cue { SALTO, VUELTA, RASTRO, SALUDO, CONFIANZA }
    data class Pose(val atlas: Int, val index: Int, val dx: Float = 0f, val up: Float = 0f)
    private val baby = stage == PetStage.BABY
    private val discovery = BomberoDiscovery()
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val source = Rect()
    private val dest = RectF()
    private var contact = -1
    private val pawX get() = center + size * (if (baby) 67f else 68f) / 256
    private val pawY get() = floor - size * (if (baby) 84f else 101f) / 256

    fun touch(t: Int, x: Float, y: Float, reduced: Boolean = false): Boolean {
        if (reduced || t !in 820..1780 || contact >= 0 ||
            hypot(x-pawX, y-pawY) > size * .127f) return false
        contact = t
        return true
    }

    fun sample(cue: Cue, t: Int, reduced: Boolean): Pose {
        val far = cue == Cue.VUELTA
        val j = if (far) 1 else 0
        if (reduced) return when (cue) {
            Cue.RASTRO -> Pose(0,8)
            Cue.CONFIANZA -> Pose(3,10)
            Cue.SALUDO -> Pose(0,7)
            else -> Pose(j,6)
        }
        return when (cue) {
            Cue.SALTO, Cue.VUELTA -> {
                val air = if (baby) 495 else 610
                val u = ((t - 550) / air.toFloat()).coerceIn(0f,1f)
                val height = if (baby) .26f else .345f
                val dx = (u - .5f) * (if (baby) 1.09f else 1.26f) * (if (far) -1 else 1)
                val frame = when {
                    t < 180 -> 6
                    t < 475 -> 0
                    t < 550 -> 1
                    u < .24f -> 2
                    u < .66f -> 3
                    u < 1f -> 4
                    t < 690+air -> 5
                    t < 860+air -> 0
                    else -> 6
                }
                Pose(j, frame, dx, height * 4f*u*(1f-u))
            }
            Cue.RASTRO -> when {
                t < 250 -> Pose(0,6)
                t < 425 -> Pose(0,0)
                t < 850 -> Pose(0,8)
                t < 1330 -> if ((t-850)/120%2==0) Pose(2,4) else Pose(0,8)
                t < 1510 -> Pose(0,0)
                else -> Pose(0,6)
            }
            Cue.SALUDO -> when {
                t < 240 -> Pose(2,0)
                t < 510 -> Pose(2,2)
                t < 820 -> Pose(0,6)
                t < 1850 -> Pose(0,7)
                else -> Pose(0,6)
            }
            Cue.CONFIANZA -> when {
                t < 370 -> Pose(3,8)
                t < 610 -> Pose(3,9)
                t < 950 -> Pose(3,10)
                t < 1190 -> Pose(3,11)
                t < 2010 -> Pose(2,8)
                else -> Pose(3,10)
            }
        }
    }

    fun draw(canvas: Canvas, cue: Cue, t: Int, reduced: Boolean): Pose {
        val pose=sample(cue,t,reduced)
        val cols = if (pose.atlas <= 1) 3 else 4
        val cx = center+size*pose.dx
        val baseline = floor-size*pose.up
        val x = pose.index%cols*256
        val y = pose.index/cols*256
        source.set(x,y,x+256,y+256)
        val top = baseline - (if (pose.atlas==2) 247 else 238)*size/256
        dest.set(cx-size/2,top,cx+size/2,top+size)
        ink.color=0x500d1629
        val spread = size*(.32f-pose.up*.39f)
        canvas.drawOval(cx-spread,floor-size*.022f,cx+spread,floor+size*.022f,ink)
        ink.color=Color.WHITE
        canvas.save()
        if (pose.atlas==1) canvas.scale(-1f,1f,cx,floor)
        canvas.drawBitmap(banks[pose.atlas],source,dest,ink)
        canvas.restore()
        if (reduced) return pose
        if (cue==Cue.RASTRO && t>=1510) {
            discovery.draw(canvas,cx,baseline,size,(t-1510) / 1000f)
            val pulse = if (baby) (t-1510)%360/360f else (t-1510)/860f
            if (pulse<1f) {
                val power=sin(PI*pulse).toFloat()
                if (!baby) {
                    // Lente en el lateral próximo de J6. Solo se ilumina tras encontrar el rastro.
                    val lx=cx+size*27/256
                    val ly=baseline-size*142/256
                    ink.shader=RadialGradient(lx,ly,size*.115f,0xfffffbdb.toInt(),0x00ffca46,Shader.TileMode.CLAMP)
                    ink.alpha=(255*power).toInt()
                    canvas.drawCircle(lx,ly,size*.116f,ink)
                    ink.shader=null
                }
                ink.color = 0xffffce64.toInt()
                ink.alpha = (power*255).toInt()
                ink.strokeWidth = size*.015f
                ink.strokeCap = Paint.Cap.ROUND
                val mx=cx+size*.347f
                val my=baseline-size*.4f
                for (i in -1..1) {
                    val r=size*(.047f+.038f*pulse)
                    canvas.drawLine(mx+r,my+i*r*.62f,mx+r*1.65f,my+i*r*1.06f,ink)
                }
            }
        }
        if (cue==Cue.SALUDO && contact>=0 && t-contact in 0..530) {
            val p=(t-contact)/530f
            ink.color=0xffffd168.toInt()
            ink.alpha=(255*(1-p)).toInt()
            ink.strokeCap=Paint.Cap.ROUND
            ink.strokeWidth=.014f*size
            for (i in -2..2) {
                val dx=cos(.66f*i)*size
                val dy=sin(.66f*i)*size
                val a=.055f+.14f*p
                canvas.drawLine(pawX+dx*a,pawY+dy*a,pawX+dx*(a+.045f),pawY+dy*(a+.045f),ink)
            }
        }
        return pose
    }
}
