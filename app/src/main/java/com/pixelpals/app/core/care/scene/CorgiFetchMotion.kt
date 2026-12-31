package com.pixelpals.app.core.care.scene

import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.PetBounds
import com.pixelpals.app.core.motion.CorgiGait
import com.pixelpals.app.core.motion.GroundGait
import kotlin.math.abs
import kotlin.math.sin

data class CorgiFetchPlan(
    val startX: Float,
    val startY: Float,
    val endX: Float,
    val floorY: Float,
    val spriteSize: Float,
    val direction: Float,
    val catchMs: Long,
    val reducedMotion: Boolean,
    // Window positions use the logical sprite. Paw and mouth offsets use the visible body.
    val bodySize: Float,
    val groundInWindow: Float,
    val firefighter: Boolean = false,
) {
    val ballRadius: Float get() = bodySize * if (firefighter) .076f else .10f
    val rollingCenterY: Float get() = groundInWindow - ballRadius
    val timing: CareSceneTiming = CareSceneTiming(catchMs + if (reducedMotion) 900L else 1_300L, catchMs)
}

data class CorgiFetchPose(
    val petX: Float,
    val petY: Float,
    val regularFrame: Int?,
    val careFrame: Int,
    val ballX: Float,
    val ballY: Float,
    val ballRotation: Float,
    val isCaught: Boolean,
    val pickupProgress: Float = 0f,
    val releaseSeconds: Float = -1f,
    val ballAlpha: Float = 1f,
)

/** World-space fetch: the pet window runs after an independent rolling prop. */
object CorgiFetchMotion {
    private const val REACTION_MS: Long = 160L
    private const val LOWER_HEAD_MS: Long = 220L
    private const val MAX_RUN_SPEED_SPRITES_PER_SECOND: Float = 4.3f
    private const val MAX_DISTANCE_SPRITES: Float = 2.6f

    fun createPlan(start: CarePoint, bounds: PetBounds, spriteSize: Int,
                   facingLeft: Boolean, reducedMotion: Boolean,
                   stage: PetStage = PetStage.ADULT, groundInWindow: Float = spriteSize * .96f,
                   firefighter: Boolean = false): CorgiFetchPlan {
        require(spriteSize > 0 && bounds.right >= bounds.left)
        val size: Float = spriteSize.toFloat()
        val x: Float = start.x.coerceIn(bounds.left.toFloat(), bounds.right.toFloat())
        val leftRoom: Float = x - bounds.left
        val rightRoom: Float = bounds.right - x
        val preferred: Float = if (facingLeft) -1f else 1f
        val preferredRoom: Float = if (facingLeft) leftRoom else rightRoom
        val direction: Float = if (preferredRoom >= size * 1.5f) preferred
            else if (rightRoom >= leftRoom) 1f else -1f
        val available: Float = if (direction > 0f) rightRoom else leftRoom
        val distance: Float = if (reducedMotion) 0f else minOf(size * MAX_DISTANCE_SPRITES, available * .90f)
        val runMs: Long = (GroundGait.duration(distance, size * MAX_RUN_SPEED_SPRITES_PER_SECOND, .65f) * 1_000f).toLong()
        return CorgiFetchPlan(x, start.y, x + direction * distance, bounds.floor.toFloat(), size,
            direction, if (reducedMotion) 360L else REACTION_MS + runMs + LOWER_HEAD_MS, reducedMotion,
            size * PetArtworkScale.growthScale(PetType.CORGI, stage), groundInWindow, firefighter)
    }

    fun getPose(plan: CorgiFetchPlan, elapsedMs: Long): CorgiFetchPose {
        val elapsed: Long = elapsedMs.coerceAtLeast(0L)
        // Stop on planted feet before switching to the stationary pickup artwork.
        val travel: Float = GroundGait.progress((elapsed - REACTION_MS).toFloat(),
            (plan.catchMs - REACTION_MS - LOWER_HEAD_MS).toFloat())
        val petX: Float = plan.startX + (plan.endX - plan.startX) * travel
        val landing: Float = (elapsed.toFloat() / REACTION_MS).coerceIn(0f, 1f)
        val petY: Float = if (plan.reducedMotion) plan.startY else plan.startY + (plan.floorY - plan.startY) * landing
        val regularFrame: Int? = when {
            plan.reducedMotion -> null
            elapsed < REACTION_MS -> 0
            elapsed < plan.catchMs - LOWER_HEAD_MS -> CorgiGait.frameAt(petX - plan.startX, plan.bodySize, running = true)
            else -> null
        }
        val careFrame: Int = when {
            plan.reducedMotion -> 2
            elapsed < plan.catchMs + 100L -> 0
            elapsed < plan.catchMs + 240L -> 1
            else -> 2
        }
        val initialBall: Float = plan.startX + plan.spriteSize * .5f + plan.direction * plan.bodySize * .44f
        val targetBall: Float = plan.endX + plan.spriteSize * .5f + plan.direction * plan.bodySize * .25f
        val roll: Float = (elapsed.toFloat() / plan.catchMs).coerceIn(0f, 1f)
        val ballX: Float = initialBall + (targetBall - initialBall) * (1f - (1f - roll) * (1f - roll))
        val bounce: Float = if (plan.reducedMotion) 0f else abs(sin(elapsed / 75f)) *
            (1f - elapsed / 450f).coerceAtLeast(0f) * plan.bodySize * .06f
        return CorgiFetchPose(petX, petY, regularFrame, careFrame, ballX,
            plan.floorY + plan.rollingCenterY - bounce,
            (ballX - initialBall) / plan.ballRadius * 57.29578f, elapsed >= plan.catchMs,
            GroundGait.progress((elapsed - plan.catchMs + LOWER_HEAD_MS).toFloat(), LOWER_HEAD_MS.toFloat()),
            if (plan.reducedMotion) -1f else (elapsed - plan.catchMs - CorgiBallRelease.HOLD_MS) / 1_000f,
            1f - GroundGait.progress((elapsed - plan.timing.durationMs + 250L).toFloat(), 250f))
    }
}
