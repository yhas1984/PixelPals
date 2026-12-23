package com.pixelpals.app.feature.overlay.behavior

import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.domain.PetState
import com.pixelpals.app.core.motion.PetRandom
import com.pixelpals.app.core.motion.GroundGait
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * MentaBehavior — Serpientita de menta.
 * Se desliza por TODA la pantalla como una serpiente real:
 *  - Cruza horizontalmente de lado a lado (frames de slither 4-7),
 *  - Sube y baja con poses verticales (12-13 y 14-15),
 *  - SIEMPRE de frente a su dirección (nunca mira hacia un lado raro),
 *  - Deslizamiento lento y continuo: sin golpeteos de cabeza ni tirones.
 * Atlas: reposo (0-2), parpadeo (3), derecha (4-7), izquierda (8-11), subida (12-13), bajada (14-15).
 */
class MentaBehavior(
    bridge: PetViewBridge,
    override val random: PetRandom,
) : BaseBehavior(bridge, random) {

    private companion object {
        // Una fase corporal por esta distancia real. Con velocidad de 38 px/s,
        // la onda y la ventana avanzan físicamente al mismo ritmo.
        const val RAMP_SECONDS = .8f
        const val WAVE_DISTANCE_PX = 42f
    }

    private val waveDistance = WAVE_DISTANCE_PX * PetArtworkScale.growthScale(PetType.MENTA, bridge.petStage)
    private var travelPace = 1f
    private val travelling get() = mode == Mode.SLITHER || mode == Mode.CLIMB
    private val coiled get() = mode == Mode.COIL || (travelling && travelPace == 0f)

    internal override val readyForInstinct: Boolean
        get() = coiled && !isLoading && spriteSheetBitmap != null

    override val isSleeping: Boolean get() = mode == Mode.SLEEP

    override val resourceIds: List<Int> = emptyList()

    private var scheduledRestRequested = false

    override fun onScheduledRestRequested(requested: Boolean) {
        scheduledRestRequested = requested
    }

    override fun canStartScheduledSleep(reducedMotion: Boolean): Boolean =
        coiled || mode == Mode.SLEEP || (reducedMotion && mode != Mode.TOUCH)

    private enum class Mode { SLITHER, CLIMB, COIL, HAPPY, TOUCH, SLEEP }

    private var mode = Mode.COIL
    private var modeTimer = 0f
    private var modeDuration = 3f
    private var animClock = 0f
    private var startX = 0f
    private var startY = 0f
    private var cruiseTargetX = 0f
    private var cruiseTargetY = 0f
    private var facingRight = true
    private var climbingUp = true

    init {
        loadSpriteSheetAssetAsync("pets/menta/menta_sheet_v1.json")
    }

    override fun getBaseSpeed(): Float = 38f

    override fun updateIdle(dt: Float) {
        if (isLoading || spriteSheetBitmap == null || spriteFrameRects.isEmpty()) return
        val step = dt.coerceIn(0f, 1f / 30f)
        time += step
        animClock += step
        // Ease the route clock to a stop. Keep the original curve, distance phase and
        // destination while coiled so waking or finishing a gesture resumes in place.
        if (travelling) {
            val stop = scheduledRestRequested || pauseRoutine?.waiting == true
            travelPace = (travelPace + (if (stop) -step else step) / .8f).coerceIn(0f, 1f)
            if (travelPace == 0f) {
                bridge.currentFrame = 0
                bridge.animOffsetX = 0f
                bridge.animOffsetY = 0f
                return
            }
            modeTimer += step * travelPace
        } else modeTimer += step

        when (mode) {
            Mode.SLITHER -> updateSlither(step)
            Mode.CLIMB -> updateClimb(step)
            Mode.COIL -> updateCoil(step)
            Mode.HAPPY -> updateHappy(step)
            Mode.TOUCH -> updateTouch(step)
            Mode.SLEEP -> updateSleep(step)
        }
        syncWindowPosition()
    }

    /**
     * Elige el siguiente desplazamiento: cruza horizontal (65%) o sube/baja
     * vertical (35%). Siempre recorre TODA la pantalla.
     */
    private fun pickTarget() {
        travelPace = 1f
        // A trip may finish before bed. Never start a second one while waiting for sleep art.
        if (scheduledRestRequested) {
            coil()
            return
        }
        val params = bridge.getWindowParams() ?: return
        startX = params.x.toFloat()
        startY = params.y.toFloat()
        val minX = 0f
        val maxX = safeMaxX().toFloat()
        val minY = (bridge.topSystemInsetPx + 80).toFloat()
        val maxY = (bridge.screenHeight - bridge.bottomSystemInsetPx - bridge.petSpriteSize - 80)
            .coerceAtLeast(bridge.topSystemInsetPx + 80).toFloat()

        if (random.nextFloat() < 0.65f) {
            // CRUCE HORIZONTAL: de un lado al otro, subiendo/bajando un poco
            mode = Mode.SLITHER
            val far = if (startX < (minX + maxX) / 2f) maxX else minX
            cruiseTargetX = far
            cruiseTargetY = if (random.nextFloat() < 0.6f) {
                random.nextFloat() * (maxY - minY) + minY
            } else {
                if (startY < (minY + maxY) / 2f) maxY else minY
            }
            facingRight = cruiseTargetX >= startX
        } else {
            // MOVIMIENTO VERTICAL: sube o baja estirándose en el mismo sitio
            mode = Mode.CLIMB
            cruiseTargetX = startX
            climbingUp = random.nextFloat() < 0.5f
            cruiseTargetY = if (climbingUp) minY else maxY
        }

        val dx = cruiseTargetX - startX
        val dy = cruiseTargetY - startY
        val dist = kotlin.math.sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
        modeDuration = (dist / getBaseSpeed() + RAMP_SECONDS).coerceAtLeast(2.5f)
    }

    /** Deslizamiento horizontal: lento, ondulando el cuerpo, de frente. */
    private fun updateSlither(dt: Float) {
        val params = bridge.getWindowParams() ?: return
        val t = (modeTimer / modeDuration).coerceIn(0f, 1f)
        if (t >= 1f) {
            params.x = cruiseTargetX.roundToInt()
            params.y = cruiseTargetY.roundToInt()
            bridge.updateWindowLayout(params)
            bridge.animOffsetX = 0f
            bridge.animOffsetY = 0f
            bridge.animScaleY = 1f
            modeTimer = 0f
            if (pauseRoutine?.waiting == true || random.nextFloat() < 0.20f) coil() else pickTarget()
            return
        }
        val eased = GroundGait.cruiseProgress(modeTimer, modeDuration, RAMP_SECONDS)
        val x = startX + (cruiseTargetX - startX) * eased
        val y = startY + (cruiseTargetY - startY) * eased
        params.x = x.roundToInt()
        params.y = y.roundToInt()
        bridge.updateWindowLayout(params)

        // La onda se deriva ÚNICAMENTE de los píxeles recorridos: posición,
        // frame y deformación nunca usan relojes distintos.
        val distance = kotlin.math.sqrt(
            (cruiseTargetX - startX) * (cruiseTargetX - startX) +
                (cruiseTargetY - startY) * (cruiseTargetY - startY)
        )
        val travelled = distance * eased
        // Cuatro fases corporales distintas por dirección, repetidas según
        // los píxeles recorridos. right = 4-7; left = 8-11.
        val wave = (travelled / waveDistance).toInt() % 4
        val poseBase = if (facingRight) 4 else 8
        bridge.currentFrame = poseBase + wave
        val bodyPhase = (travelled / waveDistance) * kotlin.math.PI.toFloat()
        val motionEnvelope: Float = travelPace * sin(t * kotlin.math.PI.toFloat())
        bridge.animOffsetX = sin(bodyPhase) * 3f * motionEnvelope
        bridge.animOffsetY = sin(bodyPhase * 0.5f) * 1.5f * motionEnvelope
        bridge.animRotation = 0f   // siempre de frente, sin golpeteos de cabeza
        bridge.animScaleX = 1f
        bridge.animScaleY = 1f

        if (travelPace == 1f && random.nextFloat() < 0.00025f) {
            mode = Mode.HAPPY
            modeTimer = 0f
            modeDuration = 1.2f + random.nextFloat() * 1.0f
        }
    }

    /** Movimiento vertical: se estira para subir/bajar, siempre de frente. */
    private fun updateClimb(dt: Float) {
        val params = bridge.getWindowParams() ?: return
        val t = (modeTimer / modeDuration).coerceIn(0f, 1f)
        if (t >= 1f) {
            params.x = cruiseTargetX.roundToInt()
            params.y = cruiseTargetY.roundToInt()
            bridge.updateWindowLayout(params)
            bridge.animOffsetX = 0f
            bridge.animOffsetY = 0f
            bridge.animScaleY = 1f
            modeTimer = 0f
            if (pauseRoutine?.waiting == true || random.nextFloat() < 0.15f) coil() else pickTarget()
            return
        }
        val eased = GroundGait.cruiseProgress(modeTimer, modeDuration, RAMP_SECONDS)
        val x = startX + (cruiseTargetX - startX) * eased
        val y = startY + (cruiseTargetY - startY) * eased
        params.x = x.roundToInt()
        params.y = y.roundToInt()
        bridge.updateWindowLayout(params)

        // También en vertical: la cabeza avanza y la onda la sigue por el
        // cuerpo mientras recorre la pantalla.
        // La dirección se obtiene del desplazamiento real, no de un estado
        // auxiliar que pueda quedar desfasado después de otro modo.
        val movingDown = cruiseTargetY > startY
        val distance = kotlin.math.abs(cruiseTargetY - startY)
        val travelled = distance * eased
        val wave = (travelled / waveDistance).toInt() and 1
        // El atlas tiene dos fases verticales: up = 12-13, down = 14-15.
        // No se voltea la imagen: cada pose conserva la cara y la cabeza líder.
        bridge.currentFrame = (if (movingDown) 14 else 12) + wave
        val bodyPhase = (travelled / waveDistance) * kotlin.math.PI.toFloat()
        val motionEnvelope: Float = travelPace * sin(t * kotlin.math.PI.toFloat())
        bridge.animRotation = 0f
        bridge.animScaleX = 1f
        bridge.animScaleY = 1f
        bridge.animOffsetX = sin(bodyPhase) * 2f * motionEnvelope
        bridge.animOffsetY = sin(bodyPhase * 0.5f) * 1.5f * motionEnvelope
    }

    private fun coil() {
        mode = Mode.COIL
        modeTimer = 0f
        bridge.currentFrame = 0
        modeDuration = 2.5f + random.nextFloat() * 2.5f
    }

    private fun updateCoil(dt: Float) {
        val spec = spriteSheetSpec ?: return
        val clip = spec.clip("idle") ?: return
        val idx = ((animClock / 0.30f).toInt() % clip.frames.size)
        bridge.currentFrame = clip.frames[idx]
        bridge.animOffsetX = 0f
        bridge.animOffsetY = sin(time * 2.2f) * 2f
        bridge.animRotation = 0f
        bridge.animScaleX = 1f
        bridge.animScaleY = 1f
        if (!scheduledRestRequested && modeTimer >= modeDuration) {
            modeTimer = 0f
            pickTarget()
        }
    }

    private fun updateHappy(dt: Float) {
        if (modeTimer >= modeDuration) {
            modeTimer = 0f
            pickTarget()
            return
        }
        val spec = spriteSheetSpec ?: return
        val clip = spec.clip("happy") ?: return
        val idx = ((animClock / 0.24f).toInt() % clip.frames.size)
        bridge.currentFrame = clip.frames[idx]
        bridge.animScaleX = 1f
        bridge.animScaleY = 1f
        bridge.animOffsetY = sin(time * 4f) * 3f
    }

    private fun updateTouch(dt: Float) {
        if (modeTimer >= modeDuration) {
            bridge.state = PetState.IDLE
            mode = Mode.SLITHER
            modeTimer = 0f
            animClock = 0f
            pickTarget()
            reset()
            return
        }
        val spec = spriteSheetSpec ?: return
        val clip = spec.clip("touch") ?: return
        val idx = ((animClock / 0.26f).toInt() % clip.frames.size)
        bridge.currentFrame = clip.frames[idx]
        bridge.animScaleX = 1f
        bridge.animScaleY = 1f
    }

    private fun updateSleep(dt: Float) {
        val spec = spriteSheetSpec ?: return
        val clip = spec.clip("sleep") ?: return
        bridge.currentFrame = clip.frames[0]
        bridge.animOffsetY = sin(time * 1.2f) * 1.5f
        if (modeTimer >= modeDuration) {
            modeTimer = 0f
            pickTarget()
        }
    }

    override fun onInteract() {
        super.onInteract()
        mode = Mode.TOUCH
        modeDuration = 0.9f + random.nextFloat() * 0.6f
        modeTimer = 0f
        animClock = 0f
    }

    override fun updateInteracting(dt: Float) {
        time += dt
        modeTimer += dt
        animClock += dt
        if (mode == Mode.TOUCH) updateTouch(dt)
    }

    override fun updateDrag(dt: Float) {
        // Al arrastrar, la serpiente se desliza suave (no se congela).
        time += dt
        // Durante el arrastre, el cuerpo sigue el desplazamiento del dedo.
        bridge.currentFrame = 4 + ((time * 5f).toInt() % 2)
        bridge.animOffsetX = sin(time * 2.2f) * 3f
        bridge.animScaleX = 1f
        bridge.animScaleY = 1f
        bridge.animRotation = 0f
    }

    internal override fun resetForCareReply() {
        super.reset()
        animClock = 0f
        coil()
    }

    override fun reset() {
        super.reset()
        // Al soltar, reanuda el desplazamiento al momento.
        modeTimer = 0f
        animClock = 0f
        pickTarget()
    }

    private fun syncWindowPosition() {
        val params = bridge.getWindowParams() ?: return
        val minY = bridge.topSystemInsetPx + 80
        val maxY = (bridge.screenHeight - bridge.bottomSystemInsetPx - bridge.petSpriteSize - 80)
            .coerceAtLeast(minY)
        params.x = params.x.coerceIn(0, safeMaxX())
        params.y = params.y.coerceIn(minY, maxY)
        bridge.updateWindowLayout(params)
    }
}
