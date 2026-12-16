package com.pixelpals.app.notifications

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

/**
 * Planificador de la cadena única de evaluación de recordatorios.
 *
 * Solo se encola trabajo si hay opt-in explícito, permiso de notificaciones y
 * canal de cuidados activo: el permiso por sí solo nunca arranca la cadena. Si
 * no se cumple, [schedule] y [scheduleAfterCurrent] no encolan nada; la cadena
 * se reanuda desde Ajustes/onResume, PetService o al completar un cuidado.
 * Desactivar el opt-in debe llamar a [cancel] para retirar trabajo pendiente.
 */
object PetCareNotificationScheduler {
    private const val UNIQUE_WORK_NAME: String = "pixelpals_pet_care_reminder"
    private const val DEFAULT_DELAY_MILLIS: Long = 30L * 60L * 1_000L

    /** true si procede encolar recordatorios (opt-in + permiso + canal activos). */
    fun canSchedule(context: Context): Boolean =
        PetCareNotificationManager.canSendCareReminder(context) &&
            PetCareReminderPreferences(context).isEnabled(PetCareNotificationManager.canNotify(context))

    fun schedule(context: Context, delayMillis: Long = DEFAULT_DELAY_MILLIS) {
        if (!canSchedule(context)) return
        enqueue(context, delayMillis, ExistingWorkPolicy.REPLACE)
    }

    /**
     * Encadena la siguiente evaluación tras la actual. También respeta
     * opt-in/permiso/canal: si no se puede notificar, no encola nada.
     */
    fun scheduleAfterCurrent(context: Context, delayMillis: Long) {
        if (!canSchedule(context)) return
        enqueue(context, delayMillis, ExistingWorkPolicy.APPEND_OR_REPLACE)
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork(UNIQUE_WORK_NAME)
        PetCareNotificationManager.cancel(context)
    }

    private fun enqueue(context: Context, delayMillis: Long, policy: ExistingWorkPolicy) {
        val request: OneTimeWorkRequest = OneTimeWorkRequestBuilder<PetCareWorker>()
            .setInitialDelay(delayMillis.coerceAtLeast(0L), TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniqueWork(UNIQUE_WORK_NAME, policy, request)
    }
}
