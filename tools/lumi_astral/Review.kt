import com.pixelpals.app.core.domain.PetType.LUMI
import com.pixelpals.app.core.motion.GroundGait
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.LumiOrb
import com.pixelpals.app.feature.home.*
import java.awt.*
import java.awt.image.BufferedImage
import java.awt.image.DataBufferByte
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.*

private val names = listOf("M4","M5","M6","M7","M8","M9","M10","M11","perfil","tres_cuartos",
    "frente","M32","flexion","M33","cola_baja","M34_35")
private data class Cell(val image: BufferedImage, val orb: Point?)
private data class Pose(val index: Int, val flip: Boolean, val x: Float, val action: String)

private fun measure(sheet: BufferedImage, stage: PetStage, index: Int, csv: Appendable): Cell {
    val image = sheet.getSubimage(index % 4 * 384, index / 4 * 384, 384, 384)
    val mask = Rectangle(0,0,-1,-1)
    val cyan = Rectangle(0,0,-1,-1)
    for (y in 0..383) for (x in 0..383) {
        val c = Color(image.getRGB(x,y), true)
        if (c.alpha == 0) continue
        check(x in 1..382 && y in 1..382)
        if (c.alpha > 12) mask.add(Point(x,y))
        // Exclude the eyes and brooch. On frontal poses the tail is occluded.
        val tail = when (index) {
            in 0..7 -> x < 166 && y < 200
            10 -> x > 300 || x < 84
            15 -> x > 155 && y > 266
            else -> x > 224
        }
        if (tail && c.alpha > 128 && c.green > 100 && c.blue > 115 &&
            c.green > c.red * 1.3 && c.blue > c.red * 1.3) cyan.add(Point(x,y))
    }
    val right = 383 - mask.maxX.toInt()
    val bottom = 383 - mask.maxY.toInt()
    val margin = minOf(mask.x, mask.y, right, bottom)
    check(margin >= 12 && bottom in 16..17) { "$stage $index margin=$margin bottom=$bottom" }
    val orb = if (index == 10) {
        check(cyan.isEmpty)
        null
    } else {
        check(cyan.width in 26..58 && cyan.height in 26..58) { "$stage $index $cyan" }
        Point(cyan.centerX.roundToInt(),cyan.centerY.roundToInt())
    }
    val base = when (index) {
        in 0..9 -> index + 4
        11 -> 32
        13 -> 33
        15 -> 34
        else -> null
    }
    val deviation = base?.let {
        val old = LumiOrb.at(stage, it)
        hypot(old.u*384 - orb!!.x, old.v*384 - orb.y).roundToInt()
    }
    csv.appendLine(listOf(stage,names[index],margin,384-bottom,orb?.x,orb?.y,deviation)
        .joinToString(",") { it?.toString().orEmpty() })
    return Cell(image,orb)
}

// Durations in ms. Native turn duration is divided into five drawings for the outfit.
private fun pose(ms: Int, home: Boolean, growth: Float, turnMs: Int, sleepMs: Int): Pose {
    val size = CompanionRestPreview.HOME_ACTOR_SIZE * growth
    val stride = if (home) 1f / HomeGait.cycles(LUMI, 1f, size) else desktopStride(238f,growth)
    val turns = if (home) (TURN_SECONDS * 1000).roundToInt() else turnMs
    val runs = if (home) 3 else 2
    val leg = runs * stride / 2
    val second = ms - 2520 - turns
    if (ms < 2520 || second in 0..1259) {
        val back = second >= 0
        val distance = if (back) leg * GroundGait.cruiseProgress(second.toFloat(),1260f,120f)
            else 2 * leg * GroundGait.cruiseProgress(ms.toFloat(),2520f,120f)
        val cycles = if (home) HomeGait.cycles(LUMI,distance,size) else GroundGait.phase(distance,stride)
        return Pose((cycles*8).toInt()%8,back,if (back) leg-distance else distance-leg,"Marcha")
    }
    if (second < 0) {
        val part = (ms-2520)*5/turns
        return Pose(10-abs(part-2),part<2,leg,"Giro")
    }
    val rest = second - 1660
    val wake = rest - sleepMs*4
    val step = if (home) (WAKE_SECONDS * 250).roundToInt() else (WAKE_FRAME_DURATION_SECONDS*1000).roundToInt()
    val index = when {
        rest < 0 -> 9
        rest < sleepMs-240 -> 11
        rest < sleepMs -> 12
        rest < 2*sleepMs-220 -> 13
        rest < 2*sleepMs -> 14
        wake < 2*step -> 15
        wake < 2*step + step/2 -> 14
        wake < 3*step -> 13
        wake < 3*step + step/2 -> 12
        wake < 4*step -> 11
        else -> 9
    }
    return Pose(index,false,0f,when {
        index == 9 -> "En calma"
        wake < 0 -> "Descanso"
        else -> "Despertar"
    })
}

