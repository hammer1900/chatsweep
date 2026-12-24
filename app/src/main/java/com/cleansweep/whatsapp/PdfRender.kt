package com.cleansweep.whatsapp

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import java.io.File
import kotlin.math.min

/**
 * In-app PDF preview using the platform PdfRenderer (no third-party parser).
 * Untrusted PDFs are parsed only after the user taps a PDF card or row, one
 * page at a time; page size is capped so a hostile PDF cannot allocate an
 * unbounded bitmap. Corrupt or password-protected files return null.
 */
object PdfRender {
    private const val MAX_WIDTH_PX = 1080
    private const val MAX_HEIGHT_PX = 4000

    fun pageCount(file: File): Int {
        var pfd: ParcelFileDescriptor? = null
        var renderer: PdfRenderer? = null
        return try {
            pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            renderer = PdfRenderer(pfd)
            renderer.pageCount
        } catch (e: Exception) {
            0
        } finally {
            runCatching { renderer?.close() }
            runCatching { pfd?.close() }
        }
    }

    fun renderPage(file: File, index: Int, targetWidthPx: Int = MAX_WIDTH_PX): Bitmap? {
        var pfd: ParcelFileDescriptor? = null
        var renderer: PdfRenderer? = null
        var page: PdfRenderer.Page? = null
        return try {
            pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            renderer = PdfRenderer(pfd)
            if (index !in 0 until renderer.pageCount) return null
            page = renderer.openPage(index)
            val widthScale = targetWidthPx.toFloat() / page.width.coerceAtLeast(1)
            val heightScale = MAX_HEIGHT_PX.toFloat() / page.height.coerceAtLeast(1)
            val scale = min(widthScale, heightScale)
            val width = (page.width * scale).toInt().coerceAtLeast(1)
            val height = (page.height * scale).toInt().coerceAtLeast(1)
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(Color.WHITE)
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            bitmap
        } catch (e: Exception) {
            null
        } finally {
            runCatching { page?.close() }
            runCatching { renderer?.close() }
            runCatching { pfd?.close() }
        }
    }
}
