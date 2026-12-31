package com.pixelpals.app.feature.rewards

import com.pixelpals.app.database.RewardRecord
import java.time.Instant
import java.time.ZoneId

internal enum class RewardKind(val amount: Int, val currency: String) {
    COINS(6, "coins"), LOOK(30, "look_minutes"), AURORA(60, "aurora_minutes"), INVITE(10, "invite");

    fun slot(day: Long, coinIndex: Int = 0): String = when (this) {
        // Keep the first slot compatible with rewards claimed before the upgrade.
        COINS -> if (coinIndex == 0) "coins:$day" else "coins:$day:$coinIndex"
        LOOK, AURORA -> "experience:$day"
        INVITE -> "first_invite"
    }

    val duration: Long get() = if (this == LOOK || this == AURORA) amount * MINUTE else 0L
}

internal const val DAILY_COIN_VIDEOS: Int = 5
internal const val MINUTE: Long = 60_000L
internal const val AD_PAUSE: Long = 10 * MINUTE
internal const val LOOK_PAUSE: Long = 7 * 24 * 60 * MINUTE

internal data class RewardClock(val wall: Long, val elapsed: Long, val boot: Int) {
    fun age(record: RewardRecord): Long = if (boot >= 0 && record.boot == boot) {
        (elapsed - record.elapsed).coerceAtLeast(0L)
    } else {
        (wall - record.wall).coerceAtLeast(0L)
    }

    fun day(previous: RewardRecord?, zone: ZoneId = ZoneId.systemDefault()): Long {
        val local = Instant.ofEpochMilli(wall).atZone(zone).toLocalDate().toEpochDay()
        return maxOf(local, previous?.day ?: local)
    }

    fun remaining(record: RewardRecord?, duration: Long): Long =
        if (record == null) 0 else (duration - age(record)).coerceAtLeast(0L)
}

internal data class RewardStatus(
    val invited: Boolean,
    val coinVideosEarned: Int,
    val experienceTaken: Boolean,
    val pause: Long,
    val remaining: Long,
    val repeatWait: Long,
    val active: RewardRecord?,
    val busy: Boolean,
    val canTryLook: Boolean,
) {
    val coinLimitReached: Boolean get() = coinVideosEarned >= DAILY_COIN_VIDEOS

    fun canPromoteVideo(configured: Boolean, permitted: Boolean, retryIn: Long, saving: Int): Boolean =
        configured && permitted && retryIn <= 0 && saving == 0 && allows(RewardKind.COINS)

    fun allows(kind: RewardKind): Boolean = when (kind) {
        RewardKind.INVITE -> !invited
        RewardKind.COINS -> !busy && pause == 0L && !coinLimitReached
        RewardKind.AURORA -> !busy && pause == 0L && !experienceTaken && remaining == 0L
        RewardKind.LOOK -> allows(RewardKind.AURORA) && canTryLook && repeatWait == 0L
    }
}
