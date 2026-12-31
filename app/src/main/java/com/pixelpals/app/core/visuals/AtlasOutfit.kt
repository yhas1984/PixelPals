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
import org.json.JSONObject

/** Full replacements keep the species' clip indices, camera, care contacts and timing. */
internal enum class AtlasOutfit(val layout: Layout, private val key: String) : LookWardrobe {
    MESSENGER(Layout.ANGEL, "angel_mensajero"),
    PIRATE(Layout.DIABLILLO, "diablillo_pirata"),
    AVIATOR(Layout.YUKI, "yuki_aviador"),
    PRINCESS(Layout.MENTA, "menta_princesa"),
    SEAMSTRESS(Layout.TELA, "tela_costurera"),
    CONDUCTOR(Layout.ANGEL, "angel_director"),
    ROCKSTAR(Layout.DIABLILLO, "diablillo_rock"),
    MOUNTAIN_GUIDE(Layout.YUKI, "yuki_guia"),
    SILK_DANCER(Layout.MENTA, "menta_bailarina"),
    CLOCKMAKER(Layout.TELA, "tela_relojera");

    /** Frame order and camera belong to the species. The product owns its own files and cache. */
    enum class Layout(val pet: PetType, val frames: Int) {
        ANGEL(PetType.ANGEL, 16), DIABLILLO(PetType.DIABLILLO, 10), YUKI(PetType.YUKI, 16),
        MENTA(PetType.MENTA, 16), TELA(PetType.TELA, 40)
    }

    val pet get() = layout.pet

    private val look by lazy { PetLook.valueOf(name).also { check(it.pet == pet && it.product == "look_$key") } }
    private val root: String = "looks/$key/"
    @Volatile private var valid: Boolean? = null
    private val sheets = MotionSheetCache()

    override fun equipped(): Boolean = preferences?.let { PetLook.storage.read(it, pet) == look } == true

    override fun selected(pet: PetType?): Boolean = this.pet == pet && valid != false && TrialAppearance.visible(look, equipped())

    override fun saveSelection(enabled: Boolean) {
        PetLook.storage.save(checkNotNull(preferences), look, enabled)
    }

    @Synchronized
    override fun retry() {
        valid = null
        sheets.clear()
    }

    fun containsAsset(path: String): Boolean = path.startsWith(root)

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
        val count: Int = if (layout == Layout.TELA && stage == PetStage.ADULT) 43 else layout.frames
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

    fun motion(assets: AssetManager, stage: PetStage, owner: MotionSheetCache.Use? = null): Bitmap {
        val path = folder(stage) + "/motion.webp"
        return sheets.obtain(path, owner) {
            requireNotNull(PetMotionAtlas.decode(assets, path)).also { check(it.hasAlpha()) }
        }
    }

    override fun portrait(assets: AssetManager, stage: PetStage): Bitmap =
        assets.open(folder(stage) + "/portrait.webp").use { requireNotNull(BitmapFactory.decodeStream(it)) }

    companion object {
        @Volatile private var preferences: SharedPreferences? = null

        fun restore(context: Context) {
            preferences = WardrobeStorage.preferences(context)
        }

        fun forLook(look: PetLook): AtlasOutfit? = entries.firstOrNull { it.name == look.name }

        fun active(pet: PetType?): AtlasOutfit? = entries.firstOrNull { it.selected(pet) }

        fun resolve(assets: AssetManager, pet: PetType?): AtlasOutfit? =
            active(pet)?.takeIf { it.use(assets, pet, requested = true) }

        fun owns(path: String?): Boolean = path != null && entries.any { it.containsAsset(path) }
    }
}
