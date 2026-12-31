package com.pixelpals.app.feature.store

import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.inspector.WindowInspector
import android.widget.Button
import android.widget.TextView
import androidx.core.view.descendants
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.pressBack
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import com.pixelpals.app.BuildConfig
import com.pixelpals.app.MainActivity
import com.pixelpals.app.R
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.services.AppServices
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.stage.PetStageRegistry
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.data.prefs.PetGrowthStore
import com.pixelpals.app.data.prefs.SelectedPetStore
import com.pixelpals.app.feature.home.CompanionPreferences
import com.pixelpals.app.feature.home.StoreDecorationAdapter
import com.pixelpals.app.navigation.PixelPalsDestination
import com.pixelpals.app.navigation.StoreSection
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Records the actual five store surfaces for the plain and equipped versions of every stage. */
@SdkSuppress(minSdkVersion = 29)
class StoreRosterTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val args = InstrumentationRegistry.getArguments()
    private val context = instrumentation.targetContext
    private val device by lazy { UiDevice.getInstance(instrumentation) }
    private val repository by lazy { AppServices.repository(context) }
    private lateinit var screen: ActivityScenario<MainActivity>

    @Test fun allFiveSurfaces(): Unit = runBlocking {
        assumeTrue(BuildConfig.DEBUG && context.packageName == "com.pixelpals.app.debug.backupqarewards")
        assumeTrue(args.getString("roster") == "true" && args.getString("disposablePackage") == context.packageName)
        CompanionPreferences(context).hasSeenIntroduction = true
        val pets = args.getString("storePets")?.split(",")?.map(PetType::valueOf) ?: PetType.entries
        val initial = repository.getCoinBalance(null)
        repository.grantCoins(null, 194 - initial)
        try {
            for (pet in pets) {
                val look = requireNotNull(PetLook.forPet(pet))
                repository.getCatalog(pet).single { it.petType == pet }.productId?.let {
                    repository.grantOwnedProduct(it, "debug_preview")
                }
                check(repository.isPetUnlocked(pet))
                SelectedPetStore(context).save(pet)
                repository.setEquippedCosmetic(pet.name.lowercase(), null)
                for (dressed in listOf(false, true)) {
                    if (dressed) repository.grantOwnedProduct(look.product, "debug_preview")
                    if (dressed || look.equipped()) repository.equipLook(pet, look, dressed)
                    for (age in PetStage.entries) {
                        check(PetGrowthStore(context).debugSetStage(pet, age))
                        val id = "${pet.name.lowercase()}-${age.id}-" + if (dressed) "look" else "plain"
                        inspect(look, age, dressed, id)
                        assertEquals(194, repository.getCoinBalance(null))
                        assertEquals(age, PetStageRegistry.stageOf(pet))
                        assertEquals(dressed, look.equipped())
                        instrumentation.sendStatus(2, Bundle().apply { putString("roster", id) })
                    }
                }
                repository.equipLook(pet, look, false)
            }
        } finally {
            repository.grantCoins(null, initial - repository.getCoinBalance(null))
        }
    }

    private fun inspect(look: PetLook, age: PetStage, dressed: Boolean, id: String) {
        val intent = MainActivity.createIntent(context, PixelPalsDestination.STORE, StoreSection.COSMETICS)
        ActivityScenario.launch<MainActivity>(intent).use {
            screen = it
            await("$id extras") { a ->
                val list = a.findViewById<RecyclerView>(R.id.storeList) ?: return@await false
                val rows = (list.adapter as? CosmeticCatalogAdapter)?.currentList ?: return@await false
                val first = rows.firstOrNull() as? CosmeticCatalogRow.Look ?: return@await false
                val extras = rows.filterIsInstance<CosmeticCatalogRow.Item>()
                val state = a.store().getStoreViewModel().uiState.value
                state.selectedPet == look.pet && (state.equippedLook == look) == dressed && state.balance == 194 &&
                    first.look == look && first.stage == age && first.icon != null && first.enabled &&
                    extras.isNotEmpty() && extras.all { extra -> extra.portrait != null && !extra.cosmetic.retired } &&
                    (!dressed || extras.all { extra -> (extra.portrait === first.icon) == !extra.pausedByLook }) &&
                    list.findViewById<Button>(R.id.openExplorer)?.isEnabled == true &&
                    !list.isAnimating && !list.hasPendingAdapterUpdates()
            }
            lateinit var pose: android.graphics.Bitmap
            screen.onActivity { a ->
                val extras = a.findViewById<RecyclerView>(R.id.storeList).adapter as CosmeticCatalogAdapter
                pose = requireNotNull(extras.currentList.filterIsInstance<CosmeticCatalogRow.Item>().first().portrait)
                val owned = look in a.store().getStoreViewModel().uiState.value.ownedLooks
                if (!dressed && !owned && a.resources.configuration.fontScale > 1.3f &&
                    a.resources.configuration.screenHeightDp >= 640 && look.price > 194) {
                    for (field in listOf(R.id.lookStatus, R.id.lookGap)) {
                        val view = a.findViewById<View>(field)
                        val rect = android.graphics.Rect()
                        assertTrue("$id missing price or shortfall", view.getGlobalVisibleRect(rect))
                        assertEquals("$id clipped price or shortfall", view.height, rect.height())
                    }
                }
            }
            capture("$id-extras")
            screen.onActivity { a -> assertTrue(a.findViewById<Button>(R.id.openExplorer).performClick()) }
            await("$id preview") {
                val room = WindowInspector.getGlobalWindowViews().filterIsInstance<ViewGroup>()
                    .flatMap { root -> root.descendants.filterIsInstance<LookFittingRoom>().toList() }.singleOrNull()
                room?.ready == true && room.look == look && room.previewStage == age && room.isShown
            }
            capture("$id-fitting")
            pressBack()
            screen.onActivity { a -> a.findViewById<View>(R.id.storeWalletCard).performClick() }
            await("$id earn") { a ->
                a.findViewById<TextView>(R.id.dailyProgressLabel)?.let { label ->
                    label.isShown && label.text.contains("58")
                } == true && a.findViewById<View>(R.id.earnCoins).isSelected
            }
            capture("$id-earn")
            screen.onActivity { a -> a.findViewById<View>(R.id.buyCoins).performClick() }
            await("$id buy") { a ->
                val list = a.findViewById<RecyclerView>(R.id.coinList)
                val items = (list.adapter as CoinPackAdapter).currentList
                items.size == 4 && items.all { item -> item.isEnabled && item.formattedPrice != null } &&
                    list.isShown && !list.isAnimating && list.childCount == 4
            }
            capture("$id-buy")
            screen.onActivity { a -> a.store().selectSection(StoreSection.DECORATIONS) }
            await("$id home") { a ->
                val list = a.findViewById<RecyclerView>(R.id.decorList) ?: return@await false
                val rows = (list.adapter as? StoreDecorationAdapter)?.currentList ?: return@await false
                val room = rows.firstOrNull()?.room ?: return@await false
                rows.size > 1 && rows.drop(1).all { it.room.portrait == null && it.room.backdrop == null } &&
                    room.pet == look.pet && room.stage == age && room.portrait != null && room.portrait === pose &&
                    room.backdrop != null && list.isShown && !list.isAnimating && !list.hasPendingAdapterUpdates()
            }
            screen.onActivity { activity ->
                val list = activity.findViewById<RecyclerView>(R.id.decorList)
                // Large text may leave only the featured row visible on a compact screen.
                assertNotNull("$id missing room", list.findViewHolderForAdapterPosition(0))
                val adapter = requireNotNull(list.adapter)
                assertNotEquals("$id missing thumbnail layout", adapter.getItemViewType(0), adapter.getItemViewType(1))
                for (index in 0 until list.childCount) {
                    val card = list.getChildAt(index)
                    assertEquals("$id extra room in furniture card", list.getChildAdapterPosition(card) == 0,
                        card.findViewById<View>(R.id.decorScene) != null)
                }
            }
            capture("$id-home")
        }
    }

    private fun MainActivity.store() = supportFragmentManager
        .findFragmentByTag(PixelPalsDestination.STORE.fragmentTag) as StoreFragment

    private fun await(label: String, condition: (MainActivity) -> Boolean) {
        repeat(210) {
            var ready = false
            screen.onActivity { ready = condition(it) }
            if (ready) return
            Thread.sleep(60)
        }
        fail("Timeout waiting for $label")
    }

    private fun capture(name: String) {
        if (args.getString("storeScreenshots") != "true") return
        Thread.sleep(215)
        assertEquals(context.packageName, device.currentPackageName)
        val directory = File(context.getExternalFilesDir(null), "roster").apply { mkdirs() }
        assertTrue(device.takeScreenshot(File(directory, "$name.png")))
    }
}
