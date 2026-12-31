package com.pixelpals.app.feature.care

import com.pixelpals.app.core.visuals.AtlasOutfit

import com.pixelpals.app.core.visuals.BloopIceCream

import com.pixelpals.app.core.visuals.PatitoRain

import com.pixelpals.app.core.visuals.SailorRegion
import android.graphics.ColorFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import com.pixelpals.app.core.care.scene.*
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.feature.overlay.behavior.PetAtlasSpec
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** Shared room/desktop choreography. Corgi retains its separately tuned fetch sequence. */
class SpeciesCareRenderer {
    private val paint: Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val previewPaint: Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val source: Rect = Rect()
    private val ninjaToolSource: Rect = Rect()
    private val actor: RectF = RectF()
    private val transform: Matrix = Matrix()
    private val coordinates: FloatArray = FloatArray(2)
    private val props: CarePropPainter = CarePropPainter()
    var bedDecorationId: String?
        get() = props.bedDecorationId
        set(value) { props.bedDecorationId = value }
    var toyDecorationId: String?
        get() = props.toyDecorationId
        set(value) { props.toyDecorationId = value }

    private val yukiEffects: YukiCarePainter = YukiCarePainter()
    private val dreams: PetDreamPainter = PetDreamPainter(use3d = true)
    private val foam: CareFoamPainter = CareFoamPainter()
    private val impWings: ImpWingPainter = ImpWingPainter()
    private val impFire: ImpFirePainter = ImpFirePainter()
    private val impBalloonPlay: ImpBalloonPlayPainter = ImpBalloonPlayPainter()
    // Between the two reaching hands in the reviewed care frame 5.
    private val impBalloonGripAnchor: CarePoint = CarePoint(.70f, .654f)
    private var astral = false
    private var guide = false
    private var babyGuide = false
    private var fittedTools = false
    private var gardener = false
    private val pinwheelScale: Float get() = if (gardener) .40f else .28f
    private var ninja = false
    private var frame: Int = 0
    private var stageCenterX: Float = 0f
    private var stageGround: Float = 0f
    private var illusionist: Boolean = false
    private var adultIllusion: Boolean = false
    private var iceCream = false
    private var sailor: Boolean = false
    private var raincoat = false
    private var rainPeck = CarePoint(0f, 0f)
    private var interactionDirection: Float = 1f
    private var pose: SpeciesCarePose = SpeciesCarePose()
    private var pet: PetType = PetType.DIABLILLO
    private var profile: PetCareProfile = PetCareProfile.forPet(pet)
    internal var bloop3d: PetCare3dPreview.Art? = null

