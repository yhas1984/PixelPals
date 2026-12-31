package com.pixelpals.app.feature.home

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import androidx.room.withTransaction
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.BabyPackGuard
import com.pixelpals.app.core.stage.GrowthFeature
import com.pixelpals.app.core.stage.GrowthRules
import com.pixelpals.app.data.prefs.PetGrowthStore
import com.pixelpals.app.data.repository.CoinSpendResult
import com.pixelpals.app.data.repository.PixelPalsRepository
import com.pixelpals.app.database.*
import com.pixelpals.app.feature.treasure.TreasureCatalog
import java.util.UUID

/** What an expedition brought home, so the UI can explain every gain. */
data class ExpeditionReward(
    val treasureEmoji: String,
    val isNewTreasure: Boolean,
    val coinsGained: Int,
    val bondGained: Int,
    val decorationIds: List<String>,
)

class CompanionRepository(
    context: Context,
    private val db: AppDatabase = AppDatabase.getDatabase(context),
    private val economy: PixelPalsRepository = PixelPalsRepository(context, db),
    private val wallTime: () -> Long = System::currentTimeMillis,
    private val uptime: () -> Long = SystemClock::elapsedRealtime,
    private val boot: () -> Int = { Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, 0) },
    private val onStageChanged: (PetType) -> Unit = {},
) {
    val dao: CompanionDao = db.companionDao()
    internal fun sharedMoments(pet: PetType): kotlinx.coroutines.flow.Flow<List<CompanionJournalEntity>> =
        dao.observeSharedMoments(pet.name.lowercase())
    private val selection = com.pixelpals.app.data.prefs.SelectedPetStore(context)
    private val appContext: Context = context.applicationContext
    private val growthStore: PetGrowthStore = PetGrowthStore(appContext)

    suspend fun ensureHome(pet: PetType): CompanionHomeEntity = db.withTransaction {
        val id: String = pet.name.lowercase()
        dao.getHome(id)?.let { return@withTransaction it }
        val home: CompanionHomeEntity = CompanionHomeEntity(id)
        dao.saveHome(home)
        DecorationCatalog.starters.forEach { item ->
            dao.own(DecorationInventoryEntity(item.id, wallTime()))
        }
        // Local placements may outlive a restored profile. Leave that layout untouched.
        if (dao.getPlacements(id).isEmpty()) HomeGrid.starters(id).forEach { dao.place(it) }
        home
    }

    /**
     * A first adoption starts a pet as BABY only when its full pack exists, the
     * growth feature is enabled, and the pet has no prior progress of any kind.
     * Renames and already-adopted homes never pass the first-adoption guard, so
     * updates keep existing pets ADULT. Absent growth record = ADULT.
     */
    private suspend fun startFreshGrowthIfEligible(pet: PetType, petId: String): Boolean {
        if (!GrowthFeature.enabled || !GrowthRules.supports(pet) || growthStore.hasRecord(pet)) return false
        if (!BabyPackGuard.isComplete(appContext.assets, pet)) return false
        val bond: PetBondEntity? = db.petBondDao().getByPetId(petId)
        // firstSeenAt may be stamped merely by rendering the onboarding/Home preview
        // before the first adoption. Only real bond/care progress proves an older pet.
        if (bond != null && (bond.bondPoints > 0 || bond.careStreakDays > 0 || bond.activeMinutes > 0 ||
                bond.memoriesUnlocked > 0)) return false
        if (dao.getAllJournal().any { it.petId == petId }) return false
        if (db.dailyTaskStateDao().getAll().any { it.petId == petId }) return false
        return growthStore.beginBaby(pet, wallTime())
    }

    /**
     * Selects the souvenir displayed in this pet's home. A null value enables the
     * compatibility fallback (the first discovered item); an empty value hides it.
     */
    suspend fun selectTreasure(pet: PetType, treasureId: String?): Boolean = db.withTransaction {
        if (treasureId != null && treasureId.isNotEmpty()) {
            val definition = TreasureCatalog.getById(treasureId) ?: return@withTransaction false
            val treasure = db.treasureDao().getTreasure(definition.emoji)
            if ((treasure?.totalFound ?: 0) <= 0) return@withTransaction false
        }
        val home = ensureHome(pet)
        dao.saveHome(home.copy(selectedTreasureId = treasureId))
        true
    }

    suspend fun adopt(pet: PetType, name: String) {
        val nickname: String = name.trim().take(24)
        require(nickname.isNotEmpty())
        val stageChanged = db.withTransaction {
            val home = ensureHome(pet)
            val now = wallTime()
            dao.saveHome(home.copy(nickname = nickname, adoptedAt = home.adoptedAt.takeIf { it > 0 } ?: now))
            val started = home.adoptedAt <= 0L && startFreshGrowthIfEligible(pet, home.petId)
            dao.remember(CompanionJournalEntity("adopt:${home.petId}", home.petId, "adopt", "", now))
            started
        }
        if (stageChanged) onStageChanged(pet)
    }

    suspend fun setEnvironment(pet: PetType, environment: HomeEnvironment): Unit = db.withTransaction {
        dao.saveHome(ensureHome(pet).copy(environment = environment.name))
    }

    suspend fun place(pet: PetType, id: String, column: Int, row: Int): Boolean = db.withTransaction {
        if (!HomeGrid.isValid(column, row) || DecorationCatalog.find(id) == null || dao.getOwned(id) == null) return@withTransaction false
        val petId: String = pet.name.lowercase()
        if (dao.getPlacements(petId).any { it.decorationId != id && it.column == column && it.row == row }) return@withTransaction false
        dao.place(HomeDecorationEntity(petId, id, column, row))
        true
    }

    /** Recheck the chosen occupant and the incoming item inside the placement transaction. */
    internal suspend fun replaceInFullRoom(
        pet: PetType,
        incoming: String,
        expected: HomeDecorationEntity,
    ): Boolean = db.withTransaction {
        val petId = pet.name.lowercase()
        if (expected.petId != petId || DecorationCatalog.find(incoming) == null ||
            DecorationCatalog.find(expected.decorationId) == null ||
            dao.getOwned(incoming) == null || dao.getOwned(expected.decorationId) == null) {
            return@withTransaction false
        }
        val current = dao.getPlacements(petId)
        if (!HomeGrid.full(current) || expected !in current || current.any { it.decorationId == incoming }) {
            return@withTransaction false
        }
        dao.store(petId, expected.decorationId)
        dao.place(expected.copy(decorationId = incoming))
        true
    }

    suspend fun store(pet: PetType, id: String): Unit = dao.store(pet.name.lowercase(), id)

    /** A dialog opened before a change in Home cannot undo that newer selection. */
    suspend fun changeDesktopObject(pet: PetType, expected: String, next: String): Boolean = db.withTransaction {
        if (ensureHome(pet).desktopObject != expected) return@withTransaction false
        if (next.isEmpty()) {
            removeDesktopObject(pet)
            true
        } else chooseObject(pet, next, forDesktop = true)
    }

    suspend fun removeDesktopObject(pet: PetType): Unit = db.withTransaction {
        dao.saveHome(ensureHome(pet).copy(desktopObject = ""))
    }

    suspend fun chooseObject(pet: PetType, id: String, forDesktop: Boolean): Boolean = db.withTransaction {
        val item: Decoration = DecorationCatalog.find(id) ?: return@withTransaction false
        val supported: Boolean = if (forDesktop) item.use.desktop else item.action != null
        if (dao.getOwned(id) == null || !supported) return@withTransaction false
        val home: CompanionHomeEntity = ensureHome(pet)
        dao.saveHome(if (forDesktop) home.copy(desktopObject = id) else home.copy(favoriteObject = id))
        true
    }

    suspend fun recordObjectUse(pet: PetType, id: String): Unit = db.withTransaction {
        if (dao.getOwned(id) == null || DecorationCatalog.find(id)?.action == null) return@withTransaction
        val home = ensureHome(pet)
        val now = wallTime()
        dao.remember(CompanionJournalEntity("object:${home.petId}:${now / 30_000}", home.petId, "object", id, now))
        dao.learnedFavorite(home.petId)?.takeIf {
            DecorationCatalog.find(it)?.action != null && dao.getOwned(it) != null
        }?.let { dao.saveHome(home.copy(favoriteObject = it)) }
    }

    suspend fun purchase(id: String): CoinSpendResult = economy.purchaseDecorationWithCoins(id)

    suspend fun startExpedition(pet: PetType, destination: ExpeditionDestination): Boolean = db.withTransaction {
        if (dao.getExpedition() != null) return@withTransaction false
        if (economy.getCatalog(PetType.CORGI).none { it.petType == pet && it.state != com.pixelpals.app.data.catalog.CatalogItemState.LOCKED }) return@withTransaction false
        economy.getStatusSnapshot(pet)
        val now: Long = wallTime()
        dao.saveExpedition(CompanionExpeditionEntity(requestId = UUID.randomUUID().toString(),
            petId = pet.name.lowercase(), destination = destination.id, startedAt = now,
            lastWallTime = now, lastUptime = uptime(), bootCount = boot()))
        val saved: CompanionExpeditionEntity = requireNotNull(dao.getExpedition())
        dao.saveExpedition(saved.copy(resumeDesktop = selection.isPetEnabled() && selection.load() == pet))
        true
    }

    suspend fun refreshExpedition(): Unit = db.withTransaction {
        val expedition: CompanionExpeditionEntity = dao.getExpedition() ?: return@withTransaction
        val destination: ExpeditionDestination = ExpeditionDestination.find(expedition.destination) ?: return@withTransaction
        val now: Long = wallTime()
        val ticks: Long = uptime()
        val bootCount: Int = boot()
        val elapsed: Long = ExpeditionClock.advance(expedition.elapsedMs, destination.durationMs - expedition.elapsedMs,
            now - expedition.lastWallTime, ticks - expedition.lastUptime, bootCount == expedition.bootCount)
        if (elapsed == expedition.elapsedMs && expedition.bootCount == bootCount) return@withTransaction
        dao.saveExpedition(expedition.copy(elapsedMs = elapsed, lastWallTime = now, lastUptime = ticks, bootCount = bootCount))
    }

    suspend fun finishExpedition(requestId: String, cancel: Boolean = false): Boolean =
        finishExpeditionWithReward(requestId, cancel) != null || cancel && lastFinishSucceeded

    private var lastFinishSucceeded: Boolean = false

    /** Same as [finishExpedition] but returns the loot (null on cancel/failure). */
    suspend fun finishExpeditionWithReward(
        requestId: String,
        cancel: Boolean = false,
    ): ExpeditionReward? {
        lastFinishSucceeded = false
        val reward: ExpeditionReward? = finishExpeditionInternal(requestId, cancel)
        return reward
    }

    private suspend fun finishExpeditionInternal(
        requestId: String,
        cancel: Boolean,
    ): ExpeditionReward? = db.withTransaction {
        refreshExpedition()
        val expedition: CompanionExpeditionEntity = dao.getExpedition() ?: return@withTransaction null
        if (expedition.requestId != requestId) return@withTransaction null
        val destination: ExpeditionDestination? = ExpeditionDestination.find(expedition.destination)
        if (!cancel && (destination == null || PetType.entries.none { it.name.lowercase() == expedition.petId } ||
                expedition.elapsedMs < destination.durationMs)) return@withTransaction null
        val now: Long = wallTime()
        // Shift illness timers as well as needs, so travel never counts as neglect.
        db.petStatusDao().getByPetId(expedition.petId)?.let { status ->
            val paused: Long = (now - status.lastUpdatedAt).coerceAtLeast(0)
            dao.clearExpedition(requestId)
            db.petStatusDao().upsert(status.copy(lastUpdatedAt = now,
                lastInteractionAt = if (status.lastInteractionAt > 0) status.lastInteractionAt + paused else 0,
                lastCareAt = if (status.lastCareAt > 0) status.lastCareAt + paused else 0,
                lastMedicineAt = if (status.lastMedicineAt > 0) status.lastMedicineAt + paused else 0,
                conditionStartedAt = if (status.conditionStartedAt > 0) status.conditionStartedAt + paused else 0,
                criticalNeedsStartedAt = if (status.criticalNeedsStartedAt > 0) status.criticalNeedsStartedAt + paused else 0))
        }
        var reward: ExpeditionReward? = null
        if (!cancel) {
            val knownDestination: ExpeditionDestination = requireNotNull(destination)
            val treasure = economy.grantExpeditionTreasure(
                expedition.petId,
                TreasureCatalog.all[knownDestination.treasureIndex].emoji,
            )
            val decorations = DecorationCatalog.all.filter { it.expedition == knownDestination.id }
            decorations.forEach { dao.own(DecorationInventoryEntity(it.id, now)) }
            dao.remember(CompanionJournalEntity("expedition:$requestId", expedition.petId, "expedition", knownDestination.id, now))
            reward = ExpeditionReward(
                treasureEmoji = treasure.emoji,
                isNewTreasure = treasure.isNewDiscovery,
                coinsGained = treasure.coinsGained,
                bondGained = treasure.bondGained,
                decorationIds = decorations.map { it.id },
            )
        }
        dao.clearExpedition(requestId)
        lastFinishSucceeded = true
        reward
    }
}
