package com.pixelpals.app

import android.content.Context
import android.widget.Button
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.material.tabs.TabLayout
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.data.prefs.SelectedPetStore
import com.pixelpals.app.database.AppDatabase
import com.pixelpals.app.feature.store.StoreFragment
import com.pixelpals.app.feature.store.StoreNoticeType
import com.pixelpals.app.navigation.PixelPalsDestination
import com.pixelpals.app.navigation.StoreSection
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StoreRestoreFlowTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun setUp() {
        AppDatabase.getDatabase(context).clearAllTables()
        context.getSharedPreferences("pixelpals_selection", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("pixelpals_cosmetics", Context.MODE_PRIVATE).edit().clear().commit()
        SelectedPetStore(context).save(PetType.CORGI)
    }

    @After
    fun tearDown() {
        scenario?.close()
    }

    @Test
    fun storeNoLongerHasPetsTab() {
        scenario = ActivityScenario.launch(
            MainActivity.createIntent(context, PixelPalsDestination.STORE, StoreSection.COSMETICS),
        )
        awaitStateReady()
        scenario!!.onActivity { activity ->
            val tabs: TabLayout = activity.findViewById(R.id.storeTabs)
            val titles: List<String> = (0 until tabs.tabCount).map { tabs.getTabAt(it)?.text?.toString().orEmpty() }
            assertFalse("Store must not duplicate the Pals catalog", titles.any { it.equals("Mascotas", true) || it.equals("Pets", true) })
            assertTrue(titles.isNotEmpty())
        }
    }

    @Test
    fun restoreButtonReportsEmptyResultAndKeepsItAfterRecreation() {
        scenario = ActivityScenario.launch(
            MainActivity.createIntent(context, PixelPalsDestination.STORE, StoreSection.COSMETICS),
        )
        awaitStateReady()
        scenario!!.onActivity { activity ->
            val button: Button = activity.findViewById(R.id.btnRestorePurchases)
            assertTrue(button.isShown)
            assertTrue(button.isEnabled)
            button.performClick()
        }
        val deadline: Long = System.currentTimeMillis() + 10_000
        var restored: Boolean = false
        while (!restored && System.currentTimeMillis() < deadline) {
            scenario!!.onActivity { activity ->
                val store = activity.supportFragmentManager
                    .findFragmentByTag(PixelPalsDestination.STORE.fragmentTag) as StoreFragment
                restored = store.getStoreViewModel().uiState.value.notice?.type == StoreNoticeType.NOTHING_TO_RESTORE
            }
            if (!restored) Thread.sleep(50)
        }
        assertTrue("Manual restoration must report its result", restored)
        scenario!!.recreate()
        awaitStateReady()
        scenario!!.onActivity { activity ->
            val message: TextView = activity.findViewById(R.id.txtStoreStatus)
            assertTrue(message.isShown)
            assertTrue(message.text == activity.getString(R.string.store_restore_nothing))
            assertTrue(activity.findViewById<Button>(R.id.btnRestorePurchases).isEnabled)
        }
    }

    private fun awaitStateReady() {
        val deadline: Long = System.currentTimeMillis() + 10_000
        while (System.currentTimeMillis() < deadline) {
            var isReady: Boolean = false
            scenario!!.onActivity { activity ->
                val store: StoreFragment = activity.supportFragmentManager
                    .findFragmentByTag(PixelPalsDestination.STORE.fragmentTag) as StoreFragment
                isReady = !store.getStoreViewModel().uiState.value.isInitialLoading
            }
            if (isReady) return
            Thread.sleep(100)
        }
        throw AssertionError("The store did not finish loading")
    }
}