    private fun prepare(pack: CarePosePack, action: CareSceneAction, elapsed: Long, progress: Float,
                        width: Float, height: Float, reduced: Boolean, desktopSize: Int?,
                        variation: CarePlayVariation, desktopBaselineOffsetY: Float? = null, colorFilter: ColorFilter? = null): Unit {
        illusionist = SailorRegion.isBloop(pack.spec.atlas)
        adultIllusion = illusionist && pack.stage == PetStage.ADULT
        iceCream = illusionist && BloopIceCream.owns(pack.spec.atlas.atlasPath)
        sailor = SailorRegion.supports(pack.spec.atlas)
        raincoat = sailor && PatitoRain.owns(pack.spec.atlas.atlasPath)
        if (raincoat && action == CareSceneAction.FEED) rainPeck = pack.spec.anchors[1].mouth
        val next: PetType = PetType.valueOf(pack.spec.atlas.petId.uppercase(java.util.Locale.ROOT))
        if (pet != next) { pet = next; profile = PetCareProfile.forPet(next) }
        guide = pet == PetType.YUKI && AtlasOutfit.MOUNTAIN_GUIDE.containsAsset(pack.spec.atlas.atlasPath)
        babyGuide = guide && pack.stage == PetStage.BABY
        fittedTools = guide || when (pet) {
            PetType.MENTA -> AtlasOutfit.SILK_DANCER.containsAsset(pack.spec.atlas.atlasPath)
            PetType.TELA -> AtlasOutfit.CLOCKMAKER.containsAsset(pack.spec.atlas.atlasPath)
            else -> false
        }
        gardener = pet == PetType.TARO && pack.sourceFrames != null
        ninja = pet == PetType.MOKI && pack.sourceFrames != null
        astral = pet == PetType.LUMI && pack.sourceFrames != null
        val entryAnchors: CarePoseAnchors = pack.spec.anchors[pack.spec.getFrame(action, 0L)]
        interactionDirection = if (entryAnchors.mouth.x < entryAnchors.body.x) -1f else 1f
        val poseElapsed: Long = when {
            action == CareSceneAction.PLAY && !reduced && profile.play != CarePlayStyle.BALLOON_POP && profile.play != CarePlayStyle.SNOW_THROW && profile.play != CarePlayStyle.BOUNCE ->
                (CarePlayChoreography.sample(progress, variation).poseProgress * pack.spec.timings.getValue(action).durationMs).toLong()
            else -> elapsed
        }
        frame = pack.spec.getFrame(action, poseElapsed)
        // One material/camera throughout the elastic jump; old PLAY poses change
        // body mass abruptly and do not describe contact with a spring.
        if (action == CareSceneAction.PLAY && profile.play == CarePlayStyle.BOUNCE)
            frame = pack.spec.getFrame(action, 0L)
        if (action == CareSceneAction.REST && pack.spec.foldedWings) {
            if (reduced) frame = if (progress >= 1f) 15 else 19
        } else {
            if (pet == PetType.DIABLILLO && reduced) frame = ImpCareMotion.getReducedFrame(action,
                (progress * pack.spec.timings.getValue(action).durationMs).toLong()) ?: frame
            if (action == CareSceneAction.REST)
                SpeciesRestRecovery.getFrame(profile.bed, progress, reduced)?.let { frame = it }
        }
        if (pet == PetType.YUKI && action == CareSceneAction.PLAY && !reduced)
            frame = YukiCareMotion.playFrame(progress)
        pose = SpeciesCareMotion.sample(profile, action, progress, reduced, variation)
        val careCamera: Float = if (pet == PetType.GINGER) {
            if (action == CareSceneAction.REST) com.pixelpals.app.core.motion.GingerArtworkScale.careRest(frame)
            else com.pixelpals.app.core.motion.GingerArtworkScale.CARE_SEATED
        } else PetArtworkScale.desktopCare(pet)
        // The room panel is a closer view; keep the relative source cameras
        // consistent when switching from the care bank to native rest poses.
        val roomCamera: Float = if (pet == PetType.GINGER)
            careCamera / PetArtworkScale.desktopCare(pet) else 1f
        val size: Float = desktopSize?.let { it * careCamera * PetArtworkScale.growthScale(pet, pack.stage) }
            ?: (minOf(height * .76f, width * .66f) * PetArtworkScale.speciesSize(pet, pack.stage) * roomCamera)
        // Leave room above a tossed toy and below a hammock, even in a short room panel.
        val desiredBaseline: Float = desktopSize?.let { height / 2f + (desktopBaselineOffsetY ?: it * .46f) }
            ?: height * if (action == CareSceneAction.REST) .75f else .88f
        // Keep the entire nest within the desktop care window, moving both together.
        val baseline = if (sailor && desktopSize != null && action == CareSceneAction.REST)
            minOf(desiredBaseline, height - size * .44f) else desiredBaseline
        // The procedural trident and its burst extend well beyond the right hand.
        val trident = pet == PetType.DIABLILLO && action == CareSceneAction.PLAY && bloop3d == null
        // Reserve one fixed envelope for all three strikes, including the burst radius.
        val inset = if (trident) (size * .89f - width / 2f).coerceAtLeast(0f) else 0f
        stageCenterX = width / 2f - inset
        stageGround = baseline
        val ground: CarePoint = pack.spec.anchors[frame].ground
        val left: Float = stageCenterX - ground.x * size
        val top: Float = baseline - ground.y * size
        actor.set(left, top, left + size, top + size)
        transform.setScale(pose.scaleX, pose.scaleY, stageCenterX, baseline)
        transform.postRotate(pose.rotation, stageCenterX, baseline)
        transform.postTranslate(pose.x * size, pose.y * size)
    }

    private fun point(anchor: CarePoint): CarePoint {
        coordinates[0] = actor.left + anchor.x * actor.width()
        coordinates[1] = actor.top + anchor.y * actor.height()
        transform.mapPoints(coordinates)
        return CarePoint(coordinates[0], coordinates[1])
    }

    private fun contact(anchors: CarePoseAnchors, action: CareSceneAction): CarePoint = point(when (action) {
        CareSceneAction.FEED, CareSceneAction.MEDICINE -> anchors.mouth
        CareSceneAction.PET -> if (profile.touch == CareTouchStyle.SHELL) shell(anchors) else anchors.head
        CareSceneAction.CLEAN -> if (profile.touch == CareTouchStyle.SHELL) shell(anchors) else anchors.body
        CareSceneAction.REST -> anchors.ground
        CareSceneAction.PLAY -> when (profile.play) {
            CarePlayStyle.CLOUD_DRIFT -> anchors.head
            CarePlayStyle.PEEK, CarePlayStyle.MAGIC_CHASE -> anchors.mouth
            CarePlayStyle.PAW -> anchors.mouth
            CarePlayStyle.FOLLOW -> if (gardener) anchors.head else anchors.ground
            CarePlayStyle.PADDLE, CarePlayStyle.SLIDE, CarePlayStyle.SLITHER -> anchors.ground
            else -> anchors.body
        }
    })

    private fun shell(anchors: CarePoseAnchors): CarePoint = if (gardener) anchors.body else CarePoint(
        anchors.body.x + if (anchors.mouth.x < anchors.body.x) .18f else -.18f,
        anchors.body.y - .1f,
    )

    fun getTarget(pack: CarePosePack, scene: CareSceneController, width: Float, height: Float,
                  elapsed: Long, reduced: Boolean): CarePoint {
        val renderedElapsed: Long = if (reduced && !scene.isComplete) 0L else elapsed
        prepare(pack, scene.action, renderedElapsed, scene.progress, width, height, reduced, null, scene.playVariation)
        val target: CarePoint = contact(pack.spec.anchors[frame], scene.action)
        return CarePoint(target.x / width, target.y / height)
    }

