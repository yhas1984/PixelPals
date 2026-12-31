package com.pixelpals.app.data.backup

import com.pixelpals.app.data.catalog.CosmeticEquipment
import com.pixelpals.app.data.catalog.CosmeticEffect
import com.pixelpals.app.data.prefs.CosmeticPreferences
import android.content.Context
import androidx.room.withTransaction
import com.pixelpals.app.PetService
import com.pixelpals.app.core.care.PetCondition
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.core.visuals.WardrobeIndex
import kotlinx.coroutines.Dispatchers
import com.pixelpals.app.data.prefs.PetGrowthStore
import com.pixelpals.app.data.catalog.CosmeticCatalog
import com.pixelpals.app.data.prefs.SelectedPetStore
import com.pixelpals.app.data.repository.PetProgress
import com.pixelpals.app.data.repository.PixelPalsRepository
import com.pixelpals.app.database.AppDatabase
import com.pixelpals.app.database.CompanionHomeEntity
import com.pixelpals.app.database.CompanionJournalEntity
import com.pixelpals.app.database.DailyTaskStateEntity
import com.pixelpals.app.database.DecorationInventoryEntity
import com.pixelpals.app.database.PetBondEntity
import com.pixelpals.app.database.PetStatusEntity
import com.pixelpals.app.database.TreasureCollectionStateEntity
import com.pixelpals.app.database.TreasureItem
import com.pixelpals.app.feature.home.CompanionPreferences
import com.pixelpals.app.feature.home.DecorationCatalog
import com.pixelpals.app.feature.home.HomeGrid
import com.pixelpals.app.feature.home.RoomTheme
import com.pixelpals.app.feature.home.RoomThemes
import com.pixelpals.app.feature.home.ExpeditionDestination
import com.pixelpals.app.feature.home.HomeEnvironment
import com.pixelpals.app.feature.treasure.TreasureBadge
import com.pixelpals.app.feature.treasure.TreasureCatalog
import com.pixelpals.app.status.PetMood
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/**
 * Reads and reconciles earned local progress for export/import.
 *
 * Coins, Play entitlements and coin-bought product entitlements are intentionally
 * never exported and never modified by a restore: they stay bound to the device.
 * Because the wallet is preserved, reward-gating state (daily tasks, treasures,
 * collection milestones and bond counters) is merged monotonically: importing an
 * older copy can never lower it, so rewards already collected cannot be farmed
 * again by re-importing a valid backup.
 */
