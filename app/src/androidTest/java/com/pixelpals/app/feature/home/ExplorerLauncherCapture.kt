package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.SystemClock
import android.view.View
import android.view.WindowManager
import android.view.inspector.WindowInspector
import androidx.annotation.RequiresApi
import com.pixelpals.app.PetService
import com.pixelpals.app.PetView
import com.pixelpals.app.R
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.motion.CorgiExpression
import com.pixelpals.app.core.motion.LumiMode
import com.pixelpals.app.core.motion.LumiMotionController
import com.pixelpals.app.core.motion.MokiMode
import com.pixelpals.app.core.motion.MokiMotionController
import com.pixelpals.app.core.motion.MokiSurface
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.CorgiExplorer
import com.pixelpals.app.feature.overlay.behavior.GingerBehavior
import com.pixelpals.app.feature.overlay.behavior.LumiBehavior
import com.pixelpals.app.feature.overlay.behavior.MokiBehavior
import com.pixelpals.app.feature.overlay.behavior.TaroRuntimeBehavior
import com.pixelpals.app.database.AppDatabase
import com.pixelpals.app.database.PetStatusEntity
import com.pixelpals.app.feature.care.DesktopCarePlayback
import com.pixelpals.app.feature.overlay.behavior.BaseBehavior
import com.pixelpals.app.feature.overlay.behavior.CorgiBehavior
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

/** Only called from the disposable shop test. The launcher and other apps never enter the canvas. */
@RequiresApi(29)
internal class ExplorerLauncherCapture(private val dir: File, private val stage: PetStage) {
    private val animating = PetView::class.java.getDeclaredField("isAnimating").apply { isAccessible = true }
    private val sheet = BaseBehavior::class.java.getDeclaredField("spriteSheetBitmap").apply { isAccessible = true }
    private val timeline = File(dir, "timeline-$stage.csv")
    private val video = File(dir, "video-$stage")
    private var number = 0

    private fun pet() = WindowInspector.getGlobalWindowViews().filterIsInstance<PetView>().singleOrNull()

    suspend fun hidden(previous: PetView? = null): PetView = withTimeout(12000) {
        while (true) {
            val current = pet()
            if (current != null && current !== previous && !current.isShown && !animating.getBoolean(current) &&
                current.petStage == stage && PetService.isOwnAppForeground) break
            delay(20)
        }
        checkNotNull(pet())
    }