    fun draw(canvas: Canvas, pack: CarePosePack, scene: CareSceneController?, reduced: Boolean,
             gentle: Boolean, idleMs: Long = 0L, desktopSize: Int? = null,
             desktopBaselineOffsetY: Float? = null, colorFilter: ColorFilter? = null,
             yukiMelt: YukiMeltArt? = null, yukiMeltSeconds: Float = 0f): Unit {
        val action: CareSceneAction = scene?.action ?: CareSceneAction.PET
        val elapsed: Long = when {
            reduced -> if (scene?.isComplete == true) scene.timing.durationMs else 0L
            scene != null -> scene.animationMs
            idleMs % 4_500L > 4_250L -> 500L
            else -> 0L
        }
        prepare(pack, action, elapsed, scene?.progress ?: 0f, canvas.width.toFloat(), canvas.height.toFloat(), reduced,
            desktopSize, scene?.playVariation ?: CarePlayVariation.DIRECT, desktopBaselineOffsetY)
        val anchors: CarePoseAnchors = pack.spec.anchors[frame]
        val preview: PetCare3dPreview.Art? = bloop3d
        val ground: CarePoint = point(anchors.ground)
        if (action == CareSceneAction.REST && scene != null && profile.bed != CareBed.WING_WRAP) {
            val bedAlpha: Float = SpeciesRestRecovery.getBedAlpha(profile.bed, scene.progress, reduced)
            if (bedAlpha < 1f) canvas.saveLayerAlpha(null, (255 * bedAlpha).toInt()) else canvas.save()
            // A source-camera change on waking must not resize the furniture.
            val bedSize: Float = if (pet == PetType.GINGER) actor.width() *
                com.pixelpals.app.core.motion.GingerArtworkScale.careRest(16) /
                com.pixelpals.app.core.motion.GingerArtworkScale.careRest(frame) else actor.width()
            val previewBed: Bitmap? = preview?.bedFor(bedDecorationId)
            if (previewBed != null) {
                // Align with the cushion, not the top of the canopy. The sleeping
                // adult ghost floats further above its ground anchor than the baby.
                // Tela rests in the sag of her original hammock, between the posts.
                val hammock = pet == PetType.TELA && fittedTools && previewBed === preview?.bed
                val drop = if (hammock) .19f else if (ninja || gardener) .22f else when (pet) {
                    PetType.BLOOP -> if (pack.stage == PetStage.BABY) .29f else if (illusionist) .19f else .10f
                    PetType.ANGEL -> .18f
                    PetType.YUKI, PetType.MENTA -> .25f
                    else -> .42f
                }
                val bottom = if (pet == PetType.YUKI || pet == PetType.MENTA || astral || ninja || gardener || hammock)
                    minOf(ground.y + bedSize * drop, canvas.height - bedSize * .015f)
                else ground.y + bedSize * drop
                val bedBox = RectF(ground.x - bedSize * .54f, bottom - bedSize, ground.x + bedSize * .54f, bottom)
                PetCare3dPreview.drawFitted(canvas, previewBed, bedBox, previewPaint)
            } else {
                if (gardener) props.draw(canvas, action, ground.x - bedSize * .0528f, ground.y - bedSize * .072f, bedSize * .88f, pet = pet)
                else props.draw(canvas, action, ground.x, ground.y, bedSize * if (ninja) .88f else 1.08f, pet = pet)
            }
            canvas.restore()
        }
        if (pet == PetType.YUKI && action == CareSceneAction.CLEAN && scene?.hasContact == true && !reduced)
            yukiEffects.drawPuddle(canvas, ground, actor.width(), YukiCareMotion.meltAt(scene.progress))
        val meltFrame: Int? = if (pet == PetType.YUKI && yukiMelt?.stage == pack.stage && yukiMeltSeconds > 0f) {
            yukiMelt.frameAt(yukiMeltSeconds)
        } else null
        val atlas: PetAtlasSpec = pack.spec.atlas
        if (meltFrame != null) {
            val melt: YukiMeltArt = yukiMelt!!
            source.set(meltFrame % melt.columns * melt.frameWidth, meltFrame / melt.columns * melt.frameHeight,
                (meltFrame % melt.columns + 1) * melt.frameWidth, (meltFrame / melt.columns + 1) * melt.frameHeight)
        } else {
            val width = pack.cellSize ?: atlas.frameWidth
            val height = pack.cellSize ?: atlas.frameHeight
            // Compact care sheets can include non-adjacent recovery poses. Anchors still use the logical frame.
            val slot = pack.sourceFrames?.indexOf(frame) ?: (frame - pack.firstFrame)
            val columns = if (pack.sourceFrames == null) atlas.columns else pack.bitmap.width / width
            require(slot >= 0) { "Missing care frame $frame" }
            val left = slot % columns * width
            val top = slot / columns * height
            source.set(left, top, left + width, top + height)
        }
        paint.alpha = (255 * pose.alpha).toInt()
        paint.isFilterBitmap = if (meltFrame != null) true else atlas.renderHints.filterBitmap
        canvas.save()
        canvas.concat(transform)
        val isWingRest: Boolean = profile.bed == CareBed.WING_WRAP && !pack.spec.foldedWings && action == CareSceneAction.REST &&
            scene?.hasContact == true && !scene.isCancelled
        val wingCenter: CarePoint = CarePoint(actor.left + anchors.body.x * actor.width(), actor.top + anchors.body.y * actor.height())
        val wingFold: Float = ImpCareMotion.getWingFold(scene?.progress ?: 0f, reduced)
        val wingRest: Float = ImpCareMotion.getWingRest(scene?.progress ?: 0f, reduced)
        if (isWingRest) impWings.draw(canvas, wingCenter, actor.width(), wingFold, false, wingRest)
        paint.colorFilter = colorFilter
        if (meltFrame != null) {
            canvas.drawBitmap(yukiMelt!!.bitmap, source, actor, paint)
        } else {
            canvas.drawBitmap(pack.bitmap, source, actor, paint)
        }
        paint.colorFilter = null
        if (isWingRest) impWings.draw(canvas, wingCenter, actor.width(), wingFold, true, wingRest)
        canvas.restore()
        paint.alpha = 255
        if (scene?.hasContact == true && action == CareSceneAction.CLEAN && pet != PetType.YUKI) {
            foam.draw(canvas, contact(anchors, action), actor.width(), CareWashMotion.sample(scene.progress, reduced))
        }
        if (scene != null && action != CareSceneAction.REST) {
            if (preview != null && !ninja && !gardener) {
                drawPreviewTool(canvas, preview, scene, action, anchors, elapsed, reduced)
            } else {
                drawTool(canvas, scene, anchors, reduced)
            }
        }
        if (pet == PetType.DIABLILLO && action == CareSceneAction.FEED && scene?.hasContact == true && !scene.isCancelled) {
            impFire.draw(canvas, point(anchors.mouth), actor.width(), ImpCareMotion.sampleFire(scene.animationMs, reduced || gentle))
        }
        if (scene?.hasContact == true && !reduced && !gentle) drawReaction(canvas, scene, anchors)
        if (desktopSize != null &&
            action == CareSceneAction.REST && scene?.hasContact == true && !scene.isCancelled) {
            val dreamAlpha: Float = SpeciesRestRecovery.getDreamAlpha(profile.bed, scene.progress)
            if (dreamAlpha < 1f) canvas.saveLayerAlpha(null, (255 * dreamAlpha).toInt()) else canvas.save()
            val dreamFloor = if (pet == PetType.BLOOP) ground.y + actor.width() * .05f else ground.y
            dreams.drawDesktop(canvas, ground.x, dreamFloor, actor.width(), scene.animationMs / 1_000f, reduced)
            canvas.restore()
        }
    }

