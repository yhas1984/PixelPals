package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.PetView
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.BondMoment
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.stage.ChildhoodActivity
import com.pixelpals.app.data.prefs.PetGrowthStore
import com.pixelpals.app.database.CompanionJournalEntity
import com.pixelpals.app.database.CompanionHomeEntity
import com.pixelpals.app.feature.overlay.behavior.BaseBehavior
import com.pixelpals.app.feature.overlay.behavior.CorgiBehavior
import com.pixelpals.app.feature.overlay.behavior.GingerBehavior
import com.pixelpals.app.status.CareAction
import com.pixelpals.app.status.PetMood
import com.pixelpals.app.status.PetStatusSnapshot
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MemoryRenderingTest {
    private val context = IsolatedHomeContext(InstrumentationRegistry.getInstrumentation().targetContext)
    private val pets = listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI)
    private val now = LocalDate.of(2026, 1, 21).atTime(10, 30).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private val prefs = CompanionPreferences(context).apply {
        reducedMotion = false
        restSchedule = restSchedule.copy(enabled = false, followDoNotDisturb = false)
    }
    private val cues = listOf(MemoryCue(Reunion.HOURS, BondMoment.FEED),
        MemoryCue(Reunion.DAYS, BondMoment.PET), MemoryCue(Reunion.RITUAL, BondMoment.PLAY))

    @After fun cleanup() = context.clearPreferences()

    @Test fun childhoodFollowsTheAdultAcrossSurfacesButTheGreetingIsClaimedJustOnce(): Unit = runBlocking {
        val sheet = Bitmap.createBitmap(1440, 1220, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        val window = Bitmap.createBitmap(360, 360, Bitmap.Config.ARGB_8888)
        val roomTile = Bitmap.createBitmap(1000, 760, Bitmap.Config.ARGB_8888)
        val title = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 23f }
        val update = PetView::class.java.getDeclaredMethod("update", Float::class.javaPrimitiveType).apply { isAccessible = true }
        fun field(name: String) = PetView::class.java.getDeclaredField(name).apply { isAccessible = true }
        fun drawRoom(room: InvitationRoom, index: Int, y: Float) {
            room.render(roomTile)
            canvas.save()
            canvas.translate(index * 480f, y)
            canvas.scale(.48f, .48f)
            canvas.drawBitmap(roomTile, 0f, 0f, null)
            canvas.restore()
        }
        sheet.eraseColor(0xff242138.toInt())
        canvas.drawText("Inicio   ·   Antes de crecer", 16f, 29f, title)
        canvas.drawText("Inicio   ·   Un recuerdo de infancia", 16f, 435f, title)
        canvas.drawText("Escritorio   ·   El mismo recuerdo si vuelves aquí primero", 16f, 844f, title)
        val desktop = IsolatedHomeContext(context)
        val desktopPrefs = CompanionPreferences(desktop).apply { restSchedule = prefs.restSchedule }
        val store = PetGrowthStore(context)
        val day = 86_400_000L
        try {
            withContext(Dispatchers.Main) {
                for ((i, pet) in pets.withIndex()) {
                    val snapshot = status(pet)
                    val scene = HomeSceneView(context)
                    val room = InvitationRoom(scene) { fail("Unexpected care") }
                    val session = CompanionMemory(pet, prefs) { now }
                    val action = listOf(ChildhoodActivity.PLAY, ChildhoodActivity.PET, ChildhoodActivity.PLAY)[i]
                    val expected = if (action == ChildhoodActivity.PLAY) BondMoment.PLAY else BondMoment.PET
                    try {
                        assertTrue(store.beginBaby(pet, now - 8 * day))
                        scene.loadPet(pet, PetStage.BABY)
                        scene.memory = session
                        scene.invitationStatus = snapshot
                        scene.home = CompanionHomeEntity(snapshot.petId, adoptedAt = now - 8 * day)
                        session.history = (1..3).map {
                            CompanionJournalEntity("$pet-$it", snapshot.petId, "care", action.name, now - it * day - 7 * 3_600_000L)
                        }
                        val personality = session.personality
                        repeat(6) { scene.advanceScene(50) }
                        assertNull(session.active)
                        assertEquals(PetStage.BABY, scene.routine?.growth?.invoke()?.stage)
                        drawRoom(room, i, 40f)
                        assertTrue(store.completeEvolution(pet, now, action))
                        // The old overlay can still be attached for a frame before it reloads.
                        val stale = CompanionMemory(pet, prefs) { now }
                        stale.visit(.1f)
                        assertNull(stale.advanceGreeting(.1f, snapshot, true, false, PetStage.BABY))
                        scene.loadPet(pet, PetStage.ADULT)
                        scene.advanceScene(50)
                        assertEquals("$pet home", MemoryCue(Reunion.CHILDHOOD, expected), session.active)
                        assertEquals(personality, session.personality)
                        assertEquals(action, scene.routine?.growth?.invoke()?.childhood)
                        repeat(8) { scene.advanceScene(50) }
                        drawRoom(room, i, 446f)
                        val banner = room.getChildAt(2) as TextView
                        assertTrue(banner.compoundPaddingLeft - banner.paddingLeft >= HomeUi.dp(context, 32))
                        val thumbX = banner.left + banner.paddingLeft
                        val thumbY = banner.top + banner.height / 2
                        val side = HomeUi.dp(context, 32)
                        assertTrue("$pet baby portrait", (0 until side).any { offset ->
                            val color = roomTile.getPixel(thumbX + offset, thumbY)
                            Color.red(color) - Color.blue(color) > 40
                        })
                        val second = CompanionMemory(pet, prefs) { now }
                        second.visit(.1f)
                        assertNull(second.advanceGreeting(.1f, snapshot, true, false))
                        assertEquals(action, second.growth()?.childhood)
                        scene.isEditing = true
                        assertEquals(View.GONE, room.getChildAt(2).visibility)
                    } finally { scene.releasePet() }
                    // A second isolated household opens the overlay first after the same evolution.
                    PetGrowthStore(desktop).restore(store.snapshot())
                    val view = PetView(desktop, 1080, 2400, 288, pet)
                    try {
                        view.layoutParams = WindowManager.LayoutParams().apply {
                            width = 360; height = 360; x = 340; y = view.bounds.floor
                        }
                        view.render(window)
                        val behavior = field("behaviorLazy").get(view) as BaseBehavior
                        withTimeout(12_000) {
                            while (behavior.bodyLanguage == null || !field("statusLoaded").getBoolean(view) ||
                                behavior is GingerBehavior && !behavior.hasBondArtwork) delay(25)
                        }
                        view.petStatus = snapshot
                        view.memory = CompanionMemory(pet, desktopPrefs) { now }
                        view.onCareAffordance = { fail("Unexpected cloud for $pet") }
                        if (behavior is CorgiBehavior) behavior.resumeAfterCare(false, false, true) else behavior.reset()
                        view.hideBubble()
                        field("isAnimating").setBoolean(view, true)
                        field("ambientBubbleCooldown").setFloat(view, 100f)
                        field("lastTimeGreetingCheckAt").setLong(view, System.currentTimeMillis())
                        for (tick in 0..400) {
                            update.invoke(view, .05f)
                            if (view.memory?.active != null) break
                        }
                        assertEquals("$pet desktop", MemoryCue(Reunion.CHILDHOOD, expected), view.memory?.active)
                        assertEquals(action, view.routine?.growth?.invoke()?.childhood)
                        repeat(8) { update.invoke(view, .05f) }
                        view.render(window)
                        canvas.drawBitmap(window, i * 480f + 60f, 854f, null)
                        assertSame(snapshot, view.petStatus)
                        view.pauseAnimation()
                        assertNull(view.memory?.active)
                    } finally {
                        view.pauseAnimation()
                        (field("behaviorLazy").get(view) as? BaseBehavior)?.destroy()
                    }
                }
            }
            sheet.save("childhood.png")
        } finally {
            desktop.clearPreferences()
            roomTile.recycle()
            sheet.recycle()
            window.recycle()
        }
    }

    @Test fun anniversaryAndAffectionShareTheSameHostsWithoutOpeningCare(): Unit = runBlocking {
        val capture = InstrumentationRegistry.getArguments().getString("captureSpecial") == "true"
        val output = File(context.cacheDir, "special-motion")
        if (capture) output.mkdirs()
        val sheet = Bitmap.createBitmap(1440, 816, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        val window = Bitmap.createBitmap(360, 360, Bitmap.Config.ARGB_8888)
        val tile = Bitmap.createBitmap(1000, 760, Bitmap.Config.ARGB_8888)
        val title = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 23f }
        val update = PetView::class.java.getDeclaredMethod("update", Float::class.javaPrimitiveType).apply { isAccessible = true }
        fun field(name: String) = PetView::class.java.getDeclaredField(name).apply { isAccessible = true }
        val rooms = mutableListOf<InvitationRoom>()
        val scenes = mutableListOf<HomeSceneView>()
        val desktops = mutableListOf<PetView>()
        val day = 86_400_000L
        try {
            withContext(Dispatchers.Main) {
                for (pet in pets) {
                    val snapshot = status(pet)
                    val home = CompanionHomeEntity(snapshot.petId, adoptedAt = now - 7 * day)
                    fun readyController() = CompanionInitiative(pet, InvitationMemory(), { 0L }, { 10 }).apply {
                        repeat(205) { advance(.1f, snapshot, home, false) }
                    }
                    val scene = HomeSceneView(context).apply { reviewSeed = 42; reviewHour = 10 }
                    scenes.add(scene)
                    val room = InvitationRoom(scene) { fail("Unexpected care") }
                    rooms.add(room)
                    scene.loadPet(pet, PetStage.ADULT)
                    scene.home = home
                    scene.invitationStatus = snapshot
                    scene.memory = CompanionMemory(pet, prefs) { now }
                    scene.initiative = readyController()
                    room.render(tile)
                    scene.advanceScene(50)
                    assertEquals("$pet home", SpecialKind.ANNIVERSARY, scene.memory?.active?.special?.kind)
                    assertNull(scene.pendingInvitation())
                    assertNull(CompanionMemory(pet, prefs) { now }.chooseSpecial(home, snapshot))
                    val view = PetView(context, 1080, 2400, 288, pet)
                    desktops.add(view)
                    view.layoutParams = WindowManager.LayoutParams().apply {
                        width = 360; height = 360; x = 340; y = view.bounds.floor
                    }
                    view.render(window)
                    val behavior = field("behaviorLazy").get(view) as BaseBehavior
                    withTimeout(12_000) {
                        while (behavior.bodyLanguage == null || !field("statusLoaded").getBoolean(view) ||
                            behavior is GingerBehavior && !behavior.hasBondArtwork) delay(25)
                    }
                    view.petStatus = snapshot
                    view.setCompanionHome(home)
                    prefs.markSeen(pet, now + 3 * day)
                    view.memory = CompanionMemory(pet, prefs) { now + 3 * day }
                    view.onCareAffordance = { fail("Unexpected cloud for $pet") }
                    view.initiative = readyController()
                    if (behavior is CorgiBehavior) behavior.resumeAfterCare(false, false, true) else behavior.reset()
                    view.hideBubble()
                    field("isAnimating").setBoolean(view, true)
                    field("ambientBubbleCooldown").setFloat(view, 100f)
                    field("lastTimeGreetingCheckAt").setLong(view, System.currentTimeMillis())
                    for (tick in 0..400) {
                        update.invoke(view, .05f)
                        if (view.memory?.active != null) break
                    }
                    assertEquals("$pet desktop", SpecialKind.AFFECTION, view.memory?.active?.special?.kind)
                    assertNull(view.initiative?.active)
                    assertSame(snapshot, view.petStatus)
                }
            }
            for (tick in 0..69) {
                withContext(Dispatchers.Main) {
                    sheet.eraseColor(0xff242138.toInt())
                    canvas.drawText("Inicio   ·   Una semana juntos", 16f, 29f, title)
                    canvas.drawText("Escritorio   ·   Un gesto de cariño", 16f, 435f, title)
                    for ((i, pet) in pets.withIndex()) {
                        val scene = scenes[i]
                        val view = desktops[i]
                        scene.advanceScene(50)
                        update.invoke(view, .05f)
                        if (tick == 23) {
                            assertEquals("$pet room pose", ContextCue.SPECIAL, scene.reactions?.active)
                            assertEquals("$pet desktop pose", ContextCue.SPECIAL, view.reactions?.active)
                            assertEquals(View.VISIBLE, rooms[i].getChildAt(2).visibility)
                            if (!capture && i == 0) {
                                for (target in listOf(scene, view)) {
                                    for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_CANCEL)) {
                                        val event = MotionEvent.obtain(0L, 10L, action, 170f, 170f, 0)
                                        try { target.onTouchEvent(event) } finally { event.recycle() }
                                    }
                                }
                                assertNull(scene.memory?.active)
                                assertNull(view.memory?.active)
                                assertEquals(View.GONE, rooms[i].getChildAt(2).visibility)
                                assertNotEquals(ContextCue.SPECIAL, view.reactions?.active)
                            }
                            if (!capture && i == 1) {
                                scene.invitationStatus = status(pet).copy(dominantSuggestion = CareAction.FEED)
                                view.petStatus = status(pet).copy(dominantSuggestion = CareAction.FEED)
                            }
                        }
                        if (!capture && i == 1 && tick == 24) {
                            assertNull(scene.memory?.active)
                            assertNull(view.memory?.active)
                        }
                        if (capture || tick == 23) {
                            rooms[i].render(tile)
                            canvas.save()
                            canvas.translate(i * 480f, 40f)
                            canvas.scale(.48f, .48f)
                            canvas.drawBitmap(tile, 0f, 0f, null)
                            canvas.restore()
                            view.render(window)
                            canvas.drawBitmap(window, i * 480f + 60f, 450f, null)
                        }
                        if (tick == 69) {
                            assertNull(scene.memory?.active)
                            assertNull(view.memory?.active)
                            assertEquals(View.GONE, rooms[i].getChildAt(2).visibility)
                        }
                    }
                }
                if (capture) File(output, tick.toString().padStart(3, '0') + ".jpg").outputStream().use {
                    check(sheet.compress(Bitmap.CompressFormat.JPEG, 97, it))
                }
            }
        } finally {
            withContext(Dispatchers.Main) {
                scenes.forEach { it.releasePet() }
                desktops.forEach {
                    it.pauseAnimation()
                    (field("behaviorLazy").get(it) as? BaseBehavior)?.destroy()
                }
            }
            tile.recycle()
            window.recycle()
            sheet.recycle()
        }
    }

    private fun status(pet: PetType) = PetStatusSnapshot(pet.name.lowercase(), 91, 75, 74, 80, 35,
        PetMood.HAPPY, 1, 10, CareAction.PLAY, 1)

    private fun session(pet: PetType, cue: MemoryCue): CompanionMemory {
        val hours = if (cue.reunion == Reunion.DAYS) 49 else 5
        prefs.markSeen(pet, now - hours * 3_600_000L)
        return CompanionMemory(pet, prefs) { now }.apply {
            history = (1..if (cue.reunion == Reunion.RITUAL) 3 else 1).map {
                CompanionJournalEntity("care$it", pet.name.lowercase(), "care",
                    if (cue.reunion == Reunion.RITUAL) "PLAY" else "FEED", now - it * 86_400_000L)
            }
        }
    }

    private fun View.render(tile: Bitmap) {
        measure(View.MeasureSpec.makeMeasureSpec(tile.width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(tile.height, View.MeasureSpec.EXACTLY))
        layout(0, 0, tile.width, tile.height)
        tile.eraseColor(Color.TRANSPARENT)
        draw(Canvas(tile))
    }

    private fun Bitmap.save(name: String) {
        File(context.cacheDir, name).outputStream().use { check(compress(Bitmap.CompressFormat.PNG, 100, it)) }
    }

    @Test fun roomRemembersAcrossStagesWithoutStartingCareAndTravelHidesTheLabel(): Unit = runBlocking {
        val sheet = Bitmap.createBitmap(1200, 1824, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        val tile = Bitmap.createBitmap(1000, 760, Bitmap.Config.ARGB_8888)
        try {
            withContext(Dispatchers.Main) {
                for ((i, pet) in pets.withIndex()) for ((j, stage) in PetStage.entries.withIndex()) {
                    val scene = HomeSceneView(context).apply { reviewSeed = 42; reviewHour = 14 }
                    val room = InvitationRoom(scene) { fail("Unexpected care") }
                    val label = room.getChildAt(2) as TextView
                    try {
                        for ((k, cue) in cues.withIndex()) {
                            scene.isTravelling = false
                            scene.loadPet(pet, stage)
                            scene.memory = session(pet, cue)
                            scene.invitationStatus = status(pet)
                            scene.advanceScene(50)
                            assertEquals("$pet $stage", cue, scene.memory?.active)
                            assertEquals(context.getString(cue.label(pet)), label.text)
                            assertEquals(View.VISIBLE, label.visibility)
                            assertNull(scene.pendingInvitation())
                            repeat(8) { scene.advanceScene(50) }
                            room.render(tile)
                            canvas.save()
                            canvas.translate(k * 400f, (2 * i + j) * 304f)
                            canvas.scale(.4f, .4f)
                            canvas.drawBitmap(tile, 0f, 0f, null)
                            canvas.restore()
                            scene.isTravelling = true
                            assertEquals(View.GONE, label.visibility)
                            assertNull(scene.memory?.active)
                        }
                    } finally { scene.releasePet() }
                }
            }
            sheet.save("memory-home.png")
        } finally { tile.recycle(); sheet.recycle() }
    }

    @Test fun quietReturnNeedsNoMovementAndDoesNotInterruptHibernationOrScheduledRest(): Unit = runBlocking {
        withContext(Dispatchers.Main) {
            val pet = PetType.GINGER
            val scene = HomeSceneView(context)
            val room = InvitationRoom(scene) { fail("Unexpected care") }
            val label = room.getChildAt(2)
            try {
                scene.loadPet(pet, PetStage.ADULT)
                scene.energy = 0
                scene.isUnwell = true
                val tired = status(pet).copy(energy = 0, hunger = 0, mood = PetMood.SLEEPY,
                    condition = com.pixelpals.app.core.care.PetCondition.SICK)
                scene.invitationStatus = tired
                scene.memory = session(pet, cues[1])
                scene.advanceScene(50)
                assertEquals(View.VISIBLE, label.visibility)
                assertNull(scene.expressionClip)
                assertNull(scene.pendingInvitation())
                scene.invitationStatus = tired.copy(condition = com.pixelpals.app.core.care.PetCondition.HIBERNATING)
                scene.advanceScene(50)
                assertEquals(View.GONE, label.visibility)
                scene.invitationStatus = status(pet)
                scene.isUnwell = false
                scene.energy = 75
                val minute = java.time.LocalTime.now().toSecondOfDay() / 60
                prefs.restSchedule = prefs.restSchedule.copy(enabled = true,
                    startMinute = (minute + 1430) % 1440, endMinute = (minute + 10) % 1440)
                scene.memory = session(pet, cues[1])
                scene.advanceScene(50)
                assertEquals(View.GONE, label.visibility)
                assertNull(scene.expressionClip)
                prefs.restSchedule = prefs.restSchedule.copy(enabled = false)
                scene.previewReducedMotion = true
                scene.memory = session(pet, cues[1])
                scene.advanceScene(50)
                assertEquals(View.GONE, label.visibility)
                assertNull(scene.expressionClip)
            } finally { scene.releasePet() }
        }
    }

    @Test fun desktopShowsMemoryWithoutOpeningCloudOrChangingStatus(): Unit = runBlocking {
        val sheet = Bitmap.createBitmap(1080, 1080, Bitmap.Config.ARGB_8888)
        sheet.eraseColor(0xff28253b.toInt())
        val canvas = Canvas(sheet)
        val window = Bitmap.createBitmap(360, 360, Bitmap.Config.ARGB_8888)
        val update = PetView::class.java.getDeclaredMethod("update", Float::class.javaPrimitiveType).apply { isAccessible = true }
        val behaviorField = PetView::class.java.getDeclaredField("behaviorLazy").apply { isAccessible = true }
        val loaded = PetView::class.java.getDeclaredField("statusLoaded").apply { isAccessible = true }
        val loading = BaseBehavior::class.java.getDeclaredField("isLoading").apply { isAccessible = true }
        try {
            withContext(Dispatchers.Main) {
                for ((index, pet) in pets.withIndex()) {
                    val view = PetView(context, 1080, 2400, 288, pet)
                    view.layoutParams = WindowManager.LayoutParams().apply { width = 360; height = 360; y = view.bounds.floor }
                    view.render(window)
                    val behavior = behaviorField.get(view) as BaseBehavior
                    try {
                        withTimeout(10_000) {
                            while (loading.getBoolean(behavior) || !loaded.getBoolean(view) ||
                                (behavior is GingerBehavior && !behavior.hasBondArtwork)) delay(25)
                        }
                        val snapshot = status(pet)
                        view.petStatus = snapshot
                        view.onCareAffordance = { fail("Unsolicited care cloud") }
                        for ((column, cue) in cues.withIndex()) {
                            view.memory = session(pet, cue)
                            view.resumeAnimation()
                            view.hideBubble()
                            if (behavior is CorgiBehavior) behavior.resumeAfterCare(false, false, true)
                            else behavior.reset()
                            repeat(10) { update.invoke(view, .05f) }
                            assertEquals("$pet $column", cue, view.memory?.active)
                            assertNull(view.initiative?.active)
                            assertSame(snapshot, view.petStatus)
                            view.render(window)
                            canvas.drawBitmap(window, column * 360f, index * 360f, null)
                            view.pauseAnimation()
                            assertNull(view.memory?.active)
                        }
                    } finally { view.pauseAnimation(); behavior.destroy() }
                }
            }
            sheet.save("memory-desktop.png")
        } finally { window.recycle(); sheet.recycle() }
    }
}
