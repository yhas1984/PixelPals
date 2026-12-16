package com.pixelpals.app.core.care

import com.pixelpals.app.status.CareAction
import com.pixelpals.app.status.PetStatusSnapshot
import java.time.Instant
import java.time.ZoneId
import kotlin.math.ceil

enum class CareReminderType {
    SATIETY,
    ENERGY,
    HYGIENE,
    ATTENTION,
    AT_RISK,
    SICK,
}

data class CareReminderState(
    val lastType: CareReminderType? = null,
    val lastSentAt: Long = 0L,
    val sentDay: String = "",
    val sentCount: Int = 0,
    val snoozedUntil: Long = 0L,
)

data class CareReminderDecision(
    val type: CareReminderType,
    val action: CareAction,
    val isCritical: Boolean,
)

data class CareReminderContext(
    val snapshot: PetStatusSnapshot,
    val state: CareReminderState,
    val now: Long,
    val todayKey: String,
    val localHour: Int,
    val quietStartHour: Int = 22,
    val quietEndHour: Int = 8,
    val disabledTypes: Set<CareReminderType> = emptySet(),
)

/**
 * Política pura de recordatorios de cuidado (L8).
 *
 * Reglas de envío:
 * - Un snooze pendiente (snoozedUntil > now) bloquea cualquier envío.
 * - Un snooze vencido (snoozedUntil > 0 y now >= snoozedUntil) es una ventana
 *   diferida: permite enviar el aviso que el usuario pidió para más tarde aunque
 *   ya se haya consumido el tope diario, el cooldown de 6 h, el cooldown de tipo
 *   de 12 h o haya una interacción reciente. Horas silenciosas y tipos
 *   deshabilitados se siguen respetando.
 * - Sin snooze: tope de 1 aviso/día, horas silenciosas, cooldown de 6 h desde el
 *   último envío, 30 min desde la última interacción y 12 h para repetir el mismo
 *   tipo.
 *
 * El planificador ([getNextEvaluationDelayMillis]) devuelve el retardo hasta la
 * próxima evaluación útil: ventana de snooze, fin de horas silenciosas, día
 * siguiente a la hora permitida si ya se envió hoy, fin de cooldown/tipo y
 * momento en que una necesidad o la atención cruzarán su umbral. Nunca devuelve
 * 30 min en bucle cuando el tope diario ya está consumido.
 *
 * Suposición horaria: `localHour` es la hora local de `now`. El cálculo de
 * fronteras asume husos con desfase en horas completas; en husos de media hora
 * el retardo puede desviarse hasta 30 min, pero el worker siempre reevalúa
 * [decide] con la hora local real, así que nunca notifica fuera de la franja
 * silenciosa ni salta el tope diario.
 */
class CareReminderPolicy {
    fun decide(context: CareReminderContext): CareReminderDecision? {
        val snoozeWindowOpen: Boolean = context.state.snoozedUntil > 0L
        if (snoozeWindowOpen && context.now < context.state.snoozedUntil) return null
        if (isQuietHour(context)) return null
        val decision: CareReminderDecision = getDominantDecision(
            context.snapshot,
            context.now,
            context.disabledTypes,
        ) ?: return null
        if (snoozeWindowOpen) return decision
        val sentCountToday: Int =
            if (context.state.sentDay == context.todayKey) context.state.sentCount else 0
        if (sentCountToday >= MAX_NOTIFICATIONS_PER_DAY) return null
        if (context.now - context.state.lastSentAt < NOTIFICATION_COOLDOWN_MILLIS) return null
        if (context.now - context.snapshot.lastInteractionAt < RECENT_INTERACTION_MILLIS) return null
        if (
            context.state.lastType == decision.type &&
            context.now - context.state.lastSentAt < SAME_TYPE_COOLDOWN_MILLIS
        ) return null
        return decision
    }

    /** true si `localHour` cae dentro de la franja silenciosa configurada. */
    fun isQuietHour(context: CareReminderContext): Boolean =
        isQuietHour(context.localHour, context.quietStartHour, context.quietEndHour)

