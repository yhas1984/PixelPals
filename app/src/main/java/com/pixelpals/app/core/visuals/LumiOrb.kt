package com.pixelpals.app.core.visuals

import com.pixelpals.app.core.stage.PetStage

/** Coordinates in the original 384px motion cells. The pendant and eyes also contain cyan. */
internal class LumiOrb(val u: Float, val v: Float) {
    constructor(x: Int, y: Int) : this((x + .5f) / 384f, (y + .5f) / 384f)

    companion object {
        private val adult: Array<LumiOrb> = arrayOf(
            LumiOrb(284, 166), LumiOrb(275, 164), LumiOrb(283, 167), LumiOrb(282, 167),
            LumiOrb(99, 129), LumiOrb(98, 129), LumiOrb(97, 135), LumiOrb(97, 135),
            LumiOrb(102, 118), LumiOrb(103, 121), LumiOrb(101, 131), LumiOrb(107, 125),
            LumiOrb(274, 139), LumiOrb(290, 137), LumiOrb(276, 142), LumiOrb(275, 141),
            LumiOrb(109, 155), LumiOrb(91, 150), LumiOrb(102, 147), LumiOrb(105, 103),
            LumiOrb(99, 130), LumiOrb(103, 124), LumiOrb(99, 109), LumiOrb(95, 132),
            LumiOrb(273, 187), LumiOrb(271, 187), LumiOrb(272, 188), LumiOrb(271, 185),
            LumiOrb(118, 113), LumiOrb(109, 131), LumiOrb(106, 99), LumiOrb(106, 134),
            LumiOrb(295, 177), LumiOrb(288, 195), LumiOrb(220, 331), LumiOrb(220, 331),
            LumiOrb(289, 150), LumiOrb(290, 148), LumiOrb(286, 154), LumiOrb(291, 148),
        )
        private val baby: Array<LumiOrb> = arrayOf(
            LumiOrb(287, 175), LumiOrb(285, 174), LumiOrb(284, 175), LumiOrb(284, 176),
            LumiOrb(114, 130), LumiOrb(105, 139), LumiOrb(107, 138), LumiOrb(105, 139),
            LumiOrb(107, 122), LumiOrb(103, 127), LumiOrb(95, 140), LumiOrb(105, 125),
            LumiOrb(278, 147), LumiOrb(282, 148), LumiOrb(279, 153), LumiOrb(277, 148),
            LumiOrb(108, 162), LumiOrb(94, 153), LumiOrb(102, 144), LumiOrb(106, 107),
            LumiOrb(99, 132), LumiOrb(102, 135), LumiOrb(105, 114), LumiOrb(91, 136),
            LumiOrb(275, 182), LumiOrb(279, 183), LumiOrb(278, 182), LumiOrb(279, 182),
            LumiOrb(118, 115), LumiOrb(109, 130), LumiOrb(109, 105), LumiOrb(103, 137),
            LumiOrb(291, 175), LumiOrb(284, 193), LumiOrb(216, 319), LumiOrb(213, 320),
            LumiOrb(287, 152), LumiOrb(287, 151), LumiOrb(293, 151), LumiOrb(291, 151),
        )

        // Both V2 banks face right in locomotion but left at rest. The turn
        // changes its heading at the front pose (14), before the host flips.
        fun mirrored(frame: Int): Boolean = frame in 0..3 || frame in 12..13 ||
            frame in 24..27 || frame in 32..41

        fun at(stage: PetStage, frame: Int): LumiOrb {
            val atlas: Array<LumiOrb> = if (stage == PetStage.BABY) baby else adult
            return atlas.getOrElse(frame) { atlas.first() }
        }
    }
}
