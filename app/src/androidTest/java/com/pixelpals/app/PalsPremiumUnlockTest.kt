package com.pixelpals.app

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.data.catalog.CatalogItemState
import com.pixelpals.app.data.prefs.SelectedPetStore
import com.pixelpals.app.data.repository.PixelPalsRepository
import com.pixelpals.app.database.AppDatabase
import com.pixelpals.app.navigation.PixelPalsDestination
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PalsPremiumUnlockTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context: Context = instrumentation.targetContext
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun setUp() {
        AppDatabase.getDatabase(context).clearAllTables()
        context.getSharedPreferences("pixelpals_selection", Context.MODE_PRIVATE).edit().clear().commit()
        SelectedPetStore(context).save(PetType.CORGI)
        runBlocking { PixelPalsRepository(context).grantCoins(petType = null, amount = 1_000) }
    }

    @After
    fun tearDown() {
        scenario?.close()
    }

    @Test
    fun premiumPetUnlocksDirectlyFromPalsAndCanBeChosen() {
        val petName: String = context.getString(PetType.TARO.displayNameResId)
        scenario = ActivityScenario.launch(MainActivity.createIntent(context, PixelPalsDestination.PETS))
        awaitPalsReady()
        val unlock: Button = awaitPetButton(petName)
        assertEquals(context.getString(R.string.selection_unlock_button), unlock.text.toString())
        instrumentation.runOnMainSync { unlock.performClick() }
        onView(withId(android.R.id.button1))
            .inRoot(isDialog())
            .check(matches(isDisplayed()))
            .perform(click())
        awaitOwnedPet(petName)
        scenario!!.onActivity { activity ->
            assertNotNull("Pals must stay in place instead of redirecting to the store", activity.findViewById<View>(R.id.catalogList))
        }
        val choose: Button = awaitSelectionButton(petName)
        assertEquals(context.getString(R.string.selection_choose_button), choose.text.toString())
    }

    private fun awaitPalsReady() {
        awaitCondition("Pals did not finish loading") { activity ->
            val list: RecyclerView = activity.findViewById(R.id.catalogList)
            val adapter: PetCatalogAdapter = list.adapter as? PetCatalogAdapter ?: return@awaitCondition false
            !list.isLayoutRequested && adapter.currentList.isNotEmpty()
        }
    }

    private fun awaitOwnedPet(petName: String) {
        awaitCondition("Unlocked pet was not refreshed in Pals") { activity ->
            val list: RecyclerView = activity.findViewById(R.id.catalogList)
            val adapter: PetCatalogAdapter = list.adapter as? PetCatalogAdapter ?: return@awaitCondition false
            adapter.currentList.any { row -> row.item.displayName == petName && row.item.state == CatalogItemState.OWNED }
        }
    }

    private fun awaitSelectionButton(petName: String): Button {
        var result: Button? = null
        awaitCondition("Unlocked pet action was not rendered in Pals") { activity ->
            val list: RecyclerView = activity.findViewById(R.id.catalogList)
            val adapter: PetCatalogAdapter = list.adapter as? PetCatalogAdapter ?: return@awaitCondition false
            val targetPosition: Int = adapter.currentList.indexOfFirst { row -> row.item.displayName == petName }
            if (targetPosition < 0) return@awaitCondition false
            list.scrollToPosition(targetPosition)
            result = findPetButton(list, petName)
            result != null
        }
        return requireNotNull(result)
    }

    private fun awaitPetButton(petName: String): Button {
        var result: Button? = null
        awaitCondition("Premium pet action was not rendered") { activity ->
            val list: RecyclerView = activity.findViewById(R.id.catalogList)
            val adapter: PetCatalogAdapter = list.adapter as? PetCatalogAdapter ?: return@awaitCondition false
            val targetPosition: Int = adapter.currentList.indexOfFirst { row -> row.item.displayName == petName }
            if (targetPosition < 0) return@awaitCondition false
            list.scrollToPosition(targetPosition)
            result = findPetButton(list, petName)
            result != null
        }
        return requireNotNull(result)
    }

    private fun findPetButton(root: View, petName: String): Button? {
        if (root is Button && root.id == R.id.btnPetAction) {
            val card: ViewGroup? = root.parent as? ViewGroup
            val title: TextView? = card?.findViewById(R.id.txtPetName)
            if (title?.text?.toString() == petName) return root
        }
        if (root is ViewGroup) {
            for (index in 0 until root.childCount) {
                findPetButton(root.getChildAt(index), petName)?.let { return it }
            }
        }
        return null
    }

    private fun awaitCondition(message: String, condition: (MainActivity) -> Boolean) {
        val deadline: Long = System.currentTimeMillis() + 20_000
        while (System.currentTimeMillis() < deadline) {
            var matched: Boolean = false
            scenario!!.onActivity { activity -> matched = condition(activity) }
            if (matched) return
            instrumentation.waitForIdleSync()
            Thread.sleep(100)
        }
        throw AssertionError(message)
    }
}