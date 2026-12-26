package com.pixelpals.app.feature.home

import com.pixelpals.app.core.motion.GroundGait
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.stage.PetStage
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Distance from the eyes to the fingertips at full extension in the current Home camera. */
internal data class AngelReach(val dx: Float, val dy: Float, val messenger: Boolean)

/** The cloud brings the real instrument within reach. All contacts, including the
 * player's choice, use the same seven pins in the original 192-unit illustration. */
internal class AngelHarpPlay(stage: PetStage, private val visit: SignatureVisit, measured: AngelReach?) {
    val spot = visit.spot
    val baby = visit.baby
    private val size = CompanionRestPreview.HOME_ACTOR_SIZE * PetArtworkScale.speciesSize(visit.pet, stage)
    private val hand = measured ?: AngelReach(size * .20f, size * .04f, false)
    val messenger = hand.messenger
    private val strength = (visit.rhythm?.amplitude ?: 1f) * visit.accent
    val contact get() = visit.contact
    val active get() = visit.phase == SignatureVisit.Phase.ACTION
    val playing get() = active || visit.phase == SignatureVisit.Phase.BOARD || visit.phase == SignatureVisit.Phase.DISMOUNT
    private val width = if (spot.floor > 680f) 216f else 246f
    private val base = (spot.floor - 16f).coerceAtMost(if (baby) 650f else 603f)
    val harpWidth get() = mix(spot.width, width, contact)
    val floor get() = mix(spot.floor, base, contact)
    // A compact slot has another decoration just above the cloud. Float
    // towards the aisle before opening the strings so that shelf stays clear.
    private val drift = if (spot.width < 160f) 162f else 0f
    val standDistance = drift + width * .32f + size * .48f + 14f
    private val direction = spot.direction
    val harpX get() = spot.x + direction * drift * contact
    private val waitingX = spot.x + direction * standDistance
    private val waitingY = base - width * .58f - if (baby) 23f else 39f
    val eyeHeight = size * .60f
    var x = waitingX
        private set
    var y = waitingY
        private set
    val offsetX get() = (x - waitingX) * contact
    val lift get() = (spot.floor.coerceAtMost(680f) - eyeHeight - y) * contact
    var tilt = 0f
        private set
    var frame = 0
        private set
    var bend = 0f
        private set

    private var chosenAt = TIMEOUT
    // A short bow and a complete duet must each use the entire remaining
    // visit, even when the player answers at the start of the invitation.
    private val responseDuration get() = if (answered) FINALE else 1.59f
    private val responseClock get() = responseDuration / (1f - chosenAt / LENGTH)
    val seconds: Float get() {
        val progress = visit.pose.progress
        val elapsed = progress * LENGTH
        return if (elapsed < chosenAt) elapsed else chosenAt + (progress - chosenAt / LENGTH) * responseClock
    }
    var choice = -1
        private set
    val answered get() = choice >= 0
    val reply get() = seconds - chosenAt
    val offering get() = active && !answered && seconds >= 2.85f && reply < 0f
    val invitation get() = ease(seconds - 2.68f, .32f) * (1f - ease(reply, .22f))
    fun overHarp(px: Float, py: Float) = abs(px - harpX) <= harpWidth * .4f &&
        py in (floor - harpWidth * .94f)..floor
    fun contains(px: Float, py: Float) = offering && overHarp(px, py)
    fun answer(px: Float = stringX(3)): Boolean {
        if (!offering) return false
        val local = 96f + direction * (px - harpX) * 192f / width
        choice = ((local - PIN) / SPACING).roundToInt().coerceIn(0, 6)
        chosenAt = seconds
        return true
    }

    fun stringX(i: Int) = harpX + direction * (pinX(i) - 96f) * harpWidth / 192f
    fun stringY(i: Int) = floor + (pluckY(i) - 192f) * harpWidth / 192f
    private val lead = if (baby) intArrayOf(5, 2) else intArrayOf(1, 3, 5)
    val leadCount get() = lead.size
    val echoCount get() = if (!answered) 0 else if (baby) 2 else maxOf(choice, 6 - choice) + 1
    val count get() = leadCount + echoCount
    fun stringAt(i: Int): Int = when {
        i < leadCount -> lead[i]
        baby -> choice
        choice <= 3 -> choice + i - leadCount
        else -> choice - (i - leadCount)
    }

