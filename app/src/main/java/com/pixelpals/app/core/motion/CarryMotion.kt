package com.pixelpals.app.core.motion

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin

/** Measures the finger, never the clamped window or the phone's accelerometer. */
internal class HorizontalShake {
    private var anchorX: Float = 0f
    private var anchorY: Float = 0f
    private var direction: Int = 0
    private var lastTravel: Long = 0L
    private var lastTurn: Long = 0L
    private val turns: LongArray = LongArray(3)
    private var count: Int = 0
    private var latched: Boolean = false

    fun start(x: Float, y: Float, time: Long) {
        anchorX = x
        anchorY = y
        direction = 0
        count = 0
        lastTravel = time
        lastTurn = time
        latched = false
    }

    fun move(x: Float, y: Float, time: Long, size: Float): Boolean {
        if (time < lastTravel || time - lastTravel > PAUSE_MS || latched && time - lastTurn > PAUSE_MS)
            start(anchorX, anchorY, time)
        val dx: Float = x - anchorX
        val dy: Float = y - anchorY
        val threshold: Float = size * .26f
        if (abs(dy) >= threshold && abs(dy) >= abs(dx)) {
            start(x, y, time)
            return false
        }
        val sign: Int = if (dx > 0) 1 else -1
        if (abs(dx) < threshold && direction != sign) return false
        if (abs(dx) < 1f) return false
        anchorX = x
        anchorY = y
        lastTravel = time
        val reversed: Boolean = direction != 0 && sign != direction
        direction = sign
        if (!reversed) return false
        lastTurn = time
        turns[count++ % turns.size] = time
        if (latched || count < turns.size || time - turns[count % turns.size] > WINDOW_MS) return false
        latched = true
        return true
    }

    fun shouldDampen(time: Long): Boolean = latched && time - lastTurn in 0L..DAMP_MS

    private companion object {
        const val PAUSE_MS: Long = 330L
        const val WINDOW_MS: Long = 780L
        const val DAMP_MS: Long = 200L
    }
}

/** Shared suspension, glance and landing clock. Coordinates are in the host's own units. */
internal class CarryMotion(private val pet: PetType?, stage: PetStage) {
    private val puppy: Boolean = stage == PetStage.BABY
    private val detector: HorizontalShake = HorizontalShake()
    private var lastX: Float = 0f
    private var impulse: Float = 0f
    private var lean: Float = 0f
    private var response: Float = Float.POSITIVE_INFINITY
    private var still: Float = 0f
    private var travel: Float = 0f
    private var direction: Int = 1
    private var reversal: Float = 0f
    var seconds: Float = 0f
        private set
    var frame: Int = 0
        private set
    var tilt: Float = 0f
        private set
    var lift: Float = 0f
        private set
    var suspension: Float = 0f
        private set

    fun begin(x: Float, y: Float, time: Long) {
        detector.start(x, y, time)
        lastX = x
        impulse = 0f
        lean = 0f
        response = Float.POSITIVE_INFINITY
        still = 0f
        travel = 0f
        direction = 1
        reversal = 0f
        seconds = 0f
        frame = if (pet == PetType.CORGI) 0 else KEEP_POSE
        tilt = 0f
        lift = 0f
        suspension = 0f
    }

    fun move(x: Float, y: Float, time: Long, size: Float) {
        val width: Float = size.coerceAtLeast(1f)
        val dx: Float = (x - lastX) / width
        impulse = (impulse + dx * 1.65f).coerceIn(-1f, 1f)
        travel += abs(dx)
        if (abs(dx) > .006f) still = 0f
        lastX = x
        if (detector.move(x, y, time, width)) response = 0f
    }

    fun shouldDampen(time: Long): Boolean = detector.shouldDampen(time)

