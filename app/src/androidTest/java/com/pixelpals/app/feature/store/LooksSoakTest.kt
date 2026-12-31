package com.pixelpals.app.feature.store

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Debug
import android.os.ParcelFileDescriptor
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.view.ViewTreeObserver
import android.view.WindowManager
import android.view.inspector.WindowInspector
import androidx.test.core.app.ActivityScenario
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.MainActivity
import com.pixelpals.app.PetService
import com.pixelpals.app.PetView
import com.pixelpals.app.R
import com.pixelpals.app.core.services.AppServices
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.AtlasOutfit
import com.pixelpals.app.core.visuals.BloopWardrobe
import com.pixelpals.app.core.visuals.PatitoSheets
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.data.prefs.PetGrowthStore
import com.pixelpals.app.data.prefs.SelectedPetStore
import com.pixelpals.app.feature.care.CareScenePanel
import com.pixelpals.app.feature.home.CompanionMotion
import com.pixelpals.app.feature.home.CompanionPreferences
import com.pixelpals.app.feature.home.HomeLocomotion
import com.pixelpals.app.feature.home.HomeSceneView
import com.pixelpals.app.feature.home.awaitInstinctActor
import com.pixelpals.app.feature.overlay.behavior.BaseBehavior
import com.pixelpals.app.feature.overlay.behavior.PetAtlasSpec
import com.pixelpals.app.navigation.PixelPalsDestination
import java.io.File
import java.io.RandomAccessFile
import java.lang.ref.WeakReference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Only the disposable test application may grant outfits or change stage. */
@SdkSuppress(minSdkVersion = 29)
class LooksSoakTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val args = InstrumentationRegistry.getArguments()
    private val repo by lazy { AppServices.repository(context) }
    private val report by lazy { File(context.filesDir, "looks-soak.csv") }
    private val timing by lazy { File(context.filesDir, "looks-timing.csv") }
    private val start = SystemClock.elapsedRealtime()
    private val startCpu = Process.getElapsedCpuTime()
    private val retired = mutableListOf<Pair<String, WeakReference<View>>>()
    private val previousFrames = mutableListOf<WeakReference<Bitmap>>()
    private val reverse = args.getString("focus") == "illusionist-sailor"
    private val transition = reverse || args.getString("focus") == "sailor-illusionist"
    private val firstLook = if (reverse) PetLook.ILLUSIONIST else PetLook.SAILOR
    private val liveSwitch = transition && args.getString("liveSwitch") == "yes"
    private val previousRoom = mutableListOf<WeakReference<Bitmap>>()
    private var roomKiB = 0L
    private var pair = 0
    private var toolBytes = 0L
    private var signalBytes = 0L
    // Control run with Home alone, to separate its allocations from the hidden overlay.
    private val homeOnly = args.getString("homeOnly") == "yes"
    private val desktopReplay = args.getString("focus") == "desktop-seven"
    private val paths by lazy { File(context.filesDir, "looks-paths.csv") }
    private val interval = (args.getString("intervalMs")?.toLong() ?: 1500L).also { require(it in 500..15000) }
    private val rounds = (args.getString("rounds")?.toInt() ?: 4).also { require(it in 1..10) }

    private val products get() = context.packageName == "com.pixelpals.app.backupqaproducts" &&
        args.getString("disposablePackage") == context.packageName && com.pixelpals.app.BuildConfig.DEBUG

    private val fireDrill get() = context.packageName == "com.pixelpals.app.backupqabombero7" &&
        args.getString("disposablePackage") == context.packageName && com.pixelpals.app.BuildConfig.DEBUG &&
        args.getString("focus") == "bombero"

    private val collection get() = context.packageName == "com.pixelpals.app.backupqacollection2" &&
        args.getString("disposablePackage") == context.packageName && com.pixelpals.app.BuildConfig.DEBUG
    private var metrics: LookWindowMetrics? = null
    private val adultFour get() = collection && args.getString("focus") == "adult-four"
    private val crossing = args.getString("route") == "crossing"
    private val profileHome: Boolean get() = collection && homeOnly && args.getString("focus") == "clockmaker"
    private val recordWindowStages get() = profileHome || adultFour
    private val resumable = args.getString("pauseOnFocusLoss") == "yes"
    private val pauses by lazy { File(context.filesDir, "looks-pauses.csv") }
    private class LostFocus(message: String) : IllegalStateException(message)

    private val steady get() = products && args.getString("focus") == "stationary"
    private val splitSlots get() = steady && args.getString("splitSlots") == "true"
    private val fixedFrames by lazy { File(context.filesDir, "looks-stationary.csv") }
    private val endurance = args.getString("endurance")
    private val epochs by lazy { File(context.filesDir, "looks-epochs.csv") }
    private var windowNumber = 0

    private suspend fun setPilot(pet: com.pixelpals.app.core.domain.PetType) {
        val species = pet.name.lowercase()
        val extras = when (args.getString("effects")) {
            "off" -> emptyList()
            "single" -> listOf("trail_honey")
            "max" -> listOf("aura_prism", "touch_ripple", "trail_comet")
            else -> error("Expected off, single or max for this QA package")
        }
        repo.setEquippedCosmetic(species, null)
        for (id in extras) {
            val item = requireNotNull(com.pixelpals.app.data.catalog.CosmeticCatalog.findById(context, id))
            if (!repo.isCosmeticOwned(item.productId)) {
                repo.grantCoins(null, requireNotNull(item.coinPrice))
                repo.purchaseCosmeticWithCoins(species, id)
            }
            repo.setEquippedCosmetic(species, id)
            check(id in repo.getCosmeticEquipment(species))
        }
    }

    @Test fun cycle(): Unit = runBlocking {
        assumeTrue(context.packageName == "com.pixelpals.app.backupqaall12" || products || fireDrill || collection)
        check((homeOnly || Settings.canDrawOverlays(context)) && !PetService.isRunning)
        check(PetLook.entries.size == 24 && PetLook.entries.map { it.pet }.distinct().size == 12)
        if (!homeOnly) checkLauncher()
        if (args.getString("windowMetrics") == "yes") {
            require(collection && android.os.Build.VERSION.SDK_INT >= 36 && (!homeOnly || profileHome) && !transition)
            metrics = LookWindowMetrics(context)
        }
        if (resumable) {
            require(metrics != null && (args.getString("focus") == null || recordWindowStages))
            require(args.getString("capture") != "yes" || (adultFour && rounds == 1))
            pauses.writeText("pid,round,look,stage,reason,discard_from_ms,interrupted_ms,resumed_ms\n")
            if (recordWindowStages) File(context.filesDir, "looks-render.csv").writeText("")
        }
        if (endurance != null) {
            require(products && !homeOnly && args.getString("effects") == "max" &&
                endurance in listOf("idle", "active") && !transition && !desktopReplay)
            epochs.writeText("pid,round,look,stage,host,sample,mode,ms,cpu_ms,draws,requests\n")
        }
        val columns = if (transition) ",pair,room_kib,previous_room_kib" else ""
        report.writeText("pid,elapsed_ms,round,look,stage,host,sample,wall_ms,draws,bitmap_kib,pss_kib,native_kib,graphics_kib,java_used_kib,old_home,old_desktop,hidden_tools_kib,signals_kib,previous_motion_kib,gc_count$columns\n")
        timing.writeText("pid,round,look,stage,host,wall_ms,cpu_ms,main_us,draws,thermal,elapsed_ms,process_ms,gaps_us\n")
        CompanionPreferences(context).apply {
            hasSeenIntroduction = true
            reducedMotion = false
            restSchedule = restSchedule.copy(enabled = false, followDoNotDisturb = false)
        }
        if (desktopReplay) {
            check(!homeOnly)
            replayDesktopCases()
            return@runBlocking
        }
        if (transition) {
            check(!homeOnly)
            val pairs = (args.getString("pairs")?.toInt() ?: 3).also { require(it in 1..12) }
            for (round in 1..rounds) {
                repeat(pairs) {
                    pair++
                    try {
                        visit(round, firstLook, if (reverse) PetStage.BABY else PetStage.ADULT)
                        if (liveSwitch) withContext(Dispatchers.Main) {
                            check(PetService.isRunning && windows().single().petType == firstLook.pet)
                        }
                        if (reverse) visit(round, PetLook.SAILOR, PetStage.ADULT)
                        else visit(round, PetLook.ILLUSIONIST, PetStage.BABY)
                    } finally {
                        if (liveSwitch && PetService.isRunning) stopOverlay("pair $pair")
                    }
                }
                checkpoint(round)
            }
            return@runBlocking
        }
        if (steady) {
            require(!homeOnly && args.getString("effects") == "max" && rounds == 1 && endurance == null)
            fixedFrames.writeText("pid,round,look,stage,epoch,mode,ms,cpu_ms,draws,requested\n")
        }
        val looks = when (args.getString("focus")) {
            "adult-four" -> {
                require(adultFour && !homeOnly && metrics != null && resumable)
                val targets = if (crossing) listOf(PetLook.MESSENGER, PetLook.PAINTER)
                    else listOf(PetLook.SEAMSTRESS, PetLook.MESSENGER, PetLook.PAINTER, PetLook.FIREFIGHTER)
                args.getString("product")?.let { id -> listOf(targets.single { it.product == id }) } ?: targets
            }
            "clockmaker" -> {
                require(profileHome && metrics != null && resumable)
                listOf(PetLook.CLOCKMAKER)
            }
            "stationary" -> if (splitSlots) listOf(PetLook.EXPLORER, PetLook.COQUETTE, PetLook.ASTRAL)
                else listOf(PetLook.EXPLORER, PetLook.COQUETTE, PetLook.ASTRAL,
                    PetLook.ILLUSIONIST, PetLook.MESSENGER, PetLook.SEAMSTRESS)
            "bombero" -> listOf(PetLook.FIREFIGHTER)
            "product" -> listOf(requireNotNull(PetLook.byProduct(args.getString("product"))))
            "ginger-lumi" -> listOf(PetLook.COQUETTE, PetLook.ASTRAL)
            "lumi-ginger" -> listOf(PetLook.ASTRAL, PetLook.COQUETTE)
            null -> PetLook.entries
            else -> error("Unknown look sequence")
        }
        val cases = if (recordWindowStages) looks.map { it to PetStage.ADULT }
            else looks.flatMap { look -> PetStage.entries.map { look to it } }
        val ordered = if (args.getString("order") == "reverse") cases.asReversed() else cases
        for (round in 1..rounds) {
            val backwards = args.getString("order") == "abba" && round % 4 in 2..3
            for ((look, stage) in if (backwards) ordered.asReversed() else ordered) {
                if (resumable) visitWhenFree(round, look, stage)
                else {
                    if ((products || fireDrill || collection) && !homeOnly) checkLauncher()
                    visit(round, look, stage)
                }
            }
            checkpoint(round)
        }
    }

    // Keep the process alive for retention checks. A partial visit cannot contribute to either host.
    // Retry only a focus loss. Never mask a failed assertion, a timeout or a stopped service.
    private suspend fun visitWhenFree(round: Int, look: PetLook, stage: PetStage) {
        val files = listOf(report, timing, File(context.filesDir, "looks-power.csv"),
            File(context.filesDir, "looks-display.csv")) + if (recordWindowStages)
                listOf(File(context.filesDir, "looks-render.csv")) else emptyList()
        while (true) {
            val offsets = files.associateWith { it.length() }
            val begin = SystemClock.elapsedRealtime() - start
            try {
                checkLauncher()
                visit(round, look, stage)
                return
            } catch (lost: LostFocus) {
                val stopped = SystemClock.elapsedRealtime() - start
                check(!PetService.isRunning)
                offsets.forEach { (file, length) -> RandomAccessFile(file, "rw").use { it.setLength(length) } }
                var consecutive = 0
                while (consecutive < 3) {
                    check(SystemClock.elapsedRealtime() - start - stopped < 3_600_000L) { "Launcher still busy" }
                    delay(4000)
                    try {
                        checkLauncher()
                        consecutive++
                    } catch (_: LostFocus) {
                        consecutive = 0
                    }
                }
                pauses.appendText("${Process.myPid()},$round,$look,$stage,${lost.message},$begin,$stopped," +
                    "${SystemClock.elapsedRealtime() - start}\n")
            }
        }
    }

    private suspend fun replayDesktopCases() {
        if (args.getString("probe") == "yes") context.filesDir.resolve("looks-geometry.csv")
            .writeText("pet,stage,dx,dy,visible,changed,mean_channel_error,max_channel_error\n")
        val cases = listOf(
            PetLook.EXPLORER to PetStage.BABY, PetLook.EXPLORER to PetStage.ADULT,
            PetLook.COQUETTE to PetStage.BABY, PetLook.MESSENGER to PetStage.BABY,
            PetLook.MESSENGER to PetStage.ADULT, PetLook.AVIATOR to PetStage.ADULT,
            PetLook.PRINCESS to PetStage.BABY
        )
        paths.writeText("round,look,stage,seed,active,ambient,idle,changes,travel_px,other_state,first_x,first_y,last_x,last_y\n")
        try {
            for (round in 1..rounds) {
                System.setProperty("pixelpals.qa.seed", (41 + round).toString())
                for ((look, stage) in if (round % 2 == 1) cases else cases.reversed()) visit(round, look, stage)
                checkpoint(round)
            }
        } finally {
            System.clearProperty("pixelpals.qa.seed")
        }
    }

    private suspend fun visit(round: Int, look: PetLook, stage: PetStage) {
        val pet = look.pet
        val key = "$round,$look,$stage"
        if (products) setPilot(pet)
        check(PetGrowthStore(context).debugSetStage(pet, stage))
        SelectedPetStore(context).save(pet)
        if (!repo.isPetUnlocked(pet)) {
            val product = repo.getCatalog(pet).single { it.petType == pet }.productId
            repo.grantOwnedProduct(requireNotNull(product), "debug_preview")
        }
        if (!repo.isCosmeticOwned(look.product)) {
            repo.grantCoins(null, look.price)
            repo.purchaseLook(pet, look)
        }
        if (!look.equipped()) repo.equipLook(pet, look, true)
        check(look.equipped() && repo.isPetUnlocked(pet))
        try {
            val intent = MainActivity.createIntent(context, PixelPalsDestination.HOME)
            if (recordWindowStages) checkLauncher()
            ActivityScenario.launch<MainActivity>(intent).use { screen ->
                lateinit var activity: MainActivity
                screen.onActivity { activity = it; if (!homeOnly) PetService.requestPetChange(it, pet) }
                withContext(Dispatchers.Main) {
                    await("$key home") {
                        if (resumable && activity.lifecycle.currentState == androidx.lifecycle.Lifecycle.State.CREATED &&
                            !activity.isFinishing && !activity.isChangingConfigurations) {
                            // ActivityScenario delivered the resumed activity, then another app stopped it
                            // before the room became ready. Keep a real load timeout when QA is foreground.
                            val top = foregroundActivity()
                            if (top != null && context.packageName + "/" !in top && "com.android.launcher/" !in top) {
                                throw LostFocus("Home stopped before first frame")
                            }
                        }
                        val room = activity.findViewById<HomeSceneView>(R.id.companionScene)
                        room != null && room.pet == pet && room.isPetLoaded && room.isShown && room.hasWindowFocus() &&
                            field(room, "currentStage") == stage && windows().size == (if (homeOnly) 0 else 1) &&
                            PetService.isOwnAppForeground && (!liveSwitch ||
                                windows().singleOrNull()?.let { it.petType == pet && it.petStage == stage } == true)
                    }
                    val room = activity.findViewById<HomeSceneView>(R.id.companionScene)
                    if (products) check(room.equipment == repo.getCosmeticEquipment(pet.name.lowercase()).visible(true))
                    val desktop = if (homeOnly) null else windows().single().also {
                        it.awaitInstinctActor()
                        check(it.petStage == stage && it.petType == pet)
                        check((it.layoutParams as WindowManager.LayoutParams).type == WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY)
                    }
                    if (desktop != null) {
                        val actor = desktop.awaitInstinctActor()
                        val sheet = field(actor, "spriteSheetBitmap", BaseBehavior::class.java) as Bitmap
                        val cells = (field(actor, "lookCells", BaseBehavior::class.java) as? List<*>)?.filterIsInstance<Bitmap>()
                        val homeImages = spriteImages(requireNotNull(field(room, "locomotion"))).toSet()
                        // The overlay may have a smaller cold-start sheet for Bloop.
                        val scaled = look.pet == PetLook.ILLUSIONIST.pet && sheet.width < homeImages.single().width
                        check(scaled || homeImages.containsAll(cells ?: listOf(sheet))) { "$key duplicate motion atlas" }
                        previousFrames.removeAll { it.get() == null || it.get() in homeImages }
                    }
                    if (transition) roomKiB = roomImages(room).sumOf { it.allocationByteCount.toLong() } / 1024
                    // For paired movement measurements start the same crossing on both builds.
                    // Keep the normal acceleration, gait, drawing clock and real window.
                    val path = if (adultFour && crossing) (field(room, "motion") as CompanionMotion).apply {
                        finishExcursion(false, 140f, 650f)
                        visitPoint(860f, 650f)
                    } else null
                    if (recordWindowStages) metrics?.listen(activity.window)
                    if (!desktopReplay && !steady) observe(key, room, desktop) {
                        check(room.pet == pet && field(room, "currentStage") == stage && room.showPet && room.hasWindowFocus())
                        homeSize(room, look)
                    }
                    if (path != null) check(path.x > 490f) { "$key crossing did not advance: ${path.x}" }
                    if (transition) {
                        roomImages(room).forEach { previousRoom.add(WeakReference(it)) }
                        roomKiB = 0L
                    }
                }
            }
            // Keep the real service hidden during Home. Only Corgi needs a timed launcher visit.
            if (homeOnly || (adultFour && look != PetLook.FIREFIGHTER)) return
            withContext(Dispatchers.Main) {
                await("$key desktop") {
                    !PetService.isOwnAppForeground && windows().singleOrNull()?.let { it.isShown && isAnimating(it) } == true
                }
                val desktop = windows().single()
                val actor = desktop.awaitInstinctActor()
                if (desktopReplay) check(field(desktop, "motionRandom") is com.pixelpals.app.core.motion.SeededPetRandom)
                checkLauncher()
                if (steady) {
                    check(desktop.petType == pet && desktop.petStage == stage && look.equipped())
                    stationary(key, desktop)
                } else observe(key, desktop, desktop) {
                    check(desktop.petType == pet && desktop.petStage == stage && look.equipped())
                    desktopSize(actor, look, stage)
                }
                if (desktopReplay && args.getString("probe") == "yes") DesktopMotionProbe(desktop).verify()
                if (adultFour && args.getString("probe") == "firefighter" && rounds == 1) {
                    check(look == PetLook.FIREFIGHTER && stage == PetStage.ADULT && actor.firefighterReverse != null)
                    File(context.filesDir, "looks-geometry.csv")
                        .writeText("pet,stage,dx,dy,visible,changed,mean_channel_error,max_channel_error\n")
                    DesktopMotionProbe(desktop).verify(extendedStride = true)
                }
                if (collection && args.getString("probe") == "puppy" && look == PetLook.EXPLORER &&
                    stage == PetStage.BABY && args.getString("focus") == "product") {
                    check(actor.explorerPuppy)
                    DesktopMotionProbe(desktop).verify(extendedStride = true)
                }
                checkLauncher()
                val cells = (field(actor, "lookCells", BaseBehavior::class.java) as? List<*>)?.filterIsInstance<Bitmap>()
                cells?.distinct()?.forEach { previousFrames.add(WeakReference(it)) }
                if (cells == null) {
                    val sheet = field(actor, "spriteSheetBitmap", BaseBehavior::class.java) as Bitmap
                    previousFrames.add(WeakReference(sheet))
                }
            }
        } finally {
            if (!liveSwitch || look != firstLook) stopOverlay(key)
        }
    }

    /** Compare repeated draws of the exact same desktop pose. Freeze the autonomous simulation
     * only in this test, then advance the orbit while asking for 12 redraws/s in both conditions. */
    private suspend fun stationary(key: String, view: PetView) {
        view.pauseAnimation()
        val extras = repo.getCosmeticEquipment(view.petType.name.lowercase()).visible(true)
        check(extras.animated?.id == "aura_prism" && extras.trail?.id == "trail_comet" &&
            extras.touch?.id == "touch_ripple")
        val painter = field(view, "accents") as com.pixelpals.app.feature.home.ExtraMotionPainter
        val aura = view.javaClass.getDeclaredField("equippedCosmetic").apply { isAccessible = true }
        val time = view.javaClass.getDeclaredField("cosmeticClock").apply { isAccessible = true }
        val index = windowNumber++
        val off = com.pixelpals.app.data.catalog.CosmeticEquipment()
        val modes = if (splitSlots) {
            val lanterns = requireNotNull(com.pixelpals.app.data.catalog.CosmeticCatalog.findById(context, "aura_lanterns"))
            val items = listOf("off" to off, "touch" to off.copy(touch = extras.touch),
                "trail" to off.copy(trail = extras.trail), "prism" to off.copy(animated = extras.animated),
                "lanterns" to off.copy(animated = lanterns), "max" to extras)
            // Six actors. Each mode occupies each position once and follows every other mode once.
            listOf(0, 1, 5, 2, 4, 3).map { items[(it + index) % items.size] }
        } else List(4) { epoch ->
            if ((epoch in 1..2) != ((index / 2 + index) % 2 == 1)) "max" to extras else "off" to off
        }
        view.invalidate()
        delay(130)
        val frame = view.currentFrame
        val counter = view.viewTreeObserver
        var draws = 0
        val observer = ViewTreeObserver.OnDrawListener { draws++ }
        counter.addOnDrawListener(observer)
        try {
            val requests = 14
            for ((epoch, selection) in modes.withIndex()) {
                checkLauncher()
                val (mode, equipped) = selection
                painter.configure(equipped)
                aura.set(view, equipped.animated)
                if (splitSlots) {
                    // Exclude the initial icon decode and the first traversal of a new selection.
                    view.invalidate()
                    delay(150L)
                }
                val start = SystemClock.elapsedRealtime()
                val cpu = Process.getElapsedCpuTime()
                val count = draws
                repeat(requests) { step ->
                    if (step == requests / 2) checkLauncher()
                    check(view.isAttachedToWindow && view.isHardwareAccelerated && view.isShown &&
                        !isAnimating(view) && view.currentFrame == frame && !PetService.isOwnAppForeground)
                    time.setFloat(view, step / 12f)
                    view.invalidate()
                    delay((start + (step + 1) * 1000L / 12 - SystemClock.elapsedRealtime()).coerceAtLeast(1L))
                }
                val ms = SystemClock.elapsedRealtime() - start
                val used = Process.getElapsedCpuTime() - cpu
                val rendered = draws - count
                val sample = "${Process.myPid()},$key,${epoch + 1},$mode,$ms,$used,$rendered,$requests"
                withContext(Dispatchers.IO) { fixedFrames.appendText(sample + "\n") }
            }
        } finally {
            if (counter.isAlive) counter.removeOnDrawListener(observer)
        }
    }

    private suspend fun stopOverlay(key: String) = withContext(Dispatchers.Main) {
        PetService.stopPet(context)
        await("$key stop") { windows().isEmpty() && !PetService.isRunning }
    }

    private suspend fun observe(key: String, host: View, desktop: PetView?, size: () -> Long) {
        val overlay = host === desktop
        val name = if (overlay) "desktop" else "home"
        val observer = host.viewTreeObserver
        // Observe root traversal start times, not GPU presentation. Avoid allocation in onDraw.
        var draws = 0
        var last = 0L
        val gaps = LongArray((interval * 4 / 3 + 32).toInt())
        val trace = if (desktopReplay) DesktopTrace(requireNotNull(desktop)) else null
        val counter = ViewTreeObserver.OnDrawListener {
            val now = System.nanoTime()
            if (draws > 0) gaps[draws - 1] = (now - last) / 1000
            last = now
            draws++
            trace?.record()
        }
        metrics?.begin(host)
        observer.addOnDrawListener(counter)
        val begin = SystemClock.elapsedRealtime()
        val cpu = Process.getElapsedCpuTime()
        val main = Debug.threadCpuTimeNanos()
        try {
            val bytes = size()
            val n = windowNumber++
            repeat(4) { sample ->
                if (fireDrill || collection) {
                    delay(interval)
                    if (overlay) checkLauncher() else if (!host.hasWindowFocus()) throw LostFocus("Home lost focus")
                } else if (endurance == null) delay(interval)
                else {
                    // Reverse ABBA on every second variant. Only the renderer changes.
                    val base = (sample == 0 || sample == 3) != (n / 2 % 2 == 1)
                    val effects = !base || endurance == "active"
                    val equipment = repo.getCosmeticEquipment(desktop!!.petType.name.lowercase())
                    check(equipment.touch?.id == "touch_ripple" && equipment.trail?.id == "trail_comet" &&
                        equipment.animated?.id == "aura_prism")
                    val visible = if (effects) equipment else com.pixelpals.app.data.catalog.CosmeticEquipment()
                    if (host is HomeSceneView) host.equipment = visible
                    else {
                        val painter = field(host, "accents") as com.pixelpals.app.feature.home.ExtraMotionPainter
                        painter.configure(visible)
                        host.javaClass.getDeclaredField("equippedCosmetic").apply { isAccessible = true }
                            .set(host, visible.animated)
                    }
                    host.invalidate()
                    val pulse = host.javaClass.getDeclaredMethod("accent",
                        com.pixelpals.app.data.catalog.CosmeticEffect.Trigger::class.java, Boolean::class.javaPrimitiveType)
                        .apply { isAccessible = true }
                    val epoch = SystemClock.elapsedRealtime()
                    val cpuStart = Process.getElapsedCpuTime()
                    val startDraws = draws
                    var requests = 0
                    var next = 250L
                    while (true) {
                        val elapsed = SystemClock.elapsedRealtime() - epoch
                        if (elapsed >= interval) break
                        if (overlay) checkLauncher() else check(host.hasWindowFocus()) { "Home lost focus" }
                        if (endurance == "active" && elapsed >= next) {
                            // Exercise the same touch effect without opening a cloud or injecting system input.
                            pulse.invoke(host, com.pixelpals.app.data.catalog.CosmeticEffect.Trigger.TAP, requests % 2 == 0)
                            requests++
                            next += 1500L
                        }
                        delay(minOf(750L, interval - elapsed))
                    }
                    val duration = SystemClock.elapsedRealtime() - epoch
                    val used = Process.getElapsedCpuTime() - cpuStart
                    val mode = if (endurance == "active") "active" else if (effects) "max" else "off"
                    val line = "${Process.myPid()},$key,$name,${sample+1},$mode,$duration,$used,${draws-startDraws},$requests"
                    withContext(Dispatchers.IO) { epochs.appendText(line + "\n") }
                }
                check(host.isShown && host.isHardwareAccelerated && host.isAttachedToWindow && host.windowVisibility == View.VISIBLE)
                if (desktop == null) check(windows().isEmpty() && !PetService.isRunning)
                else check(windows().single() === desktop && isAnimating(desktop) == overlay &&
                    desktop.isShown == overlay && PetService.isRunning)
                check(PetService.isOwnAppForeground != overlay)
                check(bytes == size()) { "$key $name changed motion bank" }
                if (sample == 0) measureIcons(host, desktop)
                val elapsed = SystemClock.elapsedRealtime() - begin
                if (sample == 3) {
                    val mainUs = (Debug.threadCpuTimeNanos() - main) / 1000
                    val endCpu = Process.getElapsedCpuTime()
                    val count = draws
                    check(count > 1) { "$key $name did not redraw" }
                    val status = context.getSystemService(PowerManager::class.java).currentThermalStatus
                    val total = SystemClock.elapsedRealtime() - start
                    val header = "${Process.myPid()},$key,$name,$elapsed,${endCpu - cpu},$mainUs,$count,$status,$total,${endCpu - startCpu},"
                    withContext(Dispatchers.IO) {
                        timing.appendText(header + gaps.copyOf(count - 1).joinToString("|") + "\n")
                    }
                }
                record("$key,$name,${sample + 1},$elapsed,$draws,${bytes / 1024}")
            }
            check(draws > 1) { "$key $name did not redraw" }
            metrics?.finish("$key,$name")
            if (trace != null) paths.appendText("$key,${41 + key.substringBefore(',').toInt()},${trace.summary()}\n")
            if (args.getString("capture") == "yes") capture(host, "$key,$name")
        } finally {
            metrics?.close()
            if (observer.isAlive) observer.removeOnDrawListener(counter)
            retired.add(name to WeakReference(host))
        }
    }

    private inner class DesktopTrace(private val view: PetView) {
        private val clock = requireNotNull(field(view, "frameClock"))
        private val period = clock.javaClass.getDeclaredField("interval").apply { isAccessible = true }
        private var active = 0
        private var ambient = 0
        private var idle = 0
        private var changes = 0
        private var distance = 0.0
        private var other = 0
        private val x = view.windowX
        private val y = view.windowY
        private var lastX = x
        private var lastY = y
        private var frame = view.currentFrame
        fun record() {
            when (period.getLong(clock)) {
                in 0L..16L -> active++
                in 17L..33L -> ambient++
                else -> idle++
            }
            if (view.state != com.pixelpals.app.core.domain.PetState.IDLE) other++
            if (frame != view.currentFrame) changes++
            frame = view.currentFrame
            distance += kotlin.math.hypot((view.windowX - lastX).toDouble(), (view.windowY - lastY).toDouble())
            lastX = view.windowX
            lastY = view.windowY
        }
        fun summary(): String = "$active,$ambient,$idle,$changes,${distance.toInt()},$other,$x,$y,$lastX,$lastY"
    }

    private fun measureIcons(host: View, desktop: PetView?) {
        fun panel(view: View): CareScenePanel? {
            if (view is CareScenePanel) return view
            if (view is ViewGroup) for (i in 0 until view.childCount) panel(view.getChildAt(i))?.let { return it }
            return null
        }
        val hidden = if (host === desktop) null else panel(host.rootView)?.takeUnless { it.isShown }
        toolBytes = hidden?.let { view ->
            val buttons = (field(view, "buttons") as Map<*, *>).values.filterIsInstance<Button>()
            buttons.mapNotNull { button ->
                button.compoundDrawables[1]?.let { field(it, "icon") as? Bitmap }
            }.distinct().sumOf { it.allocationByteCount.toLong() }
        } ?: 0L
        signalBytes = listOfNotNull(host, desktop).distinct().flatMap { view ->
            val painter = field(view, "signalPainter") ?: return@flatMap emptyList()
            (field(painter, "art") as Map<*, *>).values.filterIsInstance<Bitmap>()
        }.distinct().sumOf { it.allocationByteCount.toLong() }
    }

    private suspend fun capture(host: View, key: String) {
        val bitmap = Bitmap.createBitmap(host.width, host.height, Bitmap.Config.ARGB_8888)
        try {
            host.draw(Canvas(bitmap))
            withContext(Dispatchers.IO) {
                val folder = File(context.filesDir, "looks-proof").apply { mkdirs() }
                File(folder, "$key.png").outputStream().use {
                    check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
                }
            }
        } finally {
            bitmap.recycle()
        }
    }

    private fun spriteImages(owner: Any): List<Bitmap> {
        val frames = field(requireNotNull(field(owner, "sprites")), "frames") as List<*>
        return frames.map { field(requireNotNull(it), "bitmap") as Bitmap }.distinct()
    }

    private fun roomImages(room: HomeSceneView): List<Bitmap> {
        val art = requireNotNull(field(room, "art3d"))
        val walk = requireNotNull(field(room, "locomotion"))
        val extra = field(walk, "restArtwork")?.let(::spriteImages).orEmpty() - spriteImages(walk).toSet()
        val props = listOf("decor", "starters").flatMap { (field(art, it) as Map<*, *>).values }
        return (props + extra + listOf(field(art, "backdrop"), field(art, "signature"), field(room, "nightLayer")))
            .filterIsInstance<Bitmap>().distinct()
    }

    private suspend fun checkpoint(round: Int) {
        delay(1500)
        if (metrics != null) {
            // Observe retention across rounds without forcing collection between them.
            record("$round,ALL,BOTH,settled,0,0,0,0")
            if (round < rounds) return
        }
        repeat(2) {
            Runtime.getRuntime().gc()
            System.runFinalization()
            delay(550)
        }
        retired.removeAll { it.second.get() == null }
        previousFrames.removeAll { it.get() == null }
        previousRoom.removeAll { it.get() == null }
        toolBytes = 0L
        signalBytes = 0L
        record("$round,ALL,BOTH,released,0,0,0,0")
    }

    private suspend fun record(key: String) = withContext(Dispatchers.IO) {
        val info = Debug.MemoryInfo().also { Debug.getMemoryInfo(it) }
        val java = Runtime.getRuntime().run { (totalMemory() - freeMemory()) / 1024 }
        val native = Debug.getNativeHeapAllocatedSize() / 1024
        val graphics = info.getMemoryStat("summary.graphics") ?: error("No graphics measurement")
        val prefix = "${Process.myPid()},${SystemClock.elapsedRealtime() - start},$key"
        fun retained(host: String) = retired.count { it.first == host && it.second.get() != null }
        val previous = previousFrames.mapNotNull { it.get() }.distinct().filterNot { it.isRecycled }
            .sumOf { it.allocationByteCount.toLong() }
        val gc = Debug.getRuntimeStat("art.gc.gc-count")
        val detail = if (transition) {
            val oldRoom = previousRoom.mapNotNull { it.get() }.distinct().filterNot { it.isRecycled }
                .sumOf { it.allocationByteCount.toLong() }
            ",$pair,$roomKiB,${oldRoom / 1024}"
        } else ""
        report.appendText("$prefix,${info.totalPss},$native,$graphics,$java,${retained("home")},${retained("desktop")}," +
            "${toolBytes / 1024},${signalBytes / 1024},${previous / 1024},$gc$detail\n")
    }

    private fun field(owner: Any, name: String, type: Class<*> = owner.javaClass): Any? =
        type.getDeclaredField(name).apply { isAccessible = true }.get(owner)

    private fun homeSize(room: HomeSceneView, look: PetLook): Long {
        val art = field(room, "locomotion") as HomeLocomotion
        check(when (look) {
            PetLook.FIREFIGHTER -> art.firefighter != null
            PetLook.EXPLORER -> art.explorer != null
            PetLook.COQUETTE, PetLook.PAINTER -> art.coquette?.look == look
            PetLook.ASTRAL, PetLook.DAWN -> art.astral?.look == look
            PetLook.NINJA, PetLook.RANGER -> art.ninja?.look == look
            PetLook.GARDENER, PetLook.CARTOGRAPHER -> art.gardener?.look == look
            PetLook.ILLUSIONIST, PetLook.ICE_CREAM -> art.ghostOutfit?.look == look
            PetLook.SAILOR, PetLook.RAINCOAT -> art.duckOutfit?.look == look
            else -> art.outfitSheet != null && art.atlasOutfit == AtlasOutfit.forLook(look)
        }) { "Missing $look in home" }
        val frames = field(requireNotNull(field(art, "sprites")), "frames") as List<*>
        val motion = frames.map { field(requireNotNull(it), "bitmap") as Bitmap }
        return bytes(motion + listOfNotNull(art.firefighter?.opposite?.reverse))
    }

    private fun desktopSize(actor: BaseBehavior, look: PetLook, stage: PetStage): Long {
        val type = BaseBehavior::class.java
        val sheet = field(actor, "spriteSheetBitmap", type) as Bitmap
        val spec = field(actor, "spriteSheetSpec", type) as PetAtlasSpec
        val cells = (field(actor, "lookCells", type) as? List<*>)?.filterIsInstance<Bitmap>()
        check(when (look) {
            PetLook.FIREFIGHTER -> com.pixelpals.app.core.visuals.BomberoSheets.owns(spec.atlasPath)
            PetLook.EXPLORER -> cells?.size == 23
            PetLook.COQUETTE, PetLook.PAINTER -> actor.coquetteArt?.look == look
            PetLook.ASTRAL, PetLook.DAWN -> actor.astralArt?.look == look
            PetLook.NINJA, PetLook.RANGER -> actor.ninjaArt?.look == look
            PetLook.GARDENER, PetLook.CARTOGRAPHER -> actor.gardenerArt?.look == look
            PetLook.ILLUSIONIST, PetLook.ICE_CREAM -> BloopWardrobe.forLook(look).owns(spec.atlasPath)
            PetLook.SAILOR, PetLook.RAINCOAT -> PatitoSheets.forLook(look).owns(spec.atlasPath)
            else -> spec.atlasPath == requireNotNull(AtlasOutfit.forLook(look)).folder(stage) + "/motion.webp"
        }) { "Missing $look in desktop" }
        if (look == PetLook.FIREFIGHTER) return bytes(listOf(sheet, requireNotNull(actor.firefighterReverse).reverse))
        return bytes(cells ?: listOf(sheet))
    }

    private fun bytes(bitmaps: List<Bitmap>): Long {
        check(bitmaps.isNotEmpty() && bitmaps.none { it.isRecycled })
        return bitmaps.distinct().sumOf { it.allocationByteCount.toLong() }
    }

    private fun isAnimating(view: PetView): Boolean = field(view, "isAnimating") as Boolean
    private fun windows(): List<PetView> = WindowInspector.getGlobalWindowViews().filterIsInstance<PetView>()

    private suspend fun await(label: String, condition: suspend () -> Boolean) {
        val begin = SystemClock.elapsedRealtime()
        while (!condition()) {
            check(SystemClock.elapsedRealtime() - begin < 15000) { "Timed out: $label" }
            delay(50)
        }
    }

    private suspend fun foregroundActivity() = withContext(Dispatchers.IO) {
        val fd = instrumentation.uiAutomation.executeShellCommand("dumpsys activity activities")
        ParcelFileDescriptor.AutoCloseInputStream(fd).bufferedReader().useLines { lines ->
            lines.firstOrNull { "topResumedActivity=" in it }
        }
    }

    private suspend fun checkLauncher() = withContext(Dispatchers.IO) {
        repeat(4) { attempt ->
            val top = foregroundActivity()
            if (top != null) {
                if (!("com.android.launcher/" in top ||
                    context.packageName == "com.pixelpals.app.backupqaproducts" &&
                    android.os.Build.HARDWARE == "ranchu" && "com.google.android.apps.nexuslauncher/" in top)) {
                    throw LostFocus("A different activity is in the foreground")
                }
                return@withContext
            }
            File(context.filesDir, "looks-missing-top.log").appendText("${Process.myPid()},${SystemClock.elapsedRealtime() - start},$attempt\n")
            delay(180)
        }
        error("No foreground activity reported by Android")
    }
}
