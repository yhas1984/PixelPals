package com.pixelpals.app.core.visuals

import android.content.Context
import android.content.SharedPreferences
import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.feature.care.CarePoseSpec
import com.pixelpals.app.feature.overlay.behavior.PetAtlasSpec
import java.lang.ref.WeakReference
import org.json.JSONObject

/** Full replacements keep the species' clip indices, camera, care contacts and timing. */
internal enum class AtlasOutfit(val pet: PetType, private val key: String, private val frameCount: Int) : LookWardrobe {
    MESSENGER(PetType.ANGEL, "angel_mensajero", 16),
    PIRATE(PetType.DIABLILLO, "diablillo_pirata", 10),
    AVIATOR(PetType.YUKI, "yuki_aviador", 16),
    PRINCESS(PetType.MENTA, "menta_princesa", 16),
    SEAMSTRESS(PetType.TELA, "tela_costurera", 40);

    private val root: String = "looks/$key/"
    @Volatile private var valid: Boolean? = null
    private val sheets: MutableMap<PetStage, WeakReference<Bitmap>> = mutableMapOf()

    override fun equipped(): Boolean = preferences?.getBoolean(key, false) == true

    override fun selected(pet: PetType?): Boolean = this.pet == pet && valid != false && equipped()

    override fun saveSelection(enabled: Boolean) {
        check(checkNotNull(preferences).edit().putBoolean(key, enabled).commit())
    }

    @Synchronized
    override fun retry() {
        valid = null
        sheets.clear()
    }

    fun folder(stage: PetStage): String = root + stage.id

    override fun use(assets: AssetManager, pet: PetType?, requested: Boolean): Boolean {
        if (!requested || pet != this.pet) return false
        return valid ?: synchronized(this) {
            valid ?: runCatching {
                PetStage.entries.forEach { validateStage(assets, it) }
                true
            }.getOrDefault(false).also { valid = it }
        }
    }

    private fun validateStage(assets: AssetManager, stage: PetStage) {
        val dir: String = folder(stage)
        val count: Int = if (this == SEAMSTRESS && stage == PetStage.ADULT) 43 else frameCount
        validateAtlas(assets, dir, "motion", count)
        validateAtlas(assets, dir, "care_v1", 24)
        validateSize(assets, "$dir/portrait.webp", 320, 320)
    }

    private fun validateAtlas(assets: AssetManager, dir: String, name: String, count: Int) {
        val data: JSONObject = assets.open("$dir/$name.json").bufferedReader().use { JSONObject(it.readText()) }
        val spec: PetAtlasSpec = if (name == "motion") PetAtlasSpec.fromJson(data) else CarePoseSpec.parse(data).atlas
        require(spec.petId == pet.name.lowercase() && spec.atlasPath == "$dir/$name.webp")
        require(spec.frameCount == count && spec.frameWidth == spec.frameHeight && spec.frameWidth in 128..224)
        require(spec.columns in 4..8 && spec.rows in 2..6 && count <= spec.columns * spec.rows)
        require(spec.clips.isNotEmpty() && spec.clips.all { clip ->
            clip.frameDurationMs > 0 && clip.frames.isNotEmpty() && clip.frames.all { it in 0 until count }
        })
        validateSize(assets, spec.atlasPath, spec.columns * spec.frameWidth, spec.rows * spec.frameHeight)
    }

    private fun validateSize(assets: AssetManager, path: String, width: Int, height: Int) {
        val opts: BitmapFactory.Options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        assets.open(path).use { BitmapFactory.decodeStream(it, null, opts) }
        require(opts.outWidth == width && opts.outHeight == height)
    }

    // The fitting room, home and overlay can overlap. No host may recycle the shared sheet.
    @Synchronized
    fun motion(assets: AssetManager, stage: PetStage): Bitmap {
        sheets[stage]?.get()?.takeUnless { it.isRecycled }?.let { return it }
        val bitmap: Bitmap = requireNotNull(PetMotionAtlas.decode(assets, folder(stage) + "/motion.webp"))
        check(bitmap.hasAlpha())
        sheets[stage] = WeakReference(bitmap)
        return bitmap
    }

    override fun portrait(assets: AssetManager, stage: PetStage): Bitmap =
        assets.open(folder(stage) + "/portrait.webp").use { requireNotNull(BitmapFactory.decodeStream(it)) }

    companion object {
        @Volatile private var preferences: SharedPreferences? = null

        fun restore(context: Context) {
            preferences = context.getSharedPreferences("pixelpals_wardrobe", Context.MODE_PRIVATE)
        }

        fun forPet(pet: PetType?): AtlasOutfit? = entries.firstOrNull { it.pet == pet }

        fun resolve(assets: AssetManager, pet: PetType?): AtlasOutfit? =
            forPet(pet)?.takeIf { it.use(assets, pet) }

        fun owns(path: String?): Boolean = path != null && entries.any { path.startsWith(it.root) }
    }
}
