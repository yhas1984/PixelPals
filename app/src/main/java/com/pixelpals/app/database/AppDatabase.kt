package com.pixelpals.app.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        RewardRecord::class,
        TreasureItem::class,
        PetStatusEntity::class,
        PetBondEntity::class,
        DailyTaskStateEntity::class,
        OwnedProductEntity::class,
        ProcessedPurchaseEntity::class,
        PetCareNotificationEntity::class,
        TreasureCollectionStateEntity::class,
        CompanionHomeEntity::class,
        HomeDecorationEntity::class,
        DecorationInventoryEntity::class,
        CompanionJournalEntity::class,
        CompanionExpeditionEntity::class,
    ],
    version = 12,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun rewardDao(): RewardDao
    abstract fun companionDao(): CompanionDao
    abstract fun treasureDao(): TreasureDao
    abstract fun petStatusDao(): PetStatusDao
    abstract fun petBondDao(): PetBondDao
    abstract fun dailyTaskStateDao(): DailyTaskStateDao
    abstract fun ownedProductDao(): OwnedProductDao
    abstract fun processedPurchaseDao(): ProcessedPurchaseDao
    abstract fun petCareNotificationDao(): PetCareNotificationDao
    abstract fun treasureCollectionStateDao(): TreasureCollectionStateDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `pet_status` (
                        `petId` TEXT NOT NULL,
                        `health` INTEGER NOT NULL,
                        `energy` INTEGER NOT NULL,
                        `hunger` INTEGER NOT NULL,
                        `hygiene` INTEGER NOT NULL,
                        `mood` TEXT NOT NULL,
                        `lastUpdatedAt` INTEGER NOT NULL,
                        `lastInteractionAt` INTEGER NOT NULL,
                        PRIMARY KEY(`petId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `pet_bond` (
                        `petId` TEXT NOT NULL,
                        `bondPoints` INTEGER NOT NULL,
                        `careStreakDays` INTEGER NOT NULL,
                        `softCurrency` INTEGER NOT NULL,
                        `memoriesUnlocked` INTEGER NOT NULL,
                        `firstSeenAt` INTEGER NOT NULL,
                        `lastCheckInDay` TEXT NOT NULL,
                        `lastDailyCompletionDay` TEXT NOT NULL,
                        PRIMARY KEY(`petId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `daily_task_state` (
                        `id` TEXT NOT NULL,
                        `petId` TEXT NOT NULL,
                        `taskId` TEXT NOT NULL,
                        `dayKey` TEXT NOT NULL,
                        `completedAt` INTEGER NOT NULL,
                        `rewardCoins` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `owned_product` (
                        `productId` TEXT NOT NULL,
                        `productType` TEXT NOT NULL,
                        `source` TEXT NOT NULL,
                        `purchasedAt` INTEGER NOT NULL,
                        `restoredAt` INTEGER,
                        `acknowledged` INTEGER NOT NULL,
                        PRIMARY KEY(`productId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `equipped_accessory` (
                        `petId` TEXT NOT NULL,
                        `accessoryId` TEXT NOT NULL,
                        `equippedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`petId`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `pet_bond` ADD COLUMN `lastTreasureInteractionMilestone` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE `pet_bond` ADD COLUMN `lastTreasureActiveMilestone` INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `pet_bond` ADD COLUMN `activeMinutes` INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        /**
         * v4 → v5: el sistema de accesorios (tabla equipped_accessory) se
         * eliminó por completo. Se descarta la tabla si existía.
         */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS `equipped_accessory`")
            }
        }

        /** v5 -> v6: durable Play purchase ledger for idempotent fulfillment. */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `processed_purchase` (
                        `purchaseToken` TEXT NOT NULL,
                        `productId` TEXT NOT NULL,
                        `quantity` INTEGER NOT NULL,
                        `purchaseTime` INTEGER NOT NULL,
                        `source` TEXT NOT NULL,
                        `grantedAt` INTEGER,
                        `consumedAt` INTEGER,
                        `acknowledgedAt` INTEGER,
                        `lastSeenAt` INTEGER NOT NULL,
                        PRIMARY KEY(`purchaseToken`, `productId`)
                    )
                    """.trimIndent()
                )
            }
        }

        /** v6 -> v7: reversible illness state and anti-spam care notification ledger. */
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `pet_status` ADD COLUMN `condition` TEXT NOT NULL DEFAULT 'HEALTHY'")
                db.execSQL("ALTER TABLE `pet_status` ADD COLUMN `conditionStartedAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `pet_status` ADD COLUMN `criticalNeedsStartedAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `pet_status` ADD COLUMN `recoveryProgress` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `pet_status` ADD COLUMN `lastCareAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `pet_status` ADD COLUMN `lastMedicineAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `pet_bond` ADD COLUMN `illnessRecoveries` INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `pet_care_notification_state` (
                        `petId` TEXT NOT NULL,
                        `lastNotificationType` TEXT NOT NULL,
                        `lastSentAt` INTEGER NOT NULL,
                        `sentDay` TEXT NOT NULL,
                        `sentCount` INTEGER NOT NULL,
                        `snoozedUntil` INTEGER NOT NULL,
                        PRIMARY KEY(`petId`)
                    )
                    """.trimIndent()
                )
            }
        }

        /** v7 -> v8: permanent treasure collection, milestones, and daily pet gifts. */
        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `treasures` ADD COLUMN `totalFound` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE `treasures` SET `totalFound` = `count`")
                db.execSQL("ALTER TABLE `pet_bond` ADD COLUMN `lastTreasureGiftDay` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `pet_bond` ADD COLUMN `treasuresGifted` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `pet_bond` ADD COLUMN `favoriteTreasuresGifted` INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `treasure_collection_state` (
                        `id` INTEGER NOT NULL,
                        `lastRewardedMilestone` INTEGER NOT NULL,
                        `completedAt` INTEGER NOT NULL,
                        `finalCollectorPetId` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `treasure_collection_state`
                    (`id`, `lastRewardedMilestone`, `completedAt`, `finalCollectorPetId`)
                    VALUES (1, 0, 0, '')
                    """.trimIndent()
                )
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "pixelpals_database"
                )
                .addMigrations(
                    MIGRATION_1_2,
                    MIGRATION_2_3,
                    MIGRATION_3_4,
                    MIGRATION_4_5,
                    MIGRATION_5_6,
                    MIGRATION_6_7,
                    MIGRATION_7_8,
                    COMPANION_MIGRATION_8_9,
                    COMPANION_MIGRATION_9_10,
                    COMPANION_MIGRATION_10_11,
                    REWARD_MIGRATION_11_12,
                )
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
