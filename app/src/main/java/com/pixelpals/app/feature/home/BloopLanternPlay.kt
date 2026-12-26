package com.pixelpals.app.feature.home

import com.pixelpals.app.core.motion.GroundGait
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.stage.PetStage
import kotlin.math.hypot
import kotlin.math.sin

/** A firefly leads Bloop into the glass. The seated miniature is the same actor, including its outfit. */
internal class BloopLanternPlay(stage: PetStage, private val visit: SignatureVisit) {
    val spot = visit.spot
    val baby = visit.baby
    val illusionist = visit.illusionist
    val contact get() = visit.contact
    val playing get() = visit.phase == SignatureVisit.Phase.BOARD || active || visit.phase == SignatureVisit.Phase.DISMOUNT
    val active get() = visit.phase == SignatureVisit.Phase.ACTION
    private val strength = (visit.rhythm?.amplitude ?: 1f) * visit.accent
    private val size = CompanionRestPreview.HOME_ACTOR_SIZE * PetArtworkScale.speciesSize(visit.pet, stage)
    private val miniature = spot.width * .38f / (size * .80f)
    // At the last free corner the floor is below the walkable area. Keep the
    // unscaled tail and cape in the room and let only the miniature go lower.
    private val clearance = (spot.floor - 680f).coerceAtLeast(0f)
    val standDistance = .36f * spot.width + .72f * clearance + if (baby) 104f else 154f
    val glassX = spot.x - spot.direction * spot.width * .012f
    val glassY = spot.floor - .40f * spot.width
    private val eyeLevel = (glassY - if (baby) 45f else 112f).coerceAtMost(if (baby) 626f else 528f)
    val guideRise = glassY - eyeLevel - 22f
    private val waitingX = spot.x + spot.direction * standDistance
    val eyeHeight = size * if (baby) .56f else .68f
    var x = waitingX
        private set
    var y = eyeLevel
        private set
    val offsetX get() = (x - waitingX) * contact
    val lift get() = (spot.floor.coerceAtMost(680f) - eyeHeight - y) * contact
    var scale = 1f
        private set
    var tilt = 0f
        private set
    var frame = 0
        private set
    var inside = 0f
        private set

    val seconds get() = visit.pose.progress * LENGTH
    private var calledAt: Float? = null
    val answered get() = calledAt != null
    val reply get() = seconds - (calledAt ?: TIMEOUT)
    val offering get() = active && !answered && seconds >= 2.34f && reply < 0f
    fun overGlass(px: Float, py: Float) = spot.contains(px, py) || hypot(px - glassX, py - glassY) <= 68f
    fun contains(px: Float, py: Float) = offering && overGlass(px, py)

    fun callBack(): Boolean {
        if (!offering) return false
        calledAt = seconds
        return true
    }

    fun advance(delta: Float) {
        visit.pose.advance(delta, LENGTH * if (baby) 1.08f else 1f)
        val t = seconds
        val r = reply
        if (answered && r >= RECOVERY) visit.pose.cancel()
        val approach = arc(ease(t, 1.22f))
        val dive = ease(t - 1.02f, 1.23f)
        val emerge = ease(r - .10f, if (!answered) 1.55f else if (baby) .91f else 1.26f)
        inside = dive * (1f - emerge)
        val peek = if (baby) sin(5.4f * t) else sin(3.9f * t)
        val curl = arc(dive)
        val spring = arc(emerge)
        val bounce = if (baby && answered) arc(ease(r - 1.05f, .85f)) else 0f
        val height = if (!answered) 32f else if (baby) 81f else 131f
        val sway = if (baby) 14f * bounce else -54f * spring
        val hover = arc(ease(r - 1.33f, 1.17f))
        val inGlass = spot.width * inside
        // The tall adult's face sits above the centre of its vapor trail.
        x = waitingX + (glassX - waitingX) * inside + spot.direction *
            (inGlass * .038f * peek - 37f * approach + 29f * curl + sway + 12f * hover)
        y = eyeLevel + (glassY - eyeLevel) * inside - inGlass * (if (baby) .048f else .082f) +
            inGlass * .022f * sin(t * 6f) + 22f * approach -
            (curl * (if (baby) 55f else 91f) + height * spring + 42f * bounce + 15f * hover) * strength
        scale = 1f + (miniature - 1f) * inside
        tilt = 10f * approach - 18f * curl + 8f * peek * inside +
            spring * (if (baby) -15f else 26f * (1f - 2f * emerge)) - 9f * bounce + 5f * hover
        frame = when {
            t < .32f -> 0
            t < .74f -> 1
            t < 1.19f -> 2
            t < 1.54f -> if (baby) 4 else 1
            t < 2.04f -> vapor
            t < 2.36f -> 3
            r < 0f -> if (peek > .62f) 1 else if (baby && peek < -.6f) 4 else 0
            !answered -> if (r < .65f) 1 else if (r < 1.49f) 0 else if (r < 2.06f) 3 else 0
            r < .24f -> if (baby) 4 else 1
            r < .66f -> vapor
            r < 1.12f -> 2
            r < 1.56f -> 3
            r < 2.18f -> if (baby) 5 else 1
            else -> 0
        }
    }

    // Only the baby and the two Ilusionista sheets contain a complete smoke pose.
    private val vapor get() = if (baby || illusionist) 6 else 0
    private fun ease(time: Float, length: Float) = GroundGait.progress(time, length)
    private fun arc(t: Float) = 4f * t * (1f - t)

    private companion object {
        const val TIMEOUT = 4.85f
        const val RECOVERY = 2.55f
        const val LENGTH = TIMEOUT + RECOVERY
    }
}
