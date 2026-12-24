package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.SystemClock
import android.view.View
import android.widget.ScrollView
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.CompanionSettingsActivity
import com.pixelpals.app.PetCatalogAdapter
import com.pixelpals.app.PetCatalogMode
import com.pixelpals.app.PetCatalogRow
import com.pixelpals.app.R
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.services.AppServices
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.stage.PetStageRegistry
import com.pixelpals.app.data.catalog.PetCatalogItem
import com.pixelpals.app.data.prefs.PetGrowthStore
import com.pixelpals.app.status.PetStatusSnapshot
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Only a disposable QA package may seed profiles and render full scroll contents. */
class HomeInterfaceReviewTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val args = InstrumentationRegistry.getArguments()
    private val repository = AppServices.companions(context)
    private val economy = AppServices.repository(context)
    private val growth = PetGrowthStore(context)

    @Test fun reviewRoomsAndCards() = review(motion = false)

    @Test fun reviewInterfaceMotion() = review(motion = true)

    private fun review(motion: Boolean) {
        assumeTrue(context.packageName.startsWith("com.pixelpals.app.backupqa") &&
            context.packageName == args.getString("disposablePackage"))
        val prefs = CompanionPreferences(context)
        prefs.hasSeenIntroduction = true
        prefs.reducedMotion = true
        prefs.restSchedule = prefs.restSchedule.copy(enabled = false, followDoNotDisturb = false)
        val report = File(context.cacheDir, if (motion) "motion.csv" else "rooms.csv")
        report.writeText(if (motion) "pet,stage,pressScale,editorAlpha,careAlpha,returnAlpha,reduced\n"
            else "pet,stage,width,height,roomHeight,cardHeight\n")
        val pets = args.getString("reviewPets")?.split(",")?.map(PetType::valueOf) ?: PetType.entries
        runBlocking {
            for (pet in pets) repository.adopt(pet, context.getString(pet.displayNameResId))
        }
        val catalog = runBlocking { economy.getCatalog(PetType.CORGI) }
        ActivityScenario.launch(CompanionSettingsActivity::class.java).use { scenario ->
            scenario.onActivity { it.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
            for (pet in pets) for (stage in PetStage.entries) {
                prefs.reducedMotion = !motion
                val status = runBlocking { economy.getStatusSnapshot(pet) }
                    .copy(hunger = 81, energy = 64, hygiene = 95, bond = 32)
                check(growth.debugSetStage(pet, stage) && PetStageRegistry.stageOf(pet) == stage)
                val fragment = LivingHomeFragment()
                scenario.onActivity { activity ->
                    activity.supportFragmentManager.beginTransaction()
                        .replace(R.id.companionSettings, fragment).commitNow()
                }
                val model = awaitModel(scenario, fragment, status)
                val item = catalog.single { it.petType == pet }.copy(previewStage = stage)
                if (motion) {
                    lateinit var probe: HomeMotionProbe
                    scenario.onActivity { probe = HomeMotionProbe(fragment.requireView() as ScrollView, status) }
                    probe.review(scenario, "$pet-$stage", report)
                } else capture(scenario, fragment, item, model, report)
            }
        }
    }

    private fun awaitModel(scenario: ActivityScenario<CompanionSettingsActivity>, fragment: LivingHomeFragment,
                           status: PetStatusSnapshot): CompanionViewModel {
        lateinit var model: CompanionViewModel
        val pet = PetType.valueOf(status.petId.uppercase())
        await("initial status") {
            scenario.onActivity { model = ViewModelProvider(fragment)[CompanionViewModel::class.java] }
            model.status.value != null && model.world.value.home != null && !model.busy.value
        }
        // Drive only the preview flows. Never change real ownership or issue a purchase.
        await("room $pet") {
            var ready = false
            scenario.onActivity {
                // The initial repository refresh can finish after the first observed snapshot.
                if (model.pet.value != pet) setFlow(model, "selected", pet)
                if (model.status.value != status) setFlow(model, "mutableStatus", status)
                val root = fragment.requireView()
                val room = root.findViewById<HomeSceneView>(R.id.companionScene)
                ready = room.isPetLoaded && room.isShown && room.pet == pet && room.height > 0 &&
                    !root.isLayoutRequested && model.world.value.home?.petId == status.petId &&
                    model.status.value == status && room.placements.isNotEmpty()
            }
            ready
        }
        SystemClock.sleep(120)
        return model
    }

    @Suppress("UNCHECKED_CAST")
    private fun <T> setFlow(model: CompanionViewModel, name: String, value: T) {
        val field = CompanionViewModel::class.java.getDeclaredField(name).apply { isAccessible = true }
        (field.get(model) as MutableStateFlow<T>).value = value
    }

    private fun await(label: String, ready: () -> Boolean) {
        val limit = SystemClock.elapsedRealtime() + 12000
        while (!ready()) {
            check(SystemClock.elapsedRealtime() < limit) { "Timeout waiting for $label" }
            SystemClock.sleep(45)
        }
    }

    private fun capture(scenario: ActivityScenario<CompanionSettingsActivity>, fragment: LivingHomeFragment,
                        item: PetCatalogItem, model: CompanionViewModel, report: File) {
        val pet = requireNotNull(item.petType)
        val stage = item.previewStage
        lateinit var home: Bitmap
        lateinit var card: Bitmap
        lateinit var night: Bitmap
        lateinit var editing: Bitmap
        scenario.onActivity {
            val root = fragment.requireView() as ScrollView
            val content = root.getChildAt(0)
            val room = root.findViewById<HomeSceneView>(R.id.companionScene)
            check(model.pet.value == pet && room.pet == pet && PetStageRegistry.stageOf(pet) == stage)
            check(root.findViewById<View>(R.id.companionCare).isShown)
            val summary = homeNeeds(root)
            check(summary.isShown && summary.contentDescription == context.getString(R.string.home_needs, 81, 64, 95, 32)) {
                "$pet $stage missing status"
            }
            room.reviewHour = 14
            check(room.placements.none { it.row == 2 && it.column == 2 }) { "$pet blocked arrival" }
            home = draw(content)
            room.reviewHour = 22
            night = draw(room)
            room.reviewHour = 14
            room.isEditing = true
            editing = draw(room)
            room.isEditing = false
            val adapter = PetCatalogAdapter(PetCatalogMode.SELECTION) {}
            val holder = adapter.onCreateViewHolder(root, 0)
            holder.bind(PetCatalogRow(item), PetCatalogMode.SELECTION) {}
            val view = holder.itemView
            val width = room.width
            view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
            view.layout(0, 0, width, view.measuredHeight)
            card = draw(view)
            report.appendText("$pet,$stage,${home.width},${home.height},${room.height},${card.height}\n")
        }
        save(home, "home-$pet-$stage")
        save(card, "card-$pet-$stage")
        save(night, "night-$pet-$stage")
        save(editing, "edit-$pet-$stage")
    }

    private fun homeNeeds(root: View): HomeNeeds {
        val actions = root.findViewById<View>(R.id.companionCare).parent as android.view.ViewGroup
        return (0 until actions.childCount).map { actions.getChildAt(it) }.filterIsInstance<HomeNeeds>().single()
    }

    private fun draw(view: View): Bitmap {
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        return bitmap
    }

    private fun save(bitmap: Bitmap, name: String) {
        try {
            File(context.cacheDir, "$name.png").outputStream().use {
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
        } finally { bitmap.recycle() }
    }
}