    private fun previewToolBitmap(art: PetCare3dPreview.Art, action: CareSceneAction): Bitmap = when (action) {
        CareSceneAction.FEED -> art.bowl
        CareSceneAction.PLAY -> art.toyFor(toyDecorationId)
        CareSceneAction.PET -> art.hand
        CareSceneAction.CLEAN -> art.sponge
        CareSceneAction.MEDICINE -> art.spoon
        CareSceneAction.REST -> art.bedFor(bedDecorationId)
    }

    private fun drawPreviewTool(
        canvas: Canvas,
        art: PetCare3dPreview.Art,
        scene: CareSceneController,
        action: CareSceneAction,
        anchors: CarePoseAnchors,
        elapsed: Long,
        reduced: Boolean,
    ): Unit {
        val subjectWidth: Float = actor.width()
        val pos: CarePoint = previewToolPosition(canvas, scene, action, anchors, reduced)
        // The hand, sponge and spoon occupy only 27–31% of each transparent source cell.
        val toolWidth: Float = subjectWidth * when (action) {
            CareSceneAction.PLAY -> if (guide) .25f else .34f
            CareSceneAction.CLEAN, CareSceneAction.PET -> if (fittedTools) .68f else .31f
            CareSceneAction.FEED -> if (illusionist) .265f else .30f
            CareSceneAction.MEDICINE -> if (fittedTools) .71f else if (illusionist) .38f else .30f
            else -> .31f
        }
        val fixed: Boolean = (guide && action == CareSceneAction.PLAY) ||
            (fittedTools && action == CareSceneAction.MEDICINE) ||
            (sailor && action == CareSceneAction.FEED) ||
            (illusionist && (action == CareSceneAction.FEED || action == CareSceneAction.MEDICINE))
        val drift: Float = if (reduced || fixed) 0f else sin(elapsed / 1000f * 4.2f) * toolWidth * .04f
        val box = RectF(pos.x - toolWidth / 2f + drift, pos.y - toolWidth / 2f, pos.x + toolWidth / 2f + drift, pos.y + toolWidth / 2f)
        if ((illusionist || fittedTools) && scene.hasContact && action == CareSceneAction.MEDICINE) {
            val mouth: CarePoint = point(anchors.mouth)
            canvas.save()
            canvas.rotate(if (fittedTools) 62f else 58f, mouth.x, mouth.y)
            PetCare3dPreview.drawFitted(canvas, art.spoon, box, previewPaint)
            canvas.restore()
            return
        }
        PetCare3dPreview.drawFitted(canvas, previewToolBitmap(art, action), box, previewPaint)
        if (illusionist && action == CareSceneAction.PLAY && !reduced && scene.hasContact && !scene.isCancelled) {
            drawIllusionStar(canvas, scene.progress, anchors.body.x, pos)
        }
    }

