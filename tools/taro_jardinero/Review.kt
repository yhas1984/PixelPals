import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.*
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.feature.home.*
import java.awt.*
import java.awt.image.BufferedImage
import java.awt.image.DataBufferByte
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.*

private const val SIDE = 384
private val names = (0..7).map { "M"+(4+it) } + (1..4).map { "G$it" } +
    (16..23).map { "M$it" } + (32..35).map { "M$it" }
private fun BufferedImage.cell(i: Int, cols: Int = 4) =
    getSubimage(i % cols * SIDE, i / cols * SIDE, SIDE, SIDE)

private fun verify(sheet: BufferedImage, baby: Boolean, csv: java.io.PrintWriter): List<Rectangle> {
    val age = if (baby) "bebe" else "adulto"
    check(sheet.width == 4*SIDE && sheet.height == 6*SIDE)
    val queue = IntArray(SIDE*SIDE)
    return names.mapIndexed { i, name ->
        val img = sheet.cell(i)
        var l = SIDE; var t = SIDE; var r = 0; var b = 0
        val mask = BooleanArray(queue.size)
        for (y in 0 until SIDE) for (x in 0 until SIDE) {
            val a = img.getRGB(x,y) ushr 24
            if (a == 0) continue
            check(x in 1..382 && y in 1..382)
            if (a <= 12) continue
            mask[y*SIDE+x] = true
            l = min(l,x); r = max(r,x+1); t = min(t,y); b = max(b,y+1)
        }
        var regions = 0
        for (start in mask.indices) if (mask[start]) {
            regions++
            var end = 1; var head = 0
            queue[0] = start; mask[start] = false
            while (head < end) {
                val p = queue[head++]
                for (dy in -1..1) for (dx in -1..1) {
                    val q = p+dy*SIDE+dx
                    if (mask[q]) { mask[q] = false; queue[end++] = q }
                }
            }
        }
        val pad = minOf(l,t,SIDE-r,SIDE-b)
        check(regions == 1 && pad >= 10) { "$age $name, margen $pad, regiones $regions" }
        check(b == 368) { "$age $name · apoyo en $b" }
        csv.println("$age,$name,$l,$t,$r,$b,$pad,$regions")
        Rectangle(l,t,r-l,b-t)
    }
}

private fun Graphics2D.quality() {
    setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
    setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
    setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
}

private fun Graphics2D.label(s: String, x: Int, y: Int, size: Int, ink: Int) {
    font = Font("Lato", Font.BOLD, size)
    color = Color(ink)
    drawString(s, x, y)
}

private const val FPS = 50
private const val TOTAL = FPS * 18
private const val FLOOR = 296
private const val ORIGIN = 235.0
private data class Shot(val id:Int, val title:String, val x:Double=ORIGIN, val mirror:Boolean=false)

private class Study(val stage:PetStage, val sheet:BufferedImage) {
    val baby = stage == PetStage.BABY
    val growth = PetArtworkScale.growthScale(PetType.TARO,stage)
    private val seen = Array(2) { mutableSetOf<Pair<Int,Boolean>>() }
    lateinit var bounds: List<Rectangle>
    private val homeSize = CompanionRestPreview.HOME_ACTOR_SIZE * growth
    private val desktopSize = 240.0 * PetArtworkScale.forPet(PetType.TARO,stage)
    private val root = "app/src/main/assets/pets/taro/" + if(baby) "baby/" else ""
    private val json = File(root+"taro_motion_v2.json").readText().filterNot(Char::isWhitespace)
    private fun duration(id:String, indices:IntRange):Int {
        val clip = json.substringAfter("\"id\":\"$id\",").substringBefore('}')
        check("\"frames\":["+indices.joinToString(",")+"]" in clip)
        return clip.substringAfter("\"frameDurationMs\":").takeWhile(Char::isDigit).toInt()
    }
    private val stride = WALK_SPEED_PIXELS_PER_SECOND * duration("walk",4..11) * 8 / 1000
    private val turnMs = 4*duration("turn",12..15)
    private val hide = duration("hide",16..19)
    private val peek = duration("peek",20..23)
    private val sleep = duration("sleep",32..35)

    private fun shot(ms:Int, desk:Boolean):Shot {
        val speed = if (desk) MOTION_SPEED_MULTIPLIER else 1f
        val turn = if(desk) (turnMs/speed).roundToInt() else (TURN_SECONDS*1000).roundToInt()
        val walk = 2580
        val leg = walk + turn
        if(ms < 2*leg) {
            val left = ms >= leg
            val elapsed = ms % leg
            val distance = if(desk) WALK_SPEED_PIXELS_PER_SECOND * speed * 2.4 else 210.0
            if (elapsed < walk) {
                val travel = distance * GroundGait.cruiseProgress(elapsed/1000f,walk/1000f,.18f)
                val cycles = if(desk) GroundGait.phase(travel.toFloat(),stride*growth)
                             else HomeGait.cycles(PetType.TARO,travel.toFloat(),homeSize)
                return Shot((cycles*8).toInt()%8,if(left)"Vuelta" else "Marcha",
                    ORIGIN + if(left) distance-travel else travel, left)
            }
            // Siete exposiciones a partir de cuatro vistas, con un único frente simétrico.
            val i = (elapsed-walk)*7/turn
            return Shot(11-abs(i-3),"Giro",ORIGIN + if(left) 0.0 else distance,
                        if(i==3) false else left.xor(i>3))
        }
        val shell = ((ms-6600)*speed).roundToInt()
        val emerge = shell - hide*4 - 400
        val rest = ((ms-10000)*speed).roundToInt()
        return when {
            shell<0 -> Shot(8,"Pausa")
            shell<4*hide -> Shot(12+shell/hide,"Entrada")
            emerge<0 -> Shot(15,"A resguardo")
            emerge<4*peek -> Shot(16+emerge/peek,"Salida")
            rest<0 -> Shot(19,"De nuevo fuera")
            ms<16400 -> Shot(20+min(3,rest/sleep),"Descanso")
            ms<17600 -> Shot(22-(ms-16400)/400,"Despertar")
            else -> Shot(8,"En calma")
        }
    }

