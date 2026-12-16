package com.pixelpals.app.notifications

import android.content.Context
import com.pixelpals.app.core.care.CareReminderState
import com.pixelpals.app.core.care.CareReminderType
import com.pixelpals.app.database.AppDatabase
import com.pixelpals.app.database.PetCareNotificationEntity

/**
 * Persistencia del estado de recordatorios por mascota (Room).
 *
 * `snoozedUntil` modela la ventana diferida de «Más tarde»: el worker la
 * respeta en [com.pixelpals.app.core.care.CareReminderPolicy.decide] y la
 * consume al registrar un envío ([recordSent]) o al caducar sin nada que
 * notificar ([clearSnooze]).
 */
class PetCareNotificationStore(context: Context) {
    private val dao = AppDatabase.getDatabase(context.applicationContext).petCareNotificationDao()

    suspend fun getState(petId: String): CareReminderState {
        val entity: PetCareNotificationEntity = dao.getByPetId(petId)
            ?: PetCareNotificationEntity(petId)
        return CareReminderState(
            lastType = CareReminderType.entries.firstOrNull { it.name == entity.lastNotificationType },
            lastSentAt = entity.lastSentAt,
            sentDay = entity.sentDay,
            sentCount = entity.sentCount,
            snoozedUntil = entity.snoozedUntil,
        )
    }

    /**
     * Registra un aviso mostrado. Limpia siempre `snoozedUntil`: la ventana de
     * snooze queda consumida al entregar el aviso diferido y un envío posterior
     * vuelve a estar sujeto al tope diario y a los cooldowns.
     */
    suspend fun recordSent(petId: String, type: CareReminderType, now: Long, todayKey: String) {
        val current: PetCareNotificationEntity = dao.getByPetId(petId)
            ?: PetCareNotificationEntity(petId)
        val count: Int = if (current.sentDay == todayKey) current.sentCount + 1 else 1
        dao.upsert(
            current.copy(
                lastNotificationType = type.name,
                lastSentAt = now,
                sentDay = todayKey,
                sentCount = count,
                snoozedUntil = 0L,
            )
        )
    }

    /** Guarda la ventana de snooze de «Más tarde» (normalmente now + 2 h). */
    suspend fun snooze(petId: String, until: Long) {
        val current: PetCareNotificationEntity = dao.getByPetId(petId)
            ?: PetCareNotificationEntity(petId)
        dao.upsert(current.copy(snoozedUntil = until))
    }

    /**
     * Consume un snooze vencido que ya no tiene nada que notificar (la mascota
     * fue cuidada o el tipo está deshabilitado). Evita que un snooze caducado
     * siga saltándose el tope diario y los cooldowns en días posteriores.
     */
    suspend fun clearSnooze(petId: String) {
        val current: PetCareNotificationEntity = dao.getByPetId(petId) ?: return
        if (current.snoozedUntil == 0L) return
        dao.upsert(current.copy(snoozedUntil = 0L))
    }

    suspend fun clear(petId: String) {
        dao.deleteByPetId(petId)
    }
}
