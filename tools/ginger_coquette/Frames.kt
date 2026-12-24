package com.pixelpals.qa.gingercoquette2

import android.content.res.AssetManager
import android.graphics.*
import com.pixelpals.app.core.stage.PetStage
import java.io.PrintWriter
import org.json.JSONObject

internal const val CELL = 384
internal fun cell(k: Int, side: Int = CELL, cols: Int = 4) =
    Rect(k%cols*side, k/cols*side, (k%cols+1)*side, (k/cols+1)*side)

// Align individual drawings to their ground contact before playing the motion.
internal class Frames(val stage: PetStage, val assets: AssetManager, val log: PrintWriter) {
    val baby = stage == PetStage.BABY
    val name = if (baby) "bebe" else "adulta"
    private fun load(id: String) = assets.open("$id.png").use { requireNotNull(BitmapFactory.decodeStream(it)) }
    val original = load(name)
    val poses = linkedMapOf<String,Bitmap>()
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    init {
        val spec = assets.open("$name.json").bufferedReader().use { JSONObject(it.readText()) }
        check(spec.getInt("frameCount") == if (baby) 19 else 24)
        check(spec.getInt("frameWidth")==CELL && spec.getInt("columns")==4 && spec.getJSONObject("pivot").getInt("y")==368)
        val clips = spec.getJSONArray("clips")
        val walk = (0 until clips.length()).map { clips.getJSONObject(it) }.single { it.getString("id")=="walk" }
        check(walk.getJSONArray("frames").toString()=="[4,5,6,7]")
        val main = load("arte-$name")
        require(main.width==1448 && main.height==1086)
        fun pose(k:Int, frame:Int, height:Int, dx:Int=0) = prepare("M$frame",main,cell(k,362),height,dx)
        // Match the breastbone across the four strides. Hierarchy and footfall stay fixed.
        val corrections = if (baby) listOf(4,4,0,1) else listOf(0,0,1,-1)
        for (i in 0..3) pose(i,4+i,if (baby) 294 else 284,corrections[i])
        if (baby) {
            pose(4,0,352)
            pose(5,16,317)
            pose(6,17,309)
            pose(7,18,297)
            pose(8,2,248)
            pose(9,3,325)
        } else {
            val seated = load("coquette-adulta")
            prepare("M0",seated,cell(0,512,3),344)
            seated.recycle()
            pose(4,16,311)
            pose(5,17,300)
            pose(6,18,282)
            pose(9,19,242)
            pose(11,21,224)
            pose(10,20,224)
        }
        main.recycle()
        val turn = load("arte-giro")
        require(turn.width==1536 && turn.height==1024)
        val row = if (baby) 0 else 3
        // Use the same three-quarter pose on exit with reversed orientation.
        prepare("T22",turn,cell(row,512,3),if (baby) 301 else 286)
        prepare("T23",turn,cell(row+1,512,3),if (baby) 304 else 290,12)
        turn.recycle()
    }

    private fun bounds(bitmap:Bitmap, area:Rect, threshold:Int):Rect {
        val w = area.width()
        val px = IntArray(w*area.height())
        bitmap.getPixels(px,0,w,area.left,area.top,w,area.height())
        val box=Rect()
        px.forEachIndexed { i,c ->
            if ((c ushr 24)>threshold) box.union(i%w,i/w,i%w+1,i/w+1)
        }
        check(!box.isEmpty)
        box.offset(area.left,area.top)
        return box
    }

    private fun prepare(key:String, sheet:Bitmap, src:Rect, height:Int, dx:Int=0) {
        val input = bounds(sheet,src,38)
        val bitmap = Bitmap.createBitmap(CELL,CELL,Bitmap.Config.ARGB_8888)
        val scale = height.toFloat()/input.height()
        val offset = CELL/2f+dx-(input.exactCenterX()-src.left)*scale
        val top = 368-(input.bottom-src.top)*scale
        val target = RectF(offset,top,offset+src.width()*scale,top+src.height()*scale)
        val canvas = Canvas(bitmap)
        canvas.clipRect(4,4,CELL-4,CELL-4)
        canvas.drawBitmap(sheet,src,target,paint)
        val area = cell(0)
        // The rasterizer may round a subpixel sole up or down. Snap the output contact once.
        val correction = 368-bounds(bitmap,area,38).bottom
        if (correction != 0) {
            bitmap.eraseColor(Color.TRANSPARENT)
            target.offset(0f,correction.toFloat())
            canvas.drawBitmap(sheet,src,target,paint)
        }
        // Only the eyelids should move at the end of the curled rest transition.
        if(key=="M20") {
            val asleep=poses.getValue("M21")
            val open=Bitmap.createBitmap(bitmap,60,185,195,142)
            canvas.drawBitmap(asleep,area,area,Paint().apply { xfermode=PorterDuffXfermode(PorterDuff.Mode.SRC) })
            // Register the open eyelids against the sleeping muzzle. Feather into the fur.
            val eyePaint=Paint()
            for ((x,y,radius) in listOf(Triple(129,287,50),Triple(205,259,34))) {
                val iris=Bitmap.createBitmap(radius*2,radius*2,Bitmap.Config.ARGB_8888)
                val layer=Canvas(iris)
                layer.drawBitmap(open,(60+radius-x).toFloat(),(192+radius-y).toFloat(),null)
                eyePaint.shader=RadialGradient(radius.toFloat(),radius.toFloat(),radius.toFloat(),
                    intArrayOf(Color.BLACK,Color.BLACK,Color.TRANSPARENT),floatArrayOf(0f,.65f,1f),Shader.TileMode.CLAMP)
                eyePaint.xfermode=PorterDuffXfermode(PorterDuff.Mode.DST_IN)
                layer.drawPaint(eyePaint)
                canvas.drawBitmap(iris,(x-radius).toFloat(),(y-radius).toFloat(),null)
                iris.recycle()
            }
            open.recycle()
        }
        val visible = bounds(bitmap,area,38)
        val prev = if(key.startsWith("M")) {
            val r = cell(key.drop(1).toInt())
            bounds(original,r,38).bottom-r.top
        } else null
        val margin = minOf(visible.left,visible.top,CELL-visible.right,CELL-visible.bottom)
        check(margin>=4 && visible.bottom==368 && Rect(4,4,CELL-4,CELL-4).contains(bounds(bitmap,area,0))) {
            "$name $key $visible"
        }
        log.println("$name,$key,$height,$margin,${prev?:""},${visible.bottom}")
        poses[key] = bitmap
    }
}
