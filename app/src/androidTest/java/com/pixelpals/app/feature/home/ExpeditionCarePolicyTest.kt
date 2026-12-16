package com.pixelpals.app.feature.home

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.care.scene.CareSceneResult
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.data.prefs.SelectedPetStore
import com.pixelpals.app.data.repository.PixelPalsRepository
import com.pixelpals.app.database.AppDatabase
import com.pixelpals.app.database.PetBondEntity
import com.pixelpals.app.database.PetStatusEntity
import com.pixelpals.app.database.TreasureCollectionStateEntity
import com.pixelpals.app.database.TreasureItem
import com.pixelpals.app.feature.treasure.TreasureCatalog
import com.pixelpals.app.feature.treasure.TreasureGiftResult
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Dedicated in-memory DB + namespaced prefs; expedition pause policy. */
@RunWith(AndroidJUnit4::class)
class ExpeditionCarePolicyTest {
    private lateinit var database: AppDatabase
    private lateinit var repository: PixelPalsRepository
    private lateinit var companions: CompanionRepository
    private val preferenceNames: MutableSet<String> = mutableSetOf()
    private val target: Context = InstrumentationRegistry.getInstrumentation().targetContext

    @Before
    fun setUp(): Unit = runBlocking {
        val prefix: String = "expedition-test-${UUID.randomUUID()}-"
        val isolated: Context = object : ContextWrapper(target) {
            override fun getApplicationContext(): Context = this
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
                preferenceNames.add(prefix + name)
                return target.getSharedPreferences(prefix + name, mode)
            }
        }
        database = Room.inMemoryDatabaseBuilder(isolated, AppDatabase::class.java).build()
        repository = PixelPalsRepository(isolated, database)
        companions = CompanionRepository(
            context = isolated,
            db = database,
            economy = repository,
            wallTime = { 1_000_000L },
            uptime = { 5_000L },
            boot = { 1 },
        )
        SelectedPetStore(isolated).save(PetType.CORGI)
        SelectedPetStore(isolated).setPetEnabled(true)
        database.petStatusDao().upsert(PetStatusEntity("corgi", satiety = 40, energy = 40, hygiene = 40))
        database.petBondDao().upsert(PetBondEntity("corgi", bondPoints = 20))
        val first = TreasureCatalog.all.first()
        database.treasureDao().insertTreasure(TreasureItem(first.emoji, count = 2, firstFoundAt = 1L, lastFoundAt = 1L, totalFound = 2))
        database.treasureCollectionStateDao().upsert(TreasureCollectionStateEntity())
    }

    @After
    fun tearDown(): Unit {
        database.close()
        preferenceNames.forEach { target.deleteSharedPreferences(it) }
    }

    @Test
    fun expeditionPausesCareAndTreasureGifts(): Unit = runBlocking {
        assertTrue(companions.startExpedition(PetType.CORGI, ExpeditionDestination.MEADOW))
        assertTrue(repository.isPetOnExpedition(PetType.CORGI))
        val before = repository.getStatusSnapshot(PetType.CORGI)
        val care = repository.completeCareScene(PetType.CORGI, CareSceneAction.FEED)
        assertTrue(care is CareSceneResult.Unavailable)
        assertEquals(before.hunger, repository.getStatusSnapshot(PetType.CORGI).hunger)

        val collection = repository.getTreasureCollection(PetType.CORGI)
        assertFalse(collection.summary.isPetActive)
        assertTrue(collection.items.none { it.canGift })
        val first = TreasureCatalog.all.first()
        assertEquals(TreasureGiftResult.PetNotActive, repository.giftTreasure(PetType.CORGI, first.id))

        val expedition = requireNotNull(companions.dao.getExpedition())
        assertTrue(companions.finishExpedition(expedition.requestId, cancel = true))
    }
}
