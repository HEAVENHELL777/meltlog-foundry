package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.util.Log
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

private const val PREPROC_TAG = "ImagePreprocessor"

/**
 * Prepares handwritten register photos for optimal Gemini vision OCR:
 * 1. High-resolution decode (default 2400 px longest edge) so tiny decimals and
 *    cramped 7-digit meter numbers stay razor sharp.
 * 2. Automatic EXIF orientation correction (API < 28) plus manual 90° rotation.
 * 3. Optional blue/dark-ink contrast enhancement (percentile white/black leveling +
 *    gentle 3×3 sharpening) so faint ballpoint ink pops off shadowed paper.
 */
object ImagePreprocessor {

    const val DEFAULT_MAX_EDGE_PX = 2400
    const val PREVIEW_MAX_EDGE_PX = 2048
    const val JPEG_QUALITY = 92

    fun prepareForExtraction(
        context: Context,
        uri: Uri,
        rotationDegrees: Int = 0,
        enhanceContrast: Boolean = true,
        maxEdgePx: Int = DEFAULT_MAX_EDGE_PX,
    ): Bitmap? {
        val decoded = decodeScaledBitmap(context, uri, maxEdgePx) ?: return null
        val normalizedRotation = ((rotationDegrees % 360) + 360) % 360
        val oriented = if (normalizedRotation != 0) {
            rotateBitmap(decoded, normalizedRotation.toFloat())
        } else {
            decoded
        }
        val enhanced = if (enhanceContrast) {
            enhanceHandwritingContrast(oriented)
        } else {
            oriented
        }

        // Round-trip through high-quality JPEG so payload stays compact (< ~2 MB) and uniform.
        val out = ByteArrayOutputStream()
        enhanced.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
        val bytes = out.toByteArray()
        if (!enhanced.isRecycled) enhanced.recycle()
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }

    fun loadThumbnailBitmap(
        context: Context,
        uri: Uri,
        maxEdge: Int = 280,
        rotationDegrees: Int = 0,
    ): Bitmap? {
        return try {
            val decoded = decodeScaledBitmap(context, uri, maxEdge) ?: return null
            val normalizedRotation = ((rotationDegrees % 360) + 360) % 360
            if (normalizedRotation != 0) rotateBitmap(decoded, normalizedRotation.toFloat()) else decoded
        } catch (e: Exception) {
            Log.w(PREPROC_TAG, "Thumbnail decode failed for $uri", e)
            null
        }
    }

    fun loadPreviewBitmap(
        context: Context,
        uri: Uri,
        rotationDegrees: Int = 0,
    ): Bitmap? {
        return try {
            val decoded = decodeScaledBitmap(context, uri, PREVIEW_MAX_EDGE_PX) ?: return null
            val normalizedRotation = ((rotationDegrees % 360) + 360) % 360
            if (normalizedRotation != 0) rotateBitmap(decoded, normalizedRotation.toFloat()) else decoded
        } catch (e: Exception) {
            Log.w(PREPROC_TAG, "Preview decode failed for $uri", e)
            null
        }
    }

