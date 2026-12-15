package com.pixelpals.app.data.backup

import android.content.Context
import androidx.room.withTransaction
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.data.catalog.CosmeticCatalog
import com.pixelpals.app.data.prefs.SelectedPetStore
import com.pixelpals.app.data.repository.PetProgress
import com.pixelpals.app.data.repository.PixelPalsRepository
import com.pixelpals.app.database.AppDatabase
import com.pixelpals.app.database.TreasureCollectionStateEntity
import com.pixelpals.app.feature.home.CompanionPreferences

/**
 * Reads and replaces earned local progress for export/import.
 *
 * Coins, Play entitlements and coin-bought product entitlements are intentionally
 * never exported and never modified by a restore: they stay bound to the device.
 */
class ProgressBackupManager(
    private val context: Context,
    private val db: AppDatabase = AppDatabase.getDatabase(context),
) {
    private val appContext: Context = context.applicationContext
    private val repository = PixelPalsRepository(appContext, db)
    private val cosmeticPrefs = appContext.getSharedPreferences("pixelpals_cosmetics", Context.MODE_PRIVATE)

    suspend fun snapshot(): ProgressBackup = db.withTransaction {
        val progress = PetProgress(appContext)
        ProgressBackup(
            exportedAt = System.currentTimeMillis(),
            selectedPet = SelectedPetStore(appContext).load().name,
            homes = db.companionDao().getAllHomes(),
            journal = db.companionDao().getAllJournal(),
            bonds = db.petBondDao().getAll()
                .filter { it.petId != ProgressBackup.WALLET_ID }
                .map { it.copy(softCurrency = 0) },
            statuses = db.petStatusDao().getAll(),
            dailyTasks = db.dailyTaskStateDao().getAll(),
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
        )
    }

    /** Replaces earned progress with [backup] atomically. Caller confirms with the user first. */
    suspend fun restore(backup: ProgressBackup) {
        db.withTransaction {
            db.companionDao().deleteExpedition()
            db.companionDao().deleteAllHomes()
            db.companionDao().deleteAllJournal()
            // Keep the wallet balance: coins are device-local and never part of a backup.
            db.petBondDao().deleteAllExcept(ProgressBackup.WALLET_ID)
            db.petStatusDao().deleteAll()
            db.dailyTaskStateDao().deleteAll()
            db.treasureDao().deleteAll()
            db.treasureCollectionStateDao().deleteAll()
            backup.homes.forEach { db.companionDao().saveHome(it) }
            backup.journal.forEach { db.companionDao().remember(it) }
            backup.bonds
                .filter { it.petId != ProgressBackup.WALLET_ID }
                .forEach { db.petBondDao().upsert(it.copy(softCurrency = 0)) }
            backup.statuses.forEach { db.petStatusDao().upsert(it) }
            backup.dailyTasks.forEach { db.dailyTaskStateDao().upsert(it) }
            backup.treasures.forEach { db.treasureDao().insertTreasure(it) }
            db.treasureCollectionStateDao().upsert(
                TreasureCollectionRestore.normalize(backup.treasureCollection, backup.treasures)
            )
        }
        restoreSelectedPet(backup.selectedPet)
        backup.petProgress?.let { progress ->
            PetProgress(appContext).restore(
                happinessPoints = progress.happinessPoints,
                totalActiveMinutes = progress.totalActiveMinutes,
                totalInteractions = progress.totalInteractions,
                rareEventsWitnessed = progress.rareEventsWitnessed,
            )
        }
        backup.userName?.let { CompanionPreferences(appContext).userName = it }
        restoreEquippedCosmetics(backup.equippedCosmetics)
        CompanionPreferences(appContext).hasSeenIntroduction = true
    }

    private suspend fun restoreSelectedPet(selectedPetName: String) {
        val petType = PetType.entries.firstOrNull { it.name == selectedPetName } ?: return
        if (!repository.isPetUnlocked(petType)) return
        SelectedPetStore(appContext).save(petType)
    }

    private fun equippedCosmeticsSnapshot(): List<EquippedCosmeticBackup> =
        cosmeticPrefs.all.mapNotNull { (petId, value) ->
            val cosmeticId = value as? String ?: return@mapNotNull null
            if (petId.length > 500 || cosmeticId.isBlank() || cosmeticId.length > 500) return@mapNotNull null
            if (PetType.entries.none { it.name.lowercase() == petId }) return@mapNotNull null
            EquippedCosmeticBackup(petId, cosmeticId)
        }.sortedBy { it.petId }

    private suspend fun restoreEquippedCosmetics(entries: List<EquippedCosmeticBackup>?) {
        // v1 files have no cosmetic data: leave the device's equipped choices untouched.
        if (entries == null) return
        val editor = cosmeticPrefs.edit().clear()
        entries.forEach { entry ->
            val cosmetic = CosmeticCatalog.findById(appContext, entry.cosmeticId) ?: return@forEach
            if (repository.isCosmeticOwned(cosmetic.productId)) {
                editor.putString(entry.petId, entry.cosmeticId)
            }
        }
        editor.apply()
    }
}
