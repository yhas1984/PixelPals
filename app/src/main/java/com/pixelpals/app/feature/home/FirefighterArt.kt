package com.pixelpals.app.feature.home

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.Rect
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.BomberoSheets
import com.pixelpals.app.core.visuals.MotionSheetCache
import org.json.JSONObject

/** The reverse side hides the puppy's knot and the adult's lamp. Coordinates use the design grid. */
internal class FirefighterArt(assets: AssetManager, stage: PetStage, owner: MotionSheetCache.Use?) {
    private val data = assets.open("looks/corgi_bombero/manifest.json").bufferedReader().use {
        val root = JSONObject(it.readText())
        require(root.getInt("grid") == 256)
        root.getJSONObject("stages").getJSONObject(stage.id)
    }
    private fun readJaw(key: String): Map<Int, CorgiBonePlay.Jaw> {
        val points = data.getJSONObject(key)
        return points.keys().asSequence().associate { frame ->
            val pair = points.getJSONArray(frame)
            frame.toInt() to CorgiBonePlay.Jaw(pair.getDouble(0).toFloat(), pair.getDouble(1).toFloat())
        }
    }

    private val near = readJaw("jaw")
    private val far = readJaw("reverseJaw")
    fun jaw(frame: Int, left: Boolean): CorgiBonePlay.Jaw = (if (left) far else near).getValue(frame)

    private val reverse = BomberoSheets.obtain(assets, stage, owner, "opuesto")
    private val side = reverse.width / 3
    val nose = CorgiBoneNose(reverse to Rect(side * 2, 0, side * 3, side), stage == PetStage.BABY, false)
    val opposite = com.pixelpals.app.core.visuals.FirefighterReverse(reverse)
}
