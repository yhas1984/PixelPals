package com.pixelpals.app.data.backup

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.care.scene.CareSceneOrigin
import com.pixelpals.app.feature.home.CompanionEmotion
import com.pixelpals.app.feature.home.CompanionPreferences
import com.pixelpals.app.feature.home.CompanionResponses
import com.pixelpals.app.core.care.scene.CareSceneResult
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.data.prefs.SelectedPetStore
import com.pixelpals.app.data.repository.PixelPalsRepository
import com.pixelpals.app.database.AppDatabase
import com.pixelpals.app.database.CompanionHomeEntity
import com.pixelpals.app.database.CompanionJournalEntity
import com.pixelpals.app.database.PetBondEntity
import com.pixelpals.app.database.PetStatusEntity
import com.pixelpals.app.database.TreasureCollectionStateEntity
import com.pixelpals.app.database.TreasureItem
import com.pixelpals.app.feature.treasure.TreasureBadge
import com.pixelpals.app.feature.treasure.TreasureCatalog
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Dedicated in-memory DB + namespaced prefs; never touches installed user data. */
@RunWith(AndroidJUnit4::class)
class ProgressBackupManagerTest {
    private lateinit var database: AppDatabase
    private lateinit var repository: PixelPalsRepository
    private lateinit var manager: ProgressBackupManager
    private lateinit var companionContext: Context
    private val preferenceNames: MutableSet<String> = mutableSetOf()
    private val target: Context = InstrumentationRegistry.getInstrumentation().targetContext

