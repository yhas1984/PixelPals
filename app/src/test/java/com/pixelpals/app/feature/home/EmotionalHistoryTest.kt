package com.pixelpals.app.feature.home

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.BondMoment
import com.pixelpals.app.database.CompanionJournalEntity
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.*
import org.junit.Test

class EmotionalHistoryTest {
    private val zone = ZoneId.of("Europe/Madrid")
    private val now = ZonedDateTime.of(2026, 3, 30, 8, 0, 0, 0, zone)
    private fun event(days: Long, hour: Int = 8, action: String = "PLAY") =
        CompanionJournalEntity("$days-$hour-$action", "ginger", "care", action,
            now.minusDays(days).withHour(hour).toInstant().toEpochMilli())
    private fun recall(vararg rows: CompanionJournalEntity) =
        EmotionalHistory.recall(PetType.GINGER, rows.toList(), now.toInstant().toEpochMilli(), zone)

    @Test fun threeLocalDaysInTheSameBandOutweighALaterUnrelatedMoment() {
        val history = listOf(event(6), event(3, 9), event(2, 11), event(1, 21, "PET"))
        assertEquals(SharedMoment(BondMoment.PLAY, 2, 3), recall(*history.toTypedArray()))
        assertEquals(SharedMoment(BondMoment.PET, 1), recall(*history.takeLast(3).toTypedArray()))
        assertEquals(SharedMoment(BondMoment.PLAY, 2, 3), recall(*history.reversed().toTypedArray()))
    }

    @Test fun repeatedTouchesOnOneDayAndTiedPatternsAreNotRituals() {
        assertFalse(recall(event(1), event(1, 10), event(2))!!.isRitual)
        val rows = (1L..3L).flatMap { listOf(event(it), event(it, 9, "FEED")) }
        assertEquals(SharedMoment(BondMoment.FEED, 1), recall(*rows.toTypedArray()))
    }

    @Test fun ignoresOtherPetsObjectsUnknownActionsTodayFutureAndExpiredHistory() {
        assertNull(recall(event(1).copy(petId = "lumi"), event(1).copy(kind = "object"),
            event(1, action = "UNKNOWN"), event(0, 7), event(-1), event(29), event(2).copy(occurredAt = 0)))
        for (pet in PetType.entries) {
            val rows = listOf(event(1).copy(petId = pet.name.lowercase()))
            assertEquals(SharedMoment(BondMoment.PLAY, 1),
                EmotionalHistory.recall(pet, rows, now.toInstant().toEpochMilli(), zone))
        }
    }

    @Test fun aWeekWithoutPracticeRetiresARitualButKeepsTheActualMemory() {
        assertTrue(recall(event(7), event(15), event(28))!!.isRitual)
        assertEquals(SharedMoment(BondMoment.PLAY, 8), recall(event(8), event(15), event(28)))
    }

    @Test fun localMidnightAndDaylightSavingDoNotDependOnTwentyFourHourBlocks() {
        val thisMorning = now.minusDays(1)
        val earlier = thisMorning.minusDays(1).withHour(23)
        assertEquals(SharedMoment(BondMoment.PLAY, 1), EmotionalHistory.recall(PetType.GINGER,
            listOf(event(1).copy(occurredAt = earlier.toInstant().toEpochMilli())),
            thisMorning.toInstant().toEpochMilli(), zone))
    }
}
