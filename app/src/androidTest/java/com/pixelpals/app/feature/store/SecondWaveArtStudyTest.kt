package com.pixelpals.app.feature.store

import android.graphics.*
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.BuildConfig
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.data.catalog.CosmeticCatalog
import com.pixelpals.app.feature.home.CompanionMotion
import com.pixelpals.app.feature.home.HomeLocomotion
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import kotlin.math.*

/** A small, offline art comparison on the original poses. No SKU or unlock is created. */
class SecondWaveArtStudyTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val output by lazy { File(context.filesDir, "study").apply { mkdirs() } }
    private val brush = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val path = Path()
    private val species = listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI)
    private val labels = listOf("Campanillas", "Tiza de colores", "Cometas de papel")
    private val triggers = listOf("Soltar con suavidad", "Caminar y frenar", "Descansar")

    private fun allowed() {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue(BuildConfig.DEBUG && args.getString("study") == "true" &&
            args.getString("disposablePackage") == context.packageName &&
            context.packageName == "com.pixelpals.app.backupqaproducts")
    }

    private fun color(value: Long, stroke: Float = 0f, opacity: Float = 1f): Paint = brush.apply {
        color = value.toInt()
        style = if (stroke > 0) Paint.Style.STROKE else Paint.Style.FILL
        strokeWidth = stroke
        alpha = (255 * opacity).toInt().coerceIn(0, 255)
    }

    private fun Canvas.label(text: String, x: Float, y: Float, size: Float, rgb: Long, bold: Boolean = false) {
        color(rgb)
        brush.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        brush.textSize = size
        drawText(text, x, y, brush)
    }

    private fun Canvas.bells(t: Float, size: Float) {
        if (t !in 0f..1f) return
        val opacity = min(1f, (1 - t) * 3)
        for (i in 0..1) {
            save()
            translate((i - .5f) * .17f * size, (i * .06f - .17f * t) * size)
            val s = size * (.84f + .22f * sin(t * PI.toFloat())) / 240f
            scale(s, s)
            val sign = if (i == 0) -1 else 1
            rotate(sign * (14f + 32f * sin(t * 9f) * (1 - t)))
            drawCircle(0f, 14f, 4.7f, color(0xffa4552c, opacity = opacity))
            drawCircle(0f, -13f, 4.5f, color(0xff895022, 3f, opacity))
            path.apply {
                rewind()
                moveTo(-15f, 11f)
                cubicTo(-6f, 5f, -15f, -11f, 0f, -11f)
                cubicTo(15f, -11f, 6f, 5f, 15f, 11f)
                quadTo(0f, 16f, -15f, 11f)
                close()
            }
            drawPath(path, color(0xffffb542, opacity = opacity))
            drawPath(path, color(0xff864124, 2.4f, opacity))
            drawLine(-5f, -4f, -6.5f, 4f, color(0xfffff1b6, 4f, opacity))
            drawLine(-12f, 9f, 12f, 9f, color(0xffffe495, 2f, opacity))
            drawCircle(0f, -13f, 3.8f, color(0xff328778, opacity = opacity))
            val spread = 19f + 7f * t
            drawLine(sign * spread, -6f, sign * (spread + 5), -11f, color(0xffffdf7b, 3.4f, opacity))
            drawLine(sign * spread, 1f, sign * (spread + 6), 1f, color(0xffffdf7b, 3.4f, opacity))
            restore()
        }
    }

    private fun Canvas.kite(t: Float, side: Int, size: Float) {
        val angle = 2 * PI.toFloat() * t / 5 + side * 1.1f
        save()
        translate(side * (.55f + .035f * cos(angle)) * size, (-.16f + .100f * sin(angle)) * size)
        rotate(side * 14f + 9f * cos(angle))
        scale(size / 224f, size / 224f)
        val bright = if (side > 0) 0xfff98766 else 0xff4cc5c4
        val shade = if (side > 0) 0xffcf3c59 else 0xff196981
        val outline = 0xff55364b
        val drift = 5f * sin(angle)
        path.apply {
            rewind()
            moveTo(0f, 20f)
            cubicTo(-12f, 32f, drift + 11, 34f, drift - 4, 45f)
        }
        drawPath(path, color(outline, 2f))
        drawLine(-5f, 29f, 5f, 31f, color(shade, 4f))
        drawLine(drift - 2, 39f, drift + 6, 42f, color(bright, 4f))
        path.apply {
            rewind()
            moveTo(0f, -23f)
            lineTo(18f, -4f)
            lineTo(0f, 21f)
            lineTo(-18f, -4f)
            close()
        }
        drawPath(path, color(bright))
        drawPath(path, color(outline, 2.5f))
        path.apply {
            rewind()
            moveTo(0f, -20f)
            lineTo(-16f, -4f)
            lineTo(16f, -4f)
            lineTo(0f, 19f)
            close()
        }
        drawPath(path, color(shade))
        drawLine(0f, -21f, 0f, 19f, color(0xfffff1ba, 2f))
        drawLine(-16f, -4f, 16f, -4f, color(0xfffff1ba, 2f))
        drawCircle(0f, -4f, 3f, color(0xffffce59))
        restore()
    }

    private class Steps {
        data class Mark(val x: Float, val time: Float, val odd: Boolean)
        val marks = ArrayDeque<Mark>()
        private var last = Float.NaN
        private var direction = 0f
        private var odd = false
        fun advance(x: Float, size: Float, time: Float) {
            val delta = x - last
            if (last.isNaN() || abs(delta) > size * .65f || direction * delta < -size * .04f) {
                marks.clear()
                last = x
                direction = 0f
            } else if (abs(delta) > .115f * size) {
                direction = sign(delta)
                marks.addLast(Mark(last - direction * .275f * size, time, odd))
                odd = !odd
                last = x
            }
            while (marks.size > 3 || marks.firstOrNull()?.let { time - it.time >= .5f } == true)
                marks.removeFirst()
        }
    }

    private fun Canvas.chalk(steps: Steps, size: Float, t: Float) {
        for (mark in steps.marks) {
            val opacity = (1 - 2 * (t - mark.time)).coerceIn(0f, 1f)
            val x = mark.x
            val y = -size * if (mark.odd) .11f else .05f
            val c = if (mark.odd) 0xffec6a68 else 0xff3bbabe
            drawLine(x - 9, y + 3, x + 7, y - 4, color(0xff55364b, 8f, opacity))
            drawLine(x - 9, y + 3, x + 7, y - 4, color(c, 5f, opacity))
            drawLine(x - 6, y + 1, x + 2, y - 3, color(0xfffff3d9, 1f, opacity))
            drawCircle(x + 13, y, 2f, color(c, opacity = opacity))
        }
    }

    @Test fun motion(): Unit = runBlocking {
        allowed()
        val frame = Bitmap.createBitmap(1260, 808, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(frame)
        val spritePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        try {
            for ((p, pet) in species.withIndex()) {
                val camera = PetStage.entries.map { HomeLocomotion.load(context, pet, it, plainPortrait = true) }
                val gait = CompanionMotion()
                val seated = CompanionMotion().apply { reserveOpeningPause(6f) }
                val steps = List(2) { Steps() }
                var marks = 0
                repeat(125) { frameNo ->
                    val t = frameNo * .04f
                    if (frameNo == 0) gait.visitPoint(645f, 650f)
                    if (frameNo == 61) gait.visitPoint(500f, 650f)
                    gait.advance(.04f, 500f, 650f, 1.35f, 0)
                    gait.reserveOpeningPause(6f)
                    seated.advance(.04f, 500f, 650f, 1f, 0)
                    canvas.drawColor(0xfffaf5eb.toInt())
                    canvas.label("PIXELPALS    /    PRUEBA DE MOVIMIENTO", 32f, 42f, 19f, 0xff427363, true)
                    canvas.label(pet.name.lowercase().replaceFirstChar { it.uppercase() }, 30f, 98f, 46f, 0xff24392e, true)
                    for (col in 0..2) {
                        val left = col * 410f + 24
                        canvas.label(labels[col], left + 14, 152f, 27f, 0xff24392e, true)
                        canvas.label(triggers[col], left + 14, 181f, 20f, 0xff53665d)
                        for (age in PetStage.entries) {
                            val i = age.ordinal
                            val top = 202f + i * 292
                            val dark = age == PetStage.ADULT
                            val size = 241f * PetArtworkScale.growthScale(pet, age)
                            val mid = left + 196f
                            val floor = top + 247f
                            val x = mid + if (col == 1) gait.x - 572.5f else 0f
                            canvas.drawRoundRect(left, top, left + 392, top + 276, 24f, 24f,
                                color(if (dark) 0xff292e46 else 0xffe6ebda))
                            canvas.label(if (dark) "Adulto" else "Bebé", left + 18, top + 32, 18f,
                                if (dark) 0xfff1eddc else 0xff395343, true)
                            canvas.drawOval(x - size * .27f, floor - size * .074f, x + size * .27f, floor,
                                color(0xff162432, opacity = .16f))
                            if (col == 1) {
                                val trail = steps[i]
                                trail.advance(x, size, t)
                                marks += trail.marks.size
                                canvas.save()
                                canvas.translate(0f, floor)
                                canvas.chalk(trail, size, t)
                                canvas.restore()
                            }
                            if (col == 2) {
                                canvas.save()
                                canvas.translate(x, floor - .5f * size)
                                canvas.kite(t, -1, size)
                                canvas.kite(t, 1, size)
                                canvas.restore()
                            }
                            canvas.save()
                            val actor = if (col == 1) gait else seated
                            if (if (actor.isTurning) actor.turnFromFacingLeft else actor.isFacingLeft) {
                                canvas.scale(-1f, 1f, x, floor)
                            }
                            camera[i].draw(canvas, spritePaint, RectF(x - size / 2, floor - size,
                                x + size / 2, floor), actor, false)
                            canvas.restore()
                            if (col == 0) {
                                val side = if (frameNo < 60) 1 else -1
                                canvas.save()
                                canvas.translate(x + side * .55f * size, floor - .59f * size)
                                canvas.bells((t - if (side == 1) .48f else 2.8f) / .60f, size)
                                canvas.restore()
                            }
                        }
                    }
                    if (frameNo == 124) {
                        check(gait.isFacingLeft && !gait.isApproaching && steps.all { it.marks.isEmpty() })
                    }
                    val name = (125 * p + frameNo).toString().padStart(4, '0') + ".jpg"
                    File(output, name).outputStream().use { check(frame.compress(Bitmap.CompressFormat.JPEG, 94, it)) }
                }
                check(marks > 0)
                camera.forEach { it.releasePrivateRest() }
            }
        } finally { frame.recycle() }
    }

    /** Existing gestures only. Compare the free clips before commissioning different paid poses. */
    @Test fun freeGestureReferences(): Unit = runBlocking {
        allowed()
        val out = File(output, "gestures").apply { mkdirs() }
        val picture = Bitmap.createBitmap(1040, 808, Bitmap.Config.ARGB_8888)
        val stage = Canvas(picture)
        val cell = Bitmap.createBitmap(424, 284, Bitmap.Config.ARGB_8888)
        val pane = Canvas(cell)
        val pixels = IntArray(cell.width * cell.height)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val gait = CompanionMotion().apply { reserveOpeningPause(8f) }
        val cases = listOf(
            Triple(PetType.CORGI, "INVITE", "Corgi   /   Invitación de juego"),
            Triple(PetType.GINGER, "groom", "Ginger   /   Aseo"),
            Triple(PetType.LUMI, "front_social", "Lumi   /   Saludo"),
            Triple(PetType.LUMI, "play", "Lumi   /   Magia")
        )
        var sequence = 0
        try {
            File(out, "references.tsv").bufferedWriter().use { log ->
                log.appendLine("clip\tstage\tlook\tfirst\tsamples\tdistinct\tmin_margin")
                for ((pet, clip, name) in cases) {
                    val lookName = when (pet) {
                        PetType.CORGI -> "Explorador"
                        PetType.GINGER -> "Coquette"
                        else -> "Guardián Astral"
                    }
                    val variants = PetStage.entries.flatMap { age -> listOf(age to false, age to true) }
                    val actors = variants.map { (age, look) ->
                        HomeLocomotion.load(context, pet, age, explorerEnabled = look && pet == PetType.CORGI,
                            coquetteEnabled = look && pet == PetType.GINGER, astralEnabled = look && pet == PetType.LUMI)
                            .also { bank ->
                                check((bank.explorer != null || bank.astral != null || bank.coquette != null) == look)
                            }
                    }
                    val tracks = actors.map { mutableSetOf<Int>() }
                    val margins = IntArray(actors.size) { cell.height }
                    val frameHashes = IntArray(actors.size)
                    try {
                        val duration = actors.map { it.clipDurationSeconds(clip) }.distinct().single()
                        check(duration > 0)
                        val length = (duration * 25).roundToInt()
                        val start = sequence
                        repeat(length + 10) { sample ->
                            val t = min(sample, length - 1) / 25f
                            picture.eraseColor(0xff162f2e.toInt())
                            stage.label("PIXELPALS    /    GESTOS ACTUALES EN INICIO", 36f, 35f, 18f, 0xff9fdfbe, true)
                            stage.label(name, 36f, 80f, 34f, 0xfffff6dc, true)
                            stage.label("Bebé", 36f, 133f, 22f, 0xffffffff, true)
                            stage.label(if (pet == PetType.GINGER) "Adulta" else "Adulto", 538f, 133f, 22f, 0xffffffff, true)
                            for ((i, actor) in actors.withIndex()) {
                                val (age, dressed) = variants[i]
                                val x = if (age == PetStage.BABY) 36f else 538f
                                val y = if (dressed) 462f else 152f
                                stage.drawRoundRect(x, y, x + 466f, y + 297f, 20f, 20f, color(0xff2e4650))
                                stage.label(if (dressed) lookName else "Original", x + 18f, y + 31f, 19f, 0xffdae8db, true)
                                cell.eraseColor(Color.TRANSPARENT)
                                val size = 222f * PetArtworkScale.growthScale(pet, age)
                                val box = RectF(212f - size / 2f, 263f - size, 212f + size / 2f, 263f)
                                actor.draw(pane, paint, box, gait, reduced = false, poseClip = clip,
                                    poseSeconds = t, effectSeconds = t, bond = 70)
                                cell.getPixels(pixels, 0, cell.width, 0, 0, cell.width, cell.height)
                                frameHashes[i] = pixels.contentHashCode()
                                tracks[i].add(frameHashes[i])
                                var visible = 0
                                for (j in pixels.indices) if (pixels[j] ushr 24 >= 96) {
                                    val px = j % cell.width
                                    val py = j / cell.width
                                    margins[i] = minOf(margins[i], minOf(px, cell.width - 1 - px), minOf(py, cell.height - 1 - py))
                                    visible++
                                }
                                check(visible > 1250)
                                stage.drawBitmap(cell, x + 21f, y + 10f, paint)
                            }
                            check(frameHashes[0] != frameHashes[1] && frameHashes[2] != frameHashes[3])
                            stage.drawRoundRect(36f, 778f, 1004f, 785f, 3f, 3f, color(0xff41665c))
                            stage.drawRoundRect(36f, 778f, 36f + 968f * min(1f, (sample + 1f) / length),
                                785f, 3f, 3f, color(0xffefc473))
                            File(out, (sequence++).toString().padStart(4, '0') + ".jpg").outputStream().use {
                                check(picture.compress(Bitmap.CompressFormat.JPEG, 95, it))
                            }
                        }
                        variants.forEachIndexed { i, (age, look) ->
                            log.appendLine(listOf(clip, age.id, look, start, length, tracks[i].size, margins[i]).joinToString("\t"))
                            check(margins[i] > 1 && tracks[i].size >= 2) { "$clip $age $look margin=${margins[i]} frames=${tracks[i].size}" }
                        }
                    } finally {
                        actors.forEach { it.releasePrivateRest() }
                    }
                }
            }
        } finally {
            picture.recycle()
            cell.recycle()
        }
    }

    private fun drafts(pet: PetType): List<ColorMatrix> {
        // Mix luminance into each channel. Keep the warm and cool endpoints separate.
        fun mix(sat: Float, r: Float, g: Float, b: Float, red: Float, green: Float, blue: Float) =
            ColorMatrix().apply {
                setSaturation(sat)
                postConcat(ColorMatrix(floatArrayOf(r,0f,0f,0f,red, 0f,g,0f,0f,green, 0f,0f,b,0f,blue, 0f,0f,0f,1f,0f)))
            }
        return listOf(
            mix(.47f, 1.01f, .98f, .95f, 18f, 4f, -2f),
            mix(if (pet == PetType.DIABLILLO) .76f else .32f, 1.02f, .97f, .78f, -11f, 7f, 57f),
            mix(.84f, .97f, .88f, .75f, 44f, 23f, 23f)
        )
    }

    /** Identical poses with neutral light. No candidate ID is added to the application. */
    @Test fun blindTintSamples(): Unit = runBlocking {
        allowed()
        val destination = File(output, "colours").apply { mkdirs() }
        val manifest = File(destination, "manifest.csv")
        manifest.writeText("pet,stage,index,tint\n")
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val current = CosmeticCatalog.all(context).filter { it.effect is com.pixelpals.app.data.catalog.CosmeticEffect.TintEffect }
        check(current.size == 8)
        val names = listOf("original", "T01", "T02", "T03") + current.map { it.id }
        val unit = 192
        for (pet in PetType.entries) {
            val filters = listOf(null) + drafts(pet) + current.map {
                (it.effect as com.pixelpals.app.data.catalog.CosmeticEffect.TintEffect).toColorMatrix(pet)
            }
            for (stage in PetStage.entries) {
                val pose = renderExtraPose(context, pet, stage)
                val page = Bitmap.createBitmap(unit * 4, unit * 3, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(page)
                val scale = 172f * PetArtworkScale.growthScale(pet, stage) / max(pose.width, pose.height)
                val w = pose.width * scale / 2
                val h = pose.height * scale / 2
                for ((i, matrix) in filters.withIndex()) {
                    val x = (i % 4 + .5f) * unit
                    val y = (i / 4 + .5f) * unit
                    paint.colorFilter = matrix?.let { ColorMatrixColorFilter(it) }
                    canvas.drawBitmap(pose, null, RectF(x - w, y - h, x + w, y + h), paint)
                    manifest.appendText("$pet,$stage,$i,${names[i]}\n")
                }
                File(destination, "$pet-$stage.png").outputStream().use {
                    check(page.compress(Bitmap.CompressFormat.PNG, 100, it))
                }
                page.recycle()
            }
        }
    }

    @Test fun draftTints(): Unit = runBlocking {
        allowed()
        val sheet = Bitmap.createBitmap(1616, 1720, Bitmap.Config.ARGB_8888)
        val c = Canvas(sheet)
        val columns = listOf("Original", "Cacao suave", "Tinta azul", "Melocotón", "Aguamarina", "Rosa", "Atardecer")
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        c.drawColor(0xfffaf5eb.toInt())
        c.label("PIXELPALS    /    ESTUDIO DE COLOR", 25f, 42f, 22f, 0xff427363, true)
        c.label("Tres tintes en prueba", 23f, 101f, 48f, 0xff24392e, true)
        for ((i, title) in columns.withIndex()) {
            c.label(title, 163f + i * 208, 164f, 23f, if (i in 1..3) 0xffaa4c28 else 0xff52675e, true)
        }
        for ((index, pet) in (species + listOf(PetType.DIABLILLO, PetType.YUKI)).withIndex()) {
            val filters = listOf(null) + drafts(pet) +
                listOf("tint_aqua", "tint_rose", "tint_sunset").map {
                    (requireNotNull(CosmeticCatalog.findById(context, it)).effect as
                        com.pixelpals.app.data.catalog.CosmeticEffect.TintEffect).toColorMatrix(pet)
                }
            for (stage in PetStage.entries) {
                val pose = renderExtraPose(context, pet, stage)
                val top = 184f + (2 * index + stage.ordinal) * 151
                val side = 134f * PetArtworkScale.growthScale(pet, stage)
                c.label(pet.name, 24f, top + 68, 18f, 0xff24392e, true)
                c.label(if (stage == PetStage.ADULT) "Adulto" else "Bebé", 24f, top + 94, 18f, 0xff53665d)
                for ((i, matrix) in filters.withIndex()) {
                    val left = 147f + i * 208
                    c.drawRoundRect(left, top, left + 201, top + 145, 12f, 12f,
                        color(if (i in 1..3) 0xfff2e4d6 else 0xffe8e9df))
                    val scale = side / max(pose.width, pose.height)
                    val w = pose.width * scale / 2
                    val h = pose.height * scale / 2
                    paint.colorFilter = matrix?.let { ColorMatrixColorFilter(it) }
                    c.drawBitmap(pose, null, RectF(left + 100 - w, top + 73 - h, left + 100 + w, top + 73 + h), paint)
                }
            }
        }
        File(output, "tints.png").outputStream().use { check(sheet.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        sheet.recycle()
    }
}
