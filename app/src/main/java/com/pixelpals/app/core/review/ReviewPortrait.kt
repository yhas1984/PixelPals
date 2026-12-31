package com.pixelpals.app.core.review

import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.core.visuals.AtlasOutfit
import com.pixelpals.app.core.visuals.BloopWardrobe
import com.pixelpals.app.core.visuals.PatitoSheets
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Rect
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.services.AppServices
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.PetStageVisuals
import com.pixelpals.app.data.catalog.CosmeticEffect
import com.pixelpals.app.data.prefs.PetGrowthStore
import com.pixelpals.app.data.prefs.SelectedPetStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/** Read a single pose from the wardrobe, never a motion or care atlas. */
internal data class ReviewPortrait(
    val pet: PetType,
    val stage: PetStage,
    val name: String,
    val bitmap: Bitmap,
    val bounds: Rect,
    val dressed: Boolean,
    val effect: CosmeticEffect?,
    val tint: CosmeticEffect.TintEffect?,
) {
    companion object {
        private val wardrobe = mapOf(
            PetType.CORGI to "corgi_explorer",
            PetType.GINGER to "ginger_coquette",
            PetType.LUMI to "lumi_guardian_astral",
            PetType.MOKI to "moki_ninja_bambu",
            PetType.TARO to "taro_jardinero",
        )

        suspend fun load(context: Context): ReviewPortrait = withContext(Dispatchers.IO) {
            val pet = SelectedPetStore(context).load()
            val id = pet.name.lowercase()
            val stage = PetGrowthStore(context).stageOf(pet)
            val home = AppServices.companions(context).dao.getHome(id)
            val name = home?.nickname?.trim()?.takeIf { it.isNotEmpty() } ?: context.getString(pet.displayNameResId)
            val look = equipped(context, pet, stage)
            val bitmap = look ?: plain(context, pet, stage)
            val equipment = AppServices.repository(context).getCosmeticEquipment(id).visible(look != null)
            ReviewPortrait(pet, stage, name, bitmap, visibleBounds(bitmap), look != null,
                equipment.animated?.effect, equipment.tint?.effect as? CosmeticEffect.TintEffect)
        }

        private fun plain(context: Context, pet: PetType, stage: PetStage): Bitmap {
            // These three launcher icons are cropped busts. The home catalogue has the full body.
            if (stage == PetStage.ADULT && (pet == PetType.CORGI || pet == PetType.PATITO || pet == PetType.DIABLILLO)) {
                decode(context, "home3d/portraits/${pet.name.lowercase()}.webp")?.let { return it }
            }
            return BitmapFactory.decodeResource(context.resources, PetStageVisuals.iconRes(pet, stage),
                BitmapFactory.Options().apply { inScaled = false })
        }

        private fun equipped(context: Context, pet: PetType, stage: PetStage): Bitmap? {
            PetLook.alternative(pet)?.let { return it.portrait(context.assets, stage) }
            AtlasOutfit.resolve(context.assets, pet)?.let { return it.portrait(context.assets, stage) }
            BloopWardrobe.resolve(context.assets, pet)?.let { return it.portrait(context.assets, stage) }
            PatitoSheets.resolve(context.assets, pet)?.let { return it.portrait(context.assets, stage) }
            val key = wardrobe[pet] ?: return null
            if (!context.getSharedPreferences("pixelpals_wardrobe", Context.MODE_PRIVATE).getBoolean(key, false)) return null
            val age = when {
                stage == PetStage.BABY -> "bebe"
                pet == PetType.GINGER -> "adulta"
                else -> "adulto"
            }
            val path = if (pet == PetType.CORGI) "corgi_evolution/${stage.id}.webp" else "$key/$age-M0.webp"
            return decode(context, "looks/$path")
        }

        private fun decode(context: Context, path: String): Bitmap? = try {
            context.assets.open(path).use { BitmapFactory.decodeStream(it) }
        } catch (_: IOException) {
            null
        }

        private fun visibleBounds(bitmap: Bitmap): Rect {
            val result = Rect()
            val row = IntArray(bitmap.width)
            for (y in 0 until bitmap.height) {
                bitmap.getPixels(row, 0, row.size, 0, y, row.size, 1)
                val left = row.indexOfFirst { it ushr 24 > 8 }
                if (left >= 0) result.union(left, y, row.indexOfLast { it ushr 24 > 8 } + 1, y + 1)
            }
            if (result.isEmpty) return Rect(0, 0, bitmap.width, bitmap.height)
            result.inset(-2, -2)
            result.intersect(0, 0, bitmap.width, bitmap.height)
            return result
        }
    }
}
