package com.pixelpals.app.data.repository

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.content.res.Configuration
import android.content.res.Resources
import android.os.LocaleList
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.R
import java.util.UUID
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * PetProgress con SharedPreferences aisladas (prefijo único por test) y limpieza
 * en [tearDown]: no toca el progreso real del dispositivo ni el de otros tests.
 */
@RunWith(AndroidJUnit4::class)
class PetProgressTest {
    private val target: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val preferenceNames: MutableSet<String> = mutableSetOf()
    private lateinit var isolated: Context

    @Before
    fun setUp() {
        val prefix: String = "progress-test-${UUID.randomUUID()}-"
        isolated = object : ContextWrapper(target) {
            override fun getApplicationContext(): Context = this
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
                preferenceNames.add(prefix + name)
                return target.getSharedPreferences(prefix + name, mode)
            }
        }
    }

    @After
    fun tearDown() {
        preferenceNames.forEach { target.deleteSharedPreferences(it) }
    }

    private fun newProgress(): PetProgress = PetProgress(isolated)

    private fun levelName(level: Int): String = target.getString(
        when (level) {
            1 -> R.string.progress_level_baby
            2 -> R.string.progress_level_child
            3 -> R.string.progress_level_young
            else -> R.string.progress_level_adult
        },
    )

    private fun expectedStats(interactions: Int, activeMinutes: Int, rareEvents: Int): String {
        val resources: Resources = target.resources
        return target.getString(
            R.string.progress_care_stats_format,
            resources.getQuantityString(R.plurals.progress_care_interactions, interactions, interactions),
            resources.getQuantityString(R.plurals.progress_care_active_minutes, activeMinutes, activeMinutes),
            resources.getQuantityString(R.plurals.progress_care_rare_events, rareEvents, rareEvents),
        )
    }

    @Test
    fun freshProgressStartsAtCareLevelOneWithZeroStats() {
        val progress: PetProgress = newProgress()

        assertEquals(0, progress.totalXp)
        assertEquals(0, progress.happinessPoints)
        assertEquals(1, progress.petLevel)
        assertEquals(levelName(1), progress.levelName)
        assertEquals(0, progress.totalInteractions)
        assertEquals(0, progress.totalActiveMinutes)
        assertEquals(0, progress.rareEventsWitnessed)
        assertEquals(
            target.getString(R.string.progress_care_level_format, 1, levelName(1), 0),
            progress.careLevelSummary(target),
        )
        assertEquals(expectedStats(0, 0, 0), progress.careStatsSummary(target))
    }

    @Test
    fun eventsStayPendingUntilFlushAndDoNotDoubleCount() {
        val writer: PetProgress = newProgress()
        writer.trackInteraction()

        assertEquals(1, writer.totalInteractions)
        assertEquals(5, writer.totalXp)
        assertEquals(
            "El resumen debe incluir la XP pendiente",
            target.getString(R.string.progress_care_level_format, 1, levelName(1), 5),
            writer.careLevelSummary(target),
        )

        val reader: PetProgress = newProgress()
        assertEquals("Sin flush no debe haber nada persistido", 0, reader.totalInteractions)
        assertEquals(0, reader.totalXp)

        writer.flush()
        assertEquals(1, reader.totalInteractions)
        assertEquals(5, reader.totalXp)

        writer.flush()
        assertEquals("Un flush sin pendientes no debe duplicar", 5, reader.totalXp)
        assertEquals(1, reader.totalInteractions)
    }

    @Test
    fun eachTrackingActionAddsItsXpAndStat() {
        val progress: PetProgress = newProgress()
        progress.trackInteraction()
        progress.trackInteraction()
        progress.trackMinute()
        progress.trackRareEvent()
        progress.addXP(7)
        progress.flush()

        val persisted: PetProgress = newProgress()
        assertEquals(2, persisted.totalInteractions)
        assertEquals(1, persisted.totalActiveMinutes)
        assertEquals(1, persisted.rareEventsWitnessed)
        assertEquals(2 * PetProgress.XP_PER_INTERACTION + PetProgress.XP_PER_ACTIVE_MINUTE +
            PetProgress.XP_PER_RARE_EVENT + 7, persisted.totalXp)
        assertEquals(21, persisted.totalXp)
        assertEquals(21, persisted.happinessPoints)
        assertEquals(expectedStats(2, 1, 1), persisted.careStatsSummary(target))
    }

    @Test
    fun rareEventHookFromRepositoryPersistsWithTrackAndFlushOnSameInstance() {
        // Mismo patrón que usa PixelPalsRepository al descubrir un tesoro nuevo.
        PetProgress(isolated).apply {
            trackRareEvent()
            flush()
        }

        val progress: PetProgress = newProgress()
        assertEquals(1, progress.rareEventsWitnessed)
        assertEquals(3, progress.totalXp)
        assertEquals(1, progress.petLevel)
    }

    @Test
    fun pendingXpCountsForLevelBeforeFlush() {
        val progress: PetProgress = newProgress()
        progress.addXP(100)

        assertEquals("El nivel debe incluir la XP pendiente", 2, progress.petLevel)
        assertEquals(levelName(2), progress.levelName)
        assertEquals(1, newProgress().petLevel)

        progress.flush()
        assertEquals(2, newProgress().petLevel)
    }

    @Test
    fun restoreAppliesLevelBoundariesAndLevelNames() {
        val progress: PetProgress = newProgress()
        val cases: List<Pair<Int, Int>> = listOf(
            0 to 1,
            99 to 1,
            100 to 2,
            499 to 2,
            500 to 3,
            1999 to 3,
            2000 to 4,
            5000 to 4,
        )
        for (case: Pair<Int, Int> in cases) {
            val xp: Int = case.first
            val expectedLevel: Int = case.second
            progress.restore(xp, 0, 0, 0)
            assertEquals("XP $xp", expectedLevel, progress.petLevel)
            assertEquals("XP $xp", levelName(expectedLevel), progress.levelName)
            assertEquals("XP $xp", expectedLevel, newProgress().petLevel)
        }
    }

    @Test
    fun restoreReplacesTotalsResetsPendingAndClampsNegatives() {
        val progress: PetProgress = newProgress()
        progress.trackInteraction() // pendiente: +5 XP, +1 interacción
        progress.restore(
            happinessPoints = 120,
            totalActiveMinutes = 35,
            totalInteractions = 12,
            rareEventsWitnessed = 2,
        )

        assertEquals(120, progress.totalXp)
        assertEquals(35, progress.totalActiveMinutes)
        assertEquals(12, progress.totalInteractions)
        assertEquals(2, progress.rareEventsWitnessed)
        assertEquals(2, progress.petLevel)

        progress.flush()
        val persisted: PetProgress = newProgress()
        assertEquals("flush tras restore no debe reaplicar pendientes antiguos", 120, persisted.totalXp)
        assertEquals(12, persisted.totalInteractions)

        progress.restore(-1, -2, -3, -4)
        val clamped: PetProgress = newProgress()
        assertEquals(0, clamped.totalXp)
        assertEquals(0, clamped.totalActiveMinutes)
        assertEquals(0, clamped.totalInteractions)
        assertEquals(0, clamped.rareEventsWitnessed)
        assertEquals(1, clamped.petLevel)
    }

    @Test
    fun summariesReflectRealCountsWithSingularAndPluralForms() {
        val progress: PetProgress = newProgress()
        progress.restore(120, 35, 12, 2)

        assertEquals(
            target.getString(R.string.progress_care_level_format, 2, levelName(2), 120),
            progress.careLevelSummary(target),
        )
        assertEquals(expectedStats(12, 35, 2), progress.careStatsSummary(target))

        progress.restore(5, 1, 1, 1)
        assertEquals(
            target.getString(R.string.progress_care_level_format, 1, levelName(1), 5),
            progress.careLevelSummary(target),
        )
        assertEquals(expectedStats(1, 1, 1), progress.careStatsSummary(target))
    }

    @Test
    fun summariesUseTheLocaleOfTheProvidedContext() {
        val english: Context = localizedContext("en")
        val spanish: Context = localizedContext("es")
        val progress: PetProgress = newProgress()
        progress.restore(120, 35, 12, 2)

        assertEquals("Care level 2 · Child · 120 XP", progress.careLevelSummary(english))
        assertEquals("Nivel de cuidado 2 · Niño · 120 XP", progress.careLevelSummary(spanish))
        assertEquals(
            "12 interactions · 35 min on desktop · 2 rare events",
            progress.careStatsSummary(english),
        )
        assertEquals(
            "12 interacciones · 35 min en escritorio · 2 eventos raros",
            progress.careStatsSummary(spanish),
        )

        progress.restore(5, 1, 1, 1)
        assertEquals("Care level 1 · Baby · 5 XP", progress.careLevelSummary(english))
        assertEquals("Nivel de cuidado 1 · Bebé · 5 XP", progress.careLevelSummary(spanish))
        assertEquals(
            "1 interaction · 1 min on desktop · 1 rare event",
            progress.careStatsSummary(english),
        )
        assertEquals(
            "1 interacción · 1 min en escritorio · 1 evento raro",
            progress.careStatsSummary(spanish),
        )
    }

    private fun localizedContext(languageTag: String): Context {
        val configuration: Configuration = Configuration(target.resources.configuration).apply {
            setLocales(LocaleList.forLanguageTags(languageTag))
        }
        return target.createConfigurationContext(configuration)
    }

    @Test
    fun flushFromOneInstanceKeepsPendingFromAnother() {
        val overlay: PetProgress = newProgress()
        val dashboard: PetProgress = newProgress()
        overlay.trackInteraction() // pendiente en el overlay
        dashboard.trackInteraction()
        dashboard.flush()

        assertEquals(5, newProgress().totalXp)
        assertEquals(1, newProgress().totalInteractions)

        overlay.flush()
        val persisted: PetProgress = newProgress()
        assertEquals("El flush del overlay debe sumar sobre lo ya persistido", 10, persisted.totalXp)
        assertEquals(2, persisted.totalInteractions)
    }

    @Test
    fun addXpIgnoresNonPositiveAmounts() {
        val progress: PetProgress = newProgress()
        progress.addXP(0)
        progress.addXP(-10)
        progress.flush()

        assertEquals(0, progress.totalXp)
        assertEquals(0, newProgress().totalXp)
    }

    @Test
    fun legacyStatsSummaryStillReflectsRealTotals() {
        val progress: PetProgress = newProgress()
        progress.restore(120, 35, 12, 7)

        val summary: String = progress.getStatsSummary()
        assertTrue(summary.contains(levelName(2)))
        assertTrue(summary.contains("120"))
        assertTrue(summary.contains("35"))
        assertTrue(summary.contains("12"))
        assertTrue(summary.contains("7"))
    }
}
