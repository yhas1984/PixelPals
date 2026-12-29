package com.pixelpals.app.feature.store

import com.pixelpals.app.navigation.StoreSection
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.ParcelFileDescriptor
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import androidx.appcompat.app.AlertDialog
import androidx.core.view.descendants
import androidx.recyclerview.widget.RecyclerView
import android.view.WindowManager
import android.view.inspector.WindowInspector
import androidx.test.core.app.ActivityScenario
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.BuildConfig
import com.pixelpals.app.MainActivity
import com.pixelpals.app.PetService
import com.pixelpals.app.PetView
import com.pixelpals.app.R
import com.pixelpals.app.core.services.AppServices
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.data.backup.ProgressBackupManager
import com.pixelpals.app.data.catalog.Cosmetic
import com.pixelpals.app.data.catalog.CosmeticCatalog
import com.pixelpals.app.data.catalog.CosmeticEquipment
import com.pixelpals.app.data.prefs.PetGrowthStore
import com.pixelpals.app.data.prefs.SelectedPetStore
import com.pixelpals.app.data.repository.CoinSpendResult
import com.pixelpals.app.feature.home.CompanionPreferences
import com.pixelpals.app.feature.home.HomeSceneView
import com.pixelpals.app.feature.home.awaitInstinctActor
import com.pixelpals.app.navigation.PixelPalsDestination
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test