    /**
     * Retardo hasta la próxima evaluación que puede producir un envío.
     *
     * Orden de prioridades:
     * 1. Snooze futuro: exactamente hasta `snoozedUntil`.
     * 2. Snooze vencido: si ahora es hora silenciosa, hasta el fin de la ventana;
     *    si no, hasta que vuelva a hacer falta un aviso (o 30 min de reintento).
     * 3. Restricciones normales: máximo entre el momento en que una necesidad o
     *    la atención cruzan su umbral, el fin de la franja silenciosa actual, el
     *    cooldown de 6 h, el cooldown de 12 h del mismo tipo (si el candidato
     *    actual coincide con `lastType`) y el fin de la interacción reciente.
     * 4. Si el tope diario ya está consumido: como mínimo el inicio del día
     *    siguiente a la hora permitida (fin de horas silenciosas o medianoche si
     *    no hay horas silenciosas).
     *
     * No se recorta a 6 h: un tope diario puede dejar el siguiente aviso a ~18 h
     * o más, y despertar antes solo gastaría batería. El mínimo de 30 min solo se
     * aplica cuando no hay ninguna ventana concreta que esperar.
     */
    fun getNextEvaluationDelayMillis(context: CareReminderContext): Long {
        val now: Long = context.now
        val state: CareReminderState = context.state
        if (state.snoozedUntil > 0L) {
            if (now < state.snoozedUntil) {
                return (state.snoozedUntil - now).coerceAtLeast(1L)
            }
            if (isQuietHour(context)) return getQuietEndDelayMillis(context)
            // Snooze vencido y listo para dispararse: no lo frenan tope ni cooldown.
            val readyNeedDelay: Long = getNextNeedDelayMillis(context)
            return if (readyNeedDelay <= 0L) MINIMUM_EVALUATION_DELAY_MILLIS else readyNeedDelay
        }
        val sentCountToday: Int = if (state.sentDay == context.todayKey) state.sentCount else 0
        val dailyCapReached: Boolean = sentCountToday >= MAX_NOTIFICATIONS_PER_DAY
        val quietNow: Boolean = isQuietHour(context)
        val candidate: CareReminderDecision? = getDominantDecision(
            context.snapshot,
            now,
            context.disabledTypes,
        )
        val quietEndDelay: Long = if (quietNow) getQuietEndDelayMillis(context) else 0L
        val cooldownRemaining: Long = if (state.lastSentAt > 0L) {
            (state.lastSentAt + NOTIFICATION_COOLDOWN_MILLIS - now).coerceAtLeast(0L)
        } else {
            0L
        }
        val sameTypeRemaining: Long = if (
            candidate != null &&
            state.lastSentAt > 0L &&
            state.lastType == candidate.type
        ) {
            (state.lastSentAt + SAME_TYPE_COOLDOWN_MILLIS - now).coerceAtLeast(0L)
        } else {
            0L
        }
        val recentInteractionRemaining: Long =
            (context.snapshot.lastInteractionAt + RECENT_INTERACTION_MILLIS - now).coerceAtLeast(0L)
        var delay: Long = maxOf(
            maxOf(getNextNeedDelayMillis(context), quietEndDelay, cooldownRemaining),
            maxOf(sameTypeRemaining, recentInteractionRemaining),
        )
        if (dailyCapReached) {
            delay = maxOf(delay, getNextDayAllowedDelayMillis(context))
        }
        return if (delay <= 0L) MINIMUM_EVALUATION_DELAY_MILLIS else delay
    }

