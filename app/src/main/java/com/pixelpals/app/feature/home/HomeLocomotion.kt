package com.pixelpals.app.feature.home

import com.pixelpals.app.core.visuals.GingerSheets
import com.pixelpals.app.core.visuals.LumiSheets

import com.pixelpals.app.core.visuals.PetLook

import com.pixelpals.app.core.visuals.BomberoSheets

import com.pixelpals.app.core.visuals.AtlasOutfit
import com.pixelpals.app.core.visuals.BloopWardrobe
import com.pixelpals.app.core.visuals.BloopSheet

import com.pixelpals.app.core.visuals.MotionSheetCache
import com.pixelpals.app.core.visuals.PatitoRain
import com.pixelpals.app.core.visuals.PatitoSheets
import com.pixelpals.app.core.visuals.TaroGardener
import com.pixelpals.app.core.visuals.TaroSheets
import com.pixelpals.app.core.visuals.GardenerArt
import com.pixelpals.app.core.motion.CorgiArtworkScale
import com.pixelpals.app.core.motion.GingerArtworkScale
import android.content.Context
import android.graphics.*
import com.pixelpals.app.core.visuals.CorgiExplorer
import com.pixelpals.app.core.visuals.LumiAstral
import com.pixelpals.app.core.visuals.MokiNinja
import com.pixelpals.app.core.visuals.MokiSheets
import com.pixelpals.app.core.visuals.NinjaArt
import com.pixelpals.app.core.visuals.GingerCoquette
import com.pixelpals.app.core.visuals.ExplorerArt
import com.pixelpals.app.core.visuals.AstralArt
import com.pixelpals.app.core.motion.astralRestIndex
import com.pixelpals.app.core.visuals.CoquetteArt
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.stage.PetStageRegistry
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.motion.FlightGesture
import com.pixelpals.app.core.visuals.FlightFrames
import com.pixelpals.app.core.visuals.FlightGesturePainter
import com.pixelpals.app.core.visuals.PauseGesturePainter
import com.pixelpals.app.core.motion.MOKI_TONGUE_AIM
import com.pixelpals.app.core.motion.CorgiExpression
import com.pixelpals.app.core.visuals.PetStageVisuals
import com.pixelpals.app.core.visuals.PetMotionAtlas
import com.pixelpals.app.core.visuals.LumiOrb
import com.pixelpals.app.core.visuals.BodyLanguage
import com.pixelpals.app.core.motion.BodyMotion
import com.pixelpals.app.core.visuals.CorgiIdle
import com.pixelpals.app.core.visuals.GingerIdle
import com.pixelpals.app.core.visuals.LumiMagicPainter
import com.pixelpals.app.feature.overlay.behavior.PetAtlasSpec
import com.pixelpals.app.feature.overlay.behavior.PetClipSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** A coherent actor bank: idle, gait, turn, play and sleep share the same source artwork and scale. */
class HomeLocomotion private constructor(
    private val pet: PetType,
    frames: List<Pair<Bitmap, Rect>>,
    private val clips: Map<String, PetClipSpec>,
    private val nativeFacesLeft: Boolean,
    private val anchor: android.graphics.PointF? = null,
    private val restArtwork: HomeRestArtwork? = null,
    internal val duckOutfit: PatitoSheets? = null,
    internal val ghostOutfit: BloopWardrobe? = null,
    internal val atlasOutfit: AtlasOutfit? = null,
    internal val outfitSheet: Bitmap? = null,
    private val cellScale: Float? = null,
    private val frameScales: List<Float>? = null,
    private val usesCorgiPostures: Boolean = false,
    private val usesCorgiTurns: Boolean = false,
    private val usesKittenBank: Boolean = false,
    private val usesGingerPostures: Boolean = false,
    private val usesGingerRest: Boolean = false,
    private val usesGingerTurnPack: Boolean = false,
    private val usesTelaGait: Boolean = false,
    private val lumiStage: PetStage? = null,
    internal val explorer: ExplorerArt? = null,
    internal val firefighter: FirefighterArt? = null,
    internal val gardenerTurns: List<Bitmap>? = null,
    internal val gardener: GardenerArt? = null,
    internal val ninja: NinjaArt? = null,
    internal val ninjaHome: List<Bitmap>? = null,
    internal val astral: AstralArt? = null,
    internal val coquette: CoquetteArt? = null,
    private val corgiIdle: CorgiIdle? = null,
    private val boneNose: CorgiBoneNose? = null,
    private val gingerIdle: GingerIdle? = null,
    private val body: BodyLanguage? = null,
    private val frameMirrors: List<Boolean>? = null,
    private val desktopCellScale: Float? = null,
    private val flightScale: Float = 1f,
    referenceBounds: List<Rect>? = null,
    private val mentaBaby: Boolean = false,
) {
    internal val illusionist: Boolean get() = ghostOutfit != null
    internal val sailor: Boolean get() = duckOutfit != null
    internal val identityFrame: Pair<Bitmap, Rect>? = if (firefighter != null || illusionist || outfitSheet != null) frames.first() else null

    internal fun releasePrivateRest() { restArtwork?.releasePrivateImage() }
    internal val illusionSheet: Bitmap? = if (illusionist) frames.first().first else null
    private val sprites: HomeSpriteFrames = HomeSpriteFrames(frames, anchor, cellScale, frameScales, frameMirrors, referenceBounds)
    internal val desktopSizeAdjustment: Float get() = desktopCellScale?.let(sprites::targetSizeAdjustment) ?: 1f
    internal fun clipDurationSeconds(id: String): Float =
        clips[id]?.let { it.frames.size * it.frameDurationMs / 1000f } ?: gingerIdle?.duration(id) ?: 0f
    internal val turnDurationSeconds: Float get() = when {
        usesCorgiTurns -> com.pixelpals.app.core.motion.CorgiTurnMotion.DURATION_SECONDS
        usesGingerTurnPack -> com.pixelpals.app.core.motion.GingerTurnMotion.DURATION_SECONDS
        else -> CompanionMotion.TURN_SECONDS
    }
    internal val turnCommitSeconds: Float get() = when {
        usesCorgiTurns -> com.pixelpals.app.core.motion.CorgiTurnMotion.DURATION_SECONDS
        usesGingerTurnPack -> com.pixelpals.app.core.motion.GingerTurnMotion.COMMIT_SECONDS
        else -> turnDurationSeconds / 2f
    }
    internal val gingerPosturePack: Boolean get() = usesGingerPostures
    internal val gingerRestPack: Boolean get() = usesGingerRest
    internal val canChaseBall: Boolean get() = usesCorgiTurns

    internal fun drawBalancePlay(canvas: Canvas, paint: Paint, target: RectF, motion: CompanionMotion, play: BalancePlay, energy: Int, bond: Int) {
        if (play.time in .15f.. .39f) {
            val distance = (motion.distanceTravelled - play.stepBack).coerceAtLeast(0f)
            sprites.draw(canvas, paint, target, com.pixelpals.app.core.motion.CorgiGait.frameAt(distance, target.width()))
        } else if (body?.prepare(0, play.time - .40f, energy, bond, "followToy", play.attention) == true) {
            drawArticulated(canvas, paint, target, 0)
        } else sprites.draw(canvas, paint, target, 0)
    }

    internal fun drawBallPlay(canvas: Canvas, paint: Paint, target: RectF, play: CorgiBallPlay): Unit {
        val leap = play.leap
        if (leap != null && play.jumping) {
            sprites.cellBounds(target, 0, standingCell)
            leap.draw(canvas, paint, standingCell, play.jumpTime, false)
            return
        }
        val index = play.frame(target.width())
        if (firefighter != null && play.facingLeft) {
            sprites.cellBounds(target, index, standingCell)
            if (firefighter.opposite.drawReverse(canvas, paint, standingCell, index)) return
        }
        sprites.draw(canvas, paint, target, index)
    }

    private val jawPoint = PointF()

    internal fun drawBonePlay(canvas: Canvas, paint: Paint, target: RectF, play: CorgiBonePlay, energy: Int, bond: Int) {
        val pose = play.frame
        val frame = if (!usesCorgiTurns && pose >= 20) 0 else pose
        val jaw = play.jaw(frame)
        jawPoint.set(jaw.x / 256f, jaw.y / 256f)
        val nose = if (play.facingLeft && firefighter != null) firefighter.nose else boneNose
        if (play.facingLeft && firefighter != null && frame != CorgiBonePlay.NOSE) {
            sprites.cellBounds(target, frame, standingCell)
            if (frame == 22) {
                canvas.save()
                canvas.scale(-1f, 1f, target.centerX(), target.centerY())
                sprites.draw(canvas, paint, target, frame)
                canvas.restore()
            } else check(firefighter.opposite.drawReverse(canvas, paint, standingCell, frame))
        } else if (frame == CorgiBonePlay.NOSE && nose != null) {
            sprites.cellBounds(target, frame, standingCell)
            nose.draw(canvas, standingCell, paint, play.headLift)
            nose.mapJaw(jaw, jawPoint)
        } else if (body?.prepare(frame, play.gestureSeconds, energy, bond, play.gesture, play.tug) == true) {
            drawArticulated(canvas, paint, target, frame)
            body.mapPoint(jawPoint.x, jawPoint.y, jawPoint)
        } else sprites.draw(canvas, paint, target, frame)
        sprites.mapPoint(target, frame, jawPoint.x, jawPoint.y, jawPoint)
        val x = if (play.facingLeft) 2f * target.centerX() - jawPoint.x else jawPoint.x
        play.locateMouth(x, jawPoint.y)
    }

    internal fun drawPickup(canvas: Canvas, paint: Paint, target: RectF, pickup: CorgiPickup, energy: Int, bond: Int) {
        val pose = pickup.carry
        val landing: Boolean = pickup.landing > 0f
        val seconds: Float = if (landing) pickup.landing else pose.seconds
        val gesture: String = if (landing) "land" else "carry"
        if (body?.prepare(pose.frame, seconds, energy, bond, gesture, pose.suspension) == true)
            drawArticulated(canvas, paint, target, pose.frame)
        else sprites.draw(canvas, paint, target, pose.frame)
    }

    private val orbPoint = PointF()
    private var orbMirrored = false

    private fun orientFox(canvas: Canvas, target: RectF, frame: Int) {
        orbMirrored = LumiOrb.mirrored(frame)
        if (orbMirrored) canvas.scale(-1f, 1f, target.centerX(), target.bottom)
    }

    /** Read after drawing, including the current atlas frame and articulated tail. */
    internal fun placeStoryStar(out: PointF, actor: RectF, mirrored: Boolean, progress: Float) {
        val x = if (mirrored xor orbMirrored) 2f * actor.centerX() - orbPoint.x else orbPoint.x
        val side = if (x < actor.centerX()) -1f else 1f
        out.set((x + side * (55f + 25f * kotlin.math.sin(progress * 14f))).coerceIn(65f, 935f),
            (orbPoint.y - 78f - 22f * kotlin.math.sin(progress * 9f)).coerceIn(65f, 695f))
    }
    private val sourceOrb: PointF = PointF()
    private val standingCell = RectF()

    internal fun mokiReach(stage: PetStage): MokiReach? {
        if (pet != PetType.MOKI) return null
        val baby = stage == PetStage.BABY
        val size = CompanionRestPreview.HOME_ACTOR_SIZE * PetArtworkScale.speciesSize(pet, stage)
        val target = RectF(0f, 0f, size, size)
        // Front pads in corner_turn, followed by the extended and curled tip. Coordinates
        // use the 192 px cells after the Ninja loader's floor correction on strike frames.
        if (ninja?.contacts != null) {
            val contacts = ninja.contacts
            fun place(frame: Int, x: Float, y: Float): MokiLandmark {
                sprites.mapPoint(target, frame, x, y, jawPoint)
                return MokiLandmark(jawPoint.x - size * .5f, size * .96f - jawPoint.y)
            }
            return MokiReach(
                contacts.pads.mapIndexed { i, p -> place(8 + i, p.x, p.y) },
                place(14, ninja.tip.x, ninja.tip.y),
                place(15, contacts.curled.x, contacts.curled.y),
                place(13, contacts.aimNose, .5f).side - place(14, contacts.strikeNose, .5f).side,
            )
        }
        val landmarks = when {
            ninja != null && baby -> intArrayOf(171,107, 161,77, 149,57, 145,56, 182,113, 160,110)
            ninja != null -> intArrayOf(171,128, 163,90, 150,63, 145,63, 168,119, 165,117)
            baby -> intArrayOf(151,111, 157,81, 148,60, 124,54, 182,121, 160,117)
            else -> intArrayOf(160,109, 160,87, 139,71, 116,65, 168,133, 165,131)
        }
        fun point(frame: Int, index: Int): MokiLandmark {
            sprites.mapPoint(target, frame, landmarks[index] / 192f, landmarks[index + 1] / 192f, jawPoint)
            return MokiLandmark(jawPoint.x - size * .5f, size * .96f - jawPoint.y)
        }
        fun snout(frame: Int, x: Float): Float {
            sprites.mapPoint(target, frame, x / 192f, .5f, jawPoint)
            val side = jawPoint.x - size * .5f
            return if (frame == MOKI_TONGUE_AIM && ninja == null) -side else side
        }
        val nose = if (ninja == null) (if (baby) 17f else 7f) else (if (baby) 156f else 150f)
        val correction = snout(MOKI_TONGUE_AIM, nose) - snout(14, if (baby) 128f else 112f)
        return MokiReach(List(4) { point(8 + it, it * 2) }, point(14, 8), point(15, 10), correction)
    }

    // Tint one silhouette. The two painted camouflage and perch poses have different eyes and mouths.
    private val leafTint by lazy { ColorMatrixColorFilter(floatArrayOf(
        .56f, .90f, -.46f, 0f, 0f,
        .04f, .96f, 0f, 0f, 0f,
        .43f, -.15f, .72f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    )) }

    internal fun drawPinwheelPlay(canvas: Canvas, paint: Paint, target: RectF, play: TaroPinwheelPlay,
                                  effects: RoomContactPainter) {
        val frame = play.frame
        sprites.draw(canvas, paint, target, frame)
        if (play.puff <= 0f || play.puff >= 1f || frame != 16) return
        // The cartographer has a bare head. Each outfit carries its own M16 mouth position.
        when {
            gardener != null -> sprites.mapPoint(target, frame, gardener.puff.x, gardener.puff.y, jawPoint)
            play.baby -> sprites.mapPoint(target, frame, .886f, .725f, jawPoint)
            else -> sprites.mapPoint(target, frame, .876f, .754f, jawPoint)
        }
        // The canvas already faces the wheel. Convert only the room coordinate back to actor space.
        val axle = target.centerX() + play.side * (play.hubX - target.centerX())
        effects.drawPuff(canvas, jawPoint.x, jawPoint.y, axle, play)
    }

    internal fun drawLoom(canvas: Canvas, paint: Paint, target: RectF, play: TelaLoomPlay) {
        val frame: Int = play.frame
        val pivot: Float = if (play.lift > 0f) play.feet - target.height() * .30f else play.feet
        canvas.save()
        canvas.rotate(play.roll, play.x, pivot)
        if (play.spot.direction < 0f) canvas.scale(-1f, 1f, play.x, pivot)
        // The outfit bank preserves its full cells. The tucked legs sit above the walk pivot.
        if (play.seamstress && (frame == 20 || frame == 22)) {
            sprites.cellBounds(target, frame, standingCell)
            val support: Float = if (play.baby) .94f else if (frame == 20) .82f else .79f
            canvas.translate(0f, play.feet - standingCell.top - support * standingCell.height())
        }
        sprites.draw(canvas, paint, target, frame)
        canvas.restore()
    }

    private val coil by lazy { MentaCoil(frames[0], mentaBaby, atlasOutfit) }

    internal fun mentaFit(stage: PetStage): MentaFit? {
        if (pet != PetType.MENTA) return null
        val size = CompanionRestPreview.HOME_ACTOR_SIZE * PetArtworkScale.speciesSize(pet, stage)
        val target = RectF(0f, 0f, size, size)
        sprites.cellBounds(target, 0, standingCell)
        return coil.fit(target, standingCell)
    }

    internal fun drawStone(canvas: Canvas, paint: Paint, target: RectF, play: MentaStonePlay, mirrored: Boolean) {
        canvas.save()
        // The bank has authored left and right slides. Only mirror the whole visit on the right.
        if (mirrored != (play.spot.direction < 0f)) canvas.scale(-1f, 1f, target.centerX(), target.centerY())
        if (play.active) {
            sprites.cellBounds(target, 0, standingCell)
            coil.draw(canvas, standingCell, paint, play)
        } else sprites.draw(canvas, paint, target, play.frame)
        canvas.restore()
    }

    internal fun drawSled(canvas: Canvas, paint: Paint, target: RectF, sled: YukiSledPlay) {
        canvas.save()
        canvas.rotate(sled.lean, target.centerX(), target.bottom - target.height() * .04f)
        sprites.draw(canvas, paint, target, sled.frame)
        canvas.restore()
    }

    private val crankArm by lazy { ImpCrankArm(frames[2], atlasOutfit == AtlasOutfit.ROCKSTAR) }

    private fun impEyes(baby: Boolean) = when {
        atlasOutfit == AtlasOutfit.ROCKSTAR -> if (baby) BABY_ROCK_EYES else ADULT_ROCK_EYES
        baby && outfitSheet != null -> BABY_PIRATE_EYES
        baby -> BABY_IMP_EYES
        outfitSheet != null -> ADULT_PIRATE_EYES
        else -> ADULT_IMP_EYES
    }

    internal fun impReach(stage: PetStage): ImpReach? {
        if (pet != PetType.DIABLILLO) return null
        val baby = stage == PetStage.BABY
        val pirate = outfitSheet != null
        val eyes = impEyes(baby)
        val size = CompanionRestPreview.HOME_ACTOR_SIZE * PetArtworkScale.speciesSize(pet, stage)
        val target = RectF(0f, 0f, size, size)
        sprites.cellBounds(target, 2, standingCell)
        val grip = standingCell.width() / 192f
        val rock = atlasOutfit == AtlasOutfit.ROCKSTAR
        val palmX = if (rock) (if (baby) 165 else 158) else if (baby) 145 else if (pirate) 149 else 155
        val palmY = if (rock) (if (baby) 117 else 101) else if (baby || pirate) 114 else 111
        // The baby bats the star with its raised fist. The adult faces the
        // opposite way in the flame cell, including the cleaned original tips.
        val hit = if (baby) 5 else 8
        sprites.cellBounds(target, hit, standingCell)
        val strike = standingCell.width() / 192f
        val tipX = when {
            rock -> if (baby) 173 else 15
            baby -> if (pirate) 170 else 174
            else -> if (pirate) 18 else 10
        }
        val tipY = if (rock) (if (baby) 94 else 90) else if (baby) 89 else 85
        return ImpReach((palmX - eyes[4]) * grip, (palmY - eyes[5]) * grip,
            kotlin.math.abs(tipX - eyes[2 * hit]) * strike, (tipY - eyes[2 * hit + 1]) * strike, pirate)
    }

    internal fun drawBoxPlay(canvas: Canvas, paint: Paint, target: RectF, play: ImpBoxPlay) {
        val frame = play.frame
        val eyes = impEyes(play.baby)
        sprites.mapPoint(target, frame, eyes[2 * frame] / 192f, eyes[2 * frame + 1] / 192f, jawPoint)
        canvas.save()
        canvas.translate((target.centerX() - jawPoint.x) * play.contact,
            (target.bottom - play.eyeHeight - jawPoint.y) * play.contact)
        canvas.rotate(play.tilt, jawPoint.x, jawPoint.y)
        if (FlightGesture.facesLeft(pet, frame)) canvas.scale(-1f, 1f, jawPoint.x, jawPoint.y)
        if (frame == 2) {
            sprites.cellBounds(target, frame, standingCell)
            crankArm.draw(canvas, standingCell, paint, play.arm)
        } else sprites.draw(canvas, paint, target, frame)
        canvas.restore()
    }

    private val harpArm by lazy { AngelHarpArm(frames[7]) }

    private fun angelEyes(baby: Boolean) = when {
        atlasOutfit == AtlasOutfit.CONDUCTOR -> if (baby) BABY_CONDUCTOR_EYES else ADULT_CONDUCTOR_EYES
        baby -> BABY_ANGEL_EYES
        else -> ADULT_ANGEL_EYES
    }

    internal fun angelReach(stage: PetStage): AngelReach? {
        if (pet != PetType.ANGEL) return null
        val baby = stage == PetStage.BABY
        val size = CompanionRestPreview.HOME_ACTOR_SIZE * PetArtworkScale.speciesSize(pet, stage)
        val messenger = outfitSheet != null
        val eyes = angelEyes(baby)
        val director = atlasOutfit == AtlasOutfit.CONDUCTOR
        val fingerX = if (director) (if (baby) 180f else 182f) else if (baby) 175f else 181f
        val fingerY = if (director) (if (baby) 77f else 69f) else if (baby) 78f else if (messenger) 71f else 69f
        sprites.cellBounds(RectF(0f, 0f, size, size), 7, standingCell)
        return AngelReach((fingerX - eyes[14]) * standingCell.width() / 192f,
            (fingerY - eyes[15]) * standingCell.height() / 192f, messenger)
    }

    internal fun drawHarp(canvas: Canvas, paint: Paint, target: RectF, play: AngelHarpPlay) {
        val eyes = angelEyes(play.baby)
        val frame = play.frame
        sprites.mapPoint(target, frame, eyes[2 * frame] / 192f, eyes[2 * frame + 1] / 192f, jawPoint)
        canvas.save()
        canvas.translate((target.centerX() - jawPoint.x) * play.contact,
            (target.bottom - play.eyeHeight - jawPoint.y) * play.contact)
        canvas.rotate(play.tilt, jawPoint.x, jawPoint.y)
        if (frame == 7) {
            sprites.cellBounds(target, frame, standingCell)
            harpArm.draw(canvas, standingCell, paint, play.baby, play.bend)
        } else sprites.draw(canvas, paint, target, frame)
        canvas.restore()
    }

    internal fun drawLantern(canvas: Canvas, paint: Paint, target: RectF, play: BloopLanternPlay) {
        val eyes = when {
            ghostOutfit?.look == PetLook.ICE_CREAM -> if (play.baby) BABY_ICE_EYES else ADULT_ICE_EYES
            illusionist && play.baby -> BABY_MAGIC_EYES
            illusionist -> ADULT_MAGIC_EYES
            play.baby -> BABY_GHOST_EYES
            else -> ADULT_GHOST_EYES
        }
        val i = play.frame * 2
        sprites.mapPoint(target, play.frame, eyes[i] / 192f, eyes[i + 1] / 192f, jawPoint)
        // Blend from the actual idle camera. In the lamp, a change of expression
        // (even the detached hat) must never recenter the spirit on its new bounds.
        canvas.save()
        canvas.translate((target.centerX() - jawPoint.x) * play.contact,
            (target.bottom - play.eyeHeight - jawPoint.y) * play.contact)
        canvas.rotate(play.tilt, jawPoint.x, jawPoint.y)
        canvas.scale(play.scale, play.scale, jawPoint.x, jawPoint.y)
        sprites.draw(canvas, paint, target, play.frame)
        canvas.restore()
    }

    internal fun drawPond(canvas: Canvas, paint: Paint, target: RectF, pond: PatitoPondPlay) {
        val frame = pond.frame
        if (frame >= 4) {
            sprites.draw(canvas, paint, target, frame)
            return
        }
        // The swim cells include their own wave and feet beneath it. Anchor on the wave.
        val wake = when {
            duckOutfit === PatitoRain -> PatitoRain.waterline(pond.baby, frame)
            sailor && pond.baby -> BABY_SAILOR_WAKE[frame]
            sailor -> ADULT_SAILOR_WAKE[frame]
            pond.baby -> BABY_WAKE[frame]
            else -> ADULT_WAKE[frame]
        }
        sprites.mapPoint(target, frame, .5f, wake, jawPoint)
        canvas.save()
        canvas.translate(0f, target.bottom - target.height() * .04f - jawPoint.y)
        if (!sailor && !pond.baby && frame >= 2) {
            // These two original cells were drawn with a smaller head than the paddling poses.
            canvas.scale(1.13f, 1.13f, jawPoint.x, jawPoint.y)
        }
        sprites.draw(canvas, paint, target, frame)
        canvas.restore()
    }

    internal fun drawTerrarium(canvas: Canvas, paint: Paint, target: RectF, play: MokiTerrariumPlay) {
        val frame = play.frame
        if (play.camouflage > 0f) {
            val alpha = paint.alpha
            val filter = paint.colorFilter
            sprites.draw(canvas, paint, target, frame)
            if (ninja?.look == PetLook.RANGER) {
                // Both poses share the same face and stance. Fade in the leaf markings.
                paint.alpha = (alpha * play.camouflage).toInt()
                sprites.draw(canvas, paint, target, 12)
            } else {
                paint.colorFilter = leafTint
                paint.alpha = (alpha * play.camouflage * .86f).toInt()
                sprites.draw(canvas, paint, target, frame)
            }
            paint.alpha = alpha
            paint.colorFilter = filter
        } else if (frame == 18) {
            // Roll around the tucked body, not the bottom of the transparent cell.
            canvas.save()
            sprites.bounds(target, frame, standingCell)
            canvas.rotate(play.roll, standingCell.centerX(), standingCell.centerY())
            sprites.draw(canvas, paint, target, frame)
            canvas.restore()
        } else sprites.draw(canvas, paint, target, frame)
    }

    internal fun lumiReach(): LumiReach? {
        val stage = lumiStage ?: return null
        val size = CompanionRestPreview.HOME_ACTOR_SIZE * PetArtworkScale.speciesSize(PetType.LUMI, stage)
        val frame = LumiTreePlay.CONTACT_FRAME
        val orb = astral?.orbs?.get(frame) ?: LumiOrb.at(stage, frame)
        val point = PointF()
        sprites.mapPoint(RectF(0f, 0f, size, size), frame, orb.u, orb.v, point)
        return LumiReach(point.x - size * .5f, size - point.y)
    }

    internal fun drawTreePlay(canvas: Canvas, paint: Paint, target: RectF, play: LumiTreePlay, energy: Int, bond: Int) {
        val frame = play.frame
        val articulated = body?.prepare(frame, play.seconds, energy, bond) == true
        // The tree is drawn outside the actor's translated and mirrored canvas.
        fun worldX(x: Float) = if (play.mirrored) 2f * target.centerX() - x else x
        if (astral == null || frame != 14) {
            val orb = astral?.orbs?.get(frame) ?: LumiOrb.at(requireNotNull(lumiStage), frame)
            if (articulated) requireNotNull(body).mapPoint(orb.u, orb.v, sourceOrb)
            else sourceOrb.set(orb.u, orb.v)
            sprites.mapPoint(target, frame, sourceOrb.x, sourceOrb.y, orbPoint)
            play.locateOrb(worldX(orbPoint.x), orbPoint.y - play.lift)
            LumiMagicPainter.drawAura(canvas, target.centerX(), target.centerY(), target.width(), play.seconds,
                if (play.touching) 1f else .53f, false, (orbPoint.x - target.left) / target.width(),
                (orbPoint.y - target.top) / target.height())
        }
        if (frame == 26) {
            // Raised paw in the four native cells, before the breathing/nodding mesh.
            if (astral != null) sourceOrb.set(if (play.baby) .52f else .50f, if (play.baby) .60f else .52f)
            else sourceOrb.set(if (play.baby) .528f else .52f, if (play.baby) .54f else .55f)
            if (articulated) requireNotNull(body).mapPoint(sourceOrb.x, sourceOrb.y, sourceOrb)
            sprites.mapPoint(target, frame, sourceOrb.x, sourceOrb.y, jawPoint)
            play.locatePaw(worldX(jawPoint.x), jawPoint.y - play.lift)
        }
        if (articulated) drawArticulated(canvas, paint, target, frame)
        else sprites.draw(canvas, paint, target, frame)
    }

    internal fun drawEncounter(canvas: Canvas, paint: Paint, target: RectF, motion: CompanionMotion,
                               cue: HabitatEncounter, seconds: Float, bond: Int) {
        canvas.save()
        val pivot = if (pet == PetType.TELA) target.centerY() else target.bottom
        canvas.rotate(cue.tilt, target.centerX(), pivot)
        val frame = cue.frame
        if (frame != null) {
            if (FlightGesture.facesLeft(pet, frame)) canvas.scale(-1f, 1f, target.centerX(), target.centerY())
            sprites.draw(canvas, paint, target, frame)
        } else {
            val clip = requireNotNull(cue.clip)
            draw(canvas, paint, target, motion, false, clip, cue.posePhase * clipDurationSeconds(clip),
                effectSeconds = seconds, bond = bond)
        }
        canvas.restore()
    }

    internal fun drawInstinct(canvas: Canvas, paint: Paint, target: RectF, action: HomeInstinct, webAngle: Float) {
        action.gesture?.let { gesture ->
            sprites.cellBounds(target, gesture.frame, standingCell)
            canvas.save()
            val support = standingCell.top + standingCell.height() * gesture.ground
            canvas.rotate(gesture.tilt, standingCell.centerX(), support)
            val camera = gesture.cameraScale
            if (camera != 1f) {
                canvas.save()
                canvas.scale(camera, camera, standingCell.centerX(), support)
            }
            sprites.draw(canvas, paint, target, gesture.frame)
            if (camera != 1f) canvas.restore()
            canvas.translate(standingCell.centerX(), standingCell.centerY())
            PauseGesturePainter.draw(canvas, gesture, standingCell.width(), webAngle)
            canvas.restore()
            return
        }
        action.flight?.let { return drawFlight(canvas, paint, target, it) }
        if (action.expression?.facesLeft == true) {
            canvas.save()
            canvas.scale(-1f, 1f, target.centerX(), target.centerY())
            sprites.draw(canvas, paint, target, requireNotNull(action.frame))
            canvas.restore()
            return
        }
        sprites.draw(canvas, paint, target, requireNotNull(action.frame))
        val hunt = action.hunt ?: return
        val insect = action.insect ?: return
        sprites.cellBounds(target, 14, standingCell)
        insect.draw(canvas, hunt, standingCell.left + standingCell.width() * (ninja?.tip?.x ?: insect.tipU),
            standingCell.top + standingCell.height() * (ninja?.tip?.y ?: insect.tipV), standingCell.width(),
            ninja?.let { standingCell.left + standingCell.width() * it.approach }
                ?: (target.centerX() + target.width() * .43f))
    }

    internal fun drawFlight(canvas: Canvas, paint: Paint, target: RectF, action: FlightGesture): Unit {
        sprites.cellBounds(target, action.frame, standingCell)
        val size: Float = standingCell.width() * flightScale
        val alpha: Int = paint.alpha
        canvas.save()
        canvas.translate(action.x * size, -action.lift * size)
        canvas.rotate(action.tilt, target.centerX(), standingCell.centerY())
        if (action.facesLeft) canvas.scale(-1f, 1f, target.centerX(), target.centerY())
        paint.alpha = (alpha * action.alpha).toInt()
        sprites.draw(canvas, paint, target, action.frame)
        paint.alpha = alpha
        canvas.translate(standingCell.centerX(), standingCell.centerY())
        FlightGesturePainter.draw(canvas, action, size, illusionist)
        canvas.restore()
    }

    private fun drawArticulated(canvas: Canvas, paint: Paint, target: RectF, frame: Int): Unit {
        sprites.cellBounds(target, frame, standingCell)
        requireNotNull(body).draw(canvas, standingCell, paint)
    }

    internal fun drawNeed(canvas: Canvas, paint: Paint, target: RectF, signal: CompanionSignals,
                          energy: Int, bond: Int, light: Float): Unit {
        val frame: Int = signal.frame
        val articulated: Boolean = body?.prepare(frame, signal.jointTime, energy, bond, signal.gesture) == true
        canvas.save()
        if (nativeFacesLeft) canvas.scale(-1f, 1f, target.centerX(), target.bottom)
        val glow: Float = LumiMagicPainter.intensity(.65f, energy, bond, false) * signal.light * light
        if (lumiStage != null) {
            orientFox(canvas, target, frame)
            val orb = astral?.orbs?.get(frame) ?: LumiOrb.at(lumiStage, frame)
            if (articulated) requireNotNull(body).mapPoint(orb.u, orb.v, sourceOrb)
            else sourceOrb.set(orb.u, orb.v)
            sprites.mapPoint(target, frame, sourceOrb.x, sourceOrb.y, orbPoint)
            sourceOrb.set((orbPoint.x - target.left) / target.width(), (orbPoint.y - target.top) / target.height())
            LumiMagicPainter.drawAura(canvas, target.centerX(), target.centerY(), target.width(), signal.seconds,
                glow, false, sourceOrb.x, sourceOrb.y)
        }
        if (gingerIdle != null && signal.gingerYawn) {
            sprites.bounds(target, frame, standingCell)
            gingerIdle.drawGesture(canvas, paint, standingCell, "yawn", signal.poseTime - .4f) {
                sprites.draw(canvas, paint, target, frame)
            }
        } else if (articulated) drawArticulated(canvas, paint, target, frame)
        else sprites.draw(canvas, paint, target, frame)
        if (lumiStage != null) LumiMagicPainter.drawMotes(canvas, target.centerX(), target.centerY(),
            target.width(), signal.seconds, glow, false, sourceOrb.x, sourceOrb.y, 0f)
        canvas.restore()
    }

    fun draw(canvas: Canvas, paint: Paint, target: RectF, motion: CompanionMotion, reduced: Boolean, poseClip: String? = null, poseSeconds: Float = 0f, restStartsSeated: Boolean = false, effectSeconds: Float? = null, bond: Int = 0, light: Float = 1f, farewell: Float? = null): Unit {
        val planted: Boolean = !reduced && !motion.context.isUnwell && motion.context.energy > 25 &&
            !motion.isTurning && !motion.isApproaching &&
            (motion.activity == CompanionActivity.OBSERVE || motion.activity == CompanionActivity.GREET)
        if (ninja != null && planted && poseClip == null && motion.activity == CompanionActivity.OBSERVE) {
            val camo = clips.getValue("camouflage")
            val elapsed = (motion.elapsed % 12f - 1.8f) * 1000f
            if (elapsed >= 0f && elapsed < camo.frameDurationMs * camo.frames.size) {
                sprites.draw(canvas, paint, target, camo.frames[(elapsed / camo.frameDurationMs).toInt()])
                return
            }
        }
        if (planted && gingerIdle != null && motion.gingerIsSeated && motion.gingerPostureTransition == null &&
            motion.gingerPostureEndpoint == null && GingerIdle.usesBodyMotion(poseClip)) {
            val frame: Int = if (poseClip == "curious" && poseSeconds in .19f..<.76f) 16 else 0
            val elapsed: Float = if (poseClip == null) motion.elapsed else poseSeconds
            if (body?.prepare(frame, elapsed, motion.context.energy, bond, poseClip) == true) {
                canvas.save()
                canvas.scale(-1f, 1f, target.centerX(), target.bottom)
                drawArticulated(canvas, paint, target, frame)
                canvas.restore()
                return
            }
        }
        if (gingerIdle != null && poseClip != null && gingerIdle.duration(poseClip) > 0f) {
            if (reduced) {
                drawGingerState(canvas, paint, target, motion, true, restStartsSeated)
                return
            }
            sprites.bounds(target, 0, standingCell)
            canvas.save()
            canvas.scale(-1f, 1f, target.centerX(), target.bottom)
            gingerIdle.drawGesture(canvas, paint, standingCell, poseClip, poseSeconds) {
                sprites.draw(canvas, paint, target, 0)
            }
            canvas.restore()
            return
        }
        if (usesGingerPostures && poseClip == null && drawGingerState(canvas, paint, target, motion, reduced, restStartsSeated)) return
        if (poseClip == null && restArtwork != null && (motion.activity == CompanionActivity.REST || motion.activity == CompanionActivity.WAKE)) {
            if (usesCorgiPostures) {
                drawCorgiRest(canvas, paint, target, motion, reduced, restStartsSeated)
                return
            }
            restArtwork.draw(canvas, paint, target, motion.elapsed, motion.activity == CompanionActivity.WAKE,
                reduced, motion.restElapsedBeforeWake)
            return
        }
        val name: String = when {
            poseClip != null -> poseClip
            reduced -> if (motion.activity == CompanionActivity.REST) "sleep" else "idle"
            motion.isTurning && motion.speed <= .1f -> "turn"
            motion.isPreparing -> "idle"
            usesCorgiTurns && motion.isApproaching && motion.speed <= .1f -> "idle"
            motion.isApproaching -> "walk"
            motion.activity == CompanionActivity.WAKE -> "wake"
            motion.activity == CompanionActivity.REST -> "sleep"
            motion.activity == CompanionActivity.PLAY -> "play"
            else -> "idle"
        }
        val clip: PetClipSpec = clips[name] ?: requireNotNull(clips["idle"])
        val phase: Long = when {
            poseClip != null -> (poseSeconds * 1000f).toLong()
            reduced -> if (name == "sleep") clip.frames.lastIndex * clip.frameDurationMs.toLong() else 0L
            name == "wake" -> (motion.elapsed / CompanionMotion.WAKE_SECONDS * clip.frames.size * clip.frameDurationMs).toLong()
            name == "turn" -> (motion.turnElapsed / motion.turnDurationSeconds * clip.frames.size * clip.frameDurationMs).toLong()
            else -> (motion.elapsed * 1000).toLong()
        }
        val timedFox: Boolean = lumiStage != null && clip.frames.size == 4 && clip.frameDurationMs == 900 && !reduced
        val index: Int = if (astral != null && name == "sleep") {
            astralRestIndex(phase)
        } else if (timedFox && name == "idle") {
            BodyMotion.lumiIdleFrame(if (poseClip == null) motion.elapsed else poseSeconds)
        } else if (timedFox && (name == "front_social" || name == "meal_glow")) {
            BodyMotion.lumiGreetingFrame(poseSeconds)
        } else if (name == "walk" && !reduced && !HomeGait.forPet(pet).isFloating &&
            (poseClip == null || pet == PetType.CORGI)) {
            // Corgi's explicit walk also uses the current foot contact during handoff.
            val cycle = HomeGait.cycles(pet, motion.distanceTravelled, target.width()) % 1f
            (cycle * clip.frames.size).toInt().coerceAtMost(clip.frames.lastIndex)
        } else (phase / clip.frameDurationMs).toInt().let { if (clip.loop) it % clip.frames.size else it.coerceAtMost(clip.frames.lastIndex) }
        canvas.save()
        if (nativeFacesLeft || (usesTelaGait && name == "walk")) canvas.scale(-1f, 1f, target.centerX(), target.bottom)
        if (gardener != null && name == "turn" && index >= 4) canvas.scale(-1f, 1f, target.centerX(), target.bottom)
        if (ninja != null && name == "turn" && index >= 3) canvas.scale(-1f, 1f, target.centerX(), target.bottom)
        if (usesCorgiTurns && name == "turn") {
            val pose = com.pixelpals.app.core.motion.CorgiTurnMotion.poseAt(if (poseClip != null) poseSeconds else motion.turnElapsed)
            if (pose.mirrored) canvas.scale(-1f, 1f, target.centerX(), target.bottom)
            if (firefighter != null && (motion.turnFromFacingLeft xor pose.mirrored) && pose.frame != 22) {
                sprites.cellBounds(target, pose.frame, standingCell)
                if (!firefighter.opposite.drawReverse(canvas, paint, standingCell, pose.frame))
                    sprites.draw(canvas, paint, target, pose.frame)
            } else sprites.draw(canvas, paint, target, pose.frame)
        } else {
            val frame: Int = if (name == "wake" && poseClip == null && !reduced)
                wakeFrame(motion, clip, index) else clip.frames[index]
            if (firefighter != null && motion.isFacingLeft) {
                sprites.cellBounds(target, frame, standingCell)
                if (firefighter.opposite.drawReverse(canvas, paint, standingCell, frame)) {
                    canvas.restore()
                    return
                }
            }
            if (usesKittenBank && frame >= 4) clipKittenPadding(canvas, target, frame)
            if (lumiStage != null) orientFox(canvas, target, frame)
            if (lumiStage != null && effectSeconds != null && (astral == null || frame != 14)) {
                val orb = astral?.orbs?.get(frame) ?: LumiOrb.at(lumiStage, frame)
                val expressive: Boolean = planted && (name == "idle" || name == "front_social" || name == "meal_glow") &&
                    body?.prepare(frame, if (poseClip == null) motion.elapsed else poseSeconds, motion.context.energy, bond) == true
                if (expressive) requireNotNull(body).mapPoint(orb.u, orb.v, sourceOrb)
                else sourceOrb.set(orb.u, orb.v)
                sprites.mapPoint(target, frame, sourceOrb.x, sourceOrb.y, orbPoint)
                val u: Float = (orbPoint.x - target.left) / target.width()
                val v: Float = (orbPoint.y - target.top) / target.height()
                val casting = name == "magic" || name == "play"
                val intensity = LumiMagicPainter.intensity(when {
                    casting -> 1f
                    name == "sleep" || name == "wake" -> .25f
                    else -> .65f
                }, motion.context.energy, bond, motion.context.isUnwell) * light * CompanionRitual.farewellLight(farewell)
                val duration = clip.frameDurationMs * clip.frames.size
                val progress = if (casting) (phase % duration).toFloat() / duration else 0f
                LumiMagicPainter.drawAura(canvas, target.centerX(), target.centerY(), target.width(), effectSeconds, intensity, reduced, u, v)
                if (expressive) drawArticulated(canvas, paint, target, frame)
                else sprites.draw(canvas, paint, target, frame)
                LumiMagicPainter.drawMotes(canvas, target.centerX(), target.centerY(), target.width(), effectSeconds, intensity, reduced, u, v, progress)
                if (farewell != null && !reduced) LumiMagicPainter.drawFarewell(canvas, orbPoint.x, orbPoint.y,
                    target.width(), farewell)
                if (!reduced && name == "front_social" && intensity > .25f) {
                    LumiMagicPainter.drawAffection(canvas, target.centerX() + .29f * target.width(),
                        target.centerY() - .21f * target.height(), target.width(), phase.toFloat() / duration)
                } else if (!reduced && (name == "meal_glow" || name == "spark") && intensity > .25f) {
                    LumiMagicPainter.drawMealGlow(canvas, orbPoint.x, orbPoint.y, target.width(), phase.toFloat() / duration)
                }
            } else if (corgiIdle != null && effectSeconds != null && planted &&
                (name == "idle" || name == "LOOK" || name == "INVITE" || name == "wag")) {
                val bow: Boolean = name == "INVITE" && index in 1..5
                val elapsed: Float = when {
                    name == "wag" -> poseSeconds
                    name == "idle" -> motion.elapsed
                    frame == 22 -> poseSeconds - if (name == "LOOK") .3f else 1f
                    bow -> poseSeconds - .1f
                    name == "INVITE" && poseSeconds < .1f -> poseSeconds * 1.8f
                    else -> 0f
                }
                if (body?.prepare(frame, elapsed, motion.context.energy, bond,
                        when {
                            name == "wag" -> "wag"
                            bow -> "bow"
                            name == "INVITE" && poseSeconds < .1f -> "launch"
                            else -> null
                        }) == true) {
                    drawArticulated(canvas, paint, target, frame)
                } else if (frame == 0 && name == "idle") {
                    sprites.bounds(target, frame, standingCell)
                    corgiIdle.draw(canvas, standingCell, motion.elapsed) { sprites.draw(canvas, paint, target, frame) }
                } else sprites.draw(canvas, paint, target, frame)
            } else sprites.draw(canvas, paint, target, frame)
        }
        canvas.restore()
    }

    private val reverseWake = clips["sleep"]?.frames?.asReversed() == clips["wake"]?.frames

    // A generated reverse clip must never show a deeper sleep pose than the one reached.
    // Keep independently authored wake clips on their own timeline.
    private fun wakeFrame(motion: CompanionMotion, wake: PetClipSpec, index: Int): Int {
        val sleep: PetClipSpec = clips["sleep"] ?: return wake.frames[index]
        if (!reverseWake) return wake.frames[index]
        val reached: Int = if (astral != null) astralRestIndex((motion.restElapsedBeforeWake * 1000f).toLong())
        else (motion.restElapsedBeforeWake * 1000f / sleep.frameDurationMs)
            .toInt().coerceIn(0, sleep.frames.lastIndex)
        val step: Int = (motion.elapsed / CompanionMotion.WAKE_SECONDS * (reached + 1)).toInt()
        return sleep.frames[(reached - step).coerceAtLeast(0)]
    }

    internal fun restElapsedForFrame(frame: Int, startsSeated: Boolean): Float? {
        val frames: List<Int> = if (usesGingerRest) {
            val rest = com.pixelpals.app.core.motion.GingerRestMotion
            if (startsSeated) rest.seatedRestFrames else rest.restFrames
        } else if (usesTelaGait) com.pixelpals.app.core.motion.TelaRestPose.restFrames else return null
        val index: Int = frames.indexOf(frame)
        if (index < 0) return null
        return index * if (usesGingerRest) com.pixelpals.app.core.motion.GingerRestMotion.STEP_SECONDS
            else com.pixelpals.app.core.motion.TelaRestPose.STEP_SECONDS
    }

    /** Optional banks shared with native desktop behavior retain their current pose. */
    internal fun restFrameForHandoff(motion: CompanionMotion, reduced: Boolean, startsSeated: Boolean = false): Int? {
        if (usesGingerRest) {
            val rest = com.pixelpals.app.core.motion.GingerRestMotion
            val seated: Boolean = if (motion.gingerPosturesEnabled) motion.gingerRestStartsSeated else startsSeated
            return when (motion.activity) {
                CompanionActivity.REST -> if (reduced) 21 else rest.restFrame(motion.elapsed, seated)
                CompanionActivity.WAKE -> if (reduced) 18 else rest.wakeFrame(motion.elapsed,
                    rest.restFrame(motion.restElapsedBeforeWake, seated))
                else -> null
            }
        }
        val sleep: PetClipSpec = clips["sleep"] ?: return null
        if (!usesTelaGait || sleep.frames != com.pixelpals.app.core.motion.TelaRestPose.restFrames) return null
        if (motion.activity == CompanionActivity.REST) return sleep.frames[if (reduced) sleep.frames.lastIndex
            else (motion.elapsed * 1000f / sleep.frameDurationMs).toInt().coerceIn(0, sleep.frames.lastIndex)]
        if (motion.activity != CompanionActivity.WAKE) return null
        if (reduced) return null
        return wakeFrame(motion, requireNotNull(clips["wake"]), 0)
    }

    private fun drawGingerState(canvas: Canvas, paint: Paint, target: RectF,
        motion: CompanionMotion, reduced: Boolean, restStartsSeated: Boolean): Boolean {
        val timeline = com.pixelpals.app.core.motion.GingerPostureMotion
        if (usesGingerTurnPack && !reduced && motion.activity != CompanionActivity.REST &&
            motion.activity != CompanionActivity.WAKE && motion.isTurning && motion.speed <= .1f) {
            val pose = com.pixelpals.app.core.motion.GingerTurnMotion.poseAt(motion.turnElapsed)
            // Keep the front-facing bow on one side through the direction change.
            val mirrored = if (coquette != null && pose.frame == 23) !motion.turnFromFacingLeft else pose.mirrored
            drawGingerFrame(canvas, paint, target, pose.frame, mirrored)
            return true
        }
        if (usesGingerRest) restFrameForHandoff(motion, reduced, restStartsSeated)?.let { frame ->
            drawGingerFrame(canvas, paint, target, frame)
            return true
        }
        val frame: Int? = when {
            reduced -> when (motion.activity) {
                CompanionActivity.REST -> 2
                CompanionActivity.WAKE -> 18
                else -> 0
            }
            motion.activity == CompanionActivity.WAKE -> {
                val unfold = CompanionMotion.WAKE_SECONDS - timeline.DURATION_SECONDS
                val seated = if (motion.gingerPosturesEnabled) motion.gingerRestStartsSeated else restStartsSeated
                if (!seated && motion.restElapsedBeforeWake < timeline.DURATION_SECONDS)
                    timeline.poseAt(com.pixelpals.app.core.motion.GingerPostureMotion.Transition.SIT_DOWN,
                        motion.restElapsedBeforeWake - motion.elapsed).frame
                else if (motion.elapsed < unfold) when {
                    motion.elapsed < unfold / 3f -> 2
                    motion.elapsed < unfold * 2f / 3f -> 3
                    else -> 0
                } else timeline.poseAt(com.pixelpals.app.core.motion.GingerPostureMotion.Transition.STAND_UP,
                    motion.elapsed - unfold).frame
            }
            motion.gingerPostureTransition != null -> timeline.poseAt(
                requireNotNull(motion.gingerPostureTransition), motion.gingerPostureElapsed).frame
            motion.gingerPostureEndpoint != null -> motion.gingerPostureEndpoint
            motion.activity == CompanionActivity.REST -> {
                // ScheduledPetSleep has a plain motion clock. Its entry pose is
                // supplied explicitly; autonomous home motion tracks it itself.
                if (!motion.gingerPosturesEnabled && !restStartsSeated && motion.elapsed < timeline.DURATION_SECONDS)
                    timeline.poseAt(com.pixelpals.app.core.motion.GingerPostureMotion.Transition.SIT_DOWN, motion.elapsed).frame
                else 2
            }
            (motion.isTurning || motion.isApproaching) && motion.speed <= .1f -> 18
            motion.activity == CompanionActivity.OBSERVE || motion.activity == CompanionActivity.GREET ->
                if (motion.gingerIsSeated) 0 else 18
            else -> null
        }
        if (frame == null) return false
        drawGingerFrame(canvas, paint, target, frame)
        return true
    }

    private fun clipKittenPadding(canvas: Canvas, target: RectF, frame: Int) {
        sprites.cellBounds(target, frame, standingCell)
        GingerIdle.clipKittenPadding(canvas, standingCell)
    }

    private fun drawGingerFrame(canvas: Canvas, paint: Paint, target: RectF, frame: Int, relativeMirror: Boolean = false) {
        canvas.save()
        if (nativeFacesLeft) canvas.scale(-1f, 1f, target.centerX(), target.bottom)
        if (relativeMirror) canvas.scale(-1f, 1f, target.centerX(), target.bottom)
        if (usesKittenBank && frame >= 4) clipKittenPadding(canvas, target, frame)
        sprites.draw(canvas, paint, target, frame)
        canvas.restore()
    }

    private fun drawCorgiRest(canvas: Canvas, paint: Paint, target: RectF, motion: CompanionMotion, reduced: Boolean, startsSeated: Boolean) {
        val waking = motion.activity == CompanionActivity.WAKE
        val transition = com.pixelpals.app.core.motion.CorgiPostureMotion
        val seconds = motion.elapsed
        if (reduced) {
            if (waking) sprites.draw(canvas, paint, target, 0)
            else requireNotNull(restArtwork).draw(canvas, paint, target, seconds, false, true)
        } else if (waking) {
            // Within the shared wake duration, unfold first, then put weight on
            // the forepaws and raise the hips before any walking can resume.
            val unfoldSeconds = CompanionMotion.WAKE_SECONDS - transition.DURATION_SECONDS
            val seatedAt: Float = if (startsSeated) 0f else transition.DURATION_SECONDS
            if (motion.restElapsedBeforeWake < seatedAt) {
                val pose = transition.poseAt(com.pixelpals.app.core.motion.CorgiPostureMotion.Transition.SIT_DOWN,
                    motion.restElapsedBeforeWake - seconds)
                sprites.draw(canvas, paint, target, pose.frame)
            } else if (seconds < unfoldSeconds) {
                requireNotNull(restArtwork).draw(canvas, paint, target, seconds / unfoldSeconds * 1.6f,
                    true, false, motion.restElapsedBeforeWake - seatedAt)
            } else {
                sprites.draw(canvas, paint, target, transition.poseAt(
                    com.pixelpals.app.core.motion.CorgiPostureMotion.Transition.STAND_UP, seconds - unfoldSeconds).frame)
            }
        } else if (!startsSeated && seconds < transition.DURATION_SECONDS) {
            sprites.draw(canvas, paint, target, transition.poseAt(
                com.pixelpals.app.core.motion.CorgiPostureMotion.Transition.SIT_DOWN, seconds).frame)
        } else {
            requireNotNull(restArtwork).draw(canvas, paint, target,
                seconds - if (startsSeated) 0f else transition.DURATION_SECONDS, false, false)
        }
    }
    fun toyResponse(elapsed: Float): Float {
        val clip: PetClipSpec = clips["play"] ?: return 0f
        val duration: Float = clip.frames.size * clip.frameDurationMs / 1000f
        val contact: Float = minOf(2, clip.frames.lastIndex) * clip.frameDurationMs / 1000f
        val phase: Float = elapsed % duration
        if (phase < contact) return 0f
        val response: Float = ((phase - contact) / (duration - contact)).coerceIn(0f, 1f)
        return kotlin.math.sin(response * Math.PI.toFloat()).coerceAtLeast(0f)
    }
    companion object {
        // All impact positions use the same normalized 192-unit camera.
        private val BABY_ROCK_EYES = intArrayOf(97,73, 97,73, 130,70, 130,70, 144,60,
            147,65, 124,60, 67,70, 68,70, 69,72)
        private val ADULT_ROCK_EYES = intArrayOf(96,56, 96,56, 120,53, 120,53, 140,56,
            138,57, 125,54, 68,59, 69,59, 70,60)
        private val BABY_IMP_EYES = intArrayOf(96,69, 97,69, 129,67, 136,67, 138,67,
            142,65, 108,64, 62,62, 70,63, 62,64)
        private val BABY_PIRATE_EYES = intArrayOf(99,68, 99,67, 125,65, 133,65, 139,65,
            139,67, 110,65, 61,63, 69,64, 61,65)
        private val ADULT_IMP_EYES = intArrayOf(90,64, 96,64, 146,62, 154,63, 146,63,
            143,63, 131,62, 62,60, 68,62, 62,60)
        private val ADULT_PIRATE_EYES = intArrayOf(88,64, 95,69, 141,69, 155,70, 146,69,
            140,66, 125,65, 60,64, 68,66, 60,65)
        // Midpoints of the eyes in the Angel flight cells, in the same 192-unit space as the arm.
        private val BABY_CONDUCTOR_EYES = intArrayOf(97,69, 97,70, 97,68, 98,75, 133,70, 139,71, 124,76, 133,71,
            97,67, 104,67, 97,67, 98,71, 98,68)
        private val ADULT_CONDUCTOR_EYES = intArrayOf(96,59, 96,59, 96,59, 100,67, 132,62, 141,63, 120,73, 138,64,
            96,59, 102,59, 96,59, 98,63, 97,59)
        private val BABY_ANGEL_EYES = intArrayOf(98,64, 98,64, 96,64, 96,64, 125,65, 135,68, 96,64, 132,69,
            97,62, 105,62, 98,63, 99,68, 99,64)
        private val ADULT_ANGEL_EYES = intArrayOf(98,58, 100,57, 96,58, 96,58, 134,64, 145,63, 96,58, 139,63,
            97,62, 106,59, 100,59, 99,63, 101,59)
        // Eye midpoints in 192-unit source cells, poses float through poof.
        private val BABY_GHOST_EYES = intArrayOf(96,81, 103,81, 96,70, 99,77, 94,94, 107,87, 87,80)
        private val ADULT_GHOST_EYES = intArrayOf(96,62, 104,63, 95,58, 103,61)
        // Eye midpoints measured on the encoded Heladero atlas, in lantern camera units.
        private val BABY_ICE_EYES = intArrayOf(98,82, 104,81, 95,77, 104,85, 93,85, 99,79, 99,73)
        private val ADULT_ICE_EYES = intArrayOf(101,63, 95,59, 96,60, 95,62, 92,68, 94,60, 92,57)
        private val BABY_MAGIC_EYES = intArrayOf(96,81, 107,80, 99,76, 101,77, 92,86, 106,80, 104,81)
        private val ADULT_MAGIC_EYES = intArrayOf(104,60, 110,62, 105,57, 110,61, 99,65, 110,62, 106,63)
        private val BABY_WAKE = floatArrayOf(.754f, .770f, .844f, .816f)
        private val ADULT_WAKE = floatArrayOf(.727f, .750f, .824f, .789f)
        private val BABY_SAILOR_WAKE = floatArrayOf(.807f, .760f, .786f, .740f)
        private val ADULT_SAILOR_WAKE = floatArrayOf(.768f, .768f, .772f, .786f)
        /** Decode with the same matte as Home. Retain only the cells used in the dialog. */
        private fun originalPreview(context: Context, pet: PetType, stage: PetStage, frames: List<Int>): List<Bitmap> {
            val folder = PetStageVisuals.assetFolder(pet, stage)
            val file = when {
                pet == PetType.TARO -> "taro_motion_v2.json"
                pet == PetType.MOKI -> "moki_sheet_v1.json"
                pet == PetType.LUMI -> "lumi_motion_v2.json"
                stage == PetStage.BABY -> "ginger_motion_v2.json"
                else -> "ginger_turn_v2.json"
            }
            val spec = context.assets.open("$folder/$file").bufferedReader().use {
                PetAtlasSpec.fromJson(JSONObject(it.readText()))
            }
            val path = PetStageVisuals.stageAssetPath(pet, stage, spec.atlasPath)
            val atlas = requireNotNull(PetMotionAtlas.decode(context.assets, path, sample = 2))
            try {
                val side = atlas.width / spec.columns
                require(atlas.height == side * spec.rows)
                return frames.filter { it < spec.frameCount }.map { frame ->
                    Bitmap.createBitmap(atlas, frame % spec.columns * side, frame / spec.columns * side, side, side)
                }
            } finally {
                atlas.recycle()
            }
        }

        /** The shop only needs the motion sheet. Keep the same fixed camera as the home actor. */
        internal suspend fun fittingFrames(context: Context, look: PetLook, stage: PetStage, dressed: Boolean): HomeSpriteFrames? =
            withContext(Dispatchers.IO) {
                val pet = look.pet
                if (pet == PetType.TARO) {
                    val frames = TaroGardener.previewFrames
                    // The last two slots are G2/G4 in the suit and the outgoing turn in the original.
                    val poses = if (dressed) TaroSheets.forLook(look).preview(context.assets, stage) ?: return@withContext null
                        else originalPreview(context, pet, stage, frames + listOf(14, 15))
                    require(poses.size == frames.size + 2)
                    val cells = poses.map { it to Rect(0, 0, it.width, it.height) }
                    val scale = .86f
                    if (!dressed) return@withContext HomeSpriteFrames(cells, cellScale = scale)
                    return@withContext HomeSpriteFrames(cells,
                        PointF(GardenerArt.SIDE / 2f, GardenerArt.FLOOR.toFloat()), scale,
                        referenceBounds = cells.map { it.second })
                }
                if (pet == PetType.MOKI) {
                    val poses = if (dressed) MokiSheets.forLook(look).preview(context.assets, stage) ?: return@withContext null
                        else originalPreview(context, pet, stage, MokiNinja.previewFrames)
                    val side = NinjaArt.SIDE
                    require(poses.size == MokiNinja.previewFrames.size + (if (dressed) 3 else 0))
                    val cells = poses.map { it to Rect(0, 0, side, side) }
                    // Only the suit has a baked-in floor. Original cells have varying padding,
                    // so align their visible feet as in Home, at the same zoom as the suit.
                    if (!dressed) return@withContext HomeSpriteFrames(cells, cellScale = .9f,
                        frameMirrors = MokiNinja.previewFrames.map { it == MOKI_TONGUE_AIM })
                    val tip = MokiSheets.forLook(look).tip(context.assets, stage) ?: return@withContext null
                    return@withContext HomeSpriteFrames(cells, PointF(side / 2f, NinjaArt.FLOOR.toFloat()), .9f,
                        referenceBounds = cells.map { it.second }, mokiTip = tip)
                }
                if (pet == PetType.GINGER) {
                    val poses = if (dressed) GingerSheets.forLook(look).preview(context.assets, stage) ?: return@withContext null
                        else originalPreview(context, pet, stage, GingerCoquette.previewFrames)
                    val side = poses.first().width
                    return@withContext HomeSpriteFrames(poses.map { it to Rect(0, 0, side, side) },
                        PointF(side / 2f, side * GingerArtworkScale.GROUND), GingerArtworkScale.CELL,
                        List(poses.size) { GingerArtworkScale.frame(0) },
                        referenceBounds = List(poses.size) { Rect(0, 0, side, side) })
                }
                if (pet == PetType.LUMI) {
                    val poses = if (dressed) LumiSheets.forLook(look).preview(context.assets, stage) ?: return@withContext null
                        else originalPreview(context, pet, stage, LumiAstral.previewFrames)
                    require(poses.size == LumiAstral.previewFrames.size)
                    val orbs = if (dressed) LumiSheets.forLook(look).magicOrbs(context.assets, stage) ?: return@withContext null
                        else (36..39).map { LumiOrb.at(stage, it) }
                    val side = poses.first().width
                    return@withContext HomeSpriteFrames(poses.map { it to Rect(0, 0, side, side) },
                        PointF(side / 2f, side * 368f / 384f), cellScale = .87f,
                        referenceBounds = List(poses.size) { Rect(0, 0, side, side) }, magicOrbs = orbs)
                }
                require(pet == PetType.CORGI)
                val poses = if (look == PetLook.FIREFIGHTER && dressed) BomberoSheets.preview(context.assets, stage)
                    else CorgiExplorer.preview(context.assets, stage, dressed) ?: return@withContext null
                val cells = poses.map { it to Rect(0, 0, it.width, it.height) }
                val side = poses.first().width
                HomeSpriteFrames(cells, PointF(side / 2f, side * CorgiArtworkScale.ORIGINAL_GROUND),
                    CorgiArtworkScale.ORIGINAL_CELL, poses.indices.map {
                        CorgiArtworkScale.originalFrame(CorgiExplorer.previewFrames.getOrNull(it) ?: 0)
                    },
                    referenceBounds = cells.map { it.second })
            }

        private fun corgiCells(bitmap: Bitmap, spec: PetAtlasSpec, poses: List<Bitmap>?): List<Pair<Bitmap, Rect>> {
            if (poses != null) {
                require(poses.size == spec.frameCount)
                return poses.map { it to Rect(0, 0, it.width, it.height) }
            }
            val width = bitmap.width / spec.columns
            val height = bitmap.height / spec.rows
            return List(spec.frameCount) {
                val x = it % spec.columns * width
                val y = it / spec.columns * height
                bitmap to Rect(x, y, x + width, y + height)
            }
        }

        internal suspend fun load(context: Context, pet: PetType, stage: PetStage = PetStageRegistry.stageOf(pet),
                         explorerEnabled: Boolean = CorgiExplorer.equipped(pet),
                         coquetteEnabled: Boolean = GingerSheets.active(pet) != null,
                         astralEnabled: Boolean = LumiSheets.active(pet) != null,
                         ninjaEnabled: Boolean = MokiSheets.active(pet) != null,
                         gardenerEnabled: Boolean = TaroSheets.active(pet) != null,
                         motionUse: MotionSheetCache.Use? = null,
                         plainPortrait: Boolean = false): HomeLocomotion = withContext(Dispatchers.IO) {
            // A catalogue thumbnail needs only the base pose. Never bake a temporary look into it.
            val rescue = !plainPortrait && !explorerEnabled && BomberoSheets.equipped(pet)
            val ghost = if (plainPortrait) null else BloopWardrobe.resolve(context.assets, pet)
            val duck = if (plainPortrait) null else PatitoSheets.resolve(context.assets, pet)
            val outfit = if (plainPortrait) null else AtlasOutfit.resolve(context.assets, pet)
            val folder: String = when {
                rescue -> BomberoSheets.folder(stage)
                outfit != null -> outfit.folder(stage)
                duck != null -> duck.folder(stage)
                ghost != null -> ghost.folder(stage)
                else -> PetStageVisuals.assetFolder(pet, stage)
            }
            // Only the reviewed supplemental pack may extend Corgi's original bank.
            if (pet == PetType.CORGI && "corgi_motion_v2.json" !in context.assets.list(folder).orEmpty())
                return@withContext loadLegacy(context, pet, stage)
            val available = context.assets.list(folder).orEmpty()
            val filename: String? = if (pet == PetType.GINGER && "ginger_turn_v2.json" in available) {
                "ginger_turn_v2.json"
            } else if (pet == PetType.GINGER && "ginger_rest_v2.json" in available) {
                "ginger_rest_v2.json"
            } else if (pet == PetType.GINGER && "ginger_motion_v2.json" in available) {
                "ginger_motion_v2.json"
            } else if (pet == PetType.TELA && "tela_rest_v2.json" in available) {
                "tela_rest_v2.json"
            } else available.filter { it.endsWith(".json") && !it.startsWith("care") }
                .sortedWith(compareByDescending<String> { it.contains("motion_v2") }.thenByDescending { it }).firstOrNull()
            // A debug build must not silently replace a pet's identity when entering its home.
            // Candidate artwork remains in the laboratory until its transitions are reviewed.
            if (filename == null) return@withContext loadLegacy(context, pet, stage)
            val path: String = "$folder/$filename"
            val json: JSONObject = context.assets.open(path).bufferedReader().use { JSONObject(it.readText()) }
            val base = PetAtlasSpec.fromJson(json)
            val astral = if (!plainPortrait && pet == PetType.LUMI && astralEnabled)
                (LumiSheets.active(pet) ?: LumiAstral).load(context.assets, stage, motionUse) else null
            val spec = astral?.runtimeSpec(base) ?: base
            val atlasPath: String = PetStageVisuals.stageAssetPath(pet, stage, spec.atlasPath)
            // Avoid enlarging 128px decodes of small cells on the adult home camera.
            val sample: Int = when (pet) {
                PetType.CORGI, PetType.PATITO, PetType.YUKI, PetType.MENTA -> 1
                else -> 2
            }
            val look: ExplorerArt? = PetStageVisuals.explorer(context.assets, pet, stage, !plainPortrait && explorerEnabled, motionUse)
            val dress: CoquetteArt? = if (!plainPortrait && pet == PetType.GINGER && coquetteEnabled) {
                (GingerSheets.active(pet) ?: GingerCoquette).load(context.assets, stage, motionUse)
            } else null
            val ninja = if (!plainPortrait && pet == PetType.MOKI && ninjaEnabled)
                (MokiSheets.active(pet) ?: MokiNinja).load(context.assets, stage, motionUse) else null
            val extra = ninja?.let { MokiSheets.forLook(it.look).home(context.assets, stage, motionUse) }
            val gardener = if (!plainPortrait && pet == PetType.TARO && gardenerEnabled) (TaroSheets.active(pet) ?: TaroGardener).load(context.assets, stage, motionUse) else null
            val turns = gardener?.let { TaroSheets.forLook(it.look).home(context.assets, stage, motionUse) }
            val bitmap: Bitmap = (if (turns != null) gardener.motion.first() else null) ?: (if (extra != null) ninja.motion.first() else null) ?: astral?.motion?.first() ?: dress?.motion?.first() ?: look?.motion?.first() ?:
                if (outfit != null) outfit.motion(context.assets, stage, motionUse)
                else if (rescue) BomberoSheets.obtain(context.assets, stage, motionUse)
                else if (BloopSheet.owns(atlasPath)) BloopSheet.motion(context.assets, atlasPath, motionUse)
                else if (duck != null) duck.motion(context.assets, atlasPath, motionUse)
                else requireNotNull(PetMotionAtlas.decode(context.assets, atlasPath, sample))
            val width: Int = if (look == null) bitmap.width / spec.columns else spec.frameWidth
            val height: Int = if (look == null) bitmap.height / spec.rows else spec.frameHeight
            fun choose(vararg ids: String): PetClipSpec = ids.firstNotNullOfOrNull { spec.clip(it) } ?: spec.clips.first()
            val idle: PetClipSpec = choose("idle", "sit", "perch_loop", "hover").let { clip ->
                if (pet == PetType.ANGEL) clip.copy(frames = clip.frames.map { FlightGesture.angelHoverFrame(stage, it) })
                else clip
            }
            val lumiMagic: PetClipSpec? = if (pet == PetType.LUMI) spec.clip("magic") else null
            val selectedBase: Map<String, PetClipSpec> = mapOf(
                "idle" to idle,
                "stalk" to choose("stalk", "idle"),
                "pounce" to choose("pounce", "idle"),
                "land" to choose("land", "idle"),
                "melt" to choose("melt", "idle").copy(loop = false),
                "walk" to choose("walk", "crawl_loop", "right", "glide", "hover"),
                "turn" to (spec.clip("turn")?.copy(loop = false) ?: idle),
                "play" to (lumiMagic?.copy(loop = true)
                    ?: choose("play", "playful_delight", "happy", "front_social", "groom", "grace", "tongue_strike", "idle")),
                "sleep" to (if (pet == PetType.ANGEL) choose("prayer").let { it.copy(frames = it.frames.take(2)) } else if (pet == PetType.MENTA) choose("blink", "idle") else choose("sleep", "prayer", "perch_loop", "idle")).copy(loop = false),
            )
            val selected: Map<String, PetClipSpec> = selectedBase + when (pet) {
                PetType.MOKI -> if (extra != null) listOfNotNull(spec.clip("camouflage")).associateBy { it.id } else emptyMap()
                PetType.GINGER -> listOfNotNull(spec.clip("groom"), if (spec.frameCount >= 19)
                    PetClipSpec("curious", listOf(0, 16, 16, 16, 0), false, 190) else null).associateBy { it.id }
                PetType.LUMI -> listOfNotNull(lumiMagic, spec.clip("front_social"),
                    spec.clip("front_social")?.copy(id = "spark", frameDurationMs = 250, loop = false),
                    spec.clip("front_social")?.copy(id = "meal_glow", loop = false)).associateBy { it.id }
                PetType.CORGI -> CorgiExpression.entries.filter { it.frames.max() < spec.frameCount }
                    .associate { expression ->
                        val poses = if (expression == CorgiExpression.INVITE)
                            expression.frames.map { if (it == 2 && !rescue) CorgiExpression.bowFrame(stage) else it }
                        else expression.frames
                        expression.name to PetClipSpec(expression.name, poses, false, CorgiExpression.STEP_MS)
                    } + ("wag" to PetClipSpec("wag", listOf(0), false, 1650))
                else -> emptyMap()
            }
            val sleep: PetClipSpec = requireNotNull(selected["sleep"]).let {
                if (pet == PetType.TELA && spec.frameCount == 40)
                    it.copy(frames = com.pixelpals.app.core.motion.TelaRestPose.frames) else it
            }
            val withWake: Map<String, PetClipSpec> = selected + ("sleep" to sleep) + ("wake" to (spec.clip("wake") ?: sleep.copy(id = "wake", frames = sleep.frames.reversed(), loop = false)))
            if (BloopSheet.owns(atlasPath)) {
                // Preserve the original 384px camera and the cloud baseline after trimming.
                val field: Float = 384f * spec.renderHints.drawScale
                val scale: Float = .8f * field * 2f / (if (stage == PetStage.BABY) 504f else 496f)
                val pivot: PointF = PointF(width / 2f, height * (.5f + 128f / field))
                val frames: List<Pair<Bitmap, Rect>> = (0 until spec.frameCount).map {
                    val x: Int = it % spec.columns * width
                    val y: Int = it / spec.columns * height
                    bitmap to Rect(x, y, x + width, y + height)
                }
                val cloud: HomeSpriteFrames = HomeSpriteFrames(sleep.frames.map { frames[it] }, pivot, scale)
                return@withContext HomeLocomotion(pet, frames, withWake, false, anchor = pivot,
                    cellScale = scale, ghostOutfit = requireNotNull(ghost), flightScale = 384f / field,
                    frameMirrors = List(spec.frameCount) { it == 9 },
                    restArtwork = HomeRestArtwork(cloud, sleep.frames.indices.toList(), false))
            }
            val anchor: PointF? = if (json.optJSONObject("renderHints")?.optBoolean("preserveFrameAnchors") == true)
                spec.pivot?.let { PointF(it.x * width.toFloat() / spec.frameWidth, it.y * height.toFloat() / spec.frameHeight) } else null
            if (gardener != null && turns != null) {
                val side = GardenerArt.SIDE
                val cells = (gardener.motion + turns).map { it to Rect(0, 0, side, side) }
                // G1 and G3 already belong to the desktop turn. Reflect after the front pose.
                val turn = PetClipSpec("turn", listOf(12, 40, 13, 41, 13, 40, 12), false, 72)
                val clips = spec.clips.associateBy { it.id } + withWake + ("turn" to turn)
                return@withContext HomeLocomotion(pet, cells, clips, false,
                    anchor = PointF(side / 2f, GardenerArt.FLOOR.toFloat()), cellScale = .96f,
                    gardener = gardener, gardenerTurns = turns)
            }
            if (ninja != null && extra != null) {
                val side = NinjaArt.SIDE
                val cells = (ninja.motion + extra.take(3)).map { it to Rect(0, 0, side, side) }
                val turn = PetClipSpec("turn", listOf(20, 21, 22, 21, 20), false, 72)
                val rest = HomeSpriteFrames(extra.drop(3).map { it to Rect(0, 0, side, side) },
                    PointF(side / 2f, side * 238f / 256f), .88f)
                return@withContext HomeLocomotion(pet, cells, withWake + ("turn" to turn), false,
                    anchor = PointF(side / 2f, NinjaArt.FLOOR.toFloat()), cellScale = .9f,
                    restArtwork = HomeRestArtwork(rest, listOf(0, 1, 2, 3), false), ninja = ninja, ninjaHome = extra)
            }
            if (astral != null) {
                val cells = astral.motion.map { it to Rect(0, 0, it.width, it.height) }
                return@withContext HomeLocomotion(pet, cells, withWake, false, lumiStage = stage, astral = astral,
                    anchor = PointF(AstralArt.SIDE / 2f, AstralArt.FLOOR.toFloat()),
                    body = BodyLanguage.load(pet, stage, spec, bitmap, cells = astral.motion))
            }
            if (dress != null) {
                val runtime = dress.runtimeSpec(spec)
                return@withContext HomeLocomotion(pet, dress.motion.map { it to Rect(0, 0, it.width, it.height) },
                    withWake, true, anchor = PointF(CoquetteArt.SIDE / 2f, CoquetteArt.FLOOR.toFloat()),
                    cellScale = GingerArtworkScale.CELL, frameScales = dress.motion.indices.map { GingerArtworkScale.frame(it) },
                    gingerIdle = dress.createIdle(stage), coquette = dress,
                    body = BodyLanguage.load(pet, stage, runtime, bitmap, cells = dress.motion),
                    usesGingerPostures = true, usesGingerRest = stage == PetStage.ADULT, usesGingerTurnPack = true,
                    referenceBounds = dress.motion.map { Rect(0, 0, it.width, it.height) })
            }
            if (pet == PetType.CORGI) {
                require(spec.frameCount == 20 || spec.frameCount == 23) { "Unsupported Corgi posture pack" }
                val cells = corgiCells(bitmap, spec, look?.motion)
                return@withContext HomeLocomotion(pet, cells, withWake, false,
                    anchor = PointF(width / 2f, height * CorgiArtworkScale.ORIGINAL_GROUND),
                    explorer = look, firefighter = if (rescue) FirefighterArt(context.assets, stage, motionUse) else null,
                    restArtwork = if (plainPortrait) null else HomeRestArtwork.load(context, pet, stage, look, firefighter = rescue),
                    cellScale = CorgiArtworkScale.ORIGINAL_CELL,
                    frameScales = List(spec.frameCount) { CorgiArtworkScale.originalFrame(it) },
                    usesCorgiPostures = true, usesCorgiTurns = spec.frameCount == 23,
                    boneNose = if (plainPortrait) null else CorgiBoneNose(cells[CorgiBonePlay.NOSE], stage == PetStage.BABY, !rescue),
                    corgiIdle = if (plainPortrait) null else CorgiIdle(stage),
                    body = if (plainPortrait) null else BodyLanguage.load(pet, stage, spec, bitmap, cells = look?.motion))
            }
            if (pet == PetType.GINGER && spec.frameCount in setOf(19, 22, 24)) {
                return@withContext HomeLocomotion(pet, (0 until spec.frameCount).map { bitmap to Rect(it % spec.columns * width, it / spec.columns * height,
                    (it % spec.columns + 1) * width, (it / spec.columns + 1) * height) }, withWake, true,
                    anchor = PointF(width / 2f, height * 368f / 384f), cellScale = .875f,
                    frameScales = List(spec.frameCount) { GingerArtworkScale.frame(it) },
                    gingerIdle = if (plainPortrait) null else GingerIdle.load(context, folder, stage),
                    body = if (plainPortrait) null else BodyLanguage.load(pet, stage, spec, bitmap),
                    usesKittenBank = stage == PetStage.BABY && spec.frameCount == 19,
                    usesGingerPostures = true, usesGingerRest = spec.frameCount in setOf(22, 24),
                    usesGingerTurnPack = spec.frameCount == 24)
            }
            if (pet == PetType.PATITO && spec.frameCount == 16) {
                // The walking board and legacy flight poses use the same fixed cell
                // camera on both surfaces; wings must not resize the fitted body.
                val pivotShift: Float = (anchor?.y ?: height / 2f) - height / 2f
                return@withContext HomeLocomotion(pet, (0 until spec.frameCount).map { bitmap to Rect(it % spec.columns * width, it / spec.columns * height,
                    (it % spec.columns + 1) * width, (it / spec.columns + 1) * height) },
                    withWake, false, anchor = PointF(width / 2f, height * .92f + pivotShift),
                    restArtwork = if (plainPortrait) null else HomeRestArtwork.load(context, pet, stage, duck = duck), duckOutfit = duck,
                    cellScale = .94f * PetArtworkScale.stageArtworkScale(PetType.PATITO, stage))
            }
            HomeLocomotion(pet, (0 until spec.frameCount).map { bitmap to Rect(it % spec.columns * width, it / spec.columns * height,
                (it % spec.columns + 1) * width, (it / spec.columns + 1) * height) }, withWake, pet == PetType.GINGER,
                // The fire plume and flapping wings change the silhouette, never the body centre.
                anchor = if (outfit == AtlasOutfit.ROCKSTAR) PointF(width / 2f, height - 11f) else anchor,
                restArtwork = if (plainPortrait) null else HomeRestArtwork.load(context, pet, stage, outfit = outfit),
                // Clockmaker bakes all poses at one scale, with a continuous left-facing walk.
                frameScales = if (pet == PetType.TELA && outfit != AtlasOutfit.CLOCKMAKER && spec.frameCount in setOf(40, 43))
                    List(spec.frameCount) { com.pixelpals.app.core.motion.TelaArtworkScale.frame(it) } else null,
                usesTelaGait = pet == PetType.TELA,
                atlasOutfit = outfit,
                outfitSheet = if (outfit != null) bitmap else null,
                mentaBaby = pet == PetType.MENTA && stage == PetStage.BABY,
                lumiStage = if (pet == PetType.LUMI) stage else null,
                body = if (!plainPortrait && pet == PetType.LUMI) BodyLanguage.load(pet, stage, spec, bitmap) else null,
                // Preserve the original home camera (174 px visible in a decoded 192 px cell).
                // The recovered tail length must not shrink every other baby pose.
                cellScale = if (pet == PetType.MOKI && stage == PetStage.BABY) .8f * 192f / 174f else null,
                frameMirrors = when {
                    pet == PetType.MOKI -> List(spec.frameCount) { it == MOKI_TONGUE_AIM }
                    pet == PetType.TELA && outfit != AtlasOutfit.CLOCKMAKER && spec.frameCount in setOf(40, 43) ->
                        List(spec.frameCount) { com.pixelpals.app.core.motion.TelaArtworkScale.mirrored(it) }
                    else -> null
                },
                desktopCellScale = if (pet == PetType.TELA && spec.frameCount in setOf(40, 43))
                    com.pixelpals.app.core.motion.PetArtworkScale.forPet(pet) /
                        com.pixelpals.app.core.motion.PetArtworkScale.speciesSize(pet) * spec.renderHints.drawScale else null)
        }
        private fun loadLegacy(context: Context, pet: PetType, stage: PetStage): HomeLocomotion {
            val bank: HomeLegacyClips = HomeLegacyClips.forPet(pet, stage)
            val frames: List<Pair<Bitmap, Rect>> = bank.resources.map { resource ->
                val bitmap: Bitmap = requireNotNull(FlightFrames.decode(context.resources, resource, BitmapFactory.Options().apply { inScaled = false; inSampleSize = 2 }))
                bitmap to Rect(0, 0, bitmap.width, bitmap.height)
            }
            if (pet == PetType.CORGI) {
                val size: Float = frames.first().second.width().toFloat()
                return HomeLocomotion(pet, frames, bank.clips, false,
                    anchor = PointF(size / 2f, size * CorgiArtworkScale.ORIGINAL_GROUND),
                    restArtwork = HomeRestArtwork.load(context, pet, stage),
                    cellScale = CorgiArtworkScale.ORIGINAL_CELL,
                    frameScales = listOf(0, 2, 6, 7, 10, 11, 12, 13).map { CorgiArtworkScale.originalFrame(it) })
            }
            // The new shy and tender poses are taller. Keep the original adult float camera.
            val cellScale: Float? = if (pet == PetType.BLOOP && stage == PetStage.ADULT) .8f * 768f / 496f else null
            return HomeLocomotion(pet, frames, bank.clips, false, restArtwork = HomeRestArtwork.load(context, pet, stage),
                cellScale = cellScale)
        }
    }
}
