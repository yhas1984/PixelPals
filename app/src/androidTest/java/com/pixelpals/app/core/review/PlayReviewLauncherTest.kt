package com.pixelpals.app.core.review

import android.app.Dialog
import android.content.Context
import android.content.ContextWrapper
import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.BuildConfig
import com.pixelpals.app.CompanionSettingsActivity
import com.pixelpals.app.R
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlayReviewLauncherTest {
    private val app = InstrumentationRegistry.getInstrumentation().targetContext
    private val store = ReviewInvitationStore(app)

    @Before
    fun isolated() {
        assumeTrue(BuildConfig.DEBUG && app.packageName == "com.pixelpals.app.backupqareview")
        app.getSharedPreferences("pixelpals_review_prompt", Context.MODE_PRIVATE).edit().clear().commit()
    }

    private fun exercise(action: Int, listingAvailable: Boolean, preview: Boolean = false): Boolean {
        var requested = false
        val portrait = runBlocking { ReviewPortrait.load(app) }
        ActivityScenario.launch(CompanionSettingsActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val dialog: Dialog = checkNotNull(ReviewInvitation(activity) {
                    requested = true
                    listingAvailable
                }.show(portrait, preview))
                assertTrue(dialog.isShowing)
                if (action == 0) dialog.cancel() else dialog.findViewById<android.view.View>(action).performClick()
                assertEquals(action == R.id.reviewOpen && !listingAvailable, dialog.isShowing)
                dialog.dismiss()
            }
        }
        return requested
    }

    @Test fun cancelDoesNotOpenStoreOrDisableInvitations() {
        assertFalse(exercise(0, true))
        assertFalse(store.read().stopped)
    }

    @Test fun laterDoesNotSpendAnotherAttempt() {
        store.recordShown(1_800_000_000_000)
        assertFalse(exercise(R.id.reviewLater, true))
        assertEquals(1, store.read().requestCount)
        assertFalse(store.read().stopped)
    }

    @Test fun neverPersistsAcrossRecreation() {
        assertFalse(exercise(R.id.reviewNever, true))
        assertTrue(ReviewInvitationStore(app).read().stopped)
    }

    @Test fun openingListingStopsInvitations() {
        assertTrue(exercise(R.id.reviewOpen, true))
        assertTrue(ReviewInvitationStore(app).read().stopped)
    }

    @Test fun unavailableListingKeepsDialogOpen() {
        assertTrue(exercise(R.id.reviewOpen, false))
        assertFalse(store.read().stopped)
    }

    @Test fun previewDoesNotWriteChoices() {
        assertTrue(exercise(R.id.reviewOpen, true, preview = true))
        assertEquals(ReviewPromptState(), store.read())
    }

    @Test fun debugOpensPublicListingAndFallsBackToBrowser() {
        val attempts = mutableListOf<String>()
        val fake = object : ContextWrapper(app) {
            override fun startActivity(intent: Intent) {
                assertEquals(Intent.ACTION_VIEW, intent.action)
                attempts.add(requireNotNull(intent.dataString))
                if (intent.scheme == "market") throw ActivityNotFoundException()
            }
        }
        assertTrue(PlayReviewLauncher.openStoreListing(fake))
        assertEquals(listOf("market://details?id=com.pixelpals.app",
            "https://play.google.com/store/apps/details?id=com.pixelpals.app"), attempts)
    }

    @Test fun previousReleaseCountSurvivesUpdate() {
        app.getSharedPreferences("pixelpals_review_prompt", Context.MODE_PRIVATE).edit()
            .putInt("request_count", 2).putLong("last_requested_at", 1_798_000_000_000).commit()
        assertEquals(2, store.read().requestCount)
        store.recordShown(1_800_000_000_000)
        assertEquals(3, store.read().requestCount)
    }
}
