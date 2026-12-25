package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Debug
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import androidx.appcompat.app.AlertDialog
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.MainActivity
import com.pixelpals.app.PetService
import com.pixelpals.app.PetView
import com.pixelpals.app.R
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.services.AppServices
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.CorgiExplorer
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.data.prefs.PetGrowthStore
import com.pixelpals.app.data.prefs.SelectedPetStore
import com.pixelpals.app.feature.store.CosmeticsTabFragment
import com.pixelpals.app.feature.store.LookFittingRoom
import com.pixelpals.app.feature.store.StoreFragment
import com.pixelpals.app.navigation.PixelPalsDestination
import com.pixelpals.app.navigation.StoreSection
import java.io.File
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test

/** Only an explicitly named disposable installation. Capture our views, never the display. */
class ExplorerLiveTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val coquetteLauncher = context.packageName == "com.pixelpals.app.backupqacoquette7"
    private val coquette = coquetteLauncher || context.packageName == "com.pixelpals.app.backupqacoquette6"
    private val astralLauncher = context.packageName == "com.pixelpals.app.backupqaastral7"
    private val astral = astralLauncher || context.packageName == "com.pixelpals.app.backupqaastral6"
    private val ninjaLauncher: Boolean = context.packageName == "com.pixelpals.app.backupqaninja7"
    private val ninja = ninjaLauncher || context.packageName == "com.pixelpals.app.backupqaninja6"
    private val gardenerLauncher: Boolean = context.packageName == "com.pixelpals.app.backupqagardener7"
    private val gardener: Boolean = gardenerLauncher || context.packageName == "com.pixelpals.app.backupqagardener6"
    private val look = when {
        gardener -> PetLook.GARDENER
        ninja -> PetLook.NINJA
        astral -> PetLook.ASTRAL
        coquette -> PetLook.COQUETTE
        else -> PetLook.EXPLORER
    }
    private val pet = look.pet
    private val repo by lazy { AppServices.repository(context) }
    private val dir = File(context.filesDir, if (gardener) "liveGardener" else if (ninja) "liveNinja" else if (astral) "liveAstral" else if (coquette) "liveCoquette" else "phase7")
    private val growth by lazy { PetGrowthStore(context) }

    @Before fun prepare() {
        assumeTrue((gardener || ninja || astral || coquette || context.packageName == "com.pixelpals.app.backupqaexplorer7") &&
            context.packageName == InstrumentationRegistry.getArguments().getString("disposablePackage"))
        dir.mkdirs()
        // Home reconciles the selected companion on launch, even when opening the store.
        // Acquire premium pets through the real wallet in this disposable installation first.
        runBlocking(Dispatchers.IO) {
            if (!repo.isPetUnlocked(pet)) {
                val price = requireNotNull(repo.getCatalog(pet).single { it.petType == pet }.coinPrice)
                val before = repo.getCoinBalance(null)
                repo.grantCoins(null, price)
                repo.purchasePetWithCoins(pet)
                assertTrue(repo.isPetUnlocked(pet))
                assertEquals(before, repo.getCoinBalance(null))
            }
        }
        SelectedPetStore(context).save(pet)
        CompanionPreferences(context).apply {
            hasSeenIntroduction = true
            reducedMotion = false
            restSchedule = restSchedule.copy(enabled = false, followDoNotDisturb = false)
        }
    }

    private suspend fun await(label: String, condition: () -> Boolean) {
        val start = SystemClock.elapsedRealtime()
        while (!condition()) {
            check(SystemClock.elapsedRealtime() - start < 15000) { label }
            delay(16)
        }
    }

    private fun View.tree(): Sequence<View> = sequence {
        yield(this@tree)
        if (this@tree is ViewGroup) repeat(childCount) { yieldAll(getChildAt(it).tree()) }
    }

    private suspend fun save(view: View, name: String, window: android.view.Window? = null, settle: Boolean = true) {
        if (settle) delay(400)
        await("focus-$name") { view.hasWindowFocus() }
        check(view.isAttachedToWindow && view.isShown && view.hasWindowFocus()) { name }
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        try {
            if (window == null) {
                view.draw(Canvas(bitmap))
            } else {
                // Care uses its own canvas size. Copy the actual rendered app window so that
                // replaying the parent into a full-screen Canvas cannot move the actor offstage.
                check(window.decorView === view)
                val result = CompletableDeferred<Int>()
                android.view.PixelCopy.request(window, bitmap, { result.complete(it) }, view.handler)
                check(result.await() == android.view.PixelCopy.SUCCESS)
            }
            withContext(Dispatchers.IO) {
                File(dir, "$name.png").outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            }
        } finally { bitmap.recycle() }
    }

    @Test fun openAndReleaseCare(): Unit = runBlocking {
        assumeTrue(look == PetLook.EXPLORER)
        check(repo.isCosmeticOwned(CorgiExplorer.PRODUCT))
        repo.equipLook(pet, PetLook.EXPLORER, true)
        for (stage in PetStage.entries) {
            check(growth.debugSetStage(pet, stage))
            val intent = MainActivity.createIntent(context, PixelPalsDestination.HOME)
            ActivityScenario.launch<MainActivity>(intent).use { scenario ->
                lateinit var activity: MainActivity
                scenario.onActivity { activity = it }
                withContext(Dispatchers.Main) {
                    fun scene() = activity.findViewById<HomeSceneView>(R.id.companionScene)
                    await("dressed scene") { scene()?.let { it.isShown && it.explorerPortrait != null } == true }
                    val views = activity.window.decorView.tree()
                    val panel = views.filterIsInstance<com.pixelpals.app.feature.care.CareStageView>().single()
                    val open = activity.findViewById<Button>(R.id.companionCare)
                    val close = views.filterIsInstance<Button>().single { it.text == context.getString(R.string.care_scene_close) }
                    delay(450)
                    repeat(3) { pass ->
                        check(panel.pack == null && !panel.isShown)
                        check(open.performClick())
                        await("care available") { panel.isShown && panel.pack?.shared == true }
                        assertEquals(stage, panel.pack?.stage)
                        if (pass == 0) save(activity.window.decorView, "care-${stage.id}", activity.window)
                        check(close.performClick())
                        await("care released") { scene().isShown && scene().explorerPortrait != null && panel.pack == null }
                        delay(350)
                    }
                }
            }
        }
    }

    @Test
    @androidx.test.filters.SdkSuppress(minSdkVersion = 29)
    fun retainedArtwork(): Unit = runBlocking {
        assumeTrue(look == PetLook.EXPLORER)
        val args = InstrumentationRegistry.getArguments()
        val launcher = args.getString("launcher") == "true"
        val name = requireNotNull(args.getString("profile"))
        require(name in setOf("before", "after", "room"))
        check(!PetService.isRunning && (!launcher || android.provider.Settings.canDrawOverlays(context)))
        val probe = ExplorerMemoryProbe(dir, name)
        if (!repo.isCosmeticOwned(CorgiExplorer.PRODUCT)) {
            if (repo.getCoinBalance(null) < CorgiExplorer.PRICE) repo.grantCoins(null, 237)
            repo.purchaseLook(pet, PetLook.EXPLORER)
        }
        repo.equipLook(pet, PetLook.EXPLORER, true)
        repeat(3) { pass ->
            for (stage in PetStage.entries) {
                val key = "${stage.id},${pass+1}"
                check(growth.debugSetStage(pet, stage))
                lateinit var desktop: PetView
                try {
                    val intent = MainActivity.createIntent(context, PixelPalsDestination.HOME)
                    ActivityScenario.launch<MainActivity>(intent).use { scenario ->
                        lateinit var activity: MainActivity
                        scenario.onActivity { activity = it }
                        withContext(Dispatchers.Main) {
                            fun scene() = activity.findViewById<HomeSceneView>(R.id.companionScene)
                            await(key) { scene()?.let { it.isShown && it.hasWindowFocus() && it.explorerPortrait != null } == true }
                            if (launcher) {
                                PetService.requestPetChange(activity, pet)
                                desktop = ExplorerLauncherCapture(dir, stage).hidden()
                            }
                            val panel = activity.window.decorView.tree().filterIsInstance<com.pixelpals.app.feature.care.CareStageView>().single()
                            probe.record(scene(), "$key,home", panel)
                            if (pass == 0) save(activity.window.decorView, "$name-home-${stage.id}")
                        }
                    }
                    if (launcher) withContext(Dispatchers.Main) {
                        await(key) { desktop.isShown && !PetService.isOwnAppForeground }
                        check((desktop.layoutParams as android.view.WindowManager.LayoutParams).type ==
                            android.view.WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY)
                        desktop.awaitInstinctActor()
                        probe.record(desktop, "$key,desktop")
                    }
                } finally {
                    if (launcher) withContext(Dispatchers.Main) {
                        PetService.stopPet(context)
                        await("stopped") { !PetService.isRunning }
                    }
                }
            }
        }
    }

    @Test
    @androidx.test.filters.SdkSuppress(minSdkVersion = 29)
    fun launcherClips(): Unit = runBlocking {
        assumeTrue(look == PetLook.EXPLORER || coquetteLauncher || astralLauncher || ninjaLauncher || gardenerLauncher)
        check(repo.isCosmeticOwned(look.product) && look.equipped())
        check(android.provider.Settings.canDrawOverlays(context) && !PetService.isRunning)
        for (stage in PetStage.entries) {
            check(growth.debugSetStage(pet, stage))
            val capture = ExplorerLauncherCapture(dir, stage)
            lateinit var desktop: PetView
            try {
                ActivityScenario.launch(com.pixelpals.app.CompanionSettingsActivity::class.java).use { scenario ->
                    scenario.onActivity { PetService.requestPetChange(it, pet) }
                    desktop = withContext(Dispatchers.Main) { capture.hidden() }
                }
                withContext(Dispatchers.Main) { capture.record(desktop) }
            } finally {
                withContext(Dispatchers.Main) {
                    PetService.stopPet(context)
                    await("stop-$stage") { !PetService.isRunning }
                }
            }
        }
    }

    @Test
    @androidx.test.filters.SdkSuppress(minSdkVersion = 29)
    fun gingerDesktopMemory(): Unit = compareDesktopMemory(coquetteLauncher)

    @Test
    @androidx.test.filters.SdkSuppress(minSdkVersion = 29)
    fun lumiDesktopMemory(): Unit = compareDesktopMemory(astralLauncher)

    @Test
    @androidx.test.filters.SdkSuppress(minSdkVersion = 29)
    fun mokiDesktopMemory(): Unit = compareDesktopMemory(ninjaLauncher)

    @Test
    @androidx.test.filters.SdkSuppress(minSdkVersion = 29)
    fun taroDesktopMemory(): Unit = compareDesktopMemory(gardenerLauncher)

    @androidx.annotation.RequiresApi(29)
    private fun compareDesktopMemory(allowed: Boolean): Unit = runBlocking {
        assumeTrue(allowed && InstrumentationRegistry.getArguments().getString("launcher") == "true")
        check(repo.isCosmeticOwned(look.product) && android.provider.Settings.canDrawOverlays(context))
        check(!PetService.isRunning)
        val probe = ExplorerMemoryProbe(dir, "desktop")
        val initial = look.equipped()
        try {
            repeat(3) { pass ->
                for (stage in PetStage.entries) {
                    check(growth.debugSetStage(pet, stage))
                    for (wearing in listOf(pass % 2 == 1, pass % 2 == 0)) {
                        if (look.equipped() != wearing) repo.equipLook(pet, look, wearing)
                        val key = stage.id + "," + (pass + 1) + "," + if (wearing) look.name.lowercase() else "original"
                        lateinit var desktop: PetView
                        try {
                            ActivityScenario.launch(com.pixelpals.app.CompanionSettingsActivity::class.java).use { scenario ->
                                scenario.onActivity { PetService.requestPetChange(it, pet) }
                                desktop = withContext(Dispatchers.Main) { ExplorerLauncherCapture(dir, stage).hidden() }
                            }
                            withContext(Dispatchers.Main) {
                                await(key) { desktop.isShown && !PetService.isOwnAppForeground }
                                check((desktop.layoutParams as android.view.WindowManager.LayoutParams).type ==
                                    android.view.WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY)
                                val actor = desktop.awaitInstinctActor()
                                check(desktop.petType == pet)
                                val equipped: Boolean = when {
                                    gardener -> actor.gardenerArt != null
                                    ninja -> actor.ninjaArt != null
                                    astral -> actor.astralArt != null
                                    else -> actor.coquetteArt != null
                                }
                                check(equipped == wearing)
                                probe.record(desktop, key)
                            }
                        } finally {
                            withContext(Dispatchers.Main) {
                                PetService.stopPet(context)
                                await("stop-$key") { !PetService.isRunning }
                            }
                        }
                    }
                }
            }
        } finally {
            if (look.equipped() != initial) repo.equipLook(pet, look, initial)
        }
    }

    @Test fun shop(): Unit = runBlocking {
        val launcher = InstrumentationRegistry.getArguments().getString("launcher") == "true"
        if (launcher) {
            require(look == PetLook.EXPLORER || coquetteLauncher || astralLauncher || ninjaLauncher || gardenerLauncher)
            check(android.os.Build.VERSION.SDK_INT >= 29 && android.provider.Settings.canDrawOverlays(context))
            check(!PetService.isRunning)
        }
        try {
            shopJourney(launcher)
        } finally {
            if (launcher) withContext(Dispatchers.Main) {
                PetService.stopPet(context)
                await("service stopped") { !PetService.isRunning }
            }
        }
    }

    private suspend fun shopJourney(launcher: Boolean) {
        val owned = repo.isCosmeticOwned(look.product)
        val initialBalance = look.price + 37
        if (!owned && repo.getCoinBalance(null) < initialBalance) repo.grantCoins(null, initialBalance - repo.getCoinBalance(null))
        val stress = InstrumentationRegistry.getArguments().getString("wardrobeStress") == "true"
        require(!stress || launcher)
        val timings = File(dir, if (stress) "stress.csv" else "shop.csv")
        timings.writeText("stage,action,ms,pss_kib,native_kib,graphics_kib\n")
        for (stage in PetStage.entries) {
            val adult = if (coquette) R.string.coquette_adult else R.string.growth_stage_adult
            val before = repo.getCoinBalance(null)
            check(growth.debugSetStage(pet, stage))
            val capture = if (launcher && android.os.Build.VERSION.SDK_INT >= 29) ExplorerLauncherCapture(dir, stage) else null
            var desktop: PetView? = null
            val intent = MainActivity.createIntent(context, PixelPalsDestination.STORE, StoreSection.COSMETICS)
            ActivityScenario.launch<MainActivity>(intent).use { scenario ->
                lateinit var activity: MainActivity
                scenario.onActivity { activity = it }
                withContext(Dispatchers.Main) {
                    fun tab(): CosmeticsTabFragment? {
                        val store = activity.supportFragmentManager.findFragmentByTag(PixelPalsDestination.STORE.fragmentTag)
                            as? StoreFragment ?: return null
                        return store.childFragmentManager.fragments.filterIsInstance<CosmeticsTabFragment>().firstOrNull()
                    }
                    fun opener() = tab()?.view?.findViewById<Button>(R.id.openExplorer)
                    await("catalogue") { opener()?.let { it.isShown && it.isEnabled && it.width > 0 && it.hasWindowFocus() } == true }
                    if (capture != null && android.os.Build.VERSION.SDK_INT >= 29) {
                        PetService.requestPetChange(activity, pet)
                        desktop = capture.hidden()
                    }
                    save(activity.window.decorView, "catalogue-$stage")
                    var start = SystemClock.elapsedRealtime()
                    check(opener()!!.performClick())
                    val field = CosmeticsTabFragment::class.java.getDeclaredField("previewDialog").apply { isAccessible = true }
                    val dialog = field.get(tab()) as AlertDialog
                    val decor = dialog.window!!.decorView
                    val room = decor.tree().filterIsInstance<LookFittingRoom>().single()
                    check(room.look == look)
                    suspend fun timed(name: String) {
                        await(name) { room.ready && room.width > 0 && room.hasWindowFocus() }
                        val ms = SystemClock.elapsedRealtime() - start
                        withContext(Dispatchers.IO) {
                            val info = Debug.MemoryInfo().also { Debug.getMemoryInfo(it) }
                            val native = Debug.getNativeHeapAllocatedSize() / 1024
                            val graphics = info.getMemoryStat("summary.graphics")
                            timings.appendText("$stage,$name,$ms," + info.totalPss + ",$native,$graphics\n")
                        }
                    }
                    fun enabled(id: Int) = room.tree().filterIsInstance<Button>().any {
                        it.isShown && it.isEnabled && it.text == context.getString(id)
                    }
                    suspend fun press(id: Int) {
                        val text = if (id == R.string.explorer_buy) context.getString(id, look.price) else context.getString(id)
                        fun button() = room.tree().filterIsInstance<Button>().firstOrNull {
                            it.isShown && it.isEnabled && it.text.toString() == text
                        }
                        await(text) { button() != null }
                        start = SystemClock.elapsedRealtime()
                        check(button()!!.performClick())
                    }
                    timed("open")
                    save(decor, "preview-$stage")
                    if (astral) {
                        press(R.string.astral_magic)
                        delay(1020)
                        save(decor, "magic-$stage")
                    }
                    if (gardener) {
                        val model = LookFittingRoom::class.java.getDeclaredField("stageView")
                            .apply { isAccessible = true }.get(room)
                        val clock = model.javaClass.getDeclaredField("elapsed").apply { isAccessible = true }
                        press(R.string.gardener_shell)
                        await("shell") { clock.getLong(model) % 3120 in 1150L..1650L }
                        save(decor, "shell-$stage", settle = false)
                        press(R.string.gardener_pinwheel)
                        await("pinwheel") { clock.getLong(model) % 1440 in 740L..990L }
                        save(decor, "pinwheel-$stage", settle = false)
                    }
                    if (ninja) {
                        val model = LookFittingRoom::class.java.getDeclaredField("stageView")
                            .apply { isAccessible = true }.get(room)
                        val clock = model.javaClass.getDeclaredField("elapsed").apply { isAccessible = true }
                        press(R.string.ninja_camouflage)
                        await("camouflage") { clock.getLong(model) % 1680 in 520L..700L }
                        save(decor, "camouflage-$stage", settle = false)
                        press(R.string.ninja_hunt)
                        val contact = if (stage == PetStage.BABY) 1150L else 780L
                        await("hunt") { clock.getLong(model) % 2200 - contact in 170L..265L }
                        save(decor, "hunt-$stage", settle = false)
                    }
                    press(R.string.explorer_walk)
                    save(decor, "walk-$stage")
                    press(R.string.explorer_turn)
                    press(if (stage == PetStage.BABY) adult else R.string.growth_stage_baby)
                    timed("other")
                    if (coquetteLauncher || astral || ninja || gardener) {
                        // Exercise a second window without interacting with the user's privacy options.
                        val model = LookFittingRoom::class.java.getDeclaredField("stageView")
                            .apply { isAccessible = true }.get(room)
                        val clock = model.javaClass.getDeclaredField("elapsed").apply { isAccessible = true }
                        await("turn started") { clock.getLong(model) > 0 }
                        val notice = AlertDialog.Builder(activity).setMessage(R.string.app_name).show()
                        val paused = try {
                            await("focus lost") { !room.hasWindowFocus() }
                            val elapsed = clock.getLong(model)
                            delay(300)
                            assertEquals(elapsed, clock.getLong(model))
                            elapsed
                        } finally {
                            notice.dismiss()
                        }
                        await("turn resumed") { room.hasWindowFocus() && clock.getLong(model) > paused }
                    }
                    save(decor, "turn-from-$stage")
                    press(if (stage == PetStage.BABY) R.string.growth_stage_baby else adult)
                    timed("return")
                    press(if (coquette) R.string.coquette_sit else R.string.explorer_stand)
                    repeat(20) {
                        press(if (it % 2 == 0) R.string.explorer_plain else look.style)
                        timed("switch-" + (it+1))
                        if (it == 0) save(decor, "plain-$stage")
                        delay(180)
                    }
                    if (gardener) {
                        for (dressed in listOf(false, true)) {
                            val textures = ExplorerMemoryProbe.fittingTextures(room, dressed)
                            assertEquals(26 * 192 * 192 * 4, textures.sumOf { it.allocationByteCount })
                        }
                    }
                    if (ninja) {
                        val preview = ExplorerMemoryProbe.fittingTextures(room, true)
                        val original = ExplorerMemoryProbe.fittingTextures(room, false)
                        assertEquals(14 * 192 * 192 * 4, preview.sumOf { it.allocationByteCount })
                        assertEquals(11 * 192 * 192 * 4, original.sumOf { it.allocationByteCount })
                    }
                    if (astral) {
                        val dressed = ExplorerMemoryProbe.fittingTextures(room, true)
                        val original = ExplorerMemoryProbe.fittingTextures(room, false)
                        assertEquals(16 * 216 * 216 * 4, dressed.sumOf { it.allocationByteCount })
                        assertEquals(17 * 192 * 192 * 4, original.sumOf { it.allocationByteCount })
                        val liveArt = withContext(Dispatchers.IO) {
                            checkNotNull(com.pixelpals.app.core.visuals.LumiAstral.load(context.assets, stage))
                        }
                        assertTrue(liveArt.motion.containsAll(dressed))
                    }
                    assertEquals(stage, growth.stageOf(pet))
                    assertEquals(pet, SelectedPetStore(context).load())
                    if (stage == PetStage.BABY && !owned) {
                        press(R.string.explorer_buy)
                        save(decor, "confirm")
                        press(android.R.string.cancel)
                        assertEquals(before, repo.getCoinBalance(null))
                        assertFalse(repo.isCosmeticOwned(look.product))
                        press(R.string.explorer_buy)
                        delay(500)
                        press(R.string.explorer_yes)
                        await("purchase") { enabled(R.string.store_equip_button) }
                        timed("purchase")
                        save(decor, "purchased")
                    }
                    suspend fun equip(on: Boolean, label: String) {
                        press(if (on) R.string.store_equip_button else R.string.store_unequip_button)
                        await(label) {
                            look.equipped() == on &&
                                enabled(if (on) R.string.store_unequip_button else R.string.store_equip_button)
                        }
                        if (capture != null && android.os.Build.VERSION.SDK_INT >= 29) desktop = capture.hidden(desktop)
                        timed(label)
                    }
                    if (look.equipped()) {
                        equip(false, "remove")
                        save(decor, "removed-$stage")
                    }
                    equip(true, "equip")
                    if (launcher) {
                        // Only compare retained memory at equivalent, settled points. No GC in the frame benchmark.
                        suspend fun settled(index: Int) {
                            withContext(Dispatchers.IO) {
                                Runtime.getRuntime().gc()
                                System.runFinalization()
                                Runtime.getRuntime().gc()
                            }
                            delay(450)
                            start = SystemClock.elapsedRealtime()
                            timed("settled-$index")
                            if (stress) withContext(Dispatchers.IO) {
                                ExplorerMemoryProbe.saveTextures(File(dir, "stress-$stage-$index.txt"))
                            }
                        }
                        val preview = ExplorerMemoryProbe.fittingTextures(room, true)
                        val expected = when (look) {
                            PetLook.COQUETTE -> 8 * 240 * 240 * 4
                            PetLook.ASTRAL -> 16 * 216 * 216 * 4
                            PetLook.GARDENER -> 26 * 192 * 192 * 4
                            PetLook.NINJA -> 14 * 192 * 192 * 4
                            PetLook.EXPLORER -> 23 * 256 * 1024
                        }
                        assertEquals(expected, preview.sumOf { it.allocationByteCount })
                        if (coquette) {
                            val original = ExplorerMemoryProbe.fittingTextures(room, false)
                            val count = if (stage == PetStage.BABY) 6 else 8
                            assertEquals(count * 192 * 192 * 4, original.sumOf { it.allocationByteCount })
                            File(dir, "comparison-$stage.txt").writeText("original_bytes=" +
                                original.sumOf { it.allocationByteCount } + "\ncoquette_bytes=$expected\n")
                        }
                        settled(0)
                        repeat(if (stress) 80 else 20) { index ->
                            equip(index % 2 == 1, "wardrobe-" + (index + 1))
                            delay(120)
                            if ((index + 1) % 10 == 0) settled(index + 1)
                        }
                        assertEquals(preview, ExplorerMemoryProbe.fittingTextures(room, true))
                        if (coquette) {
                            val dress = checkNotNull(checkNotNull(desktop).awaitInstinctActor().coquetteArt)
                            assertTrue(dress.motion.containsAll(preview))
                        }
                        if (gardener) {
                            val art = checkNotNull(checkNotNull(desktop).awaitInstinctActor().gardenerArt)
                            assertEquals(24, preview.count { it in art.motion })
                            assertEquals(2, preview.count { it !in art.motion })
                        }
                        if (ninja) {
                            val art = checkNotNull(checkNotNull(desktop).awaitInstinctActor().ninjaArt)
                            // The three turn images are exclusive to Home and the fitting room.
                            assertEquals(11, preview.count { it in art.motion })
                            assertEquals(3, preview.count { it !in art.motion })
                        }
                        if (astral) {
                            val actual = checkNotNull(desktop).awaitInstinctActor()
                            assertTrue(checkNotNull(actual.astralArt).motion.containsAll(preview))
                        }
                        if (look == PetLook.EXPLORER) withContext(Dispatchers.IO) {
                            val art = checkNotNull(CorgiExplorer.load(context.assets, stage))
                            assertEquals(preview, art.motion.toSet())
                            assertEquals(1024 * 1024, art.rest.allocationByteCount)
                            assertEquals(6 * 1024 * 1024, checkNotNull(CorgiExplorer.care(context.assets, stage)).allocationByteCount)
                        }
                    }
                    save(decor, "equipped-$stage")
                    dialog.dismiss()
                    await("close") { activity.window.decorView.hasWindowFocus() }
                    if (coquetteLauncher || astral || ninja || gardener) {
                        val cache = LookFittingRoom::class.java.getDeclaredField("comparison").apply { isAccessible = true }
                        check((cache.get(room) as Map<*, *>).isEmpty())
                    }
                    save(activity.window.decorView, "wardrobe-$stage")
                }
            }
            assertEquals(before - if (!owned && stage == PetStage.BABY) look.price else 0, repo.getCoinBalance(null))
            assertTrue(repo.isCosmeticOwned(look.product))
            ActivityScenario.launch<MainActivity>(MainActivity.createIntent(context, PixelPalsDestination.HOME)).use { scenario ->
                lateinit var activity: MainActivity
                scenario.onActivity { activity = it }
                withContext(Dispatchers.Main) {
                    await("home-$stage") {
                        activity.findViewById<HomeSceneView>(R.id.companionScene)?.let {
                            it.isShown && it.hasWindowFocus() && when (look) {
                                PetLook.COQUETTE -> it.coquetteArt != null
                                PetLook.ASTRAL -> it.astralArt != null
                                PetLook.GARDENER -> it.gardenerArt != null
                                PetLook.NINJA -> it.ninjaArt != null
                                PetLook.EXPLORER -> it.explorerPortrait != null
                            }
                        } == true
                    }
                    save(activity.window.decorView, "home-$stage")
                }
            }
            if (capture != null && android.os.Build.VERSION.SDK_INT >= 29) withContext(Dispatchers.Main) {
                val activeDesktop = requireNotNull(desktop)
                if (!stress && InstrumentationRegistry.getArguments().getString("skipClips") != "true") {
                    capture.record(activeDesktop)
                }
                PetService.stopPet(context)
                await("stop-$stage") { !PetService.isRunning && !activeDesktop.isAttachedToWindow }
            }
        }
    }
}
