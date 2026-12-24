package com.pixelpals.qa.gingercoquette3

import android.content.res.AssetManager
import android.graphics.*
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.qa.gingercoquette2.*
import org.json.JSONObject
import java.io.*

internal fun Bitmap.write(file: File, jpeg: Boolean = false) {
    file.outputStream().buffered().use {
        check(compress(if (jpeg) Bitmap.CompressFormat.JPEG else Bitmap.CompressFormat.PNG, 94, it))
    }
}

internal data class Clip(val id: String, val frames: List<Int>, val ms: Int, val loop: Boolean) {
    fun at(seconds: Float): Int {
        val n = (seconds * 1000 / ms).toInt()
        return frames[if (loop) n % frames.size else n.coerceAtMost(frames.lastIndex)]
    }
}

internal fun AssetManager.load(path: String) = open(path).use { requireNotNull(BitmapFactory.decodeStream(it)) }
private fun AssetManager.readClips(path: String): List<Clip> {
    val clips = open(path).bufferedReader().use { JSONObject(it.readText()) }.getJSONArray("clips")
    return (0 until clips.length()).map {
        val c = clips.getJSONObject(it)
        val frames = c.getJSONArray("frames")
        Clip(c.getString("id"), List(frames.length()) { j -> frames.getInt(j) },
            c.getInt("frameDurationMs"), c.getBoolean("loop"))
    }
}

// Coordinates relative to the cell, with an exclusive bottom and right.
private fun Bitmap.bounds(src: Rect, threshold: Int = 38): Rect {
    val w = src.width()
    val px = IntArray(w * src.height())
    getPixels(px, 0, w, src.left, src.top, w, src.height())
    val box = Rect()
    px.forEachIndexed { i, c ->
        if ((c ushr 24) > threshold) box.union(i%w, i/w, i%w+1, i/w+1)
    }
    check(!box.isEmpty)
    return box
}

internal class Atlas(val stage: PetStage, val assets: AssetManager) {
    val native = Frames(stage, assets, PrintWriter(StringWriter()))
    val name = native.name
    val growth = PetArtworkScale.growthScale(PetType.GINGER, stage)
    val motion = assets.readClips("$name.json").associateBy { it.id }
    val care = assets.readClips("$name-care.json")
    val originalCare = assets.load("$name-care.png")
    val poses = native.poses
    val boxes = mutableMapOf<String, Rect>()
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val targets = mutableMapOf<String, Int>()

    // Keep silhouettes undistorted. Measure the flight clearance independently for each age.
    private fun register(sheet: Bitmap, cols: Int, rows: Int, slot: Int, key: String) {
        val x = slot % cols
        val y = slot / cols
        val src = Rect(x*sheet.width/cols, y*sheet.height/rows,
                       (x+1)*sheet.width/cols, (y+1)*sheet.height/rows)
        val art = sheet.bounds(src)
        val index = key.drop(1).toInt()
        val isCare = key.startsWith("C")
        val side = if (isCare) 256 else CELL
        val ref = cell(index, side)
        // The top strip in some base cells belongs to the previous row.
        val inset = if (isCare) 0 else 16
        ref.top += inset
        val base = (if (isCare) originalCare else native.original).bounds(ref)
        base.offset(0, inset)
        val bottom = when {
            isCare -> 238
            key == "M12" -> base.bottom
            else -> 368
        }
        targets[key] = bottom
        // The corrected grooming pose should keep the sitting camera of phase 2.
        val seat = if (key == "M1") poses.getValue("M0").bounds(cell(0)) else null
        val scale = minOf((seat ?: base).height().toFloat()/art.height(), (side-16f)/art.width(),
            (bottom-8f)/art.height())
        val half = art.width()*scale/2
        val center = (seat ?: base).exactCenterX().coerceIn(half+7, side-half-7)
        val dest = RectF(0f,0f,src.width()*scale,src.height()*scale)
        dest.offset(center-art.exactCenterX()*scale,bottom-art.bottom*scale)
        val image = Bitmap.createBitmap(side,side,Bitmap.Config.ARGB_8888)
        val canvas = Canvas(image)
        canvas.drawBitmap(sheet,src,dest,paint)
        val delta = bottom-image.bounds(cell(0,side)).bottom
        if (delta != 0) {
            image.eraseColor(Color.TRANSPARENT)
            dest.offset(0f,delta.toFloat())
            canvas.drawBitmap(sheet,src,dest,paint)
        }
        // Generated sheets contain faint alpha noise across the empty background.
        // Never allow a visible contour to be trimmed by the outer gutter.
        val pixels = IntArray(side*side)
        image.getPixels(pixels,0,side,0,0,side,side)
        for (i in pixels.indices) {
            val alpha = pixels[i] ushr 24
            val gutter = i%side !in 4 until side-4 || i/side !in 4 until side-4
            check(!gutter || alpha <= 38) { "$name $key exceeds safe area" }
            if (alpha <= 8 || gutter) pixels[i] = 0
        }
        image.setPixels(pixels,0,side,0,0,side,side)
        poses[key] = image
    }

    fun prepare(dir: File, log: PrintWriter) {
        val seated = assets.load("coquette-$name.png")
        register(seated,3,2,1,"M1")
        if (!native.baby) {
            register(seated,3,2,5,"M2")
            poses["M22"] = poses.remove("T22")!!
            poses["M23"] = poses.remove("T23")!!
        }
        seated.recycle()
        val jump = assets.load("arte-salto.png")
        for (i in 0..7) register(jump,4,4,i + if (native.baby) 0 else 8,"M${8+i}")
        jump.recycle()
        for (part in 1..2) {
            val sheet = assets.load("arte-$name-$part.png")
            for (i in 0..11) register(sheet,4,3,i,"C${12*(part-1)+i}")
            if (!native.baby && part == 1) register(sheet,4,3,4,"M3")
            sheet.recycle()
        }
        fun pack(prefix: String, count: Int, side: Int, suffix: String, first: Int = 0) {
            val cols = minOf(4,count)
            val sheet = Bitmap.createBitmap(side*cols,side*((count+cols-1)/cols),Bitmap.Config.ARGB_8888)
            val canvas = Canvas(sheet)
            repeat(count) { i ->
                val key = prefix + (first+i)
                val image = poses.getValue(key)
                val area = cell(0,side)
                val box = image.bounds(area)
                boxes[key] = box
                val goal = targets[key] ?: 368
                val all = image.bounds(area,0)
                val gap = minOf(all.left,all.top,side-all.bottom,side-all.right)
                check(box.bottom == goal && gap >= 4) { "$name $key $box goal=$goal all=$all" }
                log.println("$name,$key,${box.left},${box.top},${box.right},${box.bottom},$goal,$gap")
                canvas.drawBitmap(image,area,cell(i,side,cols),null)
            }
            sheet.write(File(dir,"$name-$suffix.png"))
            sheet.recycle()
        }
        pack("M", if (native.baby) 19 else 24, CELL, "movimiento")
        pack("C", 24, 256, "cuidados")
        if (native.baby) pack("T", 2, CELL, "giro", 22)
    }
}
