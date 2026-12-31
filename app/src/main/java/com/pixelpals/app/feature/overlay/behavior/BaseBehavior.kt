package com.pixelpals.app.feature.overlay.behavior

import com.pixelpals.app.core.visuals.FirefighterReverse

import com.pixelpals.app.core.visuals.BomberoSheets

import com.pixelpals.app.core.visuals.AtlasOutfit
import com.pixelpals.app.core.visuals.BloopWardrobe
import com.pixelpals.app.core.visuals.BloopSheet

import com.pixelpals.app.core.visuals.MotionSheetCache
import com.pixelpals.app.core.visuals.PatitoSheets
import com.pixelpals.app.core.visuals.TaroSheets
import com.pixelpals.app.core.visuals.GardenerArt
import com.pixelpals.app.core.motion.InstinctChapter
import com.pixelpals.app.core.motion.PauseRoutine
import com.pixelpals.app.core.visuals.PauseGesturePainter
import com.pixelpals.app.core.visuals.FlightFrames
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.util.Log
import android.util.LruCache
import android.view.View
import androidx.annotation.StringRes
import com.pixelpals.app.core.domain.PetState
import com.pixelpals.app.core.visuals.CorgiExplorer
import com.pixelpals.app.core.visuals.LumiSheets
import com.pixelpals.app.core.visuals.MokiSheets
import com.pixelpals.app.core.visuals.NinjaArt
import com.pixelpals.app.core.visuals.GingerSheets
import com.pixelpals.app.core.visuals.AstralArt
import com.pixelpals.app.core.visuals.CoquetteArt
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.care.PetCondition
import com.pixelpals.app.core.motion.PetBounds
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.motion.PetRandom
import com.pixelpals.app.feature.home.DailyRoutine
import com.pixelpals.app.feature.home.RoutineStep
import com.pixelpals.app.core.visuals.PetStageVisuals
import com.pixelpals.app.core.visuals.PetMotionAtlas
import com.pixelpals.app.core.visuals.BodyLanguage
import com.pixelpals.app.status.PetMood
import com.pixelpals.app.status.PetStatusSnapshot
import org.json.JSONObject
import kotlinx.coroutines.*
import kotlin.math.sin
import kotlin.math.max
import kotlin.math.min
import kotlin.math.cos

/**
 * BaseBehavior — Motor de movimiento y comportamiento.
 */
