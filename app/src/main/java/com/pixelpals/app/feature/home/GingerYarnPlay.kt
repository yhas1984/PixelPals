package com.pixelpals.app.feature.home

import com.pixelpals.app.core.motion.GroundGait
import kotlin.math.abs

/**
 * Feline yarn-ball play loop: crouch, pounce, chase the rolling ball, crouch,
 * pounce again and chase it back to where it started. Pure state for tests;
 * the home view draws Ginger and the ball from these positions.
 */
internal class GingerYarnPlay(
    val startX: Float,
    val startY: Float,
    val ballStartX: Float,
    private val minX: Float = 100f,
    private val maxX: Float = 900f,
) {
    enum class Phase { COIL, LEAP_OUT, LAND_OUT, CHASE_OUT, COIL_BACK, LEAP_BACK, LAND_BACK, CHASE_BACK, DONE }

    private val rawDirection: Float = if (ballStartX < startX) -1f else 1f
    private val direction: Float = if ((ballStartX + rawDirection * BALL_DISTANCE) in minX..maxX) rawDirection else -rawDirection
    val ballOutX: Float = (ballStartX + direction * BALL_DISTANCE).coerceIn(minX, maxX)
    private val chaseOutX: Float = (ballOutX - direction * CHASE_GAP).coerceIn(minX, maxX)
    private val chaseOutDuration: Float = GroundGait.duration(abs(chaseOutX - ballStartX), 150f, .8f).coerceIn(.45f, .95f)
    private val chaseBackDuration: Float = GroundGait.duration(abs(ballOutX - startX), 155f, .8f).coerceIn(.8f, 1.45f)

    var phase: Phase = Phase.COIL
        private set
    var elapsed: Float = 0f
        private set
    var x: Float = startX
        private set
    var y: Float = startY
        private set
    var ballX: Float = ballStartX
        private set

    val isAirborne: Boolean get() = phase == Phase.LEAP_OUT || phase == Phase.LEAP_BACK
    val facingLeft: Boolean
        get() = when (phase) {
            Phase.CHASE_BACK, Phase.DONE -> direction > 0f
            else -> direction < 0f
        }
    val clip: String
        get() = when (phase) {
            Phase.COIL, Phase.COIL_BACK -> "stalk"
            Phase.LEAP_OUT, Phase.LEAP_BACK -> "pounce"
            Phase.LAND_OUT, Phase.LAND_BACK -> "land"
            Phase.CHASE_OUT, Phase.CHASE_BACK -> "walk"
            else -> "idle"
        }
    val clipSeconds: Float
        get() = when (phase) {
            Phase.COIL, Phase.COIL_BACK -> elapsed
            Phase.LEAP_OUT, Phase.LEAP_BACK, Phase.LAND_OUT, Phase.LAND_BACK -> elapsed
            Phase.CHASE_OUT -> abs(x - ballStartX) / 105f * .54f
            Phase.CHASE_BACK -> abs(x - ballOutX) / 105f * .54f
            else -> elapsed
        }
    val ballRotation: Float get() = (ballX - ballStartX) * 1.6f

    fun advance(delta: Float) {
        if (phase == Phase.DONE) return
        elapsed += delta.coerceIn(0f, .1f)
        val duration: Float = when (phase) {
            Phase.COIL, Phase.COIL_BACK -> .38f
            Phase.LEAP_OUT, Phase.LEAP_BACK -> .55f
            Phase.LAND_OUT, Phase.LAND_BACK -> .28f
            Phase.CHASE_OUT -> chaseOutDuration
            Phase.CHASE_BACK -> chaseBackDuration
            Phase.DONE -> return
        }
        val t: Float = (elapsed / duration).coerceIn(0f, 1f)
        val smooth: Float = GroundGait.progress(elapsed, duration)
        when (phase) {
            Phase.COIL -> { x = startX; y = startY; ballX = ballStartX }
            Phase.LEAP_OUT -> { x = lerp(startX, ballStartX, t); y = jumpY(t, 105f); ballX = ballStartX }
            Phase.LAND_OUT -> { x = ballStartX; y = startY; ballX = ballStartX }
            Phase.CHASE_OUT -> {
                x = lerp(ballStartX, chaseOutX, smooth)
                y = startY
                ballX = lerp(ballStartX, ballOutX, smooth)
            }
            Phase.COIL_BACK -> { x = chaseOutX; y = startY; ballX = ballOutX }
            Phase.LEAP_BACK -> { x = lerp(chaseOutX, ballOutX, t); y = jumpY(t, 95f); ballX = ballOutX }
            Phase.LAND_BACK -> { x = ballOutX; y = startY; ballX = ballOutX }
            Phase.CHASE_BACK -> {
                x = lerp(ballOutX, startX, smooth)
                y = startY
                ballX = lerp(ballOutX, ballStartX, smooth)
            }
            Phase.DONE -> return
        }
        if (t >= 1f) {
            phase = Phase.entries[phase.ordinal + 1]
            elapsed = 0f
        }
    }

    private fun jumpY(t: Float, arc: Float): Float = startY - 4f * arc * t * (1f - t)
    private fun lerp(from: Float, to: Float, t: Float): Float = from + (to - from) * t

    companion object {
        private const val BALL_DISTANCE = 160f
        private const val CHASE_GAP = 95f
    }
}