package com.pixelpals.app.core.visuals

import android.content.Context
import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Rect
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import org.json.JSONArray
import org.json.JSONObject
import java.lang.ref.WeakReference
import java.security.MessageDigest

/** Immutable by convention. Consumers drop references, never recycle shared sheets. */
internal class ExplorerArt(val motion: List<Bitmap>, val rest: Bitmap, val portrait: Bitmap)

/** The fitting room uses explicit artwork and never writes an equipped selection. */
internal object CorgiExplorer {
    private val frames = MotionSheetCache.Cells()
    const val PRODUCT = "look_corgi_explorer"
    const val PRICE = 200
    private const val PREFS = "pixelpals_wardrobe"
    private const val KEY: String = "corgi_explorer"
    private val selected = MutableStateFlow(false)
    val selection = selected.asStateFlow()
    @Volatile private var unavailable: Boolean = false
    private var pack: ExplorerPack? = null
    private val stages: MutableMap<PetStage, WeakReference<ExplorerArt>> = mutableMapOf()

    fun restore(context: Context) {
        selected.value = context.getSharedPreferences(PREFS, 0).getBoolean(KEY, false)
    }

    fun equipped(pet: PetType?): Boolean = pet == PetType.CORGI && (selected.value || TrialAppearance.wears(pet)) && !unavailable

    /** Called on IO only after checking ownership in the repository. */
    @Synchronized
    fun saveSelection(context: Context, enabled: Boolean) {
        check(!enabled || !unavailable)
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val previous = selected.value
        if (!prefs.edit().putBoolean(KEY, enabled).commit()) {
            prefs.edit().putBoolean(KEY, previous).apply()
            error("wardrobe")
        }
        selected.value = enabled
    }

    @Synchronized
    fun retry() {
        if (unavailable) {
            pack = null
            unavailable = false
        }
    }

    // Home only needs the four sleep/wake poses, never a permanent full care bank.
    fun load(assets: AssetManager, stage: PetStage, owner: MotionSheetCache.Use? = null): ExplorerArt? =
        frames.read(stage, owner, { art -> if (art == null) emptyList() else art.motion + art.rest }) {
            read(assets, stage) { reader, cached ->
                cached ?: reader.load(stage).also { stages[stage] = WeakReference(it) }
            }
        }

    // The launcher shares motion with Home without pinning rest or care.
    fun motion(assets: AssetManager, stage: PetStage, owner: MotionSheetCache.Use? = null): List<Bitmap>? =
        frames.read(stage, owner, { it.orEmpty() }) {
            read(assets, stage) { reader, cached -> cached?.motion ?: reader.motion(stage) }
        }

    // Standing, four gait cells and three turn cells, in original atlas order.
    val previewFrames = listOf(0, 10, 11, 12, 13, 20, 21, 22)
    fun previewIndex(frame: Int): Int = previewFrames.indexOf(frame).also { require(it >= 0) }

    fun preview(assets: AssetManager, stage: PetStage, dressed: Boolean): List<Bitmap>? =
        frames.read(stage, null, { it.orEmpty() }) {
            read(assets, stage) { reader, cached ->
                if (dressed && cached != null) previewFrames.map(cached.motion::get)
                else reader.preview(stage, dressed, previewFrames)
            }
        }

    fun care(assets: AssetManager, stage: PetStage): Bitmap? = read(assets, stage) { reader, _ ->
        reader.care(stage)
    }

    // Validate the immutable pack before spending. A wardrobe toggle need not decode it again.
    fun prepare(assets: AssetManager, stage: PetStage): Boolean = read(assets, stage) { reader, cached ->
        reader.prepare(stage, cached)
    } == true

    fun portrait(assets: AssetManager, stage: PetStage): Bitmap? = read(assets, stage) { reader, cached ->
        cached?.portrait ?: reader.icon(stage)
    }

    fun evolution(assets: AssetManager, stage: PetStage): Bitmap? = read(assets, stage) { reader, _ ->
        reader.evolution(stage)
    }

    @Synchronized
    private fun <T> read(assets: AssetManager, stage: PetStage, block: (ExplorerPack, ExplorerArt?) -> T): T? {
        if (unavailable) return null
        val cached = stages[stage]?.get()?.takeUnless {
            it.motion.any(Bitmap::isRecycled) || it.rest.isRecycled || it.portrait.isRecycled
        }
        return try {
            val reader: ExplorerPack = pack ?: ExplorerPack(assets).also { pack = it }
            block(reader, cached)
        } catch (failure: Exception) {
            unavailable = true
            Log.w("CorgiExplorer", "Invalid look pack, keeping original artwork", failure)
            null
        }
    }
}

