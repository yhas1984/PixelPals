package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.WindowManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.PetView
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.care.scene.CareSceneResult
import com.pixelpals.app.core.domain.PetState
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.motion.SeededPetRandom
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.feature.overlay.behavior.CorgiBehavior
import com.pixelpals.app.feature.overlay.behavior.GingerBehavior
import com.pixelpals.app.feature.overlay.behavior.TestPetBridge
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RosterInteractionTest {
    private val context = IsolatedHomeContext(InstrumentationRegistry.getInstrumentation().targetContext)
    private val preferences = CompanionPreferences(context).apply {
        // La respuesta a gestos no debe depender de que la prueba se ejecute de noche.
        restSchedule = restSchedule.copy(enabled = false, followDoNotDisturb = false)
    }
    private val roster = listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI, PetType.MOKI, PetType.TARO,
        PetType.PATITO, PetType.BLOOP, PetType.ANGEL, PetType.DIABLILLO, PetType.YUKI, PetType.MENTA, PetType.TELA)
    private val actions = listOf(CareSceneAction.PET, CareSceneAction.PLAY, CareSceneAction.FEED)
    private val drawFrames = InstrumentationRegistry.getArguments().getString("recordResponses") == "true"
    private val label = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 14f; color = Color.WHITE }
    private val actorField = HomeSceneView::class.java.getDeclaredField("actor").apply { isAccessible = true }
    private val finish = PetView::class.java.getDeclaredMethod("finishDesktopCare", CareSceneAction::class.java,
        CareSceneResult::class.java).apply { isAccessible = true }
    private val update = PetView::class.java.getDeclaredMethod("update", Float::class.javaPrimitiveType)
        .apply { isAccessible = true }
    private fun field(name: String) = PetView::class.java.getDeclaredField(name).apply { isAccessible = true }
    private val results = StringBuilder("pet,stage,host,action,response\n")
    private val failures = mutableListOf<String>()

    @After fun cleanup(): Unit = context.clearPreferences()

    private suspend fun room(pet: PetType, stage: PetStage): HomeSceneView {
        val scene = HomeSceneView(context).apply {
            layout(0, 0, 1000, 760)
            temperatureReader = { 34f }
            reviewHour = 14
            reviewSeed = 42
            invitationStatus = TestPetBridge(context, pet).petStatus
        }
        scene.loadPet(pet, stage)
        return scene
    }

    @Test fun directStrokesDoNotBecomeTapsOrCare(): Unit = runBlocking {
        preferences.reducedMotion = false
        val bitmap = Bitmap.createBitmap(1000, 760, Bitmap.Config.ARGB_8888)
        try {
            withContext(Dispatchers.Main) {
                for (pet in roster) for (stage in PetStage.entries) {
                    val scene = room(pet, stage)
                    try {
                        scene.onPet = { error("Opened care on stroke") }
                        scene.onInvitation = {}
                        scene.reviewSeed = null
                        scene.draw(Canvas(bitmap))
                        val actor = actorField.get(scene) as RectF
                        val x = actor.centerX()
                        val y = actor.centerY()
                        fun send(action: Int, xPos: Float) {
                            val event = MotionEvent.obtain(0, 100L, action, xPos, y, 0)
                            try { scene.onTouchEvent(event) } finally { event.recycle() }
                        }
                        val before = scene.invitationStatus
                        send(MotionEvent.ACTION_DOWN, x - actor.width() * .16f)
                        send(MotionEvent.ACTION_MOVE, x + actor.width() * .16f)
                        send(MotionEvent.ACTION_UP, x + actor.width() * .16f)
                        scene.advanceScene(50)
                        val seen = scene.reactions?.active == ContextCue.STROKE ||
                            scene.instinct?.expression?.effect?.emotion == CompanionEmotion.CLOSE ||
                            scene.instinct?.gesture?.accent == EmotionalEffect(CompanionEmotion.CLOSE, .65f).pauseAccent()
                        if (!seen) failures += "$pet $stage missing stroke"
                        if (!CompanionBond.supports(pet) &&
                            preferences.emotions(pet).snapshot(System.currentTimeMillis())?.emotion != CompanionEmotion.CLOSE)
                            failures += "$pet $stage missing memory"
                        check(before == scene.invitationStatus)
                        scene.pause()
                        check(scene.instinct?.active != true && scene.reactions?.active == null)
                    } finally { scene.releasePet() }
                }
            }
        } finally { bitmap.recycle() }
        check(failures.isEmpty()) { failures.joinToString() }
    }

    @Test fun completedCareInBothViews(): Unit = runBlocking {
        check(roster.toSet() == PetType.entries.toSet())
        preferences.reducedMotion = false
        val sheet = if (drawFrames) Bitmap.createBitmap(2048, 2048, Bitmap.Config.ARGB_8888) else null
        try {
            withContext(Dispatchers.Main) {
                for ((i, pet) in roster.withIndex()) for ((j, stage) in PetStage.entries.withIndex()) {
                    val index = 4 * i + j
                    val scene = room(pet, stage)
                    try {
                        val area = actorField.get(scene) as RectF
                        sequence(pet, stage, false, sheet, index, { action ->
                            scene.beginCarePresentation()
                            scene.onCareCompleted(pet.name.lowercase(), action)
                            scene.resume()
                        }, {
                            scene.advanceScene(50)
                            scene.instinct?.expression?.effect?.emotion?.name ?: scene.instinct?.gesture?.accent?.kind?.name
                                ?: scene.expressionClip
                        }) { canvas ->
                            if (area.isEmpty) scene.draw(canvas)
                            canvas.scale(.59f, .59f)
                            canvas.translate(192f - area.centerX(), 192f - area.centerY())
                            scene.draw(canvas)
                        }
                    } finally { scene.releasePet() }
                    desktop(pet, stage, sheet, index + 2)
                }
            }
        } finally {
            sheet?.recycle()
            File(context.cacheDir, "responses.csv").writeText(results.toString())
        }
        check(failures.isEmpty()) { failures.joinToString() }
    }

    private suspend fun desktop(pet: PetType, stage: PetStage, sheet: Bitmap?, index: Int) {
        val view = context.replayDesktop(pet, stage, 192, SeededPetRandom(12))
        val side = PetArtworkScale.overlayWindowSize(pet, 192, stage)
        val window = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
        try {
            view.layoutParams = WindowManager.LayoutParams(side, side).apply { x = 340; y = view.bounds.floor }
            view.windowX = 340
            view.windowY = view.bounds.floor
            view.layout(0, 0, side, side)
            view.draw(Canvas(window))
            val actor = view.awaitInstinctActor()
            if (actor is GingerBehavior) withTimeout(5000) { while (!actor.hasBondArtwork) delay(25) }
            val status = TestPetBridge(context, pet).petStatus
            view.petStatus = status
            view.onBatteryTemperatureChanged(34f)
            view.state = PetState.IDLE
            view.hideBubble()
            field("isAnimating").setBoolean(view, true)
            field("ambientBubbleCooldown").setFloat(view, 100f)
            field("lastTimeGreetingCheckAt").setLong(view, System.currentTimeMillis())
            view.onCareAffordance = { error("Response opened care") }
            val gingerClip = GingerBehavior::class.java.getDeclaredField("gesture").apply { isAccessible = true }
            val gingerMode = GingerBehavior::class.java.getDeclaredField("mode").apply { isAccessible = true }
            sequence(pet, stage, true, sheet, index, { action ->
                finish.invoke(view, action, CareSceneResult.Completed(status, status))
            }, {
                update.invoke(view, .05f)
                when {
                    actor is CorgiBehavior && actor.isBowing -> "bow"
                    // Grooming has its own mode. The seated clip field still holds the previous gesture.
                    actor is GingerBehavior && (gingerMode.get(actor) as Enum<*>).name == "GROOM" ->
                        "groom-${view.currentFrame}"
                    actor is GingerBehavior -> gingerClip.get(actor) as? String ?: "frame-${view.currentFrame}"
                    CompanionBond.supports(pet) -> "frame-${view.currentFrame}"
                    else -> view.instinctExpression?.effect?.emotion?.name ?: actor.pauseRoutine?.gesture?.accent?.kind?.name
                }
            }) { canvas ->
                window.eraseColor(Color.TRANSPARENT)
                view.draw(Canvas(window))
                canvas.drawBitmap(window, null, RectF(0f, 0f, 226f, 226f), label)
            }
            check(view.petStatus == status)
            if (!CompanionBond.supports(pet)) {
                finish.invoke(view, CareSceneAction.PET, CareSceneResult.Cancelled)
                update.invoke(view, .05f)
                check(view.instinctExpression == null && actor.pauseRoutine?.gesture == null)
                finish.invoke(view, CareSceneAction.PET, CareSceneResult.Completed(status, status))
                view.isCareCloudOpen = { true }
                update.invoke(view, .05f)
                view.isCareCloudOpen = { false }
                repeat(12) { update.invoke(view, .05f) }
                check(view.instinctExpression == null && actor.pauseRoutine?.gesture == null) {
                    "$pet $stage replayed a reply after the care cloud"
                }
            }
            view.pauseAnimation()
            check(view.instinctExpression == null && actor.pauseRoutine?.gesture == null)
        } finally { window.recycle(); view.releaseReplay() }
    }

    private fun sequence(pet: PetType, stage: PetStage, desktop: Boolean, sheet: Bitmap?, index: Int,
                         trigger: (CareSceneAction) -> Unit, tick: () -> String?, draw: (Canvas) -> Unit) {
        val host = if (desktop) "Escritorio" else "Inicio"
        val age = if (stage == PetStage.BABY) "Bebé" else "Adulto"
        val captions = listOf("Cariño", "Juego", "Comida")
        val canvas = sheet?.let(::Canvas)
        sheet?.eraseColor(Color.rgb(33, 37, 58))
        for ((i, action) in actions.withIndex()) {
            trigger(action)
            val poses = linkedSetOf<String>()
            repeat(if (i == 2) 20 else 22) { step ->
                repeat(2) { tick()?.let(poses::add) }
                if (canvas != null) {
                    val frame = i * 22 + step
                    canvas.save()
                    canvas.translate(frame % 8 * 256f, frame / 8 * 256f)
                    label.textSize = 13f
                    canvas.drawText("$pet · $host · $age", 8f, 18f, label)
                    label.color = Color.rgb(255, 215, 149)
                    canvas.drawText(captions[i], 248f - label.measureText(captions[i]), 18f, label)
                    label.color = Color.WHITE
                    canvas.translate(15f, 26f)
                    canvas.clipRect(0f, 0f, 226f, 226f)
                    draw(canvas)
                    canvas.restore()
                }
            }
            val expected = requireNotNull(CompanionEmotion.after(action))
            val native = CompanionBond.supports(pet)
            val seen: Boolean = when {
                !native -> expected.name in poses || EmotionalEffect(expected, .85f).pauseAccent().kind.name in poses
                !desktop -> when (pet) {
                    PetType.CORGI -> listOf("LOOK", "INVITE", "SNIFF")[i] in poses
                    PetType.GINGER -> listOf("blink", "tail", "groom")[i] in poses
                    else -> listOf("front_social", "magic", "meal_glow")[i] in poses
                }
                pet == PetType.LUMI -> listOf("frame-24", "frame-36", "frame-24")[i] in poses
                pet == PetType.CORGI -> listOf("frame-22", "bow", "frame-3")[i] in poses
                else -> listOf("blink", "tail", "groom-1")[i] in poses
            }
            if (!seen) failures += "$pet $stage $host $action $poses"
            results.appendLine("$pet,$stage,$host,$action,${poses.joinToString("|")}")
        }
        if (sheet != null) File(context.cacheDir, "sequence-$index.png").outputStream().use {
            check(sheet.compress(Bitmap.CompressFormat.PNG, 100, it))
        }
    }
}
