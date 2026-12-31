package com.pixelpals.app.feature.rewards

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import androidx.room.withTransaction
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.data.repository.PixelPalsRepository
import com.pixelpals.app.database.AppDatabase
import com.pixelpals.app.database.RewardRecord
import java.util.UUID

internal fun Context.rewardClock(): RewardClock = RewardClock(
    System.currentTimeMillis(), SystemClock.elapsedRealtime(),
    Settings.Global.getInt(contentResolver, Settings.Global.BOOT_COUNT, -1),
)

internal class RewardLedger(
    private val db: AppDatabase,
    private val wallet: PixelPalsRepository,
    private val clock: () -> RewardClock,
) {
    private val dao = db.rewardDao()

    suspend fun status(look: PetLook?): RewardStatus = db.withTransaction {
        readStatus(look, clock(), dao.lastAd())
    }

    private suspend fun readStatus(look: PetLook?, now: RewardClock, previous: RewardRecord?): RewardStatus {
        val day = now.day(previous)
        val experience = dao.lastExperience()
        val remaining = now.remaining(experience, (experience?.amount ?: 0) * MINUTE)
        val purchased = remaining > 0 && experience?.product != null && wallet.isCosmeticOwned(experience.product)
        val left = if (purchased) 0L else remaining
        return RewardStatus(
            invited = dao.claimed(RewardKind.INVITE.slot(day)),
            coinVideosEarned = dao.claimedCount((0 until DAILY_COIN_VIDEOS).map { RewardKind.COINS.slot(day, it) }),
            experienceTaken = dao.claimed(RewardKind.LOOK.slot(day)),
            pause = now.remaining(previous, AD_PAUSE),
            remaining = left,
            repeatWait = now.remaining(look?.let { dao.lastPass(it.product) }, LOOK_PAUSE),
            active = experience?.takeIf { left > 0 },
            busy = dao.busy(),
            canTryLook = look != null && wallet.isPetUnlocked(look.pet) && !wallet.isCosmeticOwned(look.product),
        )
    }

    suspend fun reserve(kind: RewardKind, look: PetLook? = null): String? = db.withTransaction {
        val now = clock()
        val previous = dao.lastAd()
        val status: RewardStatus = readStatus(look, now, previous)
        if (!status.allows(kind)) return@withTransaction null
        if (kind == RewardKind.INVITE) dao.replaceInvitation()
        val day = now.day(previous)
        val token = UUID.randomUUID().toString()
        dao.insert(RewardRecord(token, kind.slot(day, status.coinVideosEarned), day, kind.name,
            look?.product?.takeIf { kind == RewardKind.LOOK }, kind.amount,
            wall = now.wall, elapsed = now.elapsed, boot = now.boot))
        token
    }

    suspend fun cancel(token: String) = dao.cancel(token)

    /** Persist the SDK signal separately so a crash during settlement is recoverable. */
    suspend fun confirm(token: String, expected: RewardKind): Boolean = db.withTransaction {
        val record = dao.find(token) ?: return@withTransaction false
        if (record.kind != expected.name || record.state == "PAID") return@withTransaction false
        if (record.state == "RESERVED" && expected == RewardKind.INVITE && clock().age(record) > 30 * MINUTE) return@withTransaction false
        record.state == "EARNED" || dao.confirm(token) == 1
    }

    suspend fun settle(token: String): RewardRecord? = db.withTransaction {
        val record = dao.find(token)?.takeIf { it.state == "EARNED" } ?: return@withTransaction null
        val now = clock()
        val last = dao.lastAd()
        val wall = maxOf(now.wall, (last?.wall ?: 0L) + (last?.let { now.age(it) } ?: 0L))
        check(dao.settle(token, wall, now.elapsed, now.boot) == 1)
        if (record.kind == RewardKind.COINS.name || record.kind == RewardKind.INVITE.name) {
            wallet.grantCoins(null, record.amount)
        }
        dao.find(token)
    }

    suspend fun recover(canRestore: suspend (RewardRecord) -> Boolean = { true }) {
        dao.abandonPreviousProcess()
        retryPending(canRestore)
    }

    suspend fun retryPending(canRestore: suspend (RewardRecord) -> Boolean) {
        dao.pending().forEach { if (canRestore(it)) settle(it.token) }
    }
}
