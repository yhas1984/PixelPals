package com.pixelpals.app.feature.store

import android.app.Application
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Process
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import androidx.appcompat.view.ContextThemeWrapper
import androidx.core.view.descendants
import androidx.lifecycle.ViewModelStore
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.BuildConfig
import com.pixelpals.app.R
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.services.AppServices
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.CorgiWardrobe
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.core.visuals.TrialAppearance
import com.pixelpals.app.core.visuals.WardrobeStorage
import com.pixelpals.app.data.backup.ProgressBackupManager
import com.pixelpals.app.data.prefs.PetGrowthStore
import com.pixelpals.app.data.prefs.SelectedPetStore
import com.pixelpals.app.data.repository.CoinQuote
import com.pixelpals.app.data.repository.CoinSpendResult
import java.io.File
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test

/** Only the disposable application may receive test coins. No activity, ad or Play checkout. */
class BomberoStoreTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val repo by lazy { AppServices.repository(context) }
    private val output by lazy { File(context.cacheDir, "tienda").apply { mkdirs() } }
    private val pet = PetType.CORGI
    private val explorer = PetLook.EXPLORER
    private val suit = PetLook.FIREFIGHTER

    @Before fun isolated() {
        assumeTrue(BuildConfig.DEBUG && context.packageName == "com.pixelpals.app.backupqabombero6")
    }

    private fun selected(look: PetLook?) {
        check(PetLook.savedFor(pet) == look)
        check(PetLook.allFor(pet).filter { it.equipped() } == listOfNotNull(look))
        check(PetLook.selected(pet) == (look != null))
        check(WardrobeStorage.preferences(context).getBoolean("corgi_explorer", false) == (look == explorer))
    }

    private fun capture(view: View, name: String) {
        // Detached roots must resolve relative drawables like the price coin.
        view.layoutDirection = view.resources.configuration.layoutDirection
        val width = (view.resources.displayMetrics.widthPixels * .91f).toInt()
        view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        view.layout(0, 0, width, view.measuredHeight)
        val image = Bitmap.createBitmap(width, view.height, Bitmap.Config.ARGB_8888)
        try {
            view.draw(Canvas(image))
            File(output, "$name.png").outputStream().use { check(image.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        } finally {
            image.recycle()
        }
    }

    @Test fun fittingAndPurchase(): Unit = runBlocking {
        check(!repo.isProductOwned(suit.product) && !repo.isProductOwned(explorer.product))
        SelectedPetStore(context).save(pet)
        val growth = PetGrowthStore(context)
        check(growth.debugSetStage(pet, PetStage.BABY))
        repo.grantCoins(null, 449 - repo.getCoinBalance(null))
        check(repo.purchaseLook(pet, explorer) == CoinSpendResult.Purchased)
        // Simulate the pre-catalogue selection, then let the store materialize the product ID.
        val prefs = WardrobeStorage.preferences(context)
        check(prefs.edit().remove("product/CORGI").putBoolean("corgi_explorer", true).commit())
        CorgiWardrobe.restore(context)
        selected(explorer)
        repo.getStoreCatalog(pet)
        check(prefs.getString("product/CORGI", null) == explorer.product)
        check(repo.purchaseLook(pet, suit) == CoinSpendResult.InsufficientFunds)
        check(repo.purchaseLook(PetType.GINGER, suit) is CoinSpendResult.Failure)
        check(runCatching { repo.equipLook(pet, suit, true) }.isFailure)
        check(repo.getCoinBalance(null) == 249)
        try {
            TrialAppearance.show(suit, false, 60_000)
            check(!repo.isProductOwned(suit.product) && suit.equipped() && !explorer.equipped())
            check(PetLook.savedFor(pet) == explorer)
        } finally {
            TrialAppearance.show(null, false, 0)
        }
        selected(explorer)
        repo.grantCoins(null, 38)
        check(repo.purchaseLook(pet, suit, CoinQuote(286, suit.price)) == CoinSpendResult.QuoteChanged)
        check(repo.getCoinBalance(null) == 287)
        withContext(Dispatchers.Main) {
            val config = Configuration(context.resources.configuration).apply { setLocale(Locale.forLanguageTag("es-ES")) }
            val ui = ContextThemeWrapper(context.createConfigurationContext(config), R.style.Theme_PixelPals)
            val model = StoreViewModel(context.applicationContext as Application)
            val store = ViewModelStore().apply { put("shop", model) }
            val portraits = StorePortraits(ui, this)
            val opened = mutableListOf<PetLook>()
            var buys = 0
            val room = LookFittingRoom(ui, this, PetStage.BABY, suit, { action, balance ->
                if (action == CosmeticAction.BUY) buys++
                model.changeLook(suit, action, balance)
            }, { error("Unexpected wallet") })
            val actor = room.descendants.filterIsInstance<FrameFittingModel>().single()
            val clock = actor.javaClass.getDeclaredField("elapsed").apply { isAccessible = true }
            suspend fun settle(expected: CosmeticAction) {
                withTimeout(12_000) {
                    while (true) {
                        val state = model.uiState.value
                        if (!state.isInitialLoading && !state.isRefreshing && state.activeOperation == null &&
                            state.lookAction(suit) == expected && room.ready) {
                            room.render(state)
                            break
                        }
                        delay(25)
                    }
                }
            }
            fun press(id: Int, vararg args: Int) {
                val label = ui.getString(id, *args.toTypedArray())
                val target = room.descendants.filterIsInstance<Button>().single { it.text.toString() == label }
                check(target.visibility == View.VISIBLE && (target.parent as View).visibility == View.VISIBLE &&
                    target.isEnabled && target.performClick()) { "Button $label" }
            }
            suspend fun cards(stage: PetStage, name: String) {
                val icons = PetLook.allFor(pet).associateWith { requireNotNull(portraits.card(it, stage, model.uiState.value.equippedLook)) }
                check(!icons.getValue(explorer).sameAs(icons.getValue(suit)))
                // The Explorer menu icon is too small for a full-width card, even when inactive.
                check(icons.getValue(explorer).height > 180)
                val rows = ExtraFilters(ExtraType.LOOK).rows(model.uiState.value, stage, icons = icons)
                check(rows.map { it.stableId } == listOf(explorer.product, suit.product))
                val adapter = CosmeticCatalogAdapter({}, {}, { item, age -> check(age == stage); opened += item })
                adapter.submitList(rows)
                val container = LinearLayout(ui).apply {
                    orientation = LinearLayout.VERTICAL
                    setBackgroundColor(ui.getColor(R.color.surface_elevated))
                }
                for (i in rows.indices) {
                    val holder = adapter.onCreateViewHolder(container, adapter.getItemViewType(i))
                    adapter.onBindViewHolder(holder, i)
                    container.addView(holder.itemView)
                    holder.itemView.findViewById<Button>(R.id.openExplorer).performClick()
                }
                check(opened.takeLast(2) == listOf(explorer, suit))
                capture(container, name)
                if (name == "catalogo") {
                    val price = container.getChildAt(1).findViewById<android.widget.TextView>(R.id.lookStatus)
                    check(price.compoundDrawables[0] != null) { "Missing price icon" }
                }
            }
            try {
                room.load()
                settle(CosmeticAction.BUY)
                check(model.uiState.value.equippedLook == explorer)
                cards(PetStage.BABY, "catalogo")
                for (age in PetStage.entries) {
                    press(if (age == PetStage.BABY) R.string.growth_stage_baby else R.string.growth_stage_adult)
                    settle(CosmeticAction.BUY)
                    check(room.previewStage == age)
                    val frames = actor.javaClass.getDeclaredField("art").apply { isAccessible = true }.get(actor)!!
                    val cells = frames.javaClass.getDeclaredField("frames").apply { isAccessible = true }.get(frames) as List<*>
                    val images = cells.map { cell -> checkNotNull(cell).let {
                        it.javaClass.getDeclaredField("bitmap").apply { isAccessible = true }.get(it) as Bitmap
                    } }.distinct()
                    val bytes = images.sumOf { it.allocationByteCount }
                    val side = if (age == PetStage.BABY) 176 else 208
                    check(images.size == 18 && bytes == side * side * 4 * images.size)
                    File(output, "frames.csv").appendText(listOf(age, images.size, bytes).joinToString(",") + "\n")
                    val poses = listOf(R.string.explorer_stand, R.string.explorer_walk,
                        R.string.explorer_turn, R.string.firefighter_jump)
                    for ((i, pose) in poses.withIndex()) {
                        press(pose)
                        val tick = when (i) {
                            1 -> 240L
                            2 -> 365L
                            3 -> if (age == PetStage.BABY) 798L else 855L
                            else -> 0L
                        }
                        clock.setLong(actor, tick)
                        capture(room, "${age.id}-$i")
                    }
                    press(R.string.explorer_plain)
                    settle(CosmeticAction.BUY)
                    check(actor.pose == 0)
                    capture(room, "${age.id}-original")
                    press(suit.style)
                    settle(CosmeticAction.BUY)
                    selected(explorer)
                    check(growth.stageOf(pet) == PetStage.BABY)
                }
                press(R.string.explorer_buy, suit.price)
                press(R.string.explorer_yes)
                check(buys == 0)
                capture(room, "confirmar")
                press(android.R.string.cancel)
                check(repo.getCoinBalance(null) == 287 && !repo.isProductOwned(suit.product))
                press(R.string.explorer_buy, suit.price)
                delay(500)
                press(R.string.explorer_yes)
                settle(CosmeticAction.EQUIP)
                check(buys == 1 && repo.getCoinBalance(null) == 37)
                check(model.uiState.value.ownedLooks == setOf(explorer, suit))
                selected(explorer)
                capture(room, "comprado")
                press(R.string.store_equip_button)
                settle(CosmeticAction.EQUIPPED)
                selected(suit)
                capture(room, "equipado")
                cards(PetStage.ADULT, "armario")
                // Opening Explorer while wearing Firefighter must not leak the active suit into its preview.
                val other = LookFittingRoom(ui, this, PetStage.ADULT, explorer, { _, _ -> error("Outfit changed") }, {})
                try {
                    other.render(model.uiState.value)
                    other.load()
                    withTimeout(8_000) { while (!other.ready) delay(25) }
                    capture(other, "explorador")
                    selected(suit)
                } finally {
                    other.release()
                }
                press(R.string.store_unequip_button)
                settle(CosmeticAction.EQUIP)
                selected(null)
                press(R.string.store_equip_button)
                settle(CosmeticAction.EQUIPPED)
                selected(suit)
            } finally {
                room.release()
                store.clear()
            }
        }
        check(repo.purchaseLook(pet, suit) == CoinSpendResult.AlreadyOwned)
        check(repo.getCoinBalance(null) == 37)
        File(output, "pid").writeText(Process.myPid().toString())
    }

    @Test fun restartAndSwitch(): Unit = runBlocking {
        check(File(output, "pid").readText().toInt() != Process.myPid())
        selected(suit)
        val growth = PetGrowthStore(context)
        check(growth.stageOf(pet) == PetStage.BABY && growth.completeEvolution(pet))
        check(growth.stageOf(pet) == PetStage.ADULT)
        selected(suit)
        val manager = ProgressBackupManager(context)
        val backup = manager.snapshot()
        check(backup.equippedLooks?.single { it.petId == "corgi" }?.productId == suit.product)
        repo.equipLook(pet, explorer, false)
        selected(suit)
        repo.equipLook(pet, explorer, true)
        selected(explorer)
        try {
            TrialAppearance.show(suit, false, 60_000)
            check(suit.equipped() && !explorer.equipped() && explorer.saved() && !suit.saved())
        } finally {
            TrialAppearance.show(null, false, 0)
        }
        selected(explorer)
        manager.restore(backup)
        selected(suit)
        repo.equipLook(pet, explorer, true)
        repo.equipLook(pet, suit, false)
        CorgiWardrobe.restore(context)
        selected(explorer)
        check(repo.isProductOwned(suit.product) && repo.isProductOwned(explorer.product))
        check(repo.getCoinBalance(null) == 37)
    }
}
