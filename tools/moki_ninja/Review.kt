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
private val names = "M4 M5 M6 M7 M8 M9 M10 M11 G1 G2 G3 M0 M13 M14 M15 M16 C16 C17 C18 C19".split(" ")
private fun BufferedImage.cell(i: Int, cols: Int = 4) =
    getSubimage(i % cols * SIDE, i / cols * SIDE, SIDE, SIDE)

private fun BufferedImage.tip(): Pair<Int, Double> {
    for (x in SIDE-1 downTo 260) {
        val ys = (0 until SIDE).filter { y ->
            val px = getRGB(x, y)
            px ushr 24 > 120 && (px ushr 16 and 255) > 1.3 * (px ushr 8 and 255)
        }
        if (ys.isNotEmpty()) return x to (ys.first()+ys.last())/2.0
    }
    error("Falta la lengua")
}

private fun verify(sheet: BufferedImage, baby: Boolean, csv: java.io.PrintWriter): List<Rectangle> {
    val age = if (baby) "bebe" else "adulto"
    val asset = "app/src/main/assets/pets/moki/" + (if (baby) "baby/" else "")
    val base = ImageIO.read(File(asset+"moki_sheet_v1.png"))
    check(sheet.width == 4*SIDE && sheet.height == 5*SIDE)
    var lastHeight = SIDE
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
        check(regions == 1 && pad >= 8) { "$age $name, margen $pad, regiones $regions" }
        if (i in 0..4 || i in 8..11 || i >= 16) check(b == 300)
        if (i == 7) check(abs(r-300) <= 1)
        if (i >= 16) { check(b-t < lastHeight); lastHeight = b-t }
        var tips = ",,,"
        if (i == 13 || i == 14) {
            val (x,y) = img.tip()
            val (u,v) = base.cell(i+1, 5).tip()
            check(x == u && abs(y-v) <= .5)
            tips = "$u,$v,$x,$y"
        }
        csv.println("$age,$name,$l,$t,$r,$b,$pad,$regions,$tips")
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
private const val FLOOR = 296
private const val EDGE = 528
private val turn = listOf(8,9,10,9,8)
private data class Shot(val id:Int, val title:String, val x:Double=308.0, val up:Double=0.0,
                        val mirror:Boolean=false, val angle:Double=0.0)

private class Study(val stage:PetStage, val sheet:BufferedImage) {
    val baby = stage == PetStage.BABY
    val growth = PetArtworkScale.growthScale(PetType.MOKI,stage)
    private val seen = Array(2) { mutableSetOf<Pair<Int,Int>>() }
    private val scene = MokiMotionController(density=1f, growth=growth)
    private val desktopSize = 216f*growth
    private val track: MokiPose
    lateinit var bounds: List<Rectangle>
    private val rest: List<Int>
    init {
        // La misma distancia libre en ambas pistas, descontando el radio y el margen.
        scene.updateViewport((364+desktopSize*.86f).roundToInt(), 820, desktopSize)
        track = scene.settleAtBottom(1000f)
        scene.settleAtBottom(track.x-276f)
        repeat(150) { if (scene.mode == MokiMode.PERCH) scene.update(1f/FPS) }
        val root = if (baby) "app/src/main/assets/pets/moki/baby" else "app/src/carePreview/assets/pets/moki"
        val json = File(root,"care_v1.json").readText().replace(Regex("\\s"),"")
        val clip = json.substringAfter("\"id\":\"rest\",").substringBefore('}')
        check("\"frameDurationMs\":500" in clip)
        rest = clip.substringAfter('[').substringBefore(']').split(',').map(String::toInt)
        check(rest.all { it in 16..19 })
    }
    private fun home(time:Double):Shot {
        val duration = TURN_SECONDS.toDouble()
        val back = time-2.40-duration
        val size = CompanionRestPreview.HOME_ACTOR_SIZE * growth
        fun walking(travel:Double, x:Double, left:Boolean):Shot {
            val step = (HomeGait.cycles(PetType.MOKI,travel.toFloat(),size)*4).toInt()%4
            return Shot(step, if(left) "Vuelta" else "Marcha", x, mirror=left)
        }
        fun pivot(u:Double, x:Double, left:Boolean):Shot {
            val k = (u/duration*5).toInt().coerceIn(0,4)
            return Shot(turn[k],"Giro",x,mirror=if(k == 2) false else left.xor(k>2))
        }
        return when {
            time < 2.40 -> walking(120*time,160+120*time,false)
            back < 0 -> pivot(time-2.40,448.0,false)
            back < 1.40 -> walking(100*back,448-100*back,true)
            back < 1.40+duration -> pivot(back-1.40,308.0,true)
            else -> Shot(11,"Pausa")
        }
    }

    private fun desktop():Shot {
        val p = scene.update(1f/FPS)
        val mode = when {
            p.frameIndex in 8..11 -> "Esquina"
            p.surface == MokiSurface.RIGHT -> "Trepada"
            else -> "Marcha"
        }
        // El controlador se queda en la esquina. La silueta cambia mientras gira.
        // Reservar el largo de la cola al llegar en horizontal y al salir en vertical.
        val index = p.frameIndex-4
        val corner = index in 4..7
        val climbing = p.rotationDegrees == -90f
        val contactX = when {
            corner -> bounds[index].maxX
            climbing -> 300.0
            else -> bounds[4].maxX
        }
        val contactY = when {
            corner -> bounds[index].maxY
            climbing -> max(bounds[7].maxY, SIDE - bounds.take(4).minOf { it.minX })
            else -> 300.0
        }
        val unit = desktopSize / 384.0
        return Shot(index,mode,EDGE-(contactX-192)*unit+(p.x-track.x),
            track.y-p.y+(contactY-300)*unit,angle=p.rotationDegrees.toDouble())
    }

    private fun shot(frame:Int, desk:Boolean):Shot {
        val time = frame.toDouble()/FPS
        if (time < 5) return if (desk) desktop() else home(time)
        // Corte editorial tras la subida. Inicio de la toma de lengua en suelo plano.
        if (time < 8) {
            val sec = ((frame-250)%75).toFloat()/FPS
            if (sec < .32f || sec >= 1.04f) return Shot(11,"Atención")
            return Shot(mokiStrikeFrame(sec-.32f)-1,"Lengua")
        }
        val t = time-8
        if (t >= 6.2) return Shot(11,"En alerta")
        if (t >= 5) {
            val idx = ((frame-650)/20).coerceIn(0,2)
            return Shot(18-idx,"Despertar")
        }
        val id = if (desk) rest[(t*2).toInt()] else 16+(t/.4).toInt().coerceAtMost(2)
        return Shot(id,"Descanso")
    }

    fun render(g: Graphics2D, row:Int, frame:Int) {
        val desk = row == 1
        val p = shot(frame,desk)
        val group = when {
            p.angle != 0.0 -> 2
            p.mirror -> 1
            else -> 0
        }
        seen[row].add(p.id to group)
        val size = if (desk) desktopSize.toDouble() else 269.0*growth
        val unit = size / SIDE
        val base = if (p.id in 12..15) bounds[p.id].maxY else 300.0
        val transform = g.transform
        g.translate(p.x,FLOOR-(base-192)*unit-p.up)
        g.rotate(Math.toRadians(p.angle))
        g.scale(if (p.mirror) -unit else unit,unit)
        g.translate(-192,-192)
        val local = transform.createInverse().apply { concatenate(g.transform) }
        val limits = local.createTransformedShape(bounds[p.id]).bounds2D
        val right = if (desk && frame < 250) EDGE else 604
        check(limits.minX >= 0 && limits.minY >= 0 && limits.maxX <= right+.01 && limits.maxY <= FLOOR+.01) {
            "$stage $frame $p $limits"
        }
        g.drawImage(sheet.cell(p.id),0,0,null)
        g.transform = transform
        g.label(p.title,24,36,19,if (desk) 0xf6cc86 else 0x166158)
        g.label(if (desk) "ESCRITORIO" else "INICIO",24,332,14,if(desk) 0xadccc4 else 0x51736c)
        g.label(names[p.id],542,332,15,if (desk) 0xadccc4 else 0x51736c)
    }

    fun verifyCoverage() {
        val home = (0..3)+(8..18)
        val desk = (0..7)+(11..19)
        check(seen[0].map { it.first }.containsAll(home))
        check(seen[1].map { it.first }.containsAll(desk))
        check((0..3).all { it to 2 in seen[1] && it to 1 in seen[0] })
        check((8..9).all { it to 1 in seen[0] })
        System.err.println("$stage · Inicio ${seen[0].size} · Escritorio ${seen[1].size} combinaciones")
    }
}

private fun background():BufferedImage {
    val image = BufferedImage(1280,824,BufferedImage.TYPE_3BYTE_BGR)
    val g = image.createGraphics()
    g.quality()
    g.color = Color(0xf4f0e5); g.fillRect(0,0,1280,824)
    g.label("Moki",31,54,38,0x0b4139)
    g.label("Ninja de Bambú",129,54,38,0x1b7161)
    g.label("PIXELPALS    /    ESTUDIO DE MOVIMIENTO     +     02",35,79,13,0xa3432a)
    g.label("BEBÉ",520,64,18,0x126052)
    g.label("ADULTO",1126,64,18,0x126052)
    for (x in listOf(26,650)) for (y in listOf(99,458)) {
        val desk = y>400
        g.color = Color(if (desk) 0x192a38 else 0xfffdf7)
        g.fillRoundRect(x,y,604,345,28,28)
        g.color = Color(if (desk) 0x547176 else 0xd5dacf)
        g.drawLine(x+24,y+FLOOR,x+580,y+FLOOR)
        if (desk) g.drawLine(x+EDGE,y+30,x+EDGE,y+FLOOR)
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
        csv.println("edad,pose,x0,y0,x1,y1,margen,regiones,x_original,y_original,x_ninja,y_ninja")
        val (small,big) = stages.map { study ->
            study.bounds = verify(study.sheet,study.baby,csv)
            study.bounds.map { max(it.width,it.height) }
        }
        check(small.indices.all { small[it]*stages[0].growth < big[it] })
    }
    val bg = background()
    val frame = BufferedImage(bg.width,bg.height,bg.type)
    for (i in 0 until 750) {
        val g = frame.createGraphics()
        g.quality()
        g.drawImage(bg,0,0,null)
        for ((col,stage) in stages.withIndex()) for(row in 0..1) {
            val panel = g.create(26+624*col,99+359*row,604,345) as Graphics2D
            stage.render(panel,row,i)
            panel.dispose()
        }
        g.color = Color(0xcf6038); g.fillRect(26,811,(1228*(i+1))/750,3)
        g.dispose()
        if (i == 177) ImageIO.write(frame,"png",File(out,"previa.png"))
        System.out.write((frame.raster.dataBuffer as DataBufferByte).data)
    }
    System.out.flush()
    stages.forEach { it.verifyCoverage() }
}
