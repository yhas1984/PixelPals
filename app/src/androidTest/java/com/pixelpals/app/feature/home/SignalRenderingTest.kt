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
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.care.scene.CareSceneMode
import com.pixelpals.app.core.care.scene.CareSceneOrigin
import com.pixelpals.app.core.care.scene.CareSceneRequest
import com.pixelpals.app.core.care.scene.CareSceneResult
import com.pixelpals.app.core.motion.BondMoment
import com.pixelpals.app.core.domain.PetState
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.database.CompanionHomeEntity
import com.pixelpals.app.database.CompanionJournalEntity
import com.pixelpals.app.database.HomeDecorationEntity
import com.pixelpals.app.feature.overlay.behavior.LumiDesktopStar
import com.pixelpals.app.feature.overlay.behavior.BaseBehavior
import com.pixelpals.app.feature.overlay.behavior.CorgiBehavior
import com.pixelpals.app.feature.overlay.behavior.GingerBehavior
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
class SignalRenderingTest {
    private val context = IsolatedHomeContext(InstrumentationRegistry.getInstrumentation().targetContext)
    private val pets = listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI)
    private val prefs = CompanionPreferences(context).apply {
        reducedMotion = false
        restSchedule = restSchedule.copy(enabled = false, followDoNotDisturb = false)
    }
    private var clock = 0L
    private val update = PetView::class.java.getDeclaredMethod("update", Float::class.javaPrimitiveType)
        .apply { isAccessible = true }
    private fun field(name: String) = PetView::class.java.getDeclaredField(name).apply { isAccessible = true }
    @After fun cleanup() = context.clearPreferences()


    private val needs = listOf(CareAction.FEED, CareAction.CLEAN, CareAction.REST)
    private fun snapshot(pet: PetType, need: CareAction) = PetStatusSnapshot(
        pet.name.lowercase(), 91, if (need == CareAction.REST) 39 else 80,
        if (need == CareAction.FEED) 25 else 80, if (need == CareAction.CLEAN) 25 else 80,
        75, when (need) {
            CareAction.FEED -> PetMood.HUNGRY
            CareAction.CLEAN -> PetMood.DIRTY
            else -> PetMood.HAPPY
        }, 1, 10, need, 1
    )

    private suspend fun room(pet: PetType, stage: PetStage, accept: (CareSceneAction) -> Unit): HomeSceneView {
        val scene = HomeSceneView(context)
        InvitationRoom(scene, accept)
        scene.reviewHour = 14
        scene.reviewSeed = 42
        scene.elapsedRealtime = { clock }
        scene.layout(0, 0, 1000, 760)
        scene.loadPet(pet, stage)
        scene.bond = 75
        scene.onPet = { fail("Unexpected tap on pet") }
        return scene
    }

    private fun primed(pet: PetType, stage: PetStage, status: PetStatusSnapshot) =
        CompanionSignals(pet, stage, SignalHistory()) { clock }.apply {
            repeat(31) { advance(.1f, status, false, null) }
        }

    private suspend fun desktop(pet: PetType, canvas: Canvas, stage: PetStage? = null): PetView {
        val view = if (stage == null) PetView(context, 1080, 2400, 240, pet)
            else PetView(context, 1080, 2400, 240, pet, petStage = stage)
        view.layoutParams = WindowManager.LayoutParams().apply {
            width = 300; height = 300; x = 340; y = view.bounds.floor
        }
        view.layout(0, 0, 300, 300)
        view.draw(canvas)
        val actor = field("behaviorLazy").get(view) as BaseBehavior
        withTimeout(12_000) {
            while (actor.bodyLanguage == null || !field("statusLoaded").getBoolean(view) ||
                actor is GingerBehavior && !actor.hasBondArtwork) delay(25)
        }
        view.onCareAffordance = { fail("Unexpected cloud") }
        view.state = PetState.IDLE
        if (actor is CorgiBehavior) actor.resumeAfterCare(false, false) else actor.reset()
        view.hideBubble()
        field("isAnimating").setBoolean(view, true)
        field("contextHour").setInt(view, 14)
        field("contextMinute").setLong(view, System.currentTimeMillis() / 60_000L)
        field("ambientBubbleCooldown").setFloat(view, 40f)
        field("lastTimeGreetingCheckAt").setLong(view, System.currentTimeMillis())
        return view
    }

    private fun tap(target: android.view.View, x: Float, y: Float, beforeRelease: () -> Unit = {}) {
        val now = android.os.SystemClock.uptimeMillis()
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val event = MotionEvent.obtain(now, now + action * 50L, action, x, y, 0)
            try { assertTrue(target.onTouchEvent(event)) } finally { event.recycle() }
            if (action == MotionEvent.ACTION_DOWN) beforeRelease()
        }
    }

    @Test fun ritualsReachBothCanvasesOnDifferentDaysWithoutTeachingThemselves(): Unit = runBlocking {
        for (stage in PetStage.entries) rituals(stage)
    }

    private suspend fun rituals(stage: PetStage) {
        withContext(Dispatchers.Main) {
            val sheet = Bitmap.createBitmap(900, 1080, Bitmap.Config.ARGB_8888)
            sheet.eraseColor(0xff28253b.toInt())
            val canvas = Canvas(sheet)
            val label = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 21f }
            val window = Bitmap.createBitmap(300, 300, Bitmap.Config.ARGB_8888)
            val roomBitmap = Bitmap.createBitmap(1000, 760, Bitmap.Config.ARGB_8888)
            val calendar = IsolatedHomeContext(InstrumentationRegistry.getInstrumentation().targetContext)
            val learned = CompanionPreferences(calendar)
            val store = calendar.getSharedPreferences("pixelpals_companion", android.content.Context.MODE_PRIVATE)
            try {
                for ((row, pet) in pets.withIndex()) {
                    val status = snapshot(pet, CareAction.PLAY)
                    val home = CompanionHomeEntity(status.petId)
                    val hour = listOf(17, 13, 22)[row]
                    val action = listOf(CareSceneAction.PLAY, CareSceneAction.PET, CareSceneAction.REST)[row]
                    val expected = listOf(CompanionRitual.BALL, CompanionRitual.CORNER, CompanionRitual.GOODNIGHT)[row]
                    fun at(day: Int) = java.time.LocalDate.of(2026, 9, 15).plusDays(day.toLong()).atTime(hour, 5)
                        .atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
                    for (day in -3..-1) CompanionResponses(store, pet) { at(day) }.remember(
                        if (day == -2) CareSceneOrigin.OVERLAY else CareSceneOrigin.ROOM, action, false)
                    val scene = HomeSceneView(context)
                    val desktop = desktop(pet, Canvas(window), stage)
                    try {
                        scene.layout(0, 0, 1000, 760)
                        scene.onInvitation = {}
                        scene.loadPet(pet, desktop.petStage)
                        scene.home = home
                        scene.invitationStatus = status
                        scene.reviewHour = hour
                        scene.elapsedRealtime = { clock }
                        scene.placements = if (pet == PetType.CORGI)
                            listOf(HomeDecorationEntity(status.petId, "ball", 1, 2)) else emptyList()
                        desktop.petStatus = status
                        desktop.setCompanionHome(home, emptyList())
                        withTimeout(3000) { while (desktop.routineToy?.loaded == false) delay(20) }
                        if (pet == PetType.GINGER) {
                            prefs.confirmGingerCorner(false, .7f)
                            prefs.confirmGingerCorner(true, .22f)
                        }
                        for (day in 0..1) {
                            clock = 0L
                            learned.markSeen(pet, at(day))
                            val visit = CompanionMemory(pet, learned) { at(day) + clock }
                            val controller = CompanionInitiative(pet, InvitationMemory(), { clock }, { hour })
                            repeat(205) { controller.advance(.1f, status, home, false) }
                            if (day == 0) {
                                scene.memory = visit
                                scene.initiative = controller
                            } else {
                                desktop.memory = visit
                                desktop.initiative = controller
                            }
                            fun step() {
                                clock += 50L
                                if (day == 0) scene.advanceScene(50) else update.invoke(desktop, .05f)
                            }
                            for (i in 0..150) {
                                if (controller.ritual != null) break
                                step()
                            }
                            assertEquals("$pet day $day", expected, controller.ritual)
                            when (pet) {
                                PetType.CORGI -> {
                                    repeat(if (day == 0) 20 else 26) { step() }
                                    assertNotNull(controller.story)
                                    if (day == 0) assertEquals("INVITE", scene.expressionClip)
                                    else assertTrue((field("behaviorLazy").get(desktop) as CorgiBehavior).isBowing)
                                }
                                PetType.GINGER -> {
                                    val actor = field("behaviorLazy").get(desktop)
                                    val gesture = GingerBehavior::class.java.getDeclaredField("gesture").apply { isAccessible = true }
                                    fun blinking() = if (day == 0) scene.expressionClip == "blink" else gesture.get(actor) == "blink"
                                    for (i in 0..180) {
                                        step()
                                        if (blinking()) break
                                    }
                                    assertTrue("No blink on day $day", blinking())
                                    assertNull(controller.toyProgress)
                                    repeat(5) { step() }
                                }
                                else -> {
                                    repeat(32) { step() }
                                    assertNotNull(controller.farewell)
                                    assertNull(controller.active)
                                }
                            }
                            val y = row * 360
                            if (day == 0) {
                                scene.draw(Canvas(roomBitmap))
                                canvas.drawBitmap(roomBitmap, null, android.graphics.Rect(10, y + 34, 420, y + 346), label)
                                scene.pause()
                            } else {
                                window.eraseColor(Color.TRANSPARENT)
                                desktop.draw(Canvas(window))
                                canvas.drawBitmap(window, 550f, y + 30f, label)
                                assertFalse((field("lumiStar").get(desktop) as? LumiDesktopStar)?.active == true)
                                desktop.pauseAnimation()
                            }
                            canvas.drawText(pet.name + if (day == 0) "  ·  Inicio" else "  ·  Escritorio",
                                if (day == 0) 10f else 560f, y + 24f, label)
                            assertFalse(controller.presenting)
                            assertEquals(3, learned.habits(pet).current(at(day))?.days)
                            assertEquals(0L, learned.habits(pet).lastResponse())
                        }
                    } finally {
                        scene.releasePet()
                        desktop.pauseAnimation()
                    }
                }
                File(context.cacheDir, "rituals-${stage.name.lowercase()}.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
            } finally { calendar.clearPreferences() }
        }
    }

    @Test fun storyTouchesUseRealToysInBothViewsWithoutOpeningCare(): Unit = runBlocking {
        withContext(Dispatchers.Main) {
            val window = Canvas(Bitmap.createBitmap(300, 300, Bitmap.Config.ARGB_8888))
            val roomCanvas = Canvas(Bitmap.createBitmap(1000, 760, Bitmap.Config.ARGB_8888))
            for (pet in pets) {
                val status = snapshot(pet, CareAction.PLAY)
                val home = CompanionHomeEntity(status.petId, playCount = 5)
                val scene = HomeSceneView(context)
                val view = desktop(pet, window)
                try {
                    scene.onInvitation = {}
                    scene.onPet = { fail("Unexpected room menu for $pet") }
                    scene.layout(0, 0, 1000, 760)
                    scene.loadPet(pet, view.petStage)
                    scene.home = home
                    scene.invitationStatus = status
                    scene.placements = listOf(HomeDecorationEntity(status.petId,
                        if (pet == PetType.GINGER) "yarn" else "ball", 1, 2))
                    scene.elapsedRealtime = { clock }
                    view.petStatus = status
                    view.setCompanionHome(home, emptyList())
                    withTimeout(3000) { while (view.routineToy?.loaded == false) delay(20) }
                    fun primedGame() = CompanionInitiative(pet, InvitationMemory(), { clock }, { 17 }).also {
                        repeat(205) { _ -> it.advance(.1f, status, home, false) }
                    }
                    scene.initiative = primedGame()
                    view.initiative = primedGame()
                    fun frame() {
                        clock += 50
                        scene.advanceScene(50)
                        update.invoke(view, .05f)
                    }
                    for (i in 0..300) {
                        if (scene.initiative?.story != null && view.initiative?.story != null) break
                        frame()
                    }
                    assertNotNull("Room $pet", scene.initiative?.story)
                    assertNotNull("Desktop $pet", view.initiative?.story)
                    repeat(40) { frame() }
                    scene.draw(roomCanvas)
                    view.draw(window)
                    if (pet == PetType.LUMI) {
                        val spark = HomeSceneView::class.java.getDeclaredField("star").apply {
                            isAccessible = true
                        }.get(scene) as android.graphics.PointF
                        val star = field("lumiStar").get(view) as LumiDesktopStar
                        assertTrue(star.visible)
                        tap(scene, spark.x, spark.y)
                        tap(view, star.x, star.y)
                        assertFalse(star.visible)
                        repeat(20) { frame() }
                        assertFalse(star.active)
                    } else {
                        val box = view.routineToy!!.targetBounds()
                        assertFalse("$pet missing room toy", scene.storyBounds.isEmpty)
                        assertFalse("$pet missing desktop toy", box.isEmpty)
                        tap(scene, scene.storyBounds.centerX(), scene.storyBounds.centerY())
                        tap(view, box.centerX(), box.centerY())
                        assertTrue("$pet failed to respond", view.routine!!.answeringToy)
                        assertNull(view.routineToy.hits(box.centerX(), box.centerY()))
                        assertTrue(scene.storyBounds.isEmpty)
                        val steps = mutableSetOf<RoutineStep>()
                        repeat(300) {
                            frame()
                            view.routine.current?.let(steps::add)
                        }
                        assertTrue("$pet $steps", RoutineStep.PLAY in steps && RoutineStep.CONNECT in steps)
                    }
                    assertNull(scene.initiative?.story)
                    assertNull(view.initiative?.story)
                    assertSame(status, view.petStatus)
                } finally {
                    scene.releasePet()
                    view.pauseAnimation()
                }
            }
        }
    }

    @Test fun storyFollowsVisibilityOnceAndClearsBothHitAreasOnExpiryOrRemoval(): Unit = runBlocking {
        for (stage in PetStage.entries) stories(stage)
    }

    @Test fun rediscoveredToysFollowTheSameStoryAcrossViews(): Unit = runBlocking {
        for (stage in PetStage.entries) stories(stage, rediscovery = true)
    }

    private suspend fun stories(stage: PetStage, rediscovery: Boolean = false) {
        withContext(Dispatchers.Main) {
            val roomBitmap = Bitmap.createBitmap(1000, 760, Bitmap.Config.ARGB_8888)
            val windowBitmap = Bitmap.createBitmap(300, 300, Bitmap.Config.ARGB_8888)
            val sheet = Bitmap.createBitmap(1200, 1110, Bitmap.Config.ARGB_8888)
            sheet.eraseColor(0xff28253b.toInt())
            val canvas = Canvas(sheet)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            for ((row, pet) in pets.withIndex()) {
                val memory = InvitationMemory()
                val status = snapshot(pet, CareAction.PLAY)
                fun at(ago: Long) = java.time.LocalDate.of(2026, 12, 12).plusDays(stage.ordinal * 30L - ago)
                    .atTime(17, 15).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
                val home = CompanionHomeEntity(status.petId, playCount = 5, adoptedAt = if (rediscovery) at(22) else 0L)
                val scene = HomeSceneView(context)
                val view = desktop(pet, Canvas(windowBitmap), stage)
                try {
                    scene.onInvitation = {}
                    scene.layout(0, 0, 1000, 760)
                    scene.loadPet(pet, view.petStage)
                    scene.home = home
                    scene.invitationStatus = status
                    scene.placements = listOf(HomeDecorationEntity(status.petId,
                        if (pet == PetType.GINGER) "yarn" else "ball", 1, 2))
                    scene.elapsedRealtime = { clock }
                    view.petStatus = status
                    view.setCompanionHome(home, emptyList())
                    withTimeout(3000) { while (view.routineToy?.loaded == false) delay(20) }
                    val source = CompanionInitiative(pet, memory, { clock }, { 17 })
                    val target = CompanionInitiative(pet, memory, { clock }, { 17 })
                    scene.initiative = source
                    view.initiative = target
                    if (rediscovery) {
                        prefs.markSeen(pet, at(0))
                        scene.memory = CompanionMemory(pet, prefs) { at(0) }.apply {
                            history = listOf(6L, 9L).map { CompanionJournalEntity("play$it", status.petId, "care", "PLAY", at(it)) }
                        }
                        view.memory = CompanionMemory(pet, prefs) { at(0) }
                    }
                    repeat(205) { source.advance(.1f, status, home, false) }
                    for (i in 0..300) {
                        if (source.story != null) break
                        scene.advanceScene(50)
                    }
                    val ticket = requireNotNull(source.story).ticket
                    assertEquals(rediscovery, ticket.rediscovery)
                    fun record(column: Int, bitmap: Bitmap) {
                        val x = column * 300
                        val y = row * 370
                        val h = if (bitmap === roomBitmap) 228 else 300
                        canvas.drawBitmap(bitmap, null, android.graphics.Rect(x, y + (300 - h) / 2,
                            x + 300, y + (300 + h) / 2), paint)
                        paint.color = Color.WHITE
                        paint.textSize = 17f
                        val last = if (rediscovery) "Escritorio · respuesta" else "Escritorio · cierre"
                        val beat = listOf("Inicio · preparación", "Inicio · invitación", "Escritorio · espera", last)[column]
                        canvas.drawText("${pet.name}  ·  $beat", x + 10f, y + 330f, paint)
                    }
                    repeat(44) {
                        clock += 50
                        scene.advanceScene(50)
                        if (it == 11 || it == 33) {
                            if (pet == PetType.LUMI) assertEquals(if (it == 11) "spark" else "magic", scene.expressionClip)
                            scene.draw(Canvas(roomBitmap))
                            record(if (it == 11) 0 else 1, roomBitmap)
                        }
                    }
                    scene.pause()
                    assertTrue(scene.storyBounds.isEmpty)
                    assertFalse(source.acceptsStory(ticket.id, status))
                    for (i in 0..100) {
                        if (target.story != null) break
                        update.invoke(view, .05f)
                    }
                    assertEquals("$pet transfer", ticket.copy(surface = CareSceneOrigin.OVERLAY), target.story?.ticket)
                    repeat(52) {
                        clock += 50
                        update.invoke(view, .05f)
                    }
                    assertEquals(rediscovery, target.isRediscovery)
                    assertTrue(view.waitingForGame)
                    assertEquals(StoryStep.WAIT, target.story?.step)
                    windowBitmap.eraseColor(Color.TRANSPARENT)
                    view.draw(Canvas(windowBitmap))
                    record(2, windowBitmap)
                    if (pet != PetType.LUMI) assertFalse(view.routineToy!!.targetBounds().isEmpty)
                    if (!rediscovery) {
                        repeat(92) {
                            clock += 50
                            update.invoke(view, .05f)
                        }
                        view.draw(Canvas(windowBitmap))
                    }
                    val targetBounds = view.routineToy?.targetBounds()
                    val spark = field("lumiStar").get(view) as? LumiDesktopStar
                    val x = targetBounds?.centerX() ?: requireNotNull(spark).x
                    val y = targetBounds?.centerY() ?: requireNotNull(spark).y
                    assertTrue(view.routineToy?.hits(x, y) == ticket.id || spark?.hits(x, y) == true)
                    if (rediscovery) {
                        tap(view, x, y)
                        assertNull(target.story)
                        if (pet == PetType.LUMI) assertFalse(requireNotNull(spark).visible)
                        else assertTrue(view.routine?.answeringToy == true)
                        assertSame(status, view.petStatus)
                    } else {
                        // A press that ends after the deadline must not consume the toy.
                        tap(view, x, y) {
                            repeat(13) {
                                clock += 50
                                update.invoke(view, .05f)
                            }
                        }
                        assertFalse(view.routine?.answeringToy == true)
                    }
                    repeat(21) {
                        clock += 50
                        update.invoke(view, .05f)
                    }
                    windowBitmap.eraseColor(Color.TRANSPARENT)
                    view.draw(Canvas(windowBitmap))
                    record(3, windowBitmap)
                    assertNull(target.active)
                    assertFalse(target.acceptsStory(ticket.id, status))
                    assertTrue(view.routineToy?.targetBounds()?.isEmpty != false)
                    assertFalse((field("lumiStar").get(view) as? LumiDesktopStar)?.active == true)
                    scene.resume()
                    val second = CompanionInitiative(pet, InvitationMemory(), { clock }, { 17 })
                    scene.initiative = second
                    repeat(205) { second.advance(.1f, status, home, false) }
                    for (i in 0..300) {
                        if (second.story != null) break
                        scene.advanceScene(50)
                    }
                    assertNotNull("$pet new story", second.story)
                    scene.draw(Canvas(roomBitmap))
                    scene.onPet = { fail("Unexpected menu after removal for $pet") }
                    if (pet == PetType.LUMI) scene.isEditing = true else {
                        tap(scene, scene.storyBounds.centerX(), scene.storyBounds.centerY()) {
                            scene.placements = emptyList()
                        }
                    }
                    assertNull(second.story)
                    assertTrue(scene.storyBounds.isEmpty)
                } finally {
                    scene.releasePet()
                    view.pauseAnimation()
                }
            }
            val prefix = if (rediscovery) "rediscover" else "stories"
            File(context.cacheDir, "$prefix-${stage.name.lowercase()}.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    @Test fun repeatedStoryTransfersEndCleanlyWhenKeyboardOpens(): Unit = runBlocking {
        withContext(Dispatchers.Main) {
            val bitmap = Bitmap.createBitmap(1000, 760, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            try {
                for (pet in pets) {
                    clock = android.os.SystemClock.elapsedRealtime()
                    val shared = InvitationMemory()
                    val status = snapshot(pet, CareAction.PLAY)
                    val home = CompanionHomeEntity(status.petId, playCount = 5)
                    val view = desktop(pet, canvas)
                    val scene = HomeSceneView(context)
                    try {
                        scene.layout(0, 0, 1000, 760)
                        InvitationRoom(scene) { fail("Unexpected care") }
                        scene.loadPet(pet, view.petStage)
                        scene.home = home
                        scene.invitationStatus = status
                        scene.placements = listOf(HomeDecorationEntity(status.petId,
                            if (pet == PetType.GINGER) "yarn" else "ball", 1, 2))
                        scene.elapsedRealtime = { clock }
                        view.petStatus = status
                        view.setCompanionHome(home, emptyList())
                        withTimeout(3000) { while (view.routineToy?.loaded == false) delay(20) }
                        val room = CompanionInitiative(pet, shared, { clock }, { 17 })
                        val overlay = CompanionInitiative(pet, shared, { clock }, { 17 })
                        scene.initiative = room
                        view.initiative = overlay
                        repeat(205) { overlay.advance(.1f, status, home, false) }
                        fun awaitGame(actor: CompanionInitiative, frame: () -> Unit) {
                            repeat(200) {
                                frame()
                                if (actor.story != null) return
                            }
                            fail("$pet at $clock did not resume in ${if (actor === room) "room" else "overlay"}")
                        }
                        awaitGame(overlay) { update.invoke(view, .05f) }
                        val ticket = requireNotNull(overlay.story).ticket
                        repeat(10) {
                            clock += 300
                            overlay.handOff()
                            view.pauseAnimation()
                            assertFalse(overlay.acceptsStory(ticket.id, status))
                            assertTrue(view.routineToy?.targetBounds()?.isEmpty != false)
                            scene.resume()
                            awaitGame(room) { scene.advanceScene(50) }
                            scene.draw(canvas)
                            assertEquals(ticket.copy(surface = CareSceneOrigin.ROOM), room.story?.ticket)
                            clock += 300
                            scene.pause()
                            assertTrue(scene.storyBounds.isEmpty)
                            assertFalse(room.acceptsStory(ticket.id, status))
                            field("isAnimating").setBoolean(view, true)
                            awaitGame(overlay) { update.invoke(view, .05f) }
                            view.draw(canvas)
                            assertEquals(ticket, overlay.story?.ticket)
                        }
                        view.onKeyboardChanged(true, 760)
                        update.invoke(view, .05f)
                        view.draw(canvas)
                        assertNull(overlay.story)
                        assertTrue(view.routineToy?.targetBounds()?.isEmpty != false)
                        assertFalse((field("lumiStar").get(view) as? LumiDesktopStar)?.active == true)
                        view.onKeyboardChanged(false, 0)
                        update.invoke(view, .05f)
                        assertFalse(overlay.acceptsStory(ticket.id, status))
                    } finally {
                        scene.releasePet()
                        view.pauseAnimation()
                        (field("behaviorLazy").get(view) as? BaseBehavior)?.destroy()
                        (field("uiScope").get(view) as CoroutineScope).cancel()
                    }
                }
            } finally { bitmap.recycle() }
        }
    }

    @Test fun onlyConfirmedAnswersAreLearnedAcrossRecreation(): Unit = runBlocking {
        withContext(Dispatchers.Main) {
            for (pet in pets) {
                val actor = requireNotNull(ContextReactions.create(pet, PetStage.ADULT))
                val status = snapshot(pet, CareAction.PLAY)
                val outcome = CareSceneResult.Completed(status, status)
                val request = CareSceneRequest("a", "owner", pet, CareSceneAction.PET, CareSceneOrigin.ROOM,
                    CareSceneMode.MANUAL, answersSignal = true)
                val first = prefs.responses(pet)
                for (failure in listOf(CareSceneResult.Cancelled, CareSceneResult.Unavailable, CareSceneResult.Error))
                    first.completed(request, failure)
                first.completed(request, outcome.copy(after = status.copy(petId = "other")))
                assertNull(first.advance(CareSceneOrigin.ROOM, true, actor))
                // Separate confirmed encounters must have distinct request IDs.
                first.completed(request.copy(id = "unprompted", answersSignal = false), outcome)
                first.completed(request, outcome)
                first.completed(request, outcome)
                assertNull(first.preferred)
                val second = CompanionPreferences(context).responses(pet)
                second.completed(request.copy(id = "b", origin = CareSceneOrigin.OVERLAY), outcome)
                val visit = CompanionMemory(pet, CompanionPreferences(context))
                assertEquals(BondMoment.PET, visit.preferredResponse())
                val controller = CompanionInitiative(pet, InvitationMemory(), { 123L }, { 17 })
                repeat(205) { controller.advance(.1f, status, null, true, visit) }
                assertEquals(Invitation.CUDDLE, controller.active)
                assertNull(second.advance(CareSceneOrigin.OVERLAY, false, actor))
                assertNotNull(second.advance(CareSceneOrigin.OVERLAY, true, actor))
                assertEquals(ContextCue.GRATITUDE, actor.active)
                actor.leave()
                assertNull(prefs.responses(pet).advance(CareSceneOrigin.OVERLAY, true, actor))
                assertNotNull(prefs.responses(pet).advance(CareSceneOrigin.ROOM, true, actor))
                assertEquals(ContextCue.REMEMBER, actor.active)
                actor.leave()
                assertNull(prefs.responses(pet).advance(CareSceneOrigin.ROOM, true, actor))
            }
        }
    }

    @Test fun aConfirmedGameAndCaressShapeTheOtherViewOnce(): Unit = runBlocking {
        val store = context.getSharedPreferences("pixelpals_companion", 0)
        val bitmap = Bitmap.createBitmap(300, 300, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        try {
            for ((index, pet) in pets.withIndex()) withContext(Dispatchers.Main) {
                val status = snapshot(pet, CareAction.PLAY)
                val home = CompanionHomeEntity(status.petId)
                val room = HomeSceneView(context).apply {
                    reviewHour = 14
                    onInvitation = {}
                    layout(0, 0, 1000, 760)
                    loadPet(pet, PetStage.BABY)
                    this.home = home
                    invitationStatus = status
                    setMemoryHistory(pet, emptyList())
                }
                val desktop = desktop(pet, canvas)
                try {
                    desktop.petStatus = status
                    desktop.setCompanionHome(home, emptyList())
                    val play = CareSceneRequest("game-$pet", "test", pet, CareSceneAction.PLAY,
                        CareSceneOrigin.ROOM, CareSceneMode.MANUAL, true)
                    // Keep the hosts' real clocks. Only backdate the confirmed input.
                    val result = CareSceneResult.Completed(status, status)
                    val past = System.currentTimeMillis() - 480_000L
                    CompanionResponses(store, pet) { past }.completed(play, result)
                    val overlay = requireNotNull(desktop.routine)
                    repeat(120) { overlay.advance(.1f, true, status.energy, LearnedPersonality.initial) }
                    for (tick in 1..300) {
                        update.invoke(desktop, .05f)
                        if (overlay.currentEmotion != null) break
                    }
                    assertEquals("$pet desktop", CompanionEmotion.EXCITED, overlay.currentEmotion?.emotion)
                    assertEquals(listOf(RoutineStep.CONNECT, RoutineStep.INSPECT, RoutineStep.WALK)[index],
                        overlay.current)
                    assertNull(room.responses?.emotions?.claim(CareSceneOrigin.ROOM, true))
                    val caress = play.copy(id = "caress-$pet", action = CareSceneAction.PET, origin = CareSceneOrigin.OVERLAY)
                    CompanionResponses(store, pet) { past + 60_000L }.completed(caress, result)
                    val daily = requireNotNull(room.routine)
                    repeat(120) { daily.advance(.1f, true, status.energy, LearnedPersonality.initial) }
                    for (tick in 1..300) {
                        room.advanceScene(50)
                        if (daily.currentEmotion != null) break
                    }
                    assertEquals("$pet room", CompanionEmotion.CLOSE, daily.currentEmotion?.emotion)
                    assertEquals(listOf(RoutineStep.WALK, RoutineStep.CONNECT, RoutineStep.INSPECT)[index],
                        daily.current)
                    assertNull(desktop.responses?.emotions?.claim(CareSceneOrigin.OVERLAY, true))
                    assertSame(status, desktop.petStatus)
                    assertSame(status, room.invitationStatus)
                } finally {
                    room.releasePet()
                    desktop.pauseAnimation()
                    (field("behaviorLazy").get(desktop) as BaseBehavior).destroy()
                    (field("uiScope").get(desktop) as CoroutineScope).cancel()
                }
            }
        } finally { bitmap.recycle() }
    }

    @Test fun responsesTravelBothWaysWithoutOpeningAnotherCare(): Unit = runBlocking {
        val capture = InstrumentationRegistry.getArguments().getString("captureResponses") == "true"
        val output = File(context.cacheDir, "responses-motion")
        if (capture) output.mkdirs()
        val sheet = Bitmap.createBitmap(1140, 780, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        val tile = Bitmap.createBitmap(300, 300, Bitmap.Config.ARGB_8888)
        val surface = Canvas(tile)
        val title = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 23f }
        val actions = listOf(CareSceneAction.FEED, CareSceneAction.PET, CareSceneAction.PLAY)
        for ((j, action) in actions.withIndex()) {
            val fromHome = j != 1
            val origin = if (fromHome) CareSceneOrigin.ROOM else CareSceneOrigin.OVERLAY
            val rooms = mutableListOf<HomeSceneView>()
            val desktops = mutableListOf<PetView>()
            val label = listOf("Comida", "Caricias", "Juego")[j]
            try {
                withContext(Dispatchers.Main) {
                    for (pet in pets) {
                        val status = snapshot(pet, CareAction.PLAY)
                        val request = CareSceneRequest("response-$j-$pet", "test", pet, action, origin,
                            CareSceneMode.AUTOMATIC, answersSignal = true)
                        prefs.responses(pet).completed(request, CareSceneResult.Completed(status, status))
                        val stage = if (fromHome) PetStage.ADULT else PetStage.BABY
                        rooms += room(pet, stage) { fail("Unexpected care") }.apply { invitationStatus = status }
                        desktops += desktop(pet, surface).apply { petStatus = status }
                    }
                }
                repeat(if (capture) 48 else 12) { tick ->
                    withContext(Dispatchers.Main) {
                        clock += 50L
                        sheet.eraseColor(0xff242138.toInt())
                        val first = "$label    ·    Respuesta a tu cuidado"
                        val second = "$label    ·    Al cambiar de vista"
                        canvas.drawText("Inicio    /    " + if (fromHome) first else second, 18f, 29f, title)
                        canvas.drawText("Escritorio    /    " + if (fromHome) second else first, 18f, 447f, title)
                        for ((i, pet) in pets.withIndex()) {
                            val scene = rooms[i]
                            val view = desktops[i]
                            if (fromHome) scene.advanceScene(50)
                            update.invoke(view, .05f)
                            if (!fromHome) scene.advanceScene(50)
                            if (tick == 0) {
                                val firstActor = if (fromHome) scene.reactions else view.reactions
                                val nextActor = if (fromHome) view.reactions else scene.reactions
                                assertEquals("$pet $action first", ContextCue.GRATITUDE, firstActor?.active)
                                assertEquals("$pet $action second", ContextCue.REMEMBER, nextActor?.active)
                                assertEquals(action, firstActor?.response)
                                assertEquals(action, nextActor?.response)
                            }
                            canvas.save()
                            canvas.translate(i * 380f, 40f)
                            canvas.clipRect(2f, 0f, 378f, 370f)
                            canvas.translate(-310f, -300f)
                            scene.draw(canvas)
                            canvas.restore()
                            tile.eraseColor(Color.TRANSPARENT)
                            view.draw(surface)
                            canvas.drawBitmap(tile, i * 380f + 40f, 460f, null)
                        }
                    }
                    if (capture) File(output, (j * 48 + tick).toString().padStart(3, '0') + ".jpg").outputStream().use {
                        check(sheet.compress(Bitmap.CompressFormat.JPEG, 97, it))
                    }
                }
            } finally {
                withContext(Dispatchers.Main) {
                    rooms.forEach { it.releasePet() }
                    desktops.forEach {
                        it.pauseAnimation()
                        (field("behaviorLazy").get(it) as BaseBehavior).destroy()
                    }
                }
            }
        }
    }

    @Test fun onlyExplicitCurrentRequestsOpenCare(): Unit = runBlocking {
        val bitmap = Bitmap.createBitmap(1000, 760, Bitmap.Config.ARGB_8888)
        withContext(Dispatchers.Main) {
            for (pet in pets) for (stage in PetStage.entries) {
                val actions = mutableListOf<CareSceneAction>()
                val scene = room(pet, stage) { actions.add(it) }
                try {
                    assertNotNull(scene.signals)
                    val status = snapshot(pet, CareAction.FEED)
                    scene.invitationStatus = status
                    scene.signals = CompanionSignals(pet, stage, SignalHistory()) { clock }
                    var ticks = 0
                    while (scene.signals?.action == null && ticks++ < 250) {
                        clock += 50L
                        scene.advanceScene(50)
                    }
                    assertEquals("$pet $stage", CareSceneAction.FEED, scene.signals?.action)
                    assertTrue(actions.isEmpty())
                    assertTrue(scene.performAccessibilityAction(com.pixelpals.app.R.id.companionNeed, null))
                    assertFalse(scene.performAccessibilityAction(com.pixelpals.app.R.id.companionNeed, null))
                    assertEquals(listOf(CareSceneAction.FEED), actions)
                    scene.signals = primed(pet, stage, status)
                    repeat(16) { scene.advanceScene(50) }
                    scene.draw(Canvas(bitmap))
                    scene.invitationStatus = snapshot(pet, CareAction.CLEAN)
                    assertNull(scene.signals?.action)
                    assertFalse(scene.performAccessibilityAction(com.pixelpals.app.R.id.companionNeed, null))
                    scene.previewReducedMotion = true
                    repeat(80) { scene.advanceScene(50) }
                    assertNull(scene.signals?.action)
                    assertEquals(1, actions.size)
                } finally { scene.releasePet() }
            }
        }
    }

    @Test fun bothSurfacesUseSameNeedAndTouchRequiresValidTarget(): Unit = runBlocking {
        val capture = InstrumentationRegistry.getArguments().getString("captureSignals") == "true"
        val output = File(context.cacheDir, "signals-motion")
        if (capture) output.mkdirs()
        val sheet = Bitmap.createBitmap(1140, 780, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        val tile = Bitmap.createBitmap(300, 300, Bitmap.Config.ARGB_8888)
        val surface = Canvas(tile)
        val title = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 22f }
        val rooms = mutableListOf<HomeSceneView>()
        val desktops = mutableListOf<PetView>()
        val accepted = mutableListOf<CareSceneAction>()
        val choices = mutableListOf<CareSceneAction?>()
        try {
            withContext(Dispatchers.Main) {
                for (pet in pets) {
                    rooms += room(pet, PetStage.ADULT) { accepted.add(it) }
                    desktops += desktop(pet, surface).apply { onCareAffordance = { choices.add(it) } }
                }
            }
            for ((j, need) in needs.withIndex()) {
                val label = listOf("Hambre", "Higiene", "Descanso")[j]
                val statuses = pets.map { snapshot(it, need) }
                repeat(if (capture) 60 else 18) { tick ->
                    withContext(Dispatchers.Main) {
                        clock += 50L
                        sheet.eraseColor(0xff242138.toInt())
                        canvas.drawText("Inicio   ·   $label", 14f, 28f, title)
                        canvas.drawText("Escritorio   ·   $label", 14f, 445f, title)
                        for ((i, pet) in pets.withIndex()) {
                            val scene = rooms[i]
                            val view = desktops[i]
                            val status = statuses[i]
                            if (tick == 0) {
                                scene.invitationStatus = status
                                scene.energy = status.energy
                                scene.signals = primed(pet, PetStage.ADULT, status)
                                view.petStatus = status
                                view.signals = primed(pet, view.petStage, status)
                            }
                            scene.advanceScene(50)
                            update.invoke(view, .05f)
                            assertEquals("Home $pet $tick", need, scene.signals?.action?.careAction)
                            assertEquals("Desktop $pet $tick", need, view.signals?.action?.careAction)
                            assertSame(status, view.petStatus)
                            assertSame(status, scene.invitationStatus)
                            assertTrue(accepted.isEmpty() && choices.isEmpty())
                            canvas.save()
                            canvas.translate(i * 380f, 40f)
                            canvas.clipRect(2f, 0f, 378f, 370f)
                            canvas.translate(-310f, -300f)
                            scene.draw(canvas)
                            canvas.restore()
                            tile.eraseColor(Color.TRANSPARENT)
                            view.draw(surface)
                            canvas.drawBitmap(tile, i * 380f + 40f, 460f, null)
                        }
                    }
                    if (capture) File(output, (j * 60 + tick).toString().padStart(3, '0') + ".jpg").outputStream().use {
                        check(sheet.compress(Bitmap.CompressFormat.JPEG, 97, it))
                    }
                }
            }
            withContext(Dispatchers.Main) {
                for ((i, scene) in rooms.withIndex()) {
                    fun touch(action: Int) {
                        val e = MotionEvent.obtain(clock, clock, action, 620f, 388f, 0)
                        try { assertTrue(scene.onTouchEvent(e)) } finally { e.recycle() }
                    }
                    touch(MotionEvent.ACTION_DOWN)
                    if (i == 1) scene.invitationStatus = snapshot(pets[i], CareAction.FEED)
                    if (i == 2) clock += 5000
                    touch(MotionEvent.ACTION_UP)
                    assertEquals(listOf(CareSceneAction.REST), accepted)
                    desktops[i].performClick()
                }
                assertEquals(listOf(CareSceneAction.REST, CareSceneAction.REST, null), choices)
            }
        } finally {
            withContext(Dispatchers.Main) {
                rooms.forEach { it.releasePet() }
                desktops.forEach {
                    it.pauseAnimation()
                    (field("behaviorLazy").get(it) as BaseBehavior).destroy()
                }
            }
        }
    }
}
