package com.pixelpals.app.feature.home

import android.graphics.*
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.BuildConfig
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.motion.CorgiGait
import com.pixelpals.app.core.motion.GroundGait
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.data.prefs.PetGrowthStore
import com.pixelpals.app.data.prefs.SelectedPetStore
import com.pixelpals.app.database.HomeDecorationEntity
import java.io.File
import kotlin.math.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Study only. Use Home's grid, camera, clothes, walk and room without adding a sellable object. */
class ToyContactStudyTest : ToyStudyArt() {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val root by lazy { File(context.filesDir, "toyStudy").apply { mkdirs() } }
    private val pet = PetType.CORGI
    private val walker = HomeSceneView::class.java.getDeclaredField("locomotion").apply { isAccessible = true }
    private val bank = HomeLocomotion::class.java.getDeclaredField("sprites").apply { isAccessible = true }
    private enum class Toy(val id: String, val radius: Float, val hitY: Float, val seconds: Float) {
        ACORN("toy_roly", 42f, 81f, 1.98f), TOP("toy_spinner", 59.5f, 95.7f, 2.55f)
    }

    private data class Response(val tilt: Float, val spin: Float)
    private fun response(toy: Toy, time: Float, direction: Float): Response {
        val t = (time / toy.seconds).coerceIn(0f, 1f)
        val pi = PI.toFloat()
        val lean = if (toy == Toy.TOP) -23f * direction else 0f
        if (t <= 0f || t >= 1f) return Response(lean, 0f)
        val rest = 1f - (min(t, 1f - t) / .16f).coerceIn(0f, 1f)
        return if (toy == Toy.ACORN) Response(-direction * 24f * sin(4f * pi * t) * (1f - t).pow(1.3f), 0f)
        else Response(lean * rest * rest + direction * 23f * sin(8f * pi * t) * sin(pi * t) * t,
            direction * 14f * pi * (1f - (1f - t).pow(2.25f)))
    }

    private fun Canvas.actor(sprites: HomeLocomotion, motion: CompanionMotion, size: Float, x: Float,
                             y: Float, left: Boolean, clip: String?, time: Float, stepBack: Float = 0f) {
        save()
        if (left) scale(-1f, 1f, x, y)
        val target = RectF(x - size / 2, y - size, x + size / 2, y)
        if (clip == "back") {
            val gait = CorgiGait.frameAt((motion.distanceTravelled - stepBack).coerceAtLeast(0f), size)
            (bank.get(sprites) as HomeSpriteFrames).draw(this, fill(0xffffffff), target, gait)
        } else sprites.draw(this, fill(0xffffffff), target, motion, false, clip, time)
        restore()
    }

    // Only the study reads the standing silhouette. Do not scan pixels on an animation frame.
    private fun muzzle(sprites: HomeLocomotion, size: Float): PointF {
        val probe = Bitmap.createBitmap(420, 400, Bitmap.Config.ARGB_8888)
        try {
            Canvas(probe).actor(sprites, CompanionMotion(), size, 210f, 360f, false, "LOOK", 0f)
            val band = (360 - size * .64f).toInt()..(360 - size * .23f).toInt()
            for (x in 396 downTo 220) {
                val hits = band.filter { Color.alpha(probe.getPixel(x, it)) > 200 }
                if (hits.size >= 3) return PointF(x - 210f, 360f - hits.average().toFloat())
            }
            error("Muzzle missing")
        } finally {
            probe.recycle()
        }
    }

    private fun Bitmap.save(name: String) {
        File(root, "$name.png").outputStream().use { check(compress(Bitmap.CompressFormat.PNG, 100, it)) }
    }

    private fun approach(motion: CompanionMotion, x: Float, y: Float, left: Boolean, onStep: () -> Unit = {}) {
        motion.visitPoint(x, y, left)
        repeat(480) {
            motion.advance(.04f, 500f, 500f, 1f, 50)
            onStep()
            if (motion.activity == CompanionActivity.OBSERVE && !motion.isTurning) {
                check(abs(motion.x - x) < .1f && abs(motion.y - y) < .1f && motion.isFacingLeft == left)
                return
            }
        }
        error("Approach did not end")
    }
    private fun Canvas.showToy(x: Float, y: Float, toy: Toy, state: Response) {
        save()
        translate(x, y)
        rotate(state.tilt)
        if (toy == Toy.ACORN) nut() else top(state.spin)
        restore()
    }