/** Resolves only the validated, pinned version of the pixel-replacement pack. */
private class ExplorerPack(private val assets: AssetManager) {
    private companion object {
        const val ROOT: String = "looks/corgi_explorer/"
        const val MANIFEST: String = "879ffcdf3636406eb7355f4317cafb21d80947c930b87c4963ae088179e5f4e9"
        const val WIDTH: Int = 1024
        const val SIDE: Int = 256
        const val ROWS: Int = 6
        const val BLOCK: Int = 16
        const val REST_ROW: Int = 4
        const val MOTION_COUNT: Int = 23
    }

    private val stages: JSONObject = JSONObject(String(checked(ROOT + "manifest.json", MANIFEST))).getJSONObject("stages")

    init {
        // Validate both ages before equipping. Only decode the visible age.
        for (stage in PetStage.entries) {
            val entry: JSONObject = stages.getJSONObject(stage.id)
            part(entry.getJSONObject("icon"))
            cover(stage)
            for (name in listOf("corgi_motion_v2", "care_v1")) {
                val sheet: JSONObject = entry.getJSONObject("sheets").getJSONObject(name)
                val path: String = PetStageVisuals.assetFolder(PetType.CORGI, stage) + "/" + name
                checked("$path.json", sheet.getString("specSha256"))
                checked("$path.png", sheet.getString("baseSha256"))
                val parts: JSONArray = sheet.getJSONArray("parts")
                require(parts.length() == ROWS)
                for (i in 0 until ROWS) part(parts.getJSONObject(i))
            }
        }
    }

    private fun checked(path: String, expected: String): ByteArray {
        val data: ByteArray = assets.open(path).use { it.readBytes() }
        val digest: ByteArray = MessageDigest.getInstance("SHA-256").digest(data)
        require(digest.joinToString("") { (it.toInt() and 255).toString(16).padStart(2, '0') } == expected) { path }
        return data
    }

    private fun part(spec: JSONObject): ByteArray = checked(ROOT + spec.getString("file"), spec.getString("sha256"))

