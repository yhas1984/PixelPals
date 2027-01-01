package com.pixelpals.app.feature.rewards

import android.os.SystemClock
import android.util.AtomicFile
import com.pixelpals.app.BuildConfig
import com.pixelpals.app.database.RewardDao
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException

internal const val VIDEO_HISTORY_LIMIT = 100

/** A single tap, detached from Activity / View references before the SDK takes over. */
internal class VideoTrace(private val history: VideoHistory?, kind: RewardKind, fitting: Boolean) {
    private val start = if (history != null) SystemClock.elapsedRealtime() else 0L
    private var row = history?.let {
        VideoAttempt(System.currentTimeMillis(), BuildConfig.VERSION_NAME, kind, fitting)
            .also { first -> history.save(this, first) }
    }

    fun mark(step: VideoStep, code: Int? = null, receipt: String? = null, amount: Int? = null) {
        val current = row ?: return
        if (step in current) return
        val mark = VideoMark(step, SystemClock.elapsedRealtime() - start, code)
        val next = current.add(mark).copy(receipt = receipt ?: current.receipt, amount = amount ?: current.amount)
        row = next
        history?.save(this, next)
    }

    val requested: Boolean get() = row?.contains(VideoStep.REQUEST) == true
}

/** Ordered off-main snapshots. Diagnostic I/O never gates an ad or a wallet transaction. */
internal class VideoHistory(file: File, private val dao: RewardDao) {
    private val storage = AtomicFile(file)
    private val worker = Dispatchers.IO.limitedParallelism(1)
    private val scope = CoroutineScope(SupervisorJob() + worker)

    // Identity is in-memory only. Old entries cannot receive callbacks from this process.
    private data class Entry(val trace: VideoTrace?, val row: VideoAttempt)
    private val entries by lazy {
        val rows = mutableListOf<Entry>()
        try {
            val array = JSONArray(storage.readFully().toString(Charsets.UTF_8))
            for (i in 0 until minOf(array.length(), VIDEO_HISTORY_LIMIT)) {
                val row = runCatching { decode(array.getJSONObject(i)) }.getOrNull() ?: continue
                rows.add(Entry(null, row))
            }
        } catch (_: IOException) {
            // A new installation has no history.
        } catch (_: org.json.JSONException) {
            // A damaged diagnostic file must not affect the wallet.
        }
        rows
    }

    fun save(trace: VideoTrace, row: VideoAttempt) {
        scope.launch {
            val index = entries.indexOfFirst { it.trace === trace }
            if (index >= 0) entries[index] = Entry(trace, row)
            else if (row.marks.size == 1) {
                entries.add(0, Entry(trace, row))
                if (entries.size > VIDEO_HISTORY_LIMIT) entries.removeAt(entries.lastIndex)
            } else return@launch // A late callback for an evicted attempt.
            try {
                val data = JSONArray(entries.map { encode(it.row).put("receipt", it.row.receipt) })
                val stream = storage.startWrite()
                try {
                    stream.write(data.toString().toByteArray(Charsets.UTF_8))
                    storage.finishWrite(stream)
                } catch (e: IOException) {
                    storage.failWrite(stream)
                }
            } catch (_: IOException) {
                // In-memory diagnostics remain available when disk space is exhausted.
            }
        }
    }

    suspend fun snapshot(): VideoStats {
        val rows = withContext(worker) { entries.toList() }
        val receipts = rows.mapNotNull { it.row.receipt }
        val records = if (receipts.isEmpty()) emptyMap() else dao.byTokens(receipts).associateBy { it.token }
        return VideoStats(rows.map { it.row.reconcile(records[it.row.receipt], it.trace == null) })
    }

    private fun decode(json: JSONObject): VideoAttempt {
        val events = json.getJSONArray("events")
        return VideoAttempt(
            json.getLong("startedUtcMs"), json.getString("version"), RewardKind.valueOf(json.getString("kind")),
            json.getBoolean("fitting"), List(events.length()) { i ->
                val mark = events.getJSONObject(i)
                VideoMark(VideoStep.valueOf(mark.getString("step")),
                    if (mark.has("ms")) mark.getLong("ms") else null,
                    if (mark.has("code")) mark.getInt("code") else null)
            }.also { require(it.first().step == VideoStep.TAP) },
            json.optString("receipt").takeIf { it.isNotBlank() },
            if (json.has("amount")) json.getInt("amount") else null,
        )
    }
}

// The debug report may contain only these fields. Never include receipts or SDK messages.
private fun encode(row: VideoAttempt): JSONObject = JSONObject()
    .put("startedUtcMs", row.started).put("version", row.version)
    .put("kind", row.kind.name).put("fitting", row.fitting).put("amount", row.amount)
    .put("outcome", row.outcome.name)
    .put("events", JSONArray(row.marks.map {
        JSONObject().put("step", it.step.name).put("ms", it.ms).put("code", it.code)
    }))

internal fun VideoStats.report(): String = JSONObject()
    .put("schema", 1).put("testAds", BuildConfig.DEBUG)
    .put("counts", JSONObject(VideoStep.entries.associate { it.name to count(it) }))
    .put("attemptsWithErrors", errors).put("pending", pending).put("closedEarly", closedEarly)
    .put("cancelledBeforeDisplay", cancellations)
    .put("coinsCredited", coins).put("attempts", JSONArray(attempts.map(::encode))).toString(2)
