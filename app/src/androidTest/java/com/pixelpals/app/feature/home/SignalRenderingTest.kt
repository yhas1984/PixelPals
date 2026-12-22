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

    private suspend fun desktop(pet: PetType, canvas: Canvas): PetView {
        val view = PetView(context, 1080, 2400, 240, pet)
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
                first.completed(request.copy(answersSignal = false), outcome)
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