    private fun decode(bytes: ByteArray, strip: Boolean): Bitmap {
        val options: BitmapFactory.Options = BitmapFactory.Options().apply {
            inScaled = false
            inMutable = !strip
            inPremultiplied = !strip
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return requireNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options))
    }

    fun icon(stage: PetStage): Bitmap {
        val entry: JSONObject = stages.getJSONObject(stage.id)
        val icon: Bitmap = decode(part(entry.getJSONObject("icon")), false)
        require(icon.width == 128 && icon.height == 128)
        return icon
    }

    // Access is serialized by CorgiExplorer.read.
    private val motions = mutableMapOf<PetStage, List<WeakReference<Bitmap>>>()
    private val careSheets = mutableMapOf<PetStage, WeakReference<Bitmap>>()
    private val verified = mutableSetOf<PetStage>()

    fun prepare(stage: PetStage, cached: ExplorerArt?): Boolean {
        if (stage !in verified) {
            if (cached == null) load(stage)
            care(stage)
            verified.add(stage)
        }
        return true
    }

    fun care(stage: PetStage): Bitmap = careSheets[stage]?.get()?.takeUnless { it.isRecycled }
        ?: sheet(stage, "care_v1").also { careSheets[stage] = WeakReference(it) }

    fun motion(stage: PetStage): List<Bitmap> {
        val cached = motions[stage]?.mapNotNull { it.get()?.takeUnless(Bitmap::isRecycled) }
        if (cached?.size == MOTION_COUNT) return cached
        val frames = decodeMotion(stage)
        motions[stage] = frames.map { WeakReference(it) }
        return frames
    }

    fun preview(stage: PetStage, dressed: Boolean, indices: List<Int>): List<Bitmap> {
        if (dressed) {
            val active = motions[stage]
            if (active != null) {
                val cells = indices.mapNotNull { active[it].get()?.takeUnless(Bitmap::isRecycled) }
                if (cells.size == indices.size) return cells
            }
        }
        return decodeMotion(stage, indices, dressed)
    }

    // Decode only the rows containing requested poses. Partial banks never replace full motion.
    private fun decodeMotion(stage: PetStage, indices: List<Int>? = null, dressed: Boolean = true): List<Bitmap> {
        val name = "corgi_motion_v2"
        val spec = stages.getJSONObject(stage.id).getJSONObject("sheets").getJSONObject(name)
        val path = PetStageVisuals.assetFolder(PetType.CORGI, stage) + "/$name.png"
        val bytes = checked(path, spec.getString("baseSha256"))
        val parts = spec.getJSONArray("parts")
        val block = IntArray(if (dressed) WIDTH * BLOCK else 0)
        val changes = IntArray(block.size)
        return withRegions(bytes) { decoder ->
            val columns = WIDTH / SIDE
            buildList(indices?.size ?: MOTION_COUNT) {
                for (row in 0 until ROWS) {
                    if (indices != null && indices.none { it / columns == row }) continue
                    val source = decodeRow(decoder, row)
                    try {
                        if (dressed) {
                            val strip = decode(part(parts.getJSONObject(row)), true)
                            try { applyStrip(source, strip, 0, block, changes) } finally { strip.recycle() }
                        }
                        for (x in 0 until WIDTH step SIDE) {
                            val index = row * columns + x / SIDE
                            if (index >= MOTION_COUNT) break
                            if (indices != null && index !in indices) continue
                            add(Bitmap.createBitmap(source, x, 0, SIDE, SIDE))
                        }
                    } finally {
                        source.recycle()
                    }
                }
            }
        }
    }

    fun load(stage: PetStage): ExplorerArt = ExplorerArt(
        motion(stage), sheet(stage, "care_v1", REST_ROW), icon(stage)
    )

    // Cutscene sprites are owned by its ViewModel. Never give it a shared atlas.
    private fun cover(stage: PetStage): ByteArray = checked("looks/corgi_evolution/${stage.id}.webp",
        if (stage == PetStage.BABY) "af93d41afdb194ef7f1d8035c122bbc1debed32bc14fafd12c37a4476dffed39"
        else "fe700a0600769ae6ff95a9433075640cc760a933144454258e022dde054d6a35")

    fun evolution(stage: PetStage): Bitmap {
        val pose = decode(cover(stage), false)
        return try {
            require(pose.width == 512 && pose.height == 512)
            // Align paws at row 496. The adult camera includes a further 1.12x zoom.
            val side = if (stage == PetStage.BABY) 496 else 408
            Bitmap.createBitmap(pose, (512 - side) / 2, 496 - side, side, side)
        } finally {
            pose.recycle()
        }
    }

    // Region decoding prevents a temporary six-row allocation on the Home loading path.
    @Suppress("DEPRECATION") // The byte-array overload with a shared flag supports API 26.
    private fun <T> withRegions(bytes: ByteArray, read: (BitmapRegionDecoder) -> T): T {
        val decoder = requireNotNull(BitmapRegionDecoder.newInstance(bytes, 0, bytes.size, false))
        try {
            require(decoder.width == WIDTH && decoder.height == ROWS * SIDE)
            return read(decoder)
        } finally {
            decoder.recycle()
        }
    }

    private fun decodeRow(decoder: BitmapRegionDecoder, row: Int): Bitmap {
        val bounds = Rect(0, row * SIDE, WIDTH, (row + 1) * SIDE)
        val options = BitmapFactory.Options().apply {
            inScaled = false
            inBitmap = Bitmap.createBitmap(WIDTH, SIDE, Bitmap.Config.ARGB_8888)
        }
        return requireNotNull(decoder.decodeRegion(bounds, options)).also { require(it.isMutable) }
    }

    private fun sheet(stage: PetStage, name: String, onlyRow: Int? = null): Bitmap {
        val spec: JSONObject = stages.getJSONObject(stage.id).getJSONObject("sheets").getJSONObject(name)
        val path: String = PetStageVisuals.assetFolder(PetType.CORGI, stage) + "/$name.png"
        val source = checked(path, spec.getString("baseSha256"))
        val output: Bitmap = if (onlyRow == null) decode(source, false) else withRegions(source) { decodeRow(it, onlyRow) }
        val rows: Int = if (onlyRow == null) ROWS else 1
        require(output.width == WIDTH && output.height == rows * SIDE)
        val parts: JSONArray = spec.getJSONArray("parts")
        val block: IntArray = IntArray(WIDTH * BLOCK)
        val changes: IntArray = IntArray(block.size)
        for (row in 0 until rows) {
            val strip: Bitmap = decode(part(parts.getJSONObject(onlyRow ?: row)), true)
            try { applyStrip(output, strip, row, block, changes) } finally { strip.recycle() }
        }
        return output
    }

    // Straight RGBA avoids a one-level WebP rounding difference on translucent fur.
    private fun applyStrip(output: Bitmap, strip: Bitmap, row: Int, block: IntArray, changes: IntArray) {
        require(strip.width == WIDTH && strip.height == SIDE)
        for (y in 0 until SIDE step BLOCK) {
            val top: Int = row * SIDE + y
            output.getPixels(block, 0, WIDTH, 0, top, WIDTH, BLOCK)
            strip.getPixels(changes, 0, WIDTH, 0, y, WIDTH, BLOCK)
            for (i in changes.indices) {
                val value: Int = changes[i]
                when (value ushr 24) {
                    0 -> continue
                    1 -> block[i] = 0
                    else -> block[i] = value
                }
            }
            output.setPixels(block, 0, WIDTH, 0, top, WIDTH, BLOCK)
        }
    }
}
