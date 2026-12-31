package com.pixelpals.app.feature.home

import com.pixelpals.app.core.visuals.AtlasOutfit
import com.pixelpals.app.core.visuals.PetLook

import com.pixelpals.app.core.visuals.FirefighterLeap

import com.pixelpals.app.data.catalog.CosmeticEquipment
import com.pixelpals.app.data.catalog.CosmeticEffect
import com.pixelpals.app.core.motion.DisplayFrameClock
import com.pixelpals.app.core.motion.FrameCadence
import com.pixelpals.app.core.motion.GroundGait
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.feature.care.PetDreamPainter

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.os.Bundle
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import com.pixelpals.app.R
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.care.PetCondition
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.care.scene.CareSceneOrigin
import com.pixelpals.app.core.motion.BondMoment
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.LumiMagicPainter
import com.pixelpals.app.core.visuals.MotionSheetCache
import com.pixelpals.app.core.visuals.CompanionPalette
import com.pixelpals.app.core.motion.DefaultPetRandom
import com.pixelpals.app.core.motion.InstinctClock
import com.pixelpals.app.core.motion.CompanionAbsence
import com.pixelpals.app.core.stage.PetStageRegistry
import com.pixelpals.app.database.CompanionHomeEntity
import com.pixelpals.app.database.HomeDecorationEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import com.pixelpals.app.feature.treasure.TreasureSymbol
import java.time.LocalTime
import kotlin.math.*

private const val STAR_CATCH_MS: Long = 850L

class HomeSceneView(context: Context) : View(context) {
    private val dreamPainter: PetDreamPainter = PetDreamPainter(use3d = true)
    private val painter: HomeScenePainter = HomeScenePainter()
    private var art3d: Home3dArtwork? = null
    private var decorJob: Job? = null

    private fun decorIds(): Set<String> = buildSet {
        placements.forEach { add(it.decorationId) }
        pendingPlacement?.let { add(it) }
    }

    private fun refreshDecor() {
        val art = art3d ?: return
        val ids = decorIds()
        decorJob?.cancel()
        decorJob = CoroutineScope(Dispatchers.Main.immediate).launch {
            art.updateDecor(context, ids)
            if (art === art3d) invalidate()
        }
    }
    private var loadingPet: Boolean = false
    private val paint: Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val bitmapPaint: Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private var nightLayer: Bitmap? = null
    private var nightJob: Job? = null
    private val ambience = HomeAmbience()
    private var ambientSeconds = 0f
    private var roomClock: LocalTime = LocalTime.now()
    private var light = HomeLight.at(roomClock.hour, roomClock.minute)
    private val fullNight: Boolean get() = light.darkness == 1f
    private val night: Boolean get() = light.darkness >= .5f
    private val ambientTime: Float get() = if (isDrawingPostcard || isEditing || isMotionReduced) 0f else ambientSeconds
    private val signatureBounds = RectF(800f, 662f, 975f, 754f)
    private val signaturePainter = SignaturePainter()
    private val pondPainter by lazy { PatitoPondPainter() }
    private val lanternPainter by lazy { BloopLanternPainter() }
    private val harpPainter by lazy { AngelHarpPainter() }
    private val boxPainter by lazy { ImpBoxPainter() }
    private val sledPainter by lazy { YukiSledPainter() }
    private val stonePainter by lazy { MentaStonePainter() }
    private val loomPainter: TelaLoomPainter by lazy { TelaLoomPainter() }
    private val bonePainter by lazy { CorgiBonePainter() }
    private val treePainter by lazy { LumiTreePainter() }
    private val terrariumPainter by lazy { MokiTerrariumPainter() }
    private val memoryPainter = FurnitureMemoryPainter()
    internal var signatureSpot: SignatureSpot = SignatureSpot.find(emptyList())
        private set
    internal var signatureVisit: SignatureVisit? = null
        private set
    private val fittedBounds = RectF()
    private val treasurePaint: Paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val actor: RectF = RectF()
    private val draggedBounds: RectF = RectF()
    private val gridBounds: Array<RectF> = Array(HomeGrid.COLUMNS * HomeGrid.ROWS) { index ->
        val column: Int = index % HomeGrid.COLUMNS
        val row: Int = index / HomeGrid.COLUMNS
        val x: Float = HomeGrid.centerX(column)
        val y: Float = HomeGrid.centerY(row)
        RectF(x - 72.5f, y - 72.5f, x + 72.5f, y + 72.5f)
    }
    private var profile: CompanionProfile = CompanionProfiles.forPet(PetType.CORGI)
    private val hour: Int get() = roomClock.hour
    private var lastMinute: Long = 0L
    private val preferences: CompanionPreferences = CompanionPreferences(context)
    private var locomotion: HomeLocomotion? = null
    private var motionUse: MotionSheetCache.Use? = null
    internal var instinct: HomeInstinct? = null
        private set
    private val travelWheel by lazy { com.pixelpals.app.feature.care.CarePropPainter() }
    private val pinwheelArt by lazy { PinwheelArtwork() }
    private var loadGeneration: Int = 0
    var pet: PetType = PetType.CORGI
        private set
    private var currentStage: PetStage = PetStage.ADULT
    private var signatureChoice = SignatureInitiative(pet, currentStage)
    internal var signatureClock: () -> Long = System::currentTimeMillis
    internal var encounter = HabitatEncounter(pet, currentStage)
        private set
    private val visibleEncounter: HabitatEncounter?
        get() = encounter.takeIf { it.active && !isDrawingPostcard && energy >= 45 && canPlayInRoom() }
    internal var reactions: ContextReactions? = null
        private set
    private var stroking: Boolean = false
    private var strokeOrigin: Float = 0f
    private var strokeDirection: Int = 0
    private var traits = CompanionTraits.derive(PetType.CORGI, null, 0)
    internal val personality: LearnedPersonality
        get() = memory?.takeIf { it.pet == pet }?.personality ?: LearnedPersonality.initial

    private fun refreshTraits() {
        traits = personality.movement(CompanionTraits.derive(pet, home, bond))
    }

    var home: CompanionHomeEntity? = null
        set(value) { field = value; refreshTraits() }
    var environment: HomeEnvironment = HomeEnvironment.COZY
        set(value) {
            if (value == field) return
            field = value
            encounter.cancel()
            updateLight()
        }
    internal var themes: RoomThemes? = null
    private var roomWall: RoomWall? = null
    private val effectiveEnvironment: HomeEnvironment
        get() = if (roomWall != null) HomeEnvironment.COZY else environment

    /** A prepared theme replaces just the backdrop. Keep the free environment as the fallback. */
    internal fun showRoomWall(owner: PetType, wall: RoomWall?): Boolean {
        if (owner != pet || locomotion == null) return false
        if (roomWall !== wall) {
            roomWall = wall
            encounter.cancel()
            updateLight()
        }
        return true
    }

    private var placedBed: HomeDecorationEntity? = null
    var placements: List<HomeDecorationEntity> = emptyList()
        set(value) {
            if (field == value) return
            val ordered = value.sortedBy { it.row }
            if (field == ordered) return
            field = ordered
            refreshDecor()
            val spot: SignatureSpot = SignatureSpot.find(field, pet)
            if (spot != signatureSpot) cancelSignature()
            signatureSpot = spot
            val bedId: String? = CareDecorationSelection.bed(field)
            placedBed = field.firstOrNull { it.decorationId == bedId }
            if ((discovery?.item ?: indicated)?.let { it !in field } == true) {
                routine?.interrupt()
                if (discovery != null) expressions?.cancel()
                cancelDiscovery()
            }
            routine?.hasSurroundings = field.any { canPointTo(it) }
            val playing: HomeDecorationEntity? = requestedToy ?: ballSlot ?: yarnPlayToy
            // Moving even a different piece may have obstructed the path.
            if (objectPlay?.balance != null || playing != null && playing !in field) stopToyPlay()
            if (settlingToy?.item !in field) settlingToy = null
            if (inspected !in field) inspected = null
            if (furniture?.item?.let { it !in field } == true) cancelFurniture()
            if (storyToy?.let { it !in field } == true) {
                clearInvitation()
                reactions?.unansweredGame(elapsedRealtime())
            }
        }
    var treasure: String? = null
    var isTravelling: Boolean = false
        set(value) {
            field = value
            if (value) {
                accents.motion.reset()
                if (pickup != null || canLift) cancelRoomTouch()
                reactions?.leave()
                endVisit()
                clearInvitation()
                stopToyPlay()
            }
        }
    var isEditing: Boolean = false
        set(value) {
            val changed: Boolean = field != value
            field = value
            if (value) {
                accents.motion.reset()
                if (pickup != null || canLift) cancelRoomTouch()
                reactions?.leave()
                clearInvitation()
                stopToyPlay()
                expressions?.cancel()
            }
            if (!value) {
                pendingPlacement = null
                selectedPlacement = null
                dragged = null
                onEditSelectionChanged?.invoke(null)
            }
            onEditingChanged?.invoke(value)
            if (changed) { cancelTick(); schedule() }
            invalidate()
        }
    private var isDrawingPostcard: Boolean = false
    internal fun drawPostcard(canvas: Canvas) {
        val previous: Boolean = isDrawingPostcard
        isDrawingPostcard = true
        try { draw(canvas) } finally { isDrawingPostcard = previous }
    }
    var onEditingChanged: ((Boolean) -> Unit)? = null
    var showPet: Boolean = true
        set(value) {
            field = value
            if (!value) {
                accents.motion.reset()
                if (pickup != null || canLift) cancelRoomTouch()
                instinct?.onHostHidden()
                reactions?.leave()
                endVisit()
                clearInvitation()
                stopToyPlay()
            }
        }
    var energy: Int = 75
    var isUnwell: Boolean = false
    var bond: Int = 0
        set(value) { field = value; refreshTraits() }
    private val accents = ExtraMotionPainter()
    // Reduced motion and quiet frames advance the simulation by at most 100 ms per tick.
    // Use real time for brief decorations and the simulation clock for deterministic replays.
    private val extraTime: Long get() = if (isAttachedToWindow) android.os.SystemClock.uptimeMillis() else activeTime
    private var strokeAccepted = false
    internal var fittingItem: com.pixelpals.app.data.catalog.Cosmetic? = null
    internal var allowDemonstration: Boolean = true
    internal var previewDesktop: Boolean = false
        set(value) {
            field = value
            accents.motion.reset()
            invalidate()
        }
    internal val reducedPreview: Boolean get() = isMotionReduced
    private var sampleTrailUntil = 0L
    private var sampleWebNode: Int? = null
    private val cosmetics: SceneCosmeticPainter = SceneCosmeticPainter(context)
    private var cosmeticFilter: ColorFilter? = null
    internal var equipment: CosmeticEquipment = CosmeticEquipment()
        set(value) {
            if (field == value) return
            field = value
            accents.configure(value)
            applyEquipmentTint()
            invalidate()
        }
    private fun applyEquipmentTint() {
        cosmeticFilter = (equipment.tint?.effect as? CosmeticEffect.TintEffect)?.let {
            ColorMatrixColorFilter(it.toColorMatrix(pet))
        }
    }
    var onObject: ((Decoration) -> Unit)? = null
    internal var onToyObstructed: (() -> Unit)? = null
    internal var onVisitBlocked: ((FurnitureBlock) -> Unit)? = null
    var onPet: (() -> Unit)? = null
    var onPlace: ((String, Int, Int) -> Unit)? = null
    private var pendingPlacement: String? = null
        set(value) {
            if (field == value) return
            field = value
            refreshDecor()
        }
    private var selectedPlacement: HomeDecorationEntity? = null
    var onEditSelectionChanged: ((String?) -> Unit)? = null
    fun beginPlacement(id: String): Unit {
        selectedPlacement = null
        isEditing = true
        pendingPlacement = id
        dragged = HomeDecorationEntity(pet.name.lowercase(), id, 2, 1)
        dragX = 500f; dragY = 500f
        onEditSelectionChanged?.invoke(id)
        invalidate()
    }
    fun clearEditSelection(): Unit {
        pendingPlacement = null
        selectedPlacement = null
        dragged = null
        onEditSelectionChanged?.invoke(null)
        invalidate()
    }
    private var dragged: HomeDecorationEntity? = null
    private var dragX: Float = 0f
    private var dragY: Float = 0f
    private var didMove: Boolean = false
    private var downX: Float = 0f
    private var downY: Float = 0f
    private var activeTime: Long = 0L
    private val toyAngles: MutableMap<String, Float> = mutableMapOf()
    private val deviceRest = com.pixelpals.app.core.rest.DeviceRestState(context)
    internal var treeVisit: GingerTreeVisit? = null
        private set
    internal var furniture: FurnitureVisit? = null
        private set
    private var lastFurniture: String? = null
    private var furnitureDelay = 38f
    private val bedLip = Path()
    internal var ballPlay: CorgiBallPlay? = null
        private set
    private var ballSlot: HomeDecorationEntity? = null
    private var pressedBall: HomeDecorationEntity? = null
    private var storyToy: HomeDecorationEntity? = null
    internal val storyBounds = RectF()
    private var pressedStory: Long? = null
    private var returnStarted = 0L
    private val returnOffset = PointF()

    private fun clearStoryVisuals() {
        storyToy = null
        storyBounds.setEmpty()
        clearStar()
        expressions?.cancel()
    }
    internal var star: PointF? = null
        private set
    private var pressedStar: PointF? = null
    private var starCaughtAt: Long? = null
    private val lastCatch: PointF = PointF()

    private fun clearStar() {
        star = null
        pressedStar = null
        starCaughtAt = null
    }

    private fun catchStar(spark: PointF): Unit {
        if (spark !== star || !canPlayWithStar()) return
        responses?.remember(CareSceneOrigin.ROOM, CareSceneAction.PLAY, pendingInvitation() == Invitation.GAME)
        clearInvitation(acknowledge = true)
        lastCatch.set(spark.x, spark.y)
        starCaughtAt = activeTime
        reactions?.afterPlay(elapsedRealtime(), true)
        star = null
        invalidate()
    }

    private fun canPlayWithStar(): Boolean = pet == PetType.LUMI && signatureVisit == null && !isEditing && !isTravelling &&
        !restPreview && showPet && !isMotionReduced && !isUnwell && energy > 25 &&
        (initiative?.story != null || expressionClip == "magic" || motion.activity == CompanionActivity.PLAY && !motion.isTurning)

