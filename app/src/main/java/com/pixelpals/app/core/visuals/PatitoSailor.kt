package com.pixelpals.app.core.visuals

import android.content.Context
import android.content.SharedPreferences
import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.pixelpals.app.BuildConfig
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.feature.overlay.behavior.PetAtlasSpec
import com.pixelpals.app.feature.care.CarePoseSpec
import org.json.JSONObject

/** A single wardrobe choice covers both ages. Debug fitting never grants ownership. */
internal sealed class PatitoSheets(val look: PetLook, private val prefix: String) : LookWardrobe {
    private val root = "looks/" + look.product.removePrefix("look_") + "/"
    @Volatile private var previewEnabled: Boolean = false
    @Volatile private var wardrobe: SharedPreferences? = null
    @Volatile private var available: Boolean? = null
    private val shared = MotionSheetCache()

    fun restore(context: Context) {
        wardrobe = WardrobeStorage.preferences(context)
    }

    override fun selected(pet: PetType?): Boolean {
        if (pet != PetType.PATITO) return false
        return (BuildConfig.DEBUG && previewEnabled) || TrialAppearance.visible(look, equipped())
    }

    override fun equipped(): Boolean = wardrobe?.let { PetLook.storage.read(it, PetType.PATITO) == look } == true

    /** Instrumentation only. The store compares sheets without changing this flag. */
    fun preview(enabled: Boolean) {
        check(BuildConfig.DEBUG)
        previewEnabled = enabled
    }

    override fun saveSelection(enabled: Boolean) {
        PetLook.storage.save(checkNotNull(wardrobe), look, enabled)
        previewEnabled = false
    }

    @Synchronized
    override fun retry() {
        available = null
    }

    fun folder(stage: PetStage): String = root + stage.id
    fun motionPath(stage: PetStage): String = folder(stage) + "/" + prefix + "_patito_motion_v2.webp"
    fun owns(path: String?): Boolean = path?.startsWith(root) == true

    /** Called only by IO loaders. An incomplete pair must fall back together. */
    override fun use(assets: AssetManager, pet: PetType?, requested: Boolean): Boolean {
        if (pet != PetType.PATITO || !requested) return false
        return available ?: synchronized(this) {
            available ?: runCatching {
                PetStage.entries.forEach { validate(assets, it) }
                true
            }.getOrDefault(false).also { available = it }
        }
    }

    private fun validate(assets: AssetManager, stage: PetStage) {
        val dir: String = folder(stage)
        val side: Int = if (stage == PetStage.BABY) 192 else 224
        for (bank in listOf("patito_motion_v2", "care_v1")) {
            val json = assets.open("$dir/$bank.json").bufferedReader().use { JSONObject(it.readText()) }
            val care: Boolean = bank == "care_v1"
            val spec: PetAtlasSpec = if (care) CarePoseSpec.parse(json).atlas else PetAtlasSpec.fromJson(json)
            require(spec.petId == "patito" && spec.columns == 4 && spec.rows == if (care) 6 else 4)
            require(spec.frameWidth == side && spec.frameHeight == side && spec.frameCount == spec.rows * 4)
            require(spec.atlasPath == "$dir/${prefix}_$bank.webp")
            checkSize(assets, spec.atlasPath, side * 4, side * spec.rows)
        }
        checkSize(assets, "$dir/evolution.webp", 384, 384)
    }

    private fun checkSize(assets: AssetManager, path: String, width: Int, height: Int) {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        assets.open(path).use { BitmapFactory.decodeStream(it, null, options) }
        require(options.outWidth == width && options.outHeight == height)
    }

    fun motion(assets: AssetManager, path: String, owner: MotionSheetCache.Use? = null): Bitmap {
        require(owns(path))
        return shared.obtain(path, if (BuildConfig.DEBUG && previewEnabled) null else owner) {
            requireNotNull(PetMotionAtlas.decode(assets, path))
        }
    }

    override fun portrait(assets: AssetManager, stage: PetStage): Bitmap =
        assets.open("${folder(stage)}/evolution.webp").use { requireNotNull(BitmapFactory.decodeStream(it)) }

    companion object {
        fun forLook(look: PetLook): PatitoSheets = when (look) {
            PetLook.SAILOR -> PatitoSailor
            PetLook.RAINCOAT -> PatitoRain
            else -> error("Unknown Patito look $look")
        }

        fun active(pet: PetType?): PatitoSheets? {
            if (pet != PetType.PATITO) return null
            return when {
                BuildConfig.DEBUG && forLook(PetLook.RAINCOAT).previewEnabled -> PatitoRain
                PatitoSailor.selected(pet) -> PatitoSailor
                PatitoRain.selected(pet) -> PatitoRain
                else -> null
            }
        }

        fun resolve(assets: AssetManager, pet: PetType?): PatitoSheets? =
            active(pet)?.takeIf { it.use(assets, pet, requested = true) }
    }
}

internal object PatitoSailor : PatitoSheets(PetLook.SAILOR, "marinero")

internal object PatitoRain : PatitoSheets(PetLook.RAINCOAT, "lluvia") {
    // Measured on the encoded M0–M3 cells. Home and the fitting room use the same wave.
    private val small = floatArrayOf(.80990f, .80469f, .80469f, .76823f)
    private val large = floatArrayOf(.82366f, .81920f, .80134f, .80580f)
    fun waterline(baby: Boolean, frame: Int): Float = (if (baby) small else large)[frame]
}
