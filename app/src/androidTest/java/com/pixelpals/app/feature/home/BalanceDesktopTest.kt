package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.MotionEvent
import android.view.WindowManager
import com.pixelpals.app.PetView
import com.pixelpals.app.core.domain.PetState
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.SeededPetRandom
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.data.prefs.PetGrowthStore
import com.pixelpals.app.database.CompanionHomeEntity
import com.pixelpals.app.feature.overlay.behavior.CorgiBehavior
import com.pixelpals.app.status.CareAction
import com.pixelpals.app.status.PetMood
import com.pixelpals.app.status.PetStatusSnapshot
import java.io.File
import kotlinx.coroutines.*
import org.junit.Test

/** PetView and its own touch handler, at the same size as a 288 px sprite in a 360 px window. */
class BalanceDesktopTest : DisposableRoomTest("toyStudy") {
    private val pet = PetType.CORGI
    private val root by lazy { File(context.filesDir, "visits").apply { mkdirs() } }
    private fun field(name: String) = PetView::class.java.getDeclaredField(name).apply { isAccessible = true }
    private val actor = field("behaviorLazy")
    private val loaded = field("statusLoaded")

    private fun control(view: PetView, action: Int, x: Float, y: Float, dt: Long) {
        val event = MotionEvent.obtain(100L, 100L + dt, action, x, y, 0)
        try { check(view.onTouchEvent(event)) } finally { event.recycle() }
    }

    @Test fun visitsAndInput(): Unit = runBlocking {
        val prefs = CompanionPreferences(context)
        prefs.reducedMotion = false
        val look = checkNotNull(PetLook.forPet(pet))
        val log = File(root, "visits.tsv")
        log.writeText("stage\tlook\ttoy\tleft\twidth\tticks\tinput\n")
        val tile = Bitmap.createBitmap(360, 360, Bitmap.Config.ARGB_8888)
        val board = Bitmap.createBitmap(1800, 1440, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(tile)
        val page = Canvas(board)
        try {
            for (age in PetStage.entries) for (dressed in listOf(false, true)) {
                check(PetGrowthStore(context).debugSetStage(pet, age))
                if (dressed) check(look.prepare(context.assets, age))
                look.saveSelection(context, dressed)
                check(look.equipped() == dressed)
                val version = "${age}_${if (dressed) "look" else "base"}"
                board.eraseColor(0xff262739.toInt())
                for ((i, id) in listOf("toy_roly", "toy_spinner").withIndex()) {
                    for (left in listOf(false, true)) withContext(Dispatchers.Main) {
                        val row = 2 * i + if (left) 1 else 0
                        val view = PetView(context, 1080, 2400, 288, pet, age, SeededPetRandom(81))
                        view.layoutParams = WindowManager.LayoutParams().apply {
                            width = 360; height = 360; x = 340; y = view.bounds.floor
                        }
                        view.layout(0, 0, 360, 360)
                        view.draw(canvas)
                        val behavior = actor.get(view) as CorgiBehavior
                        val visit = requireNotNull(view.discovery)
                        val daily = requireNotNull(view.routine)
                        fun select(key: String) =
                            view.setCompanionHome(CompanionHomeEntity("corgi", desktopObject = key), emptyList())
                        fun draw() {
                            tile.eraseColor(0)
                            view.draw(canvas)
                        }
                        fun inspect() {
                            daily.requestDiscovery()
                            daily.advance(.01f, true, 75, LearnedPersonality.initial)
                            check(daily.next(.5f, null) == RoutineStep.WALK)
                            check(daily.next(.5f, null) == RoutineStep.INSPECT)
                        }
                        try {
                            select(id)
                            withTimeout(12000) {
                                while (!loaded.getBoolean(view) || !visit.loaded || behavior.bodyLanguage == null) delay(25)
                            }
                            check(visit.item?.id == id)
                            view.petStatus = PetStatusSnapshot("corgi", 91, 75, 74, 80, 35,
                                PetMood.HAPPY, 1, 10, CareAction.PLAY, 1)
                            view.onCareAffordance = { error("Unexpected care cloud") }
                            view.state = PetState.IDLE
                            behavior.resumeAfterCare(left, false)
                            view.animScaleX = if (left) -1f else 1f
                            view.hideBubble()
                            field("isAnimating").setBoolean(view, true)
                            inspect()
                            val samples = listOf(7, 13, 26, 43, 58)
                            var active = 0
                            var width = 0f
                            for (tick in 1..68) {
                                daily.advance(.04f, true, 75, LearnedPersonality.initial)
                                draw()
                                if (visit.hasTarget) {
                                    val hit = visit.targetBounds()
                                    check(hit.left > 0 && hit.right < 360 && hit.top >= 0 && hit.bottom <= 360)
                                    check((hit.centerX() < 180) == left)
                                    width = hit.width()
                                    active++
                                }
                                val column = samples.indexOf(tick)
                                if (column >= 0) {
                                    check(visit.hasTarget) { "$id $version $left tick $tick" }
                                    page.drawBitmap(tile, column * 360f, row * 360f, null)
                                }
                            }
                            check(!visit.hasTarget && !daily.showingDiscovery && active in 53..56)
                            for (drag in listOf(false, true)) {
                                inspect()
                                repeat(9) { daily.advance(.08f, true, 75, LearnedPersonality.initial) }
                                draw()
                                check(visit.hasTarget)
                                val bounds = visit.targetBounds()
                                val x = bounds.centerX()
                                val y = bounds.centerY()
                                control(view, MotionEvent.ACTION_DOWN, x, y, 0)
                                check(field("pressedObject").get(view) == id)
                                if (drag) {
                                    control(view, MotionEvent.ACTION_MOVE, x, y - 100f, 60)
                                    check(view.state == PetState.DRAGGING && field("pressedObject").get(view) == null)
                                    control(view, MotionEvent.ACTION_CANCEL, x, y - 100f, 110)
                                } else {
                                    control(view, MotionEvent.ACTION_UP, x, y, 60)
                                    check(prefs.favoriteSpot(pet, true) != null)
                                }
                                check(!daily.busy && !visit.hasTarget)
                            }
                            select("toy_stage")
                            check(!visit.loaded && !visit.hasTarget && visit.item == null)
                            log.appendText("$age\t$dressed\t$id\t$left\t$width\t$active\ttap+drag\n")
                        } finally {
                            view.pauseAnimation()
                            behavior.destroy()
                        }
                    }
                }
                File(root, "$version.png").outputStream().use {
                    check(board.compress(Bitmap.CompressFormat.PNG, 100, it))
                }
            }
        } finally {
            look.saveSelection(context, false)
            tile.recycle()
            board.recycle()
        }
    }
}
