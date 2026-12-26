package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.Gravity
import android.widget.FrameLayout
import com.pixelpals.app.core.visuals.PetLook
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.CompanionSettingsActivity
import com.pixelpals.app.PetView
import com.pixelpals.app.R
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.services.AppServices
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.BloopIllusionist
import com.pixelpals.app.data.prefs.PetGrowthStore
import com.pixelpals.app.data.prefs.SelectedPetStore
import com.pixelpals.app.feature.overlay.behavior.BaseBehavior
import com.pixelpals.app.feature.store.SailorMemoryReport
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Test

/** Two hardware-accelerated hosts in the QA activity. No overlay permission required. */
class BloopHostTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val pet: PetType = PetType.BLOOP
    private val output: File = File(context.cacheDir, "hosts")

    private val purchased = context.packageName == "com.pixelpals.app.backupqailusion6"
    private val repository by lazy { AppServices.repository(context) }
    private suspend fun select(active: Boolean) {
        if (purchased) repository.equipLook(pet, PetLook.ILLUSIONIST, active)
        else BloopIllusionist.preview(active)
    }

    @Test fun toggleAndMeasure(): Unit = runBlocking {
        check(purchased || context.packageName == "com.pixelpals.app.backupqailusion5")
        if (purchased) check(BloopIllusionist.equipped() && repository.isCosmeticOwned(PetLook.ILLUSIONIST.product))
        output.mkdirs()
        val report = SailorMemoryReport(File(output, "hosts.csv"))
        SelectedPetStore(context).save(pet)
        CompanionPreferences(context).apply {
            hasSeenIntroduction = true
            reducedMotion = true
            restSchedule = restSchedule.copy(enabled = false, followDoNotDisturb = false)
        }
        AppServices.companions(context).adopt(pet, "Bloop")
        try {
            for (age in PetStage.entries) {
                check(PetGrowthStore(context).debugSetStage(pet, age))
                select(false)
                ActivityScenario.launch(CompanionSettingsActivity::class.java).use { scenario ->
                    val fragment = LivingHomeFragment()
                    scenario.onActivity { activity ->
                        activity.supportFragmentManager.beginTransaction()
                            .replace(R.id.companionSettings, fragment).commitNow()
                    }
                    withContext(Dispatchers.Main) { exercise(fragment, age, report) }
                }
            }
        } finally { select(purchased) }
    }

    private suspend fun exercise(fragment: LivingHomeFragment, age: PetStage, report: SailorMemoryReport): Unit {
        val root = fragment.requireView()
        val identity: HomeIdentity = LivingHomeFragment::class.java.getDeclaredField("identity")
            .apply { isAccessible = true }.get(fragment) as HomeIdentity
        val room = root.findViewById<HomeSceneView>(R.id.companionScene)
        val sync = LivingHomeFragment::class.java.getDeclaredMethod("syncStageIfNeeded")
            .apply { isAccessible = true }
        val locomotion = HomeSceneView::class.java.getDeclaredField("locomotion").apply { isAccessible = true }
        suspend fun awaitLook(active: Boolean) {
            withTimeout(12000) {
                while (BloopIllusionist.selected(pet) != active || room.pet != pet || !room.isPetLoaded ||
                    (locomotion.get(room) as? HomeLocomotion)?.illusionist != active || room.width == 0) delay(50)
            }
        }
        awaitLook(false)
        val size: Int = 240
        val side: Int = PetArtworkScale.overlayWindowSize(pet, size, age)
        val layer = fragment.requireActivity().findViewById<FrameLayout>(android.R.id.content)
        for (pass in 1..2) {
            select(true)
            sync.invoke(fragment)
            awaitLook(true)
            val sheet: Bitmap = requireNotNull(room.illusionSheet)
            check(identity.illusionSheet === sheet)
            report.record(room, "$age,$pass,home") { sheet.allocationByteCount }
            if (pass == 1) {
                val image = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
                root.draw(Canvas(image))
                File(output, "$age.png").outputStream().use { check(image.compress(Bitmap.CompressFormat.PNG, 100, it)) }
                image.recycle()
            }
            val desktop = PetView(fragment.requireContext(), root.width, root.height, size, pet, petStage = age)
            layer.addView(desktop, FrameLayout.LayoutParams(side, side, Gravity.BOTTOM or Gravity.END))
            try {
                desktop.resumeAnimation()
                val actor = desktop.awaitInstinctActor()
                val field = BaseBehavior::class.java.getDeclaredField("spriteSheetBitmap").apply { isAccessible = true }
                check(field.get(actor) === sheet)
                report.record(desktop, "$age,$pass,both") { sheet.allocationByteCount }
            } finally { layer.removeView(desktop) }
            check(!sheet.isRecycled)
            select(false)
            sync.invoke(fragment)
            awaitLook(false)
            check(identity.illusionSheet == null && room.illusionSheet == null)
        }
    }
}
