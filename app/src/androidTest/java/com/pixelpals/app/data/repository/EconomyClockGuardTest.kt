package com.pixelpals.app.data.repository

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.care.TimeProvider
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.data.prefs.SelectedPetStore
import com.pixelpals.app.database.AppDatabase
import com.pixelpals.app.database.TreasureItem
import com.pixelpals.app.feature.treasure.TreasureGiftResult
import com.pixelpals.app.status.CareAction
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * L17: guarda monótona de día y tareas por compañero.
 *
 * - Retroceder el reloj no permite volver a cobrar una tarea ni un regalo de tesoro
 *   ya cobrados (la guarda persiste en `pixelpals_coins` y sobrevive a reiniciar).
 * - Varias mascotas siguen pudiendo cobrar sus propias tareas el mismo día (decisión
 *   de producto: 58 monedas/día por compañero).
 * - Avanzar un día sí paga una vez; volver atrás después no vuelve a pagar.
 *
 * BD en memoria y prefs con prefijo único: no toca datos del dispositivo.
 */
@RunWith(AndroidJUnit4::class)
class EconomyClockGuardTest {
    private val target: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val preferenceNames: MutableSet<String> = mutableSetOf()
    private lateinit var isolated: Context
    private lateinit var database: AppDatabase
    private lateinit var selection: SelectedPetStore
    private var currentTime: Long = noonOf(DAY_ONE)
    private lateinit var repository: PixelPalsRepository

    @Before
    fun setUp() {
        val prefix: String = "economy-clock-${UUID.randomUUID()}-"
        isolated = object : ContextWrapper(target) {
            override fun getApplicationContext(): Context = this
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
                preferenceNames.add(prefix + name)
                return target.getSharedPreferences(prefix + name, mode)
            }
        }
        database = Room.inMemoryDatabaseBuilder(isolated, AppDatabase::class.java).build()
        currentTime = noonOf(DAY_ONE)
        selection = SelectedPetStore(isolated)
        selection.save(PetType.CORGI)
        selection.setPetEnabled(true)
        alignSelectionClock()
        repository = newRepository()
    }

    @After
    fun tearDown() {
        database.close()
        preferenceNames.forEach { target.deleteSharedPreferences(it) }
    }

    @Test
    fun rollingClockBackDoesNotReplayDailyReward(): Unit = runBlocking {
        repository.applyCareAction(PetType.CORGI, CareAction.FEED)
        assertEquals(14, repository.getCoinBalance(PetType.CORGI))
        assertTrue(repository.getDailyTasks(PetType.CORGI).first { it.id == "feed" }.completed)
        assertEquals(
            "La guarda debe persistir el último día visto",
            "2026-06-15",
            isolated.getSharedPreferences("pixelpals_coins", Context.MODE_PRIVATE)
                .getString("daily_clock_last_day", null),
        )

        // Simula reabrir la app con el reloj un día atrás (misma BD y prefs).
        currentTime = noonOf(DAY_ONE.minusDays(1))
        val restarted = newRepository()
        restarted.applyCareAction(PetType.CORGI, CareAction.FEED)

        assertEquals(
            "Retroceder el reloj no debe volver a pagar la tarea ya cobrada",
            14,
            restarted.getCoinBalance(PetType.CORGI),
        )
        assertTrue(
            "La tarea sigue completada para el día efectivo",
            restarted.getDailyTasks(PetType.CORGI).first { it.id == "feed" }.completed,
        )
    }

    @Test
    fun rollingClockBackDoesNotReplayTreasureGift(): Unit = runBlocking {
        database.treasureDao().insertTreasure(
            TreasureItem("💎", 2, noonOf(DAY_ONE), noonOf(DAY_ONE), 2),
        )
        val first = repository.giftTreasure(PetType.CORGI, "bright_gem")
        assertTrue(first is TreasureGiftResult.Success)
        assertEquals(1, database.treasureDao().getTreasure("💎")?.count)

        currentTime = noonOf(DAY_ONE.minusDays(1))
        val restarted = newRepository()
        val second = restarted.giftTreasure(PetType.CORGI, "bright_gem")

        assertEquals(TreasureGiftResult.AlreadyGiftedToday, second)
        assertEquals("El inventario no debe consumirse dos veces", 1, database.treasureDao().getTreasure("💎")?.count)
        assertEquals(1, database.petBondDao().getByPetId("corgi")?.treasuresGifted)
    }

    @Test
    fun eachCompanionCanStillClaimItsOwnDailyTasks(): Unit = runBlocking {
        claimAllDailyTasks(PetType.CORGI)
        assertEquals(58, repository.getCoinBalance(PetType.CORGI))

        // Cambiar de mascota no bloquea las tareas de la otra: son por compañero.
        selection.save(PetType.BLOOP)
        alignSelectionClock()
        claimAllDailyTasks(PetType.BLOOP)

        assertEquals("Dos compañeros × 58 monedas/día", 116, repository.getCoinBalance(PetType.CORGI))
        assertTrue(repository.getDailyTasks(PetType.CORGI).all { it.completed })
        assertTrue(repository.getDailyTasks(PetType.BLOOP).all { it.completed })
    }

    @Test
    fun nextDayStillPaysOnceAndRollingBackCannotReplayIt(): Unit = runBlocking {
        repository.applyCareAction(PetType.CORGI, CareAction.FEED)
        assertEquals(14, repository.getCoinBalance(PetType.CORGI))

        currentTime = noonOf(DAY_ONE.plusDays(1))
        repository.applyCareAction(PetType.CORGI, CareAction.FEED)
        assertEquals("El día siguiente sí paga una vez", 28, repository.getCoinBalance(PetType.CORGI))

        // Volver al día anterior (ya cobrado) no paga una tercera vez.
        currentTime = noonOf(DAY_ONE)
        repository.applyCareAction(PetType.CORGI, CareAction.FEED)
        assertEquals(28, repository.getCoinBalance(PetType.CORGI))
    }

    private suspend fun claimAllDailyTasks(pet: PetType) {
        val actions: List<CareAction> = listOf(
            CareAction.CHECK_IN,
            CareAction.FEED,
            CareAction.PLAY,
            CareAction.CLEAN,
            CareAction.REST,
        )
        actions.forEach { action -> repository.applyCareAction(pet, action) }
    }

    private fun newRepository(): PixelPalsRepository =
        PixelPalsRepository(isolated, database, TimeProvider { currentTime })

    /** Alinea selected_at/pet_enabled_at con el reloj simulado (SelectedPetStore usa reloj real). */
    private fun alignSelectionClock() {
        isolated.getSharedPreferences("pixelpals_selection", Context.MODE_PRIVATE)
            .edit()
            .putLong("selected_at", currentTime)
            .putLong("pet_enabled_at", currentTime)
            .commit()
    }

    private companion object {
        val DAY_ONE: LocalDate = LocalDate.of(2026, 6, 15)

        fun noonOf(day: LocalDate): Long =
            day.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }
}
