package com.pixelpals.app.feature.rewards

import android.content.Context
import android.content.Intent
import android.content.ComponentName
import android.os.Build
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.core.visuals.TrialAppearance
import com.pixelpals.app.data.repository.PixelPalsRepository
import com.pixelpals.app.database.AppDatabase
import com.pixelpals.app.database.RewardRecord
import com.pixelpals.app.status.CareAction
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RewardLedgerTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var db: AppDatabase
    private lateinit var wallet: PixelPalsRepository
    private lateinit var ledger: RewardLedger
    private var time = RewardClock(LocalDate.now().atStartOfDay(ZoneId.systemDefault())
        .toInstant().toEpochMilli() - MINUTE, MINUTE, 7)

    @Before fun setup() {
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        wallet = PixelPalsRepository(context, db)
        ledger = RewardLedger(db, wallet) { time }
    }

    @After fun close() = db.close()

    private fun advance(ms: Long) {
        time = time.copy(wall = time.wall + ms, elapsed = time.elapsed + ms)
    }

    private suspend fun pay(kind: RewardKind, look: PetLook? = null) {
        val token = requireNotNull(ledger.reserve(kind, look))
        assertTrue(ledger.confirm(token, kind))
        assertNotNull(ledger.settle(token))
        assertFalse(ledger.confirm(token, kind))
        assertNull(ledger.settle(token))
    }

    @Test fun cancelAbandonAndRecoveryAcrossMidnight(): Unit = runBlocking {
        val cancelled = requireNotNull(ledger.reserve(RewardKind.COINS))
        assertNull(ledger.reserve(RewardKind.AURORA))
        assertNull(ledger.settle(cancelled))
        ledger.cancel(cancelled)
        assertFalse(ledger.confirm(cancelled, RewardKind.COINS))
        val abandoned = requireNotNull(ledger.reserve(RewardKind.COINS))
        ledger.recover()
        assertFalse(ledger.confirm(abandoned, RewardKind.COINS))
        assertEquals(0, wallet.getCoinBalance(null))
        val token = requireNotNull(ledger.reserve(RewardKind.COINS))
        advance(2 * MINUTE)
        assertTrue(ledger.confirm(token, RewardKind.COINS))
        ledger.cancel(token)
        val reopened = RewardLedger(db, wallet) { time }
        reopened.recover()
        reopened.recover()
        assertEquals(6, wallet.getCoinBalance(null))
        assertEquals(0, reopened.status(null).coinVideosEarned)
        assertNull(reopened.reserve(RewardKind.COINS))
        advance(AD_PAUSE)
        pay(RewardKind.COINS)
        advance(AD_PAUSE)
        assertEquals(1, ledger.status(null).coinVideosEarned)
        assertTrue(ledger.status(null).allows(RewardKind.COINS))
        assertEquals(12, wallet.getCoinBalance(null))
    }

    @Test fun upgradeCooldownCancellationAndRestartShareOneCoinLimit(): Unit = runBlocking {
        advance(2 * MINUTE)
        val day = time.day(null)
        db.rewardDao().insert(RewardRecord("legacy", "coins:$day", day, "COINS", null, 6,
            state = "PAID", wall = time.wall, elapsed = time.elapsed, boot = time.boot))
        wallet.grantCoins(null, 6)
        for (paid in 1 until DAILY_COIN_VIDEOS) {
            assertEquals(paid, ledger.status(PetLook.EXPLORER).coinVideosEarned)
            advance(AD_PAUSE - 1)
            assertNull(ledger.reserve(RewardKind.COINS))
            advance(1)
            val cancelled = requireNotNull(ledger.reserve(RewardKind.COINS))
            ledger.cancel(cancelled)
            assertEquals(paid, ledger.status(null).coinVideosEarned)
            val winner = (1..4).map { async { ledger.reserve(RewardKind.COINS) } }.awaitAll().filterNotNull().single()
            assertTrue(ledger.confirm(winner, RewardKind.COINS))
            ledger = RewardLedger(db, wallet) { time }
            ledger.recover()
            assertNull(ledger.settle(winner))
        }
        advance(AD_PAUSE)
        assertTrue(ledger.status(PetLook.COQUETTE).coinLimitReached)
        assertNull(ledger.reserve(RewardKind.COINS))
        assertEquals(30, wallet.getCoinBalance(null))
        assertTrue(ledger.status(null).allows(RewardKind.INVITE))
        assertTrue(ledger.status(null).allows(RewardKind.AURORA))
        advance(25 * 60 * MINUTE)
        assertEquals(0, ledger.status(null).coinVideosEarned)
        pay(RewardKind.COINS)
        assertEquals(36, wallet.getCoinBalance(null))
    }

    @Test fun inviteIsSingleUseEvenDuringCooldownOrAfterRestart(): Unit = runBlocking {
        pay(RewardKind.COINS)
        val stale = requireNotNull(ledger.reserve(RewardKind.INVITE))
        val valid = requireNotNull(ledger.reserve(RewardKind.INVITE))
        assertFalse(ledger.confirm(stale, RewardKind.INVITE))
        assertFalse(ledger.confirm(valid, RewardKind.COINS))
        assertTrue(ledger.confirm(valid, RewardKind.INVITE))
        val paid = (1..8).map { async(Dispatchers.IO) { ledger.settle(valid) } }.awaitAll()
        assertEquals(1, paid.count { it != null })
        assertEquals(16, wallet.getCoinBalance(null))
        assertTrue(ledger.status(null).pause > 0)
        advance(LOOK_PAUSE)
        ledger.recover()
        assertNull(ledger.reserve(RewardKind.INVITE))
        assertTrue(ledger.status(null).allows(RewardKind.COINS))
    }

    @Test fun concurrentCareAdAndMultiQuantityPackCannotLoseOrRepeatCoins(): Unit = runBlocking {
        val ids = (1..6).map { async { ledger.reserve(RewardKind.COINS) } }.awaitAll().filterNotNull()
        val token = ids.single()
        assertTrue(ledger.confirm(token, RewardKind.COINS))
        coroutineScope {
            launch { ledger.settle(token) }
            launch { wallet.applyCareAction(PetType.CORGI, CareAction.FEED) }
            repeat(2) { launch { wallet.grantPlayPurchaseOnce("qa-giga", "coins_mega", 2, 1, "billing") } }
        }
        assertEquals(2 * 2625 + 6 + 14, wallet.getCoinBalance(null))
    }

    @Test fun oneExperienceAcrossMidnightAndSevenFullDaysBetweenPasses(): Unit = runBlocking {
        assertNull(ledger.reserve(RewardKind.LOOK, PetLook.ASTRAL))
        pay(RewardKind.LOOK, PetLook.EXPLORER)
        assertFalse(wallet.isCosmeticOwned(PetLook.EXPLORER.product))
        advance(AD_PAUSE)
        assertNull(ledger.reserve(RewardKind.AURORA))
        assertEquals(20 * MINUTE, ledger.status(null).remaining)
        advance(20 * MINUTE)
        assertNull(ledger.reserve(RewardKind.LOOK, PetLook.EXPLORER))
        pay(RewardKind.AURORA)
        assertEquals(60 * MINUTE, ledger.status(null).remaining)
        advance(60 * MINUTE)
        assertNull(ledger.reserve(RewardKind.LOOK, PetLook.COQUETTE))
        advance(LOOK_PAUSE - 90 * MINUTE - 1)
        assertNull(ledger.reserve(RewardKind.LOOK, PetLook.EXPLORER))
        advance(1)
        pay(RewardKind.LOOK, PetLook.EXPLORER)
        assertEquals(0, wallet.getCoinBalance(null))
    }

    @Test fun transactionRollbackKeepsConfirmedRewardForRetry(): Unit = runBlocking {
        wallet.grantCoins(null, 30)
        val token = requireNotNull(ledger.reserve(RewardKind.COINS))
        val file = File.createTempFile("video-retry", ".json", context.cacheDir)
        val history = VideoHistory(file, db.rewardDao())
        val trace = VideoTrace(history, RewardKind.COINS, false)
        trace.mark(VideoStep.RESERVED, receipt = token)
        trace.mark(VideoStep.EARNED)
        assertTrue(ledger.confirm(token, RewardKind.COINS))
        val sql = db.openHelper.writableDatabase
        sql.execSQL("""CREATE TRIGGER rejectCredit BEFORE INSERT ON pet_bond
            WHEN NEW.petId='wallet' BEGIN SELECT RAISE(ABORT, 'qa error'); END""")
        try {
            ledger.settle(token)
            fail("credit should have failed")
        } catch (_: android.database.SQLException) {
            assertEquals(30, wallet.getCoinBalance(null))
            assertEquals("EARNED", db.rewardDao().find(token)?.state)
            trace.mark(VideoStep.SAVE_RETRY)
            val stats = history.snapshot()
            assertEquals(1, stats.pending)
            assertEquals(0, stats.coins)
            assertEquals(0, stats.count(VideoStep.PAID))
        } finally {
            sql.execSQL("DROP TRIGGER rejectCredit")
        }
        ledger.recover()
        assertEquals(36, wallet.getCoinBalance(null))
        assertNull(ledger.settle(token))
        val restored = VideoHistory(file, db.rewardDao()).snapshot()
        assertEquals(1, restored.count(VideoStep.PAID))
        assertEquals(6, restored.coins)
        assertEquals(0, restored.pending)
        assertEquals(1, restored.errors)
        assertFalse(restored.report().contains(token))
        file.delete()
    }

    @Test fun diagnosticFileIsBoundedAndNeverCreditsAnInterruptedAd(): Unit = runBlocking {
        val file = File.createTempFile("video-history", ".json", context.cacheDir)
        file.writeText("interrupted write")
        val history = VideoHistory(file, db.rewardDao())
        assertTrue(history.snapshot().attempts.isEmpty())
        repeat(VIDEO_HISTORY_LIMIT) { VideoTrace(history, RewardKind.COINS, false) }
        val failure = VideoTrace(history, RewardKind.AURORA, true)
        failure.mark(VideoStep.REQUEST)
        failure.mark(VideoStep.NO_FILL, 3)
        failure.mark(VideoStep.NO_FILL, 3)
        val interrupted = VideoTrace(history, RewardKind.LOOK, true)
        interrupted.mark(VideoStep.REQUEST)
        assertEquals(VIDEO_HISTORY_LIMIT, history.snapshot().attempts.size)
        val restored = VideoHistory(file, db.rewardDao()).snapshot()
        assertEquals(VIDEO_HISTORY_LIMIT, restored.attempts.size)
        assertEquals(VideoStep.INTERRUPTED, restored.attempts.first().outcome)
        assertEquals(2, restored.count(VideoStep.REQUEST))
        assertEquals(1, restored.errors)
        assertEquals(0, restored.coins)
        val row = restored.attempts[1]
        assertTrue(row.fitting)
        assertEquals(1, row.marks.count { it.step == VideoStep.NO_FILL })
        assertEquals(3, row.marks.last().code)
        assertTrue(row.marks.zipWithNext().all { (a, b) -> requireNotNull(a.ms) <= requireNotNull(b.ms) })
        val json = org.json.JSONObject(restored.report())
        assertFalse(json.toString().contains("receipt"))
        assertEquals(1, json.getJSONObject("counts").getInt("NO_FILL"))
        assertEquals(0, wallet.getCoinBalance(null))
        file.delete()
    }

    @Test fun unavailableArtDefersThePassWithoutStartingItsTimer(): Unit = runBlocking {
        val token = requireNotNull(ledger.reserve(RewardKind.LOOK, PetLook.EXPLORER))
        assertTrue(ledger.confirm(token, RewardKind.LOOK))
        ledger.recover { false }
        advance(60 * MINUTE)
        assertTrue(ledger.status(null).busy)
        assertNull(ledger.status(null).active)
        ledger.retryPending { true }
        assertEquals(30 * MINUTE, ledger.status(null).remaining)
    }

    @Test fun buyingEndsTheTimerWithoutFreeingTodaysExperience(): Unit = runBlocking {
        advance(2 * MINUTE)
        pay(RewardKind.LOOK, PetLook.EXPLORER)
        val product = PetLook.EXPLORER.product
        db.ownedProductDao().upsert(com.pixelpals.app.database.OwnedProductEntity(
            productId = product, productType = "look", source = "soft_currency",
            purchasedAt = time.wall, restoredAt = null, acknowledged = true,
        ))
        advance(AD_PAUSE)
        val status = ledger.status(PetLook.EXPLORER)
        assertNull(status.active)
        assertFalse(status.canTryLook)
        assertTrue(status.experienceTaken)
        assertFalse(status.allows(RewardKind.AURORA))
    }

    @Test fun expiredInvitationCannotBeReplayed(): Unit = runBlocking {
        val token = requireNotNull(ledger.reserve(RewardKind.INVITE))
        advance(31 * MINUTE)
        assertFalse(ledger.confirm(token, RewardKind.INVITE))
        pay(RewardKind.INVITE)
        assertEquals(10, wallet.getCoinBalance(null))
    }

    @Test fun chooserRequiresARealSelection() {
        assertFalse(InviteReceiver.selectedTarget(Intent()))
        val legacy = Intent().putExtra(Intent.EXTRA_CHOSEN_COMPONENT, ComponentName("test.local", "Receiver"))
        assertEquals(Build.VERSION.SDK_INT < 35, InviteReceiver.selectedTarget(legacy))
    }

    @Test fun temporarySelectionCoversBothAgesOfEveryLookWithoutOwnership(): Unit = runBlocking {
        Assume.assumeTrue(context.packageName.endsWith(".backupqarewards") ||
            com.pixelpals.app.BuildConfig.DEBUG && context.packageName == "com.pixelpals.app.backupqaproducts" &&
                androidx.test.platform.app.InstrumentationRegistry.getArguments().getString("disposablePackage") == context.packageName)
        val before = RewardCenter.status(null)
        TrialAppearance.show(null, false, 0)
        try {
            for (look in PetLook.entries) {
                val pet = look.pet
                assertFalse(look.equipped())
                TrialAppearance.show(look, false, 30 * MINUTE)
                for (stage in PetStage.entries) {
                    assertTrue("$look $stage", look.prepare(context.assets, stage))
                    assertTrue(PetLook.selected(pet))
                    assertTrue(look.equipped())
                    assertFalse(wallet.isCosmeticOwned(look.product))
                    assertTrue(PetLook.entries.none { it.pet != pet && PetLook.selected(it.pet) })
                }
                TrialAppearance.show(null, false, 0)
                assertFalse(PetLook.selected(pet))
            }
        } finally {
            TrialAppearance.show(null, false, 0)
            if (before.active != null) RewardCenter.resume()
        }
    }
}
