package com.pixelpals.app.feature.home

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.os.ParcelFileDescriptor
import android.view.View
import android.view.WindowManager
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.PetView
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.feature.care.CorgiCareCloudView
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Save only our two attached overlay layers, in their screen coordinates. No launcher pixels. */
internal class LauncherCloudAudit(private val context: Context) {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val report = File(context.filesDir, "cloud.csv")
    private val density = context.resources.displayMetrics.density
    private val icon by lazy {
        Class.forName("com.pixelpals.app.feature.care.CloudActionView")
            .getDeclaredField("icon").apply { isAccessible = true }
    }

    fun reset() = report.writeText("case,x,y,side,logical_x,logical_y,cloud_x,cloud_y,w,h,crop_x,crop_y,suggestion\n")

    suspend fun checkLauncher(): Unit = withContext(Dispatchers.IO) {
        repeat(5) {
            val fd = instrumentation.uiAutomation.executeShellCommand("dumpsys activity activities")
            val top = ParcelFileDescriptor.AutoCloseInputStream(fd).bufferedReader().useLines { lines ->
                lines.firstOrNull { "topResumedActivity=" in it }
            }
            if (top != null && "com.android.launcher/" in top) return@withContext
            delay(140)
        }
        error("Launcher lost focus")
    }

    fun ready(view: CorgiCareCloudView): Boolean = view.isShown && view.isLaidOut &&
        view.childCount == 6 && (0..5).all { icon.get(view.getChildAt(it)) != null }

    private fun bounds(view: View): Rect {
        check(view.isAttachedToWindow && view.isShown)
        check((view.layoutParams as WindowManager.LayoutParams).type == WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY)
        val xy = IntArray(2)
        view.getLocationOnScreen(xy)
        return Rect(xy[0], xy[1], xy[0] + view.width, xy[1] + view.height)
    }

    suspend fun capture(pet: PetView, cloud: CorgiCareCloudView, edge: Boolean) {
        val box = bounds(pet)
        val bubble = bounds(cloud)
        val name = "${pet.petType}-${pet.petStage}-" + if (edge) "edge" else "live"
        check(ready(cloud))
        val screen = Rect(0, 0, pet.screenWidth, pet.screenHeight)
        check(screen.contains(bubble)) { "$name cloud $bubble outside $screen" }
        if (edge) {
            check(bubble.top > box.centerY() && (bubble.left == 0 || bubble.right == screen.right)) {
                "$name expected inverted cloud in a corner, got $bubble over $box"
            }
            check(cloud.getChildAt(0).top == (30 * density).toInt())
        }
        val controls = mutableListOf<Rect>()
        val suggestions = mutableListOf<CareSceneAction>()
        for (action in CareSceneAction.entries) {
            val button = cloud.getChildAt(action.ordinal)
            val rect = Rect(button.left, button.top, button.right, button.bottom)
            check(button.isShown && button.isClickable && !button.contentDescription.isNullOrBlank())
            check(rect.width() >= (48 * density).toInt() && rect.height() >= (48 * density).toInt())
            check(Rect(0, 0, cloud.width, cloud.height).contains(rect))
            check(controls.none { Rect.intersects(rect, it) })
            controls.add(rect)
            if (button.isActivated) suggestions.add(action)
            if (action == CareSceneAction.MEDICINE) check((button.alpha == 1f) == edge) { "$name medicine" }
        }
        check(suggestions.size <= 1 && (!edge || suggestions.size == 1))
        val area = Rect(box).apply { union(bubble); intersect(screen) }
        val image = Bitmap.createBitmap(area.width(), area.height(), Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(image)
            fun layer(view: View, rect: Rect) {
                canvas.save()
                canvas.translate((rect.left - area.left).toFloat(), (rect.top - area.top).toFloat())
                canvas.clipRect(0, 0, view.width, view.height)
                view.draw(canvas)
                canvas.restore()
            }
            layer(pet, box)
            layer(cloud, bubble)
            val params = checkNotNull(pet.getWindowParams())
            val coordinates = listOf(name, box.left, box.top, box.width(), params.x, params.y,
                bubble.left, bubble.top, bubble.width(), bubble.height(), area.left, area.top, suggestions.singleOrNull() ?: "-")
            withContext(Dispatchers.IO) {
                File(context.filesDir, "$name.png").outputStream().use {
                    check(image.compress(Bitmap.CompressFormat.PNG, 100, it))
                }
                report.appendText(coordinates.joinToString(",") + "\n")
            }
        } finally { image.recycle() }
    }

    fun completed(label: String) {
        report.appendText("$label,closed\n")
    }
}
