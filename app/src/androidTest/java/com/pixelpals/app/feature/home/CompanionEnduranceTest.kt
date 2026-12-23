package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.BatteryManager
import android.os.Debug
import android.os.Process
import android.os.SystemClock
import android.view.WindowManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.PetView
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.care.scene.CareSceneOrigin
import com.pixelpals.app.core.motion.SeededPetRandom
import com.pixelpals.app.core.motion.InstinctChapter
import com.pixelpals.app.core.domain.PetState
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.data.prefs.PetGrowthStore
import com.pixelpals.app.database.CompanionHomeEntity
import com.pixelpals.app.database.HomeDecorationEntity
import com.pixelpals.app.feature.overlay.behavior.BaseBehavior
import com.pixelpals.app.feature.overlay.behavior.GingerBehavior
import com.pixelpals.app.status.CareAction
import com.pixelpals.app.status.PetMood
import com.pixelpals.app.status.PetStatusSnapshot
import java.io.File
import java.lang.ref.WeakReference
import java.lang.reflect.Field
import java.lang.reflect.Method
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Accelerate visible time by default. Pass -e paced true to draw every frame at 20 Hz. */
@RunWith(AndroidJUnit4::class)
class CompanionEnduranceTest {
    private val context = IsolatedHomeContext(InstrumentationRegistry.getInstrumentation().targetContext)
    private val report = File(context.cacheDir, "companion-endurance.csv")
    private val paced: Boolean = InstrumentationRegistry.getArguments().getString("paced") == "true"
    private val profiling = InstrumentationRegistry.getArguments().getString("profileLoops") == "true"
    private val roomHour = InstrumentationRegistry.getArguments().getString("roomHour")?.toInt()
        ?.also { require(it in 0..23) }
    private val battery: BatteryManager = context.getSystemService(BatteryManager::class.java)
    private fun field(name: String): Field = PetView::class.java.getDeclaredField(name).apply { isAccessible = true }
    private val update: Method = PetView::class.java.getDeclaredMethod("update", Float::class.javaPrimitiveType)
        .apply { isAccessible = true }
    private val activeSeconds: Field = field("activeSecondsAccumulator")
    private val statusLoaded: Field = field("statusLoaded")

    @After fun cleanup(): Unit = context.clearPreferences()