    private fun drawIllusionStar(canvas: Canvas, progress: Float, bodyX: Float, pos: CarePoint): Unit {
        val subjectWidth: Float = actor.width()
        // Follow the age-specific hand position before lifting the star.
        val t: Float = ((progress - .09f) / .77f).coerceIn(0f, 1f)
        if (t <= 0f || t >= 1f) return
        val arrive: Float = (t / .56f).coerceAtMost(1f)
        val rise: Float = ((t - .56f) / .44f).coerceIn(0f, 1f)
        val hand: CarePoint = point(CarePoint(bodyX + (if (adultIllusion) .205f else .266f), if (adultIllusion) .43f else .56f))
        val x: Float = pos.x + (hand.x - pos.x) * arrive + subjectWidth * (.04f * (1f - arrive) * sin(t * PI.toFloat()) + .08f * rise)
        val y: Float = pos.y + (hand.y - pos.y) * arrive - subjectWidth * (.10f * (1f - arrive) + .28f * rise)
        val radius: Float = subjectWidth * .057f * sin(PI.toFloat() * t)
        if (radius < .5f) return
        previewPaint.color = 0x92aff6ff.toInt()
        canvas.drawCircle(x, y, radius, previewPaint)
        previewPaint.color = 0xffffe182.toInt()
        canvas.drawOval(x - radius, y - radius * .23f, x + radius, y + radius * .23f, previewPaint)
        canvas.drawOval(x - radius * .23f, y - radius, x + radius * .23f, y + radius, previewPaint)
        previewPaint.color = Color.WHITE
        canvas.drawCircle(x - radius * .43f, y - radius * .49f, radius * .20f, previewPaint)
    }

    private fun previewToolPosition(
        canvas: Canvas,
        scene: CareSceneController,
        action: CareSceneAction,
        anchors: CarePoseAnchors,
        reduced: Boolean,
    ): CarePoint {
        val size: Float = actor.width()
        val manual: CarePoint? = scene.prop?.takeUnless { scene.hasContact }
        if (manual != null) return CarePoint(manual.x * canvas.width, manual.y * canvas.height)
        if (!scene.hasContact) {
            return when (action) {
                CareSceneAction.PLAY -> CarePoint(canvas.width * .78f, canvas.height * .64f)
                else -> CarePoint(canvas.width * .83f, canvas.height * .70f)
            }
        }
        if (fittedTools) when (action) {
            CareSceneAction.PLAY -> if (guide) {
                // The two hands meet in C5. Keep the release point stable as C6 opens the arms.
                val grip = point(if (babyGuide) CarePoint(.779f, .621f) else CarePoint(.785f, .551f))
                val flight = if (reduced) 0f else YukiCareMotion.flightAt(scene.progress)
                val x = minOf(grip.x + size * .29f, canvas.width - size * .13f)
                val y = point(anchors.ground).y - size * .114f
                return CarePoint(grip.x + flight * (x - grip.x), YukiCareMotion.ballHeight(grip.y, y, size, flight))
            }
            CareSceneAction.PET -> point(anchors.head).let { return CarePoint(it.x, it.y - size * .047f) }
            CareSceneAction.MEDICINE -> point(anchors.mouth).let {
                // The spoon bowl sits at (218, 283) of the 512 px asset, before rotation.
                return CarePoint(it.x + size * .053f, it.y - size * .037f)
            }
            else -> Unit
        }
        return when (action) {
            CareSceneAction.FEED -> point(anchors.mouth).let {
                // Place the top rim at the mouth, keeping both eyes visible.
                if (illusionist)
                    CarePoint(it.x - size * .099f, it.y + size * (if (adultIllusion) .079f else .098f))
                else if (sailor)
                    CarePoint(stageCenterX + interactionDirection * size * .326f, stageGround - size * .10f)
                else if (astral) CarePoint(it.x + interactionDirection * size * .025f,
                    minOf(it.y + size * .10f, canvas.height - size * .16f))
                else if (pet == PetType.YUKI || pet == PetType.MENTA || pet == PetType.TELA)
                    CarePoint(it.x + interactionDirection * size * .025f, it.y + size * .13f)
                else CarePoint(it.x - interactionDirection * size * .16f, it.y + size * .02f)
            }
            CareSceneAction.MEDICINE -> point(anchors.mouth).let {
                if (illusionist)
                    CarePoint(it.x + size * .047f, it.y - size * .026f)
                else if (sailor)
                    CarePoint(it.x + interactionDirection * size * .043f, it.y - size * .023f)
                else CarePoint(it.x + interactionDirection * size * (if (astral) .04f else .14f), it.y - size * .02f)
            }
            CareSceneAction.PET -> point(anchors.head).let {
                if (illusionist)
                CarePoint(it.x + interactionDirection * size * .035f, it.y - size * .064f)
                else CarePoint(it.x + interactionDirection * size * .05f, it.y - size * .13f) }
            CareSceneAction.CLEAN -> point(anchors.body).let { CarePoint(it.x + interactionDirection * size * .12f, it.y - size * .02f) }
            CareSceneAction.PLAY -> point(anchors.ground).let { CarePoint(it.x + interactionDirection * size * .42f, it.y - size * .16f) }
            CareSceneAction.REST -> point(anchors.ground)
        }
    }

