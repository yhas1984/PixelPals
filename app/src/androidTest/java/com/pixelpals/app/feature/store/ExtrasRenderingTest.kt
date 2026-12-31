package com.pixelpals.app.feature.store

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import androidx.appcompat.app.AlertDialog
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.MainActivity
import com.pixelpals.app.R
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.data.catalog.CosmeticCatalog
import com.pixelpals.app.feature.home.HomeSceneView
import com.pixelpals.app.navigation.PixelPalsDestination
import com.pixelpals.app.navigation.StoreSection
import java.io.File
import org.junit.Assume.assumeTrue
import org.junit.Test

class ExtrasRenderingTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext

    @Test fun portraitsAndComparisonDoNotChangeThePurchase() {
        val disposable = InstrumentationRegistry.getArguments().getString("disposablePackage")
        assumeTrue(context.packageName == disposable &&
            (disposable.startsWith("com.pixelpals.app.backupqa") ||
                disposable == "com.pixelpals.app.debug.backupqarewards"))
        val intent = MainActivity.createIntent(context, PixelPalsDestination.STORE, StoreSection.COSMETICS)
        ActivityScenario.launch<MainActivity>(intent).use { scenario ->
            lateinit var tab: CosmeticsTabFragment
            lateinit var store: StoreFragment
            lateinit var button: Button
            waitFor {
                var ready = false
                scenario.onActivity { activity ->
                    store = activity.supportFragmentManager.findFragmentByTag(PixelPalsDestination.STORE.fragmentTag)
                        as? StoreFragment ?: return@onActivity
                    tab = store.childFragmentManager.fragments.filterIsInstance<CosmeticsTabFragment>()
                        .firstOrNull() ?: return@onActivity
                    val list = tab.view?.findViewById<RecyclerView>(R.id.storeList) ?: return@onActivity
                    val rows = (list.adapter as CosmeticCatalogAdapter).currentList
                    val index = rows.indexOfFirst { it is CosmeticCatalogRow.Item }
                    if (index < 0) return@onActivity
                    val first = list.findViewHolderForAdapterPosition(index)?.itemView
                    if (first == null) {
                        list.scrollToPosition(index)
                        return@onActivity
                    }
                    button = first.findViewById(R.id.btnCosmeticPreview)
                    ready = list.isShown && button.width > 0 && !store.getStoreViewModel().uiState.value.isInitialLoading
                }
                ready
            }
            waitFor {
                var ready = false
                scenario.onActivity {
                    val list = tab.requireView().findViewById<RecyclerView>(R.id.storeList)
                    val rows = (list.adapter as CosmeticCatalogAdapter).currentList
                    ready = rows.filterIsInstance<CosmeticCatalogRow.Item>().firstOrNull()?.portrait != null &&
                        !list.isAnimating && list.alpha == 1f
                    list.findViewById<Button>(R.id.btnCosmeticPreview)?.let { button = it }
                }
                ready
            }
            val initial = store.getStoreViewModel().uiState.value
            scenario.onActivity { activity ->
                saveView("catalogue", activity.window.decorView)
                button.performClick()
            }
            val field = CosmeticsTabFragment::class.java.getDeclaredField("previewDialog").apply { isAccessible = true }
            waitFor {
                var ready = false
                scenario.onActivity {
                    val dialog = field.get(tab) as? AlertDialog ?: return@onActivity
                    val scene = scene(dialog.window!!.decorView) ?: return@onActivity
                    ready = scene.isPetLoaded && scene.width > 0
                }
                ready
            }
            scenario.onActivity {
                val dialog = field.get(tab) as AlertDialog
                val window = dialog.window!!.decorView
                val scene = checkNotNull(scene(window))
                val effect = checkNotNull(scene.equipment)
                saveView("try", window)
                val compare = dialog.getButton(AlertDialog.BUTTON_NEUTRAL)
                compare.performClick()
                check(scene.equipment != effect)
                compare.performClick()
                check(scene.equipment == effect)
                dialog.dismiss()
                val after = store.getStoreViewModel().uiState.value
                check(initial.equipment == after.equipment && initial.balance == after.balance)
                check(initial.ownedCosmeticIds == after.ownedCosmeticIds)
            }
            for (stage in PetStage.entries) {
                val pose = kotlinx.coroutines.runBlocking { renderExtraPose(context, PetType.CORGI, stage) }
                scenario.onActivity { sheet(stage, pose) }
            }
        }
    }

    private fun sheet(stage: PetStage, pose: Bitmap) {
        val catalog = CosmeticCatalog.all(context).filterNot { it.retired }
        val cell = (112 * context.resources.displayMetrics.density).toInt()
        val bitmap = Bitmap.createBitmap(cell * 5, cell * ((catalog.size + 4) / 5), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(0xfffaf7ef.toInt())
        val side = cell * 9 / 10
        val measure = View.MeasureSpec.makeMeasureSpec(side, View.MeasureSpec.EXACTLY)
        val portrait = ExtraPortrait(context, null)
        catalog.forEachIndexed { index, cosmetic ->
            portrait.bind(CosmeticCatalogRow.Item(cosmetic, CosmeticAction.BUY, true, PetType.CORGI, stage, portrait = pose))
            portrait.measure(measure, measure)
            portrait.layout(0, 0, side, side)
            canvas.save()
            canvas.translate((index % 5 + .05f) * cell, (index / 5 + .05f) * cell)
            portrait.draw(canvas)
            canvas.restore()
        }
        save("portraits-$stage", bitmap)
    }

    private fun scene(view: View): HomeSceneView? {
        if (view is HomeSceneView) return view
        if (view is ViewGroup) for (index in 0 until view.childCount) scene(view.getChildAt(index))?.let { return it }
        return null
    }

    private fun waitFor(condition: () -> Boolean) {
        repeat(150) {
            instrumentation.waitForIdleSync()
            if (condition()) return
            Thread.sleep(80)
        }
        error("Extras did not finish loading")
    }

    private fun saveView(name: String, view: View) {
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        save(name, bitmap)
    }

    private fun save(name: String, bitmap: Bitmap) {
        File(context.cacheDir, "$name.png").outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        bitmap.recycle()
    }
}
