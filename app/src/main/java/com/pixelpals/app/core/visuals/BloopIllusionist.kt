package com.pixelpals.app.core.visuals

import android.content.Context
import android.content.SharedPreferences
import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.pixelpals.app.BuildConfig
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.feature.care.CarePoseSpec
import com.pixelpals.app.feature.overlay.behavior.PetAtlasSpec
import org.json.JSONObject

/** Debug fitting is independent of ownership. Resolve the whole pair before displaying either age. */
internal sealed class BloopWardrobe(val look: PetLook, private val prefix: String) : LookWardrobe {
    private val root = "looks/" + look.product.removePrefix("look_") + "/"
    @Volatile private var wardrobe: SharedPreferences? = null
    @Volatile private var previewEnabled: Boolean = false
    @Volatile private var available: Boolean? = null

    internal val previewing: Boolean get() = BuildConfig.DEBUG && previewEnabled

    fun restore(context: Context): Unit {
        wardrobe = WardrobeStorage.preferences(context)
    }

    /** Test-only override. Never read the persistent debug switch from the prototype. */
    fun preview(active: Boolean): Unit {
        check(BuildConfig.DEBUG)
        previewEnabled = active
    }

    override fun equipped(): Boolean = wardrobe?.let { PetLook.storage.read(it, PetType.BLOOP) == look } == true

    override fun saveSelection(enabled: Boolean): Unit {
        PetLook.storage.save(checkNotNull(wardrobe), look, enabled)
        previewEnabled = false
    }

    @Synchronized
    override fun retry(): Unit {
        available = null
    }

    override fun selected(pet: PetType?): Boolean = pet == PetType.BLOOP && available != false &&
        (previewing || TrialAppearance.visible(look, equipped()))

    fun folder(stage: PetStage): String = root + stage.id
    fun motionPath(stage: PetStage): String = folder(stage) + "/" + prefix + "_motion_v2.webp"
    fun owns(path: String?): Boolean = path?.startsWith(root) == true

    override fun use(assets: AssetManager, pet: PetType?, requested: Boolean): Boolean {
        if (pet != PetType.BLOOP || !requested) return false
        return available ?: synchronized(this) {
            available ?: runCatching {
                PetStage.entries.forEach { validate(assets, it) }
                true
            }.getOrDefault(false).also { available = it }
        }
    }

    private fun validate(assets: AssetManager, stage: PetStage): Unit {
        val dir: String = folder(stage)
        val baby: Boolean = stage == PetStage.BABY
        for (care in listOf(false, true)) {
            val name: String = if (care) "care_v1" else "motion_v2"
            val file: String = if (care) name else "bloop_$name"
            val json: JSONObject = assets.open("$dir/$file.json").bufferedReader().use { JSONObject(it.readText()) }
            val spec: PetAtlasSpec = if (care) CarePoseSpec.parse(json).atlas else PetAtlasSpec.fromJson(json)
            val side: Int = if (care) (if (baby) 160 else 208) else (if (baby) 176 else 192)
            require(spec.petId == "bloop" && spec.columns == 4 && spec.rows == if (care) 6 else 3)
            require(spec.frameWidth == side && spec.frameHeight == side && spec.frameCount == spec.rows * 4)
            require(spec.atlasPath == "$dir/${prefix}_$name.webp")
            if (!care) require(spec.clip("sleep")?.frames == listOf(10, 7, 11))
            checkSize(assets, spec.atlasPath, side * 4, side * spec.rows)
        }
        checkSize(assets, "$dir/evolution.webp", PORTRAIT, PORTRAIT)
    }

    private fun checkSize(assets: AssetManager, path: String, width: Int, height: Int): Unit {
        val options: BitmapFactory.Options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        assets.open(path).use { BitmapFactory.decodeStream(it, null, options) }
        require(options.outWidth == width && options.outHeight == height)
    }

    override fun portrait(assets: AssetManager, stage: PetStage): Bitmap =
        assets.open("${folder(stage)}/evolution.webp").use { requireNotNull(BitmapFactory.decodeStream(it)) }

    companion object {
        private const val PORTRAIT = 384

        fun forLook(look: PetLook): BloopWardrobe = when (look) {
            PetLook.ILLUSIONIST -> BloopIllusionist
            PetLook.ICE_CREAM -> BloopIceCream
            else -> error("Unknown Bloop look $look")
        }

        fun fromPath(path: String?): BloopWardrobe? = when {
            BloopIllusionist.owns(path) -> BloopIllusionist
            BloopIceCream.owns(path) -> BloopIceCream
            else -> null
        }

        fun active(pet: PetType?): BloopWardrobe? {
            if (pet != PetType.BLOOP) return null
            return when {
                BloopIceCream.previewing -> BloopIceCream
                BloopIllusionist.selected(pet) -> BloopIllusionist
                BloopIceCream.selected(pet) -> BloopIceCream
                else -> null
            }
        }

        fun resolve(assets: AssetManager, pet: PetType?): BloopWardrobe? =
            active(pet)?.takeIf { it.use(assets, pet, requested = true) }
    }
}

internal object BloopIllusionist : BloopWardrobe(PetLook.ILLUSIONIST, "ilusionista")
internal object BloopIceCream : BloopWardrobe(PetLook.ICE_CREAM, "heladero")