class ProgressBackupManager internal constructor(
    private val context: Context,
    private val db: AppDatabase,
    private val themes: List<RoomTheme>,
) {
    constructor(context: Context, db: AppDatabase = AppDatabase.getDatabase(context)) :
        this(context, db, RoomThemes.catalogue)

    private val appContext: Context = context.applicationContext
    private val repository = PixelPalsRepository(appContext, db)
    private val cosmeticPrefs = CosmeticPreferences(appContext)

    suspend fun snapshot(): ProgressBackup = db.withTransaction {
        val progress = PetProgress(appContext)
        // Export must never emit more rows than the importer accepts (MAX_ROWS=5.000).
        val journal = db.companionDao().getAllJournal()
            .filter { isActivePetId(it.petId) }
            .forBackupExport()
        val dailyTasks = db.dailyTaskStateDao().getAll()
            .filter { isActivePetId(it.petId) }
            .sortedByDescending { it.completedAt }
            .take(MAX_EXPORT_DAILY_TASKS)
        val now = System.currentTimeMillis()
        ProgressBackup(
            exportedAt = now,
            emotions = CompanionPreferences(appContext).pendingEmotions(now),
            selectedPet = SelectedPetStore(appContext).load().name,
            homes = db.companionDao().getAllHomes().filter { isActivePetId(it.petId) },
            journal = journal,
            bonds = db.petBondDao().getAll()
                .filter { it.petId != ProgressBackup.WALLET_ID && isActivePetId(it.petId) }
                .map { it.copy(softCurrency = 0) },
            statuses = db.petStatusDao().getAll().filter { isActivePetId(it.petId) },
            dailyTasks = dailyTasks,
            treasures = db.treasureDao().getAllTreasuresSnapshot(),
            treasureCollection = db.treasureCollectionStateDao().getState()
                ?: TreasureCollectionStateEntity(),
            petProgress = PetProgressBackup(
                happinessPoints = progress.happinessPoints,
                totalActiveMinutes = progress.totalActiveMinutes,
                totalInteractions = progress.totalInteractions,
                rareEventsWitnessed = progress.rareEventsWitnessed,
            ),
            userName = CompanionPreferences(appContext).userName,
            equippedCosmetics = equippedCosmeticsSnapshot(),
            equippedLooks = equippedLooksSnapshot(),
            roomThemes = if (themes.isEmpty()) null else repository.roomThemes(themes).snapshot(),
            growth = PetGrowthStore(appContext).snapshot(),
        )
    }

    /**
     * Reconciles earned progress with [backup]. Reward-gating state is monotonic
     * (local or imported, whichever is ahead), so a valid older copy cannot be
     * replayed for coins. Runs under NonCancellable so rotation cannot leave the
     * DB and preferences half-restored.
     */
    suspend fun restore(backup: ProgressBackup): Unit = withContext(NonCancellable) {
        val appliedSelectedPet: PetType? = db.withTransaction {
            val localBonds: List<PetBondEntity> = db.petBondDao().getAll()
            val localDaily: List<DailyTaskStateEntity> = db.dailyTaskStateDao().getAll()
            val localTreasures: List<TreasureItem> = db.treasureDao().getAllTreasuresSnapshot()
            val localCollection: TreasureCollectionStateEntity? = db.treasureCollectionStateDao().getState()

            // Non-reward companion data is replaced as before.
            val localRooms = db.companionDao().getAllHomes().mapTo(hashSetOf()) { it.petId }
            db.companionDao().deleteExpedition()
            db.companionDao().deleteAllHomes()
            db.companionDao().deleteAllJournal()
            db.petStatusDao().deleteAll()

            // Bonds are merged monotonically per pet; local-only pets keep their counters.
            val mergedBonds: List<PetBondEntity> = mergeBonds(localBonds, backup.bonds)
            db.petBondDao().deleteAllExcept(ProgressBackup.WALLET_ID)
            mergedBonds.forEach { db.petBondDao().upsert(it.copy(softCurrency = 0)) }

            // Daily tasks: union by id, local rows win (already rewarded on this device).
            val mergedDaily: Map<String, DailyTaskStateEntity> = buildMap {
                backup.dailyTasks.forEach { put(it.id, sanitizeDailyTask(it)) }
                localDaily.forEach { put(it.id, it) }
            }
            mergedDaily.values.forEach { db.dailyTaskStateDao().upsert(it) }

            // Treasures: lifetime count never decreases; local inventory is preserved and
            // newly imported discoveries are added to it.
            val mergedTreasures: List<TreasureItem> = mergeTreasures(localTreasures, backup.treasures)
            mergedTreasures.forEach { db.treasureDao().insertTreasure(it) }
            val mergedCollection: TreasureCollectionStateEntity = mergeCollection(
                local = localCollection,
                imported = backup.treasureCollection,
                mergedTreasures = mergedTreasures,
            )
            db.treasureCollectionStateDao().upsert(mergedCollection)

            // Restore homes, recreating earned decorations (starters + expedition rewards)
            // and sanitizing references that no longer exist or are not owned.
            val journal: List<CompanionJournalEntity> = backup.journal.map { entry -> sanitizeJournal(entry) }
            val discoveredEmojis: Set<String> = mergedTreasures
                .filter { it.totalFound > 0 }
                .map { it.emoji }
                .toSet()
            // Inventory is shared. Restore every earned item before validating any home's favorites.
            backup.homes.forEach { home -> ensureEarnedDecorations(home.petId, journal, home.petId !in localRooms) }
            backup.homes.forEach { home ->
                db.companionDao().saveHome(sanitizeHome(home, discoveredEmojis))
            }
            journal.forEach { db.companionDao().remember(it) }
            backup.statuses.forEach { db.petStatusDao().upsert(sanitizeStatus(it)) }

            PetType.entries.firstOrNull { it.name == backup.selectedPet }
                ?.takeIf { repository.isPetUnlocked(it) }
        }

        if (appliedSelectedPet != null) SelectedPetStore(appContext).save(appliedSelectedPet)
        PetGrowthStore(appContext).restore(backup.growth)
        CompanionPreferences(appContext).restoreEmotions(backup.emotions, backup.exportedAt)

        backup.petProgress?.let { progress ->
            val current = PetProgress(appContext)
            PetProgress(appContext).restore(
                happinessPoints = maxOf(current.happinessPoints, progress.happinessPoints)
                    .coerceIn(0, ProgressBackupLimits.MAX_HAPPINESS_POINTS),
                totalActiveMinutes = maxOf(current.totalActiveMinutes, progress.totalActiveMinutes)
                    .coerceIn(0, ProgressBackupLimits.MAX_ACTIVE_MINUTES),
                totalInteractions = maxOf(current.totalInteractions, progress.totalInteractions)
                    .coerceIn(0, ProgressBackupLimits.MAX_TOTAL_INTERACTIONS),
                rareEventsWitnessed = maxOf(current.rareEventsWitnessed, progress.rareEventsWitnessed)
                    .coerceIn(0, ProgressBackupLimits.MAX_RARE_EVENTS),
            )
        }
        backup.userName?.trim()?.takeIf { it.isNotEmpty() }?.let { name ->
            CompanionPreferences(appContext).userName = name.truncateToCodePoints(ProgressBackupLimits.MAX_NICKNAME)
        }
        restoreEquippedCosmetics(backup.equippedCosmetics)
        restoreEquippedLooks(backup.equippedLooks)
        if (themes.isNotEmpty()) repository.roomThemes(themes).restore(backup.roomThemes)
        // The service must read the restored wardrobe and effects, including an explicit Original.
        PetService.syncAfterRestore(appContext, SelectedPetStore(appContext).load())
        CompanionPreferences(appContext).hasSeenIntroduction = true
    }

    private fun mergeBonds(local: List<PetBondEntity>, imported: List<PetBondEntity>): List<PetBondEntity> {
        val localById: Map<String, PetBondEntity> = local
            .filter { it.petId != ProgressBackup.WALLET_ID }
            .associate { it.petId to sanitizeBond(it) }
        val importedById: Map<String, PetBondEntity> = imported
            .filter { it.petId != ProgressBackup.WALLET_ID }
            .associate { it.petId to sanitizeBond(it) }
        return (localById.keys + importedById.keys).map { petId ->
            val localBond: PetBondEntity? = localById[petId]
            val importedBond: PetBondEntity? = importedById[petId]
            when {
                localBond == null -> requireNotNull(importedBond)
                importedBond == null -> localBond
                else -> sanitizeBond(PetBondEntity(
                    petId = petId,
                    bondPoints = maxOf(localBond.bondPoints, importedBond.bondPoints),
                    careStreakDays = maxOf(localBond.careStreakDays, importedBond.careStreakDays),
                    softCurrency = 0,
                    memoriesUnlocked = maxOf(localBond.memoriesUnlocked, importedBond.memoriesUnlocked),
                    firstSeenAt = earliestPositive(localBond.firstSeenAt, importedBond.firstSeenAt),
                    lastCheckInDay = maxOf(localBond.lastCheckInDay, importedBond.lastCheckInDay),
                    lastDailyCompletionDay = maxOf(localBond.lastDailyCompletionDay, importedBond.lastDailyCompletionDay),
                    lastTreasureInteractionMilestone = maxOf(
                        localBond.lastTreasureInteractionMilestone,
                        importedBond.lastTreasureInteractionMilestone,
                    ),
                    lastTreasureActiveMilestone = maxOf(
                        localBond.lastTreasureActiveMilestone,
                        importedBond.lastTreasureActiveMilestone,
                    ),
                    activeMinutes = maxOf(localBond.activeMinutes, importedBond.activeMinutes),
                    illnessRecoveries = maxOf(localBond.illnessRecoveries, importedBond.illnessRecoveries),
                    lastTreasureGiftDay = maxOf(localBond.lastTreasureGiftDay, importedBond.lastTreasureGiftDay),
                    treasuresGifted = maxOf(localBond.treasuresGifted, importedBond.treasuresGifted),
                    favoriteTreasuresGifted = maxOf(
                        localBond.favoriteTreasuresGifted,
                        importedBond.favoriteTreasuresGifted,
                    ),
                ))
            }
        }
    }

    private fun mergeTreasures(local: List<TreasureItem>, imported: List<TreasureItem>): List<TreasureItem> {
        val localByEmoji: Map<String, TreasureItem> = local
            .filter { TreasureCatalog.getByEmoji(it.emoji) != null }
            .associate { it.emoji to sanitizeTreasure(it) }
        val importedByEmoji: Map<String, TreasureItem> = imported
            .filter { TreasureCatalog.getByEmoji(it.emoji) != null }
            .associate { it.emoji to sanitizeTreasure(it) }
        return (localByEmoji.keys + importedByEmoji.keys).map { emoji ->
            val localItem: TreasureItem? = localByEmoji[emoji]
            val importedItem: TreasureItem? = importedByEmoji[emoji]
            when {
                localItem == null -> requireNotNull(importedItem)
                importedItem == null -> localItem
                else -> {
                    val newlyImported: Int = (importedItem.totalFound - localItem.totalFound).coerceAtLeast(0)
                    sanitizeTreasure(TreasureItem(
                        emoji = emoji,
                        count = localItem.count + newlyImported,
                        firstFoundAt = earliestPositive(localItem.firstFoundAt, importedItem.firstFoundAt),
                        lastFoundAt = maxOf(localItem.lastFoundAt, importedItem.lastFoundAt),
                        totalFound = maxOf(localItem.totalFound, importedItem.totalFound),
                    ))
                }
            }
        }
    }

    private fun mergeCollection(
        local: TreasureCollectionStateEntity?,
        imported: TreasureCollectionStateEntity,
        mergedTreasures: List<TreasureItem>,
    ): TreasureCollectionStateEntity {
        val localState: TreasureCollectionStateEntity = local?.let { state -> sanitizeCollection(state) }
            ?: TreasureCollectionStateEntity()
        val importedState: TreasureCollectionStateEntity = sanitizeCollection(imported)
        val discovered: Int = TreasureCatalog.all.count { definition ->
            mergedTreasures.any { item -> item.emoji == definition.emoji && item.totalFound > 0 }
        }
        val reached: Int = TreasureBadge.getForProgress(discovered).milestone
        val highest: Int = TreasureBadge.entries.maxOf { it.milestone }
        val merged: TreasureCollectionStateEntity = TreasureCollectionStateEntity(
            id = TreasureCollectionStateEntity.SINGLETON_ID,
            lastRewardedMilestone = maxOf(
                localState.lastRewardedMilestone,
                importedState.lastRewardedMilestone,
                reached,
            ).coerceAtMost(highest),
            completedAt = when {
                localState.completedAt > 0L -> localState.completedAt
                importedState.completedAt > 0L -> importedState.completedAt
                else -> 0L
            },
            finalCollectorPetId = when {
                localState.finalCollectorPetId.isNotBlank() -> localState.finalCollectorPetId
                importedState.finalCollectorPetId.isNotBlank() -> importedState.finalCollectorPetId
                else -> ""
            },
        )
        return TreasureCollectionRestore.normalize(merged, mergedTreasures)
    }

    private suspend fun ensureEarnedDecorations(petId: String, journal: List<CompanionJournalEntity>, newRoom: Boolean) {
        val dao = db.companionDao()
        val visitedDestinations: Set<String> = journal
            .filter { it.petId == petId && it.kind == "expedition" }
            .map { it.detail }
            .toSet()
        val earned = DecorationCatalog.starters + DecorationCatalog.all.filter { item ->
            item.expedition != null && item.expedition in visitedDestinations
        }
        earned.forEach { item -> dao.own(DecorationInventoryEntity(item.id, System.currentTimeMillis())) }
        // An existing home may be intentionally empty. Backups never own the local layout.
        if (newRoom && dao.getPlacements(petId).isEmpty()) {
            HomeGrid.starters(petId).forEach { dao.place(it) }
        }
    }

    private suspend fun sanitizeHome(home: CompanionHomeEntity, discoveredEmojis: Set<String>): CompanionHomeEntity {
        val ownedIds: Set<String> = db.companionDao().getAllInventory().map { it.decorationId }.toSet()
        fun validObject(id: String): String = id.takeIf { candidate ->
            candidate in ownedIds && DecorationCatalog.find(candidate)?.action != null
        }.orEmpty()
        val favorite: String = validObject(home.favoriteObject).ifBlank {
            validObject(DEFAULT_FAVORITE_OBJECT)
        }
        val desktop = home.desktopObject.takeIf { it in ownedIds && DecorationCatalog.desktop(it) != null }.orEmpty()
        val selectedTreasure: String? = home.selectedTreasureId?.let { id ->
            when {
                id.isEmpty() -> ""
                else -> {
                    val emoji: String? = TreasureCatalog.getById(id)?.emoji
                    if (emoji != null && emoji in discoveredEmojis) id else null
                }
            }
        }
        return home.copy(
            nickname = home.nickname.truncateToCodePoints(ProgressBackupLimits.MAX_NICKNAME),
            environment = HomeEnvironment.entries.firstOrNull { it.name == home.environment }?.name
                ?: HomeEnvironment.COZY.name,
            adoptedAt = sanitizeTimestamp(home.adoptedAt),
            feedCount = home.feedCount.coerceIn(0, ProgressBackupLimits.MAX_HOME_ACTION_COUNT),
            playCount = home.playCount.coerceIn(0, ProgressBackupLimits.MAX_HOME_ACTION_COUNT),
            touchCount = home.touchCount.coerceIn(0, ProgressBackupLimits.MAX_HOME_ACTION_COUNT),
            lastLearnedAt = sanitizeTimestamp(home.lastLearnedAt),
            favoriteObject = favorite,
            desktopObject = desktop,
            selectedTreasureId = selectedTreasure,
        )
    }

    private fun sanitizeBond(bond: PetBondEntity): PetBondEntity {
        val gifts: Int = bond.treasuresGifted.coerceIn(0, ProgressBackupLimits.MAX_TREASURES_GIFTED)
        return bond.copy(
            bondPoints = bond.bondPoints.coerceIn(0, ProgressBackupLimits.MAX_BOND_POINTS),
            careStreakDays = bond.careStreakDays.coerceIn(0, ProgressBackupLimits.MAX_CARE_STREAK_DAYS),
            softCurrency = 0,
            memoriesUnlocked = bond.memoriesUnlocked.coerceIn(0, ProgressBackupLimits.MAX_MEMORIES),
            firstSeenAt = sanitizeTimestamp(bond.firstSeenAt),
            lastCheckInDay = sanitizeDayKey(bond.lastCheckInDay),
            lastDailyCompletionDay = sanitizeDayKey(bond.lastDailyCompletionDay),
            lastTreasureInteractionMilestone = bond.lastTreasureInteractionMilestone
                .coerceIn(0, ProgressBackupLimits.MAX_TREASURE_INTERACTION_MILESTONE),
            lastTreasureActiveMilestone = bond.lastTreasureActiveMilestone
                .coerceIn(0, ProgressBackupLimits.MAX_TREASURE_ACTIVE_MILESTONE),
            activeMinutes = bond.activeMinutes.coerceIn(0, ProgressBackupLimits.MAX_ACTIVE_MINUTES),
            illnessRecoveries = bond.illnessRecoveries.coerceIn(0, ProgressBackupLimits.MAX_ILLNESS_RECOVERIES),
            lastTreasureGiftDay = sanitizeDayKey(bond.lastTreasureGiftDay),
            treasuresGifted = gifts,
            favoriteTreasuresGifted = bond.favoriteTreasuresGifted.coerceIn(0, gifts),
        )
    }

    private fun sanitizeTreasure(item: TreasureItem): TreasureItem {
        val total: Int = item.totalFound.coerceIn(0, ProgressBackupLimits.MAX_TREASURES_TOTAL_FOUND)
        return item.copy(
            count = item.count.coerceIn(0, total),
            firstFoundAt = sanitizeTimestamp(item.firstFoundAt),
            lastFoundAt = sanitizeTimestamp(item.lastFoundAt),
            totalFound = total,
        )
    }

    private fun sanitizeCollection(state: TreasureCollectionStateEntity): TreasureCollectionStateEntity {
        val highest: Int = TreasureBadge.entries.maxOf { it.milestone }
        return state.copy(
            id = TreasureCollectionStateEntity.SINGLETON_ID,
            lastRewardedMilestone = state.lastRewardedMilestone.coerceIn(0, highest),
            completedAt = sanitizeTimestamp(state.completedAt),
            finalCollectorPetId = state.finalCollectorPetId.takeIf { id ->
                id.isNotEmpty() && PetType.entries.any { it.name.lowercase() == id }
            }.orEmpty(),
        )
    }

    private fun sanitizeStatus(status: PetStatusEntity): PetStatusEntity = status.copy(
        health = status.health.coerceIn(0, 100),
        energy = status.energy.coerceIn(0, 100),
        satiety = status.satiety.coerceIn(0, 100),
        hygiene = status.hygiene.coerceIn(0, 100),
        mood = PetMood.entries.firstOrNull { it.name == status.mood }?.name ?: PetMood.HAPPY.name,
        lastUpdatedAt = sanitizeTimestamp(status.lastUpdatedAt),
        lastInteractionAt = sanitizeTimestamp(status.lastInteractionAt),
        condition = PetCondition.entries.firstOrNull { it.name == status.condition }?.name
            ?: PetCondition.HEALTHY.name,
        conditionStartedAt = sanitizeTimestamp(status.conditionStartedAt),
        criticalNeedsStartedAt = sanitizeTimestamp(status.criticalNeedsStartedAt),
        recoveryProgress = status.recoveryProgress.coerceIn(0, 100),
        lastCareAt = sanitizeTimestamp(status.lastCareAt),
        lastMedicineAt = sanitizeTimestamp(status.lastMedicineAt),
    )

    private fun sanitizeDailyTask(task: DailyTaskStateEntity): DailyTaskStateEntity = task.copy(
        completedAt = sanitizeTimestamp(task.completedAt),
        rewardCoins = task.rewardCoins.coerceIn(0, ProgressBackupLimits.MAX_DAILY_TASK_REWARD_COINS),
    )

    private fun sanitizeJournal(entry: CompanionJournalEntity): CompanionJournalEntity = entry.copy(
        kind = entry.kind.truncateToCodePoints(ProgressBackupLimits.MAX_TEXT),
        detail = entry.detail.truncateToCodePoints(ProgressBackupLimits.MAX_TEXT),
        occurredAt = sanitizeTimestamp(entry.occurredAt),
    )

    private fun sanitizeTimestamp(value: Long): Long =
        value.coerceIn(0L, ProgressBackupLimits.MAX_TIMESTAMP_MS)

    private fun sanitizeDayKey(raw: String): String =
        raw.takeIf { value -> value.isEmpty() || runCatching { java.time.LocalDate.parse(value) }.isSuccess }.orEmpty()

    private fun earliestPositive(first: Long, second: Long): Long = when {
        first > 0L && second > 0L -> minOf(first, second)
        first > 0L -> first
        second > 0L -> second
        else -> 0L
    }

    private suspend fun equippedLooksSnapshot(): List<EquippedLookBackup> {
        val owned = repository.ownedProductIds()
        return PetType.entries.mapNotNull { pet ->
            if (PetLook.allFor(pet).none { it.product in owned }) return@mapNotNull null
            val saved = PetLook.savedFor(pet)
            if (saved != null && saved.product !in owned) return@mapNotNull null
            EquippedLookBackup(pet.name.lowercase(), saved?.product ?: WardrobeIndex.ORIGINAL)
        }
    }

    private suspend fun restoreEquippedLooks(rows: List<EquippedLookBackup>?) {
        if (rows.isNullOrEmpty()) return
        val owned = repository.ownedProductIds()
        withContext(Dispatchers.IO) {
            for (row in rows) {
                val pet = PetType.entries.find { it.name.lowercase() == row.petId } ?: continue
                val local = PetLook.savedFor(pet)
                val target = PetLook.catalogue.restore(pet, row.productId, local) { it.product in owned }
                if (target == local) continue
                if (target != null) {
                    if (target.prepare(appContext.assets)) target.saveSelection(appContext, true)
                } else {
                    local?.saveSelection(appContext, false)
                }
            }
        }
    }

    private fun equippedCosmeticsSnapshot(): List<EquippedCosmeticBackup> =
        PetType.entries.mapNotNull { pet ->
            val petId = pet.name.lowercase()
            val selection = cosmeticPrefs.read(petId)
            val primary = selection.animated ?: selection.tint ?: selection.touch ?: selection.trail ?: return@mapNotNull null
            EquippedCosmeticBackup(petId, primary.id, selection.tint?.id?.takeIf { it != primary.id },
                selection.touch?.id?.takeIf { it != primary.id }, selection.trail?.id?.takeIf { it != primary.id })
        }.sortedBy { it.petId }

    private suspend fun restoreEquippedCosmetics(entries: List<EquippedCosmeticBackup>?) {
        if (entries == null) return // v1 predates the cosmetic selection.
        val restored = entries.associate { entry ->
            var selection = CosmeticEquipment()
            val primary = CosmeticCatalog.findById(appContext, entry.cosmeticId)
            val tint = entry.tintId?.let { CosmeticCatalog.findById(appContext, it) }
            if (primary != null && repository.isCosmeticOwned(primary.productId)) selection = selection.equip(primary)
            if (tint?.effect is CosmeticEffect.TintEffect && selection.tint == null &&
                repository.isCosmeticOwned(tint.productId)) selection = selection.equip(tint)
            val touch = entry.touchId?.let { CosmeticCatalog.findById(appContext, it) }
            val trail = entry.trailId?.let { CosmeticCatalog.findById(appContext, it) }
            if (touch?.effect is CosmeticEffect.TouchEffect && selection.touch == null &&
                repository.isCosmeticOwned(touch.productId)) selection = selection.equip(touch)
            if (trail?.effect is CosmeticEffect.TrailEffect && selection.trail == null &&
                repository.isCosmeticOwned(trail.productId)) selection = selection.equip(trail)
            entry.petId to selection
        }
        cosmeticPrefs.restore(restored)
    }

    private companion object {
        const val MAX_EXPORT_DAILY_TASKS: Int = 4_500
        const val DEFAULT_FAVORITE_OBJECT: String = "ball"
    }

    private fun isActivePetId(petId: String): Boolean =
        PetType.entries.any { it.name.lowercase() == petId }
}

private const val MAX_EXPORT_JOURNAL: Int = 2_000

/** Keep proof of expedition unlocks even when newer care events fill the entire journal. */
internal fun List<CompanionJournalEntity>.forBackupExport(): List<CompanionJournalEntity> {
    val newest = sortedByDescending { it.occurredAt }
    if (size <= MAX_EXPORT_JOURNAL) return newest
    val selectedIds = newest.asSequence()
        .filter { it.kind == "expedition" && ExpeditionDestination.find(it.detail) != null }
        .distinctBy { it.petId to it.detail }
        .take(MAX_EXPORT_JOURNAL)
        .mapTo(mutableSetOf()) { it.id }
    for (entry in newest) {
        if (selectedIds.size == MAX_EXPORT_JOURNAL) break
        selectedIds.add(entry.id)
    }
    return newest.filter { it.id in selectedIds }
}
