package com.pixelpals.app.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.pixelpals.app.core.care.CareReminderPolicy
import com.pixelpals.app.core.services.AppServices
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Acción «Más tarde» de la notificación: guarda `snoozedUntil = now + 2 h` y
 * recoloca la cadena exactamente a los 2 h con [PetCareNotificationScheduler.schedule]
 * (que respeta opt-in y permiso). Al vencer, [CareReminderPolicy.decide] trata el
 * snooze como ventana diferida y permite enviar aunque el tope diario y los
 * cooldowns ya estén consumidos, respetando horas silenciosas y tipos
 * deshabilitados.
 */
class PetCareNotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != PetCareNotificationManager.ACTION_SNOOZE) return
        val petId: String = intent.getStringExtra(PetCareNotificationManager.EXTRA_PET_ID) ?: return
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val preferences = PetCareReminderPreferences(context)
                if (!preferences.isOptedIn() || !PetCareNotificationManager.canSendCareReminder(context)) {
                    // El usuario desactivó los recordatorios o retiró el permiso:
                    // no se arma un snooze huérfano.
                    PetCareNotificationManager.cancel(context)
                    return@launch
                }
                val now: Long = System.currentTimeMillis()
                val until: Long = now + CareReminderPolicy.SNOOZE_MILLIS
                PetCareNotificationStore(context).snooze(petId, until)
                PetCareNotificationManager.cancel(context)
                PetCareNotificationScheduler.schedule(context, CareReminderPolicy.SNOOZE_MILLIS)
                AppServices.analytics(context).track("care_notification_snoozed", mapOf("pet_id" to petId))
            } finally {
                pendingResult.finish()
            }
        }
    }
}