    private fun beat(i: Int) = if (i < leadCount) .90f + 1.02f * i / (leadCount - 1)
        else chosenAt + .90f + 1.02f * (i - leadCount) / (echoCount - 1)
    fun age(i: Int) = seconds - beat(i)

    // Pull toward the player until release, then ring around the resting line.
    fun deflection(string: Int): Float {
        var displacement = if (choice == string) vibration(reply) else 0f
        for (i in 0 until count) {
            if (stringAt(i) != string) continue
            val age = age(i)
            displacement += if (age < 0f) ease(age + .13f, .13f) else vibration(age)
        }
        return displacement * 3.2f
    }

    private fun vibration(t: Float) = if (t >= .59f) 0f else
        cos(t * 43f) * (1f - ease(t, .59f))
    private fun ease(time: Float, duration: Float) = GroundGait.progress(time, duration)
    private fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t

    fun advance(delta: Float) {
        val clock = if (answered || seconds >= TIMEOUT) responseClock else LENGTH
        visit.pose.advance(delta, clock * if (baby) 1.09f else 1f)
        val r = reply
        val echo = r >= 0f && answered
        val t = if (echo) r else seconds
        val reaching = ease(t - .10f, .75f) * (1f - ease(t - 1.99f, .78f))
        val lift = if (echo) ease(t - 2.17f, .54f) * (1f - ease(t - 2.84f, .68f)) else 0f
        val listen = if (answered) 0f else ease(r, .49f) * (1f - ease(r - .79f, .72f))
        val wait = ease(seconds - 2.53f, .46f) * (1f - ease(r, .41f))
        x = waitingX - direction * (15f * wait + 12f * lift)
        y = waitingY - (lift * (if (baby) 34f else 55f) + 9f * wait * sin(4f * seconds) - 12f * listen) * strength
        tilt = 6f * wait + 5f * listen - 6f * lift
        bend = 0f
        if (reaching > 0f) reach(t, echo, reaching)
        frame = when {
            r >= 0f && !answered -> when {
                r < .24f -> 12
                r < .52f -> 10
                r < 1.08f -> 11
                r < 1.36f -> 8
                else -> 0
            }
            t < .17f -> if (echo) 8 else 0
            t < .37f -> 4
            t < .62f -> 5
            baby && t in 1.23f..1.55f -> 5
            t < 2.18f -> 7
            t < 2.39f -> 5
            t < 2.57f -> 4
            !echo -> if (t < 2.80f) 8 else 12
            t < 2.76f -> 1
            t < 3.36f -> 9
            else -> 0
        }
    }

    private fun reach(t: Float, echo: Boolean, weight: Float) {
        val first = if (echo) leadCount else 0
        val last = if (echo) count - 1 else leadCount - 1
        var i = first
        while (i < last && age(i + 1) >= 0f) i++
        val next = minOf(i + 1, last)
        val a = stringAt(i)
        val b = stringAt(next)
        val interval = 1.02f / (last - first)
        val u = ease(age(i), interval)
        val gap = minOf(abs(age(i)), abs(age(next)))
        val release = ease(gap - .025f, if (baby) .35f else if (echo) .14f else .23f)
        val withdraw = if (baby) 47f else if (echo) 6f else 19f
        val pull = 3.2f * width / 192f * (1f - ease(gap, .14f))
        val aimX = mix(stringX(a), stringX(b), u) + direction * (hand.dx + pull + withdraw * release)
        val aimY = mix(stringY(a), stringY(b), u) - hand.dy - release * (if (baby) 23f else 11f) * strength
        x = mix(x, aimX, weight)
        y = mix(y, aimY, weight)
        bend = release * (if (baby) 1f else .82f)
        tilt = mix(tilt, release * mix(-6f, 5f, ease(t - 1.16f, .52f)), weight)
    }

    companion object {
        private const val TIMEOUT = 5.41f
        private const val FINALE = 3.56f
        private const val LENGTH = TIMEOUT + FINALE
        private const val PIN = 86f
        private const val SPACING = 8f
        private val top = floatArrayOf(40f, 46f, 51f, 57f, 60f, 63f, 64f)
        private val bottom = floatArrayOf(134f, 130f, 123f, 115f, 108f, 98f, 89f)
        fun pinX(i: Int) = PIN + i * SPACING
        fun top(i: Int) = top[i]
        fun bottom(i: Int) = bottom[i]
        fun pluckY(i: Int) = (top[i] + bottom[i]) * .5f
    }
}
