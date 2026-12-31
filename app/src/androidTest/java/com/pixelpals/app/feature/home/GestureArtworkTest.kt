package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.BuildConfig
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.BodyLanguage
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test

/** Atlas contact sheets in the articulation coordinate system. Never unlock anything here. */
class GestureArtworkTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val output by lazy { File(context.filesDir, "gesture-rig").apply { mkdirs() } }
    private val species = listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI)
    @Before fun isolated() {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue(BuildConfig.DEBUG && args.getString("gestureStudy") == "true" &&
            args.getString("disposablePackage") == context.packageName &&
            context.packageName == "com.pixelpals.app.backupqaproducts")
    }

    @Suppress("UNCHECKED_CAST")
    private fun textures(bank: HomeLocomotion): Map<Int, Bitmap> {
        val body = HomeLocomotion::class.java.getDeclaredField("body").apply { isAccessible = true }.get(bank)
        return BodyLanguage::class.java.getDeclaredField("cells").apply { isAccessible = true }
            .get(body) as Map<Int, Bitmap>
    }

    @Test fun origins(): Unit = runBlocking {
        val plate = Bitmap.createBitmap(768, 768, Bitmap.Config.ARGB_8888)
        val draw = Canvas(plate)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val facts = File(output,"origins.tsv")
        facts.writeText("pet\tage\tlook\twidth\theight\torbU\torbV\n")
        for (pet in species) {
            plate.eraseColor(0xff243441.toInt())
            for (age in PetStage.entries) for (look in listOf(false, true)) {
                val bank = HomeLocomotion.load(context, pet, age, explorerEnabled = look && pet == PetType.CORGI,
                    coquetteEnabled = look && pet == PetType.GINGER, astralEnabled = look && pet == PetType.LUMI)
                try {
                    check((bank.explorer != null || bank.astral != null || bank.coquette != null) == look)
                    val bitmap = textures(bank).getValue(0)
                    val orb = if (pet == PetType.LUMI) bank.astral?.orbs?.get(0) ?:
                        com.pixelpals.app.core.visuals.LumiOrb.at(age, 0) else null
                    facts.appendText(listOf(pet, age, look, bitmap.width, bitmap.height, orb?.u, orb?.v).joinToString("\t") + "\n")
                    draw.save()
                    draw.translate(age.ordinal * 384f, if (look) 384f else 0f)
                    paint.color = -1
                    draw.drawBitmap(bitmap, null, RectF(0f,0f,384f,384f), paint)
                    for (line in 0..384 step 16) {
                        val z = line.toFloat()
                        paint.color = if (line % 64 == 0) 0x58a9efff else 0x1689cded
                        draw.drawLine(z, 0f, z, 384f, paint)
                        draw.drawLine(0f, z, 384f, z, paint)
                        if (line % 64 == 0) {
                            paint.color = 0xffc6f7ff.toInt()
                            draw.drawText(line.toString(), z+2f, 16f, paint)
                            draw.drawText(line.toString(), 1f, z-1f, paint)
                        }
                    }
                    draw.restore()
                } finally { bank.releasePrivateRest() }
            }
            File(output,"$pet.png").outputStream().use { check(plate.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        }
        plate.recycle()
    }
}