private fun draw(g: Graphics2D, row: Int, column: Int, p: Pose, cell: Cell, stage: PetStage) {
    val home = row == 0
    val w = if (home) CompanionRestPreview.HOME_ACTOR_SIZE * PetArtworkScale.growthScale(LUMI,stage)
        else 238f * PetArtworkScale.forPet(LUMI,stage)
    val x = (320 + column*640 + p.x - w/2).roundToInt()
    val floor = 343 + row*350
    val y = (floor - 368*w/384).roundToInt()
    val side = w.roundToInt()
    check(x >= column*640 && x+side <= (column+1)*640)
    if (column == 0) {
        g.color = if (home) Color(0x36405a) else Color(0xffda96)
        g.font = Font("SansSerif",Font.BOLD,17)
        g.drawString((if (home) "INICIO" else "ESCRITORIO") + "   /   " + p.action, 24, 93+row*330)
    }
    g.drawImage(cell.image,if (p.flip) x+side else x,y,if (p.flip) -side else side,side,null)
    cell.orb?.let {
        val cx = x + (if (p.flip) 383-it.x else it.x)*side/384f
        val cy = y + it.y*side/384f
        val r = side*.11f
        g.paint = RadialGradientPaint(cx,cy,r,floatArrayOf(0f,1f),
            arrayOf(Color(122,253,255,90),Color(84,224,255,0)))
        g.fillOval((cx-r).toInt(),(cy-r).toInt(),(r*2).toInt(),(r*2).toInt())
    }
}

fun main(args: Array<String>) {
    val csv = StringBuilder("etapa,pose,margen_px,base_exclusiva_px,orbe_x,orbe_y,distancia_orbe_base_px\n")
    val banks = PetStage.entries.map { stage ->
        val baby = stage == PetStage.BABY
        val file = if (baby) "arte-bebe.png" else "arte-adulto.png"
        val sheet = ImageIO.read(File(args[0],file))
        check(sheet.width == 1536 && sheet.height == 1536)
        List(16) { measure(sheet,stage,it,csv) }
    }
    for (bank in banks) {
        val walk = bank.take(8).map { checkNotNull(it.orb) }
        check((walk + walk.first()).zipWithNext().all { (a,b) -> a.distance(b) <= 10 })
        val tail = bank.drop(11).map { checkNotNull(it.orb) }
        check(tail.zipWithNext().all { (a,b) -> b.y >= a.y && a.distance(b) <= 100 })
    }
    File(args[1],"medidas.csv").writeText(csv.toString())
    val times = listOf("baby/","").map { dir ->
        val json = File("app/src/main/assets/pets/lumi/"+dir+"lumi_motion_v2.json").readText()
        fun duration(clip: String): Int {
            val block = json.substringAfter("\"id\": \"$clip\"").substringBefore('}')
            check(block.substringAfter('[').substringBefore(']').split(',').size == 4)
            return block.substringAfter("\"frameDurationMs\":").trim().substringBefore(',').toInt()
        }
        duration("turn")*4 to duration("sleep")
    }.distinct().single()
    val canvas = BufferedImage(1280,720,BufferedImage.TYPE_3BYTE_BGR)
    val preview = BufferedImage(960,660,BufferedImage.TYPE_INT_RGB)
    val poster = preview.createGraphics()
    poster.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON)
    poster.color = Color(0x191c35)
    poster.fillRect(0,0,960,660)
    poster.color = Color(0xffda96)
    poster.font = Font("SansSerif",Font.BOLD,19)
    for ((c,title) in listOf("Marcha","Giro","Descanso").withIndex())
        poster.drawString(title,c*320+160-poster.fontMetrics.stringWidth(title)/2,37)
    val keyframes = listOf(860,2680,9540)
    val seen = List(4) { mutableSetOf<Pair<Int,Boolean>>() }
    for (ms in 0 until 14400 step 20) {
        val g = canvas.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.color = Color(0x191c35)
        g.fillRect(0,0,1280,720)
        g.color = Color(0xfaf2e4)
        g.fillRect(0,60,1280,310)
        g.font = Font("SansSerif",Font.BOLD,21)
        g.drawString("LUMI    /    GUARDIÁN ASTRAL",24,38)
        g.drawString("Bebé",520,38)
        g.drawString("Adulto",1140,38)
        g.color = Color(0xafa3a1)
        g.drawLine(20,343,1260,343)
        g.color = Color(0x535575)
        g.drawLine(20,693,1260,693)
        g.drawLine(640,60,640,719)
        for (row in 0..1) for ((col,stage) in PetStage.entries.withIndex()) {
            val p = pose(ms,row==0,PetArtworkScale.growthScale(LUMI,stage),times.first,times.second)
            seen[row*2+col].add(p.index to p.flip)
            draw(g,row,col,p,banks[col][p.index],stage)
            if (row == 0 && ms in keyframes) {
                val left = keyframes.indexOf(ms)*320
                val top = 60+300*col
                val sx = (col*640 + 160 + p.x).roundToInt()
                poster.color = Color(0xfaf2e4)
                poster.fillRect(left,top,320,300)
                poster.drawImage(canvas,left,top+40,left+320,top+289,sx,94,sx+320,343,null)
                poster.color = Color(0xafa3a1)
                poster.drawLine(left,top+289,left+319,top+289)
                if (left == 0) {
                    poster.color = Color(0x36405a)
                    poster.drawString(if (col == 0) "Bebé" else "Adulto",14,top+28)
                }
            }
        }
        g.dispose()
        System.out.write((canvas.raster.dataBuffer as DataBufferByte).data)
    }
    val expected = (0..15).map { it to false } + (0..9).map { it to true }
    check(seen.all { it == expected.toSet() }) { seen.toString() }
    poster.dispose()
    ImageIO.write(preview,"png",File(args[1],"previa.png"))
    System.out.flush()
    check(!System.out.checkError())
}
