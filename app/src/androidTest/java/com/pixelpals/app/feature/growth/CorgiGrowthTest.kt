package com.pixelpals.app.feature.growth

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.BuildConfig
import com.pixelpals.app.core.care.TimeProvider
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.BabyPackGuard
import com.pixelpals.app.core.stage.ChildhoodActivity
import com.pixelpals.app.database.CompanionJournalEntity
import com.pixelpals.app.feature.home.CompanionMemory
import com.pixelpals.app.feature.home.CompanionPreferences
import kotlinx.coroutines.flow.first
import com.pixelpals.app.core.stage.EvolutionResult
import com.pixelpals.app.core.stage.GrowthFeature
import com.pixelpals.app.core.stage.GrowthRules
import com.pixelpals.app.core.stage.PetGrowthState
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.data.backup.ProgressBackupManager
import com.pixelpals.app.data.prefs.PetGrowthStore
import com.pixelpals.app.data.repository.PixelPalsRepository
import com.pixelpals.app.database.AppDatabase
import com.pixelpals.app.database.CompanionHomeEntity
import com.pixelpals.app.database.PetBondEntity
import com.pixelpals.app.feature.home.CompanionRepository
import com.pixelpals.app.status.CareAction
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Isolated in-memory DB + namespaced preferences: never touches user data. */
@RunWith(AndroidJUnit4::class)
class CorgiGrowthTest {
    private val target: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val preferenceNames: MutableSet<String> = mutableSetOf()
    private lateinit var isolated: Context
    private lateinit var database: AppDatabase
    private lateinit var economy: PixelPalsRepository
    private lateinit var companions: CompanionRepository
    private lateinit var growth: PetGrowthStore
    private var wall: Long = 2_000_000_000_000L

