package com.pixelpals.qa.tarojardinero4

import android.content.res.AssetManager
import android.graphics.*
import org.json.JSONObject
import java.lang.ref.WeakReference
import java.security.MessageDigest

internal class Sprite(val bitmap: Bitmap, val x: Int, val y: Int, val side: Int, val pivotY: Float,
                      val ground: Int = 0, private val source: Sprite? = null) {
    // A reflected pose keeps the original sprite alive in the weak cache.
    fun draw(canvas: Canvas, paint: Paint, cx: Float, floor: Float, size: Float, mirror: Boolean) {
        val scale = size / side
        val pivot = side*pivotY
        val l = cx + (x-side/2)*scale
        val t = floor + (y-pivot)*scale
        canvas.save()
        if (mirror xor (source != null)) canvas.scale(-1f,1f,cx,floor)
        canvas.drawBitmap(bitmap,null,RectF(l,t,l+bitmap.width*scale,t+bitmap.height*scale),paint)
        canvas.restore()
    }
}

internal fun cellSide(key: String) = when(key.first()) { 'C' -> 256; 'P' -> 128; else -> 384 }

// Prepare a group on a worker, then hand the immutable poses to either surface.
// The reader itself must not keep an old group alive when the last consumer drops it.
internal class GardenerPack(private val assets: AssetManager, private val hardware: Boolean = false) {
    private val manifest = assets.open("pack/manifest.json").bufferedReader().use {
        val spec = JSONObject(it.readText())
        require(spec.getInt("version")==1 && spec.getString("look")=="taro_jardinero")
        spec
    }
    private val cache = mutableMapOf<String,WeakReference<Sprite>>()
    private val options = BitmapFactory.Options().apply {
        inScaled=false
        inPreferredConfig=if (hardware) Bitmap.Config.HARDWARE else Bitmap.Config.ARGB_8888
    }

    @Synchronized fun load(age: String, key: String): Sprite {
        val alias=manifest.getJSONObject("aliases").optJSONArray(key)
        if (alias!=null) {
            val src=load(age,alias.getString(0))
            return if (!alias.getBoolean(1)) src else Sprite(src.bitmap,src.x,src.y,src.side,src.pivotY,src.ground,src)
        }
        val entry = manifest.getJSONObject("stages").getJSONObject(age).getJSONObject(key)
        val id = "$age-$key"
        cache[id]?.get()?.let { return it }
        val encoded = assets.open("pack/$id.webp").use { it.readBytes() }
        val hash = MessageDigest.getInstance("SHA-256").digest(encoded)
        require(hash.joinToString("") { (it.toInt() and 255).toString(16).padStart(2,'0') } == entry.getString("sha256"))
        val x=entry.getInt("x")
        val y=entry.getInt("y")
        val width=entry.getInt("w")
        val height=entry.getInt("h")
        val side=entry.getInt("side")
        require(side in listOf(128,240,256,288,384))
        require(x>=0 && y>=0 && width in 1..side-x && height in 1..side-y)
        val bitmap = requireNotNull(BitmapFactory.decodeByteArray(encoded,0,encoded.size,options))
        check(bitmap.width==width && bitmap.height==height && bitmap.config==options.inPreferredConfig)
        return Sprite(bitmap,x,y,side,entry.getDouble("pivot").toFloat(),entry.getInt("ground")).also { cache[id]=WeakReference(it) }
    }

    fun point(age: String, key: String, anchor: String): PointF? {
        val point=manifest.getJSONObject("stages").getJSONObject(age).getJSONObject(key)
            .optJSONArray(anchor) ?: return null
        return PointF(point.getDouble(0).toFloat(),point.getDouble(1).toFloat())
    }

    // Only the active consumers retain these immutable groups.
    fun clip(name:String): List<String> {
        val frames=manifest.getJSONObject("clips").getJSONArray(name)
        return List(frames.length()) { frames.getJSONArray(it).getString(0) }
    }
    fun turn():List<Pair<String,Boolean>> {
        val steps=manifest.getJSONArray("turn")
        return List(steps.length()) {
            val step=steps.getJSONArray(it)
            step.getString(0) to step.getBoolean(1)
        }
    }
    fun group(age:String, vararg clips:String) = clips.flatMap { clip(it) }.distinct().map { load(age,it) }
    fun motion(age:String) = group(age,"idle","walk")
    fun care(age:String, action:Int) = group(age,listOf("feed","play","pet","clean","rest","medicine")[action])
    fun all(age:String) = manifest.getJSONObject("stages").getJSONObject(age).keys().asSequence().map { load(age,it) }.toList()
}
