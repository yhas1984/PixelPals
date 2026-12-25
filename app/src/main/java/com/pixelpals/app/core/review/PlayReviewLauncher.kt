package com.pixelpals.app.core.review

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.core.net.toUri
import com.google.android.gms.tasks.Task
import com.google.android.play.core.review.ReviewInfo
import com.google.android.play.core.review.ReviewManager
import com.google.android.play.core.review.ReviewManagerFactory
import com.pixelpals.app.BuildConfig
import java.time.Instant
import java.time.ZoneId

interface ReviewPromptStateStore {
    fun read(): ReviewPromptState
    fun recordRequest(at: Long, versionCode: Long)
    fun reserve(at: Long, versionCode: Long) = recordRequest(at, versionCode)
    fun confirmLaunch() {}

    /**
     * Devuelve el store al estado [state] anterior a una reserva que no llegó
     * a lanzar el flujo de review: así un fallo de Play no consume el momento
     * ni el cooldown. Las implementaciones persistentes deben sobrescribirlo;
     * el valor por defecto mantiene compatibles a los stores de solo lectura.
     */
    fun restore(state: ReviewPromptState) {}
}

class SharedPreferencesReviewPromptStateStore(context: Context, simulated: Boolean = false) : ReviewPromptStateStore {
    private val preferences = context.applicationContext.getSharedPreferences(
        if (simulated) "pixelpals_review_simulated" else PREFERENCES, Context.MODE_PRIVATE,
    )

    // Do not spend a month of cooldown if Android kills us while Play prepares ReviewInfo.
    // The launcher serializes reservations across activities and store instances.
    override fun reserve(at: Long, versionCode: Long) {
        reservations[preferences] = ReviewPromptState(at, versionCode, read().requestCount + 1)
    }

    override fun confirmLaunch() {
        reservations.remove(preferences)?.let { recordRequest(it.lastRequestedAt, it.lastVersionCode) }
    }

    override fun read(): ReviewPromptState = reservations[preferences] ?: ReviewPromptState(
        lastRequestedAt = preferences.getLong(KEY_LAST_REQUESTED_AT, 0L),
        lastVersionCode = preferences.getLong(KEY_LAST_VERSION_CODE, 0L),
        requestCount = preferences.getInt(KEY_REQUEST_COUNT, 0),
    )

    @Synchronized
    override fun recordRequest(at: Long, versionCode: Long) {
        val count: Int = preferences.getInt(KEY_REQUEST_COUNT, 0)
        preferences.edit {
            putLong(KEY_LAST_REQUESTED_AT, at)
            putLong(KEY_LAST_VERSION_CODE, versionCode)
            putInt(KEY_REQUEST_COUNT, count + 1)
        }
    }

    @Synchronized
    override fun restore(state: ReviewPromptState) {
        if (reservations.remove(preferences) != null) return
        preferences.edit {
            putLong(KEY_LAST_REQUESTED_AT, state.lastRequestedAt)
            putLong(KEY_LAST_VERSION_CODE, state.lastVersionCode)
            putInt(KEY_REQUEST_COUNT, state.requestCount)
        }
    }

    private companion object {
        val reservations = java.util.concurrent.ConcurrentHashMap<SharedPreferences, ReviewPromptState>()
        const val PREFERENCES: String = "pixelpals_review_prompt"
        const val KEY_LAST_REQUESTED_AT: String = "last_requested_at"
        const val KEY_LAST_VERSION_CODE: String = "last_version_code"
        const val KEY_REQUEST_COUNT: String = "request_count"
    }
}

class PendingReviewMomentStore(context: Context) {
    data class PendingMoment(val moment: ReviewMoment, val petId: String, val eventAt: Long)

    private val preferences = context.applicationContext.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    fun record(moment: ReviewMoment, petId: String, eventAt: Long = System.currentTimeMillis()) = synchronized(lock) {
        if (petId.isBlank() || eventAt <= 0L) return@synchronized
        // A delayed expedition callback must not displace a more recent desktop event.
        val current = preferences.getLong(KEY_EVENT_AT, 0L)
        if (current > eventAt && current <= System.currentTimeMillis()) return@synchronized
        preferences.edit {
            putString(KEY_MOMENT, moment.name)
            putString(KEY_PET_ID, petId)
            putLong(KEY_EVENT_AT, eventAt)
        }
    }

