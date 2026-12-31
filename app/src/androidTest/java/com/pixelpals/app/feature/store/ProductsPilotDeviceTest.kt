package com.pixelpals.app.feature.store

import com.pixelpals.app.core.motion.MokiSurface
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.os.SystemClock
import android.view.View
import android.view.MotionEvent
import android.view.WindowManager
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.BuildConfig
import com.pixelpals.app.PetView
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.services.AppServices
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.data.backup.EquippedCosmeticBackup
import com.pixelpals.app.data.backup.ProgressBackupManager
import com.pixelpals.app.data.catalog.Cosmetic
import com.pixelpals.app.data.catalog.CosmeticCatalog
import com.pixelpals.app.data.catalog.CosmeticEquipment
import com.pixelpals.app.data.catalog.PilotAura
import com.pixelpals.app.data.repository.PixelPalsRepository
import com.pixelpals.app.data.prefs.PetGrowthStore
import com.pixelpals.app.data.prefs.SelectedPetStore
import com.pixelpals.app.data.repository.CoinQuote
import com.pixelpals.app.data.repository.CoinSpendResult
import com.pixelpals.app.feature.home.CompanionPreferences
import com.pixelpals.app.feature.home.ExtraMotionPainter
import com.pixelpals.app.feature.home.HomeSceneView
import com.pixelpals.app.feature.home.awaitInstinctActor
import com.pixelpals.app.feature.home.releaseReplay
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test

