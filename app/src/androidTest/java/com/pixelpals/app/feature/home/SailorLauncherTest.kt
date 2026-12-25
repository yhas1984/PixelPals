package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.provider.Settings
import android.view.WindowManager
import android.view.inspector.WindowInspector
import androidx.test.core.app.ActivityScenario
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.CompanionSettingsActivity
import com.pixelpals.app.PetService
import com.pixelpals.app.PetView
import com.pixelpals.app.core.domain.PetState
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.services.AppServices
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.PatitoSailor
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.data.prefs.PetGrowthStore
import com.pixelpals.app.feature.overlay.behavior.BaseBehavior
import com.pixelpals.app.feature.overlay.behavior.DuckBehavior
import com.pixelpals.app.feature.overlay.behavior.PetAtlasSpec
import com.pixelpals.app.feature.store.CosmeticAction
import com.pixelpals.app.feature.store.RepositoryStoreDataSource
import com.pixelpals.app.feature.store.SailorMemoryReport
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Sample only our hardware-accelerated window. Never copy the wallpaper or the launcher. */
@SdkSuppress(minSdkVersion = 29)
class SailorLauncherTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val pet = PetType.PATITO
    private val dir = File(context.cacheDir, "wardrobe")
    private val animating = PetView::class.java.getDeclaredField("isAnimating").apply { isAccessible = true }
    private val sheet = BaseBehavior::class.java.getDeclaredField("spriteSheetBitmap").apply { isAccessible = true }
    private val spec = BaseBehavior::class.java.getDeclaredField("spriteSheetSpec").apply { isAccessible = true }
    private val timeline = File(dir, "frames.csv")

    private fun windows(): List<PetView> = WindowInspector.getGlobalWindowViews().filterIsInstance<PetView>()

    private suspend fun await(label: String, condition: () -> Boolean) {
        val start = SystemClock.elapsedRealtime()
        while (!condition()) {
            check(SystemClock.elapsedRealtime() - start < 12000) {
                "$label running=${PetService.isRunning} foreground=${PetService.isOwnAppForeground} windows=${windows().size}"
            }
            delay(35)
        }
    }

    private suspend fun assertLauncher() = withContext(Dispatchers.IO) {
        val fd = instrumentation.uiAutomation.executeShellCommand("dumpsys activity activities")
        val launcher = ParcelFileDescriptor.AutoCloseInputStream(fd).bufferedReader().useLines { lines ->
            lines.any { "topResumedActivity=" in it && "com.android.launcher/" in it }
        }
        check(launcher) { "OnePlus launcher is not the foreground activity" }
    }

    @Test fun compareOnLauncher(): Unit = runBlocking {
        assumeTrue(context.packageName == "com.pixelpals.app.backupqamarino7")
        check(Settings.canDrawOverlays(context) && !PetService.isRunning)
        check(AppServices.repository(context).isCosmeticOwned(PetLook.SAILOR.product))
        val growth = PetGrowthStore(context)
        val originalStage = growth.stageOf(pet)
        val originalLook = PetLook.SAILOR.equipped()
        CompanionPreferences(context).apply {
            hasSeenIntroduction = true
            reducedMotion = false
            restSchedule = restSchedule.copy(enabled = false, followDoNotDisturb = false)
        }
        dir.mkdirs()
        val report = SailorMemoryReport(File(dir, "desktop.csv"))
        timeline.writeText("stage,pass,look,frame,x,y,width,height,left,top,right,bottom,lift,launcher\n")
        try {
            for (pass in 1..3) for (stage in PetStage.entries) {
                check(growth.debugSetStage(pet, stage))
                for (wearing in listOf(pass == 2, pass != 2)) {
                    val key = "${stage.id},$pass," + if (wearing) "sailor" else "original"
                    try {
                        val view = activate(stage, wearing, pass == 3)
                        withContext(Dispatchers.Main) {
                            await("visible $key") { !PetService.isOwnAppForeground && view.isShown && animating.getBoolean(view) }
                            check(view.petType == pet && view.petStage == stage)
                            check((view.layoutParams as WindowManager.LayoutParams).type == WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY)
                            val actor = view.awaitInstinctActor() as DuckBehavior
                            val path = (spec.get(actor) as PetAtlasSpec).atlasPath
                            check(PatitoSailor.owns(path) == wearing) { "$key $path" }
                            assertLauncher()
                            report.record(view, key) {
                                check(windows().single() === view && animating.getBoolean(view))
                                val bitmap = sheet.get(actor) as Bitmap
                                val side = if (!wearing) 1024 else if (stage == PetStage.BABY) 768 else 896
                                check(!bitmap.isRecycled && bitmap.width == side && bitmap.height == side)
                                bitmap.allocationByteCount
                            }
                            capture(view, actor, key, pass == 1)
                            assertLauncher()
                        }
                    } finally {
                        withContext(Dispatchers.Main) {
                            PetService.stopPet(context)
                            await("stop $key") { windows().isEmpty() && !PetService.isRunning }
                        }
                    }
                }
            }
        } finally {
            growth.debugSetStage(pet, originalStage)
            AppServices.repository(context).equipLook(pet, PetLook.SAILOR, originalLook)
        }
    }

    private suspend fun activate(stage: PetStage, wearing: Boolean, reload: Boolean): PetView {
        AppServices.repository(context).equipLook(pet, PetLook.SAILOR, wearing xor reload)
        ActivityScenario.launch(CompanionSettingsActivity::class.java).use { scenario ->
            scenario.onActivity { PetService.requestPetChange(it, pet) }
            return withContext(Dispatchers.Main) {
                suspend fun hidden(previous: PetView?): PetView {
                    await("hidden $stage") {
                        val view = windows().singleOrNull()
                        view != null && view !== previous && !view.isShown && !animating.getBoolean(view) &&
                            view.petStage == stage && PetService.isOwnAppForeground
                    }
                    return windows().single()
                }
                val first = hidden(null)
                if (!reload) first else {
                    val action = if (wearing) CosmeticAction.EQUIP else CosmeticAction.EQUIPPED
                    RepositoryStoreDataSource(context).changeLook(pet, action)
                    hidden(first)
                }
            }
        }
    }

    private suspend fun capture(view: PetView, actor: DuckBehavior, key: String, flight: Boolean) {
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val pixels = IntArray(view.width * view.height)
        val seen = mutableSetOf<Int>()
        val pos = IntArray(2)
        fun sample() {
            check(view.isAttachedToWindow && view.isShown && !PetService.isOwnAppForeground)
            val index = view.currentFrame
            if (!seen.add(index)) return
            bitmap.eraseColor(0)
            view.draw(canvas)
            view.getLocationOnScreen(pos)
            val w = view.width
            val h = view.height
            bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
            var left = w
            var top = h
            var right = -1
            var bottom = -1
            for (i in pixels.indices) if (pixels[i] ushr 24 >= 32) {
                left = minOf(left, i % w)
                right = maxOf(right, i % w)
                top = minOf(top, i / w)
                bottom = maxOf(bottom, i / w)
            }
            val lift = view.groundY - view.windowY
            timeline.appendText("$key,$index,${pos[0]},${pos[1]},$w,$h,$left,$top,${w-1-right},${h-1-bottom},$lift,true\n")
            File(dir, "desktop-${key.replace(',', '-') }-$index.png").outputStream().use {
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
            check(right > left && bottom > top && minOf(left, top, w-1-right, h-1-bottom) > 0) { "$key $index edges" }
        }
        try {
            sample()
            if (!flight) return
            actor.cancelInstinct()
            view.state = PetState.INTERACTING
            actor.onFling(if (view.windowX > view.screenWidth / 2) -1800f else 1800f, -3000f)
            val start = SystemClock.elapsedRealtime()
            do {
                delay(35)
                sample()
            } while (SystemClock.elapsedRealtime() - start < 4500 && view.state == PetState.INTERACTING)
            check(seen.any { it == 4 || it == 9 } && seen.any { it == 6 || it == 7 }) { "$key flight $seen" }
        } finally { bitmap.recycle() }
    }
}
