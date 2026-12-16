package com.pixelpals.app.data.repository

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Resources
import com.pixelpals.app.R

/**
 * PetProgress — progreso GLOBAL de cuidado: XP, nivel de cuidado y estadísticas
 * (interacciones, minutos activos y eventos raros).
 *
 * El progreso NO es por mascota: hay un único contador compartido por todas las
 * mascotas, persistido en SharedPreferences. El nivel es una etiqueta de cuidado
 * ([levelName]); no cambia el tamaño físico de la mascota ni desbloquea
 * comportamientos. El sistema de tesoros vive en [PixelPalsRepository] + Room
 * (sin doble fuente de verdad): aquí solo se reflejan los eventos raros
 * presenciados (p. ej. al descubrir un tesoro nuevo).
 *
 * Las escrituras se acumulan en memoria y se vuelcan en una sola escritura con
 * [flush] (al completar un cuidado en Inicio/Dashboard, al registrar un minuto
 * activo o al desacoplar el overlay), para no hacer I/O por evento. Los
 * llamadores deben invocar [flush] en la misma instancia después de registrar
 * eventos.
 *
 * Niveles de cuidado (globales, 1..[MAX_LEVEL]):
 *   Nv1 "Bebé"   (0-99 XP)     — primeros cuidados
 *   Nv2 "Niño"   (100-499 XP)  — cuidado constante
 *   Nv3 "Joven"  (500-1999 XP) — cuidado atento
 *   Nv4 "Adulto" (2000+ XP)    — cuidado experto
 *
 * XP se gana con:
 *   - [XP_PER_ACTIVE_MINUTE] XP por minuto activo en pantalla ([trackMinute])
 *   - [XP_PER_INTERACTION] XP por interacción o cuidado completado ([trackInteraction])
 *   - [XP_PER_RARE_EVENT] XP por evento raro presenciado ([trackRareEvent])
 */
class PetProgress(context: Context) {

    private val appContext: Context = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private var pendingHappiness: Int = 0
    private var pendingActiveMinutes: Int = 0
    private var pendingInteractions: Int = 0
    private var pendingRareEvents: Int = 0

    /** XP total acumulada (incluye los pendientes aún no volcados con [flush]). */
    val happinessPoints: Int
        get() = synchronized(LOCK) { prefs.getInt(KEY_HAPPINESS_POINTS, 0) + pendingHappiness }

    /** Alias explícito de [happinessPoints]: la XP es la misma magnitud en toda la app. */
    val totalXp: Int
        get() = happinessPoints

    val totalActiveMinutes: Int
        get() = synchronized(LOCK) { prefs.getInt(KEY_TOTAL_ACTIVE_MINUTES, 0) + pendingActiveMinutes }

    val totalInteractions: Int
        get() = synchronized(LOCK) { prefs.getInt(KEY_TOTAL_INTERACTIONS, 0) + pendingInteractions }

    /** Suma XP sin tocar disco; se persiste con [flush]. Ignora cantidades no positivas. */
    fun addXP(amount: Int) {
        if (amount <= 0) return
        synchronized(LOCK) { pendingHappiness += amount }
    }

    /** Registra un minuto activo en pantalla: +1 minuto y +1 XP (pendiente hasta [flush]). */
    fun trackMinute() {
        synchronized(LOCK) {
            pendingActiveMinutes++
            pendingHappiness += XP_PER_ACTIVE_MINUTE
        }
    }

    /** Registra una interacción o cuidado completado: +1 interacción y +5 XP (pendiente hasta [flush]). */
    fun trackInteraction() {
        synchronized(LOCK) {
            pendingInteractions++
            pendingHappiness += XP_PER_INTERACTION
        }
    }

    /** Nivel de cuidado global (1..[MAX_LEVEL]) con la XP real, incluidos los pendientes. */
    val petLevel: Int
        get() = levelForXp(totalXp)

    /** Nombre localizado de la etapa de cuidado actual. */
    val levelName: String
        get() = levelNameFor(petLevel, appContext)

    val rareEventsWitnessed: Int
        get() = synchronized(LOCK) { prefs.getInt(KEY_RARE_EVENTS, 0) + pendingRareEvents }

    /**
     * Registra un evento raro presenciado (p. ej. un tesoro nuevo descubierto):
     * +1 evento raro y [XP_PER_RARE_EVENT] XP en memoria. No hace I/O; el
     * llamador debe invocar [flush] en esta misma instancia tras registrar el
     * evento para que quede persistido y visible en el Dashboard.
     */
    fun trackRareEvent() {
        synchronized(LOCK) {
            pendingRareEvents++
            pendingHappiness += XP_PER_RARE_EVENT
        }
    }

    /** Replaces persisted totals (used by progress restore). */
    fun restore(
        happinessPoints: Int,
        totalActiveMinutes: Int,
        totalInteractions: Int,
        rareEventsWitnessed: Int,
    ) {
        val safeHappiness: Int = happinessPoints.coerceAtLeast(0)
        val safeActiveMinutes: Int = totalActiveMinutes.coerceAtLeast(0)
        val safeInteractions: Int = totalInteractions.coerceAtLeast(0)
        val safeRareEvents: Int = rareEventsWitnessed.coerceAtLeast(0)
        synchronized(LOCK) {
            prefs.edit()
                .putInt(KEY_HAPPINESS_POINTS, safeHappiness)
                .putInt(KEY_TOTAL_ACTIVE_MINUTES, safeActiveMinutes)
                .putInt(KEY_TOTAL_INTERACTIONS, safeInteractions)
                .putInt(KEY_RARE_EVENTS, safeRareEvents)
                .apply()
            pendingHappiness = 0
            pendingActiveMinutes = 0
            pendingInteractions = 0
            pendingRareEvents = 0
        }
    }

