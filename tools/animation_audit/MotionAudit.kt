package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.RectF
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.provider.Settings
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inspector.WindowInspector
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.MainActivity
import com.pixelpals.app.PetService
import com.pixelpals.app.PetView
import com.pixelpals.app.R
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.services.AppServices
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.*
import com.pixelpals.app.data.prefs.PetGrowthStore
import com.pixelpals.app.data.prefs.SelectedPetStore
import com.pixelpals.app.feature.care.CareScenePanel
import com.pixelpals.app.feature.care.CorgiCareCloudView
import com.pixelpals.app.feature.overlay.behavior.BaseBehavior
import com.pixelpals.app.feature.overlay.behavior.PetAtlasSpec
import com.pixelpals.app.feature.overlay.behavior.PetClipSpec
import com.pixelpals.app.navigation.PixelPalsDestination
import java.io.File
import kotlinx.coroutines.*
import org.junit.Test
import kotlin.math.*

/** Only compiled in the disposable QA project. Capture the application's views, never the launcher. */
class MotionAudit {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val args = InstrumentationRegistry.getArguments()
    private val context = instrumentation.targetContext
    private val repo by lazy { AppServices.repository(context) }
    private val boneReview = context.packageName == "com.pixelpals.app.backupqabone2"
    private val treeReview = context.packageName == "com.pixelpals.app.backupqalumiarbol"
    private val phaseOne = treeReview || boneReview || context.packageName == "com.pixelpals.app.backupqamotion1"
    private val out = File(context.filesDir, when {
        boneReview -> "bone2"
        treeReview -> "lumi-tree"
        phaseOne && args.getString("repeatSilk") == "true" -> "motion1-silk"
        phaseOne && args.getString("mode") == "confirm" -> "motion1-confirm"
        phaseOne -> "motion1"
        else -> "motion0"
    })
    private val log = File(out, "progress.txt")
    private val mode = args.getString("mode") ?: "both"
    private val home = mode != "desktop"
    private val desktop = mode != "home"
    private fun now(): Long = SystemClock.uptimeMillis()
    private fun field(owner: Any, name: String, type: Class<*> = owner.javaClass): Any? =
        type.getDeclaredField(name).apply { isAccessible = true }.get(owner)
    private fun windows(): List<PetView> = buildList {
        fun collect(view: View) {
            if (view is PetView) add(view)
            if (view is ViewGroup) repeat(view.childCount) { collect(view.getChildAt(it)) }
        }
        WindowInspector.getGlobalWindowViews().forEach(::collect)
    }
    private fun cloud() = WindowInspector.getGlobalWindowViews().filterIsInstance<CorgiCareCloudView>().singleOrNull()
    private suspend fun await(label: String, predicate: () -> Boolean) {
        val deadline = now() + 13000
        while (!predicate()) {
            check(now() < deadline) { label }
            delay(40)
        }
    }
    private suspend fun checkLauncher(): Unit = withContext(Dispatchers.IO) {
        repeat(5) {
            val fd = instrumentation.uiAutomation.executeShellCommand("dumpsys activity activities")
            val ok = ParcelFileDescriptor.AutoCloseInputStream(fd).bufferedReader().useLines { lines ->
                lines.any { "topResumedActivity=" in it && "com.android.launcher/" in it }
            }
            if (ok) return@withContext
            delay(175)
        }
        error("Launcher lost focus")
    }
    internal suspend fun select(look: PetLook, stage: PetStage, worn: Boolean) {
        val pet = look.pet
        check(PetGrowthStore(context).debugSetStage(pet, stage))
        SelectedPetStore(context).save(pet)
        if (!repo.isPetUnlocked(pet)) {
            val product = repo.getCatalog(pet).single { it.petType == pet }.productId
            repo.grantOwnedProduct(requireNotNull(product), "debug_preview")
        }
        if (worn && !repo.isCosmeticOwned(look.product)) {
            repo.grantCoins(null, look.price)
            repo.purchaseLook(pet, look)
        }
        if (look.equipped() != worn) repo.equipLook(pet, look, worn)
        check(look.equipped() == worn && repo.isPetUnlocked(pet))
    }
    internal fun homeLook(room: HomeSceneView, look: PetLook): Boolean {
        val art = field(room, "locomotion") as HomeLocomotion
        return when (look) {
            PetLook.EXPLORER -> art.explorer != null
            PetLook.COQUETTE -> art.coquette != null
            PetLook.ASTRAL -> art.astral != null
            PetLook.NINJA -> art.ninja != null
            PetLook.GARDENER -> art.gardener != null
            PetLook.ILLUSIONIST -> art.illusionist
            PetLook.SAILOR -> art.sailor
            else -> art.outfitSheet != null
        }
    }
    private fun overlayLook(actor: BaseBehavior, look: PetLook, stage: PetStage): Boolean {
        val type = BaseBehavior::class.java
        val path = (field(actor, "spriteSheetSpec", type) as? PetAtlasSpec)?.atlasPath ?: ""
        return when (look) {
            PetLook.EXPLORER -> (field(actor, "lookCells", type) as? List<*>)?.size == 23
            PetLook.COQUETTE -> actor.coquetteArt != null
            PetLook.ASTRAL -> actor.astralArt != null
            PetLook.NINJA -> actor.ninjaArt != null
            PetLook.GARDENER -> actor.gardenerArt != null
            PetLook.ILLUSIONIST -> BloopIllusionist.owns(path)
            PetLook.SAILOR -> PatitoSailor.owns(path)
            else -> path == requireNotNull(AtlasOutfit.forPet(look.pet)).folder(stage) + "/motion.webp"
        }
    }
    private inner class Recording(val folder: File, val view: View) {
        val room = view as? HomeSceneView
        val pet = view as? PetView
        val actor get() = field(requireNotNull(room), "actor") as RectF
        val begin = now()
        val bitmap = if ((boneReview || treeReview) && room != null) Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            else Bitmap.createBitmap(if (room != null) 640 else 384, if (room != null) 486 else 384, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val data = StringBuilder("n,ms,gesture,phase,state,pose,x,y,rotation,cue,cloud,dx,dy,view_width,view_height")
            .appendLine(when {
                treeReview -> ",progress,orb_x,orb_y,tip_x,tip_y,star_x,star_y,offering,answered,paw_x,paw_y"
                boneReview -> ",progress,jaw_x,jaw_y,held,offering,answered,tug"
                else -> ""
            })
        var count = 0
        var downs = 0L
        var dx = -1f
        var dy = -1f
        var lastFrame = 0L
        var draws = 0
        val listener = android.view.ViewTreeObserver.OnDrawListener { draws++ }
        init {
            folder.mkdirs()
            view.viewTreeObserver.addOnDrawListener(listener)
        }
        fun send(action: Int, x: Float, y: Float, target: View = view) {
            val at = if (replay) begin - 5000L + count * 50L else now()
            if (action == MotionEvent.ACTION_DOWN) downs = at
            val event = MotionEvent.obtain(downs, at, action, x, y, 0)
            if (target is PetView && !replay) {
                val pos = IntArray(2)
                target.getLocationOnScreen(pos)
                event.offsetLocation(-pos[0].toFloat(), -pos[1].toFloat())
            }
            try { target.dispatchTouchEvent(event) } finally { event.recycle() }
            dx = x
            dy = y
        }
        suspend fun frame(label: String, force: Boolean = false) {
            val ms = if (view.isAttachedToWindow) now() else begin + count * 50L
            if (!force && ms - lastFrame < 50) return
            lastFrame = ms
            check(replay || view.isAttachedToWindow && view.isShown && (room == null || view.hasWindowFocus())) { "Lost view $label attached=${view.isAttachedToWindow} shown=${view.isShown} vis=${view.visibility} focus=${view.hasWindowFocus()} care=${view.rootView.findPanel()?.isShown} roots=${WindowInspector.getGlobalWindowViews().map { it.javaClass.simpleName }}" }
            canvas.drawColor(0xff26253a.toInt())
            canvas.save()
            canvas.scale(bitmap.width.toFloat() / view.width, bitmap.height.toFloat() / view.height)
            view.draw(canvas)
            canvas.restore()
            val v = room?.signatureVisit
            val phase = v?.phase?.name ?: room?.treeVisit?.phase?.name ?: "-"
            val state = pet?.state?.name ?: room?.activity?.name
            val dog = room?.pickup
            val pose = pet?.currentFrame?.toString() ?: dog?.carry?.frame?.toString() ?: v?.pose?.takeIf { it.active }?.let { v.tree?.frame?.toString() ?: v.bone?.frame?.toString() ?: it.frame?.toString() ?: it.clip } ?: room?.treeVisit?.clip ?: "-"
            val x = pet?.windowX ?: actor.centerX().roundToInt()
            val y = pet?.windowY ?: actor.bottom.roundToInt()
            val cue = room?.reactions?.active ?: room?.let { (field(it, "instinct") as? HomeInstinct)?.reply?.let { r -> if (r.pending) "reply" else null } }
            val opened = pet?.isCareCloudOpen?.invoke() == true
            data.append("$count,${ms-begin},$label,$phase,$state,$pose,$x,$y,${pet?.renderRotation ?: dog?.carry?.tilt ?: 0f},${cue ?: "-"},$opened,$dx,$dy,${view.width},${view.height}")
            val bone = v?.bone
            val tree = v?.tree
            data.appendLine(when {
                treeReview -> ",${v?.progress ?: 0f},${tree?.orbX},${tree?.orbY},${tree?.tipX},${tree?.tipY},${tree?.starX},${tree?.starY},${tree?.offering},${tree?.answered},${tree?.pawX},${tree?.pawY}"
                boneReview -> ",${v?.progress ?: 0f},${bone?.mouthX},${bone?.mouthY},${bone?.held},${bone?.offering},${bone?.answered},${bone?.tug}"
                else -> ""
            })
            withContext(Dispatchers.IO) {
                File(folder, "$count.jpg").outputStream().buffered().use { check(bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it)) }
            }
            count++
        }
        suspend fun runFor(label: String, duration: Long, move: ((Float) -> Unit)? = null) {
            val start = now()
            do {
                val t = ((now() - start).toFloat() / duration).coerceIn(0f, 1f)
                move?.invoke(t)
                frame(label)
                if (t >= 1f) break
                delay(if (move == null) 10 else 14)
            } while (true)
        }
        fun finish() {
            if (view.viewTreeObserver.isAlive) view.viewTreeObserver.removeOnDrawListener(listener)
            File(folder, "frames.csv").writeText(data.toString())
            File(folder, "draws.txt").writeText("$draws")
            bitmap.recycle()
        }
    }

