package com.pixelpals.app.feature.home

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.GroundGait
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.stage.PetStage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RosterMovementPolicyTest {
    @Test fun matchingBodyLengthsReachTheSameFootOnBothStages() {
        for (pet in PetType.entries) {
            if (HomeGait.forPet(pet).isFloating) continue
            val adult = CompanionRestPreview.HOME_ACTOR_SIZE * PetArtworkScale.speciesSize(pet)
            val baby = CompanionRestPreview.HOME_ACTOR_SIZE * PetArtworkScale.speciesSize(pet, PetStage.BABY)
            assertEquals(pet.name, HomeGait.cycles(pet, adult, adult), HomeGait.cycles(pet, baby, baby), .001f)
            assertTrue(pet.name, HomeGait.cycles(pet, 90f, baby) > HomeGait.cycles(pet, 90f, adult))
        }
    }

    @Test fun aLongTripReachesCruiseSpeedEarlyWithoutBreakingTheSpeedLimit() {
        for (rate in listOf(30, 60, 120)) for (distance in listOf(12f, 145f, 1900f)) {
            val duration = (distance / 38f + .8f).coerceAtLeast(2.5f)
            var previous = 0f
            for (i in 1..kotlin.math.ceil(duration * rate).toInt()) {
                val x = distance * GroundGait.cruiseProgress(i.toFloat() / rate, duration, .8f)
                assertTrue(x - previous in 0f..(38f / rate + .001f))
                if (i == rate && distance > 100f) assertTrue(x in 22f..23f)
                previous = x
            }
            assertEquals(distance, previous, .01f)
        }
    }

    @Test fun brakingIncludesTheLastFractionOfATripAtEveryRefreshRate() {
        for (hz in listOf(30, 60, 120)) {
            val motion = CompanionMotion()
            motion.visitPoint(175f, motion.y)
            val start = motion.x
            var previousSpeed = 0f
            for (i in 1..hz * 10) {
                motion.advance(1f / hz, 200f, 800f, 1f, 80)
                assertTrue(motion.x in 175f..start)
                if (!motion.isApproaching) break
                previousSpeed = motion.speed
            }
            assertTrue(previousSpeed < 12f)
            assertEquals(175f, motion.x, .001f)
            assertEquals(start - 175f, motion.distanceTravelled, .01f)
            assertEquals(0f, motion.speed, 0f)
        }
    }
}