    /** Independent of the chosen anchor. Compare painted silhouettes around the actual tap. */
    private fun contact(sprites: HomeLocomotion, motion: CompanionMotion, size: Float, left: Boolean,
                        actorX: Float, toy: Toy, x: Float, y: Float,
                        state: Response, clip: String?, step: Float): Pair<Int, Int> {
        val crop = Bitmap.createBitmap(180, 160, Bitmap.Config.ARGB_8888)
        try {
            val mask = IntArray(180 * 160)
            val actor = IntArray(mask.size)
            val canvas = Canvas(crop)
            canvas.translate(90f - x, 140f - y)
            canvas.actor(sprites, motion, size, actorX, motion.y, left, clip, 0f, step)
            crop.getPixels(actor, 0, 180, 0, 0, 180, 160)
            crop.eraseColor(Color.TRANSPARENT)
            canvas.showToy(x, y, toy, state)
            crop.getPixels(mask, 0, 180, 0, 0, 180, 160)
            val overlap = mask.indices.count { Color.alpha(actor[it]) > 128 && Color.alpha(mask[it]) > 128 }
            val gap = ((140 - toy.hitY.toInt() - 6)..(140 - toy.hitY.toInt() + 6)).minOf { row ->
                val along = if (left) 179 downTo 0 else 0..179
                val edge = along.indexOfFirst { Color.alpha(mask[180 * row + it]) > 128 }
                val snout = along.indexOfLast { Color.alpha(actor[180 * row + it]) > 128 }
                if (edge < 0 || snout < 0) 180 else edge - snout - 1
            }
            return gap to overlap
        } finally {
            crop.recycle()
        }
    }