    fun peek(): PendingMoment? = synchronized(lock) {
        val name = preferences.getString(KEY_MOMENT, null)
        val moment = ReviewMoment.entries.firstOrNull { it.name == name } ?: return null
        val petId = preferences.getString(KEY_PET_ID, null) ?: return null
        PendingMoment(moment, petId, preferences.getLong(KEY_EVENT_AT, 0L))
    }

    fun clear() = synchronized(lock) { preferences.edit { clear() } }

    fun clearIfSame(expected: PendingMoment) = synchronized(lock) {
        if (peek() == expected) clear()
    }

    fun consume(): PendingMoment? = synchronized(lock) { peek()?.also { clear() } }

    internal fun observe(onRecorded: () -> Unit): () -> Unit {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == KEY_EVENT_AT && peek() != null) onRecorded()
        }
        preferences.registerOnSharedPreferenceChangeListener(listener)
        return { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    private companion object {
        val lock = Any()
        const val PREFERENCES: String = "pixelpals_pending_review_moment"
        const val KEY_MOMENT: String = "moment"
        const val KEY_PET_ID: String = "pet_id"
        const val KEY_EVENT_AT: String = "event_at"
    }
}

/**
 * Persists the local usage counters (first session, session count, distinct
 * days) that [ReviewPromptPolicy] needs. Nothing leaves the device.
 */
/** Read-only view of the local review-usage counters; fakeable in tests. */
interface ReviewUsageSource {
    fun current(): ReviewUsageState
}

class ReviewUsageStore(context: Context) : ReviewUsageSource {
    private val preferences =
        context.applicationContext.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    override fun current(): ReviewUsageState = ReviewUsageState(
        firstSessionAt = preferences.getLong(KEY_FIRST_SESSION_AT, 0L),
        lastSessionAt = preferences.getLong(KEY_LAST_SESSION_AT, 0L),
        sessionCount = preferences.getInt(KEY_SESSION_COUNT, 0),
        distinctDays = preferences.getInt(KEY_DISTINCT_DAYS, 0),
        lastDayKey = preferences.getLong(KEY_LAST_DAY_KEY, Long.MIN_VALUE),
    )

    /** Call when the app comes to the foreground; gaps decide new sessions. */
    fun recordSession(now: Long = System.currentTimeMillis()): ReviewUsageState {
        val day = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
        val next = ReviewUsageTracker.recordSession(current(), now, day)
        preferences.edit {
            putLong(KEY_FIRST_SESSION_AT, next.firstSessionAt)
            putLong(KEY_LAST_SESSION_AT, next.lastSessionAt)
            putInt(KEY_SESSION_COUNT, next.sessionCount)
            putInt(KEY_DISTINCT_DAYS, next.distinctDays)
            putLong(KEY_LAST_DAY_KEY, next.lastDayKey)
        }
        return next
    }

    private companion object {
        const val PREFERENCES: String = "pixelpals_review_usage"
        const val KEY_FIRST_SESSION_AT: String = "first_session_at"
        const val KEY_LAST_SESSION_AT: String = "last_session_at"
        const val KEY_SESSION_COUNT: String = "session_count"
        const val KEY_DISTINCT_DAYS: String = "distinct_days"
        const val KEY_LAST_DAY_KEY: String = "last_day_key"
    }
}

/** Resultado síncrono de [PlayReviewLauncher.maybeLaunch]. */
enum class ReviewLaunchResult {
    /**
     * El intento quedó reservado y el flujo se pidió a Play; el desenlace
     * final (lanzado o fallido) llega por el callback de [PlayReviewLauncher.maybeLaunch].
     */
    STARTED,

    /** El momento no era elegible o ya había una petición en curso; no se reservó nada. */
    SKIPPED,

    /** La petición falló de forma síncrona; la reserva ya se revirtió. */
    FAILED,
}

