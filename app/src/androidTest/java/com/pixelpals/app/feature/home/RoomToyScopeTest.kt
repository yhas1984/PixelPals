package com.pixelpals.app.feature.home

import android.graphics.Rect
import android.view.ViewGroup
import android.view.inspector.WindowInspector
import android.widget.Button
import android.widget.ListView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.view.descendants
import androidx.lifecycle.lifecycleScope
import androidx.test.core.app.ActivityScenario
import com.pixelpals.app.CompanionSettingsActivity
import com.pixelpals.app.R
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.data.backup.ProgressBackupCodec
import com.pixelpals.app.data.backup.ProgressBackupManager
import com.pixelpals.app.data.prefs.PetGrowthStore
import com.pixelpals.app.data.repository.CoinQuote
import com.pixelpals.app.data.repository.CoinSpendResult
import com.pixelpals.app.feature.overlay.behavior.DesktopDiscovery
import com.pixelpals.app.feature.store.renderExtraPose
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Test

/** Only in the opt-in -PproductsToyStudy=true disposable build. */
class RoomToyScopeTest : DisposableRoomTest("toyStudy") {
    private val stage = "toy_stage"
    private val acorn = "toy_roly"
    private val top = "toy_spinner"
    private val toys = listOf(stage, acorn, top)

    private suspend fun acquireToys() {
        check(DecorationCatalog.find(stage)?.use == DecorationUse.PLAY_HOME)
        check(DecorationCatalog.find(acorn)?.use == DecorationUse.PLAY_BOTH)
        check(DecorationCatalog.find(top)?.use == DecorationUse.PLAY_BOTH)
        check(toys.all { dao.getOwned(it) == null })
        wallet.grantCoins(null, 447 - wallet.getCoinBalance(null))
        check(wallet.purchaseDecorationWithCoins(stage, CoinQuote(447, 200)) == CoinSpendResult.Purchased)
        check(wallet.purchaseDecorationWithCoins(stage) == CoinSpendResult.AlreadyOwned)
        check(wallet.purchaseDecorationWithCoins(acorn, CoinQuote(247, 100)) == CoinSpendResult.Purchased)
        check(wallet.purchaseDecorationWithCoins(top, CoinQuote(147, 130)) == CoinSpendResult.Purchased)
        check(toys.all { wallet.purchaseDecorationWithCoins(it) == CoinSpendResult.AlreadyOwned })
        check(wallet.getCoinBalance(null) == 17)
    }

    @Test fun purchasesAllowPlacementButDoNotGrantCareOrAForbiddenVisit(): Unit = runBlocking {
        acquireToys()
        val manager = ProgressBackupManager(context)
        val out = File(context.getExternalFilesDir(null), "room").apply { mkdirs() }
        val ledger = File(out, "access.tsv")
        ledger.writeText("pet\tstage\titem\tplaced\tvisit\tcare\tcoins\n")
        val growth = PetGrowthStore(context)
        for (pet in PetType.entries) {
            repo.ensureHome(pet)
            val key = pet.name.lowercase()
            check(repo.place(pet, stage, 0, 0))
            check(repo.place(pet, acorn, 1, 0))
            check(repo.place(pet, top, 4, 0))
            val positions = dao.getPlacements(key)
            check(positions.size == HomeGrid.starters(key).size + toys.size)
            check(repo.chooseObject(pet, outgoing, false))
            for (age in PetStage.entries) {
                check(growth.debugSetStage(pet, age) && growth.stageOf(pet) == age)
                val visit = DesktopDiscovery(context, pet, this)
                check(repo.chooseObject(pet, top, true))
                visit.select(top, null)
                check(visit.item?.id == top && visit.loaded)
                check(repo.changeDesktopObject(pet, top, acorn))
                visit.select(acorn, null)
                check(visit.item?.id == acorn)
                check(!repo.changeDesktopObject(pet, acorn, stage))
                check(!repo.chooseObject(pet, stage, true))
                check(dao.getHome(key)?.desktopObject == acorn)
                visit.select(stage, null)
                check(visit.item == null && !visit.hasTarget && !visit.loaded && !visit.visiting)
                for (id in toys) {
                    check(!repo.chooseObject(pet, id, false))
                    check(CareDecorationSelection.careToy(pet, positions, id) == outgoing)
                    check(CareDecorationSelection.toy(positions.filter { it.decorationId == id }, id) == null)
                    repo.recordObjectUse(pet, id)
                    check(dao.getHome(key)?.favoriteObject == outgoing)
                    val placed = positions.any { it.decorationId == id }
                    val desktop = DecorationCatalog.desktop(id) != null
                    check(placed && desktop == (id != stage))
                    ledger.appendText("$pet\t$age\t$id\t$placed\t$desktop\tfalse\t${wallet.getCoinBalance(null)}\n")
                }
            }
        }
        val original = manager.snapshot()
        check(original.homes.size == PetType.entries.size)
        val positions = original.homes.associate { it.petId to dao.getPlacements(it.petId).toSet() }
        for (id in toys) {
            val altered = original.copy(homes = original.homes.map { it.copy(desktopObject = id, favoriteObject = id) })
            val decoded = checkNotNull(ProgressBackupCodec.decode(ProgressBackupCodec.encode(altered)))
            val expected = if (id == stage) "" else id
            check(decoded.homes.size == original.homes.size)
            check(decoded.homes.all { it.desktopObject == expected && it.favoriteObject.isEmpty() })
            manager.restore(altered)
            for ((key, before) in positions) {
                val restored = checkNotNull(dao.getHome(key))
                check(restored.desktopObject == expected && restored.favoriteObject == outgoing)
                check(dao.getPlacements(key).toSet() == before)
            }
        }
        check(toys.all { dao.getOwned(it) != null } && wallet.getCoinBalance(null) == 17)
    }

