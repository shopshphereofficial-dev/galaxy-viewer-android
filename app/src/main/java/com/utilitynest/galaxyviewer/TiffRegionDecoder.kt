package com.utilitynest.galaxyviewer

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Point
import android.graphics.Rect
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.davemorrissey.labs.subscaleview.decoder.ImageRegionDecoder

class TiffRegionDecoder : ImageRegionDecoder {
    private var descriptor: ParcelFileDescriptor? = null
    private var handle: Long = 0L

    override fun init(context: Context, uri: Uri): Point {
        recycle()
        descriptor = context.contentResolver.openFileDescriptor(uri, "r")
            ?: throw IllegalArgumentException("Cannot open selected TIFF")
        val fdPath = "/proc/self/fd/${descriptor!!.fd}"
        handle = nativeOpen(fdPath)
        if (handle == 0L) {
            recycle()
            throw IllegalArgumentException("Unsupported or damaged TIFF/BigTIFF file")
        }
        val dimensions = nativeDimensions(handle)
        if (dimensions == null || dimensions.size < 2 || dimensions[0] <= 0 || dimensions[1] <= 0) {
            recycle()
            throw IllegalArgumentException("Could not read TIFF dimensions")
        }
        return Point(dimensions[0], dimensions[1])
    }

    @Synchronized
    override fun decodeRegion(sRect: Rect, sampleSize: Int): Bitmap {
        check(handle != 0L) { "TIFF decoder is closed" }
        return nativeDecode(handle, sRect.left, sRect.top, sRect.right, sRect.bottom,
            sampleSize.coerceAtLeast(1))
            ?: throw IllegalStateException("Could not decode this TIFF region")
    }

    @Synchronized
    override fun isReady(): Boolean = handle != 0L

    @Synchronized
    override fun recycle() {
        if (handle != 0L) {
            nativeClose(handle)
            handle = 0L
        }
        try { descriptor?.close() } catch (_: Exception) {}
        descriptor = null
    }

    private external fun nativeOpen(path: String): Long
    private external fun nativeDimensions(handle: Long): IntArray?
    private external fun nativeDecode(handle: Long, left: Int, top: Int, right: Int,
                                       bottom: Int, sample: Int): Bitmap?
    private external fun nativeClose(handle: Long)

    companion object {
        init { System.loadLibrary("galaxytiff") }
    }
}
