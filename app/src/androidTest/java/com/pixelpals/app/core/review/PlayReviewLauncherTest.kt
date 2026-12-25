package com.pixelpals.app.core.review

import android.app.Activity
import android.content.Context
import android.os.SystemClock
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.TaskCompletionSource
import com.google.android.play.core.review.ReviewInfo
import com.google.android.play.core.review.ReviewManager
import com.google.android.play.core.review.testing.FakeReviewManager
import com.pixelpals.app.MainActivity
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Contrato de reserva atómica de [PlayReviewLauncher]: el intento y el cooldown
 * se registran de forma síncrona antes de pedir el flujo a Play, dos llamadas
 * concurrentes no lanzan dos flujos y un fallo revierte la reserva para que el
 * momento pendiente no se pierda.
 */
@RunWith(AndroidJUnit4::class)
class PlayReviewLauncherTest {
    private val now: Long = 1_800_000_000_000L
    private val emptyUsage: ReviewUsageSource = object : ReviewUsageSource {
        override fun current(): ReviewUsageState = ReviewUsageState()
    }

    @Test
    fun fakeManagerCompletesEligibleReviewFlowAndRecordsAttempt() {
        val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
        PendingReviewMomentStore(context).clear()
        val stateStore = RecordingStateStore()
        val outcomes = AtomicReference<ReviewLaunchOutcome?>(null)
        var result: ReviewLaunchResult? = null
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                result = PlayReviewLauncher(
                    context = context,
                    usageStore = emptyUsage,
                    stateStore = stateStore,
                    manager = FakeReviewManager(context),
                    versionCode = 24,
                    clock = { now },
                ).maybeLaunch(activity, eligibleInput()) { outcomes.set(it) }
            }
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        }
        assertEquals(ReviewLaunchResult.STARTED, result)
        assertEquals(ReviewLaunchOutcome.SUCCEEDED, awaitOutcome(outcomes))
        assertEquals(1, stateStore.read().requestCount)
        assertEquals(24L, stateStore.read().lastVersionCode)
        assertEquals(0, stateStore.restoreCount)
    }

    @Test
    fun ineligibleMomentIsSkippedWithoutRecordingAttempt() {
        val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
        PendingReviewMomentStore(context).clear()
        val stateStore = RecordingStateStore()
        val manager = PendingRequestManager()
        val outcomes = AtomicReference<ReviewLaunchOutcome?>(null)
        var result: ReviewLaunchResult? = null
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                result = PlayReviewLauncher(
                    context = context,
                    usageStore = emptyUsage,
                    stateStore = stateStore,
                    manager = manager,
                    versionCode = 24,
                    clock = { now },
                ).maybeLaunch(
                    activity,
                    eligibleInput().copy(firstSeenAt = now - TimeUnit.HOURS.toMillis(6)),
                ) { outcomes.set(it) }
            }
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        }
        assertEquals(ReviewLaunchResult.SKIPPED, result)
        assertEquals(0, manager.requestCount.get())
        assertEquals(ReviewPromptState(), stateStore.read())
        assertEquals(0, stateStore.restoreCount)
        assertNull(outcomes.get())
    }

    @Test
    fun skippedMomentIsKeptPendingForNextForeground() {
        val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
        val pendingStore = PendingReviewMomentStore(context)
        pendingStore.clear()
        val stateStore = RecordingStateStore()
        val manager = PendingRequestManager()
        var result: ReviewLaunchResult? = null
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    result = PlayReviewLauncher(
                        context = context,
                        usageStore = emptyUsage,
                        stateStore = stateStore,
                        manager = manager,
                        versionCode = 24,
                        clock = { now },
                    ).requestMoment(
                        activity,
                        eligibleInput().copy(firstSeenAt = now - TimeUnit.HOURS.toMillis(6)),
                        "corgi",
                    )
                }
                InstrumentationRegistry.getInstrumentation().waitForIdleSync()
            }
            assertEquals(ReviewLaunchResult.SKIPPED, result)
            assertEquals(0, manager.requestCount.get())
            val pending = pendingStore.peek()
            assertEquals(ReviewMoment.EXPEDITION_REWARD, pending?.moment)
            assertEquals("corgi", pending?.petId)
            assertEquals(now, pending?.eventAt)
        } finally {
            pendingStore.clear()
        }
    }

    @Test
    fun attemptIsReservedSynchronouslyBeforePlayAnswers() {
        val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
        PendingReviewMomentStore(context).clear()
        val stateStore = RecordingStateStore()
        val manager = PendingRequestManager()
        val outcomes = AtomicReference<ReviewLaunchOutcome?>(null)
        var first: ReviewLaunchResult? = null
        var second: ReviewLaunchResult? = null
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val launcher = PlayReviewLauncher(
                    context = context,
                    usageStore = emptyUsage,
                    stateStore = stateStore,
                    manager = manager,
                    versionCode = 24,
                    clock = { now },
                )
                first = launcher.maybeLaunch(activity, eligibleInput()) { outcomes.set(it) }
                // Play aún no ha respondido, pero el intento y el cooldown ya
                // están reservados de forma síncrona.
                assertEquals(1, stateStore.read().requestCount)
                assertEquals(now, stateStore.read().lastRequestedAt)
                second = PlayReviewLauncher(
                    context = context,
                    usageStore = emptyUsage,
                    stateStore = stateStore,
                    manager = manager,
                    versionCode = 24,
                    clock = { now },
                ).maybeLaunch(activity, eligibleInput()) { outcomes.set(it) }
            }
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        }
        assertEquals(ReviewLaunchResult.STARTED, first)
        assertEquals(ReviewLaunchResult.SKIPPED, second)
        assertEquals(1, manager.requestCount.get())
        assertEquals(1, stateStore.read().requestCount)
        assertNull(outcomes.get())
    }

    @Test
    fun requestFailureRollsBackReservationAndKeepsPendingMoment() {
        val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
        val pendingStore = PendingReviewMomentStore(context)
        pendingStore.clear()
        val initial = ReviewPromptState(
            lastRequestedAt = now - TimeUnit.DAYS.toMillis(100),
            lastVersionCode = 23,
            requestCount = 1,
        )
        val stateStore = RecordingStateStore(initial)
        val manager = FailingRequestManager()
        val outcomes = AtomicReference<ReviewLaunchOutcome?>(null)
        var result: ReviewLaunchResult? = null
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    pendingStore.record(ReviewMoment.TREASURE_DISCOVERY, "corgi", now)
                    result = PlayReviewLauncher(
                        context = context,
                    usageStore = emptyUsage,
                        stateStore = stateStore,
                        manager = manager,
                        versionCode = 24,
                        clock = { now },
                    ).maybeLaunch(activity, eligibleInput()) { outcomes.set(it) }
                }
                InstrumentationRegistry.getInstrumentation().waitForIdleSync()
            }
            assertEquals(ReviewLaunchResult.STARTED, result)
            assertEquals(ReviewLaunchOutcome.FAILED, awaitOutcome(outcomes))
            assertEquals(1, manager.requestCount.get())
            assertEquals("El fallo debe revertir la reserva", initial, stateStore.read())
            assertEquals(1, stateStore.restoreCount)
            assertNotNull("El fallo de Play no debe borrar el pendiente", pendingStore.peek())
        } finally {
            pendingStore.clear()
        }
    }

    @Test
    fun launchFailureRollsBackReservationAndReportsFailure() {
        val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
        PendingReviewMomentStore(context).clear()
        val stateStore = RecordingStateStore()
        val manager = FailingLaunchManager(context)
        val outcomes = AtomicReference<ReviewLaunchOutcome?>(null)
        var result: ReviewLaunchResult? = null
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                result = PlayReviewLauncher(
                    context = context,
                    usageStore = emptyUsage,
                    stateStore = stateStore,
                    manager = manager,
                    versionCode = 24,
                    clock = { now },
                ).maybeLaunch(activity, eligibleInput()) { outcomes.set(it) }
            }
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        }
        assertEquals(ReviewLaunchResult.STARTED, result)
        assertEquals(ReviewLaunchOutcome.FAILED, awaitOutcome(outcomes))
        assertEquals(1, manager.requestCount.get())
        assertEquals(1, stateStore.restoreCount)
        assertEquals(ReviewPromptState(), stateStore.read())
    }

    @Test
    fun synchronousRequestExceptionRollsBackAndReportsFailure() {
        val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
        PendingReviewMomentStore(context).clear()
        val stateStore = RecordingStateStore()
        val manager = ThrowingRequestManager()
        val outcomes = AtomicReference<ReviewLaunchOutcome?>(null)
        var result: ReviewLaunchResult? = null
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                result = PlayReviewLauncher(
                    context = context,
                    usageStore = emptyUsage,
                    stateStore = stateStore,
                    manager = manager,
                    versionCode = 24,
                    clock = { now },
                ).maybeLaunch(activity, eligibleInput()) { outcomes.set(it) }
            }
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        }
        assertEquals(ReviewLaunchResult.FAILED, result)
        assertEquals(ReviewLaunchOutcome.FAILED, awaitOutcome(outcomes))
        assertEquals(1, manager.requestCount.get())
        assertEquals(1, stateStore.restoreCount)
        assertEquals(ReviewPromptState(), stateStore.read())
    }

    @Test
    fun concurrentLaunchesReserveAndStartOnlyOneFlow() {
        val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
        PendingReviewMomentStore(context).clear()
        val stateStore = RecordingStateStore()
        val manager = PendingRequestManager()
        val outcomes = AtomicReference<ReviewLaunchOutcome?>(null)
        val results: MutableList<ReviewLaunchResult> = Collections.synchronizedList(mutableListOf())
        val activityRef = AtomicReference<Activity?>(null)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activityRef.set(it) }
            val activity: Activity = requireNotNull(activityRef.get())
            val launchers: List<PlayReviewLauncher> = listOf(
                PlayReviewLauncher(
                    context = context,
                    usageStore = emptyUsage,
                    stateStore = stateStore,
                    manager = manager,
                    versionCode = 24,
                    clock = { now },
                ),
                PlayReviewLauncher(
                    context = context,
                    usageStore = emptyUsage,
                    stateStore = stateStore,
                    manager = manager,
                    versionCode = 24,
                    clock = { now },
                ),
            )
            val start = CountDownLatch(1)
            val done = CountDownLatch(launchers.size)
            val threads: List<Thread> = launchers.map { launcher ->
                Thread {
                    try {
                        start.await()
                        results += launcher.maybeLaunch(activity, eligibleInput()) { outcomes.set(it) }
                    } catch (_: InterruptedException) {
                        Thread.currentThread().interrupt()
                    } finally {
                        done.countDown()
                    }
                }.also { it.start() }
            }
            start.countDown()
            assertTrue("Las dos llamadas concurrentes deben terminar", done.await(5, TimeUnit.SECONDS))
            threads.forEach { it.join(5_000L) }
        }
        assertEquals(1, results.count { it == ReviewLaunchResult.STARTED })
        assertEquals(1, results.count { it == ReviewLaunchResult.SKIPPED })
        assertEquals(1, manager.requestCount.get())
        assertEquals(1, stateStore.read().requestCount)
        assertEquals(0, stateStore.restoreCount)
        assertNull(outcomes.get())
    }

    @Test
    fun sharedPreferencesStateStoreRestoresRolledBackReservation() {
        val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
        val preferences = context.getSharedPreferences("pixelpals_review_prompt", Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        try {
            val store = SharedPreferencesReviewPromptStateStore(context)
            val initial = store.read()
            assertEquals(ReviewPromptState(), initial)
            store.recordRequest(1_000L, 24L)
            assertEquals(ReviewPromptState(1_000L, 24L, 1), store.read())
            store.restore(initial)
            assertEquals(ReviewPromptState(), store.read())
        } finally {
            preferences.edit().clear().commit()
        }
    }

    @Test
    fun lostFocusBeforeReviewInfoArrivesDoesNotSpendAnAttempt() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val state = RecordingStateStore()
        val outcome = AtomicReference<ReviewLaunchOutcome?>(null)
        val decisions = mutableListOf<ReviewDecision>()
        var allowed = true
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val launcher = PlayReviewLauncher(context, stateStore = state, usageStore = emptyUsage,
                    manager = FakeReviewManager(context), clock = { now }, canPresent = { allowed },
                    onDecision = { decisions.add(it) })
                assertEquals(ReviewLaunchResult.STARTED,
                    launcher.maybeLaunch(activity, eligibleInput()) { outcome.set(it) })
                allowed = false
            }
            assertEquals(ReviewLaunchOutcome.DEFERRED, awaitOutcome(outcome))
        }
        assertEquals(listOf(ReviewDecision.READY, ReviewDecision.BLOCKED), decisions)
        assertEquals(ReviewPromptState(), state.read())
    }

    @Test
    fun temporaryReservationBlocksAnotherHostWithoutPersistingUntilLaunch() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val first = SharedPreferencesReviewPromptStateStore(context, simulated = true)
        val second = SharedPreferencesReviewPromptStateStore(context, simulated = true)
        val original = first.read()
        val prefs = context.getSharedPreferences("pixelpals_review_simulated", Context.MODE_PRIVATE)
        try {
            first.reserve(now, 59)
            assertEquals(original.requestCount + 1, second.read().requestCount)
            assertEquals(original.requestCount, prefs.getInt("request_count", 0))
            first.confirmLaunch()
            assertEquals(original.requestCount + 1, prefs.getInt("request_count", 0))
        } finally {
            first.restore(original)
        }
    }

    private fun eligibleInput(): ReviewPromptInput = ReviewPromptInput(
        moment = ReviewMoment.EXPEDITION_REWARD,
        firstSeenAt = now - TimeUnit.DAYS.toMillis(8),
        sessionCount = 5,
        distinctDays = 4,
        bond = 20,
        careStreakDays = 3,
        eventAt = now,
    )

    private fun awaitOutcome(outcomes: AtomicReference<ReviewLaunchOutcome?>): ReviewLaunchOutcome {
        val deadline: Long = SystemClock.elapsedRealtime() + 5_000L
        while (outcomes.get() == null && SystemClock.elapsedRealtime() < deadline) {
            SystemClock.sleep(20L)
        }
        return requireNotNull(outcomes.get()) { "El callback de review no se invocó a tiempo" }
    }

    private class RecordingStateStore(initial: ReviewPromptState = ReviewPromptState()) : ReviewPromptStateStore {
        private var state: ReviewPromptState = initial
        var restoreCount: Int = 0
            private set

        @Synchronized
        override fun read(): ReviewPromptState = state

        @Synchronized
        override fun recordRequest(at: Long, versionCode: Long) {
            state = state.copy(
                lastRequestedAt = at,
                lastVersionCode = versionCode,
                requestCount = state.requestCount + 1,
            )
        }

        @Synchronized
        override fun restore(state: ReviewPromptState) {
            this.state = state
            restoreCount += 1
        }
    }
}