    private fun drawTool(canvas: Canvas, scene: CareSceneController, anchors: CarePoseAnchors, reduced: Boolean): Unit {
        val size: Float = actor.width()
        if (pet == PetType.YUKI && scene.hasContact && !scene.isCancelled) {
            if (scene.action == CareSceneAction.PLAY) {
                val hand: CarePoint = point(CarePoint(.74f, .59f))
                val flight: Float = if (reduced) 0f else YukiCareMotion.flightAt(scene.progress)
                val ground: CarePoint = point(anchors.ground)
                // Keep the entire impact spray inside the viewport, including the last particles.
                val landing = CarePoint(minOf(hand.x + size * .40f, canvas.width - size * .12f), ground.y - size * .04f)
                if (flight < 1f) {
                    props.draw(canvas, scene.action, hand.x + flight * (landing.x - hand.x),
                        YukiCareMotion.ballHeight(hand.y, landing.y, size, flight), size * .14f, pet = pet)
                } else {
                    yukiEffects.drawSnowImpact(canvas, landing, size, YukiCareMotion.impactAt(scene.progress))
                }
                return
            }
            if (scene.action == CareSceneAction.CLEAN) {
                val head: CarePoint = point(anchors.head)
                props.draw(canvas, scene.action, head.x - size * .18f, head.y - size * .15f, size * .28f, pet = pet)
                yukiEffects.drawWater(canvas, head, size, scene.progress, reduced)
                return
            }
        }
        val target: CarePoint = contact(anchors, scene.action)
        val mouth: CarePoint = point(anchors.mouth)
        val body: CarePoint = point(anchors.body)
        val ground: CarePoint = point(anchors.ground)
        val p: Float = scene.progress
        if (scene.action == CareSceneAction.PLAY && profile.play == CarePlayStyle.BALLOON_POP) {
            val grip: CarePoint = point(impBalloonGripAnchor)
            impBalloonPlay.draw(canvas, grip, size, ImpBalloonPlayMotion.sample(p, reduced))
            return
        }
        val phase: Float = p * PI.toFloat() * 6f * profile.tempo
        var position: CarePoint = target
        var amount: Float = 1f
        val manual: CarePoint? = scene.prop?.takeUnless { scene.hasContact }
        if (manual != null) {
            position = CarePoint(manual.x * canvas.width, manual.y * canvas.height)
        } else if (!scene.hasContact) {
            position = CarePoint(canvas.width * .83f, canvas.height * .7f)
        } else when (scene.action) {
            CareSceneAction.FEED -> {
                val feedingProgress: Float = if (pet == PetType.DIABLILLO)
                    (scene.animationMs.toFloat() / ImpCareMotion.EATING_DURATION_MS).coerceIn(0f, 1f) else p
                amount = if (pet == PetType.DIABLILLO) ImpCareMotion.getFoodAmount(scene.animationMs)
                    else (1f - ((p - .2f) / .65f)).coerceIn(0f, 1f)
                if (iceCream) {
                    val remaining = ((.625f - p) / .4f).coerceIn(0f, 1f)
                    position = CarePoint(mouth.x + size * .20f * remaining, mouth.y + size * .028f)
                    amount = remaining
                } else if (raincoat) {
                    // Keep the grains still through the peck. Both bills leave the ground at 5/8.
                    val beak = point(rainPeck)
                    position = CarePoint(beak.x, ground.y - size * .025f)
                    amount = ((.625f - p) / .34f).coerceIn(0f, 1f)
                } else if (gardener) {
                    val distance = (1f - p / .27f).coerceIn(0f, 1f)
                    amount = ((.32f - p) / .17f).coerceIn(0f, 1f)
                    position = CarePoint(mouth.x + size * .32f * distance, mouth.y + size * (.02f + .1f * distance))
                } else if (ninja) {
                    val reach = 1f - ((p - .25f) / .37f).coerceIn(0f, 1f)
                    amount = reach
                    position = CarePoint(mouth.x - size * .36f * reach, mouth.y + size * .032f * reach)
                } else position = feedingPosition(mouth, body, ground, size, feedingProgress, reduced)
                if (!reduced && profile.feeding == CareFeedingStyle.TONGUE && p in .2f.. .62f) {
                    line(canvas, mouth, position, Color.rgb(238, 144, 164), size * .018f)
                }
                if (profile.feeding == CareFeedingStyle.WEB) line(canvas, body, position, Color.rgb(223, 217, 237), size * .009f)
            }
            CareSceneAction.PLAY -> {
                val beat: CarePlayBeat = CarePlayChoreography.sample(if (reduced) 0f else p, scene.playVariation)
                position = when {
                    iceCream -> CarePoint(target.x + size * ((if (adultIllusion) .23f else .30f) + .04f * beat.travel),
                        target.y - size * (.08f + .06f * beat.lift))
                    ninja && bloop3d != null -> CarePoint(stageCenterX - size * (.42f + .025f * beat.travel), stageGround - size * .15f)
                    ninja -> CarePoint(target.x - size * (.34f + .045f * beat.travel), target.y + size * (.055f - .06f * beat.lift))
                    else -> playingPosition(target, size, beat)
                }
                if (profile.play == CarePlayStyle.FOLLOW) {
                    // The pinwheel's support ends 58/134 of its drawn size below its origin.
                    // Anchor it to the scene, not to Taro's advancing body or changing pose.
                    position = CarePoint(stageCenterX + size * (if (gardener) .43f else .27f), stageGround - size * pinwheelScale * (58f / 134f))
                }
                if (profile.play == CarePlayStyle.WEB) {
                    line(canvas, CarePoint(body.x, actor.top + size * .06f), position, Color.rgb(208, 197, 229), size * .009f)
                }
            }
            CareSceneAction.PET -> {
                val stroke: Float = if (pet == PetType.DIABLILLO) ImpCareMotion.samplePetting(p, reduced).handOffset
                    else if (reduced) 0f else .05f * sin(phase)
                position = if (gardener) CarePoint(target.x + size * (stroke - .065f), target.y - size * .05f)
                    else CarePoint(target.x + size * stroke, target.y - size * .12f)
            }
            CareSceneAction.CLEAN -> position = if (gardener) CarePoint(target.x + size * ((if (reduced) 0f else .043f * sin(phase)) - .042f), target.y)
                else CarePoint(target.x + size * .12f * if (reduced) 1f else sin(phase), target.y)
            CareSceneAction.MEDICINE -> {
                position = if (ninja && bloop3d != null) CarePoint(mouth.x - size * .045f, mouth.y + size * .04f)
                    else if (iceCream) CareSpoonGeometry.originAt(mouth, size * .16f)
                    else if (gardener || raincoat) CareSpoonGeometry.originAt(mouth, size * .20f)
                    else CareSpoonGeometry.originAt(mouth, size * if (ninja) .23f else .30f)
                amount = (1f - p).coerceIn(0f, 1f)
            }
            CareSceneAction.REST -> Unit
        }
        val toolScale: Float = when {
            iceCream && scene.action == CareSceneAction.MEDICINE -> .16f
            iceCream && scene.action == CareSceneAction.PLAY -> .22f
            (gardener || raincoat) && scene.action == CareSceneAction.MEDICINE -> .20f
            (ninja || gardener || iceCream) && scene.action == CareSceneAction.FEED -> .22f
            ninja && scene.action == CareSceneAction.PLAY -> .32f
            ninja && scene.action == CareSceneAction.MEDICINE -> .23f
            scene.action == CareSceneAction.PLAY && profile.play in setOf(CarePlayStyle.PEEK, CarePlayStyle.CLOUD_DRIFT) -> .36f
            scene.action == CareSceneAction.PLAY -> pinwheelScale
            else -> .30f
        }
        // Use the equipped furniture with the suit's contact trajectory. Only the fly is procedural.
        val art = bloop3d
        if (ninja && art != null && scene.action != CareSceneAction.FEED) {
            val radius = size * toolScale * .5f
            val cx = position.x.coerceIn(radius, maxOf(radius, canvas.width - radius))
            val cy = position.y.coerceIn(radius, maxOf(radius, canvas.height - radius))
            val box = RectF(cx - radius, cy - radius, cx + radius, cy + radius)
            val bitmap = previewToolBitmap(art, scene.action)
            if (scene.action == CareSceneAction.PLAY) {
                PetCare3dPreview.drawFitted(canvas, bitmap, box, previewPaint)
            } else {
                // Shared 512px hand, sponge and spoon icons have a wide transparent border.
                val dx = bitmap.width * 3 / 10
                val dy = bitmap.height * 3 / 10
                ninjaToolSource.set(dx, dy, bitmap.width - dx, bitmap.height - dy)
                canvas.save()
                if (scene.action == CareSceneAction.MEDICINE) canvas.rotate(180f, cx, cy)
                canvas.drawBitmap(bitmap, ninjaToolSource, box, previewPaint)
                canvas.restore()
            }
            return
        }
        if (gardener) {
            val radius = size * toolScale * .5f
            position = CarePoint(position.x.coerceIn(radius, maxOf(radius, canvas.width - radius)),
                position.y.coerceIn(radius, maxOf(radius, canvas.height - radius)))
        }
        props.toyRotation = if (scene.action == CareSceneAction.PLAY && scene.hasContact && !reduced)
            (scene.animationMs * .09f) % 360f else 0f
        props.draw(canvas, scene.action, position.x, position.y, size * toolScale, amount, pet)
    }