    @Test fun ownedToyCardsAndPickerAgree(): Unit = runBlocking {
        val pet = PetType.CORGI
        repo.adopt(pet, context.getString(pet.displayNameResId))
        acquireToys()
        ActivityScenario.launch(CompanionSettingsActivity::class.java).use { scenario ->
            val fragment = LivingHomeFragment()
            scenario.onActivity { activity ->
                val config = activity.resources.configuration
                check(config.locales[0].language == args.getString("expectedLanguage")) { "${config.locales}" }
                check(config.screenWidthDp == 320 && config.fontScale == args.getString("expectedScale")!!.toFloat()) {
                    "Unexpected width or scale ${config.screenWidthDp} ${config.fontScale}"
                }
                activity.supportFragmentManager.beginTransaction().replace(R.id.companionSettings, fragment).commitNow()
            }
            await("room") {
                var ready = false
                scenario.onActivity {
                    ready = fragment.requireView().findViewById<HomeSceneView>(R.id.companionScene).isPetLoaded
                }
                ready
            }
            val sprites = object : ToyStudyArt() {}
            val age = PetStage.ADULT
            val scene = StoreRoomArt(pet, age, HomeEnvironment.COZY,
                checkNotNull(Home3dArtwork.storeBackdrop(context, pet)), renderExtraPose(context, pet, age))
            for (id in toys) {
                val item = checkNotNull(DecorationCatalog.find(id))
                lateinit var window: AlertDialog
                scenario.onActivity { activity ->
                    window = DecorationDialogs.showStore(activity, item, true, MutableStateFlow(scene),
                        17, activity.lifecycleScope, DecorationSprites { owner, selected ->
                            check(owner == pet && selected == item.id)
                            if (selected != stage) Home3dArtwork.loadPreview(context, owner, selected)
                            else sprites.thumbnail(selected)
                        }, onDesktop = { error("Unexpected activation") },
                        onClosed = {}, onBuy = { error("Unexpected debit") })
                }
                val scope = if (id == stage) R.string.decor_room_game_owned else R.string.decor_visiting_game_owned
                await("scope $id") {
                    var ready = false
                    scenario.onActivity { activity ->
                        val root = window.window!!.decorView as ViewGroup
                        if (root.descendants.filterIsInstance<StoreDecorationStage>().none { it.hasSprite }) return@onActivity
                        val label = root.descendants.filterIsInstance<TextView>().firstOrNull {
                            it.text.toString() == activity.getString(scope)
                        } ?: return@onActivity
                        val rect = Rect()
                        if (label.layout == null || !label.getGlobalVisibleRect(rect)) return@onActivity
                        if (rect.height() != label.height || rect.width() != label.width) return@onActivity
                        check((0 until label.layout.lineCount).none { label.layout.getEllipsisCount(it) > 0 })
                        val canPin = root.descendants.filterIsInstance<Button>().any {
                            it.isShown && it.isEnabled && it.text.toString() == activity.getString(R.string.home_desktop_object)
                        }
                        check(canPin == (id != stage)) { "Desktop action $id $canPin" }
                        ready = true
                    }
                    ready
                }
                capture(id)
                // Check the final layout too, after the stacked action panel has settled.
                scenario.onActivity { activity ->
                    val root = window.window!!.decorView as ViewGroup
                    val label = root.descendants.filterIsInstance<TextView>().single {
                        it.text.toString() == activity.getString(scope)
                    }
                    val views = listOf(label, root.findViewById<StoreDecorationStage>(R.id.decorScene)) +
                        root.descendants.filterIsInstance<Button>().filter { it.isShown }.toList()
                    for (view in views) {
                        val rect = Rect()
                        check(view.getGlobalVisibleRect(rect) && rect.width() == view.width && rect.height() == view.height) {
                            "Clipped $id ${view.javaClass.simpleName}: $rect vs ${view.width} x ${view.height}"
                        }
                    }
                    window.dismiss()
                }
            }
            tap(context.getString(R.string.home_decorate), false)
            tap(context.getString(R.string.home_desktop_object), false)
            await("desktop list") {
                var valid = false
                instrumentation.runOnMainSync {
                    val root = WindowInspector.getGlobalWindowViews().lastOrNull { it.hasWindowFocus() } as? ViewGroup
                        ?: return@runOnMainSync
                    val list = root.descendants.filterIsInstance<ListView>().firstOrNull() ?: return@runOnMainSync
                    val heading = root.descendants.filterIsInstance<TextView>().single {
                        it.text.toString() == root.context.getString(R.string.home_desktop_discovery)
                    }
                    val lines = heading.layout ?: return@runOnMainSync
                    check((0 until lines.lineCount).none { lines.getEllipsisCount(it) > 0 })
                    val labels = List(list.adapter.count) { list.adapter.getItem(it).toString() }
                    fun name(id: String) = root.context.getString(checkNotNull(DecorationCatalog.find(id)).title)
                    check(name(acorn) in labels && name(top) in labels && name(stage) !in labels) { labels }
                    valid = true
                }
                valid
            }
            capture("selector")
            device.pressBack()
        }
        check(wallet.getCoinBalance(null) == 17 && dao.getHome("corgi")?.desktopObject.isNullOrEmpty())
    }
}