private fun <T> failedTask(error: Exception): Task<T> =
    TaskCompletionSource<T>().apply { setException(error) }.task

private class PendingRequestManager : ReviewManager {
    val requestCount: AtomicInteger = AtomicInteger()

    override fun requestReviewFlow(): Task<ReviewInfo> {
        requestCount.incrementAndGet()
        return TaskCompletionSource<ReviewInfo>().task
    }

    override fun launchReviewFlow(activity: Activity, reviewInfo: ReviewInfo): Task<Void> =
        TaskCompletionSource<Void>().task
}

private class FailingRequestManager : ReviewManager {
    val requestCount: AtomicInteger = AtomicInteger()

    override fun requestReviewFlow(): Task<ReviewInfo> {
        requestCount.incrementAndGet()
        return failedTask<ReviewInfo>(RuntimeException("Play no disponible"))
    }

    override fun launchReviewFlow(activity: Activity, reviewInfo: ReviewInfo): Task<Void> =
        TaskCompletionSource<Void>().task
}

private class ThrowingRequestManager : ReviewManager {
    val requestCount: AtomicInteger = AtomicInteger()

    override fun requestReviewFlow(): Task<ReviewInfo> {
        requestCount.incrementAndGet()
        throw RuntimeException("Play no disponible")
    }

    override fun launchReviewFlow(activity: Activity, reviewInfo: ReviewInfo): Task<Void> =
        TaskCompletionSource<Void>().task
}

private class FailingLaunchManager(context: Context) : ReviewManager {
    private val delegate: FakeReviewManager = FakeReviewManager(context)
    val requestCount: AtomicInteger = AtomicInteger()

    override fun requestReviewFlow(): Task<ReviewInfo> {
        requestCount.incrementAndGet()
        return delegate.requestReviewFlow()
    }

    override fun launchReviewFlow(activity: Activity, reviewInfo: ReviewInfo): Task<Void> =
        failedTask<Void>(RuntimeException("flujo de review fallido"))
}
