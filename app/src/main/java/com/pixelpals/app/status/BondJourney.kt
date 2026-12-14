package com.pixelpals.app.status

import com.pixelpals.app.R

/** Bond stages and the next goal always name the same ladder (12/35/70). */
object BondJourney {
    fun stageResource(bond: Int): Int = when {
        bond >= 70 -> R.string.bond_stage_soulmates
        bond >= 35 -> R.string.bond_stage_inseparable
        bond >= 12 -> R.string.bond_stage_close
        else -> R.string.bond_stage_new
    }

    /** Goal label resource to remaining points, or null at the top stage. */
    fun nextGoal(bond: Int): Pair<Int, Int>? = when {
        bond < 12 -> R.string.bond_goal_accessory to 12 - bond
        bond < 35 -> R.string.bond_goal_routine to 35 - bond
        bond < 70 -> R.string.bond_goal_strong to 70 - bond
        else -> null
    }
}
