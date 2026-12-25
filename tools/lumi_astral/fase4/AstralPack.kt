package com.pixelpals.qa.lumiastral4

import android.content.res.AssetManager
import android.graphics.*
import org.json.JSONObject
import java.lang.ref.WeakReference
import java.security.MessageDigest

internal class Sprite(val bitmap: Bitmap, val x: Int, val y: Int, val side: Int) {
    // All placement is in the original cell coordinates. The anchor stays at 368 or 238.
    fun draw(canvas: Canvas, paint: Paint, cx: Float, floor: Float, size: Float, mirror: Boolean) {
        val scale = size / side
        val pivot = when(side) { 384 -> 368; 288 -> 276; 240 -> 230; 256 -> 238; else -> 128 }
        val l = cx + (x-side/2)*scale
        val t = floor + (y-pivot)*scale
        canvas.save()
        if (mirror) canvas.scale(-1f,1f,cx,floor)
        canvas.drawBitmap(bitmap,null,RectF(l,t,l+bitmap.width*scale,t+bitmap.height*scale),paint)
        canvas.restore()
    }
}

internal fun cellSide(key: String) = when(key.first()) { 'C' -> 256; 'P' -> 128; else -> 384 }

// Prepare a group on a worker, then hand the immutable poses to either surface.
// The reader itself must not keep an old group alive when the last consumer drops it.
internal class AstralPack(private val assets: AssetManager, private val hardware: Boolean = false) {
    private val manifest = assets.open("pack/manifest.json").bufferedReader().use {
        val spec = JSONObject(it.readText())
        require(spec.getInt("version")==1 && spec.getString("look")=="lumi_guardian_astral")
        spec
    }
    private val cache = mutableMapOf<String,WeakReference<Sprite>>()
    private val options = BitmapFactory.Options().apply {
        inScaled=false
        inPreferredConfig=if (hardware) Bitmap.Config.HARDWARE else Bitmap.Config.ARGB_8888
    }

    @Synchronized fun load(age: String, key: String): Sprite {
        val name=manifest.getJSONObject("aliases").optString(key,key)
        val entry = manifest.getJSONObject("stages").getJSONObject(age).getJSONObject(name)
        val id = "$age-$name"
        cache[id]?.get()?.let { return it }
        val encoded = assets.open("pack/$id.webp").use { it.readBytes() }
        val hash = MessageDigest.getInstance("SHA-256").digest(encoded)
        require(hash.joinToString("") { (it.toInt() and 255).toString(16).padStart(2,'0') } == entry.getString("sha256"))
        val x=entry.getInt("x")
        val y=entry.getInt("y")
        val width=entry.getInt("w")
        val height=entry.getInt("h")
        val side=entry.getInt("side")
        require(side in listOf(128,240,256,288))
        require(x>=0 && y>=0 && width in 1..side-x && height in 1..side-y)
        val bitmap = requireNotNull(BitmapFactory.decodeByteArray(encoded,0,encoded.size,options))
        check(bitmap.width==width && bitmap.height==height && bitmap.config==options.inPreferredConfig)
        return Sprite(bitmap,x,y,side).also { cache[id]=WeakReference(it) }
    }

    fun point(age: String, key: String, anchor: String): PointF? {
        val name=manifest.getJSONObject("aliases").optString(key,key)
        val point=manifest.getJSONObject("stages").getJSONObject(age).getJSONObject(name)
            .optJSONArray(anchor) ?: return null
        return PointF(point.getDouble(0).toFloat(),point.getDouble(1).toFloat())
    }

    // Only the active consumers retain these immutable groups.
    fun motion(age:String) = (0..15).map { load(age,"M$it") }
    fun magic(age:String) = (36..39).map { load(age,"M$it") }
    fun jump(age:String) = (16..23).map { load(age,"M$it") }
    fun social(age:String) = (24..27).map { load(age,"M$it") }
    fun play(age:String) = (28..31).map { load(age,"M$it") }
    fun sleep(age:String) = listOf("M32","S0","M33","S1","M34","M35").map { load(age,it) }
    fun care(age:String, action:Int):List<Sprite> {
        require(action in 0..5)
        return (0..3).map { load(age,"C${action*4+it}") }
    }
}
