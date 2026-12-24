package com.pixelpals.app.feature.home

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.RadialGradient
import android.graphics.Shader
import com.pixelpals.app.core.domain.PetType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Raster look-development art for the 3D home and its objects.
 * Assets are keyed so the vector painters stay as a fallback when a file is missing.
 * Only COZY backdrops exist in this pass; GARDEN/NIGHT keep using HomeScenePainter.
 */
internal class Home3dArtwork(
    val backdrop: Bitmap?,
    private val decor: Map<String, Bitmap>,
    private val starters: Map<String, Bitmap>,
    val signature: Bitmap?,
    val catTree: Bitmap? = null,
) {
    private val treeBounds = RectF(GingerCatTree.IMAGE_LEFT, GingerCatTree.IMAGE_TOP,
        GingerCatTree.IMAGE_RIGHT, GingerCatTree.IMAGE_BOTTOM)
    private val twilight = Paint(dusk)
    private val roomBounds = RectF(0f, 0f, 1000f, 760f)

    // Transparent gap between the upper basket and the middle cushion. The cord
    // and pompom are part of the same bitmap, so draw that region exactly once.
    private val pendant = RectF(166f, 332f, 226f, 401f)
    fun drawTree(canvas: Canvas, paint: Paint, swing: Float = 0f) {
        val tree = catTree ?: return
        if (swing == 0f) {
            canvas.drawBitmap(tree, null, treeBounds, paint)
            return
        }
        canvas.save()
        canvas.clipOutRect(pendant)
        canvas.drawBitmap(tree, null, treeBounds, paint)
        canvas.restore()
        // The kitten lands in front of the cord. Keep the swinging ball behind its face.
        canvas.save()
        canvas.rotate(swing, 193f, pendant.top)
        canvas.clipRect(pendant)
        canvas.drawBitmap(tree, null, treeBounds, paint)
        canvas.restore()
    }

    /** The tint covers the permanent tree, never the toys, signature or companion. */
    fun drawRoom(canvas: Canvas, paint: Paint, night: Boolean, swing: Float = 0f) {
        canvas.drawBitmap(requireNotNull(backdrop), null, roomBounds, paint)
        drawTree(canvas, paint, swing)
        if (night) canvas.drawRect(roomBounds, dusk)
    }

    /** The worker uses the immutable dusk paint. Only the UI thread changes this copy. */
    fun drawTwilight(canvas: Canvas, darkness: Float) {
        twilight.alpha = (darkness * 255f).toInt()
        canvas.drawRect(roomBounds, twilight)
    }

    suspend fun nightLayer(): Bitmap = withContext(Dispatchers.Default) {
        val layer = Bitmap.createBitmap(1000, 760, Bitmap.Config.ARGB_8888)
        drawRoom(Canvas(layer), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG), true)
        layer.setHasAlpha(false)
        layer
    }

    fun drawNightLayer(canvas: Canvas, layer: Bitmap, paint: Paint) {
        canvas.drawBitmap(layer, null, roomBounds, paint)
    }

    fun decorationBitmap(id: String): Bitmap? = when (id) {
        "linen_bed" -> starters["bed"] ?: decor[id]
        "ball" -> starters["toy"] ?: decor[id]
        "ceramic_bowl" -> starters["bowl"] ?: decor[id]
        else -> decor[id]
    }
    internal val decorSpriteCount: Int get() = decor.size
    internal val starterSpriteCount: Int get() = starters.size

    companion object {
        // Cached with the room. Keep the warm centre readable under cooler edges.
        private val dusk = Paint().apply {
            shader = RadialGradient(500f, 436f, 630f,
                intArrayOf(0x362b294c, 0x6023304d, 0xa0182347.toInt()),
                floatArrayOf(0f, .52f, 1f), Shader.TileMode.CLAMP)
        }
        private const val ROOT: String = "home3d"
        private val STARTER_LABELS: List<String> = listOf("bed", "toy", "bowl")
        private val STARTER_FILES: Map<String, String> = mapOf(
            "linen_bed" to "bed",
            "ball" to "toy",
            "ceramic_bowl" to "bowl",
        )

        private fun decode(assets: android.content.res.AssetManager, path: String, opaque: Boolean = false): Bitmap? = try {
            assets.open(path).use { stream ->
                val options = BitmapFactory.Options().apply {
                    inScaled = false
                    if (opaque) inPreferredConfig = Bitmap.Config.RGB_565
                }
                BitmapFactory.decodeStream(stream, null, options)
            }
        } catch (_: Exception) { null }

        suspend fun load(context: Context, pet: PetType): Home3dArtwork = withContext(Dispatchers.IO) {
            val assets = context.applicationContext.assets
            val petId: String = pet.name.lowercase()
            val backdrop = decode(assets, ROOT + "/backdrops/" + petId + "_cozy.webp", opaque = true)
            val decor = DecorationCatalog.all.mapNotNull { item ->
                decode(assets, ROOT + "/decor/" + item.id + ".webp")?.let { item.id to it }
            }.toMap()
            val starters = STARTER_LABELS.mapNotNull { label ->
                decode(assets, ROOT + "/starters/" + petId + "_" + label + ".webp")?.let { label to it }
            }.toMap()
            val signature = decode(assets, ROOT + "/starters/" + petId + "_signature.webp")
            val catTree = if (pet == PetType.GINGER) {
                decode(assets, ROOT + "/objects/ginger_cat_tree.webp")
            } else {
                null
            }
            Home3dArtwork(backdrop, decor, starters, signature, catTree)
        }

        /** Single-sprite loader for the decoration dialog preview. */
        suspend fun loadPreview(context: Context, pet: PetType, id: String): Bitmap? = withContext(Dispatchers.IO) {
            val petId: String = pet.name.lowercase()
            val starterFile: String? = STARTER_FILES[id]
            val path: String = if (starterFile != null) {
                ROOT + "/starters/" + petId + "_" + starterFile + ".webp"
            } else {
                ROOT + "/decor/" + id + ".webp"
            }
            decode(context.applicationContext.assets, path)
        }

    }
}
