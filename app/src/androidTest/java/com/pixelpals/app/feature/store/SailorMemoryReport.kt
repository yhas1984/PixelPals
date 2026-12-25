package com.pixelpals.app.feature.store

import android.os.Debug
import android.view.View
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Sample the attached host after the same settle period and GC in every run. */
internal class SailorMemoryReport(file: File) {
    private val output: File = file.apply {
        writeText("stage,pass,host,bitmap_kib,pss_kib,native_kib,graphics_kib\n")
    }

    suspend fun record(view: View, key: String, bitmapBytes: () -> Int) {
        delay(700)
        withContext(Dispatchers.IO) {
            Runtime.getRuntime().gc()
            System.runFinalization()
            Runtime.getRuntime().gc()
        }
        delay(400)
        val kib: Int = withContext(Dispatchers.Main) {
            check(view.isAttachedToWindow && view.isShown && view.isHardwareAccelerated) { key }
            bitmapBytes() / 1024
        }
        withContext(Dispatchers.IO) {
            val info: Debug.MemoryInfo = Debug.MemoryInfo().also { Debug.getMemoryInfo(it) }
            val native: Long = Debug.getNativeHeapAllocatedSize() / 1024
            val graphics: String = info.getMemoryStat("summary.graphics") ?: ""
            output.appendText("$key,$kib,${info.totalPss},$native,$graphics\n")
        }
    }
}
