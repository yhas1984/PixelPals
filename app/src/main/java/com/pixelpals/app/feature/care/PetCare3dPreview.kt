package com.pixelpals.app.feature.care

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.drawable.toBitmap
import com.pixelpals.app.R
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
    ) {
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
        Art(
            pet = pet,
            backdrop = decode(ROOT + "/backdrops/" + petId + "_cozy.webp"),
            bed = bed, toy = toy, bowl = bowl, hand = hand, sponge = sponge, spoon = spoon, decor = decor,
        )
    }

    /** Scene props include gesture padding. Compact controls need their own readable silhouettes. */
    suspend fun loadControlIcon(context: Context, pet: PetType, action: CareSceneAction): Bitmap? {
        val resource: Int = when (action) {
            CareSceneAction.PET -> R.drawable.ic_care_affection
            CareSceneAction.CLEAN -> R.drawable.ic_care_wash
            CareSceneAction.MEDICINE -> R.drawable.ic_care_medicine
            else -> {
                val prop = loadIcon(context, pet, action) ?: return null
                val light = ColorUtils.calculateLuminance(context.getColor(R.color.surface_base)) > .5
                val outline = when {
                    light && pet == PetType.BLOOP -> 0xA454427E.toInt()
                    light && (pet == PetType.ANGEL || pet == PetType.YUKI) -> 0x80504B62.toInt()
                    !light && pet == PetType.DIABLILLO -> 0x9AFFDCB2.toInt()
                    else -> return prop
                }
                return withContext(Dispatchers.Default) { outlinedProp(prop, outline) }
            }
        }
        return withContext(Dispatchers.Default) { context.getDrawable(resource)?.toBitmap() }
    }

    /** Give low-contrast props a narrow rim once at load time. Keep their interior and
     * the original artwork used for the animated scene untouched. */
    private fun outlinedProp(source: Bitmap, color: Int): Bitmap {
        val target = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(target)
        val offset = min(source.width, source.height) * .018f
        val bounds = RectF(offset, offset, source.width - offset, source.height - offset)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN)
        }
        fun rim(dx: Float, dy: Float) {
            bounds.offset(dx, dy)
            canvas.drawBitmap(source, null, bounds, paint)
            bounds.offset(-dx, -dy)
        }
        rim(-offset, 0f)
        rim(offset, 0f)
        rim(0f, offset)
        rim(0f, -offset)
        paint.colorFilter = null
        canvas.drawBitmap(source, null, bounds, paint)
        return target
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

    /** The sleeping Corgi rests inside the padded rim, below the centre of the bed icon. */
    fun fitCorgiBed(box: RectF, width: Int, height: Int) {
        val x = box.left.coerceIn(0f, (width - box.width()).coerceAtLeast(0f))
        val y = (box.top - box.height() * .30f).coerceIn(0f, (height - box.height()).coerceAtLeast(0f))
        box.offsetTo(x, y)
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