    /**
     * Sobrecarga antigua, sin estado ni franja silenciosa. Se conserva por
     * compatibilidad con llamadores previos; el worker usa la versión con
     * [CareReminderContext], que sí respeta tope diario, cooldown, snooze y horas
     * silenciosas. Equivale a un estado vacío y a la hora local del sistema.
     */
    @Deprecated(
        message = "Usa getNextEvaluationDelayMillis(CareReminderContext): respeta tope diario, cooldown, snooze y horas silenciosas.",
    )
    fun getNextEvaluationDelayMillis(snapshot: PetStatusSnapshot, now: Long): Long {
        val zonedNow = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault())
        return getNextEvaluationDelayMillis(
            CareReminderContext(
                snapshot = snapshot,
                state = CareReminderState(),
                now = now,
                todayKey = zonedNow.toLocalDate().toString(),
                localHour = zonedNow.hour,
            ),
        )
    }

    private fun getNextNeedDelayMillis(context: CareReminderContext): Long {
        val snapshot: PetStatusSnapshot = context.snapshot
        val now: Long = context.now
        val disabled: Set<CareReminderType> = context.disabledTypes
        val delays: MutableList<Long> = mutableListOf()
        if (snapshot.condition == PetCondition.SICK && CareReminderType.SICK !in disabled) {
            delays.add(0L)
        }
        if (snapshot.condition == PetCondition.AT_RISK && CareReminderType.AT_RISK !in disabled) {
            delays.add(0L)
        }
        if (CareReminderType.SATIETY !in disabled) {
            delays.add(getNeedDelay(snapshot.hunger, SATIETY_DECAY_PER_HOUR))
        }
        if (CareReminderType.HYGIENE !in disabled) {
            delays.add(getNeedDelay(snapshot.hygiene, HYGIENE_DECAY_PER_HOUR))
        }
        if (CareReminderType.ENERGY !in disabled) {
            delays.add(getNeedDelay(snapshot.energy, ENERGY_DECAY_PER_HOUR))
        }
        if (CareReminderType.ATTENTION !in disabled) {
            delays.add((ATTENTION_DELAY_MILLIS - (now - snapshot.lastInteractionAt)).coerceAtLeast(0L))
        }
        return delays.minOrNull() ?: MAXIMUM_EVALUATION_DELAY_MILLIS
    }

    /** Retardo hasta el fin de la franja silenciosa actual (siempre >= 1 ms). */
    private fun getQuietEndDelayMillis(context: CareReminderContext): Long {
        val hoursUntilEnd: Long = ((context.quietEndHour - context.localHour + 24) % 24)
            .let { hours -> if (hours == 0) 24L else hours.toLong() }
        val msIntoHour: Long = Math.floorMod(context.now, HOUR_MILLIS)
        return (hoursUntilEnd * HOUR_MILLIS - msIntoHour).coerceAtLeast(1L)
    }

    /**
     * Retardo hasta el inicio del día siguiente a la hora permitida: medianoche,
     * o fin de la franja silenciosa si la medianoche cae dentro de ella.
     */
    private fun getNextDayAllowedDelayMillis(context: CareReminderContext): Long {
        val msIntoHour: Long = Math.floorMod(context.now, HOUR_MILLIS)
        val msUntilNextMidnight: Long = (24L - context.localHour.toLong()) * HOUR_MILLIS - msIntoHour
        val nextMidnightIsQuiet: Boolean = isQuietHour(0, context.quietStartHour, context.quietEndHour)
        val quietAfterMidnight: Long =
            if (nextMidnightIsQuiet) context.quietEndHour.toLong() * HOUR_MILLIS else 0L
        return (msUntilNextMidnight + quietAfterMidnight).coerceAtLeast(1L)
    }

    private fun getDominantDecision(
        snapshot: PetStatusSnapshot,
        now: Long,
        disabledTypes: Set<CareReminderType>,
    ): CareReminderDecision? {
        val candidates: List<CareReminderDecision?> = listOf(
            if (snapshot.condition == PetCondition.SICK) CareReminderDecision(
                type = CareReminderType.SICK,
                action = if (snapshot.medicineAvailableAt == 0L || now >= snapshot.medicineAvailableAt) {
                    CareAction.MEDICINE
                } else {
                    CareAction.REST
                },
                isCritical = true,
            ) else null,
            if (snapshot.condition == PetCondition.AT_RISK) CareReminderDecision(
                CareReminderType.AT_RISK,
                snapshot.dominantSuggestion,
                true,
            ) else null,
            if (snapshot.hunger <= NEED_NOTIFICATION_THRESHOLD) CareReminderDecision(
                CareReminderType.SATIETY,
                CareAction.FEED,
                snapshot.hunger <= CRITICAL_NOTIFICATION_THRESHOLD,
            ) else null,
            if (snapshot.hygiene <= NEED_NOTIFICATION_THRESHOLD) CareReminderDecision(
                CareReminderType.HYGIENE,
                CareAction.CLEAN,
                snapshot.hygiene <= CRITICAL_NOTIFICATION_THRESHOLD,
            ) else null,
            if (snapshot.energy <= NEED_NOTIFICATION_THRESHOLD) CareReminderDecision(
                CareReminderType.ENERGY,
                CareAction.REST,
                snapshot.energy <= CRITICAL_NOTIFICATION_THRESHOLD,
            ) else null,
            if (now - snapshot.lastInteractionAt >= ATTENTION_DELAY_MILLIS) CareReminderDecision(
                CareReminderType.ATTENTION,
                CareAction.PLAY,
                false,
            ) else null,
        )
        return candidates.filterNotNull().firstOrNull { it.type !in disabledTypes }
    }

    private fun getNeedDelay(value: Int, decayPerHour: Int): Long {
        if (value <= NEED_NOTIFICATION_THRESHOLD) return 0L
        val hours: Long = ceil(
            (value - NEED_NOTIFICATION_THRESHOLD).toDouble() / decayPerHour.toDouble(),
        ).toLong()
        return hours * HOUR_MILLIS
    }

    private fun isQuietHour(hour: Int, startHour: Int, endHour: Int): Boolean {
        if (startHour == endHour) return false
        return if (startHour < endHour) hour in startHour until endHour else hour >= startHour || hour < endHour
    }

    companion object {
        const val MAX_NOTIFICATIONS_PER_DAY: Int = 1
        const val SNOOZE_MILLIS: Long = 2L * 60L * 60L * 1_000L
        private const val NEED_NOTIFICATION_THRESHOLD: Int = 30
        private const val CRITICAL_NOTIFICATION_THRESHOLD: Int = 15
        private const val SATIETY_DECAY_PER_HOUR: Int = 6
        private const val ENERGY_DECAY_PER_HOUR: Int = 4
        private const val HYGIENE_DECAY_PER_HOUR: Int = 2
        private const val HOUR_MILLIS: Long = 60L * 60L * 1_000L
        private const val ATTENTION_DELAY_MILLIS: Long = 6L * HOUR_MILLIS
        private const val RECENT_INTERACTION_MILLIS: Long = 30L * 60L * 1_000L
        private const val NOTIFICATION_COOLDOWN_MILLIS: Long = 6L * HOUR_MILLIS
        private const val SAME_TYPE_COOLDOWN_MILLIS: Long = 12L * HOUR_MILLIS
        private const val MINIMUM_EVALUATION_DELAY_MILLIS: Long = 30L * 60L * 1_000L
        private const val MAXIMUM_EVALUATION_DELAY_MILLIS: Long = 6L * HOUR_MILLIS
    }
}
