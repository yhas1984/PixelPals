package com.pixelpals.app.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.pixelpals.app.core.care.CareReminderContext
import com.pixelpals.app.core.care.CareReminderDecision
import com.pixelpals.app.core.care.CareReminderPolicy
import com.pixelpals.app.core.care.CareReminderState
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.services.AppServices
import com.pixelpals.app.data.prefs.SelectedPetStore
import com.pixelpals.app.status.PetStatusSnapshot
import java.time.ZonedDateTime

/**
 * Evalúa si toca enviar un recordatorio de cuidado y encadena la siguiente
 * evaluación con el retardo que calcule [CareReminderPolicy].
 *
 * - Sin opt-in explícito, sin permiso de notificaciones, sin canal activo o sin
 *   mascota seleccionada devuelve success SIN reprogramar: la cadena se reanuda
 *   desde Ajustes/onResume, PetService o al completar un cuidado.
 * - Si la mascota seleccionada está de expedición no se notifica y se reintenta
 *   en ~15 min (la expedición dura como máximo ~30 min).
 * - Tras mostrar/registrar se relee el estado actualizado (tope diario, último
 *   envío, snooze consumido) y se programa la próxima evaluación.
 */
class PetCareWorker(
    appContext: Context,
    workerParameters: WorkerParameters,
) : CoroutineWorker(appContext, workerParameters) {
    override suspend fun doWork(): Result {
        val appContext: Context = applicationContext
        val preferences = PetCareReminderPreferences(appContext)
        val selectedPetStore = SelectedPetStore(appContext)
        val permissionGranted: Boolean = PetCareNotificationManager.canNotify(appContext)
        if (!preferences.isOptedIn() || !permissionGranted || !selectedPetStore.hasSavedSelection()) {
            return Result.success()
        }
        if (!PetCareNotificationManager.canSendCareReminder(appContext)) {
            // Permiso global concedido pero canal de cuidados desactivado: no hay
            // nada que mostrar; se evita reprogramar cada 30 min en bucle.
            return Result.success()
        }
        val petType: PetType = selectedPetStore.load()
        val repository = AppServices.repository(appContext)
        val snapshot: PetStatusSnapshot = repository.getStatusSnapshot(petType)
        val expeditionPetId: String? = AppServices.companions(appContext).dao.getExpedition()?.petId
        if (expeditionPetId == snapshot.petId) {
            PetCareNotificationScheduler.scheduleAfterCurrent(appContext, EXPEDITION_RETRY_DELAY_MILLIS)
            return Result.success()
        }
        val notificationStore = PetCareNotificationStore(appContext)
        val reminderState: CareReminderState = notificationStore.getState(snapshot.petId)
        val nowDateTime: ZonedDateTime = ZonedDateTime.now()
        val now: Long = nowDateTime.toInstant().toEpochMilli()
        val todayKey: String = nowDateTime.toLocalDate().toString()
        val localHour: Int = nowDateTime.hour
        val policy = CareReminderPolicy()
        val reminderContext: CareReminderContext = CareReminderContext(
            snapshot = snapshot,
            state = reminderState,
            now = now,
            todayKey = todayKey,
            localHour = localHour,
        )
        val decision: CareReminderDecision? = policy.decide(reminderContext)
        val wasShown: Boolean = if (decision != null) {
            PetCareNotificationManager.show(appContext, petType, decision)
        } else {
            false
        }
        if (decision != null && wasShown) {
            notificationStore.recordSent(snapshot.petId, decision.type, now, todayKey)
            AppServices.analytics(appContext).track(
                "care_notification_shown",
                mapOf("pet_id" to snapshot.petId, "type" to decision.type.name.lowercase()),
            )
        } else if (decision == null) {
            // Solo se consume el snooze cuando no hay nada que notificar y no es
            // hora silenciosa. Si había decisión pero show() falló, se conserva la
            // ventana para reintentar en 30 min en lugar de perder el aviso diferido.
            val snoozeExpired: Boolean = reminderState.snoozedUntil > 0L && now >= reminderState.snoozedUntil
            if (snoozeExpired && !policy.isQuietHour(reminderContext)) {
                // El snooze venció pero no había aviso que dar (la mascota ya fue
                // cuidada o el tipo está deshabilitado): se consume para que no
                // siga saltándose el tope diario y los cooldowns más adelante.
                notificationStore.clearSnooze(snapshot.petId)
            }
        }
        val updatedState: CareReminderState = notificationStore.getState(snapshot.petId)
        val nextDelay: Long = policy.getNextEvaluationDelayMillis(
            reminderContext.copy(state = updatedState),
        )
        PetCareNotificationScheduler.scheduleAfterCurrent(appContext, nextDelay)
        return Result.success()
    }

    private companion object {
        const val EXPEDITION_RETRY_DELAY_MILLIS: Long = 15L * 60L * 1_000L
    }
}
