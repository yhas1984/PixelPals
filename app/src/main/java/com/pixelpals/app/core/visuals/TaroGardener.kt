package com.pixelpals.app.core.visuals

import android.content.Context
import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.Log
import com.pixelpals.app.core.care.scene.CarePoint
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.feature.care.CarePoseAnchors
import com.pixelpals.app.feature.overlay.behavior.PetAtlasPivot
import com.pixelpals.app.feature.overlay.behavior.PetAtlasSpec
import java.lang.ref.WeakReference
import java.security.MessageDigest
import org.json.JSONObject

internal class GardenerArt(
    val look: PetLook,
    val puff: CarePoint,
    val motion: List<Bitmap>,
    val portrait: Bitmap,
) {
    fun runtimeSpec(base: PetAtlasSpec): PetAtlasSpec = base.copy(
        frameWidth = SIDE, frameHeight = SIDE, pivot = PetAtlasPivot(SIDE / 2, FLOOR),
        renderHints = base.renderHints.copy(recommendedBleedInsetPx = 0),
    )

    companion object {
        const val SIDE = 192
        const val FLOOR = 184
    }
}

internal data class GardenerCare(val sheet: Bitmap, val frames: List<Int>, val anchors: List<CarePoseAnchors>)

internal object TaroGardener : TaroSheets(PetLook.GARDENER, "8295daca3ab378a7ad9409b7edb3e130fa8b5dc578e67406270a4a2e0014c8a3")
internal object TaroCartographer : TaroSheets(PetLook.CARTOGRAPHER, "d95a8d70a8bacdd902776e54ba59f87479f5d4590220adb2fe747c6873a77a33")

/** Each garment owns its reader and weak references. Previews never change the selected garment. */
internal sealed class TaroSheets(private val look: PetLook, private val manifest: String) {
    companion object {
        fun forLook(look: PetLook): TaroSheets = when (look) {
            PetLook.GARDENER -> TaroGardener
            PetLook.CARTOGRAPHER -> TaroCartographer
            else -> error("Expected a Taro outfit")
        }

        fun active(pet: PetType?): TaroSheets? = when {
            pet != PetType.TARO -> null
            TaroCartographer.equipped(pet) -> TaroCartographer
            TaroGardener.equipped(pet) -> TaroGardener
            else -> null
        }
    }

    private val frames = MotionSheetCache.Cells()
    val previewFrames = listOf(0) + (4..13) + (16..24) + (36..39)
    @Volatile private var unavailable = false
    private var reader: GardenerReader? = null
    private val cache = mutableMapOf<PetStage, WeakReference<GardenerArt>>()

    private val homeCache = mutableMapOf<PetStage, WeakReference<List<Bitmap>>>()

    fun equipped(pet: PetType?): Boolean = pet == PetType.TARO && !unavailable &&
        TrialAppearance.visible(look, look.saved())

    fun saveSelection(context: Context, enabled: Boolean) {
        check(!enabled || !unavailable)
        TaroWardrobe.save(context, look, enabled)
    }

    @Synchronized
    fun retry() {
        if (!unavailable) return
        reader = null
        cache.clear()
        homeCache.clear()
        unavailable = false
    }

    fun prepare(assets: AssetManager): Boolean = read(assets) { true } == true

    fun portrait(assets: AssetManager, stage: PetStage): Bitmap? =
        read(assets) { it.image(stage, "P0", 128) }

    fun preview(assets: AssetManager, stage: PetStage): List<Bitmap>? = read(assets) { pack ->
        frames.read(stage, null, { it }) {
            previewFrames.map { pack.image(stage, "M$it") } + pack.turns(stage)
        }
    }

    fun load(assets: AssetManager, stage: PetStage, owner: MotionSheetCache.Use? = null): GardenerArt? = read(assets) { pack ->
        frames.read(stage, owner, { it.motion }) {
            cache[stage]?.get()?.takeUnless { it.motion.any(Bitmap::isRecycled) } ?: pack.motion(stage).also { cache[stage] = WeakReference(it) }
        }
    }

    fun home(assets: AssetManager, stage: PetStage, owner: MotionSheetCache.Use? = null): List<Bitmap>? = read(assets) { pack ->
        frames.read(stage, owner, { it }) {
            homeCache[stage]?.get()?.takeUnless { it.any(Bitmap::isRecycled) } ?: pack.turns(stage).also { homeCache[stage] = WeakReference(it) }
        }
    }

    fun care(assets: AssetManager, stage: PetStage, action: CareSceneAction?, anchors: List<CarePoseAnchors>): GardenerCare? =
        read(assets) { it.care(stage, action, anchors) }

    internal fun evolution(assets: AssetManager, stage: PetStage): Bitmap? =
        read(assets) { it.evolution(stage) }

    fun evolution(assets: AssetManager): Pair<Bitmap, Bitmap>? =
        read(assets) { it.evolution(PetStage.BABY) to it.evolution(PetStage.ADULT) }

    @Synchronized
    private fun <T> read(assets: AssetManager, block: (GardenerReader) -> T): T? {
        if (unavailable) return null
        return try {
            block(reader ?: GardenerReader(assets, look, manifest).also { reader = it })
        } catch (failure: Exception) {
            unavailable = true
            Log.w("TaroGardener", "Using base artwork", failure)
            null
        }
    }
}

