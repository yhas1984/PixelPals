package com.pixelpals.app.feature.care

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import androidx.core.view.drawToBitmap
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.debug.HomeMotionPreviewActivity
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Wait for attached controls to load their actual art before measuring it. */
class CareCloudLegibilityTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val density: Float = context.resources.displayMetrics.density
    private val width: Int = (152 * density).toInt()
    private val height: Int = (136 * density).toInt()

    @Test fun inspectLoadedClouds(): Unit {
        assumeTrue(context.packageName == "com.pixelpals.app.backupqafirstdesk")
        val sheet: Bitmap = Bitmap.createBitmap(width * 3, height * 4, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        ActivityScenario.launch(HomeMotionPreviewActivity::class.java).use { screen ->
            for ((index, pet) in PetType.entries.withIndex()) {
                lateinit var cloud: CorgiCareCloudView
                screen.onActivity { activity ->
                    val theme = Configuration(activity.resources.configuration)
                    val night = if (index % 2 == 0) Configuration.UI_MODE_NIGHT_NO else Configuration.UI_MODE_NIGHT_YES
                    theme.uiMode = (theme.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or night
                    cloud = CorgiCareCloudView(activity.createConfigurationContext(theme), pet,
                        CareSceneAction.entries, onAction = {}, onDismiss = {})
                    val host = FrameLayout(activity)
                    host.addView(cloud, FrameLayout.LayoutParams(width, height, Gravity.CENTER))
                    activity.setContentView(host)
                }
                val start: Long = SystemClock.elapsedRealtime()
                var ready = false
                while (!ready) {
                    check(SystemClock.elapsedRealtime() - start < 5000) { "Icons missing for $pet" }
                    SystemClock.sleep(40)
                    screen.onActivity {
                        ready = cloud.isLaidOut && cloud.childCount == 6 && (0..5).all { hasArt(cloud.getChildAt(it)) }
                    }
                }
                screen.onActivity {
                    cloud.pointTo(width / 2f, false)
                    val preview: Bitmap = cloud.drawToBitmap()
                    canvas.drawBitmap(preview, (index % 3 * width).toFloat(), (index / 3 * height).toFloat(), null)
                    if (pet == PetType.CORGI) {
                        save(preview, "cloud")
                        cloud.updateActions(CareSceneAction.entries, setOf(CareSceneAction.MEDICINE))
                        cloud.suggest(CareSceneAction.PET)
                        save(cloud.drawToBitmap(), "cloud-dim")
                    }
                    preview.recycle()
                }
            }
        }
        save(sheet, "clouds")
        sheet.recycle()
    }

    private fun hasArt(control: View): Boolean =
        control.javaClass.getDeclaredField("icon").apply { isAccessible = true }.get(control) != null

    private fun save(bitmap: Bitmap, name: String): Unit {
        context.openFileOutput("$name.png", 0).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
