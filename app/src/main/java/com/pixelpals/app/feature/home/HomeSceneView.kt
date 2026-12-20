package com.pixelpals.app.feature.home

import com.pixelpals.app.feature.care.PetDreamPainter

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import com.pixelpals.app.R
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.stage.PetStageRegistry
import com.pixelpals.app.core.visuals.LumiMagicPainter
import com.pixelpals.app.database.CompanionHomeEntity
import com.pixelpals.app.database.HomeDecorationEntity
import com.pixelpals.app.feature.treasure.TreasureSymbol
import java.time.LocalTime
import kotlin.math.*

private const val TELA_HOME_FRAME_DELAY_MS: Long = 33L
private const val LUMI_MAGIC_FIRST_DELAY_SECONDS: Float = 4.5f
private const val LUMI_MAGIC_COOLDOWN_SECONDS: Float = 10f

class HomeSceneView(context: Context) : View(context) {
    private val dreamPainter: PetDreamPainter = PetDreamPainter(use3d = true)
    private val painter: HomeScenePainter = HomeScenePainter()
    private var art3d: Home3dArtwork? = null
    private var loadingPet: Boolean = false
    private val paint: Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val bitmapPaint: Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val nightPaint: Paint = Paint().apply { color = 0x5523304D }
    private val treasurePaint: Paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val actor: RectF = RectF()
    private val draggedBounds: RectF = RectF()
    private val gridBounds: Array<RectF> = Array(HomeGrid.COLUMNS * HomeGrid.ROWS) { index ->
        val column: Int = index % HomeGrid.COLUMNS
        val row: Int = index / HomeGrid.COLUMNS
        RectF(65f + column * 175f, 330f + row * 103f, 210f + column * 175f, 475f + row * 103f)
    }
    private var profile: CompanionProfile = CompanionProfiles.forPet(PetType.CORGI)
    private var hour: Int = LocalTime.now().hour
    private var lastMinute: Long = 0L
    private val preferences: CompanionPreferences = CompanionPreferences(context)
    private var locomotion: HomeLocomotion? = null
    private var loadGeneration: Int = 0
    var pet: PetType = PetType.CORGI
        private set
    private var currentStage: PetStage = PetStage.ADULT
    private var traits = CompanionTraits.derive(PetType.CORGI, null, 0)
    var home: CompanionHomeEntity? = null
        set(value) { field = value; traits = CompanionTraits.derive(pet, value, bond) }
    var environment: HomeEnvironment = HomeEnvironment.COZY
    var placements: List<HomeDecorationEntity> = emptyList()
        set(value) { if (field != value) field = value.sortedBy { it.row } }
    var treasure: String? = null
    var isTravelling: Boolean = false
    var isEditing: Boolean = false
        set(value) {
            val changed: Boolean = field != value
            field = value
            if (value) {
                yarnPlay = null
                yarnPlayToy = null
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
    var energy: Int = 75
    var isUnwell: Boolean = false
    var bond: Int = 0
        set(value) { field = value; traits = CompanionTraits.derive(pet, home, value) }
    private val cosmetics: SceneCosmeticPainter = SceneCosmeticPainter()
    private var cosmeticFilter: ColorFilter? = null
    var cosmeticEffect: com.pixelpals.app.data.catalog.CosmeticEffect? = null
        set(value) {
            if (field == value) return
            field = value
            cosmeticFilter = (value as? com.pixelpals.app.data.catalog.CosmeticEffect.TintEffect)?.let { ColorMatrixColorFilter(it.toColorMatrix()) }
            invalidate()
        }
    var onObject: ((Decoration) -> Unit)? = null
    var onPet: (() -> Unit)? = null
    var onPlace: ((String, Int, Int) -> Unit)? = null
    private var pendingPlacement: String? = null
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
    private var treeVisit: GingerTreeVisit? = null
    private var yarnPlay: GingerYarnPlay? = null
    private var yarnPlayToy: HomeDecorationEntity? = null
    private var yukiHeat: YukiHomeHeat = YukiHomeHeat()
    private val thermalMemory: com.pixelpals.app.core.thermal.YukiThermalMemory =
        com.pixelpals.app.core.thermal.YukiThermalMemory(context)
    private var nextTemperatureRead: Long = 0L
    internal var temperatureReader: () -> Float? = {
        com.pixelpals.app.core.thermal.YukiThermalSignal.readEffectiveCelsius(context)
    }
    private var web: TelaHomeWeb = TelaHomeWeb()
    private val webPainter: TelaHomeWebPainter = TelaHomeWebPainter()
    private var lumiMagicRemaining: Float = 0f
    private var lumiMagicCooldown: Float = LUMI_MAGIC_FIRST_DELAY_SECONDS
    var onWebHuntRequested: ((Int) -> Unit)? = null
    var onWebMealReady: (() -> Unit)? = null
    fun huntFly(index: Int = -1): Boolean {
        if (pet != PetType.TELA || isEditing || isTravelling || !showPet || isPaused) return false
        val selected: Int = if (index < 0) web.flies.indices.firstOrNull(web::isFlyVisible) ?: return false else index
        val started: Boolean = web.hunt(selected)
        if (started) { invalidate(); schedule() }
        return started
    }
    fun cancelWebHunt(): Unit { web.cancelHunt(); invalidate() }
    fun finishWebMeal(success: Boolean): Unit { web.finishMeal(success); invalidate() }

    /**
     * Tapping Ginger's yarn ball brings her to play in the room. If she is
     * already in PLAY the reactive routine starts at once; otherwise the
     * normal approach-to-toy walk brings her over and the PLAY trigger runs.
     */
    fun playWithYarn(): Boolean {
        if (pet != PetType.GINGER || isEditing || isTravelling || !showPet || isMotionReduced) return false
        if (yarnPlay != null) return true
        if (treeVisit != null) return false
        val toy: HomeDecorationEntity = activeYarnToy() ?: return false
        if (motion.activity == CompanionActivity.PLAY) {
            yarnPlayToy = toy
            yarnPlay = GingerYarnPlay(motion.x, motion.y, objectBounds(toy).centerX())
        } else {
            motion.beginIntent(CompanionIntent.PLAY)
        }
        invalidate(); schedule()
        return true
    }

    private fun activeYarnToy(): HomeDecorationEntity? {
        val toy: HomeDecorationEntity = placements.firstOrNull {
            it.decorationId == home?.favoriteObject && DecorationCatalog.find(it.decorationId)?.kind == DecorationKind.TOY
        } ?: placements.firstOrNull { DecorationCatalog.find(it.decorationId)?.kind == DecorationKind.TOY } ?: return null
        return toy.takeIf { it.decorationId == "ball" || it.decorationId == "yarn" }
    }

    fun exploreTree(): Unit {
        if (pet != PetType.GINGER || isEditing || isTravelling || !showPet || isMotionReduced || treeVisit != null || yarnPlay != null) return
        treeVisit = GingerTreeVisit(motion.x, motion.y)
        invalidate(); schedule()
    }
    private var motion: CompanionMotion = CompanionMotion()
    internal var reviewSeed: Int? = null
    internal var reviewHour: Int? = null
    internal var previewTimeScale: Float = 1f
    internal var previewReducedMotion: Boolean = false
    private var restPreview: Boolean = false
    /** True while this scene is showing the companion-only onboarding rest preview. */
    val isRestPreviewMode: Boolean get() = restPreview
    /** True once the rest preview has actually reached the official REST state. */
    val isRestingPreview: Boolean get() = restPreview && motion.activity == CompanionActivity.REST
    private val isMotionReduced: Boolean get() = previewReducedMotion || preferences.reducedMotion || !ValueAnimator.areAnimatorsEnabled()
    private var describedDream: Boolean? = null
    private var lastFrame: Long = 0L
    private var running: Boolean = false
    private var isPaused: Boolean = false
    private val tick: Runnable = object : Runnable {
        override fun run(): Unit {
            running = false
            if (isPaused || !isAttachedToWindow || !isShown) { lastFrame = 0; return }
            val now: Long = SystemClock.uptimeMillis()
            if (lastFrame > 0 && now - lastFrame < 16) { schedule(); return }
            val minute: Long = System.currentTimeMillis() / 60_000
            if (minute != lastMinute) { hour = LocalTime.now().hour; lastMinute = minute }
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
        loadGeneration++
        locomotion = null
        art3d = null
        treeVisit = null
        yarnPlay = null
        yarnPlayToy = null
        web = TelaHomeWeb()
        yukiHeat = YukiHomeHeat()
        nextTemperatureRead = 0L
        lumiMagicRemaining = 0f
        lumiMagicCooldown = LUMI_MAGIC_FIRST_DELAY_SECONDS
        cancelTick()
        invalidate()
    }

    internal val renderedActorSize: Float get() = actor.width()
    internal val isPetLoaded: Boolean get() = locomotion != null

    /** Hides stale vector/old art while a pet scene is loading. */
    internal fun beginLoad(): Unit {
        loadingPet = true
        invalidate()
    }

    internal val activity: CompanionActivity get() = motion.activity
    internal val yarnPlayPhase: GingerYarnPlay.Phase? get() = yarnPlay?.phase

    internal fun advanceScene(delta: Long): Unit {
        val step: Long = if (restPreview) CompanionRestPreview.previewDeltaMs(delta) else delta
        activeTime += step.coerceIn(0, 100)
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
                motion.settleWithoutMovement(false)
                return
            }
            if (wasHot) motion.settleWithoutMovement(false)
        }
        if (pet == PetType.TELA) {
            val resting: Boolean = reviewSeed == null && deviceRest.shouldRest(preferences.restSchedule)
            val sleeping: Boolean = motion.advanceScheduledRest((resting || energy <= 25 || isUnwell) && !web.isHunting, delta / 1000f)
            val waking: Boolean = motion.advanceScheduledWake(delta / 1000f)
            if (web.advance(delta / 1000f, isMotionReduced, sleeping || waking,
                    profile.tempo * traits.tempo, traits.initiative)) onWebMealReady?.invoke()
            return
        }
        treeVisit?.let { visit ->
            visit.advance(delta / 1000f)
            if (visit.phase == GingerTreeVisit.Phase.DONE) {
                motion.finishExcursion(visit.facingLeft)
                treeVisit = null
            }
            return
        }
        yarnPlay?.let { play ->
            play.advance(delta / 1000f)
            if (play.phase == GingerYarnPlay.Phase.DONE) {
                motion.finishExcursion(play.facingLeft, play.x, play.y)
                yarnPlay = null
                yarnPlayToy = null
            }
            return
        }
        val toy = placements.firstOrNull { it.decorationId == home?.favoriteObject && DecorationCatalog.find(it.decorationId)?.kind == DecorationKind.TOY }
            ?: placements.firstOrNull { DecorationCatalog.find(it.decorationId)?.kind == DecorationKind.TOY }
        val bed = placements.firstOrNull { it.decorationId == CareDecorationSelection.bed(placements) }
        if (toy != null && !isMotionReduced && !isEditing && motion.activity == CompanionActivity.PLAY &&
            !motion.isTurning && !motion.isApproaching && !motion.isPreparing &&
            (toy.decorationId == "pinwheel" || (toy.decorationId == "ball" && pet == com.pixelpals.app.core.domain.PetType.TARO))) {
            toyAngles[toy.decorationId] = ((toyAngles[toy.decorationId] ?: 0f) + delta.coerceIn(0, 100) * .09f) % 360f
        }
        if (reviewSeed == null && motion.advanceScheduledRest(
                deviceRest.shouldRest(preferences.restSchedule), delta / 1000f,
                bed?.takeUnless { isMotionReduced }?.let { objectBounds(it).centerX() },
                bed?.let { objectBounds(it).bottom - 30f } ?: 650f,
                profile.tempo * traits.tempo * traits.initiative)) {
            return
        }
        if (isMotionReduced) {
            if (pet == PetType.LUMI) lumiMagicRemaining = 0f
            motion.settleWithoutMovement(energy <= 25 || isUnwell, reduced = true)
            return
        }
        if (pet == PetType.LUMI) {
            val magicSeconds: Float = locomotion?.magicClipDurationSeconds ?: 0f
            if (magicSeconds <= 0f || motion.activity == CompanionActivity.REST || motion.activity == CompanionActivity.WAKE) {
                lumiMagicRemaining = 0f
            } else if (lumiMagicRemaining > 0f) {
                lumiMagicRemaining = (lumiMagicRemaining - delta / 1000f).coerceAtLeast(0f)
                return
            } else {
                lumiMagicCooldown -= delta / 1000f
                if (lumiMagicCooldown <= 0f && motion.speed < 10f && !motion.isTurning &&
                    (motion.activity == CompanionActivity.GREET || motion.activity == CompanionActivity.OBSERVE || motion.activity == CompanionActivity.EXPLORE)) {
                    lumiMagicRemaining = magicSeconds
                    lumiMagicCooldown = LUMI_MAGIC_COOLDOWN_SECONDS
                    return
                }
            }
        }
        val toyCenter: Float = toy?.let { objectBounds(it).centerX() } ?: 500f
        val toyStand: Float = if (toy == null) 500f else toyCenter + if (toyCenter < 500f) 100f else -100f
        motion.context = CompanionIntentContext(energy, isUnwell, toy != null, bed != null, profile.curiosity,
            ((home?.playCount ?: 0) / 30f).coerceIn(0f, 1f), (.3f + bond / 140f).coerceIn(0f, 1f))
        motion.advance(delta / 1000f, toyStand,
            bed?.let { objectBounds(it).centerX() } ?: 500f, profile.tempo * traits.tempo * traits.initiative, bond,
            toy?.let { objectBounds(it).bottom - 30f } ?: 650f, bed?.let { objectBounds(it).bottom - 30f } ?: 650f, toy?.let { toyCenter < toyStand })
        if (pet == PetType.GINGER && yarnPlay == null && reviewSeed == null && !isMotionReduced && !isEditing &&
            motion.activity == CompanionActivity.PLAY && toy != null && (toy.decorationId == "ball" || toy.decorationId == "yarn")) {
            yarnPlayToy = toy
            yarnPlay = GingerYarnPlay(motion.x, motion.y, objectBounds(toy).centerX())
        }
    }

    suspend fun loadPet(type: PetType, stage: PetStage = PetStageRegistry.stageOf(type)): Unit {
        val generation: Int = ++loadGeneration
        loadingPet = true
        if (pet != type || currentStage != stage) {
            isEditing = false
            didMove = true // Ignore the release of a gesture begun with the previous pet.
            parent?.requestDisallowInterceptTouchEvent(false)
        }
        pet = type
        currentStage = stage
        treeVisit = null
        yarnPlay = null
        yarnPlayToy = null
        yukiHeat = YukiHomeHeat()
        nextTemperatureRead = 0L
        web = TelaHomeWeb()
        describedDream = null
        lumiMagicRemaining = 0f
        lumiMagicCooldown = LUMI_MAGIC_FIRST_DELAY_SECONDS
        profile = CompanionProfiles.forPet(type)
        traits = CompanionTraits.derive(type, home, bond)
        locomotion = null
        art3d = null
        val walk: HomeLocomotion = HomeLocomotion.load(context, type, stage)
        val sceneArt: Home3dArtwork? = if (restPreview) null else Home3dArtwork.load(context, type)
        // A release or a newer load while the atlas was decoding owns the scene now.
        if (pet != type || generation != loadGeneration) return
        motion = CompanionMotion(
            CompanionIntentSelector(reviewSeed?.let { kotlin.random.Random(it) } ?: kotlin.random.Random.Default),
            walk.turnDurationSeconds,
            walk.turnCommitSeconds,
            gingerPostures = walk.gingerPosturePack,
            gingerRestArtwork = walk.gingerRestPack,
        )
        if (restPreview) {
            motion.context = CompanionIntentContext(energy = 0, hasToy = false, hasBed = false)
            motion.beginIntent(CompanionIntent.REST)
        }
        locomotion = walk
        art3d = sceneArt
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

    override fun onDraw(canvas: Canvas): Unit {
        super.onDraw(canvas)
        if (width == 0 || height == 0) return
        if (restPreview) {
            drawRestPreview(canvas)
            return
        }
        if (loadingPet) return
        canvas.save(); canvas.scale(width / 1000f, height / 760f)
        canvas.clipRect(0f, 0f, 1000f, 760f)
        drawBackground(canvas)
        drawSignature(canvas)
        if (isEditing && !isDrawingPostcard) drawGrid(canvas)
        val actorVisible = showPet && !isTravelling
        drawDecorations(canvas) { pet == PetType.TELA || !actorVisible || HomeDepth.isBehindPet(objectBounds(it).bottom - 30f, motion.y) }
        if (pet == PetType.TELA) webPainter.draw(canvas, web, activeTime / 1000f, isMotionReduced)
        drawYarnPlayBall(canvas)
        if (actorVisible) drawCompanion(canvas)
        if (pet == PetType.TELA && web.isEating) webPainter.drawFlies(canvas, web, activeTime / 1000f, isMotionReduced)
        if (actorVisible && pet != PetType.TELA) drawDecorations(canvas) { !HomeDepth.isBehindPet(objectBounds(it).bottom - 30f, motion.y) }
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

    private inline fun drawDecorations(canvas: Canvas, include: (HomeDecorationEntity) -> Boolean): Unit {
        placements.forEach { position ->
            if (include(position) && position != yarnPlayToy && (isDrawingPostcard || position.decorationId != dragged?.decorationId)) {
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
        // Bring the ball from its slot to Ginger's side at lower-body height.
        val sideCenterY: Float = play.startY - GingerYarnPlay.PET_HEIGHT * GingerYarnPlay.BALL_SIDE_HEIGHT
        val rise: Float = if (play.phase == GingerYarnPlay.Phase.CROUCH) {
            val t: Float = (play.elapsed / play.phaseDuration).coerceIn(0f, 1f)
            val inverse: Float = 1f - t
            1f - inverse * inverse
        } else {
            1f
        }
        val centerY: Float = original.centerY() + (sideCenterY - original.centerY()) * rise - play.ballLift
        val halfHeight: Float = original.height() / 2f
        val dest: RectF = RectF(original.left + dx, centerY - halfHeight, original.right + dx, centerY + halfHeight)
        canvas.save()
        canvas.rotate(play.ballRotation, dest.centerX(), dest.centerY())
        canvas.drawBitmap(bitmap, null, fittedRect(bitmap, dest), bitmapPaint)
        canvas.restore()
    }

    private fun drawDecoration(canvas: Canvas, item: Decoration, position: HomeDecorationEntity): Unit {
        val bounds: RectF = objectBounds(position)
        val activeToy: HomeDecorationEntity? = placements.firstOrNull { it.decorationId == home?.favoriteObject && DecorationCatalog.find(it.decorationId)?.kind == DecorationKind.TOY }
            ?: placements.firstOrNull { DecorationCatalog.find(it.decorationId)?.kind == DecorationKind.TOY }
        canvas.save()
        val spinningToy: Boolean = item.id == "pinwheel" || (item.id == "ball" && pet == com.pixelpals.app.core.domain.PetType.TARO)
        val toyRotation: Float = if (spinningToy) toyAngles[item.id] ?: 0f else 0f
        if (!isMotionReduced && motion.activity == CompanionActivity.PLAY && !motion.isTurning && position == activeToy) {
            val nudge: Float = locomotion?.toyResponse(motion.elapsed) ?: 0f
            val direction: Float = if (motion.x < bounds.centerX()) 1f else -1f
            if (!spinningToy) {
                canvas.translate(nudge * 24f * direction, -nudge * 14f)
                canvas.rotate(nudge * 25f * direction, bounds.centerX(), bounds.bottom - 30f)
            }
        }
        if (!drawRasterObject(canvas, item, bounds, toyRotation))
            painter.drawObject(canvas, item, bounds, treasure, pet, toyRotation)
        canvas.restore()
    }

    private fun drawBackground(canvas: Canvas): Unit {
        val backdrop: Bitmap? = art3d?.backdrop
        val displayHour: Int = reviewHour ?: hour
        if (environment == HomeEnvironment.COZY && backdrop != null) {
            canvas.drawBitmap(backdrop, null, RectF(0f, 0f, 1000f, 760f), bitmapPaint)
            drawGingerCatTree(canvas)
            if (displayHour < 7 || displayHour >= 20) canvas.drawRect(0f, 0f, 1000f, 760f, nightPaint)
        } else {
            painter.drawBackground(canvas, environment, displayHour, pet)
            drawGingerCatTree(canvas)
        }
    }

    /** The 3D cat tree is a permanent furnishing of Ginger's home, drawn below the pet. */
    private fun drawGingerCatTree(canvas: Canvas): Unit {
        if (pet != PetType.GINGER) return
        val bitmap: Bitmap = art3d?.catTree ?: return
        canvas.drawBitmap(
            bitmap,
            null,
            RectF(
                GingerCatTree.IMAGE_LEFT,
                GingerCatTree.IMAGE_TOP,
                GingerCatTree.IMAGE_RIGHT,
                GingerCatTree.IMAGE_BOTTOM,
            ),
            bitmapPaint,
        )
    }

    private fun drawSignature(canvas: Canvas): Unit {
        val bitmap: Bitmap = art3d?.signature ?: return
        val box: RectF = RectF(800f, 662f, 975f, 754f)
        canvas.drawBitmap(bitmap, null, fittedRect(bitmap, box), bitmapPaint)
    }

    private fun drawRasterObject(canvas: Canvas, item: Decoration, bounds: RectF, toyRotation: Float): Boolean {
        val bitmap: Bitmap = art3d?.decorationBitmap(item.id) ?: return false
        val dst: RectF = fittedRect(bitmap, bounds)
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
        return RectF(left, top, left + drawnWidth, top + drawnHeight)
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

    private fun drawCompanion(canvas: Canvas): Unit {
        val sprites: HomeLocomotion = locomotion ?: return
        // Editing pauses scene time; keep the exact pose instead of switching to an idle frame.
        val reduced: Boolean = isMotionReduced
        val visit = treeVisit
        val yarn = yarnPlay
        val size: Float = 290f * com.pixelpals.app.core.motion.PetArtworkScale.speciesSize(pet)
        val onWeb: Boolean = pet == PetType.TELA
        val webRadians: Float = web.angleDegrees * PI.toFloat() / 180f
        val x: Float = if (onWeb) web.x - cos(webRadians) * size * .24f else visit?.x ?: yarn?.x ?: motion.x
        val actorY: Float = if (onWeb) web.y - sin(webRadians) * size * .24f + size * .4f else visit?.y ?: yarn?.y ?: motion.y
        val gait: HomeGait = HomeGait.forPet(pet)
        val phase: Float = (if (pet == PetType.CORGI) com.pixelpals.app.core.motion.CorgiGait.phaseAt(motion.distanceTravelled, size)
            else motion.distanceTravelled / 105f) * (2f * PI.toFloat())
        val amount: Float = if (visit != null || yarn != null || reduced) 0f else (motion.speed / 75f).coerceIn(0f, 1f)
        val lift: Float = if (reduced) 0f else if (gait.isFloating && motion.activity != CompanionActivity.REST)
            7f + sin(activeTime / 1000f * 2f) * 3f else abs(sin(phase)) * gait.bounce * amount
        val preparation: Float = if (visit == null && !reduced && motion.isPreparing) sin(motion.elapsed / CompanionMotion.ANTICIPATION_SECONDS * PI.toFloat()) else 0f
        val breath: Float = if (reduced) 0f else sin(activeTime / 1000f * 2f) * 1.1f
        actor.set(x - size / 2, actorY - size, x + size / 2, actorY)
        paint.color = 0x25736954
        val shadowWidth: Float = size * .21f * (1f - lift / 100f)
        if (!restPreview && !onWeb && pet != PetType.BLOOP && (visit == null || visit.onFloor) && yarn?.isAirborne != true)
            canvas.drawOval(x - shadowWidth, actorY - 21f, x + shadowWidth, actorY - 7f, paint)
        paint.color = Color.WHITE
        paint.colorFilter = cosmeticFilter
        canvas.save()
        canvas.translate(0f, -lift)
        canvas.rotate(if (reduced) 0f else sin(phase) * gait.sway * amount, x, actorY)
        // Anticipation must not stretch shells, bones or wings. Only the
        // amorphous companion uses whole-body deformation; other pets use their poses.
        if (pet == PetType.BLOOP)
            canvas.scale(1f + preparation * .035f, 1f - preparation * .035f + breath / size, x, actorY)
        if (!onWeb && (visit?.facingLeft ?: yarn?.facingLeft ?: if (motion.isTurning) motion.turnFromFacingLeft else motion.isFacingLeft)) canvas.scale(-1f, 1f, x, actorY)
        if (onWeb) canvas.rotate(web.angleDegrees, x, actorY - size * .4f)
        val webClip: String? = if (onWeb && motion.activity != CompanionActivity.REST && motion.activity != CompanionActivity.WAKE) "walk" else null
        val melting: Boolean = pet == PetType.YUKI && yukiHeat.active
        val lumiCasting: Boolean = pet == PetType.LUMI && lumiMagicRemaining > 0f && !reduced
        val lumiEffects: Boolean = pet == PetType.LUMI && !isEditing
        val lumiOrbX: Float = if (motion.speed > 10f || motion.activity == CompanionActivity.EXPLORE) .38f else .63f
        val lumiIntensity: Float = when {
            !lumiEffects -> 0f
            lumiCasting || motion.activity == CompanionActivity.PLAY -> 1f
            motion.activity == CompanionActivity.REST || motion.activity == CompanionActivity.WAKE -> .25f
            else -> .65f
        }
        if (lumiEffects) LumiMagicPainter.drawAura(
            canvas, x, actorY - size * .5f, size, activeTime / 1000f, lumiIntensity, reduced, lumiOrbX,
        )
        val baseClip: String? = if (melting) "melt" else webClip ?: visit?.clip ?: yarn?.clip
        val baseSeconds: Float = if (melting) yukiHeat.elapsedSeconds else if (onWeb) web.distanceTravelled / 105f * 1.44f else visit?.clipSeconds ?: yarn?.clipSeconds ?: 0f
        val drawClip: String? = if (lumiCasting) "magic" else baseClip
        val drawSeconds: Float = if (lumiCasting) (sprites.magicClipDurationSeconds - lumiMagicRemaining).coerceAtLeast(0f) else baseSeconds
        sprites.draw(canvas, paint, actor, motion, reduced, drawClip, drawSeconds)
        if (lumiEffects) LumiMagicPainter.drawMotes(
            canvas, x, actorY - size * .5f, size, activeTime / 1000f, lumiIntensity, reduced, lumiOrbX,
        )
        canvas.restore()
        paint.colorFilter = null
        canvas.save()
        if (onWeb) canvas.rotate(web.angleDegrees, x, actorY - size * .4f)
        cosmetics.draw(canvas, cosmeticEffect, actor, if (reduced) 0f else activeTime / 1000f)
        canvas.restore()
        if (visit == null && motion.activity == CompanionActivity.REST && !isEditing && (reduced || motion.elapsed >= 1.4f))
            dreamPainter.draw(canvas, x, actorY, size, motion.elapsed, reduced)
    }

    private fun drawGrid(canvas: Canvas): Unit {
        paint.color = 0x88708060.toInt(); paint.style = Paint.Style.STROKE; paint.strokeWidth = 3f
        for (row: Int in 0 until HomeGrid.ROWS) for (column: Int in 0 until HomeGrid.COLUMNS) {
            canvas.drawRoundRect(gridBounds[row * HomeGrid.COLUMNS + column], 16f, 16f, paint)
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

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (restPreview) return false
        if (width == 0 || height == 0) return false
        val x: Float = event.x / width * 1000
        val y: Float = event.y / height * 760
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = x; downY = y; didMove = false
                dragged = pendingPlacement?.let { HomeDecorationEntity(pet.name.lowercase(), it, 2, 1) } ?: if (isEditing) placements.lastOrNull { objectBounds(it).contains(x, y) } else null
                dragX = x; dragY = y
                if (dragged != null) parent?.requestDisallowInterceptTouchEvent(true)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (hypot(x - downX, y - downY) > 20f) didMove = true
                if (dragged != null) { dragX = x; dragY = y; invalidate() }
            }
            MotionEvent.ACTION_UP -> {
                val item: HomeDecorationEntity? = dragged
                dragged = null
                parent?.requestDisallowInterceptTouchEvent(false)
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
                    announceForAccessibility(context.getString(R.string.home_decorate_selected_announcement))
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
                        val fly: Int = if (pet == PetType.TELA && !isTravelling && showPet)
                            web.flies.indexOfFirst { hypot(x - it.x, y - it.y) <= 65f } else -1
                        if (fly >= 0 && web.isFlyVisible(fly)) {
                            onWebHuntRequested?.invoke(fly)
                            invalidate()
                            return true
                        }
                        val hit: HomeDecorationEntity? = placements.lastOrNull { objectBounds(it).contains(x, y) }
                        val definition: Decoration? = hit?.let { DecorationCatalog.find(it.decorationId) }
                        if (definition != null) onObject?.invoke(definition) else if (!isTravelling) performClick()
                    }
                }
                invalidate()
            }
            MotionEvent.ACTION_CANCEL -> { dragged = null; parent?.requestDisallowInterceptTouchEvent(false); invalidate() }
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        if (!isEditing && !isTravelling && showPet) {
            onPet?.invoke()
        }
        return true
    }
    private fun cancelTick(): Unit { removeCallbacks(tick); running = false; lastFrame = 0 }
    fun pause(): Unit { isPaused = true; cancelTick() }
    fun resume(): Unit { isPaused = false; nextTemperatureRead = 0L; schedule() }
    private fun schedule(): Unit {
        if (isPaused || running || !isAttachedToWindow || !isShown) return
        running = true
        if (!showPet) postDelayed(tick, 60_000)
        else if (isMotionReduced || isTravelling || isEditing) postDelayed(tick, 1000)
        else if (pet == PetType.TELA) postDelayed(tick, TELA_HOME_FRAME_DELAY_MS)
        else postOnAnimation(tick)
    }
    override fun onAttachedToWindow(): Unit { super.onAttachedToWindow(); schedule() }
    override fun onWindowVisibilityChanged(visibility: Int): Unit { super.onWindowVisibilityChanged(visibility); if (visibility == VISIBLE) schedule() else cancelTick() }
    override fun onDetachedFromWindow(): Unit { cancelTick(); super.onDetachedFromWindow() }
}
