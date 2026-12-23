package com.pixelpals.app.feature.home

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.BondMoment
import com.pixelpals.app.core.motion.SeededPetRandom
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.database.CompanionHomeEntity
import com.pixelpals.app.database.CompanionJournalEntity
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.*
import org.junit.Test

class LearnedPersonalityTest {
    private val zone = ZoneId.of("Europe/Madrid")
    private val now = ZonedDateTime.of(2026, 3, 30, 18, 30, 0, 0, zone)
    private fun history(action: String, days: IntRange, pet: PetType = PetType.CORGI) = days.map { day ->
        CompanionJournalEntity("$pet-$day-$action", pet.name.lowercase(), "care", action,
            now.minusDays(day.toLong()).minusMinutes(15).toInstant().toEpochMilli())
    }
    private fun learn(rows: List<CompanionJournalEntity>, pet: PetType = PetType.CORGI) =
        LearnedPersonality.derive(pet, rows, now.toInstant().toEpochMilli(), zone)

    @Test fun onlyDistinctLocalDatesOfRealCareCount() {
        val today = history("PLAY", 0..0).single()
        val invalid = listOf(today.copy(petId = "lumi"), today.copy(kind = "object"),
            today.copy(detail = "REST"), today.copy(occurredAt = 0L), today.copy(occurredAt = Long.MAX_VALUE))
        assertEquals(LearnedPersonality.initial, learn(invalid))
        val repeated = List(100) { today.copy(id = it.toString(), occurredAt = today.occurredAt - it) }
        assertEquals(1, learn(repeated).days)
        assertFalse(learn(repeated + history("PLAY", 1..1)).established)
        assertEquals(Temperament.PLAYFUL, learn(repeated + history("PLAY", 1..2)).temperament)
        assertEquals(learn(history("PLAY", 0..2)), learn(repeated + history("PLAY", 1..2)))
    }