    private fun decodeScaledBitmap(context: Context, uri: Uri, maxEdge: Int): Bitmap? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            // ImageDecoder applies EXIF orientation automatically on API 28+.
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val longest = max(info.size.width, info.size.height)
                if (longest > maxEdge) {
                    val scale = maxEdge.toFloat() / longest.toFloat()
                    decoder.setTargetSize(
                        (info.size.width * scale).roundToInt().coerceAtLeast(1),
                        (info.size.height * scale).roundToInt().coerceAtLeast(1),
                    )
                }
            }
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            var sample = 1
            while (max(bounds.outWidth, bounds.outHeight) / sample > maxEdge * 2) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val raw = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            } ?: return null

            val exifRotation = readExifRotationDegrees(context, uri)
            val rotated = if (exifRotation != 0f) rotateBitmap(raw, exifRotation) else raw

            val longest = max(rotated.width, rotated.height)
            if (longest > maxEdge) {
                val scale = maxEdge.toFloat() / longest.toFloat()
                val resized = Bitmap.createScaledBitmap(
                    rotated,
                    (rotated.width * scale).roundToInt().coerceAtLeast(1),
                    (rotated.height * scale).roundToInt().coerceAtLeast(1),
                    true,
                )
                if (resized !== rotated && !rotated.isRecycled) rotated.recycle()
                resized
            } else {
                rotated
            }
        }
    }

    private fun readExifRotationDegrees(context: Context, uri: Uri): Float {
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
        } catch (_: Exception) {
            0f
        }
    }

    private fun rotateBitmap(source: Bitmap, degrees: Float): Bitmap {
        val matrix = Matrix().apply { postRotate(degrees) }
        val rotated = Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
        if (rotated !== source && !source.isRecycled) {
            source.recycle()
        }
        return rotated
    }

    /**
     * Gentle luminance percentile stretch + ink-preserving darkening for handwritten blue/black
     * ballpoint ink on photographed paper forms, without discarding color cues (blue pen vs black
     * printed table lines — keeping color helps Gemini distinguish handwritten digits from gridlines!).
     */
    private fun enhanceHandwritingContrast(source: Bitmap): Bitmap {
        val working = if (source.config == Bitmap.Config.ARGB_8888 && source.isMutable) {
            source
        } else {
            val copy = source.copy(Bitmap.Config.ARGB_8888, true)
            if (!source.isRecycled) source.recycle()
            copy
        }

        val width = working.width
        val height = working.height
        val total = width * height
        if (total <= 0) return working

        val pixels = IntArray(total)
        working.getPixels(pixels, 0, width, 0, 0, width, height)

        // Subsampled luminance histogram for fast percentile bounds
        val histogram = IntArray(256)
        val step = max(1, total / 80_000)
        var sampled = 0
        var i = 0
        while (i < total) {
            val c = pixels[i]
            val r = (c ushr 16) and 0xFF
            val g = (c ushr 8) and 0xFF
            val b = c and 0xFF
            val lum = (77 * r + 150 * g + 29 * b) ushr 8
            histogram[lum]++
            sampled++
            i += step
        }

        val lowTarget = (sampled * 0.015).toInt().coerceAtLeast(1)
        val highTarget = (sampled * 0.88).toInt().coerceAtLeast(lowTarget + 1)

        var acc = 0
        var blackPoint = 0
        for (v in 0..255) {
            acc += histogram[v]
            if (acc >= lowTarget) {
                blackPoint = v
                break
            }
        }
        acc = 0
        var whitePoint = 255
        for (v in 0..255) {
            acc += histogram[v]
            if (acc >= highTarget) {
                whitePoint = v
                break
            }
        }

        // Only stretch if photo has enough dynamic range headroom (avoids blowing out already crisp scans).
        val span = (whitePoint - blackPoint).coerceAtLeast(1)
        if (span < 235 && span > 45) {
            val lut = IntArray(256)
            for (v in 0..255) {
                val stretched = ((v - blackPoint) * 255f / span).coerceIn(0f, 255f)
                // Slight S-curve / darkening bias so light pen strokes stay dark and legible.
                val norm = stretched / 255f
                val curved = (norm * norm * (3f - 2f * norm) * 0.35f + norm * 0.65f)
                lut[v] = (curved * 255f).roundToInt().coerceIn(0, 255)
            }

            for (idx in 0 until total) {
                val c = pixels[idx]
                val a = c and 0xFF000000.toInt()
                val r = lut[(c ushr 16) and 0xFF]
                val g = lut[(c ushr 8) and 0xFF]
                val b = lut[c and 0xFF]
                // Boost blue-vs-yellow separation subtly so blue ballpoint stands out from gray paper.
                val boostedB = if (b > r + 12 && b > g + 6) (b + 10).coerceAtMost(255) else b
                val darkenedR = if (b > r + 12 && b > g + 6) (r - 12).coerceAtLeast(0) else r
                pixels[idx] = a or (darkenedR shl 16) or (g shl 8) or boostedB
            }
            working.setPixels(pixels, 0, width, 0, 0, width, height)
        }

        return working
    }
}
