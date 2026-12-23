package com.pixelpals.app.feature.home

import com.pixelpals.app.core.motion.PetArtworkScale
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

/** Filmstrip of the reactive yarn play: hit, rolling ball, chase and random hop, for both growth stages. */
class GingerYarnPlayRenderingTest {
    private data class Snapshot(
        val phase: GingerYarnPlay.Phase,
        val x: Float,
        val y: Float,
        val ballX: Float,
        val ballY: Float,
        val rotation: Float,
        val facingLeft: Boolean,
        val clip: String,
        val clipSeconds: Float,
        val airborne: Boolean,
    )

    private fun snap(play: GingerYarnPlay) = Snapshot(
        play.phase, play.x, play.y, play.ballX, play.ballCenterY(505.5f), play.ballRotation,
        play.facingLeft, play.clip, play.clipSeconds, play.isAirborne,
    )

    @Test fun renderReactiveYarnPlayForBabyAndAdult() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val sceneArt = Home3dArtwork.load(context, PetType.GINGER)
        assertNotNull("Ginger COZY backdrop", sceneArt.backdrop)
        val yarn = sceneArt.decorationBitmap("ball")
        assertNotNull("Ginger starter yarn ball", yarn)
        for (stage in listOf(PetStage.BABY, PetStage.ADULT)) {
            val art = HomeLocomotion.load(context, PetType.GINGER, stage)
            val play = GingerYarnPlay(startX = GingerYarnPlay.standX(487.5f, stage), startY = 575.5f,
                ballStartX = 487.5f, random = Random(11), roomStage = stage)
            val snapshots = mutableListOf<Snapshot>()
            snapshots += snap(play)
            var step = 0
            var sinceShot = 0
            while (play.phase != GingerYarnPlay.Phase.DONE && step++ < 4000) {
                play.advance(1f / 60f)
                sinceShot++
                if (sinceShot >= 18) {
                    snapshots += snap(play)
                    sinceShot = 0
                }
            }
            assertEquals("$stage routine must finish", GingerYarnPlay.Phase.DONE, play.phase)
            if (snapshots.last().phase != GingerYarnPlay.Phase.DONE) snapshots += snap(play)
            assertTrue("$stage filmstrip", snapshots.size >= 8)
            assertTrue("$stage shows a jump", snapshots.any { it.airborne })
            assertTrue("$stage ball reacts", snapshots.map { it.ballX }.distinct().size >= 3)
            assertEquals("$stage ball returns to its slot", 487.5f, play.ballX, .01f)
            val sheet = renderSheet(stage, sceneArt, art, yarn!!, snapshots)
            File(context.getExternalFilesDir(null), "ginger-yarn-play-${stage.id}.png").outputStream().use {
                sheet.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
            sheet.recycle()
        }
    }

    private fun renderSheet(
        stage: PetStage,
        sceneArt: Home3dArtwork,
        art: HomeLocomotion,
        yarn: Bitmap,
        snapshots: List<Snapshot>,
    ): Bitmap {
        val ballBounds = RectF(415f, 433f, 560f, 578f)
        val motion = CompanionMotion()
        val size = CompanionRestPreview.HOME_ACTOR_SIZE * PetArtworkScale.speciesSize(PetType.GINGER, stage)
        val columns = 4
        val rows = (snapshots.size + columns - 1) / columns
        val sheet = Bitmap.createBitmap(1600, rows * 334, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        canvas.drawColor(Color.rgb(250, 247, 239))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 18f; color = Color.rgb(51, 60, 53) }
        val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG)
        snapshots.forEachIndexed { index, shot ->
            canvas.save()
            canvas.translate(index % columns * 400f, index / columns * 334f)
            canvas.save(); canvas.clipRect(0f, 0f, 400f, 304f); canvas.scale(.4f, .4f)
            canvas.drawBitmap(sceneArt.backdrop!!, null, RectF(0f, 0f, 1000f, 760f), bitmapPaint)
            val dest = RectF(ballBounds)
            dest.offset(shot.ballX - ballBounds.centerX(), shot.ballY - ballBounds.centerY())
            canvas.save(); canvas.rotate(shot.rotation, dest.centerX(), dest.centerY())
            canvas.drawBitmap(yarn, null, fitted(yarn, dest), bitmapPaint)
            canvas.restore()
            if (!shot.airborne) {
                paint.color = 0x25736954
                canvas.drawOval(shot.x - size * .21f, shot.y - 21f, shot.x + size * .21f, shot.y - 7f, paint)
                paint.color = Color.WHITE
            }
            val target = RectF(shot.x - size / 2, shot.y - size, shot.x + size / 2, shot.y)
            canvas.save()
            if (shot.facingLeft) canvas.scale(-1f, 1f, shot.x, shot.y)
            art.draw(canvas, paint, target, motion, false, shot.clip, shot.clipSeconds)
            canvas.restore(); canvas.restore()
            paint.color = Color.rgb(51, 60, 53)
            canvas.drawText("${stage.id.uppercase()} · ${shot.phase.name}" + if (shot.airborne) "  (aire)" else "", 12f, 326f, paint)
            canvas.restore()
        }
        return sheet
    }

    private fun fitted(bitmap: Bitmap, bounds: RectF): RectF {
        val scale: Float = minOf(bounds.width() / bitmap.width, bounds.height() / bitmap.height)
        val width: Float = bitmap.width * scale
        val height: Float = bitmap.height * scale
        val left: Float = bounds.centerX() - width / 2f
        val top: Float = bounds.bottom - height
        return RectF(left, top, left + width, top + height)
    }
}