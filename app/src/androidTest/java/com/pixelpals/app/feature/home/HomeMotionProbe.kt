package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.SystemClock
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.core.view.descendants
import androidx.test.core.app.ActivityScenario
import com.pixelpals.app.CompanionSettingsActivity
import com.pixelpals.app.R
import com.pixelpals.app.feature.care.CareScenePanel
import com.pixelpals.app.status.PetStatusSnapshot
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Observe real Android animation frames on the mounted Home view using disposable status data. */
internal class HomeMotionProbe(root: ScrollView, status: PetStatusSnapshot) {
    private val column = root.getChildAt(0) as LinearLayout
    private val room = root.findViewById<HomeSceneView>(R.id.companionScene)
    private val needs = root.descendants.filterIsInstance<HomeNeeds>().single()
    private val panel = root.descendants.filterIsInstance<CareScenePanel>().single()
    private val care = root.findViewById<Button>(R.id.companionCare)
    private val prefs = CompanionPreferences(root.context)
    private val initial = status.copy(hunger = 24, energy = 41, hygiene = 30, bond = 32)
    private val updated = status.copy(hunger = 86, energy = 71, hygiene = 95, bond = 58)
    private val decorate = button(R.string.home_decorate)
    private val editor = (button(R.string.home_done).parent.parent as View)
    private val frames = linkedMapOf<String, Bitmap>()

    private fun button(label: Int): Button = column.descendants.filterIsInstance<Button>()
        .single { it.text == column.context.getString(label) }

    fun review(scenario: ActivityScenario<CompanionSettingsActivity>, key: String, report: File) {
        val samples = CountDownLatch(1)
        var scale = 1f
        var mid: Bitmap? = null
        scenario.onActivity {
            check(UiMotion.enabled(it)) { "Android animations are disabled" }
            room.reviewHour = 14
            needs.render(initial)
            needs.finishTransition()
        }
        scenario.onActivity {
            record("start")
            care.isPressed = true
            needs.render(updated)
            check(needs.contentDescription == it.getString(R.string.home_needs, 86, 71, 95, 58))
            needs.postOnAnimationDelayed({
                scale = care.scaleX
                mid = draw(needs)
                record("mid")
                care.isPressed = false
                samples.countDown()
            }, 85)
        }
        check(samples.await(3, TimeUnit.SECONDS) && scale < 1f) { "$key press $scale" }
        SystemClock.sleep(350)
        lateinit var settled: Bitmap
        val editFrame = CountDownLatch(1)
        var editAlpha = 1f
        scenario.onActivity {
            check(care.scaleX == 1f && care.scaleY == 1f)
            settled = draw(needs)
            check(!settled.sameAs(requireNotNull(mid))) { "$key missing intermediate gauge" }
            record("end")
            decorate.performClick()
            check(room.isEditing && editor.isShown)
            editor.postOnAnimationDelayed({
                editAlpha = editor.alpha
                record("edit", editor.bottom)
                editFrame.countDown()
            }, 45)
        }
        check(editFrame.await(3, TimeUnit.SECONDS) && editAlpha in .55f.. .9999f) { "$key editor $editAlpha" }
        var careAlpha = 1f
        var returnAlpha = 1f
        scenario.onActivity {
            it.onBackPressedDispatcher.onBackPressed()
            check(!room.isEditing && editor.alpha == 1f && editor.translationY == 0f)
            care.performClick()
            careAlpha = panel.alpha
            check(panel.isShown && careAlpha < 1f)
            panel.onClose?.invoke()
            returnAlpha = room.alpha
            check(room.isShown && returnAlpha < 1f && panel.alpha == 1f)
        }
        SystemClock.sleep(250)
        scenario.onActivity {
            check(room.alpha == 1f)
            prefs.reducedMotion = true
            needs.render(initial)
            care.isPressed = true
            needs.render(updated)
            check(draw(needs).sameAs(settled)) { "$key reduced motion must jump to final levels" }
            check(care.scaleX == 1f && care.scaleY == 1f)
            care.isPressed = false
            record("reduced")
            decorate.performClick()
            check(editor.isShown && editor.alpha == 1f && editor.translationY == 0f)
            it.onBackPressedDispatcher.onBackPressed()
            care.performClick()
            check(panel.isShown && panel.alpha == 1f)
            panel.onClose?.invoke()
            check(room.isShown && room.alpha == 1f)
        }
        for ((phase, bitmap) in frames) {
            File(report.parentFile, "motion-$key-$phase.png").outputStream().use {
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
            bitmap.recycle()
        }
        report.appendText("${key.replace('-', ',')},$scale,$editAlpha,$careAlpha,$returnAlpha,OK\n")
    }

    private fun record(label: String, bottom: Int = (care.parent as View).top + needs.bottom) {
        frames[label] = draw(column, bottom, 480)
    }

    private fun draw(view: View, bottom: Int = view.height, width: Int = view.width): Bitmap {
        val scale = width.toFloat() / view.width
        val image = Bitmap.createBitmap(width, (bottom * scale).toInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(image)
        canvas.scale(scale, scale)
        view.draw(canvas)
        return image
    }
}
