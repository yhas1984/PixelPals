package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.MotionEvent
import android.view.WindowManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.PetView
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.PetRandom
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.database.CompanionHomeEntity
import com.pixelpals.app.database.HomeDecorationEntity
import com.pixelpals.app.feature.overlay.behavior.BaseBehavior
import com.pixelpals.app.feature.overlay.behavior.CorgiBehavior
import com.pixelpals.app.feature.overlay.behavior.GingerBehavior
import com.pixelpals.app.feature.overlay.behavior.LumiBehavior
import com.pixelpals.app.feature.overlay.behavior.TestPetBridge
import com.pixelpals.app.feature.overlay.behavior.PetBehaviorFactory
import com.pixelpals.app.core.motion.SeededPetRandom
import com.pixelpals.app.status.CareAction
import com.pixelpals.app.status.PetMood
import com.pixelpals.app.status.PetStatusSnapshot
import java.io.File
import kotlinx.coroutines.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DailyRoutineRenderingTest {
    private val context = IsolatedHomeContext(InstrumentationRegistry.getInstrumentation().targetContext)
    private val pets = listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI)
    private val prefs = CompanionPreferences(context).apply {
        reducedMotion = false
        restSchedule = restSchedule.copy(enabled = false, followDoNotDisturb = false)
    }
    @After fun cleanup() = context.clearPreferences()

    private fun status(pet: PetType) = PetStatusSnapshot(pet.name.lowercase(), 91, 75, 74, 80, 35,
        PetMood.HAPPY, 1, 10, CareAction.PLAY, 1)

    private fun Bitmap.save(name: String) {
        File(context.cacheDir, name).outputStream().use { check(compress(Bitmap.CompressFormat.PNG, 100, it)) }
    }

    // Only fix the random choice and warmup. The actual views decide when each step is safe.
    private fun prepare(daily: DailyRoutine, choice: Int = 3) {
        DailyRoutine::class.java.getDeclaredField("random").apply { isAccessible = true }.set(daily, object : PetRandom {
            // After a discovery the morning weights can leave just three entries.
            override fun nextInt(from: Int, until: Int) = choice.coerceIn(from, until - 1)
            override fun nextFloat() = .5f
        })
        repeat(850) { daily.advance(.1f, true, 75, LearnedPersonality.initial) }
    }

    @Test fun favoriteSpotsAreSeparateForEachSurfaceAndPet() {
        prefs.rememberSpot(PetType.CORGI, false, .12f)
        prefs.rememberSpot(PetType.CORGI, true, .95f)
        prefs.rememberSpot(PetType.CORGI, false, .32f)
        val fresh = CompanionPreferences(context)
        assertEquals(.19f, requireNotNull(fresh.favoriteSpot(PetType.CORGI, false)), .001f)
        assertEquals(.92f, requireNotNull(fresh.favoriteSpot(PetType.CORGI, true)), .001f)
        assertNull(fresh.favoriteSpot(PetType.GINGER, true))
        prefs.rememberSpot(PetType.TARO, true, .4f)
        assertNull(fresh.favoriteSpot(PetType.TARO, true))
    }

    private suspend fun room(pet: PetType, stage: PetStage): HomeSceneView {
        val scene = HomeSceneView(context)
        scene.layout(0, 0, 1000, 760)
        scene.onInvitation = { if (it != null) fail("Unexpected invitation") }
        val snapshot = status(pet)
        scene.loadPet(pet, stage)
        scene.home = CompanionHomeEntity(snapshot.petId)
        scene.placements = listOf(HomeDecorationEntity(snapshot.petId, "ball", 1, 2))
        scene.invitationStatus = snapshot
        scene.setMemoryHistory(pet, emptyList())
        return scene
    }

    @Test fun pointingVisitsTheActualPlantAndReleasesRemovedOrHiddenTargets(): Unit = runBlocking {
        withContext(Dispatchers.Main) {
            for (pet in pets) for (stage in PetStage.entries) {
                val scene = room(pet, stage)
                try {
                    val item = HomeDecorationEntity(pet.name.lowercase(), "fern", 4, 1)
                    scene.placements = scene.placements + item
                    val before = scene.home
                    val status = scene.invitationStatus
                    assertFalse(scene.pointToDecoration("ball"))
                    scene.previewReducedMotion = true
                    assertFalse(scene.pointToDecoration("fern"))
                    scene.previewReducedMotion = false
                    assertTrue(scene.pointToDecoration("fern"))
                    scene.advanceScene(50)
                    assertEquals(item, scene.discovery?.item)
                    scene.placements = emptyList()
                    assertNull(scene.discovery)
                    scene.placements = listOf(item)
                    assertTrue(scene.performAccessibilityAction(com.pixelpals.app.R.id.companionInspect, null))
                    for (tick in 0..400) {
                        scene.advanceScene(50)
                        if (scene.routine?.current == RoutineStep.INSPECT) break
                    }
                    assertEquals("$pet $stage", item, scene.discovery?.item)
                    assertEquals(RoutineStep.INSPECT, scene.routine?.current)
                    assertEquals(CompanionActivity.OBSERVE, scene.activity)
                    assertNotNull(prefs.favoriteSpot(pet, false))
                    assertEquals(listOf("SNIFF", "curious", "meal_glow")[pets.indexOf(pet)], scene.expressionClip)
                    assertSame(status, scene.invitationStatus)
                    assertSame(before, scene.home)
                    scene.isEditing = true
                    assertNull(scene.discovery)
                    assertFalse(scene.pointToDecoration("fern"))
                } finally { scene.releasePet() }
            }
        }
    }

    @Test fun discoveriesUseSelectedArtAndRespondInsideTheExistingWindow(): Unit = runBlocking {
        val capture = InstrumentationRegistry.getArguments().getString("captureDiscoveries") == "true"
        val output = File(context.cacheDir, "discoveries-motion")
        if (capture) output.mkdirs()
        val sheet = Bitmap.createBitmap(1440, 816, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        val tile = Bitmap.createBitmap(360, 360, Bitmap.Config.ARGB_8888)
        val surface = Canvas(tile)
        val title = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 23f }
        val update = PetView::class.java.getDeclaredMethod("update", Float::class.javaPrimitiveType).apply { isAccessible = true }
        fun field(name: String) = PetView::class.java.getDeclaredField(name).apply { isAccessible = true }
        val rooms = mutableListOf<HomeSceneView>()
        val desktops = mutableListOf<PetView>()
        val items = listOf("sunflower", "fern", "moon_lamp")
        try {
            withContext(Dispatchers.Main) {
                for ((i, pet) in pets.withIndex()) {
                    val snapshot = status(pet)
                    val item = HomeDecorationEntity(snapshot.petId, items[i], 4, 2)
                    val scene = room(pet, PetStage.ADULT)
                    rooms.add(scene)
                    scene.placements = listOf(item)
                    prepare(requireNotNull(scene.routine))
                    val view = PetView(context, 1080, 2400, 288, pet)
                    desktops.add(view)
                    view.layoutParams = WindowManager.LayoutParams().apply {
                        width = 360; height = 360; x = 340; y = view.bounds.floor
                    }
                    view.layout(0, 0, 360, 360)
                    view.draw(surface)
                    val behavior = field("behaviorLazy").get(view) as BaseBehavior
                    view.setCompanionHome(CompanionHomeEntity(snapshot.petId, desktopObject = item.decorationId), emptyList())
                    withTimeout(12_000) {
                        while (behavior.bodyLanguage == null || !field("statusLoaded").getBoolean(view) ||
                            view.discovery?.loaded != true || behavior is GingerBehavior && !behavior.hasBondArtwork) delay(25)
                    }
                    view.petStatus = snapshot
                    view.onCareAffordance = { fail("Unexpected cloud for $pet") }
                    view.state = com.pixelpals.app.core.domain.PetState.IDLE
                    if (behavior is CorgiBehavior) behavior.resumeAfterCare(false, false) else behavior.reset()
                    view.hideBubble()
                    field("isAnimating").setBoolean(view, true)
                    field("ambientBubbleCooldown").setFloat(view, 100f)
                    field("lastTimeGreetingCheckAt").setLong(view, System.currentTimeMillis())
                    val daily = requireNotNull(view.routine)
                    prepare(daily)
                    for (tick in 0..600) {
                        if (scene.routine?.current != RoutineStep.INSPECT) scene.advanceScene(50)
                        if (daily.current != RoutineStep.INSPECT) update.invoke(view, .05f)
                        if (scene.routine?.current == RoutineStep.INSPECT && daily.current == RoutineStep.INSPECT) break
                    }
                    assertEquals("$pet room", RoutineStep.INSPECT, scene.routine?.current)
                    assertEquals(item, scene.discovery?.item)
                    assertEquals("$pet desktop", RoutineStep.INSPECT, daily.current)
                    assertTrue(daily.discovering)
                    assertSame(snapshot, view.petStatus)
                }
            }
            repeat(if (capture) 60 else 14) { tick ->
                withContext(Dispatchers.Main) {
                    sheet.eraseColor(0xff242138.toInt())
                    canvas.drawText("Inicio    ·    Exploración del hogar", 16f, 29f, title)
                    canvas.drawText("Escritorio    ·    Objetos elegidos para cada mascota", 16f, 437f, title)
                    for ((i, pet) in pets.withIndex()) {
                        val scene = rooms[i]
                        val view = desktops[i]
                        scene.advanceScene(50)
                        update.invoke(view, .05f)
                        canvas.save()
                        canvas.translate(i * 480f, 40f)
                        canvas.clipRect(2f, 0f, 478f, 365f)
                        canvas.scale(.48f, .48f)
                        scene.draw(canvas)
                        canvas.restore()
                        tile.eraseColor(Color.TRANSPARENT)
                        view.draw(surface)
                        canvas.drawBitmap(tile, i * 480f + 60f, 450f, null)
                        if (tick == 12) {
                            assertEquals(items[i], view.discovery?.item?.id)
                            assertTrue("$pet missing target", view.discovery?.hasTarget == true)
                            assertNull(prefs.favoriteSpot(pet, true))
                            if (!capture) {
                                val hit = requireNotNull(view.discovery).targetBounds()
                                assertTrue(hit.left >= 0f && hit.right <= tile.width)
                                assertTrue(hit.top >= 0f && hit.bottom <= tile.height)
                                val x = hit.centerX()
                                val y = hit.centerY()
                                for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
                                    val event = MotionEvent.obtain(100L, 100L + action * 60L, action, x, y, 0)
                                    try { assertTrue(view.onTouchEvent(event)) } finally { event.recycle() }
                                }
                                assertFalse(requireNotNull(view.routine).busy)
                                assertNotNull("$pet spot", prefs.favoriteSpot(pet, true))
                            }
                        }
                    }
                }
                if (capture) File(output, tick.toString().padStart(3, '0') + ".jpg").outputStream().use {
                    check(sheet.compress(Bitmap.CompressFormat.JPEG, 97, it))
                }
            }
            withContext(Dispatchers.Main) {
                for ((i, view) in desktops.withIndex()) {
                    view.setCompanionHome(CompanionHomeEntity(pets[i].name.lowercase()))
                    assertNull(view.discovery?.item)
                    assertFalse(requireNotNull(view.discovery).hasTarget)
                }
            }
        } finally {
            withContext(Dispatchers.Main) {
                rooms.forEach { it.releasePet() }
                desktops.forEach {
                    it.pauseAnimation()
                    (field("behaviorLazy").get(it) as? BaseBehavior)?.destroy()
                }
            }
            sheet.recycle()
            tile.recycle()
        }
    }

    @Test fun selectedObjectsVisitEveryOtherSpeciesWithoutOpeningCare(): Unit = runBlocking {
        val tile = Bitmap.createBitmap(360, 360, Bitmap.Config.ARGB_8888)
        val surface = Canvas(tile)
        val sheet = Bitmap.createBitmap(360 * 3, 360 * 6, Bitmap.Config.ARGB_8888)
        val gallery = Canvas(sheet)
        sheet.eraseColor(0xff242138.toInt())
        fun field(name: String) = PetView::class.java.getDeclaredField(name).apply { isAccessible = true }
        val update = PetView::class.java.getDeclaredMethod("update", Float::class.javaPrimitiveType).apply { isAccessible = true }
        val failures = mutableListOf<String>()
        val remaining = PetType.entries.filterNot { it in pets }
        assertEquals(9, remaining.size)
        withContext(Dispatchers.Main) {
            for ((i, pet) in remaining.withIndex()) for ((age, stage) in PetStage.entries.withIndex()) {
                val snapshot = status(pet)
                val view = PetView(context, 1080, 2400, 288, pet, stage, SeededPetRandom(81))
                val item = listOf("sunflower", "pinwheel", "moon_lamp")[i % 3]
                view.layoutParams = WindowManager.LayoutParams().apply {
                    width = 360; height = 360; x = 340; y = view.bounds.floor
                }
                view.layout(0, 0, 360, 360)
                try {
                    view.draw(surface)
                    val behavior = field("behaviorLazy").get(view) as BaseBehavior
                    view.setCompanionHome(CompanionHomeEntity(snapshot.petId, desktopObject = item), emptyList())
                    val discovery = requireNotNull(view.discovery)
                    withTimeout(12_000) {
                        while (!field("statusLoaded").getBoolean(view) || !discovery.loaded) delay(25)
                    }
                    view.petStatus = snapshot
                    view.onCareAffordance = { fail("Unexpected cloud for $pet") }
                    view.state = com.pixelpals.app.core.domain.PetState.IDLE
                    view.hideBubble()
                    field("isAnimating").setBoolean(view, true)
                    field("ambientBubbleCooldown").setFloat(view, 1000f)
                    field("lastTimeGreetingCheckAt").setLong(view, System.currentTimeMillis())
                    // Accelerate the delay only. The real motion controller decides when it is safe.
                    repeat(49) { discovery.advance(.1f, true) }
                    for (tick in 0..1800) {
                        if (tick % 12 == 0) delay(2)
                        update.invoke(view, .05f)
                        if (discovery.visiting) {
                            tile.eraseColor(Color.TRANSPARENT)
                            view.draw(surface)
                            if (discovery.hasTarget) break
                        }
                    }
                    if (!discovery.hasTarget) {
                        failures += "$pet $stage (${view.state} / ${behavior.readyForInstinct})"
                        continue
                    }
                    val hit = discovery.targetBounds()
                    assertTrue("$pet $stage $hit", hit.left >= 0f && hit.right <= 360 && hit.top >= 0f && hit.bottom <= 360)
                    gallery.drawBitmap(tile, i % 3 * 360f, (i / 3 * 2 + age) * 360f, null)
                    assertTrue("$pet $stage", view.performAccessibilityAction(com.pixelpals.app.R.id.companionInspect, null))
                    assertFalse(discovery.hasTarget)
                    view.setCompanionHome(CompanionHomeEntity(snapshot.petId))
                    assertNull(discovery.item)
                    assertFalse(discovery.loaded)
                } finally {
                    view.pauseAnimation()
                    (field("behaviorLazy").get(view) as? BaseBehavior)?.destroy()
                }
            }
        }
        if (InstrumentationRegistry.getArguments().getString("captureDiscoveries") == "true") sheet.save("desktop-items.png")
        tile.recycle()
        sheet.recycle()
        assertTrue(failures.joinToString(), failures.isEmpty())
    }

    @Test fun autonomousRoomPlayUsesActualToysThenSettlesAtBothStages(): Unit = runBlocking {
        val sheet = Bitmap.createBitmap(1500, 1140, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        try {
            withContext(Dispatchers.Main) {
                for ((i, pet) in pets.withIndex()) for (stage in PetStage.entries) {
                    val scene = room(pet, stage)
                    try {
                        val daily = requireNotNull(scene.routine)
                        val before = scene.home
                        prepare(daily)
                        val frames = IntArray(3)
                        for (frame in 0..780) {
                            scene.advanceScene(50)
                            val column = when (daily.current) {
                                RoutineStep.INSPECT -> 0
                                RoutineStep.PLAY -> if (scene.ballPlay != null || scene.yarnPlayPhase != null ||
                                    scene.expressionClip == "magic") 1 else continue
                                RoutineStep.SETTLE -> if (scene.activity == CompanionActivity.REST ||
                                    scene.expressionClip == "groom") 2 else continue
                                else -> continue
                            }
                            frames[column]++
                            val target = when (column) {
                                0 -> if (pet == PetType.LUMI) 16 else 6
                                1 -> when (pet) {
                                    PetType.CORGI -> 6
                                    PetType.LUMI -> 22
                                    else -> 12
                                }
                                else -> if (pet == PetType.GINGER) 12 else 42
                            }
                            if (frames[column] == target && stage == PetStage.ADULT) {
                                canvas.save()
                                canvas.translate(column * 500f, i * 380f)
                                canvas.scale(.5f, .5f)
                                scene.draw(canvas)
                                canvas.restore()
                            }
                            if (column == 2 && frames[2] >= target) break
                        }
                        assertTrue("$pet $stage ${frames.toList()} ${scene.activity} ${daily.current}", frames.all { it > 0 })
                        assertFalse(daily.busy)
                        assertSame(before, scene.home)
                        assertEquals(status(pet), scene.invitationStatus)
                        assertNull(prefs.favoriteSpot(pet, false))
                    } finally { scene.releasePet() }
                }
            }
            sheet.save("daily-home.png")
        } finally { sheet.recycle() }
    }

    @Test fun reducedMotionExplicitPlayAndEditingTakePriority(): Unit = runBlocking {
        withContext(Dispatchers.Main) {
            for (hour in listOf(8, 14, 22)) for (pet in pets) {
                val scene = room(pet, PetStage.ADULT)
                try {
                    scene.reviewHour = hour
                    val daily = requireNotNull(scene.routine)
                    prepare(daily, 0)
                    scene.advanceScene(50)
                    assertEquals(RoutineStep.WALK, daily.current)
                    scene.previewReducedMotion = true
                    scene.advanceScene(50)
                    assertFalse(daily.busy)
                    scene.previewReducedMotion = false
                    prepare(daily, 3)
                    // Ginger holds the seated endpoint until motion consumes one frame.
                    repeat(2) { if (!daily.busy) scene.advanceScene(50) }
                    assertTrue("$pet did not resume from ${scene.activity}", daily.busy)
                    assertTrue(scene.playWithToy("ball"))
                    assertFalse(daily.busy)
                    assertEquals(CompanionActivity.APPROACH_TOY, scene.activity)
                    scene.isEditing = true
                    assertFalse(daily.busy)
                    assertNull(scene.ballPlay)
                } finally { scene.releasePet() }
            }
        }
    }

    @Test fun bedtimeCancelsAnOutingAndKeepsTheRoomQuiet(): Unit = runBlocking {
        withContext(Dispatchers.Main) {
            for (pet in pets) {
                prefs.restSchedule = prefs.restSchedule.copy(enabled = false)
                val scene = room(pet, PetStage.ADULT)
                try {
                    val daily = requireNotNull(scene.routine)
                    prepare(daily, 0)
                    scene.advanceScene(50)
                    assertEquals(RoutineStep.WALK, daily.current)
                    val minute = java.time.LocalTime.now().toSecondOfDay() / 60
                    prefs.restSchedule = prefs.restSchedule.copy(enabled = true,
                        startMinute = (minute + 1430) % 1440, endMinute = (minute + 10) % 1440)
                    repeat(320) { scene.advanceScene(100) }
                    assertFalse(daily.busy)
                    assertNull(daily.current)
                    assertNull(scene.expressionClip)
                    assertEquals(CompanionActivity.REST, scene.activity)
                } finally { scene.releasePet() }
            }
        }
    }

    @Test fun walksReachTheLearnedDesktopLocationAtBothStages(): Unit = runBlocking {
        val loading = BaseBehavior::class.java.getDeclaredField("isLoading").apply { isAccessible = true }
        withContext(Dispatchers.Main) {
            for (pet in pets) for (stage in PetStage.entries) {
                val bridge = TestPetBridge(context, pet, 288, overlayPetType = pet, petStage = stage)
                bridge.layout(0, 0, 360, 360)
                bridge.getWindowParams().y = bridge.groundY
                val behavior = PetBehaviorFactory.create(pet, bridge, SeededPetRandom(19)) as BaseBehavior
                try {
                    withTimeout(10_000) {
                        while (loading.getBoolean(behavior) ||
                            (behavior is GingerBehavior && !behavior.hasBondArtwork)) delay(25)
                    }
                    val daily = DailyRoutine(pet, stage, SeededPetRandom(12))
                    behavior.routine = daily
                    behavior.favoriteSpot = .86f
                    if (behavior is CorgiBehavior) behavior.resumeAfterCare(false, false, false)
                    repeat(120) { daily.advance(.1f, true, 44, LearnedPersonality.initial) }
                    var walking = false
                    for (step in 0..1200) {
                        daily.advance(1f / 60f, true, 44, LearnedPersonality.initial)
                        behavior.updateIdle(1f / 60f)
                        assertTrue(bridge.getWindowParams().x in 0..bridge.bounds.right)
                        if (daily.current == RoutineStep.WALK) walking = true
                        if (daily.current == RoutineStep.INSPECT) break
                    }
                    assertTrue("$pet $stage missed walk", walking)
                    assertEquals("$pet $stage", RoutineStep.INSPECT, daily.current)
                    assertEquals("$pet $stage", .86f * bridge.bounds.width, bridge.getWindowParams().x.toFloat(), 2f)
                } finally { behavior.destroy() }
            }
        }
    }

    @Test fun desktopPlayStaysInsidePetWindowAndStopsOnTouch(): Unit = runBlocking {
        val sheet = Bitmap.createBitmap(1080, 1080, Bitmap.Config.ARGB_8888)
        sheet.eraseColor(0xff28253b.toInt())
        val canvas = Canvas(sheet)
        val tile = Bitmap.createBitmap(360, 360, Bitmap.Config.ARGB_8888)
        val update = PetView::class.java.getDeclaredMethod("update", Float::class.javaPrimitiveType).apply { isAccessible = true }
        fun field(name: String) = PetView::class.java.getDeclaredField(name).apply { isAccessible = true }
        val loading = BaseBehavior::class.java.getDeclaredField("isLoading").apply { isAccessible = true }
        try {
            withContext(Dispatchers.Main) {
                for ((i, pet) in pets.withIndex()) {
                    val view = PetView(context, 1080, 2400, 288, pet)
                    view.layoutParams = WindowManager.LayoutParams().apply { width = 360; height = 360; x = 340; y = view.bounds.floor - 36 }
                    view.layout(0, 0, 360, 360)
                    view.draw(Canvas(tile))
                    val behavior = field("behaviorLazy").get(view) as BaseBehavior
                    try {
                        withTimeout(10_000) {
                            while (loading.getBoolean(behavior) || !field("statusLoaded").getBoolean(view) ||
                                (behavior is GingerBehavior && !behavior.hasBondArtwork)) delay(25)
                        }
                        val snapshot = status(pet)
                        view.petStatus = snapshot
                        view.setCompanionHome(CompanionHomeEntity(snapshot.petId), emptyList())
                        view.onCareAffordance = { fail("Unexpected cloud") }
                        view.onFetchBallChanged = { fail("Unexpected fetch window") }
                        view.onYarnBallChanged = { fail("Unexpected yarn window") }
                        prefs.markSeen(pet, System.currentTimeMillis())
                        view.resumeAnimation()
                        view.hideBubble()
                        if (behavior is CorgiBehavior) behavior.resumeAfterCare(false, false, false) else behavior.reset()
                        field("ambientBubbleCooldown").setFloat(view, 100f)
                        field("lastTimeGreetingCheckAt").setLong(view, System.currentTimeMillis())
                        val daily = requireNotNull(view.routine)
                        prepare(daily)
                        val frames = IntArray(3)
                        for (frame in 0..1100) {
                            update.invoke(view, 1f / 60f)
                            val column = when (daily.current) {
                                RoutineStep.INSPECT -> 0
                                RoutineStep.PLAY -> if (behavior.toyProgress != null ||
                                    (behavior is LumiBehavior && behavior.isCasting)) 1 else continue
                                RoutineStep.SETTLE -> 2
                                else -> continue
                            }
                            frames[column]++
                            val capture = when (column) {
                                0 -> frames[0] == 34
                                1 -> if (pet == PetType.LUMI) frames[1] == 84 else (behavior.toyProgress ?: 0f) in 0.48f..0.50f
                                else -> frames[2] == if (pet == PetType.CORGI) 88 else 32
                            }
                            if (capture) {
                                tile.eraseColor(Color.TRANSPARENT)
                                view.draw(Canvas(tile))
                                canvas.drawBitmap(tile, column * 360f, i * 360f, null)
                            }
                            if (column == 2 && capture) break
                        }
                        assertTrue("$pet ${frames.toList()} ${daily.current}", frames.all { it > 0 })
                        assertSame(snapshot, view.petStatus)
                        assertNull(view.initiative?.active)
                        assertNull(prefs.favoriteSpot(pet, true))
                        prepare(daily, 0)
                        daily.next(.5f, null)
                        assertTrue(daily.busy)
                        val touch = MotionEvent.obtain(0, 100, MotionEvent.ACTION_DOWN, 180f, 160f, 0)
                        try { view.onTouchEvent(touch) } finally { touch.recycle() }
                        assertFalse(daily.busy)
                        val cancel = MotionEvent.obtain(0, 120, MotionEvent.ACTION_CANCEL, 180f, 160f, 0)
                        try { view.onTouchEvent(cancel) } finally { cancel.recycle() }
                    } finally { view.pauseAnimation(); behavior.destroy() }
                }
            }
            sheet.save("daily-desktop.png")
        } finally { tile.recycle(); sheet.recycle() }
    }
}