    @Test fun compareToys(): Unit = runBlocking {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue(BuildConfig.DEBUG && args.getString("study") == "true" &&
            args.getString("disposablePackage") == context.packageName &&
            context.packageName == "com.pixelpals.app.backupqaproducts")
        val look = checkNotNull(PetLook.forPet(pet))
        val log = File(root, "visits.tsv")
        log.writeText("stage\tlook\ttoy\tleft\treach\theight\tgap\tframes\tpixelGap\toverlap\totherOverlap\n")
        val page = Bitmap.createBitmap(1600, 1316, Bitmap.Config.ARGB_8888)
        val frame = Bitmap.createBitmap(1000, 760, Bitmap.Config.ARGB_8888)
        val board = Canvas(page)
        val canvas = Canvas(frame)
        val sequence = args.getString("toySequence") == "true"
        val placements = listOf(HomeDecorationEntity("corgi", "linen_bed", 0, 0),
            HomeDecorationEntity("corgi", "oak_shelf", 4, 0))
        val options = CompanionPreferences(context)
        options.reducedMotion = false
        options.restSchedule = options.restSchedule.copy(enabled = false, followDoNotDisturb = false)
        SelectedPetStore(context).save(pet)
        try {
            for (age in PetStage.entries) for (dressed in listOf(false, true)) {
                check(PetGrowthStore(context).debugSetStage(pet, age))
                if (dressed) check(look.prepare(context.assets, age))
                look.saveSelection(context, dressed)
                check(look.equipped() == dressed)
                val label = (if (age == PetStage.BABY) "Bebé" else "Adulto") +
                    if (dressed) " · Explorador" else " · original"
                val size = CompanionRestPreview.HOME_ACTOR_SIZE * PetArtworkScale.speciesSize(pet, age)
                val file = "${age}_${if (dressed) "look" else "base"}"
                page.eraseColor(0xff16312e.toInt())
                ink.textSize = 23f
                listOf("Acercamiento", "Contacto", "Impulso", "Respuesta", "Reposo").forEachIndexed { i, name ->
                    board.drawText(name, i * 320f + 12f, 27f, fill(0xffffefcd))
                }
                withContext(Dispatchers.Main) {
                    val room = HomeSceneView(context).apply {
                        layout(0, 0, 1000, 760)
                        reviewSeed = 376
                        reviewHour = 10
                        temperatureReader = { 25f }
                        this.placements = placements
                    }
                    try {
                        room.loadPet(pet, age)
                        room.showPet = false
                        val sprites = walker.get(room) as HomeLocomotion
                        val nose = muzzle(sprites, size)
                        val background = Bitmap.createBitmap(1000, 760, Bitmap.Config.ARGB_8888)
                        try {
                            room.draw(Canvas(background))
                            for (toy in Toy.entries) for (left in listOf(false, true)) {
                                check(DecorationCatalog.find(toy.id) == null)
                                val row = toy.ordinal * 2 + if (left) 1 else 0
                                val name = if (toy == Toy.ACORN) "Bellota" else "Peonza"
                                val side = if (left) "izquierda" else "derecha"
                                val y = 40f + row * 319f
                                board.drawText("$label · $name hacia la $side", 12f, y + 23f, fill(0xffceeedf))
                                val direction = if (left) -1f else 1f
                                val item = HomeDecorationEntity("corgi", toy.id, if (left) 2 else 3, 1)
                                val start = if (left) 828f else 172f
                                val x = HomeGrid.centerX(item.column)
                                val pivot = HomeGrid.centerY(item.row) + 56f
                                val goal = x - direction * (nose.x + toy.radius)
                                val reserve = if (age == PetStage.BABY) 13f else 24f
                                val stop = goal - direction * reserve
                                val floor = pivot - toy.hitY + nose.y
                                val route = RoomDiscovery.beside(item, placements, start, age)
                                check(route.facesLeft == left && goal in 140f..860f && floor in 430f..680f)
                                val motion = CompanionMotion()
                                approach(motion, start, floor, left)
                                var frames = 0
                                val center = (x - direction * 134).toInt()
                                val film = sequence && left == (toy == Toy.TOP)
                                val sequenceName = "frames/${toy.name}/$file"
                                if (film) File(root, sequenceName).mkdirs()
                                var otherOverlap = 0
                                fun scene(t: Float, column: Int, index: Int? = null) {
                                    val walking = t < -.32f
                                    val reach = reserve * GroundGait.progress(t + .32f, .32f)
                                    val release = (t / .40f).coerceIn(0f, 1f)
                                    val retreat = (if (toy == Toy.ACORN) 68f else 62f) * release * (2f - release)
                                    val px = motion.x + direction * (reach - retreat)
                                    val clip = when {
                                        walking -> null
                                        t in .15f.. .39f -> "back"
                                        else -> "LOOK"
                                    }
                                    val seconds = (t - .52f).coerceIn(0f, 1.05f)
                                    if (abs(t) >= .08f && t < .45f) {
                                        otherOverlap = maxOf(otherOverlap, contact(sprites, motion, size, left,
                                            px, toy, x, pivot, response(toy, t, direction), clip, retreat).second)
                                    }
                                    if (column < 0 && index == null) return
                                    canvas.drawBitmap(background, 0f, 0f, null)
                                    canvas.drawOval(px - size * .29f, floor - size * .07f, px + size * .29f,
                                        floor, fill(0x302d2114))
                                    canvas.actor(sprites, motion, size, px, floor, left, clip, seconds, retreat)
                                    canvas.drawOval(x - 40f, pivot - 5f, x + 40f, pivot + 5f, fill(0x402d2114))
                                    canvas.showToy(x, pivot, toy, response(toy, t, direction))
                                    if (index != null) {
                                        val still = Bitmap.createBitmap(frame, center - 250, 241, 500, 420)
                                        try {
                                            Canvas(still).apply {
                                                drawRect(0f, 0f, 500f, 35f, fill(0xff16312e))
                                                ink.textSize = 21f
                                                drawText("$name · $label", 12f, 25f, fill(0xffffefcd))
                                            }
                                            still.save("$sequenceName/${index.toString().padStart(3, '0')}")
                                        } finally {
                                            still.recycle()
                                        }
                                        return
                                    }
                                    board.drawBitmap(frame, Rect(center - 245, 239, center + 245, 671),
                                        RectF(column * 320f + 3f, y + 32f, column * 320f + 317f, y + 308f), fill(0xffffffff))
                                }
                                var total = 0
                                run {
                                    val rehearsal = CompanionMotion()
                                    approach(rehearsal, start, floor, left)
                                    approach(rehearsal, stop, floor, left) { total++ }
                                }
                                var seen = false
                                approach(motion, stop, floor, left) {
                                    frames++
                                    if (frames in (total - 17) until total) scene(-1f, -1, if (film) frames - total + 17 else null)
                                    if (!seen && abs(motion.x - goal) < 70f && motion.speed > 0f) {
                                        scene(-1f, 0)
                                        seen = true
                                    }
                                }
                                check(seen)
                                val gap = hypot(motion.x + direction * (reserve + nose.x) - (x - direction * toy.radius),
                                    motion.y - nose.y - (pivot - toy.hitY))
                                check(gap < .2f)
                                val (pixelGap, overlap) = contact(sprites, motion, size, left, motion.x + direction * reserve,
                                    toy, x, pivot, response(toy, 0f, direction), "LOOK", 0f)
                                check(pixelGap in -2..2 && overlap <= 18) { "$file $name $side gap=$pixelGap overlap=$overlap" }
                                check(frames == total)
                                for (index in 17 until (if (film) 100 else 37))
                                    scene((index - 25) * .04f, -1, if (film) index else null)
                                scene(0f, 1)
                                scene(.26f, 2)
                                scene(.94f, 3)
                                scene(toy.seconds, 4)
                                check(response(toy, -.1f, direction) == response(toy, toy.seconds, direction))
                                check(room.placements == placements)
                                log.appendText("$age\t$dressed\t${toy.id}\t$left\t${nose.x}\t${nose.y}\t$gap\t$frames\t$pixelGap\t$overlap\t$otherOverlap\n")
                            }
                        } finally {
                            background.recycle()
                        }
                    } finally {
                        room.releasePet()
                    }
                }
                page.save(file)
            }
        } finally {
            look.saveSelection(context, false)
            page.recycle()
            frame.recycle()
        }
    }
}
