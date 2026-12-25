package com.pixelpals.app.feature.home

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import kotlin.math.sin

/** A short pause to notice one real detail in the room. No reward, care action or saved event. */
internal class HabitatEncounter(private val pet: PetType, private val stage: PetStage, disc: Boolean = false, private val pond: Boolean = false) {
    private val baby = stage == PetStage.BABY
    private var wait = if (baby) 8f else 11f
    private var sequence = 0
    private val duration = when (pet) {
        PetType.CORGI, PetType.GINGER, PetType.DIABLILLO -> 1.95f
        PetType.TARO, PetType.MENTA, PetType.ANGEL -> 2.65f
        else -> 2.35f
    } * if (baby) 1.12f else 1f
    var active = false
        private set
    var progress = 0f
        private set
    var index = 0
        private set
    var x = 0f
        private set
    var y = 0f
        private set
    var side = 1f
        private set
    var size = 0f
        private set
    val ready: Boolean get() = wait <= 0f

    fun elapse(seconds: Float) {
        if (!active && wait > 0f) wait -= seconds.coerceAtLeast(0f)
    }

    fun begin(actorX: Float, floor: Float, actorSize: Float, left: Boolean, seconds: Float = 0f) {
        if (!ready || active) return
        beginContact(actorX, floor, actorSize, left)
        chooseDetail(actorX, left, seconds)
        sequence++
    }

    /** Also used by placed toys, which supply their own timing and visual response. */
    fun beginContact(actorX: Float, floor: Float, actorSize: Float, left: Boolean): Unit {
        x = actorX
        y = floor
        size = actorSize
        side = if (left) -1f else 1f
        progress = 0f
        active = true
    }

    private fun chooseDetail(actorX: Float, left: Boolean, seconds: Float): Unit {
        index = when (pet) {
            PetType.MOKI, PetType.TARO -> if (actorX < 440f || left && actorX < 660f) 0 else 1
            PetType.TELA -> sequence % 3
            PetType.DIABLILLO -> if (left) 2 else 1
            else -> (sequence * 3 + if (left) 0 else 1) % 5
        }
        // Pick a detail that will not wrap back to its source during this gesture.
        if (pet != PetType.MOKI && pet != PetType.TARO && pet != PetType.LUMI) {
            val count = when (pet) {
                PetType.DIABLILLO -> 9
                PetType.TELA -> 6
                PetType.YUKI -> 19
                else -> 5
            }
            val time = if (baby) seconds * .78f else seconds
            for (offset in 0 until count) {
                val candidate = (index + offset) % count
                if (pet == PetType.DIABLILLO && candidate % 2 != index % 2) continue
                if (phase(time, candidate) in .08f.. .74f) {
                    index = candidate
                    break
                }
            }
        }

    }

    fun advance(seconds: Float) {
        if (!active) return
        progress = (progress + seconds.coerceIn(0f, .1f) / duration).coerceAtMost(1f)
        if (progress >= 1f) cancel()
    }

    fun cancel() {
        if (!active) return
        active = false
        wait = (if (baby) 23f else 31f) + (sequence * 7 % 13)
    }

    // The detail arrives first. The pose follows, then settles before locomotion resumes.
    val approach: Float get() = smooth(.02f, .47f) * (1f - smooth(.62f, 1f))
    val attention: Float get() = smooth(.16f, .48f) * (1f - smooth(.66f, .94f))
    val beat: Float get() = sin(smooth(.39f, .78f) * Math.PI.toFloat()).coerceAtLeast(0f)
    val posePhase: Float get() = ((progress - .15f) / .77f).coerceIn(0f, 1f)
    val tilt: Float get() = when (pet) {
        PetType.MOKI, PetType.TARO, PetType.YUKI -> -5f * attention + 3f * beat
        PetType.CORGI, PetType.GINGER -> 4f * beat
        PetType.MENTA, PetType.TELA -> 6f * attention - 10f * beat
        else -> -4f * attention
    } * if (baby) 1.15f else 1f
    val lift: Float get() = size * beat * when (pet) {
        PetType.BLOOP -> .12f
        PetType.ANGEL -> .09f
        PetType.DIABLILLO -> .065f
        PetType.PATITO -> if (pond) 0f else .065f
        else -> 0f
    }

    companion object {
        fun seed(index: Int): Float = (index * .618034f + .17f) % 1f
        fun phase(time: Float, index: Int): Float = (time * (.059f + .008f * (index % 4)) + seed(index)) % 1f
    }

    private fun smooth(from: Float, to: Float): Float {
        val t = ((progress - from) / (to - from)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    /** Existing atlas poses. Named clips retain the native articulated rendering of the first trio. */
    val clip: String? get() = when (pet) {
        PetType.CORGI -> "SNIFF"
        PetType.GINGER -> "curious"
        PetType.LUMI -> "spark"
        else -> null
    }

    private val poses = when (pet) {
        // Spring forward with the ball-chase pose, then follow the disc with the head up.
        PetType.CORGI -> if (disc) intArrayOf(0, 2, 2, 0, 0, 0, 0) else null
        PetType.MOKI -> intArrayOf(0, 1, 2, 3, 2, 1, 0)
        PetType.TARO -> intArrayOf(0, 36, 37, 38, 39, 0)
        PetType.PATITO -> if (pond) intArrayOf(0, 2, 1, 3, 1, 2, 0) else intArrayOf(8, 11, 12, 11, 8)
        PetType.BLOOP -> if (baby) intArrayOf(0, 1, 4, 1, 0) else intArrayOf(0, 1, 2, 1, 0)
        PetType.ANGEL -> if (baby) intArrayOf(0, 1, 8, 12, 0) else intArrayOf(0, 8, 8, 15, 0)
        PetType.DIABLILLO -> intArrayOf(0, 1, 7, 9, 0)
        PetType.YUKI -> if (baby) intArrayOf(0, 1, 11, 8, 0) else intArrayOf(0, 2, 9, 10, 0)
        PetType.MENTA -> if (baby) intArrayOf(0, 2, 1, 3, 0) else intArrayOf(0, 1, 2, 1, 0)
        PetType.TELA -> intArrayOf(0, 2, 33, 1, 0)
        else -> null
    }
    val frame: Int? get() = poses?.let { it[(posePhase * it.size).toInt().coerceAtMost(it.lastIndex)] }
}