abstract class BaseBehavior(
    protected val bridge: PetViewBridge,
    protected open val random: PetRandom
) : PetBehavior {

    internal val carry = com.pixelpals.app.core.motion.CarryMotion(bridge.petType, bridge.petStage)
    internal var routine: DailyRoutine? = null
    internal var reactions: com.pixelpals.app.feature.home.ContextReactions? = null
    internal var signals: com.pixelpals.app.feature.home.CompanionSignals? = null
    internal open val canSignal: Boolean get() = canInvite && bodyLanguage != null
    internal val needPose: com.pixelpals.app.feature.home.CompanionSignals?
        get() = signals?.takeIf { it.isNeed && bridge.state == PetState.IDLE && !bridge.needsQuiet }
    internal open fun onContextPose(pose: com.pixelpals.app.feature.home.ContextPose): Unit = Unit
    internal var favoriteSpot: Float? = null
    internal fun nextRoutineStep(): RoutineStep? {
        val daily = routine ?: return null
        if (!daily.ready) return null
        val x = bridge.getWindowParams()?.x ?: return null
        return daily.next(x.toFloat() / bridge.bounds.width.coerceAtLeast(1), favoriteSpot)
    }

    internal open val toyProgress: Float? get() = null
    /** Return to a safe stance after completed care. Drag and cancellation keep their normal reset. */
    internal open fun resetForCareReply(): Unit = reset()
    internal open val readyForInstinct: Boolean get() = false
    internal open fun tryStartInstinct(chapter: InstinctChapter? = null, ritual: Boolean = false): Boolean = false
    internal var pauseRoutine: PauseRoutine? = null
    internal open val instinctActive: Boolean get() = pauseRoutine?.gesture != null
    internal open fun cancelInstinct(): Unit { pauseRoutine?.cancel() }

    override val facingLeft: Boolean get() = bridge.animScaleX < 0f
    override val careBaselineOffsetY: Float?
        get() {
            val index: Int = bridge.currentFrame.coerceAtLeast(0)
            val spec: PetAtlasSpec? = spriteSheetSpec
            val bottom: Float = if (spec != null) {
                (spriteHitMask?.opaqueBottom(index) ?: return null).toFloat() / spec.frameHeight
            } else {
                val bitmap: Bitmap = frames.getOrNull(index) ?: return null
                val row: IntArray = IntArray(bitmap.width)
                var y: Int = bitmap.height - 1
                while (y >= 0) {
                    bitmap.getPixels(row, 0, bitmap.width, 0, y, bitmap.width, 1)
                    if (row.any { it ushr 24 >= 32 }) break
                    y--
                }
                if (y < 0) return null
                (y + 1).toFloat() / bitmap.height
            }
            val size: Float = bridge.petSpriteSize * bridge.spriteScale * spriteAtlasDrawScale
            val pivot: Float = spec?.pivot?.y?.toFloat()?.div(spec.frameHeight) ?: .5f
            val halfSize: Float = size * .5f
            val cameraScale: Float = getFrameCameraScale(index)
            val ground: Float = (frameGround * 2f - 1f) * halfSize
            val cameraBottom: Float = ground + ((bottom - .5f) * size - ground) * cameraScale
            val radians: Double = Math.toRadians(bridge.renderRotation.toDouble())
            val viewportHeight: Float = overlayViewportHeight()
            val fitOffsetY: Float = atlasVerticalFitOffsetY(viewportHeight, viewportHeight / 2f)
            return bridge.renderOffsetY + (.5f - pivot) * size +
                cameraBottom * bridge.renderScaleY * cos(radians).toFloat() + fitOffsetY
        }

    /** Follow the same atlas camera as onDraw without reading pixels for each trail sample. */
    internal fun cosmeticCenterOffsetY(viewHeight: Float): Float {
        val spec = spriteSheetSpec ?: return bridge.renderOffsetY
        val pivot = spec.pivot ?: return bridge.renderOffsetY
        val size = bridge.petSpriteSize * bridge.spriteScale * spriteAtlasDrawScale
        return bridge.renderOffsetY + (.5f - pivot.y.toFloat() / spec.frameHeight) * size +
            atlasVerticalFitOffsetY(viewHeight, viewHeight * .5f)
    }

    protected var time: Float = 0f
    protected var interactionTimer: Float = 0f 

    // Lista que soporta frames nulos para no perder el orden de los índices
    protected val frames = mutableListOf<Bitmap?>()
    protected val spriteFrameRects = mutableListOf<Rect>()
    internal var gardenerArt: GardenerArt? = null
        private set
    internal var ninjaArt: NinjaArt? = null
        private set
    internal var astralArt: AstralArt? = null
        private set
    internal var coquetteArt: CoquetteArt? = null
        private set
    private var lookCells: List<Bitmap>? = null
    internal val explorerPuppy: Boolean
        get() = this is CorgiBehavior && bridge.petStage == PetStage.BABY && lookCells != null
    protected var spriteSheetBitmap: Bitmap? = null
    internal var firefighterReverse: FirefighterReverse? = null
        private set
    protected open fun alternateHit(frame: Int, x: Int, y: Int): Boolean? = null
    private var motionUse: MotionSheetCache.Use? = null
    protected var spriteSheetSpec: PetAtlasSpec? = null
    private var spriteHitMask: PetAlphaHitMask? = null
    internal var bodyLanguage: BodyLanguage? = null
        private set
    protected var spriteAtlasDrawScale: Float = 1f
    protected var spriteBleedInsetPx: Int = 2
    protected var spriteFilterBitmap: Boolean = false
    protected val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { isFilterBitmap = true }
    private val palette = bridge.petType?.let { com.pixelpals.app.core.visuals.CompanionPalette.forPet(it, bridge.petStage) }
    private val spriteDestinationRect = RectF()
    private val spriteInsetSourceRect = Rect()
    protected val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    protected var isLoading = true

    protected fun localizedString(@StringRes resId: Int, fallback: String): String {
        return (bridge as? View)?.context?.getString(resId) ?: fallback
    }
    protected var velX = 0f
    protected var velY = 0f
    protected var targetX = 0f
    protected var targetY = 0f
    protected var decisionTimer = 0f
    private var lastBatteryStateKey = ""
    private var lastEnvironmentReactionAt = 0L

    // Acumuladores de movimiento sub-píxel para que, incluso con velocidades bajas,
    // el movimiento se vuelva perceptible (evita que (vel * dt).toInt() quede en 0).
    private var carryX: Float = 0f
    private var carryY: Float = 0f
    private var fallVelocityY: Float = 0f

    abstract val resourceIds: List<Int>

    protected open fun getFrameCameraScale(index: Int): Float = 1f
    protected open fun isFrameMirrored(index: Int): Boolean = false
    protected open val frameGround: Float = .5f
    protected open val preloadAllFrames: Boolean = false

    /** Efectos propios de la mascota bajo el sprite (coordenadas centradas en el frame). */
    protected open fun drawAtlasUnderlay(canvas: Canvas, halfSize: Float, frameIndex: Int) {}

    /** The camera, reflection, source inset and mood paint are already applied here. */
    protected open fun drawAtlasCell(canvas: Canvas, atlas: Bitmap, source: Rect, cell: RectF, index: Int) {
        canvas.drawBitmap(atlas, source, cell, paint)
    }

    /** Efectos propios de la mascota sobre el sprite (coordenadas centradas en el frame). */
    protected open fun drawAtlasOverlay(canvas: Canvas, halfSize: Float, frameIndex: Int) {}

    /**
     * La ventana táctil del overlay mide 1,25× el sprite y el pivote del atlas
     * (p. ej. y=368/384) se ancla al centro de la vista. Sin este ajuste la parte
     * superior del frame queda por encima del borde de la ventana y se recorta
     * (Lumi, Ginger, Moki y Taro bebé). Desplazamos el dibujo lo justo para que
     * el frame quepa dentro de la ventana, sin agrandar el área táctil.
     */
    protected fun atlasVerticalFitOffsetY(viewHeight: Float, centerY: Float): Float {
        val spec: PetAtlasSpec = spriteSheetSpec ?: return 0f
        val pivot = spec.pivot ?: return 0f
        val halfSize: Float = bridge.petSpriteSize * bridge.spriteScale * spriteAtlasDrawScale / 2f
        if (halfSize <= 0f || viewHeight <= 0f) return 0f
        val pivotY = pivot.y.toFloat() / spec.frameHeight
        val pivotOffsetY = (.5f - pivotY) * 2f * halfSize
        // Shrink around the planted feet, keeping the adult camera's resting floor.
        // Corgi uses a centred cell. Ginger and Lumi place the pivot at their paws.
        val pet = bridge.petType
        val floorOffset = if (bridge.petStage == PetStage.BABY && pet != null) {
            val adultSize = bridge.petSpriteSize * PetArtworkScale.forPet(pet) * spriteAtlasDrawScale
            when (pet) {
                PetType.CORGI -> (frameGround - pivotY) * (adultSize - 2f * halfSize)
                PetType.GINGER, PetType.LUMI -> (adultSize * pivotY - centerY).coerceAtLeast(0f)
                else -> 0f
            }
        } else 0f
        val center = centerY + bridge.renderOffsetY + pivotOffsetY + floorOffset
        val top: Float = center - halfSize
        val bottom: Float = center + halfSize
        return floorOffset + when {
            top < 0f -> -top
            bottom > viewHeight -> -(bottom - viewHeight)
            else -> 0f
        }
    }

    private fun overlayViewportHeight(fallbackHeight: Float = 0f): Float {
        val view = bridge as? View
        if (view != null && view.height > 0) return view.height.toFloat()
        if (fallbackHeight > 0f) return fallbackHeight
        val petType = bridge.petType ?: return 0f
        return PetArtworkScale.overlayWindowSize(petType, bridge.petSpriteSize, bridge.petStage).toFloat()
    }

    protected fun loadFramesAsync() {
        val startedAt = System.currentTimeMillis()
        scope.launch {
            val context = (bridge as View).context
            val spriteSize = bridge.petSpriteSize

            val decodeOne: (Int) -> Bitmap? = { id ->
                if (id == 0) null
                else {
                    try {
                        val key = cacheKey(id, spriteSize)
                        val cached = FRAME_CACHE.get(key)
                        if (cached != null) {
                            cached
                        } else {
                            val b = FlightFrames.decode(context.resources, id)
                            val scaled = b?.let {
                                Bitmap.createScaledBitmap(it, spriteSize, spriteSize, true)
                            }
                            if (scaled != null && b !== scaled) b.recycle()
                            if (scaled != null) FRAME_CACHE.put(key, scaled)
                            scaled
                        }
                    } catch (_: Exception) { null }
                }
            }

            val total = resourceIds.size
            // Para mascotas con pocos frames (ej. Bloop 0..8) cargamos todo de golpe para que
            // las transiciones (incluida la transparencia) no ocurran con frames aun nulos.
            val initialCount = if (preloadAllFrames || total <= 9) total else minOf(8, total)
            val tmp = MutableList<Bitmap?>(total) { null }

            // 1) Carga inicial para que el pet no se vea "en blanco" mientras decodifica todo.
            val initialElapsed = withContext(Dispatchers.IO) {
                val loaded = resourceIds.take(initialCount).map { id -> decodeOne(id) }
                loaded to (System.currentTimeMillis() - startedAt)
            }
            for (i in 0 until initialCount) tmp[i] = initialElapsed.first[i]
            frames.clear()
            frames.addAll(tmp)
            isLoading = false
            bridge.invalidate()

            // 2) Carga completa en background.
            withContext(Dispatchers.IO) {
                for (idx in initialCount until total) {
                    tmp[idx] = decodeOne(resourceIds[idx])
                }
            }
            frames.clear()
            frames.addAll(tmp)

            bridge.invalidate()
        }
    }

    protected fun loadSpriteSheetAsync(sheetResId: Int, frameRects: List<Rect>) {
        if (sheetResId == 0 || frameRects.isEmpty()) {
            isLoading = false
            return
        }

        val startedAt = System.currentTimeMillis()
        isLoading = true
        scope.launch {
            val context = (bridge as View).context
            val loadedSheet = withContext(Dispatchers.IO) {
                try {
                    BitmapFactory.decodeResource(context.resources, sheetResId)
                } catch (_: Exception) {
                    null
                }
            }

            spriteSheetBitmap = loadedSheet
            spriteSheetSpec = null
            spriteFrameRects.clear()
            spriteFrameRects.addAll(frameRects)
            spriteBleedInsetPx = 2
            spriteFilterBitmap = false
            isLoading = loadedSheet == null

            bridge.invalidate()
        }
    }

    protected fun loadSpriteSheetAssetAsync(
        specAssetPath: String,
        onLoaded: ((PetAtlasSpec) -> Unit)? = null
    ) {
        val petType: PetType? = bridge.petType
        val stage: PetStage = bridge.petStage
        val outfit = AtlasOutfit.active(petType)
        val duck = PatitoSheets.active(petType)
        val targetSprite: Int = bridge.petSpriteSize
        val ghost = if (petType == PetType.BLOOP) BloopWardrobe.fromPath(specAssetPath) else null
        val use = MotionSheetCache.Use()
        val firefighter = BomberoSheets.equipped(petType)
        val baseSpecPath: String = if (firefighter) BomberoSheets.folder(stage) + "/corgi_motion_v2.json"
            else if (petType == null) specAssetPath else PetStageVisuals.stageAssetPath(petType, stage, specAssetPath)
        val startedAt = System.currentTimeMillis()
        isLoading = true
        scope.launch {
            val context = (bridge as View).context
            val result = withContext(Dispatchers.IO) {
                try {
                    if (ghost != null && !ghost.use(context.assets, petType, requested = true))
                        return@withContext AtlasLoadResult(null, null, null, null)
                    val active = outfit?.takeIf { it.use(context.assets, petType, requested = true) }
                    val resolvedSpecPath = if (active != null) active.folder(stage) + "/motion.json"
                        else if (duck != null && duck.use(context.assets, petType, requested = true))
                        duck.folder(stage) + "/patito_motion_v2.json" else baseSpecPath
                    val specJson = context.assets.open(resolvedSpecPath).bufferedReader().use { it.readText() }
                    val base = PetAtlasSpec.fromJson(JSONObject(specJson))
                    val dress = GingerSheets.active(petType)?.load(context.assets, stage, use)
                    val astral = LumiSheets.active(petType)?.load(context.assets, stage, use)
                    val ninja = MokiSheets.active(petType)?.load(context.assets, stage, use)
                    val gardener = TaroSheets.active(petType)?.load(context.assets, stage, use)
                    var spec = gardener?.runtimeSpec(base) ?: ninja?.runtimeSpec(base) ?: astral?.runtimeSpec(base) ?: dress?.runtimeSpec(base) ?: base
                    val resolvedAtlasPath: String = if (petType == null) spec.atlasPath else PetStageVisuals.stageAssetPath(petType, stage, spec.atlasPath)
                    val look: List<Bitmap>? = if (!firefighter && CorgiExplorer.equipped(petType))
                        CorgiExplorer.motion(context.assets, stage, use) else gardener?.motion ?: ninja?.motion ?: astral?.motion ?: dress?.motion
                    val key: String = when {
                        gardener != null -> "${gardener.look.product}-v1/$resolvedAtlasPath"
                        ninja != null -> "${ninja.look.product}-v1/$resolvedAtlasPath"
                        astral != null -> "${astral.look.product}-v1/$resolvedAtlasPath"
                        dress != null -> "${dress.look.product}-v1/$resolvedAtlasPath"
                        look != null -> "explorer-v1/$resolvedAtlasPath"
                        else -> resolvedAtlasPath
                    }
                    // The equipped atlas is shared with Home and is never placed in the original LRU.
                    if (look != null) ATLAS_CACHE.remove(resolvedAtlasPath)
                    var atlasBitmap = look?.first() ?: if (active != null) active.motion(context.assets, stage, use)
                        else if (firefighter) BomberoSheets.obtain(context.assets, stage, use)
                        else if (BloopSheet.owns(resolvedAtlasPath)) BloopSheet.desktop(context.assets, resolvedAtlasPath, spec.frameWidth, targetSprite, use)
                        else if (duck != null && duck.owns(resolvedAtlasPath)) duck.motion(context.assets, resolvedAtlasPath, use)
                        else ATLAS_CACHE.get(resolvedAtlasPath)
                    if (atlasBitmap == null) {
                        atlasBitmap = PetMotionAtlas.decode(context.assets, resolvedAtlasPath)
                        if (atlasBitmap != null) ATLAS_CACHE.put(resolvedAtlasPath, atlasBitmap)
                    }
                    val maskKey: String = if (BloopSheet.owns(resolvedAtlasPath)) {
                        val side: Int = requireNotNull(atlasBitmap).width / spec.columns
                        spec = spec.copy(frameWidth = side, frameHeight = side, pivot = PetAtlasPivot(side / 2, side / 2))
                        resolvedAtlasPath + "#" + side
                    } else key
                    var hitMask = HIT_MASK_CACHE.get(maskKey)
                    if (hitMask == null && atlasBitmap != null) {
                        hitMask = PetAlphaHitMask.fromBitmap(atlasBitmap, spec, look)
                        HIT_MASK_CACHE.put(maskKey, hitMask)
                    }
                    val body: BodyLanguage? = atlasBitmap?.let {
                        BodyLanguage.load(petType, stage, spec, it, spec.renderHints.recommendedBleedInsetPx.coerceAtLeast(0), look)
                    }
                    val opposite = if (firefighter)
                        FirefighterReverse(BomberoSheets.obtain(context.assets, stage, use, "opuesto")) else null
                    AtlasLoadResult(spec, atlasBitmap, hitMask, null, body, look, dress, astral, ninja, gardener, opposite)
                } catch (e: Exception) {
                    AtlasLoadResult(null, null, null, e)
                }
            }

            val spec = result.spec
            val loadedSheet = result.bitmap
            val error = result.error
            if ((ghost != null || outfit?.layout == AtlasOutfit.Layout.DIABLILLO) && (loadedSheet == null || spec == null)) {
                loadFramesAsync()
                return@launch
            }

            spriteSheetSpec = spec
            firefighterReverse = result.opposite
            coquetteArt = result.dress
            gardenerArt = result.gardener
            ninjaArt = result.ninja
            astralArt = result.astral
            lookCells = result.lookCells
            bodyLanguage = result.body
            spriteSheetBitmap = loadedSheet
            if (loadedSheet != null) {
                motionUse?.close()
                motionUse = use
            }
            spriteHitMask = result.hitMask
            spriteFrameRects.clear()
            if (spec != null) {
                spriteFrameRects.addAll(result.lookCells?.map { Rect(0, 0, it.width, it.height) } ?: buildFrameRects(spec))
                spriteBleedInsetPx = spec.renderHints.recommendedBleedInsetPx.coerceAtLeast(0)
                spriteFilterBitmap = spec.renderHints.filterBitmap
                spriteAtlasDrawScale = spec.renderHints.drawScale
            }
            isLoading = loadedSheet == null || spec == null

            if (spec != null && loadedSheet != null) {
                onLoaded?.invoke(spec)
            }
            bridge.invalidate()
        }.invokeOnCompletion {
            // A cancelled IO decode must finish reading before we can release its handle.
            if (motionUse !== use) use.close()
        }
    }

    private fun buildFrameRects(spec: PetAtlasSpec): List<Rect> {
        return List(spec.frameCount) { index ->
            val row = index / spec.columns
            val col = index % spec.columns
            Rect(
                col * spec.frameWidth,
                row * spec.frameHeight,
                (col + 1) * spec.frameWidth,
                (row + 1) * spec.frameHeight
            )
        }
    }

    override fun updateIdle(dt: Float) {
        if (isLoading || frames.isEmpty()) return
        sanitizeMotion()
        time += dt
        
        updateDecision(dt)
        applyMovement(dt)
    }

    protected open fun updateDecision(dt: Float) {
        decisionTimer -= dt
        if (decisionTimer <= 0) {
            targetX = random.nextInt(50, (safeMaxX() - 50).coerceAtLeast(51)).toFloat()
            targetY = random.nextInt(
                safeMinY() + 50,
                (safeMaxY() - 100).coerceAtLeast(safeMinY() + 51)
            ).toFloat()

            val dx = targetX - bridge.windowX
            val dy = targetY - bridge.windowY
            val dist = kotlin.math.sqrt(dx*dx + dy*dy)

            if (dist > 10) {
                val speed = getBaseSpeed()
                velX = (dx / dist) * speed
                velY = (dy / dist) * speed
            }

            decisionTimer = random.nextFloat() * 3f + 1f
        }
    }

    protected open fun getBaseSpeed(): Float = 100f

    /** Ancho lógico del pet (nunca el del view 2x): el sprite llega a los bordes reales. */
    protected fun safeMaxX(): Int = bridge.bounds.right

    protected fun safeMinY(): Int = bridge.bounds.top

    protected fun safeMaxY(): Int = bridge.bounds.floor

    protected fun currentMood(): PetMood = bridge.petStatus.mood

    protected fun moodSpeedMultiplier(): Float {
        return when (currentMood()) {
            PetMood.EXCITED -> 1.12f
            PetMood.HAPPY -> 1.0f
            PetMood.BORED -> 0.94f
            PetMood.HUNGRY -> 0.9f
            PetMood.DIRTY -> 0.92f
            PetMood.SLEEPY -> 0.84f
        }
    }

    protected fun applyMovement(dt: Float) {
        val params = bridge.getWindowParams() ?: return

        val adjustedDt = dt * moodSpeedMultiplier() * conditionSpeedMultiplier()
        carryX += velX * adjustedDt
        carryY += velY * adjustedDt

        val moveX = carryX.toInt()
        val moveY = carryY.toInt()

        params.x += moveX
        params.y += moveY

        carryX -= moveX.toFloat()
        carryY -= moveY.toFloat()

        val minX = 0
        val maxX = safeMaxX()
        val minY = safeMinY()
        val maxY = safeMaxY()

        if (params.x < minX) {
            params.x = minX
            velX *= -1
            decisionTimer = 0f
            carryX = 0f
        } else if (params.x > maxX) {
            params.x = maxX
            velX *= -1
            decisionTimer = 0f
            carryX = 0f
        }

        if (params.y < minY) {
            params.y = minY
            velY *= -1
            decisionTimer = 0f
            carryY = 0f
        } else if (params.y > maxY) {
            params.y = maxY
            velY *= -1
            decisionTimer = 0f
            carryY = 0f
        }

        clampWindowParams(params, minX, maxX, minY, maxY)
        bridge.updateWindowLayout(params)
    }

    protected fun clampWindowParams(
        params: android.view.WindowManager.LayoutParams,
        minX: Int = 0,
        maxX: Int = safeMaxX(),
        minY: Int = safeMinY(),
        maxY: Int = safeMaxY()
    ) {
        params.x = params.x.coerceIn(minX, maxX)
        params.y = params.y.coerceIn(minY, maxY)
    }

    protected fun sanitizeMotion() {
        if (!velX.isFinite()) velX = 0f
        if (!velY.isFinite()) velY = 0f
        if (!targetX.isFinite()) targetX = 0f
        if (!targetY.isFinite()) targetY = 0f
        if (!decisionTimer.isFinite()) decisionTimer = 0f
    }

    private fun conditionSpeedMultiplier(): Float = when (bridge.petStatus.condition) {
        PetCondition.HEALTHY -> 1f
        PetCondition.AT_RISK -> 0.9f
        PetCondition.SICK -> 0.62f
        PetCondition.RECOVERING -> 0.82f + bridge.petStatus.recoveryProgress / 560f
        PetCondition.HIBERNATING -> 0.35f
    }

    override fun onStatusChanged(previous: PetStatusSnapshot, current: PetStatusSnapshot) {
        if (previous.condition == current.condition) return
        val bubble: String = when (current.condition) {
            PetCondition.HEALTHY -> "💛✨"
            PetCondition.AT_RISK -> "🥺"
            PetCondition.SICK -> "🤒"
            PetCondition.RECOVERING -> "💛"
            PetCondition.HIBERNATING -> "💤"
        }
        bridge.showBubble(bubble)
        bridge.invalidate()
    }

    override fun updateDrag(dt: Float) {
        time += dt
        bridge.animRotation = 0f
        bridge.animScaleX = if (bridge.animScaleX < 0f) -1f else 1f
        bridge.animScaleY = 1f
        bridge.animOffsetX = 0f
        bridge.animOffsetY = 0f
        velX = 0f
        velY = 0f
    }

    override fun updateFalling(dt: Float) {
        time += dt
        val params = bridge.getWindowParams() ?: return
        fallVelocityY += FALL_GRAVITY_PX * dt
        val floor = bridge.bounds.floor
        val newY = params.y + fallVelocityY * dt
        if (newY >= floor) {
            params.y = floor
            bridge.updateWindowLayout(params)
            bridge.state = PetState.IDLE
            reset()
            return
        }
        params.y = newY.toInt()
        bridge.updateWindowLayout(params)
        bridge.animScaleY = 1f
        bridge.animScaleX = if (bridge.animScaleX < 0f) -1f else 1f
    }

    override fun updateJumping(dt: Float) {
        time += dt
        bridge.animScaleY = 1f
        bridge.animScaleX = if (bridge.animScaleX < 0f) -1f else 1f
    }

    override fun updateAutonomous(dt: Float) {
        applyMovement(dt)
    }

    override fun onBatteryStatusChanged(percent: Int, isCharging: Boolean) {
        val key = if (isCharging) {
            "charging"
        } else if (percent <= LOW_BATTERY_THRESHOLD) {
            "low_$percent"
        } else {
            "ok"
        }
        if (key == lastBatteryStateKey) return
        lastBatteryStateKey = key
        when {
            isCharging -> maybeShowEnvironmentBubble("⚡")
            percent <= LOW_BATTERY_THRESHOLD -> maybeShowEnvironmentBubble("🔋")
        }
    }

    override fun onAirplaneModeChanged(isAirplane: Boolean) {
        if (isAirplane) maybeShowEnvironmentBubble("✈️")
    }

    override fun onKeyboardVisibilityChanged(visible: Boolean, height: Int) {
        if (!visible) return
        val params = bridge.getWindowParams() ?: return
        val minY = safeMinY()
        val maxY = PetBounds.compute(
            bridge.screenWidth,
            bridge.screenHeight,
            bridge.petSpriteSize,
            bridge.topSystemInsetPx,
            bridge.bottomSystemInsetPx,
            height
        ).floor.coerceAtLeast(minY)
        if (params.y > maxY) {
            params.y = maxY
            bridge.updateWindowLayout(params)
        }
        bridge.showBubble("🤫")
    }

    protected fun maybeShowEnvironmentBubble(emoji: String) {
        val now = System.currentTimeMillis()
        if (now - lastEnvironmentReactionAt < ENVIRONMENT_REACTION_COOLDOWN_MS) return
        lastEnvironmentReactionAt = now
        bridge.showBubble(emoji)
        bridge.playHaptic(20)
    }

    override fun onInteract() {
        bridge.state = PetState.INTERACTING
        interactionTimer = 0f 
        bridge.trackInteraction()
        bridge.playHaptic(50)
    }

    override fun updateInteracting(dt: Float) {
        interactionTimer += dt 
        
        if (interactionTimer > 3.0f) {
            bridge.state = PetState.IDLE
            reset()
        }
    }

    override fun onDraw(canvas: Canvas, cx: Float, cy: Float) {
        val moodAlphaMultiplier = when (currentMood()) {
            PetMood.SLEEPY -> 0.92f
            PetMood.DIRTY -> 0.95f
            else -> 1f
        }
        paint.alpha = (bridge.animAlpha.coerceIn(0f, 1f) * moodAlphaMultiplier * 255).toInt()
        paint.colorFilter = bridge.animColorFilter ?: bridge.cosmeticColorFilter ?: moodColorFilter() ?: palette?.daylight

        val frameIdx = needPose?.frame ?: pauseRoutine?.gesture?.frame ?: bridge.currentFrame.coerceAtLeast(0)
        // Fallback al frame cargado más cercano: durante la carga parcial los
        // índices altos (ej. Corgi walk 10..13) aún son null y el pet se
        // mostraría invisible hasta terminar de decodificar.
        var bitmap: Bitmap? = null
        var drawnFrame: Int = frameIdx
        if (frames.isNotEmpty()) {
            val requested = frameIdx.coerceIn(0, frames.size - 1)
            drawnFrame = requested
            bitmap = frames[requested]
            if (bitmap == null) {
                for (i in requested - 1 downTo 0) {
                    frames[i]?.let { bitmap = it; drawnFrame = i; break }
                }
                if (bitmap == null) {
                    for (i in requested + 1 until frames.size) {
                        frames[i]?.let { bitmap = it; drawnFrame = i; break }
                    }
                }
            }
        }
        val cells = lookCells
        val spriteSheet = cells?.get(frameIdx.coerceIn(0, cells.lastIndex)) ?: spriteSheetBitmap
        val srcRect = if (spriteSheet != null && spriteFrameRects.isNotEmpty()) {
            spriteFrameRects[frameIdx.coerceIn(0, spriteFrameRects.size - 1)]
        } else {
            null
        }

        if (isLoading || (bitmap == null && (spriteSheet == null || srcRect == null))) return

        canvas.save()
        // Keep the source camera fixed across poses. Alpha height changes with
        // lifted paws, ears and breathing; it must not resize the whole animal.
        val halfSize = bridge.petSpriteSize * bridge.spriteScale * spriteAtlasDrawScale / 2f
        val atlasPivot = spriteSheetSpec?.pivot
        val pivotOffsetX = if (atlasPivot != null && spriteSheetSpec != null) {
            (0.5f - atlasPivot.x.toFloat() / spriteSheetSpec!!.frameWidth) * 2f * halfSize
        } else 0f
        val pivotOffsetY = if (atlasPivot != null && spriteSheetSpec != null) {
            (0.5f - atlasPivot.y.toFloat() / spriteSheetSpec!!.frameHeight) * 2f * halfSize
        } else 0f
        val fitOffsetY: Float = atlasVerticalFitOffsetY(overlayViewportHeight(canvas.height.toFloat()), cy)
        canvas.translate(cx + bridge.renderOffsetX + pivotOffsetX, cy + bridge.renderOffsetY + pivotOffsetY + fitOffsetY)
        val conditionRotation = if (bridge.petStatus.condition == PetCondition.SICK) sin(time * 18f) * 2.2f else 0f
        canvas.rotate(bridge.renderRotation + conditionRotation)
        canvas.scale(bridge.renderScaleX, bridge.renderScaleY)
        if (isFrameMirrored(drawnFrame)) canvas.scale(-1f, 1f)
        ninjaArt?.corners?.getOrNull(drawnFrame - 8)?.let {
            canvas.translate(it.x * 2f * halfSize, it.y * 2f * halfSize)
        }
        spriteDestinationRect.set(-halfSize, -halfSize, halfSize, halfSize)
        val cameraScale: Float = getFrameCameraScale(drawnFrame)
        if (cameraScale != 1f) {
            val ground: Float = (frameGround * 2f - 1f) * halfSize
            spriteDestinationRect.set(-halfSize * cameraScale,
                ground + (-halfSize - ground) * cameraScale,
                halfSize * cameraScale, ground + (halfSize - ground) * cameraScale)
        }
        drawAtlasUnderlay(canvas, halfSize, drawnFrame)
        when {
            bitmap != null -> canvas.drawBitmap(bitmap, null, spriteDestinationRect, paint)
            spriteSheet != null && srcRect != null -> {
                val bleedInset = spriteBleedInsetPx.coerceAtLeast(0)
                // Clamp contra el tamaño REAL del atlas: un spec desalineado con
                // su PNG no debe provocar un drawBitmap fuera de rango (crash).
                val sheetWidth = spriteSheet.width
                val sheetHeight = spriteSheet.height
                val left = (srcRect.left + bleedInset).coerceAtMost(srcRect.right).coerceAtMost(sheetWidth)
                val top = (srcRect.top + bleedInset).coerceAtMost(srcRect.bottom).coerceAtMost(sheetHeight)
                val right = (srcRect.right - bleedInset).coerceAtLeast(srcRect.left).coerceAtMost(sheetWidth)
                val bottom = (srcRect.bottom - bleedInset).coerceAtLeast(srcRect.top).coerceAtMost(sheetHeight)
                if (right > left && bottom > top) {
                    spriteInsetSourceRect.set(left, top, right, bottom)
                    val previousFilter = paint.isFilterBitmap
                    paint.isFilterBitmap = spriteFilterBitmap
                    val carried: Float = reactions?.dragSeconds ?: 0f
                    if (this !is CorgiBehavior && bridge.state == PetState.DRAGGING && carried > 0f && !bridge.needsQuiet &&
                        bodyLanguage?.prepare(drawnFrame, carried, bridge.petStatus.energy, bridge.petStatus.bond, "carry") == true) {
                        requireNotNull(bodyLanguage).draw(canvas, spriteDestinationRect, paint)
                    } else drawAtlasCell(canvas, spriteSheet, spriteInsetSourceRect, spriteDestinationRect, drawnFrame)
                    paint.isFilterBitmap = previousFilter
                }
            }
        }
        drawAtlasOverlay(canvas, halfSize, drawnFrame)
        pauseRoutine?.gesture?.let { PauseGesturePainter.draw(canvas, it, halfSize * 2f) }
        canvas.restore()
    }

    override fun hitTest(localX: Float, localY: Float, viewWidth: Int, viewHeight: Int): Boolean? {
        val spec = spriteSheetSpec ?: return null
        val mask = spriteHitMask ?: return null
        val frameIndex = needPose?.frame ?: pauseRoutine?.gesture?.frame ?: bridge.currentFrame.coerceIn(0, spec.frameCount - 1)
        val halfSize = bridge.petSpriteSize * bridge.spriteScale * spriteAtlasDrawScale / 2f
        if (halfSize <= 0f) return false
        val pivot = spec.pivot
        val pivotOffsetX = pivot?.let { (0.5f - it.x.toFloat() / spec.frameWidth) * 2f * halfSize } ?: 0f
        val pivotOffsetY = pivot?.let { (0.5f - it.y.toFloat() / spec.frameHeight) * 2f * halfSize } ?: 0f
        val fitOffsetY: Float = atlasVerticalFitOffsetY(viewHeight.toFloat(), viewHeight / 2f)
        val translatedX = localX - (viewWidth / 2f + bridge.renderOffsetX + pivotOffsetX)
        val translatedY = localY - (viewHeight / 2f + bridge.renderOffsetY + pivotOffsetY + fitOffsetY)
        val radians = Math.toRadians((-bridge.renderRotation).toDouble())
        val unrotatedX = translatedX * cos(radians).toFloat() - translatedY * sin(radians).toFloat()
        val unrotatedY = translatedX * sin(radians).toFloat() + translatedY * cos(radians).toFloat()
        val scaleX = bridge.renderScaleX
        val scaleY = bridge.renderScaleY
        if (kotlin.math.abs(scaleX) < MINIMUM_HIT_SCALE || kotlin.math.abs(scaleY) < MINIMUM_HIT_SCALE) return false
        val cameraScale = getFrameCameraScale(frameIndex)
        if (!cameraScale.isFinite() || kotlin.math.abs(cameraScale) < MINIMUM_HIT_SCALE) return false
        val ground = (frameGround * 2f - 1f) * halfSize
        val contact = ninjaArt?.corners?.getOrNull(frameIndex - 8)
        val spriteX = (unrotatedX / scaleX - (contact?.x ?: 0f) * 2f * halfSize) / cameraScale
        val spriteY = ground + (unrotatedY / scaleY - (contact?.y ?: 0f) * 2f * halfSize - ground) / cameraScale
        val sourceX = if (isFrameMirrored(frameIndex)) -spriteX else spriteX
        val frameX = (((sourceX / halfSize) + 1f) * 0.5f * spec.frameWidth).toInt()
        val frameY = (((spriteY / halfSize) + 1f) * 0.5f * spec.frameHeight).toInt()
        return alternateHit(frameIndex, frameX, frameY) ?: mask.isOpaque(frameIndex, frameX, frameY)
    }

    private fun moodColorFilter(): ColorMatrixColorFilter? {
        if (bridge.petStatus.condition == PetCondition.SICK) return SICK_COLOR_FILTER
        if (bridge.petStatus.condition == PetCondition.HIBERNATING) return SLEEPY_COLOR_FILTER
        return when (currentMood()) {
            PetMood.DIRTY -> DIRTY_COLOR_FILTER
            PetMood.SLEEPY -> SLEEPY_COLOR_FILTER
            else -> null
        }
    }

    override fun reset() {
        velX = 0f
        velY = 0f
        targetX = 0f
        targetY = 0f
        decisionTimer = 0f
        carryX = 0f
        carryY = 0f
        fallVelocityY = 0f
        bridge.animScaleX = 1f
        bridge.animScaleY = 1f
        bridge.animRotation = 0f
        bridge.animOffsetX = 0f
        bridge.animOffsetY = 0f
        bridge.animColorFilter = null
        bridge.animAlpha = 1f
    }

    override fun destroy() {
        scope.cancel()
        // Los frames cacheados (FRAME_CACHE) son compartidos entre instancias de pet:
        // no se reciclan aquí, los reutiliza la siguiente mascota (evita re-decodificar).
        val cachedFrames = FRAME_CACHE.snapshot().values
        frames.filterNotNull().distinct().forEach { bitmap ->
            if (!cachedFrames.contains(bitmap) && !bitmap.isRecycled) {
                bitmap.recycle()
            }
        }
        frames.clear()
        // Eviction on a wardrobe change does not give this view exclusive ownership.
        // Only a resource sheet decoded privately by loadSpriteSheetAsync can be recycled here.
        if (spriteSheetSpec == null) spriteSheetBitmap?.recycle()
        spriteSheetBitmap = null
        motionUse?.close()
        motionUse = null
        coquetteArt = null
        gardenerArt = null
        ninjaArt = null
        astralArt = null
        lookCells = null
        spriteHitMask = null
        firefighterReverse = null
        bodyLanguage = null
    }

    companion object {
        /**
         * Drops cached overlay bitmaps that are not referenced by a live behavior.
         * Active frames/atlases remain valid because each behavior owns references
         * to what it is drawing; only unused cache entries are released for GC.
         */
        fun trimMemoryCaches() {
            FRAME_CACHE.evictAll()
            ATLAS_CACHE.evictAll()
            HIT_MASK_CACHE.evictAll()
        }

        internal fun cachedEntryCount(): Int =
            FRAME_CACHE.size() + ATLAS_CACHE.size() + HIT_MASK_CACHE.size()

        const val LOW_BATTERY_THRESHOLD = 20
        const val ENVIRONMENT_REACTION_COOLDOWN_MS = 8L * 60L * 1000L
        /** Gravedad del estado FALLING (px/s²). */
        const val FALL_GRAVITY_PX = 1_400f

        /** Cache acotada de frames escalados por (drawableResId, petSpriteSize). */
        private val FRAME_CACHE = object : LruCache<Long, Bitmap>(FRAME_CACHE_MAX_BYTES) {
            override fun sizeOf(key: Long, value: Bitmap): Int = value.byteCount.coerceAtLeast(1)
        }

        /** Cache acotada de atlases decodificados por ruta de asset. */
        private val ATLAS_CACHE = object : LruCache<String, Bitmap>(ATLAS_CACHE_MAX_BYTES) {
            override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount.coerceAtLeast(1)
        }

        private val HIT_MASK_CACHE = object : LruCache<String, PetAlphaHitMask>(HIT_MASK_CACHE_MAX_BYTES) {
            override fun sizeOf(key: String, value: PetAlphaHitMask): Int = value.byteCount.coerceAtLeast(1)
        }

        private val DIRTY_COLOR_FILTER = ColorMatrixColorFilter(
            ColorMatrix().apply { setSaturation(0.85f) }
        )

        private val SLEEPY_COLOR_FILTER = ColorMatrixColorFilter(
            ColorMatrix().apply { setScale(0.92f, 0.92f, 1.02f, 1f) }
        )

        private val SICK_COLOR_FILTER = ColorMatrixColorFilter(
            ColorMatrix().apply {
                setSaturation(0.52f)
                postConcat(ColorMatrix().apply { setScale(0.82f, 0.9f, 0.86f, 1f) })
            }
        )

        private const val FRAME_CACHE_MAX_BYTES = 24 * 1024 * 1024
        private const val ATLAS_CACHE_MAX_BYTES = 64 * 1024 * 1024
        private const val HIT_MASK_CACHE_MAX_BYTES = 8 * 1024 * 1024
        private const val MINIMUM_HIT_SCALE = 0.01f

        private fun cacheKey(resId: Int, size: Int): Long = (resId.toLong() shl 32) or size.toLong()
    }
}

private data class AtlasLoadResult(
    val spec: PetAtlasSpec?,
    val bitmap: Bitmap?,
    val hitMask: PetAlphaHitMask?,
    val error: Exception?,
    val body: BodyLanguage? = null,
    val lookCells: List<Bitmap>? = null,
    val dress: CoquetteArt? = null,
    val astral: AstralArt? = null,
    val ninja: NinjaArt? = null,
    val gardener: GardenerArt? = null,
    val opposite: FirefighterReverse? = null,
)
