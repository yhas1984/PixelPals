package com.pixelpals.app.feature.home

import android.graphics.Rect
import android.view.ViewGroup
import android.view.inspector.WindowInspector
import android.widget.Button
import androidx.core.view.descendants
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import com.pixelpals.app.BuildConfig
import com.pixelpals.app.CompanionSettingsActivity
import com.pixelpals.app.R
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.services.AppServices
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.data.backup.ProgressBackupCodec
import com.pixelpals.app.data.backup.ProgressBackupManager
import com.pixelpals.app.data.prefs.PetGrowthStore
import com.pixelpals.app.data.prefs.SelectedPetStore
import com.pixelpals.app.database.AppDatabase
import com.pixelpals.app.database.DecorationInventoryEntity
import com.pixelpals.app.database.HomeDecorationEntity
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test

abstract class DisposableRoomTest(private val suite: String) {
    protected val instrumentation = InstrumentationRegistry.getInstrumentation()
    protected val context = instrumentation.targetContext
    protected val args = InstrumentationRegistry.getArguments()
    protected val repo by lazy { AppServices.companions(context) }
    protected val wallet by lazy { AppServices.repository(context) }
    protected val db by lazy { AppDatabase.getDatabase(context) }
    protected val dao get() = repo.dao
    protected val device by lazy { UiDevice.getInstance(instrumentation) }
    protected val outgoing = "ball"

    @Before fun isolate() {
        assumeTrue(BuildConfig.DEBUG && args.getString(suite) == "true" &&
            context.packageName == "com.pixelpals.app.backupqaproducts" &&
            context.packageName == args.getString("disposablePackage"))
        db.clearAllTables()
        SelectedPetStore(context).save(PetType.CORGI)
        CompanionPreferences(context).apply {
            hasSeenIntroduction = true
            reducedMotion = true
            restSchedule = restSchedule.copy(enabled = false, followDoNotDisturb = false)
        }
    }

    protected fun await(label: String, ready: () -> Boolean) {
        repeat(150) {
            if (ready()) return
            Thread.sleep(80)
        }
        error("Timed out waiting for $label")
    }

    protected fun tap(text: String, dialog: Boolean = true) {
        await(text) {
            var clicked = false
            instrumentation.runOnMainSync {
                val root = WindowInspector.getGlobalWindowViews().lastOrNull { it.hasWindowFocus() } as? ViewGroup
                    ?: return@runOnMainSync
                val button = root.descendants.filterIsInstance<Button>().firstOrNull {
                    it.isShown && it.isEnabled && (it.text.toString() == text || dialog && it.text.startsWith("$text\n"))
                } ?: return@runOnMainSync
                val visible = Rect()
                if (button.width > 0 && button.height > 0 && button.getGlobalVisibleRect(visible) &&
                    visible.width() == button.width && visible.height() == button.height) {
                    check(button.layout.let { layout -> (0 until layout.lineCount).none { layout.getEllipsisCount(it) > 0 } })
                    clicked = button.performClick()
                } else button.requestRectangleOnScreen(Rect(0, 0, button.width, button.height), true)
            }
            clicked
        }
    }

    protected fun capture(name: String) {
        Thread.sleep(450)
        check(device.currentPackageName == context.packageName)
        val directory = File(context.getExternalFilesDir(null), "room").apply { mkdirs() }
        check(device.takeScreenshot(File(directory, "$name.png")))
    }

}

class ProductsRoomTest : DisposableRoomTest("fullRoom") {
    private val incoming = "paper_lamp"

    private suspend fun fill(pet: PetType): List<HomeDecorationEntity> {
        val key = pet.name.lowercase()
        repo.ensureHome(pet)
        val current = dao.getPlacements(key)
        check(current.toSet() == HomeGrid.starters(key).toSet())
        val choices = DecorationCatalog.all.filter { it !in DecorationCatalog.starters && it.id != incoming }.iterator()
        for (row in 0 until HomeGrid.ROWS) for (column in 0 until HomeGrid.COLUMNS) {
            if (current.any { it.column == column && it.row == row }) continue
            val new = choices.next()
            dao.own(DecorationInventoryEntity(new.id, 1000))
            check(repo.place(pet, new.id, column, row))
        }
        check(repo.chooseObject(pet, outgoing, forDesktop = true))
        check(repo.chooseObject(pet, outgoing, forDesktop = false))
        repo.setEnvironment(pet, HomeEnvironment.NIGHT)
        return dao.getPlacements(key).also { check(HomeGrid.full(it)) }
    }

