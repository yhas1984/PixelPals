package com.pixelpals.app.feature.care

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.feature.home.DecorationCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.min

/** 3D care/home preview shared by every pet's care, desktop and cloud surfaces. */
internal object PetCare3dPreview {
    private const val ROOT: String = "home3d"
    private val PETS_WITH_3D: Set<PetType> = setOf(
        PetType.ANGEL, PetType.BLOOP, PetType.CORGI, PetType.DIABLILLO, PetType.GINGER,
        PetType.LUMI, PetType.MENTA, PetType.MOKI, PetType.PATITO, PetType.TARO,
        PetType.TELA, PetType.YUKI,
    )
    private val POSE_LABELS: List<String> = listOf("idle", "happy", "shy", "sleep", "playful", "care")

    internal class Art(
        val pet: PetType,
        val backdrop: Bitmap?,
        val bed: Bitmap,
        val toy: Bitmap,
        val bowl: Bitmap,
        val hand: Bitmap,
        val sponge: Bitmap,
        val spoon: Bitmap,
        val decor: Map<String, Bitmap>,
        val idle: Bitmap?,
        val happy: Bitmap?,
        val shy: Bitmap?,
        val sleep: Bitmap?,
        val playful: Bitmap?,
        val care: Bitmap?,
    ) {
        val hasPoses: Boolean get() = idle != null && happy != null && shy != null && sleep != null && playful != null && care != null

        fun poseFor(action: CareSceneAction): Bitmap? = when (action) {
            CareSceneAction.FEED -> care
            CareSceneAction.PLAY -> playful
            CareSceneAction.PET -> happy
            CareSceneAction.CLEAN -> shy
            CareSceneAction.REST -> sleep
            CareSceneAction.MEDICINE -> care
        }

        fun iconFor(action: CareSceneAction): Bitmap = when (action) {
            CareSceneAction.FEED -> bowl
            CareSceneAction.PLAY -> toy
            CareSceneAction.PET -> hand
            CareSceneAction.CLEAN -> sponge
            CareSceneAction.REST -> bed
            CareSceneAction.MEDICINE -> spoon
        }

        fun bedFor(id: String?): Bitmap = if (id.isNullOrBlank() || id == "linen_bed") bed else decor[id] ?: bed
        fun toyFor(id: String?): Bitmap = if (id.isNullOrBlank() || id == "ball") toy else decor[id] ?: toy
    }

    fun enabled(pet: PetType): Boolean = pet in PETS_WITH_3D

    suspend fun load(context: Context, pet: PetType): Art? = withContext(Dispatchers.IO) {
        if (!enabled(pet)) return@withContext null
        val assets = context.applicationContext.assets
        fun decode(path: String): Bitmap? = try {
            assets.open(path).use { stream -> BitmapFactory.decodeStream(stream) }
        } catch (_: Exception) { null }
        val petId: String = pet.name.lowercase()
        val bed = decode(ROOT + "/starters/" + petId + "_bed.webp")
        val toy = decode(ROOT + "/starters/" + petId + "_toy.webp")
        val bowl = decode(ROOT + "/starters/" + petId + "_bowl.webp")
        val hand = decode(ROOT + "/care/pet_hand.webp")
        val sponge = decode(ROOT + "/care/clean_sponge.webp")
        val spoon = decode(ROOT + "/care/medicine_spoon.webp")
        if (bed == null || toy == null || bowl == null || hand == null || sponge == null || spoon == null) {
            return@withContext null
        }
        val decor: Map<String, Bitmap> = DecorationCatalog.all.mapNotNull { item ->
            decode(ROOT + "/decor/" + item.id + ".webp")?.let { item.id to it }
        }.toMap()
        val poses: List<Bitmap?>? = if (pet == PetType.BLOOP) {
            POSE_LABELS.map { pose -> decode(ROOT + "/pets/bloop_a_" + pose + ".webp") }
        } else null
        val hasAllPoses: Boolean = poses != null && poses.all { it != null }
        Art(
            pet = pet,
            backdrop = decode(ROOT + "/backdrops/" + petId + "_cozy.webp"),
            bed = bed, toy = toy, bowl = bowl, hand = hand, sponge = sponge, spoon = spoon, decor = decor,
            idle = if (hasAllPoses) poses!![0] else null,
            happy = if (hasAllPoses) poses!![1] else null,
            shy = if (hasAllPoses) poses!![2] else null,
            sleep = if (hasAllPoses) poses!![3] else null,
            playful = if (hasAllPoses) poses!![4] else null,
            care = if (hasAllPoses) poses!![5] else null,
        )
    }

    suspend fun loadIcon(context: Context, pet: PetType, action: CareSceneAction): Bitmap? = withContext(Dispatchers.IO) {
        if (!enabled(pet)) return@withContext null
        val petId: String = pet.name.lowercase()
        val path = when (action) {
            CareSceneAction.FEED -> "starters/" + petId + "_bowl.webp"
            CareSceneAction.PLAY -> "starters/" + petId + "_toy.webp"
            CareSceneAction.PET -> "care/pet_hand.webp"
            CareSceneAction.CLEAN -> "care/clean_sponge.webp"
            CareSceneAction.REST -> "starters/" + petId + "_bed.webp"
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