/** Only a disposable package may grant coins, change clothes or override growth. */
class ProductsPilotDeviceTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val args = InstrumentationRegistry.getArguments()
    private val repo by lazy { AppServices.repository(context) }
    private val output by lazy { File(context.filesDir, "pilot").apply { mkdirs() } }
    private val overflow get() = args.getString("trailBounds") == "true"
    // Preserve the historical 288 px comparison. The on-device control uses PetService's 80 dp.
    private val deviceScale get() = args.getString("deviceScale") == "true"
    private val spritePx get() = if (deviceScale) (80 * context.resources.displayMetrics.density).toInt() else 288

    private fun desktopFixture(pet: PetType, stage: PetStage): PetView {
        val widthPx = if (deviceScale) context.resources.displayMetrics.widthPixels else 1080
        val heightPx = if (deviceScale) context.resources.displayMetrics.heightPixels else 2412
        val natural = PetArtworkScale.overlayWindowSize(pet, spritePx, stage)
        val side = if (deviceScale) minOf(natural, (widthPx * .40f).toInt()).coerceAtLeast(spritePx) else natural
        return PetView(context, widthPx, heightPx, spritePx, pet, stage).apply {
            layoutParams = WindowManager.LayoutParams().apply {
                width = side
                height = side
                x = (widthPx - side).coerceIn(0, 340)
                y = (heightPx - side).coerceIn(0, 1100)
            }
            layout(0, 0, side, side)
        }
    }
    private val products by lazy { CosmeticCatalog.all(context).filter { it.pilot } }
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { textSize = 17f; color = -1 }

    @Before fun isolate() {
        assumeTrue(BuildConfig.DEBUG && context.packageName == "com.pixelpals.app.backupqaproducts" &&
            args.getString("disposablePackage") == context.packageName)
        com.pixelpals.app.database.AppDatabase.getDatabase(context).clearAllTables()
        check(context.getSharedPreferences("pixelpals_cosmetics", 0).edit().clear().commit())
        for (look in PetLook.entries) look.saveSelection(context, false)
        check(products.size == 6 && products.sumOf { it.coinPrice!! } == 490)
        CompanionPreferences(context).apply {
            hasSeenIntroduction = true
            reducedMotion = false
            restSchedule = restSchedule.copy(enabled = false, followDoNotDisturb = false)
        }
    }

    private fun item(id: String) = requireNotNull(CosmeticCatalog.findById(context, id))

    @Test fun tapsReleasesAndCancellationsReachBothHosts(): Unit = runBlocking {
        val ripple = CosmeticEquipment(touch = item("touch_ripple"))
        val petals = CosmeticEquipment(touch = item("touch_bloom"))
        val missing = mutableListOf<String>()
        fun touch(view: View, action: Int, x: Float, y: Float, duration: Long = 0) {
            val now = SystemClock.uptimeMillis()
            val event = MotionEvent.obtain(now - duration, now, action, x, y, 0)
            try { view.dispatchTouchEvent(event) } finally { event.recycle() }
        }
        fun dancer(view: View) = (view.javaClass.getDeclaredField("accents").apply {
            isAccessible = true
        }.get(view) as ExtraMotionPainter).motion
        withContext(Dispatchers.Main) {
            for (pet in PetType.entries) for (stage in PetStage.entries) {
                val key = "$pet/$stage"
                SelectedPetStore(context).save(pet)
                check(PetGrowthStore(context).debugSetStage(pet, stage))
                val room = HomeSceneView(context).apply {
                    reviewSeed = 42
                    layout(0, 0, 1000, 760)
                    equipment = ripple
                }
                try {
                    room.loadPet(pet, stage)
                    repeat(10) { room.advanceScene(40) }
                    room.draw(Canvas())
                    val actor = room.javaClass.getDeclaredField("actor").apply { isAccessible = true }.get(room) as RectF
                    val x = actor.centerX()
                    val y = actor.centerY()
                    val now = room.javaClass.getDeclaredField("activeTime").apply { isAccessible = true }.getLong(room)
                    touch(room, MotionEvent.ACTION_DOWN, x, y)
                    touch(room, MotionEvent.ACTION_CANCEL, x, y)
                    check(!dancer(room).active(now))
                    touch(room, MotionEvent.ACTION_DOWN, x, y)
                    touch(room, MotionEvent.ACTION_UP, x, y, 50)
                    if (!dancer(room).active(now)) missing.add("$key home tap")
                    room.pause()
                    check(!dancer(room).active(now))
                } finally { room.releasePet() }
                val desktop = desktopFixture(pet, stage)
                try {
                    desktop.draw(Canvas())
                    desktop.awaitInstinctActor()
                    val center = desktop.width * .5f
                    val motion = dancer(desktop)
                    assertRestingCadence(desktop, motion)
                    var clouds = 0
                    desktop.onCareAffordance = { clouds++ }
                    motion.configure(ripple)
                    touch(desktop, MotionEvent.ACTION_DOWN, center, center)
                    touch(desktop, MotionEvent.ACTION_CANCEL, center, center)
                    check(clouds == 0 && !motion.active(SystemClock.uptimeMillis()))
                    touch(desktop, MotionEvent.ACTION_DOWN, center, center)
                    touch(desktop, MotionEvent.ACTION_UP, center, center, 50)
                    if (clouds != 1 || !motion.active(SystemClock.uptimeMillis())) missing.add("$key overlay tap ($clouds)")
                    motion.configure(petals)
                    touch(desktop, MotionEvent.ACTION_DOWN, center, center)
                    val hold = desktop.javaClass.getDeclaredField("gestureRecognizer").apply { isAccessible = true }
                        .get(desktop)
                    (hold as com.pixelpals.app.core.motion.PetGestureRecognizer).onTime(SystemClock.uptimeMillis() + 1500)
                    touch(desktop, MotionEvent.ACTION_UP, center, center, 1500)
                    if (!motion.active(SystemClock.uptimeMillis()) || clouds != 1) missing.add("$key overlay hold")
                    desktop.pauseAnimation()
                    check(!motion.active(SystemClock.uptimeMillis()))
                } finally { desktop.releaseReplay() }
            }
        }
        check(missing.isEmpty()) { "Unrecognized gestures: $missing" }
    }

    /** Compare the same unmoving actor, without an autonomous action starting between samples. */
    private fun assertRestingCadence(view: PetView, motion: com.pixelpals.app.feature.home.ExtraMotion) {
        val aura = view.javaClass.getDeclaredField("equippedCosmetic").apply { isAccessible = true }
        val period = view.javaClass.getDeclaredMethod("nextFrameDelayMs", Boolean::class.javaPrimitiveType,
            Boolean::class.javaPrimitiveType).apply { isAccessible = true }
        val animated = view.javaClass.getDeclaredMethod("hasAnimatedCosmetic").apply { isAccessible = true }
        val original = aura.get(view)
        try {
            aura.set(view, null)
            motion.configure(CosmeticEquipment())
            val base = period.invoke(view, false, false)
            for (id in listOf("aura_lanterns", "aura_prism")) {
                aura.set(view, item(id))
                motion.configure(CosmeticEquipment(animated = item(id), touch = item("touch_ripple"),
                    trail = item("trail_comet")))
                // Expired marks are still in the ring until the next draw. Neither they nor an
                // expired tap should request a faster clock in the absence of real movement.
                val then = SystemClock.uptimeMillis() - 1500L
                motion.sample(0f, 20f, 150f, then)
                motion.sample(40f, 20f, 150f, then + 50L)
                check(motion.trigger(com.pixelpals.app.data.catalog.CosmeticEffect.Trigger.TAP, false, then))
                check(motion.count > 0 && animated.invoke(view) == false)
                check(base == period.invoke(view, false, false)) { "Cadence changed with $id" }
            }
        } finally {
            aura.set(view, original)
            motion.configure(CosmeticEquipment())
        }
    }

    @Test fun climbingAndLandingRestartTheTrailOnTheActualContactPlane() {
        val painter = ExtraMotionPainter().apply {
            configure(CosmeticEquipment(trail = item("trail_honey")))
        }
        val bitmap = Bitmap.createBitmap(240, 240, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        var time = 0L
        fun sample(plane: MokiSurface, x: Int, y: Int, flying: Boolean = false, pet: PetType = PetType.MOKI) {
            bitmap.eraseColor(0)
            painter.desktopTrail(canvas, pet, 120f, 120f, 150f, time, false, 1f, flying, x, y, plane)
            time += 40
        }
        try {
            for (plane in MokiSurface.entries) {
                val dx = when (plane) { MokiSurface.BOTTOM -> 1; MokiSurface.TOP -> -1; else -> 0 }
                val dy = when (plane) { MokiSurface.LEFT -> 1; MokiSurface.RIGHT -> -1; else -> 0 }
                sample(plane, 400, 400)
                check(painter.motion.count == 0)
                sample(plane, 400 + 16 * dx, 400 + 16 * dy)
                check(painter.motion.count == 1)
                var changed = 0
                for (y in 0 until 240) for (x in 0 until 240) if (bitmap.getPixel(x, y) != 0) {
                    changed++
                    check((x - 120) * dx + (y - 120) * dy < -42) { "Step not behind Moki on $plane" }
                    check((y - 120) * dx - (x - 120) * dy in 28..75) { "Off the wall on $plane" }
                }
                check(changed > 30) { "Missing mark on $plane" }
            }
            for (flying in listOf(false, true, false)) {
                sample(MokiSurface.BOTTOM, 400, 400, flying, PetType.PATITO)
                check(painter.motion.count == 0)
                sample(MokiSurface.BOTTOM, 416, 400, flying, PetType.PATITO)
                check(painter.motion.count == 1)
                val centerY = if (flying) 148 else 168
                check((centerY - 12..centerY + 12).any { y -> (40..76).any { x -> bitmap.getPixel(x, y) != 0 } })
            }
        } finally { bitmap.recycle() }
    }

    @Test fun desktopAccentsClearTheBadgeAndTaroSilhouette(): Unit = runBlocking {
        for (pet in listOf(PetType.GINGER, PetType.TARO)) {
            val look = requireNotNull(PetLook.forPet(pet))
            SelectedPetStore(context).save(pet)
            try {
                for (age in PetStage.entries) for (dressed in listOf(false, true)) {
                    check(PetGrowthStore(context).debugSetStage(pet, age))
                    if (dressed) check(look.prepare(context.assets, age))
                    look.saveSelection(context, dressed)
                    check(look.equipped() == dressed)
                    withContext(Dispatchers.Main) {
                        val view = desktopFixture(pet, age)
                        try {
                            view.draw(Canvas())
                            view.awaitInstinctActor()
                            verifyClearance(view, "$pet $age look=$dressed")
                        } finally { view.releaseReplay() }
                    }
                }
            } finally { look.saveSelection(context, false) }
        }
    }

    private fun verifyClearance(view: PetView, label: String) {
        val w = view.width
        val h = view.height
        val size = spritePx * PetArtworkScale.speciesSize(view.petType, view.petStage)
        val frame = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(frame)
        val pixels = IntArray(w * h)
        val actor = IntArray(w * h)
        val painter = PetView::class.java.getDeclaredField("accents").apply { isAccessible = true }
            .get(view) as ExtraMotionPainter
        fun number(name: String) = PetView::class.java.getDeclaredMethod(name)
            .apply { isAccessible = true }.invoke(view) as Float
        val cx = w * .5f + view.renderOffsetX
        val cy = h * .5f + number("getExtraCenterY")
        val prism = com.pixelpals.app.feature.home.SceneCosmeticPainter(context)
        val effect = item("aura_prism").effect
        view.hideBubble()
        view.draw(canvas)
        frame.getPixels(actor, 0, w, 0, 0, w, h)
        check(actor.any { it ushr 24 >= 128 }) { "$label empty reference" }
        view.showBubble("💛")
        for (left in listOf(false, true)) {
            view.windowX = if (left) view.screenWidth - spritePx else 0
            for (id in listOf("touch_bloom", "touch_ripple")) {
                painter.configure(CosmeticEquipment(touch = item(id)))
                val style = requireNotNull(painter.motion.touch)
                check(painter.motion.trigger(style.trigger, left, 1_000L))
                val clearance = number("touchClearance")
                check(clearance > 0) { "$label badge on wrong side" }
                repeat(24) { step ->
                    frame.eraseColor(0)
                    painter.front(canvas, cx, cy, size, 1_000L + style.durationMs * step / 24,
                        false, badgeBottom = clearance)
                    frame.getPixels(pixels, 0, w, 0, 0, w, h)
                    val first = pixels.indexOfFirst { it ushr 24 > 4 }
                    check(first >= 0 && first / w >= clearance.toInt()) { "$label $id left=$left step=$step" }
                }
            }
        }
        if (view.petType == PetType.TARO) {
            for (step in 0 until 48) {
                frame.eraseColor(0)
                prism.drawAt(canvas, effect, cx, cy, size, size, w.toFloat(), h.toFloat(),
                    step * .2f, 1f, taroDesktop = true)
                frame.getPixels(pixels, 0, w, 0, 0, w, h)
                val visible = pixels.count { it ushr 24 >= 128 }
                val collision = pixels.indices.count { pixels[it] ushr 24 >= 128 && actor[it] ushr 24 >= 128 }
                check(visible > 100 && collision == 0) { "$label step=$step overlap=$collision of $visible" }
            }
        }
        frame.recycle()
    }

    @Test fun fastTrailsStayInsideTheMovingWindowOnAllFourSurfaces() {
        val width = 300
        val height = 276
        val pad = 150
        val frame = Bitmap.createBitmap(width + 2 * pad, height + 2 * pad, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(frame.width * frame.height)
        val canvas = Canvas(frame)
        val painter = ExtraMotionPainter()
        try {
            for (id in listOf("trail_honey", "trail_comet")) {
                for (plane in MokiSurface.entries) for (sign in listOf(-1, 1)) {
                    val dx = when (plane) { MokiSurface.BOTTOM -> sign; MokiSurface.TOP -> -sign; else -> 0 }
                    val dy = when (plane) { MokiSurface.LEFT -> sign; MokiSurface.RIGHT -> -sign; else -> 0 }
                    val localX = -dx * 20
                    val localY = -dy * 20
                    for (step in listOf(24, 49, 94)) for (reduced in listOf(false, true)) {
                        painter.configure(CosmeticEquipment(trail = item(id)))
                        for (i in 0..3) {
                            frame.eraseColor(0)
                            canvas.save()
                            canvas.translate((pad + localX).toFloat(), (pad + localY).toFloat())
                            painter.desktopTrail(canvas, PetType.MOKI, width / 2f, height / 2f, 230f,
                                i * 36L, reduced, 1f, false, 600 + dx * i * step, 700 + dy * i * step,
                                plane, width, height, localX, localY)
                            canvas.restore()
                        }
                        check(painter.motion.count == 3)
                        frame.getPixels(pixels, 0, frame.width, 0, 0, frame.width, frame.height)
                        var visible = 0
                        for (index in pixels.indices) if (pixels[index] != 0) {
                            val x = index % frame.width - pad
                            val y = index / frame.width - pad
                            check(x in 1 until width - 1 && y in 1 until height - 1) {
                                "$id $plane $sign $step reduced=$reduced outside ($x,$y)"
                            }
                            visible++
                        }
                        check(visible > 30) { "$id missing on $plane" }
                    }
                }
            }
        } finally { frame.recycle() }
    }

    @Suppress("DEPRECATION")
    private fun withoutArt(aura: PilotAura, empty: Boolean): Context {
        val original = context.resources
        val altered = object : Resources(original.assets, original.displayMetrics, original.configuration) {
            override fun getDrawable(id: Int, theme: Theme?): android.graphics.drawable.Drawable {
                if (id != aura.resource) return original.getDrawable(id, theme)
                if (empty) return android.graphics.drawable.ColorDrawable(0)
                throw NotFoundException("Missing pilot illustration")
            }
        }
        return object : ContextWrapper(context) {
            override fun getApplicationContext() = this
            override fun getResources(): Resources = altered
        }
    }

    @Test fun missingOrBlankAuraCannotDebitAndARecoveringOwnerKeepsIt(): Unit = runBlocking {
        repo.grantCoins(null, 500 - repo.getCoinBalance(null))
        for (aura in PilotAura.entries) {
            val item = item(aura.id)
            val coins = repo.getCoinBalance(null)
            val quote = CoinQuote(coins, requireNotNull(item.coinPrice))
            for (empty in listOf(false, true)) {
                val damaged = withoutArt(aura, empty)
                check(RepositoryStoreDataSource(damaged).missingArtwork() == setOf(aura.id))
                val brokenRepo = PixelPalsRepository(damaged)
                val result = brokenRepo.purchaseCosmeticWithCoins("ginger", item.id, quote)
                check(result is CoinSpendResult.Failure && result.reason == "pilot_artwork")
                check(repo.getCoinBalance(null) == coins && !repo.isCosmeticOwned(item.productId))
            }
            check(repo.purchaseCosmeticWithCoins("ginger", item.id, quote) == CoinSpendResult.Purchased)
            repo.setEquippedCosmetic("ginger", item.id)
            val damaged = withoutArt(aura, false)
            val brokenRepo = PixelPalsRepository(damaged)
            check(brokenRepo.purchaseCosmeticWithCoins("ginger", item.id) == CoinSpendResult.AlreadyOwned)
            check(brokenRepo.getCosmeticEquipment("ginger").animated?.id == item.id)
            check(repo.getCoinBalance(null) == coins - requireNotNull(item.coinPrice))
            withContext(Dispatchers.Main) {
                val image = Bitmap.createBitmap(320, 320, Bitmap.Config.ARGB_8888)
                val painter = com.pixelpals.app.feature.home.SceneCosmeticPainter(damaged)
                painter.drawAt(Canvas(image), item.effect, 160f, 160f, 240f, 240f, 320f, 320f, .8f, 1f)
                check((0 until 320).any { y -> (0 until 320).any { x -> image.getPixel(x, y) ushr 24 != 0 } })
                image.recycle()
            }
        }
    }

    @Test fun priceBoundariesAndCompetingQuotes(): Unit = runBlocking {
        val bloom = item("touch_bloom")
        val database = com.pixelpals.app.database.AppDatabase.getDatabase(context)
        for (coins in listOf(0, 53, 54, 58, 59, 60, 61)) {
            database.clearAllTables()
            repo.grantCoins(null, coins - repo.getCoinBalance(null))
            val tasks = listOf("corgi", "ginger").map { id ->
                async(Dispatchers.IO) { repo.purchaseCosmeticWithCoins(id, bloom.id, CoinQuote(coins, 60)) }
            }
            val results = tasks.map { it.await() }
            if (coins < 60) check(results.all { it == CoinSpendResult.InsufficientFunds }) { "$coins $results" }
            else check(results.count { it == CoinSpendResult.Purchased } == 1) { "$coins $results" }
            check(repo.getCoinBalance(null) == if (coins >= 60) coins - 60 else coins)
            check(repo.isCosmeticOwned(bloom.productId) == (coins >= 60))
        }
    }

    @Test fun unavailableReturnNeverPromotesADifferentWish() {
        check(context.getSharedPreferences("store_wishes", 0).edit().clear().commit())
        val prefs = ExtraWishes(context)
        val bloom = item("touch_bloom")
        val prism = item("aura_prism")
        val corgi = StoreUiState(selectedPet = PetType.CORGI, cosmetics = listOf(prism))
        val ginger = corgi.copy(selectedPet = PetType.GINGER)
        for (state in listOf(corgi, ginger)) check(prefs.toggle(state.selectedPet, prism))
        prefs.rememberReturn(corgi.selectedPet, bloom.id)
        check(prefs.goal(corgi) == null)
        check(prefs.list(corgi) == listOf(prism.id))
        check(prefs.previous(ginger) == null && prefs.goal(ginger)?.id == prism.id)
        val resumed = corgi.copy(cosmetics = listOf(prism, bloom))
        check(prefs.goal(resumed)?.id == bloom.id)
        check(prefs.previous(ginger.copy(cosmetics = resumed.cosmetics))?.id == bloom.id)
        prefs.bought(bloom)
        check(prefs.goal(resumed)?.id == prism.id)
        check(context.getSharedPreferences("store_wishes", 0).edit().clear().commit())
    }

    @Test fun trialSurvivesReopeningWithoutChangingGrowthAndClearsAfterBuying() {
        val bloom = item("touch_bloom")
        val pet = PetType.CORGI
        val prefs = ExtraWishes(context)
        val oldStage = com.pixelpals.app.core.stage.PetStageRegistry.stageOf(pet)
        val preview = PetStage.entries.first { it != oldStage }
        val goal = android.os.Bundle().apply {
            putString("pet", pet.name)
            putString("age", preview.name)
            putString("id", bloom.id)
            putBoolean("desktop", true)
        }
        prefs.bought(bloom)
        check(prefs.toggle(pet, bloom))
        prefs.remember(pet, bloom, goal)
        val after = ExtraWishes(context)
        check(after.trial(pet, bloom)?.getBoolean("desktop") == true)
        check(after.trial(pet, bloom)?.getString("age") == preview.name)
        check(after.trial(PetType.GINGER, bloom) == null)
        check(com.pixelpals.app.core.stage.PetStageRegistry.stageOf(pet) == oldStage)
        after.bought(bloom)
        check(prefs.trial(pet, bloom) == null)
        check(prefs.goal(StoreUiState(selectedPet = pet, cosmetics = listOf(bloom))) == null)
    }

    @Test fun purchasesAndLocalRestore(): Unit = runBlocking {
        val bloom = item("touch_bloom")
        check(!repo.isCosmeticOwned(bloom.productId)) { "Use a fresh disposable install" }
        check(runCatching { repo.setEquippedCosmetic("corgi", bloom.id) }.isFailure)
        val start = repo.getCoinBalance(null)
        repo.grantCoins(null, 60 - start)
        repo.purchaseCosmeticWithCoins("corgi", bloom.id, CoinQuote(59, 60))
        check(!repo.isCosmeticOwned(bloom.productId) && repo.getCoinBalance(null) == 60)
        check(repo.purchaseCosmeticWithCoins("corgi", bloom.id, CoinQuote(60, 60)) == CoinSpendResult.Purchased)
        check(repo.getCoinBalance(null) == 0)
        check(repo.purchaseCosmeticWithCoins("ginger", bloom.id) == CoinSpendResult.AlreadyOwned)
        val all = listOf(bloom, item("aura_lanterns"), item("tint_golden"), item("trail_honey"))
        for (extra in all) {
            if (!repo.isCosmeticOwned(extra.productId)) {
                repo.grantCoins(null, extra.coinPrice!!)
                check(repo.purchaseCosmeticWithCoins("corgi", extra.id) == CoinSpendResult.Purchased)
            }
            repo.setEquippedCosmetic("corgi", extra.id)
        }
        repo.setEquippedCosmetic("ginger", bloom.id)
        val backup = ProgressBackupManager(context)
        val snapshot = backup.snapshot()
        val choices = repo.getCosmeticEquipment("corgi")
        check(all.all { it.id in choices })
        repo.setEquippedCosmetic("corgi", null)
        backup.restore(snapshot.copy(equippedCosmetics = snapshot.equippedCosmetics.orEmpty() +
            EquippedCosmeticBackup("lumi", "trail_comet", touchId = "touch_ripple")))
        check(repo.getCosmeticEquipment("corgi") == choices)
        check(repo.getCosmeticEquipment("lumi") == CosmeticEquipment())
        check(repo.getCosmeticEquipment("ginger") == CosmeticEquipment(touch = bloom))
        check(repo.getCoinBalance(null) == 0)
        for (pet in listOf("corgi", "ginger")) repo.setEquippedCosmetic(pet, null)
    }

    /** Output from the real fitting view at fixed 40 ms steps. No screenshot of the launcher. */
    @Test fun fittingSequences(): Unit = runBlocking {
        assumeTrue(args.getString("sequence") == "true")
        val dir = File(context.filesDir, "movement").apply { mkdirs() }
        val slot = Bitmap.createBitmap(1000, 760, Bitmap.Config.ARGB_8888)
        val frame = Bitmap.createBitmap(960, 400, Bitmap.Config.ARGB_8888)
        val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG)
        val label = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 25f; color = -1 }
        val names = listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI)
        val actor = HomeSceneView::class.java.getDeclaredField("actor").apply { isAccessible = true }
        val accents = HomeSceneView::class.java.getDeclaredField("accents").apply { isAccessible = true }
        var index = 0
        withContext(Dispatchers.Main) {
            for ((i, product) in products.withIndex()) {
                val stage = if (i % 2 == 0) PetStage.BABY else PetStage.ADULT
                val rooms = names.map { pet ->
                    HomeSceneView(context).apply {
                        reviewSeed = 42
                        layout(0, 0, 1000, 760)
                        equipment = CosmeticEquipment().equip(product)
                        fittingItem = product
                        loadPet(pet, stage, plainPreview = true)
                    }
                }
                val success = BooleanArray(3)
                try {
                    repeat(68) { step ->
                        val target = Canvas(frame)
                        target.drawColor(0xff24253b.toInt())
                        target.drawText(product.displayName + "   ·   " + (if (stage == PetStage.BABY) "Bebé" else "Adulto"), 14f, 33f, label)
                        for ((j, room) in rooms.withIndex()) {
                            if (step == 4 || step == 36 && product.effect is com.pixelpals.app.data.catalog.CosmeticEffect.TouchEffect)
                                room.demonstrateExtra()
                            room.advanceScene(40)
                            slot.eraseColor(0)
                            room.draw(Canvas(slot))
                            val history = (accents.get(room) as ExtraMotionPainter).motion
                            if (history.trail == null || history.count > 0) success[j] = true
                            val bounds = actor.get(room) as RectF
                            val span = if (stage == PetStage.BABY) 332 else 426
                            val x = (bounds.centerX().toInt() - span / 2).coerceIn(0, 1000 - span)
                            val y = (bounds.centerY().toInt() - span / 2).coerceIn(0, 760 - span)
                            target.drawBitmap(slot, Rect(x, y, x + span, y + span),
                                Rect(320 * j + 2, 48, 320 * (j + 1) - 2, 364), bitmapPaint)
                            target.drawText(names[j].name, 320f * j + 12, 391f, ink)
                        }
                        withContext(Dispatchers.IO) {
                            File(dir, "${index++.toString().padStart(4, '0')}.jpg").outputStream().use {
                                check(frame.compress(Bitmap.CompressFormat.JPEG, 94, it))
                            }
                        }
                    }
                    check(success.all { it }) { "No trail for ${product.id} ${success.toList()}" }
                } finally { rooms.forEach { it.releasePet() } }
            }
        }
        slot.recycle()
        frame.recycle()
    }

    @Test fun clothingStageAndSurfaceMatrix(): Unit = runBlocking {
        val selected = args.getString("pets")?.split(",")
        val metrics = context.resources.displayMetrics
        File(output, "scale.tsv").writeText("deviceScale\tdensityDpi\tspritePx\n$deviceScale\t${metrics.densityDpi}\t$spritePx\n")
        val cost = if (args.getString("profileRoster") == "true") {
            val dir = File(context.filesDir, "live/cost").apply { mkdirs() }
            File(dir, "matrix.tsv").writeText("pet\tstage\tlook\tsurface\tround\tslot\tmode\tframes\tthreadNs\n")
            LiveProductSweep(context, "cost", { error("No attached window in an isolated CPU pass") })
        } else null
        if (overflow) File(output, "trails.tsv").writeText(
            "pet\tstage\tlook\tsurface\tid\tdirection\tstepPercent\tinside\toutside\tmaxOffset\n")
        val results = File(output, "matrix.tsv")
        if (cost == null) results.writeText("pet\tstage\tlook\tsurface\titem\tchangedPixels\n")
        if (cost == null) File(output, "margins.tsv").writeText(
            "pet\tstage\tlook\tsurface\titem\tmarginPx\tchangedPixels\tclearDark\tclearLight\n")
        val failures = mutableListOf<String>()
        val ordered = listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI, PetType.MOKI, PetType.PATITO, PetType.TELA)
        for (pet in (ordered + PetType.entries).distinct()) {
            if (selected != null && pet.name !in selected) continue
            val look = requireNotNull(PetLook.forPet(pet))
            val sheet = Bitmap.createBitmap(6 * 206, 8 * 224, Bitmap.Config.ARGB_8888)
            sheet.eraseColor(0xff24253b.toInt())
            val canvas = Canvas(sheet)
            val timeline = if (args.getString("moments") == "true")
                Bitmap.createBitmap(4 * 654, 2 * 6 * 160, Bitmap.Config.ARGB_8888).apply {
                    eraseColor(0xff24253b.toInt())
                } else null
            val moments = timeline?.let { Canvas(it) }
            for (age in PetStage.entries) for (dressed in listOf(false, true)) {
                SelectedPetStore(context).save(pet)
                check(PetGrowthStore(context).debugSetStage(pet, age))
                if (dressed) check(look.prepare(context.assets, age))
                look.saveSelection(context, dressed)
                check(look.equipped() == dressed)
                val label = "$pet\t$age\t$dressed"
                val row = age.ordinal * 4 + if (dressed) 2 else 0
                withContext(Dispatchers.Main) {
                    val room = HomeSceneView(context).apply {
                        reviewSeed = 42
                        layout(0, 0, 1000, 760)
                    }
                    try {
                        room.loadPet(pet, age)
                        repeat(12) { room.advanceScene(40) }
                        if (cost != null) cost.commands(room, "$label\tHome", pet.ordinal * 4 + row / 2)
                        else capture(room, row, canvas, "$label\tHome", results, failures, moments)
                    } finally { room.releasePet() }
                    val desktop = desktopFixture(pet, age)
                    try {
                        desktop.draw(Canvas())
                        desktop.awaitInstinctActor()
                        desktop.hideBubble()
                        if (cost != null) cost.commands(desktop, "$label\tDesktop", pet.ordinal * 4 + row / 2)
                        else capture(desktop, row + 1, canvas, "$label\tDesktop", results, failures, moments)
                    } finally { desktop.releaseReplay() }
                }
            }
            look.saveSelection(context, false)
            if (cost == null) File(output, "$pet.png").outputStream().use { check(sheet.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            sheet.recycle()
            timeline?.let {
                File(output, "$pet-moments.png").outputStream().use { out ->
                    check(it.compress(Bitmap.CompressFormat.PNG, 100, out))
                }
                it.recycle()
            }
        }
        check(failures.isEmpty()) { "Invisible effects: ${failures.take(20)} (${failures.size})" }
    }

    /** Same view, same window metrics. Count real paint outside its bounds on a padded reference. */
    private fun paddedTrail(view: PetView, painter: ExtraMotionPainter, label: String) {
        fun field(name: String) = PetView::class.java.getDeclaredField(name).apply { isAccessible = true }
        val pad = view.width / 2
        val w = view.width + 2 * pad
        val h = view.height + 2 * pad
        val frame = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val pixels = Canvas(frame).apply { translate(pad.toFloat(), pad.toFloat()) }
        val before = IntArray(w * h)
        val after = IntArray(before.size)
        val empty = CosmeticEquipment()
        field("equippedCosmetic").set(view, null)
        painter.configure(empty)
        view.draw(pixels)
        frame.getPixels(before, 0, w, 0, 0, w, h)
        val size = field("bodySize").getFloat(view).coerceAtMost(view.width * .85f)
        val cx = view.width * .5f + view.windowX
        val base = view.height * .5f + (field("behaviorLazy").get(view) as
            com.pixelpals.app.feature.overlay.behavior.BaseBehavior).cosmeticCenterOffsetY(view.height.toFloat()) +
            size * .405f + view.windowY
        val rows = StringBuilder()
        val key = label.split('\t')
        try {
            for (product in products.filter { it.id.startsWith("trail_") }) {
                for (direction in listOf(1, -1)) for (step in listOf(6, 10, 12)) {
                    painter.configure(empty.equip(product))
                    val time = SystemClock.uptimeMillis()
                    for (i in 3 downTo 1) painter.motion.sample(cx - direction * size * step * i / 100f,
                        base, size, time - 36L * i)
                    frame.eraseColor(0)
                    view.draw(pixels)
                    frame.getPixels(after, 0, w, 0, 0, w, h)
                    var inside = 0
                    var outside = 0
                    var maxOffset = 0
                    for (i in before.indices) {
                        if (before[i] == after[i]) continue
                        val x = i % w - pad
                        val y = i / w - pad
                        val excess = maxOf(maxOf(-x, x - view.width + 1), maxOf(-y, y - view.height + 1))
                        if (excess > 0) {
                            outside++
                            maxOffset = maxOf(maxOffset, excess)
                        } else inside++
                    }
                    rows.appendLine("$label\t${product.id}\t$direction\t$step\t$inside\t$outside\t$maxOffset")
                    if (step == 10 && key.first() in listOf("CORGI", "TELA", "PATITO", "TARO") &&
                        key[1] == "ADULT" && key[2] == "true") {
                        val pen = Paint().apply {
                            style = Paint.Style.STROKE
                            color = 0xffe95345.toInt()
                            strokeWidth = 1.5f
                        }
                        pixels.drawRect(-2f, -2f, view.width + 2f, view.height + 2f, pen)
                        File(output, "guide-${key.first()}-${product.id}-$direction.png").outputStream().use {
                            check(frame.compress(Bitmap.CompressFormat.PNG, 100, it))
                        }
                    }
                }
            }
            File(output, "trails.tsv").appendText(rows.toString())
        } finally {
            painter.configure(empty)
            frame.recycle()
        }
    }

    // Use the entire uncropped buffer. These channel deltas are diagnostics, not a perceptual score.
    private fun recordMargins(key: String, width: Int, height: Int, before: IntArray, after: IntArray, count: Int) {
        fun channel(color: Int, shift: Int, background: Int): Int {
            val a = color ushr 24
            return (((color ushr shift) and 255) * a + background * (255 - a)) / 255
        }
        fun noticeable(a: Int, b: Int, background: Int): Boolean {
            for (shift in 0..16 step 8) {
                if (kotlin.math.abs(channel(a, shift, background) - channel(b, shift, background)) >= 48) return true
            }
            return false
        }
        var margin = minOf(width, height)
        var dark = 0
        var light = 0
        for (i in before.indices) {
            if (before[i] == after[i]) continue
            val x = i % width
            val y = i / width
            margin = minOf(margin, minOf(x, width - x - 1), minOf(y, height - y - 1))
            if (noticeable(before[i], after[i], 32)) dark++
            if (noticeable(before[i], after[i], 240)) light++
        }
        File(output, "margins.tsv").appendText("$key\t$margin\t$count\t$dark\t$light\n")
    }

    private fun capture(view: View, row: Int, sheet: Canvas, label: String, file: File, failures: MutableList<String>,
                        moments: Canvas?) {
        fun field(name: String) = view.javaClass.getDeclaredField(name).apply { isAccessible = true }
        val painter = field("accents").get(view) as ExtraMotionPainter
        if (overflow && view is PetView) paddedTrail(view, painter, label)
        val width = view.width
        val height = view.height
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val home = view as? HomeSceneView
        val desktop = view as? PetView
        val before = IntArray(width * height)
        val after = IntArray(width * height)
        fun set(equipment: CosmeticEquipment) {
            if (home != null) home.equipment = equipment else {
                field("equippedCosmetic").set(view, equipment.animated)
                painter.configure(equipment)
            }
        }
        set(CosmeticEquipment())
        view.draw(canvas)
        bitmap.getPixels(before, 0, width, 0, 0, width, height)
        val actor = home?.let { field("actor").get(it) as RectF }
        val cx = actor?.centerX() ?: width * .5f
        val cy = actor?.centerY() ?: height * .5f
        val size = actor?.width() ?: field("bodySize").getFloat(view).coerceAtMost(width * .85f)
        val span = if (actor != null) minOf(420, height) else width
        val left = (cx.toInt() - span / 2).coerceIn(0, width - span)
        val top = (cy.toInt() - span / 2).coerceIn(0, height - span)
        for ((column, item) in products.withIndex()) {
            set(CosmeticEquipment().equip(item))
            val now = home?.let { field("activeTime").getLong(it) } ?: SystemClock.uptimeMillis()
            painter.motion.touch?.let { painter.motion.trigger(it.trigger, false, now - 280) }
            if (painter.motion.trail != null) {
                val base = actor?.bottom ?: (cy + (field("behaviorLazy").get(view) as
                    com.pixelpals.app.feature.overlay.behavior.BaseBehavior).cosmeticCenterOffsetY(height.toFloat()) + size * .405f)
                for (i in 3 downTo 1) painter.motion.sample(cx + (desktop?.windowX ?: 0) - size * .1f * i,
                    base + (desktop?.windowY ?: 0), size, now - i * 36L)
            }
            bitmap.eraseColor(0)
            view.draw(canvas)
            bitmap.getPixels(after, 0, width, 0, 0, width, height)
            val delta = before.indices.count { before[it] != after[it] }
            val key = "$label\t${item.id}"
            file.appendText("$key\t$delta\n")
            if (delta < 10) failures.add(key)
            recordMargins(key, width, height, before, after, delta)
            val x = column * 206
            val y = row * 224
            sheet.drawBitmap(bitmap, Rect(left, top, left + span, top + span), Rect(x, y, x + 204, y + 204), ink)
            sheet.drawText(item.id, x + 6f, y + 221f, ink)
            if (moments != null) {
                val start = row / 2 * 654
                val level = (row % 2 * 6 + column) * 160
                val hand = (row / 2 + row % 2) % 2 == 0
                val frame = painter.motion
                val duration = frame.touch?.durationMs ?: frame.trail?.durationMs
                val originalClock = home?.let { field("activeTime").getLong(it) }
                val overlayClock = desktop?.let { field("cosmeticClock").getFloat(it) }
                val phase = listOf(.08f, .29f, .54f, .78f, 1.05f)
                val fill = Paint().apply { color = if (hand) 0xfff9ecd4.toInt() else 0xff333957.toInt() }
                for ((i, fraction) in phase.withIndex()) {
                    frame.reset()
                    val time = if (home == null) SystemClock.uptimeMillis() else
                        if (duration == null) 1500L + 750L * i else 1500L
                    if (home != null) field("activeTime").setLong(home, time)
                    if (desktop != null && duration == null) field("cosmeticClock").setFloat(desktop, .75f * i)
                    val elapsed = ((duration ?: 0) * fraction).toLong()
                    frame.touch?.let { frame.trigger(it.trigger, hand, time - elapsed) }
                    if (frame.trail != null) {
                        val base = actor?.bottom ?: (cy + (field("behaviorLazy").get(view) as
                            com.pixelpals.app.feature.overlay.behavior.BaseBehavior).cosmeticCenterOffsetY(height.toFloat()) + size * .405f)
                        for (j in 3 downTo 0) frame.sample(cx + (desktop?.windowX ?: 0) +
                            (if (hand) 1 else -1) * size * .1f * j, base + (desktop?.windowY ?: 0), size, time - j * 36L)
                        for (j in 0 until frame.count) frame.timestamps[j] -= elapsed
                    }
                    bitmap.eraseColor(0)
                    view.draw(canvas)
                    if (duration != null && i == 4) check(!frame.active(time)) { "Stale effect $key" }
                    val l = start + i * 130
                    val dst = Rect(l, level, l + 128, level + 128)
                    moments.drawRect(dst, fill)
                    moments.drawBitmap(bitmap, Rect(left, top, left + span, top + span), dst, ink)
                }
                if (originalClock != null) field("activeTime").setLong(home, originalClock)
                if (overlayClock != null) field("cosmeticClock").setFloat(desktop, overlayClock)
                val title = label.split('\t')
                val outfit = if (title[2] == "true") "look" else "base"
                moments.drawText("${title[0]} · ${title[1]} · $outfit · ${title[3]} · ${item.id}", start + 8f, level + 150f, ink)
            }
        }
        bitmap.recycle()
    }
}
