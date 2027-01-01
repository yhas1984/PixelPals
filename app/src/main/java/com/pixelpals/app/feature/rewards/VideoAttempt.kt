package com.pixelpals.app.feature.rewards

import com.pixelpals.app.database.RewardRecord

internal enum class VideoStep(val error: Boolean = false) {
    TAP,
    INITIALIZED,
    REQUEST,
    LOADED,
    RESERVED,
    SHOW,
    SHOWN,
    IMPRESSION,
    EARNED,
    CONFIRMED,
    PAID,
    CLOSED,
    CANCELLED,
    ACCESS_CHANGED,
    BUSY,
    NOT_CONFIGURED(true),
    DAILY_LIMIT,
    COOLDOWN,
    BLOCKED,
    RETRY_LATER,
    INTERRUPTED,
    INIT_TIMEOUT(true),
    INIT_ERROR(true),
    LOAD_TIMEOUT(true),
    LOAD_ERROR(true),
    NETWORK(true),
    NO_FILL(true),
    INVALID_REQUEST(true),
    MISMATCH(true),
    RESERVE_ERROR(true),
    RESERVE_DENIED,
    SHOW_ERROR(true),
    SAVE_RETRY(true),
    ASSET_PENDING(true),
    CONFIRM_ERROR(true),
    SETTLE_ERROR(true),
}

internal data class VideoMark(val step: VideoStep, val ms: Long?, val code: Int? = null)

internal data class VideoAttempt(
    val started: Long,
    val version: String,
    val kind: RewardKind,
    val fitting: Boolean,
    val marks: List<VideoMark> = listOf(VideoMark(VideoStep.TAP, 0)),
    val receipt: String? = null,
    val amount: Int? = null,
) {
    operator fun contains(step: VideoStep): Boolean = marks.any { it.step == step }

    fun add(mark: VideoMark): VideoAttempt =
        if (mark.step in this) this else copy(marks = marks + mark)

    // A close can arrive either before or after the wallet transaction completes.
    val outcome: VideoStep get() = when {
        VideoStep.PAID in this -> VideoStep.PAID
        VideoStep.EARNED in this -> marks.last { it.step != VideoStep.CLOSED }.step
        else -> marks.last().step
    }

    val pending: Boolean get() = VideoStep.EARNED in this && VideoStep.PAID !in this &&
        outcome !in setOf(VideoStep.INTERRUPTED, VideoStep.CONFIRM_ERROR, VideoStep.SETTLE_ERROR)

    /** Only the ledger can attest to a credit, including one recovered in a later process. */
    fun reconcile(record: RewardRecord?, previousProcess: Boolean): VideoAttempt {
        if (record != null && record.token == receipt && record.kind == kind.name &&
            (record.state == "EARNED" || record.state == "PAID")) {
            val confirmed = add(VideoMark(VideoStep.EARNED, null)).add(VideoMark(VideoStep.CONFIRMED, null))
            return if (record.state == "PAID") {
                confirmed.add(VideoMark(VideoStep.PAID, null)).copy(amount = record.amount)
            } else confirmed
        }
        if (previousProcess && outcome in setOf(VideoStep.TAP, VideoStep.INITIALIZED, VideoStep.REQUEST, VideoStep.LOADED,
                VideoStep.RESERVED, VideoStep.SHOW, VideoStep.SHOWN, VideoStep.IMPRESSION,
                VideoStep.EARNED, VideoStep.SAVE_RETRY)) {
            return add(VideoMark(VideoStep.INTERRUPTED, null))
        }
        return this
    }
}

internal class VideoStats(val attempts: List<VideoAttempt>) {
    fun count(step: VideoStep): Int = attempts.count { step in it }
    val errors = attempts.count { row -> row.marks.any { it.step.error } }
    val pending = attempts.count { it.pending }
    val closedEarly = attempts.count { VideoStep.CLOSED in it && VideoStep.EARNED !in it }
    val cancellations = attempts.count { it.outcome == VideoStep.CANCELLED || it.outcome == VideoStep.ACCESS_CHANGED }
    val coins = attempts.filter { it.kind == RewardKind.COINS && VideoStep.PAID in it }.sumOf { it.amount ?: 0 }
}