    /** Vuelca los contadores pendientes a disco en una sola escritura. */
    fun flush() {
        synchronized(LOCK) {
            if (pendingHappiness == 0 && pendingActiveMinutes == 0 &&
                pendingInteractions == 0 && pendingRareEvents == 0
            ) {
                return
            }
            val editor: SharedPreferences.Editor = prefs.edit()
            if (pendingHappiness != 0) {
                editor.putInt(KEY_HAPPINESS_POINTS, prefs.getInt(KEY_HAPPINESS_POINTS, 0) + pendingHappiness)
            }
            if (pendingActiveMinutes != 0) {
                editor.putInt(KEY_TOTAL_ACTIVE_MINUTES, prefs.getInt(KEY_TOTAL_ACTIVE_MINUTES, 0) + pendingActiveMinutes)
            }
            if (pendingInteractions != 0) {
                editor.putInt(KEY_TOTAL_INTERACTIONS, prefs.getInt(KEY_TOTAL_INTERACTIONS, 0) + pendingInteractions)
            }
            if (pendingRareEvents != 0) {
                editor.putInt(KEY_RARE_EVENTS, prefs.getInt(KEY_RARE_EVENTS, 0) + pendingRareEvents)
            }
            editor.apply()
            pendingHappiness = 0
            pendingActiveMinutes = 0
            pendingInteractions = 0
            pendingRareEvents = 0
        }
    }

    /**
     * Texto del nivel global para el Dashboard: «Nivel de cuidado 2 · Niño · 120 XP».
     * Usa [context] para resolver los textos (la Activity aporta el idioma
     * seleccionado en la app, también en Android < 13).
     */
    fun careLevelSummary(context: Context): String {
        val xp: Int = totalXp
        val level: Int = levelForXp(xp)
        return context.getString(R.string.progress_care_level_format, level, levelNameFor(level, context), xp)
    }

    /**
     * Texto de las estadísticas globales para el Dashboard:
     * «12 interacciones · 34 min en escritorio · 2 eventos raros».
     * Usa [context] para resolver los textos (la Activity aporta el idioma
     * seleccionado en la app, también en Android < 13).
     */
    fun careStatsSummary(context: Context): String {
        val interactions: Int = totalInteractions
        val activeMinutes: Int = totalActiveMinutes
        val rareEvents: Int = rareEventsWitnessed
        val resources: Resources = context.resources
        return context.getString(
            R.string.progress_care_stats_format,
            resources.getQuantityString(R.plurals.progress_care_interactions, interactions, interactions),
            resources.getQuantityString(R.plurals.progress_care_active_minutes, activeMinutes, activeMinutes),
            resources.getQuantityString(R.plurals.progress_care_rare_events, rareEvents, rareEvents),
        )
    }

    fun getStatsSummary(): String {
        return buildString {
            appendLine(appContext.getString(R.string.progress_summary_level, petLevel, levelName))
            appendLine(appContext.getString(R.string.progress_summary_happiness, happinessPoints))
            appendLine(appContext.getString(R.string.progress_summary_active_time, totalActiveMinutes))
            appendLine(appContext.getString(R.string.progress_summary_interactions, totalInteractions))
            appendLine(appContext.getString(R.string.progress_summary_rare_events, rareEventsWitnessed))
        }
    }

    private fun levelNameFor(level: Int, context: Context): String = context.getString(
        when (level) {
            1 -> R.string.progress_level_baby
            2 -> R.string.progress_level_child
            3 -> R.string.progress_level_young
            else -> R.string.progress_level_adult
        }
    )

    companion object {
        const val XP_PER_ACTIVE_MINUTE: Int = 1
        const val XP_PER_INTERACTION: Int = 5
        const val XP_PER_RARE_EVENT: Int = 3
        const val XP_FOR_LEVEL_2: Int = 100
        const val XP_FOR_LEVEL_3: Int = 500
        const val XP_FOR_LEVEL_4: Int = 2000
        const val MAX_LEVEL: Int = 4

        private const val PREFS_NAME: String = "pixelpals_progress"
        private const val KEY_HAPPINESS_POINTS: String = "happiness_points"
        private const val KEY_TOTAL_ACTIVE_MINUTES: String = "total_active_minutes"
        private const val KEY_TOTAL_INTERACTIONS: String = "total_interactions"
        private const val KEY_RARE_EVENTS: String = "rare_events"

        /** Lock compartido por todas las instancias: overlay, Inicio/Dashboard y repositorio pueden volcar a la vez. */
        private val LOCK: Any = Any()

        /** Nivel de cuidado global para una XP dada (1..[MAX_LEVEL]; umbrales 100/500/2000). */
        fun levelForXp(xp: Int): Int = when {
            xp < XP_FOR_LEVEL_2 -> 1
            xp < XP_FOR_LEVEL_3 -> 2
            xp < XP_FOR_LEVEL_4 -> 3
            else -> MAX_LEVEL
        }
    }
}
