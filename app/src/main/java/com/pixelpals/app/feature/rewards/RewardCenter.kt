package com.pixelpals.app.feature.rewards

import android.content.Context
import android.widget.Toast
import com.pixelpals.app.PetService
import com.pixelpals.app.R
import com.pixelpals.app.core.services.AppServices
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.core.visuals.TrialAppearance
import com.pixelpals.app.data.prefs.SelectedPetStore
import com.pixelpals.app.database.AppDatabase
import com.pixelpals.app.database.RewardRecord
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Process lifetime, independent of the Activity that requested the ad or share sheet. */
internal object RewardCenter {
    private lateinit var app: Context
    private lateinit var ledger: RewardLedger
    val videos by lazy {
        VideoHistory(app.noBackupFilesDir.resolve("reward-videos.json"), AppDatabase.getDatabase(app).rewardDao())
    }
    private val lock = Mutex()
    private var recovered = false
    private var waitingForArt = false
    private var expiry: Job? = null
    val revision = MutableStateFlow(0L)
    private val deliveries = MutableStateFlow(0)
    val saving = deliveries.asStateFlow()

    fun start(context: Context) {
        app = context.applicationContext
        ledger = RewardLedger(AppDatabase.getDatabase(app), AppServices.repository(app), app::rewardClock)
        resume()
    }

    fun resume() {
        AppServices.applicationScope.launch {
            try {
                initialize()
                if (waitingForArt) lock.withLock {
                    ledger.retryPending(::canRestore)
                    revision.value++
                }
                refreshExperience()
            } catch (e: android.database.SQLException) {
                android.util.Log.w("Rewards", "Could not restore rewards yet")
            }
        }
    }

    private suspend fun initialize() = lock.withLock {
        if (!recovered) {
            ledger.recover(::canRestore)
            recovered = true
        }
    }

    private suspend fun canRestore(record: RewardRecord): Boolean {
        if (record.kind != RewardKind.LOOK.name) return true
        val look = PetLook.byProduct(record.product) ?: return false
        waitingForArt = !withContext(Dispatchers.IO) { look.prepare(app.assets) }
        return !waitingForArt
    }

    suspend fun status(look: PetLook?): RewardStatus {
        initialize()
        return ledger.status(look)
    }

    suspend fun reserve(kind: RewardKind, look: PetLook? = null): String? {
        initialize()
        return ledger.reserve(kind, look)
    }

    suspend fun cancel(token: String) {
        ledger.cancel(token)
        revision.value++
    }

    suspend fun deliver(token: String, kind: RewardKind, trace: VideoTrace? = null): Unit = withContext(Dispatchers.Main.immediate) {
        deliveries.value++
        try {
            deliverOnMain(token, kind, trace)
        } finally {
            deliveries.value--
        }
    }

    private suspend fun deliverOnMain(token: String, kind: RewardKind, trace: VideoTrace?) {
        var wait = 500L
        while (true) {
            try {
                earned(token, kind, trace)
                return
            } catch (_: android.database.SQLException) {
                trace?.mark(VideoStep.SAVE_RETRY)
                if (wait == 500L) Toast.makeText(app, R.string.reward_saving, Toast.LENGTH_LONG).show()
                if (wait >= 4_000L) {
                    AppServices.applicationScope.launch {
                        delay(30_000)
                        deliver(token, kind, trace)
                    }
                    return
                }
                delay(wait)
                wait *= 2
            }
        }
    }

    private suspend fun earned(token: String, kind: RewardKind, trace: VideoTrace?) {
        initialize()
        if (!ledger.confirm(token, kind)) {
            trace?.mark(VideoStep.CONFIRM_ERROR)
            return
        }
        trace?.mark(VideoStep.CONFIRMED)
        val pending = AppDatabase.getDatabase(app).rewardDao().find(token) ?: run {
            trace?.mark(VideoStep.SETTLE_ERROR)
            return
        }
        if (!canRestore(pending)) {
            trace?.mark(VideoStep.ASSET_PENDING)
            Toast.makeText(app, R.string.explorer_missing, Toast.LENGTH_LONG).show()
            return
        }
        val paid = ledger.settle(token) ?: run {
            trace?.mark(VideoStep.SETTLE_ERROR)
            return
        }
        trace?.mark(VideoStep.PAID, amount = paid.amount)
        revision.value++
        if (kind.duration > 0) refreshExperience()
        val message = when (kind) {
            RewardKind.INVITE -> app.getString(R.string.invite_won)
            RewardKind.COINS -> app.getString(R.string.reward_won, paid.amount, AppServices.repository(app).getCoinBalance(null))
            RewardKind.LOOK -> app.getString(R.string.reward_pass_won)
            RewardKind.AURORA -> app.getString(R.string.reward_aurora_won)
        }
        Toast.makeText(app, message, Toast.LENGTH_LONG).show()
        AppServices.analytics(app).track("reward_delivered", mapOf("kind" to kind.name))
    }

    private suspend fun refreshExperience() = lock.withLock {
        val status = ledger.status(null)
        val active = status.active
        val look = PetLook.byProduct(active?.product)
        val visible = look?.takeIf {
            !AppServices.repository(app).isCosmeticOwned(it.product) && AppServices.repository(app).isPetUnlocked(it.pet)
        }
        val previous = TrialAppearance.changes.value.look
        TrialAppearance.show(visible, active?.kind == RewardKind.AURORA.name, status.remaining)
        if (previous != visible && SelectedPetStore(app).load() in listOfNotNull(previous?.pet, visible?.pet)) {
            PetService.requestOverlayReload(app)
        }
        expiry?.cancel()
        expiry = if (active == null) null else AppServices.applicationScope.launch {
            delay(status.remaining)
            resume()
            revision.value++
        }
    }
}
