package com.pixelpals.app.core.visuals

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Rect
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.feature.overlay.behavior.PetAtlasSpec
import org.json.JSONObject

/** Shared production art. The fitting room is independent of the current selection. */
internal object BomberoSheets {
    private const val ROOT = "looks/corgi_bombero/"
    private val cache = MotionSheetCache()

    @Volatile private var valid: Boolean? = null

    fun equipped(pet: PetType?): Boolean = pet == PetType.CORGI && valid != false &&
        TrialAppearance.visible(PetLook.FIREFIGHTER, PetLook.FIREFIGHTER.saved())

    @Synchronized fun retry() {
        if (valid == false) valid = null
    }

    /** Check both ages before a debit. Only inspect headers, never pin the ten sheets. */
    @Synchronized fun prepare(assets: AssetManager): Boolean {
        valid?.let { return it }
        return try {
            fun json(file: String) = assets.open(ROOT + file).bufferedReader().use { JSONObject(it.readText()) }
            val pack = json("manifest.json")
            check(pack.getInt("version") == 1 && pack.getString("pet") == "corgi" && pack.getString("design") == "bombero")
            for (age in PetStage.entries) {
                val stage = pack.getJSONObject("stages").getJSONObject(age.id)
                check(stage.getInt("side") == side(age))
                for ((name, count) in mapOf("corgi_motion_v2" to 23, "care_v1" to 24,
                        "opuesto" to 9, "bombero" to 9, "bombero_i" to 9)) {
                    val file = stage.getJSONObject("files").getJSONObject(name)
                    val cols = if (count == 9) 3 else 4
                    val rows = if (count == 9) 3 else 6
                    check(file.getInt("frames") == count && file.getInt("cols") == cols)
                    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    assets.open(path(age, name)).use {
                        check(it.available() == file.getInt("bytes"))
                        BitmapFactory.decodeStream(it, null, options)
                    }
                    check(options.outWidth == cols * side(age) && options.outHeight == rows * side(age))
                    if (count > 9) {
                        val spec = PetAtlasSpec.fromJson(json("${age.id}/$name.json"))
                        check(spec.petId == "corgi" && spec.atlasPath == path(age, name) &&
                            spec.columns == cols && spec.rows == rows && spec.frameCount == count &&
                            spec.frameWidth == side(age) && spec.frameHeight == side(age) &&
                            spec.clips.isNotEmpty() && spec.clips.all { clip -> clip.frames.all { it in 0 until count } })
                    }
                }
            }
            true
        } catch (failure: Exception) {
            android.util.Log.w("BomberoSheets", "Invalid Corgi outfit", failure)
            false
        }.also { valid = it }
    }

    // Only the three asymmetric turn cells and seven jump poses supplement the basic fitting set.
    val reverseFrames = listOf(0, 20, 21)
    val jumpStart get() = CorgiExplorer.previewFrames.size + reverseFrames.size

    @Suppress("DEPRECATION")
    fun preview(assets: AssetManager, stage: PetStage): List<Bitmap> {
        check(prepare(assets))
        val s = side(stage)
        fun cells(name: String, columns: Int, indices: List<Int>) = assets.open(path(stage, name)).use { input ->
            val decoder = requireNotNull(BitmapRegionDecoder.newInstance(input, false))
            try {
                indices.map { index ->
                    val x = index % columns * s
                    val y = index / columns * s
                    requireNotNull(decoder.decodeRegion(Rect(x, y, x + s, y + s), null))
                }
            } finally {
                decoder.recycle()
            }
        }
        return cells("corgi_motion_v2", 4, CorgiExplorer.previewFrames) +
            cells("opuesto", 3, listOf(0, 7, 8)) + cells("bombero", 3, (0..6).toList())
    }

    /** Independent first cell. A cutscene can outlive either motion owner. */
    fun portrait(assets: AssetManager, stage: PetStage): Bitmap {
        val spec = assets.open(folder(stage) + "/corgi_motion_v2.json").bufferedReader().use {
            PetAtlasSpec.fromJson(JSONObject(it.readText()))
        }
        SailorRegion.read(assets, spec, 0, 1)?.let { return it }
        val use = MotionSheetCache.Use()
        return try {
            Bitmap.createBitmap(obtain(assets, stage, use), 0, 0, side(stage), side(stage))
        } finally {
            use.close()
        }
    }

    fun folder(stage: PetStage): String = ROOT + stage.id
    fun owns(path: String) = path.startsWith(ROOT)
    fun path(stage: PetStage, name: String) = "$ROOT${stage.id}/$name.webp"
    fun side(stage: PetStage) = if (stage == PetStage.BABY) 176 else 208

    fun obtain(assets: AssetManager, stage: PetStage, use: MotionSheetCache.Use?,
               name: String = "corgi_motion_v2"): Bitmap {
        val key = path(stage, name)
        val motion = name == "corgi_motion_v2"
        require(motion || name == "opuesto" || name == "bombero" || name == "bombero_i")
        return cache.obtain(key, use) {
            val result = assets.open(key).use { requireNotNull(BitmapFactory.decodeStream(it)) }
            val s = side(stage)
            if (result.width != s * (if (motion) 4 else 3) || result.height != s * (if (motion) 6 else 3)
                || result.config != Bitmap.Config.ARGB_8888 || !result.hasAlpha()) {
                result.recycle()
                error("Unexpected atlas $key")
            }
            result
        }
    }
}
