package com.pixelpals.app.feature.home

import com.pixelpals.app.core.review.ReviewMoment
import com.pixelpals.app.core.review.ReviewPromptInput
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [PendingCompanionEvents] es el estado consumible que Aventuras recolecta bajo
 * repeatOnLifecycle en lugar de los antiguos SharedFlow sin replay: el botín y
 * el momento de review sobreviven a pausa/rotación sin colector y se consumen
 * una sola vez, con la recompensa siempre antes que el review.
 */
class AdventuresEventPersistenceTest {
    @Test
    fun pendingRewardAndReviewSurviveWithoutCollectorAndAreConsumedOnce() {
        val events = PendingCompanionEvents()
        val reward: ExpeditionReward = sampleReward(emoji = "🌸", coins = 12)
        val moment: ReviewPromptInput = sampleMoment()
        events.publish(reward, moment)
        // No hay ningún colector todavía (pestaña pausada/oculta o rotación):
        // el estado sigue disponible para el colector que llegue después.
        val replayed: PendingCompanionEvents.State = runBlocking { events.state.first() }
        assertEquals(listOf(reward), replayed.rewards)
        assertEquals(listOf(moment), replayed.reviewMoments)
        // Primero se consume el botín; después el momento de review.
        assertEquals(reward, events.consumeReward())
        assertNull(events.consumeReward())
        assertEquals(listOf(moment), events.state.value.reviewMoments)
        assertEquals(moment, events.consumeReviewMoment())
        assertNull(events.consumeReviewMoment())
        assertEquals(PendingCompanionEvents.State(), events.state.value)
        // Un colector recreado después ya no ve nada pendiente: no se duplica.
        assertEquals(PendingCompanionEvents.State(), runBlocking { events.state.first() })
    }

    @Test
    fun rewardWithoutReviewStillPublishesAndConsumesOnce() {
        val events = PendingCompanionEvents()
        val reward: ExpeditionReward = sampleReward(emoji = "⛏", coins = 0)
        events.publish(reward, reviewMoment = null)
        assertEquals(listOf(reward), events.state.value.rewards)
        assertTrue(events.state.value.reviewMoments.isEmpty())
        assertEquals(reward, events.consumeReward())
        assertNull(events.consumeReward())
        assertNull(events.consumeReviewMoment())
    }

    @Test
    fun recreatedViewDoesNotReplayConsumedRewardButReviewRemainsPending() {
        val events = PendingCompanionEvents()
        val reward: ExpeditionReward = sampleReward(emoji = "🌸", coins = 12)
        val moment: ReviewPromptInput = sampleMoment()
        events.publish(reward, moment)
        // Primera vista: muestra el botín y lo consume al mostrarlo.
        val firstView: PendingCompanionEvents.State = runBlocking { events.state.first() }
        assertEquals(listOf(reward), firstView.rewards)
        assertEquals(reward, events.consumeReward())
        // La actividad se recrea antes de que el botín se cierre: el botín ya
        // no se vuelve a mostrar, pero el review pendiente sigue disponible.
        val recreatedView: PendingCompanionEvents.State = runBlocking { events.state.first() }
        assertTrue(recreatedView.rewards.isEmpty())
        assertEquals(listOf(moment), recreatedView.reviewMoments)
        assertEquals(moment, events.consumeReviewMoment())
        // Una nueva recreación ya no repite ni el botín ni el review.
        assertEquals(PendingCompanionEvents.State(), runBlocking { events.state.first() })
    }

    @Test
    fun consecutiveReturnsKeepRewardBeforeReviewInFifoOrder() {
        val events = PendingCompanionEvents()
        val firstReward: ExpeditionReward = sampleReward(emoji = "🌸", coins = 12)
        val secondReward: ExpeditionReward = sampleReward(emoji = "🍄", coins = 8)
        val firstMoment: ReviewPromptInput = sampleMoment(eventAt = NOW_MS)
        val secondMoment: ReviewPromptInput = sampleMoment(eventAt = NOW_MS + 1_000L)
        events.publish(firstReward, firstMoment)
        events.publish(secondReward, secondMoment)
        val consumed: MutableList<String> = mutableListOf()
        while (true) {
            val reward: ExpeditionReward = events.consumeReward() ?: break
            consumed += "reward:${reward.treasureEmoji}"
        }
        while (true) {
            val moment: ReviewPromptInput = events.consumeReviewMoment() ?: break
            consumed += "review:${moment.eventAt}"
        }
        assertEquals(
            listOf("reward:🌸", "reward:🍄", "review:$NOW_MS", "review:${NOW_MS + 1_000L}"),
            consumed,
        )
        assertEquals(PendingCompanionEvents.State(), events.state.value)
    }
}

private const val NOW_MS: Long = 1_800_000_000_000L

private fun sampleReward(emoji: String, coins: Int): ExpeditionReward = ExpeditionReward(
    treasureEmoji = emoji,
    isNewTreasure = true,
    coinsGained = coins,
    bondGained = 8,
    decorationIds = listOf("wildflowers"),
)

private fun sampleMoment(
    moment: ReviewMoment = ReviewMoment.EXPEDITION_REWARD,
    eventAt: Long = NOW_MS,
): ReviewPromptInput = ReviewPromptInput(
    moment = moment,
    firstSeenAt = NOW_MS - 10L * 24L * 60L * 60L * 1000L,
    sessionCount = 5,
    distinctDays = 4,
    bond = 20,
    careStreakDays = 3,
    eventAt = eventAt,
)
