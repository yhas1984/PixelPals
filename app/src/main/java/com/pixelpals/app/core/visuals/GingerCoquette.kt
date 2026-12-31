package com.pixelpals.app.core.visuals

import android.content.Context
import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.Log
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.feature.overlay.behavior.PetAtlasPivot
import com.pixelpals.app.feature.overlay.behavior.PetAtlasSpec
import org.json.JSONObject
import java.lang.ref.WeakReference
import java.security.MessageDigest

/** The same immutable textures back both views. Never recycle them from a consumer. */
internal class CoquetteArt(
    val look: PetLook,
    val motion: List<Bitmap>,
    val face: List<Bitmap>,
    val portrait: Bitmap,
) {
    fun createIdle(stage: PetStage): GingerIdle = GingerIdle.dressed(stage, face)

    // Keep the 368/384 ground contact when decoding at half the design resolution.
    fun runtimeSpec(base: PetAtlasSpec): PetAtlasSpec = base.copy(
        frameWidth = SIDE, frameHeight = SIDE, pivot = PetAtlasPivot(SIDE / 2, FLOOR),
        frameCount = motion.size, columns = 4, rows = 6, renderHints = base.renderHints.copy(recommendedBleedInsetPx = 0),
    )

    companion object {
        const val SIDE: Int = 192
        const val FLOOR: Int = SIDE * 23 / 24
    }
}

internal object GingerCoquette : GingerSheets(PetLook.COQUETTE, "16f332873a2bb432614518c95b787727e91e83079c8b81f05ff9091e0cba705b")
internal object GingerPainter : GingerSheets(PetLook.PAINTER, "a9d19af82db5130be188d023547a3910bd9cfbf353218b3a82ae57ba60e4ae35")

/** Each garment owns its reader and weak references. Previews never change the selected garment. */
internal sealed class GingerSheets(private val look: PetLook, private val manifest: String) {
    companion object {
        fun forLook(look: PetLook): GingerSheets = when (look) {
            PetLook.COQUETTE -> GingerCoquette
            PetLook.PAINTER -> GingerPainter
            else -> error("Expected a Ginger outfit")
        }

        fun active(pet: PetType?): GingerSheets? = when {
            pet != PetType.GINGER -> null
            GingerPainter.equipped(pet) -> GingerPainter
            GingerCoquette.equipped(pet) -> GingerCoquette
            else -> null
        }
    }

    private val frames = MotionSheetCache.Cells()
    @Volatile private var unavailable = false
    private var reader: CoquetteReader? = null
    private val cache: MutableMap<PetStage, WeakReference<CoquetteArt>> = mutableMapOf()

    fun equipped(pet: PetType?): Boolean = pet == PetType.GINGER && !unavailable &&
        TrialAppearance.visible(look, look.saved())

    fun saveSelection(context: Context, enabled: Boolean) {
        check(!enabled || !unavailable)
        GingerWardrobe.save(context, look, enabled)
    }

    @Synchronized
    fun retry() {
        if (unavailable) {
            reader = null
            cache.clear()
            unavailable = false
        }
    }

    fun prepare(assets: AssetManager): Boolean = read(assets) { true } == true

    // The fitting room needs only sitting, four steps and three turn poses.
    val previewFrames = listOf(0, 4, 5, 6, 7, 18, 22, 23)
    fun previewIndex(frame: Int): Int = previewFrames.indexOf(frame).also { require(it >= 0) }

    fun preview(assets: AssetManager, stage: PetStage): List<Bitmap>? = read(assets) { pack ->
        frames.read(stage, null, { it }) {
            val active = cache[stage]?.get()?.takeUnless { it.motion.any(Bitmap::isRecycled) }
            previewFrames.map { frame -> active?.motion?.get(frame) ?: pack.motionCell(stage, frame) }
        }
    }

    fun portrait(assets: AssetManager, stage: PetStage): Bitmap? = read(assets) {
        cache[stage]?.get()?.portrait ?: it.portrait(stage)
    }

    @Synchronized
    private fun <T> read(assets: AssetManager, block: (CoquetteReader) -> T): T? {
        if (unavailable) return null
        return try {
            val pack: CoquetteReader = reader ?: CoquetteReader(assets, look, manifest).also { reader = it }
            block(pack)
        } catch (failure: Exception) {
            unavailable = true
            Log.w("GingerCoquette", "Look unavailable, using base art", failure)
            null
        }
    }

    /** IO only. Both surfaces use CPU-readable cells for the body mesh and alpha hit test. */
    fun load(assets: AssetManager, stage: PetStage, owner: MotionSheetCache.Use? = null): CoquetteArt? = read(assets) { pack ->
        frames.read(stage, owner, { it.motion + it.face }) {
            cache[stage]?.get()?.takeUnless { it.motion.any(Bitmap::isRecycled) } ?: pack.loadMotion(stage).also { cache[stage] = WeakReference(it) }
        }
    }

    fun care(assets: AssetManager, stage: PetStage, row: Int?): Bitmap? =
        read(assets) { it.loadCare(stage, row) }

    internal fun evolution(assets: AssetManager, stage: PetStage): Bitmap? =
        read(assets) { it.evolution(stage) }

    fun evolution(assets: AssetManager): Pair<Bitmap, Bitmap>? = read(assets) { pack ->
        pack.evolution(PetStage.BABY) to pack.evolution(PetStage.ADULT)
    }
}

