package com.pixelpals.app.status

import com.pixelpals.app.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BondJourneyTest {
    @Test
    fun stageAndGoalAgreeAtThresholds() {
        assertEquals(R.string.bond_stage_new, BondJourney.stageResource(11))
        assertEquals(R.string.bond_stage_close, BondJourney.stageResource(12))
        assertEquals(R.string.bond_stage_inseparable, BondJourney.stageResource(35))
        assertEquals(R.string.bond_stage_soulmates, BondJourney.stageResource(70))
        // At 35 the pet is already "inseparable"; the goal is soulmates.
        assertEquals(R.string.bond_goal_strong to 35, BondJourney.nextGoal(35))
        assertEquals(R.string.bond_goal_routine to 1, BondJourney.nextGoal(34))
        assertNull(BondJourney.nextGoal(70))
    }
}
