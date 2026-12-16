package com.pixelpals.app.core.care

import com.pixelpals.app.status.CareAction
import com.pixelpals.app.status.PetMood
import com.pixelpals.app.status.PetStatusSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CareReminderPolicyTest {
    private val policy = CareReminderPolicy()

    @Test
    fun decide_prioritizesSicknessAndMedicine() {
        val decision = policy.decide(createContext(createSnapshot(condition = PetCondition.SICK)))

        assertEquals(CareReminderType.SICK, decision?.type)
        assertEquals(CareAction.MEDICINE, decision?.action)
    }

    @Test
    fun decide_usesDominantNeedOnly() {
        val snapshot = createSnapshot(hunger = 12, hygiene = 10, energy = 8)

        val decision = policy.decide(createContext(snapshot))

        assertEquals(CareReminderType.SATIETY, decision?.type)
        assertEquals(CareAction.FEED, decision?.action)
    }

    @Test
    fun decide_blocksQuietHours() {
        val context = createContext(createSnapshot(hunger = 10)).copy(localHour = 23)

        val decision = policy.decide(context)

        assertNull(decision)
    }

    @Test
    fun decide_blocksAfterOneDailyNotification() {
        val state = CareReminderState(sentDay = TODAY, sentCount = 1)

        val decision = policy.decide(createContext(createSnapshot(hunger = 10), state))

        assertNull(decision)
    }

    @Test
    fun decide_blocksRecentlyCaredPet() {
        val snapshot = createSnapshot(hunger = 10, lastInteractionAt = NOW - 10L * 60L * 1_000L)

        val decision = policy.decide(createContext(snapshot))

        assertNull(decision)
    }

    @Test
    fun decide_blocksSnoozedReminder() {
        val state = CareReminderState(snoozedUntil = NOW + CareReminderPolicy.SNOOZE_MILLIS)

        val decision = policy.decide(createContext(createSnapshot(hunger = 10), state))

        assertNull(decision)
    }

    @Test
    fun decide_afterSnoozeWindowReturnsDeferredReminderIgnoringDailyCapCooldownAndRecentInteraction() {
        val snoozeUntil: Long = NOW + CareReminderPolicy.SNOOZE_MILLIS
        // Estado típico tras enviar a las 14:00 y pulsar «Más tarde» (2 h):
        // cupo diario consumido, cooldown de 6 h y de tipo de 12 h activos.
        val state = CareReminderState(
            lastType = CareReminderType.SATIETY,
            lastSentAt = NOW,
            sentDay = TODAY,
            sentCount = 1,
            snoozedUntil = snoozeUntil,
        )
        // Además hay una interacción reciente (5 min antes del vencimiento).
        val snapshot = createSnapshot(hunger = 10, lastInteractionAt = snoozeUntil - 5L * MINUTE)

        assertNull(policy.decide(createContext(snapshot, state, now = snoozeUntil - 1L, localHour = 16)))

        val decision = policy.decide(createContext(snapshot, state, now = snoozeUntil, localHour = 16))

        assertEquals(CareReminderType.SATIETY, decision?.type)
        assertEquals(CareAction.FEED, decision?.action)
    }

    @Test
    fun decide_expiredSnoozeStillRespectsQuietHours() {
        val snoozeUntil: Long = NOW + CareReminderPolicy.SNOOZE_MILLIS
        val state = CareReminderState(
            lastType = CareReminderType.SATIETY,
            lastSentAt = NOW,
            sentDay = TODAY,
            sentCount = 1,
            snoozedUntil = snoozeUntil,
        )
        val snapshot = createSnapshot(hunger = 10, lastInteractionAt = snoozeUntil - 8L * HOUR)

        // 23:00: el snooze venció pero la franja silenciosa sigue mandando.
        assertNull(policy.decide(createContext(snapshot, state, now = snoozeUntil, localHour = 23)))
    }

    @Test
    fun decide_expiredSnoozeStillRespectsDisabledTypes() {
        val snoozeUntil: Long = NOW + CareReminderPolicy.SNOOZE_MILLIS
        val state = CareReminderState(
            lastType = CareReminderType.SATIETY,
            lastSentAt = NOW,
            sentDay = TODAY,
            sentCount = 1,
            snoozedUntil = snoozeUntil,
        )
        // Solo SATIETY está por debajo del umbral y está deshabilitado; la
        // atención aún no vence (última interacción hace 1 h).
        val snapshot = createSnapshot(hunger = 10, lastInteractionAt = snoozeUntil - 1L * HOUR)

        val decision = policy.decide(
            createContext(
                snapshot = snapshot,
                state = state,
                now = snoozeUntil,
                localHour = 16,
                disabledTypes = setOf(CareReminderType.SATIETY),
            ),
        )

        assertNull(decision)
    }

    @Test
    fun getNextEvaluationDelayMillis_afterSendingTodayWaitsForNextDayQuietEnd() {
        // Enviado hoy a las 14:00 (reloj fijo): no debe volver a evaluar cada 30 min.
        val state = CareReminderState(
            lastType = CareReminderType.SATIETY,
            lastSentAt = NOW - 10L * MINUTE,
            sentDay = TODAY,
            sentCount = 1,
        )
        val snapshot = createSnapshot(hunger = 10)

        val delay = policy.getNextEvaluationDelayMillis(createContext(snapshot, state, localHour = 14))

        // 14:00 → medianoche (10 h) + horas silenciosas 22-08 (8 h) = mañana 08:00.
        assertEquals(18L * HOUR, delay)
        assertNotEquals(30L * MINUTE, delay)
    }

    @Test
    fun getNextEvaluationDelayMillis_afterSendingTodayWithoutQuietHoursWaitsForMidnight() {
        val state = CareReminderState(
            lastType = null,
            lastSentAt = NOW - 7L * HOUR,
            sentDay = TODAY,
            sentCount = 1,
        )
        val snapshot = createSnapshot(hunger = 10)

        val delay = policy.getNextEvaluationDelayMillis(
            createContext(
                snapshot = snapshot,
                state = state,
                localHour = 14,
                quietStartHour = 22,
                quietEndHour = 22,
            ),
        )

        assertEquals(10L * HOUR, delay)
        assertNotEquals(30L * MINUTE, delay)
    }

    @Test
    fun getNextEvaluationDelayMillis_inQuietHoursPointsToWindowEnd() {
        val state = CareReminderState()
        val snapshot = createSnapshot(hunger = 10)

        val at23 = policy.getNextEvaluationDelayMillis(createContext(snapshot, state, localHour = 23))
        assertEquals(9L * HOUR, at23)

        val nowAt3 = NOW + 3L * HOUR
        val at3 = policy.getNextEvaluationDelayMillis(
            createContext(snapshot, state, now = nowAt3, localHour = 3),
        )
        assertEquals(5L * HOUR, at3)
    }

    @Test
    fun getNextEvaluationDelayMillis_waitsForSnoozeWindow() {
        val snoozeUntil: Long = NOW + 2L * HOUR
        val state = CareReminderState(
            lastType = CareReminderType.SATIETY,
            lastSentAt = NOW,
            sentDay = TODAY,
            sentCount = 1,
            snoozedUntil = snoozeUntil,
        )
        val snapshot = createSnapshot(hunger = 10)

        val delay = policy.getNextEvaluationDelayMillis(createContext(snapshot, state, localHour = 14))

        assertEquals(2L * HOUR, delay)
    }

    @Test
    fun getNextEvaluationDelayMillis_expiredSnoozeInQuietHoursWaitsForWindowEnd() {
        val nowAt3 = NOW + 3L * HOUR
        val state = CareReminderState(
            lastType = CareReminderType.SATIETY,
            lastSentAt = nowAt3 - 3L * HOUR,
            sentDay = TODAY,
            sentCount = 1,
            snoozedUntil = nowAt3 - 2L * HOUR,
        )
        val snapshot = createSnapshot(hunger = 10, lastInteractionAt = nowAt3 - 8L * HOUR)

        val delay = policy.getNextEvaluationDelayMillis(
            createContext(snapshot, state, now = nowAt3, localHour = 3),
        )

        // 03:00 → fin de franja 08:00; no debe saltar al día siguiente.
        assertEquals(5L * HOUR, delay)
    }

    @Test
    fun getNextEvaluationDelayMillis_respectsCooldownAndSameTypeCooldown() {
        val snapshot = createSnapshot(hunger = 20)

        val sameTypeDelay = policy.getNextEvaluationDelayMillis(
            createContext(
                snapshot = snapshot,
                state = CareReminderState(
                    lastType = CareReminderType.SATIETY,
                    lastSentAt = NOW - 2L * HOUR,
                    sentDay = TODAY,
                    sentCount = 0,
                ),
                localHour = 14,
            ),
        )
        // Mismo tipo: 12 h desde el último envío (quedan 10 h).
        assertEquals(10L * HOUR, sameTypeDelay)

        val otherTypeDelay = policy.getNextEvaluationDelayMillis(
            createContext(
                snapshot = snapshot,
                state = CareReminderState(
                    lastType = CareReminderType.HYGIENE,
                    lastSentAt = NOW - 2L * HOUR,
                    sentDay = TODAY,
                    sentCount = 0,
                ),
                localHour = 14,
            ),
        )
        // Otro tipo: solo cooldown general de 6 h (quedan 4 h).
        assertEquals(4L * HOUR, otherTypeDelay)
    }

    @Test
    fun getNextEvaluationDelayMillis_usesNeedAndAttentionTiming() {
        val state = CareReminderState()

        val needDelay = policy.getNextEvaluationDelayMillis(
            createContext(
                snapshot = createSnapshot(hunger = 36, lastInteractionAt = NOW - 1L * HOUR),
                state = state,
                localHour = 14,
            ),
        )
        // Saciedad 36 → umbral 30 con decaimiento 6/h → 1 h.
        assertEquals(1L * HOUR, needDelay)

        val attentionDelay = policy.getNextEvaluationDelayMillis(
            createContext(
                snapshot = createSnapshot(lastInteractionAt = NOW - 1L * HOUR),
                state = state,
                localHour = 14,
            ),
        )
        // Atención a las 6 h de la última interacción (hace 1 h → quedan 5 h).
        assertEquals(5L * HOUR, attentionDelay)
    }

    @Test
    fun getNextEvaluationDelayMillis_waitsForRecentInteractionWindow() {
        val snapshot = createSnapshot(hunger = 10, lastInteractionAt = NOW - 10L * MINUTE)

        assertNull(policy.decide(createContext(snapshot, localHour = 14)))

        val delay = policy.getNextEvaluationDelayMillis(
            createContext(snapshot, CareReminderState(), localHour = 14),
        )
        assertEquals(20L * MINUTE, delay)

        val atInteractionClear = policy.decide(
            createContext(snapshot, CareReminderState(), now = NOW + 20L * MINUTE, localHour = 14),
        )
        assertEquals(CareReminderType.SATIETY, atInteractionClear?.type)
    }

    @Test
    fun getNextEvaluationDelayMillis_ignoresDisabledTypeInsteadOfSpinningEvery30Minutes() {
        val snapshot = createSnapshot(hunger = 10, lastInteractionAt = NOW - 1L * HOUR)

        val delay = policy.getNextEvaluationDelayMillis(
            createContext(
                snapshot = snapshot,
                state = CareReminderState(),
                localHour = 14,
                disabledTypes = setOf(CareReminderType.SATIETY),
            ),
        )

        // Sin SATIETY, la siguiente ventana real es la atención a las 6 h (5 h).
        assertEquals(5L * HOUR, delay)
    }

    @Test
    fun getNextEvaluationDelayMillis_sickPetAlreadyNotifiedTodayDoesNotRepeatEvery30Minutes() {
        val state = CareReminderState(
            lastType = CareReminderType.SICK,
            lastSentAt = NOW,
            sentDay = TODAY,
            sentCount = 1,
        )

        val delay = policy.getNextEvaluationDelayMillis(
            createContext(createSnapshot(condition = PetCondition.SICK), state, localHour = 14),
        )

        assertEquals(18L * HOUR, delay)
    }

    @Test
    fun isQuietHour_wrapsMidnight() {
        val context = createContext(createSnapshot(), localHour = 23)

        assertTrue(policy.isQuietHour(context))
        assertTrue(policy.isQuietHour(context.copy(localHour = 22)))
        assertTrue(policy.isQuietHour(context.copy(localHour = 0)))
        assertTrue(policy.isQuietHour(context.copy(localHour = 7)))
        assertFalse(policy.isQuietHour(context.copy(localHour = 8)))
        assertFalse(policy.isQuietHour(context.copy(localHour = 14)))
    }

    private fun createContext(
        snapshot: PetStatusSnapshot,
        state: CareReminderState = CareReminderState(),
        now: Long = NOW,
        localHour: Int = 14,
        todayKey: String = TODAY,
        quietStartHour: Int = 22,
        quietEndHour: Int = 8,
        disabledTypes: Set<CareReminderType> = emptySet(),
    ): CareReminderContext = CareReminderContext(
        snapshot = snapshot,
        state = state,
        now = now,
        todayKey = todayKey,
        localHour = localHour,
        quietStartHour = quietStartHour,
        quietEndHour = quietEndHour,
        disabledTypes = disabledTypes,
    )

    private fun createSnapshot(
        hunger: Int = 80,
        energy: Int = 80,
        hygiene: Int = 80,
        condition: PetCondition = PetCondition.HEALTHY,
        lastInteractionAt: Long = NOW - 8L * 60L * 60L * 1_000L,
    ): PetStatusSnapshot = PetStatusSnapshot(
        petId = "taro",
        health = 80,
        energy = energy,
        hunger = hunger,
        hygiene = hygiene,
        bond = 20,
        mood = PetMood.HAPPY,
        careStreakDays = 1,
        softCurrency = 0,
        dominantSuggestion = CareAction.FEED,
        memoriesUnlocked = 1,
        condition = condition,
        lastInteractionAt = lastInteractionAt,
    )

    private companion object {
        const val NOW: Long = 1_800_000_000_000L
        const val TODAY: String = "2027-01-15"
        const val MINUTE: Long = 60L * 1_000L
        const val HOUR: Long = 60L * MINUTE
    }
}
