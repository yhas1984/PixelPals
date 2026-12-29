package com.pixelpals.app.core.visuals

import android.content.Context
import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import com.pixelpals.app.core.care.scene.CarePoint
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.feature.overlay.behavior.PetAtlasPivot
import com.pixelpals.app.feature.overlay.behavior.PetAtlasSpec
import com.pixelpals.app.feature.overlay.behavior.PetFrameSpec
import org.json.JSONObject
import java.lang.ref.WeakReference
import java.security.MessageDigest

/** The two hosts borrow the same CPU-readable cells for meshes, drawing and alpha masks. */
internal class AstralArt(
    val motion: List<Bitmap>,
    val portrait: Bitmap,
    val orbs: List<LumiOrb?>,
) {
    fun runtimeSpec(base: PetAtlasSpec): PetAtlasSpec = base.copy(
        frameWidth = SIDE, frameHeight = SIDE, pivot = PetAtlasPivot(SIDE / 2, FLOOR),
        frameCount = motion.size, rows = 6,
        renderHints = base.renderHints.copy(recommendedBleedInsetPx = 0),
        frames = base.frames + listOf(PetFrameSpec(40, "fold", null), PetFrameSpec(41, "lower_tail", null),
            PetFrameSpec(42, "turn_out", null)),
        clips = base.clips.map { clip ->
            when (clip.id) {
                "turn" -> clip.copy(frames = listOf(12, 13, 14, 42, 15), frameDurationMs = clip.frameDurationMs * 4 / 5)
                "sleep" -> clip.copy(frames = listOf(32, 40, 33, 41, 34), frameDurationMs = clip.frameDurationMs * 4 / 5)
                else -> clip
            }
        },
    )

    companion object {
        const val SIDE: Int = 192
        const val FLOOR: Int = SIDE * 23 / 24
    }
}

internal data class AstralCare(val sheet: Bitmap, val frames: List<Int>, val side: Int, val mouth: List<CarePoint>, val head: List<CarePoint>)

/** The phase 5 debug switch never grants a purchase or an equipped look. */
internal object LumiAstral {
    private val frames = MotionSheetCache.Cells()
    private const val PREFS = "pixelpals_wardrobe"
    private const val KEY = "lumi_guardian_astral"
    private val selected = MutableStateFlow(false)
    val selection = selected.asStateFlow()
    val previewFrames: List<Int> = listOf(0) + (4..15) + (36..39)
    @Volatile private var unavailable = false
    private var reader: AstralReader? = null
    private val cache = mutableMapOf<PetStage, WeakReference<AstralArt>>()

    fun equipped(pet: PetType?): Boolean = pet == PetType.LUMI && (selected.value || TrialAppearance.wears(pet)) && !unavailable

    fun restore(context: Context) {
        selected.value = context.getSharedPreferences(PREFS, 0).getBoolean(KEY, false)
    }

    @Synchronized
    fun saveSelection(context: Context, active: Boolean) {
        check(!active || !unavailable)
        val prefs = context.getSharedPreferences(PREFS, 0)
        if (!prefs.edit().putBoolean(KEY, active).commit()) {
            prefs.edit().putBoolean(KEY, selected.value).apply()
            error("wardrobe")
        }
        selected.value = active
    }

    @Synchronized
    fun retry() {
        if (!unavailable) return
        reader = null
        cache.clear()
        unavailable = false
    }

    fun prepare(assets: AssetManager): Boolean = read(assets) { true } == true

    fun portrait(assets: AssetManager, stage: PetStage): Bitmap? = read(assets) { pack ->
        cache[stage]?.get()?.portrait ?: pack.portrait(stage)
    }

    fun preview(assets: AssetManager, stage: PetStage): List<Bitmap>? = read(assets) { pack ->
        frames.read(stage, null, { it }) {
            val active = cache[stage]?.get()?.takeUnless { it.motion.any(Bitmap::isRecycled) }
            previewFrames.map { frame -> active?.motion?.get(frame) ?: pack.cell(stage, frame) }
        }
    }

    fun magicOrbs(assets: AssetManager, stage: PetStage): List<LumiOrb>? = read(assets) { pack ->
        (36..39).map { frame -> pack.orb(stage, frame) }
    }

    @Synchronized
    private fun <T> read(assets: AssetManager, block: (AstralReader) -> T): T? {
        if (unavailable) return null
        return try {
            block(reader ?: AstralReader(assets).also { reader = it })
        } catch (failure: Exception) {
            unavailable = true
            Log.w("LumiAstral", "Using base artwork", failure)
            null
        }
    }

    fun load(assets: AssetManager, stage: PetStage, owner: MotionSheetCache.Use? = null): AstralArt? = read(assets) { pack ->
        frames.read(stage, owner, { it.motion }) {
            cache[stage]?.get()?.takeUnless { it.motion.any(Bitmap::isRecycled) } ?: pack.motion(stage).also { cache[stage] = WeakReference(it) }
        }
    }

    fun care(assets: AssetManager, stage: PetStage, row: Int?): AstralCare? =
        read(assets) { it.care(stage, row) }

    internal fun evolution(assets: AssetManager, stage: PetStage): Bitmap? =
        read(assets) { it.evolution(stage) }

