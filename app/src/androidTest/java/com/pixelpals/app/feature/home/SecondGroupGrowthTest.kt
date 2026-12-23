package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SecondGroupGrowthTest {
    @Test fun changingStageChangesTheActualRoomActorAndKeepsAdultSize() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val width = 540
        val height = 410
        val sheet = Bitmap.createBitmap(width * 2, (height + 36) * 3, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        val label = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 20f }
        canvas.drawColor(Color.rgb(38, 37, 58))
        try {
            instrumentation.runOnMainSync {
                val scene = HomeSceneView(context).apply { reviewSeed = 42 }
                scene.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
                scene.layout(0, 0, width, height)
                for ((row, pet) in listOf(PetType.MOKI, PetType.TARO, PetType.PATITO).withIndex()) {
                    val adultSize = if (pet == PetType.PATITO) 290f * .72f else 290f
                    for ((column, stage) in listOf(PetStage.BABY, PetStage.ADULT).withIndex()) {
                        runBlocking { scene.loadPet(pet, stage) }
                        canvas.save()
                        canvas.translate(column * width.toFloat(), row * (height + 36f))
                        canvas.save()
                        canvas.clipRect(0, 0, width, height)
                        scene.draw(canvas)
                        canvas.restore()
                        val size = scene.renderedActorSize
                        if (stage == PetStage.BABY) assertTrue("$pet baby size $size", size / adultSize in 0.70f..0.81f)
                        else assertEquals("$pet adult size", adultSize, size, .01f)
                        val caption = if (stage == PetStage.BABY) "Bebé" else "Adulto"
                        canvas.drawText("$pet · $caption", 14f, height + 25f, label)
                        canvas.restore()
                    }
                }
            }
            File(context.cacheDir, "group-growth.png").outputStream().use {
                check(sheet.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
        } finally {
            sheet.recycle()
        }
    }
}
