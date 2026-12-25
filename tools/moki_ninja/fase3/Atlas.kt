package com.pixelpals.qa.mokininja3

import android.content.res.AssetManager
import android.graphics.*
import com.pixelpals.app.core.domain.PetType.MOKI
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.MokiInsect
import com.pixelpals.app.core.visuals.MokiMatte
import java.io.PrintWriter
import org.json.JSONObject

internal fun AssetManager.load(path:String) = open(path).use {
    requireNotNull(BitmapFactory.decodeStream(it,null,BitmapFactory.Options().apply { inMutable=true }))
}

internal data class Clip(val frames:List<Int>,val ms:Int)

internal class Atlas(val stage:PetStage,assets:AssetManager,out:PrintWriter) {
    val baby = stage == PetStage.BABY
    val age = if(baby) "bebe" else "adulto"
    val growth = PetArtworkScale.growthScale(MOKI,stage)
    val bug = MokiInsect(stage)
    private val sources = listOf("M","C","movimiento","cuidados").map { assets.load("$it-$age.png") }
    val motion = clips(assets,"M")
    val care = clips(assets,"C")
    val boxes = mutableMapOf<String,Rect>()
    private val original = mutableMapOf<String,Rect>()
    private fun clips(assets:AssetManager,sheet:String):Map<String,Clip> {
        val json = assets.open("$sheet-$age.json").bufferedReader().use { JSONObject(it.readText()) }
        val entries = json.getJSONArray("clips")
        return (0 until entries.length()).associate {
            val clip = entries.getJSONObject(it)
            val frames = clip.getJSONArray("frames")
            clip.getString("id") to Clip(List(frames.length()){ frames.getInt(it) },clip.getInt("frameDurationMs"))
        }
    }

    fun draw(c:Canvas,paint:Paint,key:String,x:Float,floor:Float,size:Float,base:Boolean=false) {
        val care = key.startsWith("C")
        val n = if(care) 256 else 384
        val img = sources[(if(care) 1 else 0) + (if(base) 0 else 2)]
        val id = key.drop(1).toInt()
        val left = id % (img.width/n) * n
        val top = id / (img.width/n) * n
        val y = floor-size*(if(base) original else boxes).getValue(key).bottom/n
        c.drawBitmap(img,Rect(left,top,left+n,top+n),RectF(x-size/2,y,x+size/2,y+size),paint)
    }

    init {
        val folder = if(baby) "pets/moki/baby" else "pets/moki"
        MokiMatte.clear(sources[0],"$folder/moki_sheet_v1.png",1)
        MokiMatte.clear(sources[1],"$folder/care_v1.png",1)
        for ((sheet,img) in sources.withIndex()) {
            val isCare = sheet%2==1
            val base = sheet<2
            val n = if(isCare) 256 else 384
            val cols = if(isCare) 4 else 5
            val count = if(isCare) 24 else 20
            check(img.width==cols*n && img.height==count/cols*n)
            val pixels = IntArray(n*n)
            for(i in 0 until count) {
                val key = (if(isCare) "C" else "M")+i
                img.getPixels(pixels,0,n,i%cols*n,i/cols*n,n,n)
                val box=Rect()
                for((j,color) in pixels.withIndex()) {
                    val alpha = Color.alpha(color)
                    if(alpha==0) continue
                    val x=j%n
                    val y=j/n
                    if(!base) check(x in 4 until n-4 && y in 4 until n-4) { "$age $key edge $x $y" }
                    if(alpha>12) box.union(x,y,x+1,y+1)
                }
                check(!box.isEmpty)
                if(base) { original[key]=box; continue }
                boxes[key]=box
                val margin=minOf(box.left,box.top,n-box.right,n-box.bottom)
                check(margin>=8 && (!isCare || box.bottom==238)) { "$age $key $box" }
                if(key=="M14") {
                    val pixel = pixels[(bug.tipV*n).toInt()*n + (bug.tipU*n).toInt()]
                    check(Color.alpha(pixel)>220 && Color.red(pixel)>1.3f*Color.green(pixel)) {
                        "$age M14 insect anchor off tongue"
                    }
                }
                out.println(listOf(age,key,box.left,box.top,box.right,box.bottom,margin).joinToString(","))
            }
        }
        check(boxes.getValue("M13").right/384f+.045f < bug.tipU)
    }
}
