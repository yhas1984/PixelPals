package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.BuildConfig
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.data.prefs.PetGrowthStore
import com.pixelpals.app.database.CompanionHomeEntity
import com.pixelpals.app.database.HomeDecorationEntity
import java.io.File
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import org.junit.Assume.assumeTrue
import org.junit.Test

/** The disposable variant registers the same two IDs in the store, grid and room. */
class BalanceRoomTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val arguments = InstrumentationRegistry.getArguments()
    private val pet = PetType.CORGI
    private val root by lazy { File(context.filesDir, "balance").apply { mkdirs() } }
    private val actor = HomeSceneView::class.java.getDeclaredField("motion").apply { isAccessible = true }
    private val inspect = HomeSceneView::class.java.getDeclaredField("actor").apply { isAccessible = true }

    private fun piece(id: String, x: Int, y: Int) = HomeDecorationEntity("corgi", id, x, y)
    private val bed = piece("linen_bed", 1, 1)
    private val chest = piece("treasure_box", 3, 1)
    private data class Setup(val label: String, val column: Int, val row: Int, val start: ToyPoint,
                             val extra: List<HomeDecorationEntity> = emptyList())
    private val cases = listOf(
        Setup("Cama", 4, 1, ToyPoint(142f, 561.5f), listOf(bed)),
        Setup("Otro lado", 2, 1, ToyPoint(158f, 668f), listOf(bed)),
        Setup("Sin paso", 2, 1, ToyPoint(500f, 650f), listOf(bed, chest)),
        Setup("Al fondo", 4, 0, ToyPoint(464f, 660f)),
        Setup("Delante", 0, 2, ToyPoint(548f, 647f)),
        Setup("Esquina", 1, 0, ToyPoint(160f, 650f)),
    )

    private fun tap(view: HomeSceneView, item: HomeDecorationEntity, cancelled: Boolean = false) {
        for (action in intArrayOf(MotionEvent.ACTION_DOWN,
                if (cancelled) MotionEvent.ACTION_CANCEL else MotionEvent.ACTION_UP)) {
            val event = MotionEvent.obtain(1000, if (action == MotionEvent.ACTION_DOWN) 1000 else 1090,
                action, HomeGrid.centerX(item.column), HomeGrid.centerY(item.row), 0)
            try { check(view.dispatchTouchEvent(event)) } finally { event.recycle() }
        }
    }

    private fun Bitmap.save(file: File, jpeg: Boolean = false) {
        file.outputStream().use {
            check(compress(if (jpeg) Bitmap.CompressFormat.JPEG else Bitmap.CompressFormat.PNG, 90, it))
        }
    }

    @Test fun physicalRoutes(): Unit = runBlocking {
        assumeTrue(BuildConfig.DEBUG && arguments.getString("toyStudy") == "true" &&
            context.packageName == "com.pixelpals.app.backupqaproducts" &&
            context.packageName == arguments.getString("disposablePackage"))
        val prefs = CompanionPreferences(context)
        prefs.reducedMotion = false
        prefs.restSchedule = prefs.restSchedule.copy(enabled = false, followDoNotDisturb = false)
        val look = checkNotNull(PetLook.forPet(pet))
        val log = File(root, "visits.tsv")
        val film = arguments.getString("film") == "true"
        log.writeText("stage\tlook\ttoy\tcase\tsteps\tfaceLeft\tcontact\tframes\tpeak\tblocked\n")
        val stageCanvas = Bitmap.createBitmap(1000, 760, Bitmap.Config.ARGB_8888)
        val board = Bitmap.createBitmap(2000, cases.size * 330, Bitmap.Config.ARGB_8888)
        val small = Bitmap.createBitmap(500, 380, Bitmap.Config.ARGB_8888)
        val page = Canvas(board)
        val crop = Canvas(small)
        val ink = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            color = 0xfff0ebd9.toInt()
            textSize = 21f
        }
        try {
            for (age in PetStage.entries) for (dressed in listOf(false, true)) {
                check(PetGrowthStore(context).debugSetStage(pet, age))
                if (dressed) check(look.prepare(context.assets, age))
                look.saveSelection(context, dressed)
                check(look.equipped() == dressed)
                val version = "${age}_${if (dressed) "look" else "base"}"
                for (id in listOf("toy_roly", "toy_spinner")) {
                    val definition = checkNotNull(DecorationCatalog.find(id))
                    check(definition.balanceToy != null)
                    val icon = checkNotNull(Home3dArtwork.loadPreview(context, pet, id))
                    check(icon.width == 256 && icon.height == 256)
                    icon.recycle()
                    board.eraseColor(0xff16312e.toInt())
                    val kind = if (id == "toy_roly") "Bellota" else "Peonza"
                    for ((index, scene) in cases.withIndex()) withContext(Dispatchers.Main) {
                        val item = piece(id, scene.column, scene.row)
                        val original = (scene.extra + item).sortedBy { it.row }
                        val key = "$kind / $version / ${scene.label}"
                        val view = HomeSceneView(context).apply {
                            layout(0, 0, 1000, 760)
                            reviewSeed = 376
                            reviewHour = 10
                            temperatureReader = { 25f }
                            placements = original
                        }
                        var warnings = 0
                        view.onToyObstructed = { warnings++ }
                        view.onObject = { error("Unprocessed toy tap $key") }
                        val canvas = Canvas(stageCanvas)
                        fun frame() { view.draw(canvas) }
                        fun take(column: Int, step: String) {
                            frame()
                            val x = column * 400f
                            val y = index * 330f
                            page.drawBitmap(stageCanvas, null, RectF(x, y + 26f, x + 399f, y + 329f), ink)
                            page.drawText(if (column == 0) "$kind · ${scene.label}" else step, x + 12f, y + 21f, ink)
                        }
                        try {
                            view.loadPet(pet, age)
                            view.home = CompanionHomeEntity("corgi")
                            view.setMemoryHistory(pet, emptyList())
                            val motion = actor.get(view) as CompanionMotion
                            motion.finishExcursion(false, scene.start.x, scene.start.y)
                            take(0, "Inicio")
                            tap(view, item, true)
                            check(view.requestedToy == null && view.objectPlay == null) { "Cancelled tap $key" }
                            tap(view, item)
                            val play = checkNotNull(view.objectPlay?.balance) { "Missing visit $key" }
                            val blocked = index == 2
                            check(play.joint != blocked && warnings == if (blocked) 1 else 0) { "Route $key" }
                            val route = play.route
                            if (index == 0) check(route!!.steps.size > 1)
                            if (index == 1 || index == 5) check(route!!.facesLeft) { "Wrong side $key" }
                            val barriers = ToyRoute.obstacles(item, original, age, view.signatureSpot)
                            val folder = if (film && index == 0) File(root, "$version-$id").apply { mkdirs() } else null
                            var count = 0
                            var contacts = 0
                            var peak = 0f
                            var last = scene.start
                            var middle = false
                            var response = false
                            var repeated = false
                            var frames = 0
                            while (view.objectPlay != null && count++ < 620) {
                                view.advanceScene(40)
                                val current = if (play.done) ToyPoint(motion.x, motion.y)
                                    else ToyPoint(motion.x + play.dx, motion.y + play.dy)
                                if (blocked) check(current == scene.start)
                                else check(barriers.none { it.crosses(last, current) }) { "Crossed $key $last $current" }
                                if (play.done) check(current.distance(last) < .1f)
                                last = current
                                if (!play.contacted) check(play.spin == 0f)
                                if (!middle && (blocked || play.posing || abs(current.x - 315f) < 4f)) {
                                    take(1, if (blocked) "Sin desplazamiento" else "Recorrido")
                                    middle = true
                                }
                                if (play.time == 0f || blocked && count == 2) {
                                    take(2, if (blocked) "Toque" else "Contacto")
                                    if (!blocked) {
                                        contacts++
                                        val drawn = inspect.get(view) as RectF
                                        check(abs(drawn.centerX() - route!!.contact.x) < .2f &&
                                            abs(drawn.bottom - route.contact.y) < .2f) { "Position $key $drawn vs $route" }
                                    }
                                }
                                if (!repeated && play.time >= .08f) {
                                    val saved = play.time
                                    tap(view, item)
                                    check(view.objectPlay?.balance === play && play.time == saved) { "Restart $key" }
                                    repeated = true
                                }
                                if (!response && play.time >= .20f) {
                                    take(3, "Respuesta")
                                    response = true
                                }
                                peak = maxOf(peak, abs(play.tilt))
                                if (folder != null && count % 2 == 0) {
                                    frame()
                                    crop.drawBitmap(stageCanvas, null, RectF(0f, 0f, 500f, 380f), ink)
                                    small.save(File(folder, "${frames++.toString().padStart(4,'0')}.jpg"), true)
                                }
                                if (count % 30 == 0) yield()
                            }
                            take(4, "Reposo")
                            check(play.done && middle && response && repeated && peak > 8f && view.requestedToy == null)
                            check(view.placements == original && view.settlingToy == null)
                            check(contacts == if (blocked) 0 else 1)
                            log.appendText("$age\t$dressed\t$id\t$index\t${route?.steps?.size ?: 0}\t" +
                                "${route?.facesLeft}\t$contacts\t$count\t$peak\t$warnings\n")
                            if (index == 0) {
                                motion.finishExcursion(false, scene.start.x, scene.start.y)
                                tap(view, item)
                                view.advanceScene(40)
                                check(view.objectPlay?.balance != null)
                                view.placements = original + piece("treasure_box", 2, 2)
                                check(view.objectPlay == null && view.settlingToy == null)
                                view.placements = original
                                motion.finishExcursion(false, scene.start.x, scene.start.y)
                                tap(view, item)
                                val active = checkNotNull(view.objectPlay?.balance)
                                repeat(600) { if (active.time < .15f) view.advanceScene(40) }
                                check(active.time in .15f.. .22f)
                                view.stopToyPlay()
                                check(view.settlingToy?.balance === active)
                                repeat(72) { view.advanceScene(40) }
                                check(view.settlingToy == null && active.done && active.spin == 0f && active.tilt == 0f)
                            }
                        } finally {
                            view.releasePet()
                        }
                    }
                    board.save(File(root, "$version-$id.png"))
                }
            }
        } finally {
            look.saveSelection(context, false)
            stageCanvas.recycle()
            board.recycle()
            small.recycle()
        }
    }
}
