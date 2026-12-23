package com.pixelpals.app.core.visuals

import android.graphics.Bitmap
import android.graphics.Color

/** Enclosed pockets missed by the exterior flood fill. Source coordinates exclude the eyes and crest. */
internal object MokiMatte {
    private data class Gap(val frame: Int, val left: Int, val top: Int, val right: Int, val bottom: Int)

    private val baby: List<Gap> = listOf(
        Gap(0, 255, 265, 311, 336), Gap(1, 248, 265, 302, 336), Gap(2, 244, 265, 298, 336),
        Gap(3, 235, 269, 289, 324), Gap(4, 34, 266, 97, 316), Gap(5, 73, 236, 135, 286),
        Gap(6, 60, 235, 125, 285), Gap(7, 49, 241, 110, 289), Gap(8, 45, 215, 98, 253),
        Gap(10, 132, 277, 176, 315), Gap(12, 233, 226, 280, 289), Gap(13, 264, 192, 324, 258),
        Gap(14, 26, 249, 57, 282), Gap(15, 54, 241, 74, 269), Gap(16, 255, 220, 305, 281),
    )
    private val adult: List<Gap> = listOf(
        Gap(0, 232, 232, 289, 296), Gap(1, 234, 233, 286, 296), Gap(2, 241, 236, 278, 286),
        Gap(12, 232, 232, 289, 296), Gap(14, 47, 277, 66, 303), Gap(15, 46, 274, 66, 301),
        Gap(16, 237, 237, 289, 289), Gap(16, 85, 247, 111, 305),
    )
    private val babyCare: List<Gap> = listOf(
        Gap(0, 181, 142, 225, 200), Gap(1, 175, 153, 218, 208), Gap(2, 175, 154, 219, 209),
        Gap(3, 171, 155, 217, 210), Gap(4, 172, 101, 218, 163), Gap(5, 43, 172, 75, 207),
        Gap(6, 175, 163, 220, 212), Gap(7, 165, 173, 217, 222), Gap(8, 176, 156, 215, 208),
        Gap(9, 173, 158, 213, 209), Gap(10, 179, 157, 219, 208), Gap(11, 173, 166, 213, 215),
        Gap(12, 176, 163, 216, 213), Gap(13, 174, 168, 213, 216), Gap(14, 189, 164, 227, 212),
        Gap(15, 174, 168, 213, 216), Gap(16, 175, 158, 216, 210), Gap(17, 181, 146, 220, 196),
        Gap(18, 205, 183, 217, 207), Gap(19, 208, 167, 225, 207), Gap(20, 176, 164, 216, 213),
        Gap(21, 170, 164, 211, 213), Gap(22, 174, 161, 215, 211), Gap(23, 173, 164, 214, 213),
    )
    private val adultCare: List<Gap> = listOf(
        Gap(0, 175, 121, 213, 182), Gap(1, 175, 149, 209, 200), Gap(1, 73, 192, 89, 218),
        Gap(2, 174, 152, 209, 203), Gap(3, 170, 146, 206, 200), Gap(4, 178, 113, 212, 173),
        Gap(5, 37, 162, 70, 208), Gap(6, 178, 148, 219, 201), Gap(7, 171, 150, 217, 203),
        Gap(8, 173, 138, 211, 195), Gap(9, 172, 146, 209, 200), Gap(9, 83, 191, 92, 217),
        Gap(10, 175, 154, 214, 207), Gap(11, 164, 147, 202, 202), Gap(12, 165, 149, 200, 201),
        Gap(13, 164, 156, 199, 205), Gap(14, 178, 147, 221, 203), Gap(15, 163, 151, 201, 203),
        Gap(16, 176, 159, 208, 205), Gap(17, 175, 158, 206, 204), Gap(19, 189, 165, 210, 208),
        Gap(20, 164, 147, 201, 200), Gap(21, 165, 146, 201, 200), Gap(22, 166, 145, 203, 199),
        Gap(23, 165, 148, 200, 200),
    )

    private fun gaps(path: String): List<Gap>? = when (path) {
        "pets/moki/moki_sheet_v1.png" -> adult
        "pets/moki/baby/moki_sheet_v1.png" -> baby
        "pets/moki/care_v1.png" -> adultCare
        "pets/moki/baby/care_v1.png" -> babyCare
        else -> null
    }

