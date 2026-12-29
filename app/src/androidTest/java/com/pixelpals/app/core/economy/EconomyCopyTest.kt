package com.pixelpals.app.core.economy

import android.content.Context
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.pixelpals.app.R
import com.pixelpals.app.feature.store.coinQuantity
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * L17: la economía se anuncia por compañero (las tareas son por mascota) y los
 * formatos de texto siguen resolviéndose con los mismos argumentos.
 */
@RunWith(AndroidJUnit4::class)
class EconomyCopyTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun dailyCareRateIsPerCompanionAndNotATotalCap() {
        assertEquals(58, EconomyTransparency.DAILY_CARE_COINS)
        assertEquals(58, EconomyTransparency.DAILY_CARE_COINS_PER_COMPANION)
        // La estimación de días usa la tasa conservadora de un compañero (600 / 58 = 11).
        val goal = EconomyTransparency.nextPetGoal(0, listOf("Lumi" to 600))
        assertEquals(600, goal?.missing)
        assertEquals(11, goal?.daysAtDailyCareRate)
    }

    @Test
    fun spanishSummaryAndCompactCopySayEachCompanion() {
        val spanish = contextFor("es")
        val summary = economySummaryText(spanish, 0, listOf("Diablillo" to 350))
        assertTrue(summary, summary.contains("58"))
        assertTrue(summary, summary.contains("cada compañero"))
        assertTrue(summary, summary.contains("7 días"))
        assertTrue(summary, summary.contains("Diablillo"))

        val compact = economySummaryCompactText(spanish, 0, listOf("Diablillo" to 350))
        assertTrue(compact, compact.contains("Hasta 58 monedas al día con las 5 tareas de cada compañero"))
        assertTrue(compact, compact.contains("7 días"))

        val affordable = economySummaryText(spanish, 400, listOf("Diablillo" to 350))
        assertTrue(affordable, affordable.contains("cada compañero"))
        assertTrue(affordable, affordable.contains("Ya puedes permitirte"))

        val complete = economySummaryCompactText(spanish, 0, emptyList())
        assertTrue(complete, complete.contains("cada compañero"))
        assertTrue(complete, complete.contains("Todos los compañeros"))
    }

    @Test
    fun englishSummaryAndCompactCopySayEachCompanion() {
        val english = contextFor("en")
        val summary = economySummaryText(english, 0, listOf("Diablillo" to 350))
        assertTrue(summary, summary.contains("58"))
        assertTrue(summary, summary.contains("each companion"))
        assertTrue(summary, summary.contains("7 days"))
        assertTrue(summary, summary.contains("Diablillo"))

        val compact = economySummaryCompactText(english, 0, listOf("Diablillo" to 350))
        assertTrue(compact, compact.contains("Earn up to 58 coins a day from the 5 tasks for each companion"))
        assertTrue(compact, compact.contains("7 days"))

        val affordable = economySummaryCompactText(english, 400, listOf("Diablillo" to 350))
        assertTrue(affordable, affordable.contains("each companion"))
        assertTrue(affordable, affordable.contains("already afford"))

        val complete = economySummaryText(english, 0, emptyList())
        assertTrue(complete, complete.contains("each companion"))
        assertTrue(complete, complete.contains("Every companion"))
    }

    @Test
    fun walletDistinguishesTheAvailableBalanceFromDailyTaskEarnings() {
        val english = contextFor("en")
        val spanish = contextFor("es")
        assertEquals("1 coin", english.coinQuantity(1))
        assertEquals("1 moneda", spanish.coinQuantity(1))
        assertEquals("2,625 coins", english.coinQuantity(2625))
        assertEquals("123.456 monedas", spanish.coinQuantity(123456))
        assertEquals("Saldo de 194 monedas. Abrir Monedas",
            spanish.getString(R.string.store_balance_description, spanish.coinQuantity(194)))
        assertTrue(spanish.getString(R.string.store_daily_tasks, 58).contains("Hasta 58"))
        assertTrue(english.getString(R.string.store_daily_tasks, 58).contains("Up to 58"))
    }

    private fun contextFor(language: String): Context {
        val configuration = Configuration(context.resources.configuration).apply {
            setLocale(Locale.forLanguageTag(language))
        }
        return context.createConfigurationContext(configuration)
    }
}
