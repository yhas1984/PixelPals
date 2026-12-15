package com.pixelpals.app.data.backup

import android.content.Context
import androidx.room.withTransaction
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.data.prefs.SelectedPetStore
import com.pixelpals.app.database.AppDatabase
import com.pixelpals.app.feature.home.CompanionPreferences

/** Reads and replaces local progress for export/import. Play entitlements and purchase records are untouched. */
class ProgressBackupManager(
    private val context: Context,
    private val db: AppDatabase = AppDatabase.getDatabase(context),
) {
    suspend fun snapshot(): ProgressBackup = db.withTransaction {
        ProgressBackup(
            exportedAt = System.currentTimeMillis(),
            selectedPet = SelectedPetStore(context).load().name,
            homes = db.companionDao().getAllHomes(),
            placements = db.companionDao().getAllPlacements(),
            inventory = db.companionDao().getAllInventory(),
            journal = db.companionDao().getAllJournal(),
            bonds = db.petBondDao().getAll(),
            statuses = db.petStatusDao().getAll(),
            dailyTasks = db.dailyTaskStateDao().getAll(),
            treasures = db.treasureDao().getAllTreasuresSnapshot(),
            coinOwnedProducts = db.ownedProductDao().getAll().filter { it.source == "soft_currency" },
        )
    }

    /** Replaces current progress with [backup] atomically. Caller confirms with the user first. */
    suspend fun restore(backup: ProgressBackup) {
        db.withTransaction {
            db.companionDao().deleteExpedition()
            db.companionDao().deleteAllPlacements()
            db.companionDao().deleteAllHomes()
            db.companionDao().deleteAllInventory()
            db.companionDao().deleteAllJournal()
            db.petBondDao().deleteAll()
            db.petStatusDao().deleteAll()
            db.dailyTaskStateDao().deleteAll()
            db.treasureDao().deleteAll()
            db.ownedProductDao().deleteCoinEntitlements()
            backup.homes.forEach { db.companionDao().saveHome(it) }
            backup.placements.forEach { db.companionDao().place(it) }
            backup.inventory.forEach { db.companionDao().own(it) }
            backup.journal.forEach { db.companionDao().remember(it) }
            backup.normalizedBonds().forEach { db.petBondDao().upsert(it) }
            backup.statuses.forEach { db.petStatusDao().upsert(it) }
            backup.dailyTasks.forEach { db.dailyTaskStateDao().upsert(it) }
            backup.treasures.forEach { db.treasureDao().insertTreasure(it) }
            backup.coinOwnedProducts.forEach { db.ownedProductDao().upsert(it) }
        }
        SelectedPetStore(context).save(PetType.valueOf(backup.selectedPet))
        CompanionPreferences(context).hasSeenIntroduction = true
        // The restored wallet is already the global balance: mark the
        // one-time per-pet wallet migration as done so it never re-adds
        // legacy per-pet balances on top of the restored coins.
        context.getSharedPreferences("pixelpals_coins", Context.MODE_PRIVATE)
            .edit().putBoolean("coins_wallet_migrated_v1", true).apply()
    }
}
