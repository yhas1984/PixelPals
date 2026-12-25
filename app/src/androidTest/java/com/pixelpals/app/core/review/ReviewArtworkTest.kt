package com.pixelpals.app.core.review

import android.app.Dialog
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.os.SystemClock
import android.view.View
import android.widget.TextView
import androidx.core.view.drawToBitmap
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.BuildConfig
import com.pixelpals.app.CompanionSettingsActivity
import com.pixelpals.app.R
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.data.prefs.PetGrowthStore
import com.pixelpals.app.data.prefs.SelectedPetStore
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReviewArtworkTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext
    private val looks = mapOf(
        PetType.CORGI to "corgi_explorer", PetType.GINGER to "ginger_coquette",
        PetType.LUMI to "lumi_guardian_astral", PetType.MOKI to "moki_ninja_bambu",
        PetType.TARO to "taro_jardinero",
    )

    @Test
    fun renderAllStagesAndEquippedLooks() {
        assumeTrue(BuildConfig.DEBUG && app.packageName == "com.pixelpals.app.backupqareview")
        val store = ReviewInvitationStore(app)
        val before = store.read()
        val wardrobe = app.getSharedPreferences("pixelpals_wardrobe", Context.MODE_PRIVATE)
        val output = File(app.filesDir, "invitations").apply { mkdirs() }
        val selection = SelectedPetStore(app)
        val growth = PetGrowthStore(app)
        val samples = mutableListOf<Bitmap>()
        ActivityScenario.launch(CompanionSettingsActivity::class.java).use { scenario ->
            for (dressed in listOf(false, true)) {
                val roster = if (dressed) looks.keys.toList() else PetType.entries.toList()
                for (pet in roster) for (stage in PetStage.entries) {
                    selection.save(pet)
                    assertTrue(growth.debugSetStage(pet, stage))
                    wardrobe.edit().clear().apply { if (dressed) putBoolean(looks.getValue(pet), true) }.commit()
                    val portrait = runBlocking { ReviewPortrait.load(app) }
                    assertEquals(pet, portrait.pet)
                    assertEquals(stage, portrait.stage)
                    assertEquals(dressed, portrait.dressed)
                    assertTrue(portrait.bounds.width() > 30 && portrait.bounds.height() > 30)
                    lateinit var dialog: Dialog
                    scenario.onActivity { dialog = checkNotNull(ReviewInvitation(it).show(portrait, preview = true)) }
                    SystemClock.sleep(630)
                    instrumentation.waitForIdleSync()
                    lateinit var shot: Bitmap
                    scenario.onActivity {
                        val root = dialog.window!!.decorView
                        assertTrue(dialog.isShowing)
                        assertTrue(root.findViewById<TextView>(R.id.reviewHeading).text.contains(portrait.name))
                        for (id in listOf(R.id.reviewOpen, R.id.reviewLater, R.id.reviewNever)) {
                            val button = root.findViewById<View>(id)
                            val visible = Rect()
                            assertTrue(button.getGlobalVisibleRect(visible))
                            assertEquals(button.height, visible.height())
                        }
                        shot = root.drawToBitmap()
                        dialog.dismiss()
                    }
                    val name = pet.name + "-" + stage.id + if (dressed) "-look" else ""
                    save(shot, File(output, "$name.png"))
                    samples.add(Bitmap.createScaledBitmap(shot, 225, shot.height * 225 / shot.width, true))
                    shot.recycle()
                }
                val columns = if (dressed) 4 else 6
                val height = samples.maxOf { it.height }
                val overview = Bitmap.createBitmap(225 * columns, height * ((samples.size + columns - 1) / columns), Bitmap.Config.ARGB_8888)
                val canvas = Canvas(overview)
                canvas.drawColor(0xff333c35.toInt())
                val paint = Paint(Paint.FILTER_BITMAP_FLAG)
                samples.forEachIndexed { index, bitmap ->
                    canvas.drawBitmap(bitmap, (index % columns) * 225f, (index / columns * height).toFloat(), paint)
                    bitmap.recycle()
                }
                save(overview, File(output, if (dressed) "looks.png" else "pets.png"))
                overview.recycle()
                samples.clear()
            }
        }
        assertEquals(before, store.read())
    }

    private fun save(bitmap: Bitmap, file: File) {
        file.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
    }
}