    fun render(g: Graphics2D, row:Int, frame:Int) {
        val desk = row == 1
        val p = shot(frame*1000/FPS,desk)
        seen[row].add(p.id to p.mirror)
        val unit = (if(desk) desktopSize else homeSize*.963) / SIDE
        val transform = g.transform
        g.translate(p.x,FLOOR.toDouble())
        g.scale(if (p.mirror) -unit else unit,unit)
        g.translate(-192,-368)
        val local = transform.createInverse().apply { concatenate(g.transform) }
        val limits = local.createTransformedShape(bounds[p.id]).bounds2D
        check(limits.minX >= 0 && limits.minY >= 0 && limits.maxX <= 604 && abs(limits.maxY-FLOOR)<.01) {
            "$stage $frame $p $limits"
        }
        g.drawImage(sheet.cell(p.id),0,0,null)
        g.transform = transform
        g.label(p.title,24,36,19,if (desk) 0xf6cc86 else 0x166158)
        g.label(if (desk) "ESCRITORIO" else "INICIO",24,332,14,if(desk) 0xadccc4 else 0x51736c)
        g.label(names[p.id],542,332,15,if (desk) 0xadccc4 else 0x51736c)
    }

    fun verifyCoverage() {
        for (row in seen) {
            check((0..23).all { it to false in row })
            check((0..10).all { it to true in row })
        }
        System.err.println("$stage · Inicio ${seen[0].size} · Escritorio ${seen[1].size} combinaciones")
    }
}

private fun background():BufferedImage {
    val image = BufferedImage(1280,824,BufferedImage.TYPE_3BYTE_BGR)
    val g = image.createGraphics()
    g.quality()
    g.color = Color(0xf4f0e5); g.fillRect(0,0,1280,824)
    g.label("Taro",31,54,38,0x0b4139)
    g.label("Jardinero",129,54,38,0x1b7161)
    g.label("PIXELPALS    /    ESTUDIO DE MOVIMIENTO     +     02",35,79,13,0xa3432a)
    g.label("BEBÉ",520,64,18,0x126052)
    g.label("ADULTO",1126,64,18,0x126052)
    for (x in listOf(26,650)) for (y in listOf(99,458)) {
        val desk = y>400
        g.color = Color(if (desk) 0x192a38 else 0xfffdf7)
        g.fillRoundRect(x,y,604,345,28,28)
        g.color = Color(if (desk) 0x547176 else 0xd5dacf)
        g.drawLine(x+24,y+FLOOR,x+580,y+FLOOR)
    }
    g.dispose()
    return image
}

fun main(args:Array<String>) {
    val folder = File(args[0]); val out = File(args[1])
    val stages = listOf(PetStage.BABY to "bebe",PetStage.ADULT to "adulto").map { (age,file) ->
        Study(age,ImageIO.read(File(folder,"atlas-$file.png")))
    }
    File(out,"medidas.csv").printWriter().use { csv ->
        csv.println("edad,pose,x0,y0,x1,y1,margen,regiones")
        val (small,big) = stages.map { study ->
            study.bounds = verify(study.sheet,study.baby,csv)
            val walk = study.bounds.take(8)
            check(walk.maxOf { it.height } - walk.minOf { it.height } <= 6)
            check(walk.map { it.maxX }.distinct().size == 1)
            val outOfShell = study.bounds[19]
            val drowsy = study.bounds[20]
            check(abs(outOfShell.height-drowsy.height) <= 4 && abs(outOfShell.x-drowsy.x) <= 2)
            check(study.bounds.takeLast(4).zipWithNext().all { (a,b) -> a.height > b.height })
            study.bounds
        }
        check(small.indices.all { small[it].width*stages[0].growth < big[it].width &&
            small[it].height*stages[0].growth < big[it].height })
    }
    val bg = background()
    val frame = BufferedImage(bg.width,bg.height,bg.type)
    for (i in 0 until TOTAL) {
        val g = frame.createGraphics()
        g.quality()
        g.drawImage(bg,0,0,null)
        for ((col,stage) in stages.withIndex()) for(row in 0..1) {
            val panel = g.create(26+624*col,99+359*row,604,345) as Graphics2D
            stage.render(panel,row,i)
            panel.dispose()
        }
        g.color = Color(0xcf6038); g.fillRect(26,811,(1228*(i+1))/TOTAL,3)
        g.dispose()
        if (i == 137) ImageIO.write(frame,"png",File(out,"previa.png"))
        System.out.write((frame.raster.dataBuffer as DataBufferByte).data)
    }
    System.out.flush()
    stages.forEach { it.verifyCoverage() }
}