    @Test fun bothSurfacesKeepCycling(): Unit = runBlocking {
        CompanionPreferences(context).apply {
            reducedMotion = false
            restSchedule = restSchedule.copy(enabled = false, followDoNotDisturb = false)
        }
        report.writeText("pet,minute,wall_ms,cpu_ms,pss_kib,java_kib,native_kib,charge_uah,level,room_finishes,desktop_finishes\n")
        if (profiling) File(context.cacheDir, "companion-profile.csv").writeText("pet,phase,thread_cpu_ms,calls\n")
        val pets = listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI)
        val reverse = InstrumentationRegistry.getArguments().getString("reverse") == "true"
        for (pet in if (reverse) pets.reversed() else pets) {
            withContext(Dispatchers.Main) { exercise(pet, run = ::measure) }
        }
    }

    /** Reverse the load order to separate cold process costs from species-specific costs. */
    @Test fun repeatedLoadsReleaseBothViews(): Unit =
        verifyRelease(listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI), false)

    private val second = listOf(PetType.MOKI, PetType.TARO, PetType.PATITO)

    private val flyers: List<PetType> = listOf(PetType.BLOOP, PetType.ANGEL, PetType.DIABLILLO)

    private val fourth = listOf(PetType.YUKI, PetType.MENTA, PetType.TELA)

    @Test fun fourthGroupReleasesBothAges(): Unit = verifyRelease(fourth, true)

    @Test fun flyersReleaseBothAges(): Unit = verifyRelease(flyers, true)

    @Test fun secondGroupReleasesBothAges(): Unit = verifyRelease(second, true)

    private fun verifyRelease(pets: List<PetType>, bothAges: Boolean): Unit = runBlocking {
        CompanionPreferences(context).apply {
            reducedMotion = false
            restSchedule = restSchedule.copy(enabled = false, followDoNotDisturb = false)
        }
        val rooms = mutableListOf<WeakReference<HomeSceneView>>()
        val overlays = mutableListOf<WeakReference<PetView>>()
        val file = File(context.cacheDir, "companion-reloads.csv")
        file.writeText("round,pet,loaded_pss_kib,released_pss_kib,java_kib,native_kib,rooms_alive,overlays_alive\n")
        repeat(8) { round ->
            for (pet in if (round % 2 == 0) pets else pets.reversed()) {
                var loaded = 0L
                withContext(Dispatchers.Main) {
                    val age = if (bothAges) PetStage.entries[round % 2] else null
                    exercise(pet, age) { _, scene, view, canvas ->
                        rooms.add(WeakReference(scene))
                        overlays.add(WeakReference(view))
                        repeat(40) {
                            scene.advanceScene(50)
                            update.invoke(view, .05f)
                            scene.draw(canvas)
                            view.draw(canvas)
                        }
                        loaded = Debug.getPss()
                    }
                }
                // Allow async artwork loads and callbacks to drain before checking reachability.
                delay(150)
                System.gc()
                System.runFinalization()
                delay(100)
                val runtime = Runtime.getRuntime()
                file.appendText(listOf(round + 1, pet, loaded, Debug.getPss(),
                    (runtime.totalMemory() - runtime.freeMemory()) / 1024,
                    Debug.getNativeHeapAllocatedSize() / 1024, rooms.count { it.get() != null },
                    overlays.count { it.get() != null }).joinToString(",") + "\n")
            }
        }
        // A single GC request is advisory. Retry before reporting retained views.
        withTimeout(5_000) {
            while (rooms.any { it.get() != null } || overlays.any { it.get() != null }) {
                delay(200)
                System.gc()
            }
        }
    }

    private suspend fun exercise(
        pet: PetType,
        stage: PetStage? = null,
        run: suspend (PetType, HomeSceneView, PetView, Canvas) -> Unit,
    ) {
        val scene = HomeSceneView(context)
        val view = if (stage == null) PetView(context, 1080, 2400, 288, pet)
            else context.replayDesktop(pet, stage)
        val bitmap: Bitmap = Bitmap.createBitmap(1000, 760, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        try {
            val status = PetStatusSnapshot(pet.name.lowercase(), 91, 75, 74, 80, 35, PetMood.HAPPY, 1, 10, CareAction.PLAY, 1)
            val home = CompanionHomeEntity(status.petId, desktopObject = "fern")
            scene.layout(0, 0, 1000, 760)
            scene.reviewHour = roomHour
            if (pet in flyers || pet in fourth) scene.reviewSeed = 42
            if (pet == PetType.YUKI) scene.temperatureReader = { 34f }
            scene.onInvitation = {}
            scene.loadPet(pet, view.petStage)
            scene.reviewSeed = null
            scene.home = home
            scene.placements = listOf(HomeDecorationEntity(status.petId, "fern", 4, 2))
            scene.invitationStatus = status
            scene.setMemoryHistory(pet, emptyList())
            view.layoutParams = WindowManager.LayoutParams().apply {
                width = 360
                height = 360
                x = 340
                y = view.bounds.floor
            }
            view.layout(0, 0, 360, 360)
            view.draw(canvas)
            val behavior = if (pet in flyers || pet in fourth) view.awaitInstinctActor() else field("behaviorLazy").get(view) as BaseBehavior
            view.setCompanionHome(home, emptyList())
            val loading = BaseBehavior::class.java.getDeclaredField("isLoading").apply { isAccessible = true }
            withTimeout(12_000) {
                while (loading.getBoolean(behavior) || !statusLoaded.getBoolean(view) ||
                    CompanionBond.supports(pet) && (behavior.bodyLanguage == null || view.discovery?.loaded != true) ||
                    behavior is GingerBehavior && !behavior.hasBondArtwork) delay(25)
            }
            view.petStatus = status
            if (pet == PetType.YUKI) view.onBatteryTemperatureChanged(34f)
            view.state = PetState.IDLE
            behavior.reset()
            view.hideBubble()
            field("isAnimating").setBoolean(view, true)
            run(pet, scene, view, canvas)
        } finally {
            scene.releasePet()
            view.pauseAnimation()
            (field("behaviorLazy").get(view) as? BaseBehavior)?.destroy()
            (field("uiScope").get(view) as CoroutineScope).cancel()
            bitmap.recycle()
        }
    }

    @Test fun walkingCorgiPlantsBeforeClaimingTheRoomEncounter(): Unit = runBlocking {
        val report = File(context.cacheDir, "braking.csv")
        report.writeText("stage,visible_ms_after_cloud,travel_px\n")
        for (stage in PetStage.entries) {
            context.clearPreferences()
            CompanionPreferences(context).apply {
                reducedMotion = false
                restSchedule = restSchedule.copy(enabled = false, followDoNotDisturb = false)
            }
            withContext(Dispatchers.Main) {
                exercise(PetType.CORGI, stage) { _, _, view, canvas ->
                    val actor: BaseBehavior = field("behaviorLazy").get(view) as BaseBehavior
                    val responses: CompanionResponses = requireNotNull(view.responses)
                    field("lastTimeGreetingCheckAt").setLong(view, System.currentTimeMillis())
                    repeat(5) { update.invoke(view, .05f) }
                    check(actor.canInvite && !actor.canSignal)
                    view.isCareCloudOpen = { true }
                    responses.remember(CareSceneOrigin.ROOM, CareSceneAction.PET, false)
                    repeat(4) { update.invoke(view, .05f) }
                    check(responses.hasPending(CareSceneOrigin.OVERLAY))
                    view.isCareCloudOpen = { false }
                    val startX: Int = view.windowX
                    val ticks: Int = (1..40).first { _ ->
                        update.invoke(view, .05f)
                        view.reactions?.active == ContextCue.REMEMBER
                    }
                    check(ticks > 1 && startX != view.windowX && actor.canSignal)
                    check(view.reactions?.response == CareSceneAction.PET)
                    check(!responses.hasPending(CareSceneOrigin.OVERLAY))
                    view.draw(canvas)
                    report.appendText("$stage,${ticks * 50},${kotlin.math.abs(startX - view.windowX)}\n")
                }
            }
        }
    }

    @Test fun lumiUsesTheWalkingClipOnBothSurfacesAfterAStillSpell(): Unit = runBlocking {
        for (stage in PetStage.entries) {
            context.clearPreferences()
            CompanionPreferences(context).apply {
                reducedMotion = false
                restSchedule = restSchedule.copy(enabled = false, followDoNotDisturb = false)
            }
            withContext(Dispatchers.Main) {
                exercise(PetType.LUMI, stage) { _, scene, view, canvas ->
                    val home: DailyRoutine = requireNotNull(scene.routine)
                    val desktop: DailyRoutine = requireNotNull(view.routine)
                    val motion: CompanionMotion = HomeSceneView::class.java.getDeclaredField("motion").run {
                        isAccessible = true
                        get(scene) as CompanionMotion
                    }
                    field("lastTimeGreetingCheckAt").setLong(view, System.currentTimeMillis())
                    val start: Float = motion.x
                    // Simulate only the elapsed stationary time. The views must own the walk and its target.
                    repeat(220) { home.trackPosition(.1f, (start - 140f) / 720f, false) }
                    scene.advanceScene(50)
                    check(home.current == RoutineStep.WALK && scene.activity == CompanionActivity.EXPLORE)
                    repeat(36) { scene.advanceScene(50) }
                    check(kotlin.math.abs(start - motion.x) > 5f)
                    scene.draw(canvas)
                    scene.pause()
                    update.invoke(view, .05f)
                    val x: Int = view.windowX
                    repeat(220) { desktop.trackPosition(.1f, x.toFloat() / view.bounds.width, false) }
                    update.invoke(view, .05f)
                    check(desktop.current == RoutineStep.WALK)
                    repeat(36) { update.invoke(view, .05f) }
                    check(kotlin.math.abs(x - view.windowX) > 5)
                    check(view.windowX in 0..view.bounds.width)
                    view.draw(canvas)
                }
            }
        }
    }

    /** Alternate visible time for half an hour per pet and age. Keep wall time for storage. */
    @Test fun secondGroupDailyVisits(): Unit = verifyDailyVisits(second)

    @Test fun fourthGroupDailyVisits(): Unit = verifyDailyVisits(fourth)

    @Test fun flyerDailyVisits(): Unit = verifyDailyVisits(flyers)

    private fun verifyDailyVisits(group: List<PetType>): Unit = runBlocking {
        val daily = File(context.cacheDir, "instinct-daily.csv")
        val log = File(context.cacheDir, "instinct-events.csv")
        daily.writeText("pet,stage,desk_s,room_s,switches,desktop,room,cut,peak_still_ms,quiet_samples,pss_kib\n")
        log.writeText("pet,stage,elapsed_ms,host,action\n")
        for (stage in PetStage.entries) for (pet in group) {
            context.clearPreferences()
            val prefs = CompanionPreferences(context)
            prefs.reducedMotion = false
            prefs.restSchedule = prefs.restSchedule.copy(enabled = false, followDoNotDisturb = false)
            val trace = StringBuilder()
            withContext(Dispatchers.Main) {
                exercise(pet, stage) { _, scene, view, canvas ->
                    val actor = field("behaviorLazy").get(view) as BaseBehavior
                    val animating = field("isAnimating")
                    val status = view.petStatus
                    val action = requireNotNull(scene.instinct)
                    val chapters = mutableListOf<InstinctChapter>()
                    if (pet == PetType.TARO) scene.placements = listOf(HomeDecorationEntity("taro", "pinwheel", 4, 2))
                    view.onCareAffordance = { error("Unsolicited care for $pet") }
                    field("lastTimeGreetingCheckAt").setLong(view, System.currentTimeMillis())
                    var elapsed = 0
                    var desk = 0
                    var room = 0
                    var cuts = 0
                    var longest = 0
                    var quiet = 0
                    repeat(20) { visit ->
                        val desktop = visit % 2 == 0
                        if (desktop) {
                            scene.pause()
                            animating.setBoolean(view, true)
                            actor.resume()
                        } else {
                            view.pauseAnimation()
                            scene.resume()
                        }
                        val seconds = if (desktop) 135 else 45
                        var still = 0
                        var active = false
                        repeat(seconds * 20) { tick ->
                            val x = view.windowX
                            val y = view.windowY
                            val frame = view.currentFrame
                            elapsed += 50
                            if (desktop) {
                                if (tick % 200 == 0) activeSeconds.setFloat(view, 0f)
                                update.invoke(view, .05f)
                                check(!action.active)
                                still = if (x == view.windowX && y == view.windowY && frame == view.currentFrame)
                                    still + 50 else 0
                                longest = maxOf(longest, still)
                            } else {
                                scene.advanceScene(50)
                                check(!actor.instinctActive && view.instinctExpression == null)
                                if (scene.quietFrameDelayMs() > 0) {
                                    check(!action.active)
                                    quiet++
                                }
                            }
                            val started = if (desktop) actor.instinctActive else action.hunt != null ||
                                action.hop != null || action.wheel != null || action.flight != null || action.gesture != null
                            if (!active && started) {
                                val chapter = if (desktop) view.instinctStory?.chapter else action.chapter
                                val host = if (desktop) "desktop" else "room"
                                if (pet in flyers || pet in fourth) check((tick + 1) * 50 >= 5000) {
                                    "$pet $stage $host started on tick $tick after switching"
                                }
                                if (desktop) desk++ else room++
                                trace.appendLine("$pet,$stage,$elapsed,$host,${chapter?.name ?: "outing"}")
                                if (chapter != null) chapters.add(chapter)
                            }
                            active = started
                            if (tick % 100 == 0) {
                                if (desktop) view.draw(canvas) else scene.draw(canvas)
                                delay(1)
                            }
                            check(view.petStatus === status && view.isCareCloudOpen?.invoke() != true)
                        }
                        if (active && visit < 19) cuts++
                    }
                    val label = "$pet $stage desk=$desk room=$room chapters=$chapters"
                    check(elapsed == 1_800_000 && desk > 0 && room > 0) { label }
                    check(chapters.distinct() == listOf(InstinctChapter.DISCOVERY, InstinctChapter.PRACTICE,
                        InstinctChapter.CONFIDENCE)) { label }
                    val progress = context.getSharedPreferences("pixelpals_companion", android.content.Context.MODE_PRIVATE)
                    check(progress.getString(InstinctStory.keyFor(pet), null)?.substringBefore(':') ==
                        InstinctChapter.CONFIDENCE.name) { label }
                    check(prefs.habits(pet).highlights(System.currentTimeMillis()).isEmpty())
                    check(prefs.emotions(pet).snapshot(System.currentTimeMillis()) == null)
                    daily.appendText("$pet,$stage,1350,450,19,$desk,$room,$cuts,$longest,$quiet,${Debug.getPss()}\n")
                }
            }
            log.appendText(trace.toString())
        }
    }

    /** One visible host at a time. No answers, artificial rewards or active-minute writes. */
    @Test fun alternatingVisitsRespectUnansweredInvitations(): Unit = runBlocking {
        val hour = roomHour ?: 17
        val summary = File(context.cacheDir, "daily.csv")
        val events = File(context.cacheDir, "offers.csv")
        summary.writeText("pet,stage,desktop_s,room_s,switches,desktop_offers,room_offers,resumed,pauses," +
            "median_pause_ms,longest_pause_ms,frame_changes_in_longest,sleep_ms_in_longest,hour\n")
        events.writeText("pet,stage,host,elapsed_ms,invitation,story,resumed\n")
        for (stage in PetStage.entries) for (pet in listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI)) {
            context.clearPreferences()
            val prefs = CompanionPreferences(context).apply {
                reducedMotion = false
                restSchedule = restSchedule.copy(enabled = false, followDoNotDisturb = false)
            }
            val start = System.currentTimeMillis()
            check(PetGrowthStore(context).debugSetStage(pet, stage, start))
            val trace = StringBuilder()
            val result = withContext(Dispatchers.Main) {
                var elapsed = 0L
                val offers = mutableListOf<Long>()
                val pauses = mutableListOf<Int>()
                var longest = 0
                var longestChanges = 0
                var longestSleep = 0
                var desktopOffers = 0
                var transfers = 0
                exercise(pet, stage) { _, scene, view, canvas ->
                    val history = InvitationMemory(SeededPetRandom(hour * 10 + stage.ordinal))
                    val desk = CompanionInitiative(pet, history, { elapsed }, { hour })
                    val home = CompanionInitiative(pet, history, { elapsed }, { hour })
                    scene.initiative = home
                    scene.reviewHour = hour
                    scene.placements = scene.placements + HomeDecorationEntity(view.petStatus.petId,
                        if (pet == PetType.GINGER) "yarn" else "ball", 1, 2)
                    scene.elapsedRealtime = { elapsed }
                    scene.memory = CompanionMemory(pet, prefs) { start + elapsed }
                    view.initiative = desk
                    view.memory = CompanionMemory(pet, prefs) { start + elapsed }
                    view.onCareAffordance = { error("Unsolicited care for $pet") }
                    val status = view.petStatus
                    val params = view.layoutParams as WindowManager.LayoutParams
                    val animating = field("isAnimating")
                    val actor = field("behaviorLazy").get(view) as BaseBehavior
                    field("lastTimeGreetingCheckAt").setLong(view, start)
                    val minuteField = field("contextMinute")
                    val hourField = field("contextHour")
                    var lastStory: StoryTicket? = null
                    repeat(20) { visit ->
                        val desktop = visit % 2 == 0
                        val owner = if (desktop) desk else home
                        if (desktop) {
                            scene.pause()
                            animating.setBoolean(view, true)
                            actor.resume()
                        } else {
                            desk.handOff()
                            view.pauseAnimation()
                            scene.resume()
                        }
                        val hidden = if (desktop) home else desk
                        var planted = 0
                        var changes = 0
                        var asleep = 0
                        fun finishPause() {
                            if (planted >= 1000) pauses.add(planted)
                            if (planted > longest) {
                                longest = planted
                                longestChanges = changes
                                longestSleep = asleep
                            }
                            planted = 0
                            changes = 0
                            asleep = 0
                        }
                        // Switch during the first offer and return the saved desktop time on visit 2.
                        val seconds = when {
                            visit == 0 -> 25
                            visit == 2 -> 245
                            desktop -> 135
                            else -> 45
                        }
                        repeat(seconds * 20) { tick ->
                            val wasActive = owner.active
                            val x = params.x
                            val y = params.y
                            elapsed += 50L
                            if (desktop) {
                                if (tick % 200 == 0) {
                                    activeSeconds.setFloat(view, 0f)
                                    minuteField.setLong(view, System.currentTimeMillis() / 60_000L)
                                    hourField.setInt(view, hour)
                                }
                                val frame = view.currentFrame
                                update.invoke(view, .05f)
                                if (params.x == x && params.y == y) {
                                    planted += 50
                                    if (view.currentFrame != frame) changes++
                                    if (actor.isSleeping) asleep += 50
                                } else finishPause()
                            } else scene.advanceScene(50)
                            if (tick % 100 == 0) {
                                if (desktop) view.draw(canvas) else scene.draw(canvas)
                                delay(1)
                            }
                            check(!hidden.presenting && hidden.story == null)
                            check(view.petStatus === status && view.isCareCloudOpen?.invoke() != true)
                            if (wasActive == null && owner.active != null) {
                                val story = owner.story?.ticket
                                val host = if (desktop) "desktop" else "room"
                                trace.appendLine("$pet,$stage,$host,$elapsed,${owner.active},${story?.id ?: ""},${owner.resumedStory}")
                                if (owner.resumedStory) {
                                    val previous = requireNotNull(lastStory)
                                    check(story != null && previous.id == story.id && previous.surface != story.surface)
                                    check(previous.deadline == story.deadline && elapsed < story.deadline)
                                    transfers++
                                } else {
                                    if (offers.isNotEmpty()) {
                                        val floor = if (offers.size == 1) 150_000L else 300_000L
                                        check(elapsed - offers.last() >= floor) { trace.toString() }
                                    }
                                    offers.add(elapsed)
                                    if (desktop) desktopOffers++
                                }
                                lastStory = story
                            }
                        }
                        finishPause()
                    }
                }
                check(offers.any { it < 900_000L } && offers.any { it >= 900_000L } && desktopOffers > 0) { "$pet $stage $trace" }
                check(elapsed == 1_800_000L && pauses.isNotEmpty()) { "$pet $stage elapsed=$elapsed pauses=$pauses" }
                pauses.sort()
                val median = (pauses[(pauses.size - 1) / 2] + pauses[pauses.size / 2]) / 2
                listOf(pet, stage, 1350, 450, 19, desktopOffers, offers.size - desktopOffers, transfers,
                    pauses.size, median, longest, longestChanges, longestSleep, hour).joinToString(",")
            }
            events.appendText(trace.toString())
            summary.appendText("$result\n")
        }
    }

    private suspend fun measure(pet: PetType, scene: HomeSceneView, view: PetView, canvas: Canvas) {
        val room: DailyRoutine = requireNotNull(scene.routine)
        val desktop: DailyRoutine = requireNotNull(view.routine)
        val start: Long = SystemClock.elapsedRealtime()
        var visibleTime: Long = start
        val invitations = InvitationMemory()
        scene.elapsedRealtime = { visibleTime }
        scene.initiative = CompanionInitiative(pet, invitations, { visibleTime }, { 14 })
        view.initiative = CompanionInitiative(pet, invitations, { visibleTime }, { 14 })
        val cpu: Long = Process.getElapsedCpuTime()
        var roomFinishes: Int = 0
        var desktopFinishes: Int = 0
        var firstHalfRoom: Int = 0
        var firstHalfDesktop: Int = 0
        val minutes: Int = if (paced) 1 else 20
        val profile = if (profiling) LoopProfile(pet, context.cacheDir) else null
        for (minute in 0..minutes) {
            if (minute > 0) repeat(12) {
                // Yield to the UI thread, never convert accelerated time into real rewards.
                activeSeconds.setFloat(view, 0f)
                repeat(100) { frame ->
                    visibleTime += 50L
                    val roomBusy: Boolean = room.busy
                    val desktopBusy: Boolean = desktop.busy
                    val roomClosing: Boolean = !roomBusy && room.blocksAmbient
                    val desktopClosing: Boolean = !desktopBusy && desktop.blocksAmbient
                    if (profile == null) {
                        scene.advanceScene(50)
                        update.invoke(view, .05f)
                    } else {
                        profile.time(0) { scene.advanceScene(50) }
                        profile.time(1) { update.invoke(view, .05f) }
                    }
                    if (roomClosing) check(scene.initiative?.active == null) { "$pet interrupted a room pose" }
                    if (desktopClosing) check(view.initiative?.active == null) { "$pet interrupted a desktop pose" }
                    if (roomBusy && !room.busy && room.current != null) roomFinishes++
                    if (desktopBusy && !desktop.busy && desktop.current != null) desktopFinishes++
                    if (paced || frame % 20 == 0) {
                        if (profile == null) {
                            scene.draw(canvas)
                            view.draw(canvas)
                        } else {
                            profile.time(2) { scene.draw(canvas) }
                            profile.time(3) { view.draw(canvas) }
                        }
                    }
                    if (paced) delay((visibleTime - SystemClock.elapsedRealtime()).coerceAtLeast(1L))
                }
                if (!paced) delay(1)
            }
            if (minute == minutes / 2) {
                firstHalfRoom = roomFinishes
                firstHalfDesktop = desktopFinishes
            }
            val runtime: Runtime = Runtime.getRuntime()
            val sample: String = listOf(pet, minute, SystemClock.elapsedRealtime() - start,
                Process.getElapsedCpuTime() - cpu, Debug.getPss(), (runtime.totalMemory() - runtime.freeMemory()) / 1024,
                Debug.getNativeHeapAllocatedSize() / 1024, battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER),
                battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY), roomFinishes, desktopFinishes).joinToString(",")
            withContext(Dispatchers.IO) { report.appendText(sample + "\n") }
        }
        if (profile != null) withContext(Dispatchers.IO) { profile.write() }
        assertTrue("$pet room stopped", roomFinishes > firstHalfRoom)
        assertTrue("$pet desktop stopped", desktopFinishes > firstHalfDesktop)
        if (!paced) assertTrue("$pet slow start", firstHalfRoom > 0 && firstHalfDesktop > 0)
    }

    /** Optional -e profileLoops true. Use -e roomHour 14 or 22 for paired lighting runs. */
    private class LoopProfile(val pet: PetType, val directory: File) {
        private val phases = listOf("room-update", "desktop-update", "room-draw", "desktop-draw")
        private val times = LongArray(4)
        private val calls = IntArray(4)

        inline fun time(index: Int, block: () -> Unit) {
            val start = Debug.threadCpuTimeNanos()
            block()
            times[index] += Debug.threadCpuTimeNanos() - start
            calls[index]++
        }

        fun write() {
            File(directory, "companion-profile.csv").appendText(phases.indices.joinToString("") {
                "$pet,${phases[it]},${times[it] / 1_000_000},${calls[it]}\n"
            })
        }
    }
}