    private fun drawMagicGame(canvas: Canvas) {
        if (isDrawingPostcard) return
        if (!canPlayWithStar()) {
            star = null
        } else if (starCaughtAt == null) {
            val seconds: Float = activeTime / 1000f
            val point: PointF = star ?: PointF().also { star = it }
            val story = initiative?.story
            if (story != null) {
                locomotion?.placeStoryStar(point, actor, motion.isFacingLeft, story.progress)
            } else {
                point.set((motion.x + 146f * sin(seconds * 2f)).coerceIn(65f, 935f),
                    motion.y - 306f + 36f * sin(seconds * 3f))
            }
            val fade = story?.step == StoryStep.CLOSE
            if (fade) canvas.saveLayerAlpha(null, ((1f - story.progress) * 255f / .07f).toInt().coerceIn(0, 255))
            LumiMagicPainter.drawPlayStar(canvas, point.x, point.y, seconds)
            if (fade) canvas.restore()
        }
        val caught: Long = starCaughtAt ?: return
        val progress: Float = (activeTime - caught).toFloat() / STAR_CATCH_MS
        if (!isMotionReduced && !isUnwell && energy > 25 && motion.activity != CompanionActivity.REST) {
            LumiMagicPainter.drawAffection(canvas, lastCatch.x, lastCatch.y, 430f, progress)
        }
    }
    private val rollingBounds: RectF = RectF()
    private val ballMask: Path = Path()
    private val contactShadow = ContactShadow()
    private val contactPainter = RoomContactPainter()
    private val lampLight by lazy { ContactShadow(0xffffc572.toInt()) }
    private val moonLight by lazy { ContactShadow(0xffc7d7ff.toInt()) }
    private val slotOutline = RectF()
    private var palette = CompanionPalette.forPet(pet, currentStage)
    private var reflectedLight = RoomLight.forPet(pet)
    private val ballShadow: Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(0f, 0f, 1f, 0x88371C14.toInt(), 0x00371C14, Shader.TileMode.CLAMP)
    }

    internal fun finishBallPlay(): Unit {
        val play = ballPlay ?: return
        motion.finishExcursion(play.facingLeft, play.x, play.y)
        play.leap?.close()
        ballPlay = null
        ballSlot = null
        requestedToy = null
    }
    private var yarnPlay: GingerYarnPlay? = null
    private var yarnPlayToy: HomeDecorationEntity? = null
    internal var requestedToy: HomeDecorationEntity? = null
        private set
    internal var objectPlay: RoomObjectPlay? = null
        private set
    internal var settlingToy: RoomObjectPlay? = null
        private set
    private var toyChoice = RoomToyChoice(pet, currentStage)
    private var autonomousToy = false
    internal var inspected: HomeDecorationEntity? = null
        private set
    private var inspectionStarted: Long = 0
    private val visiblePlay: RoomObjectPlay?
        get() = (objectPlay ?: instinct?.wheelPlay)?.takeIf { it.pose.active && !isDrawingPostcard && canPlayInRoom() }
    private var acceptedToy: Boolean = false

    private fun rememberToyPlay(): Unit {
        val toy = requestedToy
        if (toy != null && !autonomousToy) {
            preferences.rememberRoomToy(pet, toy.decorationId)
            responses?.remember(CareSceneOrigin.ROOM, CareSceneAction.PLAY, acceptedToy)
        }
        autonomousToy = false
        acceptedToy = false
    }
    internal fun finishYarnPlay() {
        val play: GingerYarnPlay = yarnPlay ?: return
        motion.finishExcursion(play.facingLeft, play.x, play.startY)
        yarnPlay = null
        yarnPlayToy = null
        requestedToy = null
    }

    /** The care panel owns the next interaction, including when play was spontaneous. */
    internal fun beginCarePresentation(): Unit {
        cancelRoomTouch()
        clearInvitation(acknowledge = true)
        stopToyPlay()
        motion.cancelToyApproach()
        treeVisit = null
        instinct?.onHostHidden()
        expressions?.cancel()
        reactions?.leave()
        returningPet = null
        cancelTick()
    }

    internal fun stopToyPlay(): Unit {
        cancelSignature()
        cancelFurniture()
        treeVisit = null
        objectPlay?.let { play ->
            val balance = play.balance
            if (balance != null) {
                balance.interrupt(motion)
                if (balance.contacted && !balance.done && play.item in placements) settlingToy = play
            } else if (pet != PetType.TELA) motion.cancelInspection()
        }
        objectPlay = null
        inspected = null
        autonomousToy = false
        instinct?.cancel()
        acceptedToy = false
        returnOffset.set(0f, 0f)
        finishBallPlay()
        finishYarnPlay()
        if (requestedToy != null) motion.cancelToyApproach()
        requestedToy = null
        pressedBall = null
        clearStar()
    }
    internal val playingYarnId: String? get() = yarnPlayToy?.decorationId
    private var yukiHeat: YukiHomeHeat = YukiHomeHeat()
    private val thermalMemory: com.pixelpals.app.core.thermal.YukiThermalMemory =
        com.pixelpals.app.core.thermal.YukiThermalMemory(context)
    private var nextTemperatureRead: Long = 0L
    internal var temperatureReader: () -> Float? = {
        com.pixelpals.app.core.thermal.YukiThermalSignal.readEffectiveCelsius(context)
    }
    private var web: TelaHomeWeb = TelaHomeWeb()
    private val webPainter: TelaHomeWebPainter = TelaHomeWebPainter()
    private var expressions: HomeExpressions? = null
    internal var routine: DailyRoutine? = null
        private set
    internal var invitationStatus: com.pixelpals.app.status.PetStatusSnapshot? = null
        set(value) {
            field = value
            signals?.invalidateNeed(value)
        }
    internal var onInvitation: ((Invitation?) -> Unit)? = null
    internal var onMemory: ((MemoryCue?) -> Unit)? = null
    internal var memory: CompanionMemory? = null

    internal fun setMemoryHistory(type: PetType, events: List<com.pixelpals.app.database.CompanionJournalEntity>) {
        if (type != memory?.pet) {
            endVisit()
            memory = CompanionMemory(type, preferences)
        }
        memory?.history = events
        instinct?.learn(personality)
        refreshTraits()
    }

    private fun endVisit() {
        val visit = memory ?: return
        if (visit.active != null) onMemory?.invoke(null)
        visit.leave()
    }
    internal var initiative: CompanionInitiative? = null
    internal var signals: CompanionSignals? = null
    internal var responses: CompanionResponses? = null
    internal var onSignalAccepted: ((CareSceneAction) -> Unit)? = null
    private var signalPainter: SignalPainter? = null
    private var pressedSignal: CareSceneAction? = null
    private val visibleArea = Rect()

    private fun currentNeed(): CareSceneAction? {
        val need: CareSceneAction = signals?.currentNeed(invitationStatus) ?: return null
        if (!canPlayInRoom() || visibility != VISIBLE || deviceRest.shouldRest(preferences.restSchedule)) return null
        return need
    }

    internal fun currentSignal(): CareSceneAction? {
        val cue = signals ?: return null
        if (cue.isNeed) return currentNeed()
        if (cue.action == null || cue.need(invitationStatus) != null || visibility != VISIBLE) return null
        return pendingInvitation()?.action?.takeIf { it == cue.action }
    }

    private fun acceptSignal(expected: CareSceneAction): Boolean {
        val accept = onSignalAccepted ?: return false
        if (expected != currentSignal()) return false
        clearInvitation(acknowledge = true)
        accept(expected)
        return true
    }

    internal fun pendingInvitation(): Invitation? {
        if (!canPlayInRoom() || deviceRest.shouldRest(preferences.restSchedule)) return null
        return initiative?.current(invitationStatus)
    }

    internal fun clearInvitation(acknowledge: Boolean = false) {
        encounter.cancel()
        if (reactions?.active == ContextCue.SPECIAL) reactions?.interrupt()
        cancelDiscovery()
        signals?.clear()
        routine?.interrupt()
        if (memory?.active != null) onMemory?.invoke(null)
        memory?.dismiss()
        val controller = initiative ?: return
        val wasActive = controller.active != null
        if (controller.story != null) clearStoryVisuals()
        if (acknowledge) controller.acknowledge() else controller.reset()
        if (wasActive) onInvitation?.invoke(null)
    }

    private fun advanceInvitation(delta: Float, gestures: HomeExpressions) {
        val controller = initiative ?: return
        if (onInvitation == null) return
        if (isPaused || isEditing || isTravelling || !showPet || restPreview || loadingPet || !isPetLoaded ||
            requestedToy != null ||
            (isAttachedToWindow && (!hasWindowFocus() || !roomIsVisible() || visibleArea.top > 0))) {
            if (isAttachedToWindow && !hasWindowFocus() && !isEditing && !isTravelling) controller.handOff()
            clearInvitation()
            return
        }
        val visit = memory?.takeIf { it.pet == pet }
        val status = invitationStatus
        if (status == null && visit?.active?.special != null) {
            clearInvitation()
            return
        }
        if (visit != null && status != null) {
            val wasActive = visit.active != null
            val quiet = !controller.canInvite(status) || isUnwell || energy <= 25 || signals?.need(status) != null
            val greetingReady: Boolean = gestures.canInvite(motion) && routine?.blocksAmbient != true &&
                !controller.presenting && reactions?.canRespond != false && !stroking
            val cue = visit.advanceGreeting(delta, status, greetingReady || quiet, quiet, currentStage)
            if (cue != null) {
                if (!quiet) {
                    if (cue.usesWelcome) reactions?.unlocked(elapsedRealtime())
                    else gestures.request(cue.moment)
                }
                onMemory?.invoke(cue)
            }
            if (visit.active != null) {
                signals?.clear()
                return
            }
            if (wasActive) {
                if (reactions?.active == ContextCue.SPECIAL) reactions?.interrupt()
                onMemory?.invoke(null)
            }
        }
        if (energy <= 25 || isUnwell) {
            clearInvitation()
            return
        }
        val previous = controller.active
        val ready: Boolean = gestures.canInvite(motion) && routine?.blocksAmbient != true && reactions?.canRespond != false &&
            !stroking && visibility == VISIBLE && visit?.greetingDue != true
        val needsCare: Boolean = signals?.need(status) != null
        val hadStory = controller.story != null
        val toy = if (hadStory) storyToy else if (ready && pet != PetType.LUMI && routine != null)
            placements.firstOrNull { it.decorationId == "yarn" && hasDedicatedGame(it) } ?: placements.firstOrNull(::hasDedicatedGame)
        else null
        if (needsCare) controller.reset() else controller.advance(delta, status, home, ready, visit,
            surface = if (routine != null) CareSceneOrigin.ROOM else null,
            storyAvailable = pet == PetType.LUMI || toy != null)
        if (hadStory && controller.story == null) clearStoryVisuals()
        if (controller.story != null) storyToy = toy
        if (controller.gameTimedOut) reactions?.unansweredGame(elapsedRealtime())
        visit?.active?.special?.let { special ->
            signals?.clear()
            reactions?.let { gestures.requestContext(it.celebrate(special)) }
            onMemory?.invoke(visit.active)
            return
        }
        if (signals?.advance(delta, status, ready, controller.active) == true) {
            val label: Int = requireNotNull(signals?.action).signalLabel()
            announceForAccessibility(context.getString(R.string.invite_suggestion, context.getString(label)))
        }
        if (previous != controller.active) {
            if (controller.visitingCorner) {
                val corner = preferences.gingerCorner(desktop = false)
                controller.beginCornerVisit(corner.exploring)
                corner.position?.takeIf { abs((motion.x - 140f) / 720f - it) > .08f }?.let(motion::visitSpot)
                return
            }
            controller.active?.let {
                if (!controller.resumedStory) signals?.invite(it)
                if (it == Invitation.CUDDLE) gestures.request(it.moment)
            }
            onInvitation?.invoke(controller.active)
        }
        controller.gamePose(currentStage, personality, ready)?.let(gestures::requestContext)
    }
    private val absence: CompanionAbsence = CompanionAbsence()
    internal var elapsedRealtime: () -> Long = SystemClock::elapsedRealtime
    private var returningPet: PetType? = null
    internal val expressionClip: String? get() = expressions?.clip

    internal fun onUserPresent(): Unit {
        expediteQuietFrame()
        if (showPet && !isEditing && !isTravelling && !restPreview && !isMotionReduced &&
            returningPet == null && memory?.hasLongAbsence() != true) reactions?.unlocked(elapsedRealtime())
    }

    private fun advanceContext(delta: Float, gestures: HomeExpressions): Unit {
        val actor: ContextReactions = reactions ?: return
        if (!canPlayInRoom() || motion.activity == CompanionActivity.REST || motion.activity == CompanionActivity.WAKE ||
            motion.activity == CompanionActivity.APPROACH_BED || requestedToy != null ||
            (isAttachedToWindow && !roomIsVisible())) {
            actor.leave()
            return
        }
        if (isAttachedToWindow && !hasWindowFocus()) return
        val welcoming = actor.welcoming && memory?.active?.usesWelcome == true
        val free: Boolean = gestures.canInvite(motion) && initiative?.presenting != true &&
            (memory?.greetingDue != true || welcoming) && routine?.busy != true
        val pose: ContextPose = actor.advance(delta, elapsedRealtime(), reviewHour ?: hour, free, energy, bond,
            personality, reviewSeed == null && routine?.blocksAmbient != true &&
                (invitationStatus?.let { initiative?.canInvite(it) } != false))
            ?: responses?.advance(CareSceneOrigin.ROOM, free && !welcoming && visibility == VISIBLE &&
                invitationStatus?.petId == pet.name.lowercase() && (!isAttachedToWindow || visibleArea.top == 0), actor)
            ?: return
        if (pose == ContextPose.INVITE || pose == ContextPose.YAWN ||
            pose == ContextPose.BLINK && actor.active == ContextCue.WELCOME) {
            actor.destination((motion.x - 140f) / 720f, preferences.favoriteSpot(pet, false))?.let {
                motion.visitSpot(it)
            }
        }
        gestures.requestContext(pose)
    }

    internal fun onCareCompleted(petId: String, action: CareSceneAction): Unit {
        if (petId != pet.name.lowercase() || isTravelling || isEditing || restPreview || !showPet) return
        expediteQuietFrame()
        if (objectPlay != null || furniture != null || signatureVisit != null || treeVisit != null) stopToyPlay()
        if (motion.activity == CompanionActivity.EXPLORE) motion.settleWithoutMovement(false)
        if (routine != null) preferences.rememberSpot(pet, false, (motion.x - 140f) / 720f)
        if (action == CareSceneAction.PET) accent(CosmeticEffect.Trigger.STROKE, motion.isFacingLeft)
        if (pet == PetType.GINGER && action == CareSceneAction.PET)
            preferences.confirmGingerCorner(false, (motion.x - 140f) / 720f)
        clearInvitation(acknowledge = true)
        returningPet = null
        expressions?.cancel()
        reactions?.interrupt()
        if (canPlayInRoom()) {
            instinct?.reply?.offer(action, elapsedRealtime())
            when (action) {
                CareSceneAction.PET -> reactions?.stroke(elapsedRealtime(), false)
                CareSceneAction.PLAY -> reactions?.afterPlay(elapsedRealtime(), true)
                else -> reactions?.leave()
            }
        }
        BondMoment.afterCare(action)?.let { expressions?.request(it) }
    }
    var onWebHuntRequested: ((Int) -> Unit)? = null
    var onWebMealReady: (() -> Unit)? = null
    fun huntFly(index: Int = -1): Boolean {
        if (pet != PetType.TELA || isEditing || isTravelling || !showPet || isPaused) return false
        val selected: Int = if (index < 0) web.flies.indices.firstOrNull(web::isFlyVisible) ?: return false else index
        val started: Boolean = web.hunt(selected)
        if (started) {
            encounter.cancel()
            stopToyPlay()
            expediteQuietFrame()
            invalidate()
            schedule()
        }
        return started
    }
    fun cancelWebHunt(): Unit { web.cancelHunt(); invalidate() }
    fun finishWebMeal(success: Boolean): Unit { web.finishMeal(success); invalidate() }

    private fun canPlayInRoom(): Boolean = signatureVisit == null && roomReady()

    private fun roomReady(): Boolean = roomBlock() == null

    private fun roomBlock(): FurnitureBlock? = when {
        isEditing -> FurnitureBlock.EDITING
        isTravelling -> FurnitureBlock.AWAY
        loadingPet || !isPetLoaded || !showPet || restPreview || isPaused -> FurnitureBlock.LOADING
        isMotionReduced -> FurnitureBlock.REDUCED
        isUnwell -> when (invitationStatus?.takeIf { it.petId.equals(pet.name, true) }?.condition) {
            PetCondition.HIBERNATING -> FurnitureBlock.HIBERNATING
            PetCondition.RECOVERING -> FurnitureBlock.RECOVERING
            PetCondition.SICK -> FurnitureBlock.SICK
            else -> FurnitureBlock.LOADING
        }
        energy <= 25 -> FurnitureBlock.ENERGY
        treeVisit != null -> FurnitureBlock.VISITING
        else -> null
    }

    private fun hasDedicatedGame(toy: HomeDecorationEntity): Boolean {
        val decorationId = toy.decorationId
        val supported: Boolean = when (pet) {
            PetType.CORGI -> decorationId == "ball" && locomotion?.canChaseBall == true
            PetType.GINGER -> decorationId == "ball" || decorationId == "yarn"
            PetType.LUMI -> decorationId == "ball" || decorationId == "star_toy"
            else -> false
        }
        return supported && toy.petId == pet.name.lowercase() && art3d?.decorationBitmap(decorationId) != null
    }

    private fun supportsToy(toy: HomeDecorationEntity): Boolean =
        toy.petId == pet.name.lowercase() && HomeGrid.isValid(toy.column, toy.row) &&
            DecorationCatalog.find(toy.decorationId)?.let {
                it.use.roomPlay && (if (it.balanceToy != null) pet == PetType.CORGI
                    else art3d?.decorationBitmap(toy.decorationId) != null)
            } == true

    /** A room game never grants care or changes the care favorite. */
    internal fun playWithToy(decorationId: String): Boolean {
        val toy = placements.firstOrNull { it.decorationId == decorationId && supportsToy(it) } ?: return false
        cancelAutonomousSignature()
        if (!canPlayInRoom()) return false
        if (!hasDedicatedGame(toy) && (motion.activity == CompanionActivity.REST ||
                motion.activity == CompanionActivity.WAKE || motion.activity == CompanionActivity.APPROACH_BED ||
                web.isHunting || web.isEating || yukiHeat.active ||
                reviewSeed == null && deviceRest.shouldRest(preferences.restSchedule))) return false
        if (toy == objectPlay?.item || toy == settlingToy?.item || toy == instinct?.wheelPlay?.item) return true
        val answered: Boolean = pendingInvitation() == Invitation.GAME
        val released = if (toy == storyToy && !storyBounds.isEmpty) RectF(storyBounds) else null
        // Un juego autónomo o pedido sin invitación pendiente no confirma la anterior.
        clearInvitation(acknowledge = answered)
        if (toy == ballSlot) { ballPlay?.tapBall(); return true }
        if (toy == yarnPlayToy) { yarnPlay?.tapBall(); return true }
        if (toy == requestedToy) return true
        stopToyPlay()
        expressions?.cancel()
        requestedToy = toy
        if (released != null) {
            val slot = objectBounds(toy)
            returnOffset.set(released.centerX() - slot.centerX(), released.centerY() - slot.centerY())
            returnStarted = activeTime
        }
        acceptedToy = answered
        toyChoice.defer()
        if (hasDedicatedGame(toy)) motion.approachToy()
        else {
            val balance = DecorationCatalog.find(toy.decorationId)?.balanceToy?.let { kind ->
                cancelDiscovery()
                val route = ToyRoute.forCorgi(kind, toy, placements, currentStage, ToyPoint(motion.x, motion.y), signatureSpot)
                if (route == null) onToyObstructed?.invoke()
                BalancePlay(kind, route, motion.x > HomeGrid.centerX(toy.column))
            }
            objectPlay = RoomObjectPlay(toy, pet, currentStage, balance).also {
                it.approach(motion, placements, CompanionRestPreview.HOME_ACTOR_SIZE * PetArtworkScale.speciesSize(pet, currentStage))
            }
        }
        expediteQuietFrame()
        invalidate(); schedule()
        return true
    }

    private fun autonomousGame(item: HomeDecorationEntity): Boolean =
        DecorationCatalog.find(item.decorationId)?.let { it.use.roomPlay && it.balanceToy == null } == true

    private fun activeToy(): HomeDecorationEntity? =
        requestedToy
            ?: (if (routine?.current == RoutineStep.PLAY) placements.firstOrNull { hasDedicatedGame(it) } else null)
            ?: placements.firstOrNull { it.decorationId == home?.favoriteObject && autonomousGame(it) }
            ?: placements.firstOrNull(::autonomousGame)

    private fun canVisit(): Boolean = visitBlock() == null

    internal fun visitBlock(): FurnitureBlock? = roomBlock() ?: when {
        energy < VISIT_ENERGY -> FurnitureBlock.ENERGY
        signatureVisit != null || furniture != null -> FurnitureBlock.VISITING
        web.isEating -> FurnitureBlock.EATING
        yukiHeat.active -> FurnitureBlock.COOLING
        web.isHunting || requestedToy != null || yarnPlay != null || ballPlay != null ||
            motion.activity == CompanionActivity.PLAY -> FurnitureBlock.PLAYING
        motion.activity == CompanionActivity.WAKE -> FurnitureBlock.WAKING
        reviewSeed == null && deviceRest.shouldRest(preferences.restSchedule) -> FurnitureBlock.BEDTIME
        motion.activity == CompanionActivity.REST || motion.activity == CompanionActivity.APPROACH_BED ->
            FurnitureBlock.SLEEPING
        else -> null
    }

    private fun rejectVisit(reason: FurnitureBlock, invited: Boolean): Boolean {
        if (invited) onVisitBlocked?.invoke(reason)
        return false
    }

    internal fun visitFurniture(item: HomeDecorationEntity, invited: Boolean = true): Boolean {
        if (item !in placements || !FurnitureVisit.accepts(item, pet)) return rejectVisit(FurnitureBlock.UNAVAILABLE, invited)
        if (invited) cancelAutonomousSignature()
        visitBlock()?.let { return rejectVisit(it, invited) }
        clearInvitation(acknowledge = invited)
        expressions?.cancel()
        reactions?.interrupt()
        instinct?.cancel()
        inspected = null
        furniture = FurnitureVisit(item, pet, currentStage, invited, recallFurniture(item.decorationId)).also { it.start(motion, placements) }
        furnitureDelay = if (currentStage == PetStage.BABY) 68f else 84f
        expediteQuietFrame()
        invalidate()
        schedule()
        return true
    }

    private fun cancelFurniture(): Unit {
        if (furniture == null) return
        furniture = null
        motion.settleWithoutMovement(false)
    }

    private fun advanceFurniture(seconds: Float): Boolean {
        val visit = furniture
        if (visit == null) {
            if (reviewSeed != null || onInvitation == null || home == null || invitationStatus == null ||
                !canPlayInRoom() || requestedToy != null || motion.activity == CompanionActivity.REST) return false
            furnitureDelay -= seconds
            if (furnitureDelay > 0f || encounter.active || !settledForVisit() || !canNoticeHabitat() || !canVisit()) return false
            furnitureDelay = 40f
            val ids = placements.filter { FurnitureVisit.accepts(it, pet) }.map { it.decorationId }
            val favorite = preferences.preferredFurniture(pet, ids, signatureClock())
            val choice = FurnitureVisit.choose(placements, pet, favorite, lastFurniture, energy)
            return choice != null && visitFurniture(choice, invited = false)
        }
        if (!canPlayInRoom() || energy < VISIT_ENERGY || visit.item !in placements ||
            reviewSeed == null && deviceRest.shouldRest(preferences.restSchedule) ||
            !visit.invited && invitationStatus?.let { !InstinctExpression.eligible(pet, it) } == true) {
            cancelFurniture()
            return false
        }
        visit.advance(seconds, motion, web, profile.tempo * traits.tempo,
            CompanionRestPreview.HOME_ACTOR_SIZE * PetArtworkScale.speciesSize(pet, currentStage))
        if (visit.phase == FurnitureVisit.Phase.DONE) {
            lastFurniture = if (visit.invited) null else visit.item.decorationId
            if (visit.invited) {
                preferences.rememberFurniture(pet, visit.item.decorationId)
                rememberVisit(visit.item.decorationId)
            }
            furniture = null
        }
        return true
    }

    private fun liveSignatureRoom(): Boolean = reviewSeed == null && onInvitation != null &&
        isAttachedToWindow && !isDrawingPostcard && home?.petId.equals(pet.name, ignoreCase = true)

    private fun recallFurniture(id: String): FurnitureMemory = if (liveSignatureRoom()) {
        preferences.furnitureMemory(pet, id, signatureClock())
    } else FurnitureMemory()

    private fun rememberVisit(id: String): Unit {
        if (!liveSignatureRoom()) return
        val now = signatureClock()
        val mood = invitationStatus?.takeIf { it.petId.equals(pet.name, ignoreCase = true) }?.mood
        preferences.completeVisit(pet, id, currentStage, mood, now)
        if (id == FurnitureMemory.SIGNATURE) preferences.rememberSignature(pet, now)
    }

    private val autonomousSignature: Boolean
        get() = signatureVisit?.rhythm != null || treeVisit?.rhythm != null

    private fun cancelAutonomousSignature(): Unit {
        if (!autonomousSignature) return
        cancelSignature()
        treeVisit = null
    }

    private fun considerSignature(): Boolean {
        if (!signatureChoice.ready || signatureVisit != null || treeVisit != null || furniture != null ||
            encounter.active || !liveSignatureRoom() || !settledForVisit() || !canNoticeHabitat() || !canVisit()) return false
        val status = invitationStatus ?: return false
        if (!signatureChoice.eligible(status, energy)) return false
        val context = preferences.signatureContext(pet, personality, signatureClock())
        val rhythm = signatureChoice.consider(status, energy, context) ?: return false
        return startSignature(rhythm)
    }

    internal fun useSignature(): Boolean = startSignature(null)

    private fun startSignature(rhythm: SignatureRhythm?): Boolean {
        val tree = pet == PetType.GINGER
        visitBlock()?.let { return rejectVisit(it, rhythm == null) }
        if ((if (tree) art3d?.catTree else art3d?.signature) == null) {
            return rejectVisit(FurnitureBlock.UNAVAILABLE, rhythm == null)
        }
        if (rhythm == null) {
            clearInvitation(acknowledge = true)
            expressions?.cancel()
            reactions?.interrupt()
            instinct?.cancel()
        }
        inspected = null
        val memory = recallFurniture(FurnitureMemory.SIGNATURE)
        if (tree) startTree(rhythm, memory)
        else signatureVisit = SignatureVisit(pet, currentStage, signatureSpot, rhythm, memory, sailor = locomotion?.sailor == true,
            illusionist = locomotion?.illusionist == true, lumiReach = locomotion?.lumiReach(),
            mokiReach = locomotion?.mokiReach(currentStage), angelReach = locomotion?.angelReach(currentStage),
            impReach = locomotion?.impReach(currentStage), aviator = pet == PetType.YUKI && locomotion?.outfitSheet != null,
            mentaFit = locomotion?.mentaFit(currentStage), loomOutfit = atlasOutfit,
            firefighter = locomotion?.firefighter)
            .also { it.start(motion, web) }
        signatureChoice.defer()
        if (liveSignatureRoom()) preferences.markSignatureStarted(pet, signatureClock())
        expediteQuietFrame()
        invalidate()
        schedule()
        return true
    }

    private fun finishSignature(rhythm: SignatureRhythm?): Unit {
        if (rhythm == null) rememberVisit(FurnitureMemory.SIGNATURE)
        // Allow an ordinary pause before any other piece of furniture or toy gets a turn.
        furnitureDelay = maxOf(furnitureDelay, 12f)
        toyChoice.restAfterVisit()
    }

    private fun cancelSignature(): Unit {
        if (signatureVisit == null) return
        signatureVisit = null
        if (pet != PetType.TELA) motion.settleWithoutMovement(false)
    }

    private fun advanceSignature(delta: Float): Boolean {
        val visit: SignatureVisit = signatureVisit ?: return false
        if (!roomReady() || energy < VISIT_ENERGY || web.isHunting || web.isEating ||
            reviewSeed == null && deviceRest.shouldRest(preferences.restSchedule)) {
            cancelSignature()
            return false
        }
        visit.advance(delta, motion, web, profile.tempo * traits.tempo,
            CompanionRestPreview.HOME_ACTOR_SIZE * PetArtworkScale.speciesSize(pet, currentStage))
        if (visit.phase == SignatureVisit.Phase.DONE) {
            finishSignature(visit.rhythm)
            signatureVisit = null
        }
        return true
    }

    fun exploreTree(): Unit {
        if (pet == PetType.GINGER) useSignature()
    }

    private fun startTree(rhythm: SignatureRhythm?, memory: FurnitureMemory): Unit {
        val nearby = placements.filter { it.row == 2 }
        val takeoff = listOf(380f, 424f, 465f, 510f).maxByOrNull { candidate ->
            val gap = nearby.minOfOrNull { abs(HomeGrid.centerX(it.column) - candidate) } ?: 160f
            minOf(gap, 160f) - (candidate - GingerCatTree.TAKEOFF_X) * .18f
        } ?: GingerCatTree.TAKEOFF_X
        treeVisit = GingerTreeVisit(motion.x, motion.y, currentStage, takeoff, rhythm, memory)
    }
    private var motion: CompanionMotion = CompanionMotion()
    internal var reviewSeed: Int? = null
    internal var reviewHour: Int? = null
        set(value) {
            field = value
            updateLight()
        }
    private fun updateLight() {
        val fixedHour = reviewHour
        light = when {
            effectiveEnvironment == HomeEnvironment.NIGHT -> HomeLight.moonlit
            fixedHour != null -> HomeLight.at(fixedHour, 0)
            else -> HomeLight.at(roomClock.hour, roomClock.minute)
        }
        refreshNightLayer()
        invalidate()
    }
    internal var previewTimeScale: Float = 1f
    internal var previewReducedMotion: Boolean = false
    private var restPreview: Boolean = false
    /** True while this scene is showing the companion-only onboarding rest preview. */
    val isRestPreviewMode: Boolean get() = restPreview
    /** True once the rest preview has actually reached the official REST state. */
    val isRestingPreview: Boolean get() = restPreview && motion.activity == CompanionActivity.REST
    // A single traversal checks visibility for memory, invitations, reactions and routines.
    // Outside that traversal (including touch events) always query the current hierarchy.
    private var frameVisible: Boolean? = null
    private var frameReduced: Boolean? = null
    private fun roomIsVisible(): Boolean = frameVisible ?: getLocalVisibleRect(visibleArea).also {
        if (frameReduced != null) frameVisible = it
    }
    private fun reducedMotion(): Boolean = previewReducedMotion || preferences.reducedMotion || !ValueAnimator.areAnimatorsEnabled()
    private val isMotionReduced: Boolean get() = frameReduced ?: reducedMotion()

    private inline fun withFrameInputs(block: () -> Unit) {
        if (frameReduced != null) return block()
        frameReduced = reducedMotion()
        try {
            block()
        } finally {
            frameReduced = null
            frameVisible = null
        }
    }
    private var describedDream: Boolean? = null
    private var lastFrame: Long = 0L
    private var isPaused: Boolean = false
    private var roomTouchActive: Boolean = false
    private val roomInvitation: RoomInvitation? get() = signatureVisit ?: visiblePlay?.pinwheel
    private var pressedInvitation: RoomInvitation? = null
    internal var pickup: CorgiPickup? = null
        private set
    private var canLift: Boolean = false
    private val liftDog: Runnable = Runnable { startPickup(SystemClock.uptimeMillis()) }

    private fun canPickUpDog(): Boolean = pet == PetType.CORGI && canPlayInRoom() &&
        furniture == null && objectPlay == null && requestedToy == null && ballPlay == null &&
        (motion.activity == CompanionActivity.OBSERVE || motion.activity == CompanionActivity.GREET ||
            motion.activity == CompanionActivity.EXPLORE) && !motion.isTurning &&
        !deviceRest.shouldRest(preferences.restSchedule)

    private fun startPickup(time: Long) {
        if (!roomTouchActive || !canLift || didMove || !canPickUpDog()) return
        accents.motion.reset()
        canLift = false
        stroking = false
        didMove = true
        parent?.requestDisallowInterceptTouchEvent(true)
        expressions?.cancel()
        reactions?.leave()
        clearInvitation()
        motion.finishExcursion(motion.isFacingLeft)
        pickup = CorgiPickup(currentStage, actor.width(), motion).also { it.start(downX, downY, time) }
        performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
        expediteQuietFrame()
        invalidate()
    }

    private fun finishPickup() {
        val dog: CorgiPickup = pickup ?: return
        motion.finishExcursion(motion.isFacingLeft, dog.x, dog.ground)
        pickup = null
    }

    private fun cancelRoomTouch() {
        strokeAccepted = false
        removeCallbacks(liftDog)
        canLift = false
        finishPickup()
        roomTouchActive = false
        pressedInvitation = null
        pressedStory = null
        pressedStar = null
        pressedSignal = null
        pressedBall = null
        stroking = false
        dragged = null
        parent?.requestDisallowInterceptTouchEvent(false)
    }

    private val frameClock = DisplayFrameClock(::onDisplayFrame)
    internal val frameScheduled get() = frameClock.queued

    private fun onDisplayFrame(frameNanos: Long): Unit = withFrameInputs {
        if (isPaused || !isAttachedToWindow || windowVisibility != VISIBLE || !isShown) {
            lastFrame = 0
            return
        }
        val now = frameNanos / 1_000_000L
        val minute: Long = System.currentTimeMillis() / 60_000
        if (minute != lastMinute) {
            roomClock = LocalTime.now()
            lastMinute = minute
            updateLight()
        }
        val delta: Long = if (lastFrame > 0) (now - lastFrame).coerceAtMost(100) else 0
        if (showPet && !isEditing && !isTravelling) advanceScene((delta * previewTimeScale.coerceIn(.1f, 1f)).toLong())
        lastFrame = now
        val dreaming: Boolean = treeVisit == null && motion.activity == CompanionActivity.REST && !isTravelling && !isEditing && showPet &&
            (isMotionReduced || motion.elapsed >= 1.4f)
        if (isClickable && describedDream != dreaming) {
            describedDream = dreaming
            contentDescription = context.getString(if (dreaming) R.string.home_scene_dreaming else R.string.home_scene_description,
                context.getString(pet.displayNameResId))
        }
        invalidate(); schedule()
    }

    init {
        isClickable = true
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        contentDescription = context.getString(R.string.home_scene_description, context.getString(pet.displayNameResId))
        Other3dArtwork.preloadDreams(context)
    }

    /** Advances only visible scene time; also used by deterministic Android render reviews. */
    /** Selects a path for frame review without waiting for a random autonomous choice. */
    internal fun requestMotionReview(intent: CompanionIntent): Unit = motion.beginIntent(intent)

    /**
     * Switches the scene into a transparent, companion-only official REST preview
     * for the onboarding carousel. Call before [loadPet]; the pet stays asleep/resting
     * in place (no wandering, play or props), using exactly the same rest frames,
     * transitions and dream bubbles as Home. The carousel owns the soft shadow, so
     * this mode skips the scene shadow to avoid drawing it twice.
     */
    fun enterRestPreview() {
        restPreview = true
        isClickable = false
        isFocusable = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        home = null
        placements = emptyList()
        treasure = null
        isEditing = false
        isTravelling = false
        showPet = true
        energy = 0
        invalidate()
    }

    private fun releaseSceneArt() {
        decorJob?.cancel()
        decorJob = null
        val oldRoom = art3d
        val oldWalk = locomotion
        art3d = null
        if (roomWall != null) {
            roomWall = null
            updateLight()
        }
        locomotion = null
        motionUse?.close()
        motionUse = null
        clearNightLayer()
        oldRoom?.releaseRoomImages()
        oldWalk?.releasePrivateRest()
    }

    /** Drops the loaded locomotion bitmaps when the onboarding page is recycled. */
    fun releaseRestPreview() {
        if (!restPreview) return
        releasePet()
    }

    /**
     * Drops the pet atlas when Home goes to the background so bitmaps are not
     * retained in background/cached states. The caller reloads with [loadPet]
     * when Home is visible again.
     */
    fun releasePet() {
        accents.motion.reset()
        cancelRoomTouch()
        endVisit()
        clearInvitation()
        routine = null
        initiative = null
        stopToyPlay()
        settlingToy = null
        instinct = null
        loadGeneration++
        releaseSceneArt()
        treeVisit = null
        web = TelaHomeWeb()
        yukiHeat = YukiHomeHeat()
        nextTemperatureRead = 0L
        expressions = null
        signals = null
        responses = null
        signalPainter = null
        cancelTick()
        invalidate()
    }

    internal val renderedActorSize: Float get() = actor.width()
    internal val identityFrame get() = locomotion?.identityFrame
    internal val illusionSheet: Bitmap? get() = locomotion?.illusionSheet
    internal val isPetLoaded: Boolean get() = locomotion != null
    internal val wearingFirefighter: Boolean get() = locomotion?.firefighter != null
    internal val explorerPortrait: Bitmap? get() = locomotion?.explorer?.portrait
    private var lookRequest: Int = 0

    internal val coquetteArt: com.pixelpals.app.core.visuals.CoquetteArt? get() = locomotion?.coquette
    internal val astralArt: com.pixelpals.app.core.visuals.AstralArt? get() = locomotion?.astral
    internal val ninjaArt: com.pixelpals.app.core.visuals.NinjaArt? get() = locomotion?.ninja
    internal val atlasOutfit get() = locomotion?.atlasOutfit
    internal val ghostLook get() = locomotion?.ghostOutfit?.look
    internal val duckLook get() = locomotion?.duckOutfit?.look
    internal val gardenerArt: com.pixelpals.app.core.visuals.GardenerArt? get() = locomotion?.gardener

    /** Publish the new bank between frames, leaving the old one live until the replacement is ready. */
    private suspend fun switchArt(
        species: PetType, enabled: Boolean, canApply: () -> Boolean,
        equipped: (HomeLocomotion) -> Boolean,
        load: suspend (PetStage, MotionSheetCache.Use) -> HomeLocomotion,
    ): Boolean {
        if (pet != species || loadingPet || !isPetLoaded) return false
        val request = ++lookRequest
        val generation = loadGeneration
        val stage = currentStage
        val use = MotionSheetCache.Use()
        try {
            val next = load(stage, use)
            if (generation != loadGeneration || request != lookRequest || loadingPet || !isPetLoaded ||
                pet != species || currentStage != stage || !canApply() || equipped(next) != enabled) return false
            if (species != PetType.CORGI) motion.retimeTurn(next.turnDurationSeconds, next.turnCommitSeconds)
            val previous = motionUse
            locomotion?.releasePrivateRest()
            locomotion = next
            motionUse = use
            previous?.close()
            invalidate()
            return true
        } finally {
            if (motionUse !== use) use.close()
        }
    }

    internal suspend fun switchExplorer(enabled: Boolean, canApply: () -> Boolean): Boolean =
        switchArt(PetType.CORGI, enabled, canApply, { it.explorer != null }) { stage, use ->
            HomeLocomotion.load(context, pet, stage, explorerEnabled = enabled, motionUse = use)
        }

    internal suspend fun switchCoquette(enabled: Boolean, canApply: () -> Boolean): Boolean =
        switchArt(PetType.GINGER, enabled, canApply, { it.coquette != null }) { stage, use ->
            HomeLocomotion.load(context, pet, stage, coquetteEnabled = enabled, motionUse = use)
        }

    internal suspend fun switchAstral(enabled: Boolean, canApply: () -> Boolean): Boolean =
        switchArt(PetType.LUMI, enabled, canApply, { it.astral != null }) { stage, use ->
            HomeLocomotion.load(context, pet, stage, astralEnabled = enabled, motionUse = use)
        }

    internal suspend fun switchNinja(enabled: Boolean, canApply: () -> Boolean): Boolean =
        switchArt(PetType.MOKI, enabled, canApply, { it.ninja != null }) { stage, use ->
            HomeLocomotion.load(context, pet, stage, ninjaEnabled = enabled, motionUse = use)
        }

    internal suspend fun switchGardener(enabled: Boolean, canApply: () -> Boolean): Boolean =
        switchArt(PetType.TARO, enabled, canApply, { it.gardener != null }) { stage, use ->
            HomeLocomotion.load(context, pet, stage, gardenerEnabled = enabled, motionUse = use)
        }

    /** Hides stale vector/old art while a pet scene is loading. */
    internal fun beginLoad(): Unit {
        accents.motion.reset()
        clearInvitation()
        loadingPet = true
        invalidate()
    }

    internal val activity: CompanionActivity get() = motion.activity
    internal val yarnPlayPhase: GingerYarnPlay.Phase? get() = yarnPlay?.phase

    internal fun advanceScene(delta: Long): Unit {
        val step: Long = if (restPreview) CompanionRestPreview.previewDeltaMs(delta) else delta
        val visibleRoom = !isPaused && !restPreview && isPetLoaded && !loadingPet && !isTravelling && showPet &&
            (!isAttachedToWindow || isShown && hasWindowFocus() && roomIsVisible() && visibleArea.top == 0)
        if (memory?.pet == pet && visibleRoom) memory?.visit(step / 1000f)
        activeTime += step.coerceIn(0, 100)
        settlingToy?.let { play ->
            val balance = play.balance
            if (!visibleRoom || isMotionReduced || isEditing || balance == null) settlingToy = null
            else {
                balance.settle(step * .001f)
                if (balance.done) settlingToy = null
            }
        }
        if (fittingItem != null) {
            if (!isMotionReduced) {
                if (pet == PetType.TELA) web.advance(step * .001f, inspectNode = sampleWebNode)
                else motion.advance(step * .001f, 500f, 500f, profile.tempo, bond)
            }
            return
        }
        pickup?.let { dog ->
            if (!canPickUpDog() || !dog.advance(step.coerceIn(0, 100) * .001f)) finishPickup()
            return
        }
        if (canLift && roomTouchActive) return
        if (!isPaused && !isEditing && !isTravelling && !restPreview && showPet && !isMotionReduced &&
            motion.activity != CompanionActivity.REST) {
            val seconds = step.coerceIn(0, 100) * .001f
            ambientSeconds += seconds
            if (reviewSeed == null && onInvitation != null) {
                encounter.elapse(seconds)
                if (requestedToy == null && signatureVisit == null && treeVisit == null) {
                    toyChoice.elapse(seconds)
                    if (visibleRoom && liveSignatureRoom() && visibleArea.bottom >= height * .9f &&
                        furniture == null && !isUnwell && !yukiHeat.active && signatureChoice.eligible(invitationStatus, energy)) {
                        signatureChoice.elapse(seconds)
                    }
                }
            }
        }
        if (requestedToy != null && (isMotionReduced || isUnwell || energy <= 25 ||
                autonomousToy && (energy < 45 || deviceRest.shouldRest(preferences.restSchedule)))) stopToyPlay()
        if (pet == PetType.LUMI) {
            if (!canPlayWithStar()) star = null
            if (isMotionReduced || isUnwell || energy <= 25 || starCaughtAt?.let { activeTime - it >= STAR_CATCH_MS } == true)
                starCaughtAt = null
        }
        if (restPreview) {
            // Keep the official REST state forever: low energy, no bed/toy, no wake
            // selection. advanceScheduledRest drives the same rest clock Home uses,
            // including Corgi sit-down and Ginger rest pack,
            // but at the gentle preview tempo (0.8x) so the entry reads clearly.
            motion.context = CompanionIntentContext(
                energy = 0,
                isUnwell = false,
                hasToy = false,
                hasBed = false,
                curiosity = 0f,
                playPreference = 0f,
                confidence = 0f,
            )
            motion.advanceScheduledRest(true, step / 1000f, tempo = profile.tempo * traits.tempo)
            return
        }
        if (pet == PetType.YUKI) {
            if (activeTime >= nextTemperatureRead) {
                val temperature: Float? = temperatureReader()
                yukiHeat.updateTemperature(temperature, thermalMemory.update(temperature))
                nextTemperatureRead = activeTime + 4_000L
            }
            val wasHot: Boolean = yukiHeat.active
            yukiHeat.advance(delta / 1000f, isMotionReduced)
            if (yukiHeat.active) {
                if (objectPlay != null || furniture != null || signatureVisit != null) stopToyPlay()
                encounter.cancel()
                instinct?.cancel()
                motion.settleWithoutMovement(false)
                return
            }
            if (wasHot) motion.settleWithoutMovement(false)
        }
        if (treeVisit != null && (isMotionReduced || energy < VISIT_ENERGY || isUnwell ||
                reviewSeed == null && deviceRest.shouldRest(preferences.restSchedule))) treeVisit = null
        if (autonomousSignature && (!liveSignatureRoom() || !signatureChoice.eligible(invitationStatus, energy))) {
            cancelAutonomousSignature()
        }
        if (advanceSignature(step / 1000f) || considerSignature()) return
        if (advanceFurniture(step / 1000f) || advanceObjectPlay(step / 1000f) || noticeHabitat(step / 1000f)) return
        if (pet == PetType.TELA) {
            val resting: Boolean = reviewSeed == null && deviceRest.shouldRest(preferences.restSchedule)
            val sleeping: Boolean = motion.advanceScheduledRest((resting || energy <= 25 || isUnwell) && !web.isHunting, delta / 1000f)
            val waking: Boolean = !sleeping && motion.advanceScheduledWake(delta / 1000f)
            val allowed = !sleeping && !waking && !web.isHunting && !web.isEating && canStartInstinct(resting)
            instinct?.answerIfReady(elapsedRealtime(), allowed, web.atRestingNode)
            val weaving = instinct?.advanceOnWeb(delta / 1000f,
                allowed, web, placements,
                minOf(energy, invitationStatus?.energy ?: 100)) == true
            // Freeze the route at a junction, but keep the fly respawn timers running.
            if (web.advance(delta / 1000f, isMotionReduced, sleeping || waking || weaving,
                    profile.tempo * traits.tempo, traits.initiative, instinct?.webDestination)) onWebMealReady?.invoke()
            return
        }
        treeVisit?.let { visit ->
            visit.advance(delta / 1000f)
            if (visit.phase == GingerTreeVisit.Phase.DONE) {
                motion.finishExcursion(visit.facingLeft)
                finishSignature(visit.rhythm)
                treeVisit = null
            }
            return
        }
        val bedtime = reviewSeed == null && (requestedToy == null || acceptedToy) &&
            deviceRest.shouldRest(preferences.restSchedule)
        if (bedtime && acceptedToy) stopToyPlay()
        instinct?.let { action ->
            val allowed = canStartInstinct(bedtime)
            action.answerIfReady(elapsedRealtime(), allowed, stopped = true)
            val availableEnergy: Int = minOf(energy, invitationStatus?.energy ?: 100)
            if (action.advance(step / 1000f, allowed, placements, profile.tempo * traits.tempo, availableEnergy)) {
                if (action.wheelTurn != 0f) {
                    val id = action.wheel?.decorationId ?: "pinwheel"
                    toyAngles[id] = ((toyAngles[id] ?: 0f) + action.wheelTurn) % 360f
                }
                return
            }
        }
        yarnPlay?.let { play ->
            if (bedtime || isMotionReduced || isUnwell || energy <= 25 || isTravelling || !showPet) finishYarnPlay()
            else {
                play.advance(delta / 1000f)
                if (play.phase == GingerYarnPlay.Phase.DONE) {
                    rememberToyPlay()
                    finishYarnPlay()
                    if (routine?.current != RoutineStep.PLAY) reactions?.afterPlay(elapsedRealtime(), false)
                }
                return
            }
        }
        val toy = activeToy()
        val bed = placedBed
        if (toy != null && !isMotionReduced && !isEditing && motion.activity == CompanionActivity.PLAY &&
            !motion.isTurning && !motion.isApproaching && !motion.isPreparing &&
            (toy.decorationId == "pinwheel" || (toy.decorationId == "ball" && pet == com.pixelpals.app.core.domain.PetType.TARO))) {
            toyAngles[toy.decorationId] = ((toyAngles[toy.decorationId] ?: 0f) + delta.coerceIn(0, 100) * .09f) % 360f
        }
        ballPlay?.let { play ->
            if (bedtime || isMotionReduced || isUnwell || energy <= 25 || toy != ballSlot) {
                finishBallPlay()
            } else {
                play.advance(delta / 1000f)
                if (play.isDone) {
                    rememberToyPlay()
                    finishBallPlay()
                    if (routine?.current != RoutineStep.PLAY) reactions?.afterPlay(elapsedRealtime(), false)
                }
                return
            }
        }
        if (reviewSeed == null && motion.advanceScheduledRest(
                bedtime, delta / 1000f,
                bed?.takeUnless { isMotionReduced }?.let { objectBounds(it).centerX() },
                bed?.let { objectBounds(it).bottom - 30f } ?: 650f,
                profile.tempo * traits.tempo * traits.initiative)) {
            reactions?.leave()
            clearInvitation()
            returningPet = null
            expressions?.cancel()
            return
        }
        if (isMotionReduced) {
            reactions?.leave()
            clearInvitation()
            returningPet = null
            expressions?.cancel()
            motion.settleWithoutMovement(energy <= 25 || isUnwell, reduced = true)
            return
        }
        expressions?.let { gestures ->
            if (returningPet == pet) {
                reactions?.leave()
                val greeting = personality.returnGesture(CompanionBond.habit(pet, home, bond), energy)
                if (greeting == BondMoment.RETURN && invitationStatus != null && reactions != null)
                    reactions?.unlocked(elapsedRealtime())
                else gestures.request(greeting)
                returningPet = null
            }
            advanceInvitation(delta / 1000f, gestures)
            if (signals?.isNeed == true) return
            advanceContext(delta / 1000f, gestures)
            advanceRoutine(delta / 1000f, gestures)
            if (energy <= 25 || isUnwell || isTravelling || isEditing || !showPet) gestures.cancel()
            else if (gestures.advance(delta / 1000f, motion, bond, home, personality, energy,
                    allowAmbient = routine?.blocksAmbient != true && initiative?.presenting != true &&
                        reactions?.active == null) || initiative?.presenting == true &&
                    (initiative?.visitingCorner != true || gestures.canInvite(motion)) ||
                memory?.active?.special != null ||
                (reactions?.awaitingFollowUp == true && gestures.canInvite(motion)) ||
                (routine?.busy == true && gestures.canInvite(motion))) return
        }
        val toyCenter: Float = toy?.let { objectBounds(it).centerX() } ?: 500f
        val chase: Boolean = pet == PetType.CORGI && toy?.decorationId == "ball" &&
            locomotion?.canChaseBall == true && art3d?.decorationBitmap("ball") != null
        val yarn: Boolean = pet == PetType.GINGER && (toy?.decorationId == "ball" || toy?.decorationId == "yarn")
        val toyStand: Float = when {
            toy == null -> 500f
            chase -> CorgiBallPlay.standX(toyCenter, currentStage)
            yarn -> GingerYarnPlay.standX(toyCenter, currentStage)
            else -> toyCenter + if (toyCenter < 500f) 100f else -100f
        }
        val toyY: Float = toy?.let { if (chase) objectBounds(it).centerY() + CorgiBallPlay.FLOOR_OFFSET else objectBounds(it).bottom - 30f } ?: 650f
        val learned = personality
        val allowToy: Boolean = requestedToy != null || routine?.isQuietTime != true
        motion.context = CompanionIntentContext(energy, isUnwell, toy != null && allowToy, bed != null, learned.curiosity(profile.curiosity),
            learned.toyInterest(((home?.playCount ?: 0) / 30f).coerceIn(0f, 1f)), (.3f + bond / 140f).coerceIn(0f, 1f),
            shortOutings = currentStage == PetStage.BABY)
        val wasPlaying: Boolean = motion.activity == CompanionActivity.PLAY
        val pace: Float = if (motion.activity == CompanionActivity.EXPLORE && !isUnwell && energy > 25)
            responses?.tempo ?: 1f else 1f
        motion.advance(delta / 1000f, toyStand,
            bed?.let { objectBounds(it).centerX() } ?: 500f, profile.tempo * traits.tempo * traits.initiative * pace, bond,
            toyY, bed?.let { objectBounds(it).bottom - 30f } ?: 650f, toy?.let { toyCenter < toyStand })
        if (wasPlaying && motion.activity != CompanionActivity.PLAY) {
            rememberToyPlay()
            requestedToy = null
        }
        if (chase && toy != null && motion.activity == CompanionActivity.PLAY && !motion.isTurning &&
            motion.isFacingLeft == (toyCenter < toyStand) && abs(motion.x - toyStand) < .5f && abs(motion.y - toyY) < .5f &&
            energy > 25 && !isUnwell && !isEditing && !isTravelling && showPet) {
            ballSlot = toy
            val leap = if (locomotion?.firefighter != null && !isMotionReduced)
                FirefighterLeap(context.assets, currentStage, toyCenter >= 500f) else null
            ballPlay = CorgiBallPlay(toyCenter, objectBounds(toy).centerY(), currentStage, leap)
        }
        if (yarn && yarnPlay == null && (reviewSeed == null || requestedToy != null) && !isMotionReduced && !isEditing &&
            !isUnwell && energy > 25 && !isTravelling && showPet &&
            motion.activity == CompanionActivity.PLAY && toy != null) {
            yarnPlayToy = toy
            yarnPlay = GingerYarnPlay(motion.x, motion.y, objectBounds(toy).centerX(),
                roomStage = currentStage)
        }
    }

    internal var discovery: RoomDiscovery? = null
        private set
    private var lastDiscovery: String? = null
    private var indicated: HomeDecorationEntity? = null

    private fun advanceObjectPlay(seconds: Float): Boolean {
        val play = objectPlay
        if (play == null) {
            if (toyChoice.remaining > 0f || encounter.active || home == null || onInvitation == null ||
                invitationStatus == null || requestedToy != null || motion.isTurning ||
                !settledForVisit() ||
                !canNoticeHabitat()) return false
            val choice = toyChoice.choose(placements.filter {
                supportsToy(it) && DecorationCatalog.find(it.decorationId)?.balanceToy == null
            },
                preferences.learnedRoomToy(pet), home?.favoriteObject) ?: return false
            autonomousToy = playWithToy(choice.decorationId)
            return autonomousToy
        }
        if (!canPlayInRoom() || play.item !in placements ||
            reviewSeed == null && deviceRest.shouldRest(preferences.restSchedule) ||
            autonomousToy && (energy < 45 || invitationStatus?.let { !InstinctExpression.eligible(pet, it) } != false)) {
            stopToyPlay()
            return false
        }
        val size = CompanionRestPreview.HOME_ACTOR_SIZE * PetArtworkScale.speciesSize(pet, currentStage)
        if (play.advance(seconds, motion, web, profile.tempo * traits.tempo, size)) {
            if (play.balance?.joint == false) {
                acceptedToy = false
                autonomousToy = false
            } else rememberToyPlay()
            objectPlay = null
            requestedToy = null
        }
        return true
    }

    /** Borrow only an idle pause. Never start a second route, claim a story or request care. */
    private fun noticeHabitat(seconds: Float): Boolean {
        if (!encounter.ready) return false
        val onWeb = pet == PetType.TELA
        if (!settledForVisit() || !canNoticeHabitat()) {
            encounter.cancel()
            return false
        }
        if (!encounter.active) {
            val size = CompanionRestPreview.HOME_ACTOR_SIZE * PetArtworkScale.speciesSize(pet, currentStage)
            encounter.begin(if (onWeb) web.x else motion.x, if (onWeb) web.y else motion.y, size, motion.isFacingLeft, ambientSeconds)
        }
        encounter.advance(seconds)
        if (onWeb) web.advance(seconds, resting = true)
        return true
    }

    private fun settledForVisit(): Boolean = if (pet == PetType.TELA) web.atRestingNode &&
        (motion.activity == CompanionActivity.OBSERVE || motion.activity == CompanionActivity.GREET)
    else motion.activity == CompanionActivity.OBSERVE && !motion.isTurning && motion.speed <= 0f

    private fun canNoticeHabitat(): Boolean {
        if (roomTouchActive || stroking || returningPet != null || ballPlay != null || yarnPlay != null ||
            instinct?.active == true || instinct?.reply?.pending == true || reactions?.canRespond == false ||
            reactions?.awaitingFollowUp == true || initiative?.presenting == true || signals?.action != null ||
            routine?.blocksAmbient == true || expressions?.canInvite(motion) == false ||
            memory?.active != null || expressions != null && memory?.greetingDue == true) return false
        return canStartInstinct(reviewSeed == null && deviceRest.shouldRest(preferences.restSchedule))
    }

    private fun canStartInstinct(bedtime: Boolean): Boolean =
        !bedtime && !isDrawingPostcard && energy >= 45 && canPlayInRoom() && requestedToy == null &&
                visibility == VISIBLE && (invitationStatus?.let { InstinctExpression.eligible(pet, it) } ?: true) &&
                (!isAttachedToWindow || isShown && hasWindowFocus() && roomIsVisible() &&
                    visibleArea.top == 0 && visibleArea.bottom >= height * .9f)

    private fun canPointTo(item: HomeDecorationEntity): Boolean {
        val kind: DecorationKind = DecorationCatalog.find(item.decorationId)?.kind ?: return false
        if (kind != DecorationKind.PLANT && kind != DecorationKind.LAMP) return false
        if (instinct != null) return item.petId == pet.name.lowercase() && HomeGrid.isValid(item.column, item.row)
        return RoomDiscovery.accepts(pet, item)
    }

    private fun canPointForInstinct(): Boolean = instinct != null && onInvitation != null &&
        reviewSeed == null && canStartInstinct(deviceRest.shouldRest(preferences.restSchedule)) &&
        invitationStatus != null && (pet != PetType.YUKI || !yukiHeat.active) &&
        (pet != PetType.TELA || !web.isHunting && !web.isEating) &&
        (motion.activity == CompanionActivity.OBSERVE || motion.activity == CompanionActivity.GREET ||
            motion.activity == CompanionActivity.EXPLORE)

    private fun cancelDiscovery(): Unit {
        if (discovery != null) motion.cancelInspection()
        indicated = null
        discovery = null
    }

    private fun canDiscover(): Boolean = canPlayInRoom() && energy >= 35 && requestedToy == null &&
        ballPlay == null && yarnPlay == null && !deviceRest.shouldRest(preferences.restSchedule) &&
        motion.activity != CompanionActivity.REST && motion.activity != CompanionActivity.APPROACH_BED &&
        motion.activity != CompanionActivity.WAKE && motion.activity != CompanionActivity.PLAY &&
        invitationStatus?.let { initiative?.canInvite(it) == true && signals?.need(it) == null } == true

    internal fun pointToDecoration(id: String): Boolean {
        if (DecorationCatalog.find(id)?.balanceToy != null) return playWithToy(id)
        val target: HomeDecorationEntity = placements.firstOrNull { it.decorationId == id && canPointTo(it) } ?: return false
        if (objectPlay != null || furniture != null || autonomousSignature) {
            stopToyPlay()
            if (pet != PetType.TELA) motion.settleWithoutMovement(false)
        }
        instinct?.let {
            if (!canPointForInstinct()) return false
            it.inspect(target, placements)
            invalidate()
            schedule()
            return true
        }
        val daily: DailyRoutine = routine ?: return false
        if (!canDiscover() || memory?.pet != pet) return false
        clearInvitation()
        reactions?.interrupt()
        expressions?.cancel()
        motion.cancelToyApproach()
        indicated = target
        daily.requestDiscovery()
        invalidate()
        schedule()
        return true
    }

    private fun startDiscovery(): Boolean {
        val at: Int = reviewHour ?: hour
        val item: HomeDecorationEntity = indicated ?: RoomDiscovery.choose(pet, placements, lastDiscovery,
            home?.favoriteObject, at >= 20 || at < 7, kotlin.random.Random.nextFloat()) ?: return false
        val visit: RoomDiscovery = RoomDiscovery.beside(item, placements, motion.x, currentStage)
        discovery = visit
        motion.inspect(visit)
        return true
    }

    private fun advanceRoutine(delta: Float, gestures: HomeExpressions) {
        val daily = routine ?: return
        val status = invitationStatus
        val allowed = status != null && initiative?.canInvite(status) == true && signals?.need(status) == null &&
            memory?.pet == pet && memory?.greetingDue == false && initiative?.presenting != true && reactions?.active == null &&
            requestedToy == null && !stroking && visibility == VISIBLE && canPlayInRoom() && (!isAttachedToWindow || hasWindowFocus() &&
                roomIsVisible() && visibleArea.top == 0)
        if (pet == PetType.LUMI) daily.trackPosition(delta, (motion.x - 140f) / 720f,
            motion.activity == CompanionActivity.REST || motion.activity == CompanionActivity.WAKE ||
                motion.activity == CompanionActivity.APPROACH_BED || energy < 50 || !canPlayInRoom())
        daily.advance(delta, allowed, energy, personality)
        if (!daily.discovering && (indicated != null || discovery != null)) cancelDiscovery()
        if (!daily.ready || !gestures.canInvite(motion)) return
        when (daily.next((motion.x - 140f) / 720f, preferences.favoriteSpot(pet, false))) {
            RoutineStep.WALK -> if (!daily.discovering || !startDiscovery()) motion.visitSpot(daily.destination)
            RoutineStep.INSPECT -> {
                discovery?.let {
                    lastDiscovery = it.item.decorationId
                    if (it.item == indicated) {
                        preferences.rememberSpot(pet, false, it.fraction)
                        responses?.emotions?.explored(CareSceneOrigin.ROOM)
                    }
                }
                gestures.requestInspection()
            }
            RoutineStep.CONNECT -> {
                cancelDiscovery()
                gestures.request(BondMoment.PET)
            }
            RoutineStep.PLAY -> if (pet != PetType.LUMI && placements.any { supportsToy(it) })
                motion.approachToy() else gestures.request(BondMoment.PLAY)
            RoutineStep.SETTLE -> if (pet == PetType.GINGER) gestures.request(BondMoment.FEED)
                else motion.beginIntent(CompanionIntent.REST)
            null -> Unit
        }
    }

    suspend fun loadPet(type: PetType, stage: PetStage = PetStageRegistry.stageOf(type), plainPreview: Boolean = false): Unit {
        accents.motion.reset()
        instinct?.cancel()
        instinct = null
        clearInvitation()
        signals = null
        responses = null
        signalPainter = null
        cancelRoomTouch()
        routine = null
        initiative = null
        stopToyPlay()
        settlingToy = null
        val generation: Int = ++loadGeneration
        loadingPet = true
        if (pet != type || currentStage != stage) {
            if (memory?.pet == type) memory?.stageChanged()
            lastDiscovery = null
            ambientSeconds = 0f
            reactions = null
            stroking = false
            isEditing = false
            didMove = true // Ignore the release of a gesture begun with the previous pet.
            parent?.requestDisallowInterceptTouchEvent(false)
        }
        if (type != pet) {
            if (memory?.pet != type) endVisit()
            returningPet = null
            absence.clear()
        }
        releaseSceneArt()
        pet = type
        applyEquipmentTint()
        signatureSpot = SignatureSpot.find(placements, type)
        currentStage = stage
        encounter = HabitatEncounter(type, stage)
        signatureChoice = SignatureInitiative(type, stage)
        toyChoice = RoomToyChoice(type, stage)
        lastFurniture = null
        furnitureDelay = if (stage == PetStage.BABY) 38f else 47f
        palette = CompanionPalette.forPet(type, stage)
        reflectedLight = RoomLight.forPet(type)
        treeVisit = null
        yukiHeat = YukiHomeHeat()
        nextTemperatureRead = 0L
        web = TelaHomeWeb()
        describedDream = null
        expressions = null
        profile = CompanionProfiles.forPet(type)
        refreshTraits()
        val use = MotionSheetCache.Use()
        val walk: HomeLocomotion
        val initialDecor = decorIds()
        val sceneArt: Home3dArtwork?
        val preparedNight: Bitmap?
        val painter: SignalPainter?
        try {
            val selectedWall = if (restPreview || plainPreview) null else themes?.load(type)
            if (generation != loadGeneration) return
            if (selectedWall != null) {
                roomWall = selectedWall
                updateLight()
            }
            walk = HomeLocomotion.load(context, type, stage, motionUse = use, plainPortrait = plainPreview)
            if (generation != loadGeneration) return
            sceneArt = if (restPreview) null else Home3dArtwork.load(context, type, initialDecor)
            if (generation != loadGeneration) return
            preparedNight = if (roomWall == null && fullNight && environment == HomeEnvironment.COZY && sceneArt?.backdrop != null &&
                CompanionBond.supports(type)) sceneArt.nightLayer() else null
            painter = if (!restPreview && HomeExpressions.supports(type) && onInvitation != null)
                SignalPainter(type).also { it.load(context) } else null
            if (pet != type || generation != loadGeneration) return
            motionUse = use
        } finally {
            if (motionUse !== use) use.close()
        }
        motion = CompanionMotion(
            CompanionIntentSelector(reviewSeed?.let { kotlin.random.Random(it) } ?: kotlin.random.Random.Default),
            walk.turnDurationSeconds,
            walk.turnCommitSeconds,
            gingerPostures = walk.gingerPosturePack,
            gingerRestArtwork = walk.gingerRestPack,
        )
        if (!restPreview) {
            val random = DefaultPetRandom(reviewSeed?.let { kotlin.random.Random(it) } ?: kotlin.random.Random.Default)
            instinct = InstinctClock.create(type, random)?.let { clock ->
                val emotions = preferences.emotions(type)
                val habits = if (InstinctClock.supportsRituals(type)) preferences.habits(type) else null
                fun liveRoom(): Boolean = onInvitation != null && reviewSeed == null &&
                    !isDrawingPostcard && invitationStatus != null
                HomeInstinct(type, stage, motion, clock, claimEmotion = {
                    if (liveRoom()) emotions.claim(CareSceneOrigin.ROOM, allowPlay = true) else null
                }, onReached = { item ->
                    inspected = item
                    inspectionStarted = activeTime
                    if (liveRoom()) emotions.explored(CareSceneOrigin.ROOM)
                }, story = preferences.story(type),
                    canTellStory = ::liveRoom,
                    claimRitual = {
                        habits?.startInstinct(System.currentTimeMillis(), preferences.restSchedule,
                            minOf(energy, invitationStatus?.energy ?: 0)) { true }
                    },
                    recall = { availableEnergy ->
                        memory?.takeIf { it.pet == type }?.claimInstinctRecall(stage, availableEnergy, home, invitationStatus)
                    },
                    hasDesktopReply = {
                        val now: Long = System.currentTimeMillis()
                        val state: EmotionalState? = emotions.snapshot(now)
                        state?.origin == CareSceneOrigin.OVERLAY && state.ready(CareSceneOrigin.ROOM, now)
                    }).also { it.learn(personality) }
            }
        }
        if (restPreview) {
            motion.context = CompanionIntentContext(energy = 0, hasToy = false, hasBed = false)
            motion.beginIntent(CompanionIntent.REST)
        }
        if (!restPreview && HomeExpressions.supports(type)) {
            if (reactions == null) reactions = ContextReactions.create(type, stage)
            val random = reviewSeed?.let { kotlin.random.Random(it) } ?: kotlin.random.Random.Default
            expressions = HomeExpressions(type, stage, DefaultPetRandom(random)) { clip ->
                locomotion?.clipDurationSeconds(clip) ?: 0f
            }
            if (onInvitation != null) {
                reactions?.growth = { memory?.growth() }
                signals = CompanionSignals(type, stage)
                responses = preferences.responses(type)
                signalPainter = painter
                initiative = CompanionInitiative(type)
                if (reviewSeed == null) routine = DailyRoutine(type, stage, hour = { reviewHour ?: hour }) {
                    memory?.recall()?.takeIf { it.isRitual }?.action
                }.also {
                    it.hasSurroundings = placements.any(::canPointTo)
                    it.claimEmotion = { play -> responses?.emotions?.claim(CareSceneOrigin.ROOM, play) }
                    it.sharedHabit = { memory?.sharedHabit() }
                    it.growth = { memory?.growth() }
                }
            }
        }
        locomotion = walk
        art3d = sceneArt
        if (initialDecor != decorIds()) refreshDecor()
        nightLayer = preparedNight
        refreshNightLayer()
        loadingPet = false
        contentDescription = context.getString(R.string.home_scene_description, context.getString(type.displayNameResId))
        invalidate(); schedule()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int): Unit {
        val width: Int = MeasureSpec.getSize(widthMeasureSpec)
        val height: Int = (width * .76f).toInt()
        setMeasuredDimension(width, resolveSize(height, heightMeasureSpec))
    }

    private fun objectBounds(item: HomeDecorationEntity): RectF = gridBounds[(item.row * HomeGrid.COLUMNS + item.column).coerceIn(0, gridBounds.lastIndex)]

    override fun onDraw(canvas: Canvas): Unit = withFrameInputs {
        super.onDraw(canvas)
        if (width == 0 || height == 0) return
        if (restPreview) {
            drawRestPreview(canvas)
            return
        }
        if (loadingPet) return
        if (previewDesktop && fittingItem != null) {
            canvas.drawColor(0xff30365a.toInt())
            canvas.save()
            val zoom = minOf(width / 535f, height / 465f)
            canvas.translate(width * .5f, height * .5f)
            canvas.scale(zoom, zoom)
            val size = CompanionRestPreview.HOME_ACTOR_SIZE * PetArtworkScale.speciesSize(pet, currentStage)
            if (pet == PetType.TELA) canvas.translate(-web.x + size * .24f, -web.y + size * .1f)
            else canvas.translate(-motion.x, -motion.y + size * .5f)
            drawCompanion(canvas)
            canvas.restore()
            return
        }
        canvas.save(); canvas.scale(width / 1000f, height / 760f)
        canvas.clipRect(0f, 0f, 1000f, 760f)
        drawBackground(canvas)
        ambience.draw(canvas, pet, currentStage, effectiveEnvironment, light, ambientTime, isEditing && !isDrawingPostcard, visibleEncounter)
        val actorVisible = showPet && !isTravelling
        val nearActor = actorVisible && (signatureVisit?.harp?.playing == true || signatureVisit?.box?.playing == true ||
            signatureVisit?.sled?.playing == true || signatureVisit?.stone?.playing == true)
        val foregroundFixture = (pet == PetType.PATITO || pet == PetType.BLOOP || pet == PetType.ANGEL ||
            pet == PetType.DIABLILLO || pet == PetType.YUKI || pet == PetType.MENTA) && signatureSpot.floor > 680f
        if (!foregroundFixture && !nearActor) drawSignature(canvas)
        if (isEditing && !isDrawingPostcard) drawGrid(canvas)
        drawDecorations(canvas) { !actorVisible || behindCompanion(it) }
        if (foregroundFixture && !nearActor) drawSignature(canvas)
        if (actorVisible) signatureVisit?.terrarium?.let { terrariumPainter.drawPerch(canvas, it) }
        if (pet == PetType.TELA) {
            val loom: TelaLoomPlay? = signatureVisit?.loom?.takeIf { it.playing && actorVisible }
            webPainter.draw(canvas, web, activeTime / 1000f, isEditing || isDrawingPostcard || isMotionReduced, loom)
            if (loom != null) loomPainter.draw(canvas, loom)
        }
        visibleEncounter?.let { ambience.drawApproach(canvas, pet, currentStage, effectiveEnvironment, ambientTime, it) }
        drawYarnPlayBall(canvas)
        if (actorVisible) visiblePlay?.let { contactPainter.draw(canvas, pet, it) }
        if (actorVisible) {
            drawCompanion(canvas, reflectedLight)
            drawBedRim(canvas)
            if (signatureVisit != null) drawSignature(canvas, front = true)
            if (!isDrawingPostcard && !isEditing && !isMotionReduced) {
                signatureVisit?.let { memoryPainter.drawSignature(canvas, it, currentStage) }
                treeVisit?.let { memoryPainter.drawTree(canvas, it, currentStage) }
                furniture?.let { memoryPainter.drawFurniture(canvas, it, currentStage) }
            }
        }
        if (pet == PetType.TELA && web.isEating) webPainter.drawFlies(canvas, web, activeTime / 1000f, isEditing || isDrawingPostcard || isMotionReduced)
        if (actorVisible) drawDecorations(canvas) { !behindCompanion(it) }
        if (actorVisible && !isEditing && !isDrawingPostcard && !isMotionReduced) {
            val game = objectPlay
            val toy = game?.balance
            if (toy != null && !toy.joint && behindCompanion(game.item) &&
                RectF.intersects(actor, objectBounds(game.item))) {
                painter.balance.showObstructed(canvas, actor, toy)
            }
        }
        drawRollingBall(canvas)
        drawDiscovery(canvas)
        if (pet == PetType.LUMI && actorVisible && !isEditing) drawMagicGame(canvas)
        if (actorVisible && !isDrawingPostcard && !isEditing && !isMotionReduced && !isUnwell) {
            signals?.takeIf { it.action != null && initiative?.story == null }?.let {
                val left: Boolean = if (actor.centerX() < 195f) false else actor.centerX() > 805f || motion.isFacingLeft
                signalPainter?.draw(canvas, it, actor.centerX(), actor.centerY(), actor.width(), left)
            }
        }
        if (isEditing && !isDrawingPostcard) {
            selectedPlacement?.let { item ->
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 5f
                paint.color = 0xff426b56.toInt()
                canvas.drawRoundRect(objectBounds(item), 18f, 18f, paint)
                paint.style = Paint.Style.FILL
            }
        }
        if (!isDrawingPostcard) dragged?.let { item -> DecorationCatalog.find(item.decorationId)?.let {
            val slot: Pair<Int, Int> = placementSlot(dragX, dragY)
            draggedBounds.set(gridBounds[slot.second * HomeGrid.COLUMNS + slot.first])
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 5f
            paint.color = if (canPlace(item.decorationId, slot)) 0xff426b56.toInt() else 0xffac3e42.toInt()
            canvas.drawRoundRect(draggedBounds, 18f, 18f, paint)
            paint.style = Paint.Style.FILL
            if (!drawRasterObject(canvas, it, draggedBounds, 0f))
                painter.drawObject(canvas, it, draggedBounds, treasure, pet)
        } }
        canvas.restore()
    }

    private fun placementSlot(x: Float, y: Float): Pair<Int, Int> =
        ((x - 137.5f) / 175f).roundToInt().coerceIn(0, HomeGrid.COLUMNS - 1) to
            ((y - 402.5f) / 103f).roundToInt().coerceIn(0, HomeGrid.ROWS - 1)

    private fun canPlace(id: String, slot: Pair<Int, Int>): Boolean = placements.none {
        it.decorationId != id && it.column == slot.first && it.row == slot.second
    }

    // A toy coming from the opposite side crosses behind the pet, even from a foreground slot.
    private fun behindCompanion(item: HomeDecorationEntity): Boolean {
        if (treeVisit != null || signatureVisit != null) return true
        val visit = furniture
        if (visit != null && item == visit.item) return visit.bed
        if (pet == PetType.TELA || visit != null && visit.phase != FurnitureVisit.Phase.APPROACH) return true
        return (!isDrawingPostcard && (item == storyToy || item == requestedToy && activeTime - returnStarted < 400L)) ||
            (pet == PetType.CORGI && item.decorationId == "ball" && !isEditing &&
                HomeDepth.parkedBallBehindCorgi(objectBounds(item).bottom - 30f, motion.y)) ||
            HomeDepth.isBehindPet(objectBounds(item).bottom - 30f, motion.y,
                DecorationCatalog.find(item.decorationId)?.kind)
    }

    private inline fun drawDecorations(canvas: Canvas, include: (HomeDecorationEntity) -> Boolean): Unit {
        placements.forEach { position ->
            if (include(position) && position != yarnPlayToy && position != ballSlot &&
                (isDrawingPostcard || position.decorationId != dragged?.decorationId)) {
                DecorationCatalog.find(position.decorationId)?.let { drawDecoration(canvas, it, position) }
            }
        }
    }

    /** While Ginger bats the yarn ball, the fixed decoration is replaced by this moving copy. */
    private fun drawYarnPlayBall(canvas: Canvas): Unit {
        val play: GingerYarnPlay = yarnPlay ?: return
        val toy: HomeDecorationEntity = yarnPlayToy ?: return
        val bitmap: Bitmap = art3d?.decorationBitmap(toy.decorationId) ?: return
        val original: RectF = objectBounds(toy)
        val dx: Float = play.ballX - original.centerX()
        val centerY: Float = play.ballCenterY(original.centerY())
        val halfHeight: Float = original.height() / 2f
        val dest: RectF = RectF(original.left + dx, centerY - halfHeight, original.right + dx, centerY + halfHeight)
        canvas.save()
        canvas.rotate(play.ballRotation, dest.centerX(), dest.centerY())
        canvas.drawBitmap(bitmap, null, fittedRect(bitmap, dest), bitmapPaint)
        canvas.restore()
    }

    private fun drawRollingBall(canvas: Canvas): Unit {
        val play = ballPlay ?: return
        val bitmap = art3d?.decorationBitmap("ball") ?: return
        rollingBounds.set(objectBounds(requireNotNull(ballSlot)))
        rollingBounds.offset(play.ballX - play.slotX, 0f)
        // Keep a full contact shadow on the floor, even when the ball lifts off its painted shadow.
        val centerY = rollingBounds.top + rollingBounds.height() * 91f / 192f
        val radius = rollingBounds.width() * 81f / 192f
        ballMask.rewind()
        ballMask.addCircle(play.ballX, centerY, radius, Path.Direction.CW)
        val height: Float = (play.slotY - play.ballY) / radius
        ballShadow.alpha = (255f - 115f * height).toInt().coerceIn(0, 255)
        canvas.save()
        canvas.translate(play.ballX, centerY + radius * .97f)
        canvas.scale(radius * (.94f + height * .12f), radius * .22f)
        canvas.drawCircle(0f, 0f, 1f, ballShadow)
        canvas.restore()
        canvas.save()
        canvas.translate(0f, play.ballY - play.slotY)
        canvas.clipPath(ballMask)
        canvas.rotate(play.ballRotation, play.ballX, centerY)
        canvas.drawBitmap(bitmap, null, rollingBounds, bitmapPaint)
        canvas.restore()
    }

    private fun drawDiscovery(canvas: Canvas): Unit {
        val daily: DailyRoutine = routine ?: return
        if (!daily.discovering || isDrawingPostcard || !canPlayInRoom()) return
        val target: HomeDecorationEntity = discovery?.item ?: indicated ?: return
        val box: RectF = objectBounds(target)
        val direction: Float = if (motion.x < box.centerX()) -1f else 1f
        if (daily.current == RoutineStep.INSPECT) {
            DiscoveryPainter.draw(canvas, pet, box.centerX(), box.top + 10f, box.width(), direction, daily.inspectionTime)
        } else {
            DiscoveryPainter.guide(canvas, box.centerX(), box.bottom - 13f, box.width(), activeTime * .001f)
        }
    }

    private fun decorationScale(position: HomeDecorationEntity): Float =
        signatureVisit?.sled?.decorationScale(position.column, position.row) ?: 1f

    private fun drawDecoration(canvas: Canvas, item: Decoration, position: HomeDecorationEntity): Unit {
        val scale = decorationScale(position)
        if (scale <= 0f) return
        val bounds: RectF = objectBounds(position)
        canvas.save()
        if (scale < 1f) canvas.scale(scale, scale, bounds.centerX(), bounds.bottom)
        item.balanceToy?.let { kind ->
            val play = if (isMotionReduced || isEditing || isDrawingPostcard) null
                else (objectPlay?.takeIf { it.item == position } ?: settlingToy?.takeIf { it.item == position })?.balance
            painter.balance.draw(canvas, bounds, kind, play)
            canvas.restore()
            return
        }
        val progress = initiative?.toyProgress
        if (position == storyToy && !isMotionReduced && !isDrawingPostcard && !isEditing) {
            // Bring the placed toy to the nose, then roll it back to its real chase destination.
            val t = initiative?.story?.progress ?: 0f
            val weight = minOf(t / .065f, (1f - t) / .13f).coerceIn(0f, 1f)
            val ease = weight * weight * (3f - 2f * weight)
            val side = if (motion.isFacingLeft) -1f else 1f
            val margin = bounds.width() * .5f
            val reach = if (pet == PetType.CORGI) 164f + 28f * ((t - .12f) / .09f).coerceIn(0f, 1f)
                else 155f + sin(t * 19f) * 15f
            val dx = ((motion.x + side * reach).coerceIn(margin, 1000f - margin) - bounds.centerX()) * ease
            val dy = (motion.y - 62f - bounds.centerY()) * ease
            storyBounds.set(bounds)
            storyBounds.offset(dx, dy)
            canvas.translate(dx, dy)
            canvas.rotate(dx * 57.29578f / CorgiBallPlay.BALL_RADIUS, bounds.centerX(), bounds.centerY())
        } else if (position == requestedToy && activeTime - returnStarted < 400L && !isDrawingPostcard && !isMotionReduced) {
            val remaining = 1f - (activeTime - returnStarted) / 400f
            val dx = returnOffset.x * remaining * remaining
            canvas.translate(dx, returnOffset.y * remaining * remaining)
            canvas.rotate(dx * 57.29578f / CorgiBallPlay.BALL_RADIUS, bounds.centerX(), bounds.centerY())
        } else if (initiative?.story == null && !isMotionReduced && !isDrawingPostcard && !isEditing && progress != null &&
            supportsToy(position) && position == activeToy()) {
            val nudge = kotlin.math.sin(progress * Math.PI.toFloat())
            val direction = if (motion.x < bounds.centerX()) -1f else 1f
            canvas.translate(direction * nudge * minOf(12f, kotlin.math.abs(motion.x - bounds.centerX()) * .15f), 0f)
            canvas.rotate(direction * nudge * 16f, bounds.centerX(), bounds.centerY())
        }
        if (discovery?.item == position && !isDrawingPostcard && !isMotionReduced && routine?.discovering == true) {
            DiscoveryPainter.animateObject(canvas, item.kind, bounds, routine?.inspectionTime ?: 0f)
        }
        if (inspected == position && canPlayInRoom() && !isDrawingPostcard) {
            val age = (activeTime - inspectionStarted) * .001f
            if (age < 3f) DiscoveryPainter.animateObject(canvas, item.kind, bounds, age)
        }
        val contact = visiblePlay?.takeIf { it.item == position }
        if (contact != null) {
            canvas.translate(contact.dx, contact.dy)
            if (!contact.spinning) canvas.rotate(contact.rotation, bounds.centerX(),
                if (contact.anchored) bounds.bottom - 12f else bounds.centerY())
        }
        val spinningToy: Boolean = item.id == "pinwheel" || (item.id == "ball" && pet == com.pixelpals.app.core.domain.PetType.TARO)
        val toyRotation: Float = if (spinningToy) (toyAngles[item.id] ?: 0f) + (contact?.rotation ?: 0f) else 0f
        if (!isMotionReduced && motion.activity == CompanionActivity.PLAY && !motion.isTurning && position == activeToy()) {
            val nudge: Float = locomotion?.toyResponse(motion.elapsed) ?: 0f
            val direction: Float = if (motion.x < bounds.centerX()) 1f else -1f
            if (!spinningToy) {
                canvas.translate(nudge * 24f * direction, -nudge * 14f)
                canvas.rotate(nudge * 25f * direction, bounds.centerX(), bounds.bottom - 30f)
            }
        }
        if (item.kind == DecorationKind.PLANT && item.id != "mushrooms" && discovery?.item != position &&
            !isEditing && !isDrawingPostcard && !isMotionReduced) {
            val sway = sin(ambientSeconds * 1.24f + position.column) * 1.6f
            canvas.translate(0f, bounds.bottom)
            canvas.skew(sway * .01745f, 0f)
            canvas.translate(0f, -bounds.bottom)
        }
        if (light.lamps > 0f && item.kind == DecorationKind.LAMP) {
            val lamp = if (item.id == "moon_lamp") moonLight else lampLight
            val pulse = .64f + .06f * sin(ambientTime * 2f + position.column)
            lamp.draw(canvas, bounds.centerX(), bounds.centerY(), bounds.width(), bounds.height(), light.lamps * pulse)
        }
        if (!drawRasterObject(canvas, item, bounds, toyRotation))
            painter.drawObject(canvas, item, bounds, treasure, pet, toyRotation)
        canvas.restore()
    }

    private fun clearNightLayer() {
        nightJob?.cancel()
        nightJob = null
        nightLayer?.recycle()
        nightLayer = null
    }

    /** When dusk arrives with Home open, use the live tint until composition finishes. */
    private fun refreshNightLayer() {
        val art = art3d
        if (roomWall != null || !fullNight || environment != HomeEnvironment.COZY || art?.backdrop == null || !CompanionBond.supports(pet)) {
            clearNightLayer()
            return
        }
        if (nightLayer != null || nightJob?.isActive == true) return
        nightJob = CoroutineScope(Dispatchers.Main.immediate).launch {
            val layer = art.nightLayer()
            if (art === art3d && roomWall == null && fullNight && environment == HomeEnvironment.COZY) {
                nightLayer = layer
                invalidate()
            }
        }
    }

    private fun drawBackground(canvas: Canvas): Unit {
        val art = art3d
        val swing = treeVisit?.pompomDegrees?.takeIf { abs(it) > .05f } ?: 0f
        val wall = roomWall
        if (wall != null) {
            val before = canvas.save()
            try {
                wall.draw(canvas, reviewHour ?: hour, ambientTime)
            } finally {
                canvas.restoreToCount(before)
            }
            art?.drawRoomForeground(canvas, bitmapPaint, fullNight, swing)
            if (!fullNight && light.darkness > 0f) art?.drawTwilight(canvas, light.darkness)
        } else if (environment == HomeEnvironment.COZY && art?.backdrop != null) {
            val layer = nightLayer
            if (layer != null && fullNight && swing == 0f) art.drawNightLayer(canvas, layer, bitmapPaint)
            else {
                art.drawRoom(canvas, bitmapPaint, fullNight, swing)
                if (!fullNight && light.darkness > 0f) art.drawTwilight(canvas, light.darkness)
            }
        } else {
            painter.drawBackground(canvas, environment, reviewHour ?: hour, pet)
            art?.drawTree(canvas, bitmapPaint, swing)
        }
    }

    private fun drawBedRim(canvas: Canvas): Unit {
        val visit = furniture ?: return
        if (!visit.bed || visit.contact <= 0f) return
        val bitmap = art3d?.decorationBitmap(visit.item.decorationId) ?: return
        val bounds = fittedRect(bitmap, objectBounds(visit.item))
        val y = bounds.bottom - bounds.height() * .24f * visit.contact
        bedLip.rewind()
        bedLip.moveTo(bounds.left, y)
        bedLip.quadTo(bounds.centerX(), y + bounds.height() * .13f, bounds.right, y)
        bedLip.lineTo(bounds.right, bounds.bottom)
        bedLip.lineTo(bounds.left, bounds.bottom)
        bedLip.close()
        canvas.save()
        canvas.clipPath(bedLip)
        canvas.drawBitmap(bitmap, null, bounds, bitmapPaint)
        canvas.restore()
    }

    private fun drawSignature(canvas: Canvas, front: Boolean = false): Unit {
        val bitmap: Bitmap = art3d?.signature ?: return
        if (pet == PetType.MENTA) {
            if (!isEditing || isDrawingPostcard) stonePainter.draw(canvas, bitmap, signatureSpot,
                signatureVisit?.stone, front, night, if (night) palette.moonlight else palette.daylight)
            return
        }
        if (pet == PetType.YUKI) {
            if (!isEditing || isDrawingPostcard) sledPainter.draw(canvas, bitmap, signatureSpot,
                signatureVisit?.sled, front, if (night) palette.moonlight else palette.daylight)
            return
        }
        if (pet == PetType.DIABLILLO) {
            if (!isEditing || isDrawingPostcard) boxPainter.draw(canvas, bitmap, signatureSpot, signatureVisit?.box, front)
            return
        }
        val harp = signatureVisit?.harp
        if (harp != null && harp.playing && (!isEditing || isDrawingPostcard)) {
            harpPainter.draw(canvas, bitmap, harp, front)
            return
        }
        if (pet == PetType.LUMI || pet == PetType.MOKI) {
            if (isEditing && !isDrawingPostcard) return
            if (!front) signaturePainter.draw(canvas, bitmap, signatureSpot, pet, signatureVisit, false)
            signatureVisit?.tree?.let { treePainter.draw(canvas, it, front) }
            if (front) signatureVisit?.terrarium?.let { terrariumPainter.drawInsect(canvas, it) }
        } else if (pet == PetType.CORGI) {
            val play = signatureVisit?.bone
            if (front == (play != null && signatureVisit?.pose?.active == true) && (!isEditing || isDrawingPostcard))
                bonePainter.draw(canvas, bitmap, signatureSpot, currentStage, play)
        } else if (pet == PetType.GINGER) {
            canvas.drawBitmap(bitmap, null, fittedRect(bitmap, signatureBounds), bitmapPaint)
        } else if (!isEditing || isDrawingPostcard) {
            signaturePainter.draw(canvas, bitmap, signatureSpot, pet, signatureVisit, front)
            signatureVisit?.lantern?.let { if (it.active) lanternPainter.draw(canvas, it, front) }
            if (front) signatureVisit?.pond?.let { pondPainter.draw(canvas, it) }
        }
    }

    private fun drawRasterObject(canvas: Canvas, item: Decoration, bounds: RectF, toyRotation: Float): Boolean {
        val bitmap: Bitmap = art3d?.decorationBitmap(item.id) ?: return false
        val dst: RectF = fittedRect(bitmap, bounds)
        if (toyRotation != 0f && (item.id == "pinwheel" || pet == PetType.TARO && item.id == "ball")) {
            pinwheelArt.draw(canvas, bitmap, dst, item.id == "ball", toyRotation)
            return true
        }
        canvas.save()
        if (toyRotation != 0f) canvas.rotate(toyRotation, dst.centerX(), dst.centerY())
        canvas.drawBitmap(bitmap, null, dst, bitmapPaint)
        if (item.kind == DecorationKind.DISPLAY && treasure != null) drawTreasure(canvas, treasure!!, dst)
        canvas.restore()
        return true
    }

    private fun fittedRect(bitmap: Bitmap, bounds: RectF): RectF {
        val scale: Float = minOf(bounds.width() / bitmap.width, bounds.height() / bitmap.height)
        val drawnWidth: Float = bitmap.width * scale
        val drawnHeight: Float = bitmap.height * scale
        val left: Float = bounds.centerX() - drawnWidth / 2f
        val top: Float = bounds.bottom - drawnHeight
        fittedBounds.set(left, top, left + drawnWidth, top + drawnHeight)
        return fittedBounds
    }

    private fun drawTreasure(canvas: Canvas, symbol: String, dst: RectF): Unit {
        val side: Float = minOf(dst.width(), dst.height()) * 0.38f
        val rect: RectF = RectF(
            dst.centerX() - side / 2f, dst.top + dst.height() * 0.36f - side / 2f,
            dst.centerX() + side / 2f, dst.top + dst.height() * 0.36f + side / 2f,
        )
        if (TreasureSymbol.draw(canvas, symbol, rect)) return
        treasurePaint.reset()
        treasurePaint.isAntiAlias = true
        treasurePaint.color = 0xFFE8C77E.toInt()
        treasurePaint.textAlign = Paint.Align.CENTER
        treasurePaint.textSize = rect.height() * 0.9f
        canvas.drawText(symbol, rect.centerX(), rect.centerY() + rect.height() * 0.3f, treasurePaint)
    }

    // Standalone poses and rest previews have a transparent background. Reflected
    // colour belongs to the room, not to the sprite's alpha silhouette.
    private fun drawCompanion(canvas: Canvas): Unit = drawCompanion(canvas, null)

    private fun drawCompanion(canvas: Canvas, roomLight: RoomLight?): Unit {
        val sprites: HomeLocomotion = locomotion ?: return
        // Editing pauses scene time; keep the exact pose instead of switching to an idle frame.
        val reduced: Boolean = isMotionReduced
        val visit = treeVisit
        val yarn = yarnPlay
        val chase = ballPlay
        val action = instinct?.takeIf { !reduced && it.frame != null }
        val hop = action?.hop
        val size: Float = CompanionRestPreview.HOME_ACTOR_SIZE * PetArtworkScale.speciesSize(pet, currentStage)
        // The standalone rest preview centres on motion.x/y and has no web.
        val onWeb: Boolean = pet == PetType.TELA && !restPreview
        val webRadians: Float = web.angleDegrees * PI.toFloat() / 180f
        val contact = visiblePlay
        val balance = objectPlay?.balance?.takeIf { it.posing && !isDrawingPostcard && !reduced }
        val furnishing = furniture
        val special = signatureVisit
        val pond = special?.pond?.takeIf { it.playing }
        val lantern = special?.lantern?.takeIf { it.playing }
        val harp = special?.harp?.takeIf { it.playing }
        val box = special?.box?.takeIf { it.playing }
        val sled = special?.sled?.takeIf { it.playing }
        val stone = special?.stone?.takeIf { it.playing }
        val loom: TelaLoomPlay? = special?.loom?.takeIf { it.playing && onWeb }
        val flightContact = if (sled != null || stone != null) 1f else box?.contact ?: harp?.contact ?: lantern?.contact
        val descent = if (onWeb) special?.contact ?: furnishing?.contact ?: 0f else 0f
        val webAngle = web.angleDegrees * (1f - if (loom != null) (descent * 2.4f).coerceAtMost(1f) else descent)
        val startX = web.x - cos(webRadians) * size * .24f
        val startY = web.y - sin(webRadians) * size * .24f + size * .4f
        val dog: CorgiPickup? = pickup?.takeUnless { isDrawingPostcard }
        val x: Float = if (onWeb) loom?.x ?: (startX + ((furnishing?.webX ?: startX) - startX) * descent)
            else dog?.x ?: hop?.x ?: chase?.x ?: visit?.x ?: yarn?.x ?: motion.x + (special?.offsetX ?: balance?.dx ?: contact?.lean ?: furnishing?.slide ?: 0f)
        val actorY: Float = if (onWeb) loom?.let { it.feet + size * .04f } ?: (startY + ((furnishing?.webY ?: startY) - startY) * descent)
            else chase?.y ?: visit?.y ?: yarn?.y ?: (motion.y + (special?.floorOffset ?: balance?.dy ?: 0f))
        val gait: HomeGait = HomeGait.forPet(pet)
        val growth = PetArtworkScale.growthScale(pet, currentStage)
        val cycles = HomeGait.cycles(pet, if (onWeb) web.distanceTravelled else motion.distanceTravelled, size)
        val phase = if (gait.isFloating) activeTime / 1000f * 2f else cycles * (2f * PI.toFloat())
        val amount: Float = if (visit != null || yarn != null || reduced) 0f else (motion.speed / 75f).coerceIn(0f, 1f)
        val focus = special?.pose?.takeIf { it.active } ?: furnishing?.pose?.takeIf { it.active } ?: contact?.pose ?: visibleEncounter
        val lift: Float = if (loom != null) 0f else if (dog != null) dog.elevation() + dog.carry.lift * size else
            (special?.lift ?: furnishing?.cushionLift ?: 0f) + (if (flightContact != null) 0f else focus?.lift ?: 0f) + (hop?.lift ?: when {
            reduced -> 0f
            gait.isFloating -> {
                val airborne = when (motion.activity) {
                    CompanionActivity.REST -> 1f - GroundGait.progress(motion.elapsed, .35f)
                    CompanionActivity.WAKE -> {
                        val landed = GroundGait.progress(motion.restElapsedBeforeWake, .35f)
                        1f - landed * (1f - GroundGait.progress(motion.elapsed, CompanionMotion.WAKE_SECONDS))
                    }
                    else -> 1f
                }
                (7f + sin(phase) * 3f) * growth * airborne * (1f - (flightContact ?: 0f))
            }
            else -> abs(sin(phase)) * gait.bounce * amount * growth
        })
        val preparation: Float = if (visit == null && !reduced && motion.isPreparing) sin(motion.elapsed / CompanionMotion.ANTICIPATION_SECONDS * PI.toFloat()) else 0f
        val breath: Float = if (reduced) 0f else sin(activeTime / 1000f * 2f) * 1.1f
        actor.set(x - size / 2, actorY - size, x + size / 2, actorY)
        roomLight?.draw(canvas, x, actorY - lift, size, night)
        if (descent > 0f && loom == null) {
            paint.color = 0xd8fff5dc.toInt()
            paint.strokeWidth = 3f
            canvas.drawLine(web.x, web.y, x, actorY - size * .4f - lift, paint)
        }
        if (visit?.supported == true) {
            contactShadow.draw(canvas, x, actorY - size * .04f, size * .21f, size * .032f, .52f)
        }
        if (!restPreview && !onWeb && pet != PetType.BLOOP && (visit == null || visit.onFloor) &&
            yarn?.isAirborne != true && pond?.overWater != true && sled == null && stone == null) {
            // The camera reserves four percent below the feet, including on the smaller baby cells.
            val elevation = (lift / (size * .40f)).coerceIn(0f, 1f)
            val floor = actorY - size * .04f
            val radius = size * (if (motion.activity == CompanionActivity.REST) .39f else palette.footprint)
            val density = (if (gait.isFloating) .48f else .72f) * (1f - .7f * elevation)
            contactShadow.draw(canvas, x, floor, radius * (1f - elevation * .28f), size * .061f, density)
        }
        val effectNow = if (isAttachedToWindow && drawingTime > 0L)
            accents.motion.frameTime(drawingTime) else extraTime
        val canDecorate = !isDrawingPostcard && !restPreview && !isEditing && !isTravelling &&
            !isUnwell && dog == null && visit == null && special == null && yarn == null &&
            chase == null && initiative?.story == null && instinct?.chapter == null &&
            signatureVisit == null && treeVisit == null && objectPlay == null && furniture == null &&
            motion.activity != CompanionActivity.REST && motion.activity != CompanionActivity.WAKE
        if (canDecorate) {
            if (reduced && fittingItem != null && sampleTrailUntil > effectNow && accents.motion.count == 0) {
                accents.motion.sample(x - size * .16f, actorY - lift, size, effectNow)
            }
            accents.behind(canvas, pet, x, actorY - lift, size, effectNow, reduced,
                airborne = onWeb || gait.isFloating || lift > size * .14f,
                viewportWidth = 1000f, viewportHeight = 760f)
        } else accents.motion.reset()
        val cosmeticEffect = equipment.animated?.effect
        if (cosmeticEffect is CosmeticEffect.AuraEffect) {
            cosmetics.drawAt(canvas, cosmeticEffect, x, actor.centerY() - lift,
                maxOf(size * .82f, 124f), size, 1000f, 760f, if (reduced) 0f else activeTime / 1000f,
                if (accents.motion.progress(effectNow) < .7f) .56f else 1f)
        }
        // Keep the room light behind the mechanism and the hand in front.
        if (harp != null || box != null || sled != null || stone != null) drawSignature(canvas)
        paint.color = Color.WHITE
        val allowExtras = sprites.firefighter == null && sprites.explorer == null && sprites.coquette == null && sprites.astral == null && sprites.ninja == null && sprites.gardener == null
        paint.colorFilter = cosmeticFilter?.takeIf { allowExtras } ?: if (night && !restPreview) palette.moonlight else palette.daylight
        canvas.save()
        if (pond != null) pondPainter.clipWater(canvas, pond)
        if (stone?.active == true) canvas.clipRect(0f, 0f, 1000f, stone.floor - stone.width * .31f)
        if (stone != null && !stone.active) stonePainter.clipBehind(canvas, stone)
        canvas.translate(0f, -lift)
        if (dog != null) canvas.rotate(dog.carry.tilt, x, actor.centerY())
        canvas.rotate(if (reduced) 0f else sin(phase) * gait.sway * amount, x, actorY)
        // Anticipation must not stretch shells, bones or wings. Only the
        // amorphous companion uses whole-body deformation; other pets use their poses.
        if (pet == PetType.BLOOP && lantern == null)
            canvas.scale(1f + preparation * .035f, 1f - preparation * .035f + breath / size, x, actorY)
        val fetching = special?.bone?.takeIf { special.pose.active }
        val lighting = special?.tree?.takeIf { special.pose.active }
        val climbing = special?.terrarium?.takeIf { special.pose.active }
        if (!onWeb && (pond?.mirrored ?: climbing?.mirrored ?: lighting?.mirrored ?: fetching?.facingLeft ?: hop?.leftward ?: chase?.facingLeft ?: visit?.facingLeft ?: yarn?.facingLeft ?: if (motion.isTurning) motion.turnFromFacingLeft else motion.isFacingLeft)) canvas.scale(-1f, 1f, x, actorY)
        if (onWeb) canvas.rotate(webAngle, x, actorY - size * .4f)
        val webClip: String? = if (onWeb && motion.activity != CompanionActivity.REST && motion.activity != CompanionActivity.WAKE) "walk" else null
        val melting: Boolean = pet == PetType.YUKI && yukiHeat.active
        val gesture: String? = if (reduced) null else expressionClip
        val baseClip: String? = if (melting) "melt" else webClip ?: visit?.clip ?: yarn?.clip
        val baseSeconds: Float = if (melting) yukiHeat.elapsedSeconds else if (onWeb) (cycles % 1f) * sprites.clipDurationSeconds("walk") else visit?.clipSeconds ?: yarn?.clipSeconds ?: 0f
        val resumeSlide = special?.stone != null && special.phase == SignatureVisit.Phase.RETURN &&
            (motion.isPreparing || motion.isTurning)
        val drawClip: String? = if (resumeSlide) "walk" else gesture ?: baseClip
        val drawSeconds: Float = if (gesture != null) expressions?.seconds ?: 0f else baseSeconds
        val need: CompanionSignals? = signals?.takeIf { it.isNeed && !reduced && !isUnwell && !isDrawingPostcard }
        if (loom != null && loom.frame >= 0) sprites.drawLoom(canvas, paint, actor, loom)
        else if (dog != null) sprites.drawPickup(canvas, paint, actor, dog, energy, bond)
        else if (balance != null) sprites.drawBalancePlay(canvas, paint, actor, motion, balance, energy, bond)
        else if (need != null) sprites.drawNeed(canvas, paint, actor, need, energy, bond, reactions?.glow ?: 1f)
        else if (chase != null) sprites.drawBallPlay(canvas, paint, actor, chase)
        else if (contact?.pinwheel != null) sprites.drawPinwheelPlay(canvas, paint, actor, contact.pinwheel, contactPainter)
        else if (action != null) {
            sprites.drawInstinct(canvas, paint, actor, action, if (onWeb) web.angleDegrees else 0f)
            if (action.watching && action.wheel == null) {
                travelWheel.toyRotation = toyAngles["pinwheel"] ?: 0f
                if (sprites.gardener != null) travelWheel.draw(canvas, CareSceneAction.PLAY,
                    x + size * .56f, actorY - size * .58f, size * .30f, pet = PetType.TARO)
                else travelWheel.draw(canvas, CareSceneAction.PLAY, x + size * .47f, actorY - size * .14f,
                    size * .24f, pet = PetType.TARO)
            }
        }
        else if (fetching != null) sprites.drawBonePlay(canvas, paint, actor, fetching, energy, bond)
        else if (lighting != null) sprites.drawTreePlay(canvas, paint, actor, lighting, energy, bond)
        else if (climbing != null) sprites.drawTerrarium(canvas, paint, actor, climbing)
        else if (pond != null) sprites.drawPond(canvas, paint, actor, pond)
        else if (lantern != null) sprites.drawLantern(canvas, paint, actor, lantern)
        else if (harp != null) sprites.drawHarp(canvas, paint, actor, harp)
        else if (box != null) sprites.drawBoxPlay(canvas, paint, actor, box)
        else if (sled != null) sprites.drawSled(canvas, paint, actor, sled)
        else if (stone != null) sprites.drawStone(canvas, paint, actor, stone, motion.isFacingLeft)
        else if (focus != null) sprites.drawEncounter(canvas, paint, actor, motion, focus, activeTime * .001f, bond)
        else sprites.draw(canvas, paint, actor, motion, reduced, drawClip, drawSeconds,
            effectSeconds = if (!isEditing && (pet == PetType.LUMI || (pet == PetType.CORGI && !isUnwell && energy > 25)))
                activeTime / 1000f else null, bond = bond,
            light = if (reduced || isUnwell || energy <= 25) 1f else reactions?.glow ?: 1f,
            farewell = if (reduced || isDrawingPostcard || isEditing) null else initiative?.farewell)
        canvas.restore()
        paint.colorFilter = null
        if (dog != null || hop != null || focus != null || furnishing != null || pond != null || flightContact != null) actor.offset(0f, -lift)
        if (lantern != null && lantern.scale < 1f) {
            val shrink = 1f - lantern.scale
            actor.inset(size * .5f * shrink, size * .5f * shrink)
            actor.offset(0f, (size * .5f - lantern.eyeHeight) * shrink)
        }
        if (!reduced && !isEditing && !isDrawingPostcard && !isUnwell && energy > 25 &&
            chase == null && yarn == null && visit == null && motion.activity != CompanionActivity.REST) {
            reactions?.let { com.pixelpals.app.core.visuals.ContextPainter.draw(canvas, pet, it, x, actor.centerY(), size) }
            if (action != null && need == null) {
                com.pixelpals.app.core.visuals.SpecialMomentPainter.drawInstinct(canvas, pet,
                    if (sprites.gardener != null && action.expression?.effect?.emotion == CompanionEmotion.CURIOUS) x + size * .21f else x, actor.centerY() - lift,
                    size, action.expression, action.gesture)
            }
        }
        if (pet == PetType.LUMI && !reduced && routine?.current == RoutineStep.WALK &&
            motion.activity == CompanionActivity.EXPLORE && !motion.isTurning && motion.speed > 0f) {
            LumiMagicPainter.drawTrail(canvas, x, actorY - size * .5f, size, motion.isFacingLeft, activeTime / 1000f)
        }
        canvas.save()
        if (onWeb) canvas.rotate(webAngle, x, actorY - size * .4f)
        if (allowExtras && cosmeticEffect is CosmeticEffect.FloatEffect)
            cosmetics.draw(canvas, cosmeticEffect, actor, if (reduced) 0f else activeTime / 1000f)
        if (canDecorate) accents.front(canvas, x, actor.centerY() - lift, size, effectNow, reduced, viewport = 1000f)
        canvas.restore()
        if (visit == null && motion.activity == CompanionActivity.REST && !isEditing && (reduced || motion.elapsed >= 1.4f))
            dreamPainter.draw(canvas, x, actorY, size, motion.elapsed, reduced)
    }

    private fun drawGrid(canvas: Canvas): Unit {
        // The illustration cells overlap in perspective. Outline only the drop zones.
        for (row in 0 until HomeGrid.ROWS) for (column in 0 until HomeGrid.COLUMNS) {
            slotOutline.set(gridBounds[row * HomeGrid.COLUMNS + column])
            slotOutline.inset(0f, 25f)
            val occupied = placements.any { it.column == column && it.row == row }
            paint.style = Paint.Style.FILL
            paint.color = if (occupied) 0x46342b31 else 0x30fff9de
            canvas.drawRoundRect(slotOutline, 19f, 19f, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 6f
            paint.color = 0x60271c28
            canvas.drawRoundRect(slotOutline, 19f, 19f, paint)
            paint.strokeWidth = 3f
            paint.color = if (occupied) 0xffffcc83.toInt() else 0xe6fffbe7.toInt()
            canvas.drawRoundRect(slotOutline, 19f, 19f, paint)
        }
        paint.style = Paint.Style.FILL
    }

    private fun drawRestPreview(canvas: Canvas) {
        val transform = CompanionRestPreview.transform(
            widthPx = width,
            heightPx = height,
            speciesSize = com.pixelpals.app.core.motion.PetArtworkScale.speciesSize(pet),
        ) ?: return
        canvas.save()
        canvas.translate(width / 2f, transform.groundY)
        canvas.scale(transform.scale, transform.scale)
        canvas.translate(-motion.x, -motion.y)
        drawCompanion(canvas)
        canvas.restore()
    }

    private fun accessibleToy(): HomeDecorationEntity? =
        (storyToy ?: ballSlot ?: yarnPlayToy ?: activeToy())?.takeIf(::supportsToy) ?: placements.firstOrNull(::supportsToy)

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        if (canPointForInstinct() || routine != null && canDiscover()) placements.firstOrNull { canPointTo(it) }?.let {
            val label = context.getString(requireNotNull(DecorationCatalog.find(it.decorationId)).title)
            info.addAction(AccessibilityNodeInfo.AccessibilityAction(R.id.companionInspect,
                context.getString(R.string.home_explore_item, label)))
        }
        currentNeed()?.let {
            info.addAction(AccessibilityNodeInfo.AccessibilityAction(R.id.companionNeed, context.getString(it.signalLabel())))
        }
        val invitation = roomInvitation?.invitationLabel
        if (invitation != null) {
            info.addAction(AccessibilityNodeInfo.AccessibilityAction(
                R.id.companionRoomPlay, context.getString(invitation)))
        } else if (canPlayInRoom() && (star != null || accessibleToy() != null)) {
            info.addAction(AccessibilityNodeInfo.AccessibilityAction(
                R.id.companionRoomPlay, context.getString(R.string.home_room_play)))
        }
    }

    override fun performAccessibilityAction(action: Int, arguments: Bundle?): Boolean {
        if (action == R.id.companionInspect) return placements.firstOrNull { canPointTo(it) }?.let {
            pointToDecoration(it.decorationId)
        } ?: false
        if (action == R.id.companionNeed) return currentNeed()?.let { acceptSignal(it) } ?: false
        if (action != R.id.companionRoomPlay) return super.performAccessibilityAction(action, arguments)
        if (roomInvitation?.answerInvitation() == true) {
            invalidate()
            return true
        }
        if (!canPlayInRoom()) return false
        if (initiative?.story != null && pendingInvitation() != Invitation.GAME) return false
        val spark = star
        if (spark != null && canPlayWithStar()) {
            catchStar(spark)
            return true
        }
        return accessibleToy()?.let { playWithToy(it.decorationId) } ?: false
    }

    private fun canStrokePet(): Boolean {
        if (objectPlay != null || furniture != null) return false
        if (!canPlayInRoom() || deviceRest.shouldRest(preferences.restSchedule)) return false
        if (reactions != null) return expressions?.canStroke(motion) == true
        val action: HomeInstinct = instinct ?: return false
        return !action.active && !motion.isTurning && motion.speed <= 0f && canStartInstinct(false) &&
            (motion.activity == CompanionActivity.OBSERVE || motion.activity == CompanionActivity.GREET) &&
            (pet != PetType.YUKI || !yukiHeat.active) &&
            (pet != PetType.TELA || web.atRestingNode && !web.isHunting && !web.isEating)
    }

    private fun accent(event: CosmeticEffect.Trigger, onLeft: Boolean) {
        if (initiative?.story != null || instinct?.chapter != null) return
        if (accents.motion.trigger(event, onLeft, extraTime)) {
            if (isMotionReduced) accents.motion.touch?.let { postInvalidateDelayed(it.durationMs.toLong()) }
            expediteQuietFrame()
            invalidate()
        }
    }

    /** The store calls this only on a detached-from-game fitting scene. */
    internal fun demonstrateExtra() {
        if (!allowDemonstration || !isPetLoaded) return
        when (val effect = fittingItem?.effect) {
            is CosmeticEffect.TouchEffect -> accent(effect.style.trigger, motion.isFacingLeft)
            is CosmeticEffect.TrailEffect -> {
                sampleTrailUntil = extraTime + effect.style.durationMs
                if (isMotionReduced) postInvalidateDelayed(effect.style.durationMs.toLong())
                accents.motion.clearTrail()
                if (pet == PetType.TELA) sampleWebNode = if (web.currentNodeIndex == 1) 0 else 1
                else motion.visitPoint(if (motion.x < 520f) 750f else 250f, 617f)
                expediteQuietFrame()
                invalidate()
            }
            else -> Unit
        }
    }

    private fun stroke(x: Float, y: Float): Unit {
        if (!stroking) return
        if (!actor.contains(x, y) || !canStrokePet()) {
            stroking = false
            return
        }
        val distance: Float = x - strokeOrigin
        val direction: Int = if (distance > 0) 1 else -1
        if (abs(distance) < actor.width() * .18f || abs(distance) < abs(y - downY)) return
        if (direction == strokeDirection) {
            strokeOrigin = x
            return
        }
        parent?.requestDisallowInterceptTouchEvent(true)
        strokeOrigin = x
        strokeDirection = direction
        strokeAccepted = true
        didMove = true
        val action: HomeInstinct? = instinct
        if (action != null) {
            if (action.reply.offer(CareSceneAction.PET, elapsedRealtime(), direct = true) &&
                reviewSeed == null && onInvitation != null && invitationStatus?.petId == pet.name.lowercase()) {
                preferences.responses(pet).remember(CareSceneOrigin.ROOM, CareSceneAction.PET, answered = false)
            }
        } else if (reactions?.stroke(elapsedRealtime(), true) == true) {
            if (pet == PetType.GINGER) preferences.confirmGingerCorner(false, (motion.x - 140f) / 720f)
            responses?.remember(CareSceneOrigin.ROOM, CareSceneAction.PET, pendingInvitation() == Invitation.CUDDLE)
            clearInvitation(acknowledge = true)
            expressions?.cancel()
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (restPreview) return false
        if (width == 0 || height == 0) return false
        if (isPaused) return false
        if (fittingItem != null) {
            if (event.actionMasked == MotionEvent.ACTION_UP && event.eventTime - event.downTime < 1500L) demonstrateExtra()
            return true
        }
        val x: Float = event.x / width * 1000
        val y: Float = event.y / height * 760
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            // A second tap on the active prop must not open the pet or decoration underneath.
            if (signatureVisit?.busyAt(x, y) == true) {
                cancelRoomTouch()
                return true
            }
            val dog = pickup
            if (dog != null && !dog.held && dog.height > 0f && canPickUpDog()) {
                if (!actor.contains(x, y)) return false
                roomTouchActive = true
                dog.start(x, y, event.eventTime)
                parent?.requestDisallowInterceptTouchEvent(true)
                return true
            }
            if (dog != null) finishPickup()
            canLift = false
            removeCallbacks(liftDog)
            roomTouchActive = true
            encounter.cancel()
            expediteQuietFrame()
        } else if (!roomTouchActive) return false
        if (event.actionMasked == MotionEvent.ACTION_UP) roomTouchActive = false
        // Keep ownership even if the invitation times out under the finger.
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            pressedInvitation = roomInvitation?.takeIf { it.invitationContains(x, y) }
        }
        pressedInvitation?.let { visit ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> { downX = x; downY = y; didMove = false }
                MotionEvent.ACTION_MOVE -> if (hypot(x - downX, y - downY) > 20f) didMove = true
                MotionEvent.ACTION_UP -> {
                    pressedInvitation = null
                    if (!didMove && event.eventTime - event.downTime < android.view.ViewConfiguration.getLongPressTimeout() &&
                        roomInvitation === visit && visit.invitationContains(x, y) && visit.answerAt(x, y)) invalidate()
                }
                MotionEvent.ACTION_CANCEL -> cancelRoomTouch()
            }
            return true
        }
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (memory?.active?.special != null) clearInvitation()
                reactions?.interrupt()
                routine?.interrupt()
                instinct?.reply?.clear()
                if (instinct?.gesture != null || instinct?.flight != null || instinct?.expression != null) instinct?.cancel()
                downX = x; downY = y; didMove = false
                pressedStory = null
                pressedSignal = currentSignal()?.takeIf { initiative?.story == null && signalPainter?.contains(x, y, signals) == true }
                if (pressedSignal != null) {
                    stroking = false
                    return true
                }
                pressedStar = star?.takeIf { canPlayWithStar() && hypot(x - it.x, y - it.y) <= 68f }
                if (pressedStar != null || storyBounds.contains(x, y)) pressedStory = initiative?.story?.ticket?.id
                pressedBall = visiblePlay?.let { play ->
                    play.item.takeIf { objectBounds(it).contains(x - play.dx, y - play.dy) }
                } ?: ballSlot?.takeIf {
                    ballPlay?.let { play -> hypot(x - play.ballX, y - play.ballY) <= CorgiBallPlay.BALL_RADIUS } == true
                } ?: yarnPlayToy?.takeIf { toy ->
                    val slot = objectBounds(toy)
                    yarnPlay?.let { hypot(x - it.ballX, y - it.ballCenterY(slot.centerY())) <= slot.width() / 2 } == true
                }
                dragged = pendingPlacement?.let { HomeDecorationEntity(pet.name.lowercase(), it, 2, 1) } ?: if (isEditing) placements.lastOrNull { objectBounds(it).contains(x, y) } else null
                stroking = actor.contains(x, y) && canStrokePet() &&
                    pressedStory == null && pressedBall == null && pressedStar == null && ballPlay == null && yarnPlay == null
                strokeOrigin = x
                strokeDirection = 0
                strokeAccepted = false
                canLift = actor.contains(x, y) && pressedBall == null && pressedStory == null &&
                    dragged == null && canPickUpDog() && placements.none { objectBounds(it).contains(x, y) }
                if (canLift) postDelayed(liftDog, android.view.ViewConfiguration.getLongPressTimeout().toLong())
                dragX = x; dragY = y
                if (dragged != null) parent?.requestDisallowInterceptTouchEvent(true)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (canLift && event.eventTime - event.downTime >= android.view.ViewConfiguration.getLongPressTimeout())
                    startPickup(event.eventTime)
                pickup?.let { it.move(x, y, event.eventTime); invalidate(); return true }
                if (canLift && hypot(x - downX, y - downY) > 20f) {
                    canLift = false
                    removeCallbacks(liftDog)
                }
                stroke(x, y)
                if (hypot(x - downX, y - downY) > 20f) didMove = true
                if (dragged != null) { dragX = x; dragY = y; invalidate() }
            }
            MotionEvent.ACTION_UP -> {
                canLift = false
                removeCallbacks(liftDog)
                pickup?.let {
                    it.release()
                    parent?.requestDisallowInterceptTouchEvent(false)
                    invalidate()
                    return true
                }
                if (strokeAccepted && actor.contains(x, y) && !isEditing && !isTravelling) {
                    accent(CosmeticEffect.Trigger.STROKE, x < actor.centerX())
                }
                strokeAccepted = false
                stroking = false
                val item: HomeDecorationEntity? = dragged
                dragged = null
                parent?.requestDisallowInterceptTouchEvent(false)
                pressedSignal?.let {
                    pressedSignal = null
                    if (!didMove && signalPainter?.contains(x, y, signals) == true) acceptSignal(it)
                    return true
                }
                if (item != null && (didMove || pendingPlacement != null)) {
                    val slot: Pair<Int, Int> = placementSlot(x, y)
                    if (canPlace(item.decorationId, slot)) {
                        pendingPlacement = null
                        selectedPlacement = null
                        onEditSelectionChanged?.invoke(null)
                        onPlace?.invoke(item.decorationId, slot.first, slot.second)
                    } else {
                        android.widget.Toast.makeText(context, R.string.home_occupied, android.widget.Toast.LENGTH_SHORT).show()
                        announceForAccessibility(context.getString(R.string.home_occupied))
                    }
                } else if (item != null && isEditing) {
                    // A tap on a placed object selects it; the next tap on a free
                    // spot moves it there without opening a modal dialog.
                    pendingPlacement = null
                    selectedPlacement = item
                    onEditSelectionChanged?.invoke(item.decorationId)
                    announceForAccessibility(context.getString(if (HomeGrid.full(placements))
                        R.string.home_full_selected else R.string.home_decorate_selected_announcement))
                } else if (!didMove) {
                    val selected: HomeDecorationEntity? = selectedPlacement
                    if (isEditing) {
                        if (selected != null) {
                            val slot: Pair<Int, Int> = placementSlot(x, y)
                            if (canPlace(selected.decorationId, slot)) {
                                selectedPlacement = null
                                onEditSelectionChanged?.invoke(null)
                                onPlace?.invoke(selected.decorationId, slot.first, slot.second)
                            } else {
                                android.widget.Toast.makeText(context, R.string.home_occupied, android.widget.Toast.LENGTH_SHORT).show()
                                announceForAccessibility(context.getString(R.string.home_occupied))
                            }
                        }
                    } else {
                        val runId = pressedStory
                        pressedStory = null
                        if (runId != null) {
                            if (initiative?.acceptsStory(runId, invitationStatus) == true) {
                                pressedStar?.let(::catchStar) ?: storyToy?.let { playWithToy(it.decorationId) }
                            }
                            return true
                        }
                        val spark: PointF? = pressedStar
                        if (spark != null) {
                            pressedStar = null
                            catchStar(spark)
                            return true
                        }
                        val held = event.eventTime - event.downTime >= android.view.ViewConfiguration.getLongPressTimeout()
                        if (!held && signatureVisit?.bone?.answer(x, y) == true) {
                            invalidate()
                            return true
                        }
                        if (held && pressedBall == null) {
                            val target = placements.lastOrNull { objectBounds(it).contains(x, y) }
                            if (target != null && FurnitureVisit.accepts(target, pet)) {
                                visitFurniture(target)
                                return true
                            }
                        }
                        val fly: Int = if (pet == PetType.TELA && !isTravelling && showPet)
                            web.flies.indexOfFirst {
                                val flyY: Float = signatureVisit?.loom?.flyY(it) ?: it.y
                                flyY >= 0f && hypot(x - it.x, y - flyY) <= 65f
                            } else -1
                        if (fly >= 0 && web.isFlyVisible(fly)) {
                            onWebHuntRequested?.invoke(fly)
                            invalidate()
                            return true
                        }
                        // Tela's web is drawn in front of every decoration. A shelf
                        // behind her body must not take a tap intended for her.
                        if (pet == PetType.TELA && !held && pressedBall == null &&
                            actor.contains(downX, downY) && actor.contains(x, y)) {
                            performClick()
                            return true
                        }
                        val hit: HomeDecorationEntity? = pressedBall?.takeIf { it in placements } ?:
                            placements.lastOrNull { it != storyToy && it != ballSlot && it != yarnPlayToy &&
                                decorationScale(it) == 1f && objectBounds(it).contains(x, y) }
                        val definition: Decoration? = hit?.let { DecorationCatalog.find(it.decorationId) }
                        if (definition != null) {
                            if (!pointToDecoration(definition.id)) onObject?.invoke(definition)
                        } else if (pet == PetType.GINGER && x in GingerCatTree.IMAGE_LEFT..GingerCatTree.IMAGE_RIGHT &&
                            y in GingerCatTree.IMAGE_TOP..GingerCatTree.IMAGE_BOTTOM && !actor.contains(x, y)) {
                            exploreTree()
                        } else if (pet != PetType.GINGER && !actor.contains(x, y) &&
                            signatureSpot.contains(x, y, if (pet == PetType.PATITO)
                                PatitoPondPlay.widthFor(signatureSpot) else signatureSpot.width)) {
                            useSignature()
                        } else if (!isTravelling && (pet != PetType.CORGI ||
                                actor.contains(downX, downY) && actor.contains(x, y))) performClick()
                    }
                }
                invalidate()
            }
            MotionEvent.ACTION_CANCEL -> {
                cancelRoomTouch()
                invalidate()
            }
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        if (!isEditing && !isTravelling && showPet) {
            if (actor.contains(downX, downY) && !isUnwell) accent(CosmeticEffect.Trigger.TAP, downX < actor.centerX())
            onPet?.invoke()
        }
        return true
    }
    private fun cancelTick() {
        frameClock.cancel()
        lastFrame = 0
    }

    private fun expediteQuietFrame() = frameClock.expedite()

    internal fun quietFrameDelayMs(): Long {
        if (settlingToy != null || yukiHeat.active || accents.motion.active(extraTime)) return 0L
        // The web owns active movement. Only a settled nap can use the slower rest cadence.
        if (pet == PetType.TELA && (motion.activity != CompanionActivity.REST || web.isHunting)) return 0L
        if (signatureVisit != null || furniture != null || encounter.active || objectPlay != null || (!CompanionBond.supports(pet) && instinct == null) || instinct?.active == true ||
            !isPetLoaded || loadingPet || restPreview ||
            previewTimeScale != 1f || treeVisit != null || ballPlay != null || yarnPlay != null ||
            requestedToy != null || starCaughtAt != null || stroking || returningPet != null ||
            expressionClip != null || reactions?.canRespond == false || signals?.action != null ||
            initiative?.presenting == true || memory?.active != null || routine?.blocksAmbient == true) return 0L
        return motion.quietFrameDelayMs()
    }
    fun pause(): Unit {
        accents.motion.reset()
        instinct?.onHostHidden()
        cancelRoomTouch()
        initiative?.handOff()
        if (requestedToy != null || furniture != null || signatureVisit != null || treeVisit != null) stopToyPlay()
        reactions?.leave()
        endVisit()
        clearInvitation()
        settlingToy = null
        if (!isPaused && isPetLoaded && !restPreview) absence.hide(elapsedRealtime())
        isPaused = true
        cancelTick()
    }
    fun resume(): Unit {
        if (absence.consumeReturn(elapsedRealtime()) && HomeExpressions.supports(pet) &&
            memory?.hasLongAbsence() != true && reactions?.hasWelcome(elapsedRealtime()) != true) {
            expressions?.cancel()
            returningPet = pet
        }
        isPaused = false
        nextTemperatureRead = 0L
        schedule()
    }
    private fun schedule() {
        if (isPaused || !isAttachedToWindow || windowVisibility != VISIBLE || !isShown) return
        val adult = currentStage == PetStage.ADULT
        val outfit = locomotion?.atlasOutfit
        val dressedSpider = adult && (outfit == AtlasOutfit.CLOCKMAKER || outfit == AtlasOutfit.SEAMSTRESS)
        val detailedTravel = adult && (outfit == AtlasOutfit.MESSENGER || locomotion?.coquette?.look == PetLook.PAINTER)
        val interval = when {
            !showPet -> 60_000L
            isMotionReduced || isTravelling || isEditing -> 1000L
            else -> {
                val interacting = roomTouchActive || pickup != null || stroking || requestedToy != null || ballPlay != null ||
                    yarnPlay != null || objectPlay != null || settlingToy != null || treeVisit != null || furniture != null ||
                    signatureVisit != null || encounter.active || starCaughtAt != null || yukiHeat.active ||
                    web.isHunting || motion.isTurning || motion.isPreparing ||
                    motion.activity == CompanionActivity.PLAY || motion.activity == CompanionActivity.WAKE ||
                    expressionClip != null || instinct?.active == true
                // Keep the start of the greeting, turns and rapid movement at full cadence.
                val calm = pet == PetType.TELA || (FrameCadence.calmTravel(motion.speed, profile.tempo, detailedTravel) &&
                    (motion.activity != CompanionActivity.GREET || motion.elapsed >= .55f))
                // Between edges only the wings and the idle pose change. Never slow a turn or a hunt.
                val restingOnWeb = pet == PetType.TELA && web.atRestingNode && !restPreview &&
                    !loadingPet && isPetLoaded && !web.isEating && initiative?.presenting != true &&
                    signals?.action == null && memory?.active == null && returningPet == null
                FrameCadence.homeInterval(quietFrameDelayMs(), interacting, calm,
                    restingOnWeb && !accents.motion.active(extraTime),
                    animateWebPause = dressedSpider && motion.activity != CompanionActivity.REST)
            }
        }
        frameClock.schedule(interval, alignAmbient = dressedSpider || equipment.animated?.pilot == true ||
            accents.motion.active(extraTime))
    }
    override fun onAttachedToWindow(): Unit { super.onAttachedToWindow(); schedule() }
    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        if (!hasWindowFocus) {
            accents.motion.reset()
            if (canLift || pickup != null || strokeAccepted) cancelRoomTouch()
        }
    }
    // A parent can hide the room without changing the window or the Activity lifecycle.
    // Re-arm the single tick on return, but never override an explicit pause.
    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        if (!isVisible) {
            accents.motion.reset()
            if (canLift || pickup != null || strokeAccepted) cancelRoomTouch()
            encounter.cancel()
            if (objectPlay != null || furniture != null || signatureVisit != null || treeVisit != null) stopToyPlay()
            cancelTick()
        } else if (isPetLoaded) schedule()
    }

    override fun onWindowVisibilityChanged(visibility: Int): Unit {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == VISIBLE) schedule() else {
            accents.motion.reset()
            cancelRoomTouch()
            instinct?.onHostHidden()
            initiative?.handOff()
            if (requestedToy != null || furniture != null || signatureVisit != null || treeVisit != null) stopToyPlay()
            endVisit()
            clearInvitation()
            cancelTick()
        }
    }
    override fun onDetachedFromWindow(): Unit {
        accents.motion.reset()
        cancelRoomTouch()
        if (ballPlay?.leap != null) finishBallPlay()
        instinct?.onHostHidden()
        endVisit()
        clearInvitation()
        cancelTick()
        super.onDetachedFromWindow()
    }
}
