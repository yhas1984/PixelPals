package com.pixelpals.app.feature.rewards

import com.pixelpals.app.core.visuals.AtlasOutfit

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.pixelpals.app.PetView
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.core.visuals.TrialAppearance
import com.pixelpals.app.feature.home.CompanionMotion
import com.pixelpals.app.feature.home.HomeLocomotion
import com.pixelpals.app.feature.overlay.behavior.BaseBehavior
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class RewardRenderingTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test fun auroraOnlyChangesTheRoomDuringItsLifetime(): Unit = runBlocking {
        assumeTrue(context.packageName.endsWith(".backupqarewards") ||
            com.pixelpals.app.BuildConfig.DEBUG && context.packageName in setOf("com.pixelpals.app.backupqaproducts",
                "com.pixelpals.app.backupqabombero6") &&
                androidx.test.platform.app.InstrumentationRegistry.getArguments().getString("disposablePackage") == context.packageName)
        RewardCenter.status(null)
        val effect = com.pixelpals.app.feature.home.HomeAmbience()
        fun render(): Bitmap {
            val bitmap = Bitmap.createBitmap(1000, 760, Bitmap.Config.ARGB_8888)
            effect.draw(Canvas(bitmap), PetLook.EXPLORER.pet, PetStage.BABY,
                com.pixelpals.app.feature.home.HomeEnvironment.COZY,
                com.pixelpals.app.feature.home.HomeLight.moonlit, 0f, false)
            return bitmap
        }
        try {
            TrialAppearance.show(null, false, 0)
            val baseline = render()
            TrialAppearance.show(null, true, 60 * MINUTE)
            val still = render()
            assertFalse(baseline.sameAs(still))
            assertTrue(still.sameAs(render()))
            TrialAppearance.show(null, true, 0)
            assertTrue(baseline.sameAs(render()))
        } finally {
            TrialAppearance.show(null, false, 0)
            RewardCenter.resume()
        }
    }

    @Test fun passesReachBothRenderersWithoutPurchases(): Unit = runBlocking {
        assumeTrue(context.packageName.endsWith(".backupqarewards") ||
            com.pixelpals.app.BuildConfig.DEBUG && context.packageName in setOf("com.pixelpals.app.backupqaproducts",
                "com.pixelpals.app.backupqabombero6") &&
                androidx.test.platform.app.InstrumentationRegistry.getArguments().getString("disposablePackage") == context.packageName)
        val sheet = Bitmap.createBitmap(1200, PetLook.entries.size * 310, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        canvas.drawColor(Color.rgb(38, 38, 58))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            textSize = 21f
            color = Color.WHITE
        }
        try {
            for ((row, look) in PetLook.entries.withIndex()) {
                for ((column, stage) in PetStage.entries.withIndex()) {
                    TrialAppearance.show(look, false, 30 * MINUTE)
                    val x = column * 600f
                    val y = row * 310f
                    canvas.drawText("${look.pet} · $stage · Home / Desktop", x + 12, y + 24, paint)
                    val home = HomeLocomotion.load(context, look.pet, stage)
                    assertTrue("$look $stage", when (look) {
                        PetLook.FIREFIGHTER -> home.firefighter != null
                        PetLook.EXPLORER -> home.explorer != null
                        PetLook.COQUETTE, PetLook.PAINTER -> home.coquette?.look == look
                        PetLook.ASTRAL, PetLook.DAWN -> home.astral?.look == look
                        PetLook.NINJA, PetLook.RANGER -> home.ninja?.look == look
                        PetLook.GARDENER, PetLook.CARTOGRAPHER -> home.gardener?.look == look
                        PetLook.SAILOR, PetLook.RAINCOAT -> home.duckOutfit?.look == look
                        PetLook.ILLUSIONIST, PetLook.ICE_CREAM -> home.ghostOutfit?.look == look
                        else -> home.outfitSheet != null && home.atlasOutfit == AtlasOutfit.forLook(look)
                    })
                    home.draw(canvas, paint, RectF(x+20,y+38,x+280,y+298), CompanionMotion(), true)
                    home.releasePrivateRest()
                    withContext(Dispatchers.Main) {
                        val view = PetView(context, 1080, 2400, 224, look.pet, stage)
                        view.layout(0, 0, 280, 280)
                        val tile = Bitmap.createBitmap(280, 280, Bitmap.Config.ARGB_8888)
                        try {
                            val surface = Canvas(tile)
                            view.draw(surface)
                            val actor = PetView::class.java.getDeclaredField("behaviorLazy").apply {
                                isAccessible = true
                            }.get(view) as BaseBehavior
                            val atlas = BaseBehavior::class.java.getDeclaredField("spriteSheetBitmap").apply { isAccessible = true }
                            withTimeout(8_000) {
                                while (atlas.get(actor) == null) delay(30)
                            }
                            tile.eraseColor(Color.TRANSPARENT)
                            view.draw(surface)
                            assertTrue("empty $look $stage", (0..279 step 8).any { a ->
                                (0..279 step 8).any { b -> Color.alpha(tile.getPixel(a,b)) > 200 }
                            })
                            canvas.drawBitmap(tile, x + 310, y + 26, null)
                        } finally {
                            PetView::class.java.getDeclaredMethod("onDetachedFromWindow").apply { isAccessible = true }.invoke(view)
                            tile.recycle()
                        }
                    }
                }
            }
            File(context.cacheDir, "reward-matrix.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
        } finally {
            TrialAppearance.show(null, false, 0)
            sheet.recycle()
        }
    }
}
