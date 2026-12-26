package com.pixelpals.app.feature.care

import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.care.scene.CarePoint
import com.pixelpals.app.core.motion.PetBounds
import com.pixelpals.app.feature.home.GingerYarnPlay
import kotlin.math.min

/** World-to-screen mapping for the yarn game while the pet window itself follows Ginger. */
data class GingerYarnDesktopPlan(
    val startWindowX: Float,
    val startWindowY: Float,
    val startWorldX: Float,
    val ballStartWorldX: Float,
    val ballBaseCenterY: Float,
    val fieldLeft: Float,
    val scale: Float,
    val petSize: Float,
) {
    fun centerX(worldX: Float): Float =
        fieldLeft + (worldX - GingerYarnPlay.WORLD_MIN_X) * scale
    fun petWindowX(worldX: Float): Float = centerX(worldX) - petSize / 2f
    fun petWindowY(worldY: Float): Float =
        startWindowY - (GingerYarnPlay.FLOOR_Y - worldY) * scale
    fun ballCenterY(ballLift: Float): Float = ballBaseCenterY - ballLift * scale

    internal fun play(stage: PetStage, random: kotlin.random.Random = kotlin.random.Random.Default) =
        GingerYarnPlay(startWorldX, GingerYarnPlay.FLOOR_Y, ballStartWorldX, random,
            ballMinX = GingerYarnPlay.DESKTOP_ROLL_MIN, ballMaxX = GingerYarnPlay.DESKTOP_ROLL_MAX,
            kitten = stage == PetStage.BABY, clearLanding = true)

    companion object {
        fun create(
            start: CarePoint,
            bounds: PetBounds,
            spriteSize: Int,
            facingLeft: Boolean,
            petBaselineInWindow: Float,
            stage: PetStage = PetStage.ADULT,
        ): GingerYarnDesktopPlan {
            require(spriteSize > 0 && bounds.right >= bounds.left)
            val petSize: Float = spriteSize.toFloat()
            val bodySize = petSize * PetArtworkScale.growthScale(PetType.GINGER, stage)
            val worldSpan: Float = GingerYarnPlay.WORLD_MAX_X - GingerYarnPlay.WORLD_MIN_X
            val scale: Float = min(bodySize / GingerYarnPlay.PET_HEIGHT, bounds.width / worldSpan).coerceAtLeast(.01f)
            val minCenter: Float = bounds.left + petSize / 2f
            val maxCenter: Float = bounds.right + petSize / 2f
            val startCenterX: Float = (start.x + petSize / 2f).coerceIn(minCenter, maxOf(minCenter, maxCenter))
            val fieldWidth: Float = worldSpan * scale
            val maxFieldLeft: Float = (maxCenter - fieldWidth).coerceAtLeast(minCenter)
            val fieldLeft: Float = (startCenterX - fieldWidth / 2f).coerceIn(minCenter, maxFieldLeft)
            val startWorldX: Float = GingerYarnPlay.WORLD_MIN_X + (startCenterX - fieldLeft) / scale
            val preferredSide: Float = when {
                startWorldX - GingerYarnPlay.BALL_SIDE_OFFSET < GingerYarnPlay.DESKTOP_ROLL_MIN -> 1f
                startWorldX + GingerYarnPlay.BALL_SIDE_OFFSET > GingerYarnPlay.DESKTOP_ROLL_MAX -> -1f
                facingLeft -> -1f
                else -> 1f
            }
            val ballStartWorldX: Float = (startWorldX + preferredSide * GingerYarnPlay.BALL_SIDE_OFFSET)
                .coerceIn(GingerYarnPlay.WORLD_MIN_X, GingerYarnPlay.WORLD_MAX_X)
            return GingerYarnDesktopPlan(
                startWindowX = startCenterX - petSize / 2f,
                startWindowY = start.y,
                startWorldX = startWorldX,
                ballStartWorldX = ballStartWorldX,
                ballBaseCenterY = start.y + petBaselineInWindow - bodySize * GingerYarnPlay.BALL_SIDE_HEIGHT,
                fieldLeft = fieldLeft,
                scale = scale,
                petSize = petSize,
            )
        }
    }
}

data class GingerYarnDesktopFrame(
    val petX: Float,
    val petY: Float,
    val ballX: Float,
    val ballY: Float,
    val ballRotation: Float,
    val facingLeft: Boolean,
    val bounceScale: Float = 1f,
)
