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
import java.lang.ref.WeakReference
import org.json.JSONObject

/** A single wardrobe choice covers both ages. Debug fitting never grants ownership. */
internal object PatitoSailor : LookWardrobe {
    private const val KEY = "patito_marinero"
    private const val ROOT = "looks/$KEY/"
    @Volatile private var previewEnabled: Boolean = false
    @Volatile private var wardrobe: SharedPreferences? = null
    @Volatile private var available: Boolean? = null
    private val shared = mutableMapOf<String, WeakReference<Bitmap>>()

    fun restore(context: Context) {
        wardrobe = context.getSharedPreferences("pixelpals_wardrobe", Context.MODE_PRIVATE)
    }

    override fun selected(pet: PetType?): Boolean {
        if (pet != PetType.PATITO) return false
        return (BuildConfig.DEBUG && previewEnabled) || equipped()
    }

    override fun equipped(): Boolean = wardrobe?.getBoolean(KEY, false) == true

    /** Instrumentation only. The store compares sheets without changing this flag. */
    fun preview(enabled: Boolean) {
        check(BuildConfig.DEBUG)
        previewEnabled = enabled
    }

    override fun saveSelection(enabled: Boolean) {
        check(checkNotNull(wardrobe).edit().putBoolean(KEY, enabled).commit())
        previewEnabled = false
    }

    @Synchronized
    override fun retry() {
        available = null
    }

    fun folder(stage: PetStage): String = ROOT + stage.id
    fun owns(path: String?): Boolean = path?.startsWith(ROOT) == true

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
            require(spec.atlasPath == "$dir/marinero_$bank.webp")
            checkSize(assets, spec.atlasPath, side * 4, side * spec.rows)
        }
        checkSize(assets, "$dir/evolution.webp", 384, 384)
    }

    private fun checkSize(assets: AssetManager, path: String, width: Int, height: Int) {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        assets.open(path).use { BitmapFactory.decodeStream(it, null, options) }
        require(options.outWidth == width && options.outHeight == height)
    }

    /** Home, scheduled sleep and the desktop can draw the same immutable motion sheet. */
    @Synchronized
    fun motion(assets: AssetManager, path: String): Bitmap {
        require(owns(path))
        shared[path]?.get()?.takeUnless { it.isRecycled }?.let { return it }
        val bitmap: Bitmap = requireNotNull(PetMotionAtlas.decode(assets, path))
        shared[path] = WeakReference(bitmap)
        return bitmap
    }

    override fun portrait(assets: AssetManager, stage: PetStage): Bitmap =
        assets.open("${folder(stage)}/evolution.webp").use { requireNotNull(BitmapFactory.decodeStream(it)) }
}