    private fun feedingPosition(mouth: CarePoint, body: CarePoint, ground: CarePoint, size: Float, p: Float, reduced: Boolean): CarePoint {
        val direction: Float = interactionDirection
        return when (profile.feeding) {
            CareFeedingStyle.HANDS -> {
                // One readable hand-to-mouth gesture; fast chewing must not make the food orbit.
                val lift: Float = if (reduced) .6f else ((p - .12f) / .27f).coerceIn(0f, 1f)
                CarePoint(body.x + (mouth.x - body.x) * lift + size * .06f, body.y + (mouth.y - body.y) * lift)
            }
            CareFeedingStyle.TONGUE -> CarePoint(mouth.x + direction * size * .28f * (1f - ((p - .25f) / .4f).coerceIn(0f, 1f)), mouth.y - size * .04f)
            CareFeedingStyle.ABSORB -> CarePoint(mouth.x + size * .18f * (1f - p), mouth.y + size * .04f)
            CareFeedingStyle.PECK -> CarePoint(mouth.x, ground.y - size * .025f)
            CareFeedingStyle.SWALLOW -> CarePoint(mouth.x + direction * size * .10f * (1f - p), mouth.y + size * .025f)
            CareFeedingStyle.WEB -> CarePoint(mouth.x, mouth.y + size * .2f * (1f - p))
            CareFeedingStyle.NIBBLE -> CarePoint(mouth.x, mouth.y + size * .06f)
        }
    }

