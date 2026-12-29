package com.pixelpals.app.feature.store

import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.scrollTo
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import org.hamcrest.Matchers.allOf
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import com.pixelpals.app.MainActivity
import com.pixelpals.app.R
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.services.AppServices
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.stage.PetStageRegistry
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.core.visuals.TrialAppearance
import com.pixelpals.app.data.catalog.CosmeticCatalog
import com.pixelpals.app.data.catalog.CosmeticEffect
import com.pixelpals.app.data.prefs.PetGrowthStore
import com.pixelpals.app.data.prefs.SelectedPetStore
import com.pixelpals.app.data.repository.CoinSpendResult
import com.pixelpals.app.feature.home.CompanionPreferences
import com.pixelpals.app.feature.home.DecorationCatalog
import com.pixelpals.app.feature.home.DecorationKind
import com.pixelpals.app.feature.home.storeLabel
import com.pixelpals.app.feature.home.StoreDecorationAdapter
import com.pixelpals.app.feature.home.StoreDecorationStage
import com.pixelpals.app.navigation.PixelPalsDestination
import com.pixelpals.app.navigation.StoreSection
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StoreShowcaseTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val arguments = InstrumentationRegistry.getArguments()
    private val repo by lazy { AppServices.repository(context) }
    private val device by lazy { UiDevice.getInstance(instrumentation) }

    @Before fun isolate() {
        assumeTrue(context.packageName.endsWith(".backupqarewards"))
        CompanionPreferences(context).hasSeenIntroduction = true
    }

    @Test fun retiredPropsCannotSpendCoins(): Unit = runBlocking {
        val retired = CosmeticCatalog.all(context).filter { it.retired }
        assertEquals(12, retired.size)
        val before = repo.getCoinBalance(null)
        repo.grantCoins(null, 500)
        try {
            for (prop in retired) {
                assertTrue(repo.purchaseCosmeticWithCoins("corgi", prop.id) is CoinSpendResult.Failure)
                assertEquals(before + 500, repo.getCoinBalance(null))
            }
        } finally {
            repo.grantCoins(null, before - repo.getCoinBalance(null))
        }
    }

    @Test fun previouslyPurchasedPropsRemainRemovableWithoutRepurchase(): Unit = runBlocking {
        val crown = requireNotNull(CosmeticCatalog.findById(context, "float_crown"))
        val wand = requireNotNull(CosmeticCatalog.findById(context, "float_wand"))
        val before = repo.getCoinBalance(null)
        SelectedPetStore(context).save(PetType.CORGI)
        repo.grantOwnedProduct(crown.productId, "debug_preview")
        repo.grantOwnedProduct(wand.productId, "debug_preview")
        repo.setEquippedCosmetic("corgi", crown.id)
        val intent = MainActivity.createIntent(context, PixelPalsDestination.STORE, StoreSection.COSMETICS)
        ActivityScenario.launch<MainActivity>(intent).use { screen ->
            await(screen, "current catalog") {
                val list = it.findViewById<RecyclerView>(R.id.storeList) ?: return@await false
                val rows = (list.adapter as? CosmeticCatalogAdapter)?.currentList ?: return@await false
                rows.isNotEmpty() && rows.none { row -> row.stableId == crown.id || row.stableId == wand.id }
            }
            onView(withText(R.string.extra_owned)).perform(click())
            await(screen, "owned props") {
                val list = it.findViewById<RecyclerView>(R.id.storeList)
                val items = (list.adapter as CosmeticCatalogAdapter).currentList.filterIsInstance<CosmeticCatalogRow.Item>()
                val owned = items.filter { row -> row.cosmetic.retired }
                owned.any { row -> row.cosmetic.id == crown.id && row.action == CosmeticAction.EQUIPPED } &&
                    owned.any { row -> row.cosmetic.id == wand.id && row.action == CosmeticAction.EQUIP } &&
                    owned.none { row -> row.action == CosmeticAction.BUY } && !list.isAnimating
            }
            capture("legacy")
            onView(allOf(withText(R.string.store_unequip_button), isDisplayed())).perform(click())
            await(screen, "removed crown") { repo.getCosmeticEquipment("corgi").animated == null }
        }
        assertTrue(repo.isCosmeticOwned(crown.productId))
        assertTrue(repo.isCosmeticOwned(wand.productId))
        assertEquals(before, repo.getCoinBalance(null))
    }

    @Test fun temporaryLookEndsWhileFurnitureIsOpen(): Unit = runBlocking {
        SelectedPetStore(context).save(PetType.CORGI)
        val before = repo.getCoinBalance(null)
        val intent = MainActivity.createIntent(context, PixelPalsDestination.STORE, StoreSection.COSMETICS)
        ActivityScenario.launch<MainActivity>(intent).use { screen ->
            try {
                await(screen, "plain portrait") {
                    val list = it.findViewById<RecyclerView>(R.id.storeList) ?: return@await false
                    val rows = (list.adapter as? CosmeticCatalogAdapter)?.currentList ?: return@await false
                    rows.filterIsInstance<CosmeticCatalogRow.Item>().firstOrNull()?.portrait != null
                }
                TrialAppearance.show(PetType.CORGI, false, 60_000L)
                var dressedIcon: android.graphics.Bitmap? = null
                await(screen, "pass compatibility") {
                    val list = it.findViewById<RecyclerView>(R.id.storeList)
                    val rows = (list.adapter as CosmeticCatalogAdapter).currentList
                    val look = rows.firstOrNull() as? CosmeticCatalogRow.Look ?: return@await false
                    dressedIcon = look.icon
                    val extras = rows.filterIsInstance<CosmeticCatalogRow.Item>()
                    look.temporary && look.action == CosmeticAction.BUY && look.icon != null &&
                        extras.isNotEmpty() && extras.all { row ->
                            row.portrait === look.icon && row.pausedByLook == (row.cosmetic.effect is CosmeticEffect.TintEffect)
                        } && !list.isAnimating
                }
                capture("pass")
                onView(withId(R.id.extraCategory)).perform(click())
                onView(withText(R.string.store_category_tints)).perform(click())
                await(screen, "paused tints") {
                    val list = it.findViewById<RecyclerView>(R.id.storeList)
                    val rows = (list.adapter as CosmeticCatalogAdapter).currentList
                    rows.size > 1 && rows.drop(1).all { row -> row is CosmeticCatalogRow.Item && row.pausedByLook } &&
                        !list.isAnimating
                }
                capture("tints-pass")
                onView(withText(R.string.store_tab_home)).perform(click())
                await(screen, "first furniture row") {
                    val list = it.findViewById<RecyclerView>(R.id.decorList) ?: return@await false
                    val first = list.findViewHolderForAdapterPosition(0)?.itemView ?: return@await false
                    first.findViewById<View>(R.id.decorTry).isShown &&
                        first.findViewById<StoreDecorationStage>(R.id.decorScene).room?.portrait === dressedIcon &&
                        !list.isAnimating && !list.hasPendingAdapterUpdates()
                }
                onView(allOf(withId(R.id.decorTry), isDisplayed())).perform(click())
                fun checkDialog(dressed: Boolean) {
                    var expected: android.graphics.Bitmap? = null
                    await(screen, "room with pass = $dressed") {
                        val stage = it.findViewById<StoreDecorationStage>(R.id.decorScene)
                        expected = stage?.room?.portrait
                        expected != null && (expected === dressedIcon) == dressed && stage?.room?.backdrop != null
                    }
                    onView(withId(R.id.decorScene)).inRoot(isDialog()).check { view, _ ->
                        val dialog = view as StoreDecorationStage
                        assertSame(expected, dialog.room?.portrait)
                        assertNotNull(dialog.room?.backdrop)
                    }
                }
                checkDialog(true)
                capture("room-pass")
                TrialAppearance.show(null, false, 0)
                checkDialog(false)
                capture("room-after-pass")
                pressBack()
                for (kind in DecorationKind.entries) {
                    onView(allOf(withText(kind.storeLabel), androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom(
                        android.widget.Button::class.java))).perform(scrollTo(), click())
                    await(screen, "filter $kind") {
                        val list = it.findViewById<RecyclerView>(R.id.decorList)
                        val rows = (list.adapter as StoreDecorationAdapter).currentList
                        rows.map { row -> row.item } == DecorationCatalog.all.filter { item -> item.kind == kind } &&
                            rows.first().featured && !list.isAnimating
                    }
                    capture("filter-${kind.name.lowercase()}")
                }
                assertFalse(repo.isCosmeticOwned(PetLook.EXPLORER.product))
                assertEquals(before, repo.getCoinBalance(null))
            } finally {
                TrialAppearance.show(null, false, 0)
            }
        }
    }

    @Test fun outfitsAndRoomsAcrossTheRoster(): Unit = runBlocking {
        val pets = arguments.getString("storePets")?.split(",")?.map(PetType::valueOf) ?: PetType.entries
        val before = repo.getCoinBalance(null)
        repo.grantCoins(null, 194 - before)
        try {
            for (pet in pets) {
                repo.getCatalog(pet).single { it.petType == pet }.productId?.let { repo.grantOwnedProduct(it, "debug_preview") }
                assertTrue(repo.isPetUnlocked(pet))
                SelectedPetStore(context).save(pet)
                for (stage in PetStage.entries) {
                    check(PetGrowthStore(context).debugSetStage(pet, stage))
                    check(PetStageRegistry.stageOf(pet) == stage)
                    inspect(pet, stage)
                    assertEquals(194, repo.getCoinBalance(null))
                    assertEquals(stage, PetStageRegistry.stageOf(pet))
                    instrumentation.sendStatus(2, Bundle().apply { putString("showcase", "$pet $stage OK") })
                }
            }
        } finally {
            repo.grantCoins(null, before - repo.getCoinBalance(null))
        }
    }

    private fun inspect(pet: PetType, stage: PetStage) {
        val look = requireNotNull(PetLook.forPet(pet))
        val label = "${pet.name.lowercase()}-${stage.id}"
        val intent = MainActivity.createIntent(context, PixelPalsDestination.STORE, StoreSection.COSMETICS)
        ActivityScenario.launch<MainActivity>(intent).use { screen ->
            await(screen, "extras $label") { activity ->
                val list = activity.findViewById<RecyclerView>(R.id.storeList) ?: return@await false
                val rows = (list.adapter as? CosmeticCatalogAdapter)?.currentList ?: return@await false
                val first = rows.firstOrNull() as? CosmeticCatalogRow.Look ?: return@await false
                val extras = rows.filterIsInstance<CosmeticCatalogRow.Item>()
                assertFalse(extras.any { it.cosmetic.retired })
                first.look == look && first.stage == stage && first.icon != null &&
                    extras.firstOrNull()?.portrait != null && !list.isAnimating &&
                    list.findViewById<ImageView>(R.id.lookIcon)?.drawable != null &&
                    list.findViewById<TextView>(R.id.lookTitle)?.text == activity.getString(look.title)
            }
            capture("$label-extras")
            if (pet == PetType.CORGI && stage == PetStage.BABY) {
                onView(withText(R.string.extra_affordable)).perform(click())
                await(screen, "affordable") {
                    val list = it.findViewById<RecyclerView>(R.id.storeList)
                    val rows = (list.adapter as CosmeticCatalogAdapter).currentList
                    rows.isNotEmpty() && rows.none { row -> row is CosmeticCatalogRow.Look } && !list.isAnimating
                }
                capture("affordable")
                onView(allOf(withText(R.string.extra_all), isDisplayed())).perform(click())
            }
            onView(withText(R.string.store_tab_home)).perform(click())
            await(screen, "room $label") { activity ->
                val list = activity.findViewById<RecyclerView>(R.id.decorList) ?: return@await false
                val rows = (list.adapter as? StoreDecorationAdapter)?.currentList ?: return@await false
                val art = rows.firstOrNull()?.room ?: return@await false
                art.pet == pet && art.stage == stage && art.portrait != null && art.backdrop != null &&
                    list.isShown && !list.isAnimating && list.findViewById<View>(R.id.decorScene)?.isShown == true
            }
            capture("$label-home")
            if (pet == PetType.CORGI && stage == PetStage.BABY) {
                onView(withText(R.string.decoration_toys)).perform(click())
                await(screen, "toys") {
                    val list = it.findViewById<RecyclerView>(R.id.decorList)
                    val rows = (list.adapter as StoreDecorationAdapter).currentList
                    rows.firstOrNull()?.item?.id == "ball" && !list.isAnimating
                }
                capture("toys")
                onView(withText(R.string.decor_yarn)).perform(click())
                capture("try-yarn")
                pressBack()
            }
        }
    }

    private fun await(screen: ActivityScenario<MainActivity>, label: String, condition: (MainActivity) -> Boolean) {
        repeat(120) {
            var ready = false
            screen.onActivity { ready = condition(it) }
            if (ready) return
            Thread.sleep(80)
        }
        fail("Timed out waiting for $label")
    }

    private fun capture(name: String) {
        if (arguments.getString("storeScreenshots") != "true") return
        Thread.sleep(450)
        assertEquals(context.packageName, device.currentPackageName)
        val directory = File(context.getExternalFilesDir(null), "showcase").apply { mkdirs() }
        assertTrue(device.takeScreenshot(File(directory, "$name.png")))
    }
}