private class GardenerReader(private val assets: AssetManager, private val look: PetLook, digest: String) {
    private val name = look.product.removePrefix("look_")
    private val root = "looks/$name/"
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val manifest = JSONObject(String(checked("manifest.json", digest)))
    private val keys = (0..39).map { "M$it" }
    private val careKeys = (0..23).map { "C$it" }

    init {
        require(manifest.getInt("version") == 1 && manifest.getString("look") == name)
        for (stage in PetStage.entries) {
            for (key in manifest.getJSONObject("stages").getJSONObject(age(stage)).keys()) {
                checked(file(stage, key), entry(stage, key).getString("sha256"))
            }
        }
    }

    private fun age(stage: PetStage) = if (stage == PetStage.BABY) "bebe" else "adulto"
    private fun file(stage: PetStage, key: String) = "${age(stage)}-$key.webp"
    private fun entry(stage: PetStage, key: String) =
        manifest.getJSONObject("stages").getJSONObject(age(stage)).getJSONObject(key)

    private fun checked(file: String, hash: String): ByteArray {
        val data = assets.open(root + file).use { it.readBytes() }
        val digest = MessageDigest.getInstance("SHA-256").digest(data)
        require(digest.joinToString("") { (it.toInt() and 255).toString(16).padStart(2, '0') } == hash)
        return data
    }

    private fun draw(canvas: Canvas, stage: PetStage, key: String, x: Float, y: Float, side: Int) {
        val meta = entry(stage, key)
        val scale = side.toFloat() / meta.getInt("side")
        val left = x + meta.getInt("x") * scale
        val top = y + meta.getInt("y") * scale
        val image = assets.open(root + file(stage, key)).use { requireNotNull(BitmapFactory.decodeStream(it)) }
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

    // The fitting room can outlive a change of look. Share pixels without pinning a full age.
    private val cells = mutableMapOf<String, WeakReference<Bitmap>>()

    fun image(stage: PetStage, key: String, side: Int = GardenerArt.SIDE): Bitmap {
        val path = file(stage, key)
        cells[path]?.get()?.takeUnless(Bitmap::isRecycled)?.let { return it }
        return square(side).also {
            draw(Canvas(it), stage, key, 0f, 0f, side)
            cells[path] = WeakReference(it)
        }
    }

    fun turns(stage: PetStage): List<Bitmap> = listOf(image(stage, "G2"), image(stage, "G4"))

    fun motion(stage: PetStage): GardenerArt {
        val poses = keys.map { key ->
            val alias = manifest.getJSONObject("aliases").optJSONArray(key)
            val source = alias?.getString(0) ?: key
            val bitmap = image(stage, source)
            // Desktop masks must match the reflected pixels. M30/M31 reuse M2/M3 unchanged.
            if (alias?.getBoolean(1) != true) bitmap else square(bitmap.width).also {
                val canvas = Canvas(it)
                canvas.scale(-1f, 1f, bitmap.width / 2f, 0f)
                canvas.drawBitmap(bitmap, 0f, 0f, null)
            }
        }
        val puff = when {
            look == PetLook.CARTOGRAPHER -> entry(stage, "M16").getJSONArray("puff").let {
                CarePoint(it.getDouble(0).toFloat(), it.getDouble(1).toFloat())
            }
            stage == PetStage.BABY -> CarePoint(.825f, .612f)
            else -> CarePoint(.904f, .596f)
        }
        return GardenerArt(look, puff, poses, image(stage, "P0", 128))
    }

    fun care(stage: PetStage, action: CareSceneAction?, base: List<CarePoseAnchors>): GardenerCare {
        val frames = when (action) {
            null -> careKeys.indices.toList()
            CareSceneAction.REST -> listOf(16, 17, 18, 19, 12)
            else -> {
                val clip = manifest.getJSONObject("clips").getJSONArray(action.name.lowercase())
                List(clip.length()) { clip.getJSONArray(it).getString(0).drop(1).toInt() }.distinct()
            }
        }
        val side = GardenerArt.SIDE
        val columns = if (frames.size == 5) 5 else 4
        val sheet = Bitmap.createBitmap(columns * side, frames.size / columns * side, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        frames.forEachIndexed { index, frame ->
            draw(canvas, stage, "C$frame", (index % columns * side).toFloat(), (index / columns * side).toFloat(), side)
        }
        val anchors = base.mapIndexed { index, old ->
            val meta = entry(stage, "C$index")
            fun point(field: String, fallback: CarePoint): CarePoint {
                val value = meta.optJSONArray(field) ?: return fallback
                return CarePoint(value.getDouble(0).toFloat(), value.getDouble(1).toFloat())
            }
            old.copy(mouth = point("mouth", old.mouth), head = point("paw", old.head),
                body = point("shell", old.body), ground = CarePoint(.5f, meta.getDouble("pivot").toFloat()))
        }
        return GardenerCare(sheet, frames, anchors)
    }

    fun evolution(stage: PetStage): Bitmap {
        val side = if (stage == PetStage.BABY) 519 else 384
        return square(side).also { draw(Canvas(it), stage, "M0", (side - 384) / 2f, side - 384f, 384) }
    }
}
