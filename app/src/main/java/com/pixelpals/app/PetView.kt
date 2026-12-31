package com.pixelpals.app

import com.pixelpals.app.core.visuals.BomberoSheets

import com.pixelpals.app.data.catalog.CosmeticEffect
import com.pixelpals.app.feature.home.ExtraMotionPainter

import com.pixelpals.app.core.motion.DisplayFrameClock
import com.pixelpals.app.core.motion.PetArtworkScale
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.text.TextPaint
import android.text.TextUtils
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.DisplayMetrics
import android.util.Log
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowInsets
import android.view.WindowManager
import android.view.accessibility.AccessibilityNodeInfo
import androidx.core.content.ContextCompat
import com.pixelpals.app.core.analytics.AnalyticsTracker
import com.pixelpals.app.core.care.scene.CareSceneResult
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.care.scene.CareSceneMode
import com.pixelpals.app.core.care.scene.CareSceneOrigin
import com.pixelpals.app.core.care.scene.CareScenePhase
import com.pixelpals.app.core.care.scene.CareSceneRequest
import com.pixelpals.app.core.care.scene.CarePoint
import com.pixelpals.app.core.care.scene.CorgiFetchMotion
import com.pixelpals.app.core.care.scene.CorgiFetchPlan
import com.pixelpals.app.core.domain.PetState
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.stage.PetStageRegistry
import com.pixelpals.app.core.motion.MotionEngine
import com.pixelpals.app.core.motion.DefaultPetRandom
import com.pixelpals.app.core.motion.PetRandom
import com.pixelpals.app.core.motion.CompanionAbsence
import com.pixelpals.app.core.motion.BondMoment
import com.pixelpals.app.feature.home.CompanionBond
import com.pixelpals.app.core.motion.InstinctClock
import com.pixelpals.app.core.motion.PauseGesture
import com.pixelpals.app.core.motion.PauseRoutine
import com.pixelpals.app.feature.home.InstinctExpression
import com.pixelpals.app.feature.home.InteractionReply
import com.pixelpals.app.feature.home.EmotionalEffect
import com.pixelpals.app.feature.home.CompanionEmotion
import com.pixelpals.app.feature.home.CompanionRitual
import com.pixelpals.app.feature.overlay.behavior.GingerBehavior
import com.pixelpals.app.feature.home.CompanionSignals
import com.pixelpals.app.feature.home.CompanionResponses
import com.pixelpals.app.feature.home.SignalPainter
import com.pixelpals.app.feature.home.signalLabel
import com.pixelpals.app.feature.home.ContextReactions
import com.pixelpals.app.feature.home.ContextPose
import com.pixelpals.app.feature.home.ContextCue
import com.pixelpals.app.feature.home.Reunion
import com.pixelpals.app.core.visuals.PetStageVisuals
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.core.visuals.ContextPainter
import com.pixelpals.app.feature.home.CompanionGreetings
import com.pixelpals.app.feature.home.CompanionInitiative
import com.pixelpals.app.feature.home.Invitation
import com.pixelpals.app.feature.home.CompanionMemory
import com.pixelpals.app.feature.home.CompanionTraits
import com.pixelpals.app.feature.home.DailyRoutine
import com.pixelpals.app.feature.home.DecorationPresentation
import com.pixelpals.app.feature.overlay.behavior.DesktopDiscovery
import com.pixelpals.app.feature.home.LearnedPersonality
import com.pixelpals.app.feature.home.FamiliarGesture
import com.pixelpals.app.core.motion.PetBounds
import com.pixelpals.app.core.motion.PetGestureConfig
import com.pixelpals.app.core.motion.PetGestureRecognizer
import com.pixelpals.app.core.motion.PetGestureType
import com.pixelpals.app.core.motion.PetPhysics
import com.pixelpals.app.core.motion.PhysicsBody
import com.pixelpals.app.core.motion.PhysicsEvent
import com.pixelpals.app.core.motion.PhysicsProfile
import com.pixelpals.app.core.services.AppServices
import com.pixelpals.app.core.review.PendingReviewMomentStore
import com.pixelpals.app.core.review.ReviewMoment
import com.pixelpals.app.core.review.completedCareMoment
import com.pixelpals.app.data.repository.PetProgress
import com.pixelpals.app.data.repository.PixelPalsRepository
import com.pixelpals.app.feature.overlay.behavior.*
import com.pixelpals.app.feature.care.CorgiDesktopCare
import com.pixelpals.app.feature.care.PetCare3dPreview
import com.pixelpals.app.feature.care.CorgiFetchFrame
import com.pixelpals.app.feature.care.DesktopCarePlayback
import com.pixelpals.app.feature.care.GingerDesktopCare
import com.pixelpals.app.feature.care.GingerYarnDesktopFrame
import com.pixelpals.app.feature.care.GingerYarnDesktopPlan
import com.pixelpals.app.feature.care.SpeciesDesktopCare
import com.pixelpals.app.status.CareAction
import com.pixelpals.app.status.PetMood
import com.pixelpals.app.status.PetPersonality
import com.pixelpals.app.status.PetStatusSnapshot
import com.pixelpals.app.feature.treasure.TreasureDiscoveryResult
import com.pixelpals.app.feature.treasure.TreasureSymbol
import com.pixelpals.app.notifications.PetCareNotificationManager
import com.pixelpals.app.notifications.PetCareNotificationScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.*
import kotlin.random.Random

