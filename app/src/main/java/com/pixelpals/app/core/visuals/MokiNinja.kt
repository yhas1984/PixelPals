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

internal class MokiContacts(
    val pads: List<CarePoint>,
    val curled: CarePoint,
    val aimNose: Float,
    val strikeNose: Float,
)

internal class NinjaArt(
    val look: PetLook,
    val motion: List<Bitmap>,
    val portrait: Bitmap,
    val approach: Float,
    val tip: CarePoint,
    val contacts: MokiContacts?,
    val corners: List<CarePoint>,
) {
    fun runtimeSpec(base: PetAtlasSpec): PetAtlasSpec = base.copy(
        frameWidth = SIDE, frameHeight = SIDE, pivot = PetAtlasPivot(SIDE / 2, SIDE / 2),
        renderHints = base.renderHints.copy(recommendedBleedInsetPx = 0),
    )

    companion object {
        const val SIDE = 192
        const val FLOOR = 150
        const val GROUND = FLOOR.toFloat() / SIDE
    }
}

internal data class NinjaCare(val sheet: Bitmap, val frames: List<Int>, val anchors: List<CarePoseAnchors>)

internal object MokiNinja : MokiSheets(PetLook.NINJA, "3dd972728090e1efda461c2d40f3ccdca03fc745949022b7acd7942be1261494")
internal object MokiRanger : MokiSheets(PetLook.RANGER, "8f6aeccd8057b8e805fabcf7fc3ab63218473d9b97c60ead401dc670db549da0")

/** Each garment owns its reader and weak references. Previews never change the selected garment. */
internal sealed class MokiSheets(private val look: PetLook, private val manifest: String) {
    companion object {
        fun forLook(look: PetLook): MokiSheets = when (look) {
            PetLook.NINJA -> MokiNinja
            PetLook.RANGER -> MokiRanger
            else -> error("Expected a Moki outfit")
        }

        fun active(pet: PetType?): MokiSheets? = when {
            pet != PetType.MOKI -> null
            MokiRanger.equipped(pet) -> MokiRanger
            MokiNinja.equipped(pet) -> MokiNinja
            else -> null
        }
    }

    private val frames = MotionSheetCache.Cells()
    val previewFrames = listOf(0, 1, 4, 5, 6, 7, 12, 13, 14, 15, 16)
    @Volatile private var unavailable = false
    private var reader: NinjaReader? = null
    private val cache = mutableMapOf<PetStage, WeakReference<NinjaArt>>()

    private val homeCache = mutableMapOf<PetStage, WeakReference<List<Bitmap>>>()

    fun equipped(pet: PetType?): Boolean = pet == PetType.MOKI && !unavailable &&
        TrialAppearance.visible(look, look.saved())

    fun saveSelection(context: Context, enabled: Boolean) {
        check(!enabled || !unavailable)
        MokiWardrobe.save(context, look, enabled)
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

    fun tip(assets: AssetManager, stage: PetStage): CarePoint? = read(assets) { it.tip(stage) }

    fun preview(assets: AssetManager, stage: PetStage): List<Bitmap>? = read(assets) { pack ->
        frames.read(stage, null, { it }) {
            previewFrames.map { pack.image(stage, "M$it") } + (1..3).map { pack.image(stage, "G$it") }
        }
    }

    fun load(assets: AssetManager, stage: PetStage, owner: MotionSheetCache.Use? = null): NinjaArt? = read(assets) { pack ->
        frames.read(stage, owner, { it.motion }) {
            cache[stage]?.get()?.takeUnless { it.motion.any(Bitmap::isRecycled) } ?: pack.motion(stage).also { cache[stage] = WeakReference(it) }
        }
    }

    fun home(assets: AssetManager, stage: PetStage, owner: MotionSheetCache.Use? = null): List<Bitmap>? = read(assets) { pack ->
        frames.read(stage, owner, { it }) {
            homeCache[stage]?.get()?.takeUnless { it.any(Bitmap::isRecycled) } ?: ((1..3).map { pack.image(stage, "G$it") } +
                (16..19).map { pack.image(stage, "C$it") }).also { homeCache[stage] = WeakReference(it) }
        }
    }

    fun care(assets: AssetManager, stage: PetStage, action: CareSceneAction?, anchors: List<CarePoseAnchors>): NinjaCare? =
        read(assets) { it.care(stage, action, anchors) }

    internal fun evolution(assets: AssetManager, stage: PetStage): Bitmap? =
        read(assets) { it.evolution(stage) }

    fun evolution(assets: AssetManager): Pair<Bitmap, Bitmap>? =
        read(assets) { it.evolution(PetStage.BABY) to it.evolution(PetStage.ADULT) }

    @Synchronized
    private fun <T> read(assets: AssetManager, block: (NinjaReader) -> T): T? {
        if (unavailable) return null
        return try {
            block(reader ?: NinjaReader(assets, look, manifest).also { reader = it })
        } catch (failure: Exception) {
            unavailable = true
            Log.w("MokiNinja", "Using base artwork", failure)
            null
        }
    }
}

private class NinjaReader(private val assets: AssetManager, private val look: PetLook, digest: String) {
    private val name = look.product.removePrefix("look_")
    private val root = "looks/$name/"
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val manifest = JSONObject(String(checked("manifest.json", digest)))
    private val keys = (0..19).map { "M$it" }
    private val careKeys = (0..23).map { "C$it" }