/** Separate application ID required. Never grant inventory, change stage or run an overlay on a real save. */
@SdkSuppress(minSdkVersion = 29)
class CosmeticEquipmentDeviceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val args = InstrumentationRegistry.getArguments()
    private val repo by lazy { AppServices.repository(context) }
    private val output by lazy { File(context.filesDir, "styles").apply { mkdirs() } }
    private val tint by lazy { requireNotNull(CosmeticCatalog.findById(context, "tint_aqua")) }
    private val aura by lazy { requireNotNull(CosmeticCatalog.findById(context, "aura_hearts")) }

    @Before fun isolate() {
        assumeTrue(BuildConfig.DEBUG && context.packageName == "com.pixelpals.app.debug.backupqastyles1")
        assumeTrue(args.getString("disposablePackage") == context.packageName)
    }

    private suspend fun unlock(item: Cosmetic) {
        if (repo.isCosmeticOwned(item.productId)) return
        val price = requireNotNull(item.coinPrice)
        val before = repo.getCoinBalance(null)
        repo.grantCoins(null, price)
        check(repo.purchaseCosmeticWithCoins("corgi", item.id) == CoinSpendResult.Purchased)
        check(repo.purchaseCosmeticWithCoins("corgi", item.id) == CoinSpendResult.AlreadyOwned)
        check(repo.getCoinBalance(null) == before)
    }

    @Test fun oldSelectionsAndBackup(): Unit = runBlocking {
        unlock(aura)
        unlock(tint)
        val prefs = context.getSharedPreferences("pixelpals_cosmetics", Context.MODE_PRIVATE)
        check(prefs.edit().clear().putString("corgi", aura.id).putString("ginger", tint.id).commit())
        check(repo.getCosmeticEquipment("corgi") == CosmeticEquipment(animated = aura))
        check(repo.getCosmeticEquipment("ginger") == CosmeticEquipment(tint = tint))
        repo.setEquippedCosmetic("corgi", tint.id)
        repo.setEquippedCosmetic("ginger", aura.id)
        val backup = ProgressBackupManager(context)
        val snapshot = backup.snapshot()
        check(snapshot.equippedCosmetics?.count { it.tintId == tint.id && it.cosmeticId == aura.id } == 2)
        repo.setEquippedCosmetic("corgi", tint.id, false)
        repo.setEquippedCosmetic("ginger", aura.id, false)
        check(repo.getCosmeticEquipment("corgi") == CosmeticEquipment(animated = aura))
        check(repo.getCosmeticEquipment("ginger") == CosmeticEquipment(tint = tint))
        backup.restore(snapshot)
        check(repo.getCosmeticEquipment("corgi") == CosmeticEquipment(tint, aura))
        check(repo.getCosmeticEquipment("ginger") == CosmeticEquipment(tint, aura))
        check(repo.getCosmeticEquipment("lumi") == CosmeticEquipment())
    }

    @Test fun storePurchaseAndIndependentRemoval(): Unit = runBlocking {
        assumeTrue(args.getString("visual") == "true")
        checkLauncher()
        unlock(tint)
        unlock(aura)
        val look = PetLook.EXPLORER
        val pet = look.pet
        val rose = requireNotNull(CosmeticCatalog.findById(context, "tint_rose"))
        val price = if (repo.isCosmeticOwned(rose.productId)) 0 else requireNotNull(rose.coinPrice)
        repo.grantCoins(null, 100)
        CompanionPreferences(context).hasSeenIntroduction = true
        prepare(look, PetStage.BABY, true)
        val before = repo.getCoinBalance(null)
        val intent = MainActivity.createIntent(context, PixelPalsDestination.STORE, StoreSection.COSMETICS)
        ActivityScenario.launch<MainActivity>(intent).use { screen ->
            lateinit var activity: MainActivity
            screen.onActivity { activity = it }
            withContext(Dispatchers.Main) {
                fun list() = activity.findViewById<RecyclerView>(R.id.storeList)
                fun rows() = (list().adapter as CosmeticCatalogAdapter).currentList
                fun dialog(): AlertDialog? {
                    val store = activity.supportFragmentManager.findFragmentByTag(PixelPalsDestination.STORE.fragmentTag) as StoreFragment
                    val tab = store.childFragmentManager.fragments.filterIsInstance<CosmeticsTabFragment>().single()
                    return tab.javaClass.getDeclaredField("previewDialog").apply { isAccessible = true }.get(tab) as? AlertDialog
                }
                suspend fun press(item: Cosmetic, buttonId: Int) {
                    await { rows().any { it.stableId == item.id } && !list().isAnimating }
                    val index = rows().indexOfFirst { it.stableId == item.id }
                    list().scrollToPosition(index)
                    await {
                        list().findViewHolderForAdapterPosition(index)?.itemView?.findViewById<View>(buttonId)
                            ?.let { it.isShown && it.isEnabled } == true && !list().isAnimating
                    }
                    val row = requireNotNull(list().findViewHolderForAdapterPosition(index)).itemView
                    check(row.findViewById<View>(buttonId).performClick())
                }
                suspend fun scene(): HomeSceneView {
                    fun find() = (dialog()?.window?.decorView as? ViewGroup)?.descendants
                        ?.filterIsInstance<HomeSceneView>()?.firstOrNull()
                    await { find()?.let { it.isPetLoaded && it.width > 0 } == true }
                    delay(320)
                    return requireNotNull(find())
                }
                await { list()?.isShown == true && (list().adapter as? CosmeticCatalogAdapter)?.currentList?.isNotEmpty() == true }
                press(rose, R.id.btnCosmeticPreview)
                val preview = scene()
                check(preview.equipment == CosmeticEquipment(rose, aura))
                capture(requireNotNull(dialog()?.window?.decorView), "shop-try")
                dialog()!!.getButton(AlertDialog.BUTTON_NEUTRAL).performClick()
                check(preview.equipment == CosmeticEquipment(tint, aura))
                dialog()!!.dismiss()
                delay(240)
                press(rose, R.id.btnCosmeticAction)
                check(scene().equipment == CosmeticEquipment(animated = aura))
                capture(requireNotNull(dialog()?.window?.decorView), "shop-confirm")
                dialog()!!.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
                await { repo.getCosmeticEquipment("corgi") == CosmeticEquipment(rose, aura) && dialog() == null }
                check(repo.getCoinBalance(null) == before - price)
                val choices = activity.findViewById<ViewGroup>(R.id.extraCollection)
                choices.descendants.filterIsInstance<Button>().first { it.text == context.getString(R.string.extra_owned) }.performClick()
                val tintSlot = activity.findViewById<Button>(R.id.equippedTint)
                val auraSlot = activity.findViewById<Button>(R.id.equippedAura)
                await { tintSlot.isShown && rose.displayName in tintSlot.text && aura.displayName in auraSlot.text && !list().isAnimating }
                delay(400)
                capture(activity.window.decorView, "shop-slots")
                val open = list().findViewById<Button>(R.id.openExplorer)
                check(open.performClick())
                fun fitting() = (dialog()?.window?.decorView as? ViewGroup)?.descendants
                    ?.filterIsInstance<LookFittingRoom>()?.firstOrNull()
                await { fitting()?.ready == true }
                val room = requireNotNull(fitting())
                val actor = room.descendants.filterIsInstance<LookModel>().single()
                check(actor.equipment == CosmeticEquipment(animated = aura))
                delay(240)
                capture(requireNotNull(dialog()?.window?.decorView), "shop-look")
                room.descendants.filterIsInstance<Button>().first { it.text == context.getString(R.string.explorer_plain) }.performClick()
                await { room.ready && actor.equipment == CosmeticEquipment(rose, aura) }
                delay(240)
                capture(requireNotNull(dialog()?.window?.decorView), "shop-base")
                dialog()!!.dismiss()
                delay(240)
                check(tintSlot.performClick())
                await { rows().firstOrNull()?.stableId == "header_TINT" }
                press(rose, R.id.btnCosmeticAction)
                await { repo.getCosmeticEquipment("corgi") == CosmeticEquipment(animated = aura) }
                activity.findViewById<Button>(R.id.activeCategory).performClick()
                await { tintSlot.isShown && context.getString(R.string.extra_slot_choose) in tintSlot.text }
                press(tint, R.id.btnCosmeticAction)
                scene()
                dialog()!!.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
                await { repo.getCosmeticEquipment("corgi") == CosmeticEquipment(tint, aura) && tint.displayName in tintSlot.text }
                check(auraSlot.performClick())
                await { rows().firstOrNull()?.stableId == "header_AURA" }
                press(aura, R.id.btnCosmeticAction)
                await { repo.getCosmeticEquipment("corgi") == CosmeticEquipment(tint = tint) }
                check(repo.getCoinBalance(null) == before - price)
            }
        }
        repo.equipLook(pet, look, false)
        check(repo.getCosmeticEquipment("corgi").visible(look.equipped()) == CosmeticEquipment(tint = tint))
    }

    @Test fun bothSurfaces(): Unit = runBlocking {
        assumeTrue(args.getString("visual") == "true")
        check(Settings.canDrawOverlays(context) && !PetService.isRunning)
        CompanionPreferences(context).apply {
            hasSeenIntroduction = true
            reducedMotion = false
            restSchedule = restSchedule.copy(enabled = false, followDoNotDisturb = false)
        }
        unlock(tint)
        unlock(aura)
        val cases = PetLook.entries.flatMap { look -> PetStage.entries.flatMap { stage ->
            listOf(false, true).map { Triple(look, stage, it) }
        } }
        for ((index, case) in cases.withIndex()) {
            val (look, stage, dressed) = case
            if (index < (args.getString("from")?.toInt() ?: 0)) continue
            if (index >= (args.getString("until")?.toInt() ?: cases.size)) break
            val key = "${index.toString().padStart(2, '0')}-${look.pet}-${stage.id}-${if (dressed) "look" else "base"}"
            checkLauncher()
            prepare(look, stage, dressed)
            try {
                inspect(look, stage, dressed, key)
                File(output, "$key.ok").writeText("home,desktop")
            } finally {
                withContext(Dispatchers.Main) {
                    PetService.stopPet(context)
                    await { windows().isEmpty() && !PetService.isRunning }
                }
            }
        }
    }

    private suspend fun prepare(look: PetLook, stage: PetStage, dressed: Boolean) {
        val pet = look.pet
        val id = pet.name.lowercase()
        if (!repo.isPetUnlocked(pet)) {
            val product = repo.getCatalog(pet).single { it.petType == pet }.productId
            repo.grantOwnedProduct(requireNotNull(product), "debug_preview")
        }
        SelectedPetStore(context).save(pet)
        check(PetGrowthStore(context).debugSetStage(pet, stage))
        if (!repo.isCosmeticOwned(look.product)) {
            repo.grantCoins(null, look.price)
            check(repo.purchaseLook(pet, look) == CoinSpendResult.Purchased)
        }
        repo.equipLook(pet, look, dressed)
        check(look.equipped() == dressed)
        if (repo.getCosmeticEquipment(id) != CosmeticEquipment(tint, aura)) {
            repo.setEquippedCosmetic(id, tint.id)
            repo.setEquippedCosmetic(id, aura.id)
        }
        check(repo.getCosmeticEquipment(id) == CosmeticEquipment(tint, aura))
    }

    private suspend fun inspect(look: PetLook, stage: PetStage, dressed: Boolean, key: String) {
        val pet = look.pet
        val expected = CosmeticEquipment(if (dressed) null else tint, aura)
        val intent = MainActivity.createIntent(context, PixelPalsDestination.HOME)
        ActivityScenario.launch<MainActivity>(intent).use { screen ->
            lateinit var activity: MainActivity
            screen.onActivity { activity = it; PetService.requestPetChange(it, pet) }
            withContext(Dispatchers.Main) {
                await {
                    val room = activity.findViewById<HomeSceneView>(R.id.companionScene)
                    room != null && room.pet == pet && room.isPetLoaded && room.isShown && room.hasWindowFocus() &&
                        room.equipment == expected && room.showPet && windows().size == 1
                }
                val room = activity.findViewById<HomeSceneView>(R.id.companionScene)
                check(field(room, "currentStage") == stage)
                windows().single().awaitInstinctActor()
                delay(340)
                check(room.hasWindowFocus() && room.equipment == expected)
                capture(room, "$key-home")
            }
        }
        withContext(Dispatchers.Main) {
            await { !PetService.isOwnAppForeground && windows().singleOrNull()?.let { it.isShown && field(it, "isAnimating") == true } == true }
            val view = windows().single()
            view.awaitInstinctActor()
            checkLauncher()
            check(view.petType == pet && view.petStage == stage && look.equipped() == dressed)
            check((view.layoutParams as WindowManager.LayoutParams).type == WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY)
            check((view.cosmeticColorFilter == null) == dressed && field(view, "equippedCosmetic") == aura)
            delay(360)
            check(view.isShown && field(view, "isAnimating") == true)
            capture(view, "$key-desktop")
            checkLauncher()
        }
    }

    private suspend fun capture(view: View, key: String) {
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        withContext(Dispatchers.IO) {
            File(output, "$key.png").outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            bitmap.recycle()
        }
    }

    private fun field(view: View, name: String) = view.javaClass.getDeclaredField(name).apply { isAccessible = true }.get(view)
    private fun windows() = WindowInspector.getGlobalWindowViews().filterIsInstance<PetView>()
    private suspend fun await(ready: () -> Boolean) = withTimeout(12_000) {
        while (!ready()) delay(40)
    }

    private suspend fun checkLauncher() = withContext(Dispatchers.IO) {
        repeat(5) {
            val fd = instrumentation.uiAutomation.executeShellCommand("dumpsys activity activities")
            val top = ParcelFileDescriptor.AutoCloseInputStream(fd).bufferedReader().useLines { lines ->
                lines.firstOrNull { "topResumedActivity=" in it }
            }
            if (top != null) {
                check("com.android.launcher/" in top) { "Launcher is not in the foreground" }
                return@withContext
            }
            delay(100)
        }
        error("No foreground activity")
    }
}