    @Test fun allRoomsKeepEveryOtherPosition(): Unit = runBlocking {
        val completed = mutableMapOf<String, Set<HomeDecorationEntity>>()
        val starting = wallet.getCoinBalance(null)
        for (pet in PetType.entries) {
            val key = pet.name.lowercase()
            val old = fill(pet)
            val chosen = old.single { it.decorationId == outgoing }
            check(!repo.replaceInFullRoom(pet, "moon_lamp", chosen))
            check(!repo.replaceInFullRoom(pet, "linen_bed", chosen))
            dao.own(DecorationInventoryEntity(incoming, 1000))
            check(!repo.replaceInFullRoom(pet, incoming, chosen.copy(petId = "other")))
            check(!repo.place(pet, incoming, chosen.column, chosen.row))
            check(repo.replaceInFullRoom(pet, incoming, chosen))
            check(!repo.replaceInFullRoom(pet, outgoing, chosen))
            val expected = (old - chosen + chosen.copy(decorationId = incoming)).toSet()
            for (age in PetStage.entries) {
                check(PetGrowthStore(context).debugSetStage(pet, age))
                for (environment in HomeEnvironment.entries) {
                    repo.setEnvironment(pet, environment)
                    check(dao.getPlacements(key).toSet() == expected)
                    val home = requireNotNull(dao.getHome(key))
                    check(home.favoriteObject == outgoing && home.desktopObject == outgoing)
                    check(home.environment == environment.name)
                }
            }
            completed[key] = expected
        }
        val manager = ProgressBackupManager(context)
        val copy = checkNotNull(ProgressBackupCodec.decode(ProgressBackupCodec.encode(manager.snapshot())))
        manager.restore(copy)
        for ((key, expected) in completed) {
            check(dao.getPlacements(key).toSet() == expected)
            check(dao.getHome(key)?.desktopObject == outgoing)
        }
        check(dao.getOwned(outgoing) != null && dao.getOwned(incoming) != null)
        check(wallet.getCoinBalance(null) == starting)
    }

    @Test fun staleSelectionRollbackAndEmptyRoom(): Unit = runBlocking {
        val pet = PetType.CORGI
        val old = fill(pet)
        val slot = old.single { it.decorationId == outgoing }
        dao.own(DecorationInventoryEntity(incoming, 1000))
        val sql = db.openHelper.writableDatabase
        sql.execSQL("CREATE TEMP TRIGGER qa_block BEFORE INSERT ON home_decoration " +
            "WHEN NEW.decorationId = 'paper_lamp' BEGIN SELECT RAISE(ABORT, 'qa_block'); END")
        try {
            val failure = runCatching { repo.replaceInFullRoom(pet, incoming, slot) }.exceptionOrNull()
            check(failure is android.database.sqlite.SQLiteConstraintException &&
                failure.message.orEmpty().contains("qa_block"))
        } finally {
            sql.execSQL("DROP TRIGGER qa_block")
        }
        check(dao.getPlacements("corgi").toSet() == old.toSet())
        dao.own(DecorationInventoryEntity("moon_lamp", 1000))
        val winner = listOf(incoming, "moon_lamp").map { id ->
            async(Dispatchers.IO) { id.takeIf { repo.replaceInFullRoom(pet, it, slot) } }
        }.awaitAll().filterNotNull().single()
        val replaced = slot.copy(decorationId = winner)
        check(dao.getPlacements("corgi").toSet() == (old - slot + replaced).toSet())
        check(repo.replaceInFullRoom(pet, outgoing, replaced))
        check(dao.getPlacements("corgi").toSet() == old.toSet())
        repo.store(pet, "linen_bed")
        check(!repo.replaceInFullRoom(pet, incoming, slot))
        check(slot in dao.getPlacements("corgi"))
        val manager = ProgressBackupManager(context)
        val backup = manager.snapshot()
        old.forEach { repo.store(pet, it.decorationId) }
        manager.restore(backup)
        check(dao.getPlacements("corgi").isEmpty())
        check(dao.getOwned(outgoing) != null)
    }