    init {
        require(manifest.getInt("version") == 1 && manifest.getString("look") == name && !manifest.getBoolean("mirrorAim"))
        for (stage in PetStage.entries) {
            for (key in keys + careKeys + listOf("P0", "G1", "G2", "G3")) {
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
        // Bring all four strike frames onto the perch floor before computing the touch mask.
        val shift = if (key in STRIKE) NinjaArt.GROUND - meta.getDouble("pivot").toFloat() else 0f
        val top = y + meta.getInt("y") * scale + shift * side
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

    // A fitting session and the live actor may coexist. Neither owns the other's pixels.
    private val cells = mutableMapOf<String, WeakReference<Bitmap>>()

    fun image(stage: PetStage, key: String, side: Int = NinjaArt.SIDE): Bitmap {
        val path = file(stage, key)
        cells[path]?.get()?.takeUnless(Bitmap::isRecycled)?.let { return it }
        return square(side).also {
            draw(Canvas(it), stage, key, 0f, 0f, side)
            cells[path] = WeakReference(it)
        }
    }

    // Convert contacts to the same normalized coordinates as draw(), including the strike floor.
    private fun contact(stage: PetStage, key: String, field: String): CarePoint {
        val meta = entry(stage, key)
        val p = meta.getJSONArray(field)
        val dy = if (key in STRIKE) NinjaArt.GROUND - meta.getDouble("pivot").toFloat() else 0f
        return CarePoint(p.getDouble(0).toFloat(), p.getDouble(1).toFloat() + dy)
    }

    fun tip(stage: PetStage) = contact(stage, "M14", "tip")

    fun motion(stage: PetStage): NinjaArt {
        val corners = (8..11).map {
            val meta = entry(stage, "M$it")
            CarePoint(NinjaArt.GROUND - meta.getDouble("wall").toFloat(), NinjaArt.GROUND - meta.getDouble("pivot").toFloat())
        }
        val contacts = if (look == PetLook.RANGER) MokiContacts(
            (8..11).map { contact(stage, "M$it", "pad") },
            contact(stage, "M15", "retract"),
            entry(stage, "M13").getDouble("snout").toFloat(),
            entry(stage, "M14").getDouble("snout").toFloat(),
        ) else null
        return NinjaArt(look, keys.map { image(stage, it) }, image(stage, "P0", 128),
            entry(stage, "M13").getDouble("approach").toFloat(),
            tip(stage), contacts, corners)
    }

    fun care(stage: PetStage, action: CareSceneAction?, base: List<CarePoseAnchors>): NinjaCare {
        val frames = when (action) {
            null -> careKeys.indices.toList()
            CareSceneAction.REST -> listOf(16, 17, 18, 19, 12)
            else -> {
                val clip = manifest.getJSONObject("clips").getJSONArray(action.name.lowercase())
                List(clip.length()) { clip.getJSONArray(it).getString(0).drop(1).toInt() }.distinct()
            }
        }
        val side = NinjaArt.SIDE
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
            old.copy(mouth = point("mouth", old.mouth), head = point("head", old.head),
                body = point("body", old.body), ground = CarePoint(.5f, meta.getDouble("pivot").toFloat()))
        }
        return NinjaCare(sheet, frames, anchors)
    }

    fun evolution(stage: PetStage): Bitmap {
        val side = if (stage == PetStage.BABY) 534 else 384
        return square(side).also { draw(Canvas(it), stage, "M0", (side - 384) / 2f, side - 304f, 384) }
    }

    private companion object {
        val STRIKE = setOf("M13", "M14", "M15", "M16")
    }
}
