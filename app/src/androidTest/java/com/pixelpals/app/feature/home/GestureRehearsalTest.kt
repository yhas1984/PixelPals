package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.WindowManager
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.BuildConfig
import com.pixelpals.app.PetView
import com.pixelpals.app.core.domain.PetState
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.services.AppServices
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.BodyLanguage
import com.pixelpals.app.core.visuals.LumiOrb
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.data.prefs.PetGrowthStore
import com.pixelpals.app.data.prefs.SelectedPetStore
import com.pixelpals.app.feature.overlay.behavior.LumiBehavior
import java.io.File
import kotlin.math.abs
import kotlin.math.hypot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Two actual rendering hosts with a controlled pose clock. No wall clock, catalogue entry or purchase. */
class GestureRehearsalTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val out by lazy { File(context.filesDir, "rehearsal").apply { mkdirs() } }
    private val species = listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI)
    private val brush = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val pose by lazy { BodyLanguage::class.java.getDeclaredField("gestureStudyPose").apply { isAccessible = true } }
    private val casting by lazy { PetView::class.java.getDeclaredMethod("canCatchStar").apply { isAccessible = true } }

    private fun <T> read(obj: Any, name: String, kind: Class<T>) =
        requireNotNull(kind.cast(obj.javaClass.getDeclaredField(name).apply { isAccessible = true }.get(obj)))

    private fun save(bitmap: Bitmap, path: String, small: Boolean = false) {
        File(out, path).outputStream().use {
            check(bitmap.compress(if (small) Bitmap.CompressFormat.JPEG else Bitmap.CompressFormat.PNG, 95, it))
        }
    }

    private class Metrics {
        var pressure = 0
        var nearPeak = 0f
        var farPeak = 0f
        var rearSlip = 0f
        var reach = 0f
        var orbLow = 384f
        var orbHigh = 0f
        var taps = 0
        private var pushing = false
        private var up = false

        fun measure(rig: GestureRig) {
            val score = rig.score
            val frontLift = rig.pawY - rig.near.y
            val farLift = rig.pawY - rig.far.y
            nearPeak = maxOf(nearPeak, frontLift)
            farPeak = maxOf(farPeak, farLift)
            rearSlip = maxOf(rearSlip, hypot(rig.rear.x - rig.rearX, rig.rear.y - rig.pawY))
            reach = maxOf(reach, rig.near.x - rig.nearX)
            if (score.pressure > .8f && !pushing) pressure++
            pushing = score.pressure > .8f
            if (frontLift > 9f) up = true
            if (score.pet == PetType.CORGI && frontLift < 1f && up) {
                if (score.t in 440..760) taps++
                up = false
            }
            if (score.pet == PetType.GINGER) check(minOf(frontLift, farLift) < .6f)
            if (rig.orb != null) {
                orbLow = minOf(orbLow, rig.orbPoint.x)
                orbHigh = maxOf(orbHigh, rig.orbPoint.x)
                check(rig.orbPoint.x in 230f..333f && rig.orbPoint.y in 120f..224f)
            }
        }
        fun checkMotion(rig: GestureRig) {
            require(rearSlip < .6f) { "hind leg $rearSlip" }
            when (rig.score.pet) {
                PetType.CORGI -> check(taps == 2 && nearPeak > 12f && reach >= 10f) { "taps=$taps near=$nearPeak reach=$reach" }
                PetType.GINGER -> check(pressure == (if (rig.score.young) 2 else 4) && nearPeak > 12f && farPeak > 12f)
                PetType.LUMI -> check(orbHigh - orbLow > 20f)
                else -> error("unsupported")
            }
        }
    }

    // Home may decode at half resolution and desktop can trim bleed. Compare normalized
    // silhouettes, not bitmap widths. The same artwork in two cameras must register.
    private fun silhouetteMismatch(a: Bitmap, b: Bitmap): Float {
        check(a.width == a.height && b.width == b.height)
        var union = 0
        var mismatched = 0
        // Bilinear sampling uses pixel centres. Integer indexing 192 against 382 created a
        // systematic half-pixel translation between the two cameras on fine tufts of fur.
        val left = Bitmap.createScaledBitmap(a, 160, 160, true)
        val right = Bitmap.createScaledBitmap(b, 160, 160, true)
        for (y in 0 until 160) for (x in 0 until 160) {
            val h = left.getPixel(x,y) ushr 24 >= 128
            val d = right.getPixel(x,y) ushr 24 >= 128
            if (h || d) union++
            if (h != d) mismatched++
        }
        if (left !== a) left.recycle()
        if (right !== b) right.recycle()
        check(union > 900)
        return mismatched.toFloat() / union
    }

    @Test fun timingAndContacts() {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue(BuildConfig.DEBUG && args.getString("gestureStudy") == "true" &&
            args.getString("disposablePackage") == context.packageName &&
            context.packageName == "com.pixelpals.app.backupqaproducts")
        val facts = File(out, "contacts.tsv")
        facts.writeText("pet\tage\tlook\tduration\ttaps\tpresses\tnearLift\tfarLift\trearSlip\treach\torbTravel\tminArea\tmaxArea\n")
        for (pet in species) for (age in PetStage.entries) for (look in listOf(false, true)) {
            val bank = runBlocking {
                HomeLocomotion.load(context, pet, age, explorerEnabled = look && pet == PetType.CORGI,
                    coquetteEnabled = look && pet == PetType.GINGER, astralEnabled = look && pet == PetType.LUMI)
            }
            val orb = if (pet == PetType.LUMI) bank.astral?.orbs?.get(0) ?: LumiOrb.at(age, 0) else null
            val rig = GestureRig(pet, age, look, orb)
            val m = Metrics()
            for (time in 0..rig.score.duration step 5) {
                rig.seek(time)
                rig.verifyMesh()
                m.measure(rig)
            }
            m.checkMotion(rig)
            facts.appendText(listOf(pet, age, look, rig.score.duration, m.taps, m.pressure, m.nearPeak,
                m.farPeak, m.rearSlip, m.reach, if (orb != null) m.orbHigh - m.orbLow else 0,
                rig.minAreaRatio, rig.maxAreaRatio).joinToString("\t") + "\n")
            bank.releasePrivateRest()
        }
    }

    private fun followUp(stamp: Long, pet: PetType, stage: PetStage, host: GestureReply.Surface,
                         rig: GestureRig, render: () -> Unit): String {
        val alternate = if (host == GestureReply.Surface.HOME) GestureReply.Surface.OVERLAY else GestureReply.Surface.HOME
        val temperament = LearnedPersonality(Temperament.DEVELOPING, 1, .4f, .3f, .3f)
        fun react(onset: Long, stroke: Boolean, hour: Int): Pair<ContextReactions, ContextPose> {
            val response = requireNotNull(ContextReactions.create(pet, stage))
            if (stroke) check(response.stroke(onset, true)) else response.unlocked(onset)
            val free = requireNotNull(response.advance(.02f, onset, hour, true, 85, 75, temperament, false))
            return response to free
        }
        val touch = pet == PetType.GINGER
        val (response, free) = react(stamp, touch, 12)
        val reply = GestureReply(pet)
        val baseline = GestureReply(pet)
        check(!baseline.notice(stamp, host, response, false))
        check(!GestureReply(pet).notice(stamp, host, react(stamp, !touch, 12).first, true))
        check(!GestureReply(pet).notice(stamp, host, react(stamp, touch, 23).first, true))
        check(reply.notice(stamp, host, response, true))
        check(!reply.notice(stamp, alternate, response, true))
        var now = stamp
        var action = 0
        while (!response.canRespond && now < stamp + 4000L) {
            check(reply.sample(host, now, stage, response, true) == null)
            now += 20
            if (response.advance(.02f, now, 12, true, 85, 75, temperament, false) != null) action++
        }
        check(response.canRespond && (pet != PetType.CORGI || action == 1))
        check(baseline.sample(host, now, stage, response, true) == null)
        check(reply.sample(alternate, now, stage, response, true) == null)
        check(reply.sample(host, now, stage, response, true) == 0)
        rig.seek(requireNotNull(reply.sample(host, now + 420, stage, response, true)))
        val draws = rig.draws
        render()
        check(rig.draws > draws)
        check(reply.sample(host, now + 440, stage, response, false) == null)
        check(reply.sample(host, now + 460, stage, response, true) == null)
        check(!reply.notice(stamp, alternate, response, true))
        check(!reply.notice(stamp + 6000, alternate, react(stamp + 6000, touch, 12).first, true))
        check(reply.notice(stamp + 95000, alternate, react(stamp + 95000, touch, 12).first, true))
        val nextAge = if (stage == PetStage.BABY) PetStage.ADULT else PetStage.BABY
        check(reply.sample(alternate, stamp + 95000, nextAge, response, true) == null)
        check(reply.sample(alternate, stamp + 95020, stage, response, true) == null)
        return listOf(host, free, action, now - stamp).joinToString("\t")
    }

    @Test fun bothSurfaces(): Unit = runBlocking {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue(BuildConfig.DEBUG && args.getString("gestureStudy") == "true" &&
            args.getString("disposablePackage") == context.packageName &&
            context.packageName == "com.pixelpals.app.backupqaproducts" &&
            BodyLanguage::class.java.declaredFields.any { it.name == "gestureStudyPose" })
        val repository = AppServices.repository(context)
        val coins = repository.getCoinBalance(null)
        CompanionPreferences(context).apply {
            hasSeenIntroduction = true
            reducedMotion = false
            restSchedule = restSchedule.copy(enabled = false, followDoNotDisturb = false)
        }
        val facts = File(out, "surfaces.tsv")
        facts.writeText("pet\tage\tlook\tstart\tcount\twidth\thome\tdesktop\tedge\tstill\tdrag\tstar\thomeSide\tdeskSide\tsilhouetteDiff\n")
        val cues = File(out, "cues.tsv")
        cues.writeText("pet\tage\tlook\thost\tfree\texistingFollowUps\tfreeMs\n")
        val visits = File(out, "visits.tsv")
        visits.writeText("pet\tage\tlook\tticks\tphase\treturned\n")
        val frames = File(out,"frames").apply { mkdirs() }
        var index = 0
        val paired = Bitmap.createBitmap(1104, 606, Bitmap.Config.ARGB_8888)
        val page = Canvas(paired)
        val homeFrame = Bitmap.createBitmap(1000, 760, Bitmap.Config.ARGB_8888)
        val homeCanvas = Canvas(homeFrame)
        val homeRect = RectF(16f, 90f, 676f, 591.6f)
        val deskRect = RectF()
        fun label(s: String, x: Float, y: Float, size: Float, rgb: Int) {
            brush.color = rgb
            brush.textSize = size
            page.drawText(s, x, y, brush)
        }
        withContext(Dispatchers.Main) {
            for (pet in species) for (age in PetStage.entries) for (dressed in listOf(false, true)) {
                val look = requireNotNull(PetLook.forPet(pet))
                SelectedPetStore(context).save(pet)
                check(PetGrowthStore(context).debugSetStage(pet, age))
                if (dressed) check(look.prepare(context.assets, age))
                look.saveSelection(context, dressed)
                check(look.equipped() == dressed)
                val room = HomeSceneView(context).apply {
                    reviewSeed = 42
                    reviewHour = 14
                    layout(0, 0, 1000, 760)
                }
                val side = PetArtworkScale.overlayWindowSize(pet, 288, age)
                val desktop = PetView(context, 1080, 2412, 288, pet, age).apply {
                    layoutParams = WindowManager.LayoutParams().apply { width = side; height = side; x = 340; y = 1100 }
                    layout(0, 0, side, side)
                }
                val deskFrame = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
                val desktopCanvas = Canvas(deskFrame)
                val pixels = IntArray(side * side)
                val names = when (pet) {
                    PetType.CORGI -> "Corgi · ¿Jugamos?" to "Explorador"
                    PetType.GINGER -> "Ginger · Amasadito" to "Coquette"
                    else -> "Lumi · Saludo del orbe" to "Guardián Astral"
                }
                val description = (if (age == PetStage.BABY) "Bebé" else if (pet == PetType.GINGER) "Adulta" else "Adulto") +
                    " · " + (if (dressed) names.second else "Original")
                val tag = "${pet}_${age}_$dressed"
                try {
                    room.loadPet(pet, age)
                    val motion = read(room, "motion", CompanionMotion::class.java)
                    motion.settleWithoutMovement(false, true)
                    val bank = read(room, "locomotion", HomeLocomotion::class.java)
                    val body = read(bank, "body", BodyLanguage::class.java)
                    val orb = if (pet == PetType.LUMI) bank.astral?.orbs?.get(0) ?: LumiOrb.at(age, 0) else null
                    check((bank.explorer != null || bank.astral != null || bank.coquette != null) == dressed)
                    desktop.draw(Canvas())
                    val actor = desktop.awaitInstinctActor()
                    desktop.hideBubble()
                    desktop.currentFrame = 0
                    desktop.state = PetState.IDLE
                    val running = PetView::class.java.getDeclaredField("isAnimating").apply { isAccessible = true }
                    running.setBoolean(desktop, true)
                    val deskBody = requireNotNull(actor.bodyLanguage)
                    val homeRig = GestureRig(pet, age, dressed, orb)
                    val deskRig = GestureRig(pet, age, dressed, orb)
                    pose.set(body, homeRig::draw)
                    pose.set(deskBody, deskRig::draw)
                    val homePrints = mutableSetOf<Int>()
                    val deskPrints = mutableSetOf<Int>()
                    val stamps = mutableMapOf<Int, Int>()
                    val full = IntArray(1000 * 760)
                    val start = index
                    val duration = homeRig.score.duration
                    var difference = -1f
                    var border = side
                    fun render(t: Int, expected: Boolean = true) {
                        homeRig.seek(t)
                        deskRig.seek(t)
                        val h = homeRig.draws
                        val d = deskRig.draws
                        homeFrame.eraseColor(0)
                        deskFrame.eraseColor(0)
                        room.draw(homeCanvas)
                        desktop.draw(desktopCanvas)
                        check((homeRig.draws > h) == expected && (deskRig.draws > d) == expected) {
                            "$tag $t home=${homeRig.draws-h} desk=${deskRig.draws-d} expected=$expected ${motion.activity} ${desktop.state} ${desktop.currentFrame}"
                        }
                        if (actor is LumiBehavior) check(!actor.isCasting && casting.invoke(desktop) == false)
                        if (!expected) return
                        if (difference < 0f) {
                            difference = silhouetteMismatch(requireNotNull(homeRig.source), requireNotNull(deskRig.source))
                            check(difference <= .05f) { "$tag ${homeRig.sourceWidth} / ${deskRig.sourceWidth} mismatch=$difference" }
                        }
                        deskFrame.getPixels(pixels, 0, side, 0, 0, side, side)
                        homeFrame.getPixels(full, 0, 1000, 0, 0, 1000, 760)
                        val hash = pixels.contentHashCode()
                        homePrints.add(full.contentHashCode())
                        deskPrints.add(hash)
                        val earlier = stamps.put(t, hash)
                        if (earlier != null) check(earlier == hash) { "$tag replay changed at $t" }
                        var visible = 0
                        for (j in pixels.indices) if (pixels[j] ushr 24 >= 128) {
                            val x = j % side
                            val y = j / side
                            border = minOf(border, x, side - 1 - x, y, side - 1 - y)
                            visible++
                        }
                        check(visible > 1250)
                    }
                    val n = duration / 20
                    for (i in 0..n) {
                        val t = i * 20
                        render(t)
                        paired.eraseColor(0xff183139.toInt())
                        label(names.first, 18f, 37f, 29f, 0xffffe8b3.toInt())
                        label(description, 696f, 37f, 24f, 0xffffe8b3.toInt())
                        label("INICIO", 18f, 77f, 18f, 0xffb5eadc.toInt())
                        label("ESCRITORIO", 696f, 77f, 18f, 0xffb5eadc.toInt())
                        brush.color = 0xff2c4858.toInt()
                        page.drawRoundRect(690f, 90f, 1088f, 592f, 15f, 15f, brush)
                        brush.color = -1
                        deskRect.set(889f - side/2f, 336f - side/2f, 889f + side/2f, 336f + side/2f)
                        page.drawBitmap(homeFrame, null, homeRect, brush)
                        page.drawBitmap(deskFrame, null, deskRect, brush)
                        brush.color = 0xffffd888.toInt()
                        page.drawRect(700f, 568f, 700f + t * 378f / duration, 573f, brush)
                        save(paired, "frames/" + (index++).toString().padStart(4,'0')+".jpg", true)
                    }
                    check(stamps[0] == stamps[duration]) { "$tag did not return to neutral" }
                    for (i in n downTo 0 step 5) render(i * 20)
                    check(deskPrints.size >= 24 && homePrints.size >= 24 && border > 0) {
                        "$tag desk=${deskPrints.size} home=${homePrints.size} margin=$border"
                    }
                    for (surface in GestureReply.Surface.entries) {
                        val inHome = surface == GestureReply.Surface.HOME
                        val cue = followUp(1000L, pet, age, surface, if (inHome) homeRig else deskRig) {
                            if (inHome) room.draw(homeCanvas) else desktop.draw(desktopCanvas)
                        }
                        cues.appendText("$pet\t$age\t$dressed\t$cue\n")
                    }
                    check(!desktop.needsQuiet && !desktop.isMotionReduced)
                    room.previewReducedMotion = true
                    desktop.state = PetState.DRAGGING
                    render(430, false)
                    room.previewReducedMotion = false
                    desktop.state = PetState.IDLE
                    pose.set(deskBody, null)
                    // Interrupt an active demo with a real request to use the species' object.
                    homeRig.seek(430)
                    val prior = homeRig.draws
                    room.draw(homeCanvas)
                    check(homeRig.draws > prior && room.useSignature()) { "$tag ${room.visitBlock()}" }
                    pose.set(body, null)
                    val after = homeRig.draws
                    var ticks = 0
                    var seen: String? = null
                    while ((room.signatureVisit != null || room.treeVisit != null) && ticks++ < 950) {
                        room.advanceScene(40)
                        val visit = room.signatureVisit
                        if (seen == null && (room.treeVisit?.phase == GingerTreeVisit.Phase.PERCH ||
                                visit?.phase == SignatureVisit.Phase.ACTION && visit.progress >= .5f)) {
                            seen = if (pet == PetType.GINGER) "PERCH" else "ACTION"
                            room.draw(homeCanvas)
                            save(homeFrame, "object-$tag.png")
                        }
                    }
                    check(seen != null && ticks < 950 && room.signatureVisit == null && room.treeVisit == null) {
                        "$tag signature ticks=$ticks seen=$seen"
                    }
                    render(430, false)
                    check(homeRig.draws == after)
                    visits.appendText("$pet\t$age\t$dressed\t$ticks\t$seen\ttrue\n")
                    if (actor is LumiBehavior) {
                        val magic = read(actor, "controller", com.pixelpals.app.core.motion.LumiMotionController::class.java)
                        val alternating = magic.javaClass.getDeclaredField("nextInteractionIsMagic").apply { isAccessible = true }
                        check(!alternating.getBoolean(magic))
                        check(magic.startMagicFlourish() && actor.isCasting && casting.invoke(desktop) == true) {
                            "Normal magic unavailable after $tag"
                        }
                        check(magic.startInteraction() == "front_social" && magic.startInteraction() == "magic")
                    }
                    running.setBoolean(desktop, false)
                    facts.appendText(listOf(pet, age, dressed, start, index - start, side, homePrints.size,
                        deskPrints.size, border, "reduced", "drag", if (pet == PetType.LUMI) "off-then-on" else "-",
                        homeRig.sourceWidth, deskRig.sourceWidth, difference).joinToString("\t") + "\n")
                } finally {
                    desktop.releaseReplay()
                    room.releasePet()
                    deskFrame.recycle()
                }
            }
        }
        check(repository.getCoinBalance(null) == coins)
        check(frames.listFiles()?.size == index)
        paired.recycle()
        homeFrame.recycle()
    }
}
