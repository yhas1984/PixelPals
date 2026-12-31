package com.pixelpals.app.feature.home

import android.graphics.*
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.BuildConfig
import com.pixelpals.app.core.services.AppServices
import com.pixelpals.app.data.backup.ProgressBackupCodec
import com.pixelpals.app.data.backup.ProgressBackupManager
import com.pixelpals.app.data.backup.RoomThemeBackup
import com.pixelpals.app.data.repository.CoinQuote
import com.pixelpals.app.data.repository.CoinSpendResult
import com.pixelpals.app.database.AppDatabase
import com.pixelpals.app.database.DecorationInventoryEntity
import com.pixelpals.app.database.TreasureItem
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.data.prefs.PetGrowthStore
import com.pixelpals.app.data.prefs.SelectedPetStore
import com.pixelpals.app.database.HomeDecorationEntity
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Study H01. Only substitute the wall and floor in an isolated drawing, keeping Home's actual layers. */
class ConservatoryStudyTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val root by lazy { File(context.filesDir, "conservatory").apply { mkdirs() } }
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private fun fill(rgb: Long) = ink.apply {
        shader = null
        color = rgb.toInt()
        style = Paint.Style.FILL
    }
    private fun line(rgb: Long, size: Float) = fill(rgb).apply {
        strokeWidth = size
        style = Paint.Style.STROKE
    }

    private val sketch = GlassWall()
    private fun Canvas.glasshouse(hour: Int, seconds: Float) = sketch.draw(this, hour, seconds)

    private val app by lazy { AppServices.repository(context) }
    private val db by lazy { AppDatabase.getDatabase(context) }
    private val homes by lazy { CompanionRepository(context) }
    private val product = "room_conservatory"
    private val snapshot by lazy { File(root, "homes.json") }
    private val history by lazy { File(root, "persistence.tsv") }
    private val other = "room_missing_test"
    private var draws = 0
    private var clock = -1f
    private var unavailable = false
    private val glass = RoomWall { canvas, hour, seconds ->
        draws++
        clock = seconds
        canvas.glasshouse(hour, seconds)
    }
    private val offers = listOf(
        RoomTheme(product, 200) { if (unavailable) throw java.io.IOException("no theme") else glass },
        RoomTheme(other, 201) { null },
    )
    private val choices by lazy { app.roomThemes(offers) }
    private val backup by lazy { ProgressBackupManager(context, db, offers) }

    private fun isolated() {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue(BuildConfig.DEBUG && args.getString("study") == "true" &&
            args.getString("studyLayout") == "full" && args.getString("persistentRooms") == "true" &&
            args.getString("disposablePackage") == context.packageName &&
            context.packageName == "com.pixelpals.app.backupqaproducts")
    }

    private fun base(pet: PetType) = HomeEnvironment.entries[pet.ordinal % HomeEnvironment.entries.size]

    private suspend fun persisted(pet: PetType): List<HomeDecorationEntity> {
        val id = pet.name.lowercase()
        val actual = homes.dao.getPlacements(id)
        val profile = checkNotNull(homes.dao.getHome(id))
        check(profile.environment == base(pet).name && profile.favoriteObject == "ceramic_bowl" &&
            profile.desktopObject == "ball" && profile.selectedTreasureId == "walking_flower") { "$pet profile" }
        check(actual.size == 15 && actual.toSet() == layoutFor(pet, false).toSet()) { "$pet placements" }
        return actual.sortedBy { it.row }
    }

    private suspend fun verifyHomes(step: String, hasTheme: (PetType) -> Boolean) {
        val coins = app.getCoinBalance(null)
        check(coins == 37)
        for (pet in PetType.entries) {
            val items = persisted(pet)
            val chosen = choices.current(pet)?.product
            check(chosen == product.takeIf { hasTheme(pet) }) { "$pet $step $chosen" }
            history.appendText("$step\t$pet\t$coins\t${base(pet)}\t${chosen ?: "original"}\t${items.size}\n")
        }
    }

    /** All inventory, profiles and debits are in the real Room database of the disposable package. */
    @Test fun acquireAndSelect(): Unit = runBlocking {
        isolated()
        check(!app.isProductOwned(product) && RoomThemes.catalogue.isEmpty())
        check(app.roomThemes().purchase(product, CoinQuote(237, 200)) is CoinSpendResult.Failure)
        history.writeText("step\tpet\tcoins\tbase\ttheme\tslots\n")
        val now = System.currentTimeMillis()
        db.treasureDao().insertTreasure(TreasureItem("🌸", 1, now, now))
        val pets = PetType.entries
        for (pet in pets) {
            homes.setEnvironment(pet, base(pet))
            for (item in layoutFor(pet, false)) {
                homes.dao.own(DecorationInventoryEntity(item.decorationId, now))
                check(homes.place(pet, item.decorationId, item.column, item.row))
            }
            check(homes.chooseObject(pet, "ceramic_bowl", false))
            check(homes.chooseObject(pet, "ball", true))
            check(homes.selectTreasure(pet, "walking_flower"))
            persisted(pet)
        }
        app.grantCoins(null, 199 - app.getCoinBalance(null))
        val forged = RoomThemeBackup("ginger", product)
        backup.restore(backup.snapshot().copy(roomThemes = listOf(forged)))
        check(choices.current(PetType.GINGER) == null && !app.isProductOwned(product))
        check(!choices.select(PetType.entries[1], null, product))
        check(choices.purchase(product, CoinQuote(199, 200)) == CoinSpendResult.InsufficientFunds)
        check(app.getCoinBalance(null) == 199)
        app.grantCoins(null, 38)
        // A legacy generic grant still owns the old tint. The new type check is scoped to room themes.
        app.grantOwnedProduct("cos_tint_sunset", "debug_preview")
        check(app.purchaseCosmeticWithCoins("ginger", "tint_sunset") == CoinSpendResult.AlreadyOwned)
        val quote = CoinQuote(237, 200)
        check(choices.purchase("unknown", quote) is CoinSpendResult.Failure)
        check(choices.purchase(other, CoinQuote(237, 201)) is CoinSpendResult.Failure)
        check(choices.purchase(product, CoinQuote(236, 200)) == CoinSpendResult.QuoteChanged)
        check(choices.purchase(product, CoinQuote(237, 199)) == CoinSpendResult.QuoteChanged)
        check(app.getCoinBalance(null) == 237 && !app.isProductOwned(product))
        val callers = 24
        val results = List(callers) { async(Dispatchers.IO) { choices.purchase(product, quote) } }.awaitAll()
        check(results.count { it == CoinSpendResult.Purchased } == 1 &&
            results.count { it == CoinSpendResult.AlreadyOwned } == callers - 1) { results.groupingBy { it }.eachCount() }
        check(db.ownedProductDao().getAll().count { it.productId == product && it.productType == "room_theme" } == 1)
        verifyHomes("bought") { false }
        check(!choices.select(PetType.CORGI, null, "look_corgi_explorer"))
        for (pet in pets.filter { it.ordinal % 2 == 0 }) check(choices.select(pet, null, product))
        verifyHomes("mixed") { it.ordinal % 2 == 0 }
        snapshot.writeText(ProgressBackupCodec.encode(backup.snapshot()))
    }

    /** Run after a force-stop. The copy may propose a selection, never an entitlement or a layout. */
    @Test fun restoreAndChange(): Unit = runBlocking {
        isolated()
        verifyHomes("restart") { it.ordinal % 2 == 0 }
        val saved = requireNotNull(ProgressBackupCodec.decode(snapshot.readText()))
        check(saved.roomThemes?.size == 12)
        for (pet in PetType.entries) {
            val old = choices.current(pet)?.product
            check(choices.select(pet, old, if (old == null) product else null))
            check(!choices.select(pet, old, old))
        }
        verifyHomes("reversed") { it.ordinal % 2 == 1 }
        backup.restore(saved.copy(roomThemes = null))
        verifyHomes("legacy") { it.ordinal % 2 == 1 }
        backup.restore(saved.copy(roomThemes = PetType.entries.map { RoomThemeBackup(it.name.lowercase(), other) }))
        verifyHomes("unowned") { it.ordinal % 2 == 1 }
        backup.restore(saved)
        verifyHomes("restored") { it.ordinal % 2 == 0 }
        unavailable = true
        check(!choices.select(PetType.entries[1], null, product))
        check(choices.load(PetType.entries.first()) == null)
        verifyHomes("missing") { it.ordinal % 2 == 0 }
        unavailable = false
        check(choices.load(PetType.entries.first()) === glass)
        check(choices.purchase(product, CoinQuote(37, 200)) == CoinSpendResult.AlreadyOwned)
        for (pet in PetType.entries.filter { it.ordinal % 2 == 1 }) check(choices.select(pet, null, product))
        verifyHomes("all") { true }
    }

    @Test fun delayedArtworkCannotReplaceALaterChoice(): Unit = runBlocking {
        isolated()
        val pet = PetType.GINGER
        val entitlement = checkNotNull(db.ownedProductDao().getByProductId(product))
        check(choices.current(pet)?.product == product)
        // The current selection can change between the start and the completion of a decode.
        suspend fun race(action: suspend (RoomThemes) -> Unit, later: suspend () -> Unit) =
            kotlinx.coroutines.coroutineScope {
                val started = kotlinx.coroutines.CompletableDeferred<Unit>()
                val finish = kotlinx.coroutines.CompletableDeferred<Unit>()
                val slow = app.roomThemes(listOf(RoomTheme(product, 200) {
                    started.complete(Unit)
                    finish.await()
                    glass
                }))
                val job = async { action(slow) }
                kotlinx.coroutines.withTimeout(4_000) { started.await() }
                try { later() } finally { finish.complete(Unit) }
                job.await()
            }
        race({ check(it.load(pet) == null) }, { check(choices.select(pet, product, null)) })
        try {
            race({ check(!it.select(pet, null, product)) }, { db.ownedProductDao().deleteByProductId(product) })
            check(choices.current(pet) == null)
            db.ownedProductDao().upsert(entitlement.copy(productType = "look"))
            check(!choices.select(pet, null, product))
            check(choices.purchase(product, CoinQuote(37, 200)) is CoinSpendResult.Failure)
        } finally {
            db.ownedProductDao().upsert(entitlement)
        }
        check(choices.current(pet) == null)
        check(choices.select(pet, null, product))
        try {
            race({ check(it.load(pet) == null) }, { db.ownedProductDao().deleteByProductId(product) })
        } finally {
            db.ownedProductDao().upsert(entitlement)
        }
        // An unavailable ID can be left by a catalogue change or a revoked entitlement.
        // The shelf sees the original room and must still allow choosing another owned theme.
        val both = app.roomThemes(listOf(offers.first(), RoomTheme(other, 201) { glass }))
        val retired = app.roomThemes(listOf(offers.first()))
        try {
            db.ownedProductDao().upsert(entitlement.copy(productId = other))
            check(!both.select(pet, null, other))
            check(both.select(pet, product, other))
            check(retired.current(pet) == null)
            check(!retired.select(pet, null, null))
            check(both.current(pet)?.product == other)
            check(retired.select(pet, null, product))
            check(both.select(pet, product, other))
        } finally {
            db.ownedProductDao().deleteByProductId(other)
        }
        check(both.current(pet) == null && both.select(pet, null, product))
        verifyHomes("delayed") { true }
    }

    @Test fun unavailableThemeRecoversTheFreeRoom(): Unit = runBlocking {
        isolated()
        val report = File(root, "fallback.tsv")
        report.writeText("pet\tstage\tbase\tdifferent\trestored\n")
        val frame = Bitmap.createBitmap(1000, 760, Bitmap.Config.ARGB_8888)
        val strip = Bitmap.createBitmap(1212, 2072, Bitmap.Config.ARGB_8888)
        val board = Canvas(strip)
        strip.eraseColor(0xff172c30.toInt())
        val panel = Canvas(frame)
        val reference = IntArray(1000 * 270)
        val colors = IntArray(reference.size)
        fun capture(pet: PetType, stage: PetStage, index: Int) {
            val row = listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI).indexOf(pet)
            if (row < 0) return
            val top = (2 * row + stage.ordinal) * 339f
            val label = when (index) {
                0 -> "Sin recurso"
                1 -> "Recuperado"
                else -> "Retirado"
            }
            ink.textSize = 21f
            val age = if (stage == PetStage.BABY) "bebé" else if (pet == PetType.GINGER) "adulta" else "adulto"
            board.drawText("$pet · $age · $label", 5f + 404f * index, top + 25f, fill(0xffd0eccc))
            val x = 2f + index * 404
            board.drawBitmap(frame, null, RectF(x, top + 32, x + 400, top + 336), fill(0xffffffff))
        }
        try {
            for (pet in PetType.entries) {
                val stored = persisted(pet)
                for (age in PetStage.entries) {
                    SelectedPetStore(context).save(pet)
                    check(PetGrowthStore(context).debugSetStage(pet, age))
                    withContext(Dispatchers.Main) {
                        val room = HomeSceneView(context).apply {
                            layout(0, 0, 1000, 760)
                            reviewSeed = 17
                            reviewHour = 10
                            previewReducedMotion = true
                            temperatureReader = { 25f }
                            environment = base(pet)
                            placements = stored
                            themes = choices
                        }
                        try {
                            unavailable = true
                            val before = draws
                            room.loadPet(pet, age)
                            room.draw(panel)
                            check(draws == before && room.isPetLoaded)
                            frame.getPixels(reference, 0, 1000, 0, 0, 1000, 270)
                            capture(pet, age, 0)
                            unavailable = false
                            check(room.showRoomWall(pet, checkNotNull(choices.load(pet))))
                            room.draw(panel)
                            check(draws == before + 1 && clock == 0f)
                            frame.getPixels(colors, 0, 1000, 0, 0, 1000, 270)
                            val delta = reference.indices.count { reference[it] != colors[it] }
                            check(delta > reference.size / 2)
                            capture(pet, age, 1)
                            check(room.showRoomWall(pet, null))
                            room.draw(panel)
                            frame.getPixels(colors, 0, 1000, 0, 0, 1000, 270)
                            val restored = reference.indices.count { reference[it] == colors[it] }
                            check(restored >= reference.size * .99f) { "$pet $age $restored" }
                            check(room.placements == stored && room.environment == base(pet))
                            capture(pet, age, 2)
                            report.appendText("$pet\t$age\t${base(pet)}\t$delta\t$restored\n")
                        } finally {
                            unavailable = false
                            room.releasePet()
                        }
                    }
                }
            }
            strip.save("fallback.png")
            verifyHomes("fallback") { true }
        } finally {
            strip.recycle()
            frame.recycle()
        }
    }

    private val night = HomeSceneView::class.java.getDeclaredField("nightLayer").apply { isAccessible = true }
    private val grid = HomeSceneView::class.java.getDeclaredField("gridBounds").apply { isAccessible = true }
    private val locate = HomeSceneView::class.java.getDeclaredMethod("placementSlot",
        Float::class.javaPrimitiveType, Float::class.javaPrimitiveType).apply { isAccessible = true }

    private fun slots(room: HomeSceneView): List<RectF> {
        val cells = (grid.get(room) as Array<*>).map { RectF(it as RectF) }
        check(cells.size == 15)
        cells.forEachIndexed { index, box ->
            check(box.top >= 324f && box.bottom <= 760f && box.left >= 0f && box.right <= 1000f)
            check(locate.invoke(room, box.centerX(), box.centerY()) ==
                (index % HomeGrid.COLUMNS to index / HomeGrid.COLUMNS))
        }
        return cells
    }

    private fun Bitmap.save(name: String) {
        File(root, name).outputStream().use { check(compress(Bitmap.CompressFormat.PNG, 100, it)) }
    }

    private fun layoutFor(pet: PetType, original: Boolean): List<HomeDecorationEntity> {
        if (InstrumentationRegistry.getArguments().getString("studyLayout") == "full") {
            val key = pet.name.lowercase()
            val items = HomeGrid.starters(key).toMutableList()
            val extra = DecorationCatalog.all.filterNot { it in DecorationCatalog.starters }.iterator()
            for (row in 0 until HomeGrid.ROWS) for (column in 0 until HomeGrid.COLUMNS) {
                if (items.none { it.row == row && it.column == column }) {
                    items += HomeDecorationEntity(key, extra.next().id, column, row)
                }
            }
            check(HomeGrid.full(items))
            return items.sortedBy { it.row }
        }
        // The stress case deliberately shares the middle cell with the resting pet. In
        // the second fixture the center and the base of Ginger's tree both stay clear.
        val positions = when {
            original -> listOf(0 to 2, 1 to 2, 2 to 2, 3 to 0, 4 to 0)
            pet == PetType.GINGER -> listOf(4 to 2, 3 to 2, 2 to 0, 3 to 0, 4 to 0)
            else -> listOf(0 to 2, 1 to 2, 4 to 2, 3 to 0, 4 to 0)
        }
        return listOf("linen_bed", "ball", "ceramic_bowl", "oak_shelf", "fern").mapIndexed { i, id ->
            val (column, row) = positions[i]
            HomeDecorationEntity(pet.name.lowercase(), id, column, row)
        }.sortedBy { it.row }
    }

    private fun checkReflections(frame: Bitmap) {
        val surface = Canvas(frame)
        val a = IntArray(frame.width * frame.height)
        val b = IntArray(a.size)
        fun sample(phase: Float, out: IntArray) {
            surface.glasshouse(18, phase)
            frame.getPixels(out, 0, 1000, 0, 0, 1000, 760)
        }
        sample(-1f, a)
        sample(1f, b)
        val firstTile = frame.width * 324
        check((0 until firstTile).any { a[it] != b[it] })
        check((firstTile until a.size).none { a[it] != b[it] })
        sample(-1f, b)
        check(a.contentEquals(b))
    }

    @Test fun compareRoomAndVisits(): Unit = runBlocking {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue(BuildConfig.DEBUG && args.getString("study") == "true" &&
            args.getString("disposablePackage") == context.packageName &&
            context.packageName == "com.pixelpals.app.backupqaproducts")
        CompanionPreferences(context).apply {
            reducedMotion = false
            restSchedule = restSchedule.copy(enabled = false, followDoNotDisturb = false)
        }
        val persistent = args.getString("persistentRooms") == "true"
        if (persistent) {
            isolated()
            verifyHomes("loaded") { true }
        }
        val report = File(root, "visits.tsv")
        report.writeText("pet\tstage\tlook\tslots\tframes\tplaced\n")
        val frame = Bitmap.createBitmap(1000, 760, Bitmap.Config.ARGB_8888)
        val sheet = Bitmap.createBitmap(1650, 1410, Bitmap.Config.ARGB_8888)
        val board = Canvas(sheet)
        val hours = listOf(10, 10, 18, 22)
        val titles = listOf("Jardín", "Invernadero · mañana", "Atardecer · juego", "Noche")
        try {
            checkReflections(frame)
            val original = args.getString("studyLayout") == "crowded"
            for (pet in PetType.entries) {
                val look = checkNotNull(PetLook.forPet(pet))
                sheet.eraseColor(0xff172c30.toInt())
                ink.textSize = 23f
                titles.forEachIndexed { i, title -> board.drawText(title, 14f + 410f * i, 34f, fill(0xfffaeed0)) }
                try {
                    for (age in PetStage.entries) for (dressed in listOf(false, true)) {
                        val row = age.ordinal * 2 + if (dressed) 1 else 0
                        val label = "$pet / " + when {
                            age == PetStage.BABY -> "Bebé"
                            pet == PetType.GINGER -> "Adulta"
                            else -> "Adulto"
                        } + (if (dressed) " · con look" else " · original")
                        board.drawText(label, 14f, 68f + row * 336, fill(0xffd0eccc))
                        SelectedPetStore(context).save(pet)
                        check(PetGrowthStore(context).debugSetStage(pet, age))
                        if (dressed) check(look.prepare(context.assets, age))
                        look.saveSelection(context, dressed)
                        check(look.equipped() == dressed)
                        withContext(Dispatchers.Main) {
                            val items = if (persistent) persisted(pet) else layoutFor(pet, original)
                            val room = HomeSceneView(context).apply {
                                layout(0, 0, 1000, 760)
                                reviewSeed = 376
                                reviewHour = 10
                                temperatureReader = { 25f }
                                placements = items
                                if (persistent) {
                                    environment = base(pet)
                                    themes = choices
                                }
                            }
                            try {
                                room.loadPet(pet, age)
                                check(items == room.placements) { "$label initial furniture" }
                                val cells = slots(room)
                                val otherPet = PetType.entries.first { it != pet }
                                check(!room.showRoomWall(otherPet, glass))
                                if (persistent) {
                                    val before = draws
                                    room.draw(Canvas(frame))
                                    check(draws == before + 1) { "$label persisted wall" }
                                }
                                fun render(column: Int) {
                                    check(room.showRoomWall(pet, if (column == 0) null else glass))
                                    room.environment = if (column == 0) HomeEnvironment.GARDEN else base(pet)
                                    room.reviewHour = hours[column]
                                    val before = draws
                                    room.draw(Canvas(frame))
                                    check(draws - before == (if (column == 0) 0 else 1)) { "$label wall $column" }
                                    val x = 14f + column * 410
                                    val y = 76f + row * 336
                                    board.drawBitmap(frame, null, RectF(x, y, x + 400f, y + 304f), fill(0xffffffff))
                                }
                                render(0)
                                render(1)
                                check(room.useSignature()) { "$label start" }
                                var ticks = 0
                                var shown = false
                                while ((room.signatureVisit != null || room.treeVisit != null) && ticks++ < 950) {
                                    room.advanceScene(40)
                                    val visit = room.signatureVisit
                                    if (!shown && (room.treeVisit?.phase == GingerTreeVisit.Phase.PERCH ||
                                            visit?.phase == SignatureVisit.Phase.ACTION && visit.progress >= .5f)) {
                                        render(2)
                                        shown = true
                                    }
                                }
                                check(shown && ticks < 950 && room.signatureVisit == null && room.treeVisit == null) {
                                    "$label visit $ticks"
                                }
                                render(3)
                                check(night.get(room) == null) { "$label stale night layer" }
                                room.previewReducedMotion = true
                                room.draw(Canvas(frame))
                                check(clock == 0f)
                                if (CompanionBond.supports(pet)) {
                                    room.environment = HomeEnvironment.COZY
                                    check(room.showRoomWall(pet, null))
                                    kotlinx.coroutines.withTimeout(3_000) {
                                        while (night.get(room) == null) kotlinx.coroutines.delay(10)
                                    }
                                    render(3)
                                    check(night.get(room) == null)
                                }
                                check(items == room.placements) { "$label furniture" }
                                check(slots(room) == cells) { "$label grid" }
                                report.appendText("$pet\t$age\t$dressed\t${cells.size}\t$ticks\t${items.size}\n")
                                if (pet == PetType.CORGI && row == 0) {
                                    val plan = Canvas(frame)
                                    plan.glasshouse(18, 0f)
                                    cells.forEachIndexed { i, box ->
                                        plan.drawRoundRect(box, 14f, 14f, line(0x77224844, 2f))
                                        plan.drawCircle(box.centerX(), box.centerY(), 22f, fill(0xff184b4a))
                                        plan.drawText((i + 1).toString(), box.centerX() - 7f * (i + 1).toString().length,
                                            box.centerY() + 8f, fill(0xfffff1cf))
                                    }
                                    frame.save("grid.png")
                                }
                            } finally {
                                room.releasePet()
                            }
                        }
                    }
                } finally {
                    look.saveSelection(context, false)
                }
                sheet.save("$pet.png")
            }
            if (persistent) verifyHomes("played") { true }
        } finally {
            sheet.recycle()
            frame.recycle()
        }
    }
}