@SuppressLint("ViewConstructor")
class PetView(
    context: Context,
    override var screenWidth: Int,
    override var screenHeight: Int,
    override val petSpriteSize: Int,
    override val petType: PetType,
    override val petStage: PetStage = PetStageRegistry.stageOf(petType),
    private val motionRandom: PetRandom = DefaultPetRandom(),
    private val onTelaSilkChanged: (com.pixelpals.app.feature.overlay.behavior.TelaSilkState?) -> Unit = {},
    private val onTelaCornerWebChanged: (com.pixelpals.app.feature.overlay.behavior.TelaCornerWebState?) -> Unit = {},
) : View(context), PetViewBridge {
    private val progress = PetProgress(context)
    private val repository: PixelPalsRepository = AppServices.repository(context)
    private val analytics: AnalyticsTracker = AppServices.analytics(context)
    private val uiScope = CoroutineScope(Dispatchers.Main + Job())
    private val scheduledSleepDelegate: Lazy<com.pixelpals.app.feature.home.ScheduledPetSleep> = lazy {
        com.pixelpals.app.feature.home.ScheduledPetSleep(context, petType, uiScope, petStage)
    }
    private val scheduledSleep: com.pixelpals.app.feature.home.ScheduledPetSleep by scheduledSleepDelegate
    private var companionHome: com.pixelpals.app.database.CompanionHomeEntity? = null
    private var companionTraits = CompanionTraits(1f, 1f)
    internal val personality: LearnedPersonality
        get() = memory?.takeIf { it.pet == petType }?.personality ?: LearnedPersonality.initial
    internal var memory: CompanionMemory? = null
    private var statusLoaded = false
    internal val reactions: ContextReactions? = ContextReactions.create(petType, petStage)?.also {
        it.growth = { memory?.growth() }
    }
    internal var signals: CompanionSignals? = if (reactions != null) CompanionSignals(petType, petStage) else null
        set(value) {
            field = value
            (behaviorLazy as? BaseBehavior)?.signals = value
        }
    private val signalPainter: SignalPainter? = if (signals != null) SignalPainter(petType) else null
    private var contextMinute: Long = -1L
    private var contextHour: Int = 0
    fun setCompanionHome(home: com.pixelpals.app.database.CompanionHomeEntity?,
                         moments: List<com.pixelpals.app.database.CompanionJournalEntity>? = null) {
        if (moments != null) {
            val visit = memory ?: CompanionMemory(petType, companionPreferences).also { memory = it }
            visit.history = moments
            instinctClock?.idle?.learned = visit.personality.preferredActivity
        }
        companionHome = home
        val selected = home?.takeIf { it.petId == petType.name.lowercase() }?.desktopObject
        if (discovery == null && !selected.isNullOrBlank()) discovery = DesktopDiscovery(context, petType, uiScope)
        discovery?.select(selected, routine)
        companionTraits = personality.movement(CompanionTraits.derive(petType, home, petStatus.bond))
    }
    internal val isMotionReduced: Boolean get() = companionPreferences.reducedMotion
    private val companionPreferences = com.pixelpals.app.feature.home.CompanionPreferences(context)
    internal val responses: CompanionResponses? = if (reactions == null) null else companionPreferences.responses(petType)
    internal val routine = if (CompanionBond.supports(petType)) DailyRoutine(petType, petStage) {
        memory?.recall()?.takeIf { it.isRitual }?.action
    }.also {
        it.sharedHabit = { memory?.sharedHabit() }
        it.growth = { memory?.growth() }
        it.claimEmotion = { play -> responses?.emotions?.claim(CareSceneOrigin.OVERLAY, play) }
    } else null
    internal val routineToy = if (petType == PetType.CORGI || petType == PetType.GINGER)
        RoutineToy(context, petType, uiScope) else null
    internal var discovery: DesktopDiscovery? = if (routine != null) DesktopDiscovery(context, petType, uiScope) else null
        private set
    private var pressedObject: String? = null
    private var pressedStory: Long? = null

    private fun rememberDesktopSpot(inspecting: Boolean = false) {
        val stationary: Boolean = state == PetState.IDLE ||
            (inspecting && petType == PetType.LUMI && state == PetState.INTERACTING)
        if (routine == null || bounds.width <= 0 || !stationary) return
        val x = getWindowParams()?.x ?: return
        companionPreferences.rememberSpot(petType, true, x.toFloat() / bounds.width)
        (behavior as? BaseBehavior)?.favoriteSpot = companionPreferences.favoriteSpot(petType, true)
    }
    private val dreamPainter = com.pixelpals.app.feature.care.PetDreamPainter(use3d = true)
    private var dreamSeconds: Float = 0f
    private var desktopCare: DesktopCarePlayback? = null
    private val lumiStar = if (petType == PetType.LUMI) LumiDesktopStar(resources.displayMetrics.density) else null
    private var pressedStar = false
    private var careBaselineOffsetY: Float = petSpriteSize * .46f
    private var activeSecondsAccumulator = 0f
    private var ambientBubbleCooldown = 12f
    private var lastFrameTimeNanos = 0L
    private var lastTimeWindowKey = ""
    private var lastTimeGreetingCheckAt = 0L

    private val motionEngine = MotionEngine()
    private var physicsBody: PhysicsBody? = null
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    private val minimumFlingVelocity = ViewConfiguration.get(context).scaledMinimumFlingVelocity.toFloat()
    private val maximumFlingVelocity = ViewConfiguration.get(context).scaledMaximumFlingVelocity.toFloat()
    private val gestureRecognizer = PetGestureRecognizer(
        PetGestureConfig(
            touchSlopPx = touchSlop,
            minimumFlingVelocityPxPerSecond = minimumFlingVelocity,
            longPressTimeoutMillis = ViewConfiguration.getLongPressTimeout().toLong(),
        )
    )
    private var velocityTracker: VelocityTracker? = null
    private var isTouchPending = false
    private var behaviorOwnsTouch = false
    private val holdRunnable: Runnable = Runnable {
        if (!isTouchPending) return@Runnable
        val gesture = gestureRecognizer.onTime(android.os.SystemClock.uptimeMillis())
        if (gesture.type != PetGestureType.HOLD_STARTED) return@Runnable
        isTouchPending = false
        clearInvitation(acknowledge = true)
        performAffection { behavior?.onHold() }
    }

    override var state = PetState.IDLE
    override var currentFrame = 0
    override var animScaleX = 1f
    override var animScaleY = 1f
    override var animOffsetX = 0f
    override var animOffsetY = 0f
    override var animRotation = 0f
    override var animAlpha = 1f
    override var animColorFilter: ColorFilter? = null
    override var cosmeticColorFilter: ColorFilter? = null
    override var petStatus: PetStatusSnapshot = PetStatusSnapshot(
        petId = petType.name.lowercase(),
        health = 92,
        energy = 78,
        hunger = 72,
        hygiene = 84,
        bond = 0,
        mood = PetMood.HAPPY,
        careStreakDays = 0,
        softCurrency = 0,
        dominantSuggestion = CareAction.CHECK_IN,
        memoriesUnlocked = 0
    )
    override val petPersonality: PetPersonality = repository.getPersonality(petType)

    /**
     * Normaliza el tamaño visible de todos los pets al de Moki (referencia):
     * cada sprite ocupa un % distinto del alto de su frame (Moki perch 80%,
     * Corgi idle 81%, Bloop idle 72%...), así que sin esto se ven de tamaños
     * distintos en pantalla. Factor = occMoki / occIdleDelPet (0.802 / occ).
     * Solo afecta al DIBUJO. Ocupaciones medidas con bbox de alfa (PIL).
     */
    private val bodySize = petSpriteSize * PetArtworkScale.speciesSize(petType, petStage)
    override val spriteScale: Float = PetArtworkScale.forPet(petType, petStage)

    /**
     * Fracción de contenido del frame IDLE de cada pet (medida con bbox de alfa).
     * Referencia para la normalización por frame: ningún frame se dibuja más alto
     * que el idle (los estiramientos se comprimen; las posturas bajas se mantienen).
     */
    override val spriteIdleContentFraction: Float = when (petType) {
        PetType.MOKI -> 0.8021f         // perch (idx 0)
        PetType.CORGI -> 0.8047f        // REST (idx 6)
        PetType.BLOOP -> 0.7214f        // flotando (idx 0)
        PetType.ANGEL -> 0.9167f        // hover (idx 0)
        PetType.GINGER -> 0.9167f       // sit (idx 0)
        PetType.DIABLILLO -> 0.875f     // idle (idx 0)
        PetType.PATITO -> 0.5951f       // ciclo natación (idx 0)
        PetType.YUKI -> 0.8906f         // idle Pixar opaco (idx 0), atlas 3D premium
        PetType.TARO -> 0.8633f         // idle tortuga (idx 0), hoja nueva importada
        PetType.MENTA -> 0.8828f         // idle serpiente Pixar (idx 0), atlas 3D premium
        PetType.TELA -> 0.9102f         // idle araña Pixar (idx 0), atlas 3D premium
        PetType.LUMI -> 0.8333f         // idle Lumi V2 (idx 0)
    }

    /**
     * Fracción de contenido (alto) de cada frame, índice = frame del pet.
     * Medidas PIL sobre los assets actuales (ver tools/normalize_frames.py).
     * Se usa junto a [spriteIdleContentFraction] para que los frames de animación
     * "estirados" (patito frames 4/9, corgi caminando) no se
     * dibujen más altos que el idle. Las posturas bajas (squash, sniff, dormir,
     * gatear) se mantienen a su tamaño natural.
     */
    override val spriteFrameContentFractions: FloatArray = when (petType) {
        PetType.CORGI -> floatArrayOf(0.7018f, 0.7018f, 0.6693f, 0.4818f, 0.737f, 0.7096f, 0.8047f, 0.8047f, 0.7943f, 0.5807f, 0.8099f, 0.8542f, 0.7956f, 0.8281f)
        PetType.BLOOP -> floatArrayOf(0.7214f, 0.7083f, 0.6016f, 0.8451f, 0.7227f, 0.7227f, 0.6758f)
        PetType.PATITO -> floatArrayOf(0.5951f, 0.5846f, 0.4609f, 0.3594f, 0.7982f, 0.6419f, 0.7031f, 0.681f, 0.6823f, 0.7982f)
        PetType.DIABLILLO -> floatArrayOf(0.875f, 0.8568f, 0.875f, 0.8607f, 0.862f, 0.8529f, 0.8503f, 0.8646f, 0.8646f, 0.8672f)
        PetType.MOKI -> floatArrayOf(0.8021f, 0.8021f, 0.8021f, 0.8021f, 0.4401f, 0.4193f, 0.4167f, 0.4271f, 0.362f, 0.5651f, 0.7292f, 0.7292f, 0.8021f, 0.4583f, 0.3281f, 0.3411f, 0.8021f, 0.4427f, 0.8021f, 0.3568f)
        PetType.ANGEL -> floatArrayOf(0.9167f, 0.9167f, 0.9167f, 0.7891f, 0.9167f, 0.9167f, 0.7266f, 0.8802f, 0.9167f, 0.9167f, 0.9167f, 0.9167f, 0.9167f, 0.8724f, 0.9167f, 0.9167f)
        PetType.GINGER -> floatArrayOf(0.9167f, 0.9167f, 0.5703f, 0.6484f, 0.6536f, 0.6615f, 0.6667f, 0.6615f, 0.2682f, 0.3229f, 0.2812f, 0.3542f, 0.4531f, 0.4245f, 0.6432f, 0.5365f)
        PetType.YUKI -> floatArrayOf(0.8906f, 0.8984f, 0.8789f, 0.8984f, 0.8281f, 0.8086f, 0.7461f, 0.7930f, 0.8008f, 0.8047f, 0.8008f, 0.8125f, 0.7422f, 0.7969f, 0.7773f, 0.8125f)
        PetType.TARO -> floatArrayOf(0.8633f, 0.8594f, 0.8516f, 0.8125f, 0.8359f, 0.8477f, 0.6758f, 0.6484f, 0.9062f, 0.8789f, 0.8398f, 0.8711f, 0.7656f, 0.7578f, 0.7812f, 0.7656f)
        PetType.MENTA -> floatArrayOf(0.8516f, 0.8516f, 0.8320f, 0.8242f, 0.4141f, 0.4102f, 0.4102f, 0.4141f, 0.4102f, 0.4219f, 0.4102f, 0.4102f, 0.8516f, 0.8516f, 0.8320f, 0.8438f)
        PetType.TELA -> floatArrayOf(0.9102f, 0.9102f, 0.8945f, 0.8984f, 0.6875f, 0.7188f, 0.8164f, 0.7109f, 0.5469f, 0.7305f, 0.7422f, 0.7500f, 0.4648f, 0.5508f, 0.7578f, 0.6211f)
        PetType.LUMI -> floatArrayOf(
            0.8333f, 0.8333f, 0.8333f, 0.8333f,
            0.8203f, 0.8021f, 0.7891f, 0.7865f,
            0.8333f, 0.8255f, 0.7917f, 0.8229f,
            0.8333f, 0.8333f, 0.8333f, 0.8333f,
            0.6797f, 0.7917f, 0.7161f, 0.8125f,
            0.7292f, 0.7526f, 0.7839f, 0.7630f,
            0.8333f, 0.8333f, 0.8333f, 0.8281f,
            0.7708f, 0.8333f, 0.8333f, 0.8333f,
            0.7969f, 0.5833f, 0.6016f, 0.5938f,
            0.8333f, 0.8333f, 0.8333f, 0.8333f,
        )
    }

    /** Cosmético equipado de este pet (efectos que envuelven, sin alineación). */
    private var equippedCosmetic: com.pixelpals.app.data.catalog.Cosmetic? = null
    private val accents = ExtraMotionPainter(petType)
    private var cosmeticClock = 0f
    private fun accent(event: CosmeticEffect.Trigger, onLeft: Boolean) {
        if (desktopCare?.isActive == true || scheduledSleep.active || needsQuiet ||
            initiative?.story != null || instinctStory?.chapter != null) return
        if (accents.motion.trigger(event, onLeft, android.os.SystemClock.uptimeMillis())) {
            frameClock.expedite()
            invalidate()
        }
    }

    private var treasureEffectScaleX = 1f
    private var treasureEffectScaleY = 1f
    private var treasureEffectOffsetX = 0f
    private var treasureEffectOffsetY = 0f
    private var treasureEffectRotation = 0f
    override val renderScaleX: Float get() = (if (instinctExpression?.facesLeft == true) -animScaleX else animScaleX) * treasureEffectScaleX
    override val renderScaleY: Float get() = animScaleY * treasureEffectScaleY
    private val pauseTilt: Float get() = (pauseRoutine?.gesture?.tilt ?: 0f) * animScaleX
    // Compensate for rotating around the cell centre instead of the coil's base.
    override val renderOffsetX: Float get() = animOffsetX + treasureEffectOffsetX +
        if (pauseTilt == 0f) 0f else sin(pauseTilt * PI.toFloat() / 180f) * petSpriteSize * spriteScale * .4f
    private var fingerLift: Float = 0f
    private var fingerTilt: Float = 0f
    override val renderOffsetY: Float get() = animOffsetY + treasureEffectOffsetY -
        (if (state == PetState.DRAGGING) fingerLift else 0f)
    override val renderRotation: Float get() = animRotation + treasureEffectRotation + pauseTilt +
        (if (state == PetState.DRAGGING) fingerTilt else 0f)
    override var velocityX = 0f
    override var velocityY = 0f
    override var windowX: Int = 0
    override var windowY: Int = 0

    override var topSystemInsetPx: Int = 0
    override var bottomSystemInsetPx: Int = 0

    // Emoji bubble (emoticons de avisos/interacción).
    private var bubbleText: String? = null
    private var bubbleTimer: Float = 0f
    private var bubbleAlpha: Float = 0f
    private val bubbleDurationMs = 2200f
    private var treasureReactionTimer = 0f
    private val treasureReactionDuration = 0.95f
    private val bubbleSymbolBounds = RectF()
    private val reactionPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val palette = com.pixelpals.app.core.visuals.CompanionPalette.forPet(petType, petStage)

    // The logical sprite stays on screen, but the transparent part of its window can
    // extend past the edge. Keep reactions on the inside, away from the cloud's tail.
    private fun reactionCenterX(halfWidth: Float, margin: Float): Float {
        val inset = halfWidth + margin
        return if (windowX + petSpriteSize + cosmeticInset > screenWidth) inset else width - inset
    }

    /** Give transparent emoji a consistent light surface, even over photographs or white wallpaper. */
    private fun badgeMargin(radius: Float): Float = maxOf(2f, radius * .11f) +
        if (useLocalMotion || pilotMotion) PetFramePacingPolicy.localMoveLimit(cosmeticInset, petSpriteSize) else 0

    private fun drawReactionBacking(canvas: Canvas, diameter: Float) {
        val radius = diameter * .5f
        // Keep the entire reaction disc inside the window at either end of a local move.
        val margin = badgeMargin(radius)
        val x = reactionCenterX(radius, margin)
        val y = radius + margin
        fun disc(dx: Float, dy: Float, scale: Float, color: Int) {
            reactionPaint.color = color
            reactionPaint.alpha = ((color ushr 24) * bubbleAlpha).toInt().coerceIn(0, 255)
            canvas.drawCircle(x + dx * radius, y + dy * radius, radius * scale, reactionPaint)
        }
        disc(0f, .065f, 1f, 0x49332234)
        disc(0f, 0f, 1f, palette.rim)
        disc(0f, 0f, .934f, palette.accent)
        disc(0f, -.045f, .846f, if (bubbleText?.startsWith("☁") == true) palette.sky else palette.enamel)
        bubbleSymbolBounds.set(x - radius, y - radius, x + radius, y + radius)
    }
    private val bubblePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        textSize = petSpriteSize * BUBBLE_TEXT_RATIO
    }

    private val bubbleStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        style = Paint.Style.STROKE
        strokeWidth = petSpriteSize.toFloat() * 0.06f
        textAlign = Paint.Align.CENTER
        textSize = petSpriteSize * BUBBLE_TEXT_RATIO
    }

    private val bubbleShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        setShadowLayer(6f, 0f, 4f, Color.BLACK)
        textAlign = Paint.Align.CENTER
        textSize = petSpriteSize * BUBBLE_TEXT_RATIO
    }

    private val cosmeticPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
    }

    override val groundY: Int
        get() = bounds.floor

    /** Corgi starts with planted paws. Use the same insets as the very first walking tick. */
    internal fun initialWindowTop(viewSize: Int): Int {
        if (petType != PetType.CORGI) return screenHeight / 3
        refreshScreenMetrics()
        return groundY - (viewSize - petSpriteSize).coerceAtLeast(0) / 2
    }

    override val bounds: PetBounds
        get() = PetBounds.compute(
            screenWidth,
            screenHeight,
            petSpriteSize,
            topSystemInsetPx,
            bottomSystemInsetPx,
            keyboardHeightPx
        )

    private var keyboardHeightPx = 0

    private var behaviorLazy: PetBehavior? = null
    private val instinctClock = InstinctClock.create(petType, motionRandom)
    internal val instinctStory = instinctClock?.let { companionPreferences.story(petType) }
    private val interactionReply: InteractionReply? = instinctClock?.let { InteractionReply() }
    private val instinctEmotions = instinctClock?.let { companionPreferences.emotions(petType) }
    private val instinctHabits = if (InstinctClock.supportsRituals(petType)) companionPreferences.habits(petType) else null
    private val pauseRoutine = instinctClock?.takeIf { PauseGesture.supports(petType) }?.let { clock ->
        PauseRoutine(petType, petStage, clock, instinctStory, claimRitual = {
            instinctHabits?.startInstinct(System.currentTimeMillis(), companionPreferences.restSchedule,
                petStatus.energy) { true } != null
        }, recall = { energy -> memory?.claimInstinctRecall(petStage, energy, companionHome, petStatus)?.pauseAccent() }) {
            instinctEmotions?.claim(CareSceneOrigin.OVERLAY, allowPlay = true)?.pauseAccent()
        }
    }
    internal var instinctRitual: CompanionRitual? = null
        private set
    internal var instinctExpression: InstinctExpression? = null
        private set
    private var plantedFrame = 0

    private fun interruptInstinct() {
        if (routine == null) discovery?.interrupt()
        interactionReply?.clear()
        instinctRitual = null
        instinctStory?.cancel()
        if (instinctExpression != null) {
            currentFrame = plantedFrame
            instinctExpression = null
        }
        (behaviorLazy as? BaseBehavior)?.cancelInstinct()
    }

    private fun startOuting(actor: BaseBehavior, afterPlay: Boolean): Boolean {
        if (!afterPlay) {
            instinctRitual = instinctHabits?.startInstinct(System.currentTimeMillis(), companionPreferences.restSchedule,
                petStatus.energy) { actor.tryStartInstinct(ritual = true) }
            if (instinctRitual != null) return true
            memory?.claimInstinctRecall(petStage, petStatus.energy, companionHome, petStatus)?.let {
                showInstinctEffect(it, reply = true)
                return true
            }
        }
        val chapter = instinctStory?.begin(afterPlay, petStatus.energy)
        val idle = if (!afterPlay && chapter == null) {
            instinctClock?.idle?.takeIf { it.canVary(petStatus.energy) }
        } else null
        val choice = idle?.choose(petStage, petStatus.energy)
        if (choice != null) {
            InstinctExpression.idleEffect(choice)?.let {
                showInstinctEffect(it)
                idle.started(choice)
                return true
            }
        }
        val started: Boolean = if (actor is FlyingBehavior) actor.startFlight(afterPlay, chapter)
            else actor.tryStartInstinct(chapter)
        if (!started) instinctStory?.cancel()
        else if (choice != null) idle.started(choice)
        return started
    }

    private fun showInstinctEffect(effect: EmotionalEffect, reply: Boolean = false) {
        plantedFrame = currentFrame
        val reaction = InstinctExpression(petType, petStage, effect, reply)
        instinctExpression = reaction
        currentFrame = reaction.frame
    }

    private fun advanceInstinct(dt: Float, wantsRest: Boolean, reduced: Boolean) {
        val clock = instinctClock ?: return
        val actor = behavior as? BaseBehavior ?: return
        val available = isAnimating && statusLoaded && visibility == VISIBLE && state == PetState.IDLE &&
            !wantsRest && !scheduledSleep.active && !actor.isSleeping &&
            !isTouchPending && !behaviorOwnsTouch && keyboardHeightPx <= 0 && !fallbackCareActive &&
            desktopCare?.isActive != true && isCareCloudOpen?.invoke() != true && treasureReactionTimer <= 0f &&
            !reduced && android.animation.ValueAnimator.areAnimatorsEnabled() &&
            InstinctExpression.eligible(petType, petStatus) && (!isAttachedToWindow || isShown)
        if (!available) {
            interruptInstinct()
            clock.due(dt, false)
            return
        }
        if (discovery?.advance(dt, bubbleText == null && !needsQuiet && petStatus.energy >= 35 &&
                !actor.instinctActive && instinctExpression == null && pauseRoutine?.gesture == null &&
                interactionReply?.pending != true && actor.readyForInstinct && !wantsScheduledRest()) == true) return
        // A completed care may still have its confirmation bubble. Wait for the actor to
        // stop safely, without letting a new autonomous outing take the reply's place.
        if (interactionReply?.pending == true) {
            val effect: EmotionalEffect = interactionReply.take(android.os.SystemClock.elapsedRealtime(),
                layoutParams is WindowManager.LayoutParams && actor.readyForInstinct) ?: return
            if (pauseRoutine != null) pauseRoutine.respond(effect.pauseAccent())
            else {
                clock.started()
                showInstinctEffect(effect, reply = true)
            }
            return
        }
        pauseRoutine?.let {
            // An ambient bubble can outlast the end of a long traverse. Wait for it to clear
            // without discarding the stop Menta or Tela has already reached.
            it.advance(dt, layoutParams is WindowManager.LayoutParams,
                actor.readyForInstinct && (bubbleText == null || it.gesture?.accent != null), petStatus.energy)
            return
        }
        instinctExpression?.let {
            if (it.advance(dt)) currentFrame = it.frame
            else {
                currentFrame = plantedFrame
                instinctExpression = null
                if (it.continuesToPlay) startOuting(actor, afterPlay = true)
            }
            return
        }
        if (actor.instinctActive || !clock.due(dt, true) || bubbleText != null || !actor.readyForInstinct ||
            layoutParams !is WindowManager.LayoutParams) return
        val effect = instinctEmotions?.claim(CareSceneOrigin.OVERLAY, allowPlay = true)
        if (effect != null) {
            showInstinctEffect(effect)
            clock.started()
        } else if (startOuting(actor, afterPlay = false)) clock.started()
    }
    private val behavior: PetBehavior?
        get() {
            if (behaviorLazy == null) {
                behaviorLazy = PetBehaviorFactory.create(petType, this, motionRandom)
                (behaviorLazy as? BaseBehavior)?.pauseRoutine = pauseRoutine
                if (routine != null) (behaviorLazy as? BaseBehavior)?.let {
                    it.routine = routine
                    it.reactions = reactions
                    it.signals = signals
                    it.favoriteSpot = companionPreferences.favoriteSpot(petType, true)
                }
            }
            return behaviorLazy
        }

    init {
        com.pixelpals.app.feature.home.Other3dArtwork.preloadDreams(context)
        // The care cloud exists in every build; only its presentation
        // (animated scene vs functional fallback) depends on care assets.
        contentDescription = context.getString(R.string.desktop_pet_actions, context.getString(petType.displayNameResId))
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        isClickable = true
        signalPainter?.let { painter -> uiScope.launch { painter.load(context) } }
        uiScope.launch {
            updatePetStatus(repository.getStatusSnapshot(petType))
            reloadCosmetic()
            showBubble(welcomeBubble())
            invalidate()
        }
    }

    private var isAnimating = false
    private val frameHandler = Handler(Looper.getMainLooper())
    private val frameClock = DisplayFrameClock(::onDisplayFrame)

    private fun onDisplayFrame(now: Long) {
        if (!isAnimating) return
        val elapsed = if (lastFrameTimeNanos == 0L) 0L else now - lastFrameTimeNanos
        if (elapsed > 0L) {
            val step = motionEngine.splitDelta(elapsed / 1_000_000_000f)
            advanceFrame(step.steps, step.stepDt)
        }
        if (!isAnimating) return
        lastFrameTimeNanos = now
        val dx = windowX - lastWindowX
        val dy = windowY - lastWindowY
        lastWindowX = windowX
        lastWindowY = windowY
        val limit = petSpriteSize * 1.5f * (elapsed / 1_000_000_000f)
        val quick = dx.toFloat() * dx + dy.toFloat() * dy > limit * limit
        invalidate()
        val moving = dx != 0 || dy != 0
        frameClock.schedule(nextFrameDelayMs(moving, quick),
            alignAmbient = (moving && wideStride) || equippedCosmetic?.pilot == true ||
                accents.motion.active(now / 1_000_000L))
    }

    private var lastWindowX = 0
    private var lastWindowY = 0

    // Physics can take several fixed steps before a single draw. Each step must see
    // the previous position, but only the last position belongs on the screen.
    private var steppingFrame = false
    private var pendingMove = false
    private var frameRestRequest: Boolean? = null

    private fun wantsScheduledRest(): Boolean {
        if (!steppingFrame || (instinctClock == null && !CompanionBond.supports(petType))) return scheduledSleep.wantsRest()
        return frameRestRequest ?: scheduledSleep.wantsRest().also { frameRestRequest = it }
    }

    private fun advanceFrame(steps: Int, dt: Float) {
        steppingFrame = true
        try {
            if (steps <= 0) return
            update(dt)
            // All steps run synchronously on the main thread. A change of schedule or
            // user input is handled by the first step, including the full wake path.
            if (steps > 1 && frameRestRequest == true && scheduledSleep.settled) {
                // Only clocks remain. Advance them once, including a delayed frame with
                // more than 100 ms of elapsed time. Moving and waking still use fixed steps.
                val remainder = (steps - 1) * dt
                if (isAnimating && statusLoaded) memory?.visit(remainder)
                advanceTransientTimers(remainder)
                scheduledSleep.advanceSettledStep(remainder)
            } else {
                repeat(steps - 1) { update(dt) }
            }
        } finally {
            frameRestRequest = null
            steppingFrame = false
            if (pendingMove) applyWindowPosition(allowLocalMove = true)
            else if (hasLocalMove) applyWindowPosition()
        }
    }

    /**
     * Frame pacing adaptativo para minimizar batería (ver [PetFramePacingPolicy]):
     *   - 60 FPS en interacciones, movimientos rápidos y al mostrar una burbuja,
     *   - 10 FPS durante el descanso programado o con movimiento reducido,
     *   - 30 FPS para desplazamientos suaves, fundidos y cosméticos,
     *   - 12 FPS en idle profundo (la mascota está quieta y sin efectos).
     */
    private fun nextFrameDelayMs(wasMoving: Boolean, quick: Boolean): Long = PetFramePacingPolicy.nextFrameDelayMs(
        PetFramePacingPolicy.Input(
            isReducedMotion = companionPreferences.reducedMotion,
            isScheduledSleeping = scheduledSleepDelegate.isInitialized() && scheduledSleep.active,
            isDesktopCareActive = desktopCare?.isActive == true,
            isIdle = state == PetState.IDLE,
            hasBubble = bubbleTimer > 0f,
            hasTreasureReaction = treasureReactionTimer > 0f,
            hasWindowMoved = wasMoving,
            hasAnimatedCosmetic = hasAnimatedCosmetic(),
            isCalmTela = petType == PetType.TELA,
            gentlyHanging = (behaviorLazy as? TelaBehavior)?.gentlyHanging == true,
            stationaryFade = bubbleTimer > 0f && petType == PetType.YUKI && useLocalMotion &&
                (behaviorLazy as? YukiRuntimeBehavior)?.readyForInstinct == true,
            hasUserTouch = isTouchPending || behaviorOwnsTouch,
            ambient = !quick && bubbleTimer <= bubbleDurationMs - 350f &&
                !fallbackCareActive && instinctExpression == null && lumiStar?.active != true,
            hasPauseGesture = pauseRoutine?.gesture != null,
            animatedIdle = awakeFirefighter,
        )
    )

    private fun hasAnimatedCosmetic(): Boolean {
        if (accents.motion.active(android.os.SystemClock.uptimeMillis())) return true
        // Both slow pilot orbits can use the actor's idle cadence. A real touch still expedites.
        val item = equippedCosmetic ?: return false
        if (item.pilot) return false
        return item.effect is CosmeticEffect.AuraEffect || item.effect is CosmeticEffect.FloatEffect
    }

    /**
     * Offset entre la esquina del view real y la esquina lógica del sprite.
     * Los behaviors posicionan la esquina del sprite; la ventana real se
     * traslada -inset para que el sprite quede centrado en su interior.
     */
    private val cosmeticInset: Int
        get() = ((width - petSpriteSize) / 2).coerceAtLeast(0)

    // Keep the exact logical trajectory, but move the transparent window less often.
    // Only these stage/atlas pairs have been checked for spare space on the device.
    private val useLocalMotion: Boolean by lazy {
        when (petType) {
            PetType.CORGI, PetType.ANGEL -> true
            PetType.GINGER, PetType.MENTA -> petStage == PetStage.BABY
            PetType.YUKI -> petStage == PetStage.ADULT
            else -> false
        } && PetLook.selected(petType)
    }
    private var localMoveX: Int = 0
    private var localMoveY: Int = 0
    private val hasLocalMove: Boolean get() = localMoveX != 0 || localMoveY != 0
    private val awakeFirefighter: Boolean get() = (behaviorLazy as? CorgiBehavior)?.awakeFirefighter == true
    private val wideStride: Boolean get() = (behaviorLazy as? CorgiBehavior)?.let {
        it.explorerPuppy || it.awakeFirefighter
    } == true

    private val pilotMotion: Boolean
        get() = equippedCosmetic?.pilot ?: (accents.motion.touch != null || accents.motion.trail != null)

    private fun canMoveLocally(dy: Int): Boolean =
        // Only absorb horizontal steps for the pilot. Changing height, climbing a wall
        // and hanging from silk require the real window and its anchors to move together.
        (if (pilotMotion) dy == 0 && petType != PetType.MOKI && petType != PetType.TELA
         else useLocalMotion && equippedCosmetic == null && cosmeticColorFilter == null) &&
            isAnimating && isAttachedToWindow && layoutDirection == LAYOUT_DIRECTION_LTR &&
            state == PetState.IDLE && !isTouchPending && !behaviorOwnsTouch &&
            desktopCare?.isActive != true && !fallbackCareActive && isCareCloudOpen?.invoke() != true &&
            !scheduledSleep.active && treasureReactionTimer <= 0f &&
            invitationText == null && signals?.action == null &&
            routine?.busy != true && initiative?.presenting != true && instinctExpression == null

    /** Copia los params con coordenadas LÓGICAS (esquina del sprite en pantalla). */
    override fun getWindowParams(): WindowManager.LayoutParams? {
        val real = layoutParams as? WindowManager.LayoutParams ?: return null
        val copy = WindowManager.LayoutParams(
            real.width, real.height, real.type, real.flags, real.format
        ).apply {
            gravity = real.gravity
            softInputMode = real.softInputMode
        }
        return readPosition(real, copy)
    }

    // Physics can run several times before one draw. Keep the public snapshot and the
    // WindowManager-owned params independent from the mutable coordinates for a substep.
    private val stepCoordinates by lazy(LazyThreadSafetyMode.NONE) { WindowManager.LayoutParams() }

    override fun stepPosition(): WindowManager.LayoutParams? {
        val real = layoutParams as? WindowManager.LayoutParams ?: return null
        return readPosition(real, stepCoordinates)
    }

    private fun readPosition(real: WindowManager.LayoutParams, out: WindowManager.LayoutParams): WindowManager.LayoutParams {
        val inset = cosmeticInset
        val logical = pendingMove || hasLocalMove
        out.x = if (logical) windowX else real.x + inset
        out.y = if (logical) windowY else real.y + inset
        return out
    }

    override fun updateWindowLayout(params: WindowManager.LayoutParams) {
        if (params.x == windowX && params.y == windowY) return
        windowX = params.x
        windowY = params.y
        pendingMove = true
        if (!steppingFrame) applyWindowPosition()
    }

    private fun applyWindowPosition(allowLocalMove: Boolean = false) {
        pendingMove = false
        localMoveX = 0
        localMoveY = 0
        val real = layoutParams as? WindowManager.LayoutParams ?: return
        val inset = cosmeticInset
        val dx = windowX - inset - real.x
        val dy = windowY - inset - real.y
        if (dx == 0 && dy == 0) return
        if (allowLocalMove && canMoveLocally(dy) &&
            (PetFramePacingPolicy.fitsLocalMove(dx, dy, inset, petSpriteSize) ||
                dy == 0 && bubbleTimer <= 0f && !pilotMotion && wideStride &&
                abs(dx) <= PetFramePacingPolicy.corgiStrideLimit(inset, petSpriteSize))) {
            localMoveX = dx
            localMoveY = dy
            return
        }
        // Keep the installed token, flags and input mode. Only the position changes.
        real.x = windowX - inset
        real.y = windowY - inset
        // Off-screen renderers have layout params but no WindowManager registration.
        if (parent == null) return
        try {
            val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            wm.updateViewLayout(this, real)
            onDesktopPositionChanged?.invoke(windowX + petSpriteSize / 2, windowY)
        } catch (e: Exception) {
            Log.w("PetView", "Failed to update window layout", e)
        }
    }

    override fun showBubble(text: String) {
        frameClock.expedite()
        bubbleText = text
        bubbleTimer = bubbleDurationMs
        bubbleAlpha = 1f
    }

    override fun hideBubble() {
        bubbleText = null
        bubbleTimer = 0f
        bubbleAlpha = 0f
    }

    override fun teleportToRandomEdge() {
        val params = getWindowParams() ?: return
        params.x = if (Random.nextBoolean()) bounds.left + 20 else bounds.right - 20
        params.y = Random.nextInt(
            bounds.top,
            (bounds.floor - 100).coerceAtLeast(bounds.top + 1)
        )
        updateWindowLayout(params)
    }

    override fun updateTelaSilk(state: com.pixelpals.app.feature.overlay.behavior.TelaSilkState?) {
        onTelaSilkChanged(state)
    }

    override fun updateTelaCornerWeb(state: com.pixelpals.app.feature.overlay.behavior.TelaCornerWebState?) {
        onTelaCornerWebChanged(state)
    }

    fun debugStartTelaWeb() {
        (behavior as? com.pixelpals.app.feature.overlay.behavior.TelaBehavior)?.debugStartWebSequence()
    }

    fun debugStartTelaCornerWeb() {
        (behavior as? com.pixelpals.app.feature.overlay.behavior.TelaBehavior)?.debugLeaveCornerWeb()
    }

    override fun trackInteraction() {
        progress.trackInteraction()
        uiScope.launch {
            val before = petStatus.takeIf { statusLoaded }
            val after = repository.recordInteraction(petType)
            updatePetStatus(after)
            if (before != null && before.petId == after.petId && after.bond > before.bond) {
                val moment = completedCareMoment(before.bond, after.bond,
                    unlockedMemory = after.memoriesUnlocked > before.memoriesUnlocked,
                    answeredRitual = false, reachedStreak = false)
                PendingReviewMomentStore(context).record(moment, after.petId)
            }
            PetCareNotificationManager.cancel(context)
            PetCareNotificationScheduler.schedule(context)
            analytics.track(
                "pet_interaction",
                mapOf(
                    "pet_id" to petStatus.petId,
                    "mood" to petStatus.mood.name,
                    "bond" to petStatus.bond.toString()
                )
            )
            repository.maybeAwardTreasureFromInteraction(petType)?.let { result ->
                handleTreasureDiscovery(result, "interaction")
            } ?: run {
                if (Random.nextFloat() < 0.45f) {
                    showBubble(interactionBubble())
                }
            }
        }
    }
    
    override fun playHaptic(durationMs: Long) {
        if (!companionPreferences.haptics) return
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            vibrator.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
        } catch (e: Exception) {
            Log.w("PetView", "Failed to play haptic", e)
        }
    }
    
    private val absence: CompanionAbsence = CompanionAbsence()
    private val familiarGesture = FamiliarGesture()
    internal var initiative = if (CompanionBond.supports(petType)) CompanionInitiative(petType) else null
    override val waitingInCorner: Boolean get() = initiative?.visitingCorner == true
    override val farewell: Float? get() = initiative?.farewell
    override val waitingForGame: Boolean
        get() = initiative?.let { it.active == Invitation.GAME && (!it.isRediscovery || it.story != null) } == true
    private var invitationText: String? = null
    private val babyPortrait by lazy { context.getDrawable(PetStageVisuals.iconRes(petType, PetStage.BABY)) }
    private val invitationPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }

    /** Leave the ears clear. Lumi's standing poses leave more space below the paws. */
    private fun drawInvitation(canvas: Canvas, text: String) {
        val paint = invitationPaint
        val size = petSpriteSize * .13f
        paint.textSize = size
        val portrait = if (memory?.active?.reunion == Reunion.CHILDHOOD) babyPortrait else null
        val extra: Float = if (portrait == null) 0f else size * 1.28f
        val maxTextWidth = minOf(width * .86f, petSpriteSize * .93f) - extra
        val labelWidth = paint.measureText(text)
        if (labelWidth > maxTextWidth) paint.textSize *= maxTextWidth / labelWidth
        val halfWidth = (paint.measureText(text) + extra) / 2f + size * .5f
        val x = width / 2f
        val radius = size * .71f
        val y = if (petType == PetType.LUMI) height - radius - size * .13f else radius + size * .13f
        paint.color = Color.rgb(250, 247, 239)
        canvas.drawRoundRect(x - halfWidth, y - radius, x + halfWidth, y + radius, radius, radius, paint)
        val inset = size * .055f
        paint.color = Color.rgb(52, 86, 69)
        canvas.drawRoundRect(x - halfWidth + inset, y - radius + inset, x + halfWidth - inset,
            y + radius - inset, radius - inset, radius - inset, paint)
        paint.color = Color.WHITE
        if (portrait != null) {
            val left: Float = x - halfWidth + size * .20f
            portrait.setBounds(left.toInt(), (y - size * .63f).toInt(),
                (left + size * 1.26f).toInt(), (y + size * .63f).toInt())
            portrait.draw(canvas)
        }
        canvas.drawText(text, x + extra / 2f, y - (paint.ascent() + paint.descent()) / 2f, paint)
    }

    private fun clearStoryVisuals(keepCatch: Boolean = false) {
        routineToy?.clearTarget()
        if (!keepCatch) lumiStar?.reset()
        (behavior as? LumiBehavior)?.finishStory()
    }

    private fun clearInvitation(acknowledge: Boolean = false, keepCatch: Boolean = false) {
        if (reactions?.active == ContextCue.SPECIAL) reactions?.interrupt()
        signals?.clear()
        routine?.interrupt()
        memory?.dismiss()
        val controller = initiative ?: return
        if (controller.story != null) clearStoryVisuals(keepCatch)
        if (acknowledge) controller.acknowledge() else controller.reset()
        invitationText = null
    }

    internal fun onUserPresent(): Unit {
        if (memory?.hasLongAbsence() != true) reactions?.unlocked(android.os.SystemClock.elapsedRealtime())
    }

    private fun advanceContext(dt: Float, wantsRest: Boolean, reducedMotion: Boolean): Unit {
        val actor: ContextReactions = reactions ?: return
        if (!isAnimating || needsQuiet || wantsRest || behavior?.isSleeping == true || fallbackCareActive ||
            keyboardHeightPx > 0 || reducedMotion || !android.animation.ValueAnimator.areAnimatorsEnabled()) {
            actor.leave()
            return
        }
        if (state == PetState.DRAGGING) {
            actor.drag(windowX.toFloat(), dt)
            return
        }
        if (actor.dragSeconds > 0f) actor.leave()
        val minute: Long = System.currentTimeMillis() / 60_000L
        if (contextMinute != minute) {
            contextMinute = minute
            contextHour = java.time.LocalTime.now().hour
        }
        val welcoming = actor.welcoming && memory?.active?.usesWelcome == true
        val free: Boolean = statusLoaded && state == PetState.IDLE && behavior?.canInvite == true &&
            !isTouchPending && !behaviorOwnsTouch && (welcoming || invitationText == null && memory?.greetingDue != true) &&
            initiative?.presenting != true && routine?.busy != true && routine?.showingDiscovery != true && treasureReactionTimer <= 0f &&
            lumiStar?.active != true && isCareCloudOpen?.invoke() != true && bubbleText == null
        val canRecall: Boolean = free && !welcoming && visibility == VISIBLE
        val pose: ContextPose? = actor.advance(dt, android.os.SystemClock.elapsedRealtime(), contextHour, free,
            petStatus.energy, petStatus.bond, personality, routine?.blocksAmbient != true &&
                statusLoaded && initiative?.canInvite(petStatus) == true)
            ?: responses?.advance(CareSceneOrigin.OVERLAY, canRecall &&
                (behavior as? BaseBehavior)?.canSignal == true, actor)
        if (pose == null) {
            val corgi: CorgiBehavior? = behavior as? CorgiBehavior
            if (corgi != null && canRecall && actor.canRespond &&
                responses?.hasPending(CareSceneOrigin.OVERLAY) == true && signals?.need(petStatus) == null) {
                corgi.prepareForResponse()
            }
            return
        }
        (behavior as? BaseBehavior)?.onContextPose(pose)
        ambientBubbleCooldown = maxOf(ambientBubbleCooldown, 5f)
    }

    private fun advanceInvitation(dt: Float, wantsRest: Boolean, reducedMotion: Boolean) {
        val controller = initiative ?: return
        if (memory != null && !statusLoaded) {
            if (memory?.active?.special != null || controller.story != null) clearInvitation()
            return
        }
        if (wantsRest || scheduledSleep.active || behavior?.isSleeping == true || keyboardHeightPx > 0 ||
            state == PetState.DRAGGING || state == PetState.FALLING || fallbackCareActive || reducedMotion ||
            !android.animation.ValueAnimator.areAnimatorsEnabled() || isCareCloudOpen?.invoke() == true) {
            clearInvitation()
            return
        }
        // Lumi's magic temporarily uses INTERACTING even when it started autonomously.
        val available = state == PetState.IDLE && !isTouchPending && !behaviorOwnsTouch && bubbleText == null &&
            treasureReactionTimer <= 0f && (lumiStar?.active != true || controller.story != null)
        val canStart = available && behavior?.canInvite == true && reactions?.active == null && routine?.blocksAmbient != true
        val visit = memory
        if (visit != null && statusLoaded) {
            val wasActive = visit.active != null
            val quiet = !controller.canInvite(petStatus) || signals?.need(petStatus) != null
            val greetingReady: Boolean = canStart && !controller.presenting &&
                reactions?.canRespond != false && visibility == VISIBLE
            val cue = visit.advanceGreeting(dt, petStatus, greetingReady || (quiet && available), quiet, petStage)
            if (cue != null) {
                invitationText = cue.text(context, petType)
                if (!quiet) {
                    if (cue.usesWelcome) reactions?.unlocked(android.os.SystemClock.elapsedRealtime())
                    else behavior?.onBondMoment(cue.moment)
                }
                announceForAccessibility(invitationText)
            }
            if (visit.active != null) {
                signals?.clear()
                return
            }
            if (wasActive) {
                if (reactions?.active == ContextCue.SPECIAL) reactions?.interrupt()
                invitationText = null
            }
        }
        val needsCare: Boolean = signals?.need(petStatus) != null
        val hadStory = controller.story != null
        val wasInCorner = controller.visitingCorner
        val hasRoom = width >= petSpriteSize && height >= petSpriteSize && bounds.width > 0
        if (needsCare) controller.reset()
        else controller.advance(dt, petStatus, companionHome, canStart &&
            reactions?.canRespond != false && visit?.greetingDue != true && visibility == VISIBLE && !needsQuiet, visit,
            surface = if (routine != null) CareSceneOrigin.OVERLAY else null,
            storyAvailable = hasRoom && (lumiStar != null || routineToy?.loaded == true))
        if (hadStory && controller.story == null) clearStoryVisuals()
        if (controller.gameTimedOut) reactions?.unansweredGame(android.os.SystemClock.elapsedRealtime())
        visit?.active?.special?.let { special ->
            signals?.clear()
            invitationText = visit.active?.text(context, petType)
            reactions?.let { (behavior as? BaseBehavior)?.onContextPose(it.celebrate(special)) }
            announceForAccessibility(invitationText)
            return
        }
        val offer = controller.active
        val planted: Boolean = available && statusLoaded && reactions?.active == null && routine?.busy != true &&
            (behavior as? BaseBehavior)?.canSignal == true
        if (signals?.isNeed == true && !available && !isTouchPending) signals?.clear()
        if (signals?.advance(dt, petStatus, planted, offer) == true) {
            val label: Int = requireNotNull(signals?.action).signalLabel()
            announceForAccessibility(context.getString(R.string.invite_suggestion, context.getString(label)))
        }
        if (controller.visitingCorner) {
            if (!wasInCorner) {
                val corner = companionPreferences.gingerCorner(desktop = true)
                controller.beginCornerVisit(corner.exploring)
                (behavior as? GingerBehavior)?.visitCorner(corner.position)
            }
        } else if (offer == null) {
            invitationText = null
        } else if (invitationText == null) {
            if (!controller.resumedStory) signals?.invite(offer)
            invitationText = context.getString(controller.label(offer))
            if (offer == Invitation.CUDDLE) behavior?.onBondMoment(offer.moment)
            if (!controller.resumedStory) announceForAccessibility(invitationText)
        }
        controller.gamePose(petStage, personality, canStart && !needsQuiet && visibility == VISIBLE)?.let {
            (behavior as? BaseBehavior)?.onContextPose(it)
        }
    }

    private fun respondToHabit(moment: BondMoment) {
        // A question always leads to a highlighted choice. Habit gestures alone are silent during cooldown.
        if (moment != BondMoment.PLAY) {
            CompanionGreetings.bubble(petType, moment, petStatus.bond)?.let { showBubble(context.getString(it)) }
        }
        if (!companionPreferences.reducedMotion && android.animation.ValueAnimator.areAnimatorsEnabled())
            behavior?.onBondMoment(moment)
    }

    override fun resumeAnimation() {
        if (!isAnimating) {
            isAnimating = true
            lastFrameTimeNanos = 0L
            motionEngine.resetAccumulator()
            frameClock.schedule()
            behavior?.resume()
            val returning = absence.consumeReturn(android.os.SystemClock.elapsedRealtime())
            val welcome: Boolean = reactions?.hasWelcome(android.os.SystemClock.elapsedRealtime()) == true
            if (returning && memory?.hasLongAbsence() == true) {
                reactions?.leave()
                statusLoaded = false
                uiScope.launch {
                    try {
                        updatePetStatus(repository.getStatusSnapshot(petType))
                    } catch (cancelled: kotlinx.coroutines.CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        memory?.dismiss()
                    }
                }
            } else if (returning && !welcome &&
                state == PetState.IDLE &&
                !isTouchPending && !needsQuiet && desktopCare?.isActive != true &&
                !fallbackCareActive && behavior?.isSleeping != true && !scheduledSleep.active && !scheduledSleep.wantsRest()) {
                val habit = CompanionBond.habit(petType, companionHome, petStatus.bond)
                val greeting = personality.returnGesture(habit, petStatus.energy)
                if (greeting == BondMoment.RETURN && statusLoaded && reactions != null)
                    reactions.unlocked(android.os.SystemClock.elapsedRealtime())
                else respondToHabit(greeting)
            }
        }
    }

    override fun pauseAnimation() {
        accents.motion.reset()
        instinctClock?.onHostHidden()
        interruptInstinct()
        cancelPendingTouch()
        reactions?.leave()
        memory?.leave()
        clearInvitation()
        lumiStar?.reset()
        cancelDesktopCare()
        if (isAnimating) {
            absence.hide(android.os.SystemClock.elapsedRealtime())
            progress.flush()
        }
        isAnimating = false
        lastFrameTimeNanos = 0L
        motionEngine.resetAccumulator()
        frameClock.cancel()
        behavior?.pause()
    }

    /** Evicts unused overlay bitmap caches; the active behavior keeps its own bitmaps valid. */
    fun trimMemoryCaches() {
        BaseBehavior.trimMemoryCaches()
    }

    override fun consumeTreasure(emoji: String) {
        showBubble(emoji)
        playHaptic(35)
        treasureReactionTimer = treasureReactionDuration
        behavior?.onTreasureConsumed(emoji)
        uiScope.launch { updatePetStatus(repository.getStatusSnapshot(petType)) }
    }

    private suspend fun handleTreasureDiscovery(
        result: TreasureDiscoveryResult,
        source: String,
    ): Unit {
        showBubble(result.emoji)
        updatePetStatus(repository.getStatusSnapshot(petType))
        analytics.track(
            "treasure_discovered",
            mapOf(
                "pet_id" to petType.name.lowercase(),
                "treasure_id" to result.treasureId,
                "source" to source,
                "new" to result.isNewDiscovery.toString(),
                "coins" to result.coinsGained.toString(),
                "bond" to result.bondGained.toString(),
            ),
        )
        result.milestone?.let { milestone ->
            analytics.track(
                "treasure_milestone_reached",
                mapOf(
                    "pet_id" to petType.name.lowercase(),
                    "milestone" to milestone.milestone.toString(),
                    "badge" to milestone.name.lowercase(),
                ),
            )
        }
        if (result.isNewDiscovery) {
            PendingReviewMomentStore(context).record(
                ReviewMoment.TREASURE_DISCOVERY,
                petType.name.lowercase(),
            )
        }
    }

    fun refreshFromRepository(message: String?, celebrate: Boolean) {
        uiScope.launch {
            updatePetStatus(repository.getStatusSnapshot(petType))
            reloadCosmetic()
            if (!message.isNullOrBlank()) showBubble(message)
            if (celebrate) {
                treasureReactionTimer = treasureReactionDuration
                playHaptic(35)
            }
            invalidate()
        }
    }

    fun startDesktopCare(action: CareSceneAction, answersSignal: Boolean = false): Unit {
        if (!BuildConfig.CARE_SCENES_ENABLED || petType !in DesktopCarePlayback.SUPPORTED_PETS || !isAnimating ||
            !isAttachedToWindow || visibility != VISIBLE || desktopCare?.isActive == true ||
            action !in DesktopCarePlayback.ACTIONS) return
        accents.motion.reset()
        interruptInstinct()
        reactions?.interrupt()
        clearInvitation(acknowledge = true)
        lumiStar?.reset()
        val facingLeft: Boolean = behavior?.facingLeft ?: (animScaleX < 0f)
        careBaselineOffsetY = behavior?.careBaselineOffsetY ?: (petSpriteSize * .46f)
        // getWindowParams() already strips the transparent inset on all sides.
        val groundInWindow = petSpriteSize / 2f + careBaselineOffsetY
        val fetch: CorgiFetchPlan? = if (petType == PetType.CORGI && action == CareSceneAction.PLAY) {
            val position: WindowManager.LayoutParams = getWindowParams() ?: return
            CorgiFetchMotion.createPlan(
                CarePoint(position.x.toFloat(), position.y.toFloat()), bounds, petSpriteSize, facingLeft,
                stage = petStage, groundInWindow = groundInWindow, firefighter = BomberoSheets.equipped(petType),
                reducedMotion = !android.animation.ValueAnimator.areAnimatorsEnabled() || companionPreferences.reducedMotion,
            )
        } else null
        val yarnPlan: GingerYarnDesktopPlan? = if (petType == PetType.GINGER && action == CareSceneAction.PLAY &&
            android.animation.ValueAnimator.areAnimatorsEnabled() && !companionPreferences.reducedMotion) {
            val position: WindowManager.LayoutParams = getWindowParams() ?: return
            GingerYarnDesktopPlan.create(
                com.pixelpals.app.core.care.scene.CarePoint(position.x.toFloat(), position.y.toFloat()),
                bounds, petSpriteSize, facingLeft, groundInWindow, petStage,
            )
        } else null
        cancelPendingTouch()
        physicsBody = null
        state = PetState.IDLE
        hideBubble()
        treasureReactionTimer = 0f
        if (desktopCare == null) {
            desktopCare = when (petType) {
                PetType.CORGI -> CorgiDesktopCare(
                    context, uiScope, ::applyFetchFrame, stage = petStage,
                    onFinished = ::finishDesktopCare,
                )
                PetType.GINGER -> GingerDesktopCare(
                    context, uiScope, petStage, ::applyYarnFrame,
                    onFinished = ::finishDesktopCare,
                )
                else -> SpeciesDesktopCare(
                    context, uiScope, petType,
                    stage = petStage,
                    onFinished = ::finishDesktopCare,
                )
            }
        }
        // Keep the current pose and position until care assets are ready. Resetting
        // here can teleport a ground pet and flash an unrelated drag frame.
        val active: DesktopCarePlayback? = desktopCare
        frameClock.expedite()
        if (active is GingerDesktopCare) {
            active.startGinger(action, facingLeft, yarnPlan, answersSignal)
        } else {
            active?.start(action, facingLeft, fetch, answersSignal)
        }
        invalidate()
    }

    fun cancelDesktopCare(): Unit { desktopCare?.cancel() }

    private fun finishDesktopCare(completedAction: CareSceneAction, result: CareSceneResult?): Unit {
        // A second result can arrive while a longer reply still owns the frame.
        if (interactionReply != null) interruptInstinct()
        lumiStar?.reset()
        state = PetState.IDLE
        val facingLeftAfterCare: Boolean = animScaleX < 0f
        val corgi: CorgiBehavior? = behavior as? CorgiBehavior
        val ginger = behavior as? GingerBehavior
        if (ginger != null) {
            ginger.resumeAfterCare(ginger.facingLeft)
        } else if (corgi != null) {
            corgi.resumeAfterCare(facingLeftAfterCare,
                completedAction == CareSceneAction.REST && result is CareSceneResult.Completed,
                completed = result is CareSceneResult.Completed)
        } else {
            val actor: BaseBehavior? = behavior as? BaseBehavior
            if (actor != null && interactionReply != null && result is CareSceneResult.Completed &&
                !result.didWake && completedAction != CareSceneAction.REST && completedAction != CareSceneAction.MEDICINE &&
                isAnimating && !needsQuiet && !companionPreferences.reducedMotion &&
                android.animation.ValueAnimator.areAnimatorsEnabled() && InstinctExpression.eligible(petType, result.after))
                actor.resetForCareReply()
            else behavior?.reset()
            // Care mirrors its own canvas; restore the native heading after reset so
            // the first post-care frame cannot flash in the default right-facing pose.
            animScaleX = if (facingLeftAfterCare) -1f else 1f
        }
        showCareResult(completedAction, result)
        invalidate()
    }

    private fun careSymbol(action: CareSceneAction): String? = when (action) {
        CareSceneAction.PET -> when (petType) {
            PetType.CORGI, PetType.GINGER -> null
            PetType.LUMI -> "✨"
            else -> "💛"
        }
        CareSceneAction.PLAY -> "🎉"
        CareSceneAction.FEED -> "🍓"
        CareSceneAction.CLEAN -> "💧"
        else -> null
    }

    private fun showCareResult(action: CareSceneAction, result: CareSceneResult?): Unit {
        if (result is CareSceneResult.Completed) {
            if (!result.didWake && action == CareSceneAction.PET) accent(CosmeticEffect.Trigger.STROKE, behavior?.facingLeft == true)
            rememberDesktopSpot()
            if (!result.didWake && petType == PetType.GINGER && action == CareSceneAction.PET && bounds.width > 0) {
                companionPreferences.confirmGingerCorner(true, windowX.toFloat() / bounds.width)
            }
            updatePetStatus(result.after)
            val moment = BondMoment.afterCare(action)
            if (!result.didWake && isAnimating && !needsQuiet && !companionPreferences.reducedMotion) {
                val now: Long = android.os.SystemClock.elapsedRealtime()
                interactionReply?.offer(action, now)
                when (action) {
                    CareSceneAction.PET -> reactions?.stroke(now, false)
                    CareSceneAction.PLAY -> reactions?.afterPlay(now, true)
                    else -> reactions?.leave()
                }
            }
            val newStage = CompanionBond.newStage(petType, result.before.bond, result.after.bond)
            if (!result.didWake && moment != null && moment != BondMoment.CARE && CompanionBond.supports(petType) &&
                !(newStage != null && petType == PetType.LUMI && moment == BondMoment.PLAY) &&
                isAnimating && !needsQuiet && state == PetState.IDLE && !isTouchPending &&
                !scheduledSleep.wantsRest() && !scheduledSleep.active && behavior?.isSleeping != true &&
                !companionPreferences.reducedMotion && android.animation.ValueAnimator.areAnimatorsEnabled()) {
                behavior?.onBondMoment(moment)
            }
            val message: String = context.getString(when (action) {
                CareSceneAction.FEED -> R.string.care_bubble_feed
                CareSceneAction.PLAY -> R.string.care_bubble_play
                CareSceneAction.PET -> CompanionGreetings.bubble(petType, BondMoment.PET, petStatus.bond)
                    ?: R.string.desktop_pet_petted
                CareSceneAction.CLEAN -> R.string.care_bubble_clean
                CareSceneAction.REST -> R.string.desktop_pet_rested
                CareSceneAction.MEDICINE -> R.string.care_bubble_medicine
            })
            val reply = newStage ?: if (result.answeredSignal && !result.didWake) CompanionGreetings.thanks(petType) else null
            val label = reply?.let { context.getString(it) }
            // The desktop window has no dedicated caption row. Keep the face clear
            // while a body gesture is visible and retain the full spoken confirmation.
            val compact: String? = if (!result.didWake && isAnimating && !needsQuiet &&
                !companionPreferences.reducedMotion && android.animation.ValueAnimator.areAnimatorsEnabled() &&
                (interactionReply == null || InstinctExpression.eligible(petType, result.after))) careSymbol(action) else null
            showBubble(label ?: compact ?: message)
            announceForAccessibility(if (label == null) message else "$message. $label")
            playHaptic(35)
        } else if (result == CareSceneResult.Unavailable && action == CareSceneAction.MEDICINE) {
            showMedicineUnavailable()
        } else if (result != null) {
            showBubble(context.getString(R.string.desktop_feed_retry))
        }
    }

    /** Medicine stays visible in the cloud; tapping it while healthy or on
     * cooldown explains why instead of looking inert, as in Home care. */
    fun showMedicineUnavailable(): Unit {
        showBubble(context.getString(R.string.care_bubble_medicine_unavailable))
        announceForAccessibility(context.getString(R.string.care_scene_medicine_unavailable))
    }

    private var fallbackCareActive: Boolean = false

    /**
     * Care without the optional animated poses (ordinary release): apply the
     * same repository effect as Home care through the shared coordinator —
     * medicine availability, expedition guard, notifications and analytics
     * included — and report the outcome with the result bubble.
     */
    fun applyFallbackCare(action: CareSceneAction, answersSignal: Boolean = false): Unit {
        if (!isAnimating || !isAttachedToWindow || visibility != VISIBLE ||
            desktopCare?.isActive == true || fallbackCareActive ||
            action !in DesktopCarePlayback.ACTIONS) return
        fallbackCareActive = true
        accents.motion.reset()
        interruptInstinct()
        clearInvitation(acknowledge = true)
        val owner: String = java.util.UUID.randomUUID().toString()
        val coordinator = AppServices.careScenes(context)
        uiScope.launch {
            try {
                val request = CareSceneRequest(
                    java.util.UUID.randomUUID().toString(), owner, petType, action,
                    CareSceneOrigin.OVERLAY, CareSceneMode.AUTOMATIC, answersSignal,
                )
                if (!coordinator.start(request)) {
                    showCareResult(action, CareSceneResult.Unavailable)
                    return@launch
                }
                val initial = coordinator.session.value
                if (initial?.request?.id != request.id) return@launch
                if (initial.phase == CareScenePhase.FINISHED) {
                    showCareResult(action, initial.result)
                    return@launch
                }
                coordinator.complete(request.id)
                coordinator.session.collect { current ->
                    if (current?.request?.owner != owner) return@collect
                    if (current.phase == CareScenePhase.FINISHED) {
                        showCareResult(action, current.result)
                        throw FallbackCareDone()
                    }
                }
            } catch (_: FallbackCareDone) {
                // Result shown; fall through to cleanup.
            } finally {
                fallbackCareActive = false
                AppServices.applicationScope.launch { coordinator.cancel(owner) }
                invalidate()
            }
        }
    }

    private class FallbackCareDone : Exception()

    private fun applyFetchFrame(frame: CorgiFetchFrame?): Unit {
        if (frame != null) {
            val params: WindowManager.LayoutParams = getWindowParams() ?: return
            params.x = frame.pet.x.roundToInt()
            params.y = frame.pet.y.roundToInt()
            animScaleX = if (frame.facingLeft) -1f else 1f
            animScaleY = 1f
            animOffsetX = 0f
            animOffsetY = 0f
            animRotation = 0f
            treasureEffectScaleX = 1f
            treasureEffectScaleY = 1f
            treasureEffectOffsetX = 0f
            treasureEffectOffsetY = 0f
            treasureEffectRotation = 0f
            frame.regularFrame?.let { currentFrame = it }
            updateWindowLayout(params)
        }
        onFetchBallChanged?.invoke(frame)
    }

    private fun applyYarnFrame(frame: GingerYarnDesktopFrame?): Unit {
        if (frame != null) {
            val params: WindowManager.LayoutParams = getWindowParams() ?: return
            params.x = frame.petX.roundToInt()
            params.y = frame.petY.roundToInt()
            // Ginger's native atlas faces left.
            animScaleX = if (frame.facingLeft) 1f else -1f
            animScaleY = 1f
            animOffsetX = 0f
            animOffsetY = 0f
            animRotation = 0f
            treasureEffectScaleX = 1f
            treasureEffectScaleY = 1f
            treasureEffectOffsetX = 0f
            treasureEffectOffsetY = 0f
            treasureEffectRotation = 0f
            updateWindowLayout(params)
        }
        onYarnBallChanged?.invoke(frame)
    }

    private fun reloadCosmetic() {
        val equipment = repository.getCosmeticEquipment(petType.name.lowercase()).visible(PetLook.selected(petType))
        equippedCosmetic = equipment.animated
        accents.configure(equipment)
        val tint = equipment.tint?.effect as? com.pixelpals.app.data.catalog.CosmeticEffect.TintEffect
        cosmeticColorFilter = tint?.let { android.graphics.ColorMatrixColorFilter(it.toColorMatrix(petType)) }
    }

    private val extraCenterY: Float
        get() = height * .5f + ((behaviorLazy as? BaseBehavior)?.cosmeticCenterOffsetY(height.toFloat()) ?: renderOffsetY)

    private val accessoryPainter = com.pixelpals.app.feature.home.SceneCosmeticPainter(context, cosmeticPaint)

    private fun drawCosmetic(canvas: Canvas, cx: Float, cy: Float, reduced: Boolean, dim: Boolean) {
        val effect = equippedCosmetic?.effect ?: return
        if ((behaviorLazy as? MokiBehavior)?.hidesExtras == true) return
        val radius = if (bubbleAlpha > 0f) badgeRadius else 0f
        val margin = if (radius > 0f) badgeMargin(radius) else 0f
        accessoryPainter.drawAt(canvas, effect, cx, cy,
            bodySize * abs(renderScaleX).coerceAtLeast(.4f), bodySize * abs(renderScaleY).coerceAtLeast(.4f),
            width.toFloat(), height.toFloat(), if (reduced) 0f else cosmeticClock,
            if (dim) animAlpha * .56f else animAlpha,
            reactionX = if (radius > 0f) reactionCenterX(radius, margin) else 0f,
            reactionY = radius + margin, reactionRadius = radius, taroDesktop = petType == PetType.TARO,
            horizontalInset = abs(localMoveX).toFloat())
    }

    private val badgeRadius: Float
        get() = maxOf(bodySize * BUBBLE_TEXT_RATIO, petSpriteSize * BUBBLE_MIN_TEXT_RATIO) * .66f

    private fun touchClearance(): Float {
        if (bubbleAlpha <= 0f || bubbleText == null) return 0f
        val radius = badgeRadius
        val margin = badgeMargin(radius)
        val left = reactionCenterX(radius, margin) < width * .5f
        return if (left == (accents.motion.side < 0f)) margin + radius * 2.15f else 0f
    }

    override fun recordCareAction(action: CareAction) {
        uiScope.launch {
            updatePetStatus(repository.applyCareAction(petType, action))
            PetCareNotificationManager.cancel(context)
            PetCareNotificationScheduler.schedule(context)
            showBubble(
                careActionBubble(action)
            )
            analytics.track(
                "care_action",
                mapOf(
                    "pet_id" to petStatus.petId,
                    "action" to action.name.lowercase(),
                    "mood" to petStatus.mood.name
                )
            )
        }
    }

    override fun onBatteryChanged(percent: Int, isCharging: Boolean) {
        behavior?.onBatteryStatusChanged(percent, isCharging)
    }

    fun onBatteryTemperatureChanged(temperatureCelsius: Float?) {
        behavior?.onBatteryTemperatureChanged(temperatureCelsius)
    }

    override fun onKeyboardChanged(visible: Boolean, height: Int) {
        if (visible) cancelDesktopCare()
        keyboardHeightPx = if (visible) height.coerceAtLeast(0) else 0
        behavior?.onKeyboardVisibilityChanged(visible, height)
    }

    override fun onAirplaneModeChanged(isAirplane: Boolean) {
        behavior?.onAirplaneModeChanged(isAirplane)
    }

    private fun canCatchStar(): Boolean {
        if (!isAnimating || needsQuiet || scheduledSleep.active || fallbackCareActive ||
            state == PetState.DRAGGING || state == PetState.FALLING || companionPreferences.reducedMotion ||
            !android.animation.ValueAnimator.areAnimatorsEnabled()) return false
        return if (desktopCare?.isActive == true) (desktopCare as? SpeciesDesktopCare)?.isPlaying == true
        else if (initiative?.story != null) petType == PetType.LUMI && keyboardHeightPx <= 0 &&
            isCareCloudOpen?.invoke() != true && initiative?.current(petStatus) == Invitation.GAME
        else (behavior as? LumiBehavior)?.isCasting == true
    }

    private fun update(dt: Float) {
        if (isAnimating && statusLoaded) memory?.visit(dt)
        // La burbuja y la reacción a tesoro son temporizadores visuales y deben
        // avanzar también durante el descanso programado: si se congelaran, la
        // burbuja no expiraría nunca y el bucle seguiría a 60 fps toda la noche (B3).
        advanceTransientTimers(dt)
        val canRest: Boolean = state == PetState.IDLE && desktopCare?.isActive != true && !isTouchPending
        val wantsRest = canRest && wantsScheduledRest()
        val reducedMotion: Boolean = companionPreferences.reducedMotion
        advanceInstinct(dt, wantsRest, reducedMotion)
        behavior?.onScheduledRestRequested(wantsRest)
        behavior?.advanceScheduledRestTransition(dt, reducedMotion)
        val wasScheduledSleeping = scheduledSleep.active
        if (scheduledSleep.update(dt, canRest &&
                behavior?.canStartScheduledSleep(reducedMotion) == true,
                behavior?.isSeatedForScheduledRest == true, behavior?.scheduledRestFrame, restRequested = wantsRest)) {
            if (!wasScheduledSleeping) accents.motion.reset()
            reactions?.leave()
            clearInvitation()
            lumiStar?.reset()
            return
        }
        if (wasScheduledSleeping && canRest) behavior?.onScheduledWakeCompleted()
        dreamSeconds = if (desktopCare?.isActive != true && state == PetState.IDLE && behavior?.isSleeping == true)
            dreamSeconds + dt else 0f
        if (desktopCare?.isActive == true) {
            desktopCare?.advance(dt)
            lumiStar?.advance(dt, canCatchStar())
            return
        }
        // No-op: screen metrics are cached at attach/config-change time (see refreshScreenMetrics).
        if (!reducedMotion) cosmeticClock += dt
        activeSecondsAccumulator += dt
        while (activeSecondsAccumulator >= 60f) {
            progress.trackMinute()
            progress.flush()
            activeSecondsAccumulator -= 60f
            uiScope.launch {
                updatePetStatus(repository.recordActiveMinute(petType))
                repository.maybeAwardTreasureFromActiveMinute(petType)?.let { result ->
                    handleTreasureDiscovery(result, "active_minute")
                }
            }
        }

        advanceInvitation(dt, wantsRest, reducedMotion)
        if (signals?.isNeed == true) return
        advanceContext(dt, wantsRest, reducedMotion)
        routine?.let { daily ->
            val allowed = isAnimating && statusLoaded && visibility == VISIBLE &&
                (memory?.greetingDue == false || daily.answeringToy && memory == null) && reactions?.active == null &&
                !wantsRest && (canRest || !wantsScheduledRest()) && !isTouchPending && !behaviorOwnsTouch &&
                !fallbackCareActive && keyboardHeightPx <= 0 && isCareCloudOpen?.invoke() != true &&
                !reducedMotion && android.animation.ValueAnimator.areAnimatorsEnabled() &&
                (state == PetState.IDLE || (petType == PetType.LUMI && daily.blocksAmbient &&
                    state == PetState.INTERACTING)) &&
                behavior?.isSleeping != true && treasureReactionTimer <= 0f && invitationText == null && initiative?.presenting != true &&
                bubbleText == null && initiative?.canInvite(petStatus) == true && signals?.need(petStatus) == null
            if (petType == PetType.LUMI) daily.trackPosition(dt, windowX.toFloat() / (screenWidth - petSpriteSize).coerceAtLeast(1),
                wantsRest || reducedMotion || behavior?.isSleeping == true || petStatus.energy < 50 ||
                    state == PetState.DRAGGING || state == PetState.FALLING)
            daily.advance(dt, allowed, petStatus.energy, personality)
        }
        ambientBubbleCooldown -= dt * companionTraits.initiative
        val outing = discovery?.visiting == true || instinctExpression != null || (behaviorLazy as? BaseBehavior)?.instinctActive == true
        if (!outing && initiative?.presenting != true && routine?.blocksAmbient != true && ambientBubbleCooldown <= 0f && reactions?.active == null &&
            bubbleText == null && invitationText == null &&
            state == PetState.IDLE && signals?.need(petStatus) == null) {
            ambientBubbleCooldown = if (!maybeShowAmbientMoodBubble()) 1f else when (petPersonality) {
                PetPersonality.CHAOTIC -> 10f
                PetPersonality.BOUNCY, PetPersonality.CURIOUS -> 14f
                else -> 18f
            }
        }
        if (!outing && initiative?.presenting != true && invitationText == null && routine?.blocksAmbient != true &&
            reactions?.active == null) maybeShowTimeGreeting()
        // While the pointer is inside touchSlop the pet stays planted. This
        // preserves the exact grab point and prevents a jump when drag starts.
        if (!isTouchPending) {
            when (state) {
                PetState.IDLE -> if (!reducedMotion && instinctExpression == null && pauseRoutine?.gesture == null) {
                    val pace: Float = if (!needsQuiet && !wantsRest && behavior?.isSleeping != true &&
                        reactions?.active == null && routine?.busy != true) responses?.tempo ?: 1f else 1f
                    behavior?.updateIdle(dt * companionTraits.tempo * pace)
                    // Interruptions clear the story before ticking. Only the actor ending its own
                    // outing here (including Taro's walk back) can confirm the chapter.
                    if (outing && (behaviorLazy as? BaseBehavior)?.instinctActive == false) {
                        val flyer = behaviorLazy as? FlyingBehavior
                        if (flyer != null && !flyer.flightCompleted) {
                            instinctRitual = null
                            instinctStory?.cancel()
                        } else if (instinctRitual != null) {
                            instinctRitual = null
                            showInstinctEffect(EmotionalEffect(CompanionEmotion.CLOSE, 1f))
                        } else instinctStory?.finish()?.let(::showInstinctEffect)
                    }
                }
                PetState.DRAGGING -> updateCarriedPet(dt, reducedMotion)
                PetState.FALLING -> updatePhysicsFalling(dt)
                PetState.JUMPING -> behavior?.updateJumping(dt)
                PetState.INTERACTING -> behavior?.updateInteracting(dt)
                else -> behavior?.updateAutonomous(dt)
            }
        }

        lumiStar?.advance(dt, canCatchStar())
        if (treasureReactionTimer > 0f && !reducedMotion) {
            val progress = 1f - (treasureReactionTimer / treasureReactionDuration)
            val bounce = abs(sin(progress * PI.toFloat() * 3f))
            // Corgi expresses excitement through the hop, without changing body proportions.
            treasureEffectScaleX = if (petType == PetType.CORGI) 1f else 1f + bounce * 0.08f
            treasureEffectScaleY = if (petType == PetType.CORGI) 1f else 1f - bounce * 0.06f
            treasureEffectOffsetX = sin(progress * PI.toFloat() * 4f) * 2f
            treasureEffectOffsetY = -bounce * 6f
            treasureEffectRotation = sin(progress * PI.toFloat() * 2f) * 3f
        } else {
            treasureEffectScaleX = 1f
            treasureEffectScaleY = 1f
            treasureEffectOffsetX = 0f
            treasureEffectOffsetY = 0f
            treasureEffectRotation = 0f
        }
    }

    /** Avanza los temporizadores visuales transitorios (burbuja y reacción a tesoro). */
    private fun advanceTransientTimers(dt: Float) {
        // bubbleTimer está en ms conceptualmente; dt viene en segundos.
        if (bubbleTimer > 0f) {
            bubbleTimer -= dt * 1000f
            bubbleAlpha = (bubbleTimer / bubbleDurationMs).coerceIn(0f, 1f)
            if (bubbleTimer <= 0f) {
                bubbleText = null
                bubbleAlpha = 0f
            }
        }
        if (treasureReactionTimer > 0f) {
            treasureReactionTimer = (treasureReactionTimer - dt).coerceAtLeast(0f)
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (!hasLocalMove) return drawPet(canvas)
        val checkpoint = canvas.save()
        try {
            canvas.translate(localMoveX.toFloat(), localMoveY.toFloat())
            drawPet(canvas)
        } finally {
            canvas.restoreToCount(checkpoint)
        }
    }

    private fun drawPet(canvas: Canvas) {
        routineToy?.clearTarget()
        val trail = accents.motion.trail != null
        val now = when {
            !trail && accents.motion.touch == null -> 0L
            isAttachedToWindow && drawingTime > 0L -> accents.motion.frameTime(drawingTime)
            else -> android.os.SystemClock.uptimeMillis()
        }
        val touchProgress = accents.motion.progress(now)
        val selected = trail || touchProgress < 1f
        val equipped = equippedCosmetic != null
        val reducedMotion = companionPreferences.reducedMotion
        val reduced = reducedMotion || ((selected || equipped) && !android.animation.ValueAnimator.areAnimatorsEnabled())
        val cx = width * .5f + renderOffsetX
        val cy = if (selected || equipped) extraCenterY else 0f
        val scale = minOf(bodySize, minOf(width, height) * .85f)
        val moki = behaviorLazy as? MokiBehavior
        val decorate = selected && moki?.hidesExtras != true && moki?.betweenSurfaces != true && !needsQuiet && state != PetState.DRAGGING && state != PetState.FALLING &&
            desktopCare?.isActive != true && !fallbackCareActive && !scheduledSleep.active &&
            initiative?.story == null && instinctStory?.chapter == null && behavior?.isSleeping != true &&
            animAlpha > .1f && visibility == VISIBLE
        if (selected && !decorate) accents.motion.reset()
        if (decorate && trail) {
            val airborne = (behaviorLazy as? DuckBehavior)?.airborne == true ||
                (moki == null && renderOffsetY < -scale * .12f)
            accents.desktopTrail(canvas, petType, cx, cy, scale, now, reduced, animAlpha, airborne, windowX, windowY,
                moki?.trailSurface ?: com.pixelpals.app.core.motion.MokiSurface.BOTTOM,
                width, height, localMoveX, localMoveY)
        }
        val dim = decorate && touchProgress < .7f
        // Draw the orbit behind fur and clothing, including on wider poses and during care.
        val aura = equippedCosmetic?.effect is com.pixelpals.app.data.catalog.CosmeticEffect.AuraEffect
        if (aura) drawCosmetic(canvas, cx, cy, reduced, dim)
        // Run frames and care frames share this same pet window; never draw both.
        if (desktopCare?.isActive == true) {
            if (desktopCare?.draw(canvas, petSpriteSize, careBaselineOffsetY, cosmeticColorFilter) != true) {
                behavior?.onDraw(canvas, width / 2f, height / 2f)
            }
            if (equipped && !aura) drawCosmetic(canvas, cx, cy, reduced, dim)
            lumiStar?.draw(canvas)
            return
        }
        if (scheduledSleep.active) {
            scheduledSleep.draw(canvas, petSpriteSize.toFloat(),
                behavior?.careBaselineOffsetY ?: petSpriteSize * .46f,
                behavior?.facingLeft ?: (animScaleX < 0f), cosmeticColorFilter)
            if (equipped && !aura) drawCosmetic(canvas, cx, cy, reduced, dim)
            return
        }
        // Sprite base del pet.
        behavior?.onDraw(canvas, (width / 2).toFloat(), (height / 2).toFloat())
        if (!needsQuiet && !reducedMotion && behavior?.isSleeping != true) {
            reactions?.let { ContextPainter.draw(canvas, petType, it, width / 2f, height / 2f, bodySize) }
            if (instinctClock != null && state == PetState.IDLE) {
                com.pixelpals.app.core.visuals.SpecialMomentPainter.drawInstinct(canvas, petType, width / 2f, height / 2f,
                    minOf(bodySize, width * .83f, height * .83f), instinctExpression, pauseRoutine?.gesture,
                    desktop = true)
            }
            discovery?.draw(canvas, routine, bodySize, behavior?.facingLeft == true,
                behavior?.careBaselineOffsetY ?: petSpriteSize * .42f)
        }
        if (routineToy != null && state == PetState.IDLE) {
            ((behavior as? BaseBehavior)?.toyProgress ?: initiative?.toyProgress)?.let { progress ->
                routineToy.draw(canvas, bodySize, behavior?.facingLeft == true,
                    behavior?.careBaselineOffsetY ?: petSpriteSize * .42f, progress, initiative?.story?.ticket?.id)
            }
        }
        if (equipped && !aura) drawCosmetic(canvas, cx, cy, reduced, dim)
        if (state == PetState.IDLE && behavior?.isSleeping == true) {
            dreamPainter.drawDesktop(canvas, width / 2f + renderOffsetX,
                height / 2f + (behavior?.careBaselineOffsetY ?: petSpriteSize * .46f),
                bodySize,
                dreamSeconds, reducedMotion)
        }

        if (decorate && touchProgress < 1f) accents.front(canvas, cx, cy, scale, now, reduced, animAlpha,
            width.toFloat(), touchClearance(), localMoveX)
        // The ambient bubble shares the space above Lumi with the catch effect.
        val cue: CompanionSignals? = signals
        initiative?.story?.let { story ->
            lumiStar?.draw(canvas, ((1f - story.progress) / .07f).coerceIn(0f, 1f),
                (behavior as? LumiBehavior)?.orbOnLeft)
            return
        }
        if (cue?.action != null && !reducedMotion && !needsQuiet && bubbleText == null &&
            (cue.currentNeed(petStatus) != null || initiative?.current(petStatus)?.action == cue.action)) {
            signalPainter?.draw(canvas, cue, width / 2f, height / 2f, bodySize, behavior?.facingLeft == true)
            lumiStar?.draw(canvas)
            return
        }
        if (lumiStar?.active == true) {
            lumiStar.draw(canvas)
            invitationText?.let { drawInvitation(canvas, it) }
            return
        }
        val text = bubbleText
        if (text == null) {
            invitationText?.let { drawInvitation(canvas, it) }
            return
        }
        if (bubbleAlpha <= 0f) return

        bubblePaint.color = Color.WHITE
        bubblePaint.alpha = (255 * bubbleAlpha).toInt()
        bubbleStrokePaint.alpha = bubblePaint.alpha
        bubbleShadowPaint.alpha = bubblePaint.alpha
        // The centre of the window can be the face (especially with a paw pivot).
        // Keep short reactions in the corner, with a legible minimum for tiny pets.
        setBubbleTextSize((bodySize * BUBBLE_TEXT_RATIO).coerceAtLeast(petSpriteSize * BUBBLE_MIN_TEXT_RATIO))

        if (TreasureSymbol.hasDrawing(text)) {
            val size = bubblePaint.textSize
            drawReactionBacking(canvas, size * 1.32f)
            bubbleSymbolBounds.inset(size * .16f, size * .16f)
            TreasureSymbol.draw(canvas, text, bubbleSymbolBounds, (255 * bubbleAlpha).toInt())
        } else {
            val fittedText: String = fitBubbleText(text)
            val textWidth = bubblePaint.measureText(fittedText)
            if (textWidth <= bubblePaint.textSize * 1.35f) {
                val size = bubblePaint.textSize
                drawReactionBacking(canvas, size * 1.32f)
                bubblePaint.color = palette.rim
                bubblePaint.alpha = bubbleStrokePaint.alpha
                bubblePaint.textSize = size * .82f
                val centerY = bubbleSymbolBounds.centerY() - (bubblePaint.ascent() + bubblePaint.descent()) / 2f
                canvas.drawText(fittedText, bubbleSymbolBounds.centerX(), centerY, bubblePaint)
                return
            }
            // Short sounds and paired emoji used to collide with the two thought
            // dots (and Angel's halo). Leave long care confirmations centred.
            val cx = if (isCareCloudOpen?.invoke() == true && textWidth <= width * .42f)
                reactionCenterX(textWidth / 2f, bubblePaint.textSize * .2f) else width / 2f
            val cy = bubblePaint.textSize * 1.2f
            canvas.drawText(fittedText, cx, cy, bubbleStrokePaint)
            canvas.drawText(fittedText, cx, cy, bubblePaint)
        }
    }

    /** Shrinks the bubble text when the overlay window is tight, then ellipsizes. */
    private fun fitBubbleText(text: String): String {
        var size = bubblePaint.textSize
        if (bubblePaint.measureText(text) <= availableBubbleWidth(size)) return text
        val minSize: Float = petSpriteSize * BUBBLE_MIN_TEXT_RATIO
        while (size > minSize) {
            if (bubblePaint.measureText(text) <= availableBubbleWidth(size)) return text
            size = (size - petSpriteSize * BUBBLE_TEXT_STEP_RATIO).coerceAtLeast(minSize)
            setBubbleTextSize(size)
        }
        return TextUtils.ellipsize(
            text,
            bubblePaint,
            availableBubbleWidth(size),
            TextUtils.TruncateAt.END,
        ).toString()
    }

    private fun availableBubbleWidth(textSize: Float): Float =
        (width.toFloat() - textSize * 1.2f).coerceAtLeast(textSize)

    private fun setBubbleTextSize(size: Float) {
        bubblePaint.textSize = size
        bubbleStrokePaint.textSize = size
        bubbleStrokePaint.strokeWidth = size * .18f
        bubbleShadowPaint.textSize = size
    }

    private fun updateCarriedPet(dt: Float, reduced: Boolean) {
        val actor = behavior ?: return
        actor.updateDrag(dt)
        fingerTilt = 0f
        fingerLift = 0f
        if (actor !is BaseBehavior || actor is CorgiBehavior || state != PetState.DRAGGING ||
            reduced || needsQuiet || !android.animation.ValueAnimator.areAnimatorsEnabled()) return
        val carry = actor.carry
        carry.advance(dt)
        if (carry.frame >= 0) currentFrame = carry.frame
        fingerTilt = carry.tilt
        fingerLift = carry.lift * petSpriteSize * spriteScale
    }

    private fun launchPhysics(velocityX: Float, velocityY: Float) {
        physicsBody = PhysicsBody(
            x = windowX.toFloat(),
            y = windowY.toFloat(),
            velocityX = velocityX.coerceIn(-MAX_PHYSICS_LAUNCH_SPEED, MAX_PHYSICS_LAUNCH_SPEED),
            velocityY = velocityY.coerceIn(-MAX_PHYSICS_LAUNCH_SPEED, MAX_PHYSICS_LAUNCH_SPEED)
        )
        state = PetState.FALLING
    }

    private fun updatePhysicsFalling(dt: Float) {
        val body = physicsBody
        if (body == null) {
            state = PetState.IDLE
            behavior?.reset()
            return
        }
        val result = PetPhysics.step(body, dt, bounds, physicsProfileFor(petType))
        physicsBody = result.body
        val params = getWindowParams() ?: return
        params.x = result.body.x.roundToInt()
        params.y = result.body.y.roundToInt()
        updateWindowLayout(params)
        if (behavior is TelaBehavior && result.event == PhysicsEvent.MOVING)
            (behavior as? TelaBehavior)?.followSilk(result.body, dt, isMotionReduced)
        val facing: Float = if (animScaleX < 0f) -1f else 1f
        animScaleY = com.pixelpals.app.core.motion.PetFallDeformation.heightScale(petType,
            result.body.velocityY, petSpriteSize, animScaleY, dt,
            companionPreferences.reducedMotion || !android.animation.ValueAnimator.areAnimatorsEnabled())
        // Reciprocal width preserves apparent area instead of inflating the pet.
        animScaleX = facing / animScaleY
        val dog: CorgiBehavior? = behavior as? CorgiBehavior
        if (dog != null) {
            val clearance: Float = (bounds.floor - result.body.y) / petSpriteSize
            dog.updateSuspension(dt, (clearance / .8f).coerceIn(0f, 1f))
        }
        if (result.event == PhysicsEvent.SETTLED) {
            physicsBody = null
            state = PetState.IDLE
            if (dog != null) dog.finishLanding() else behavior?.reset()
        }
    }

    private fun physicsProfileFor(type: PetType): PhysicsProfile = when (type) {
        PetType.BLOOP, PetType.ANGEL -> PhysicsProfile.FLYING
        PetType.PATITO -> PhysicsProfile.AQUATIC
        PetType.TELA, PetType.MOKI -> PhysicsProfile.EDGE
        PetType.LUMI -> PhysicsProfile.GROUND
        else -> PhysicsProfile.GROUND
    }

    /** False defers the ambient slot until a gesture can start without cutting a walk or turn. */
    private fun maybeShowAmbientMoodBubble(): Boolean {
        if (routine?.isQuietTime == true) return true
        if (CompanionBond.supports(petType) && !needsQuiet && !isTouchPending && !fallbackCareActive &&
            behavior?.isSleeping != true && !scheduledSleep.wantsRest()) {
            val habit = CompanionBond.habit(petType, companionHome, petStatus.bond)
            val learned = personality
            if (learned.established && (isCareCloudOpen?.invoke() == true ||
                    companionPreferences.reducedMotion || !android.animation.ValueAnimator.areAnimatorsEnabled() ||
                    keyboardHeightPx > 0 || initiative?.canInvite(petStatus) != true)) return true
            if (learned.established && behavior?.canInvite != true) return false
            familiarGesture.nextFor(learned, habit, petStatus.bond, petStatus.energy)?.let {
                if (learned.established) behavior?.onBondMoment(it) else respondToHabit(it)
                return true
            }
        }
        val bubble = ambientBubbleOptions().randomOrNull()
        bubble?.let { showBubble(it) }
        return true
    }

    private fun maybeShowTimeGreeting() {
        if (routine?.isQuietTime == true) return
        if (bubbleText != null || state != PetState.IDLE) return
        val now = System.currentTimeMillis()
        if (now - lastTimeGreetingCheckAt < TIME_GREETING_CHECK_INTERVAL_MS) return
        lastTimeGreetingCheckAt = now
        val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        val key = when {
            hour in 6..11 -> "morning"
            hour >= 22 || hour <= 4 -> "night"
            else -> "day"
        }
        if (key == lastTimeWindowKey) return
        lastTimeWindowKey = key
        when (key) {
            "morning" -> showBubble("☀️")
            "night" -> showBubble("🌙")
            else -> Unit
        }
    }

    private fun welcomeBubble(): String {
        val userName: String = companionPreferences.userName.trim()
        if (userName.isNotEmpty()) return context.getString(R.string.pet_welcome_named, userName)
        return when (petPersonality) {
            PetPersonality.ANGELIC -> "✨"
            PetPersonality.CHAOTIC -> "😈"
            PetPersonality.LOYAL -> "🐾"
            PetPersonality.SWEET -> "💖"
            PetPersonality.ELEGANT -> "🎀"
            PetPersonality.BOUNCY -> "🫧"
            PetPersonality.CURIOUS -> "👀"
            PetPersonality.DREAMY -> "☁️"
        }
    }

    private fun interactionBubble(): String {
        val highBond = petStatus.bond >= 35
        val options = when (petPersonality) {
            PetPersonality.ANGELIC -> listOf("✨", "🤍", if (highBond) "🪽" else "💫")
            PetPersonality.CHAOTIC -> listOf("😈", "⚡", if (highBond) "🔥" else "🎉")
            PetPersonality.LOYAL -> listOf("🐾", "💛", if (highBond) "🦴" else "✨")
            PetPersonality.SWEET -> listOf("💖", "🌸", if (highBond) "🥹" else "😊")
            PetPersonality.ELEGANT -> listOf("🎀", "✨", if (highBond) "👑" else "😌")
            PetPersonality.BOUNCY -> listOf("🫧", "🎉", if (highBond) "💥" else "😄")
            PetPersonality.CURIOUS -> listOf("👀", "🌟", if (highBond) "🪿" else "❔")
            PetPersonality.DREAMY -> listOf("☁️", "🌙", if (highBond) "💤" else "⭐")
        }
        return options.random()
    }

    private fun updatePetStatus(updated: PetStatusSnapshot) {
        statusLoaded = updated.petId == petType.name.lowercase()
        companionTraits = personality.movement(CompanionTraits.derive(petType, companionHome, updated.bond))
        val previous: PetStatusSnapshot = petStatus
        petStatus = updated
        signals?.invalidateNeed(updated)
        onCareStatusChanged?.invoke()
        behavior?.onStatusChanged(previous, updated)
        if (previous.condition != updated.condition) {
            analytics.track(
                "pet_condition_changed",
                mapOf(
                    "pet_id" to updated.petId,
                    "from" to previous.condition.name.lowercase(),
                    "to" to updated.condition.name.lowercase(),
                ),
            )
        }
        invalidate()
    }

    private fun careActionBubble(action: CareAction): String {
        return when (action) {
            CareAction.FEED -> listOf("🍓", "🍪", "😋").random()
            CareAction.CLEAN -> listOf("🫧", "✨", "🛁").random()
            CareAction.PLAY -> listOf("🎉", "💫", "😄").random()
            CareAction.REST -> listOf("💤", "🌙", "☁️").random()
            CareAction.CHECK_IN -> listOf("💖", "✨", "😊").random()
            CareAction.MEDICINE -> listOf("💊", "💛", "🤗").random()
        }
    }

    private fun ambientBubbleOptions(): List<String> {
        val moodOptions = when (petStatus.mood) {
            PetMood.HAPPY -> listOf("✨", "💛")
            PetMood.SLEEPY -> listOf("💤", "🌙")
            PetMood.HUNGRY -> listOf("🍪", "🍓")
            PetMood.DIRTY -> listOf("🫧", "💧")
            PetMood.BORED -> listOf("🎈", "❔")
            PetMood.EXCITED -> listOf("✨", "🎉", "💫")
        }
        val personalityBonus = when (petPersonality) {
            PetPersonality.ANGELIC -> listOf("🤍")
            PetPersonality.CHAOTIC -> listOf("😈")
            PetPersonality.LOYAL -> listOf("🐾")
            PetPersonality.SWEET -> listOf("🌸")
            PetPersonality.ELEGANT -> listOf("🎀")
            PetPersonality.BOUNCY -> listOf("🫧")
            PetPersonality.CURIOUS -> listOf("👀")
            PetPersonality.DREAMY -> listOf("☁️")
        }
        return moodOptions + personalityBonus
    }

    // Manejo de arrastre (drag and drop)
    private var initialX = 0
    private var initialY = 0
    private var initialTouchX = 0f
    private var initialTouchY = 0f

    private fun visibleDiscovery(): String? {
        val selected = discovery ?: return null
        if ((routine?.showingDiscovery != true && !selected.visiting) ||
            !selected.hasTarget || !canExplore()) return null
        return selected.item?.id
    }

    private fun canExplore(): Boolean = isAnimating && !needsQuiet && keyboardHeightPx <= 0 &&
        !companionPreferences.reducedMotion && android.animation.ValueAnimator.areAnimatorsEnabled() &&
        !scheduledSleep.active && !scheduledSleep.wantsRest() && behavior?.isSleeping != true &&
        desktopCare?.isActive != true && !fallbackCareActive && isCareCloudOpen?.invoke() != true

    private fun exploreObject(id: String): Boolean {
        if (discovery?.item?.id != id || !canExplore()) return false
        routine?.interrupt()
        rememberDesktopSpot(inspecting = true)
        discovery?.interrupt()
        (responses?.emotions ?: instinctEmotions)?.explored(CareSceneOrigin.OVERLAY)
        if (instinctClock != null && state == PetState.IDLE) {
            val effect = EmotionalEffect(CompanionEmotion.CURIOUS, .8f)
            if (pauseRoutine != null) pauseRoutine.respond(effect.pauseAccent())
            else showInstinctEffect(effect, reply = true)
        }
        reactions?.stroke(android.os.SystemClock.elapsedRealtime(), true)
        return true
    }

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        if (visibleDiscovery() != null) {
            val label = DecorationPresentation.title(context, requireNotNull(discovery?.item), petType)
            info.addAction(AccessibilityNodeInfo.AccessibilityAction(
                R.id.companionInspect, context.getString(R.string.home_explore_item, label)))
        }
        if (initiative?.story != null && routineToy?.loaded == true) {
            info.addAction(AccessibilityNodeInfo.AccessibilityAction(
                R.id.companionRoomPlay, context.getString(R.string.home_room_play)))
        }
        if (lumiStar?.visible == true && canCatchStar()) {
            info.addAction(AccessibilityNodeInfo.AccessibilityAction(
                R.id.desktopCatchStar, context.getString(R.string.desktop_catch_star)))
        }
    }

    override fun performAccessibilityAction(action: Int, arguments: Bundle?): Boolean {
        if (action == R.id.companionRoomPlay) return initiative?.story?.ticket?.id?.let(::answerToy) ?: false
        if (action == R.id.companionInspect) return visibleDiscovery()?.let(::exploreObject) ?: false
        if (action != R.id.desktopCatchStar) return super.performAccessibilityAction(action, arguments)
        if (lumiStar == null || !canCatchStar() || !lumiStar.catchStar(initiative?.story != null)) return false
        onStarCaught()
        return true
    }

    private fun answerToy(id: Long): Boolean {
        val daily = routine ?: return false
        if (routineToy?.loaded != true || initiative?.acceptsStory(id, petStatus) != true ||
            !isAnimating || needsQuiet || state != PetState.IDLE || keyboardHeightPx > 0 ||
            companionPreferences.reducedMotion || isCareCloudOpen?.invoke() == true || scheduledSleep.active) return false
        clearInvitation(acknowledge = true)
        daily.answerToy(windowX.toFloat() / bounds.width.coerceAtLeast(1), behavior?.facingLeft == true) {
            responses?.remember(CareSceneOrigin.OVERLAY, CareSceneAction.PLAY, true)
        }
        return true
    }

    private fun onStarCaught(): Unit {
        responses?.remember(CareSceneOrigin.OVERLAY, CareSceneAction.PLAY,
            initiative?.current(petStatus)?.action == CareSceneAction.PLAY)
        clearInvitation(acknowledge = true, keepCatch = true)
        reactions?.afterPlay(android.os.SystemClock.elapsedRealtime(), true)
    }

    override fun performClick(): Boolean {
        super.performClick()
        if (desktopCare?.isActive == true) return true
        interruptInstinct()
        val suggested = initiative?.current(petStatus)?.action ?: signals?.currentNeed(petStatus)?.takeIf {
            !companionPreferences.reducedMotion && android.animation.ValueAnimator.areAnimatorsEnabled() &&
                !scheduledSleep.wantsRest() && !scheduledSleep.active && !needsQuiet
        }
        if (petType != PetType.GINGER) rememberDesktopSpot()
        clearInvitation(acknowledge = true)
        performAffection { behavior?.onInteract() }
        onCareAffordance?.invoke(suggested)
        return true
    }

    private fun performAffection(action: () -> Unit): Unit {
        val keepFalling: Boolean = state == PetState.FALLING && physicsBody != null
        val fallingScaleX: Float = animScaleX
        val fallingScaleY: Float = animScaleY
        state = PetState.INTERACTING
        action()
        if (keepFalling) {
            // Affection must not suspend the shared physics owner mid-flight.
            state = PetState.FALLING
            animScaleX = fallingScaleX
            animScaleY = fallingScaleY
        }
    }

    var onCareAffordance: ((CareSceneAction?) -> Unit)? = null
    var isCareCloudOpen: (() -> Boolean)? = null
    var onCareStatusChanged: (() -> Unit)? = null
    var onCareDismiss: (() -> Unit)? = null
    var onDesktopPositionChanged: ((Int, Int) -> Unit)? = null
    var onFetchBallChanged: ((CorgiFetchFrame?) -> Unit)? = null
    var onYarnBallChanged: ((GingerYarnDesktopFrame?) -> Unit)? = null

    /** A hidden window may never receive ACTION_CANCEL. Do not reset ordinary locomotion
     * for a pending tap, or cancel a fall that already has a physics owner. */
    private fun cancelPendingTouch() {
        val manipulating: Boolean = behaviorOwnsTouch || state == PetState.DRAGGING ||
            (velocityTracker != null && !isTouchPending)
        pressedStory = null
        pressedStar = false
        pressedObject = null
        frameHandler.removeCallbacks(holdRunnable)
        isTouchPending = false
        behaviorOwnsTouch = false
        gestureRecognizer.onCancel()
        recycleVelocityTracker()
        if (!manipulating) return
        behavior?.onGestureCancelled()
        if (state == PetState.FALLING && physicsBody != null) return
        physicsBody = null
        state = PetState.IDLE
        behavior?.reset()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked != MotionEvent.ACTION_DOWN && !behaviorOwnsTouch && velocityTracker == null &&
            event.actionMasked != MotionEvent.ACTION_CANCEL) return false
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            frameClock.expedite()
            scheduledSleep.wakeForInteraction()?.let { behavior?.onScheduledSleepInterrupted(it) }
        }
        val params = getWindowParams() ?: return false

        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                interruptInstinct()
                if (memory?.active?.special != null) clearInvitation()
                // La ventana táctil envuelve al sprite: cualquier toque dentro
                // de ella es un toque a la mascota (fuera, pasa a la app de abajo).
                if (desktopCare?.isMovingPet == true) cancelDesktopCare()
                val localX = event.x - localMoveX
                val localY = event.y - localMoveY
                pressedObject = visibleDiscovery()?.takeIf { discovery?.contains(localX, localY) == true }
                discovery?.interrupt()
                reactions?.interrupt()
                routine?.interrupt()
                pressedStar = lumiStar?.hits(localX, localY) == true && canCatchStar()
                pressedStory = if (pressedStar) initiative?.story?.ticket?.id else routineToy?.hits(localX, localY)
                if (hasLocalMove) {
                    applyWindowPosition()
                    invalidate()
                }
                behaviorOwnsTouch = pressedStory == null && pressedObject == null && behavior?.onTouchDown(event.rawX, event.rawY) == true
                if (behaviorOwnsTouch) return true
                gestureRecognizer.onDown(event.rawX, event.rawY, event.eventTime)
                velocityTracker?.recycle()
                velocityTracker = VelocityTracker.obtain()
                addMovementToVelocityTracker(event)
                initialX = params.x
                initialY = params.y
                initialTouchX = event.rawX
                initialTouchY = event.rawY
                isTouchPending = true
                frameHandler.removeCallbacks(holdRunnable)
                if (pressedStory == null && !pressedStar && pressedObject == null && desktopCare?.isActive != true) {
                    frameHandler.postDelayed(holdRunnable, ViewConfiguration.getLongPressTimeout().toLong())
                }
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (behaviorOwnsTouch) return true
                addMovementToVelocityTracker(event)
                val gesture = gestureRecognizer.onMove(event.rawX, event.rawY, event.eventTime)
                if (gesture.type == PetGestureType.DRAG_STARTED) {
                    accents.motion.reset()
                    clearInvitation()
                    pressedStory = null
                    pressedObject = null
                    pressedStar = false
                    lumiStar?.reset()
                    onCareDismiss?.invoke()
                    cancelDesktopCare()
                    isTouchPending = false
                    frameHandler.removeCallbacks(holdRunnable)
                    if (physicsBody != null) {
                        // The pet may have fallen since DOWN; catch it at its current position.
                        initialX = params.x
                        initialY = params.y
                        initialTouchX = event.rawX
                        initialTouchY = event.rawY
                    }
                    physicsBody = null
                    state = PetState.DRAGGING
                    fingerTilt = 0f
                    fingerLift = 0f
                    (behavior as? BaseBehavior)?.carry?.begin(initialTouchX, initialTouchY, event.eventTime)
                    behavior?.onDragStart(
                        pointerX = event.rawX,
                        pointerY = event.rawY,
                        grabOffsetX = initialTouchX - initialX,
                        grabOffsetY = initialTouchY - initialY,
                    )
                }
                if (state == PetState.DRAGGING && gesture.type != PetGestureType.NONE) {
                    (behavior as? BaseBehavior)?.carry?.move(event.rawX, event.rawY, event.eventTime, petSpriteSize * spriteScale)
                    if (behavior?.usesRuntimeInput == true) {
                        behavior?.onDragMove(event.rawX, event.rawY)
                        // Runtime movement publishes a frame between ticks. Preserve the active peek or blink.
                        val carry = (behavior as? BaseBehavior)?.carry
                        if (state == PetState.DRAGGING && carry != null && carry.frame >= 0 &&
                            !isMotionReduced && !needsQuiet && android.animation.ValueAnimator.areAnimatorsEnabled())
                            currentFrame = carry.frame
                    } else {
                        params.x = (initialX + (event.rawX - initialTouchX).toInt())
                            .coerceIn(bounds.left, bounds.right)
                        params.y = (initialY + (event.rawY - initialTouchY).toInt())
                            .coerceIn(bounds.top, bounds.floor)
                        updateWindowLayout(params)
                    }
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                if (state == PetState.DRAGGING) reactions?.leave()
                if (behaviorOwnsTouch) {
                    behaviorOwnsTouch = false
                    behavior?.onTouchUp()
                    return true
                }
                frameHandler.removeCallbacks(holdRunnable)
                isTouchPending = false
                addMovementToVelocityTracker(event)
                val storyId = pressedStory
                pressedStory = null
                if (storyId == null && behavior?.onTouchUp() == true) {
                    gestureRecognizer.onCancel()
                    recycleVelocityTracker()
                    return true
                }
                velocityTracker?.computeCurrentVelocity(1000, maximumFlingVelocity)
                val shaken: Boolean = state == PetState.DRAGGING &&
                    (behavior as? BaseBehavior)?.carry?.shouldDampen(event.eventTime) == true
                val flingVX = if (shaken) 0f else velocityTracker?.xVelocity ?: 0f
                val flingVY = if (shaken) 0f else velocityTracker?.yVelocity ?: 0f
                val gesture = gestureRecognizer.onUp(flingVX, flingVY, event.eventTime)
                when (gesture.type) {
                    PetGestureType.TAP -> if (storyId != null && !pressedStar) {
                        answerToy(storyId)
                    } else if (pressedStar) {
                        if ((storyId == null || initiative?.acceptsStory(storyId, petStatus) == true) &&
                            canCatchStar() && lumiStar?.catchStar(storyId != null) == true) {
                            onStarCaught()
                        }
                    } else if (pressedObject != null) {
                        pressedObject?.let(::exploreObject)
                    } else {
                        accent(CosmeticEffect.Trigger.TAP, event.x < width * .5f)
                        performClick()
                    }
                    PetGestureType.FLING,
                    PetGestureType.RELEASE,
                    -> {
                        if (behavior?.usesRuntimeInput == true) {
                            if (gesture.type == PetGestureType.FLING) {
                                behavior?.onFling(flingVX, flingVY)
                            } else {
                                behavior?.onRelease(flingVX, flingVY)
                            }
                        } else {
                            if (gesture.type == PetGestureType.FLING) behavior?.onFling(flingVX, flingVY)
                            else behavior?.onRelease(flingVX, flingVY)
                        }
                        if (behavior?.usesRuntimeInput != true && state == PetState.DRAGGING) {
                            launchPhysics(
                                if (gesture.type == PetGestureType.FLING) flingVX else 0f,
                                if (gesture.type == PetGestureType.FLING) flingVY else 0f,
                            )
                        }
                    }
                    PetGestureType.HOLD_RELEASED -> {
                        behavior?.onHoldReleased()
                        accent(CosmeticEffect.Trigger.STROKE, event.x < width * .5f)
                    }
                    else -> Unit
                }
                pressedStar = false
                pressedObject = null
                recycleVelocityTracker()
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                reactions?.leave()
                cancelPendingTouch()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        refreshScreenMetrics()
    }

    override fun onDetachedFromWindow() {
        accents.motion.reset()
        // Si la vista se retira sin pasar por PetService.removePetOverlay, el
        // bucle de frames debe detenerse antes de destruir el comportamiento:
        // pauseAnimation cancela el cuidado, vuelca el progreso, retira el frame
        // runnable y pausa el behavior (B3).
        pauseAnimation()
        progress.flush()
        behavior?.destroy()
        uiScope.cancel()
        super.onDetachedFromWindow()
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        accents.motion.reset()
        routine?.interrupt()
        cancelDesktopCare()
        super.onConfigurationChanged(newConfig)
        val previousBounds: PetBounds = bounds
        refreshScreenMetrics()
        if (bounds != previousBounds) reconcileViewport()
    }

    private fun reconcileViewport() {
        interruptInstinct()
        val params: WindowManager.LayoutParams = getWindowParams() ?: return
        frameHandler.removeCallbacks(holdRunnable)
        isTouchPending = false
        behaviorOwnsTouch = false
        recycleVelocityTracker()
        velocityX = 0f
        velocityY = 0f
        state = PetState.IDLE
        params.x = params.x.coerceIn(bounds.left, bounds.right)
        params.y = params.y.coerceIn(bounds.top, bounds.floor)
        updateWindowLayout(params)
        behavior?.onViewportChanged()
        invalidate()
    }

    private fun recycleVelocityTracker() {
        velocityTracker?.recycle()
        velocityTracker = null
    }

    private fun addMovementToVelocityTracker(event: MotionEvent) {
        val tracker = velocityTracker ?: return
        val rawEvent = MotionEvent.obtain(event)
        rawEvent.offsetLocation(event.rawX - event.x, event.rawY - event.y)
        tracker.addMovement(rawEvent)
        rawEvent.recycle()
    }

    private fun refreshScreenMetrics() {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val metrics = wm.currentWindowMetrics
            screenWidth = metrics.bounds.width()
            screenHeight = metrics.bounds.height()
            val bars = metrics.windowInsets.getInsets(WindowInsets.Type.systemBars())
            topSystemInsetPx = bars.top
            bottomSystemInsetPx = bars.bottom
        } else {
            @Suppress("DEPRECATION")
            val metrics = DisplayMetrics().also { wm.defaultDisplay.getMetrics(it) }
            screenWidth = metrics.widthPixels
            screenHeight = metrics.heightPixels
            topSystemInsetPx = 0
            bottomSystemInsetPx = 0
        }
    }

    private companion object {
        const val BUBBLE_TEXT_RATIO = 0.18f
        const val BUBBLE_MIN_TEXT_RATIO = 0.12f
        const val BUBBLE_TEXT_STEP_RATIO = 0.01f
        const val TIME_GREETING_CHECK_INTERVAL_MS = 60_000L
        const val MAX_PHYSICS_LAUNCH_SPEED = 2_200f
    }
}