/** Desenlace asíncrono del flujo de review solicitado a Play. */
enum class ReviewLaunchOutcome {
    DEFERRED,

    /** La tarea terminó. Google no comunica si mostró la tarjeta o si hubo reseña. */
    SUCCEEDED,

    /** Play no pudo lanzar el flujo; la reserva se revirtió y el momento sigue pendiente. */
    FAILED,
}

/**
 * Política de limpieza del momento de review persistido en
 * [PendingReviewMomentStore]. El momento no se borra al pedir el flujo: solo
 * cuando Play confirma el lanzamiento ([shouldClearOnOutcome]) o cuando caduca
 * ([isExpired]). Si Play no está disponible se conserva hasta [LIFETIME_MS]
 * para reintentarlo en un próximo primer plano.
 */
object PendingReviewMomentPolicy {
    const val LIFETIME_MS: Long = ReviewPromptPolicy.MOMENT_LIFETIME_MS

    fun isExpired(pending: PendingReviewMomentStore.PendingMoment, now: Long): Boolean =
        pending.eventAt <= 0L || pending.eventAt > now || now - pending.eventAt > LIFETIME_MS

    /**
     * Un callback de éxito solo limpia el momento si sigue siendo el mismo que
     * se lanzó: si Play falla no se borra, y si entretanto se grabó un momento
     * más nuevo tampoco se pisa.
     */
    fun shouldClearOnOutcome(
        outcome: ReviewLaunchOutcome,
        launched: PendingReviewMomentStore.PendingMoment,
        current: PendingReviewMomentStore.PendingMoment?,
    ): Boolean = outcome == ReviewLaunchOutcome.SUCCEEDED && current == launched
}