    @Test fun homeOnlyAndUnknownItemsCannotVisitOrGrantCare(): Unit = runBlocking {
        val pet = PetType.CORGI
        repo.ensureHome(pet)
        check(repo.chooseObject(pet, outgoing, true))
        val manager = ProgressBackupManager(context)
        for (id in listOf("oak_shelf", "toy_stage", "unlisted")) {
            dao.own(DecorationInventoryEntity(id, 1000))
            check(!repo.changeDesktopObject(pet, outgoing, id))
            check(!repo.chooseObject(pet, id, false))
            check(dao.getHome("corgi")?.desktopObject == outgoing)
            if (id != "oak_shelf") check(!repo.place(pet, id, 0, 0))
            val base = manager.snapshot()
            val forged = base.copy(homes = base.homes.map { it.copy(desktopObject = id, favoriteObject = id) })
            val decoded = checkNotNull(ProgressBackupCodec.decode(ProgressBackupCodec.encode(forged)))
            check(decoded.homes.single().desktopObject.isEmpty())
            manager.restore(forged)
            val recovered = checkNotNull(dao.getHome("corgi"))
            check(recovered.desktopObject.isEmpty() && recovered.favoriteObject == outgoing)
            check(repo.chooseObject(pet, outgoing, true))
        }
    }

    @Test fun chooseCancelConfirmAndReopen(): Unit = runBlocking {
        val pet = PetType.CORGI
        val key = "corgi"
        repo.adopt(pet, context.getString(pet.displayNameResId))
        val old = fill(pet)
        val chosen = old.single { it.decorationId == outgoing }
        val expected = (old - chosen + chosen.copy(decorationId = incoming)).toSet()
        dao.own(DecorationInventoryEntity(incoming, 1000))
        val balance = wallet.getCoinBalance(null)
        fun name(id: String) = DecorationPresentation.title(context, checkNotNull(DecorationCatalog.find(id)), pet)
        ActivityScenario.launch(CompanionSettingsActivity::class.java).use { scenario ->
            val fragment = LivingHomeFragment()
            scenario.onActivity { activity ->
                args.getString("expectedLanguage")?.let { language ->
                    val config = activity.resources.configuration
                    check(config.locales[0].language == language) { "Expected $language on screen, got ${config.locales}" }
                }
                activity.supportFragmentManager.beginTransaction()
                    .replace(R.id.companionSettings, fragment).commitNow()
            }
            await("full room") {
                var ready = false
                scenario.onActivity {
                    val room = fragment.requireView().findViewById<HomeSceneView>(R.id.companionScene)
                    ready = room.isPetLoaded && room.isShown && room.placements.toSet() == old.toSet()
                }
                ready
            }
            tap(context.getString(R.string.home_decorate), false)
            await("labels fit") {
                var ready = false
                scenario.onActivity {
                    val names = listOf(R.string.home_decorate_environment, R.string.home_decorate_treasure,
                        R.string.home_decorate_shop).map { id -> it.getString(id) }
                    val buttons = (fragment.requireView() as ViewGroup).descendants.filterIsInstance<Button>()
                        .filter { button -> button.isShown && button.text.toString() in names }.toList()
                    ready = buttons.size == 3 && buttons.all { button -> button.layout?.lineCount == 1 }
                }
                ready
            }
            capture("editor")
            tap(name(incoming), false)
            capture("choices")
            tap(context.getString(R.string.home_keep_stored))
            check(dao.getPlacements(key).toSet() == old.toSet())
            tap(name(incoming), false)
            tap(name(outgoing))
            capture("review")
            instrumentation.runOnMainSync {
                val focused = WindowInspector.getGlobalWindowViews().single { it.hasWindowFocus() }
                val message = focused.findViewById<android.widget.TextView>(android.R.id.message)
                val rect = Rect()
                check(message.getGlobalVisibleRect(rect) && rect.height() >=
                    message.layout.getLineBottom(message.lineCount - 1)) { "Position outside initial view" }
            }
            tap(context.getString(android.R.string.cancel))
            check(dao.getPlacements(key).toSet() == old.toSet())
            tap(name(incoming), false)
            tap(name(outgoing))
            tap(context.getString(R.string.home_swap_confirm))
            await("placement") { runBlocking { dao.getPlacements(key).toSet() == expected } }
            await("redraw") {
                var ready = false
                scenario.onActivity {
                    ready = fragment.requireView().findViewById<HomeSceneView>(R.id.companionScene)
                        .placements.toSet() == expected
                }
                ready
            }
            tap(name(outgoing), false)
            capture("returned")
            tap(name(incoming))
            scenario.moveToState(androidx.lifecycle.Lifecycle.State.CREATED)
            scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
            instrumentation.waitForIdleSync()
            scenario.onActivity { activity ->
                check(activity.window.decorView.hasWindowFocus() || WindowInspector.getGlobalWindowViews().none {
                    it.hasWindowFocus() && it !== activity.window.decorView
                })
            }
        }
        check(wallet.getCoinBalance(null) == balance)
        check(dao.getPlacements(key).toSet() == expected)
        check(dao.getOwned(outgoing) != null && dao.getOwned(incoming) != null)
    }
}