    @Test fun sameSpeciesCanGrowDifferentlyAndDaysWithoutCareDoNotEraseIt() {
        for (pet in listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI)) {
            val games = history("PLAY", 2..9, pet)
            val affection = history("PET", 2..9, pet)
            val food = history("FEED", 2..9, pet)
            assertEquals(Temperament.PLAYFUL, learn(games, pet).temperament)
            assertEquals(Temperament.AFFECTIONATE, learn(affection, pet).temperament)
            assertEquals(Temperament.CALM, learn(food, pet).temperament)
            val varied = learn(games + affection + food, pet)
            assertEquals(Temperament.VERSATILE, varied.temperament)
            assertEquals(1f, varied.play + varied.affection + varied.calm, .001f)
            assertEquals(learn(games, pet), LearnedPersonality.derive(pet, games,
                now.plusYears(1).toInstant().toEpochMilli(), zone))
        }
        assertEquals(LearnedPersonality.initial, learn(history("FEED", 0..10, PetType.TARO), PetType.TARO))
    }

    @Test fun recentChoicesCanChangeAnEstablishedPatternWithoutSingleDaySwings() {
        val past = history("PLAY", 6..35)
        assertEquals(14, learn(past).days)
        assertEquals(Temperament.PLAYFUL, learn(past + history("PET", 5..5)).temperament)
        val mixed = past + history("PET", 1..5)
        assertEquals(Temperament.VERSATILE, learn(mixed).temperament)
        val changed = past + history("PET", 0..5)
        assertEquals(Temperament.AFFECTIONATE, learn(changed).temperament)
        assertEquals(learn(changed), learn(changed.reversed()))
        assertEquals(learn(changed), learn(history("PLAY", 6..13) + history("PET", 0..5)))
    }

    @Test fun tempoAndInvitationRatesAreBoundedAndRespondToRecentHistory() {
        val base = CompanionTraits(1f, 1f)
        val playful = learn(history("PLAY", 1..7))
        val calm = learn(history("FEED", 1..7))
        val developing = learn(history("PLAY", 1..2))
        assertSame(base, developing.movement(base))
        assertTrue(playful.movement(base).tempo > learn(history("PLAY", 1..3)).movement(base).tempo)
        assertTrue(calm.movement(base).tempo < base.tempo)
        assertTrue(calm.toyInterest(1f) < playful.toyInterest(0f))
        assertTrue(calm.curiosity(.5f) < playful.curiosity(.5f))
        for (profile in listOf(calm, playful, learn(history("PET", 1..7)))) {
            val traits = profile.movement(CompanionTraits(.85f, 1.3f))
            assertTrue(traits.tempo in .85f..1.15f)
            assertTrue(traits.initiative in .7f..1.3f)
        }
        fun canAskAgain(profile: LearnedPersonality, now: Long): Boolean {
            val offers = InvitationMemory()
            offers.offer(PetType.CORGI, 35, 0, Invitation.GAME, profile)
            return offers.offer(PetType.CORGI, 35, now, Invitation.GAME, profile) != null
        }
        assertFalse(canAskAgain(playful, 149_999L))
        assertTrue(canAskAgain(playful, 160_000L))
        assertFalse(canAskAgain(calm, 180_000L))
        assertTrue(canAskAgain(calm, 300_000L))
        assertEquals(CompanionTraits.derive(PetType.CORGI, null, 35),
            CompanionTraits.derive(PetType.CORGI, CompanionHomeEntity("ginger", playCount = 99), 35))
    }

    @Test fun shortReturnsRespectCurrentEnergyAndDoNotResurrectAnOldPreference() {
        val playful = learn(history("PLAY", 0..5))
        val varied = learn(history("PLAY", 0..5) + history("FEED", 0..5))
        assertEquals(BondMoment.PET, playful.returnGesture(BondMoment.FEED, 49))
        assertEquals(BondMoment.PLAY, playful.returnGesture(BondMoment.FEED, 50))
        assertEquals(BondMoment.RETURN, varied.returnGesture(BondMoment.PLAY, 75))
        assertEquals(BondMoment.PLAY, LearnedPersonality.initial.returnGesture(BondMoment.PLAY, 75))
        assertEquals(BondMoment.PET, LearnedPersonality.initial.returnGesture(BondMoment.PLAY, 40))
    }

    @Test fun gesturesAlternateWithNaturalBreaksAndDoNotForcePlayWhenTired() {
        val sequence = FamiliarGesture()
        val playful = learn(history("PLAY", 0..8))
        val varied = learn(history("PLAY", 0..8) + history("PET", 0..8))
        assertEquals(BondMoment.PET, sequence.nextFor(playful, BondMoment.FEED, 70, 40))
        assertNull(sequence.nextFor(playful, null, 70, 90))
        assertEquals(BondMoment.PLAY, sequence.nextFor(playful, null, 70, 90))
        val gestures = (1..5).mapNotNull { sequence.nextFor(varied, null, 35, 90) }
        assertEquals(listOf(BondMoment.PET, BondMoment.PLAY, BondMoment.FEED), gestures)
    }

    @Test fun learnedExpressionsAreSpeciesSpecificAndCareStillTakesPrecedence() {
        val pets = listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI)
        val clips = listOf(listOf("INVITE","LOOK","SNIFF"), listOf("tail","blink","groom"),
            listOf("magic","front_social","meal_glow"))
        for ((i, pet) in pets.withIndex()) for (stage in PetStage.entries) {
            for ((j, action) in listOf("PLAY","PET","FEED").withIndex()) {
                val personality = learn(history(action, 0..8, pet), pet)
                val expressions = HomeExpressions(pet, stage, SeededPetRandom(21)) { 1f }
                val motion = CompanionMotion()
                for (frame in 0..70) {
                    if (expressions.advance(.1f, motion, 35, personality = personality)) break
                }
                assertEquals("$pet $stage $action", clips[i][j], expressions.clip)
                expressions.cancel()
                expressions.request(BondMoment.PET)
                expressions.advance(.05f, motion, 35, personality = personality)
                assertEquals(clips[i][1], expressions.clip)
            }
        }
    }
}
