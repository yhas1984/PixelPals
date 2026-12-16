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
import com.pixelpals.app.database.PetBondEntity
import com.pixelpals.app.database.TreasureItem
import com.pixelpals.app.feature.treasure.TreasureCatalog
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * L16: cadencia de tesoros. Primer descubrimiento temprano a las 3 interacciones /
 * 1 minuto activo, sin consumir el hito regular; el siguiente llega a las 12
 * interacciones / 4 minutos (antes saltaba a 24 / 8). También cubre el hook L11 de
 * evento raro en PetProgress para descubrimientos nuevos.
 *
 * BD en memoria y prefs con prefijo único: no toca datos del dispositivo.
 */
@RunWith(AndroidJUnit4::class)
class TreasureCadenceTest {
    private val target: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val preferenceNames: MutableSet<String> = mutableSetOf()
    private lateinit var isolated: Context
    private lateinit var database: AppDatabase
    private lateinit var repository: PixelPalsRepository
    private var currentTime: Long = FIXED_TIME

    @Before
    fun setUp() {
        val prefix: String = "treasure-cadence-${UUID.randomUUID()}-"
        isolated = object : ContextWrapper(target) {
            override fun getApplicationContext(): Context = this
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
                preferenceNames.add(prefix + name)
                return target.getSharedPreferences(prefix + name, mode)
            }
        }
        database = Room.inMemoryDatabaseBuilder(isolated, AppDatabase::class.java).build()
        repository = PixelPalsRepository(isolated, database, TimeProvider { currentTime })
        SelectedPetStore(isolated).save(PetType.CORGI)
        SelectedPetStore(isolated).setPetEnabled(true)
    }

    @After
    fun tearDown() {
        database.close()
        preferenceNames.forEach { target.deleteSharedPreferences(it) }
    }

    @Test
    fun firstTreasureArrivesAtThreeInteractionsAndSecondAtTwelve(): Unit = runBlocking {
        database.petBondDao().upsert(PetBondEntity(petId = "corgi", bondPoints = 9))
        assertNotNull(
            "3 interacciones (9 puntos) deben dar el primer tesoro",
            repository.maybeAwardTreasureFromInteraction(PetType.CORGI),
        )
        assertEquals(
            "El descubrimiento temprano no debe consumir el hito regular",
            0,
            database.petBondDao().getByPetId("corgi")?.lastTreasureInteractionMilestone,
        )
        assertEquals(1, lifetimeTreasures())

        // 10 y 11 interacciones: aún no toca el segundo (hito regular = 12).
        setBond(bondPoints = 33)
        assertNull(repository.maybeAwardTreasureFromInteraction(PetType.CORGI))

        // 12 interacciones: segundo tesoro (antes saltaba a 24 porque last quedaba en 1).
        setBond(bondPoints = 36)
        val second = requireNotNull(repository.maybeAwardTreasureFromInteraction(PetType.CORGI))
        assertTrue(second.isNewDiscovery)
        assertEquals(1, database.petBondDao().getByPetId("corgi")?.lastTreasureInteractionMilestone)
        assertEquals(2, lifetimeTreasures())

        // 21 interacciones no bastan; 24 dan el tercero (cadencia regular de 12).
        setBond(bondPoints = 63)
        assertNull(repository.maybeAwardTreasureFromInteraction(PetType.CORGI))
        setBond(bondPoints = 72)
        assertNotNull(repository.maybeAwardTreasureFromInteraction(PetType.CORGI))
        assertEquals(2, database.petBondDao().getByPetId("corgi")?.lastTreasureInteractionMilestone)
        assertEquals(3, lifetimeTreasures())
    }

    @Test
    fun firstTreasureArrivesAtOneActiveMinuteAndSecondAtFour(): Unit = runBlocking {
        database.petBondDao().upsert(PetBondEntity(petId = "corgi", activeMinutes = 1))
        assertNotNull(
            "1 minuto activo debe dar el primer tesoro",
            repository.maybeAwardTreasureFromActiveMinute(PetType.CORGI),
        )
        assertEquals(
            "El descubrimiento temprano no debe consumir el hito regular",
            0,
            database.petBondDao().getByPetId("corgi")?.lastTreasureActiveMilestone,
        )
        assertEquals(1, lifetimeTreasures())

        // El extra temprano ya se usó: 3 interacciones no deben dar otro tesoro.
        setBond(activeMinutes = 1, bondPoints = 9)
        assertNull(repository.maybeAwardTreasureFromInteraction(PetType.CORGI))

        // 3 minutos activos aún no; a los 4 llega el segundo.
        setBond(activeMinutes = 3)
        assertNull(repository.maybeAwardTreasureFromActiveMinute(PetType.CORGI))
        setBond(activeMinutes = 4)
        val second = requireNotNull(repository.maybeAwardTreasureFromActiveMinute(PetType.CORGI))
        assertTrue(second.isNewDiscovery)
        assertEquals(1, database.petBondDao().getByPetId("corgi")?.lastTreasureActiveMilestone)
        assertEquals(2, lifetimeTreasures())

        // 7 minutos no bastan; a los 8 llega el tercero.
        setBond(activeMinutes = 7)
        assertNull(repository.maybeAwardTreasureFromActiveMinute(PetType.CORGI))
        setBond(activeMinutes = 8)
        assertNotNull(repository.maybeAwardTreasureFromActiveMinute(PetType.CORGI))
        assertEquals(2, database.petBondDao().getByPetId("corgi")?.lastTreasureActiveMilestone)
    }

    @Test
    fun newDiscoveryRecordsRareEventInPetProgress(): Unit = runBlocking {
        database.petBondDao().upsert(PetBondEntity(petId = "corgi", bondPoints = 9))
        assertNotNull(repository.maybeAwardTreasureFromInteraction(PetType.CORGI))

        val firstProgress = PetProgress(isolated)
        assertEquals("Un tesoro nuevo debe contar como evento raro", 1, firstProgress.rareEventsWitnessed)
        assertTrue("El evento raro y su XP deben quedar persistidos con flush", firstProgress.happinessPoints > 0)

        setBond(bondPoints = 36)
        assertNotNull(repository.maybeAwardTreasureFromInteraction(PetType.CORGI))
        assertEquals(
            "Cada descubrimiento nuevo suma un evento raro",
            2,
            PetProgress(isolated).rareEventsWitnessed,
        )
    }

    @Test
    fun duplicateDiscoveryDoesNotRecordRareEvent(): Unit = runBlocking {
        TreasureCatalog.all.forEach { definition ->
            database.treasureDao().insertTreasure(
                TreasureItem(definition.emoji, 1, FIXED_TIME, FIXED_TIME, 1),
            )
        }
        database.petBondDao().upsert(PetBondEntity(petId = "corgi", activeMinutes = 4))
        val duplicate = requireNotNull(repository.maybeAwardTreasureFromActiveMinute(PetType.CORGI))
        assertFalse(duplicate.isNewDiscovery)
        assertEquals(0, PetProgress(isolated).rareEventsWitnessed)
    }

    private suspend fun setBond(
        bondPoints: Int? = null,
        activeMinutes: Int? = null,
    ) {
        val current = requireNotNull(database.petBondDao().getByPetId("corgi"))
        database.petBondDao().upsert(
            current.copy(
                bondPoints = bondPoints ?: current.bondPoints,
                activeMinutes = activeMinutes ?: current.activeMinutes,
            ),
        )
    }

    private suspend fun lifetimeTreasures(): Int =
        database.treasureDao().getAllTreasuresSnapshot().sumOf { item -> item.totalFound }

    private companion object {
        const val FIXED_TIME: Long = 1_777_118_400_000L
    }
}
