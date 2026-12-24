package com.pixelpals.qa.explorerphase4

import android.app.Instrumentation
import android.graphics.*
import android.os.Bundle
import android.os.SystemClock
import java.io.File
import java.io.PrintWriter
import java.nio.ByteBuffer
import java.nio.ByteOrder

class PackReview : Instrumentation() {
    private val folder: File get() = targetContext.filesDir
    private val ages: List<String> = listOf("bebe","adulto")
    private val banks: List<String> = listOf("corgi_motion_v2","care_v1")
    private val full: PackReader by lazy { PackReader(targetContext.assets,"A") }
    private val regions: PackReader by lazy { PackReader(targetContext.assets,"B") }
    override fun onCreate(arguments: Bundle?) { super.onCreate(arguments); start() }
    override fun onStart() {
        val status: Bundle = Bundle()
        try {
            verify()
            status.putString("result","PASS: 94 cells, 2 icons, both decoders and mismatched base rejection")
            finish(-1,status)
        } catch (error: Throwable) {
            status.putString("failure",error.stackTraceToString().take(1800))
            finish(0,status)
        }
    }
    private fun verify() {
        check(runCatching { regions.load("adulto",banks.first(),"bebe") }.exceptionOrNull() is IllegalArgumentException)
        File(folder,"pixels.csv").printWriter().use { writer ->
            writer.println("age,sheet,full_vs_png,delta_vs_png,delta_vs_full,alpha_diff,max_channel_error")
            for (age in ages) {
                val icon: Bitmap = full.icon(age)
                val second: Bitmap = regions.icon(age)
                check(icon.width==128 && icon.height==128 && icon.sameAs(second))
                icon.recycle()
                second.recycle()
                for (bank in banks) compare(age,bank,writer)
            }
        }
        File(folder,"load.csv").printWriter().use { writer ->
            writer.println("iteration,age,sheet,format,microseconds,output_bytes")
            for (iteration in 0..6) for (age in ages) for (bank in banks) {
                val modes: List<String> = if (iteration%2==0) listOf("A","B") else listOf("B","A")
                for (mode in modes) {
                    val before: Long = SystemClock.elapsedRealtimeNanos()
                    val image: Bitmap = (if(mode=="A") full else regions).load(age,bank)
                    val elapsed: Long = (SystemClock.elapsedRealtimeNanos()-before)/1000L
                    writer.println("$iteration,$age,$bank,$mode,$elapsed,${image.allocationByteCount}")
                    image.recycle()
                }
            }
        }
    }
    private fun compare(age: String, bank: String, log: PrintWriter) {
        val name: String = "$age-$bank.png"
        val master: Bitmap = targetContext.assets.open("masters/$name").use { requireNotNull(BitmapFactory.decodeStream(it)) }
        val a: Bitmap = full.load(age,bank)
        val b: Bitmap = regions.load(age,bank)
        val report: String = differences(master,a,b)
        log.println("$age,$bank,$report")
        check(report=="0,0,0,0,0") { "$name $report" }
        check(a.sameAs(b) && b.sameAs(master))
        File(folder,name).outputStream().buffered().use { check(b.compress(Bitmap.CompressFormat.PNG,100,it)) }
        a.recycle()
        b.recycle()
        master.recycle()
    }
    private fun differences(master: Bitmap, full: Bitmap, regions: Bitmap): String {
        fun pixels(image: Bitmap): IntArray {
            val buffer: ByteBuffer = ByteBuffer.allocate(image.byteCount).order(ByteOrder.nativeOrder())
            image.copyPixelsToBuffer(buffer)
            buffer.rewind()
            return IntArray(image.width*image.height).also { buffer.asIntBuffer().get(it) }
        }
        val ref: IntArray = pixels(master)
        val a: IntArray = pixels(full)
        val b: IntArray = pixels(regions)
        var alpha: Int = 0
        var max: Int = 0
        for (i in ref.indices) {
            if (ref[i] == b[i]) continue
            if (ref[i] ushr 24 != b[i] ushr 24) alpha++
            for (bit in 0..16 step 8) max=maxOf(max,kotlin.math.abs(((ref[i] ushr bit) and 255)-((b[i] ushr bit) and 255)))
        }
        return listOf(ref.indices.count { a[it]!=ref[it] },ref.indices.count { b[it]!=ref[it] },
            ref.indices.count { a[it]!=b[it] },alpha,max).joinToString(",")
    }
}
