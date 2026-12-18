package com.pixelpals.app.feature.care

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.pixelpals.app.BuildConfig
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.domain.PetType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.min

/** DEBUG-ONLY Bloop A look preview shared by care, desktop and the care cloud. */
internal object Bloop3dPreview {
    private const val ROOT: String = "home3d"
    private val REQUIRED_POSES: List<String> = listOf("idle", "happy", "shy", "sleep", "playful", "care")

    internal class Art(
        val idle: Bitmap,
        val happy: Bitmap,
        val shy: Bitmap,
        val sleep: Bitmap,
        val playful: Bitmap,
        val care: Bitmap,
        val bed: Bitmap,
        val toy: Bitmap,
        val bowl: Bitmap,
        val hand: Bitmap,
        val sponge: Bitmap,
        val spoon: Bitmap,
        val backdrop: Bitmap?,
    ) {
        fun poseFor(action: CareSceneAction): Bitmap = when (action) {
            CareSceneAction.FEED -> care
            CareSceneAction.PLAY -> playful
            CareSceneAction.PET -> happy
            CareSceneAction.CLEAN -> shy
            CareSceneAction.REST -> sleep
            CareSceneAction.MEDICINE -> care
        }

        fun toolFor(action: CareSceneAction): Bitmap? = when (action) {
            CareSceneAction.FEED -> bowl
            CareSceneAction.PLAY -> toy
            CareSceneAction.PET -> hand
            CareSceneAction.CLEAN -> sponge
            CareSceneAction.REST -> bed
            CareSceneAction.MEDICINE -> spoon
        }
    }

    fun enabled(pet: PetType): Boolean = BuildConfig.DEBUG && pet == PetType.BLOOP

    suspend fun load(context: Context, pet: PetType = PetType.BLOOP): Art? = withContext(Dispatchers.IO) {
        if (!enabled(pet)) return@withContext null
        val assets = context.applicationContext.assets
        fun decode(path: String): Bitmap? = try {
            assets.open(path).use { stream -> BitmapFactory.decodeStream(stream) }
        } catch (_: Exception) { null }
        val poses = REQUIRED_POSES.map { pose -> decode(ROOT + "/pets/bloop_a_" + pose + ".webp") }
        val bed = decode(ROOT + "/starters/bloop_bed.webp")
        val toy = decode(ROOT + "/starters/bloop_toy.webp")
        val bowl = decode(ROOT + "/starters/bloop_bowl.webp")
        val hand = decode(ROOT + "/care/pet_hand.webp")
        val sponge = decode(ROOT + "/care/clean_sponge.webp")
        val spoon = decode(ROOT + "/care/medicine_spoon.webp")
        if (poses.any { it == null } || bed == null || toy == null || bowl == null || hand == null || sponge == null || spoon == null) {
            return@withContext null
        }
        Art(
            idle = poses[0]!!, happy = poses[1]!!, shy = poses[2]!!, sleep = poses[3]!!, playful = poses[4]!!, care = poses[5]!!,
            bed = bed, toy = toy, bowl = bowl, hand = hand, sponge = sponge, spoon = spoon,
            backdrop = decode(ROOT + "/backdrops/bloop_cozy.webp"),
        )
    }

    suspend fun loadIcon(context: Context, pet: PetType, action: CareSceneAction): Bitmap? = withContext(Dispatchers.IO) {
        if (!enabled(pet)) return@withContext null
        val path = when (action) {
            CareSceneAction.FEED -> "starters/bloop_bowl.webp"
            CareSceneAction.PLAY -> "starters/bloop_toy.webp"
            CareSceneAction.PET -> "care/pet_hand.webp"
            CareSceneAction.CLEAN -> "care/clean_sponge.webp"
            CareSceneAction.REST -> "starters/bloop_bed.webp"
            CareSceneAction.MEDICINE -> "care/medicine_spoon.webp"
        }
        try {
            context.applicationContext.assets.open(ROOT + "/" + path).use { BitmapFactory.decodeStream(it) }
        } catch (_: Exception) { null }
    }

    /** Draws a preview sprite inside [box], bottom-aligned by default. */
    fun drawFitted(canvas: Canvas, bitmap: Bitmap, box: RectF, paint: Paint, bottomAligned: Boolean = true): RectF {
        val scale = min(box.width() / bitmap.width, box.height() / bitmap.height)
        val w = bitmap.width * scale
        val h = bitmap.height * scale
        val left = box.centerX() - w / 2f
        val top = if (bottomAligned) box.bottom - h else box.centerY() - h / 2f
        val dst = RectF(left, top, left + w, top + h)
        canvas.drawBitmap(bitmap, null, dst, paint)
        return dst
    }
}