    suspend fun record(view: PetView) {
        withTimeout(12000) {
            while (PetService.isOwnAppForeground || !view.isShown || !animating.getBoolean(view)) delay(25)
        }
        check(view == pet() && view.petStage == stage)
        check((view.layoutParams as WindowManager.LayoutParams).type == WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY)
        val actor = view.awaitInstinctActor()
        val ginger = actor is GingerBehavior
        val id = view.petType.name.lowercase()
        val motion = when (actor) {
            is TaroRuntimeBehavior -> checkNotNull(actor.gardenerArt).motion
            is MokiBehavior -> checkNotNull(actor.ninjaArt).motion
            is LumiBehavior -> checkNotNull(actor.astralArt).motion
            is GingerBehavior -> checkNotNull(actor.coquetteArt).motion
            is CorgiBehavior -> withContext(Dispatchers.IO) { checkNotNull(CorgiExplorer.motion(view.context.assets, stage)) }
            else -> error("Unexpected actor")
        }
        check(sheet.get(actor) === motion.first())
        val measureMargins: Boolean = actor is MokiBehavior || actor is TaroRuntimeBehavior
        val margins: StringBuilder = StringBuilder("frame,left,top,right,bottom,x,y,width,height\n")
        val location = IntArray(2)
        val target = Bitmap.createBitmap(view.screenWidth, view.height + 80, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(target)
        // Care uses canvas.width and canvas.height for its camera. Draw each window at its own size.
        val layers = mutableMapOf<Pair<Int, Int>, Bitmap>()
        val ballName = view.context.getString(if (ginger) R.string.desktop_bounce_yarn else R.string.desktop_bounce_ball)
        fun draw(child: View, top: Int) {
            child.getLocationOnScreen(location)
            canvas.save()
            canvas.translate(location[0].toFloat(), (location[1] - top).toFloat())
            canvas.clipRect(0, 0, child.width, child.height)
            canvas.scale(child.scaleX, child.scaleY, child.pivotX, child.pivotY)
            val layer = layers.getOrPut(child.width to child.height) {
                Bitmap.createBitmap(child.width, child.height, Bitmap.Config.ARGB_8888)
            }
            layer.eraseColor(0)
            child.draw(Canvas(layer))
            if (child === view) {
                val pixels = IntArray(layer.width * layer.height)
                layer.getPixels(pixels, 0, layer.width, 0, 0, layer.width, layer.height)
                if (measureMargins) {
                    var left: Int = layer.width
                    var right: Int = -1
                    var topMargin: Int = layer.height
                    var bottom: Int = -1
                    for (index in pixels.indices) {
                        if (pixels[index] ushr 24 < 60) continue
                        val x: Int = index % layer.width
                        val y: Int = index / layer.width
                        left = minOf(left, x)
                        right = maxOf(right, x)
                        topMargin = minOf(topMargin, y)
                        bottom = maxOf(bottom, y)
                    }
                    check(minOf(left, topMargin, layer.width - 1 - right, layer.height - 1 - bottom) > 0) {
                        "$stage clipped frame $number at ($left, $topMargin, $right, $bottom)"
                    }
                    margins.appendLine("$number,$left,$topMargin,${layer.width-1-right},${layer.height-1-bottom}," +
                        "${location[0]},${location[1]},${layer.width},${layer.height}")
                }
                check(pixels.count { it ushr 24 >= 128 } > 300) { "Empty pet frame $number" }
            }
            val opacity = (child.layoutParams as WindowManager.LayoutParams).alpha
            canvas.drawBitmap(layer, 0f, 0f, android.graphics.Paint().apply { alpha = (255 * opacity).toInt() })
            canvas.restore()
        }
        val trace = StringBuilder("frame,ms,event,pose,x,ball\n")
        val poses = mutableSetOf<Int>()
        var sawYarn = false
        video.mkdirs()
        val start = SystemClock.uptimeMillis()
        suspend fun capture(event: String, ms: Int, active: () -> Boolean = { true }) {
            val since = SystemClock.uptimeMillis()
            do {
                val now = SystemClock.uptimeMillis()
                check(view.isAttachedToWindow && view.isShown && !PetService.isOwnAppForeground)
                target.eraseColor(0xff282737.toInt())
                view.getLocationOnScreen(location)
                val top = location[1] - 40
                draw(view, top)
                // WindowInspector can report the toy just before its first layout.
                val ball = WindowInspector.getGlobalWindowViews().singleOrNull {
                    it.isShown && it.isLaidOut && it.width > 0 && it.height > 0 && it.contentDescription == ballName
                }
                if (ball != null) draw(ball, top)
                if (event == "PLAY" && ball != null) sawYarn = true
                if (event == "turn" || event == "walk-back" || actor is LumiBehavior || measureMargins) poses += view.currentFrame
                trace.appendLine("$number,${now-start},$event,${view.currentFrame},${view.windowX},${ball != null}")
                val path = File(video, number++.toString().padStart(4, '0') + ".png")
                withContext(Dispatchers.IO) {
                    path.outputStream().use { check(target.compress(Bitmap.CompressFormat.PNG, 100, it)) }
                }
                val interval: Long = if (event == "visit" || event == "shell") 48L else 80L
                delay((interval - (SystemClock.uptimeMillis() - now)).coerceAtLeast(1L))
            } while (active() && SystemClock.uptimeMillis() - since < ms)
        }
        val dao = AppDatabase.getDatabase(view.context).petStatusDao()
        val previous = dao.getByPetId(id)
        try {
            // Cue the production timelines. Do not set frame indices or replace the live clock.
            if (actor is TaroRuntimeBehavior) {
                capture("arrival", 950)
                actor.reset()
                check(actor.tryStartInstinct(null, false))
                capture("visit", 18000) { actor.instinctActive }
                check(!actor.instinctActive && (12..15).all { it in poses } &&
                    (36..39).all { it in poses } && poses.any { it in 4..11 }) {
                    "$stage incomplete pinwheel visit $poses"
                }
                poses.clear()
                actor.onInteract()
                capture("shell", 5500) { view.currentFrame in 28..31 || view.currentFrame in 16..23 }
                check((16..23).all { it in poses }) { "$stage incomplete retreat $poses" }
                capture("return", 650)
            } else if (actor is MokiBehavior) {
                val controller: MokiMotionController = MokiBehavior::class.java.getDeclaredField("controller")
                    .apply { isAccessible = true }.get(actor) as MokiMotionController
                capture("arrival", 800)
                actor.reset()
                controller.settleAtBottom(view.windowX + view.petSpriteSize * .5f)
                check(actor.tryStartInstinct(null, false))
                capture("hunt", 5000) { actor.instinctActive }
                capture("perch", 5000) { controller.mode == MokiMode.PERCH }
                capture("camouflage", 4000) { controller.mode == MokiMode.CAMOUFLAGE }
                capture("walk", 9500) { controller.mode == MokiMode.CRAWL }
                capture("corner", 3000) { controller.mode == MokiMode.CORNER }
                check(controller.surface == MokiSurface.RIGHT) { "$stage missing climb $poses" }
                capture("climb", 2100)
                check((4..16).all { it in poses }) { "$stage incomplete movement $poses" }
                // Start upright care directly from the rotated wall pose.
                check(controller.surface == MokiSurface.RIGHT)
            } else if (actor is LumiBehavior) {
                val controller = LumiBehavior::class.java.getDeclaredField("controller")
                    .apply { isAccessible = true }.get(actor) as LumiMotionController
                capture("arrival", 950)
                actor.reset()
                check(controller.startMagicFlourish())
                capture("magic", 1000)
                check(view.performAccessibilityAction(R.id.desktopCatchStar, null))
                check(!view.performAccessibilityAction(R.id.desktopCatchStar, null))
                capture("caught", 1800)
                check((36..39).all { it in poses }) { "$stage incomplete magic $poses" }
                actor.reset()
                val walk = LumiMotionController::class.java.getDeclaredMethod("startWalk")
                    .apply { isAccessible = true }
                walk.invoke(controller)
                if (controller.mode == LumiMode.TURN) capture("turn", 3000) { controller.mode == LumiMode.TURN }
                capture("walk", 2500)
                if (14 !in poses) {
                    actor.reset()
                    controller.visitSpot(if (controller.getPose().facingRight) 0f else 1f)
                    capture("turn", 3000) { controller.mode == LumiMode.TURN }
                }
                check((12..15).all { it in poses } && 42 in poses && poses.any { it in 4..11 }) {
                    "$stage incomplete turn or walk $poses"
                }
            } else if (ginger) {
                val walk = GingerBehavior::class.java.getDeclaredMethod("startWalk", Float::class.javaObjectType)
                    .apply { isAccessible = true }
                delay(250)
                capture("arrival", 950)
                val right = view.windowX > view.screenWidth * .4f
                walk.invoke(actor, if (right) .15f else .85f)
                capture("walk", 3300)
                walk.invoke(actor, if (right) .85f else .15f)
                capture("turn", 1350)
                capture("walk-back", 3800)
                check(23 in poses && 22 in poses) { "$stage missing turn $poses" }
            } else {
                val type = CorgiBehavior::class.java
                val walk = type.getDeclaredMethod("startWalk", Float::class.javaPrimitiveType, CorgiExpression::class.java)
                    .apply { isAccessible = true }
                val turn = type.getDeclaredMethod("startEdgeTurn").apply { isAccessible = true }
                capture("arrival", 850)
                walk.invoke(actor, 4f, CorgiExpression.SNIFF)
                capture("walk", 1300)
                turn.invoke(actor)
                capture("turn", 760)
                capture("walk-sniff", 4000)
                walk.invoke(actor, .75f, CorgiExpression.LOOK)
                capture("look", 3450)
            }
            val field = PetView::class.java.getDeclaredField("desktopCare").apply { isAccessible = true }
            for (action in listOf(CareSceneAction.PET, CareSceneAction.PLAY, CareSceneAction.FEED,
                CareSceneAction.CLEAN, CareSceneAction.REST, CareSceneAction.MEDICINE)) {
                if (action == CareSceneAction.MEDICINE) {
                    dao.upsert(PetStatusEntity(id, condition = "SICK", conditionStartedAt = System.currentTimeMillis()))
                }
                view.startDesktopCare(action)
                val care = field.get(view) as DesktopCarePlayback
                check(care.isActive) { "$stage $action did not start" }
                val first = number
                capture(action.name, 16000) { care.isActive }
                check(!care.isActive && number - first > 5) { "$stage $action frames=" + (number-first) }
                capture("return", 650)
                if (ginger && action == CareSceneAction.PLAY) check(sawYarn)
                check(sheet.get(actor) === motion.first())
            }
        } finally {
            view.cancelDesktopCare()
            layers.values.forEach(Bitmap::recycle)
            target.recycle()
            withContext(Dispatchers.IO) {
                timeline.writeText(trace.toString())
                if (measureMargins) File(dir, "margins-$stage.csv").writeText(margins.toString())
            }
            if (previous != null) dao.upsert(previous)
        }
    }
}
