package com.pixelpals.app.core.review

import android.app.AlertDialog
import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import android.view.View
import androidx.core.view.drawToBitmap
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.BuildConfig
import com.pixelpals.app.CompanionSettingsActivity
import com.pixelpals.app.MainActivity
import com.pixelpals.app.R
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.care.scene.CareSceneMode
import com.pixelpals.app.core.care.scene.CareSceneOrigin
import com.pixelpals.app.core.care.scene.CareScenePhase
import com.pixelpals.app.core.care.scene.CareSceneRequest
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.services.AppServices
import com.pixelpals.app.data.prefs.SelectedPetStore
import com.pixelpals.app.database.AppDatabase
import com.pixelpals.app.database.PetBondEntity
import com.pixelpals.app.database.PetStatusEntity
import com.pixelpals.app.feature.home.CompanionPreferences
import com.pixelpals.app.navigation.PixelPalsDestination
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReviewJourneyTest {
    /** Seeds a synthetic history and game progress. Only run on the disposable QA application ID. */
    @Test
    fun overlayMemoryWaitsForHomeAndAFreeWindowThenShowsOneInvitation() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        assumeTrue(BuildConfig.DEBUG && app.packageName == "com.pixelpals.app.backupqareview")
        val pending = PendingReviewMomentStore(app)
        val invitations = ReviewInvitationStore(app)
        val diag = ReviewDiagnostics(app)
        val now = System.currentTimeMillis()
        val usage = ReviewUsageStore(app)
        app.getSharedPreferences("pixelpals_review_usage", Context.MODE_PRIVATE).edit().clear().commit()
        app.getSharedPreferences("pixelpals_review_prompt", Context.MODE_PRIVATE).edit().clear().commit()
        usage.recordSession(now - TimeUnit.DAYS.toMillis(2))
        usage.recordSession(now - TimeUnit.DAYS.toMillis(1))
        CompanionPreferences(app).hasSeenIntroduction = true
        SelectedPetStore(app).save(PetType.CORGI)
        runBlocking {
            AppServices.companions(app).adopt(PetType.CORGI, "Corgi")
            AppDatabase.getDatabase(app).petBondDao().upsert(PetBondEntity("corgi", bondPoints = 10))
            // The seeded pet has not been touched in the one-minute bond reward cooldown.
            AppDatabase.getDatabase(app).petStatusDao().upsert(PetStatusEntity("corgi", lastInteractionAt = now - 120_000L))
            val care = AppServices.careScenes(app)
            val request = CareSceneRequest("review-qa", "overlay", PetType.CORGI, CareSceneAction.PET,
                CareSceneOrigin.OVERLAY, CareSceneMode.MANUAL)
            assertTrue(care.start(request))
            care.complete(request.id)
            withTimeout(5000) { care.session.first { it?.phase == CareScenePhase.FINISHED } }
            care.cancel(request.owner)
        }
        assertEquals(ReviewMoment.MEMORY_UNLOCKED, pending.peek()?.moment)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { it.navigate(PixelPalsDestination.STORE, null) }
            SystemClock.sleep(2400)
            assertEquals(0, invitations.read().requestCount)
            lateinit var dialog: AlertDialog
            scenario.onActivity {
                it.navigate(PixelPalsDestination.HOME, null)
                dialog = AlertDialog.Builder(it).setMessage("QA").show()
            }
            SystemClock.sleep(2400)
            assertNotNull(pending.peek())
            assertEquals(0, invitations.read().requestCount)
            scenario.onActivity { dialog.dismiss() }
            waitUntil(app) { pending.peek() == null }
            assertEquals(1, invitations.read().requestCount)
            onView(withText(R.string.review_later)).inRoot(isDialog()).perform(click())
            assertFalse(invitations.read().stopped)
            // A successful room action goes through the same coordinator, even without a panel callback.
            runBlocking {
                val care = AppServices.careScenes(app)
                val request = CareSceneRequest("review-qa-room", "room", PetType.CORGI, CareSceneAction.PLAY,
                    CareSceneOrigin.ROOM, CareSceneMode.MANUAL)
                assertTrue(care.start(request))
                care.complete(request.id)
                withTimeout(5000) { care.session.first { it?.phase == CareScenePhase.FINISHED } }
                care.cancel(request.owner)
            }
            assertEquals(ReviewMoment.CARE_COMPLETED, pending.peek()?.moment)
            pending.record(ReviewMoment.EVOLUTION, "corgi")
            waitUntil(app) { diag.summary(app).contains(app.getString(R.string.review_cooldown)) }
            assertEquals(1, invitations.read().requestCount)
        }
        ActivityScenario.launch(CompanionSettingsActivity::class.java).use { scenario ->
            var focused = false
            waitUntil(app) {
                scenario.onActivity { focused = it.hasWindowFocus() }
                focused
            }
            scenario.onActivity { assertTrue(it.findViewById<View>(R.id.btnRateApp).performLongClick()) }
            onView(withText(R.string.review_title)).inRoot(isDialog()).check { view, error ->
                if (error != null) throw error
                val bitmap = view.rootView.drawToBitmap()
                app.openFileOutput("review.png", Context.MODE_PRIVATE).use {
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
                }
                bitmap.recycle()
            }
            onView(withText(R.string.review_preview)).inRoot(isDialog()).perform(click())
            val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
            assertTrue(device.wait(Until.hasObject(By.res(app.packageName, "reviewNever")), 5_000L))
            onView(withText(R.string.review_never)).inRoot(isDialog()).perform(click())
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        }
        assertEquals(ReviewMoment.EVOLUTION, pending.peek()?.moment)
        assertFalse(invitations.read().stopped)
        assertEquals(1, invitations.read().requestCount)
    }

    private fun waitUntil(context: Context, condition: () -> Boolean) {
        val deadline = SystemClock.elapsedRealtime() + 15000L
        while (!condition() && SystemClock.elapsedRealtime() < deadline) SystemClock.sleep(100)
        assertTrue(ReviewDiagnostics(context).summary(context), condition())
    }
}
