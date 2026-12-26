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
        assumeTrue(context.packageName in setOf("com.pixelpals.app.backupqafirstdesk", "com.pixelpals.app.backupqacloud24"))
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
                    for (action in listOf(CareSceneAction.PET, CareSceneAction.CLEAN, CareSceneAction.MEDICINE)) {
                        assertVisibleArt(cloud.getChildAt(action.ordinal), action)
                    }
                    val preview: Bitmap = cloud.drawToBitmap()
                    canvas.drawBitmap(preview, (index % 3 * width).toFloat(), (index / 3 * height).toFloat(), null)
                    if (pet == PetType.CORGI) {
                        save(preview, "cloud")
                        cloud.updateActions(CareSceneAction.entries, setOf(CareSceneAction.MEDICINE))
                        cloud.suggest(CareSceneAction.PET)
                        val dimmed = cloud.drawToBitmap()
                        save(dimmed, "cloud-dim")
                        dimmed.recycle()
                    }
                    preview.recycle()
                    cloud.updateActions(CareSceneAction.entries)
                    for (action in CareSceneAction.entries) {
                        cloud.suggest(action)
                        assertRingGap(cloud.getChildAt(action.ordinal), pet, action)
                    }
                }
            }
        }
        save(sheet, "clouds")
        sheet.recycle()
    }

    private fun hasArt(control: View): Boolean =
        control.javaClass.getDeclaredField("icon").apply { isAccessible = true }.get(control) != null

    private fun assertRingGap(control: View, pet: PetType, action: CareSceneAction) {
        check(control.isActivated)
        val image = control.drawToBitmap()
        try {
            val pixels = IntArray(image.width * image.height)
            image.getPixels(pixels, 0, image.width, 0, 0, image.width, image.height)
            val radius = minOf(image.width, image.height) / 2f
            // The ring occupies radii 21..23 dp. Leave a transparent band inside it.
            val inner = radius - 4.2f * density
            val outer = radius - 3.4f * density
            for (index in pixels.indices) {
                if (android.graphics.Color.alpha(pixels[index]) < 128) continue
                val x = index % image.width + .5f - radius
                val y = index / image.width + .5f - radius
                val r2 = x * x + y * y
                check(r2 < inner * inner || r2 > outer * outer) { "$pet $action touches the suggestion ring" }
            }
        } finally { image.recycle() }
    }

    private fun assertVisibleArt(control: View, action: CareSceneAction): Unit {
        val image: Bitmap = control.drawToBitmap()
        try {
            val pixels = IntArray(image.width * image.height)
            image.getPixels(pixels, 0, image.width, 0, 0, image.width, image.height)
            // The original padded props occupied less than 5% of the touch target.
            val painted: Int = pixels.count { android.graphics.Color.alpha(it) >= 128 }
            check(painted * 5 >= pixels.size) { "$action too small ($painted of ${pixels.size})" }
        } finally {
            image.recycle()
        }
    }

    private fun save(bitmap: Bitmap, name: String): Unit {
        context.openFileOutput("$name.png", 0).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
