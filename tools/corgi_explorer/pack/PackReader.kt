package com.pixelpals.qa.explorerphase4

import android.content.res.AssetManager
import android.graphics.*
import org.json.JSONObject
import java.security.MessageDigest

internal const val WIDTH: Int = 1024
internal const val SIDE: Int = 256
internal const val ROWS: Int = 6

/** Standalone loader for the benchmark. Each invocation owns exactly one destination. */
internal class PackReader(private val assets: AssetManager, private val mode: String) {
    private val catalog: JSONObject = JSONObject(String(bytes("$mode/manifest.json"))).apply {
        check(getInt("schema") == 1 && getString("id") == "corgi_explorer")
        check(getString("format") == if (mode == "A") "webp" else "replacement-strips")
    }.getJSONObject("stages")
    private fun bytes(name: String): ByteArray = assets.open(name).use { it.readBytes() }
    private fun checked(name: String, expected: String): ByteArray {
        val data: ByteArray = bytes(name)
        val hash: ByteArray = MessageDigest.getInstance("SHA-256").digest(data)
        require(hash.joinToString("") { (it.toInt() and 255).toString(16).padStart(2,'0') } == expected) { name }
        return data
    }
    private fun decode(data: ByteArray, isWebp: Boolean, isStrip: Boolean = false): Bitmap {
        val options: BitmapFactory.Options = BitmapFactory.Options().apply {
            inScaled = false
            inMutable = true
            inPremultiplied = !isWebp
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val image: Bitmap = requireNotNull(BitmapFactory.decodeByteArray(data,0,data.size,options))
        if (isWebp && !isStrip && image.hasAlpha()) premultiply(image)
        return image
    }
    // Platform WebP and PNG decoders may round translucent colors differently.
    // Feed the straight WebP values to Skia in bounded batches, before exposing the bitmap.
    private fun premultiply(image: Bitmap) {
        val width: Int = image.width
        val buffer: IntArray = IntArray(width*16)
        for (y in 0 until image.height step 16) {
            val rows: Int = minOf(16,image.height-y)
            image.setPremultiplied(false)
            image.getPixels(buffer,0,width,0,y,width,rows)
            image.setPremultiplied(true)
            image.setPixels(buffer,0,width,0,y,width,rows)
        }
    }
    private fun part(spec: JSONObject, isStrip: Boolean = false): Bitmap =
        decode(checked("$mode/"+spec.getString("file"),spec.getString("sha256")),true,isStrip)
    private fun stage(age: String): JSONObject = catalog.getJSONObject(when (age) {
        "bebe" -> "baby"
        "adulto" -> "adult"
        else -> error(age)
    })
    fun icon(age: String): Bitmap = part(stage(age).getJSONObject("icon"))
    fun load(age: String, name: String, source: String = age): Bitmap {
        val spec: JSONObject = stage(age).getJSONObject("sheets").getJSONObject(name)
        checked("$age-$name.json",spec.getString("specSha256"))
        val parts: org.json.JSONArray = spec.getJSONArray("parts")
        require(parts.length() == if (mode=="A") 1 else ROWS)
        val output: Bitmap = if (mode=="A") part(parts.getJSONObject(0))
            else decode(checked("$source-$name.png",spec.getString("baseSha256")),false)
        check(output.width == WIDTH && output.height == ROWS*SIDE)
        if (mode=="A") return output
        try {
            val block: IntArray = IntArray(WIDTH*16)
            val changes: IntArray = IntArray(block.size)
            for (row in 0 until ROWS) {
                val strip: Bitmap = part(parts.getJSONObject(row),true)
                try { applyStrip(output,strip,row,block,changes) } finally { strip.recycle() }
            }
            return output
        } catch (error: Throwable) {
            output.recycle()
            throw error
        }
    }
    // Direct replacement, equivalent to SRC, without issuing one Canvas call per scanline span.
    // Read straight WebP bytes. Only the final setPixels call premultiplies the result.
    private fun applyStrip(output: Bitmap,strip: Bitmap,row: Int,block: IntArray,changes: IntArray) {
        require(strip.width == WIDTH && strip.height == SIDE)
        val rows: Int = block.size / WIDTH
        for (y in 0 until SIDE step rows) {
            val top: Int = row*SIDE+y
            output.getPixels(block,0,WIDTH,0,top,WIDTH,rows)
            strip.getPixels(changes,0,WIDTH,0,y,WIDTH,rows)
            for (i in changes.indices) {
                val value: Int = changes[i]
                when (value ushr 24) {
                    0 -> continue
                    1 -> block[i] = 0
                    else -> block[i] = value
                }
            }
            output.setPixels(block,0,WIDTH,0,top,WIDTH,rows)
        }
    }
}