class PlayReviewLauncher(
    context: Context,
    private val policy: ReviewPromptPolicy = ReviewPromptPolicy(),
    private val stateStore: ReviewPromptStateStore = SharedPreferencesReviewPromptStateStore(context),
    private val usageStore: ReviewUsageSource = ReviewUsageStore(context),
    private val manager: ReviewManager = ReviewManagerFactory.create(context.applicationContext),
    private val versionCode: Long = BuildConfig.VERSION_CODE.toLong(),
    private val clock: () -> Long = System::currentTimeMillis,
    private val canPresent: () -> Boolean = { true },
    private val onDecision: (ReviewDecision) -> Unit = {},
) {
    /**
     * Intenta lanzar el flujo oficial de review para [input].
     *
     * La elegibilidad se comprueba y el intento se reserva de forma síncrona
     * bajo [launchLock] antes de pedir el flujo a Play. Como todas las
     * pantallas comparten el estado persistido, dos llamadas simultáneas
     * (incluso desde instancias distintas del launcher) no pueden reservar ni
     * lanzar dos veces: la segunda ve el cooldown ya escrito. Si
     * `requestReviewFlow` o `launchReviewFlow` fallan, la reserva se revierte
     * con [ReviewPromptStateStore.restore] y se notifica
     * [ReviewLaunchOutcome.FAILED] por [onResult] para que el momento no se
     * pierda ni se dé por intentado.
     *
     * @return [ReviewLaunchResult.STARTED] si la reserva quedó hecha y el
     * flujo se pidió (el desenlace llega por [onResult]);
     * [ReviewLaunchResult.SKIPPED] si no era elegible o ya había una petición
     * en curso; [ReviewLaunchResult.FAILED] si falló antes de pedir el flujo.
     */
    fun maybeLaunch(
        activity: Activity,
        input: ReviewPromptInput,
        onResult: ((ReviewLaunchOutcome) -> Unit)? = null,
    ): ReviewLaunchResult {
        if (!canPresent()) {
            onDecision(ReviewDecision.BLOCKED)
            return ReviewLaunchResult.SKIPPED
        }
        val now: Long = clock()
        val usage: ReviewUsageState = usageStore.current()
        // Callers pass what they know (adoption date, bond); usage counters
        // and the earliest known date are filled in here, in one place.
        val enriched: ReviewPromptInput = input.copy(
            firstSeenAt = listOf(input.firstSeenAt, usage.firstSessionAt)
                .filter { it > 0L }
                .minOrNull() ?: 0L,
            sessionCount = maxOf(input.sessionCount, usage.sessionCount),
            distinctDays = maxOf(input.distinctDays, usage.distinctDays),
        )
        // Reserva atómica: la comprobación de elegibilidad y la escritura del
        // intento/cooldown son una sola sección crítica compartida por todas
        // las instancias del launcher en el proceso.
        val previous: ReviewPromptState? = synchronized(launchLock) {
            val current: ReviewPromptState = stateStore.read()
            val decision = policy.evaluate(enriched, current, now)
            onDecision(decision)
            if (decision != ReviewDecision.READY) {
                null
            } else {
                stateStore.reserve(now, versionCode)
                current
            }
        }
        if (previous == null) return ReviewLaunchResult.SKIPPED

        val request: Task<ReviewInfo> = try {
            manager.requestReviewFlow()
        } catch (_: Exception) {
            rollback(previous)
            onResult?.invoke(ReviewLaunchOutcome.FAILED)
            return ReviewLaunchResult.FAILED
        }
        request.addOnCompleteListener { completed ->
            if (!completed.isSuccessful) {
                rollback(previous)
                onResult?.invoke(ReviewLaunchOutcome.FAILED)
                return@addOnCompleteListener
            }
            // ReviewInfo can arrive after a pause, a dialog or a change of destination.
            if (!canPresent()) {
                rollback(previous)
                onDecision(ReviewDecision.BLOCKED)
                onResult?.invoke(ReviewLaunchOutcome.DEFERRED)
                return@addOnCompleteListener
            }
            val launch: Task<Void> = try {
                manager.launchReviewFlow(activity, completed.result)
            } catch (_: Exception) {
                rollback(previous)
                onResult?.invoke(ReviewLaunchOutcome.FAILED)
                return@addOnCompleteListener
            }
            synchronized(launchLock) { stateStore.confirmLaunch() }
            // El flujo solo se da por lanzado cuando Play completa la tarea.
            // No se ramifica por si el usuario valora o no: eso no lo reporta Play.
            launch.addOnCompleteListener { finished ->
                if (finished.isSuccessful) {
                    onResult?.invoke(ReviewLaunchOutcome.SUCCEEDED)
                } else {
                    rollback(previous)
                    onResult?.invoke(ReviewLaunchOutcome.FAILED)
                }
            }
        }
        return ReviewLaunchResult.STARTED
    }

    /**
     * Registra el momento como pendiente antes de pedir el flujo. Si el usuario
     * aún no es elegible (o Play falla), el momento sobrevive para reintentarse
     * en el próximo primer plano; solo se limpia cuando Play confirma el lanzamiento.
     */
    fun requestMoment(activity: Activity, input: ReviewPromptInput, petId: String): ReviewLaunchResult {
        if (petId.isBlank()) return maybeLaunch(activity, input)
        val store = PendingReviewMomentStore(activity)
        store.record(input.moment, petId, input.eventAt)
        val recorded = PendingReviewMomentStore.PendingMoment(input.moment, petId, input.eventAt)
        return maybeLaunch(activity, input) { outcome ->
            if (outcome == ReviewLaunchOutcome.SUCCEEDED) store.clearIfSame(recorded)
        }
    }

    private fun rollback(previous: ReviewPromptState): Unit {
        synchronized(launchLock) { stateStore.restore(previous) }
    }

    companion object {
        /**
         * Mutex de proceso: cada pantalla crea su propio [PlayReviewLauncher],
         * pero todas comparten el estado persistido; la comprobación y la
         * reserva deben ser atómicas entre instancias.
         */
        private val launchLock: Any = Any()

        fun openStoreListing(context: Context): Boolean {
            val packageName = if (BuildConfig.DEBUG) "com.pixelpals.app" else context.packageName
            fun open(uri: String): Boolean = runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, uri.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }.isSuccess
            return open("market://details?id=$packageName") ||
                open("https://play.google.com/store/apps/details?id=$packageName")
        }
    }
}
