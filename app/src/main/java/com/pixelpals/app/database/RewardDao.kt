package com.pixelpals.app.database

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** Only a callback can move a reservation to EARNED. A dismissal never does. */
@Entity(tableName = "reward_record", indices = [Index(value = ["slot"], unique = true)])
data class RewardRecord(
    @PrimaryKey val token: String,
    val slot: String,
    val day: Long,
    val kind: String,
    val product: String?,
    val amount: Int,
    val version: Int = 1,
    val state: String = "RESERVED",
    val wall: Long,
    val elapsed: Long,
    val boot: Int,
)

@Dao
interface RewardDao {
    @Insert suspend fun insert(record: RewardRecord)

    @Query("SELECT * FROM reward_record WHERE token=:token")
    suspend fun find(token: String): RewardRecord?

    @Query("SELECT * FROM reward_record WHERE token IN (:tokens)")
    suspend fun byTokens(tokens: List<String>): List<RewardRecord>

    @Query("SELECT * FROM reward_record WHERE state='EARNED'")
    suspend fun pending(): List<RewardRecord>

    @Query("SELECT * FROM reward_record WHERE state='PAID' AND kind!='INVITE' ORDER BY wall DESC LIMIT 1")
    suspend fun lastAd(): RewardRecord?

    @Query("SELECT * FROM reward_record WHERE state='PAID' AND kind IN ('LOOK','AURORA') ORDER BY wall DESC LIMIT 1")
    suspend fun lastExperience(): RewardRecord?

    @Query("SELECT * FROM reward_record WHERE state='PAID' AND product=:product ORDER BY wall DESC LIMIT 1")
    suspend fun lastPass(product: String): RewardRecord?

    @Query("SELECT EXISTS(SELECT 1 FROM reward_record WHERE slot=:slot AND state!='RESERVED')")
    suspend fun claimed(slot: String): Boolean

    @Query("SELECT COUNT(*) FROM reward_record WHERE slot IN (:slots) AND state!='RESERVED'")
    suspend fun claimedCount(slots: List<String>): Int

    @Query("SELECT EXISTS(SELECT 1 FROM reward_record WHERE kind!='INVITE' AND state!='PAID')")
    suspend fun busy(): Boolean

    @Query("UPDATE reward_record SET state='EARNED' WHERE token=:token AND state='RESERVED'")
    suspend fun confirm(token: String): Int

    @Query("UPDATE reward_record SET state='PAID', wall=:wall, elapsed=:elapsed, boot=:boot WHERE token=:token AND state='EARNED'")
    suspend fun settle(token: String, wall: Long, elapsed: Long, boot: Int): Int

    @Query("DELETE FROM reward_record WHERE token=:token AND state='RESERVED'")
    suspend fun cancel(token: String)

    @Query("DELETE FROM reward_record WHERE state='RESERVED' AND kind!='INVITE'")
    suspend fun abandonPreviousProcess()

    @Query("DELETE FROM reward_record WHERE slot='first_invite' AND state='RESERVED'")
    suspend fun replaceInvitation()
}

val REWARD_MIGRATION_11_12: Migration = object : Migration(11, 12) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""CREATE TABLE IF NOT EXISTS reward_record (
            token TEXT NOT NULL PRIMARY KEY, slot TEXT NOT NULL, day INTEGER NOT NULL,
            kind TEXT NOT NULL, product TEXT, amount INTEGER NOT NULL, version INTEGER NOT NULL,
            state TEXT NOT NULL, wall INTEGER NOT NULL, elapsed INTEGER NOT NULL, boot INTEGER NOT NULL)""")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_reward_record_slot ON reward_record(slot)")
    }
}
