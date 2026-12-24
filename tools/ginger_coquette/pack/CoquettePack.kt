package com.pixelpals.qa.gingercoquette4

import android.content.res.AssetManager
import android.graphics.*
import org.json.JSONObject
import java.lang.ref.WeakReference
import java.security.MessageDigest

internal class Sprite(val bitmap: Bitmap, val x: Int, val y: Int, val side: Int) {
    // All placement is in the original cell coordinates. The anchor stays at 368 or 238.
    fun draw(canvas: Canvas, paint: Paint, cx: Float, floor: Float, size: Float, mirror: Boolean) {
        val scale = size / side
        val pivot = when(side) { 384 -> 368; 256 -> 238; else -> 128 }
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
internal class CoquettePack(private val assets: AssetManager, private val hardware: Boolean = false) {
    private val byStage = assets.open("pack/manifest.json").bufferedReader().use {
        val spec = JSONObject(it.readText())
        require(spec.getInt("version")==1 && spec.getString("look")=="ginger_coquette")
        spec.getJSONObject("stages")
    }
    private val cache = mutableMapOf<String,WeakReference<Sprite>>()
    private val options = BitmapFactory.Options().apply {
        inScaled=false
        inPreferredConfig=if (hardware) Bitmap.Config.HARDWARE else Bitmap.Config.ARGB_8888
    }

    @Synchronized fun load(age: String, key: String): Sprite {
        val entry = byStage.getJSONObject(age).getJSONObject(key)
        val id = "$age-$key"
        cache[id]?.get()?.let { return it }
        val encoded = assets.open("pack/$id.webp").use { it.readBytes() }
        val hash = MessageDigest.getInstance("SHA-256").digest(encoded)
        require(hash.joinToString("") { (it.toInt() and 255).toString(16).padStart(2,'0') } == entry.getString("sha256"))
        val x=entry.getInt("x")
        val y=entry.getInt("y")
        val width=entry.getInt("w")
        val height=entry.getInt("h")
        val side=cellSide(key)
        require(x>=0 && y>=0 && width in 1..side-x && height in 1..side-y)
        val bitmap = requireNotNull(BitmapFactory.decodeByteArray(encoded,0,encoded.size,options))
        check(bitmap.width==width && bitmap.height==height && bitmap.config==options.inPreferredConfig)
        return Sprite(bitmap,x,y,side).also { cache[id]=WeakReference(it) }
    }

    fun motion(age: String) = (listOf(0,1,4,5,6,7,16,17,18,22,23)).map {
        load(age,if (age=="bebe" && it>=22) "T$it" else "M$it")
    }
    // Both home controllers use walk, sit, groom, stalk, launch and land.
    // A drag (M15) replaces the action. It never needs a complete jump bank.
    fun play(age: String) = (listOf(0,1)+(4..14)).map { load(age,"M$it") }
    fun drag(age: String) = load(age,"M15")
    fun sleep(age: String) = (if(age=="bebe") 2..3 else 19..21).map { load(age,"M$it") }
    fun care(age: String, action: Int): List<Sprite> {
        require(action in 0..5)
        return (0..3).map { load(age,"C${action*4+it}") }
    }
}