    private suspend fun Recording.roomProbe(): String {
        val scene = requireNotNull(room)
        if (mode == "confirm") {
            check(phaseOne && scene.pet == PetType.TELA)
            scene.placements = listOf(com.pixelpals.app.database.HomeDecorationEntity("tela", "oak_shelf", 2, 0))
            runFor("overlap", 200)
            val shared = RectF(415f,330f,560f,475f)
            check(shared.intersect(actor))
            val cx = shared.centerX() * scene.width / 1000f
            val cy = shared.centerY() * scene.height / 760f
            send(0, cx, cy)
            delay(65)
            send(1, cx, cy)
            await("care above shelf") { view.rootView.findPanel()?.isShown == true }
            delay(450)
            val panel = requireNotNull(view.rootView.findPanel())
            val proof = Bitmap.createBitmap(540, 540 * panel.height / panel.width, Bitmap.Config.ARGB_8888)
            panel.draw(Canvas(proof).apply { scale(540f / panel.width, 540f / panel.width) })
            File(folder, "care.jpg").outputStream().use { proof.compress(Bitmap.CompressFormat.JPEG, 92, it) }
            proof.recycle()
            return "shelf=true care=true"
        }
        runFor("idle", 150)
        fun x() = actor.centerX() * scene.width / 1000f
        fun y() = actor.centerY() * scene.height / 760f
        fun width() = actor.width() * scene.width / 1000f
        val start = x()
        val level = y()
        val reach = width() * .28f
        send(0, start - reach, level)
        runFor("stroke", 620) { send(2, start - reach * cos(it * 6.283185f), level) }
        send(1, start - reach, level)
        runFor("afterStroke", 390)
        val spot = scene.signatureSpot
        val isTree = scene.pet == PetType.GINGER
        val tx = (if (isTree) 133f else spot.x) * scene.width / 1000f
        val ty = (if (isTree) 380f else spot.floor - spot.width * .42f) * scene.height / 760f
        fun visiting() = scene.treeVisit != null || scene.signatureVisit != null
        if (!visiting()) {
            send(0, tx, ty)
            delay(55)
            send(1, tx, ty)
        }
        val tapped = visiting()
        if (!visiting()) check(scene.useSignature()) { "Visit blocked: ${scene.visitBlock()}" }
        val started = now()
        var answered = false
        do {
            frame("visit")
            val light = scene.signatureVisit?.tree
            if (treeReview && !answered && light?.offering == true && scene.signatureVisit!!.progress > .59f) {
                val sx = light.starX * scene.width / 1000f
                val sy = light.starY * scene.height / 760f
                send(0, sx, sy)
                delay(48)
                send(1, sx, sy)
                check(light.answered && scene.signatureVisit?.tree === light)
                answered = true
            }
            val offer = scene.signatureVisit?.bone
            if (boneReview && !answered && offer?.offering == true && scene.signatureVisit!!.progress > .505f) {
                val jawX = offer.mouthX * scene.width / 1000f
                val jawY = offer.mouthY * scene.height / 760f
                send(0, jawX, jawY)
                delay(48)
                send(1, jawX, jawY)
                check(offer.answered && scene.signatureVisit?.bone === offer)
                answered = true
            }
            check(now() - started < 42000) { "Visit timed out" }
            delay(9)
        } while (visiting())
        if (treeReview || boneReview) check(answered && tapped)
        runFor("returned", 260)
        val px = x()
        val py = y()
        send(0, px, py)
        runFor("hold", 690)
        runFor("drag", 350) { send(2, px + reach * it, py - reach * 2 * it) }
        runFor("shake", 770) { send(2, px + reach * cos(it * 18.849556f), py - reach * 2) }
        send(1, px + reach, py - reach * 2)
        runFor("release", if (phaseOne) 1150 else 320)
        val ax = x()
        val ay = y()
        send(0, ax, ay)
        delay(65)
        send(1, ax, ay)
        delay(320)
        val care = view.rootView.findPanel()
        if (care != null && care.isShown) {
            val still = Bitmap.createBitmap(540, (540 * care.height / care.width).coerceIn(1,1500), Bitmap.Config.ARGB_8888)
            care.draw(Canvas(still).apply { scale(540f / care.width, 540f / care.width) })
            File(folder, "care.jpg").outputStream().use { still.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            still.recycle()
        }
        return "mueble=$tapped care=${care?.isShown == true}"
    }
    private fun View.findPanel(): CareScenePanel? {
        if (this is CareScenePanel) return this
        if (this is ViewGroup) repeat(childCount) { getChildAt(it).findPanel()?.let { p -> return p } }
        return null
    }
    private suspend fun Recording.desktopProbe(): String {
        val v = requireNotNull(pet)
        fun pos(): IntArray = IntArray(2).also { v.getLocationOnScreen(it) }
        fun down(): Pair<Float,Float> {
            val p = pos()
            val x = p[0] + v.width * .5f
            val y = p[1] + v.height * .5f
            send(0, x, y)
            return x to y
        }
        if (mode == "confirm" && v.petType == PetType.CORGI) {
            runFor("idle", 640)
            val positions = File(folder, "positions.txt")
            positions.writeText("floor=${v.groundY}")
            return positions.readText()
        }
        if (mode == "confirm" && v.petType == PetType.TELA) {
            check(phaseOne && v.petType == PetType.TELA)
            runFor("idle", 260)
            val (x, y) = down()
            val cx = v.screenWidth * .46f
            val cy = v.screenHeight * .5f
            runFor("drag", 480) { send(2, x + (cx-x)*it, y + (cy-y)*it) }
            runFor("still", 220) { send(2, cx, cy) }
            send(1, cx, cy)
            fun silk() = WindowInspector.getGlobalWindowViews().firstOrNull {
                it.javaClass.simpleName == "TelaWebView" && it.isShown && it.width > 0
            }
            val end = now() + 550
            var n = 0
            while (now() < end) {
                val line = silk()
                if (line != null) {
                    val layout = line.layoutParams as WindowManager.LayoutParams
                    check(layout.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE != 0)
                    val proof = Bitmap.createBitmap(v.screenWidth, 600, Bitmap.Config.ARGB_8888)
                    val c = Canvas(proof)
                    c.drawColor(0xff26253a.toInt())
                    for (layer in listOf(line, v)) {
                        val coords = IntArray(2)
                        layer.getLocationOnScreen(coords)
                        c.save()
                        c.translate(coords[0].toFloat(),coords[1]-cy+300)
                        layer.draw(c)
                        c.restore()
                    }
                    File(folder,"thread-${n++}.jpg").outputStream().use { proof.compress(Bitmap.CompressFormat.JPEG, 95, it) }
                    proof.recycle()
                }
                delay(22)
            }
            check(n > 0)
            await("silk cleared") { silk() == null }
            return "silk=$n removed=true"
        }
        runFor("idle", 240)
        val (tapX, tapY) = down()
        delay(68)
        send(1, tapX, tapY)
        runFor("tap", 750)
        val appeared = cloud()?.isShown == true
        cloud()?.let { send(MotionEvent.ACTION_OUTSIDE, 0f, 0f, it) }
        await("cloud close") { cloud() == null }
        val (hx, hy) = down()
        runFor("hold", 865)
        send(1, hx, hy)
        runFor("releaseHold", 290)
        val (x, y) = down()
        val endX = v.screenWidth * .5f
        val endY = v.screenHeight * .51f
        fun drag(cx: Float, cy: Float) = send(2, cx, cy)
        val amp = min(v.screenWidth * .16f, v.petSpriteSize * .55f)
        runFor("drag", 585) { drag(x + (endX - x) * it, y + (endY - y) * it) }
        runFor("carry", if (mode == "confirm" && v.petType == PetType.TARO) 1000 else 330) { drag(endX, endY) }
        runFor("shake", 840) { drag(endX + amp * sin(it * 18.849556f), endY) }
        runFor("still", 170) { drag(endX, endY) }
        send(1, endX, endY)
        runFor("release", if (phaseOne && v.petType == PetType.CORGI) 2450 else 1000)
        val (sx, sy) = down()
        val sweep = if (sx <= v.screenWidth * .5f) amp * 1.65f else -amp * 1.65f
        runFor("fling", 176) { drag(sx + sweep * it, sy - amp * it) }
        send(1, sx + sweep, sy - amp)
        runFor("landing", if (phaseOne && v.petType == PetType.CORGI) 3400 else if (phaseOne) 1800 else 1300)
        check(cloud() == null) { "Cloud during drag" }
        return "cloud=$appeared final=${v.state}"
    }
    private suspend fun record(view: View, key: String) {
        if (mode == "timing") return timeWindow(view, key)
        val folder = File(out, key)
        val recording = Recording(folder, view)
        val result = try {
            if (view is PetView) recording.desktopProbe() else recording.roomProbe()
        } finally { recording.finish() }
        val row = "$key $result frames=${recording.count} draws=${recording.draws}"
        File(folder, "done.txt").writeText(row)
        log.appendText("$row\n")
    }
    @Test fun audit(): Unit = runBlocking {
        check(phaseOne || context.packageName == "com.pixelpals.app.backupqamotion0")
        check(!PetService.isRunning && (!desktop || Settings.canDrawOverlays(context)))
        out.mkdirs()
        CompanionPreferences(context).apply {
            hasSeenIntroduction = true
            reducedMotion = false
            restSchedule = restSchedule.copy(enabled = false, followDoNotDisturb = false)
        }
        val cases = PetLook.entries.flatMap { l -> PetStage.entries.flatMap { s -> listOf(false, true).map { Triple(l,s,it) } } }
        val indices = args.getString("indices")?.split(",")?.map(String::toInt) ?: cases.indices.toList()
        for (index in indices) {
            val (look, stage, worn) = cases[index]
            val pet = look.pet
            val key = "${pet}_${stage}_" + if (worn) "LOOK" else "BASE"
            val includeRoom = when (mode) {
                "gestures" -> pet in setOf(PetType.CORGI, PetType.MOKI, PetType.TELA)
                "confirm" -> pet == PetType.TELA
                else -> true
            }
            val doRoom = includeRoom && home && !File(if (mode == "timing") File(out, "timing") else out, "${key}_home/done.txt").exists()
            val doDesk = desktop && !File(if (mode == "timing") File(out, "timing") else out, "${key}_desktop/done.txt").exists()
            if (!doRoom && !doDesk) continue
            checkLauncher()
            log.appendText("BEGIN $index $key\n")
            select(look, stage, worn)
            try {
                ActivityScenario.launch<MainActivity>(MainActivity.createIntent(context, PixelPalsDestination.HOME)).use { screen ->
                    lateinit var activity: MainActivity
                    screen.onActivity { activity = it; if (doDesk) PetService.requestPetChange(it, pet) }
                    withContext(Dispatchers.Main) {
                        await("home $key") {
                            val room = activity.findViewById<HomeSceneView>(R.id.companionScene)
                            room != null && room.pet == pet && room.isPetLoaded && room.isShown && room.hasWindowFocus() &&
                                field(room, "currentStage") == stage && PetService.isOwnAppForeground &&
                                (!doDesk || windows().singleOrNull()?.petType == pet)
                        }
                        val scene = activity.findViewById<HomeSceneView>(R.id.companionScene)
                        check(homeLook(scene, look) == worn) { "Home art $key" }
                        if (doDesk) {
                            val view = windows().single()
                            check(view.petStage == stage && overlayLook(view.awaitInstinctActor(), look, stage) == worn) { "Overlay art $key" }
                            check((view.layoutParams as WindowManager.LayoutParams).type == WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY)
                        }
                        if (doRoom) record(scene, "${key}_home")
                    }
                }
                if (doDesk) withContext(Dispatchers.Main) {
                    await("launcher $key") { !PetService.isOwnAppForeground && windows().singleOrNull()?.isShown == true }
                    checkLauncher()
                    record(windows().single(), "${key}_desktop")
                    checkLauncher()
                }
            } finally {
                if (doDesk) withContext(Dispatchers.Main) {
                    PetService.stopPet(context)
                    await("stop $key") { !PetService.isRunning && windows().isEmpty() && cloud() == null }
                }
            }
        }
    }

    private var replay = false
    private val tick = PetView::class.java.getDeclaredMethod("update", Float::class.javaPrimitiveType).apply { isAccessible = true }
    private suspend fun Recording.fixed(label: String, n: Int, move: ((Int) -> Unit)? = null) {
        repeat(n) {
            move?.invoke(it)
            if (room != null) room.advanceScene(50L) else tick.invoke(requireNotNull(pet), .05f)
            frame(label, true)
        }
    }
    private suspend fun Recording.fixedHome(): String {
        val scene = requireNotNull(room)
        var taps = 0
        scene.onPet = { taps++ }
        fixed("idle", 3)
        val x = actor.centerX()
        val y = actor.centerY()
        val a = actor.width() * .28f
        send(0, x - a, y)
        fixed("stroke", 14) { send(2, x - a * cos(it * 6.283185f / 13f), y) }
        send(1, x - a, y)
        fixed("afterStroke", 10)
        val spot = scene.signatureSpot
        val tree = scene.pet == PetType.GINGER
        val tx = if (tree) 133f else spot.x
        val ty = if (tree) 380f else spot.floor - .42f * spot.width
        send(0, tx, ty)
        send(1, tx, ty)
        fun active() = scene.treeVisit != null || scene.signatureVisit != null
        val tapped = active()
        if (!tapped) check(scene.useSignature()) { "Blocked: ${scene.visitBlock()}" }
        while (active()) {
            fixed("visit", 1)
            check(count < 1050)
        }
        fixed("returned", 4)
        val cx = actor.centerX()
        val cy = actor.centerY()
        send(0, cx, cy)
        fixed("hold", 14)
        fixed("drag", 7) { send(2, cx + it * a / 6, cy - it * a / 3) }
        fixed("shake", 17) { send(2, cx + a * cos(it * 18.849556f / 16), cy - a * 2) }
        send(1, cx + a, cy - a * 2)
        fixed("release", if (boneReview) 23 else 7)
        if (boneReview) check(scene.pickup == null) { "Landing not finished" }
        val before = taps
        send(0, actor.centerX(), actor.centerY())
        send(1, actor.centerX(), actor.centerY())
        return "mueble=$tapped tap=${taps - before} extra=$before"
    }
    private suspend fun Recording.fixedDesktop(): String {
        val v = requireNotNull(pet)
        var taps = 0
        v.onCareAffordance = { taps++ }
        fixed("idle", 5)
        val x = v.width * .5f
        val y = v.height * .5f
        send(0, x, y)
        fixed("tap", 1)
        send(1, x, y)
        fixed("tap", 19)
        send(0, x, y)
        // The real long-press timer uses system uptime, independently of our virtual steps.
        val hold = field(v, "holdRunnable") as Runnable
        val at = now()
        fixed("hold", 10)
        delay((android.view.ViewConfiguration.getLongPressTimeout() + 40L - (now()-at)).coerceAtLeast(0))
        hold.run()
        fixed("hold", 8)
        send(1, x, y)
        fixed("releaseHold", 6)
        send(0, x, y)
        fixed("drag", 12) { send(2, x + 12 * it, y - 25 * it) }
        fixed("carry", 7) { send(2, x + 132, y - 275) }
        fixed("shake", 19) { send(2, x + 132 + 130 * sin(it * 18.849556f / 18), y - 275) }
        fixed("still", 4) { send(2, x + 132, y - 275) }
        send(1, x + 132, y - 275)
        fixed("release", 23)
        send(0, x, y)
        fixed("fling", 5) { send(2, x + 52 * it, y - 33 * it) }
        send(1, x + 260, y - 165)
        fixed("landing", 30)
        return "tap=$taps final=${v.state}"
    }
    private suspend fun replayView(key: String, view: View) {
        val folder = File(out, key)
        val recorder = Recording(folder, view)
        val result = try {
            if (view is PetView) recorder.fixedDesktop() else recorder.fixedHome()
        } finally { recorder.finish() }
        val row = "$key $result frames=${recorder.count}"
        File(folder, "done.txt").writeText(row)
        log.appendText("$row\n")
    }
    @Test fun baseline(): Unit = runBlocking {
        check((phaseOne || context.packageName == "com.pixelpals.app.backupqamotion0") && !PetService.isRunning)
        replay = true
        out.mkdirs()
        CompanionPreferences(context).apply {
            reducedMotion = false
            restSchedule = restSchedule.copy(enabled = false, followDoNotDisturb = false)
        }
        val cases = PetLook.entries.flatMap { l -> PetStage.entries.flatMap { s -> listOf(false, true).map { Triple(l,s,it) } } }
        for (index in args.getString("indices")?.split(",")?.map(String::toInt) ?: cases.indices.toList()) {
            val (look, stage, worn) = cases[index]
            val pet = look.pet
            val key = "replay_${pet}_${stage}_" + if (worn) "LOOK" else "BASE"
            val doRoom = mode == "recovery" || home && !File(out, "${key}_home/done.txt").exists()
            val doDesk = mode == "recovery" || desktop && !File(out, "${key}_desktop/done.txt").exists()
            if (!doRoom && !doDesk) continue
            select(look, stage, worn)
            withContext(Dispatchers.Main) {
                if (doRoom) {
                    val scene = HomeSceneView(context).apply {
                        layout(0,0,1000,760)
                        reviewSeed = 376
                        reviewHour = 14
                        temperatureReader = { 25f }
                    }
                    try {
                        scene.loadPet(pet, stage)
                        check(homeLook(scene, look) == worn) { "$key home" }
                        if (mode == "recovery") { inventory(key, scene, null); touchCheck(key, scene) } else replayView("${key}_home", scene)
                    } finally { scene.releasePet() }
                }
                if (doDesk) {
                    val size = (80 * context.resources.displayMetrics.density).toInt()
                    val w = com.pixelpals.app.core.motion.PetArtworkScale.overlayWindowSize(pet, size, stage).coerceIn(size,432)
                    val view = PetView(context,1080,2400,size,pet,stage,greetingRandom(pet))
                    try {
                        view.layoutParams = WindowManager.LayoutParams().apply {
                            width = w; height = w; x = 340; y = view.bounds.floor
                        }
                        view.layout(0,0,w,w)
                        val first = Bitmap.createBitmap(w,w,Bitmap.Config.ARGB_8888)
                        view.draw(Canvas(first))
                        first.recycle()
                        val actor = view.awaitInstinctActor()
                        check(overlayLook(actor, look, stage) == worn) { "$key desktop" }
                        if (mode == "recovery") inventory(key, null, actor)
                        PetView::class.java.getDeclaredField("isAnimating").apply { isAccessible = true }.setBoolean(view, true)
                        if (mode == "recovery") followThrough(key, view) else replayView("${key}_desktop", view)
                    } finally { view.releaseReplay() }
                }
            }
        }
    }

    /** Never attach either view. Check the real LayoutParams and draw each layer in the same space. */
    @Test fun silkGeometry(): Unit = runBlocking {
        check(phaseOne && !PetService.isRunning)
        val folder = File(out, "silkGeometry").apply { mkdirs() }
        val look = PetLook.entries.single { it.pet == PetType.TELA }
        val wm = java.lang.reflect.Proxy.newProxyInstance(javaClass.classLoader,
            arrayOf(WindowManager::class.java)) { _, method, _ ->
            check(method.name in setOf("addView","updateViewLayout","removeViewImmediate"))
            null
        } as WindowManager
        for (stage in PetStage.entries) for (worn in listOf(false, true)) {
            select(look,stage,worn)
            withContext(Dispatchers.Main) {
                val web = com.pixelpals.app.TelaWebOverlayController(context,wm,1080,2400)
                val line = field(web,"view") as View
                val params = field(web,"params") as WindowManager.LayoutParams
                val v = PetView(context,1080,2400,240,look.pet,stage,greetingRandom(look.pet),
                    onTelaSilkChanged = web::render)
                try {
                    v.layoutParams = WindowManager.LayoutParams().apply {
                        width = 300; height = 300; x = 340; y = 1100
                    }
                    v.layout(0,0,300,300)
                    val proof = Bitmap.createBitmap(760,360,Bitmap.Config.ARGB_8888)
                    val c = Canvas(proof)
                    v.draw(c)
                    val actor = v.awaitInstinctActor()
                    check(overlayLook(actor,look,stage) == worn)
                    val base = v.layoutParams as WindowManager.LayoutParams
                    check(params.layoutInDisplayCutoutMode == base.layoutInDisplayCutoutMode)
                    if (android.os.Build.VERSION.SDK_INT >= 30) {
                        check(params.fitInsetsTypes == base.fitInsetsTypes && params.fitInsetsSides == base.fitInsetsSides)
                    }
                    check(params.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE != 0)
                    val body = com.pixelpals.app.core.motion.PhysicsBody(370f,1130f,0f,0f)
                    v.state = com.pixelpals.app.core.domain.PetState.FALLING
                    (actor as com.pixelpals.app.feature.overlay.behavior.TelaBehavior).followSilk(body, .04f, false)
                    check(line.isShown || field(web,"attached") == true)
                    line.layout(0,0,params.width,params.height)
                    val state = field(web,"silkState") as com.pixelpals.app.feature.overlay.behavior.TelaSilkState
                    check(abs(state.targetX - (base.x + 150)) <= 1f && abs(state.targetY - (base.y + 150)) <= 6f)
                    proof.eraseColor(0xff26253a.toInt())
                    val thread = Bitmap.createBitmap(params.width,params.height,Bitmap.Config.ARGB_8888)
                    line.draw(Canvas(thread))
                    c.drawBitmap(thread, params.x.toFloat(), params.y-1070f, null)
                    c.save()
                    c.translate(base.x.toFloat(),base.y-1070f)
                    v.draw(c)
                    c.restore()
                    val key = "${stage}_" + if (worn) "LOOK" else "BASE"
                    File(folder,"$key.jpg").outputStream().use { proof.compress(Bitmap.CompressFormat.JPEG, 96, it) }
                    proof.recycle()
                    thread.recycle()
                    actor.reset()
                    check(field(web,"silkState") == null)
                } finally {
                    v.releaseReplay()
                    web.destroy()
                }
            }
        }
    }

    /** Independent inputs at 20 and 60 Hz. Let go without a second touch for eight simulated seconds. */
    private suspend fun followThrough(key: String, v: PetView) {
        val folder = File(out, "recovery").apply { mkdirs() }
        val csv = StringBuilder("hz,gesture,tick,state,pose,x,y,degrees\n")
        var clock = now() - 60000L
        var downAt = clock
        fun touch(action: Int, x: Float, y: Float) {
            if (action == MotionEvent.ACTION_DOWN) downAt = clock
            val event = MotionEvent.obtain(downAt, clock, action, x, y, 0)
            try { v.dispatchTouchEvent(event) } finally { event.recycle() }
        }
        val frame = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(frame)
        val center = v.width * .5f
        try {
            for (hz in listOf(20,60)) {
                val dt = 1f / hz
                suspend fun step(label: String, i: Int) {
                    tick.invoke(v, dt)
                    csv.appendLine("$hz,$label,$i,${v.state},${v.currentFrame},${v.windowX},${v.windowY},${v.renderRotation}")
                    clock += (1000f/hz).roundToLong()
                    if (i % hz == 0) yield()
                    if (hz == 60 && label.endsWith("out") && i in listOf(0,30,60,90,120,180,300,479)) {
                        canvas.drawColor(0xff26253a.toInt())
                        v.draw(canvas)
                        File(folder,"${key}_${label}_$i.jpg").outputStream().use { frame.compress(Bitmap.CompressFormat.JPEG, 90, it) }
                    }
                }
                for (fling in listOf(false,true)) {
                    touch(0, center, center)
                    // Detached views have layout params before the first window move.
                    val origin = requireNotNull(v.getWindowParams())
                    val x = center + 420f - origin.x
                    val y = center + 1100f - origin.y
                    repeat(hz/2) { i ->
                        val t = (i+1)*2f/hz
                        touch(2, center+(x-center)*t, center+(y-center)*t)
                        step("lift", i)
                    }
                    val label = if (fling) "fling" else "wave"
                    if (fling) {
                        repeat(hz/5) { i ->
                            val t = (i+1)*5f/hz
                            touch(2,x+220*t,y-132*t)
                            step(label,i)
                        }
                        touch(1,x+220,y-132)
                    } else {
                        repeat(hz) { i ->
                            touch(2,x+130*sin((i+1)*18.849556f/hz),y)
                            step(label,i)
                        }
                        repeat(hz/5) { i -> touch(2,x,y); step("stop",i) }
                        touch(1,x,y)
                    }
                    repeat(hz*8) { i -> step(label+"out",i) }
                }
            }
        } finally { frame.recycle() }
        File(folder,"$key.csv").writeText(csv.toString())
    }

    private fun inventory(key: String, scene: HomeSceneView?, actor: BaseBehavior?) {
        val folder = File(out, "recovery").apply { mkdirs() }
        val host = if (scene == null) "desktop" else "home"
        val file = File(folder, "${key}_${host}_clips.tsv")
        val art = scene?.let { field(it, "locomotion") as HomeLocomotion }
        val spec = actor?.let { field(it, "spriteSheetSpec", BaseBehavior::class.java) as? PetAtlasSpec }
        val sprites = art?.let { field(it, "sprites") }
        val cells = sprites?.let { (field(it, "frames") as List<*>).size }
            ?: spec?.frameCount ?: actor?.let { (field(it, "frames", BaseBehavior::class.java) as? List<*>)?.size }
        val clips = art?.let { (field(it, "clips") as Map<*,*>).values.filterIsInstance<PetClipSpec>() } ?: spec?.clips.orEmpty()
        file.bufferedWriter().use { writer ->
            writer.appendLine("key\thost\tcells\tclip\tms\tframes")
            if (clips.isEmpty()) writer.appendLine("$key\t$host\t$cells\t-\t-\t-")
            for (clip in clips) {
                writer.appendLine("$key\t$host\t$cells\t${clip.id}\t${clip.frameDurationMs}\t${clip.frames.joinToString(" ")}")
            }
        }
    }

    /** Disambiguate pending strokes, delivered responses and empty-floor taps in an unoccupied scene. */
    private fun touchCheck(key: String, scene: HomeSceneView) {
        val folder = File(out, "recovery").apply { mkdirs() }
        val bitmap = Bitmap.createBitmap(640,486,Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap).apply { scale(.64f,.64f) }
        var clicks = 0
        var clock = now()
        scene.elapsedRealtime = { clock }
        scene.onPet = { clicks++ }
        val instinct = field(scene, "instinct") as? HomeInstinct
        val replies = linkedSetOf<String>()
        val down = clock
        fun touch(action: Int, x: Float, y: Float) {
            val event = MotionEvent.obtain(down, clock, action, x, y, 0)
            try { scene.onTouchEvent(event) } finally { event.recycle() }
            if (instinct?.reply?.pending == true) replies.add("queued")
            clock += 50
            scene.advanceScene(50)
            scene.reactions?.active?.let { replies.add(it.name) }
            instinct?.gesture?.let { replies.add("accent-" + it.accent?.kind) }
            if (instinct?.expression != null) replies.add("expression")
        }
        try {
            scene.draw(canvas)
            val actor = field(scene, "actor") as RectF
            val x = actor.centerX()
            val y = actor.centerY()
            val w = actor.width()*.27f
            touch(0,x-w,y)
            repeat(14) { touch(2,x-w*cos(it*6.283185f/13),y) }
            touch(1,x-w,y)
            val afterStroke = clicks
            touch(0,945f,55f)
            touch(1,945f,55f)
            File(folder,"${key}_touch.txt").writeText("$key,$afterStroke,${clicks-afterStroke},${replies.joinToString(" ")}")
        } finally { bitmap.recycle() }
    }

    /** Independent real-time pass. No readback, compression or file I/O while timing draws. */
    private suspend fun timeWindow(view: View, key: String) {
        val folder = File(out,"timing/$key").apply { mkdirs() }
        val stamp = LongArray(1800)
        val modeAt = IntArray(stamp.size)
        val pos = IntArray(2)
        val pet = view as? PetView
        var n = 0
        var phase = 0
        val observer = view.viewTreeObserver
        val listener = android.view.ViewTreeObserver.OnDrawListener {
            if (n < stamp.size) {
                stamp[n] = System.nanoTime()
                modeAt[n++] = phase
            }
        }
        delay(150)
        var settled = -1L
        var final = "-"
        observer.addOnDrawListener(listener)
        try {
            if (view is HomeSceneView) {
                check(view.useSignature()) { "Timing visit $key ${view.visitBlock()}" }
                delay(1850)
                check(view.isShown && view.hasWindowFocus())
            } else {
                val v = requireNotNull(pet)
                v.getLocationOnScreen(pos)
                val down = now()
                val ox = pos[0] + v.width * .5f
                val oy = pos[1] + v.height * .5f
                fun send(action: Int, x: Float, y: Float) {
                    v.getLocationOnScreen(pos)
                    val e = MotionEvent.obtain(down,now(),action,x,y,0)
                    e.offsetLocation(-pos[0].toFloat(),-pos[1].toFloat())
                    try { v.dispatchTouchEvent(e) } finally { e.recycle() }
                }
                val x = v.screenWidth * .5f
                val y = v.screenHeight * .51f
                send(0,ox,oy)
                while (now() - down < 450) {
                    val t = (now() - down) / 450f
                    send(2,ox+(x-ox)*t,oy+(y-oy)*t)
                    delay(15)
                }
                val start = now()
                while (now() - start < 900) {
                    send(2,x+v.petSpriteSize*.55f*sin((now()-start)/900f*18.849556f),y)
                    delay(15)
                }
                check(v.state.name == "DRAGGING")
                // End in a deliberate sweep, without touching again during recovery.
                val launch = now()
                while (now() - launch < 180) {
                    val t = (now()-launch)/180f
                    send(2,x+210*t,y-120*t)
                    delay(15)
                }
                phase = 1
                val released = now()
                send(1,x+210,y-120)
                while (now()-released < 5500) {
                    delay(25)
                    if (v.state.name == "IDLE") {
                        settled = now()-released
                        break
                    }
                }
                delay(200)
                check(v.isShown && cloud() == null)
                final = v.state.name
            }
        } finally {
            if (observer.isAlive) observer.removeOnDrawListener(listener)
        }
        check(n > 5)
        val text = buildString {
            appendLine("phase,elapsed_us")
            repeat(n) { appendLine("${modeAt[it]},${(stamp[it]-stamp[0])/1000L}") }
        }
        File(folder,"draws.csv").writeText(text)
        val result = "$key draws=$n idle_ms=$settled final=$final"
        File(folder,"done.txt").writeText(result)
        File(out,"timing.txt").appendText("$result\n")
    }
}
