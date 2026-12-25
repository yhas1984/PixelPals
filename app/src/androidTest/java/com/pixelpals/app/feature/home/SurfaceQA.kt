package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.HardwareRenderer
import android.graphics.RenderNode
import android.graphics.PixelFormat
import android.media.ImageReader
import android.os.SystemClock

@android.annotation.TargetApi(29)
internal class SurfaceQA(private val width: Int, private val height: Int): AutoCloseable {
    private val reader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 3)
    private val packed by lazy { java.nio.ByteBuffer.allocate(width * height * 4) }
    private fun renderer() = HardwareRenderer().apply {
        setSurface(reader.surface)
        isOpaque = true
    }
    private var renderer = renderer()
    fun render(draw: (Canvas) -> Unit): Bitmap {
        val node = RenderNode("pixelpals-qa")
        node.setPosition(0, 0, width, height)
        val canvas = node.beginRecording()
        check(canvas.isHardwareAccelerated)
        try { draw(canvas) } finally { node.endRecording() }
        repeat(3) { attempt ->
            if (attempt != 0) {
                renderer.destroy()
                renderer = renderer()
            }
            renderer.start()
            renderer.setContentRoot(node)
            val result = renderer.createRenderRequest().setVsyncTime(System.nanoTime()).setWaitForPresent(true).syncAndDraw()
            val deadline = SystemClock.elapsedRealtime() + 250
            do {
                reader.acquireNextImage()?.use {
                    val plane = it.planes.first()
                    val stride = width * 4
                    check(plane.pixelStride == 4 && plane.rowStride >= stride)
                    val src = plane.buffer
                    val pixels = if (plane.rowStride == stride) src else {
                        packed.clear()
                        repeat(height) { y ->
                            val offset = y * plane.rowStride
                            src.limit(offset + stride).position(offset)
                            packed.put(src)
                        }
                        packed.rewind()
                        packed
                    }
                    return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
                        copyPixelsFromBuffer(pixels)
                    }
                }
                SystemClock.sleep(4)
            } while (SystemClock.elapsedRealtime() < deadline)
            check(attempt < 2) { "HWUI result=$result enabled=${HardwareRenderer.isDrawingEnabled()}" }
        }
        error("No image")
    }
    override fun close() {
        renderer.destroy()
        reader.close()
    }
}