    fun evolution(assets: AssetManager): Pair<Bitmap, Bitmap>? =
        read(assets) { it.evolution(PetStage.BABY) to it.evolution(PetStage.ADULT) }
}

private class AstralReader(private val assets: AssetManager) {
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val manifest = JSONObject(String(checked("manifest.json", MANIFEST)))
    private val aliases = manifest.getJSONObject("aliases")
    private val keys = (0..39).map { aliases.optString("M$it", "M$it") } + listOf("S0", "S1", "M13")
    private val careKeys = (0..23).map { "C$it" }

    init {
        // Validate both ages together. A missing texture must not change the look during growth.
        for (stage in PetStage.entries) {
            for (key in keys.distinct() + careKeys + "P0") {
                checked(file(stage, key), entry(stage, key).getString("sha256"))
            }
        }
    }

    private fun age(stage: PetStage) = if (stage == PetStage.BABY) "bebe" else "adulto"
    private fun file(stage: PetStage, key: String) = "${age(stage)}-$key.webp"
    private fun entry(stage: PetStage, key: String) =
        manifest.getJSONObject("stages").getJSONObject(age(stage)).getJSONObject(key)

    private fun checked(file: String, hash: String): ByteArray {
        val data = assets.open(ROOT + file).use { it.readBytes() }
        val digest = MessageDigest.getInstance("SHA-256").digest(data)
        require(digest.joinToString("") { (it.toInt() and 255).toString(16).padStart(2, '0') } == hash)
        return data
    }

    private fun draw(canvas: Canvas, stage: PetStage, key: String, x: Float, y: Float, side: Int) {
        val meta = entry(stage, key)
        val scale = side.toFloat() / meta.getInt("side")
        val left = x + meta.getInt("x") * scale
        val top = y + meta.getInt("y") * scale
        val image = assets.open(ROOT + file(stage, key)).use { requireNotNull(BitmapFactory.decodeStream(it)) }
        try {
            require(image.width == meta.getInt("w") && image.height == meta.getInt("h"))
            val dst = RectF(left, top, left + image.width * scale, top + image.height * scale)
            require(RectF(x, y, x + side, y + side).contains(dst))
            canvas.drawBitmap(image, null, dst, paint)
        } finally {
            image.recycle()
        }
    }

    private fun square(side: Int) = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)

    // Share by texture key so M12/M15, M13/turn-out and M34/M35 never duplicate pixels.
    // All reads are serialized by LumiAstral. Only views keep strong references to pixels.
    private val cells = mutableMapOf<String, WeakReference<Bitmap>>()

    private fun image(stage: PetStage, key: String, side: Int): Bitmap {
        val path = file(stage, key)
        cells[path]?.get()?.takeUnless(Bitmap::isRecycled)?.let { return it }
        return square(side).also {
            draw(Canvas(it), stage, key, 0f, 0f, side)
            cells[path] = WeakReference(it)
        }
    }

    fun portrait(stage: PetStage): Bitmap = image(stage, "P0", 128)

    fun cell(stage: PetStage, frame: Int): Bitmap = image(stage, keys[frame], AstralArt.SIDE)

    fun orb(stage: PetStage, frame: Int): LumiOrb {
        val point = entry(stage, keys[frame]).getJSONArray("orb")
        return LumiOrb(point.getDouble(0).toFloat(), point.getDouble(1).toFloat())
    }

    fun motion(stage: PetStage): AstralArt {
        val poses = keys.indices.map { cell(stage, it) }
        val orbs = keys.indices.map { if (it == 14) null else orb(stage, it) }
        return AstralArt(poses, portrait(stage), orbs)
    }

    fun care(stage: PetStage, row: Int?): AstralCare {
        // STARLIGHT wakes via C10 and C1. Pack only these two extra poses with the four rest poses.
        val frames = when (row) {
            null -> (0..23).toList()
            4 -> listOf(16, 17, 18, 19, 10, 1)
            else -> List(4) { row * 4 + it }
        }
        val columns = if (row == 4) 3 else 4
        val sheet = Bitmap.createBitmap(columns * CARE, frames.size / columns * CARE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        frames.forEachIndexed { index, frame ->
            draw(canvas, stage, "C$frame", (index % columns * CARE).toFloat(), (index / columns * CARE).toFloat(), CARE)
        }
        fun points(field: String) = careKeys.map { key ->
            val point = entry(stage, key).getJSONArray(field)
            CarePoint(point.getDouble(0).toFloat(), point.getDouble(1).toFloat())
        }
        return AstralCare(sheet, frames, CARE, points("mouth"), points("head"))
    }

    // Private cutscene copies. Keep the floor fixed and give the cub more camera space.
    fun evolution(stage: PetStage): Bitmap {
        val side = if (stage == PetStage.BABY) 500 else 384
        return square(side).also { draw(Canvas(it), stage, "M0", (side - 384) / 2f, side - 368f, 384) }
    }

    private companion object {
        const val ROOT = "looks/lumi_guardian_astral/"
        const val MANIFEST = "82bbf1730d25a0d72becab00db4df232629a7ea1d25b74fb7ebb3d0085f2e8c5"
        const val CARE = 192
    }
}
