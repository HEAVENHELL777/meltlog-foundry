package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.util.Log
import kotlin.math.max
import kotlin.math.roundToInt

private const val PDF_RENDER_TAG = "PdfPageRenderer"

/**
 * Renders Android content-Uri PDF pages into crisp white-backed Bitmaps using the platform
 * PdfRenderer API (zero extra dependencies, works with SAF OpenMultipleDocuments URIs).
 */
object PdfPageRenderer {

    const val DEFAULT_MAX_EDGE_PX = 2200
    const val DEFAULT_THUMB_EDGE_PX = 320
    const val MAX_PAGES_PER_PDF = 10

    fun getPageCount(context: Context, uri: Uri): Int {
        return try {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                PdfRenderer(pfd).use { renderer -> renderer.pageCount }
            } ?: 0
        } catch (e: Exception) {
            Log.w(PDF_RENDER_TAG, "Failed to read PDF page count for $uri", e)
            0
        }
    }

    fun renderThumbnail(
        context: Context,
        uri: Uri,
        maxEdge: Int = DEFAULT_THUMB_EDGE_PX,
    ): Bitmap? = renderPage(context, uri, pageIndex = 0, maxEdge = maxEdge)

    fun renderPage(
        context: Context,
        uri: Uri,
        pageIndex: Int,
        maxEdge: Int = DEFAULT_MAX_EDGE_PX,
    ): Bitmap? {
        return try {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (pageIndex !in 0 until renderer.pageCount) return null
                    renderer.openPage(pageIndex).use { page ->
                        val longest = max(page.width, page.height).coerceAtLeast(1)
                        val scale = maxEdge.toFloat() / longest.toFloat()
                        val targetW = (page.width * scale).roundToInt().coerceAtLeast(1)
                        val targetH = (page.height * scale).roundToInt().coerceAtLeast(1)
                        val bitmap = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                        // Fill white so transparent PDF backgrounds never turn black in JPEG/display.
                        bitmap.eraseColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmap
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(PDF_RENDER_TAG, "Failed to render PDF page $pageIndex for $uri", e)
            null
        }
    }
}
