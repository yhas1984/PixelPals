package com.pixelpals.app.feature.store

import com.pixelpals.app.core.visuals.BomberoSheets

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.os.SystemClock
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.CorgiGait
import com.pixelpals.app.core.motion.CorgiLeap
import com.pixelpals.app.core.motion.CorgiArtworkScale
import com.pixelpals.app.core.motion.CorgiTurnMotion
import com.pixelpals.app.core.motion.GingerTurnMotion
import com.pixelpals.app.core.motion.MokiHunt
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.motion.TaroPinwheel
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.CorgiExplorer
import com.pixelpals.app.core.visuals.GingerCoquette
import com.pixelpals.app.core.visuals.LumiAstral
import com.pixelpals.app.core.visuals.LumiMagicPainter
import com.pixelpals.app.core.visuals.LumiOrb
import com.pixelpals.app.core.visuals.MokiInsect
import com.pixelpals.app.core.visuals.MokiNinja
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.core.visuals.TaroGardener
import com.pixelpals.app.feature.care.CarePropPainter
import com.pixelpals.app.feature.home.CompanionPreferences
import com.pixelpals.app.feature.home.HomeSpriteFrames

internal class FrameFittingModel(context: Context, private val look: PetLook) : LookModel(context, look.pet) {
    override fun clear(age: PetStage): Unit = show(null, age)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val target = RectF()
    private val animated = ValueAnimator.areAnimatorsEnabled() && !CompanionPreferences(context).reducedMotion
    private var art: HomeSpriteFrames? = null
    private var stage = PetStage.ADULT
    private var leap = CorgiLeap(stage)
    private var elapsed = 0L
    private var last = 0L
    var running = false
        set(value) {
            field = value
            last = 0
            invalidate()
        }
    override var pose = 0
        set(value) {
            field = value
            elapsed = 0
            last = 0
            invalidate()
        }

