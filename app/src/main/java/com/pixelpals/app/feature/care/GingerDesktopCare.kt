package com.pixelpals.app.feature.care

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.util.Log
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.care.scene.CareSceneCoordinator
import com.pixelpals.app.core.care.scene.CareSceneMode
import com.pixelpals.app.core.care.scene.CareSceneOrigin
import com.pixelpals.app.core.care.scene.CareScenePhase
import com.pixelpals.app.core.care.scene.CareSceneRequest
import com.pixelpals.app.core.care.scene.CareSceneResult
import com.pixelpals.app.core.care.scene.CareSceneSession
import com.pixelpals.app.core.care.scene.CorgiFetchPlan
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.services.AppServices
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.stage.PetStageRegistry
import com.pixelpals.app.feature.home.CompanionMotion
import com.pixelpals.app.feature.home.CompanionPreferences
import com.pixelpals.app.feature.home.GingerYarnPlay
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Desktop playback: the species share-care bank normally, the reactive yarn game for PLAY. */
class GingerDesktopCare(
    private val context: Context,
    private val scope: CoroutineScope,
    private val stage: PetStage = PetStageRegistry.stageOf(PetType.GINGER),
    private val onYarnFrame: (GingerYarnDesktopFrame?) -> Unit,
    private val coordinator: CareSceneCoordinator = AppServices.careScenes(context),
    private val onFinished: (CareSceneAction, CareSceneResult?) -> Unit,
) : DesktopCarePlayback {
    private val species = SpeciesDesktopCare(context, scope, PetType.GINGER, coordinator, stage = stage, onFinished = onFinished)
    private val preferences = CompanionPreferences(context)
    private val paint: Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val motion: CompanionMotion = CompanionMotion()
    private var yarnActive: Boolean = false
    private var owner: String? = null
    private var requestId: String? = null
    private var job: Job? = null
    private var action: CareSceneAction = CareSceneAction.PLAY
    private var plan: GingerYarnDesktopPlan? = null
    private var art: GingerYarnArt? = null
    private var play: GingerYarnPlay? = null
    private var completed: Boolean = false
    private var result: CareSceneResult? = null

    override val isActive: Boolean get() = yarnActive || species.isActive
    override val isMovingPet: Boolean get() = yarnActive

    override fun start(action: CareSceneAction, facingLeft: Boolean, fetchPlan: CorgiFetchPlan?,
                       answersSignal: Boolean): Unit {
        if (isActive) return
        species.start(action, facingLeft, fetchPlan, answersSignal)
    }

    /** Called by PetView for PLAY; other actions and reduced motion keep the species bank. */
    fun startGinger(action: CareSceneAction, facingLeft: Boolean, yarnPlan: GingerYarnDesktopPlan?,
                    answersSignal: Boolean = false): Unit {
        if (isActive) return
        if (action != CareSceneAction.PLAY || yarnPlan == null ||
            !ValueAnimator.areAnimatorsEnabled() || preferences.reducedMotion) {
            species.start(action, facingLeft, null, answersSignal)
            return
        }
        this.action = action
        plan = yarnPlan
        val sessionOwner: String = UUID.randomUUID().toString()
        owner = sessionOwner
        yarnActive = true
        completed = false
        result = null
        job = scope.launch {
            try {
                val request: CareSceneRequest = CareSceneRequest(
                    UUID.randomUUID().toString(), sessionOwner, PetType.GINGER, action,
                    CareSceneOrigin.OVERLAY, CareSceneMode.AUTOMATIC, answersSignal,
                )
                if (!coordinator.start(request)) {
                    finishYarn(CareSceneResult.Unavailable)
                    return@launch
                }
                requestId = request.id
                val initial: CareSceneSession? = coordinator.session.value
                if (initial?.request?.id != request.id) {
                    finishYarn(null)
                    return@launch
                }
                if (initial.phase == CareScenePhase.FINISHED) {
                    finishYarn(initial.result)
                    return@launch
                }
                val loaded: GingerYarnArt? = GingerYarnArt.load(context, stage)
                if (loaded == null) {
                    finishYarn(CareSceneResult.Error)
                    return@launch
                }
                art = loaded
                val activePlan: GingerYarnDesktopPlan = requireNotNull(plan)
                play = GingerYarnPlay(
                    startX = activePlan.startWorldX,
                    startY = GingerYarnPlay.FLOOR_Y,
                    ballStartX = activePlan.ballStartWorldX,
                    kitten = stage == PetStage.BABY,
                )
                emitFrame()
                coordinator.session.collect { current: CareSceneSession? ->
                    if (current?.request?.owner != sessionOwner) {
                        finishYarn(null)
                    } else if (current.phase == CareScenePhase.FINISHED) {
                        result = current.result
                        finishIfReady()
                    }
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                Log.w(TAG, "Ginger yarn care unavailable", exception)
                finishYarn(CareSceneResult.Error)
            }
        }
    }

    override fun advance(deltaSeconds: Float): Unit {
        if (!yarnActive) {
            species.advance(deltaSeconds)
            return
        }
        val routine: GingerYarnPlay = play ?: return
        routine.advance(deltaSeconds)
        emitFrame()
        if (routine.phase == GingerYarnPlay.Phase.DONE && !completed) {
            completed = true
            requestId?.let(coordinator::complete)
            finishIfReady()
        }
    }

    override fun draw(canvas: Canvas, spriteSize: Int, baselineOffsetY: Float, colorFilter: ColorFilter?): Boolean {
        if (!yarnActive) return species.draw(canvas, spriteSize, baselineOffsetY, colorFilter)
        val loaded: GingerYarnArt = art ?: return false
        val routine: GingerYarnPlay = play ?: return false
        val centerX: Float = canvas.width / 2f
        val height: Float = spriteSize * PetArtworkScale.speciesSize(PetType.GINGER, stage)
        val baseline: Float = canvas.height / 2f + baselineOffsetY
        loaded.drawPet(canvas, motion, centerX, baseline, height, routine, paint, colorFilter)
        return true
    }

    override fun cancel(): Unit {
        if (yarnActive) finishYarn(null) else species.cancel()
    }

    private fun emitFrame(): Unit {
        val activePlan: GingerYarnDesktopPlan = plan ?: return
        val routine: GingerYarnPlay = play ?: return
        onYarnFrame(
            GingerYarnDesktopFrame(
                petX = activePlan.petWindowX(routine.x),
                petY = activePlan.petWindowY(routine.y),
                ballX = activePlan.centerX(routine.ballX),
                ballY = activePlan.ballCenterY(routine.ballLift),
                ballRotation = routine.ballRotation,
                facingLeft = routine.facingLeft,
                bounceScale = if (routine.phase == GingerYarnPlay.Phase.DONE) 0f else 1f,
            ),
        )
    }

    private fun finishIfReady(): Unit {
        if (yarnActive && completed && result != null) finishYarn(result)
    }

    private fun finishYarn(outcome: CareSceneResult?): Unit {
        val previousOwner: String = owner ?: return
        owner = null
        yarnActive = false
        plan = null
        play = null
        art = null
        completed = false
        result = null
        requestId = null
        job?.cancel()
        job = null
        onYarnFrame(null)
        AppServices.applicationScope.launch { coordinator.cancel(previousOwner) }
        onFinished(action, outcome)
    }

    companion object {
        private const val TAG: String = "GingerDesktopCare"
    }
}