private class CoquetteReader(private val assets: AssetManager, private val look: PetLook, manifest: String) {
    private val root = "looks/" + look.product.removePrefix("look_") + "/"
    private val stages: JSONObject = JSONObject(String(checked("manifest.json", manifest))).also {
        require(it.getInt("version") == 1 && "look_" + it.getString("look") == look.product)
    }.getJSONObject("stages")
    private val paint: Paint = Paint(Paint.FILTER_BITMAP_FLAG)

    init {
        // Check the entire bundle before exposing a stage. A missing care or turn pose rejects it.
        for (stage in PetStage.entries) {
            val age: String = name(stage)
            val poses: JSONObject = stages.getJSONObject(age)
            val movement: List<String> = if (stage == PetStage.BABY)
                (0..18).map { "M$it" } + listOf("T22", "T23") else (0..23).map { "M$it" }
            for (key in movement + (0..23).map { "C$it" } + "P0") {
                checked("$age-$key.webp", poses.getJSONObject(key).getString("sha256"))
            }
        }
    }

    private fun name(stage: PetStage): String = if (stage == PetStage.BABY) "bebe" else "adulta"

    private fun checked(file: String, hash: String): ByteArray {
        val data: ByteArray = assets.open(root + file).use { it.readBytes() }
        val digest: ByteArray = MessageDigest.getInstance("SHA-256").digest(data)
        require(digest.joinToString("") { (it.toInt() and 255).toString(16).padStart(2, '0') } == hash)
        return data
    }

    private fun draw(canvas: Canvas, stage: PetStage, key: String, box: RectF): Unit {
        val age: String = name(stage)
        val entry: JSONObject = stages.getJSONObject(age).getJSONObject(key)
        val image: Bitmap = assets.open("$root$age-$key.webp").use { requireNotNull(BitmapFactory.decodeStream(it)) }
        try {
            require(image.width == entry.getInt("w") && image.height == entry.getInt("h"))
            val scale: Float = box.width() / if (key.startsWith("C")) 256f else 384f
            val left: Float = box.left + entry.getInt("x") * scale
            val top: Float = box.top + entry.getInt("y") * scale
            val dest: RectF = RectF(left, top, left + image.width * scale, top + image.height * scale)
            require(box.contains(dest))
            canvas.drawBitmap(image, null, dest, paint)
        } finally {
            image.recycle()
        }
    }

    private fun cell(stage: PetStage, key: String, side: Int): Bitmap {
        val image: Bitmap = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
        draw(Canvas(image), stage, key, RectF(0f, 0f, side.toFloat(), side.toFloat()))
        return image
    }

    fun portrait(stage: PetStage): Bitmap = assets.open("$root${name(stage)}-P0.webp").use {
        requireNotNull(BitmapFactory.decodeStream(it))
    }

    // The fitting room can open before the overlay. Share its cells in that direction too.
    // Access is serialized by GingerSheets.read. Closing the last view releases the pixels.
    private val previews = mutableMapOf<Pair<PetStage, Int>, WeakReference<Bitmap>>()

    fun motionCell(stage: PetStage, frame: Int): Bitmap {
        val key = stage to frame
        previews[key]?.get()?.takeUnless(Bitmap::isRecycled)?.let { return it }
        val bank = if (stage == PetStage.BABY && frame in 22..23) "T" else "M"
        return cell(stage, "$bank$frame", CoquetteArt.SIDE).also {
            if (frame in GingerCoquette.previewFrames) previews[key] = WeakReference(it)
        }
    }

    fun loadMotion(stage: PetStage): CoquetteArt {
        val baby: Boolean = stage == PetStage.BABY
        val poses = ArrayList<Bitmap>(24)
        for (frame in 0..23) {
            // The kitten uses poses 2/3 for sleep. Leave indices 22/23 aligned for the turn.
            poses.add(if (baby && frame in 19..21) poses[2] else motionCell(stage, frame))
        }
        val face: List<Bitmap> = listOf(16, if (baby) 21 else 22, if (baby) 13 else 9)
            .map { cell(stage, "C$it", 256) }
        return CoquetteArt(look, poses, face, portrait(stage))
    }

    fun loadCare(stage: PetStage, row: Int?): Bitmap {
        val side: Int = CARE_SIDE
        // The panel supports all six actions. On desktop keep the requested row and
        // the upright recovery C12 if it is needed after a nap.
        val rows: List<Int> = when (row) {
            null -> (0..5).toList()
            4 -> listOf(3, 4)
            else -> listOf(row)
        }
        val sheet: Bitmap = Bitmap.createBitmap(side * 4, side * rows.size, Bitmap.Config.ARGB_8888)
        val canvas: Canvas = Canvas(sheet)
        for ((y, source) in rows.withIndex()) for (x in 0..3) {
            val dst: RectF = RectF(0f, 0f, side.toFloat(), side.toFloat())
            dst.offset((x * side).toFloat(), (y * side).toFloat())
            draw(canvas, stage, "C${source * 4 + x}", dst)
        }
        return sheet
    }

    // Private cutscene copies. Feet at the bottom, adult camera zooms another 1.12x.
    fun evolution(stage: PetStage): Bitmap {
        val side: Int = if (stage == PetStage.BABY) 500 else 384
        val image: Bitmap = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
        val x: Float = (side - 384) / 2f
        draw(Canvas(image), stage, "M18", RectF(x, side - 368f, x + 384f, side + 16f))
        return image
    }

    private companion object {
        const val CARE_SIDE: Int = 192
    }
}