    init {
        background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(0xfffcf5dd.toInt(), 0xfff0dfc3.toInt())).apply {
            cornerRadius = 16f * resources.displayMetrics.density
        }
    }

    private var dressed = false

    fun show(model: HomeSpriteFrames?, age: PetStage, wearing: Boolean = false) {
        dressed = wearing
        art = model
        if (age != stage) leap = CorgiLeap(age)
        stage = age
        running = model != null
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val model = art ?: return
        val moving = running && animated && pose != 0 && isShown && hasWindowFocus()
        val now = SystemClock.uptimeMillis()
        if (moving && last != 0L) elapsed += (now - last).coerceIn(0L, 80L)
        last = if (moving) now else 0
        val firefighter = look == PetLook.FIREFIGHTER && dressed
        val jump = firefighter && pose == 3
        val zoom = when (look) {
            PetLook.FIREFIGHTER -> if (jump) .86f else 1.02f
            PetLook.COQUETTE, PetLook.PAINTER -> 1.27f
            PetLook.GARDENER, PetLook.CARTOGRAPHER -> 1f
            else -> 1.05f
        }
        val side = minOf(width * .86f, height * zoom) * PetArtworkScale.growthScale(look.pet, stage)
        val ground = height * .88f
        val x = width * .5f - if (look.pet == PetType.TARO && pose == 4) side * .14f else 0f
        target.set(x - side / 2, ground - side * .96f, x + side / 2, ground + side * .04f)
        drawEffects(canvas, elapsed)
        paint.colorFilter = null
        paint.color = 0x262f2515
        canvas.drawOval(x - side * .31f, ground - side * .035f, x + side * .31f, ground + side * .04f, paint)
        paint.color = android.graphics.Color.WHITE
        paint.colorFilter = tint
        canvas.save()
        if (look.pet == PetType.LUMI || look.pet == PetType.MOKI || look.pet == PetType.TARO) {
            when (look) {
                PetLook.GARDENER, PetLook.CARTOGRAPHER -> drawTaro(canvas, model)
                PetLook.NINJA, PetLook.RANGER -> drawMoki(canvas, model)
                else -> drawLumi(canvas, model)
            }
            canvas.restore()
            if (moving) postInvalidateDelayed(40)
            return
        }
        if (jump) {
            val t = if (animated) (elapsed % 2000L) / 1000f else .55f + leap.flight / 2f
            target.offset(0f, side * (CorgiArtworkScale.ORIGINAL_GROUND - 238f / 256f - leap.lift(t)))
            model.draw(canvas, paint, target, BomberoSheets.jumpStart + leap.frame(t))
            canvas.restore()
            if (moving) postInvalidateDelayed(40)
            return
        }
        var opposite = -1
        val frame = if (look.pet == PetType.GINGER) {
            when (pose) {
                1 -> 4 + ((elapsed / 135) % 4).toInt()
                2 -> {
                    val turn = GingerTurnMotion.poseAt(if (animated) (elapsed % 1100) / 1000f else .25f)
                    val simple = stage == PetStage.BABY && !dressed
                    val index = if (simple) 18 else turn.frame
                    val flip = turn.mirrored xor (elapsed / 1100 % 2 == 1L)
                    if (index != 23 && flip) canvas.scale(-1f, 1f, x, ground)
                    index
                }
                else -> 0
            }
        } else when (pose) {
            1 -> CorgiGait.frameAt((elapsed % 640) * .44f * side / 640f, side)
            2 -> {
                val turn = CorgiTurnMotion.poseAt(if (animated) (elapsed % 1100) / 1000f else .26f)
                if (turn.mirrored != (elapsed / 1100 % 2 == 1L)) {
                    if (firefighter) opposite = BomberoSheets.reverseFrames.indexOf(turn.frame)
                    if (!firefighter || turn.frame != 21 && turn.frame != 22) canvas.scale(-1f, 1f, x, ground)
                }
                turn.frame
            }
            else -> 0
        }
        val index = when {
            look.pet == PetType.GINGER -> GingerCoquette.previewIndex(frame)
            opposite >= 0 -> CorgiExplorer.previewFrames.size + opposite
            else -> CorgiExplorer.previewIndex(frame)
        }
        model.draw(canvas, paint, target, index)
        canvas.restore()
        if (moving) postInvalidateDelayed(40)
    }

    private val cell = RectF()

    private val pinwheel by lazy { CarePropPainter() }

    private fun drawTaro(canvas: Canvas, model: HomeSpriteFrames) {
        val time = if (animated) elapsed else 0L
        val frames = TaroGardener.previewFrames
        fun slot(frame: Int): Int = frames.indexOf(frame)
        val index = when (pose) {
            1 -> slot(4 + (time / 180 % 8).toInt())
            2 -> {
                // The original turn uses M12..M15. Its upright M24 would lift the head mid-turn.
                val step = when {
                    !animated -> if (dressed) 3 else 1
                    dressed -> (time % 1200 / 120).toInt().coerceAtMost(6)
                    else -> (time % 1200 / 300).toInt()
                }
                val reflected = (time / 1200 % 2 == 1L) xor (dressed && step > 3)
                if (reflected) canvas.scale(-1f, 1f, target.centerX(), target.bottom)
                if (dressed) when (minOf(step, 6 - step)) {
                    0 -> slot(12)
                    1 -> frames.size
                    2 -> slot(13)
                    else -> frames.size + 1
                } else when (step) {
                    0 -> slot(12)
                    1 -> slot(13)
                    2 -> frames.size
                    else -> frames.size + 1
                }
            }
            3 -> {
                val beat = if (animated) (time / 260 % 12).toInt() else 4
                slot(when (beat) {
                    0, 11 -> 0
                    in 1..4 -> 15 + beat
                    5, 6 -> 19
                    else -> 20 + beat - 7
                })
            }
            4 -> slot(36 + (if (animated) (time % 1440 / 360).toInt() else 2))
            else -> slot(24)
        }
        model.draw(canvas, paint, target, index)
        if (pose != 4) return
        val size = target.width()
        val foot = target.bottom - size * .04f
        val diameter = size * .39f
        pinwheel.toyRotation = TaroPinwheel.angle(time / 1000f, null)
        pinwheel.draw(canvas, CareSceneAction.PLAY, target.centerX() + size * .51f,
            foot - diameter * (58f / 134f), diameter, pet = PetType.TARO)
    }

    private var hunt: MokiHunt? = null
    private var insect: MokiInsect? = null
    private var huntTime = 0L
    private var huntAge: PetStage? = null

    private fun drawMoki(canvas: Canvas, model: HomeSpriteFrames) {
        val time = if (animated) elapsed else 0L
        val frames = MokiNinja.previewFrames
        fun draw(frame: Int) = model.draw(canvas, paint, target, frames.indexOf(frame))
        when (pose) {
            1 -> draw(4 + (time / 150 % 4).toInt())
            2 -> {
                val step = if (animated) (time % 1100 / 110).toInt().coerceAtMost(4) else 2
                if ((step > 2) xor (time / 1100 % 2 == 1L)) canvas.scale(-1f, 1f, target.centerX(), target.bottom)
                val phase = minOf(step, 4 - step)
                if (dressed) model.draw(canvas, paint, target, frames.size + phase)
                else draw(if (phase == 0) 4 else 0)
            }
            3 -> {
                if (!animated) return draw(14)
                val tick = time % 2200
                if (huntAge != stage || tick < huntTime) {
                    huntAge = stage
                    hunt = MokiHunt(stage)
                    insect = MokiInsect(stage)
                    huntTime = 0L
                }
                val chase = checkNotNull(hunt)
                val fly = checkNotNull(insect)
                while (huntTime < tick) {
                    val delta = minOf(100L, tick - huntTime)
                    chase.advance(delta / 1000f)
                    huntTime += delta
                }
                draw(chase.frame)
                model.cellBounds(target, frames.indexOf(14), cell)
                val x = cell.left + cell.width() * (model.mokiTip?.x ?: fly.tipU)
                val y = cell.top + cell.height() * (model.mokiTip?.y ?: fly.tipV)
                val clearance = if (dressed) x else target.centerX() + target.width() * .43f
                fly.draw(canvas, chase, x, y, cell.width(), clearance)
            }
            4 -> draw(if (!animated || time % 1680 in 420L..<840L) 12 else 0)
            else -> draw(0)
        }
    }

    private fun drawLumi(canvas: Canvas, model: HomeSpriteFrames) {
        val step = (elapsed % 1100 / 110).toInt().coerceAtMost(4)
        val frame = when (pose) {
            1 -> 4 + (elapsed / 115 % 8).toInt()
            2 -> if (!animated) 14 else if (dressed) ASTRAL_TURN[step] else 12 + step.coerceAtMost(3)
            3 -> if (!animated) 38 else 36 + (elapsed / 620 % 4).toInt()
            else -> 0
        }
        // The outgoing three-quarter pose shares its texture with the incoming one.
        val reverse = pose == 2 && elapsed / 1100 % 2 == 1L
        val mirror = LumiOrb.mirrored(frame) && !(pose == 2 && step == 3 && dressed)
        if ((mirror xor reverse) && !(dressed && frame == 14)) {
            canvas.scale(-1f, 1f, target.centerX(), target.bottom)
        }
        val index = LumiAstral.previewFrames.indexOf(frame)
        val orb = if (pose == 3) model.magicOrbs?.get(frame - 36) else null
        val seconds = elapsed / 1000f
        if (orb != null) {
            model.cellBounds(target, index, cell)
            LumiMagicPainter.drawAura(canvas, cell.centerX(), cell.centerY(), cell.width(),
                seconds, 1f, !animated, orb.u, orb.v)
        }
        model.draw(canvas, paint, target, index)
        if (orb != null) LumiMagicPainter.drawMotes(canvas, cell.centerX(), cell.centerY(), cell.width(),
            seconds, 1f, !animated, orb.u, orb.v, (elapsed % 2480) / 2480f)
    }

    private companion object {
        val ASTRAL_TURN = intArrayOf(12, 13, 14, 13, 15)
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        last = 0
        if (hasWindowFocus) invalidate()
    }
}