    fun supports(path: String): Boolean = gaps(path) != null

    fun clear(bitmap: Bitmap, path: String, sample: Int) {
        val regions: List<Gap> = gaps(path) ?: return
        val care: Boolean = path.endsWith("/care_v1.png")
        val cell: Int = if (care) 256 else 384
        val columns: Int = if (care) 4 else 5
        val rows: Int = if (care) 6 else 4
        if (sample !in 1..2 || bitmap.width * sample != cell * columns || bitmap.height * sample != cell * rows) return
        val buffer: IntArray = IntArray(regions.maxOf { (it.right - it.left) * (it.bottom - it.top) })
        val backing: BooleanArray = BooleanArray(buffer.size)
        val queue: IntArray = IntArray(buffer.size)
        for (area in regions) {
            val x: Int = (area.frame % columns * cell + area.left) / sample
            val y: Int = (area.frame / columns * cell + area.top) / sample
            val width: Int = (area.right + sample - 1) / sample - area.left / sample
            val height: Int = (area.bottom + sample - 1) / sample - area.top / sample
            bitmap.getPixels(buffer, 0, width, x, y, width, height)
            // A cream patch must extend across the coil. Exclude isolated skin highlights
            // and the thin, pale edges of coral markings next to the tail.
            backing.fill(false)
            for (i in 0 until width * height) {
                if (!backing[i] && isBacking(buffer[i])) {
                    val count = tracePatch(buffer, backing, queue, i, width, height)
                    if (count * sample * sample < 24) {
                        for (j in 0 until count) backing[queue[j]] = false
                    }
                }
            }
            for (i in 0 until width * height) {
                if (backing[i]) buffer[i] = Color.TRANSPARENT
                else if (i % width in 1 until width - 1 && i in width until width * (height - 1) &&
                    (backing[i - 1] || backing[i + 1] || backing[i - width] || backing[i + width])) {
                    buffer[i] = softenEdge(buffer[i])
                }
            }
            bitmap.setPixels(buffer, 0, width, x, y, width, height)
        }
    }

    private fun tracePatch(colors: IntArray, mask: BooleanArray, queue: IntArray,
                           start: Int, width: Int, height: Int): Int {
        var count: Int = 1
        var cursor: Int = 0
        queue[0] = start
        mask[start] = true
        while (cursor < count) {
            val current: Int = queue[cursor++]
            val x: Int = current % width
            val y: Int = current / width
            for (row in maxOf(0, y - 1)..minOf(height - 1, y + 1)) {
                for (col in maxOf(0, x - 1)..minOf(width - 1, x + 1)) {
                    val i: Int = row * width + col
                    if (mask[i] || !isBacking(colors[i])) continue
                    mask[i] = true
                    queue[count++] = i
                }
            }
        }
        return count
    }

    // The enclosed background is cream in the baby sheets and neutral white in the adult.
    // Fade mixed edge samples towards the teal outline instead of cutting a hard staircase.
    private fun isBacking(color: Int): Boolean {
        val red: Int = Color.red(color)
        val green: Int = Color.green(color)
        val blue: Int = Color.blue(color)
        // The warmest care gaps are cream (red up to 35 above green).
        // Coral markings on the back have a much stronger red component.
        return red >= 195 && blue >= 160 && green - red in -40..14 && green - blue in -15..60
    }

    private fun softenEdge(color: Int): Int {
        val red: Int = Color.red(color)
        val green: Int = Color.green(color)
        val blue: Int = Color.blue(color)
        if (red < 120 || blue < 115 || green - red !in -40..39 || green - blue > 66) return color
        val coverage: Int = maxOf(198 - red, (green - red - 14) * 3, 158 - blue).coerceIn(0, 78)
        if (coverage == 0) return Color.TRANSPARENT
        fun unblend(channel: Int): Int = (255 - (255 - channel) * 78 / coverage).coerceAtLeast(0)
        return Color.argb(Color.alpha(color) * coverage / 78, unblend(red), unblend(green), unblend(blue))
    }
}
