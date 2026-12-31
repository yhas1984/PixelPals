package com.pixelpals.app.feature.care

import com.pixelpals.app.core.stage.PetStageRegistry
import com.pixelpals.app.core.stage.PetStage
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.ColorFilter
import android.graphics.Canvas
import android.util.Log
import com.pixelpals.app.core.care.scene.*
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.services.AppServices
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** View-owned playback, application-owned commit. Hiding the pet cancels uncommitted care. */
class CorgiDesktopCare(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onFetchFrame: (CorgiFetchFrame?) -> Unit,
    private val coordinator: CareSceneCoordinator = AppServices.careScenes(context),
    private val stage: PetStage = PetStageRegistry.stageOf(PetType.CORGI),
    private val onFinished: (CareSceneAction, CareSceneResult?) -> Unit,
) : DesktopCarePlayback {
    private var selectedToy: String? = null
    private val renderer: CorgiDesktopCareRenderer = CorgiDesktopCareRenderer()
    private val companionPreferences = com.pixelpals.app.feature.home.CompanionPreferences(context)
    private var action: CareSceneAction = CareSceneAction.FEED
    private var owner: String? = null
    private var requestId: String? = null
    private var job: Job? = null
    private var pack: CarePosePack? = null
    private var scene: CareSceneController? = null
    private var result: CareSceneResult? = null
    private var facingLeft: Boolean = false
    private var elapsedRemainderMs: Float = 0f
    private var fetchPlan: CorgiFetchPlan? = null
    private var fetchPose: CorgiFetchPose? = null
    override val isActive: Boolean get() = owner != null
    override val isMovingPet: Boolean get() = isActive && action == CareSceneAction.PLAY

    override fun start(action: CareSceneAction, facingLeft: Boolean, fetchPlan: CorgiFetchPlan?,
                       answersSignal: Boolean): Unit {
        if (isActive) return
        require(action in ACTIONS)
        require(action != CareSceneAction.PLAY || fetchPlan != null)
        this.fetchPlan = fetchPlan
        this.action = action
        val sessionOwner: String = UUID.randomUUID().toString()
        owner = sessionOwner
        this.facingLeft = fetchPlan?.let { it.direction < 0f } ?: facingLeft
        job = scope.launch {
            try {
                val request: CareSceneRequest = CareSceneRequest(UUID.randomUUID().toString(), sessionOwner,
                    PetType.CORGI, action, CareSceneOrigin.OVERLAY, CareSceneMode.AUTOMATIC, answersSignal)
                if (!coordinator.start(request)) {
                    finish(CareSceneResult.Unavailable)
                    return@launch
                }
                requestId = request.id
                val initial: CareSceneSession? = coordinator.session.value
                if (initial?.request?.id != request.id) {
                    finish(null)
                    return@launch
                }
                if (initial.phase == CareScenePhase.FINISHED) {
                    finish(initial.result)
                    return@launch
                }
                val loaded: CarePosePack = CarePoseLoader.load(context.assets, PetType.CORGI, stage,
                    // The launcher uses the first row for the running catch.
                    if (action == CareSceneAction.PLAY) CareSceneAction.FEED else action)
                if (PetCare3dPreview.enabled(PetType.CORGI)) {
                    renderer.preview3d = PetCare3dPreview.load(context, PetType.CORGI)
                }
                val decorationDao = AppServices.companions(context).dao
                val placements = decorationDao.getPlacements(PetType.CORGI.name.lowercase())
                val favorite = decorationDao.getHome(PetType.CORGI.name.lowercase())?.favoriteObject
                selectedToy = com.pixelpals.app.feature.home.CareDecorationSelection.careToy(PetType.CORGI, placements, favorite)
                renderer.bedDecorationId = com.pixelpals.app.feature.home.CareDecorationSelection.bed(
                    AppServices.companions(context).dao.getPlacements(PetType.CORGI.name.lowercase()))
                pack = loaded
                scene = CareSceneController(action, CareSceneMode.AUTOMATIC,
                    when (action) {
                        CareSceneAction.FEED -> CorgiFeedingMotion.timing
                        CareSceneAction.PLAY -> requireNotNull(fetchPlan).timing
                        else -> if (action in CorgiAdditionalCareMotion.actions) CorgiAdditionalCareMotion.getTiming(action)
                            else loaded.spec.timings.getValue(action)
                    })
                emitFetchFrame()
                coordinator.session.collect { current ->
                    if (current?.request?.owner != sessionOwner) {
                        finish(null)
                    } else if (current.phase == CareScenePhase.FINISHED) {
                        result = current.result
                        finishIfReady()
                    }
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                Log.w("CorgiDesktopCare", "Desktop care unavailable", exception)
                finish(CareSceneResult.Error)
            }
        }
    }

    override fun advance(deltaSeconds: Float): Unit {
        val playback: CareSceneController = scene ?: return
        elapsedRemainderMs += deltaSeconds * 1_000f
        val wholeMs: Long = elapsedRemainderMs.toLong()
        elapsedRemainderMs -= wholeMs
        val completed: Boolean = playback.advance(wholeMs)
        emitFetchFrame()
        if (completed) requestId?.let(coordinator::complete)
        finishIfReady()
    }

    /** True means locomotion must not draw an additional sprite this frame. */
    override fun draw(canvas: Canvas, spriteSize: Int, baselineOffsetY: Float, colorFilter: ColorFilter?): Boolean {
        val loaded: CarePosePack = pack ?: return false
        val playback: CareSceneController = scene ?: return false
        if (fetchPose?.regularFrame != null) return false
        renderer.draw(canvas, loaded, spriteSize, playback.animationMs, facingLeft,
            reducedMotion = !ValueAnimator.areAnimatorsEnabled() || companionPreferences.reducedMotion, action = action,
            fetchFrame = fetchPose?.careFrame ?: 2, baselineOffsetY = baselineOffsetY, colorFilter = colorFilter)
        return true
    }

    override fun cancel(): Unit {
        if (isActive) finish(null)
    }

    private fun finishIfReady(): Unit {
        if (scene?.isComplete == true && result != null) finish(result)
    }

    private fun emitFetchFrame(): Unit {
        val plan: CorgiFetchPlan = fetchPlan ?: return
        val loaded: CarePosePack = pack ?: return
        val elapsed: Long = scene?.animationMs ?: return
        val pose: CorgiFetchPose = CorgiFetchMotion.getPose(plan, elapsed)
        fetchPose = pose
        val anchors: CarePoseAnchors = loaded.spec.anchors[pose.careFrame]
        onFetchFrame(CorgiFetchFrame.fromPose(plan, pose, anchors).copy(toyDecorationId = selectedToy))
    }

    private fun finish(outcome: CareSceneResult?): Unit {
        val previousOwner: String = owner ?: return
        owner = null
        scene?.cancel()
        scene = null
        fetchPlan = null
        fetchPose = null
        onFetchFrame(null)
        pack?.takeUnless { it.shared }?.bitmap?.recycle()
        pack = null
        renderer.preview3d = null
        requestId = null
        result = null
        elapsedRemainderMs = 0f
        job?.cancel()
        job = null
        AppServices.applicationScope.launch { coordinator.cancel(previousOwner) }
        onFinished(action, outcome)
    }

    companion object {
        val ACTIONS: Set<CareSceneAction> = CareSceneAction.entries.toSet()
    }
}
