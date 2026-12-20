package com.pixelpals.app.feature.home

import com.pixelpals.app.core.motion.GroundGait
import kotlin.math.abs
import kotlin.random.Random

/**
 * Reactive feline yarn play:
 * - each pounce lands beside the ball and knocks it away in the same beat;
 * - the ball rolls with a small bounce and stops; Ginger chases it;
 * - after catching up she hops to a random spot in the room;
 * - two or three hits are played, the last one sends the ball back to its
 *   home slot so the fixed decoration can take over, while Ginger stays at
 *   her final random landing.
 * Pure motion state so timing and randomness can be tested; the home view
 * draws both the pet and the moving ball from these positions.
 */
internal class GingerYarnPlay(
    startX: Float,
    val startY: Float,
    val ballStartX: Float,
    random: Random = Random.Default,
    private val ballMinX: Float = 100f,
    private val ballMaxX: Float = 900f,
) {
    enum class Phase { CROUCH, POUNCE, LAND_HIT, CHASE, HOP, HOP_LAND, DONE }

    val hitCount: Int = 2 + random.nextInt(2)

    var phase: Phase = Phase.CROUCH
        private set
    var elapsed: Float = 0f
        private set
    var x: Float = startX
        private set
    var y: Float = startY
        private set
    var ballX: Float = ballStartX
        private set
    var ballLift: Float = 0f
        private set
    var hitsDone: Int = 0
        private set

    private val random: Random = random
    private val petMinX: Float = 140f
    private val petMaxX: Float = 860f
    private var hitStartX: Float = startX
    private var ballFromX: Float = ballStartX
    private var ballToX: Float = ballStartX
    private var hitDir: Float = 1f
    private var landX: Float = startX
    private var chaseX: Float = startX
    private var hopLandX: Float = startX
    private var pounceArc: Float = 92f
    private var hopArc: Float = 104f
    private var crouchDuration: Float = .35f
    private var pounceDuration: Float = .45f
    private var landDuration: Float = .28f
    private var chaseDuration: Float = .5f
    private var hopDuration: Float = .5f
    private var hopLandDuration: Float = .2f
    private var rollDuration: Float = .8f
    private var lastFacingLeft: Boolean = false

    init { planHit() }

    val isAirborne: Boolean get() = phase == Phase.POUNCE || phase == Phase.HOP
    val facingLeft: Boolean
        get() = when (phase) {
            Phase.CROUCH -> ballFromX < hitStartX
            Phase.POUNCE -> landX < hitStartX
            Phase.LAND_HIT, Phase.CHASE -> hitDir < 0f
            Phase.HOP, Phase.HOP_LAND -> hopLandX < chaseX
            Phase.DONE -> lastFacingLeft
        }
    val clip: String
        get() = when (phase) {
            Phase.CROUCH -> "stalk"
            Phase.POUNCE, Phase.HOP -> "pounce"
            Phase.LAND_HIT, Phase.HOP_LAND -> "land"
            Phase.CHASE -> "walk"
            Phase.DONE -> "idle"
        }
    val clipSeconds: Float
        get() = when (phase) {
            Phase.CHASE -> abs(x - landX) / 105f * .54f
            Phase.DONE -> 0f
            else -> elapsed
        }
    val phaseDuration: Float
        get() = when (phase) {
            Phase.CROUCH -> crouchDuration
            Phase.POUNCE -> pounceDuration
            Phase.LAND_HIT -> landDuration
            Phase.CHASE -> chaseDuration
            Phase.HOP -> hopDuration
            Phase.HOP_LAND -> hopLandDuration
            Phase.DONE -> 1f
        }
    val ballRotation: Float get() = (ballX - ballStartX) * 1.6f

    fun advance(delta: Float) {
        if (phase == Phase.DONE) return
        elapsed += delta.coerceIn(0f, .1f)
        val duration: Float = phaseDuration
        val t: Float = (elapsed / duration).coerceIn(0f, 1f)
        when (phase) {
            Phase.CROUCH -> {
                x = hitStartX
                y = startY
                ballX = ballFromX
                ballLift = 0f
            }
            Phase.POUNCE -> {
                x = lerp(hitStartX, landX, t)
                y = startY - jump(t, pounceArc)
                ballX = ballFromX
                ballLift = 0f
            }
            Phase.LAND_HIT -> {
                x = landX
                y = startY
                val roll: Float = easeOut((elapsed / rollDuration).coerceIn(0f, 1f))
                ballX = lerp(ballFromX, ballToX, roll)
                ballLift = 4f * roll * (1f - roll) * BALL_BOUNCE
            }
            Phase.CHASE -> {
                x = lerp(landX, chaseX, GroundGait.progress(elapsed, duration))
                y = startY
                val roll: Float = easeOut(((landDuration + elapsed) / rollDuration).coerceIn(0f, 1f))
                ballX = lerp(ballFromX, ballToX, roll)
                ballLift = 4f * roll * (1f - roll) * BALL_BOUNCE
            }
            Phase.HOP -> {
                x = lerp(chaseX, hopLandX, t)
                y = startY - jump(t, hopArc)
                ballX = ballToX
                ballLift = 0f
            }
            Phase.HOP_LAND -> {
                x = hopLandX
                y = startY
                ballX = ballToX
                ballLift = 0f
            }
            Phase.DONE -> return
        }
        if (t >= 1f) {
            lastFacingLeft = facingLeft
            elapsed = 0f
            phase = when (phase) {
                Phase.CROUCH -> Phase.POUNCE
                Phase.POUNCE -> Phase.LAND_HIT
                Phase.LAND_HIT -> Phase.CHASE
                Phase.CHASE -> Phase.HOP
                Phase.HOP -> Phase.HOP_LAND
                Phase.HOP_LAND -> {
                    hitsDone++
                    if (hitsDone >= hitCount) Phase.DONE else {
                        planHit()
                        Phase.CROUCH
                    }
                }
                Phase.DONE -> Phase.DONE
            }
        }
    }

    private fun planHit() {
        hitStartX = x
        ballFromX = ballX
        val away: Float = when {
            ballFromX > hitStartX + .5f -> 1f
            ballFromX < hitStartX - .5f -> -1f
            else -> if (random.nextBoolean()) 1f else -1f
        }
        if (hitsDone == hitCount - 1) {
            ballToX = ballStartX
            hitDir = direction(ballFromX, ballToX)
        } else {
            ballToX = randomBallTarget(away)
            hitDir = direction(ballFromX, ballToX)
        }
        landX = (ballFromX - hitDir * HIT_GAP).coerceIn(petMinX, petMaxX)
        chaseX = (ballToX - hitDir * CHASE_GAP).coerceIn(petMinX, petMaxX)
        hopLandX = randomHop(chaseX)
        pounceArc = 88f + random.nextFloat() * 26f
        hopArc = 98f + random.nextFloat() * 26f
        crouchDuration = .30f + random.nextFloat() * .12f
        pounceDuration = GroundGait.duration(abs(landX - hitStartX), 175f, .85f).coerceIn(.34f, .62f)
        landDuration = (abs(ballToX - ballFromX) / 620f + .20f).coerceIn(.22f, .40f)
        chaseDuration = GroundGait.duration(abs(chaseX - landX), 185f, .9f).coerceIn(.30f, .85f)
        hopDuration = GroundGait.duration(abs(hopLandX - chaseX), 180f, .9f).coerceIn(.38f, .62f)
        hopLandDuration = .18f + random.nextFloat() * .06f
        rollDuration = landDuration + chaseDuration
    }

    private fun randomBallTarget(away: Float): Float {
        val candidates: MutableList<Float> = mutableListOf()
        var candidate: Float = ballMinX
        while (candidate <= ballMaxX) {
            if (abs(candidate - ballFromX) >= 120f && abs(candidate - ballStartX) >= 140f) candidates += candidate
            candidate += 20f
        }
        if (candidates.isEmpty()) {
            val extremes = listOf(ballMinX, ballMaxX)
            return extremes.maxByOrNull { abs(it - ballStartX) }!!
        }
        val directional = candidates.filter { (it - ballFromX) * away > 0f }
        val preferred = if (directional.isNotEmpty()) directional else candidates
        val near = preferred.filter { abs(it - ballFromX) <= 320f }
        val pool = if (near.isNotEmpty()) near else preferred
        return pool[random.nextInt(pool.size)]
    }

    private fun randomHop(fromX: Float): Float {
        repeat(10) {
            val dir: Float = if (random.nextBoolean()) 1f else -1f
            val distance: Float = 150f + random.nextFloat() * 170f
            val candidate: Float = (fromX + dir * distance).coerceIn(petMinX, petMaxX)
            if (abs(candidate - fromX) >= 110f) return candidate
        }
        val fallback: Float = if (fromX < (petMinX + petMaxX) / 2f) fromX + 180f else fromX - 180f
        return fallback.coerceIn(petMinX, petMaxX)
    }

    private fun direction(from: Float, to: Float): Float = when {
        to > from + .5f -> 1f
        to < from - .5f -> -1f
        else -> if (random.nextBoolean()) 1f else -1f
    }
    private fun jump(t: Float, arc: Float): Float = 4f * arc * t * (1f - t)
    private fun easeOut(t: Float): Float {
        val inverse: Float = 1f - t
        return 1f - inverse * inverse
    }
    private fun lerp(from: Float, to: Float, t: Float): Float = from + (to - from) * t

    companion object {
        private const val HIT_GAP = 45f
        private const val CHASE_GAP = 80f
        private const val BALL_BOUNCE = 16f
    }
}