    private fun playingPosition(target: CarePoint, size: Float, beat: CarePlayBeat): CarePoint {
        val wave: Float = beat.travel
        val orbit: Float = beat.lift
        // A head turn within a clip does not teleport the object to the opposite side.
        val direction: Float = interactionDirection
        val offset: CarePoint = when (profile.play) {
            // The imp's catching hands are on its right; do not toss through its eyes.
            CarePlayStyle.BALLOON_POP -> CarePoint(.35f, -.35f)
            CarePlayStyle.PAW -> CarePoint(direction * (.30f + .07f * wave), .03f + .05f * orbit)
            CarePlayStyle.FLOAT -> CarePoint(.30f * orbit, -.17f + .23f * wave)
            CarePlayStyle.GLIDE -> CarePoint(.30f + .07f * wave, -.03f + .08f * orbit)
            CarePlayStyle.MAGIC_CHASE -> CarePoint(direction * (.30f + .08f * wave), -.025f - .16f * orbit)
            // Float beside the head; leave room above Michi in the compact care panel.
            CarePlayStyle.CLOUD_DRIFT -> CarePoint(.46f + .04f * wave, -.08f - .07f * orbit)
            CarePlayStyle.BOUNCE -> CarePoint(.2f, -.06f - .17f * abs(wave))
            CarePlayStyle.PADDLE -> CarePoint(.23f + .07f * wave, -.025f)
            CarePlayStyle.PEEK -> CarePoint(direction * (.30f + .045f * wave), .055f - .06f * orbit)
            CarePlayStyle.SNOW_THROW -> CarePoint(.25f, -.12f)
            CarePlayStyle.TWIRL -> CarePoint(.32f + .06f * wave, -.07f + .12f * orbit)
            CarePlayStyle.SLIDE -> CarePoint(.28f + .10f * wave, -.03f)
            CarePlayStyle.FOLLOW -> CarePoint(.27f, -.16f)
            CarePlayStyle.SLITHER -> CarePoint(.23f * wave, -.12f)
            CarePlayStyle.WEB -> CarePoint(.15f * wave, .08f + .08f * orbit)
            CarePlayStyle.FETCH -> CarePoint(.23f, .1f)
        }
        return CarePoint(target.x + size * offset.x, target.y + size * offset.y)
    }

    private fun drawReaction(canvas: Canvas, scene: CareSceneController, anchors: CarePoseAnchors): Unit {
        val size: Float = actor.width()
        val p: Float = scene.progress
        if (scene.action == CareSceneAction.CLEAN || (scene.action == CareSceneAction.PET && profile.touch in
                setOf(CareTouchStyle.SHIMMER, CareTouchStyle.GLOW, CareTouchStyle.FLURRY, CareTouchStyle.SILK))) {
            val center: CarePoint = point(anchors.body)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = size * .008f
            paint.color = if (pet == PetType.MOKI) Color.rgb(134, 207, 149) else Color.rgb(191, 208, 236)
            paint.alpha = (150 * sin(p * PI).toFloat()).toInt().coerceIn(0, 255)
            repeat(4) { i ->
                val angle: Double = i * PI / 2 + p * PI
                val x: Float = center.x + cos(angle).toFloat() * size * .27f
                val y: Float = center.y + sin(angle).toFloat() * size * .22f
                canvas.drawCircle(x, y, size * .016f, paint)
            }
            paint.alpha = 255; paint.style = Paint.Style.FILL
        }
    }

    private fun line(canvas: Canvas, from: CarePoint, to: CarePoint, color: Int, width: Float): Unit {
        paint.color = color; paint.style = Paint.Style.STROKE; paint.strokeWidth = width; paint.strokeCap = Paint.Cap.ROUND
        canvas.drawLine(from.x, from.y, to.x, to.y, paint)
        paint.style = Paint.Style.FILL
    }
}