    fun advance(delta: Float, suspended: Float = 1f) {
        val dt: Float = delta.coerceIn(0f, .1f)
        seconds += dt
        lean += (impulse - lean) * (1f - exp(-dt * 22f))
        impulse *= exp(-dt * 9f)
        val weight: Float = suspended.coerceIn(0f, 1f)
        suspension = weight
        val pace: Float = if (puppy) 1.18f else 1f
        response += dt * pace
        still += dt
        if (pet == PetType.MENTA) {
            reversal = if (lean * direction < -.12f) reversal + dt else 0f
            if (reversal >= .18f) {
                direction = -direction
                reversal = 0f
            }
        }
        val t: Float = seconds * pace
        tilt = 0f
        lift = 0f
        frame = KEEP_POSE
        if (pet == PetType.CORGI) dog(t, weight)
        else if (weight > 0f) respond(t)
    }

    private fun dog(t: Float, weight: Float) {
        frame = when {
            weight < .45f || response >= .68f -> 0
            response < .09f || response >= .59f -> 20
            response < .18f || response >= .50f -> 21
            else -> 22
        }
        val bob: Float = sin(t * 7f)
        tilt = weight * (lean * (if (puppy) 14f else 11f) + bob * 1.6f)
        lift = weight * (seconds / .16f).coerceAtMost(1f) * (.037f + .012f * bob)
    }

    /** Each index is from that species' existing sheet, shared by both stages and outfits.
     * KEEP_POSE leaves the local controller's animation (e.g. Ginger's paws) in charge. */
    private fun respond(t: Float) {
        val burst: Boolean = response < .55f
        when (pet) {
            PetType.GINGER -> {
                tilt = lean * 14f
                lift = if (burst) .052f * sin(response * 5.71f) else .012f * sin(t * 5f)
            }
            PetType.LUMI -> {
                // Look towards the viewer, then raise the paw to the orb. No gameplay cast.
                frame = when {
                    response < .6f -> 36 + (response / .15f).toInt().coerceAtMost(3)
                    else -> 24 + (t * 4f).toInt() % 4
                }
                tilt = -lean * 8f
            }
            PetType.MOKI -> {
                frame = if (burst || abs(lean) > .45f) 19 else 17
                tilt = -lean * 18f
            }
            PetType.TARO -> {
                // Interrupt a cautious peek the moment the shell starts moving again.
                if (!burst && still > .42f) frame = 20 + ((still - .42f) * 7f).toInt().coerceAtMost(2)
                tilt = lean * 6f
            }
            PetType.PATITO -> {
                val beat: Int = (t * 6f + travel * 1.5f).toInt()
                frame = if (still > .4f || beat % 2 == 0) 9 else 4
                lift = if (frame == 4) .025f else 0f
                tilt = -lean * 10f
            }
            PetType.BLOOP -> {
                frame = when { burst -> 3; abs(lean) > .32f -> 1; else -> 0 }
                lift = .043f * sin(t * 5f)
                tilt = lean * 15f
            }
            PetType.ANGEL -> {
                frame = if (burst || abs(lean) > .16f) 4 + (t * 7f).toInt() % 2 else 13
                tilt = -lean * 13f
                lift = .015f * (1f - sin(t * 7f))
            }
            PetType.DIABLILLO -> {
                // A mischievous kick, never a somersault.
                frame = if (burst || lean < -.18f) 1 else 0
                lift = if (burst) .045f * abs(sin(response * 11.42f)) else 0f
            }
            PetType.YUKI -> {
                tilt = lean * 16f
                if (burst) frame = if (response < .16f) 3 else 10
            }
            PetType.MENTA -> {
                // The wave advances with distance; wait for the head before reversing.
                frame = (if (direction < 0) 8 else 4) + (travel * 1.4f).toInt() % 4
                lift = .02f * sin(t * 5f + travel)
                tilt = lean * 7f
            }
            PetType.TELA -> {
                tilt = lean * 20f
                if (burst) frame = 28 + (response * 7f).toInt().coerceAtMost(3)
            }
            PetType.CORGI, null -> Unit
        }
    }

    companion object {
        const val KEEP_POSE: Int = -1
    }
}