    @Before
    fun setUp(): Unit = runBlocking {
        val prefix: String = "backup-test-${UUID.randomUUID()}-"
        val isolated: Context = object : ContextWrapper(target) {
            override fun getApplicationContext(): Context = this
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
                preferenceNames.add(prefix + name)
                return target.getSharedPreferences(prefix + name, mode)
            }
        }
        database = Room.inMemoryDatabaseBuilder(isolated, AppDatabase::class.java).build()
        repository = PixelPalsRepository(isolated, database)
        manager = ProgressBackupManager(isolated, database)
        companionContext = isolated
        SelectedPetStore(isolated).save(PetType.CORGI)
        database.petStatusDao().upsert(PetStatusEntity("corgi", satiety = 40, energy = 40, hygiene = 40))
        database.petBondDao().upsert(PetBondEntity("corgi", bondPoints = 20))
    }

    @After
    fun tearDown(): Unit {
        database.close()
        preferenceNames.forEach { target.deleteSharedPreferences(it) }
    }

    @Test
    fun pendingEmotionRestoresOnceAndLegacySnapshotsClearTransientResponses(): Unit = runBlocking {
        val before = manager.snapshot()
        val store = companionContext.getSharedPreferences("pixelpals_companion", Context.MODE_PRIVATE)
        val past = System.currentTimeMillis() - 300_000L
        CompanionResponses(store, PetType.CORGI) { past }
            .remember(CareSceneOrigin.ROOM, CareSceneAction.PLAY, true)
        val imported = requireNotNull(ProgressBackupCodec.decode(ProgressBackupCodec.encode(manager.snapshot())))
        assertEquals(CompanionEmotion.EXCITED, imported.emotions.single().emotion)
        val fresh = CompanionPreferences(companionContext).responses(PetType.CORGI)
        fresh.remember(CareSceneOrigin.OVERLAY, CareSceneAction.PET, true)
        manager.restore(before)
        assertTrue(manager.snapshot().emotions.isEmpty())
        assertTrue(!store.contains(CompanionResponses.encounterKey(PetType.CORGI)))
        manager.restore(imported)
        assertEquals(CompanionEmotion.EXCITED, fresh.emotions.claim(CareSceneOrigin.OVERLAY, true)?.emotion)
        manager.restore(imported)
        assertNull(fresh.emotions.claim(CareSceneOrigin.ROOM, true))
        assertTrue(manager.snapshot().emotions.isEmpty())
        val expired = imported.emotions.single().copy(eventId = "old", startedAt = past - 4_000_000L)
        manager.restore(imported.copy(emotions = listOf(expired)))
        assertTrue(manager.snapshot().emotions.isEmpty())
    }

    @Test
    fun restoringOlderCopyDoesNotReplayDailyCoinsOrTasks(): Unit = runBlocking {
        val backupBefore: ProgressBackup = manager.snapshot()
        val first = repository.completeCareScene(PetType.CORGI, CareSceneAction.FEED) as CareSceneResult.Completed
        assertEquals("First daily feed must report the real wallet delta", 14, first.coinGain)
        assertEquals(14, repository.getCoinBalance(PetType.CORGI))
        val feedTaskBefore: Boolean = repository.getDailyTasks(PetType.CORGI).first { it.id == "feed" }.completed
        assertTrue(feedTaskBefore)

        manager.restore(backupBefore)

        assertEquals("Restoring must keep device-local coins", 14, repository.getCoinBalance(PetType.CORGI))
        assertTrue("Restoring must not clear today's rewarded task", repository.getDailyTasks(PetType.CORGI).first { it.id == "feed" }.completed)
        val second = repository.completeCareScene(PetType.CORGI, CareSceneAction.FEED) as CareSceneResult.Completed
        assertEquals(0, second.coinGain)
        assertEquals("Re-importing a valid copy must not pay the daily reward again", 14, repository.getCoinBalance(PetType.CORGI))
    }

    @Test
    fun restoringOlderCopyDoesNotReplayLegendaryTreasureMilestone(): Unit = runBlocking {
        val all = TreasureCatalog.all
        val firstEighteen = all.take(all.size - 1)
        firstEighteen.forEachIndexed { index, definition ->
            database.treasureDao().insertTreasure(
                TreasureItem(definition.emoji, count = 1, firstFoundAt = 1_000L + index, lastFoundAt = 1_000L + index, totalFound = 1),
            )
        }
        database.treasureCollectionStateDao().upsert(
            TreasureCollectionStateEntity(
                lastRewardedMilestone = TreasureBadge.getForProgress(firstEighteen.size).milestone,
                completedAt = 0L,
                finalCollectorPetId = "",
            ),
        )
        database.petBondDao().upsert(
            PetBondEntity(
                petId = "corgi",
                bondPoints = 72,
                lastTreasureInteractionMilestone = 1,
            ),
        )
        val backupBefore: ProgressBackup = manager.snapshot()

        val discovery = requireNotNull(repository.maybeAwardTreasureFromInteraction(PetType.CORGI))
        assertTrue(discovery.isNewDiscovery)
        assertEquals(160, discovery.coinsGained)
        assertEquals(160, repository.getCoinBalance(PetType.CORGI))

        manager.restore(backupBefore)

        assertEquals("Coins stay on the device", 160, repository.getCoinBalance(PetType.CORGI))
        assertEquals("Local 19th discovery must not be forgotten", all.size, database.treasureDao().getAllTreasuresSnapshot().size)
        val collection = repository.getTreasureCollection(PetType.CORGI)
        assertEquals(all.size, collection.summary.discoveredCount)
        assertEquals("Re-importing must not pay the legendary milestone again", 160, repository.getCoinBalance(PetType.CORGI))
        assertEquals(19, database.treasureCollectionStateDao().getState()?.lastRewardedMilestone)
    }

    @Test
    fun restoreRecreatesEarnedDecorationsAndSanitizesUnknownReferences(): Unit = runBlocking {
        val now: Long = 10_000L
        database.companionDao().saveHome(
            CompanionHomeEntity(
                petId = "corgi",
                nickname = "Corgi",
                environment = "COZY",
                adoptedAt = now,
                favoriteObject = "no_such_object",
                desktopObject = "moon_bed",
                selectedTreasureId = "no_such_treasure",
            ),
        )
        database.companionDao().remember(
            CompanionJournalEntity("expedition:test", "corgi", "expedition", "night", now),
        )
        val backup: ProgressBackup = manager.snapshot()
        database.companionDao().deleteAllInventory()
        database.companionDao().deleteAllPlacements()
        database.companionDao().deleteAllHomes()
        database.companionDao().deleteAllJournal()

        manager.restore(backup)

        val dao = database.companionDao()
        assertNotNull("Starter bed should be owned after restoring on a fresh device", dao.getOwned("linen_bed"))
        assertNotNull(dao.getOwned("ball"))
        assertNotNull(dao.getOwned("ceramic_bowl"))
        assertNotNull(dao.getOwned("oak_shelf"))
        assertTrue("Starter placements should be recreated", dao.getPlacements("corgi").isNotEmpty())
        assertNotNull("Expedition reward from journal should be owned", dao.getOwned("moon_bed"))
        val home = requireNotNull(dao.getHome("corgi"))
        assertEquals("ball", home.favoriteObject)
        assertEquals("moon_bed", home.desktopObject)
        assertNull(home.selectedTreasureId)
    }

    @Test fun onlyOwnedEnvironmentalPropsSurviveDesktopRestore(): Unit = runBlocking {
        val dao = database.companionDao()
        val homes = listOf(CompanionHomeEntity("corgi", desktopObject = "mushrooms"),
            CompanionHomeEntity("ginger", desktopObject = "fern"),
            CompanionHomeEntity("lumi", desktopObject = "oak_shelf"))
        homes.forEach { dao.saveHome(it) }
        dao.remember(CompanionJournalEntity("expedition:forest", "corgi", "expedition", "forest", 1L))
        val copy = requireNotNull(ProgressBackupCodec.decode(ProgressBackupCodec.encode(manager.snapshot())))
        dao.deleteAllHomes()
        manager.restore(copy)
        assertEquals("mushrooms", dao.getHome("corgi")?.desktopObject)
        assertEquals("", dao.getHome("ginger")?.desktopObject)
        assertEquals("", dao.getHome("lumi")?.desktopObject)
    }

    @Test
    fun cappedJournalRestoresSharedExpeditionRewardsBeforeValidatingHomes(): Unit = runBlocking {
        val dao = database.companionDao()
        val corgi = CompanionHomeEntity("corgi", desktopObject = "moon_bed")
        val ginger = CompanionHomeEntity("ginger")
        dao.saveHome(corgi)
        dao.saveHome(ginger)
        dao.remember(CompanionJournalEntity("expedition:night", "ginger", "expedition", "night", 1L))
        val count: Int = 5_100
        repeat(count) { index ->
            dao.remember(
                CompanionJournalEntity("journal:$index", "corgi", "care", "feed", index.toLong() + 2L),
            )
        }
        val backup: ProgressBackup = manager.snapshot().copy(homes = listOf(corgi, ginger))
        assertEquals(2_000, backup.journal.size)
        val encoded: String = ProgressBackupCodec.encode(backup)
        val decoded = requireNotNull(ProgressBackupCodec.decode(encoded))
        dao.deleteAllInventory()
        manager.restore(decoded)
        assertNotNull(dao.getOwned("moon_bed"))
        assertEquals("moon_bed", dao.getHome("corgi")?.desktopObject)
    }
}
