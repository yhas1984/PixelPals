package com.pixelpals.qa.lumiastral3

import android.content.res.AssetManager
import android.graphics.*
import com.pixelpals.app.core.domain.PetType.LUMI
import com.pixelpals.app.core.motion.*
import com.pixelpals.app.core.stage.PetStage
import org.json.JSONObject
import java.io.PrintWriter

internal fun AssetManager.load(path:String) = open(path).use { requireNotNull(BitmapFactory.decodeStream(it)) }

internal class Atlas(val stage:PetStage, assets:AssetManager, out:PrintWriter) {
    val baby = stage == PetStage.BABY
    val age = if (baby) "bebe" else "adulto"
    val growth = PetArtworkScale.growthScale(LUMI,stage)
    private val sources = listOf("M","C","movimiento","cuidados").map { assets.load("$it-$age.png") }
    val motion = clips(assets,"M")
    val care = clips(assets,"C")
    val orbs = mutableMapOf<String,PointF>()
    private fun clips(assets:AssetManager, sheet:String):Map<String,LumiMotionClip> {
        val json = assets.open("$sheet-$age.json").bufferedReader().use { JSONObject(it.readText()) }
        val entries = json.getJSONArray("clips")
        return (0 until entries.length()).map {
            val clip = entries.getJSONObject(it)
            val frames = clip.getJSONArray("frames")
            LumiMotionClip(clip.getString("id"),List(frames.length()){ frames.getInt(it) },
                clip.getBoolean("loop"),clip.getInt("frameDurationMs") / 1000f)
        }.associateBy { it.id }
    }
    fun draw(c:Canvas, paint:Paint, key:String, x:Float, floor:Float, size:Float, base:Boolean=false) {
        val care = key.startsWith("C")
        val n = if (care) 256 else 384
        val pivot = if (care) 238f else 368f
        val img = sources[(if (care) 1 else 0) + (if (base) 0 else 2)]
        val id = key.drop(1).toInt()
        val left = id % (img.width/n) * n
        val top = id / (img.width/n) * n
        val y = floor-size*pivot/n
        c.drawBitmap(img,Rect(left,top,left+n,top+n),RectF(x-size/2,y,x+size/2,y+size),paint)
    }
    init {
        for (isCare in listOf(false,true)) {
            val image = sources[if (isCare) 3 else 2]
            val n = if (isCare) 256 else 384
            val cols = if (isCare) 4 else 8
            val floor = if (isCare) 238 else 368
            val count = if (isCare) 24 else 40
            check(image.width == cols*n && image.height == count/cols*n)
            val pixels = IntArray(n*n)
            for (i in 0 until count) {
                val key = (if(isCare) "C" else "M")+i
                image.getPixels(pixels,0,n,i%cols*n,i/cols*n,n,n)
                val box = Rect()
                val candidates = BooleanArray(n*n)
                val left = if (isCare) !baby && (i==14 || i>=20) else i in 4..11 || i in 16..23 || i in 28..31
                for ((j,color) in pixels.withIndex()) {
                    val alpha = Color.alpha(color)
                    if (alpha==0) continue
                    val x=j%n
                    val y=j/n
                    check(x in 4 until n-4 && y in 4 until n-4) { "$age $key edge $x $y" }
                    if (alpha>12) box.union(x,y,x+1,y+1)
                    val inTail = when {
                        key=="M14" -> false
                        key=="M34" || key=="M35" -> x>155 && y>266
                        left -> x<n*.42f
                        else -> x>n*.60f
                    }
                    val r=Color.red(color)
                    val g=Color.green(color)
                    val b=Color.blue(color)
                    if (inTail && alpha>128 && g>100 && b>115 && g>r*1.3f && b>r*1.3f)
                        candidates[j]=true
                }
                check(box.bottom in floor-1..floor) { "$age $key $box" }
                if (key!="M14") {
                    val orb = largestPatch(candidates,n)
                    check(orb.width() in n/16..n/5 && orb.height() in n/16..n/5) { "$age $key orb $orb" }
                    orbs[key]=PointF(orb.exactCenterX()/n,orb.exactCenterY()/n)
                }
                val margin=minOf(box.left,box.top,n-box.right,n-box.bottom)
                out.println(listOf(age,key,box.left,box.top,box.right,box.bottom,margin,
                    orbs[key]?.x ?: "",orbs[key]?.y ?: "").joinToString(","))
            }
        }
    }

    // The diadem, brooch and irises can all contain cyan highlights.
    private fun largestPatch(mask:BooleanArray, n:Int):Rect {
        var best = Rect()
        var area = 0
        val queue = IntArray(mask.size)
        val steps = intArrayOf(-n,n,-1,1)
        for (start in mask.indices) {
            if (!mask[start]) continue
            mask[start]=false
            val rect=Rect()
            queue[0]=start
            var head=0
            var end=1
            while (head<end) {
                val j=queue[head++]
                rect.union(j%n,j/n,j%n+1,j/n+1)
                // The four-pixel empty border was checked before the flood fill.
                for (offset in steps) if (mask[j+offset]) {
                    mask[j+offset]=false
                    queue[end++]=j+offset
                }
            }
            if (end>area) {
                area=end
                best=rect
            }
        }
        return best
    }
}
