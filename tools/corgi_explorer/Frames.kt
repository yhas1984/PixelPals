package com.pixelpals.qa.explorerphase2

import android.content.res.AssetManager
import android.graphics.*
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.*
import com.pixelpals.app.feature.overlay.behavior.PetAtlasSpec
import org.json.JSONObject
import java.io.PrintWriter
import kotlin.math.*

internal const val CELL: Int = 256
internal val mainKeys: List<String> = listOf("M10","M11","M12","M13","M0","M20","M21","M22","C16","C17","C18","C19")
internal val extraKeys: List<String> = listOf("M15","M16","M17","M18","M19","M2","M3","M0","C8","C9","C10","C11")
internal val motionKeys: List<String> = listOf("M1","M4","M5","M6","M7","M8","M9","M14","C0","C1","C2","C3")
internal val careKeys: List<String> = listOf("C4","C5","C6","C7","C12","C13","C14","C15","C20","C21","C22","C23")

internal class Frames(val assets: AssetManager, val stage: PetStage, val log: PrintWriter,
                      private val isFullAtlas: Boolean = false) {
    val name: String = if (stage == PetStage.BABY) "bebe" else "adulto"
    val plain: Map<Char,Bitmap> = mapOf('M' to load("$name-corgi_motion_v2"), 'C' to load("$name-care_v1"))
    val dressed: Map<Char,Bitmap> = plain.mapValues { Bitmap.createBitmap(it.value.width,it.value.height,Bitmap.Config.ARGB_8888) }
    val motion: PetAtlasSpec = spec("corgi_motion_v2")
    val care: PetAtlasSpec = spec("care_v1")
    val idle: CorgiIdle = CorgiIdle(stage)
    private val body: BodyLanguage
    private val original: BodyLanguage = requireNotNull(BodyLanguage.load(PetType.CORGI,stage,motion,plain.getValue('M')))
    fun mesh(wear: Boolean): BodyLanguage = if(wear) body else original
    init {
        require(motion.clip("walk")?.frames==listOf(10,11,12,13))
        require(motion.clip("walk")?.frameDurationMs==130)
        require(care.clip("pet")?.frames==listOf(8,9,10,9,10,11))
        require(care.clip("pet")?.frameDurationMs==500)
        prepare(mainKeys,"main")
        prepare(extraKeys,"extra")
        if (isFullAtlas) completeAtlases()
        body = requireNotNull(BodyLanguage.load(PetType.CORGI,stage,motion,dressed.getValue('M')))
    }
    private fun completeAtlases() {
        val keys: List<String> = mainKeys + extraKeys.filterNot { it == "M0" } + motionKeys + careKeys
        val expected: List<String> = List(motion.frameCount) { "M$it" } + List(care.frameCount) { "C$it" }
        check(keys.sorted() == expected.sorted())
        prepare(motionKeys,"motion")
        prepare(careKeys,"care")
    }
    private fun load(id: String): Bitmap = assets.open("$id.png").use { requireNotNull(BitmapFactory.decodeStream(it)) }
    private fun spec(id: String): PetAtlasSpec = assets.open("$name-$id.json").bufferedReader().use {
        PetAtlasSpec.fromJson(JSONObject(it.readText()))
    }
    private fun prepare(keys: List<String>, suffix: String) {
        val sheet: Bitmap = load("look-$name-$suffix")
        val side: Int = sheet.width / 4
        require(side*4 == sheet.width && side*3 == sheet.height)
        keys.forEachIndexed { index, key ->
            if (suffix=="extra" && key=="M0") return@forEachIndexed
            val rect: Rect = region(key.drop(1).toInt(),CELL)
            val source: Rect = region(index,side)
            val base: Bitmap = plain.getValue(key.first())
            val draw: Bitmap = dressed.getValue(key.first())
            val template: IntArray = pixels(base,rect)
            val rendered: IntArray = if (stage == PetStage.BABY && key in listOf("M1", "M9")) {
                val idle: Rect = region(0, CELL)
                check(template.contentEquals(pixels(base, idle)))
                pixels(draw, idle)
            } else align(template,sheet,source,key)
            if (key=="M18" || key=="M19") freezeBlink(draw,template,rendered)
            draw.setPixels(rendered,0,CELL,rect.left,rect.top,CELL,CELL)
            verify(key,template,pixels(draw,rect))
        }
        sheet.recycle()
    }
    // Reuse the seated frame outside the lens area: a blink must not move the pocket or ears.
    private fun freezeBlink(draw: Bitmap,base: IntArray,rendered: IntArray) {
        val open: IntArray = pixels(draw,region(17,CELL))
        val eyes: Rect = if(stage==PetStage.BABY) Rect(104,108,205,172) else Rect(135,99,211,149)
        for(i in rendered.indices) {
            if(!eyes.contains(i%CELL,i/CELL) && Color.alpha(base[i])==Color.alpha(open[i])) rendered[i]=open[i]
        }
    }
    private fun align(base: IntArray, sheet: Bitmap, source: Rect, key: String): IntArray {
        val art: Rect = bounds(pixels(sheet,source),source.width(),115)
        val target: Rect = bounds(base,CELL,115)
        art.offset(source.left,source.top)
        val scratch: Bitmap = Bitmap.createBitmap(CELL,CELL,Bitmap.Config.ARGB_8888)
        Canvas(scratch).drawBitmap(sheet,art,target,Paint(Paint.FILTER_BITMAP_FLAG))
        val rgb: IntArray = pixels(scratch,Rect(0,0,CELL,CELL))
        scratch.recycle()
        return IntArray(base.size) { i ->
            val x: Int = i%CELL
            val y: Int = i/CELL
            val coverage: Float = ((Color.alpha(rgb[i])-150)/100f).coerceIn(0f,1f)
            val weight: Float = coverage * zone(key,x,y)
            if (Color.alpha(base[i])<220 || weight==0f) base[i] else mix(base[i],rgb[i],weight)
        }
    }
    // Preserve original contacts, stride, facial outlines and external alpha.
    private fun zone(key: String,x: Int,y: Int): Float {
        if (key in motionKeys || key in careKeys) return costumeCoverage(key,x,y,stage)
        val end: Int = when (key) {
            "M10","M11","M12","M13" -> if (name=="adulto") 213 else 211
            "M3" -> when {
                x <= 115 -> 208
                isFullAtlas && stage == PetStage.BABY -> 242
                else -> 229
            }
            "M2" -> 221
            "C17","C18","C19" -> 239
            "C16" -> 218
            else -> 228
        }
        val puppy: Boolean = stage==PetStage.BABY
        val top: Int = when(key) {
            "M10","M11","M12","M13" -> if(puppy) 82 else 66
            "C17","C18","C19" -> 85
            "M3" -> 130
            "C10" -> 12
            "M2","C8","C9","C11","C16" -> 55
            else -> if(puppy) 99 else 86
        }
        val tail: Int = when(key) {
            "M10","M11","M12","M13" -> if(puppy) 73 else 66
            "M0","M20","M21","M15","M16" -> if(puppy) 75 else 62
            else -> 45
        }
        return ((end-y)/9f).coerceIn(0f,1f) * ((y-top)/12f).coerceIn(0f,1f) * ((x-tail)/7f).coerceIn(0f,1f)
    }
    private fun mix(a: Int,b: Int,t: Float): Int {
        fun channel(i: Int,j: Int): Int = (i+(j-i)*t).roundToInt()
        return Color.argb(Color.alpha(a),channel(Color.red(a),Color.red(b)),channel(Color.green(a),Color.green(b)),channel(Color.blue(a),Color.blue(b)))
    }
    private fun verify(key: String,base: IntArray,result: IntArray) {
        val changed: Int = base.indices.count { base[it]!=result[it] }
        val mismatch: Int = base.indices.count { Color.alpha(base[it])!=Color.alpha(result[it]) }
        val edge: Int = base.indices.count { i ->
            (i%CELL==0 || i%CELL==CELL-1 || i/CELL==0 || i/CELL==CELL-1) && Color.alpha(result[i])!=0
        }
        val bottom: Int = bounds(base,CELL,12).bottom
        val delta: Int = bounds(result,CELL,12).bottom-bottom
        log.println("$name,$key,$changed,$mismatch,$edge,$bottom,$delta")
        check(changed>3500 && mismatch==0 && edge==0 && delta==0) { "$name $key $changed $mismatch $edge $delta" }
    }
}

internal fun region(index: Int,side: Int): Rect = Rect(index%4*side,index/4*side,(index%4+1)*side,(index/4+1)*side)
private fun pixels(sheet: Bitmap,rect: Rect): IntArray = IntArray(rect.width()*rect.height()).also {
    sheet.getPixels(it,0,rect.width(),rect.left,rect.top,rect.width(),rect.height())
}
private fun bounds(data: IntArray,size: Int,threshold: Int): Rect {
    val rect: Rect = Rect(size,size,0,0)
    data.forEachIndexed { index,color ->
        if (Color.alpha(color)>threshold) {
            val x: Int = index%size
            val y: Int = index/size
            rect.left=minOf(rect.left,x)
            rect.top=minOf(rect.top,y)
            rect.right=maxOf(rect.right,x+1)
            rect.bottom=maxOf(rect.bottom,y+1)
        }
    }
    require(!rect.isEmpty)
    return rect
}