    @Before fun setUp() {
        GrowthFeature.enabled = BuildConfig.GROWTH_EVOLUTION_ENABLED
        val prefix = "growth-test-${UUID.randomUUID()}-"
        isolated = object : ContextWrapper(target) {
            override fun getApplicationContext(): Context = this
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
                preferenceNames.add(prefix + name)
                return target.getSharedPreferences(prefix + name, mode)
            }
        }
        database = Room.inMemoryDatabaseBuilder(isolated, AppDatabase::class.java).build()
        economy = PixelPalsRepository(isolated, database, object : TimeProvider {
            override fun getCurrentTimeMillis(): Long = wall
        })
        companions = CompanionRepository(isolated, database, economy, wallTime = { wall })
        growth = PetGrowthStore(isolated)
    }

    @After fun tearDown() {
        GrowthFeature.enabled = BuildConfig.GROWTH_EVOLUTION_ENABLED
        database.close()
        preferenceNames.forEach { target.deleteSharedPreferences(it) }
    }

    @Test fun completePackGuardAcceptsAllTwelvePets() {
        for (pet in PetType.entries) {
            assertTrue("complete pack " + pet, BabyPackGuard.isComplete(target.assets, pet))
            assertNotNull("required assets " + pet, BabyPackGuard.requiredAssets(pet))
        }
    }

    @Test fun onlyFirstBabyAdoptionNotifiesStageChangeAfterCommit(): Unit = runBlocking {
        val changed = mutableListOf<PetType>()
        val repository = CompanionRepository(isolated, database, economy, onStageChanged = { pet ->
            assertFalse(database.inTransaction())
            assertEquals(PetStage.BABY, growth.stageOf(pet))
            changed.add(pet)
        })
        val pets = listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI)
        for (pet in pets) {
            repository.adopt(pet, pet.name)
            repository.adopt(pet, "New name")
        }
        assertEquals(pets, changed)
        GrowthFeature.enabled = false
        repository.adopt(PetType.BLOOP, "Bloop")
        assertEquals(pets, changed)
        for (pet in pets) assertEquals(PetStage.ADULT,
            com.pixelpals.app.feature.onboarding.onboardingStage(isolated, pet))
    }

    @Test fun brandNewCorgiHomeStartsAsBabyAndRenameKeepsProgress(): Unit = runBlocking {
        val home = companions.ensureHome(PetType.CORGI)
        assertEquals("corgi", home.petId)
        // Stage begins at first adoption, not just at home creation.
        assertEquals(PetStage.ADULT, growth.stageOf(PetType.CORGI))
        companions.adopt(PetType.CORGI, "Maple")
        assertEquals(PetStage.BABY, growth.stageOf(PetType.CORGI))
        assertTrue(growth.hasRecord(PetType.CORGI))
        assertEquals(PetStage.BABY, growth.stageOf(PetType.CORGI))
        companions.adopt(PetType.CORGI, "Maple 2")
        assertEquals(PetStage.BABY, growth.stageOf(PetType.CORGI))
        // Pets without a complete pack stay untouched in Adult.
        companions.ensureHome(PetType.PATITO)
        assertEquals(PetStage.ADULT, growth.stageOf(PetType.PATITO))
    }

    @Test fun previewStampBeforeFirstAdoptionStillStartsBaby(): Unit = runBlocking {
        companions.ensureHome(PetType.CORGI)
        // The onboarding/Home preview can stamp firstSeenAt before the user adopts.
        economy.getStatusSnapshot(PetType.CORGI)
        assertNotNull(database.petBondDao().getByPetId("corgi"))
        companions.adopt(PetType.CORGI, "Corgi")
        assertEquals(PetStage.BABY, growth.stageOf(PetType.CORGI))
    }

    @Test fun brandNewBloopHomeStartsAsBabyAfterPreview(): Unit = runBlocking {
        companions.ensureHome(PetType.BLOOP)
        economy.getStatusSnapshot(PetType.BLOOP)
        companions.adopt(PetType.BLOOP, "Bloop")
        assertEquals(PetStage.BABY, growth.stageOf(PetType.BLOOP))
    }

    @Test fun existingCorgiHomeStaysAdult(): Unit = runBlocking {
        database.companionDao().saveHome(CompanionHomeEntity("corgi", nickname = "Veteran", adoptedAt = 123L))
        companions.ensureHome(PetType.CORGI)
        companions.adopt(PetType.CORGI, "Veteran 2")
        assertEquals(PetStage.ADULT, growth.stageOf(PetType.CORGI))
        assertFalse(growth.hasRecord(PetType.CORGI))
    }

    @Test fun legacyCorgiWithProgressButNoHomeStaysAdult(): Unit = runBlocking {
        database.petBondDao().upsert(PetBondEntity("corgi", bondPoints = 20))
        companions.ensureHome(PetType.CORGI)
        companions.adopt(PetType.CORGI, "Old friend")
        assertEquals(PetStage.ADULT, growth.stageOf(PetType.CORGI))
        assertFalse(growth.hasRecord(PetType.CORGI))
    }

    @Test fun fiveBasicCaresAndAWeekTogetherLeadToUserEvolution(): Unit = runBlocking {
        companions.ensureHome(PetType.CORGI)
        companions.adopt(PetType.CORGI, "Corgi")
        val adoptedAt: Long = growth.startedAt(PetType.CORGI)
        assertTrue(adoptedAt > 0L)
        // Bond threshold is exercised independently from care tracking.
        database.petBondDao().upsert(PetBondEntity("corgi", bondPoints = 35))
        assertFalse(economy.getGrowthProgress(PetType.CORGI).ready)
        assertTrue(economy.evolvePet(PetType.CORGI) is EvolutionResult.NotReady)
        assertEquals(PetStage.BABY, growth.stageOf(PetType.CORGI))

        economy.applyCareAction(PetType.CORGI, CareAction.FEED)
        economy.applyCareAction(PetType.CORGI, CareAction.PLAY)
        economy.applyCareAction(PetType.CORGI, CareAction.CLEAN)
        economy.applyCareAction(PetType.CORGI, CareAction.REST)
        // Medicine and check-in are never required and must not add growth bits.
        economy.applyCareAction(PetType.CORGI, CareAction.MEDICINE)
        economy.applyCareAction(PetType.CORGI, CareAction.CHECK_IN)
        val beforePet = economy.getGrowthProgress(PetType.CORGI)
        assertEquals(GrowthRules.requiredMask(PetType.CORGI) and GrowthRules.bitFor(CareSceneAction.PET).inv(), beforePet.careMask)
        assertFalse(beforePet.ready)
        assertTrue(beforePet.missingCare == listOf(CareSceneAction.PET))

        economy.recordInteraction(PetType.CORGI)
        val dayZero = economy.getGrowthProgress(PetType.CORGI)
        assertTrue(dayZero.bondReached)
        assertTrue(dayZero.careComplete)
        assertFalse(dayZero.timeReached)
        assertTrue(dayZero.onlyTimeMissing)
        assertFalse(dayZero.ready)
        assertFalse(dayZero.canEvolve)
        assertEquals(0, dayZero.daysTogether)
        assertEquals(7, dayZero.daysRemaining)
        assertEquals(PetStage.BABY, dayZero.stage)
        // Doing everything on day one is not enough: the week gate still blocks evolution.
        assertTrue(economy.evolvePet(PetType.CORGI) is EvolutionResult.NotReady)
        assertEquals(PetStage.BABY, growth.stageOf(PetType.CORGI))

        wall += GrowthRules.REQUIRED_AGE_MS - 1L
        val almostWeek = economy.getGrowthProgress(PetType.CORGI)
        assertFalse(almostWeek.timeReached)
        assertEquals(6, almostWeek.daysTogether)
        assertEquals(1, almostWeek.daysRemaining)
        assertTrue(almostWeek.onlyTimeMissing)
        assertFalse(almostWeek.ready)
        assertTrue(economy.evolvePet(PetType.CORGI) is EvolutionResult.NotReady)

        wall += 1L
        val ready = economy.getGrowthProgress(PetType.CORGI)
        assertTrue(ready.timeReached)
        assertEquals(7, ready.daysTogether)
        assertEquals(0, ready.daysRemaining)
        assertTrue(ready.bondReached)
        assertTrue(ready.careComplete)
        assertTrue(ready.ready)
        assertTrue(ready.canEvolve)
        assertEquals(PetStage.BABY, ready.stage)

        assertEquals(EvolutionResult.Evolved(PetType.CORGI), economy.evolvePet(PetType.CORGI))
        assertEquals(PetStage.ADULT, growth.stageOf(PetType.CORGI))
        assertEquals(EvolutionResult.AlreadyAdult(PetType.CORGI), economy.evolvePet(PetType.CORGI))
        assertFalse(economy.getGrowthProgress(PetType.CORGI).canEvolve)
        assertTrue(economy.getGrowthProgress(PetType.CORGI).isAdult)
    }

    @Test fun disablingGrowthFeatureKeepsCorgiAdultAndIgnoresBabyRecords(): Unit = runBlocking {
        GrowthFeature.enabled = false
        try {
            companions.ensureHome(PetType.CORGI)
            companions.adopt(PetType.CORGI, "Corgi")
            assertEquals(PetStage.ADULT, growth.stageOf(PetType.CORGI))
            assertFalse(growth.hasRecord(PetType.CORGI))
            val disabled = economy.getGrowthProgress(PetType.CORGI)
            assertFalse(disabled.supported)
            assertFalse(disabled.ready)
            assertFalse(disabled.canEvolve)
            assertTrue(disabled.isAdult)
            assertTrue(economy.evolvePet(PetType.CORGI) is EvolutionResult.Unsupported)

            // A baby record restored while the novelty is off stays dormant, not lost.
            growth.restore(listOf(PetGrowthState(
                petId = "corgi",
                stage = PetStage.BABY,
                careMask = GrowthRules.requiredMask(PetType.CORGI),
                startedAt = wall - GrowthRules.REQUIRED_AGE_MS,
                evolvedAt = 0L,
            )))
            assertEquals(PetStage.ADULT, growth.stageOf(PetType.CORGI))
            assertFalse(economy.getGrowthProgress(PetType.CORGI).supported)
            assertFalse(growth.completeEvolution(PetType.CORGI, now = wall))
            assertFalse(growth.recordBasicCare(PetType.CORGI, CareSceneAction.FEED))

            GrowthFeature.enabled = true
            assertEquals(PetStage.BABY, growth.stageOf(PetType.CORGI))
            assertTrue(growth.hasRecord(PetType.CORGI))
        } finally {
            GrowthFeature.enabled = BuildConfig.GROWTH_EVOLUTION_ENABLED
        }
    }

    @Test fun evolutionKeepsARealChildhoodMemoryAfterTheRecentDiaryRollsOver(): Unit = runBlocking {
        val dao = database.companionDao()
        val pets = PetType.entries
        val day = GrowthRules.MILLIS_PER_DAY
        for ((index, pet) in pets.withIndex()) {
            val id = pet.name.lowercase()
            val chosen = ChildhoodActivity.entries[index % ChildhoodActivity.entries.size]
            companions.ensureHome(pet)
            companions.adopt(pet, pet.name)
            database.petBondDao().upsert(PetBondEntity(id, bondPoints = 40))
            GrowthRules.BASIC_CARE.forEach { growth.recordBasicCare(pet, it) }
            val prefs = CompanionPreferences(isolated)
            prefs.rememberSpot(pet, false, .24f)
            prefs.rememberSpot(pet, true, .70f)
            val first = growth.startedAt(pet)
            val other = ChildhoodActivity.entries[(index + 1) % 3]
            for (i in 1..5) {
                dao.remember(CompanionJournalEntity("$id-before-$i", id, "care", other.name, first - i * day))
                dao.remember(CompanionJournalEntity("$id-later-$i", id, "care", other.name, first + (8 + i) * day))
            }
            for (i in 1..3) dao.remember(CompanionJournalEntity("$id-child-$i", id, "care", chosen.name, first + i * day))
            repeat(110) { dao.remember(CompanionJournalEntity("$id-repeat-$it", id, "care", other.name, first + 6 * day + it)) }
            wall = first + 7 * day
            assertFalse(dao.observeSharedMoments(id).first().any { it.detail == chosen.name })
            assertEquals(EvolutionResult.Evolved(pet), economy.evolvePet(pet))
            assertEquals(EvolutionResult.AlreadyAdult(pet), economy.evolvePet(pet))
            assertEquals(chosen, growth.childhood(pet))
            val snapshot = growth.snapshot()
            growth.clear()
            growth.restore(snapshot)
            val visit = CompanionMemory(pet, CompanionPreferences(isolated)) { wall }
            assertEquals(chosen, visit.growth()?.childhood)
            val learnsSpots = pet in listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI)
            assertEquals(if (learnsSpots) .24f else null, prefs.favoriteSpot(pet, false))
            assertEquals(if (learnsSpots) .70f else null, prefs.favoriteSpot(pet, true))
            assertEquals(40, database.petBondDao().getByPetId(id)?.bondPoints)
            assertEquals(GrowthRules.MAX_CARE_MASK, growth.careMask(pet))
        }
    }

    @Test fun tiedChildhoodActivitiesUseTheFirstOneAndIgnoreOtherKinds(): Unit = runBlocking {
        val dao = database.companionDao()
        dao.remember(CompanionJournalEntity("a", "lumi", "object", "PLAY", wall))
        dao.remember(CompanionJournalEntity("b", "lumi", "care", "CLEAN", wall))
        dao.remember(CompanionJournalEntity("c", "ginger", "care", "PLAY", wall))
        assertEquals(null, dao.childhoodActivity("lumi", wall, wall + 100L))
        dao.remember(CompanionJournalEntity("d", "lumi", "care", "PET", wall + 1L))
        dao.remember(CompanionJournalEntity("e", "lumi", "care", "FEED", wall + 2L))
        assertEquals("PET", dao.childhoodActivity("lumi", wall, wall + 100L))
    }

    @Test fun legacyBabyWithoutStartedAtBeginsWeekOnFirstRead(): Unit = runBlocking {
        growth.restore(listOf(PetGrowthState("corgi", PetStage.BABY, startedAt = 0L)))
        val first = economy.getGrowthProgress(PetType.CORGI)
        assertFalse(first.timeReached)
        assertEquals(0, first.daysTogether)
        assertEquals(7, first.daysRemaining)
        assertEquals(wall, growth.startedAt(PetType.CORGI))
        wall += GrowthRules.REQUIRED_AGE_MS
        val weekLater = economy.getGrowthProgress(PetType.CORGI)
        assertTrue(weekLater.timeReached)
        assertEquals(7, weekLater.daysTogether)
        assertEquals(0, weekLater.daysRemaining)
    }

    @Test fun backupSnapshotCarriesGrowthAndLegacyRestoreClearsIt(): Unit = runBlocking {
        companions.ensureHome(PetType.CORGI)
        companions.adopt(PetType.CORGI, "Corgi")
        growth.recordBasicCare(PetType.CORGI, CareSceneAction.FEED)
        growth.recordBasicCare(PetType.CORGI, CareSceneAction.PET)
        database.petBondDao().upsert(PetBondEntity("corgi", bondPoints = 35))
        val manager = ProgressBackupManager(isolated, database)
        val backup = manager.snapshot()
        assertEquals(1, backup.growth?.size)
        assertEquals(PetStage.BABY, backup.growth?.single()?.stage)
        assertEquals(5, backup.growth?.single()?.careMask)
        val startedAt: Long = growth.startedAt(PetType.CORGI)
        assertTrue(startedAt > 0L)

        growth.clear()
        assertFalse(growth.hasRecord(PetType.CORGI))
        manager.restore(backup)
        assertEquals(PetStage.BABY, growth.stageOf(PetType.CORGI))
        assertEquals(5, growth.careMask(PetType.CORGI))
        assertEquals(startedAt, growth.startedAt(PetType.CORGI))
        assertEquals("Corgi", database.companionDao().getHome("corgi")?.nickname)

        // Old backups without growth must restore deterministically to ADULT.
        manager.restore(backup.copy(growth = null))
        assertEquals(PetStage.ADULT, growth.stageOf(PetType.CORGI))
        assertFalse(growth.hasRecord(PetType.CORGI))
    }

    @Test fun snapshotAndRestorePreserveStageAndCareMask() {
        growth.beginBaby(PetType.CORGI, now = 100L)
        growth.recordBasicCare(PetType.CORGI, CareSceneAction.FEED)
        growth.recordBasicCare(PetType.CORGI, CareSceneAction.PET)
        val snapshot = growth.snapshot()
        assertEquals(1, snapshot.size)
        assertEquals(PetStage.BABY, snapshot.single().stage)
        assertEquals(5, snapshot.single().careMask)
        assertEquals(100L, snapshot.single().startedAt)

        growth.clear()
        assertEquals(PetStage.ADULT, growth.stageOf(PetType.CORGI))
        assertTrue(growth.snapshot().isEmpty())

        growth.restore(snapshot)
        assertEquals(PetStage.BABY, growth.stageOf(PetType.CORGI))
        assertEquals(5, growth.careMask(PetType.CORGI))

        assertTrue(growth.completeEvolution(PetType.CORGI, now = 200L))
        val evolved = growth.snapshot().single()
        assertEquals(PetStage.ADULT, evolved.stage)
        assertEquals(200L, evolved.evolvedAt)
        assertEquals(5, evolved.careMask)

        growth.restore(null)
        assertEquals(PetStage.ADULT, growth.stageOf(PetType.CORGI))
        assertFalse(growth.hasRecord(PetType.CORGI))
    }
}
